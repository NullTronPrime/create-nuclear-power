package com.nulltronprime.createnuclearpower.client;

import com.nulltronprime.createnuclearpower.network.SetTestHeaterPayload;
import com.nulltronprime.createnuclearpower.registry.ModBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public class TestHeaterScreen extends Screen {

    private static final Component LABEL =
            Component.translatable("create_nuclear_power.test_heater.temperature");

    private final BlockPos pos;
    private final float celsius;
    private EditBox input;

    private TestHeaterScreen(BlockPos pos, float celsius) {
        super(ModBlocks.TEST_HEATER.get().getName());
        this.pos = pos;
        this.celsius = celsius;
    }

    public static void open(BlockPos pos, float celsius) {
        Minecraft.getInstance().setScreen(new TestHeaterScreen(pos, celsius));
    }

    @Override
    protected void init() {
        String text = input == null ? Integer.toString(Math.round(celsius)) : input.getValue();
        input = new EditBox(font, width / 2 - 50, height / 2 - 10, 100, 20, LABEL);
        input.setMaxLength(6);
        input.setFilter(value -> value.matches("-?[0-9]*"));
        input.setValue(text);
        addRenderableWidget(input);
        setInitialFocus(input);
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> apply())
                .bounds(width / 2 - 50, height / 2 + 18, 100, 20).build());
    }

    private void apply() {
        try {
            PacketDistributor.sendToServer(new SetTestHeaterPayload(pos, Integer.parseInt(input.getValue())));
        } catch (NumberFormatException exception) {
            return;
        }
        onClose();
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            apply();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 40, 0xFFFFFF);
        graphics.drawCenteredString(font, LABEL, width / 2, height / 2 - 24, 0xA0A0A0);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
