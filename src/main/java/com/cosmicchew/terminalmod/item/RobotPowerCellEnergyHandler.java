package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModDataComponents;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * {@link EnergyHandler} capability implementation for {@link RobotPowerCellItem},
 * persisting stored FE in {@link ModDataComponents#STORED_ENERGY}.
 */
public class RobotPowerCellEnergyHandler implements EnergyHandler {
    private final ItemAccess itemAccess;
    private final RobotPowerCellTier tier;

    public RobotPowerCellEnergyHandler(ItemAccess itemAccess, RobotPowerCellTier tier) {
        this.itemAccess = itemAccess;
        this.tier = tier;
    }

    @Override
    public long getAmountAsLong() {
        if (itemAccess.getAmount() <= 0 || !(itemAccess.getResource().getItem() instanceof RobotPowerCellItem)) {
            return 0L;
        }
        return Math.clamp(itemAccess.getResource().getOrDefault(ModDataComponents.STORED_ENERGY.get(), 0), 0, tier.getMaxEnergy());
    }

    @Override
    public long getCapacityAsLong() {
        if (itemAccess.getAmount() <= 0 || !(itemAccess.getResource().getItem() instanceof RobotPowerCellItem)) {
            return 0L;
        }
        return tier.getMaxEnergy();
    }

    @Override
    public int insert(int amount, TransactionContext transaction) {
        if (amount <= 0 || itemAccess.getAmount() <= 0) return 0;
        ItemResource resource = itemAccess.getResource();
        if (!(resource.getItem() instanceof RobotPowerCellItem)) return 0;

        int current = Math.clamp(resource.getOrDefault(ModDataComponents.STORED_ENERGY.get(), 0), 0, tier.getMaxEnergy());
        int space = Math.max(0, tier.getMaxEnergy() - current);
        int toInsert = Math.min(amount, Math.min(space, tier.getMaxChargeIntake()));
        if (toInsert <= 0) return 0;

        ItemResource newResource = resource.with(ModDataComponents.STORED_ENERGY.get(), current + toInsert);
        if (itemAccess.exchange(newResource, 1, transaction) != 1) {
            return 0;
        }
        return toInsert;
    }

    @Override
    public int extract(int amount, TransactionContext transaction) {
        if (amount <= 0 || itemAccess.getAmount() <= 0) return 0;
        ItemResource resource = itemAccess.getResource();
        if (!(resource.getItem() instanceof RobotPowerCellItem)) return 0;

        int current = Math.clamp(resource.getOrDefault(ModDataComponents.STORED_ENERGY.get(), 0), 0, tier.getMaxEnergy());
        int toExtract = Math.min(amount, Math.min(current, tier.getMaxChargeIntake()));
        if (toExtract <= 0) return 0;

        ItemResource newResource = resource.with(ModDataComponents.STORED_ENERGY.get(), current - toExtract);
        if (itemAccess.exchange(newResource, 1, transaction) != 1) {
            return 0;
        }
        return toExtract;
    }
}
