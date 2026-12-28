package com.nulltronprime.createnuclearpower.compat.jei;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.reaction.ReactionChamberRecipe;
import com.nulltronprime.createnuclearpower.reaction.ReactionChamberRecipes;
import com.nulltronprime.createnuclearpower.registry.ModItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.resources.ResourceLocation;

@JeiPlugin
public class CNPJeiPlugin implements IModPlugin {

    public static final RecipeType<ReactionChamberRecipe> REACTION_CHAMBER =
            RecipeType.create(CreateNuclearPower.MOD_ID, "reaction_chamber", ReactionChamberRecipe.class);

    private static final ResourceLocation PLUGIN_UID =
            ResourceLocation.fromNamespaceAndPath(CreateNuclearPower.MOD_ID, "jei");

    @Override
    public ResourceLocation getPluginUid() {
        return PLUGIN_UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        int maxRows = 1;
        for (ReactionChamberRecipe recipe : ReactionChamberRecipes.getRecipes())
            maxRows = Math.max(maxRows, ReactionChamberRecipeCategory.layoutRows(recipe));
        registration.addRecipeCategories(
                new ReactionChamberRecipeCategory(registration.getJeiHelpers().getGuiHelper(), maxRows));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(REACTION_CHAMBER, ReactionChamberRecipes.getRecipes());
        CreateNuclearPower.LOGGER.info("Registered {} reaction chamber recipes with JEI",
                ReactionChamberRecipes.getRecipes().size());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalysts(REACTION_CHAMBER, ModItems.REACTION_CHAMBER_ITEM.get());
    }

}
