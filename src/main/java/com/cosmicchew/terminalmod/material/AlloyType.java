package com.cosmicchew.terminalmod.material;

import net.minecraft.world.level.material.MapColor;

/**
 * Central enum for all real-world alloys.
 * Drives registration of ingot, nugget, dust, plate, and storage block.
 */
public enum AlloyType {
    BRONZE("bronze", "Bronze", HarvestTier.STONE, HammerTier.IRON, 5.0F, MapColor.COLOR_ORANGE, 0xFFCD7F32),
    BRASS("brass", "Brass", HarvestTier.STONE, HammerTier.IRON, 5.0F, MapColor.GOLD, 0xFFD6B54C),
    STEEL("steel", "Steel", HarvestTier.IRON, HammerTier.STEEL, 6.5F, MapColor.COLOR_GRAY, 0xFF6B737E),
    FERRO_COPPER("ferro_copper", "Ferro-Copper", HarvestTier.IRON, HammerTier.STEEL, 5.5F, MapColor.TERRACOTTA_ORANGE, 0xFFB86E52),
    SOLDER("solder", "Solder", HarvestTier.STONE, HammerTier.IRON, 4.5F, MapColor.METAL, 0xFF9EA6B0),
    ELECTRUM("electrum", "Electrum", HarvestTier.IRON, HammerTier.STEEL, 5.5F, MapColor.GOLD, 0xFFF2E27D),
    INVAR("invar", "Invar", HarvestTier.IRON, HammerTier.STEEL, 6.5F, MapColor.QUARTZ, 0xFFA2AAA0),
    TUNGSTEN_CARBIDE("tungsten_carbide", "Tungsten Carbide", HarvestTier.DIAMOND, HammerTier.TUNGSTEN_CARBIDE, 15.0F, MapColor.COLOR_BLACK, 0xFF373C47);

    private final String id;
    private final String displayName;
    private final HarvestTier harvestTier;
    private final HammerTier hammerTier;
    private final float blockHardness;
    private final MapColor mapColor;
    private final int color;

    AlloyType(
            String id,
            String displayName,
            HarvestTier harvestTier,
            HammerTier hammerTier,
            float blockHardness,
            MapColor mapColor,
            int color
    ) {
        this.id = id;
        this.displayName = displayName;
        this.harvestTier = harvestTier;
        this.hammerTier = hammerTier;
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

    public HarvestTier getHarvestTier() {
        return harvestTier;
    }

    public HammerTier getHammerTier() {
        return hammerTier;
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

    public String getStorageBlockId() {
        return id + "_block";
    }

    public String getIngotId() {
        return id + "_ingot";
    }

    public String getNuggetId() {
        return id + "_nugget";
    }

    public String getDustId() {
        return id + "_dust";
    }

    public String getPlateId() {
        return id + "_plate";
    }
}
