package com.cosmicchew.terminalmod.compat.jade;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.FluidTankBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

public enum TankComponentProvider implements IBlockComponentProvider {
    INSTANCE;

    private static final Identifier UID = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "tank");

    @Override
    public Identifier getUid() {
        return UID;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        BlockEntity be = accessor.getBlockEntity();
        if (!(be instanceof FluidTankBlockEntity tankBe)) {
            return;
        }

        FluidTankBlockEntity ctrl = tankBe.getController();
        if (ctrl == null) ctrl = tankBe;

        Fluid fluid = ctrl.getLockedFluid();
        long amount = ctrl.getStoredAmount();
        long capacity = ctrl.getCapacity();

        if (fluid != Fluids.EMPTY && amount > 0) {
            Identifier fluidId = BuiltInRegistries.FLUID.getKey(fluid);
            String fluidName = fluidId != null ? fluidId.getPath().replace('_', ' ') : "Fluid";
            fluidName = capitalize(fluidName);

            tooltip.add(Component.literal("Fluid: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(fluidName).withStyle(ChatFormatting.AQUA)));

            if (ctrl.isCreative()) {
                tooltip.add(Component.literal("Stored: ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("Creative (Infinite)")
                                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)));
            } else {
                int pct = capacity > 0 ? (int) Math.min(100, (amount * 100L) / capacity) : 0;
                tooltip.add(Component.literal("Stored: ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(formatNumber(amount) + " / " + formatNumber(capacity) + " mB (" + pct + "%)")
                                .withStyle(ChatFormatting.WHITE)));
            }
        } else {
            tooltip.add(Component.literal("Fluid: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Empty").withStyle(ChatFormatting.DARK_GRAY)));
            if (ctrl.isCreative()) {
                tooltip.add(Component.literal("Capacity: ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("Creative (Infinite)")
                                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)));
            } else {
                tooltip.add(Component.literal("Capacity: ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(formatNumber(capacity) + " mB").withStyle(ChatFormatting.WHITE)));
            }
        }

        int w = ctrl.getMultiblockWidth();
        int d = ctrl.getMultiblockDepth();
        int h = ctrl.getMultiblockHeight();
        if (w > 1 || d > 1 || h > 1) {
            tooltip.add(Component.literal("Multiblock: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(w + "x" + d + "x" + h).withStyle(ChatFormatting.YELLOW)));
        }

        if (tankBe instanceof com.cosmicchew.terminalmod.block.entity.TankValveBlockEntity valve) {
            tooltip.add(Component.literal("Mode: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Fluid Pump (Water & Lava)").withStyle(ChatFormatting.GOLD)));
            if (valve.getEnergyStored() > 0 || valve.getMaxEnergyStored() > 0) {
                tooltip.add(Component.literal("Energy: ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(formatNumber(valve.getEnergyStored()) + " / " + formatNumber(valve.getMaxEnergyStored()) + " FE")
                                .withStyle(ChatFormatting.YELLOW)));
            }
        }
    }

    private static String formatNumber(long val) {
        if (val >= 1_000_000L) return String.format("%.1fM", val / 1_000_000.0);
        if (val >= 1_000L) return String.format("%.1fk", val / 1_000.0);
        return String.valueOf(val);
    }

    private static String capitalize(String str) {
        if (str == null || str.isEmpty()) return "";
        String[] words = str.split(" ");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (!w.isEmpty()) {
                sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1)).append(" ");
            }
        }
        return sb.toString().trim();
    }
}
