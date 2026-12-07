package com.cosmicchew.terminalmod.item;

/**
 * Universal posture and command modes for {@link com.cosmicchew.terminalmod.entity.MekFollowerEntity}.
 */
public enum MekFollowerCommandMode {
    FOLLOW(0, "follow", "Follow"),
    HOLD(1, "hold", "Hold Position"),
    GUARD(2, "guard", "Guard Area"),
    CHARGE(3, "charge", "Return to Charge Pad");

    private final int index;
    private final String id;
    private final String label;

    MekFollowerCommandMode(int index, String id, String label) {
        this.index = index;
        this.id = id;
        this.label = label;
    }

    public int getIndex() {
        return index;
    }

    public String getId() {
        return id;
    }

    public String getLabel() {
        return label;
    }

    public MekFollowerCommandMode next() {
        MekFollowerCommandMode[] vals = values();
        return vals[(this.ordinal() + 1) % vals.length];
    }

    public static MekFollowerCommandMode byIndex(int idx) {
        MekFollowerCommandMode[] vals = values();
        if (idx < 0 || idx >= vals.length) return FOLLOW;
        return vals[idx];
    }
}
