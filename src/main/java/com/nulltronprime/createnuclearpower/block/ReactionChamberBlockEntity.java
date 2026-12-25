package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.reaction.ReactionChamberRecipe;
import com.nulltronprime.createnuclearpower.reaction.ReactionChamberRecipes;
import com.nulltronprime.createnuclearpower.gas.GasPressure;
import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import com.simibubi.create.api.connectivity.ConnectivityHandler;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.fluids.FluidPropagator;
import com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.createmod.catnip.nbt.NBTHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public class ReactionChamberBlockEntity extends SmartBlockEntity
        implements IMultiBlockEntityContainer, IHaveGoggleInformation {

    public static final int MAX_GAS_TYPES = 8;
    public static final float MAX_PRESSURE = 12f;
    private static final int GAS_FORMAT = 2;
    private static final int MAX_WIDTH = 5;
    private static final int MAX_HEIGHT = 5;

    private final FluidStack[] gasContents = new FluidStack[MAX_GAS_TYPES];
    private final ItemStackHandler itemInventory = new ItemStackHandler(2) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == 0 && ReactionChamberRecipes.isItemInput(stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private final IFluidHandler gasHandler = new GasFluidHandler();

    private BlockPos controller;
    private BlockPos lastKnownPos;
    private boolean updateConnectivity;
    private int width = 1;
    private int height = 1;
    private boolean window = true;

    private ReactionChamberRecipe activeRecipe;
    private float reactionProgress;

    public ReactionChamberBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        Arrays.fill(gasContents, FluidStack.EMPTY);
    }

    public ReactionChamberBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntityTypes.REACTION_CHAMBER.get(), pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK,
                ModBlockEntityTypes.REACTION_CHAMBER.get(), (be, side) -> be.getGasHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK,
                ModBlockEntityTypes.REACTION_CHAMBER.get(), (be, side) -> be.getItemHandler());
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    @Override
    public void initialize() {
        super.initialize();
        sendData();
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null)
            return;

        if (lastKnownPos == null) {
            lastKnownPos = getBlockPos();
        } else if (!lastKnownPos.equals(worldPosition)) {
            onPositionChanged();
            return;
        }

        if (updateConnectivity)
            updateConnectivity();
        if (level.isClientSide || !isController())
            return;

        tickReactions();
    }

    private void onPositionChanged() {
        removeController(true);
        lastKnownPos = worldPosition;
    }

    public void updateConnectivity() {
        updateConnectivity = false;
        if (level == null || level.isClientSide)
            return;
        if (!isController())
            return;
        ConnectivityHandler.formMulti(this);
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
    }

    public IFluidHandler getGasHandler() {
        ReactionChamberBlockEntity controllerBE = getControllerBE();
        return controllerBE == null ? gasHandler : controllerBE.gasHandler;
    }

    public ItemStackHandler getItemHandler() {
        ReactionChamberBlockEntity controllerBE = getControllerBE();
        return controllerBE == null ? itemInventory : controllerBE.itemInventory;
    }

    public List<FluidStack> getFluidContents() {
        ReactionChamberBlockEntity controllerBE = getControllerBE();
        if (controllerBE == null)
            return List.of();

        List<FluidStack> contents = new ArrayList<>();
        for (FluidStack gas : controllerBE.gasContents) {
            if (!gas.isEmpty())
                contents.add(gas.copy());
        }
        return contents;
    }

    public long getVolumeDm3() {
        return (long) width * width * height * 1000L;
    }

    public int getCapacityMb() {
        long capacity = getVolumeDm3() * 1000L;
        return (int) Math.min(Integer.MAX_VALUE, capacity);
    }

    public long getCapacityDm3() {
        return getCapacityMb() / 1000L;
    }

    public int getTotalGasMb() {
        long total = 0;
        for (FluidStack gas : gasContents)
            total += gas.getAmount();
        return (int) Math.min(Integer.MAX_VALUE, total);
    }

    public float getTotalFluidDm3() {
        return getTotalGasMb() / 1000f;
    }

    public long getGasHeadspaceMb() {
        long liquidMb = 0;
        for (FluidStack fluid : gasContents) {
            if (!fluid.isEmpty() && !isGas(fluid))
                liquidMb += fluid.getAmount();
        }
        return Math.max(0, getVolumeDm3() * 1000L - liquidMb);
    }

    public float getGasHeadspaceDm3() {
        return getGasHeadspaceMb() / 1000f;
    }

    public float getWeightedGasDm3() {
        float total = 0;
        for (FluidStack gas : gasContents) {
            if (isGas(gas))
                total += gas.getAmount() / 1000f * GasPressure.getPressureFactor(gas);
        }
        return total;
    }

    private boolean isGas(FluidStack stack) {
        return !stack.isEmpty() && stack.getFluid().builtInRegistryHolder().is(ModFluidTags.GASES);
    }

    public float getPressure() {
        long headspaceMb = getGasHeadspaceMb();
        if (headspaceMb <= 0)
            return 0;
        return getWeightedGasDm3() * 1000f / headspaceMb;
    }

    public float getMaxPressure() {
        return MAX_PRESSURE;
    }

    public boolean hasWindow() {
        return window;
    }

    public void toggleWindows() {
        ReactionChamberBlockEntity controllerBE = getControllerBE();
        if (controllerBE == null)
            return;
        controllerBE.window = !controllerBE.window;
        controllerBE.setWindows(controllerBE.window);
        controllerBE.setChanged();
        controllerBE.sendData();
    }

    public void dropContents() {
        if (level == null || level.isClientSide || !isController())
            return;
        for (int i = 0; i < itemInventory.getSlots(); i++) {
            ItemStack stack = itemInventory.getStackInSlot(i);
            if (stack.isEmpty())
                continue;
            Block.popResource(level, worldPosition, stack);
            itemInventory.setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    private void transferContentsTo(ReactionChamberBlockEntity target) {
        if (target == null || target == this || level == null || level.isClientSide)
            return;

        boolean changed = false;
        for (int i = 0; i < gasContents.length; i++) {
            FluidStack source = gasContents[i];
            if (source.isEmpty())
                continue;
            if (target.addGas(target.gasContents, source)) {
                gasContents[i] = FluidStack.EMPTY;
                changed = true;
            }
        }

        for (int i = 0; i < itemInventory.getSlots(); i++) {
            ItemStack source = itemInventory.getStackInSlot(i);
            if (source.isEmpty())
                continue;

            ItemStack targetStack = target.itemInventory.getStackInSlot(i);
            if (targetStack.isEmpty()) {
                target.itemInventory.setStackInSlot(i, source.copy());
                itemInventory.setStackInSlot(i, ItemStack.EMPTY);
                changed = true;
            } else if (ItemStack.isSameItemSameComponents(targetStack, source)) {
                int move = Math.min(source.getCount(),
                        targetStack.getMaxStackSize() - targetStack.getCount());
                if (move <= 0)
                    continue;
                targetStack.grow(move);
                source.shrink(move);
                itemInventory.setStackInSlot(i, source.isEmpty() ? ItemStack.EMPTY : source);
                changed = true;
            }
        }

        if (changed)
            target.onGasChanged();
    }

    public ReactionChamberRecipe getActiveRecipe() {
        return activeRecipe;
    }

    public float getRecipeProgress() {
        return reactionProgress;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        ReactionChamberBlockEntity controllerBE = getControllerBE();
        if (controllerBE == null)
            return false;

        tooltip.add(Component.empty());
        tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber")
                .withStyle(ChatFormatting.WHITE));
        tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber.pressure",
                        String.format(Locale.ROOT, "%.1f", controllerBE.getPressure()),
                        String.format(Locale.ROOT, "%.1f", controllerBE.getMaxPressure()))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber.volume",
                        String.format(Locale.ROOT, "%d", controllerBE.getVolumeDm3()))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber.headspace",
                        String.format(Locale.ROOT, "%.1f", controllerBE.getGasHeadspaceDm3()))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber.gas",
                        String.format(Locale.ROOT, "%.1f", controllerBE.getTotalFluidDm3()),
                        String.format(Locale.ROOT, "%d", controllerBE.getCapacityDm3()))
                .withStyle(ChatFormatting.GRAY));

        List<FluidStack> contents = controllerBE.getFluidContents();
        if (contents.isEmpty()) {
            tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber.empty")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            for (FluidStack gas : contents) {
                tooltip.add(Component.literal("  " + gas.getHoverName().getString() + ": "
                                + String.format(Locale.ROOT, "%.1f", gas.getAmount() / 1000f) + " dm\u00B3")
                        .withStyle(ChatFormatting.AQUA));
            }
        }

        return true;
    }

    private void tickReactions() {
        if (activeRecipe != null) {
            if (!inputsAvailable(activeRecipe)) {
                activeRecipe = null;
                reactionProgress = 0;
                return;
            }
            if (simulateApply(activeRecipe) == null)
                return;
        } else {
            activeRecipe = findRecipe();
            if (activeRecipe == null) {
                reactionProgress = 0;
                return;
            }
        }

        reactionProgress += reactionRate(activeRecipe);
        if (reactionProgress >= 1f) {
            ApplyResult result = simulateApply(activeRecipe);
            if (result != null) {
                applyResult(result);
                reactionProgress = Math.max(0f, reactionProgress - 1f);
                if (!inputsAvailable(activeRecipe)) {
                    activeRecipe = null;
                    reactionProgress = 0;
                }
            } else {
                reactionProgress = 1f;
            }
        }
        setChanged();
    }

    private float reactionRate(ReactionChamberRecipe recipe) {
        float rate = 1f / recipe.getProcessingTime();
        float saturation = 1f;
        for (FluidStack requirement : recipe.getFluidInputs()) {
            long available = getFluidAmount(requirement);
            float factor = available / (available + recipe.getHalfSaturationMb());
            saturation = Math.min(saturation, factor);
        }
        return rate * saturation;
    }

    private long getFluidAmount(FluidStack requirement) {
        long available = 0;
        for (FluidStack gas : gasContents) {
            if (!gas.isEmpty() && FluidStack.isSameFluidSameComponents(gas, requirement))
                available += gas.getAmount();
        }
        return available;
    }

    private ReactionChamberRecipe findRecipe() {
        for (ReactionChamberRecipe recipe : ReactionChamberRecipes.getRecipes()) {
            if (inputsAvailable(recipe) && simulateApply(recipe) != null)
                return recipe;
        }
        return null;
    }

    private boolean inputsAvailable(ReactionChamberRecipe recipe) {
        if (recipe.getItemInput() != null) {
            ItemStack input = itemInventory.getStackInSlot(0);
            if (input.getCount() < recipe.getItemInputCount() || !recipe.getItemInput().test(input))
                return false;
        }
        for (FluidStack requirement : recipe.getFluidInputs()) {
            if (getFluidAmount(requirement) < requirement.getAmount())
                return false;
        }
        return true;
    }

    private ApplyResult simulateApply(ReactionChamberRecipe recipe) {
        FluidStack[] gases = new FluidStack[gasContents.length];
        for (int i = 0; i < gasContents.length; i++)
            gases[i] = gasContents[i].isEmpty() ? FluidStack.EMPTY : gasContents[i].copy();

        ItemStack input = itemInventory.getStackInSlot(0).copy();
        ItemStack output = itemInventory.getStackInSlot(1).copy();

        if (recipe.getItemInput() != null) {
            if (input.getCount() < recipe.getItemInputCount() || !recipe.getItemInput().test(input))
                return null;
            input.shrink(recipe.getItemInputCount());
            if (input.isEmpty())
                input = ItemStack.EMPTY;
        }

        for (FluidStack requirement : recipe.getFluidInputs()) {
            if (!consumeGas(gases, requirement))
                return null;
        }

        long total = 0;
        for (FluidStack gas : gases)
            total += gas.getAmount();
        int capacity = getCapacityMb();

        for (FluidStack product : recipe.getFluidOutputs()) {
            if (total + product.getAmount() > capacity)
                return null;
            if (!addGas(gases, product))
                return null;
            total += product.getAmount();
        }

        ItemStack itemOutput = recipe.getItemOutput();
        if (!itemOutput.isEmpty()) {
            if (output.isEmpty()) {
                output = itemOutput.copy();
            } else if (ItemStack.isSameItemSameComponents(output, itemOutput)) {
                if (output.getCount() + itemOutput.getCount() > output.getMaxStackSize())
                    return null;
                output.grow(itemOutput.getCount());
            } else {
                return null;
            }
        }

        return new ApplyResult(gases, input, output);
    }

    private void applyResult(ApplyResult result) {
        for (int i = 0; i < gasContents.length; i++)
            gasContents[i] = result.gases()[i];
        itemInventory.setStackInSlot(0, result.input());
        itemInventory.setStackInSlot(1, result.output());
        onGasChanged();
    }

    private boolean consumeGas(FluidStack[] gases, FluidStack requirement) {
        int remaining = requirement.getAmount();
        for (int i = 0; i < gases.length && remaining > 0; i++) {
            if (gases[i].isEmpty() || !FluidStack.isSameFluidSameComponents(gases[i], requirement))
                continue;
            int take = Math.min(remaining, gases[i].getAmount());
            gases[i].shrink(take);
            if (gases[i].isEmpty())
                gases[i] = FluidStack.EMPTY;
            remaining -= take;
        }
        return remaining == 0;
    }

    private boolean addGas(FluidStack[] gases, FluidStack product) {
        int target = -1;
        for (int i = 0; i < gases.length; i++) {
            if (!gases[i].isEmpty() && FluidStack.isSameFluidSameComponents(gases[i], product)) {
                target = i;
                break;
            }
        }
        if (target < 0) {
            for (int i = 0; i < gases.length; i++) {
                if (gases[i].isEmpty()) {
                    target = i;
                    break;
                }
            }
        }
        if (target < 0)
            return false;

        if (gases[target].isEmpty()) {
            gases[target] = product.copy();
        } else {
            gases[target].grow(product.getAmount());
        }
        return true;
    }

    private void trimToCapacity() {
        int capacity = getCapacityMb();
        long total = 0;
        for (FluidStack gas : gasContents)
            total += gas.getAmount();

        for (int i = gasContents.length - 1; i >= 0 && total > capacity; i--) {
            FluidStack gas = gasContents[i];
            if (gas.isEmpty())
                continue;
            int excess = (int) Math.min(gas.getAmount(), total - capacity);
            gas.shrink(excess);
            total -= excess;
            if (gas.isEmpty())
                gasContents[i] = FluidStack.EMPTY;
        }
    }

    private int fillGas(FluidStack resource, FluidAction action) {
        if (resource.isEmpty())
            return 0;

        int capacity = getCapacityMb();
        int total = getTotalGasMb();
        int space = capacity - total;
        if (space <= 0)
            return 0;

        int target = -1;
        for (int i = 0; i < gasContents.length; i++) {
            if (!gasContents[i].isEmpty() && FluidStack.isSameFluidSameComponents(gasContents[i], resource)) {
                target = i;
                break;
            }
        }
        if (target < 0) {
            for (int i = 0; i < gasContents.length; i++) {
                if (gasContents[i].isEmpty()) {
                    target = i;
                    break;
                }
            }
        }
        if (target < 0)
            return 0;

        int filled = Math.min(resource.getAmount(), space);
        if (filled <= 0)
            return 0;

        if (action.execute()) {
            if (gasContents[target].isEmpty()) {
                FluidStack copy = resource.copy();
                copy.setAmount(filled);
                gasContents[target] = copy;
            } else {
                gasContents[target].grow(filled);
            }
            onGasChanged();
        }
        return filled;
    }

    private FluidStack drainGas(FluidStack resource, FluidAction action) {
        if (resource.isEmpty())
            return FluidStack.EMPTY;
        for (int i = 0; i < gasContents.length; i++) {
            if (gasContents[i].isEmpty() || !FluidStack.isSameFluidSameComponents(gasContents[i], resource))
                continue;
            int drained = Math.min(resource.getAmount(), gasContents[i].getAmount());
            if (drained <= 0)
                return FluidStack.EMPTY;
            FluidStack result = gasContents[i].copy();
            result.setAmount(drained);
            if (action.execute()) {
                gasContents[i].shrink(drained);
                if (gasContents[i].isEmpty())
                    gasContents[i] = FluidStack.EMPTY;
                onGasChanged();
            }
            return result;
        }
        return FluidStack.EMPTY;
    }

    private FluidStack drainFirstGas(int maxDrain, FluidAction action) {
        if (maxDrain <= 0)
            return FluidStack.EMPTY;
        for (int i = 0; i < gasContents.length; i++) {
            if (gasContents[i].isEmpty())
                continue;
            int drained = Math.min(maxDrain, gasContents[i].getAmount());
            FluidStack result = gasContents[i].copy();
            result.setAmount(drained);
            if (action.execute()) {
                gasContents[i].shrink(drained);
                if (gasContents[i].isEmpty())
                    gasContents[i] = FluidStack.EMPTY;
                onGasChanged();
            }
            return result;
        }
        return FluidStack.EMPTY;
    }

    private void onGasChanged() {
        setChanged();
        sendData();
        notifyAdjacentPipes();
    }

    private void notifyAdjacentPipes() {
        if (level == null || level.isClientSide)
            return;
        ReactionChamberBlockEntity controllerBE = getControllerBE();
        if (controllerBE == null)
            return;
        for (int yOffset = 0; yOffset < controllerBE.height; yOffset++) {
            for (int xOffset = 0; xOffset < controllerBE.width; xOffset++) {
                for (int zOffset = 0; zOffset < controllerBE.width; zOffset++) {
                    BlockPos pos = controllerBE.worldPosition.offset(xOffset, yOffset, zOffset);
                    for (Direction side : Direction.values()) {
                        BlockPos adjacent = pos.relative(side);
                        if (!level.isLoaded(adjacent))
                            continue;
                        FluidPropagator.propagateChangedPipe(level, adjacent, level.getBlockState(adjacent));
                    }
                }
            }
        }
    }

    @Override
    public BlockPos getController() {
        return isController() ? worldPosition : controller;
    }

    @SuppressWarnings("unchecked")
    @Override
    public ReactionChamberBlockEntity getControllerBE() {
        if (isController() || !hasLevel())
            return this;
        BlockEntity blockEntity = level.getBlockEntity(controller);
        return blockEntity instanceof ReactionChamberBlockEntity chamber ? chamber : null;
    }

    @Override
    public boolean isController() {
        return controller == null || worldPosition.equals(controller);
    }

    @Override
    public void setController(BlockPos controller) {
        if (level != null && level.isClientSide && !isVirtual())
            return;
        if (controller.equals(this.controller))
            return;
        this.controller = controller;
        if (level != null)
            level.invalidateCapabilities(worldPosition);
        setChanged();
        sendData();
    }

    @Override
    public void removeController(boolean keepContents) {
        if (level == null || level.isClientSide)
            return;
        updateConnectivity = true;
        controller = null;
        width = 1;
        height = 1;
        activeRecipe = null;
        reactionProgress = 0;

        BlockState state = getBlockState();
        if (state.getBlock() instanceof ReactionChamberBlock) {
            state = state.setValue(ReactionChamberBlock.BOTTOM, true);
            state = state.setValue(ReactionChamberBlock.TOP, true);
            state = state.setValue(ReactionChamberBlock.SHAPE,
                    window ? ReactionChamberBlock.Shape.WINDOW : ReactionChamberBlock.Shape.PLAIN);
            level.setBlock(worldPosition, state,
                    Block.UPDATE_CLIENTS | Block.UPDATE_INVISIBLE | Block.UPDATE_KNOWN_SHAPE);
        }
        level.invalidateCapabilities(worldPosition);
        setChanged();
        sendData();
    }

    @Override
    public BlockPos getLastKnownPos() {
        return lastKnownPos;
    }

    @Override
    public void preventConnectivityUpdate() {
        updateConnectivity = false;
    }

    @Override
    public void notifyMultiUpdated() {
        BlockPos origin = getController();
        if (origin == null)
            return;
        BlockState state = getBlockState();
        if (state.getBlock() instanceof ReactionChamberBlock) {
            state = state.setValue(ReactionChamberBlock.BOTTOM, origin.getY() == getBlockPos().getY());
            state = state.setValue(ReactionChamberBlock.TOP, origin.getY() + height - 1 == getBlockPos().getY());
            if (level != null)
                level.setBlock(getBlockPos(), state, Block.UPDATE_CLIENTS | Block.UPDATE_INVISIBLE);
        }
        if (isController() && level != null) {
            setWindows(window);
            trimToCapacity();
        } else if (level != null && !level.isClientSide) {
            ReactionChamberBlockEntity controllerBE = getControllerBE();
            if (controllerBE != null && controllerBE != this)
                transferContentsTo(controllerBE);
        }
        setChanged();
    }

    @Override
    public Direction.Axis getMainConnectionAxis() {
        return Direction.Axis.Y;
    }

    @Override
    public int getMaxLength(Direction.Axis longAxis, int width) {
        return longAxis == Direction.Axis.Y ? MAX_HEIGHT : MAX_WIDTH;
    }

    @Override
    public int getMaxWidth() {
        return MAX_WIDTH;
    }

    @Override
    public int getHeight() {
        return height;
    }

    @Override
    public void setHeight(int height) {
        this.height = height;
    }

    @Override
    public int getWidth() {
        return width;
    }

    @Override
    public void setWidth(int width) {
        this.width = width;
    }

    @Override
    public void setExtraData(Object data) {
        if (data instanceof Boolean windows)
            window = windows;
    }

    @Override
    public Object getExtraData() {
        return window;
    }

    @Override
    public Object modifyExtraData(Object data) {
        if (data instanceof Boolean windows) {
            windows |= window;
            return windows;
        }
        return data;
    }

    @Override
    protected AABB createRenderBoundingBox() {
        if (isController())
            return super.createRenderBoundingBox().expandTowards(width - 1, height - 1, width - 1);
        return super.createRenderBoundingBox();
    }

    public void setWindows(boolean window) {
        this.window = window;
        if (level == null)
            return;
        for (int yOffset = 0; yOffset < height; yOffset++) {
            for (int xOffset = 0; xOffset < width; xOffset++) {
                for (int zOffset = 0; zOffset < width; zOffset++) {
                    BlockPos pos = worldPosition.offset(xOffset, yOffset, zOffset);
                    BlockState blockState = level.getBlockState(pos);
                    if (!(blockState.getBlock() instanceof ReactionChamberBlock))
                        continue;

                    ReactionChamberBlock.Shape shape = ReactionChamberBlock.Shape.PLAIN;
                    if (window) {
                        if (width == 1) {
                            shape = ReactionChamberBlock.Shape.WINDOW;
                        } else if (width == 2) {
                            if (xOffset == 0 && zOffset == 0)
                                shape = ReactionChamberBlock.Shape.WINDOW_NW;
                            else if (xOffset == 0)
                                shape = ReactionChamberBlock.Shape.WINDOW_SW;
                            else if (zOffset == 0)
                                shape = ReactionChamberBlock.Shape.WINDOW_NE;
                            else
                                shape = ReactionChamberBlock.Shape.WINDOW_SE;
                        } else if (width == 3) {
                            if (Math.abs(xOffset - zOffset) == 1)
                                shape = ReactionChamberBlock.Shape.WINDOW;
                        } else {
                            int perSide = Math.round(width / 3f) + Math.round((width % 3) / 2f);
                            int start = (width - perSide) / 2;
                            boolean onNorth = zOffset == 0 && xOffset >= start && xOffset < start + perSide;
                            boolean onSouth = zOffset == width - 1 && xOffset >= start && xOffset < start + perSide;
                            boolean onWest = xOffset == 0 && zOffset >= start && zOffset < start + perSide;
                            boolean onEast = xOffset == width - 1 && zOffset >= start && zOffset < start + perSide;
                            if (onNorth || onSouth || onWest || onEast)
                                shape = ReactionChamberBlock.Shape.WINDOW;
                        }
                    }

                    level.setBlock(pos, blockState.setValue(ReactionChamberBlock.SHAPE, shape),
                            Block.UPDATE_CLIENTS | Block.UPDATE_INVISIBLE | Block.UPDATE_KNOWN_SHAPE);
                    level.getChunkSource().getLightEngine().checkBlock(pos);
                }
            }
        }
        sendData();
    }

    @Override
    protected void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(compound, registries, clientPacket);

        BlockPos controllerBefore = controller;
        int previousWidth = width;
        int previousHeight = height;

        updateConnectivity = compound.contains("Uninitialized");
        lastKnownPos = null;
        if (compound.contains("LastKnownPos"))
            lastKnownPos = NBTHelper.readBlockPos(compound, "LastKnownPos");

        controller = null;
        if (compound.contains("Controller"))
            controller = NBTHelper.readBlockPos(compound, "Controller");

        if (isController()) {
            window = compound.getBoolean("Window");
            width = compound.getInt("Size");
            height = compound.getInt("Height");

            Arrays.fill(gasContents, FluidStack.EMPTY);
            int gasFormat = compound.contains("GasFormat") ? compound.getInt("GasFormat") : 1;
            ListTag gasList = compound.getList("GasContents", Tag.TAG_COMPOUND);
            for (int i = 0; i < gasList.size(); i++) {
                CompoundTag gasTag = gasList.getCompound(i);
                FluidStack stack = FluidStack.parseOptional(registries, gasTag.getCompound("Fluid"));
                int amount = gasTag.getInt("Amount");
                if (gasFormat < 2)
                    amount *= 1000;
                if (stack.isEmpty() || amount <= 0)
                    continue;
                stack.setAmount(amount);
                boolean merged = false;
                for (int j = 0; j < gasContents.length; j++) {
                    if (!gasContents[j].isEmpty()
                            && FluidStack.isSameFluidSameComponents(gasContents[j], stack)) {
                        gasContents[j].grow(amount);
                        merged = true;
                        break;
                    }
                }
                if (!merged) {
                    for (int j = 0; j < gasContents.length; j++) {
                        if (gasContents[j].isEmpty()) {
                            gasContents[j] = stack;
                            break;
                        }
                    }
                }
            }

            itemInventory.deserializeNBT(registries, compound.getCompound("Items"));
            reactionProgress = compound.getFloat("Progress");
            activeRecipe = null;
            trimToCapacity();
        }

        if (clientPacket) {
            if (controllerBefore != controller || previousWidth != width || previousHeight != height) {
                if (hasLevel())
                    level.sendBlockUpdated(getBlockPos(), getBlockState(), getBlockState(), 16);
                invalidateRenderBoundingBox();
            }
        }
    }

    @Override
    protected void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        if (updateConnectivity)
            compound.putBoolean("Uninitialized", true);
        if (lastKnownPos != null)
            compound.put("LastKnownPos", NbtUtils.writeBlockPos(lastKnownPos));
        if (!isController())
            compound.put("Controller", NbtUtils.writeBlockPos(controller));

        if (isController()) {
            compound.putBoolean("Window", window);
            compound.putInt("Size", width);
            compound.putInt("Height", height);

            ListTag gasList = new ListTag();
            for (FluidStack gas : gasContents) {
                if (gas.isEmpty())
                    continue;
                CompoundTag gasTag = new CompoundTag();
                gasTag.put("Fluid", gas.saveOptional(registries));
                gasTag.putInt("Amount", gas.getAmount());
                gasList.add(gasTag);
            }
            compound.put("GasContents", gasList);
            compound.putInt("GasFormat", GAS_FORMAT);
            compound.put("Items", itemInventory.serializeNBT(registries));
            compound.putFloat("Progress", reactionProgress);
        }

        super.write(compound, registries, clientPacket);
    }

    @Override
    public void writeSafe(CompoundTag compound, HolderLookup.Provider registries) {
        if (isController()) {
            compound.putBoolean("Window", window);
            compound.putInt("Size", width);
            compound.putInt("Height", height);
        }
    }

    private record ApplyResult(FluidStack[] gases, ItemStack input, ItemStack output) {
    }

    private class GasFluidHandler implements IFluidHandler {

        @Override
        public int getTanks() {
            return MAX_GAS_TYPES;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            if (tank < 0 || tank >= gasContents.length || gasContents[tank].isEmpty())
                return FluidStack.EMPTY;
            return gasContents[tank].copy();
        }

        @Override
        public int getTankCapacity(int tank) {
            return getCapacityMb();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return !stack.isEmpty();
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return fillGas(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return drainGas(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return drainFirstGas(maxDrain, action);
        }
    }
}
