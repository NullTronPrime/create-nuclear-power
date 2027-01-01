package com.nulltronprime.createnuclearpower.block;

import com.mojang.serialization.MapCodec;
import com.nulltronprime.createnuclearpower.heat.BurnerFuel;
import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

public class PrecisionBurnerBlock extends Block implements IWrenchable, IBE<PrecisionBurnerBlockEntity> {

    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    public static final MapCodec<PrecisionBurnerBlock> CODEC = simpleCodec(PrecisionBurnerBlock::new);

    public PrecisionBurnerBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LIT, false).setValue(POWERED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT, POWERED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(POWERED,
                context.getLevel().hasNeighborSignal(context.getClickedPos()));
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, BlockPos neighbourPos,
                                   boolean moved) {
        super.neighborChanged(state, level, pos, neighbour, neighbourPos, moved);
        if (level.isClientSide)
            return;
        boolean powered = level.hasNeighborSignal(pos);
        if (powered != state.getValue(POWERED))
            level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (BurnerFuel.of(stack) == null)
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return onBlockEntityUseItemOn(level, pos, burner -> {
            int inserted = stack.getCount() - burner.getFuelInventory().insertItem(0, stack, true).getCount();
            if (inserted <= 0)
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (!level.isClientSide) {
                burner.getFuelInventory().insertItem(0, stack.copyWithCount(inserted), false);
                stack.consume(inserted, player);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        });
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hitResult) {
        if (!player.getMainHandItem().isEmpty())
            return InteractionResult.PASS;
        return onBlockEntityUse(level, pos, burner -> {
            if (burner.getFuelInventory().getStackInSlot(0).isEmpty())
                return InteractionResult.PASS;
            if (!level.isClientSide)
                player.getInventory().placeItemBackInInventory(burner.removeFuel());
            return InteractionResult.sidedSuccess(level.isClientSide);
        });
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return getBlockEntityOptional(level, pos).map(PrecisionBurnerBlockEntity::getFuelSignal).orElse(0);
    }

    @Override
    public Class<PrecisionBurnerBlockEntity> getBlockEntityClass() {
        return PrecisionBurnerBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends PrecisionBurnerBlockEntity> getBlockEntityType() {
        return ModBlockEntityTypes.PRECISION_BURNER.get();
    }
}
