package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModDataComponents;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * NeoForge EnergyHandler item capability for {@link AioMekSwordItem}.
 * Allows Charge Station Plates, Energy Cells, and external chargers to recharge up to 10M FE.
 */
public class AioMekSwordEnergyHandler implements EnergyHandler {
    private final ItemAccess itemAccess;

    public AioMekSwordEnergyHandler(ItemAccess itemAccess) {
        this.itemAccess = itemAccess;
    }

    @Override
    public long getAmountAsLong() {
        if (itemAccess.getAmount() <= 0 || !(itemAccess.getResource().getItem() instanceof AioMekSwordItem)) {
            return 0L;
        }
        return itemAccess.getResource().getOrDefault(ModDataComponents.STORED_ENERGY.get(), 0);
    }

    @Override
    public long getCapacityAsLong() {
        if (itemAccess.getAmount() <= 0 || !(itemAccess.getResource().getItem() instanceof AioMekSwordItem)) {
            return 0L;
        }
        return AioMekSwordItem.MAX_ENERGY;
    }

    @Override
    public int insert(int amount, TransactionContext transaction) {
        if (amount <= 0) return 0;
        ItemResource resource = itemAccess.getResource();
        if (itemAccess.getAmount() <= 0 || !(resource.getItem() instanceof AioMekSwordItem)) return 0;

        int current = resource.getOrDefault(ModDataComponents.STORED_ENERGY.get(), 0);
        int space = Math.max(0, AioMekSwordItem.MAX_ENERGY - current);
        int toInsert = Math.min(amount, Math.min(space, AioMekSwordItem.MAX_CHARGE_RATE));
        if (toInsert <= 0) return 0;

        ItemResource updated = resource.with(ModDataComponents.STORED_ENERGY.get(), current + toInsert);
        if (itemAccess.exchange(updated, 1, transaction) != 1) {
            return 0;
        }
        return toInsert;
    }

    @Override
    public int extract(int amount, TransactionContext transaction) {
        return 0;
    }
}
