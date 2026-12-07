package com.cosmicchew.terminalmod.item;

/**
 * Tactical squad formations for multi-follower {@link com.cosmicchew.terminalmod.entity.MekFollowerEntity} control.
 */
public enum SquadFormation {
    FREE_ROAM(0, "free_roam", "FREE", "Free Roam"),
    WEDGE(1, "wedge", "WEDGE", "Wedge"),
    PERIMETER_RING(2, "perimeter_ring", "RING", "Perimeter Ring"),
    ESCORT_LINE(3, "escort_line", "LINE", "Escort Line");

    private final int index;
    private final String id;
    private final String shortLabel;
    private final String displayName;

    SquadFormation(int index, String id, String shortLabel, String displayName) {
        this.index = index;
        this.id = id;
        this.shortLabel = shortLabel;
        this.displayName = displayName;
    }

    public int getIndex() {
        return index;
    }

    public String getId() {
        return id;
    }

    public String getShortLabel() {
        return shortLabel;
    }

    public String getDisplayName() {
        return displayName;
    }

    public SquadFormation next() {
        SquadFormation[] vals = values();
        return vals[(this.ordinal() + 1) % vals.length];
    }

    public static SquadFormation byIndex(int idx) {
        SquadFormation[] vals = values();
        if (idx < 0 || idx >= vals.length) return FREE_ROAM;
        return vals[idx];
    }
}
