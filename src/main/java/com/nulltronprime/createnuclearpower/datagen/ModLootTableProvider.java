package com.nulltronprime.createnuclearpower.datagen;

import com.nulltronprime.createnuclearpower.block.AndesiteCentrifugeBlock;
import com.nulltronprime.createnuclearpower.registry.ModBlocks;
import com.nulltronprime.createnuclearpower.registry.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

public class ModLootTableProvider extends LootTableProvider {

    public ModLootTableProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(output, Set.of(), List.of(
                new SubProviderEntry(ModBlockLoot::new, LootContextParamSets.BLOCK)
        ), lookupProvider);
    }

    private static class ModBlockLoot extends BlockLootSubProvider {

        protected ModBlockLoot(HolderLookup.Provider provider) {
            super(Set.of(), FeatureFlags.REGISTRY.allFlags(), provider);
        }

        @Override
        protected void generate() {
            add(ModBlocks.EXAMPLE_ORE.get(),
                    createOreDrop(ModBlocks.EXAMPLE_ORE.get(), ModItems.EXAMPLE_RAW_ORE.get()));

            dropSelf(ModBlocks.EXAMPLE_BLOCK.get());
            dropSelf(ModBlocks.GAS_TANK.get());
            dropSelf(ModBlocks.GAS_PIPE.get());
            dropSelf(ModBlocks.GAS_PUMP.get());
            add(ModBlocks.ANDESITE_CENTRIFUGE.get(), block -> createSinglePropConditionTable(
                    block, AndesiteCentrifugeBlock.PART, AndesiteCentrifugeBlock.Part.COGS));
            dropSelf(ModBlocks.CREATIVE_GAS_TANK.get());
            dropSelf(ModBlocks.REACTION_CHAMBER.get());
            dropSelf(ModBlocks.TEST_HEATER.get());
            dropSelf(ModBlocks.PRECISION_BURNER.get());
            dropSelf(ModBlocks.RELIEF_VALVE.get());
            dropSelf(ModBlocks.CENTRIFUGE_BASE.get());
            dropSelf(ModBlocks.CENTRIFUGE_CYLINDER.get());
            dropSelf(ModBlocks.CENTRIFUGE_MANIFOLD.get());
        }

        @Override
        protected Iterable<Block> getKnownBlocks() {
            return List.of(
                    ModBlocks.EXAMPLE_ORE.get(),
                    ModBlocks.EXAMPLE_BLOCK.get(),
                    ModBlocks.GAS_TANK.get(),
                    ModBlocks.GAS_PIPE.get(),
                    ModBlocks.GAS_PUMP.get(),
                    ModBlocks.ANDESITE_CENTRIFUGE.get(),
                    ModBlocks.CREATIVE_GAS_TANK.get(),
                    ModBlocks.REACTION_CHAMBER.get(),
                    ModBlocks.TEST_HEATER.get(),
                    ModBlocks.PRECISION_BURNER.get(),
                    ModBlocks.RELIEF_VALVE.get(),
                    ModBlocks.CENTRIFUGE_BASE.get(),
                    ModBlocks.CENTRIFUGE_CYLINDER.get(),
                    ModBlocks.CENTRIFUGE_MANIFOLD.get()
            );
        }
    }
}
