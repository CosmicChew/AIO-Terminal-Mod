package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModDataComponents;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

public class PowerBankEnergyHandler implements EnergyHandler {
    private final ItemAccess itemAccess;
    private final DriveTier tier;

    public PowerBankEnergyHandler(ItemAccess itemAccess, DriveTier tier) {
        this.itemAccess = itemAccess;
        this.tier = tier;
    }

    @Override
    public long getAmountAsLong() {
        if (itemAccess.getAmount() <= 0 || !(itemAccess.getResource().getItem() instanceof PowerBankDriveItem)) {
            return 0L;
        }
        if (tier.isCreative()) {
            return Long.MAX_VALUE;
        }
        return itemAccess.getResource().getOrDefault(ModDataComponents.STORED_ENERGY_LONG.get(), 0L);
    }

    @Override
    public long getCapacityAsLong() {
        if (itemAccess.getAmount() <= 0 || !(itemAccess.getResource().getItem() instanceof PowerBankDriveItem)) {
            return 0L;
        }
        return tier.getEnergyCapacity();
    }

    @Override
    public int insert(int amount, TransactionContext transaction) {
        if (amount <= 0) return 0;
        int count = itemAccess.getAmount();
        ItemResource resource = itemAccess.getResource();
        if (count <= 0 || !(resource.getItem() instanceof PowerBankDriveItem)) return 0;
        if (tier.isCreative()) return amount;

        long current = resource.getOrDefault(ModDataComponents.STORED_ENERGY_LONG.get(), 0L);
        long cap = tier.getEnergyCapacity();
        long space = Math.max(0L, cap - current);
        int maxRate = tier.getEnergyTransferRate();
        int toInsert = (int) Math.min((long) amount, Math.min(space, (long) maxRate));
        if (toInsert <= 0) return 0;

        ItemResource newResource = resource.with(ModDataComponents.STORED_ENERGY_LONG.get(), current + toInsert);
        if (itemAccess.exchange(newResource, 1, transaction) != 1) {
            return 0;
        }
        return toInsert;
    }

    @Override
    public int extract(int amount, TransactionContext transaction) {
        if (amount <= 0) return 0;
        int count = itemAccess.getAmount();
        ItemResource resource = itemAccess.getResource();
        if (count <= 0 || !(resource.getItem() instanceof PowerBankDriveItem)) return 0;
        if (tier.isCreative()) return amount;

        long current = resource.getOrDefault(ModDataComponents.STORED_ENERGY_LONG.get(), 0L);
        int maxRate = tier.getEnergyTransferRate();
        int toExtract = (int) Math.min((long) amount, Math.min(current, (long) maxRate));
        if (toExtract <= 0) return 0;

        ItemResource newResource = resource.with(ModDataComponents.STORED_ENERGY_LONG.get(), current - toExtract);
        if (itemAccess.exchange(newResource, 1, transaction) != 1) {
            return 0;
        }
        return toExtract;
    }
}
