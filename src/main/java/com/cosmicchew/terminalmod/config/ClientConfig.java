package com.cosmicchew.terminalmod.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public class ClientConfig {
    public enum CalloutVerbosity {
        OFF,
        CRITICAL_ONLY,
        WARNINGS_AND_CRITICAL,
        ALL_TACTICAL
    }

    public enum PipResolution {
        LOW_96x54(96, 54),
        MEDIUM_128x72(128, 72),
        HIGH_160x90(160, 90),
        ULTRA_192x108(192, 108),
        DEFAULT_200x112(200, 112);

        private final int width;
        private final int height;

        PipResolution(int width, int height) {
            this.width = width;
            this.height = height;
        }

        public int getWidth() { return width; }
        public int getHeight() { return height; }
    }

    public enum PipCorner {
        TOP_RIGHT,
        TOP_LEFT,
        BOTTOM_RIGHT,
        BOTTOM_LEFT
    }

    public static final ModConfigSpec SPEC;

    // [rendering]
    private static final ModConfigSpec.IntValue TANK_FLUID_RENDER_DISTANCE;
    private static final ModConfigSpec.BooleanValue PIP_SHOW_REPAIR_DRONE_WIREFRAME;
    private static final ModConfigSpec.BooleanValue PIP_SHOW_REPAIR_DRONE_GHOST_BLOCKS;

    // [bodycam]
    public static final ModConfigSpec.BooleanValue ALLOW_SELF_BODYCAM_PREVIEW;
    private static final ModConfigSpec.IntValue LIVE_CAM_RENDER_WIDTH;
    private static final ModConfigSpec.IntValue LIVE_CAM_RENDER_HEIGHT;
    private static final ModConfigSpec.IntValue LIVE_CAM_RANGE;
    private static final ModConfigSpec.IntValue LIVE_CAM_FPS_CAP;
    private static final ModConfigSpec.BooleanValue LIVE_CAM_SMOOTH_FILTERING;
    private static final ModConfigSpec.IntValue RELAY_CAPTURE_WIDTH;
    private static final ModConfigSpec.IntValue RELAY_CAPTURE_HEIGHT;

    // [bodycam_pip]
    private static final ModConfigSpec.EnumValue<PipResolution> BODYCAM_PIP_RESOLUTION;
    private static final ModConfigSpec.IntValue BODYCAM_PIP_FPS;
    private static final ModConfigSpec.EnumValue<PipCorner> BODYCAM_PIP_CORNER;
    private static final ModConfigSpec.DoubleValue BODYCAM_PIP_SCALE;
    private static final ModConfigSpec.BooleanValue BODYCAM_SHOW_SCANLINES;
    private static final ModConfigSpec.IntValue BODYCAM_MAX_GRID_STREAMS;
    private static final ModConfigSpec.BooleanValue BODYCAM_SHOW_TARGET_CALLOUTS;
    private static final ModConfigSpec.BooleanValue BODYCAM_SHOW_NEUTRAL_CALLOUTS;
    private static final ModConfigSpec.BooleanValue BODYCAM_MOTION_ALERT_SOUND;
    private static final ModConfigSpec.IntValue RELAY_CAPTURE_FPS;
    private static final ModConfigSpec.DoubleValue RELAY_RESOLUTION_SCALE;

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

        builder.comment("Personal eye-level Tactical Bodycam HUD settings").push("bodycam");
        ALLOW_SELF_BODYCAM_PREVIEW = builder
                .comment("Optional solo-testing toggle: allow viewing your own camera in the personal bodycam HUD pane (default false)")
                .define("allowSelfBodycamPreview", false);
        LIVE_CAM_RENDER_WIDTH = builder
                .comment("Internal sampling width in pixels for local textured LIVE CAM mode (default 240, range 160-480)")
                .defineInRange("liveCamRenderWidth", 240, 160, 480);
        LIVE_CAM_RENDER_HEIGHT = builder
                .comment("Internal sampling height in pixels for local textured LIVE CAM mode (default 135, range 90-270)")
                .defineInRange("liveCamRenderHeight", 135, 90, 270);
        LIVE_CAM_RANGE = builder
                .comment("Maximum block raycast distance for local LIVE CAM mode (default 40, range 24-64)")
                .defineInRange("liveCamRange", 40, 24, 64);
        LIVE_CAM_FPS_CAP = builder
                .comment("Frame rate cap in FPS for local LIVE CAM rendering (default 24, range 10-60)")
                .defineInRange("liveCamFpsCap", 24, 10, 60);
        LIVE_CAM_SMOOTH_FILTERING = builder
                .comment("Enable linear texture filtering (GL_LINEAR) when scaling the LIVE CAM buffer into the 200x112 HUD viewport")
                .define("liveCamSmoothFiltering", true);
        RELAY_CAPTURE_WIDTH = builder
                .comment("Outgoing capture width in pixels for cross-dimension/long-range SIGNAL RELAY frames (default 256, range 128-426)")
                .defineInRange("relayCaptureWidth", 256, 128, 426);
        RELAY_CAPTURE_HEIGHT = builder
                .comment("Outgoing capture height in pixels for cross-dimension/long-range SIGNAL RELAY frames (default 144, range 72-240)")
                .defineInRange("relayCaptureHeight", 144, 72, 240);
        builder.pop();

        builder.comment("AIO Mek Suit Helmet Tactical Bodycam offscreen PiP HUD preferences").push("bodycam_pip");
        BODYCAM_PIP_RESOLUTION = builder
                .comment("Offscreen ray-marched PiP texture resolution (LOW_96x54, MEDIUM_128x72, HIGH_160x90, ULTRA_192x108, DEFAULT_200x112)")
                .defineEnum("bodycamPipResolution", PipResolution.DEFAULT_200x112);
        BODYCAM_PIP_FPS = builder
                .comment("Maximum offscreen PiP refresh rate in frames per second (FPS cap)")
                .defineInRange("bodycamPipFps", 15, 5, 30);
        BODYCAM_PIP_CORNER = builder
                .comment("Screen corner anchor for the Bodycam PiP HUD viewport (TOP_RIGHT, TOP_LEFT, BOTTOM_RIGHT, BOTTOM_LEFT)")
                .defineEnum("bodycamPipCorner", PipCorner.TOP_RIGHT);
        BODYCAM_PIP_SCALE = builder
                .comment("HUD viewport scale multiplier (0.6 - 2.0)")
                .defineInRange("bodycamPipScale", 1.0, 0.6, 2.0);
        BODYCAM_SHOW_SCANLINES = builder
                .comment("Overlay subtle tactical visor scanlines inside the Bodycam PiP viewport")
                .define("bodycamShowScanlines", true);
        BODYCAM_MAX_GRID_STREAMS = builder
                .comment("Maximum simultaneous live PiP streams rendered in the AIO Tactical Table 2x2 grid (1-4)")
                .defineInRange("bodycamMaxGridStreams", 4, 1, 4);
        BODYCAM_SHOW_TARGET_CALLOUTS = builder
                .comment("Draw tactical corner-bracket target callout boxes (Hostile / Squad) inside PiP viewports")
                .define("bodycamShowTargetCallouts", true);
        BODYCAM_SHOW_NEUTRAL_CALLOUTS = builder
                .comment("Include amber callout brackets for neutral/passive living entities inside PiP viewports")
                .define("bodycamShowNeutralCallouts", false);
        BODYCAM_MOTION_ALERT_SOUND = builder
                .comment("Play a subtle client audio chime when an armed Bodycam/Drone motion detector triggers")
                .define("bodycamMotionAlertSound", true);
        RELAY_CAPTURE_FPS = builder
                .comment("Preferred Signal Relay offscreen capture rate in FPS (1-20, capped by server relayMaxFps)")
                .defineInRange("relayCaptureFps", 10, 1, 20);
        RELAY_RESOLUTION_SCALE = builder
                .comment("Resolution scale multiplier for outgoing Signal Relay capture frames (0.5 - 1.0 of 160x90 base)")
                .defineInRange("relayResolutionScale", 1.0, 0.5, 1.0);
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

    public static boolean isAllowSelfBodycamPreview() {
        try {
            if (SPEC.isLoaded()) return ALLOW_SELF_BODYCAM_PREVIEW.get();
        } catch (Exception ignored) {}
        return false;
    }

    public static int getLiveCamRenderWidth() {
        try {
            if (SPEC.isLoaded()) return Math.max(160, Math.min(480, LIVE_CAM_RENDER_WIDTH.get()));
        } catch (Exception ignored) {}
        return 240;
    }

    public static int getLiveCamRenderHeight() {
        try {
            if (SPEC.isLoaded()) return Math.max(90, Math.min(270, LIVE_CAM_RENDER_HEIGHT.get()));
        } catch (Exception ignored) {}
        return 135;
    }

    public static int getLiveCamRange() {
        try {
            if (SPEC.isLoaded()) return Math.max(24, Math.min(64, LIVE_CAM_RANGE.get()));
        } catch (Exception ignored) {}
        return 40;
    }

    public static int getLiveCamFpsCap() {
        try {
            if (SPEC.isLoaded()) return Math.max(10, Math.min(60, LIVE_CAM_FPS_CAP.get()));
        } catch (Exception ignored) {}
        return 24;
    }

    public static boolean isLiveCamSmoothFiltering() {
        try {
            if (SPEC.isLoaded()) return LIVE_CAM_SMOOTH_FILTERING.get();
        } catch (Exception ignored) {}
        return true;
    }

    public static int getRelayCaptureWidth() {
        try {
            if (SPEC.isLoaded()) return Math.max(128, Math.min(426, RELAY_CAPTURE_WIDTH.get()));
        } catch (Exception ignored) {}
        return 256;
    }

    public static int getRelayCaptureHeight() {
        try {
            if (SPEC.isLoaded()) return Math.max(72, Math.min(240, RELAY_CAPTURE_HEIGHT.get()));
        } catch (Exception ignored) {}
        return 144;
    }

    public static PipResolution getBodycamPipResolution() {
        try {
            if (SPEC.isLoaded()) return BODYCAM_PIP_RESOLUTION.get();
        } catch (Exception ignored) {}
        return PipResolution.DEFAULT_200x112;
    }

    public static int getBodycamPipFps() {
        try {
            if (SPEC.isLoaded()) return BODYCAM_PIP_FPS.get();
        } catch (Exception ignored) {}
        return 15;
    }

    public static PipCorner getBodycamPipCorner() {
        try {
            if (SPEC.isLoaded()) return BODYCAM_PIP_CORNER.get();
        } catch (Exception ignored) {}
        return PipCorner.TOP_RIGHT;
    }

    public static double getBodycamPipScale() {
        try {
            if (SPEC.isLoaded()) return BODYCAM_PIP_SCALE.get();
        } catch (Exception ignored) {}
        return 1.0;
    }

    public static boolean isBodycamShowScanlines() {
        try {
            if (SPEC.isLoaded()) return BODYCAM_SHOW_SCANLINES.get();
        } catch (Exception ignored) {}
        return true;
    }

    public static int getBodycamMaxGridStreams() {
        try {
            if (SPEC.isLoaded()) return BODYCAM_MAX_GRID_STREAMS.get();
        } catch (Exception ignored) {}
        return 4;
    }

    public static boolean isBodycamShowTargetCallouts() {
        try {
            if (SPEC.isLoaded()) return BODYCAM_SHOW_TARGET_CALLOUTS.get();
        } catch (Exception ignored) {}
        return true;
    }

    public static boolean isBodycamShowNeutralCallouts() {
        try {
            if (SPEC.isLoaded()) return BODYCAM_SHOW_NEUTRAL_CALLOUTS.get();
        } catch (Exception ignored) {}
        return false;
    }

    public static boolean isBodycamMotionAlertSound() {
        try {
            if (SPEC.isLoaded()) return BODYCAM_MOTION_ALERT_SOUND.get();
        } catch (Exception ignored) {}
        return true;
    }

    public static int getRelayCaptureFps() {
        try {
            if (SPEC.isLoaded()) return Math.max(1, Math.min(20, RELAY_CAPTURE_FPS.get()));
        } catch (Exception ignored) {}
        return 10;
    }

    public static double getRelayResolutionScale() {
        try {
            if (SPEC.isLoaded()) return Math.max(0.5, Math.min(1.0, RELAY_RESOLUTION_SCALE.get()));
        } catch (Exception ignored) {}
        return 1.0;
    }
}
