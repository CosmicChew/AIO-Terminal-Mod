package com.cosmicchew.terminalmod.block;

import net.minecraft.ChatFormatting;
import net.minecraft.util.StringRepresentable;

public enum CableSideMode implements StringRepresentable {
    NORMAL("normal", "Normal", ChatFormatting.WHITE),
    EXTRACT("extract", "Extract", ChatFormatting.GOLD),
    INSERT("insert", "Insert", ChatFormatting.AQUA),
    DISABLED("disabled", "Disabled", ChatFormatting.RED);

    private final String name;
    private final String displayName;
    private final ChatFormatting color;

    CableSideMode(String name, String displayName, ChatFormatting color) {
        this.name = name;
        this.displayName = displayName;
        this.color = color;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public String getDisplayName() {
        return displayName;
    }

    public ChatFormatting getColor() {
        return color;
    }

    public static CableSideMode fromOrdinal(int ordinal) {
        if (ordinal < 0 || ordinal >= values().length) return NORMAL;
        return values()[ordinal];
    }
}
