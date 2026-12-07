package com.cosmicchew.terminalmod.item;

/**
 * Real-world chemistry tiers for hot-swappable AIO Constructor Robot modular Power Cells.
 */
public enum RobotPowerCellTier {
    LI_ION(
            0,
            "high_density_li_ion_cell",
            "Li-Ion",
            360_000,   // 15 min IRL at 20 FE/t
            15,
            1.00f,
            10,        // 2.0 blocks/sec
            300,
            0xFF38BDF8
    ),
    GRAPHENE(
            1,
            "solid_state_graphene_cell",
            "Graphene",
            720_000,   // 30 min IRL at 20 FE/t
            30,
            1.25f,
            6,         // ~3.3 blocks/sec
            450,
            0xFFA855F7
    ),
    CRYO_SUPERCAP(
            2,
            "supercapacitor_cryo_cell",
            "Cryo-Cap",
            1_440_000, // 60 min IRL at 20 FE/t
            60,
            1.50f,
            4,         // 5.0 blocks/sec
            600,
            0xFF22D3EE
    ),
    QUANTUM_CRYO(
            3,
            "aio_quantum_cryo_cell",
            "Quantum",
            2_880_000, // 120 min IRL (2 hours) at 20 FE/t
            120,
            1.75f,
            3,         // ~6.7 blocks/sec
            800,
            0xFFF472B6
    );

    private final int index;
    private final String registryId;
    private final String shortLabel;
    private final int maxEnergy;
    private final int runtimeMinutesIrl;
    private final float flightSpeedMultiplier;
    private final int placementIntervalTicks;
    private final int maxChargeIntake;
    private final int accentColor;

    RobotPowerCellTier(
            int index,
            String registryId,
            String shortLabel,
            int maxEnergy,
            int runtimeMinutesIrl,
            float flightSpeedMultiplier,
            int placementIntervalTicks,
            int maxChargeIntake,
            int accentColor
    ) {
        this.index = index;
        this.registryId = registryId;
        this.shortLabel = shortLabel;
        this.maxEnergy = maxEnergy;
        this.runtimeMinutesIrl = runtimeMinutesIrl;
        this.flightSpeedMultiplier = flightSpeedMultiplier;
        this.placementIntervalTicks = placementIntervalTicks;
        this.maxChargeIntake = maxChargeIntake;
        this.accentColor = accentColor;
    }

    public int getIndex() {
        return index;
    }

    public String getRegistryId() {
        return registryId;
    }

    public String getShortLabel() {
        return shortLabel;
    }

    public int getMaxEnergy() {
        return maxEnergy;
    }

    public int getRuntimeMinutesIrl() {
        return runtimeMinutesIrl;
    }

    public float getFlightSpeedMultiplier() {
        return flightSpeedMultiplier;
    }

    public int getPlacementIntervalTicks() {
        return placementIntervalTicks;
    }

    public int getMaxChargeIntake() {
        return maxChargeIntake;
    }

    public int getAccentColor() {
        return accentColor;
    }

    public String getBlocksPerSecondLabel() {
        float bps = 20.0f / placementIntervalTicks;
        return String.format("%.1f", bps);
    }

    public static RobotPowerCellTier byIndex(int index) {
        for (RobotPowerCellTier tier : values()) {
            if (tier.index == index) {
                return tier;
            }
        }
        return LI_ION;
    }
}
