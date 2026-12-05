package com.cosmicchew.terminalmod.compat.jade;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.AbstractTieredMachineBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.fluids.FluidStack;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IServerDataProvider;

/**
 * Jade server data provider for all tiered processing machines.
 * Kept strictly separate from {@link MachineComponentProvider} as required since Jade 1.21.6+.
 */
public enum MachineDataProvider implements IServerDataProvider<BlockAccessor> {
    INSTANCE;

    public static final Identifier UID = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "machine");

    @Override
    public Identifier getUid() {
        return UID;
    }

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (accessor.getBlockEntity() instanceof AbstractTieredMachineBlockEntity machine) {
            data.putInt("Tier", machine.getTier().getTierIndex());
            data.putInt("Energy", machine.getStoredEnergy());
            data.putInt("MaxEnergy", machine.getMaxEnergy());
            data.putInt("Progress", machine.getProgress());
            data.putInt("MaxProgress", machine.getMaxProgress());
            data.putInt("ActiveFe", machine.getActiveFePerTick());
            data.putBoolean("Processing", machine.isProcessing());
            int tanks = machine.getTankCount();
            data.putInt("TankCount", tanks);
            data.putInt("InputTankCount", machine.getInputTankCount());
            data.putInt("TankCap", machine.getTankCapacity());
            for (int i = 0; i < tanks; i++) {
                data.putInt("TankCap" + i, machine.getTankCapacity(i));
                FluidStack fs = machine.getFluidTank(i);
                if (!fs.isEmpty()) {
                    Identifier key = BuiltInRegistries.FLUID.getKey(fs.getFluid());
                    data.putString("TankFluid" + i, key.toString());
                    data.putInt("TankAmt" + i, fs.getAmount());
                }
            }
        }
    }
}
