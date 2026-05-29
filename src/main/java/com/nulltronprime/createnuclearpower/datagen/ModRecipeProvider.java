package com.nulltronprime.createnuclearpower.datagen;

import com.nulltronprime.createnuclearpower.registry.ModBlocks;
import com.nulltronprime.createnuclearpower.registry.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.*;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.concurrent.CompletableFuture;

public class ModRecipeProvider extends RecipeProvider {

    public ModRecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(output, lookupProvider);
    }

    @Override
    protected void buildRecipes(RecipeOutput output) {
        ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModBlocks.EXAMPLE_BLOCK.get())
                .pattern("GGG")
                .pattern("GGG")
                .pattern("GGG")
                .define('G', ModItems.EXAMPLE_GEM.get())
                .unlockedBy("has_gem", has(ModItems.EXAMPLE_GEM.get()))
                .save(output);

        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.EXAMPLE_GEM.get(), 9)
                .requires(ModBlocks.EXAMPLE_BLOCK.get())
                .unlockedBy("has_block", has(ModBlocks.EXAMPLE_BLOCK.get()))
                .save(output, "create_nuclear_power:example_gem_from_block");

        SimpleCookingRecipeBuilder.smelting(
                        Ingredient.of(ModItems.EXAMPLE_RAW_ORE.get()),
                        RecipeCategory.MISC,
                        ModItems.EXAMPLE_GEM.get(),
                        0.7f,
                        200
                )
                .unlockedBy("has_raw_ore", has(ModItems.EXAMPLE_RAW_ORE.get()))
                .save(output, "create_nuclear_power:example_gem_smelting");

        SimpleCookingRecipeBuilder.blasting(
                        Ingredient.of(ModItems.EXAMPLE_RAW_ORE.get()),
                        RecipeCategory.MISC,
                        ModItems.EXAMPLE_GEM.get(),
                        0.7f,
                        100
                )
                .unlockedBy("has_raw_ore", has(ModItems.EXAMPLE_RAW_ORE.get()))
                .save(output, "create_nuclear_power:example_gem_blasting");

        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.EXAMPLE_SWORD.get())
                .pattern(" G ")
                .pattern(" G ")
                .pattern(" S ")
                .define('G', ModItems.EXAMPLE_GEM.get())
                .define('S', net.minecraft.world.item.Items.STICK)
                .unlockedBy("has_gem", has(ModItems.EXAMPLE_GEM.get()))
                .save(output);
    }
}
