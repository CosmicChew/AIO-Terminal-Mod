package com.cosmicchew.terminalmod.material;

import net.minecraft.world.level.material.MapColor;

/**
 * Central enum for all real-world industrial fluids.
 * Drives registration of NeoForge FluidTypes, BaseFlowingFluid source/flowing fluids,
 * LiquidBlocks, BucketItems, client fluid models, and common tags.
 */
public enum FluidType {
    CRUDE_OIL("crude_oil", "Crude Oil", 1400, 4000, 300, 12, 3, 2, false, 0xFF1E1B18, MapColor.COLOR_BLACK),
    NAPHTHA("naphtha", "Naphtha", 750, 800, 300, 4, 5, 1, true, 0xDCE8DF96, MapColor.COLOR_YELLOW),
    ETHYLENE("ethylene", "Ethylene", 500, 500, 290, 3, 5, 1, true, 0xB8CBEAE6, MapColor.COLOR_LIGHT_BLUE),
    LIQUID_POLYMER("liquid_polymer", "Liquid Polymer", 1200, 2800, 310, 10, 3, 2, false, 0xFFD8DCE2, MapColor.COLOR_LIGHT_GRAY),
    SULFURIC_ACID("sulfuric_acid", "Sulfuric Acid", 1840, 1500, 310, 6, 4, 1, true, 0xDCC6E24A, MapColor.COLOR_LIGHT_GREEN),
    HYDRAULIC_FLUID("hydraulic_fluid", "Hydraulic Fluid", 900, 1800, 305, 7, 4, 1, true, 0xE2C94A26, MapColor.COLOR_RED),
    HEAVY_WATER("heavy_water", "Heavy Water", 1107, 1100, 300, 5, 4, 1, true, 0xD21A6C8F, MapColor.COLOR_CYAN),
    LATEX("latex", "Latex", 1150, 2500, 300, 9, 3, 2, false, 0xFFF2ECE0, MapColor.QUARTZ);

    private final String id;
    private final String displayName;
    private final int density;
    private final int viscosity;
    private final int temperature;
    private final int tickRate;
    private final int slopeFindDistance;
    private final int levelDecreasePerBlock;
    private final boolean translucent;
    private final int argbColor;
    private final MapColor mapColor;

    FluidType(
            String id,
            String displayName,
            int density,
            int viscosity,
            int temperature,
            int tickRate,
            int slopeFindDistance,
            int levelDecreasePerBlock,
            boolean translucent,
            int argbColor,
            MapColor mapColor
    ) {
        this.id = id;
        this.displayName = displayName;
        this.density = density;
        this.viscosity = viscosity;
        this.temperature = temperature;
        this.tickRate = tickRate;
        this.slopeFindDistance = slopeFindDistance;
        this.levelDecreasePerBlock = levelDecreasePerBlock;
        this.translucent = translucent;
        this.argbColor = argbColor;
        this.mapColor = mapColor;
    }

    public String getId() {
        return id;
    }

    public String getFlowingId() {
        return "flowing_" + id;
    }

    public String getBucketId() {
        return id + "_bucket";
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getDensity() {
        return density;
    }

    public int getViscosity() {
        return viscosity;
    }

    public int getTemperature() {
        return temperature;
    }

    public int getTickRate() {
        return tickRate;
    }

    public int getSlopeFindDistance() {
        return slopeFindDistance;
    }

    public int getLevelDecreasePerBlock() {
        return levelDecreasePerBlock;
    }

    public boolean isTranslucent() {
        return translucent;
    }

    public int getArgbColor() {
        return argbColor;
    }

    public MapColor getMapColor() {
        return mapColor;
    }
}
