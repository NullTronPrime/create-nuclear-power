package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import com.simibubi.create.content.fluids.FluidPropagator;
import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.foundation.fluid.SmartFluidTank;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class ReactionChamberBlockEntity extends FluidTankBlockEntity {

    private static final int MAX_TANK_SIZE = 5;
    private static final int MAX_TANK_HEIGHT = 5;
    private static final int MAX_GAS_TYPES = 8;

    private final List<GasStack> gasContents = new ArrayList<>();
    private float internalPressure;
    private float totalVolumeDm3;

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntityTypes.REACTION_CHAMBER.get(),
                (be, context) -> {
                    if (be.isController())
                        return be.getTankInventory();
                    FluidTankBlockEntity controller = be.getControllerBE();
                    if (controller != null)
                        return controller.getTankInventory();
                    return new FluidTank(0);
                }
        );
    }

    public ReactionChamberBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public ReactionChamberBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntityTypes.REACTION_CHAMBER.get(), pos, state);
    }

    @Override
    public int getMaxWidth() {
        return MAX_TANK_SIZE;
    }

    @Override
    public int getMaxLength(Direction.Axis axis, int w) {
        if (axis == Direction.Axis.Y)
            return MAX_TANK_HEIGHT;
        return getMaxWidth();
    }

    public ReactionChamberBlockEntity getControllerChamber() {
        return (ReactionChamberBlockEntity) getControllerBE();
    }

    public List<GasStack> getGasContents() {
        if (!isController()) {
            ReactionChamberBlockEntity controller = getControllerChamber();
            return controller != null ? controller.gasContents : this.gasContents;
        }
        return gasContents;
    }

    public float getInternalPressure() {
        if (!isController()) {
            ReactionChamberBlockEntity controller = getControllerChamber();
            return controller != null ? controller.internalPressure : 0;
        }
        return internalPressure;
    }

    public float getTotalVolumeDm3() {
        if (!isController()) {
            ReactionChamberBlockEntity controller = getControllerChamber();
            return controller != null ? controller.totalVolumeDm3 : 0;
        }
        return totalVolumeDm3;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide || !isController())
            return;

        recalculateVolume();
        recalculatePressure();

        for (Iterator<GasStack> it = gasContents.iterator(); it.hasNext(); ) {
            GasStack gas = it.next();
            if (gas.amount <= 0) {
                it.remove();
            }
        }

        if (gasContents.isEmpty() && !tankInventory.getFluid().isEmpty()) {
            tankInventory.setFluid(FluidStack.EMPTY);
        }
        if (!gasContents.isEmpty() && tankInventory.getFluid().isEmpty()) {
            tankInventory.setFluid(getFirstGasFluid());
        }
    }

    private void recalculateVolume() {
        totalVolumeDm3 = getTotalTankSize() * 1000;
    }

    private void recalculatePressure() {
        int totalMolecules = 0;
        for (GasStack gas : gasContents) {
            totalMolecules += gas.amount;
        }
        if (totalVolumeDm3 <= 0) {
            internalPressure = 0;
            return;
        }
        internalPressure = (float) totalMolecules / totalVolumeDm3;
    }

    @Override
    protected SmartFluidTank createInventory() {
        return new ReactionChamberTank();
    }

    private class ReactionChamberTank extends SmartFluidTank {
        ReactionChamberTank() {
            super(Integer.MAX_VALUE, ReactionChamberBlockEntity.this::onFluidStackChanged);
        }

        private ReactionChamberBlockEntity chamber() {
            return ReactionChamberBlockEntity.this;
        }

        private ReactionChamberBlockEntity ctrl() {
            return chamber().isController() ? chamber() : chamber().getControllerChamber();
        }

        @Override
        public boolean isFluidValid(FluidStack stack) {
            return !stack.isEmpty() && stack.getFluid().builtInRegistryHolder().is(ModFluidTags.GASES);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !isFluidValid(resource))
                return 0;
            ReactionChamberBlockEntity c = ctrl();
            if (c == null)
                return super.fill(resource, action);
            if (action.simulate())
                return resource.getAmount();
            int filled = c.addGas(resource);
            super.setFluid(getFirstGasFluid());
            return filled;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty())
                return FluidStack.EMPTY;
            ReactionChamberBlockEntity c = ctrl();
            if (c == null)
                return super.drain(resource, action);
            return c.removeGas(resource, resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (maxDrain <= 0)
                return FluidStack.EMPTY;
            ReactionChamberBlockEntity c = ctrl();
            if (c == null)
                return super.drain(maxDrain, action);
            return c.drainFirstGas(maxDrain, action);
        }

        @Override
        public FluidStack getFluid() {
            ReactionChamberBlockEntity c = ctrl();
            if (c == null || c.gasContents == null)
                return super.getFluid();
            return c.getFirstGasFluid();
        }

        @Override
        public int getFluidAmount() {
            ReactionChamberBlockEntity c = ctrl();
            if (c == null || c.gasContents == null)
                return super.getFluidAmount();
            return c.getTotalGasMb();
        }

        @Override
        public int getCapacity() {
            return Integer.MAX_VALUE;
        }
    }

    public FluidStack getFirstGasFluid() {
        if (gasContents.isEmpty())
            return FluidStack.EMPTY;
        GasStack first = gasContents.get(0);
        FluidStack result = first.fluid.copy();
        result.setAmount(first.amount * 1000);
        return result;
    }

    public int getTotalGasMb() {
        int total = 0;
        for (GasStack gas : gasContents) {
            total += gas.amount * 1000;
        }
        return total;
    }

    public int addGas(FluidStack fluid) {
        if (fluid.isEmpty() || !fluid.getFluid().builtInRegistryHolder().is(ModFluidTags.GASES))
            return 0;

        if (!isController()) {
            ReactionChamberBlockEntity controller = getControllerChamber();
            if (controller == null) return 0;
            return controller.addGas(fluid);
        }

        int dm3 = fluid.getAmount() / 1000;
        if (dm3 <= 0) dm3 = 1;

        for (GasStack gas : gasContents) {
            if (FluidStack.isSameFluidSameComponents(gas.fluid, fluid)) {
                gas.amount += dm3;
                onGasChanged();
                return dm3 * 1000;
            }
        }

        if (gasContents.size() >= MAX_GAS_TYPES)
            return 0;

        GasStack newGas = new GasStack();
        newGas.fluid = fluid.copy();
        newGas.amount = dm3;
        gasContents.add(newGas);
        onGasChanged();
        return dm3 * 1000;
    }

    public FluidStack removeGas(FluidStack fluid, int maxAmount, IFluidHandler.FluidAction action) {
        if (!isController()) {
            ReactionChamberBlockEntity controller = getControllerChamber();
            if (controller == null) return FluidStack.EMPTY;
            return controller.removeGas(fluid, maxAmount, action);
        }

        for (GasStack gas : gasContents) {
            if (FluidStack.isSameFluidSameComponents(gas.fluid, fluid)) {
                int removeDm3 = Math.min(gas.amount, maxAmount / 1000);
                if (removeDm3 <= 0) return FluidStack.EMPTY;

                FluidStack result = gas.fluid.copy();
                result.setAmount(removeDm3 * 1000);

                if (action.execute()) {
                    gas.amount -= removeDm3;
                    onGasChanged();
                }
                return result;
            }
        }
        return FluidStack.EMPTY;
    }

    public FluidStack drainFirstGas(int maxAmount, IFluidHandler.FluidAction action) {
        if (!isController()) {
            ReactionChamberBlockEntity controller = getControllerChamber();
            if (controller == null) return FluidStack.EMPTY;
            return controller.drainFirstGas(maxAmount, action);
        }

        if (gasContents.isEmpty())
            return FluidStack.EMPTY;

        GasStack first = gasContents.get(0);
        int removeDm3 = Math.min(first.amount, maxAmount / 1000);
        if (removeDm3 <= 0) return FluidStack.EMPTY;

        FluidStack result = first.fluid.copy();
        result.setAmount(removeDm3 * 1000);

        if (action.execute()) {
            first.amount -= removeDm3;
            onGasChanged();
        }
        return result;
    }

    private void onGasChanged() {
        setChanged();
        notifyAdjacentPipes();
    }

    private void notifyAdjacentPipes() {
        if (level != null && !level.isClientSide) {
            for (Direction side : Direction.values()) {
                BlockPos adjacent = worldPosition.relative(side);
                BlockState adjacentState = level.getBlockState(adjacent);
                FluidPropagator.propagateChangedPipe(level, adjacent, adjacentState);
            }
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        ReactionChamberBlockEntity controller = getControllerChamber();
        if (controller == null)
            return false;

        tooltip.add(Component.empty());
        tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber").withStyle(ChatFormatting.WHITE));

        if (controller.gasContents.isEmpty()) {
            tooltip.add(Component.translatable("create_nuclear_power.reaction_chamber.empty").withStyle(ChatFormatting.GRAY));
        } else {
            tooltip.add(Component.literal("Pressure: " + String.format("%.1f", controller.internalPressure) + " kPa")
                    .withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.literal("Volume: " + (int) controller.totalVolumeDm3 + " dm\u00B3")
                    .withStyle(ChatFormatting.GRAY));
            for (GasStack gas : controller.gasContents) {
                String name = gas.fluid.getHoverName().getString();
                tooltip.add(Component.literal("  " + name + ": " + gas.amount + " dm\u00B3")
                        .withStyle(ChatFormatting.AQUA));
            }
        }

        return true;
    }

    @Override
    protected void onFluidStackChanged(FluidStack newFluidStack) {
        super.onFluidStackChanged(newFluidStack);
    }

    @Override
    public void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(compound, registries, clientPacket);
        if (compound.contains("GasContents")) {
            gasContents.clear();
            ListTag list = compound.getList("GasContents", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag tag = list.getCompound(i);
                GasStack gas = new GasStack();
                gas.fluid = FluidStack.parseOptional(registries, tag.getCompound("Fluid"));
                gas.amount = tag.getInt("Amount");
                if (gas.fluid != null && !gas.fluid.isEmpty() && gas.amount > 0) {
                    gasContents.add(gas);
                }
            }
        }
        internalPressure = compound.getFloat("InternalPressure");
        totalVolumeDm3 = compound.getFloat("TotalVolume");
    }

    @Override
    public void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(compound, registries, clientPacket);
        if (isController()) {
            ListTag list = new ListTag();
            for (GasStack gas : gasContents) {
                CompoundTag tag = new CompoundTag();
                tag.put("Fluid", gas.fluid.saveOptional(registries));
                tag.putInt("Amount", gas.amount);
                list.add(tag);
            }
            compound.put("GasContents", list);
            compound.putFloat("InternalPressure", internalPressure);
            compound.putFloat("TotalVolume", totalVolumeDm3);
        }
    }

    @Override
    public void setWindows(boolean window) {
        this.window = window;
        for (int yOffset = 0; yOffset < height; yOffset++) {
            for (int xOffset = 0; xOffset < width; xOffset++) {
                for (int zOffset = 0; zOffset < width; zOffset++) {
                    BlockPos pos = this.worldPosition.offset(xOffset, yOffset, zOffset);
                    BlockState blockState = level.getBlockState(pos);
                    if (!FluidTankBlock.isTank(blockState))
                        continue;

                    FluidTankBlock.Shape shape = FluidTankBlock.Shape.PLAIN;
                    if (window && width > 1) {
                        int perSide = Math.round(width / 3f) + Math.round((width % 3) / 2f);
                        int start = (width - perSide) / 2;
                        boolean onNorth = zOffset == 0 && xOffset >= start && xOffset < start + perSide;
                        boolean onSouth = zOffset == width - 1 && xOffset >= start && xOffset < start + perSide;
                        boolean onWest = xOffset == 0 && zOffset >= start && zOffset < start + perSide;
                        boolean onEast = xOffset == width - 1 && zOffset >= start && zOffset < start + perSide;
                        if (onNorth || onSouth || onWest || onEast)
                            shape = FluidTankBlock.Shape.WINDOW;
                    }

                    level.setBlock(pos, blockState.setValue(FluidTankBlock.SHAPE, shape),
                            Block.UPDATE_CLIENTS | Block.UPDATE_INVISIBLE | Block.UPDATE_KNOWN_SHAPE);
                    level.getChunkSource().getLightEngine().checkBlock(pos);
                }
            }
        }
        sendData();
    }

    public static class GasStack {
        public FluidStack fluid = FluidStack.EMPTY;
        public int amount;
    }
}