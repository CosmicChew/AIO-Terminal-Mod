package com.cosmicchew.terminalmod.menu;

public enum LeftPanel {
    NONE,
    UPGRADES,
    TRADING_HALL,
    FARM;

    public static LeftPanel fromOrdinal(int ordinal) {
        if (ordinal >= 0 && ordinal < values().length) {
            return values()[ordinal];
        }
        return NONE;
    }
}
