package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;

public enum DriveTier {
    COPPER("copper", "Copper", 32, 1024L, "1K", ChatFormatting.GOLD, 0xE77C56),
    IRON("iron", "Iron", 64, 4096L, "4K", ChatFormatting.WHITE, 0xD8D8D8),
    GOLD("gold", "Gold", 128, 16384L, "16K", ChatFormatting.YELLOW, 0xFDF55F),
    EMERALD("emerald", "Emerald", 256, 65536L, "64K", ChatFormatting.GREEN, 0x17DD62),
    DIAMOND("diamond", "Diamond", 512, 262144L, "256K", ChatFormatting.AQUA, 0x4DEDE7),
    NETHERITE("netherite", "Netherite", 576, 1048576L, "1M", ChatFormatting.DARK_PURPLE, 0x5A4449),
    CREATIVE("creative", "Creative", -1, -1L, "∞", ChatFormatting.LIGHT_PURPLE, 0xFF00FF);

    private final String id;
    private final String displayName;
    private final int baseSlots;
    private final long totalBytes;
    private final String byteLabel;
    private final ChatFormatting formatting;
    private final int colorHex;

    DriveTier(String id, String displayName, int baseSlots, long totalBytes, String byteLabel, ChatFormatting formatting, int colorHex) {
        this.id = id;
        this.displayName = displayName;
        this.baseSlots = baseSlots;
        this.totalBytes = totalBytes;
        this.byteLabel = byteLabel;
        this.formatting = formatting;
        this.colorHex = colorHex;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getSlotCount() {
        if (this == CREATIVE) {
            // Creative tier provides a slot for every item in Minecraft
            int registryCount = BuiltInRegistries.ITEM.size();
            return Math.max(2048, registryCount);
        }
        return baseSlots;
    }

    public long getTotalBytes() {
        return totalBytes;
    }

    public String getByteLabel() {
        return byteLabel;
    }

    public boolean isCreative() {
        return this == CREATIVE;
    }

    public long getBytesPerType() {
        if (this == CREATIVE || totalBytes <= 0) return 0L;
        return Math.max(1L, totalBytes / 128L);
    }

    public long calculateUsedBytes(int typeCount, long totalItemCount) {
        if (this == CREATIVE || totalBytes <= 0) return 0L;
        long typeBytes = (long) typeCount * getBytesPerType();
        long itemBytes = (totalItemCount + 7L) / 8L;
        return typeBytes + itemBytes;
    }

    public ChatFormatting getFormatting() {
        return formatting;
    }

    public int getColorHex() {
        return colorHex;
    }

    public long getEnergyCapacity() {
        return switch (this) {
            case COPPER -> 1_000_000L;
            case IRON -> 4_000_000L;
            case GOLD -> 16_000_000L;
            case EMERALD -> 64_000_000L;
            case DIAMOND -> 256_000_000L;
            case NETHERITE -> 1_000_000_000L;
            case CREATIVE -> Long.MAX_VALUE;
        };
    }

    public int getEnergyTransferRate() {
        return switch (this) {
            case COPPER -> 100_000;
            case IRON -> 400_000;
            case GOLD -> 1_600_000;
            case EMERALD -> 6_400_000;
            case DIAMOND -> 25_600_000;
            case NETHERITE -> 100_000_000;
            case CREATIVE -> Integer.MAX_VALUE;
        };
    }
}
