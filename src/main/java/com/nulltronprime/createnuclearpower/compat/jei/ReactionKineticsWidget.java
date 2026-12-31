package com.nulltronprime.createnuclearpower.compat.jei;

import com.mojang.blaze3d.platform.InputConstants;
import com.nulltronprime.createnuclearpower.reaction.ReactionChamberRecipe;
import com.nulltronprime.createnuclearpower.reaction.ReactionKinetics;
import com.nulltronprime.createnuclearpower.reaction.ReactionThermodynamics;
import com.nulltronprime.createnuclearpower.gas.GasPressure;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.inputs.IJeiInputHandler;
import mezz.jei.api.gui.inputs.IJeiUserInput;
import mezz.jei.api.gui.widgets.IRecipeWidget;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.network.chat.Component;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Locale;

public class ReactionKineticsWidget implements IRecipeWidget, IJeiInputHandler {

    private static final int ROW_TEMPERATURE = 0;
    private static final int ROW_PRESSURE = 13;
    private static final int ROW_RATE_TICK = 28;
    private static final int ROW_RATE_SECOND = 39;
    private static final int ROW_CONDITIONS = 52;
    private static final int ROW_ENTHALPY = 63;
    private static final int ROW_GIBBS = 74;
    private static final int ROW_NOTE = 85;
    private static final int BUTTON_SIZE = 11;
    private static final int MINUS_X = 158;
    private static final int PLUS_X = 174;
    private static final int EDIT_WIDTH = 155;
    private static final int TEXT_COLOR = ReactionChamberRecipeCategory.TEXT_COLOR;
    private static final int NOTE_COLOR = 0x606060;
    private static final int RATE_COLOR = 0x104080;
    private static final double MIN_TEMPERATURE_K = 1.0;
    private static final double MAX_TEMPERATURE_K = 5000.0;
    private static final double MIN_PRESSURE_KPA = 0.0;
    private static final double MAX_PRESSURE_KPA = 10000.0;
    private static final double TEMPERATURE_BUTTON_STEP = 10.0;
    private static final double PRESSURE_BUTTON_STEP = 10.0;
    private static final double TEMPERATURE_SCROLL_STEP = 1.0;
    private static final double PRESSURE_SCROLL_STEP = 1.0;
    private static final int MAX_EDIT_LENGTH = 10;

    private final ReactionChamberRecipe recipe;
    private final int controlsY;
    private final int categoryHeight;
    private final boolean hasGasInputs;
    private final boolean pressureActive;

    private double temperatureK = ReactionKinetics.REFERENCE_TEMPERATURE_K;
    private double pressureKpa = ReactionKinetics.REFERENCE_PRESSURE_KPA;
    private Field focused = Field.NONE;
    private String input = "";
    private ClickTarget pressed = ClickTarget.NONE;

    public ReactionKineticsWidget(ReactionChamberRecipe recipe, int controlsY, int categoryHeight) {
        this.recipe = recipe;
        this.controlsY = controlsY;
        this.categoryHeight = categoryHeight;
        this.hasGasInputs = ReactionKinetics.hasGasInputs(recipe);
        this.pressureActive = ReactionKinetics.pressureOrder(recipe) > 0.0;
    }

    @Override
    public ScreenPosition getPosition() {
        return new ScreenPosition(0, controlsY);
    }

    @Override
    public ScreenRectangle getArea() {
        return new ScreenRectangle(0, 0, ReactionChamberRecipeCategory.WIDTH, categoryHeight);
    }

