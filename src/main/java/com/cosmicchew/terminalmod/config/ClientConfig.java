package com.cosmicchew.terminalmod.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public class ClientConfig {
    public enum CalloutVerbosity {
        OFF,
        CRITICAL_ONLY,
        WARNINGS_AND_CRITICAL,
        ALL_TACTICAL
    }

    public static final ModConfigSpec SPEC;

    // [rendering]
    private static final ModConfigSpec.IntValue TANK_FLUID_RENDER_DISTANCE;
    private static final ModConfigSpec.BooleanValue PIP_SHOW_REPAIR_DRONE_WIREFRAME;
    private static final ModConfigSpec.BooleanValue PIP_SHOW_REPAIR_DRONE_GHOST_BLOCKS;

    // [mek_hud]
    private static final ModConfigSpec.EnumValue<CalloutVerbosity> MEK_HUD_CALLOUT_VERBOSITY;
    private static final ModConfigSpec.IntValue MEK_HUD_CALLOUT_DURATION_SECONDS;
    private static final ModConfigSpec.BooleanValue MEK_CALLOUT_SOUND_EFFECTS;
    private static final ModConfigSpec.BooleanValue MEK_MIRROR_CALLOUTS_TO_CHAT;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("Client rendering configurations").push("rendering");
        TANK_FLUID_RENDER_DISTANCE = builder
                .comment("Maximum render distance in blocks for internal multiblock tank fluid")
                .defineInRange("tankFluidRenderDistance", 128, 32, 512);
        PIP_SHOW_REPAIR_DRONE_WIREFRAME = builder
                .comment("Render holographic cyan Repair Drone snapshot zone wireframes and discrepancy highlights when enabled on a drone")
                .define("pipShowRepairDroneWireframe", true);
        PIP_SHOW_REPAIR_DRONE_GHOST_BLOCKS = builder
                .comment("Render translucent holographic ghost-block previews inside Repair Drone missing/mismatched block wireframes")
                .define("pipShowRepairDroneGhostBlocks", true);
        builder.pop();

        builder.comment("Mek Follower Telemetry Visor HUD callout settings").push("mek_hud");
        MEK_HUD_CALLOUT_VERBOSITY = builder
                .comment("HUD callout banner verbosity (OFF, CRITICAL_ONLY, WARNINGS_AND_CRITICAL, ALL_TACTICAL)")
                .defineEnum("mekHudCalloutVerbosity", CalloutVerbosity.WARNINGS_AND_CRITICAL);
        MEK_HUD_CALLOUT_DURATION_SECONDS = builder
                .comment("Duration in seconds each callout banner remains visible on the HUD")
                .defineInRange("mekHudCalloutDurationSeconds", 4, 2, 10);
        MEK_CALLOUT_SOUND_EFFECTS = builder
                .comment("Play a subtle audio cue when a Mek Follower callout banner appears")
                .define("mekCalloutSoundEffects", true);
        MEK_MIRROR_CALLOUTS_TO_CHAT = builder
                .comment("Mirror Mek Follower callouts to the player chat log")
                .define("mekMirrorCalloutsToChat", false);
        builder.pop();

        SPEC = builder.build();
    }

    public static int getTankFluidRenderDistance() {
        try {
            if (SPEC.isLoaded()) return TANK_FLUID_RENDER_DISTANCE.get();
        } catch (Exception ignored) {}
        return 128;
    }

    public static boolean isPipShowRepairDroneWireframe() {
        try {
            if (SPEC.isLoaded()) return PIP_SHOW_REPAIR_DRONE_WIREFRAME.get();
        } catch (Exception ignored) {}
        return true;
    }

    public static boolean isPipShowRepairDroneGhostBlocks() {
        try {
            if (SPEC.isLoaded()) return PIP_SHOW_REPAIR_DRONE_GHOST_BLOCKS.get();
        } catch (Exception ignored) {}
        return true;
    }

    public static CalloutVerbosity getMekHudCalloutVerbosity() {
        try {
            if (SPEC.isLoaded()) return MEK_HUD_CALLOUT_VERBOSITY.get();
        } catch (Exception ignored) {}
        return CalloutVerbosity.WARNINGS_AND_CRITICAL;
    }

    public static int getMekHudCalloutDurationSeconds() {
        try {
            if (SPEC.isLoaded()) return MEK_HUD_CALLOUT_DURATION_SECONDS.get();
        } catch (Exception ignored) {}
        return 4;
    }

    public static boolean isMekCalloutSoundEffects() {
        try {
            if (SPEC.isLoaded()) return MEK_CALLOUT_SOUND_EFFECTS.get();
        } catch (Exception ignored) {}
        return true;
    }

    public static boolean isMekMirrorCalloutsToChat() {
        try {
            if (SPEC.isLoaded()) return MEK_MIRROR_CALLOUTS_TO_CHAT.get();
        } catch (Exception ignored) {}
        return false;
    }
}
