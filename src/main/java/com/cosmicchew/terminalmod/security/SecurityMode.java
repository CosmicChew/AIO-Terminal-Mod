package com.cosmicchew.terminalmod.security;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public enum SecurityMode {
    PUBLIC(0, "Public", ChatFormatting.GREEN, "Everyone has full access"),
    PRIVATE(1, "Private", ChatFormatting.RED, "Only the owner can access"),
    WHITELIST(2, "Whitelist", ChatFormatting.AQUA, "Owner and whitelisted players/cards"),
    FTB_TEAM(3, "FTB Team", ChatFormatting.LIGHT_PURPLE, "Locked to FTB Team members & allies");

    private final int id;
    private final String label;
    private final ChatFormatting color;
    private final String description;

    SecurityMode(int id, String label, ChatFormatting color, String description) {
        this.id = id;
        this.label = label;
        this.color = color;
        this.description = description;
    }

    public int getId() {
        return id;
    }

    public String getLabel() {
        return label;
    }

    public ChatFormatting getColor() {
        return color;
    }

    public int getArgbColor() {
        return switch (this) {
            case PUBLIC -> 0xFF00E676;
            case PRIVATE -> 0xFFFF1744;
            case WHITELIST -> 0xFF00E5FF;
            case FTB_TEAM -> 0xFFFFD700;
        };
    }

    public String getDescription() {
        return description;
    }

    public Component getFormattedComponent() {
        return Component.literal(label).withStyle(color);
    }

    public static SecurityMode byId(int id) {
        for (SecurityMode mode : values()) {
            if (mode.id == id) return mode;
        }
        return PUBLIC;
    }

    public SecurityMode next(boolean ftbLoaded) {
        return switch (this) {
            case PUBLIC -> PRIVATE;
            case PRIVATE -> WHITELIST;
            case WHITELIST -> ftbLoaded ? FTB_TEAM : PUBLIC;
            case FTB_TEAM -> PUBLIC;
        };
    }
}
