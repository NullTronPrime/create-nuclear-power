package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.gas.GasPressureHandler;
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

    private static final float GAS_TANK_MAX_PRESSURE = 12.0f;

    protected GasPressureHandler gasHandler;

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

    @Override
    public void tick() {
        super.tick();
        GasPressureHandler gh = getGasHandler();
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
                (!existing.isEmpty() && existing.getFluid().builtInRegistryHolder().is(ModFluidTags.GASES));
        CreateNuclearPower.LOGGER.info("applyFluidTankSize: blocks={} wasGas={} existing={}({}) cap={}",
                blocks, wasGas, existing.getHoverName().getString(), existing.getAmount(), tankInventory.getCapacity());
        if (wasGas) {
            tankInventory = createGasTank();
            if (!existing.isEmpty())
                tankInventory.setFluid(existing);
            CreateNuclearPower.LOGGER.info("applyFluidTankSize: set gas tank, newCap={}", tankInventory.getCapacity());
        } else {
            super.applyFluidTankSize(blocks);
            CreateNuclearPower.LOGGER.info("applyFluidTankSize: set liquid tank, newCap={}", tankInventory.getCapacity());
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

            int oldCapacity = tankInventory.getCapacity();
            CreateNuclearPower.LOGGER.info("updateGasState: fluid={}({}) wasHolding={} nowHolding={} blocks={} oldCapacity={} controller={}",
                    fluid.getHoverName().getString(), fluid.getAmount(), wasHolding, nowHolding, blocks, oldCapacity, isController());

            if (nowHolding) {
                int dm3 = fluid.getAmount() / 1000;
                gh.setGasAmount(dm3, blocks);
                if (tankInventory.getCapacity() < Integer.MAX_VALUE) {
                    FluidStack held = fluid.copy();
                    tankInventory = createGasTank();
                    if (!held.isEmpty())
                        tankInventory.setFluid(held);
                    CreateNuclearPower.LOGGER.info("updateGasState: transitioned to GAS mode, newCapacity={}", tankInventory.getCapacity());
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
                    CreateNuclearPower.LOGGER.info("updateGasState: transitioned to LIQUID mode, newCapacity={}, preserve={}({})",
                            tankInventory.getCapacity(), preserve.getHoverName().getString(), preserve.getAmount());
                } else {
                    CreateNuclearPower.LOGGER.info("updateGasState: transitioned to LIQUID mode, blocks=0");
                }
            }
        } finally {
            updatingTank = false;
        }
    }

    protected FluidTank createGasTank() {
        return new FluidTank(Integer.MAX_VALUE) {
            @Override
            protected void onContentsChanged() {
                GasTankBlockEntity.this.onFluidStackChanged(getFluid());
            }
        };
    }

    @Override
    protected void onFluidStackChanged(FluidStack newFluidStack) {
        CreateNuclearPower.LOGGER.info("onFluidStackChanged: fluid={}({}) controller={}",
                newFluidStack.getHoverName().getString(), newFluidStack.getAmount(), isController());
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
        if (isController())
            updateGasState();
    }

    @Override
    public void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(compound, registries, clientPacket);
        if (isController()) {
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
        boolean isGas = gh.isHoldingGas() ||
                fluidStack.getFluid().builtInRegistryHolder().is(ModFluidTags.GASES);
        if (!isGas)
            return super.addToGoggleTooltip(tooltip, isPlayerSneaking);

        int amountDm3 = gh.getGasAmountDm3();
        float pressure = gh.getPressure();
        float maxP = gh.getMaxPressure();
        ChatFormatting pressureColor = pressure > maxP ? ChatFormatting.RED :
                pressure > maxP * 0.75f ? ChatFormatting.GOLD : ChatFormatting.GRAY;

        tooltip.add(Component.empty());
        Component fluidName = fluidStack.getHoverName().copy().withStyle(ChatFormatting.WHITE);
        tooltip.add(fluidName);
        tooltip.add(Component.literal(amountDm3 + " dm\u00B3  ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.format("%.1f", pressure) + " / " + String.format("%.0f", maxP) + " kPa")
                        .withStyle(pressureColor)));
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
