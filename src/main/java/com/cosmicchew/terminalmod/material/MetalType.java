package com.cosmicchew.terminalmod.material;

import net.minecraft.world.level.material.MapColor;

/**
 * Unified central enum for all real-world ores and metals (including Tin).
 * Drives registration of stone/deepslate ores, raw/metal storage blocks, raw ore, dust, ingot, nugget, and plate.
 */
public enum MetalType {
    TIN("tin", "Tin", "", HarvestTier.STONE, HammerTier.IRON, -24, 112, 9, 10, 3.0F, 4.5F, 5.0F, MapColor.METAL, 0xFFC5D2DC),
    ZINC("zinc", "Zinc", "Sphalerite", HarvestTier.IRON, HammerTier.IRON, 10, 60, 8, 8, 3.0F, 4.5F, 5.0F, MapColor.QUARTZ, 0xFFB5C4B9),
    LEAD("lead", "Lead", "Galena", HarvestTier.IRON, HammerTier.IRON, -32, 32, 8, 7, 3.5F, 5.0F, 5.5F, MapColor.COLOR_GRAY, 0xFF565B6B),
    ALUMINUM("aluminum", "Aluminum", "Bauxite", HarvestTier.IRON, HammerTier.IRON, 32, 90, 9, 9, 3.0F, 4.5F, 5.0F, MapColor.SNOW, 0xFFDDE4EB),
    SILVER("silver", "Silver", "Argentite", HarvestTier.IRON, HammerTier.IRON, -48, 16, 7, 6, 3.5F, 5.0F, 5.5F, MapColor.SNOW, 0xFFE6EEF5),
    NICKEL("nickel", "Nickel", "Pentlandite", HarvestTier.IRON, HammerTier.STEEL, -48, 16, 7, 6, 3.5F, 5.0F, 5.5F, MapColor.SAND, 0xFFC9C3A8),
    LITHIUM("lithium", "Lithium", "Spodumene", HarvestTier.DIAMOND, HammerTier.STEEL, -32, 20, 6, 5, 4.0F, 5.5F, 5.5F, MapColor.COLOR_PINK, 0xFFE6C8D2),
    TITANIUM("titanium", "Titanium", "Rutile", HarvestTier.NETHERITE, HammerTier.TITANIUM, -48, -8, 6, 4, 12.0F, 16.0F, 10.0F, MapColor.METAL, 0xFFB0BED0),
    TUNGSTEN("tungsten", "Tungsten", "Wolframite", HarvestTier.TITANIUM_DRILL, HammerTier.TUNGSTEN_CARBIDE, -64, -32, 5, 4, 18.0F, 22.0F, 14.0F, MapColor.COLOR_BLACK, 0xFF474C54),
    URANIUM("uranium", "Uranium", "Pitchblende", HarvestTier.TITANIUM_DRILL, HammerTier.TITANIUM, -64, -24, 5, 3, 16.0F, 20.0F, 12.0F, MapColor.COLOR_LIGHT_GREEN, 0xFF69B84A);

    private final String id;
    private final String displayName;
    private final String mineralName;
    private final HarvestTier harvestTier;
    private final HammerTier hammerTier;
    private final int minY;
    private final int maxY;
    private final int veinSize;
    private final int veinsPerChunk;
    private final float oreHardness;
    private final float deepslateOreHardness;
    private final float blockHardness;
    private final MapColor mapColor;
    private final int color;

    MetalType(
            String id,
            String displayName,
            String mineralName,
            HarvestTier harvestTier,
            HammerTier hammerTier,
            int minY,
            int maxY,
            int veinSize,
            int veinsPerChunk,
            float oreHardness,
            float deepslateOreHardness,
            float blockHardness,
            MapColor mapColor,
            int color
    ) {
        this.id = id;
        this.displayName = displayName;
        this.mineralName = mineralName;
        this.harvestTier = harvestTier;
        this.hammerTier = hammerTier;
        this.minY = minY;
        this.maxY = maxY;
        this.veinSize = veinSize;
        this.veinsPerChunk = veinsPerChunk;
        this.oreHardness = oreHardness;
        this.deepslateOreHardness = deepslateOreHardness;
        this.blockHardness = blockHardness;
        this.mapColor = mapColor;
        this.color = color;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getMineralName() {
        return mineralName;
    }

    public HarvestTier getHarvestTier() {
        return harvestTier;
    }

    public HammerTier getHammerTier() {
        return hammerTier;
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

    public float getBlockHardness() {
        return blockHardness;
    }

    public MapColor getMapColor() {
        return mapColor;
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

    public String getRawBlockId() {
        return "raw_" + id + "_block";
    }

    public String getStorageBlockId() {
        return id + "_block";
    }

    public String getRawItemId() {
        return "raw_" + id;
    }

    public String getDustId() {
        return id + "_dust";
    }

    public String getIngotId() {
        return id + "_ingot";
    }

    public String getNuggetId() {
        return id + "_nugget";
    }

    public String getPlateId() {
        return id + "_plate";
    }
}
