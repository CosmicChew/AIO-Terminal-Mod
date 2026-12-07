package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.config.ServerConfig;

public enum TankTier {
    BASIC("fluid_tank", "Fluid Storage Tank", 20_000L),
    COPPER("copper_fluid_tank", "Copper Fluid Tank", 40_000L),
    IRON("iron_fluid_tank", "Iron Fluid Tank", 80_000L),
    GOLD("gold_fluid_tank", "Gold Fluid Tank", 160_000L),
    EMERALD("emerald_fluid_tank", "Emerald Fluid Tank", 320_000L),
    DIAMOND("diamond_fluid_tank", "Diamond Fluid Tank", 640_000L),
    NETHERITE("netherite_fluid_tank", "Netherite Fluid Tank", 1_280_000L),
    CREATIVE("creative_fluid_tank", "Creative Fluid Tank", Integer.MAX_VALUE);

    private final String id;
    private final String displayName;
    private final long capacityPerBlock;

    TankTier(String id, String displayName, long capacityPerBlock) {
        this.id = id;
        this.displayName = displayName;
        this.capacityPerBlock = capacityPerBlock;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isCreative() {
        return this == CREATIVE;
    }

    public long getCapacityPerBlock() {
        if (this == BASIC) {
            return (long) ServerConfig.getTankCapacityPerBlock();
        }
        return capacityPerBlock;
    }
}
