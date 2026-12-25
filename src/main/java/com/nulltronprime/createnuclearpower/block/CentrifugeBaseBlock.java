package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.content.kinetics.simpleRelays.ICogWheel;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;

public class CentrifugeBaseBlock extends KineticBlock implements IBE<CentrifugeBaseBlockEntity>, ICogWheel {

    public CentrifugeBaseBlock(Properties properties) {
        super(properties);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return Direction.Axis.Y;
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face == Direction.UP && level.getBlockState(pos.above()).getBlock() instanceof CentrifugeCylinderBlock;
    }

    @Override
    public float getParticleTargetRadius() {
        return .85f;
    }

    @Override
    public float getParticleInitialRadius() {
        return .75f;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public Class<CentrifugeBaseBlockEntity> getBlockEntityClass() {
        return CentrifugeBaseBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CentrifugeBaseBlockEntity> getBlockEntityType() {
        return ModBlockEntityTypes.CENTRIFUGE_BASE.get();
    }
}
