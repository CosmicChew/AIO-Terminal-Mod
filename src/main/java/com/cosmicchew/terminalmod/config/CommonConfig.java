package com.cosmicchew.terminalmod.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Common configuration file (aioterminalmod-common.toml) for Phase 4 AIO Mek Suit balance values.
 */
public class CommonConfig {
    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.DoubleValue MEK_SUIT_BREAKING_POWER_MULTIPLIER;
    private static final ModConfigSpec.BooleanValue MEK_SUIT_HARVEST_ABOVE_NETHERITE;
    private static final ModConfigSpec.IntValue MEK_SUIT_MINING_FE_COST;
    private static final ModConfigSpec.IntValue MEK_SUIT_SOLAR_FE_PER_TICK;
    private static final ModConfigSpec.IntValue MEK_SUIT_NUCLEAR_FE_PER_TICK;
    private static final ModConfigSpec.IntValue MEK_SUIT_INVENTORY_SHARE_FE_PER_TICK;
    private static final ModConfigSpec.IntValue SONAR_PULSE_FE_COST;
    private static final ModConfigSpec.IntValue SONAR_PULSE_COOLDOWN_TICKS;
    private static final ModConfigSpec.IntValue SONAR_PULSE_SCAN_RADIUS;
    private static final ModConfigSpec.IntValue SONAR_PULSE_DURATION_TICKS;
    private static final ModConfigSpec.IntValue MEK_SUIT_TRUE_INVISIBILITY_FE_PER_TICK;
    private static final ModConfigSpec.IntValue MEK_SUIT_STANDARD_INVISIBILITY_FE_PER_TICK;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("AIO Mek Suit balance, breaking power, and modular charging configuration").push("mek_suit");
        MEK_SUIT_BREAKING_POWER_MULTIPLIER = builder
                .comment("Mining speed multiplier granted while wearing a full powered AIO Mek Suit")
                .defineInRange("mekSuitBreakingPowerMultiplier", 2.5, 1.0, 20.0);
        MEK_SUIT_HARVEST_ABOVE_NETHERITE = builder
                .comment("Whether a full powered AIO Mek Suit can harvest blocks above Netherite tier (including all drill-gated ores)")
                .define("mekSuitHarvestAboveNetherite", true);
        MEK_SUIT_MINING_FE_COST = builder
                .comment("FE consumed from the worn AIO Mek Suit per block broken with powered breaking assistance")
                .defineInRange("mekSuitMiningFeCost", 250, 0, 100_000);
        MEK_SUIT_SOLAR_FE_PER_TICK = builder
                .comment("FE generated per tick by the Mek Suit Solar Charging Module in clear daylight with sky access")
                .defineInRange("mekSuitSolarFePerTick", 2_000, 0, 1_000_000);
        MEK_SUIT_NUCLEAR_FE_PER_TICK = builder
                .comment("FE generated per tick continuously by the Mek Suit Nuclear Core Module in any dimension")
                .defineInRange("mekSuitNuclearFePerTick", 15_000, 0, 10_000_000);
        MEK_SUIT_INVENTORY_SHARE_FE_PER_TICK = builder
                .comment("Maximum FE/t passively shared from Solar/Nuclear-tier AIO Mek Suit pieces to rechargeable FE/AE/J items in the player's inventory")
                .defineInRange("mekSuitInventoryShareFePerTick", 10_000, 0, 10_000_000);
        SONAR_PULSE_FE_COST = builder
                .comment("FE consumed from the worn AIO Mek Suit per Sonar Pulse activation")
                .defineInRange("sonarPulseFeCost", 5_000, 0, 1_000_000);
        SONAR_PULSE_COOLDOWN_TICKS = builder
                .comment("Cooldown in ticks between Sonar Pulse activations (20 ticks = 1 second)")
                .defineInRange("sonarPulseCooldownTicks", 200, 0, 12_000);
        SONAR_PULSE_SCAN_RADIUS = builder
                .comment("Scan radius in blocks for the Sonar Pulse Card")
                .defineInRange("sonarPulseScanRadius", 32, 4, 64);
        SONAR_PULSE_DURATION_TICKS = builder
                .comment("Highlight duration in ticks for Sonar Pulse targets (600 ticks = 30 seconds)")
                .defineInRange("sonarPulseDurationTicks", 600, 20, 6_000);
        MEK_SUIT_TRUE_INVISIBILITY_FE_PER_TICK = builder
                .comment("FE/t consumed while True Invisibility is active (requires Solar or Nuclear module on Chestplate)")
                .defineInRange("mekSuitTrueInvisibilityFePerTick", 1_600, 0, 1_000_000);
        MEK_SUIT_STANDARD_INVISIBILITY_FE_PER_TICK = builder
                .comment("FE/t consumed while Standard Invisibility is active (Standard Chestplate without generator module)")
                .defineInRange("mekSuitStandardInvisibilityFePerTick", 250, 0, 1_000_000);
        builder.pop();