    @Override
    public void drawWidget(GuiGraphics guiGraphics, double mouseX, double mouseY) {
        Font font = Minecraft.getInstance().font;
        double rate = ReactionKinetics.hypotheticalRate(recipe, temperatureK, pressureKpa);

        drawField(guiGraphics, font, ROW_TEMPERATURE, temperatureText(), true, mouseX, mouseY);
        drawField(guiGraphics, font, ROW_PRESSURE, pressureText(), pressureActive, mouseX, mouseY);

        Component rateTick = Component.translatable("create_nuclear_power.jei.reaction_chamber.rate",
                formatRate(rate));
        Component rateSecond = Component.translatable("create_nuclear_power.jei.reaction_chamber.rate_second",
                formatRate(rate * 20.0));
        Component conditions = hasGasInputs
                ? Component.translatable("create_nuclear_power.jei.reaction_chamber.conditions",
                formatDecimal(recipe.getActivationEnergyKj(), 1))
                : Component.translatable("create_nuclear_power.jei.reaction_chamber.conditions_no_gas",
                formatDecimal(recipe.getActivationEnergyKj(), 1));
        Component note = !pressureActive
                ? Component.translatable("create_nuclear_power.jei.reaction_chamber.pressure_inactive")
                : Component.translatable("create_nuclear_power.jei.reaction_chamber.cap");
        Component enthalpy = Component.translatable("create_nuclear_power.jei.reaction_chamber.enthalpy",
                formatDecimal(recipe.getReactionEnthalpyKjPerBatch(), 1),
                Component.translatable(recipe.getReactionEnthalpyKjPerBatch() < 0.0
                        ? "create_nuclear_power.jei.reaction_chamber.exothermic"
                        : "create_nuclear_power.jei.reaction_chamber.endothermic"));
        Component gibbs;
        if (recipe.requiresExternalWork())
            gibbs = Component.translatable("create_nuclear_power.jei.reaction_chamber.gibbs_driven",
                    formatDecimal(ReactionThermodynamics.standardGibbsKj(recipe, temperatureK), 1));
        else if (Double.isFinite(ReactionThermodynamics.standardTransitionTemperatureK(recipe)))
            gibbs = Component.translatable("create_nuclear_power.jei.reaction_chamber.gibbs",
                    formatDecimal(ReactionThermodynamics.standardGibbsKj(recipe, temperatureK), 1),
                    formatDecimal(ReactionThermodynamics.standardTransitionTemperatureK(recipe), 0));
        else
            gibbs = Component.translatable("create_nuclear_power.jei.reaction_chamber.gibbs_no_transition",
                    formatDecimal(ReactionThermodynamics.standardGibbsKj(recipe, temperatureK), 1));

        guiGraphics.drawString(font, rateTick, 0, ROW_RATE_TICK, RATE_COLOR, false);
        guiGraphics.drawString(font, rateSecond, 0, ROW_RATE_SECOND, RATE_COLOR, false);
        guiGraphics.drawString(font, conditions, 0, ROW_CONDITIONS, NOTE_COLOR, false);
        if (recipe.hasThermodynamicData()) {
            guiGraphics.drawString(font, enthalpy, 0, ROW_ENTHALPY, NOTE_COLOR, false);
            guiGraphics.drawString(font, gibbs, 0, ROW_GIBBS, NOTE_COLOR, false);
        } else {
            guiGraphics.drawString(font,
                    Component.translatable("create_nuclear_power.jei.reaction_chamber.no_thermodynamics"),
                    0, ROW_ENTHALPY, NOTE_COLOR, false);
        }
        guiGraphics.drawString(font, note, 0, ROW_NOTE, NOTE_COLOR, false);
    }

    private Component temperatureText() {
        if (focused == Field.TEMPERATURE)
            return Component.translatable("create_nuclear_power.jei.reaction_chamber.temperature", input + "_");
        return Component.translatable("create_nuclear_power.jei.reaction_chamber.temperature",
                formatDecimal(temperatureK, 2));
    }

    private Component pressureText() {
        if (focused == Field.PRESSURE)
            return Component.translatable("create_nuclear_power.jei.reaction_chamber.pressure", input + "_");
        return Component.translatable("create_nuclear_power.jei.reaction_chamber.pressure",
                GasPressure.formatPressureKpa(pressureKpa));
    }

    private void drawField(GuiGraphics guiGraphics, Font font, int rowY, Component text, boolean enabled,
                           double mouseX, double mouseY) {
        guiGraphics.drawString(font, text, 0, rowY, enabled ? TEXT_COLOR : NOTE_COLOR, false);
        drawButton(guiGraphics, font, MINUS_X, rowY - 1, "-", enabled && isHovered(mouseX, mouseY, MINUS_X, rowY));
        drawButton(guiGraphics, font, PLUS_X, rowY - 1, "+", enabled && isHovered(mouseX, mouseY, PLUS_X, rowY));
    }

    private void drawButton(GuiGraphics guiGraphics, Font font, int x, int y, String symbol, boolean hovered) {
        int color = hovered ? 0xFF6488B0 : 0xFF505050;
        guiGraphics.fill(x, y, x + BUTTON_SIZE, y + BUTTON_SIZE, color);
        guiGraphics.drawCenteredString(font, symbol, x + BUTTON_SIZE / 2, y + 1, 0xFFFFFFFF);
    }

