package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;

public class GasPumpFluidTransferBehaviour extends FluidTransportBehaviour {

    private final GasPumpBlockEntity pump;

    public GasPumpFluidTransferBehaviour(GasPumpBlockEntity pump, SmartBlockEntity be) {
        super(be);
        this.pump = pump;
    }

    @Override
    public void tick() {
    }

    @Override
    public boolean canHaveFlowToward(BlockState state, Direction direction) {
        return pump.isSideAccessible(direction);
    }

    @Override
    public boolean canPullFluidFrom(FluidStack fluid, BlockState state, Direction direction) {
        return fluid.getFluid().builtInRegistryHolder().is(ModFluidTags.GASES);
    }

    @Override
    public AttachmentTypes getRenderedRimAttachment(BlockAndTintGetter world, BlockPos pos, BlockState state, Direction direction) {
        AttachmentTypes attachment = super.getRenderedRimAttachment(world, pos, state, direction);
        if (attachment == AttachmentTypes.RIM)
            return AttachmentTypes.NONE;
        return attachment;
    }
}
