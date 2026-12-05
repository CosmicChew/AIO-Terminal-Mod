package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModTags;
import net.minecraft.ChatFormatting;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * 4-tier FE-powered mining drill progression wired to custom harvest block tags.
 */
public enum DrillTier {
    TITANIUM(
            "titanium_drill", "Titanium Drill", 1,
            100_000, 120, 5_000, 10.0F, false,
            ModTags.Blocks.INCORRECT_FOR_TITANIUM_DRILL,
            "Titanium Drill (Mines Tungsten & Uranium)",
            ChatFormatting.AQUA, 0xFF56C2E8
    ),
    TUNGSTEN_CARBIDE(
            "tungsten_carbide_drill", "Tungsten Carbide Drill", 2,
            400_000, 250, 20_000, 14.0F, false,
            ModTags.Blocks.INCORRECT_FOR_TUNGSTEN_DRILL,
            "Tungsten Drill (Mines Corundum & Kimberlite)",
            ChatFormatting.BLUE, 0xFF6B7CFF
    ),
    INDUSTRIAL_DIAMOND(
            "industrial_diamond_drill", "Industrial Diamond Drill", 3,
            1_600_000, 450, 80_000, 20.0F, false,
            ModTags.Blocks.INCORRECT_FOR_DIAMOND_DRILL,
            "Diamond Drill (Mines All Modded Ores)",
            ChatFormatting.LIGHT_PURPLE, 0xFFB85CFF
    ),
    ULTIMATE(
            "ultimate_drill", "Ultimate Drill", 4,
            8_000_000, 800, 250_000, 28.0F, true,
            null,
            "Ultimate (Exceeds Netherite + 3x3 Toggle)",
            ChatFormatting.GOLD, 0xFFFFB833
    );

    private final String id;
    private final String displayName;
    private final int tierLevel;
    private final int energyCapacity;
    private final int fePerBlock;
    private final int maxChargeRate;
    private final float miningSpeed;
    private final boolean supports3x3;
    @Nullable
    private final TagKey<Block> incorrectForTag;
    private final String harvestLabel;
    private final ChatFormatting chatColor;
    private final int barColor;

    DrillTier(
            String id,
            String displayName,
            int tierLevel,
            int energyCapacity,
            int fePerBlock,
            int maxChargeRate,
            float miningSpeed,
            boolean supports3x3,
            @Nullable TagKey<Block> incorrectForTag,
            String harvestLabel,
            ChatFormatting chatColor,
            int barColor
    ) {
        this.id = id;
        this.displayName = displayName;
        this.tierLevel = tierLevel;
        this.energyCapacity = energyCapacity;
        this.fePerBlock = fePerBlock;
        this.maxChargeRate = maxChargeRate;
        this.miningSpeed = miningSpeed;
        this.supports3x3 = supports3x3;
        this.incorrectForTag = incorrectForTag;
        this.harvestLabel = harvestLabel;
        this.chatColor = chatColor;
        this.barColor = barColor;
    }

    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public int getTierLevel() { return tierLevel; }
    public int getEnergyCapacity() { return energyCapacity; }
    public int getFePerBlock() { return fePerBlock; }
    public int getMaxChargeRate() { return maxChargeRate; }
    public float getMiningSpeed() { return miningSpeed; }
    public boolean supports3x3() { return supports3x3; }
    @Nullable public TagKey<Block> getIncorrectForTag() { return incorrectForTag; }
    public String getHarvestLabel() { return harvestLabel; }
    public ChatFormatting getChatColor() { return chatColor; }
    public int getBarColor() { return barColor; }
}
