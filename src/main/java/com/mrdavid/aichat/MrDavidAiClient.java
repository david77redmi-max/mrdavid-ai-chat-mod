package com.mrdavid.aichat;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class MrDavidAiClient implements ClientModInitializer {
    public static KeyBinding OPEN_CHAT_KEY;

    @Override
    public void onInitializeClient() {
        AiConfigAndMemory.load();

        OPEN_CHAT_KEY = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Открыть MrDavid AI Чат",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                "MrDavid AI"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            AiAgentController.tick(client);

            while (OPEN_CHAT_KEY.wasPressed()) {
                if (client.currentScreen == null) {
                    client.setScreen(new AiChatScreen());
                } else if (client.currentScreen instanceof AiChatScreen) {
                    client.currentScreen.close();
                }
            }
        });
    }
}
