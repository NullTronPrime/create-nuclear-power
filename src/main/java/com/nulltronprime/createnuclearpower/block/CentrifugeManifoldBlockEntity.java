package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class CentrifugeManifoldBlockEntity extends BlockEntity implements IHaveGoggleInformation {

    public static final int OUTPUT_CAPACITY = 4000;

    private final FluidTank firstOutput = createOutput();
    private final FluidTank secondOutput = createOutput();
    private final IFluidHandler inputPort = new InputPort();
    private final IFluidHandler firstPort = new OutputPort(firstOutput);
    private final IFluidHandler secondPort = new OutputPort(secondOutput);

    public CentrifugeManifoldBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntityTypes.CENTRIFUGE_MANIFOLD.get(), pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK,
                ModBlockEntityTypes.CENTRIFUGE_MANIFOLD.get(), CentrifugeManifoldBlockEntity::getPort);
    }

    @Nullable
    private IFluidHandler getPort(@Nullable Direction side) {
        if (side == Direction.UP)
            return inputPort;
        if (side == null || side.getAxis() != getBlockState().getValue(CentrifugeManifoldBlock.AXIS))
            return null;
        return side.getAxisDirection() == Direction.AxisDirection.NEGATIVE ? firstPort : secondPort;
    }

    public FluidTank getFirstOutput() {
        return firstOutput;
    }

    public FluidTank getSecondOutput() {
        return secondOutput;
    }

    @Nullable
    public CentrifugeCylinderBlockEntity getColumn() {
        return level != null && level.getBlockEntity(worldPosition.below()) instanceof CentrifugeCylinderBlockEntity cylinder
                ? cylinder.getControllerBE() : null;
    }

    @Override
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        if (level != null)
            level.invalidateCapabilities(worldPosition);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        CentrifugeCylinderBlockEntity column = getColumn();
        return column != null && column.addToGoggleTooltip(tooltip, isPlayerSneaking);
    }

    @Override
    protected void loadAdditional(CompoundTag compound, HolderLookup.Provider registries) {
        super.loadAdditional(compound, registries);
        firstOutput.readFromNBT(registries, compound.getCompound("FirstOutput"));
        secondOutput.readFromNBT(registries, compound.getCompound("SecondOutput"));
    }

    @Override
    protected void saveAdditional(CompoundTag compound, HolderLookup.Provider registries) {
        super.saveAdditional(compound, registries);
        compound.put("FirstOutput", firstOutput.writeToNBT(registries, new CompoundTag()));
        compound.put("SecondOutput", secondOutput.writeToNBT(registries, new CompoundTag()));
    }

    private FluidTank createOutput() {
        return new FluidTank(OUTPUT_CAPACITY) {
            @Override
            protected void onContentsChanged() {
                setChanged();
            }
        };
    }

    private class InputPort implements IFluidHandler {

        @Nullable
        private IFluidHandler target() {
            CentrifugeCylinderBlockEntity column = getColumn();
            return column == null ? null : column.getGasHandler();
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            IFluidHandler target = target();
            return target == null ? FluidStack.EMPTY : target.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            IFluidHandler target = target();
            return target == null ? 0 : target.getTankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            IFluidHandler target = target();
            return target != null && target.isFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            IFluidHandler target = target();
            return target == null ? 0 : target.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }

    private record OutputPort(FluidTank tank) implements IFluidHandler {

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int index) {
            return tank.getFluid();
        }

        @Override
        public int getTankCapacity(int index) {
            return tank.getCapacity();
        }

        @Override
        public boolean isFluidValid(int index, FluidStack stack) {
            return false;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return tank.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return tank.drain(maxDrain, action);
        }
    }
}
