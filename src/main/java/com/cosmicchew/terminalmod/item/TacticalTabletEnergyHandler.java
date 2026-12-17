package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModDataComponents;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * NeoForge 26.1.2 {@link EnergyHandler} item capability for {@link TacticalTabletItem}.
 * Allows Charge Station Plates, Energy Cells, AIO Power Banks, Wireless Chargers,
 * external FE chargers, and Solar+ AIO Mek Suits to recharge the tablet up to 1,000,000 FE.
 */
public class TacticalTabletEnergyHandler implements EnergyHandler {
    private final ItemAccess itemAccess;

    public TacticalTabletEnergyHandler(ItemAccess itemAccess) {
        this.itemAccess = itemAccess;
    }

    @Override
    public long getAmountAsLong() {
        if (itemAccess.getAmount() <= 0 || !(itemAccess.getResource().getItem() instanceof TacticalTabletItem)) {
            return 0L;
        }
        int stored = itemAccess.getResource().getOrDefault(ModDataComponents.STORED_ENERGY.get(), 0);
        return Math.clamp(stored, 0, TacticalTabletItem.MAX_ENERGY);
    }

    @Override
    public long getCapacityAsLong() {
        if (itemAccess.getAmount() <= 0 || !(itemAccess.getResource().getItem() instanceof TacticalTabletItem)) {
            return 0L;
        }
        return TacticalTabletItem.MAX_ENERGY;
    }

    @Override
    public int insert(int amount, TransactionContext transaction) {
        if (amount <= 0) return 0;
        ItemResource resource = itemAccess.getResource();
        if (itemAccess.getAmount() <= 0 || !(resource.getItem() instanceof TacticalTabletItem)) return 0;

        int current = Math.clamp(resource.getOrDefault(ModDataComponents.STORED_ENERGY.get(), 0), 0, TacticalTabletItem.MAX_ENERGY);
        int space = Math.max(0, TacticalTabletItem.MAX_ENERGY - current);
        int toInsert = Math.min(amount, Math.min(space, TacticalTabletItem.MAX_CHARGE_RATE));
        if (toInsert <= 0) return 0;

        int next = Math.clamp(current + toInsert, 0, TacticalTabletItem.MAX_ENERGY);
        if (next == current) return 0;

        ItemResource updated = resource.with(ModDataComponents.STORED_ENERGY.get(), next);
        if (itemAccess.exchange(updated, 1, transaction) != 1) {
            return 0;
        }
        return next - current;
    }

    @Override
    public int extract(int amount, TransactionContext transaction) {
        return 0;
    }
}
