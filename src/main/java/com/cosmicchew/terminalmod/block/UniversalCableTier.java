package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.config.ServerConfig;
import net.minecraft.ChatFormatting;

public enum UniversalCableTier {
    BASIC("universal_cable", "Universal Cable", 4_000, 1_000, 16, ChatFormatting.GRAY),
    INSULATED("insulated_universal_cable", "Insulated Universal Cable", 100_000, 8_000, 32, ChatFormatting.GOLD),
    JACKETED("jacketed_universal_cable", "Jacketed Universal Cable", 1_600_000, 32_000, 64, ChatFormatting.YELLOW),
    ARMORED_HV("armored_hv_universal_cable", "Armored HV Universal Cable", 25_000_000, 128_000, 64, ChatFormatting.AQUA),
    SHIELDED_EHV("shielded_ehv_universal_cable", "Shielded EHV Universal Cable", 200_000_000, 512_000, 64, ChatFormatting.LIGHT_PURPLE);

    private final String id;
    private final String displayName;
    private final int energyTransferRate;
    private final int fluidTransferRate;
    private final int itemTransferRate;
    private final ChatFormatting chatColor;

    UniversalCableTier(String id, String displayName, int energyTransferRate, int fluidTransferRate, int itemTransferRate, ChatFormatting chatColor) {
        this.id = id;
        this.displayName = displayName;
        this.energyTransferRate = energyTransferRate;
        this.fluidTransferRate = fluidTransferRate;
        this.itemTransferRate = itemTransferRate;
        this.chatColor = chatColor;
    }

    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public ChatFormatting getChatColor() { return chatColor; }

    public int getEnergyTransferRate() {
        if (this == BASIC) {
            return Math.max(ServerConfig.getPowerCableTransferRate(), ServerConfig.getEnergyCellTransferRate());
        }
        return energyTransferRate;
    }

    public int getEnergyCapacity() {
        return (int) Math.min(2_000_000_000L, (long) getEnergyTransferRate() * 4L);
    }

    public int getFluidTransferRate() {
        if (this == BASIC) {
            return ServerConfig.getFluidPipeTransferRate();
        }
        return fluidTransferRate;
    }

    public int getItemTransferRate() {
        if (this == BASIC) {
            return ServerConfig.getItemPipeTransferRate();
        }
        return itemTransferRate;
    }
}