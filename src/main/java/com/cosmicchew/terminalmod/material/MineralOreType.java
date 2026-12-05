package com.cosmicchew.terminalmod.material;

/**
 * Central enum for non-metal mineral and gem ores (stone + deepslate variants).
 */
public enum MineralOreType {
    GRAPHITE("graphite", "Graphite Ore", HarvestTier.IRON, -16, 48, 8, 7, 3.0F, 4.5F, 0xFF3A3D42),
    CORUNDUM("corundum", "Corundum Ore", HarvestTier.TUNGSTEN_DRILL, -64, -32, 5, 3, 24.0F, 28.0F, 0xFFC93055),
    KIMBERLITE("kimberlite", "Kimberlite Ore", HarvestTier.TUNGSTEN_DRILL, -64, -40, 4, 3, 28.0F, 32.0F, 0xFF7BE8E0);

    private final String id;
    private final String displayName;
    private final HarvestTier harvestTier;
    private final int minY;
    private final int maxY;
    private final int veinSize;
    private final int veinsPerChunk;
    private final float oreHardness;
    private final float deepslateOreHardness;
    private final int color;

    MineralOreType(
            String id,
            String displayName,
            HarvestTier harvestTier,
            int minY,
            int maxY,
            int veinSize,
            int veinsPerChunk,
            float oreHardness,
            float deepslateOreHardness,
            int color
    ) {
        this.id = id;
        this.displayName = displayName;
        this.harvestTier = harvestTier;
        this.minY = minY;
        this.maxY = maxY;
        this.veinSize = veinSize;
        this.veinsPerChunk = veinsPerChunk;
        this.oreHardness = oreHardness;
        this.deepslateOreHardness = deepslateOreHardness;
        this.color = color;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public HarvestTier getHarvestTier() {
        return harvestTier;
    }

    public int getMinY() {
        return minY;
    }

    public int getMaxY() {
        return maxY;
    }

    public int getVeinSize() {
        return veinSize;
    }

    public int getVeinsPerChunk() {
        return veinsPerChunk;
    }

    public float getOreHardness() {
        return oreHardness;
    }

    public float getDeepslateOreHardness() {
        return deepslateOreHardness;
    }

    public int getColor() {
        return color;
    }

    public String getOreId() {
        return id + "_ore";
    }

    public String getDeepslateOreId() {
        return "deepslate_" + id + "_ore";
    }
}
