package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class KeyBindings {
    public static final KeyMapping.Category AIO_TERMINAL_CATEGORY =
            new KeyMapping.Category(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "aio_terminal"));

    public static final String KEY_OPEN_TERMINAL = "key.aioterminalmod.open";
    public static final String KEY_OPEN_MEK_TERMINAL = "key.aioterminalmod.open_mek_terminal";
    public static final String KEY_SONAR_PULSE = "key.aioterminalmod.sonar_pulse";
    public static final String KEY_TELEMETRY_VISOR = "key.aioterminalmod.telemetry_visor";
    public static final String KEY_OPEN_DIMENSIONAL_RIFT = "key.aioterminalmod.aio_open_dimensional_rift";
    public static final String KEY_CYCLE_RIFT_DIM = "key.aioterminalmod.aio_cycle_rift_dimension";
    public static final String KEY_CYCLE_FOLLOWER_MODE = "key.aioterminalmod.cycle_follower_mode";
    public static final String KEY_CYCLE_SQUAD_FORMATION = "key.aioterminalmod.cycle_squad_formation";
    public static final String KEY_SQUAD_TACTICAL_ORDER = "key.aioterminalmod.squad_tactical_order";
    public static final String KEY_FOCUS_LAST_CALLOUT = "key.aioterminalmod.focus_last_callout";
    public static final String KEY_TOGGLE_REPAIR_ZONE_WIREFRAME = "key.aioterminalmod.toggle_repair_zone_wireframe";
    public static final String KEY_BODYCAM_TOGGLE = "key.aioterminalmod.bodycam_toggle";
    public static final String KEY_BODYCAM_CYCLE_CHANNEL = "key.aioterminalmod.bodycam_cycle_channel";
    public static final String KEY_BODYCAM_CYCLE_VISION = "key.aioterminalmod.bodycam_cycle_vision";
    public static final String KEY_BODYCAM_CYCLE_ZOOM = "key.aioterminalmod.bodycam_cycle_zoom";
    public static final String KEY_BODYCAM_JUMP_ALERT = "key.aioterminalmod.bodycam_jump_alert";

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

    public static final KeyMapping TELEMETRY_VISOR_KEY = new KeyMapping(
            KEY_TELEMETRY_VISOR,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_B,
            AIO_TERMINAL_CATEGORY
    );

    public static final KeyMapping OPEN_DIMENSIONAL_RIFT_KEY = new KeyMapping(
            KEY_OPEN_DIMENSIONAL_RIFT,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R,
            AIO_TERMINAL_CATEGORY
    );

    public static final KeyMapping CYCLE_RIFT_DIM_KEY = new KeyMapping(
            KEY_CYCLE_RIFT_DIM,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_G,
            AIO_TERMINAL_CATEGORY
    );

    public static final KeyMapping CYCLE_FOLLOWER_MODE_KEY = new KeyMapping(
            KEY_CYCLE_FOLLOWER_MODE,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_H,
            AIO_TERMINAL_CATEGORY
    );

    public static final KeyMapping CYCLE_SQUAD_FORMATION_KEY = new KeyMapping(
            KEY_CYCLE_SQUAD_FORMATION,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            AIO_TERMINAL_CATEGORY
    );

    public static final KeyMapping SQUAD_TACTICAL_ORDER_KEY = new KeyMapping(
            KEY_SQUAD_TACTICAL_ORDER,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            AIO_TERMINAL_CATEGORY
    );

    public static final KeyMapping FOCUS_LAST_CALLOUT_KEY = new KeyMapping(
            KEY_FOCUS_LAST_CALLOUT,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            AIO_TERMINAL_CATEGORY
    );

    public static final KeyMapping TOGGLE_REPAIR_ZONE_WIREFRAME_KEY = new KeyMapping(
            KEY_TOGGLE_REPAIR_ZONE_WIREFRAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            AIO_TERMINAL_CATEGORY
    );

    public static final KeyMapping BODYCAM_TOGGLE_KEY = new KeyMapping(
            KEY_BODYCAM_TOGGLE,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_N,
            AIO_TERMINAL_CATEGORY
    );

    public static final KeyMapping BODYCAM_CYCLE_CHANNEL_KEY = new KeyMapping(
            KEY_BODYCAM_CYCLE_CHANNEL,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            AIO_TERMINAL_CATEGORY
    );

    public static final KeyMapping BODYCAM_CYCLE_VISION_KEY = new KeyMapping(
            KEY_BODYCAM_CYCLE_VISION,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            AIO_TERMINAL_CATEGORY
    );

    public static final KeyMapping BODYCAM_CYCLE_ZOOM_KEY = new KeyMapping(
            KEY_BODYCAM_CYCLE_ZOOM,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            AIO_TERMINAL_CATEGORY
    );

    public static final KeyMapping BODYCAM_JUMP_ALERT_KEY = new KeyMapping(
            KEY_BODYCAM_JUMP_ALERT,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            AIO_TERMINAL_CATEGORY
    );
}
