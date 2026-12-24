package com.nulltronprime.createnuclearpower.event;

import com.nulltronprime.createnuclearpower.CNPConfig;
import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.reaction.ReactionChamberRecipes;
import com.nulltronprime.createnuclearpower.registry.ModItems;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = CreateNuclearPower.MOD_ID)
public class ModEvents {

    @SubscribeEvent
    public static void onAddReloadListener(AddReloadListenerEvent event) {
        event.addListener(ReactionChamberRecipes.INSTANCE);
    }

    @SubscribeEvent
    public static void onLivingDrops(LivingDropsEvent event) {
        if (!CNPConfig.INSTANCE.enableExampleFeature.get()) return;

        if (event.getSource().getEntity() instanceof Player) {
            int chance = CNPConfig.INSTANCE.exampleItemDropChance.get();
            if (event.getEntity().getRandom().nextInt(100) < chance) {
                event.getDrops().add(
                        event.getEntity().spawnAtLocation(
                                new ItemStack(ModItems.EXAMPLE_GEM.get())
                        )
                );
            }
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (player.getMainHandItem().is(ModItems.EXAMPLE_GEM.get())) {
            if (!player.level().isClientSide()) {
                CreateNuclearPower.LOGGER.info("Player {} right-clicked a block with Example Gem at {}",
                        player.getName().getString(), event.getPos());
            }
        }
    }
}
