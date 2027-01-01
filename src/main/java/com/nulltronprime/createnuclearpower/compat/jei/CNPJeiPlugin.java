package com.nulltronprime.createnuclearpower.compat.jei;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.phase.PhaseTable;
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
    public static final RecipeType<PhaseTable.Transition> PHASE_CHANGE =
            RecipeType.create(CreateNuclearPower.MOD_ID, "phase_change", PhaseTable.Transition.class);
    public static final RecipeType<PhaseTable.FreezeTransition> FREEZING =
            RecipeType.create(CreateNuclearPower.MOD_ID, "freezing", PhaseTable.FreezeTransition.class);
    public static final RecipeType<PhaseTable.MeltingTransition> MELTING =
            RecipeType.create(CreateNuclearPower.MOD_ID, "melting", PhaseTable.MeltingTransition.class);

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
                new ReactionChamberRecipeCategory(registration.getJeiHelpers().getGuiHelper(), maxRows),
                new PhaseTransitionCategory(registration.getJeiHelpers().getGuiHelper()),
                new FreezingCategory(registration.getJeiHelpers().getGuiHelper()),
                new MeltingCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(REACTION_CHAMBER, ReactionChamberRecipes.getRecipes());
        registration.addRecipes(PHASE_CHANGE, PhaseTable.transitions());
        registration.addRecipes(FREEZING, PhaseTable.freezeTransitions());
        registration.addRecipes(MELTING, PhaseTable.meltingTransitions());
        CreateNuclearPower.LOGGER.info("Registered {} reaction chamber recipes with JEI",
                ReactionChamberRecipes.getRecipes().size());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalysts(REACTION_CHAMBER, ModItems.REACTION_CHAMBER_ITEM.get());
        registration.addRecipeCatalysts(PHASE_CHANGE, ModItems.REACTION_CHAMBER_ITEM.get());
        registration.addRecipeCatalysts(PHASE_CHANGE, ModItems.GAS_TANK_ITEM.get());
        registration.addRecipeCatalysts(FREEZING, ModItems.REACTION_CHAMBER_ITEM.get());
        registration.addRecipeCatalysts(FREEZING, ModItems.GAS_TANK_ITEM.get());
        registration.addRecipeCatalysts(MELTING, ModItems.REACTION_CHAMBER_ITEM.get());
    }

}
