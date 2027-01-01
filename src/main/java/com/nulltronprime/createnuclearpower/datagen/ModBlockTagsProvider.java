package com.nulltronprime.createnuclearpower.datagen;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.registry.ModBlocks;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.tags.BlockTags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

import java.util.concurrent.CompletableFuture;

public class ModBlockTagsProvider extends BlockTagsProvider {

    public ModBlockTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider,
                                 ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, CreateNuclearPower.MOD_ID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(BlockTags.NEEDS_STONE_TOOL)
                .add(ModBlocks.EXAMPLE_ORE.get());

        tag(BlockTags.NEEDS_IRON_TOOL)
                .add(ModBlocks.EXAMPLE_BLOCK.get());

        tag(BlockTags.MINEABLE_WITH_PICKAXE)
                .add(ModBlocks.EXAMPLE_ORE.get())
                .add(ModBlocks.EXAMPLE_BLOCK.get())
                .add(ModBlocks.GAS_TANK.get())
                .add(ModBlocks.GAS_PIPE.get())
                .add(ModBlocks.GAS_PUMP.get())
                .add(ModBlocks.ANDESITE_CENTRIFUGE.get())
                .add(ModBlocks.CREATIVE_GAS_TANK.get())
                .add(ModBlocks.REACTION_CHAMBER.get())
                .add(ModBlocks.TEST_HEATER.get())
                .add(ModBlocks.PRECISION_BURNER.get())
                .add(ModBlocks.RELIEF_VALVE.get())
                .add(ModBlocks.CENTRIFUGE_BASE.get())
                .add(ModBlocks.CENTRIFUGE_CYLINDER.get())
                .add(ModBlocks.CENTRIFUGE_MANIFOLD.get());
    }
}