    private static boolean isHovered(double mouseX, double mouseY, int buttonX, int rowY) {
        return mouseX >= buttonX && mouseX < buttonX + BUTTON_SIZE
                && mouseY >= rowY - 1 && mouseY < rowY - 1 + BUTTON_SIZE;
    }

    @Override
    public void getTooltip(ITooltipBuilder tooltip, double mouseX, double mouseY) {
        if (mouseY >= ROW_TEMPERATURE && mouseY < ROW_PRESSURE)
            tooltip.add(Component.translatable("create_nuclear_power.jei.reaction_chamber.temperature_tooltip"));
        else if (mouseY >= ROW_PRESSURE && mouseY < ROW_RATE_TICK) {
            tooltip.add(Component.translatable(!pressureActive
                    ? "create_nuclear_power.jei.reaction_chamber.pressure_inactive_tooltip"
                    : "create_nuclear_power.jei.reaction_chamber.pressure_tooltip"));
        } else if (mouseY >= ROW_RATE_TICK && mouseY < ROW_ENTHALPY)
            tooltip.add(Component.translatable("create_nuclear_power.jei.reaction_chamber.rate_tooltip"));
        else if (mouseY >= ROW_ENTHALPY && mouseY < ROW_NOTE)
            tooltip.add(Component.translatable("create_nuclear_power.jei.reaction_chamber.thermodynamics_tooltip"));
        else if (mouseY >= ROW_NOTE)
            tooltip.add(Component.translatable("create_nuclear_power.jei.reaction_chamber.rate_tooltip"));
    }

    @Override
    public boolean handleInput(double mouseX, double mouseY, IJeiUserInput input) {
        InputConstants.Key key = input.getKey();
        if (key.getType() == InputConstants.Type.MOUSE) {
            if (key.getValue() != 0)
                return false;
            double localY = mouseY - controlsY;
            ClickTarget target = targetAt(mouseX, localY);
            if (input.isSimulate()) {
                pressed = target;
                return target != ClickTarget.NONE;
            }
            if (pressed == ClickTarget.NONE)
                return false;
            ClickTarget active = pressed;
            pressed = ClickTarget.NONE;
            if (target != active)
                return true;
            return click(active);
        }
        if (key.getType() == InputConstants.Type.KEYSYM && focused != Field.NONE) {
            handleKey(key.getValue());
            return true;
        }
        return false;
    }

    private ClickTarget targetAt(double x, double y) {
        if (y >= ROW_TEMPERATURE - 1 && y < ROW_TEMPERATURE - 1 + BUTTON_SIZE) {
            if (isButton(x, MINUS_X))
                return ClickTarget.TEMPERATURE_MINUS;
            if (isButton(x, PLUS_X))
                return ClickTarget.TEMPERATURE_PLUS;
        }
        if (pressureActive && y >= ROW_PRESSURE - 1 && y < ROW_PRESSURE - 1 + BUTTON_SIZE) {
            if (isButton(x, MINUS_X))
                return ClickTarget.PRESSURE_MINUS;
            if (isButton(x, PLUS_X))
                return ClickTarget.PRESSURE_PLUS;
        }
        if (isEditableRow(x, y, ROW_TEMPERATURE, true))
            return ClickTarget.TEMPERATURE_FIELD;
        if (isEditableRow(x, y, ROW_PRESSURE, pressureActive))
            return ClickTarget.PRESSURE_FIELD;
        return ClickTarget.NONE;
    }

    private static boolean isEditableRow(double x, double y, int rowY, boolean enabled) {
        return enabled && x >= 0 && x < EDIT_WIDTH && y >= rowY && y < rowY + 10;
    }

    private static boolean isButton(double x, int buttonX) {
        return x >= buttonX && x < buttonX + BUTTON_SIZE;
    }

    private boolean click(ClickTarget target) {
        return switch (target) {
            case TEMPERATURE_MINUS -> {
                clearEdit();
                adjustTemperature(-TEMPERATURE_BUTTON_STEP);
                yield true;
            }
            case TEMPERATURE_PLUS -> {
                clearEdit();
                adjustTemperature(TEMPERATURE_BUTTON_STEP);
                yield true;
            }
            case PRESSURE_MINUS -> {
                clearEdit();
                adjustPressure(-PRESSURE_BUTTON_STEP);
                yield true;
            }
            case PRESSURE_PLUS -> {
                clearEdit();
                adjustPressure(PRESSURE_BUTTON_STEP);
                yield true;
            }
            case TEMPERATURE_FIELD -> {
                focused = Field.TEMPERATURE;
                input = "";
                yield true;
            }
            case PRESSURE_FIELD -> {
                focused = Field.PRESSURE;
                input = "";
                yield true;
            }
            case NONE -> false;
        };
    }

