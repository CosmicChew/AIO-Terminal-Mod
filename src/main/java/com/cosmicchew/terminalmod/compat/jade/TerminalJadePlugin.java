package com.cosmicchew.terminalmod.compat.jade;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.*;
import net.minecraft.resources.Identifier;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

@WailaPlugin(TerminalMod.MODID)
public class TerminalJadePlugin implements IWailaPlugin {
    public static final Identifier TERMINAL = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "terminal");
    public static final Identifier PIPE = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "pipe");
    public static final Identifier ENERGY = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "energy");
    public static final Identifier TANK = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "tank");

    @Override
    public void register(IWailaCommonRegistration registration) {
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
    }
}
