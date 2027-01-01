package com.nulltronprime.createnuclearpower.block;

import com.mojang.serialization.MapCodec;
import com.nulltronprime.createnuclearpower.item.GasBucketItem;
import com.nulltronprime.createnuclearpower.phase.PhaseTable;
import com.nulltronprime.createnuclearpower.reaction.ReactionChamberRecipes;
import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.nulltronprime.createnuclearpower.heat.HeatVessel;
import com.simibubi.create.api.connectivity.ConnectivityHandler;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import com.simibubi.create.foundation.fluid.FluidHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.items.ItemStackHandler;

public class ReactionChamberBlock extends Block implements IWrenchable, IBE<ReactionChamberBlockEntity> {

    public static final BooleanProperty TOP = BooleanProperty.create("top");
    public static final BooleanProperty BOTTOM = BooleanProperty.create("bottom");
    public static final EnumProperty<Shape> SHAPE = EnumProperty.create("shape", Shape.class);

    public static final MapCodec<ReactionChamberBlock> CODEC = simpleCodec(ReactionChamberBlock::new);

    public ReactionChamberBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState()
                .setValue(TOP, true)
                .setValue(BOTTOM, true)
                .setValue(SHAPE, Shape.WINDOW));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TOP, BOTTOM, SHAPE);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        if (oldState.getBlock() == state.getBlock())
            return;
        if (moved)
            return;
        withBlockEntityDo(level, pos, ReactionChamberBlockEntity::updateConnectivity);

        BlockState newState = level.getBlockState(pos);
        if (state != newState && newState.getBlock() == this) {
            level.markAndNotifyBlock(pos, level.getChunkAt(pos), oldState, newState, UPDATE_ALL_IMMEDIATE, 512);
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, BlockPos neighbourPos,
                                   boolean moved) {
        super.neighborChanged(state, level, pos, neighbour, neighbourPos, moved);
        HeatVessel.neighbourChanged(level, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (state.hasBlockEntity() && (state.getBlock() != newState.getBlock() || !newState.hasBlockEntity())) {
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof ReactionChamberBlockEntity chamber) {
                chamber.shareHeat();
                chamber.dropContents();
                level.removeBlockEntity(pos);
                ConnectivityHandler.splitMulti(chamber);
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hitResult) {
        return onBlockEntityUse(level, pos, chamber -> {
            ReactionChamberBlockEntity controller = chamber.getControllerBE();
            if (controller == null)
                return InteractionResult.PASS;

            ItemStackHandler handler = controller.getItemHandler();
            boolean extractInputs = player.isSecondaryUseActive();
            int startSlot = extractInputs ? 0 : ReactionChamberBlockEntity.ITEM_OUTPUT_START;
            int endSlot = extractInputs
                    ? ReactionChamberBlockEntity.ITEM_INPUT_SLOTS : handler.getSlots();
            int slot = -1;
            for (int i = startSlot; i < endSlot; i++) {
                if (!handler.getStackInSlot(i).isEmpty()) {
                    slot = i;
                    break;
                }
            }
            if (slot < 0)
                return InteractionResult.PASS;

            ItemStack available = handler.extractItem(slot, 64, true);
            if (available.isEmpty())
                return InteractionResult.PASS;

            if (!level.isClientSide) {
                ItemStack extracted = handler.extractItem(slot, 64, false);
                if (!player.getInventory().add(extracted))
                    player.drop(extracted, false);
                return InteractionResult.CONSUME;
            }
            return InteractionResult.SUCCESS;
        });
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (stack.isEmpty() || stack.getItem() instanceof GasBucketItem)
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;

        if (ReactionChamberRecipes.isItemInput(stack) || PhaseTable.isSolidPhaseItem(stack)) {
            return onBlockEntityUseItemOn(level, pos, chamber -> {
                ReactionChamberBlockEntity controller = chamber.getControllerBE();
                if (controller == null)
                    return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;

                ItemStack held = player.getItemInHand(hand);
                ItemStack remainder = insertIntoInputs(controller.getItemHandler(), held, true);
                int canInsert = held.getCount() - remainder.getCount();
                if (canInsert <= 0)
                    return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;

                if (!level.isClientSide) {
                    ItemStack executed = insertIntoInputs(controller.getItemHandler(), held, false);
                    int inserted = held.getCount() - executed.getCount();
                    if (inserted > 0 && !player.isCreative()) {
                        held.shrink(inserted);
                        player.setItemInHand(hand, held);
                    }
                    return ItemInteractionResult.CONSUME;
                }
                return ItemInteractionResult.SUCCESS;
            });
        }

        return onBlockEntityUseItemOn(level, pos, chamber -> {
            ReactionChamberBlockEntity controller = chamber.getControllerBE();
            if (controller == null)
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (FluidHelper.tryEmptyItemIntoBE(level, player, hand, stack, controller))
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            if (FluidHelper.tryFillItemFromBE(level, player, hand, stack, controller))
                return ItemInteractionResult.sidedSuccess(level.isClientSide);
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        });
    }

    private static ItemStack insertIntoInputs(ItemStackHandler handler, ItemStack stack, boolean simulate) {
        ItemStack remaining = stack.copy();
        for (int i = 0; i < ReactionChamberBlockEntity.ITEM_INPUT_SLOTS && !remaining.isEmpty(); i++)
            remaining = handler.insertItem(i, remaining, simulate);
        return remaining;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        withBlockEntityDo(context.getLevel(), context.getClickedPos(), ReactionChamberBlockEntity::toggleWindows);
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE)
            return state;
        boolean x = mirror == Mirror.FRONT_BACK;
        return switch (state.getValue(SHAPE)) {
            case WINDOW_NE -> state.setValue(SHAPE, x ? Shape.WINDOW_NW : Shape.WINDOW_SE);
            case WINDOW_NW -> state.setValue(SHAPE, x ? Shape.WINDOW_NE : Shape.WINDOW_SW);
            case WINDOW_SE -> state.setValue(SHAPE, x ? Shape.WINDOW_SW : Shape.WINDOW_NE);
            case WINDOW_SW -> state.setValue(SHAPE, x ? Shape.WINDOW_SE : Shape.WINDOW_NW);
            default -> state;
        };
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        for (int i = 0; i < rotation.ordinal(); i++)
            state = rotateOnce(state);
        return state;
    }

    private BlockState rotateOnce(BlockState state) {
        return switch (state.getValue(SHAPE)) {
            case WINDOW_NE -> state.setValue(SHAPE, Shape.WINDOW_SE);
            case WINDOW_NW -> state.setValue(SHAPE, Shape.WINDOW_NE);
            case WINDOW_SE -> state.setValue(SHAPE, Shape.WINDOW_SW);
            case WINDOW_SW -> state.setValue(SHAPE, Shape.WINDOW_NW);
            default -> state;
        };
    }

    @Override
    public Class<ReactionChamberBlockEntity> getBlockEntityClass() {
        return ReactionChamberBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ReactionChamberBlockEntity> getBlockEntityType() {
        return ModBlockEntityTypes.REACTION_CHAMBER.get();
    }

    public enum Shape implements StringRepresentable {
        PLAIN, WINDOW, WINDOW_NW, WINDOW_SW, WINDOW_NE, WINDOW_SE;

        @Override
        public String getSerializedName() {
            return switch (this) {
                case PLAIN -> "plain";
                case WINDOW -> "window";
                case WINDOW_NW -> "window_nw";
                case WINDOW_SW -> "window_sw";
                case WINDOW_NE -> "window_ne";
                case WINDOW_SE -> "window_se";
            };
        }
    }
}
