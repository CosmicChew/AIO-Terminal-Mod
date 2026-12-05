package com.cosmicchew.terminalmod.block;

import net.minecraft.ChatFormatting;

/**
 * Unified 4-tier scaling enum shared across all Phase 2+ industrial processing machines.
 */
public enum MachineTier {
    BASIC("basic", "Basic", 0, 1.0F, 20, 20_000, 1_000, 0xFF969FA8, ChatFormatting.GRAY),
    ADVANCED("advanced", "Advanced", 1, 2.0F, 60, 80_000, 4_000, 0xFF3E9EE8, ChatFormatting.AQUA),
    ELITE("elite", "Elite", 2, 4.0F, 180, 320_000, 16_000, 0xFFA552E6, ChatFormatting.LIGHT_PURPLE),
    ULTIMATE("ultimate", "Ultimate", 3, 8.0F, 500, 1_280_000, 64_000, 0xFFE8A428, ChatFormatting.GOLD);

    private final String id;
    private final String displayName;
    private final int tierIndex;
    private final float speedMultiplier;
    private final int fePerTick;
    private final int maxEnergy;
    private final int maxReceive;
    private final int trimColor;
    private final ChatFormatting chatColor;

    MachineTier(
            String id,
            String displayName,
            int tierIndex,
            float speedMultiplier,
            int fePerTick,
            int maxEnergy,
            int maxReceive,
            int trimColor,
            ChatFormatting chatColor
    ) {
        this.id = id;
        this.displayName = displayName;
        this.tierIndex = tierIndex;
        this.speedMultiplier = speedMultiplier;
        this.fePerTick = fePerTick;
        this.maxEnergy = maxEnergy;
        this.maxReceive = maxReceive;
        this.trimColor = trimColor;
        this.chatColor = chatColor;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getTierIndex() {
        return tierIndex;
    }

    public float getSpeedMultiplier() {
        return speedMultiplier;
    }

    public int getFePerTick() {
        return fePerTick;
    }

    public int getMaxEnergy() {
        return maxEnergy;
    }

    public int getMaxReceive() {
        return maxReceive;
    }

    public int getTrimColor() {
        return trimColor;
    }

    public ChatFormatting getChatColor() {
        return chatColor;
    }

    public int getEffectiveProcessingTime(int baseTicks) {
        return Math.max(1, Math.round(baseTicks / this.speedMultiplier));
    }

    public int getEffectiveFePerTick(int recipeEnergy, int baseTicks) {
        int effTicks = getEffectiveProcessingTime(baseTicks);
        int neededPerTick = (int) Math.ceil((double) recipeEnergy / (double) effTicks);
        return Math.min(this.maxEnergy, Math.max(this.fePerTick, neededPerTick));
    }

    public static MachineTier byIndex(int idx) {
        MachineTier[] vals = values();
        if (idx < 0 || idx >= vals.length) return BASIC;
        return vals[idx];
    }
}
