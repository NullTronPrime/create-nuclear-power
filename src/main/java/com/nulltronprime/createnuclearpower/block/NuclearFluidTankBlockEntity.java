package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlock.Shape;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

public class NuclearFluidTankBlockEntity extends FluidTankBlockEntity {

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                ModBlockEntityTypes.NUCLEAR_FLUID_TANK.get(),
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

    public NuclearFluidTankBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public NuclearFluidTankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntityTypes.NUCLEAR_FLUID_TANK.get(), pos, state);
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
    }
}
