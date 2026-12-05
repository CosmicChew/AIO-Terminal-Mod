package com.cosmicchew.terminalmod.block;

import net.minecraft.ChatFormatting;

public enum PowerBankTier {
    LEAD_ACID("lead_acid_power_bank", "Lead-Acid Capacitor Bank", 250_000_000L, 2_000_000, ChatFormatting.GRAY),
    LITHIUM_ION("lithium_ion_power_bank", "Lithium-Ion Battery Bank", 2_500_000_000L, 16_000_000, ChatFormatting.GREEN),
    CRYO_SUPERCAP("cryo_supercap_bank", "Cryo Supercapacitor Bank", 50_000_000_000L, 100_000_000, ChatFormatting.AQUA),
    TUNGSTEN_GRID("tungsten_grid_bank", "Tungsten-Carbide Grid Bank", 1_000_000_000_000L, 200_000_000, ChatFormatting.LIGHT_PURPLE);

    private final String id;
    private final String displayName;
    private final long baseCapacity;
    private final int transferRate;
    private final ChatFormatting chatColor;

    PowerBankTier(String id, String displayName, long baseCapacity, int transferRate, ChatFormatting chatColor) {
        this.id = id;
        this.displayName = displayName;
        this.baseCapacity = baseCapacity;
        this.transferRate = transferRate;
        this.chatColor = chatColor;
    }

    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public long getBaseCapacity() { return baseCapacity; }
    public int getTransferRate() { return transferRate; }
    public ChatFormatting getChatColor() { return chatColor; }
}