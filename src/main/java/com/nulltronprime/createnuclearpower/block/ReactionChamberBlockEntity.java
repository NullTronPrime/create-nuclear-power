package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.reaction.ReactionChamberRecipe;
import com.nulltronprime.createnuclearpower.reaction.ReactionChamberRecipes;
import com.nulltronprime.createnuclearpower.reaction.ReactionKinetics;
import com.nulltronprime.createnuclearpower.reaction.ReactionThermodynamics;
import com.nulltronprime.createnuclearpower.CNPConfig;
import com.nulltronprime.createnuclearpower.gas.GasPressure;
import com.nulltronprime.createnuclearpower.gas.GasThermal;
import com.nulltronprime.createnuclearpower.gas.VesselBurst;
import com.nulltronprime.createnuclearpower.gas.FluidThermal;
import com.nulltronprime.createnuclearpower.phase.PhaseTable;
import com.nulltronprime.createnuclearpower.heat.HeatVessel;
import com.nulltronprime.createnuclearpower.heat.VesselHeat;
import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import com.nulltronprime.createnuclearpower.registry.ModFluids;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ReactionChamberBlockEntity extends SmartBlockEntity
        implements IMultiBlockEntityContainer, IHaveGoggleInformation, HeatVessel {

    public static final int MAX_GAS_TYPES = 8;
    public static final float MAX_PRESSURE = 6f;
    public static final int ITEM_INPUT_SLOTS = 16;
    public static final int ITEM_OUTPUT_SLOTS = 16;
    public static final int ITEM_OUTPUT_START = ITEM_INPUT_SLOTS;
    public static final int ITEM_SLOTS = ITEM_INPUT_SLOTS + ITEM_OUTPUT_SLOTS;
    public static final long SOLID_VOLUME_MB_PER_ITEM = 100L;
    private static final int GAS_FORMAT = 2;
    private static final int SOLIDS_FORMAT = 4;
    private static final int LEGACY_SOLIDS_FORMAT_3 = 3;
    private static final int LEGACY_SOLIDS_FORMAT = 2;
    private static final int LEGACY_SOLIDS_SLOTS = 8;
    private static final int LEGACY_SOLIDS_INPUT_SLOTS = 4;
    private static final long VOLUME_PER_BLOCK_DM3 = GasPressure.VOLUME_PER_BLOCK_DM3;
    private static final int MAX_WIDTH = 5;
    private static final int MAX_HEIGHT = 5;

    private final VesselHeat heat = new VesselHeat(this::onHeatChanged, this::getContentsCapacity,
            this::getThermalConductivityFactor);
    private final VesselBurst burst = new VesselBurst(this::sendData);
    private final FluidStack[] gasContents = new FluidStack[MAX_GAS_TYPES];
    private final ItemStackHandler itemInventory = new ItemStackHandler(ITEM_SLOTS) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot < ITEM_INPUT_SLOTS
                    && (ReactionChamberRecipes.isItemInput(stack) || PhaseTable.isSolidPhaseItem(stack));
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            if (!updatingItemSlots)
                sendData();
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot < ITEM_INPUT_SLOTS ? Integer.MAX_VALUE : super.getSlotLimit(slot);
        }

        @Override
        protected int getStackLimit(int slot, ItemStack stack) {
            return slot < ITEM_INPUT_SLOTS ? Integer.MAX_VALUE : super.getStackLimit(slot, stack);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (stack.isEmpty() || !isItemValid(slot, stack))
                return stack;
            long freeSolidMb = (long) getCapacityMb() - getTotalLiquidMb() - getSolidVolumeMb();
            long allowedByVolume = Math.max(0L, freeSolidMb / SOLID_VOLUME_MB_PER_ITEM);
            if (allowedByVolume <= 0L)
                return stack;
            int allowed = (int) Math.min(stack.getCount(), allowedByVolume);
            double weightedGasMb = getWeightedGasMb();
            if (weightedGasMb > 0.0) {
                double pressureHeadroom = (getGasHeadspaceMb() - weightedGasMb / (double) getMaxPressure())
                        / SOLID_VOLUME_MB_PER_ITEM;
                if (pressureHeadroom < 0.0)
                    return stack;
                allowed = Math.min(allowed, (int) Math.floor(pressureHeadroom + 1.0e-9));
            }
            if (allowed <= 0)
                return stack;
            ItemStack toInsert = stack.copy();
            toInsert.setCount(allowed);
            ItemStack remainder = super.insertItem(slot, toInsert, simulate);
            int inserted = allowed - remainder.getCount();
            if (!simulate)
                heat.receive(inserted * VesselHeat.CAPACITY_PER_ITEM, VesselHeat.AMBIENT_K);
            if (inserted == stack.getCount())
                return ItemStack.EMPTY;
            ItemStack leftover = stack.copy();
            leftover.setCount(stack.getCount() - inserted);
            return leftover;
        }
    };
    private final IFluidHandler gasHandler = new GasFluidHandler();

    private BlockPos controller;
    private BlockPos lastKnownPos;
    private boolean updateConnectivity;
    private int width = 1;
    private int height = 1;
    private boolean window = true;

    private final Map<ResourceLocation, ActiveReaction> activeReactions = new LinkedHashMap<>();
    private long nextReactionStartOrder;
    private boolean contentsChanged;
    private boolean updatingItemSlots;
    private List<RateInfo> syncedRates = List.of();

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
        if (!isController()) {
            burst.reset();
            return;
        }
        if (level.isClientSide) {
            burst.tickEffects(level, worldPosition, width, height);
            return;
        }

        if (burst.tick(level, worldPosition, getPressure(), getMaxPressure())) {
            burst();
            if (isRemoved() || !isController())
                return;
        }
        heat.lookForBurners(level, worldPosition, width, height);
        if (heat.tick(level.getGameTime(), worldPosition, width, height, gasContents))
            sendData();
        updatePhaseTransitions();
        updateSolidMelting();
        tickReactions();
        if (level.getGameTime() % 20L == 0L)
            refreshRates();
    }

    private void burst() {
        int gasMb = getTotalGasMb();
        for (int i = 0; i < gasContents.length; i++) {
            if (isGas(gasContents[i]))
                gasContents[i] = FluidStack.EMPTY;
        }
        burst.reset();
        onGasChanged();
        VesselBurst.explode(level, worldPosition, width, height, gasMb);
    }

    public boolean isBurstWarning() {
        ReactionChamberBlockEntity controllerBE = getControllerBE();
        return controllerBE != null && controllerBE.burst.isWarning();
    }

    private void onHeatChanged() {
        if (level != null && !level.isClientSide)
            level.blockEntityChanged(worldPosition);
    }

    @Override
    public VesselHeat getHeat() {
        ReactionChamberBlockEntity controllerBE = getControllerBE();
        return controllerBE == null ? heat : controllerBE.heat;
    }

    private double getContentsCapacity() {
        double total = getSolidItemCount() * VesselHeat.CAPACITY_PER_ITEM;
        for (FluidStack fluid : gasContents)
            total += VesselHeat.capacityOf(fluid);
        return total;
    }

    private double getThermalConductivityFactor() {
        double wall = Math.max(1, width * width * height) * VesselHeat.CAPACITY_PER_BLOCK;
        double fixed = wall + getSolidItemCount() * VesselHeat.CAPACITY_PER_ITEM;
        double weighted = fixed;
        double liquid = 0.0;
        for (FluidStack fluid : gasContents) {
            double capacity = VesselHeat.capacityOf(fluid);
            if (capacity <= 0.0)
                continue;
            liquid += capacity;
            weighted += capacity * FluidThermal.relativeThermalConductivity(fluid);
        }
        double total = fixed + liquid;
        return total > 0.0 ? weighted / total : 1.0;
    }

    private void updatePhaseTransitions() {
        boolean changed = false;
        for (int i = 0; i < gasContents.length; i++) {
            FluidStack current = gasContents[i];
            if (current.isEmpty())
                continue;
            boolean gas = isGas(current);
            double temperature = gas ? GasThermal.getTemperatureK(current) : heat.getKelvin();
            if (!gas)
                GasThermal.setTemperatureK(current, temperature);
            if (!gas) {
                var freeze = PhaseTable.freezing(current, temperature);
                if (freeze.isPresent() && current.getAmount() >= 1000) {
                    int items = current.getAmount() / 1000;
                    Block.popResource(level, worldPosition, new ItemStack(freeze.get().solid(), items));
                    current.shrink(items * 1000);
                    if (current.isEmpty())
                        gasContents[i] = FluidStack.EMPTY;
                    changed = true;
                    if (current.isEmpty())
                        continue;
                }
            }
            var target = PhaseTable.transition(current, temperature, getPressure());
            if (target.isEmpty() || target.get() == current.getFluid())
                continue;
            FluidStack replacement = GasThermal.withTemperature(
                    new FluidStack(target.get(), current.getAmount()), temperature);
            if (gas && !isGas(replacement)
                    && getFluidCapacityMb() - getTotalLiquidMb() < current.getAmount())
                continue;
            gasContents[i] = FluidStack.EMPTY;
            if (addGas(gasContents, replacement))
                changed = true;
            else
                gasContents[i] = current;
        }
        if (changed)
            onGasChanged();
        for (FluidStack fluid : gasContents) {
            if (!fluid.isEmpty() && !isGas(fluid))
                GasThermal.setTemperatureK(fluid, heat.getKelvin());
        }
    }

    private void updateSolidMelting() {
        for (int i = 0; i < ITEM_SLOTS; i++) {
            ItemStack stack = itemInventory.getStackInSlot(i);
            var melt = PhaseTable.melting(stack, heat.getKelvin());
            if (melt.isEmpty())
                continue;
            FluidStack request = GasThermal.withTemperature(
                    new FluidStack(BuiltInRegistries.FLUID.get(melt.get().liquid()), stack.getCount() * 1000),
                    heat.getKelvin());
            int accepted = gasHandler.fill(request, FluidAction.SIMULATE);
            int items = Math.min(stack.getCount(), accepted / 1000);
            if (items <= 0)
                continue;
            FluidStack converted = GasThermal.withTemperature(
                    new FluidStack(BuiltInRegistries.FLUID.get(melt.get().liquid()), items * 1000), heat.getKelvin());
            int melted = gasHandler.fill(converted, FluidAction.EXECUTE) / 1000;
            if (melted <= 0)
                continue;
            stack.shrink(melted);
            itemInventory.setStackInSlot(i, stack.isEmpty() ? ItemStack.EMPTY : stack);
        }
    }

    public void shareHeat() {
        if (level == null || level.isClientSide || !isController())
            return;
        for (BlockPos pos : BlockPos.betweenClosed(worldPosition,
                worldPosition.offset(width - 1, height - 1, width - 1))) {
            if (level.getBlockEntity(pos) instanceof ReactionChamberBlockEntity part
                    && worldPosition.equals(part.getController()))
                part.heat.setKelvin(heat.getKelvin());
        }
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
        return (long) width * width * height * VOLUME_PER_BLOCK_DM3;
    }

    public int getCapacityMb() {
        long capacity = getVolumeDm3() * 1000L;
        return (int) Math.min(Integer.MAX_VALUE, capacity);
    }

    public long getCapacityDm3() {
        return getCapacityMb() / 1000L;
    }

    public long getSolidItemCount() {
        long total = 0;
        for (int i = 0; i < ITEM_SLOTS; i++) {
            ItemStack stack = itemInventory.getStackInSlot(i);
            if (!stack.isEmpty())
                total += stack.getCount();
        }
        return total;
    }

    public long getSolidVolumeMb() {
        return solidVolumeMbForCount(getSolidItemCount());
    }

    private long solidVolumeMbForCount(long itemCount) {
        int capacity = getCapacityMb();
        if (itemCount <= 0L || capacity <= 0)
            return 0L;
        long maxItems = capacity / SOLID_VOLUME_MB_PER_ITEM;
        return Math.min(itemCount, maxItems) * SOLID_VOLUME_MB_PER_ITEM;
    }

    public int getFluidCapacityMb() {
        return (int) Math.max(0L, (long) getCapacityMb() - getSolidVolumeMb());
    }

    public long getSolidVolumeDm3() {
        return getSolidVolumeMb() / 1000L;
    }

    public long getFluidCapacityDm3() {
        return getFluidCapacityMb() / 1000L;
    }

    public int getTotalFluidMb() {
        long total = 0;
        for (FluidStack gas : gasContents)
            total += gas.getAmount();
        return (int) Math.min(Integer.MAX_VALUE, total);
    }

    public int getTotalLiquidMb() {
        long total = 0;
        for (FluidStack fluid : gasContents) {
            if (!fluid.isEmpty() && !isGas(fluid))
                total += fluid.getAmount();
        }
        return (int) Math.min(Integer.MAX_VALUE, total);
    }

    public float getTotalFluidDm3() {
        return getTotalFluidMb() / 1000f;
    }

    public long getGasHeadspaceMb() {
        long liquidMb = 0;
        for (FluidStack fluid : gasContents) {
            if (!fluid.isEmpty() && !isGas(fluid))
                liquidMb += fluid.getAmount();
        }
        return Math.max(0, (long) getFluidCapacityMb() - liquidMb);
    }

    public float getGasHeadspaceDm3() {
        return getGasHeadspaceMb() / 1000f;
    }

    public float getWeightedGasDm3() {
        return (float) (getWeightedGasMb() / 1000.0);
    }

    public double getCompressionRatio() {
        long headspace = getGasHeadspaceMb();
        if (headspace <= 0L)
            return Double.POSITIVE_INFINITY;
        return getVolumeDm3() * 1000.0 / headspace;
    }

    public int getTotalGasMb() {
        long total = 0;
        for (FluidStack fluid : gasContents) {
            if (isGas(fluid))
                total += fluid.getAmount();
        }
        return (int) Math.min(Integer.MAX_VALUE, total);
    }

    private double getWeightedGasMb() {
        double total = 0;
        for (FluidStack gas : gasContents) {
            if (isGas(gas))
                total += GasThermal.effectiveAmountMb(gas);
        }
        return total;
    }

    private static boolean isGas(FluidStack stack) {
        return ModFluidTags.isGas(stack);
    }

    private static boolean matchesRecipeFluid(FluidStack stored, FluidStack required) {
        return GasThermal.sameGas(stored, required)
                || required.is(Fluids.WATER) && stored.is(ModFluids.DISTILLED_WATER.get())
                && stored.getComponentsPatch().equals(required.getComponentsPatch());
    }

    public float getPressure() {
        long headspaceMb = Math.max(1L, getGasHeadspaceMb());
        return (float) (getWeightedGasMb() / headspaceMb);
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
            while (!stack.isEmpty()) {
                int dropCount = Math.min(stack.getMaxStackSize(), stack.getCount());
                Block.popResource(level, worldPosition, stack.split(dropCount));
            }
            itemInventory.setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    private void transferContentsTo(ReactionChamberBlockEntity target) {
        if (target == null || target == this || level == null || level.isClientSide)
            return;

        boolean changed = false;
        double movedCapacity = getContentsCapacity();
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
                targetStack.grow(source.getCount());
                itemInventory.setStackInSlot(i, ItemStack.EMPTY);
                changed = true;
            }
        }

        if (changed) {
            target.heat.receive(movedCapacity - getContentsCapacity(), heat.getKelvin());
            target.onGasChanged();
        }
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
                        GasPressure.formatPressureKpa(controllerBE.getPressure()),
                        GasPressure.formatPressureKpa(controllerBE.getMaxPressure()))
                .withStyle(ChatFormatting.GRAY));
        if (controllerBE.burst.isWarning())
            tooltip.add(VesselBurst.tooltip());
        tooltip.add(controllerBE.heat.tooltip());
        tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber.volume",
                        String.format(Locale.ROOT, "%d", controllerBE.getVolumeDm3()))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber.solid_volume",
                        String.format(Locale.ROOT, "%.1f", controllerBE.getSolidVolumeMb() / 1000f))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber.headspace",
                        String.format(Locale.ROOT, "%.1f", controllerBE.getGasHeadspaceDm3()))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber.compression",
                        String.format(Locale.ROOT, "%.2f", controllerBE.getCompressionRatio()))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber.gas",
                        String.format(Locale.ROOT, "%.1f", controllerBE.getTotalFluidDm3()))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber.gas_amount",
                        String.format(Locale.ROOT, "%.1f", controllerBE.getTotalGasMb() / 1000f))
                .withStyle(ChatFormatting.GRAY));

        List<FluidStack> contents = controllerBE.getFluidContents();
        if (contents.isEmpty()) {
            tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber.empty")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            List<FluidStack> gases = contents.stream().filter(ModFluidTags::isGas).toList();
            List<FluidStack> liquids = contents.stream().filter(stack -> !ModFluidTags.isGas(stack)).toList();
            if (!gases.isEmpty())
                tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber.gases")
                        .withStyle(ChatFormatting.WHITE));
            for (FluidStack gas : gases) {
                tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber.gas_entry",
                                gas.getHoverName(), String.format(Locale.ROOT, "%.1f", gas.getAmount() / 1000f),
                                VesselHeat.celsius(GasThermal.getTemperatureK(gas)))
                        .withStyle(ChatFormatting.AQUA));
            }
            if (!liquids.isEmpty())
                tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber.liquids")
                        .withStyle(ChatFormatting.WHITE));
            for (FluidStack liquid : liquids) {
                tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber.liquid_entry",
                                liquid.getHoverName(), String.format(Locale.ROOT, "%.1f", liquid.getAmount() / 1000f))
                        .withStyle(ChatFormatting.BLUE));
            }
        }

        List<ItemStack> mergedSolids = controllerBE.getMergedSolids();
        if (!mergedSolids.isEmpty()) {
            tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber.solids")
                    .withStyle(ChatFormatting.WHITE));
            for (ItemStack solid : mergedSolids) {
                boolean fromInput = false;
                for (int i = 0; i < ITEM_INPUT_SLOTS; i++) {
                    ItemStack input = controllerBE.itemInventory.getStackInSlot(i);
                    if (!input.isEmpty() && ItemStack.isSameItemSameComponents(input, solid)) {
                        fromInput = true;
                        break;
                    }
                }
                ChatFormatting color = fromInput ? ChatFormatting.YELLOW : ChatFormatting.GOLD;
                tooltip.add(Component.literal("  " + solid.getHoverName().getString()
                                + " x" + solid.getCount())
                        .withStyle(color));
            }
        }

        tooltip.add(Component.empty());
        tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber.rates")
                .withStyle(ChatFormatting.WHITE));
        if (controllerBE.syncedRates.isEmpty()) {
            tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber.rate_none")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            for (RateInfo info : controllerBE.syncedRates) {
                tooltip.add(Component.translatable(
                                "create_nuclear_power.reaction_chamber.rate_value", info.name(),
                                formatNumber(info.rate()), formatNumber(info.rate() * 20f),
                                formatEta(info.etaSeconds()))
                        .withStyle(ChatFormatting.AQUA));
            }
        }

        return true;
    }

    private static String formatNumber(float value) {
        if (!Float.isFinite(value))
            return Float.toString(value);
        return new BigDecimal(Float.toString(value))
                .round(new MathContext(3))
                .stripTrailingZeros()
                .toPlainString();
    }

    private static String formatEta(long seconds) {
        if (seconds < 60)
            return seconds + "s";
        long minutes = seconds / 60;
        long remainingSeconds = seconds % 60;
        if (minutes < 60)
            return minutes + "m " + remainingSeconds + "s";
        long hours = minutes / 60;
        long remainingMinutes = minutes % 60;
        if (hours < 24)
            return hours + "h " + remainingMinutes + "m";
        long days = hours / 24;
        long remainingHours = hours % 24;
        return days + "d " + remainingHours + "h";
    }

    private void tickReactions() {
        List<ReactionChamberRecipe> recipes = ReactionChamberRecipes.getRecipes();
        Map<ResourceLocation, ReactionChamberRecipe> recipesById = new HashMap<>();
        for (ReactionChamberRecipe recipe : recipes)
            recipesById.put(recipe.getId(), recipe);

        boolean changed = activeReactions.keySet().removeIf(id -> !recipesById.containsKey(id));

        List<Map.Entry<ResourceLocation, ActiveReaction>> activeSnapshot = new ArrayList<>(activeReactions.entrySet());
        for (Map.Entry<ResourceLocation, ActiveReaction> entry : activeSnapshot) {
            ReactionChamberRecipe recipe = recipesById.get(entry.getKey());
            ActiveReaction active = entry.getValue();
            if (!canAdvance(recipe)) {
                activeReactions.remove(recipe.getId());
                changed = true;
                continue;
            }
            if (!advanceReaction(recipe, active))
                continue;
            changed = true;
            if (!canAdvance(recipe))
                activeReactions.remove(recipe.getId());
        }

        for (ReactionChamberRecipe recipe : recipes) {
            if (activeReactions.containsKey(recipe.getId()) || !canAdvance(recipe))
                continue;
            ActiveReaction active = new ActiveReaction(0.0, nextReactionStartOrder++);
            activeReactions.put(recipe.getId(), active);
            if (advanceReaction(recipe, active))
                changed = true;
            else
                activeReactions.remove(recipe.getId());
        }

        changed |= activeReactions.keySet().removeIf(id -> {
            ReactionChamberRecipe recipe = recipesById.get(id);
            ActiveReaction active = activeReactions.get(id);
            return recipe == null || active == null || !canAdvance(recipe);
        });

        if (contentsChanged) {
            contentsChanged = false;
            onGasChanged();
        } else if (changed) {
            setChanged();
        }
    }

    private boolean canAdvance(ReactionChamberRecipe recipe) {
        return remainingInputExtent(recipe) > 0.0 && remainingOutputExtent(recipe) > 0.0 && hasOutputRoom(recipe);
    }

    private boolean hasOutputRoom(ReactionChamberRecipe recipe) {
        for (FluidStack product : recipe.getFluidOutputs()) {
            if (hasFluid(product))
                continue;
            boolean freeSlot = false;
            for (FluidStack gas : gasContents) {
                if (gas.isEmpty()) {
                    freeSlot = true;
                    break;
                }
            }
            if (!freeSlot)
                return false;
        }

        for (ItemStack product : recipe.getItemOutputs()) {
            if (product.isEmpty())
                continue;
            boolean room = false;
            for (int i = ITEM_OUTPUT_START; i < ITEM_SLOTS; i++) {
                ItemStack stack = itemInventory.getStackInSlot(i);
                if (stack.isEmpty()
                        || ItemStack.isSameItemSameComponents(stack, product)) {
                    room = true;
                    break;
                }
            }
            if (!room)
                return false;
        }
        return true;
    }

    private boolean hasFluid(FluidStack fluid) {
        for (FluidStack gas : gasContents) {
            if (GasThermal.sameGas(gas, fluid))
                return true;
        }
        return false;
    }

    private double remainingInputExtent(ReactionChamberRecipe recipe) {
        double remaining = Double.POSITIVE_INFINITY;
        boolean hasInput = false;
        for (ReactionChamberRecipe.ItemInput input : recipe.getItemInputs()) {
            hasInput = true;
            remaining = Math.min(remaining,
                    countItemInput(input.ingredient()) / (double) input.count());
        }
        for (ReactionChamberRecipe.FluidInput input : recipe.getFluidInputs()) {
            hasInput = true;
            remaining = Math.min(remaining,
                    getFluidAmount(input.fluid()) / (double) input.fluid().getAmount());
        }
        return hasInput ? Math.max(0.0, remaining) : 0.0;
    }

    private long netSpaceMb(ReactionChamberRecipe recipe) {
        long netItems = 0;
        for (ItemStack product : recipe.getItemOutputs())
            netItems += product.getCount();
        for (ReactionChamberRecipe.ItemInput input : recipe.getItemInputs())
            netItems -= input.count();
        long netSpaceMb = netItems * SOLID_VOLUME_MB_PER_ITEM;
        for (FluidStack product : recipe.getFluidOutputs()) {
            if (!isGas(product))
                netSpaceMb += product.getAmount();
        }
        for (ReactionChamberRecipe.FluidInput input : recipe.getFluidInputs()) {
            if (!isGas(input.fluid()))
                netSpaceMb -= input.fluid().getAmount();
        }
        return netSpaceMb;
    }

    private double netWeightedGasMb(ReactionChamberRecipe recipe) {
        double netGasWeightedMb = 0.0;
        for (FluidStack product : recipe.getFluidOutputs()) {
            if (isGas(product))
                netGasWeightedMb += GasThermal.effectiveAmountMb(product.getAmount(), heat.getKelvin());
        }
        for (ReactionChamberRecipe.FluidInput input : recipe.getFluidInputs()) {
            if (isGas(input.fluid()))
                netGasWeightedMb -= GasThermal.effectiveAmountMb(input.fluid().getAmount(),
                        getStoredGasKelvin(input.fluid()));
        }
        return netGasWeightedMb;
    }

    private double getStoredGasKelvin(FluidStack requirement) {
        for (FluidStack gas : gasContents) {
            if (matchesRecipeFluid(gas, requirement))
                return GasThermal.getTemperatureK(gas);
        }
        return heat.getKelvin();
    }

    private boolean lowersPressure(ReactionChamberRecipe recipe) {
        double headspace = Math.max(1L, getGasHeadspaceMb());
        return netWeightedGasMb(recipe) * headspace + getWeightedGasMb() * netSpaceMb(recipe) < 0.0;
    }

    private double remainingOutputExtent(ReactionChamberRecipe recipe) {
        long netSpaceMb = netSpaceMb(recipe);
        double limit = Double.POSITIVE_INFINITY;
        long capacity = getCapacityMb();
        if (netSpaceMb > 0L) {
            long freeMb = Math.max(0L, capacity - getSolidVolumeMb() - getTotalLiquidMb());
            limit = Math.min(limit, freeMb / (double) netSpaceMb);
        }
        if (lowersPressure(recipe))
            return limit;
        long headspace = getGasHeadspaceMb();
        double maxPressure = (double) getMaxPressure();
        double headroom = maxPressure * headspace - getWeightedGasMb();
        if (headroom < 0.0)
            return 0.0;
        double pressureSlope = netWeightedGasMb(recipe) + maxPressure * netSpaceMb;
        if (pressureSlope > 0.0)
            limit = Math.min(limit, headroom / pressureSlope);
        return limit;
    }

    private boolean advanceReaction(ReactionChamberRecipe recipe, ActiveReaction active) {
        double remaining = Math.min(remainingInputExtent(recipe), remainingOutputExtent(recipe));
        double rate = reactionRate(recipe);
        if (remaining <= 0.0 || rate <= 0.0)
            return false;
        double step = Math.min(rate, remaining);
        if (step <= 0.0)
            return false;
        boolean lowersPressure = lowersPressure(recipe);
        double oldExtent = active.extent;
        double newExtent = Math.min(oldExtent + step, oldExtent + remaining);
        for (int attempt = 0; attempt < 8 && newExtent > oldExtent; attempt++) {
            FluidStack[] gases = copyGasContents();
            ItemStack[] items = copyItemContents();
            boolean changedContent = false;
            boolean fits = true;

            for (ReactionChamberRecipe.FluidInput input : recipe.getFluidInputs()) {
                int delta = extentDelta(oldExtent, newExtent, input.fluid().getAmount());
                if (delta <= 0)
                    continue;
                if (!consumeGasAmount(gases, input.fluid(), delta)) {
                    fits = false;
                    break;
                }
                changedContent = true;
            }
            if (fits) {
                for (ReactionChamberRecipe.ItemInput input : recipe.getItemInputs()) {
                    int delta = extentDelta(oldExtent, newExtent, input.count());
                    if (delta <= 0)
                        continue;
                    if (!consumeItemAmount(items, input.ingredient(), delta)) {
                        fits = false;
                        break;
                    }
                    changedContent = true;
                }
            }

            int capacity = getCapacityMb();
            if (fits) {
                for (FluidStack product : recipe.getFluidOutputs()) {
                    int delta = extentDelta(oldExtent, newExtent, product.getAmount());
                    if (delta <= 0)
                        continue;
                    FluidStack addition = product.copy();
                    addition.setAmount(delta);
                    if (isGas(addition))
                        GasThermal.setTemperatureK(addition, heat.getKelvin());
                    if (!addGas(gases, addition)) {
                        fits = false;
                        break;
                    }
                    changedContent = true;
                }
            }
            if (fits) {
                for (ItemStack product : recipe.getItemOutputs()) {
                    int delta = extentDelta(oldExtent, newExtent, product.getCount());
                    if (delta <= 0)
                        continue;
                    ItemStack addition = product.copy();
                    addition.setCount(delta);
                    if (!addItemOutputs(items, addition)) {
                        fits = false;
                        break;
                    }
                    changedContent = true;
                }
            }
            if (fits) {
                long itemTotal = 0;
                for (ItemStack stack : items) {
                    if (!stack.isEmpty())
                        itemTotal += stack.getCount();
                }
                long solidMb = itemTotal * SOLID_VOLUME_MB_PER_ITEM;
                long liquidMb = 0;
                double weightedGasMb = 0.0;
                for (FluidStack gas : gases) {
                    if (gas.isEmpty())
                        continue;
                    if (isGas(gas))
                        weightedGasMb += GasThermal.effectiveAmountMb(gas);
                    else
                        liquidMb += gas.getAmount();
                }
                if (solidMb + liquidMb > capacity) {
                    fits = false;
                } else if (weightedGasMb > 0.0 && !lowersPressure) {
                    long headspace = capacity - solidMb - liquidMb;
                    if (headspace <= 0L || weightedGasMb > (double) getMaxPressure() * headspace)
                        fits = false;
                }
            }

            if (fits) {
                for (int i = 0; i < gasContents.length; i++)
                    gasContents[i] = gases[i];
                updatingItemSlots = true;
                try {
                    for (int i = 0; i < ITEM_SLOTS; i++)
                        itemInventory.setStackInSlot(i, items[i]);
                } finally {
                    updatingItemSlots = false;
                }
                active.extent = newExtent;
                double heatKj = ReactionThermodynamics.reactionHeatJ(recipe, newExtent - oldExtent) / 1000.0;
                if (heatKj != 0.0)
                    heat.addHeat(heatKj * CNPConfig.SERVER.reactionHeatPerKj.get());
                if (changedContent)
                    contentsChanged = true;
                return true;
            }
            newExtent = Math.nextDown(newExtent);
        }
        return false;
    }

    private static long amountAt(double extent, int amountPerBatch) {
        double value = extent * amountPerBatch;
        return (long) Math.floor(value + Math.max(1.0e-9, Math.abs(value) * 1.0e-12));
    }

    private static int extentDelta(double oldExtent, double newExtent, int amountPerBatch) {
        return (int) (amountAt(newExtent, amountPerBatch) - amountAt(oldExtent, amountPerBatch));
    }

    private double concentrationFactor(ReactionChamberRecipe recipe) {
        double factor = 1.0;
        for (ReactionChamberRecipe.ItemInput input : recipe.getItemInputs()) {
            double activity = countItemInput(input.ingredient()) / (double) input.count();
            factor = ReactionKinetics.multiplyConcentration(factor, activity, input.order());
        }
        for (ReactionChamberRecipe.FluidInput input : recipe.getFluidInputs()) {
            double activity = getFluidAmount(input.fluid()) / (double) input.fluid().getAmount();
            factor = ReactionKinetics.multiplyConcentration(factor, activity, input.order());
        }
        return factor;
    }

    private double reactionRate(ReactionChamberRecipe recipe) {
        double compression = gasCompressionFactor();
        double pressureFactor = ReactionKinetics.pressureFactor(recipe, compression);
        double rate = ReactionKinetics.rate(recipe, concentrationFactor(recipe),
                heat.getKelvin(), pressureFactor);
        return rate * ReactionThermodynamics.forwardFactor(recipe, gasContents, getGasHeadspaceMb(), heat.getKelvin());
    }

    private double gasCompressionFactor() {
        return getCapacityMb() / (double) Math.max(1L, getGasHeadspaceMb());
    }

    private long getFluidAmount(FluidStack requirement) {
        long available = 0;
        for (FluidStack gas : gasContents) {
            if (matchesRecipeFluid(gas, requirement))
                available += gas.getAmount();
        }
        return available;
    }

    private void refreshRates() {
        Map<ResourceLocation, ReactionChamberRecipe> recipesById = new HashMap<>();
        for (ReactionChamberRecipe recipe : ReactionChamberRecipes.getRecipes())
            recipesById.put(recipe.getId(), recipe);

        List<RateInfo> rates = new ArrayList<>();
        for (Map.Entry<ResourceLocation, ActiveReaction> entry : activeReactions.entrySet()) {
            ReactionChamberRecipe recipe = recipesById.get(entry.getKey());
            if (recipe == null)
                continue;
            double rate = reactionRate(recipe);
            if (rate <= 0.0)
                continue;
            long etaSeconds = estimateEtaSeconds(recipe, entry.getValue());
            rates.add(new RateInfo(recipe.getTranslationKey(), (float) rate, etaSeconds));
        }
        if (rates.equals(syncedRates))
            return;
        syncedRates = List.copyOf(rates);
        sendData();
    }

    private FluidStack[] copyGasContents() {
        FluidStack[] gases = new FluidStack[gasContents.length];
        for (int i = 0; i < gasContents.length; i++)
            gases[i] = gasContents[i].isEmpty() ? FluidStack.EMPTY : gasContents[i].copy();
        return gases;
    }

    private ItemStack[] copyItemContents() {
        ItemStack[] items = new ItemStack[ITEM_SLOTS];
        for (int i = 0; i < ITEM_SLOTS; i++) {
            ItemStack stack = itemInventory.getStackInSlot(i);
            items[i] = stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
        }
        return items;
    }

    private long countItemInput(Ingredient ingredient) {
        long count = 0;
        for (int i = 0; i < ITEM_INPUT_SLOTS; i++) {
            ItemStack stack = itemInventory.getStackInSlot(i);
            if (!stack.isEmpty() && ingredient.test(stack))
                count += stack.getCount();
        }
        return count;
    }

    public List<ItemStack> getMergedSolids() {
        List<ItemStack> merged = new ArrayList<>();
        for (int i = 0; i < ITEM_SLOTS; i++) {
            ItemStack stack = itemInventory.getStackInSlot(i);
            if (stack.isEmpty())
                continue;
            boolean combined = false;
            for (ItemStack existing : merged) {
                if (ItemStack.isSameItemSameComponents(existing, stack)) {
                    existing.setCount(existing.getCount() + stack.getCount());
                    combined = true;
                    break;
                }
            }
            if (!combined)
                merged.add(stack.copy());
        }
        return merged;
    }

    private static boolean consumeGasAmount(FluidStack[] gases, FluidStack requirement, int amount) {
        int remaining = amount;
        for (int i = 0; i < gases.length && remaining > 0; i++) {
            if (!matchesRecipeFluid(gases[i], requirement))
                continue;
            int take = Math.min(remaining, gases[i].getAmount());
            gases[i].shrink(take);
            if (gases[i].isEmpty())
                gases[i] = FluidStack.EMPTY;
            remaining -= take;
        }
        return remaining == 0;
    }

    private static boolean consumeItemAmount(ItemStack[] items, Ingredient ingredient, int amount) {
        int remaining = amount;
        for (int i = 0; i < ITEM_INPUT_SLOTS && remaining > 0; i++) {
            ItemStack stack = items[i];
            if (stack.isEmpty() || !ingredient.test(stack))
                continue;
            int take = Math.min(remaining, stack.getCount());
            stack.shrink(take);
            if (stack.isEmpty())
                items[i] = ItemStack.EMPTY;
            remaining -= take;
        }
        return remaining == 0;
    }

    private static boolean addItemOutputs(ItemStack[] items, ItemStack product) {
        int remaining = product.getCount();
        for (int i = ITEM_OUTPUT_START; i < ITEM_SLOTS && remaining > 0; i++) {
            ItemStack stack = items[i];
            if (stack.isEmpty() || !ItemStack.isSameItemSameComponents(stack, product))
                continue;
            stack.grow(remaining);
            remaining = 0;
            break;
        }
        for (int i = ITEM_OUTPUT_START; i < ITEM_SLOTS && remaining > 0; i++) {
            if (!items[i].isEmpty())
                continue;
            ItemStack placed = product.copy();
            placed.setCount(remaining);
            items[i] = placed;
            remaining = 0;
        }
        return remaining == 0;
    }

    private long estimateEtaSeconds(ReactionChamberRecipe recipe, ActiveReaction active) {
        double remaining = Math.min(remainingInputExtent(recipe), remainingOutputExtent(recipe));
        double rate = reactionRate(recipe);
        if (remaining <= 0.0 || rate <= 0.0)
            return 1L;
        double seconds = remaining / rate / 20.0;
        if (!Double.isFinite(seconds) || seconds >= Long.MAX_VALUE)
            return Long.MAX_VALUE;
        return Math.max(1L, (long) Math.ceil(seconds));
    }

    private boolean addGas(FluidStack[] gases, FluidStack product) {
        int target = -1;
        for (int i = 0; i < gases.length; i++) {
            if (GasThermal.sameGas(gases[i], product)) {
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
            grow(gases[target], product, product.getAmount());
        }
        return true;
    }

    private static void grow(FluidStack stored, FluidStack added, int amount) {
        if (isGas(stored))
            GasThermal.mergeGas(stored, added, amount);
        else
            stored.grow(amount);
    }

    private void trimToCapacity() {
        int capacity = getCapacityMb();
        long solidMb = getSolidVolumeMb();
        long allowedLiquidMb = Math.max(0L, capacity - solidMb);
        long excess = getTotalLiquidMb() - allowedLiquidMb;
        for (int i = gasContents.length - 1; i >= 0 && excess > 0; i--) {
            FluidStack fluid = gasContents[i];
            if (fluid.isEmpty() || isGas(fluid))
                continue;
            int removed = (int) Math.min(fluid.getAmount(), excess);
            fluid.shrink(removed);
            excess -= removed;
            if (fluid.isEmpty())
                gasContents[i] = FluidStack.EMPTY;
        }
    }

    private int fillGas(FluidStack resource, FluidAction action) {
        if (resource.isEmpty())
            return 0;

        int target = -1;
        for (int i = 0; i < gasContents.length; i++) {
            if (GasThermal.sameGas(gasContents[i], resource)) {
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

        int filled;
        if (isGas(resource)) {
            long headspace = getGasHeadspaceMb();
            if (headspace <= 0L)
                return 0;
            double room = (double) getMaxPressure() * headspace - getWeightedGasMb();
            room /= GasThermal.expansion(resource);
            if (room <= 0.0)
                return 0;
            filled = (int) Math.min(resource.getAmount(), Math.floor(room + 1.0e-6));
        } else {
            double space = (double) getFluidCapacityMb() - getTotalLiquidMb();
            double weightedGasMb = getWeightedGasMb();
            if (weightedGasMb > 0.0)
                space = Math.min(space, Math.floor(getGasHeadspaceMb() - weightedGasMb / (double) getMaxPressure() + 1.0e-9));
            if (space <= 0.0)
                return 0;
            filled = (int) Math.min(resource.getAmount(), space);
        }
        if (filled <= 0)
            return 0;

        if (action.execute()) {
            if (gasContents[target].isEmpty()) {
                FluidStack copy = resource.copy();
                copy.setAmount(filled);
                gasContents[target] = copy;
            } else {
                grow(gasContents[target], resource, filled);
            }
            heat.receiveFluid(resource, filled);
            onGasChanged();
        }
        return filled;
    }

    private FluidStack drainGas(FluidStack resource, FluidAction action) {
        if (resource.isEmpty())
            return FluidStack.EMPTY;
        for (int i = 0; i < gasContents.length; i++) {
            if (!GasThermal.sameGas(gasContents[i], resource))
                continue;
            int drained = Math.min(resource.getAmount(), gasContents[i].getAmount());
            if (drained <= 0)
                return FluidStack.EMPTY;
            FluidStack result = gasContents[i].copy();
            result.setAmount(drained);
            if (!isGas(result))
                GasThermal.setTemperatureK(result, heat.getKelvin());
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
            if (!isGas(result))
                GasThermal.setTemperatureK(result, heat.getKelvin());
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
        if (level != null && !isController()
                && level.getBlockEntity(controller) instanceof ReactionChamberBlockEntity chamber)
            chamber.heat.joinBlock(heat.getKelvin());
        setChanged();
        sendData();
    }

    @Override
    public void removeController(boolean keepContents) {
        if (level == null || level.isClientSide)
            return;
        updateConnectivity = true;
        heat.setKelvin(getHeat().getKelvin());
        heat.setBlocks(1);
        controller = null;
        width = 1;
        height = 1;
        activeReactions.clear();
        syncedRates = List.of();
        nextReactionStartOrder = 0;
        contentsChanged = false;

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
            heat.setBlocks(width * width * height);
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
                    if (GasThermal.sameGas(gasContents[j], stack)) {
                        grow(gasContents[j], stack, amount);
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

            heat.read(compound, width * width * height);
            if (clientPacket)
                burst.readClient(compound);
            readItems(compound, registries);
            readReactionProgress(compound);
            syncedRates = readRates(compound);
            trimToCapacity();
        } else {
            activeReactions.clear();
            syncedRates = List.of();
            nextReactionStartOrder = 0;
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
            heat.write(compound);
            if (clientPacket)
                burst.writeClient(compound);
            compound.putInt("GasFormat", GAS_FORMAT);
            compound.putInt("SolidsFormat", SOLIDS_FORMAT);
            writeSolidItems(compound, registries);
            writeReactionProgress(compound);

            ListTag rateList = new ListTag();
            for (RateInfo info : syncedRates) {
                CompoundTag rateTag = new CompoundTag();
                rateTag.putString("Name", info.recipeKey());
                rateTag.putFloat("Rate", info.rate());
                rateTag.putLong("Eta", info.etaSeconds());
                rateList.add(rateTag);
            }
            compound.put("SyncedRates", rateList);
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

    private record RateInfo(String recipeKey, float rate, long etaSeconds) {
        Component name() {
            return Component.translatable(recipeKey);
        }
    }

    private record StoredReaction(ResourceLocation id, double extent, long startOrder) {
    }

    private void writeSolidItems(CompoundTag compound, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (int i = 0; i < ITEM_SLOTS; i++) {
            ItemStack stack = itemInventory.getStackInSlot(i);
            if (stack.isEmpty())
                continue;
            CompoundTag entry = new CompoundTag();
            entry.putInt("Slot", i);
            entry.putInt("Count", stack.getCount());
            ItemStack single = stack.copy();
            single.setCount(1);
            entry.put("Stack", single.save(registries, new CompoundTag()));
            list.add(entry);
        }
        compound.put("SolidItems", list);
    }

    private void readItems(CompoundTag compound, HolderLookup.Provider registries) {
        updatingItemSlots = true;
        try {
            int format = compound.getInt("SolidsFormat");
            for (int i = 0; i < ITEM_SLOTS; i++)
                itemInventory.setStackInSlot(i, ItemStack.EMPTY);
            if (format >= SOLIDS_FORMAT) {
                ListTag list = compound.getList("SolidItems", Tag.TAG_COMPOUND);
                for (int i = 0; i < list.size(); i++) {
                    CompoundTag entry = list.getCompound(i);
                    int slot = entry.getInt("Slot");
                    int count = entry.getInt("Count");
                    if (slot < 0 || slot >= ITEM_SLOTS || count <= 0)
                        continue;
                    ItemStack stack = ItemStack.parseOptional(registries, entry.getCompound("Stack"));
                    if (stack.isEmpty())
                        continue;
                    stack.setCount(count);
                    itemInventory.setStackInSlot(slot, stack);
                }
                return;
            }
            CompoundTag itemsTag = compound.getCompound("Items");
            if (format < LEGACY_SOLIDS_FORMAT) {
                if (itemsTag.contains("Items", Tag.TAG_LIST)) {
                    ItemStackHandler legacy = new ItemStackHandler(2);
                    legacy.deserializeNBT(registries, itemsTag);
                    itemInventory.setStackInSlot(0, legacy.getStackInSlot(0));
                    itemInventory.setStackInSlot(ITEM_OUTPUT_START, legacy.getStackInSlot(1));
                }
                return;
            }
            if (format < LEGACY_SOLIDS_FORMAT_3) {
                if (itemsTag.contains("Items", Tag.TAG_LIST)) {
                    ItemStackHandler legacy = new ItemStackHandler(LEGACY_SOLIDS_SLOTS);
                    legacy.deserializeNBT(registries, itemsTag);
                    for (int i = 0; i < LEGACY_SOLIDS_INPUT_SLOTS; i++)
                        itemInventory.setStackInSlot(i, legacy.getStackInSlot(i));
                    for (int i = 0; i < LEGACY_SOLIDS_SLOTS - LEGACY_SOLIDS_INPUT_SLOTS; i++)
                        itemInventory.setStackInSlot(ITEM_OUTPUT_START + i,
                                legacy.getStackInSlot(LEGACY_SOLIDS_INPUT_SLOTS + i));
                }
                return;
            }
            if (itemsTag.contains("Items", Tag.TAG_LIST)) {
                ItemStackHandler legacy = new ItemStackHandler(ITEM_SLOTS);
                legacy.deserializeNBT(registries, itemsTag);
                for (int i = 0; i < ITEM_SLOTS; i++)
                    itemInventory.setStackInSlot(i, legacy.getStackInSlot(i));
            }
        } finally {
            updatingItemSlots = false;
        }
    }

    private static final class ActiveReaction {
        private double extent;
        private final long startOrder;

        private ActiveReaction(double extent, long startOrder) {
            this.extent = extent;
            this.startOrder = startOrder;
        }
    }

    private void readReactionProgress(CompoundTag compound) {
        activeReactions.clear();
        ListTag progressList = compound.getList("ReactionProgress", Tag.TAG_COMPOUND);
        List<StoredReaction> loaded = new ArrayList<>();
        for (int i = 0; i < progressList.size(); i++) {
            CompoundTag progressTag = progressList.getCompound(i);
            ResourceLocation id = ResourceLocation.tryParse(progressTag.getString("Id"));
            if (id == null)
                continue;
            if (!progressTag.contains("Extent", Tag.TAG_DOUBLE))
                continue;
            double extent = progressTag.getDouble("Extent");
            if (!Double.isFinite(extent) || extent < 0.0)
                continue;
            loaded.add(new StoredReaction(id, extent, progressTag.getLong("Start")));
        }
        loaded.sort(Comparator.comparingLong(StoredReaction::startOrder));
        long nextStartOrder = compound.getLong("NextReactionStartOrder");
        for (StoredReaction reaction : loaded) {
            if (activeReactions.containsKey(reaction.id()))
                continue;
            activeReactions.put(reaction.id(), new ActiveReaction(reaction.extent(), reaction.startOrder()));
            nextStartOrder = Math.max(nextStartOrder, reaction.startOrder() + 1);
        }
        nextReactionStartOrder = nextStartOrder;
    }

    private void writeReactionProgress(CompoundTag compound) {
        ListTag progressList = new ListTag();
        for (Map.Entry<ResourceLocation, ActiveReaction> entry : activeReactions.entrySet()) {
            CompoundTag progressTag = new CompoundTag();
            progressTag.putString("Id", entry.getKey().toString());
            progressTag.putDouble("Extent", entry.getValue().extent);
            progressTag.putLong("Start", entry.getValue().startOrder);
            progressList.add(progressTag);
        }
        compound.put("ReactionProgress", progressList);
        compound.putLong("NextReactionStartOrder", nextReactionStartOrder);
    }

    private static List<RateInfo> readRates(CompoundTag compound) {
        ListTag rateList = compound.getList("SyncedRates", Tag.TAG_COMPOUND);
        if (rateList.isEmpty())
            return List.of();
        List<RateInfo> rates = new ArrayList<>(rateList.size());
        for (int i = 0; i < rateList.size(); i++) {
            CompoundTag rateTag = rateList.getCompound(i);
            String name = rateTag.getString("Name");
            if (name.isEmpty())
                continue;
            rates.add(new RateInfo(name, rateTag.getFloat("Rate"), rateTag.getLong("Eta")));
        }
        return List.copyOf(rates);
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
            return getFluidCapacityMb();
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
