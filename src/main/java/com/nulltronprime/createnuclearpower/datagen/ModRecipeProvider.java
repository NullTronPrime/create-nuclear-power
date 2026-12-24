package com.nulltronprime.createnuclearpower.datagen;

import com.nulltronprime.createnuclearpower.registry.ModBlocks;
import com.nulltronprime.createnuclearpower.registry.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.Tags;

import java.util.concurrent.CompletableFuture;

public class ModRecipeProvider extends RecipeProvider {

    public ModRecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
        super(output, lookupProvider);
    }

    private Item createItem(String path) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("create", path));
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
                .define('S', Items.STICK)
                .unlockedBy("has_gem", has(ModItems.EXAMPLE_GEM.get()))
                .save(output);

        Item fluidTank = createItem("fluid_tank");
        Item fluidPipe = createItem("fluid_pipe");
        Item cogwheel = createItem("cogwheel");

        if (fluidTank != null) {
            ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModBlocks.GAS_TANK.get(), 1)
                    .pattern("IPI")
                    .pattern("ITI")
                    .pattern("IPI")
                    .define('I', Tags.Items.INGOTS_IRON)
                    .define('P', Items.IRON_BARS)
                    .define('T', fluidTank)
                    .unlockedBy("has_fluid_tank", has(fluidTank))
                    .save(output);
        }

        if (fluidPipe != null) {
            ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModBlocks.GAS_PIPE.get(), 4)
                    .pattern("PIP")
                    .define('I', Tags.Items.INGOTS_IRON)
                    .define('P', fluidPipe)
                    .unlockedBy("has_fluid_pipe", has(fluidPipe))
                    .save(output);
        }

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModBlocks.GAS_PUMP.get(), 1)
                .pattern(" I ")
                .pattern("PCP")
                .pattern(" I ")
                .define('I', Tags.Items.INGOTS_IRON)
                .define('P', ModBlocks.GAS_PIPE.get())
                .define('C', cogwheel != null ? cogwheel : Items.IRON_INGOT)
                .unlockedBy("has_gas_pipe", has(ModBlocks.GAS_PIPE.get()))
                .save(output);

        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModBlocks.REACTION_CHAMBER.get(), 1)
                .pattern("GRG")
                .pattern("CTC")
                .pattern("GRG")
                .define('G', Tags.Items.GLASS_BLOCKS)
                .define('R', Tags.Items.INGOTS_IRON)
                .define('C', cogwheel != null ? cogwheel : Items.IRON_INGOT)
                .define('T', ModBlocks.GAS_TANK.get())
                .unlockedBy("has_gas_tank", has(ModBlocks.GAS_TANK.get()))
                .save(output);
    }
}
