package com.cosmicchew.terminalmod.compat.jade;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

public enum TerminalComponentProvider implements IBlockComponentProvider {
    INSTANCE;

    private static final Identifier UID = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "terminal");

    @Override
    public Identifier getUid() {
        return UID;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        if (!(accessor.getBlockEntity() instanceof TerminalBlockEntity terminal)) {
            return;
        }

        int driveCount = terminal.getDriveCount();
        tooltip.add(Component.literal("Drives: ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(driveCount + " / 16 installed").withStyle(ChatFormatting.AQUA)));

        long itemCap = terminal.getTotalItemStorageCapacity();
        long itemUsed = terminal.getUsedItemStorageBytes();
        if (itemCap > 0) {
            int pct = (int) Math.min(100, (itemUsed * 100) / itemCap);
            tooltip.add(Component.literal("Item Storage: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(formatBytes(itemUsed) + " / " + formatBytes(itemCap) + " (" + pct + "%)")
                            .withStyle(pct >= 90 ? ChatFormatting.RED : (pct >= 70 ? ChatFormatting.GOLD : ChatFormatting.GREEN))));
        } else {
            tooltip.add(Component.literal("Item Storage: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("No Item Drives").withStyle(ChatFormatting.DARK_GRAY)));
        }

        long fluidCap = terminal.getTotalFluidStorageCapacity();
        long fluidUsed = terminal.getUsedFluidStorageBytes();
        if (fluidCap > 0) {
            int pct = (int) Math.min(100, (fluidUsed * 100) / fluidCap);
            tooltip.add(Component.literal("Fluid Storage: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(formatBytes(fluidUsed) + " / " + formatBytes(fluidCap) + " (" + pct + "%)")
                            .withStyle(pct >= 90 ? ChatFormatting.RED : (pct >= 70 ? ChatFormatting.GOLD : ChatFormatting.BLUE))));
        }

        int linkedBuses = terminal.getLinkedInventoriesCount();
        tooltip.add(Component.literal("Linked Inventories: ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(linkedBuses > 0 ? String.valueOf(linkedBuses) : "0 (None)")
                        .withStyle(linkedBuses > 0 ? ChatFormatting.YELLOW : ChatFormatting.DARK_GRAY)));

        int energy = terminal.getStoredEnergy();
        int maxEnergy = terminal.getMaxEnergy();
        tooltip.add(Component.literal("Power: ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(formatNumber(energy) + " / " + formatNumber(maxEnergy) + " FE")
                        .withStyle(ChatFormatting.GOLD)));
    }

    private static String formatBytes(long bytes) {
        if (bytes >= 1_000_000_000L) return String.format("%.1f GB", bytes / 1_000_000_000.0);
        if (bytes >= 1_000_000L) return String.format("%.1f MB", bytes / 1_000_000.0);
        if (bytes >= 1_000L) return String.format("%.1f KB", bytes / 1_000.0);
        return bytes + " B";
    }

    private static String formatNumber(int val) {
        if (val >= 1_000_000) return String.format("%.1fM", val / 1_000_000.0);
        if (val >= 1_000) return String.format("%.1fk", val / 1_000.0);
        return String.valueOf(val);
    }
}
