package com.cosmicchew.terminalmod.material;

/**
 * Vanilla metals that receive plate items and hammer-forging recipes in Terminal Mod.
 */
public enum VanillaPlateType {
    COPPER("copper", "Copper", HammerTier.IRON, 0xFFD67850),
    IRON("iron", "Iron", HammerTier.IRON, 0xFFD8D8D8),
    GOLD("gold", "Gold", HammerTier.STEEL, 0xFFF5D442),
    NETHERITE("netherite", "Netherite", HammerTier.TUNGSTEN_CARBIDE, 0xFF474044);

    private final String id;
    private final String displayName;
    private final HammerTier hammerTier;
    private final int color;

    VanillaPlateType(String id, String displayName, HammerTier hammerTier, int color) {
        this.id = id;
        this.displayName = displayName;
        this.hammerTier = hammerTier;
        this.color = color;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public HammerTier getHammerTier() {
        return hammerTier;
    }

    public int getColor() {
        return color;
    }

    public String getPlateId() {
        return id + "_plate";
    }
}
