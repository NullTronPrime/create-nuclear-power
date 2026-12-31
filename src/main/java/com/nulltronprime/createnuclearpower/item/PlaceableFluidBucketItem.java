package com.nulltronprime.createnuclearpower.item;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;

import javax.annotation.Nullable;

public class PlaceableFluidBucketItem extends GasBucketItem {

    public PlaceableFluidBucketItem(Fluid content, Properties properties) {
        super(content, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        InteractionResult filled = fillContainer(context);
        return filled != null ? filled : InteractionResult.PASS;
    }

    @Override
    public boolean emptyContents(@Nullable Player player, Level level, BlockPos pos,
                                 @Nullable BlockHitResult result, @Nullable ItemStack stack) {
        return placeFluidContents(player, level, pos, result, stack);
    }
}
