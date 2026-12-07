package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.config.ServerConfig;
import net.minecraft.ChatFormatting;

public enum FluidPipeTier {
    BASIC("fluid_pipe", "Fluid Pipe", 1_000, 20_000, ChatFormatting.GRAY, false),
    COPPER("copper_fluid_pipe", "Copper Fluid Pipe", 8_000, 64_000, ChatFormatting.GOLD, false),
    PVC("pvc_fluid_pipe", "PVC Fluid Pipe", 32_000, 128_000, ChatFormatting.WHITE, false),
    SILICONE("silicone_fluid_pipe", "Silicone Fluid Pipe", 128_000, 512_000, ChatFormatting.AQUA, false),
    PRESSURIZED_STEAM("pressurized_steam_pipe", "Pressurized Steam Pipe", 256_000, 1_000_000, ChatFormatting.WHITE, true),
    HV_PRESSURIZED_STEAM("hv_pressurized_steam_pipe", "HV Pressurized Steam Pipe", 1_000_000, 4_000_000, ChatFormatting.LIGHT_PURPLE, true);

    private final String id;
    private final String displayName;
    private final int transferRate;
    private final int bufferCapacity;
    private final ChatFormatting chatColor;
    private final boolean steamPipe;

    FluidPipeTier(String id, String displayName, int transferRate, int bufferCapacity, ChatFormatting chatColor, boolean steamPipe) {
        this.id = id;
        this.displayName = displayName;
        this.transferRate = transferRate;
        this.bufferCapacity = bufferCapacity;
        this.chatColor = chatColor;
        this.steamPipe = steamPipe;
    }

    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public ChatFormatting getChatColor() { return chatColor; }
    public boolean isSteamPipe() { return steamPipe; }

    public int getTransferRate() {
        if (this == BASIC) {
            return ServerConfig.getFluidPipeTransferRate();
        }
        return transferRate;
    }

    public int getBufferCapacity() {
        return bufferCapacity;
    }
}