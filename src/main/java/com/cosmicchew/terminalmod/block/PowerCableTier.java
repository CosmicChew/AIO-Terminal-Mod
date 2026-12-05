package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.config.ServerConfig;
import net.minecraft.ChatFormatting;

public enum PowerCableTier {
    BASIC("power_cable", "Power Cable", 4_000, 16_000, ChatFormatting.GRAY),
    INSULATED("insulated_power_cable", "Insulated Power Cable", 100_000, 400_000, ChatFormatting.GOLD),
    JACKETED("jacketed_power_cable", "Jacketed Power Cable", 1_600_000, 6_400_000, ChatFormatting.YELLOW),
    ARMORED_HV("armored_hv_power_cable", "Armored HV Power Cable", 25_000_000, 100_000_000, ChatFormatting.AQUA),
    SHIELDED_EHV("shielded_ehv_power_cable", "Shielded EHV Power Cable", 200_000_000, 800_000_000, ChatFormatting.LIGHT_PURPLE);

    private final String id;
    private final String displayName;
    private final int transferRate;
    private final int capacity;
    private final ChatFormatting chatColor;

    PowerCableTier(String id, String displayName, int transferRate, int capacity, ChatFormatting chatColor) {
        this.id = id;
        this.displayName = displayName;
        this.transferRate = transferRate;
        this.capacity = capacity;
        this.chatColor = chatColor;
    }

    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public ChatFormatting getChatColor() { return chatColor; }

    public int getTransferRate() {
        if (this == BASIC) {
            return Math.max(ServerConfig.getPowerCableTransferRate(), ServerConfig.getEnergyCellTransferRate());
        }
        return transferRate;
    }

    public int getCapacity() {
        if (this == BASIC) {
            return Math.max(10_000, getTransferRate() * 4);
        }
        return capacity;
    }
}