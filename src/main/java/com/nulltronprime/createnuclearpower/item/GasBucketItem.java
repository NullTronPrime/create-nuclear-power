package com.nulltronprime.createnuclearpower.item;

import com.nulltronprime.createnuclearpower.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper;

import javax.annotation.Nullable;

public class GasBucketItem extends BucketItem {

    private static final ResourceKey<Block> CREATIVE_TANK_KEY = ResourceKey.create(
            Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("create", "creative_fluid_tank"));

    protected final Fluid gasFluid;

    public GasBucketItem(Fluid content, Properties properties) {
        super(content, properties);
        this.gasFluid = content;
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        for (Item item : BuiltInRegistries.ITEM) {
            if (item instanceof GasBucketItem) {
                event.registerItem(Capabilities.FluidHandler.ITEM,
                        (stack, context) -> new FluidBucketWrapper(stack), item);
            }
        }
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        InteractionResult filled = fillContainer(context);
        return filled != null ? filled : InteractionResult.FAIL;
    }

    protected InteractionResult fillContainer(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        InteractionHand hand = context.getHand();

        BlockState state = level.getBlockState(pos);
        if (!state.is(ModBlocks.GAS_TANK.get()) && !state.is(ModBlocks.CREATIVE_GAS_TANK.get())
                && !state.is(ModBlocks.REACTION_CHAMBER.get())
                && !state.is(ModBlocks.CENTRIFUGE_MANIFOLD.get()) && !state.is(CREATIVE_TANK_KEY))
            return null;

        IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, context.getClickedFace());
        if (handler == null)
            return null;

        FluidStack fs = new FluidStack(gasFluid, 1000);
        int filled = handler.fill(fs, FluidAction.EXECUTE);
        if (filled > 0) {
            if (!player.isCreative())
                player.setItemInHand(hand, new ItemStack(Items.BUCKET));
            level.playSound(player, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
            return InteractionResult.SUCCESS;
        }

        return null;
    }

    protected InteractionResult placeContents(UseOnContext context) {
        return super.useOn(context);
    }

    protected boolean placeFluidContents(@Nullable Player player, Level level, BlockPos pos,
                                         @Nullable BlockHitResult result, @Nullable ItemStack stack) {
        return super.emptyContents(player, level, pos, result, stack);
    }

    @Override
    public boolean emptyContents(@Nullable Player player, Level level, BlockPos pos, @Nullable net.minecraft.world.phys.BlockHitResult result, @Nullable ItemStack stack) {
        return false;
    }
}
