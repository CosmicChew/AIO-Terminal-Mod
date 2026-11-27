package com.cosmicchew.terminalmod.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

public class KeyBindings {
    public static final String KEY_OPEN_TERMINAL = "key.terminalmod.open";

    public static final KeyMapping OPEN_TERMINAL_KEY = new KeyMapping(
            KEY_OPEN_TERMINAL,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_K,
            KeyMapping.Category.INVENTORY
    );
}
