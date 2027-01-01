package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.nulltronprime.createnuclearpower.heat.HeatVessel;
import com.simibubi.create.api.connectivity.ConnectivityHandler;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CentrifugeCylinderBlock extends KineticBlock implements IBE<CentrifugeCylinderBlockEntity> {

    public static final int MAX_HEIGHT = 5;
    public static final BooleanProperty TOP = BooleanProperty.create("top");
    public static final BooleanProperty BOTTOM = BlockStateProperties.BOTTOM;

    private static final VoxelShape OUTLINE = Block.box(1, 0, 1, 15, 16, 15);

    public CentrifugeCylinderBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(TOP, true).setValue(BOTTOM, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(TOP, BOTTOM));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Block above = context.getLevel().getBlockState(context.getClickedPos().above()).getBlock();
        return defaultBlockState().setValue(TOP, !(above instanceof CentrifugeManifoldBlock));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbour, LevelAccessor level,
                                     BlockPos pos, BlockPos neighbourPos) {
        BlockState updated = super.updateShape(state, side, neighbour, level, pos, neighbourPos);
        if (side != Direction.UP || !updated.is(this) || neighbour.getBlock() instanceof CentrifugeCylinderBlock)
            return updated;
        return updated.setValue(TOP, !(neighbour.getBlock() instanceof CentrifugeManifoldBlock));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        for (int i = 1; i <= MAX_HEIGHT; i++) {
            Block below = level.getBlockState(pos.below(i)).getBlock();
            if (below instanceof CentrifugeBaseBlock)
                return true;
            if (!(below instanceof CentrifugeCylinderBlock))
                return false;
        }
        return false;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, BlockPos neighbourPos,
                                   boolean moved) {
        super.neighborChanged(state, level, pos, neighbour, neighbourPos, moved);
        HeatVessel.neighbourChanged(level, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        CentrifugeCylinderBlockEntity removed = state.is(newState.getBlock()) ? null : getBlockEntity(level, pos);
        if (removed != null)
            removed.shareHeat();
        super.onRemove(state, level, pos, newState, moved);
        if (removed != null)
            ConnectivityHandler.splitMulti(removed);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINE;
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return Direction.Axis.Y;
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        if (face.getAxis() != Direction.Axis.Y)
            return false;
        Block other = level.getBlockState(pos.relative(face)).getBlock();
        return other instanceof CentrifugeCylinderBlock
                || face == Direction.DOWN && other instanceof CentrifugeBaseBlock;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    public Class<CentrifugeCylinderBlockEntity> getBlockEntityClass() {
        return CentrifugeCylinderBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends CentrifugeCylinderBlockEntity> getBlockEntityType() {
        return ModBlockEntityTypes.CENTRIFUGE_CYLINDER.get();
    }
}
