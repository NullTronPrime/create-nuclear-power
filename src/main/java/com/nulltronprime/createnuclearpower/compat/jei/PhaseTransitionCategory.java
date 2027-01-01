package com.nulltronprime.createnuclearpower.compat.jei;

import com.nulltronprime.createnuclearpower.phase.PhaseTable;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Locale;

public class PhaseTransitionCategory extends AbstractRecipeCategory<PhaseTable.Transition> {

    static final int WIDTH = 128;
    static final int HEIGHT = 64;
    private final IDrawable arrow;

    public PhaseTransitionCategory(IGuiHelper guiHelper) {
        super(CNPJeiPlugin.PHASE_CHANGE,
                Component.translatable("create_nuclear_power.jei.phase_change"),
                guiHelper.createDrawableItemStack(com.nulltronprime.createnuclearpower.registry.ModItems.DISTILLED_WATER_BUCKET.get().getDefaultInstance()),
                WIDTH, HEIGHT);
        this.arrow = guiHelper.getRecipeArrow();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, PhaseTable.Transition recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.INPUT, 8, 8)
                .setStandardSlotBackground()
                .addIngredient(NeoForgeTypes.FLUID_STACK, recipe.input())
                .setFluidRenderer(1000, false, 16, 16);
        builder.addSlot(RecipeIngredientRole.OUTPUT, 86, 8)
                .setOutputSlotBackground()
                .addIngredient(NeoForgeTypes.FLUID_STACK, recipe.output())
                .setFluidRenderer(1000, false, 16, 16);
    }

    @Override
    public void draw(PhaseTable.Transition recipe, IRecipeSlotsView slots, GuiGraphics graphics,
                     double mouseX, double mouseY) {
        arrow.draw(graphics, 54, 12);
        Component label = Component.translatable(recipe.vaporization()
                        ? "create_nuclear_power.jei.phase.vaporizes"
                        : "create_nuclear_power.jei.phase.condenses",
                formatCelsius(recipe.temperatureK()));
        int x = (WIDTH - Minecraft.getInstance().font.width(label)) / 2;
        graphics.drawString(Minecraft.getInstance().font, label, x, 39, 0x404040, false);
    }

    @Override
    public ResourceLocation getRegistryName(PhaseTable.Transition recipe) {
        return recipe.id();
    }

    private static String formatCelsius(double kelvin) {
        return String.format(Locale.ROOT, "%.1f", kelvin - 273.15);
    }
}
