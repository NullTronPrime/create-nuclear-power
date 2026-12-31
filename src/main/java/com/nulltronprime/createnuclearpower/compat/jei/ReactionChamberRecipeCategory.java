package com.nulltronprime.createnuclearpower.compat.jei;

import com.nulltronprime.createnuclearpower.reaction.ReactionChamberRecipe;
import com.nulltronprime.createnuclearpower.registry.ModFluids;
import com.nulltronprime.createnuclearpower.registry.ModItems;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ReactionChamberRecipeCategory extends AbstractRecipeCategory<ReactionChamberRecipe> {

    static final int WIDTH = 212;
    static final int MAX_COLUMNS = 4;
    static final int SLOT_STEP = 20;
    static final int START_Y = 8;
    static final int INPUT_X = 8;
    static final int OUTPUT_X = 124;
    static final int TEXT_COLOR = 0x404040;
    static final int CONTROLS_HEIGHT = 96;
    private static final int BOTTOM_MARGIN = 6;

    private final IDrawable arrow;

    public ReactionChamberRecipeCategory(IGuiHelper guiHelper, int maxRows) {
        super(CNPJeiPlugin.REACTION_CHAMBER,
                Component.translatable("block.create_nuclear_power.reaction_chamber"),
                guiHelper.createDrawableItemStack(new ItemStack(ModItems.REACTION_CHAMBER_ITEM.get())),
                WIDTH, heightFor(maxRows));
        this.arrow = guiHelper.getRecipeArrow();
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, ReactionChamberRecipe recipe, IFocusGroup focuses) {
        List<ReactionChamberRecipe.ItemInput> itemInputs = recipe.getItemInputs();
        List<ReactionChamberRecipe.FluidInput> fluidInputs = recipe.getFluidInputs();
        List<ItemStack> itemOutputs = recipe.getItemOutputs();
        List<FluidStack> fluidOutputs = recipe.getFluidOutputs();

        for (int i = 0; i < itemInputs.size(); i++) {
            ReactionChamberRecipe.ItemInput input = itemInputs.get(i);
            List<ItemStack> stacks = new ArrayList<>();
            for (ItemStack stack : input.ingredient().getItems()) {
                ItemStack display = stack.copy();
                display.setCount(input.count());
                stacks.add(display);
            }
            builder.addSlot(RecipeIngredientRole.INPUT, inputX(i), slotY(i))
                    .setStandardSlotBackground()
                    .addItemStacks(stacks);
        }
        for (int i = 0; i < fluidInputs.size(); i++) {
            int index = itemInputs.size() + i;
            FluidStack fluid = fluidInputs.get(i).fluid();
            var slot = builder.addSlot(RecipeIngredientRole.INPUT, inputX(index), slotY(index))
                    .setStandardSlotBackground();
            slot.addIngredient(NeoForgeTypes.FLUID_STACK, fluid);
            if (fluid.getFluid() == Fluids.WATER)
                slot.addIngredient(NeoForgeTypes.FLUID_STACK,
                        new FluidStack(ModFluids.DISTILLED_WATER.get(), fluid.getAmount()));
            slot.setFluidRenderer(fluid.getAmount(), false, 16, 16);
        }

        for (int i = 0; i < itemOutputs.size(); i++) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, outputX(i), slotY(i))
                    .setOutputSlotBackground()
                    .addItemStack(itemOutputs.get(i).copy());
        }
        for (int i = 0; i < fluidOutputs.size(); i++) {
            int index = itemOutputs.size() + i;
            FluidStack fluid = fluidOutputs.get(i);
            builder.addSlot(RecipeIngredientRole.OUTPUT, outputX(index), slotY(index))
                    .setOutputSlotBackground()
                    .addIngredient(NeoForgeTypes.FLUID_STACK, fluid)
                    .setFluidRenderer(fluid.getAmount(), false, 16, 16);
        }
    }

    @Override
    public void createRecipeExtras(IRecipeExtrasBuilder builder, ReactionChamberRecipe recipe, IFocusGroup focuses) {
        ReactionKineticsWidget widget = new ReactionKineticsWidget(recipe, controlsY(layoutRows(recipe)), getHeight());
        builder.addWidget(widget);
        builder.addInputHandler(widget);
    }

    @Override
    public void draw(ReactionChamberRecipe recipe, IRecipeSlotsView recipeSlotsView, GuiGraphics guiGraphics,
                     double mouseX, double mouseY) {
        int rows = layoutRows(recipe);
        int arrowX = (INPUT_X + MAX_COLUMNS * SLOT_STEP - 2 + OUTPUT_X) / 2 - arrow.getWidth() / 2;
        int arrowY = START_Y + rows * SLOT_STEP / 2 - arrow.getHeight() / 2;
        arrow.draw(guiGraphics, arrowX, arrowY);

        Component time = Component.translatable("create_nuclear_power.jei.reaction_chamber.time",
                formatTicks(recipe.getProcessingTime()),
                String.format(Locale.ROOT, "%,d", recipe.getProcessingTime()));
        int textX = (WIDTH - Minecraft.getInstance().font.width(time)) / 2;
        guiGraphics.drawString(Minecraft.getInstance().font, time, textX, timeY(rows), TEXT_COLOR, false);
    }

    @Override
    public ResourceLocation getRegistryName(ReactionChamberRecipe recipe) {
        return recipe.getId();
    }

    public static int layoutRows(ReactionChamberRecipe recipe) {
        int inputs = recipe.getItemInputs().size() + recipe.getFluidInputs().size();
        int outputs = recipe.getItemOutputs().size() + recipe.getFluidOutputs().size();
        return Math.max(1, Math.max(rows(inputs), rows(outputs)));
    }

    private static int rows(int ingredientCount) {
        return (ingredientCount + MAX_COLUMNS - 1) / MAX_COLUMNS;
    }

    private static int heightFor(int maxRows) {
        return controlsY(Math.max(1, maxRows)) + CONTROLS_HEIGHT + BOTTOM_MARGIN;
    }

    private static int timeY(int rows) {
        return START_Y + rows * SLOT_STEP + 3;
    }

    private static int controlsY(int rows) {
        return timeY(rows) + 12;
    }

    private static int inputX(int index) {
        return INPUT_X + (index % MAX_COLUMNS) * SLOT_STEP;
    }

    private static int outputX(int index) {
        return OUTPUT_X + (index % MAX_COLUMNS) * SLOT_STEP;
    }

    private static int slotY(int index) {
        return START_Y + (index / MAX_COLUMNS) * SLOT_STEP;
    }

    private static String formatTicks(int ticks) {
        long seconds = Math.max(1L, (ticks + 19L) / 20L);
        long days = seconds / 86400L;
        seconds %= 86400L;
        long hours = seconds / 3600L;
        seconds %= 3600L;
        long minutes = seconds / 60L;
        seconds %= 60L;
        StringBuilder builder = new StringBuilder();
        if (days > 0)
            builder.append(days).append("d ");
        if (hours > 0)
            builder.append(hours).append("h ");
        if (minutes > 0)
            builder.append(minutes).append("m ");
        if (seconds > 0 || builder.isEmpty())
            builder.append(seconds).append("s ");
        return builder.toString().trim();
    }
}
