package com.cosmicchew.terminalmod.compat.jade;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.ChargeStationPlateBlockEntity;
import com.cosmicchew.terminalmod.block.entity.NuclearReactorBlockEntity;
import com.cosmicchew.terminalmod.block.entity.SolarPanelBlockEntity;
import com.cosmicchew.terminalmod.block.entity.SteamTurbineControllerBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IServerDataProvider;

/**
 * Jade server data provider for Solar Panels, Nuclear Reactors, and Charge Station Plates.
 * Kept strictly separate from {@link PowerComponentProvider} as required since Jade 1.21.6+.
 */
public enum PowerDataProvider implements IServerDataProvider<BlockAccessor> {
    INSTANCE;

    public static final Identifier UID = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "phase3_power");

    @Override
    public Identifier getUid() {
        return UID;
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        BlockEntity be = accessor.getBlockEntity();
        if (be instanceof SolarPanelBlockEntity solar) {
            data.putString("Kind", "solar");
            data.putInt("Tier", solar.getTier().getTierIndex());
            data.putInt("Energy", solar.getStoredEnergy());
            data.putInt("MaxEnergy", solar.getMaxEnergy());
            data.putInt("Gen", solar.getCurrentGeneration());
            data.putInt("Peak", solar.getPeakGeneration());
            data.putBoolean("Sky", solar.isSkyVisible());
            data.putBoolean("Day", solar.isDaytime());
        } else if (be instanceof NuclearReactorBlockEntity reactor) {
            data.putString("Kind", "reactor");
            data.putInt("Tier", reactor.getTier().getTierIndex());
            data.putInt("Steam", reactor.getSteamAmount());
            data.putInt("MaxSteam", reactor.getMaxSteamCapacity());
            data.putInt("Gen", reactor.getActiveSteamGeneration());
            data.putInt("FuelRem", reactor.getFuelBurnRemaining());
            data.putInt("FuelMax", reactor.getFuelBurnMax());
            data.putInt("Coolant", reactor.getCoolantAmount());
            data.putInt("Temp", reactor.getTemperature());
            data.putInt("Status", reactor.getStatus());
        } else if (be instanceof ChargeStationPlateBlockEntity plate) {
            data.putString("Kind", "plate");
            data.putInt("Tier", plate.getTier().getTierIndex());
            data.putInt("Energy", plate.getStoredEnergy());
            data.putInt("MaxEnergy", plate.getMaxEnergy());
            data.putInt("Transfer", plate.getLastTransferRate());
            data.putInt("MaxTransfer", plate.getTransferRate());
        } else if (be instanceof SteamTurbineControllerBlockEntity turbine) {
            data.putString("Kind", "turbine");
            data.putBoolean("Formed", turbine.isFormed());
            data.putInt("Stages", turbine.getRotorShaftHeight());
            data.putInt("Rpm", turbine.getRpm());
            data.putLong("GenLong", turbine.getActiveGeneration());
            data.putInt("SteamFlow", turbine.getActiveSteamFlow());
            data.putInt("MaxSteamFlow", turbine.getMaxSteamFlow());
            data.putLong("EnergyLong", turbine.getStoredEnergy());
            data.putLong("MaxEnergyLong", turbine.getEnergyCapacity());
        }
    }
}
