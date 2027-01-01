package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.gas.GasNetwork;
import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public class GasPipeBlockEntity extends FluidPipeBlockEntity {

    public static final float RATED_PRESSURE_KPA = 8.0f;

    public GasPipeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public GasPipeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntityTypes.GAS_PIPE.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        behaviours.removeIf(b -> b instanceof FluidTransportBehaviour);
        behaviours.add(new GasPipeFluidTransferBehaviour(this));
    }

    @Override
    public void onLoad() {
        super.onLoad();
        GasNetwork.invalidate(level, worldPosition);
    }

    @Override
    public void setBlockState(BlockState state) {
        super.setBlockState(state);
        GasNetwork.invalidate(level, worldPosition);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        GasNetwork.invalidate(level, worldPosition);
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide)
            return;
        if (level.getGameTime() % GasNetwork.INTERVAL != 0L)
            return;
        GasNetwork.tickPipe(level, worldPosition);
    }
}
