package com.cosmicchew.terminalmod.compat.jade;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.block.entity.AbstractTieredMachineBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade client tooltip provider for all tiered processing machines.
 * Paired with {@link MachineDataProvider} for server-synced data.
 */
public enum MachineComponentProvider implements IBlockComponentProvider {
    INSTANCE;

    @Override
    public Identifier getUid() {
        return MachineDataProvider.UID;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (data == null || !data.contains("MaxEnergy")) return;

        MachineTier tier = MachineTier.byIndex(data.getIntOr("Tier", 0));
        int energy = data.getIntOr("Energy", 0);
        int maxEnergy = Math.max(1, data.getIntOr("MaxEnergy", tier.getMaxEnergy()));
        int progress = data.getIntOr("Progress", 0);
        int maxProgress = Math.max(1, data.getIntOr("MaxProgress", 100));
        int activeFe = data.getIntOr("ActiveFe", 0);
        boolean processing = data.getBooleanOr("Processing", false);

        tooltip.add(Component.literal("Tier: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(tier.getDisplayName() + " (" + String.format("%.0fx", tier.getSpeedMultiplier()) + ")")
                        .withStyle(tier.getChatColor(), ChatFormatting.BOLD)));

        int energyPct = (int) Math.min(100, (energy * 100L) / maxEnergy);
        tooltip.add(Component.literal("Energy: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(formatNumber(energy) + " / " + formatNumber(maxEnergy) + " FE (" + energyPct + "%)")
                        .withStyle(ChatFormatting.RED)));

        if (processing) {
            int pct = (progress * 100) / maxProgress;
            tooltip.add(Component.literal("Progress: ").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(pct + "% (" + formatNumber(activeFe) + " FE/t)").withStyle(ChatFormatting.GREEN)));
        } else {
            tooltip.add(Component.literal("Status: ").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Idle").withStyle(ChatFormatting.YELLOW)));
        }

        int tankCount = data.getIntOr("TankCount", 0);
        int inputTanks = data.getIntOr("InputTankCount", 0);
        int tankCap = data.getIntOr("TankCap", AbstractTieredMachineBlockEntity.DEFAULT_TANK_CAPACITY);
        for (int i = 0; i < tankCount; i++) {
            int amt = data.getIntOr("TankAmt" + i, 0);
            int thisCap = data.getIntOr("TankCap" + i, tankCap);
            String fluidStr = data.getStringOr("TankFluid" + i, "");
            if (amt > 0 && !fluidStr.isEmpty()) {
                Identifier key = Identifier.tryParse(fluidStr);
                Fluid fluid = key != null ? BuiltInRegistries.FLUID.getValue(key) : Fluids.EMPTY;
                Component name = (fluid != null && fluid != Fluids.EMPTY)
                        ? new FluidStack(fluid, amt).getHoverName()
                        : Component.literal(fluidStr);
                String prefix = (i < inputTanks) ? "In Tank: " : "Out Tank: ";
                tooltip.add(Component.literal(prefix).withStyle(ChatFormatting.GRAY)
                        .append(name.copy().withStyle(ChatFormatting.AQUA))
                        .append(Component.literal(" (" + formatNumber(amt) + " / " + formatNumber(thisCap) + " mB)")
                                .withStyle(ChatFormatting.WHITE)));
            }
        }
    }

    private static String formatNumber(int val) {
        if (val >= 1_000_000) return String.format("%.1fM", val / 1_000_000.0);
        if (val >= 1_000) return String.format("%.1fk", val / 1_000.0);
        return String.valueOf(val);
    }
}
