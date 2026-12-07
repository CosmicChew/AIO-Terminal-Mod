package com.cosmicchew.terminalmod.item;

import net.minecraft.util.ARGB;

/**
 * Defines the 5 swappable Mind-Chip AI behavior packages for {@link com.cosmicchew.terminalmod.entity.MekFollowerEntity}.
 */
public enum MindChipType {
    COMBAT("combat", "Combat", ARGB.color(255, 255, 85, 45), 0xFFFF552D),
    MINER("miner", "Mining & Gather", ARGB.color(255, 245, 158, 11), 0xFFF59E0B),
    LOGISTICS("logistics", "Logistics & Restock", ARGB.color(255, 0, 229, 255), 0xFF00E5FF),
    MEDIC("medic", "Medic & Support", ARGB.color(255, 16, 185, 129), 0xFF10B981),
    SENTRY("sentry", "Recon & Sentry", ARGB.color(255, 168, 85, 247), 0xFFA855F7);

    private final String id;
    private final String displayName;
    private final int visorArgb;
    private final int guiColor;

    MindChipType(String id, String displayName, int visorArgb, int guiColor) {
        this.id = id;
        this.displayName = displayName;
        this.visorArgb = visorArgb;
        this.guiColor = guiColor;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getVisorArgb() {
        return visorArgb;
    }

    public int getGuiColor() {
        return guiColor;
    }

    public static MindChipType byIndex(int idx) {
        MindChipType[] vals = values();
        if (idx < 0 || idx >= vals.length) return null;
        return vals[idx];
    }
}
