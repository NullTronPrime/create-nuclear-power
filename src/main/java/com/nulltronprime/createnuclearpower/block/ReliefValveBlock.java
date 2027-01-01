package com.nulltronprime.createnuclearpower.block;

import com.mojang.serialization.MapCodec;
import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.kinetics.steamEngine.SteamJetParticleData;
import com.simibubi.create.foundation.block.IBE;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ReliefValveBlock extends DirectionalBlock implements IWrenchable, IBE<ReliefValveBlockEntity> {

    public static final MapCodec<ReliefValveBlock> CODEC = simpleCodec(ReliefValveBlock::new);
    private static final VoxelShaper SHAPE = VoxelShaper.forDirectional(
            Shapes.or(box(3, 0, 3, 13, 12, 13), box(5, 12, 5, 11, 16, 11)), Direction.UP);

    public ReliefValveBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.UP));
    }

    @Override
    protected MapCodec<? extends DirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE.get(state.getValue(FACING));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        if (level.isClientSide) {
            Direction facing = state.getValue(FACING);
            double x = pos.getX() + 0.5 + facing.getStepX() * 0.5;
            double y = pos.getY() + 0.5 + facing.getStepY() * 0.5;
            double z = pos.getZ() + 0.5 + facing.getStepZ() * 0.5;
            for (int i = 0; i < 3; i++)
                level.addParticle(new SteamJetParticleData(1.0f), x, y, z,
                        facing.getStepX(), facing.getStepY(), facing.getStepZ());
            level.playLocalSound(x, y, z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.3f, 1.4f, false);
        }
        return true;
    }

    @Override
    public Class<ReliefValveBlockEntity> getBlockEntityClass() {
        return ReliefValveBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ReliefValveBlockEntity> getBlockEntityType() {
        return ModBlockEntityTypes.RELIEF_VALVE.get();
    }
}
