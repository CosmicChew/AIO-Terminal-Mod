package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.config.ServerConfig;
import net.minecraft.ChatFormatting;

public enum GeneratorTier {
    BASIC_SOLID(
            "terminal_generator",
            "Solid-Fuel Generator",
            FuelKind.SOLID_FURNACE,
            0,
            60,
            100_000,
            2_000,
            0xFF00E5FF,
            ChatFormatting.GRAY
    ),
    BASIC_FLUID(
            "fluid_generator",
            "Fluid Generator",
            FuelKind.MULTI_FLUID,
            20_000,
            100,
            250_000,
            2_000,
            0xFF00E5FF,
            ChatFormatting.AQUA
    ),
    COPPER(
            "copper_generator",
            "Copper Generator",
            FuelKind.LAVA_ONLY,
            40_000,
            500,
            500_000,
            25_000,
            0xFFE07A48,
            ChatFormatting.GOLD
    ),
    IRON(
            "iron_generator",
            "Iron Generator",
            FuelKind.LAVA_ONLY,
            80_000,
            1_200,
            1_000_000,
            50_000,
            0xFFD8DEE6,
            ChatFormatting.WHITE
    ),
    GOLD(
            "gold_generator",
            "Gold Generator",
            FuelKind.LAVA_ONLY,
            160_000,
            2_500,
            2_500_000,
            100_000,
            0xFFFFD23F,
            ChatFormatting.YELLOW
    ),
    EMERALD(
            "emerald_generator",
            "Emerald Generator",
            FuelKind.LAVA_ONLY,
            320_000,
            5_000,
            5_000_000,
            200_000,
            0xFF2ECC71,
            ChatFormatting.GREEN
    ),
    DIAMOND(
            "diamond_generator",
            "Diamond Generator",
            FuelKind.LAVA_ONLY,
            640_000,
            10_000,
            10_000_000,
            400_000,
            0xFF3CE8FF,
            ChatFormatting.AQUA
    ),
    NETHERITE(
            "netherite_generator",
            "Netherite Generator",
            FuelKind.LAVA_ONLY,
            1_280_000,
            25_000,
            25_000_000,
            1_000_000,
            0xFFB86BFF,
            ChatFormatting.DARK_PURPLE
    ),
    NETHER_STAR(
            "nether_star_generator",
            "Nether Star Generator",
            FuelKind.NETHER_STAR,
            0,
            100_000,
            100_000_000,
            4_000_000,
            0xFFFFF3B0,
            ChatFormatting.LIGHT_PURPLE
    );

    public enum FuelKind {
        SOLID_FURNACE,
        MULTI_FLUID,
        LAVA_ONLY,
        NETHER_STAR
    }

    private final String id;
    private final String displayName;
    private final FuelKind fuelKind;
    private final int tankCapacity;
    private final int baseFePerTick;
    private final int energyBuffer;
    private final int maxExtract;
    private final int accentColor;
    private final ChatFormatting chatColor;

    GeneratorTier(String id, String displayName, FuelKind fuelKind, int tankCapacity, int baseFePerTick, int energyBuffer, int maxExtract, int accentColor, ChatFormatting chatColor) {
        this.id = id;
        this.displayName = displayName;
        this.fuelKind = fuelKind;
        this.tankCapacity = tankCapacity;
        this.baseFePerTick = baseFePerTick;
        this.energyBuffer = energyBuffer;
        this.maxExtract = maxExtract;
        this.accentColor = accentColor;
        this.chatColor = chatColor;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public FuelKind getFuelKind() {
        return fuelKind;
    }

    public boolean isLavaOnly() {
        return fuelKind == FuelKind.LAVA_ONLY;
    }

    public boolean isNetherStar() {
        return fuelKind == FuelKind.NETHER_STAR;
    }

    public boolean isFluidBased() {
        return fuelKind == FuelKind.MULTI_FLUID || fuelKind == FuelKind.LAVA_ONLY;
    }

    public int getTankCapacity() {
        return tankCapacity;
    }

    public int getBaseFePerTick() {
        if (this == BASIC_SOLID) {
            return ServerConfig.getSolidGeneratorFePerTick();
        }
        if (this == BASIC_FLUID) {
            return ServerConfig.getFluidGeneratorLavaFePerTick();
        }
        return baseFePerTick;
    }

    public int getEnergyBuffer() {
        if (this == BASIC_SOLID) {
            return ServerConfig.getSolidGeneratorMaxEnergy();
        }
        return energyBuffer;
    }

    public int getMaxExtract() {
        return maxExtract;
    }

    public int getChargeSlotRate() {
        int configRate = ServerConfig.getGeneratorChargeSlotRate();
        if (this == BASIC_SOLID || this == BASIC_FLUID) {
            return configRate;
        }
        return Math.max(configRate, Math.min(maxExtract, Math.max(baseFePerTick * 4, 2_000)));
    }

    public int getAccentColor() {
        return accentColor;
    }

    public ChatFormatting getChatColor() {
        return chatColor;
    }

    public static GeneratorTier byOrdinal(int ordinal) {
        GeneratorTier[] vals = values();
        if (ordinal >= 0 && ordinal < vals.length) {
            return vals[ordinal];
        }
        return BASIC_SOLID;
    }
}
