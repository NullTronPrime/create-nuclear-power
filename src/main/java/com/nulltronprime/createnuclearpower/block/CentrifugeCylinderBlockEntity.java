package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.gas.GasPressure;
import com.nulltronprime.createnuclearpower.gas.GasThermal;
import com.nulltronprime.createnuclearpower.gas.ContainerHeatSource;
import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import com.simibubi.create.api.connectivity.ConnectivityHandler;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.blockEntity.IMultiBlockEntityContainer;
import net.createmod.catnip.nbt.NBTHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.IFluidTank;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

public class CentrifugeCylinderBlockEntity extends KineticBlockEntity implements IMultiBlockEntityContainer.Fluid {

    public static final float MAX_PRESSURE = 6f;
    private static final int SYNC_INTERVAL = 8;

    private final GasStore gas = new GasStore();

    private BlockPos controller;
    private BlockPos lastKnownPos;
    private boolean updateConnectivity = true;
    private boolean contentsChanged;
    private int height = 1;
    private double containerTemperatureK = GasThermal.AMBIENT_TEMPERATURE_K;

    public CentrifugeCylinderBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntityTypes.CENTRIFUGE_CYLINDER.get(), pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK,
                ModBlockEntityTypes.CENTRIFUGE_CYLINDER.get(), CentrifugeCylinderBlockEntity::getPort);
    }

    @Nullable
    private IFluidHandler getPort(@Nullable Direction side) {
        return side == null ? getGasHandler() : null;
    }

    @Nullable
    public IFluidHandler getGasHandler() {
        CentrifugeCylinderBlockEntity bottom = getControllerBE();
        return bottom == null ? null : bottom.gas;
    }

    public boolean hasLid() {
        return level.getBlockState(worldPosition.above(height - 1))
                .getOptionalValue(CentrifugeCylinderBlock.TOP).orElse(true);
    }

    public FluidStack getGas() {
        CentrifugeCylinderBlockEntity bottom = getControllerBE();
        return bottom == null ? FluidStack.EMPTY : bottom.gas.getFluid();
    }

    public float getPressure() {
        CentrifugeCylinderBlockEntity bottom = getControllerBE();
        if (bottom == null || bottom.gas.isEmpty())
            return 0;
        FluidStack held = bottom.gas.getFluid();
        return (float) GasThermal.pressureKpa(held.getAmount(), GasThermal.getTemperatureK(held),
                bottom.height * 1000.0);
    }

    public double getContainerTemperatureK() {
        CentrifugeCylinderBlockEntity bottom = getControllerBE();
        return bottom == null ? containerTemperatureK : bottom.containerTemperatureK;
    }

    public void setContainerTemperatureK(double temperatureK) {
        CentrifugeCylinderBlockEntity bottom = getControllerBE();
        if (bottom == null)
            return;
        bottom.setContainerTemperatureLocal(GasThermal.clampTemperature(temperatureK));
    }

    private void setContainerTemperatureLocal(double temperatureK) {
        if (Math.abs(temperatureK - containerTemperatureK) <= 1.0e-9)
            return;
        containerTemperatureK = temperatureK;
        contentsChanged = true;
        setChanged();
    }

    public double getContainerHeatCapacityJPerK() {
        CentrifugeCylinderBlockEntity bottom = getControllerBE();
        return Math.max(1, bottom == null ? height : bottom.height)
                * GasThermal.CONTAINER_HEAT_CAPACITY_J_PER_K_PER_DM3;
    }

    public boolean updateContainerTemperatureFromEnvironment() {
        CentrifugeCylinderBlockEntity bottom = getControllerBE();
        if (bottom == null || level == null)
            return false;
        double capacity = bottom.getContainerHeatCapacityJPerK();
        ContainerHeatSource.HeatSource source = ContainerHeatSource.find(level, bottom.worldPosition,
                1, bottom.height);
        double nextTemperature;
        if (source.isActive()) {
            nextTemperature = GasThermal.relax(bottom.containerTemperatureK, source.temperatureK(),
                    capacity, source.conductanceWPerK(), GasThermal.THERMAL_UPDATE_INTERVAL_SECONDS);
        } else {
            nextTemperature = GasThermal.relax(bottom.containerTemperatureK,
                    GasThermal.AMBIENT_TEMPERATURE_K, capacity,
                    bottom.height * GasThermal.AMBIENT_HEAT_TRANSFER_W_PER_K_PER_DM3,
                    GasThermal.THERMAL_UPDATE_INTERVAL_SECONDS);
        }
        nextTemperature = GasThermal.clampTemperature(nextTemperature);
        if (Math.abs(nextTemperature - bottom.containerTemperatureK) <= 1.0e-9)
            return false;
        bottom.containerTemperatureK = nextTemperature;
        bottom.contentsChanged = true;
        bottom.setChanged();
        return true;
    }

    public boolean equalizeGasTemperatures() {
        CentrifugeCylinderBlockEntity bottom = getControllerBE();
        if (bottom == null || bottom.gas.isEmpty())
            return false;
        FluidStack gas = bottom.gas.getFluid().copy();
        GasThermal.Equalization result = GasThermal.equalize(new FluidStack[]{gas},
                bottom.containerTemperatureK, bottom.getContainerHeatCapacityJPerK(),
                GasThermal.GAS_CONTAINER_HEAT_TRANSFER_W_PER_K,
                GasThermal.THERMAL_UPDATE_INTERVAL_SECONDS);
        boolean containerChanged = Math.abs(result.containerTemperatureK()
                - bottom.containerTemperatureK) > 1.0e-9;
        if (!result.gasChanged() && !containerChanged)
            return false;
        bottom.containerTemperatureK = result.containerTemperatureK();
        if (result.gasChanged())
            bottom.gas.setFluid(gas);
        bottom.contentsChanged = true;
        bottom.setChanged();
        return true;
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide)
            return;

        if (lastKnownPos == null) {
            lastKnownPos = worldPosition;
        } else if (!lastKnownPos.equals(worldPosition)) {
            removeController(true);
            lastKnownPos = worldPosition;
            return;
        }

        if (updateConnectivity) {
            updateConnectivity = false;
            if (isController())
                ConnectivityHandler.formMulti(this);
        }
        if (isController() && level.getGameTime() % 20L == 0L)
            updateContainerTemperatureFromEnvironment();
        if (isController() && level.getGameTime() % 20L == 0L)
            equalizeGasTemperatures();
        if (contentsChanged && level.getGameTime() % SYNC_INTERVAL == 0) {
            contentsChanged = false;
            sendData();
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        FluidStack held = getGas();
        tooltip.add(Component.empty());
        tooltip.add(getBlockState().getBlock().getName().withStyle(ChatFormatting.WHITE));
        if (held.isEmpty()) {
            tooltip.add(Component.translatable("create_nuclear_power.gas_tank_tooltip.empty")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            float pressure = getPressure();
            tooltip.add(held.getHoverName().copy().withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.literal(String.format(Locale.ROOT, "%.1f dm\u00B3  ", held.getAmount() / 1000f))
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(GasPressure.formatPressureKpa(pressure) + " / "
                                    + GasPressure.formatPressureKpa(MAX_PRESSURE) + " kPa")
                            .withStyle(pressure > MAX_PRESSURE * .75f ? ChatFormatting.GOLD : ChatFormatting.GRAY)));
            tooltip.add(Component.translatable("create_nuclear_power.gas_tank_tooltip.temperature",
                            String.format(Locale.ROOT, "%.1f", GasThermal.getTemperatureK(held)))
                    .withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("create_nuclear_power.gas_tank_tooltip.container_temperature",
                            String.format(Locale.ROOT, "%.1f", getContainerTemperatureK()))
                    .withStyle(ChatFormatting.GRAY));
        }
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        return true;
    }

    private void refreshPort() {
        if (level != null)
            level.invalidateCapabilities(worldPosition);
    }

    private void setEnds(boolean bottom, boolean top) {
        BlockState state = getBlockState();
        if (!(state.getBlock() instanceof CentrifugeCylinderBlock))
            return;
        BlockState changed = state.setValue(CentrifugeCylinderBlock.BOTTOM, bottom)
                .setValue(CentrifugeCylinderBlock.TOP, top
                        && !(level.getBlockState(worldPosition.above()).getBlock() instanceof CentrifugeManifoldBlock));
        if (changed != state)
            level.setBlock(worldPosition, changed,
                    Block.UPDATE_CLIENTS | Block.UPDATE_INVISIBLE | Block.UPDATE_KNOWN_SHAPE);
    }

    @Override
    public BlockPos getController() {
        return isController() ? worldPosition : controller;
    }

    @SuppressWarnings("unchecked")
    @Override
    public CentrifugeCylinderBlockEntity getControllerBE() {
        if (isController() || !hasLevel())
            return this;
        BlockEntity found = level.getBlockEntity(controller);
        return found instanceof CentrifugeCylinderBlockEntity cylinder ? cylinder : null;
    }

    @Override
    public boolean isController() {
        return controller == null || controller.equals(worldPosition);
    }

    @Override
    public void setController(BlockPos pos) {
        if (level.isClientSide || pos.equals(controller))
            return;
        controller = pos;
        refreshPort();
        setChanged();
        sendData();
    }

    @Override
    public void removeController(boolean keepContents) {
        if (level.isClientSide)
            return;
        updateConnectivity = true;
        controller = null;
        height = 1;
        gas.resize(1);
        setEnds(true, true);
        refreshPort();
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
        int layer = worldPosition.getY() - getController().getY();
        setEnds(layer == 0, layer == height - 1);
        refreshPort();
        setChanged();
        sendData();
    }

    @Override
    public Direction.Axis getMainConnectionAxis() {
        return Direction.Axis.Y;
    }

    @Override
    public int getMaxLength(Direction.Axis longAxis, int width) {
        return longAxis == Direction.Axis.Y ? CentrifugeCylinderBlock.MAX_HEIGHT : 1;
    }

    @Override
    public int getMaxWidth() {
        return 1;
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
        return 1;
    }

    @Override
    public void setWidth(int width) {
    }

    @Override
    public boolean hasTank() {
        return true;
    }

    @Override
    public int getTankSize(int tank) {
        return Integer.MAX_VALUE;
    }

    @Override
    public void setTankSize(int tank, int blocks) {
        gas.resize(blocks);
    }

    @Override
    public IFluidTank getTank(int tank) {
        return gas;
    }

    @Override
    public FluidStack getFluid(int tank) {
        return gas.getFluid().copy();
    }

    @Override
    protected AABB createRenderBoundingBox() {
        return super.createRenderBoundingBox().expandTowards(0, height - 1, 0);
    }

    @Override
    protected void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(compound, registries, clientPacket);
        int previousHeight = height;
        updateConnectivity = compound.contains("Uninitialized");
        lastKnownPos = compound.contains("LastKnownPos") ? NBTHelper.readBlockPos(compound, "LastKnownPos") : null;
        controller = compound.contains("Controller") ? NBTHelper.readBlockPos(compound, "Controller") : null;
        height = Math.max(1, compound.getInt("Height"));
        containerTemperatureK = compound.contains("ContainerTemperature")
                ? GasThermal.clampTemperature(compound.getDouble("ContainerTemperature"))
                : GasThermal.AMBIENT_TEMPERATURE_K;
        gas.load(FluidStack.parseOptional(registries, compound.getCompound("Gas")), isController() ? height : 1);
        if (clientPacket && previousHeight != height)
            invalidateRenderBoundingBox();
    }

    @Override
    protected void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(compound, registries, clientPacket);
        if (updateConnectivity)
            compound.putBoolean("Uninitialized", true);
        if (lastKnownPos != null)
            compound.put("LastKnownPos", NbtUtils.writeBlockPos(lastKnownPos));
        if (!isController())
            compound.put("Controller", NbtUtils.writeBlockPos(controller));
        compound.putInt("Height", height);
        compound.putDouble("ContainerTemperature", containerTemperatureK);
        compound.put("Gas", gas.getFluid().saveOptional(registries));
    }

    private class GasStore extends FluidTank {

        private int blocks = 1;

        GasStore() {
            super(Integer.MAX_VALUE, ModFluidTags::isGas);
        }

        void resize(int blocks) {
            this.blocks = blocks;
            capacity = Integer.MAX_VALUE;
        }

        void load(FluidStack stack, int blocks) {
            fluid = stack;
            this.blocks = blocks;
            capacity = Integer.MAX_VALUE;
            if (!fluid.isEmpty())
                GasThermal.setTemperatureK(fluid, GasThermal.getTemperatureK(fluid));
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !isFluidValid(resource) || blocks <= 0)
                return 0;
            if (!fluid.isEmpty() && !GasThermal.sameGas(fluid, resource))
                return 0;
            double currentEffective = GasThermal.effectiveAmountMb(fluid);
            double availableEffective = MAX_PRESSURE * blocks * 1000.0 - currentEffective;
            if (availableEffective <= 0.0)
                return 0;
            double incomingTemperature = GasThermal.getTemperatureK(resource);
            long room = (long) Math.floor(availableEffective * GasThermal.AMBIENT_TEMPERATURE_K
                    / incomingTemperature + 1.0e-9);
            int accepted = (int) Math.min(resource.getAmount(), Math.max(0L, room));
            if (accepted <= 0)
                return 0;
            if (action.execute()) {
                if (fluid.isEmpty()) {
                    FluidStack stored = resource.copyWithAmount(accepted);
                    GasThermal.setTemperatureK(stored, incomingTemperature);
                    fluid = stored;
                } else {
                    GasThermal.mergeGas(fluid, resource, accepted);
                }
                onContentsChanged();
            }
            return accepted;
        }

        @Override
        protected void onContentsChanged() {
            contentsChanged = true;
            setChanged();
        }
    }
}
