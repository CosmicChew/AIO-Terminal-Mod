package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;

/**
 * Selectable optical vision modes for the AIO Mek Suit Helmet Tactical Bodycam PiP feed.
 */
public enum BodycamVisionMode {
    STANDARD("Standard", "STD", 0xFF00E5FF, ChatFormatting.AQUA),
    NIGHT_VISION("Night Vision", "NVG", 0xFF2ECC71, ChatFormatting.GREEN),
    THERMAL("Thermal", "THRM", 0xFFFF6B35, ChatFormatting.GOLD);

    private final String displayName;
    private final String shortTag;
    private final int accentColor;
    private final ChatFormatting chatColor;

    BodycamVisionMode(String displayName, String shortTag, int accentColor, ChatFormatting chatColor) {
        this.displayName = displayName;
        this.shortTag = shortTag;
        this.accentColor = accentColor;
        this.chatColor = chatColor;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getShortTag() {
        return shortTag;
    }

    public int getAccentColor() {
        return accentColor;
    }

    public ChatFormatting getChatColor() {
        return chatColor;
    }

    public BodycamVisionMode next() {
        BodycamVisionMode[] vals = values();
        return vals[(ordinal() + 1) % vals.length];
    }

    public BodycamVisionMode previous() {
        BodycamVisionMode[] vals = values();
        return vals[(ordinal() - 1 + vals.length) % vals.length];
    }

    public static BodycamVisionMode fromOrdinal(int ordinal) {
        BodycamVisionMode[] vals = values();
        return (ordinal >= 0 && ordinal < vals.length) ? vals[ordinal] : STANDARD;
    }
}
