package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.gas.GasPressure;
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

    public static final float MAX_PRESSURE = 12f;
    private static final int SYNC_INTERVAL = 8;

    private final GasStore gas = new GasStore();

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

    public static int getCapacityPerBlock(FluidStack stack) {
        return (int) (MAX_PRESSURE * 1000 / GasPressure.getPressureFactor(stack));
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
        return held.getAmount() / 1000f * GasPressure.getPressureFactor(held) / bottom.height;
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
                    .append(Component.literal(String.format(Locale.ROOT, "%.1f / %.0f kPa", pressure, MAX_PRESSURE))
                            .withStyle(pressure > MAX_PRESSURE * .75f ? ChatFormatting.GOLD : ChatFormatting.GRAY)));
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
        return getCapacityPerBlock(gas.getFluid());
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
        compound.put("Gas", gas.getFluid().saveOptional(registries));
    }

    private class GasStore extends FluidTank {

        private int blocks = 1;

        GasStore() {
            super(getCapacityPerBlock(FluidStack.EMPTY),
                    stack -> stack.getFluid().builtInRegistryHolder().is(ModFluidTags.GASES));
        }

        void resize(int blocks) {
            this.blocks = blocks;
            capacity = getCapacityPerBlock(fluid) * blocks;
            if (fluid.getAmount() > capacity) {
                fluid.setAmount(capacity);
                onContentsChanged();
            }
        }

        void load(FluidStack stack, int blocks) {
            fluid = stack;
            this.blocks = blocks;
            capacity = getCapacityPerBlock(stack) * blocks;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (fluid.isEmpty())
                capacity = getCapacityPerBlock(resource) * blocks;
            return super.fill(resource, action);
        }

        @Override
        protected void onContentsChanged() {
            contentsChanged = true;
            setChanged();
        }
    }
}
