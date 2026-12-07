package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;

/**
 * Target filter mode for the AIO Mek Helmet Telemetry Visor ([B]).
 * Cycles in order: ALL -> BLOCKS -> MOBS -> PLAYERS -> BLOCKS_PLAYERS -> BLOCKS_MOBS -> MOBS_PLAYERS -> ALL.
 */
public enum TelemetryTargetMode {
    ALL("All", "ALL", "gui.aioterminalmod.mek_suit.visor_target.all", 0xFF38BDF8, ChatFormatting.AQUA, true, true, true),
    BLOCKS("Blocks", "BLOCKS", "gui.aioterminalmod.mek_suit.visor_target.blocks", 0xFF00E5FF, ChatFormatting.AQUA, true, false, false),
    MOBS("Mobs", "MOBS", "gui.aioterminalmod.mek_suit.visor_target.mobs", 0xFF2ECC71, ChatFormatting.GREEN, false, true, false),
    PLAYERS("Players", "PLAYERS", "gui.aioterminalmod.mek_suit.visor_target.players", 0xFFF59E0B, ChatFormatting.GOLD, false, false, true),
    BLOCKS_PLAYERS("Blocks + Players", "BLOCKS+PLAYERS", "gui.aioterminalmod.mek_suit.visor_target.blocks_players", 0xFF22D3EE, ChatFormatting.AQUA, true, false, true),
    BLOCKS_MOBS("Blocks + Mobs", "BLOCKS+MOBS", "gui.aioterminalmod.mek_suit.visor_target.blocks_mobs", 0xFF34D399, ChatFormatting.GREEN, true, true, false),
    MOBS_PLAYERS("Mobs + Players", "MOBS+PLAYERS", "gui.aioterminalmod.mek_suit.visor_target.mobs_players", 0xFFFBBF24, ChatFormatting.YELLOW, false, true, true);

    private final String displayName;
    private final String badge;
    private final String langKey;
    private final int color;
    private final ChatFormatting chatColor;
    private final boolean blocks;
    private final boolean mobs;
    private final boolean players;

    TelemetryTargetMode(String displayName, String badge, String langKey, int color, ChatFormatting chatColor,
                        boolean blocks, boolean mobs, boolean players) {
        this.displayName = displayName;
        this.badge = badge;
        this.langKey = langKey;
        this.color = color;
        this.chatColor = chatColor;
        this.blocks = blocks;
        this.mobs = mobs;
        this.players = players;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getBadge() {
        return badge;
    }

    public String getLangKey() {
        return langKey;
    }

    public int getColor() {
        return color;
    }

    public ChatFormatting getChatColor() {
        return chatColor;
    }

    public boolean includesBlocks() {
        return blocks;
    }

    public boolean includesMobs() {
        return mobs;
    }

    public boolean includesPlayers() {
        return players;
    }

    public TelemetryTargetMode next() {
        TelemetryTargetMode[] vals = values();
        return vals[(ordinal() + 1) % vals.length];
    }

    public TelemetryTargetMode previous() {
        TelemetryTargetMode[] vals = values();
        return vals[(ordinal() - 1 + vals.length) % vals.length];
    }

    public static TelemetryTargetMode fromOrdinal(int ordinal) {
        TelemetryTargetMode[] vals = values();
        return (ordinal >= 0 && ordinal < vals.length) ? vals[ordinal] : ALL;
    }
}
