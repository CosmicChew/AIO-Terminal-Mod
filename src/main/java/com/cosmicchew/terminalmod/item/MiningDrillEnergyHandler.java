package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModDataComponents;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * NeoForge EnergyHandler capability implementation for FE-powered Mining Drills.
 */
public class MiningDrillEnergyHandler implements EnergyHandler {
    private final ItemAccess itemAccess;
    private final DrillTier tier;

    public MiningDrillEnergyHandler(ItemAccess itemAccess, DrillTier tier) {
        this.itemAccess = itemAccess;
        this.tier = tier;
    }

    @Override
    public long getAmountAsLong() {
        if (itemAccess.getAmount() <= 0 || !(itemAccess.getResource().getItem() instanceof MiningDrillItem)) {
            return 0L;
        }
        return itemAccess.getResource().getOrDefault(ModDataComponents.STORED_ENERGY.get(), 0);
    }

    @Override
    public long getCapacityAsLong() {
        if (itemAccess.getAmount() <= 0 || !(itemAccess.getResource().getItem() instanceof MiningDrillItem)) {
            return 0L;
        }
        return tier.getEnergyCapacity();
    }

    @Override
    public int insert(int amount, TransactionContext transaction) {
        if (amount <= 0) return 0;
        ItemResource resource = itemAccess.getResource();
        if (itemAccess.getAmount() <= 0 || !(resource.getItem() instanceof MiningDrillItem)) return 0;

        int current = resource.getOrDefault(ModDataComponents.STORED_ENERGY.get(), 0);
        int space = Math.max(0, tier.getEnergyCapacity() - current);
        int toInsert = Math.min(amount, Math.min(space, tier.getMaxChargeRate()));
        if (toInsert <= 0) return 0;

        ItemResource updated = resource.with(ModDataComponents.STORED_ENERGY.get(), current + toInsert);
        if (itemAccess.exchange(updated, 1, transaction) != 1) {
            return 0;
        }
        return toInsert;
    }

    @Override
    public int extract(int amount, TransactionContext transaction) {
        return 0; // Drills only receive charge; energy is consumed while mining
    }
}
