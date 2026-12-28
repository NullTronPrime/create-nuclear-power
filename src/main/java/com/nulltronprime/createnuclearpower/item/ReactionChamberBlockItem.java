package com.nulltronprime.createnuclearpower.item;

import com.nulltronprime.createnuclearpower.block.ReactionChamberBlockEntity;
import com.nulltronprime.createnuclearpower.registry.ModBlocks;
import com.simibubi.create.content.equipment.symmetryWand.SymmetryWandItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class ReactionChamberBlockItem extends BlockItem {

    public ReactionChamberBlockItem(Properties properties) {
        super(ModBlocks.REACTION_CHAMBER.get(), properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext ctx) {
        InteractionResult result = super.place(ctx);
        if (!result.consumesAction())
            return result;
        tryMultiPlace(ctx);
        return result;
    }

    private void tryMultiPlace(BlockPlaceContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null)
            return;
        if (player.isShiftKeyDown())
            return;
        if (SymmetryWandItem.presentInHotbar(player))
            return;

        Direction face = ctx.getClickedFace();
        if (!face.getAxis().isVertical())
            return;

        ItemStack stack = ctx.getItemInHand();
        Level world = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockPos placedOnPos = pos.relative(face.getOpposite());
        BlockState placedOnState = world.getBlockState(placedOnPos);

        if (!placedOnState.is(ModBlocks.REACTION_CHAMBER.get()))
            return;

        BlockEntity be = world.getBlockEntity(placedOnPos);
        if (!(be instanceof ReactionChamberBlockEntity chamberAt))
            return;

        ReactionChamberBlockEntity controller = chamberAt.getControllerBE();
        if (controller == null)
            return;

        int width = controller.getWidth();
        if (width == 1)
            return;

        BlockPos startPos = face == Direction.DOWN
                ? controller.getBlockPos().below()
                : controller.getBlockPos().above(controller.getHeight());

        if (startPos.getY() != pos.getY())
            return;

        int blocksToPlace = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                BlockPos offsetPos = startPos.offset(x, 0, z);
                BlockState blockState = world.getBlockState(offsetPos);
                if (blockState.is(ModBlocks.REACTION_CHAMBER.get()))
                    continue;
                if (!blockState.canBeReplaced())
                    return;
                blocksToPlace++;
            }
        }

        if (!player.isCreative() && stack.getCount() < blocksToPlace)
            return;

        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                BlockPos offsetPos = startPos.offset(x, 0, z);
                if (world.getBlockState(offsetPos).is(ModBlocks.REACTION_CHAMBER.get()))
                    continue;
                BlockPlaceContext context = BlockPlaceContext.at(ctx, offsetPos, face);
                super.place(context);
            }
        }
    }
}
