package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.gas.GasPressure;
import com.nulltronprime.createnuclearpower.gas.GasPressureHandler;
import com.nulltronprime.createnuclearpower.gas.GasThermal;
import com.nulltronprime.createnuclearpower.gas.VesselBurst;
import com.nulltronprime.createnuclearpower.gas.FluidThermal;
import com.nulltronprime.createnuclearpower.phase.PhaseTable;
import com.nulltronprime.createnuclearpower.heat.HeatVessel;
import com.nulltronprime.createnuclearpower.heat.VesselHeat;
import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlock.Shape;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.foundation.fluid.SmartFluidTank;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.IFluidTank;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import com.simibubi.create.content.fluids.FluidPropagator;
import java.util.List;

public class GasTankBlockEntity extends FluidTankBlockEntity implements HeatVessel {

    public static final float GAS_TANK_MAX_PRESSURE = 6.0f;

    private static double joiningKelvin = VesselHeat.AMBIENT_K;

    protected GasPressureHandler gasHandler;
    private final VesselHeat heat = createHeat();
    private final VesselBurst burst = new VesselBurst(this::sendData);

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntityTypes.GAS_TANK.get(),
                (be, context) -> {
                    if (be.isController()) {
                        if (be.boiler.isActive())
                            return be.boiler.createHandler();
                        return be.getTankInventory();
                    }
                    FluidTankBlockEntity controller = be.getControllerBE();
                    if (controller != null) {
                        if (controller.boiler.isActive())
                            return controller.boiler.createHandler();
                        return controller.getTankInventory();
                    }
                    return new FluidTank(0);
                }
        );
    }

    private static final int MAX_TANK_SIZE = 9;
    private static final int MAX_TANK_HEIGHT = 50;
    private boolean updatingTank;

    public GasTankBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        gasHandler = new GasPressureHandler(GAS_TANK_MAX_PRESSURE);
    }

    public GasTankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntityTypes.GAS_TANK.get(), pos, state);
        gasHandler = new GasPressureHandler(GAS_TANK_MAX_PRESSURE);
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

    public GasPressureHandler getGasHandler() {
        if (!isController()) {
            GasTankBlockEntity controller = (GasTankBlockEntity) getControllerBE();
            return controller != null ? controller.gasHandler : gasHandler;
        }
        return gasHandler;
    }

    protected VesselHeat createHeat() {
        return new VesselHeat(this::onHeatChanged, this::getContentsCapacity,
                this::getThermalConductivityFactor);
    }

    private void onHeatChanged() {
        gasHandler.setExpansion(GasThermal.expansion(tankInventory.getFluid()));
        if (level != null && !level.isClientSide)
            level.blockEntityChanged(worldPosition);
    }

    @Override
    public VesselHeat getHeat() {
        return getControllerBE() instanceof GasTankBlockEntity tank ? tank.heat : heat;
    }

    private double getContentsCapacity() {
        return VesselHeat.capacityOf(tankInventory.getFluid());
    }

    private double getThermalConductivityFactor() {
        double wall = Math.max(1, getTotalTankSize()) * VesselHeat.CAPACITY_PER_BLOCK;
        FluidStack fluid = tankInventory.getFluid();
        double capacity = VesselHeat.capacityOf(fluid);
        if (capacity <= 0.0)
            return 1.0;
        return (wall + capacity * FluidThermal.relativeThermalConductivity(fluid)) / (wall + capacity);
    }

    public void shareHeat() {
        if (level.isClientSide || !isController())
            return;
        for (BlockPos pos : BlockPos.betweenClosed(worldPosition,
                worldPosition.offset(width - 1, height - 1, width - 1))) {
            if (level.getBlockEntity(pos) instanceof GasTankBlockEntity part
                    && worldPosition.equals(part.getController()))
                part.heat.setKelvin(heat.getKelvin());
        }
    }

    @Override
    public void setController(BlockPos pos) {
        boolean joins = !level.isClientSide && !pos.equals(controller) && !pos.equals(worldPosition);
        super.setController(pos);
        if (joins && level.getBlockEntity(pos) instanceof GasTankBlockEntity tank)
            tank.heat.joinBlock(heat.getKelvin());
    }

    @Override
    public void removeController(boolean keepFluids) {
        if (!level.isClientSide) {
            heat.setKelvin(getHeat().getKelvin());
            heat.setBlocks(1);
        }
        super.removeController(keepFluids);
    }

    @Override
    public void notifyMultiUpdated() {
        if (isController())
            heat.setBlocks(getTotalTankSize());
        super.notifyMultiUpdated();
    }

    @Override
    public IFluidTank getTank(int tank) {
        joiningKelvin = heat.getKelvin();
        return new JoiningTank();
    }

    public boolean isBurstWarning() {
        return getControllerBE() instanceof GasTankBlockEntity tank && tank.burst.isWarning();
    }

    public boolean isHoldingGas() {
        return getGasHandler().isHoldingGas();
    }

    public boolean hasWindow() {
        return window;
    }

    @Override
    public void tick() {
        super.tick();
        if (!isController()) {
            burst.reset();
            return;
        }
        if (level.isClientSide) {
            burst.tickEffects(level, worldPosition, width, height);
            return;
        }
        if (burst.tick(level, worldPosition, gasHandler.getPressure(), gasHandler.getMaxPressure()))
            burst();
        if (!isRemoved() && isController()) {
            heat.lookForBurners(level, worldPosition, width, height);
            if (heat.tick(level.getGameTime(), worldPosition, width, height, tankInventory.getFluid()))
                sendData();
            updatePhaseAndTemperature();
        }
    }

    private void updatePhaseAndTemperature() {
        FluidStack held = tankInventory.getFluid();
        if (held.isEmpty())
            return;
        boolean gas = ModFluidTags.isGas(held);
        if (!gas)
            GasThermal.setTemperatureK(held, heat.getKelvin());
        double temperature = gas ? GasThermal.getTemperatureK(held) : heat.getKelvin();
        if (!gas) {
            var freeze = PhaseTable.freezing(held, temperature);
            if (freeze.isPresent() && held.getAmount() >= 1000) {
                int items = held.getAmount() / 1000;
                Block.popResource(level, worldPosition, new ItemStack(freeze.get().solid(), items));
                held.shrink(items * 1000);
                tankInventory.setFluid(held.isEmpty() ? FluidStack.EMPTY : held);
                updateGasState();
                if (held.isEmpty())
                    return;
            }
        }
        double pressure = gas ? getGasHandler().getPressure() : 0.0;
        var target = PhaseTable.transition(held, temperature, pressure);
        if (target.isEmpty() || target.get() == held.getFluid())
            return;
        boolean targetGas = ModFluidTags.isGas(target.get());
        if (gas && !targetGas
                && held.getAmount() > getTotalTankSize() * FluidTankBlockEntity.getCapacityMultiplier())
            return;
        tankInventory.setFluid(GasThermal.withTemperature(
                new FluidStack(target.get(), held.getAmount()), temperature));
        updateGasState();
    }

    private void burst() {
        int gasMb = gasHandler.getGasAmountMb();
        tankInventory.setFluid(FluidStack.EMPTY);
        burst.reset();
        onFluidStackChanged(FluidStack.EMPTY);
        VesselBurst.explode(level, worldPosition, width, height, gasMb);
    }

    @Override
    public void applyFluidTankSize(int blocks) {
        FluidStack existing = tankInventory.getFluid().copy();
        boolean wasGas = getGasHandler().isHoldingGas() ||
                ModFluidTags.isGas(existing);
        if (wasGas) {
            tankInventory = createGasTank();
            if (!existing.isEmpty())
                tankInventory.setFluid(existing);
        } else {
            super.applyFluidTankSize(blocks);
        }
        updateGasState();
    }

    public void updateGasState() {
        if (updatingTank) return;
        updatingTank = true;
        try {
            FluidStack fluid = tankInventory.getFluid();
            GasPressureHandler gh = this.gasHandler;
            boolean wasHolding = gh.isHoldingGas();
            gh.updateGasState(fluid);
            boolean nowHolding = gh.isHoldingGas();
            int blocks = getTotalTankSize();

            if (nowHolding) {
                gh.setGasAmount(fluid.getAmount(), blocks);
                if (tankInventory.getCapacity() < Integer.MAX_VALUE) {
                    FluidStack held = fluid.copy();
                    tankInventory = createGasTank();
                    if (!held.isEmpty())
                        tankInventory.setFluid(held);
                }
            } else if (wasHolding) {
                if (blocks > 0) {
                    FluidStack preserve = tankInventory.getFluid().copy();
                    tankInventory = createInventory();
                    tankInventory.setCapacity(blocks * FluidTankBlockEntity.getCapacityMultiplier());
                    if (!preserve.isEmpty()) {
                        int cap = tankInventory.getCapacity();
                        if (preserve.getAmount() > cap)
                            preserve.setAmount(cap);
                        tankInventory.setFluid(preserve);
                    }
                }
            }
        } finally {
            updatingTank = false;
        }
    }

    @Override
    protected SmartFluidTank createInventory() {
        return new SmartFluidTank(getCapacityMultiplier(), this::onFluidStackChanged) {
            @Override
            public int fill(FluidStack resource, FluidAction action) {
                return receiveHeat(resource, super.fill(resource, action), action);
            }

            @Override
            public FluidStack drain(int maxDrain, FluidAction action) {
                syncLiquidTemperature();
                return super.drain(maxDrain, action);
            }

            @Override
            public FluidStack drain(FluidStack resource, FluidAction action) {
                syncLiquidTemperature();
                return super.drain(resource, action);
            }
        };
    }

    private void syncLiquidTemperature() {
        FluidStack held = tankInventory.getFluid();
        if (!held.isEmpty() && !ModFluidTags.isGas(held))
            GasThermal.setTemperatureK(held, heat.getKelvin());
    }

    private int receiveHeat(FluidStack resource, int filled, IFluidHandler.FluidAction action) {
        if (action.execute())
            heat.receiveFluid(resource, filled);
        return filled;
    }

    protected FluidTank createGasTank() {
        return new FluidTank(Integer.MAX_VALUE) {
            @Override
            public int fill(FluidStack resource, FluidAction action) {
                if (!ModFluidTags.isGas(resource))
                    return receiveHeat(resource, super.fill(resource, action), action);
                int filled = GasThermal.fillMixing(this, resource, action);
                if (filled > 0 && action.execute())
                    onContentsChanged();
                return filled;
            }

            @Override
            public FluidStack drain(FluidStack resource, FluidAction action) {
                return GasThermal.sameGas(resource, fluid) ? drain(resource.getAmount(), action) : FluidStack.EMPTY;
            }

            @Override
            protected void onContentsChanged() {
                GasTankBlockEntity.this.onFluidStackChanged(getFluid());
            }
        };
    }

    @Override
    protected void onFluidStackChanged(FluidStack newFluidStack) {
        super.onFluidStackChanged(newFluidStack);
        updateGasState();
        if (!level.isClientSide && isController()) {
            for (int yOffset = 0; yOffset < height; yOffset++) {
                for (int xOffset = 0; xOffset < width; xOffset++) {
                    for (int zOffset = 0; zOffset < width; zOffset++) {
                        BlockPos pos = worldPosition.offset(xOffset, yOffset, zOffset);
                        for (Direction side : Direction.values()) {
                            BlockPos adjacent = pos.relative(side);
                            BlockState adjacentState = level.getBlockState(adjacent);
                            FluidPropagator.propagateChangedPipe(level, adjacent, adjacentState);
                        }
                    }
                }
            }
        }
    }

    @Override
    public void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(compound, registries, clientPacket);
        if (compound.contains("GasHandler")) {
            getGasHandler().readNBT(registries, compound.getCompound("GasHandler"));
        }
        if (isController()) {
            heat.read(compound, getTotalTankSize());
            if (clientPacket)
                burst.readClient(compound);
            updateGasState();
        }
    }

    @Override
    public void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(compound, registries, clientPacket);
        if (isController()) {
            compound.put("GasHandler", getGasHandler().writeNBT(registries));
            heat.write(compound);
            if (clientPacket)
                burst.writeClient(compound);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        GasTankBlockEntity controllerBE = (GasTankBlockEntity) getControllerBE();
        if (controllerBE == null)
            return false;

        if (controllerBE.boiler.addToGoggleTooltip(tooltip, isPlayerSneaking, controllerBE.getTotalTankSize()))
            return true;

        IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, controllerBE.getBlockPos(), null);
        if (handler == null)
            return false;

        FluidStack fluidStack = handler.getFluidInTank(0);
        if (fluidStack.isEmpty())
            return addPlainTooltip(tooltip, isPlayerSneaking);

        GasPressureHandler gh = controllerBE.getGasHandler();
        boolean isGas = gh.isHoldingGas() ||
                ModFluidTags.isGas(fluidStack);
        if (!isGas)
            return addPlainTooltip(tooltip, isPlayerSneaking);

        float amountDm3 = gh.getGasAmountMb() / 1000f;
        float pressure = gh.getPressure();
        float maxP = gh.getMaxPressure();
        ChatFormatting pressureColor = pressure > maxP ? ChatFormatting.RED :
                pressure > maxP * 0.75f ? ChatFormatting.GOLD : ChatFormatting.GRAY;

        tooltip.add(Component.empty());
        Component fluidName = fluidStack.getHoverName().copy().withStyle(ChatFormatting.WHITE);
        tooltip.add(fluidName);
        tooltip.add(Component.literal(String.format("%.1f", amountDm3) + " dm\u00B3  ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(GasPressure.formatPressureKpa(pressure) + " / "
                        + GasPressure.formatPressureKpa(maxP) + " kPa")
                        .withStyle(pressureColor)));
        if (controllerBE.burst.isWarning())
            tooltip.add(VesselBurst.tooltip());
        tooltip.add(VesselHeat.gasTooltip(fluidStack));
        tooltip.add(controllerBE.heat.tooltip());
        tooltip.add(Component.translatable("create_nuclear_power.gas_tank_tooltip.gas")
                .withStyle(ChatFormatting.AQUA));

        return true;
    }

    private boolean addPlainTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        tooltip.add(getHeat().tooltip());
        return true;
    }

    @Override
    public int getTankSize(int tank) {
        if (isHoldingGas())
            return Integer.MAX_VALUE;
        return super.getTankSize(tank);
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

                    Shape shape = Shape.PLAIN;
                    if (window) {
                        if (width == 1) {
                            shape = Shape.WINDOW;
                        } else if (width == 2) {
                            if (xOffset == 0 && zOffset == 0) shape = Shape.WINDOW_NW;
                            else if (xOffset == 0 && zOffset == 1) shape = Shape.WINDOW_SW;
                            else if (xOffset == 1 && zOffset == 0) shape = Shape.WINDOW_NE;
                            else shape = Shape.WINDOW_SE;
                        } else if (width == 3) {
                            if (Math.abs(Math.abs(xOffset) - Math.abs(zOffset)) == 1)
                                shape = Shape.WINDOW;
                        } else {
                            int perSide = Math.round(width / 3f) + Math.round((width % 3) / 2f);
                            int start = (width - perSide) / 2;
                            boolean onNorth = zOffset == 0 && xOffset >= start && xOffset < start + perSide;
                            boolean onSouth = zOffset == width - 1 && xOffset >= start && xOffset < start + perSide;
                            boolean onWest = xOffset == 0 && zOffset >= start && zOffset < start + perSide;
                            boolean onEast = xOffset == width - 1 && zOffset >= start && zOffset < start + perSide;
                            if (onNorth || onSouth || onWest || onEast)
                                shape = Shape.WINDOW;
                        }
                    }

                    level.setBlock(pos, blockState.setValue(FluidTankBlock.SHAPE, shape),
                            Block.UPDATE_CLIENTS | Block.UPDATE_INVISIBLE | Block.UPDATE_KNOWN_SHAPE);
                    level.getChunkSource().getLightEngine().checkBlock(pos);
                }
            }
        }
        sendData();
    }

    private class JoiningTank implements IFluidTank {

        @Override
        public FluidStack getFluid() {
            return tankInventory.getFluid();
        }

        @Override
        public int getFluidAmount() {
            return tankInventory.getFluidAmount();
        }

        @Override
        public int getCapacity() {
            return tankInventory.getCapacity();
        }

        @Override
        public boolean isFluidValid(FluidStack stack) {
            return tankInventory.isFluidValid(stack);
        }

        @Override
        public int fill(FluidStack resource, IFluidHandler.FluidAction action) {
            if (action.simulate())
                return tankInventory.fill(resource, action);
            int filled = heat.fill(tankInventory, resource, joiningKelvin);
            int left = resource.getAmount() - filled;
            if (filled > 0 && left > 0)
                filled += heat.fill(tankInventory, resource.copyWithAmount(left), joiningKelvin);
            return filled;
        }

        @Override
        public FluidStack drain(int maxDrain, IFluidHandler.FluidAction action) {
            return tankInventory.drain(maxDrain, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, IFluidHandler.FluidAction action) {
            return tankInventory.drain(resource, action);
        }
    }
}
