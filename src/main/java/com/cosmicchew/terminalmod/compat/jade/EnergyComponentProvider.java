package com.cosmicchew.terminalmod.compat.jade;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.CreativeEnergyCellBlockEntity;
import com.cosmicchew.terminalmod.block.entity.EnergyCellBlockEntity;
import com.cosmicchew.terminalmod.block.entity.FluidGeneratorBlockEntity;
import com.cosmicchew.terminalmod.block.entity.SolidGeneratorBlockEntity;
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

public enum EnergyComponentProvider implements IBlockComponentProvider {
    INSTANCE;

    private static final Identifier UID = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "energy");

    @Override
    public Identifier getUid() {
        return UID;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        BlockEntity be = accessor.getBlockEntity();

        if (be instanceof SolidGeneratorBlockEntity solidGen) {
            int stored = solidGen.getStoredEnergy();
            int max = solidGen.getMaxEnergy();
            int pct = max > 0 ? (int) Math.min(100, (stored * 100L) / max) : 0;
            tooltip.add(Component.literal("Stored: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(formatNumber(stored) + " / " + formatNumber(max) + " FE (" + pct + "%)")
                            .withStyle(ChatFormatting.GOLD)));

            boolean burning = solidGen.isBurning();
            int rate = solidGen.getEffectiveGenerationRate();
            tooltip.add(Component.literal("Status: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(burning ? "Generating " + formatNumber(rate) + " FE/t" : "Idle")
                            .withStyle(burning ? ChatFormatting.GREEN : ChatFormatting.YELLOW)));

            int speed = solidGen.getSpeedUpgradeCount();
            int eff = solidGen.getEfficiencyUpgradeCount();
            if (speed > 0 || eff > 0) {
                tooltip.add(Component.literal("Upgrades: ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(speed + " Speed").withStyle(ChatFormatting.AQUA))
                        .append(Component.literal(" | ").withStyle(ChatFormatting.GRAY))
                        .append(Component.literal(eff + " Efficiency").withStyle(ChatFormatting.GREEN)));
            }
        } else if (be instanceof FluidGeneratorBlockEntity fluidGen) {
            int stored = fluidGen.getStoredEnergy();
            int max = fluidGen.getMaxEnergy();
            int pct = max > 0 ? (int) Math.min(100, (stored * 100L) / max) : 0;
            tooltip.add(Component.literal("Stored: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(formatNumber(stored) + " / " + formatNumber(max) + " FE (" + pct + "%)")
                            .withStyle(ChatFormatting.GOLD)));

            Fluid fluid = fluidGen.getLockedFluid();
            if (fluid != Fluids.EMPTY && fluidGen.getStoredAmount() > 0) {
                Identifier fluidId = BuiltInRegistries.FLUID.getKey(fluid);
                String fluidName = fluidId != null ? fluidId.getPath() : "Fluid";
                tooltip.add(Component.literal("Fuel: ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(fluidName + " (" + formatNumber(fluidGen.getStoredAmount()) + " / " + formatNumber(fluidGen.getTankCapacity()) + " mB)")
                                .withStyle(ChatFormatting.AQUA)));
            } else if (fluidGen.getTier().isLavaOnly()) {
                tooltip.add(Component.literal("Tank: ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("0 / " + formatNumber(fluidGen.getTankCapacity()) + " mB (Lava Only)")
                                .withStyle(ChatFormatting.DARK_GRAY)));
            }

            boolean burning = fluidGen.isBurning();
            int rate = fluidGen.getActiveRate();
            tooltip.add(Component.literal("Status: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(burning ? "Generating " + formatNumber(rate) + " FE/t" : "Idle")
                            .withStyle(burning ? ChatFormatting.GREEN : ChatFormatting.YELLOW)));

            int speed = fluidGen.getSpeedUpgradeCount();
            int eff = fluidGen.getEfficiencyUpgradeCount();
            if (speed > 0 || eff > 0) {
                tooltip.add(Component.literal("Upgrades: ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(speed + " Speed").withStyle(ChatFormatting.AQUA))
                        .append(Component.literal(" | ").withStyle(ChatFormatting.GRAY))
                        .append(Component.literal(eff + " Efficiency").withStyle(ChatFormatting.GREEN)));
            }
        } else if (be instanceof CreativeEnergyCellBlockEntity creativeCell) {
            tooltip.add(Component.literal("Stored: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Creative (Infinite FE)")
                            .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)));
            tooltip.add(Component.literal("Output: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Unlimited FE/t (-" + formatNumber(creativeCell.getLastOutputRate()) + " FE/t active)")
                            .withStyle(ChatFormatting.AQUA)));
        } else if (be instanceof EnergyCellBlockEntity cell) {
            int stored = cell.getStoredEnergy();
            int max = cell.getMaxEnergy();
            int pct = max > 0 ? (int) Math.min(100, (stored * 100L) / max) : 0;
            tooltip.add(Component.literal("Stored: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(formatNumber(stored) + " / " + formatNumber(max) + " FE (" + pct + "%)")
                            .withStyle(ChatFormatting.GOLD)));

            int inFlow = cell.getLastInputRate();
            int outFlow = cell.getLastOutputRate();
            tooltip.add(Component.literal("Flow: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("+" + inFlow).withStyle(ChatFormatting.GREEN))
                    .append(Component.literal(" / ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal("-" + outFlow + " FE/t").withStyle(ChatFormatting.RED)));
        }
    }

    private static String formatNumber(int val) {
        if (val >= 1_000_000) return String.format("%.1fM", val / 1_000_000.0);
        if (val >= 1_000) return String.format("%.1fk", val / 1_000.0);
        return String.valueOf(val);
    }
}
