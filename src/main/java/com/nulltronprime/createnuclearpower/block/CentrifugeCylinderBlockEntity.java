package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.gas.GasPressure;
import com.nulltronprime.createnuclearpower.gas.GasThermal;
import com.nulltronprime.createnuclearpower.heat.HeatVessel;
import com.nulltronprime.createnuclearpower.heat.VesselHeat;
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

public class CentrifugeCylinderBlockEntity extends KineticBlockEntity
        implements IMultiBlockEntityContainer.Fluid, HeatVessel {

    public static final float MAX_PRESSURE = 6f;
    public static final int CAPACITY_PER_BLOCK_MB = (int) (MAX_PRESSURE * 1000);
    private static final int SYNC_INTERVAL = 8;

    private final GasStore gas = new GasStore();
    private final VesselHeat heat = new VesselHeat(this::onHeatChanged, () -> 0.0);

    private BlockPos controller;
    private BlockPos lastKnownPos;
    private boolean updateConnectivity = true;
    private boolean contentsChanged;
    private int height = 1;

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
        return (float) GasThermal.pressureKpa(bottom.gas.getFluid(), bottom.height * 1000L);
    }

    private void onHeatChanged() {
        if (level != null && !level.isClientSide)
            level.blockEntityChanged(worldPosition);
    }

    @Override
    public VesselHeat getHeat() {
        CentrifugeCylinderBlockEntity bottom = getControllerBE();
        return bottom == null ? heat : bottom.heat;
    }

    public void shareHeat() {
        if (level.isClientSide || !isController())
            return;
        for (int y = 0; y < height; y++) {
            if (level.getBlockEntity(worldPosition.above(y)) instanceof CentrifugeCylinderBlockEntity part
                    && worldPosition.equals(part.getController()))
                part.heat.setKelvin(heat.getKelvin());
        }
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
        if (isController()) {
            heat.lookForBurners(level, worldPosition, 1, height);
            if (heat.tick(level.getGameTime(), worldPosition, 1, height, gas.getFluid()))
                contentsChanged = true;
        }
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
            tooltip.add(VesselHeat.gasTooltip(held));
        }
        tooltip.add(getHeat().tooltip());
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
        if (!isController() && level.getBlockEntity(pos) instanceof CentrifugeCylinderBlockEntity bottom)
            bottom.heat.joinBlock(heat.getKelvin());
        refreshPort();
        setChanged();
        sendData();
    }

    @Override
    public void removeController(boolean keepContents) {
        if (level.isClientSide)
            return;
        updateConnectivity = true;
        heat.setKelvin(getHeat().getKelvin());
        heat.setBlocks(1);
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
        if (isController())
            heat.setBlocks(height);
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
        return gas.shareFor(1);
    }

    @Override
    public void setTankSize(int tank, int blocks) {
        gas.resize(blocks);
    }

    @Override
    public IFluidTank getTank(int tank) {
        return gas.joining;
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
        gas.load(FluidStack.parseOptional(registries, compound.getCompound("Gas")), isController() ? height : 1);
        if (isController())
            heat.read(compound, height);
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
        compound.put("Gas", gas.getFluid().saveOptional(registries));
        if (isController())
            heat.write(compound);
    }

    private class GasStore extends FluidTank {

        private int blocks = 1;
        private final FluidTank joining = new JoiningStore();

        GasStore() {
            super(CAPACITY_PER_BLOCK_MB, ModFluidTags::isGas);
        }

        int shareFor(int part) {
            long share = Math.ceilDiv((long) fluid.getAmount() * part, blocks);
            return (int) Math.min(Integer.MAX_VALUE, Math.max((long) (CAPACITY_PER_BLOCK_MB * part / GasThermal.expansion(fluid)), share));
        }

        void resize(int blocks) {
            int kept = blocks < this.blocks ? shareFor(blocks) : Integer.MAX_VALUE;
            this.blocks = blocks;
            capacity = CAPACITY_PER_BLOCK_MB * blocks;
            if (fluid.getAmount() > kept) {
                fluid.setAmount(kept);
                onContentsChanged();
            }
        }

        void load(FluidStack stack, int blocks) {
            fluid = stack;
            this.blocks = blocks;
            capacity = CAPACITY_PER_BLOCK_MB * blocks;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!isFluidValid(resource) || !fluid.isEmpty() && !GasThermal.sameGas(fluid, resource))
                return 0;
            double room = ((double) CAPACITY_PER_BLOCK_MB * blocks - GasThermal.effectiveAmountMb(fluid))
                    / GasThermal.expansion(resource);
            int accepted = (int) Math.min(resource.getAmount(), Math.floor(room + 1.0e-6));
            if (accepted <= 0)
                return 0;
            if (action.execute())
                add(resource, accepted);
            return accepted;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return GasThermal.sameGas(resource, fluid) ? drain(resource.getAmount(), action) : FluidStack.EMPTY;
        }

        @Override
        protected void onContentsChanged() {
            contentsChanged = true;
            setChanged();
        }

        private class JoiningStore extends FluidTank {

            JoiningStore() {
                super(Integer.MAX_VALUE);
            }

            @Override
            public FluidStack getFluid() {
                return GasStore.this.getFluid();
            }

            @Override
            public int fill(FluidStack resource, FluidAction action) {
                if (resource.isEmpty() || !GasStore.this.isFluidValid(resource)
                        || !fluid().isEmpty() && !GasThermal.sameGas(fluid(), resource))
                    return 0;
                int accepted = Math.min(resource.getAmount(), Integer.MAX_VALUE - fluid().getAmount());
                if (action.execute() && accepted > 0)
                    GasStore.this.add(resource, accepted);
                return accepted;
            }

            @Override
            public FluidStack drain(int maxDrain, FluidAction action) {
                return GasStore.this.drain(maxDrain, action);
            }

            private FluidStack fluid() {
                return GasStore.this.getFluid();
            }
        }

        private void add(FluidStack stack, int amount) {
            if (fluid.isEmpty())
                fluid = stack.copyWithAmount(amount);
            else
                GasThermal.mergeGas(fluid, stack, amount);
            onContentsChanged();
        }
    }
}
