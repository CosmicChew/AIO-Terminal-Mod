package com.cosmicchew.terminalmod.security;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

public enum AccessRole {
    NONE(0, "None", ChatFormatting.RED),
    READ_ONLY(1, "Read-Only", ChatFormatting.YELLOW),
    DEPOSIT_ONLY(2, "Deposit-Only", ChatFormatting.AQUA),
    FULL_ACCESS(3, "Full Access", ChatFormatting.GREEN),
    OWNER(4, "Owner", ChatFormatting.GOLD);

    private final int id;
    private final String label;
    private final ChatFormatting color;

    AccessRole(int id, String label, ChatFormatting color) {
        this.id = id;
        this.label = label;
        this.color = color;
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
            case READ_ONLY -> 0xFFFFD54F;
            case DEPOSIT_ONLY -> 0xFF00E5FF;
            case FULL_ACCESS -> 0xFF00E676;
            case OWNER -> 0xFFFFD700;
            default -> 0xFFFF5252;
        };
    }

    public Component getFormattedComponent() {
        return Component.literal(label).withStyle(color);
    }

    public static AccessRole byId(int id) {
        for (AccessRole role : values()) {
            if (role.id == id) return role;
        }
        return NONE;
    }

    public AccessRole nextCardRole() {
        return switch (this) {
            case READ_ONLY -> DEPOSIT_ONLY;
            case DEPOSIT_ONLY -> FULL_ACCESS;
            default -> READ_ONLY;
        };
    }

    public boolean canRead() {
        return this != NONE;
    }

    public boolean canDeposit() {
        return this == DEPOSIT_ONLY || this == FULL_ACCESS || this == OWNER;
    }

    public boolean canExtract() {
        return this == FULL_ACCESS || this == OWNER;
    }

    public boolean canModifyModules() {
        return this == OWNER;
    }

    public boolean canConfigureSecurity() {
        return this == OWNER;
    }
}
