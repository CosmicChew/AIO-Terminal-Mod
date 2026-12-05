package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.config.ServerConfig;
import net.minecraft.ChatFormatting;

public enum FluidPipeTier {
    BASIC("fluid_pipe", "Fluid Pipe", 1_000, 20_000, ChatFormatting.GRAY),
    COPPER("copper_fluid_pipe", "Copper Fluid Pipe", 8_000, 64_000, ChatFormatting.GOLD),
    PVC("pvc_fluid_pipe", "PVC Fluid Pipe", 32_000, 128_000, ChatFormatting.WHITE),
    SILICONE("silicone_fluid_pipe", "Silicone Fluid Pipe", 128_000, 512_000, ChatFormatting.AQUA);

    private final String id;
    private final String displayName;
    private final int transferRate;
    private final int bufferCapacity;
    private final ChatFormatting chatColor;

    FluidPipeTier(String id, String displayName, int transferRate, int bufferCapacity, ChatFormatting chatColor) {
        this.id = id;
        this.displayName = displayName;
        this.transferRate = transferRate;
        this.bufferCapacity = bufferCapacity;
        this.chatColor = chatColor;
    }

    public String getId() { return id; }
    public String getDisplayName() { return displayName; }
    public ChatFormatting getChatColor() { return chatColor; }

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