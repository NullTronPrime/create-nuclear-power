package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;

public class GasPipeFluidTransferBehaviour extends FluidTransportBehaviour {

    public GasPipeFluidTransferBehaviour(SmartBlockEntity be) {
        super(be);
    }

    @Override
    public void tick() {
    }

    @Override
    public boolean canHaveFlowToward(BlockState state, Direction direction) {
        return FluidPipeBlock.isOpenAt(state, direction);
    }

    @Override
    public boolean canPullFluidFrom(FluidStack fluid, BlockState state, Direction direction) {
        return fluid.getFluid().builtInRegistryHolder().is(ModFluidTags.GASES);
    }
}