    private void clearEdit() {
        focused = Field.NONE;
        input = "";
    }

    private void handleKey(int keyCode) {
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            focused = Field.NONE;
            input = "";
            return;
        }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER) {
            applyInput();
            return;
        }
        if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE) {
            if (!input.isEmpty())
                input = input.substring(0, input.length() - 1);
            return;
        }
        int digit = -1;
        if (keyCode >= org.lwjgl.glfw.GLFW.GLFW_KEY_0 && keyCode <= org.lwjgl.glfw.GLFW.GLFW_KEY_9)
            digit = keyCode - org.lwjgl.glfw.GLFW.GLFW_KEY_0;
        else if (keyCode >= org.lwjgl.glfw.GLFW.GLFW_KEY_KP_0 && keyCode <= org.lwjgl.glfw.GLFW.GLFW_KEY_KP_9)
            digit = keyCode - org.lwjgl.glfw.GLFW.GLFW_KEY_KP_0;
        if (digit >= 0) {
            if (input.length() < MAX_EDIT_LENGTH)
                input += digit;
            return;
        }
        if ((keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_PERIOD
                || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_KP_DECIMAL)
                && input.indexOf('.') < 0 && input.length() < MAX_EDIT_LENGTH)
            input += '.';
    }

    private void applyInput() {
        if (input.isEmpty()) {
            focused = Field.NONE;
            return;
        }
        try {
            double value = Double.parseDouble(input);
            if (focused == Field.TEMPERATURE)
                setTemperature(value);
            else if (focused == Field.PRESSURE)
                setPressure(value);
        } catch (NumberFormatException ignored) {
        }
        focused = Field.NONE;
        input = "";
    }

    @Override
    public boolean handleMouseScrolled(double mouseX, double mouseY, double scrollDeltaX, double scrollDeltaY) {
        if (scrollDeltaY == 0.0)
            return false;
        double localY = mouseY - controlsY;
        if (localY >= ROW_TEMPERATURE && localY < ROW_PRESSURE
                && (scrollDeltaY > 0.0 || temperatureK > MIN_TEMPERATURE_K)) {
            focused = Field.NONE;
            input = "";
            adjustTemperature(Math.copySign(TEMPERATURE_SCROLL_STEP, scrollDeltaY));
            return true;
        }
        if (pressureActive && localY >= ROW_PRESSURE && localY < ROW_RATE_TICK
                && (scrollDeltaY > 0.0 || pressureKpa > MIN_PRESSURE_KPA)) {
            focused = Field.NONE;
            input = "";
            adjustPressure(Math.copySign(PRESSURE_SCROLL_STEP, scrollDeltaY));
            return true;
        }
        return false;
    }

    private void adjustTemperature(double delta) {
        setTemperature(temperatureK + delta);
    }

    private void setTemperature(double value) {
        temperatureK = Math.max(MIN_TEMPERATURE_K, Math.min(MAX_TEMPERATURE_K, value));
        temperatureK = Math.round(temperatureK * 100.0) / 100.0;
    }

    private void adjustPressure(double delta) {
        setPressure(pressureKpa + delta);
    }

    private void setPressure(double value) {
        pressureKpa = Math.max(MIN_PRESSURE_KPA, Math.min(MAX_PRESSURE_KPA, value));
        pressureKpa = Math.round(pressureKpa * 100.0) / 100.0;
    }

    private static String formatDecimal(double value, int decimals) {
        return String.format(Locale.ROOT, "%." + decimals + "f", value);
    }

    private static String formatRate(double rate) {
        if (!Double.isFinite(rate))
            return "∞";
        if (rate == 0.0)
            return "0";
        if (rate >= 0.001 && rate < 100000.0)
            return new BigDecimal(Double.toString(rate)).round(new MathContext(4))
                    .stripTrailingZeros().toPlainString();
        return String.format(Locale.ROOT, "%.3e", rate);
    }

    private enum Field {
        NONE,
        TEMPERATURE,
        PRESSURE
    }

    private enum ClickTarget {
        NONE,
        TEMPERATURE_MINUS,
        TEMPERATURE_PLUS,
        TEMPERATURE_FIELD,
        PRESSURE_MINUS,
        PRESSURE_PLUS,
        PRESSURE_FIELD
    }
}
