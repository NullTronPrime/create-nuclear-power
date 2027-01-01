package com.nulltronprime.createnuclearpower.datagen;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.heat.BurnerFuel;
import com.nulltronprime.createnuclearpower.registry.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.concurrent.CompletableFuture;

public class ModItemTagsProvider extends ItemTagsProvider {

    public ModItemTagsProvider(PackOutput output,
                                CompletableFuture<HolderLookup.Provider> lookupProvider,
                                CompletableFuture<TagLookup<Block>> blockTagsProvider,
                                ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, blockTagsProvider, CreateNuclearPower.MOD_ID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(ItemTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "gems")))
                .add(ModItems.EXAMPLE_GEM.get());

        tag(ItemTags.create(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "raw_materials")))
                .add(ModItems.EXAMPLE_RAW_ORE.get());

        tag(BurnerFuel.WOOD.getTag())
                .addTag(ItemTags.LOGS_THAT_BURN)
                .addTag(ItemTags.PLANKS)
                .add(Items.CHARCOAL);

        tag(BurnerFuel.COAL.getTag())
                .add(Items.COAL, Items.COAL_BLOCK);

        tag(BurnerFuel.BLAZE.getTag())
                .addOptional(ResourceLocation.fromNamespaceAndPath("create", "blaze_cake"));
    }
}
