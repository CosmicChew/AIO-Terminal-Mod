package com.cosmicchew.terminalmod.compat.jade;

import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.block.entity.NuclearReactorBlockEntity;
import com.cosmicchew.terminalmod.block.entity.SteamTurbineControllerBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade client tooltip provider for Solar Panels, Nuclear Reactors, and Charge Station Plates.
 * Paired with {@link PowerDataProvider} for server-synced data.
 */
public enum PowerComponentProvider implements IBlockComponentProvider {
    INSTANCE;

    @Override
    public Identifier getUid() {
        return PowerDataProvider.UID;
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        if (data == null) return;
        String kind = data.getStringOr("Kind", "");
        if (kind.isEmpty()) return;

        MachineTier tier = MachineTier.byIndex(data.getIntOr("Tier", 0));
        int energy = data.getIntOr("Energy", 0);
        int maxEnergy = Math.max(1, data.getIntOr("MaxEnergy", 1));
        int energyPct = (int) Math.min(100, (energy * 100L) / maxEnergy);

        switch (kind) {
            case "solar" -> {
                int gen = data.getIntOr("Gen", 0);
                int peak = data.getIntOr("Peak", 64);
                boolean sky = data.getBooleanOr("Sky", false);
                boolean day = data.getBooleanOr("Day", false);

                tooltip.add(Component.literal("Output: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("+" + format(gen) + " / " + format(peak) + " FE/t")
                                .withStyle(gen > 0 ? ChatFormatting.GREEN : ChatFormatting.YELLOW)));
                String skyText = !sky ? "Obstructed (No Sky)" : (!day ? "Nighttime" : (gen < peak ? "Reduced (Weather)" : "Clear Sky"));
                tooltip.add(Component.literal("Sky: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(skyText).withStyle(sky && day ? ChatFormatting.AQUA : ChatFormatting.RED)));
                tooltip.add(Component.literal("Buffer: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(format(energy) + " / " + format(maxEnergy) + " FE (" + energyPct + "%)")
                                .withStyle(ChatFormatting.GOLD)));
            }
            case "reactor" -> {
                int steam = data.getIntOr("Steam", 0);
                int maxSteam = Math.max(1, data.getIntOr("MaxSteam", NuclearReactorBlockEntity.STEAM_CAPACITY));
                int steamPct = (int) Math.min(100L, (steam * 100L) / maxSteam);
                int gen = data.getIntOr("Gen", 0);
                int fuelRem = data.getIntOr("FuelRem", 0);
                int fuelMax = Math.max(1, data.getIntOr("FuelMax", 4000));
                int fuelPct = (fuelRem * 100) / fuelMax;
                int coolant = data.getIntOr("Coolant", 0);
                int temp = data.getIntOr("Temp", 200);
                int status = data.getIntOr("Status", 0);

                Component statusComp = switch (status) {
                    case NuclearReactorBlockEntity.STATUS_ACTIVE -> Component.literal("Active (+" + format(gen) + " mB/t Steam)").withStyle(ChatFormatting.AQUA);
                    case NuclearReactorBlockEntity.STATUS_OVERHEAT_THROTTLED -> Component.literal("Overheat Throttled (No Coolant)").withStyle(ChatFormatting.RED);
                    case NuclearReactorBlockEntity.STATUS_REDSTONE_OFF -> Component.literal("Redstone Disabled").withStyle(ChatFormatting.YELLOW);
                    case NuclearReactorBlockEntity.STATUS_OUTPUT_FULL -> Component.literal(steam >= maxSteam ? "Steam Buffer Full" : "Depleted Slot Full").withStyle(ChatFormatting.GOLD);
                    case NuclearReactorBlockEntity.STATUS_SCRAMMED -> Component.literal("SCRAMMED").withStyle(ChatFormatting.RED);
                    default -> Component.literal("Idle").withStyle(ChatFormatting.GRAY);
                };
                tooltip.add(Component.literal("Status: ").withStyle(ChatFormatting.GRAY).append(statusComp));
                tooltip.add(Component.literal("Fuel Rod: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(fuelPct + "%").withStyle(fuelRem > 0 ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY))
                        .append(Component.literal(" | Core: " + (temp / 10) + " °C").withStyle(temp >= 850 ? ChatFormatting.RED : ChatFormatting.AQUA)));
                tooltip.add(Component.literal("Coolant: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(format(coolant) + " / " + format(NuclearReactorBlockEntity.COOLANT_CAPACITY) + " mB Heavy Water")
                                .withStyle(coolant > 0 ? ChatFormatting.AQUA : ChatFormatting.RED)));
                tooltip.add(Component.literal("Steam: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(format(steam) + " / " + format(maxSteam) + " mB (" + steamPct + "%)")
                                .withStyle(ChatFormatting.WHITE)));
            }
            case "plate" -> {
                int transfer = data.getIntOr("Transfer", 0);
                int maxTransfer = data.getIntOr("MaxTransfer", 2000);
                tooltip.add(Component.literal("Buffer: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(format(energy) + " / " + format(maxEnergy) + " FE (" + energyPct + "%)")
                                .withStyle(ChatFormatting.AQUA)));
                tooltip.add(Component.literal("Charge Rate: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(transfer > 0
                                        ? "Charging (" + format(transfer) + " FE/t)"
                                        : "Standby (Max " + format(maxTransfer) + " FE/t)")
                                .withStyle(transfer > 0 ? ChatFormatting.GREEN : tier.getChatColor())));
            }
            case "turbine" -> {
                boolean formed = data.getBooleanOr("Formed", false);
                int stages = data.getIntOr("Stages", 0);
                int rpm = data.getIntOr("Rpm", 0);
                long gen = data.getLongOr("GenLong", 0L);
                int flow = data.getIntOr("SteamFlow", 0);
                int maxFlow = data.getIntOr("MaxSteamFlow", 0);
                long eng = data.getLongOr("EnergyLong", 0L);
                long maxEng = Math.max(1L, data.getLongOr("MaxEnergyLong", 50_000_000L));
                int engPct = (int) Math.min(100L, (eng * 100L) / maxEng);

                tooltip.add(Component.literal("Rotor Stages: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(formed ? (stages + " (Online)") : "Incomplete")
                                .withStyle(formed ? ChatFormatting.AQUA : ChatFormatting.RED)));
                tooltip.add(Component.literal("Output: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("+" + formatLong(gen) + " FE/t | " + rpm + " / " + SteamTurbineControllerBlockEntity.MAX_RPM + " RPM")
                                .withStyle(gen > 0 ? ChatFormatting.GREEN : ChatFormatting.YELLOW)));
                tooltip.add(Component.literal("Steam Flow: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(flow + " / " + maxFlow + " mB/t")
                                .withStyle(ChatFormatting.WHITE)));
                tooltip.add(Component.literal("Buffer: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(formatLong(eng) + " / " + formatLong(maxEng) + " FE (" + engPct + "%)")
                                .withStyle(ChatFormatting.GOLD)));
            }
        }
    }

    private static String format(int val) {
        return formatLong(val);
    }

    private static String formatLong(long val) {
        if (val >= 1_000_000_000L) return String.format("%.2fB", val / 1_000_000_000.0);
        if (val >= 1_000_000L) return String.format("%.1fM", val / 1_000_000.0);
        if (val >= 1_000L) return String.format("%.1fk", val / 1_000.0);
        return String.valueOf(val);
    }
}
