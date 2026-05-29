package com.nulltronprime.createnuclearpower.item;

import com.nulltronprime.createnuclearpower.block.NuclearFluidTankBlockEntity;
import com.nulltronprime.createnuclearpower.registry.ModBlocks;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class NuclearTankBlockItem extends BlockItem {

    public NuclearTankBlockItem(Properties properties) {
        super(ModBlocks.NUCLEAR_FLUID_TANK.get(), properties);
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
        if (player == null) return;
        if (player.isShiftKeyDown()) return;

        Direction face = ctx.getClickedFace();
        if (!face.getAxis().isVertical()) return;

        ItemStack stack = ctx.getItemInHand();
        Level world = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        BlockPos placedOnPos = pos.relative(face.getOpposite());
        BlockState placedOnState = world.getBlockState(placedOnPos);

        if (!placedOnState.is(ModBlocks.NUCLEAR_FLUID_TANK.get())) return;

        BlockEntity be = world.getBlockEntity(placedOnPos);
        if (!(be instanceof NuclearFluidTankBlockEntity tankAt)) return;

        FluidTankBlockEntity controller = tankAt.getControllerBE();
        if (controller == null) return;

        int width = controller.getWidth();
        if (width == 1) return;

        BlockPos startPos = face == Direction.DOWN
                ? controller.getBlockPos().below()
                : controller.getBlockPos().above(controller.getHeight());

        if (startPos.getY() != pos.getY()) return;

        int tanksToPlace = 0;
        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                BlockPos offsetPos = startPos.offset(x, 0, z);
                BlockState blockState = world.getBlockState(offsetPos);
                if (blockState.is(ModBlocks.NUCLEAR_FLUID_TANK.get())) continue;
                if (!blockState.canBeReplaced()) return;
                tanksToPlace++;
            }
        }

        if (!player.isCreative() && stack.getCount() < tanksToPlace) return;

        for (int x = 0; x < width; x++) {
            for (int z = 0; z < width; z++) {
                BlockPos offsetPos = startPos.offset(x, 0, z);
                BlockState blockState = world.getBlockState(offsetPos);
                if (blockState.is(ModBlocks.NUCLEAR_FLUID_TANK.get())) continue;
                world.setBlock(offsetPos, ModBlocks.NUCLEAR_FLUID_TANK.get().defaultBlockState(),
                        Block.UPDATE_ALL_IMMEDIATE);
                SoundType sound = ModBlocks.NUCLEAR_FLUID_TANK.get().defaultBlockState().getSoundType();
                world.playSound(null, offsetPos, sound.getPlaceSound(),
                        net.minecraft.sounds.SoundSource.BLOCKS,
                        (sound.getVolume() + 1.0F) / 2.0F, sound.getPitch() * 0.8F);
            }
        }

        if (!player.isCreative()) {
            stack.shrink(1);
        }
    }
}
