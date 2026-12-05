package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;

/**
 * Operating modes for the AIO Mek Suit Sonar Pulse Card.
 * Cycles in order: OFF -> MOBS -> ORES -> PLAYERS -> ALL -> OFF.
 */
public enum SonarPulseMode {
    OFF("OFF", "OFF", 0xFFE74C3C, ChatFormatting.RED),
    MOBS("MOBS", "MOBS", 0xFF2ECC71, ChatFormatting.GREEN),
    ORES("ORES", "ORES", 0xFF00E5FF, ChatFormatting.AQUA),
    PLAYERS("PLAYERS", "PLRS", 0xFFF59E0B, ChatFormatting.GOLD),
    ALL("ALL", "ALL", 0xFFC084FC, ChatFormatting.LIGHT_PURPLE);

    private final String displayName;
    private final String compactLabel;
    private final int color;
    private final ChatFormatting chatColor;

    SonarPulseMode(String displayName, String compactLabel, int color, ChatFormatting chatColor) {
        this.displayName = displayName;
        this.compactLabel = compactLabel;
        this.color = color;
        this.chatColor = chatColor;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getCompactLabel() {
        return compactLabel;
    }

    public int getColor() {
        return color;
    }

    public ChatFormatting getChatColor() {
        return chatColor;
    }

    public boolean scansMobs() {
        return this == MOBS || this == ALL;
    }

    public boolean scansOres() {
        return this == ORES || this == ALL;
    }

    public boolean scansPlayers() {
        return this == PLAYERS || this == ALL;
    }

    public SonarPulseMode next() {
        SonarPulseMode[] vals = values();
        return vals[(ordinal() + 1) % vals.length];
    }

    public SonarPulseMode previous() {
        SonarPulseMode[] vals = values();
        return vals[(ordinal() - 1 + vals.length) % vals.length];
    }

    public static SonarPulseMode fromOrdinal(int ordinal) {
        SonarPulseMode[] vals = values();
        return (ordinal >= 0 && ordinal < vals.length) ? vals[ordinal] : OFF;
    }
}
