package com.example.autochat;

import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.regex.Pattern;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class AutoChat implements ClientModInitializer {
    private static final int MIN_SECONDS = 5;
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("autochat.properties");

    private static final long FLASH_MILLIS = 3000;
    // Matches "Name -> You:" with any kind of arrow, "From Name:" and "Name whispers to you:"
    private static final Pattern PRIVATE = Pattern.compile(
        "^([^:]{1,60}?(->|[>\\u00bb\\u2192\\u21d2\\u2794\\u279c\\u279d\\u279e\\u27a1\\u27a4\\u27f6])[^\\p{L}:]{0,6}(you|me)(?!\\p{L})"
        + "|\\[?From [^:]{1,40}:|\\S{1,40} whispers to you:)",
        Pattern.CASE_INSENSITIVE);

    private long flashUntil = 0;
    private String message = "";
    private int seconds = 15;
    private boolean running = false;
    private int ticks = 0;

    @Override
    public void onInitializeClient() {
        load();

        KeyMapping menuKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.autochat.menu", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_BRACKET, KeyMapping.Category.MISC));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menuKey.consumeClick()) {
                if (client.screen == null) client.setScreen(new AutoChatScreen(this));
            }
        });

        // Vanilla /msg
        ClientReceiveMessageEvents.CHAT.register((text, signed, sender, params, time) -> {
            if (params.chatType().is(ChatType.MSG_COMMAND_INCOMING) || isPrivate(text)) flash();
        });
        // Server plugins that send private messages as system text
        ClientReceiveMessageEvents.GAME.register((text, overlay) -> {
            if (!overlay && isPrivate(text)) flash();
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("autochat", "flash"), (graphics, delta) -> {
            if (System.currentTimeMillis() < flashUntil) {
                graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), 0xA000FF00);
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);

        // Never keep running after leaving a world or server
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> running = false);
    }

    private void tick(Minecraft client) {
        if (!running || client.player == null) return;
        if (++ticks < seconds * 20) return;
        ticks = 0;

        if (message.startsWith("/")) {
            client.player.connection.sendCommand(message.substring(1));
        } else {
            client.player.connection.sendChat(message);
        }
    }

    private void flash() {
        flashUntil = System.currentTimeMillis() + FLASH_MILLIS;
        Minecraft.getInstance().getSoundManager()
            .play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 1.0F));
    }

    private static boolean isPrivate(Component text) {
        if (text.getContents() instanceof TranslatableContents t
                && t.getKey().equals("commands.message.display.incoming")) return true;
        return PRIVATE.matcher(text.getString().replaceAll("\u00a7.", "").trim()).find();
    }

    String message() { return message; }
    int seconds() { return seconds; }
    boolean running() { return running; }

    void apply(String newMessage, int newSeconds) {
        message = newMessage;
        if (newSeconds != seconds) ticks = 0;
        seconds = Math.max(MIN_SECONDS, newSeconds);
        save();
    }

    void setRunning(boolean value) {
        running = value && !message.isBlank();
        ticks = 0;
    }

    private void load() {
        if (!Files.exists(FILE)) return;
        try (Reader reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
            Properties p = new Properties();
            p.load(reader);
            message = p.getProperty("message", "");
            seconds = Math.max(MIN_SECONDS, Integer.parseInt(p.getProperty("seconds", "15")));
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("[AutoChat] Could not load config: " + e.getMessage());
        }
    }

    private void save() {
        Properties p = new Properties();
        p.setProperty("message", message);
        p.setProperty("seconds", String.valueOf(seconds));
        try (Writer writer = Files.newBufferedWriter(FILE, StandardCharsets.UTF_8)) {
            p.store(writer, "AutoChat settings");
        } catch (IOException e) {
            System.err.println("[AutoChat] Could not save config: " + e.getMessage());
        }
    }
}
