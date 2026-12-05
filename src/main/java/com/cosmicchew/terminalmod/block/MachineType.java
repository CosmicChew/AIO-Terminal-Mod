package com.cosmicchew.terminalmod.block;

/**
 * Processing machine families registered across all four {@link MachineTier}s.
 */
public enum MachineType {
    ALLOY_SMELTER("alloy_smelter", "Alloy Smelter"),
    LIQUID_MIXER("liquid_mixer", "Liquid Mixer"),
    CENTRIFUGE("centrifuge", "Centrifuge"),
    CRYSTALLIZER("crystallizer", "Crystallizer"),
    SLICER("slicer", "Slicer"),
    ELECTROLYZER("electrolyzer", "Electrolyzer"),
    DISTILLATION_REFINERY("distillation_refinery", "Distillation Refinery");

    private final String id;
    private final String displayName;

    MachineType(String id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getBlockId(MachineTier tier) {
        return tier.getId() + "_" + id;
    }
}