        SPEC = builder.build();
    }

    public static double getMekSuitBreakingPowerMultiplier() {
        try {
            if (SPEC.isLoaded()) return MEK_SUIT_BREAKING_POWER_MULTIPLIER.get();
        } catch (Exception ignored) {}
        return 2.5;
    }

    public static boolean isMekSuitHarvestAboveNetherite() {
        try {
            if (SPEC.isLoaded()) return MEK_SUIT_HARVEST_ABOVE_NETHERITE.get();
        } catch (Exception ignored) {}
        return true;
    }

    public static int getMekSuitMiningFeCost() {
        try {
            if (SPEC.isLoaded()) return MEK_SUIT_MINING_FE_COST.get();
        } catch (Exception ignored) {}
        return 250;
    }

    public static int getMekSuitSolarFePerTick() {
        try {
            if (SPEC.isLoaded()) return MEK_SUIT_SOLAR_FE_PER_TICK.get();
        } catch (Exception ignored) {}
        return 2_000;
    }

    public static int getMekSuitNuclearFePerTick() {
        try {
            if (SPEC.isLoaded()) return MEK_SUIT_NUCLEAR_FE_PER_TICK.get();
        } catch (Exception ignored) {}
        return 15_000;
    }

    public static int getMekSuitInventoryShareFePerTick() {
        try {
            if (SPEC.isLoaded()) return MEK_SUIT_INVENTORY_SHARE_FE_PER_TICK.get();
        } catch (Exception ignored) {}
        return 10_000;
    }

    public static int getSonarPulseFeCost() {
        try {
            if (SPEC.isLoaded()) return SONAR_PULSE_FE_COST.get();
        } catch (Exception ignored) {}
        return 5_000;
    }

    public static int getMekSuitTrueInvisibilityFePerTick() {
        try {
            if (SPEC.isLoaded()) return MEK_SUIT_TRUE_INVISIBILITY_FE_PER_TICK.get();
        } catch (Exception ignored) {}
        return 1_600;
    }

    public static int getMekSuitStandardInvisibilityFePerTick() {
        try {
            if (SPEC.isLoaded()) return MEK_SUIT_STANDARD_INVISIBILITY_FE_PER_TICK.get();
        } catch (Exception ignored) {}
        return 250;
    }

    public static int getSonarPulseCooldownTicks() {
        try {
            if (SPEC.isLoaded()) return SONAR_PULSE_COOLDOWN_TICKS.get();
        } catch (Exception ignored) {}
        return 200;
    }

    public static int getSonarPulseScanRadius() {
        try {
            if (SPEC.isLoaded()) return SONAR_PULSE_SCAN_RADIUS.get();
        } catch (Exception ignored) {}
        return 32;
    }

    public static int getSonarPulseDurationTicks() {
        try {
            if (SPEC.isLoaded()) return SONAR_PULSE_DURATION_TICKS.get();
        } catch (Exception ignored) {}
        return 600;
    }
}
