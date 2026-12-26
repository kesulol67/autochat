package com.example.autochat;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class AutoChatScreen extends Screen {
    private final AutoChat mod;
    private EditBox messageBox;
    private EditBox secondsBox;

    AutoChatScreen(AutoChat mod) {
        super(Component.literal("AutoChat"));
        this.mod = mod;
    }

    @Override
    protected void init() {
        int x = width / 2 - 100;
        int y = height / 2 - 60;

        // Keep what was typed if the window is resized
        String oldMessage = messageBox == null ? mod.message() : messageBox.getValue();
        String oldSeconds = secondsBox == null ? String.valueOf(mod.seconds()) : secondsBox.getValue();

        messageBox = new EditBox(font, x, y, 200, 20, Component.literal("Message"));
        messageBox.setMaxLength(256);
        messageBox.setValue(oldMessage);
        addRenderableWidget(messageBox);

        secondsBox = new EditBox(font, x, y + 36, 200, 20, Component.literal("Seconds"));
        secondsBox.setMaxLength(5);
        secondsBox.setValue(oldSeconds);
        addRenderableWidget(secondsBox);

        int[] presets = {10, 15, 20, 30};
        for (int i = 0; i < presets.length; i++) {
            String value = String.valueOf(presets[i]);
            addRenderableWidget(Button.builder(Component.literal(value + "s"), b -> secondsBox.setValue(value))
                .bounds(x + i * 51, y + 60, 47, 20).build());
        }

        addRenderableWidget(Button.builder(Component.literal(mod.running() ? "Stop" : "Start"), b -> {
            save();
            mod.setRunning(!mod.running());
            b.setMessage(Component.literal(mod.running() ? "Stop" : "Start"));
        }).bounds(x, y + 90, 98, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Save & close"), b -> onClose())
            .bounds(x + 102, y + 90, 98, 20).build());
    }

    private void save() {
        int seconds = mod.seconds();
        try {
            seconds = Integer.parseInt(secondsBox.getValue().trim());
        } catch (NumberFormatException ignored) {
            // keep the old time
        }
        mod.apply(messageBox.getValue(), seconds);
        secondsBox.setValue(String.valueOf(mod.seconds()));
    }

    @Override
    public void onClose() {
        save();
        super.onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        super.render(graphics, mouseX, mouseY, delta);
        int x = width / 2 - 100;
        int y = height / 2 - 60;
        graphics.drawCenteredString(font, title, width / 2, y - 28, 0xFFFFFFFF);
        graphics.drawString(font, "Message", x, y - 11, 0xFFAAAAAA);
        graphics.drawString(font, "Seconds (5 or more)", x, y + 25, 0xFFAAAAAA);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
