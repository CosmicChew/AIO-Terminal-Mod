package com.cosmicchew.terminalmod.block.entity;

public enum PipeMode {
    EXTRACT("Extract"),
    REQUEST("Request"),
    PASSIVE("Passive");

    private final String label;

    PipeMode(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static PipeMode fromOrdinal(int ordinal) {
        if (ordinal >= 0 && ordinal < values().length) {
            return values()[ordinal];
        }
        return PASSIVE;
    }
}
