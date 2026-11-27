package com.cosmicchew.terminalmod.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public class ClientConfig {
    public static final ModConfigSpec SPEC;

    // [rendering]
    private static final ModConfigSpec.IntValue TANK_FLUID_RENDER_DISTANCE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("Client rendering configurations").push("rendering");
        TANK_FLUID_RENDER_DISTANCE = builder
                .comment("Maximum render distance in blocks for internal multiblock tank fluid")
                .defineInRange("tankFluidRenderDistance", 128, 32, 512);
        builder.pop();

        SPEC = builder.build();
    }

    public static int getTankFluidRenderDistance() {
        try {
            if (SPEC.isLoaded()) return TANK_FLUID_RENDER_DISTANCE.get();
        } catch (Exception ignored) {}
        return 128;
    }
}
