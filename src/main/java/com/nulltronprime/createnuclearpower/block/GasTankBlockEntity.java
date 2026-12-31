package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.gas.GasPressure;
import com.nulltronprime.createnuclearpower.gas.GasPressureHandler;
import com.nulltronprime.createnuclearpower.gas.GasThermal;
import com.nulltronprime.createnuclearpower.gas.ContainerHeatSource;
import com.nulltronprime.createnuclearpower.gas.FluidThermal;
import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlock.Shape;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

import com.simibubi.create.content.fluids.FluidPropagator;
import java.util.List;

public class GasTankBlockEntity extends FluidTankBlockEntity {

    public static final float GAS_TANK_MAX_PRESSURE = 6.0f;

    protected GasPressureHandler gasHandler;
    private double containerTemperatureK = GasThermal.AMBIENT_TEMPERATURE_K;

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

    public boolean isHoldingGas() {
        return getGasHandler().isHoldingGas();
    }

    public boolean hasWindow() {
        return window;
    }

    public double getContainerTemperatureK() {
        if (!isController()) {
            GasTankBlockEntity controller = getControllerBE() instanceof GasTankBlockEntity tank
                    ? tank : null;
            if (controller != null)
                return controller.containerTemperatureK;
        }
        return containerTemperatureK;
    }

    public void setContainerTemperatureK(double temperatureK) {
        if (!isController()) {
            GasTankBlockEntity controller = getControllerBE() instanceof GasTankBlockEntity tank
                    ? tank : null;
            if (controller != null) {
                controller.setContainerTemperatureK(temperatureK);
                return;
            }
        }
        double clamped = GasThermal.clampTemperature(temperatureK);
        if (Math.abs(clamped - containerTemperatureK) <= 1.0e-9)
            return;
        containerTemperatureK = clamped;
        setChanged();
        sendData();
    }

    public double getContainerHeatCapacityJPerK() {
        double capacity = Math.max(1, getTotalTankSize())
                * GasThermal.CONTAINER_HEAT_CAPACITY_J_PER_K_PER_DM3;
        if (tankInventory != null)
            capacity += FluidThermal.liquidHeatCapacityJPerK(tankInventory.getFluid());
        return capacity;
    }

    public boolean updateContainerTemperatureFromEnvironment() {
        if (!isController()) {
            GasTankBlockEntity controller = getControllerBE() instanceof GasTankBlockEntity tank
                    ? tank : null;
            return controller != null && controller.updateContainerTemperatureFromEnvironment();
        }
        if (level == null)
            return false;
        double capacity = getContainerHeatCapacityJPerK();
        ContainerHeatSource.HeatSource source = ContainerHeatSource.find(level, worldPosition,
                getWidth(), getHeight());
        double nextTemperature;
        if (source.isActive()) {
            nextTemperature = GasThermal.relax(containerTemperatureK, source.temperatureK(), capacity,
                    source.conductanceWPerK(), GasThermal.THERMAL_UPDATE_INTERVAL_SECONDS);
        } else {
            nextTemperature = GasThermal.relax(containerTemperatureK, GasThermal.AMBIENT_TEMPERATURE_K,
                    capacity, getTotalTankSize() * GasThermal.AMBIENT_HEAT_TRANSFER_W_PER_K_PER_DM3,
                    GasThermal.THERMAL_UPDATE_INTERVAL_SECONDS);
        }
        nextTemperature = GasThermal.clampTemperature(nextTemperature);
        if (Math.abs(nextTemperature - containerTemperatureK) <= 1.0e-9)
            return false;
        containerTemperatureK = nextTemperature;
        setChanged();
        sendData();
        return true;
    }

    public boolean equalizeGasTemperatures() {
        if (!isController() || tankInventory == null || !gasHandler.isHoldingGas())
            return false;
        FluidStack stored = tankInventory.getFluid();
        if (stored.isEmpty())
            return false;
        FluidStack gas = stored.copy();
        GasThermal.Equalization result = GasThermal.equalize(new FluidStack[]{gas}, containerTemperatureK,
                getContainerHeatCapacityJPerK(), GasThermal.GAS_CONTAINER_HEAT_TRANSFER_W_PER_K,
                GasThermal.THERMAL_UPDATE_INTERVAL_SECONDS);
        boolean containerChanged = Math.abs(result.containerTemperatureK() - containerTemperatureK) > 1.0e-9;
        if (!result.gasChanged() && !containerChanged)
            return false;
        containerTemperatureK = result.containerTemperatureK();
        if (result.gasChanged()) {
            tankInventory.setFluid(gas);
            updateGasState();
        }
        setChanged();
        sendData();
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        GasPressureHandler gh = getGasHandler();
        if (level != null && !level.isClientSide && isController() && level.getGameTime() % 20L == 0L)
            updateContainerTemperatureFromEnvironment();
        if (level != null && !level.isClientSide && isController() && level.getGameTime() % 20L == 0L)
            equalizeGasTemperatures();
        if (gh.isHoldingGas() && isController()) {
            if (gh.tickRupture(level, worldPosition, getWidth(), getHeight())) {
                tankInventory.setFluid(FluidStack.EMPTY);
            }
        }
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
                GasThermal.setTemperatureK(fluid, GasThermal.getTemperatureK(fluid));
                gh.setGasAmount(fluid.getAmount(), blocks);
                if (tankInventory.getCapacity() < Integer.MAX_VALUE) {
                    FluidStack held = fluid.copy();
                    GasThermal.setTemperatureK(held, GasThermal.getTemperatureK(fluid));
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

    protected FluidTank createGasTank() {
        return new FluidTank(Integer.MAX_VALUE) {
            @Override
            public int fill(FluidStack resource, IFluidHandler.FluidAction action) {
                int filled = GasThermal.fillMixing(this, resource, action);
                if (filled > 0 && action.execute())
                    onContentsChanged();
                return filled;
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
        containerTemperatureK = compound.contains("ContainerTemperature")
                ? GasThermal.clampTemperature(compound.getDouble("ContainerTemperature"))
                : GasThermal.AMBIENT_TEMPERATURE_K;
        if (compound.contains("GasHandler")) {
            getGasHandler().readNBT(registries, compound.getCompound("GasHandler"));
        }
        if (isController())
            updateGasState();
    }

    @Override
    public void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(compound, registries, clientPacket);
        if (isController()) {
            compound.putDouble("ContainerTemperature", containerTemperatureK);
            compound.put("GasHandler", getGasHandler().writeNBT(registries));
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
            return super.addToGoggleTooltip(tooltip, isPlayerSneaking);

        GasPressureHandler gh = controllerBE.getGasHandler();
        boolean isGas = gh.isHoldingGas() || ModFluidTags.isGas(fluidStack);
        if (!isGas)
            return super.addToGoggleTooltip(tooltip, isPlayerSneaking);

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
        tooltip.add(Component.translatable("create_nuclear_power.gas_tank_tooltip.temperature",
                        String.format("%.1f", gh.getGasTemperatureK()))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("create_nuclear_power.gas_tank_tooltip.container_temperature",
                        String.format("%.1f", controllerBE.getContainerTemperatureK()))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("create_nuclear_power.gas_tank_tooltip.gas")
                .withStyle(ChatFormatting.AQUA));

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
}
