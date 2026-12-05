package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class KeyBindings {
    public static final KeyMapping.Category AIO_TERMINAL_CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "aio_terminal"));

    public static final String KEY_OPEN_TERMINAL = "key.terminalmod.open";
    public static final String KEY_OPEN_MEK_TERMINAL = "key.terminalmod.open_mek_terminal";
    public static final String KEY_SONAR_PULSE = "key.terminalmod.sonar_pulse";

    public static final KeyMapping OPEN_TERMINAL_KEY = new KeyMapping(
            KEY_OPEN_TERMINAL,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_K,
            KeyMapping.Category.INVENTORY
    );

    public static final KeyMapping OPEN_MEK_TERMINAL_KEY = new KeyMapping(
            KEY_OPEN_MEK_TERMINAL,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_M,
            AIO_TERMINAL_CATEGORY
    );

    public static final KeyMapping SONAR_PULSE_KEY = new KeyMapping(
            KEY_SONAR_PULSE,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_V,
            AIO_TERMINAL_CATEGORY
    );
}
