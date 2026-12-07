package com.cosmicchew.terminalmod.compat.jade;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.*;
import com.cosmicchew.terminalmod.block.entity.AbstractTieredMachineBlockEntity;
import com.cosmicchew.terminalmod.block.entity.ChargeStationPlateBlockEntity;
import com.cosmicchew.terminalmod.block.entity.NuclearReactorBlockEntity;
import com.cosmicchew.terminalmod.block.entity.SolarPanelBlockEntity;
import com.cosmicchew.terminalmod.block.entity.SteamTurbineControllerBlockEntity;
import com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.JadeIds;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin(TerminalMod.MODID)
public class TerminalJadePlugin implements IWailaPlugin {
    public static final Identifier TERMINAL = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "terminal");
    public static final Identifier PIPE = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "pipe");
    public static final Identifier ENERGY = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "energy");
    public static final Identifier TANK = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "tank");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(MachineDataProvider.INSTANCE, AbstractTieredMachineBlockEntity.class);
        registration.registerBlockDataProvider(PowerDataProvider.INSTANCE, SolarPanelBlockEntity.class);
        registration.registerBlockDataProvider(PowerDataProvider.INSTANCE, NuclearReactorBlockEntity.class);
        registration.registerBlockDataProvider(PowerDataProvider.INSTANCE, ChargeStationPlateBlockEntity.class);
        registration.registerBlockDataProvider(PowerDataProvider.INSTANCE, SteamTurbineControllerBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        // Terminals (covers both base and all 16 colored terminals)
        registration.registerBlockComponent(TerminalComponentProvider.INSTANCE, TerminalBlock.class);

        // Pipes & Cables
        registration.registerBlockComponent(PipeComponentProvider.INSTANCE, ItemPipeBlock.class);
        registration.registerBlockComponent(PipeComponentProvider.INSTANCE, FluidPipeBlock.class);
        registration.registerBlockComponent(PipeComponentProvider.INSTANCE, PowerCableBlock.class);
        registration.registerBlockComponent(PipeComponentProvider.INSTANCE, UniversalCableBlock.class);

        // Generators & Energy Cells
        registration.registerBlockComponent(EnergyComponentProvider.INSTANCE, SolidGeneratorBlock.class);
        registration.registerBlockComponent(EnergyComponentProvider.INSTANCE, FluidGeneratorBlock.class);
        registration.registerBlockComponent(EnergyComponentProvider.INSTANCE, EnergyCellBlock.class);

        // Tanks & Valves
        registration.registerBlockComponent(TankComponentProvider.INSTANCE, FluidTankBlock.class);
        registration.registerBlockComponent(TankComponentProvider.INSTANCE, TankValveBlock.class);

        // Phase 2 Tiered Processing Machines
        registration.registerBlockComponent(MachineComponentProvider.INSTANCE, TieredMachineBlock.class);

        // Phase 3 Power Blocks (Solar Panels, Nuclear Reactors, Charge Station Plates)
        registration.registerBlockComponent(PowerComponentProvider.INSTANCE, SolarPanelBlock.class);
        registration.registerBlockComponent(PowerComponentProvider.INSTANCE, NuclearReactorBlock.class);
        registration.registerBlockComponent(PowerComponentProvider.INSTANCE, ChargeStationPlateBlock.class);
        registration.registerBlockComponent(PowerComponentProvider.INSTANCE, SteamTurbineControllerBlock.class);

        // AIO Constructor Robot: suppress vanilla entity health bar and display status, speed, and stored FE
        registration.addTooltipCollectedCallback((tooltip, accessor) -> {
            if (accessor instanceof EntityAccessor entityAccessor
                    && entityAccessor.getEntity() instanceof AioConstructorRobotEntity) {
                tooltip.getTooltip().remove(JadeIds.MC_ENTITY_HEALTH);
            }
        });
        registration.registerEntityComponent(new IEntityComponentProvider() {
            private static final Identifier UID = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "constructor_robot");

            @Override
            public Identifier getUid() {
                return UID;
            }

            @Override
            public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
                if (!(accessor.getEntity() instanceof AioConstructorRobotEntity robot)) return;
                int status = robot.getStatus();
                String statusText = switch (status) {
                    case AioConstructorRobotEntity.STATUS_BUILDING -> "Building";
                    case AioConstructorRobotEntity.STATUS_RESTOCKING -> "Restocking";
                    case AioConstructorRobotEntity.STATUS_MISSING_ITEMS -> "Missing Items";
                    case AioConstructorRobotEntity.STATUS_LOW_BATTERY -> "Low Battery";
                    case AioConstructorRobotEntity.STATUS_CHARGING -> "Charging";
                    case AioConstructorRobotEntity.STATUS_RETURNING -> "Returning";
                    case AioConstructorRobotEntity.STATUS_DEPLETED -> "Depleted";
                    case AioConstructorRobotEntity.STATUS_NO_POWER_CELL -> "No Power Cell";
                    case AioConstructorRobotEntity.STATUS_NO_TERMINAL -> "No Terminal Bound";
                    default -> "Idle";
                };
                tooltip.add(Component.literal("Status: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(statusText).withStyle(ChatFormatting.AQUA)));
                tooltip.add(Component.literal("Speed: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(String.format(java.util.Locale.US, "%.2fx", robot.getFlightSpeedMultiplier()))
                                .withStyle(ChatFormatting.YELLOW)));
                int e = robot.getEnergy();
                int maxE = robot.getMaxEnergy();
                int pct = maxE > 0 ? Math.round((e * 100.0F) / maxE) : 0;
                tooltip.add(Component.literal("Stored FE: ").withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(String.format(java.util.Locale.US, "%,d / %,d FE (%d%%)", e, maxE, pct))
                                .withStyle(pct <= 3 ? ChatFormatting.RED : ChatFormatting.GREEN)));
            }
        }, AioConstructorRobotEntity.class);
    }
}
