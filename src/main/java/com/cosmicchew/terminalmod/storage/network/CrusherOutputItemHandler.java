package com.cosmicchew.terminalmod.storage.network;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Dedicated ResourceHandler adapter for BasicCrusher and InductionCrusher when connected to the AIO Terminal network.
 * Exposes ONLY the finished machine output slot for terminal display and extraction.
 * Strictly disallows insertion so the Terminal never treats the machine as a generic dump chest.
 */
public class CrusherOutputItemHandler implements ResourceHandler<ItemResource> {
    private final Container container;
    private final int outputSlot;

    private final SnapshotJournal<ItemStack> snapshotJournal = new SnapshotJournal<>() {
        @Override
        protected ItemStack createSnapshot() {
            return container.getItem(outputSlot).copy();
        }

        @Override
        protected void revertToSnapshot(ItemStack snapshot) {
            container.setItem(outputSlot, snapshot);
        }

        @Override
        protected void onRootCommit(ItemStack originalState) {
            container.setChanged();
        }
    };

    public CrusherOutputItemHandler(Container container, int outputSlot) {
        this.container = container;
        this.outputSlot = outputSlot;
    }

    @Override
    public int size() {
        return 1;
    }

    @Override
    public ItemResource getResource(int index) {
        if (index != 0) return ItemResource.EMPTY;
        ItemStack stack = container.getItem(outputSlot);
        return stack.isEmpty() ? ItemResource.EMPTY : ItemResource.of(stack);
    }

    @Override
    public long getAmountAsLong(int index) {
        if (index != 0) return 0L;
        return container.getItem(outputSlot).getCount();
    }

    @Override
    public long getCapacityAsLong(int index, ItemResource resource) {
        if (index != 0) return 0L;
        return resource.isEmpty() ? 64L : Math.min(64L, resource.getMaxStackSize());
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        return false;
    }

    @Override
    public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
        // Disallow any storage deposits into the crusher via the terminal network
        return 0;
    }

    @Override
    public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
        if (index != 0 || resource.isEmpty() || amount <= 0) return 0;
        ItemStack current = container.getItem(outputSlot);
        if (current.isEmpty() || !resource.matches(current)) return 0;

        int toExtract = Math.min(amount, current.getCount());
        if (toExtract <= 0) return 0;

        snapshotJournal.updateSnapshots(transaction);
        ItemStack updated = current.copy();
        updated.shrink(toExtract);
        container.setItem(outputSlot, updated.isEmpty() ? ItemStack.EMPTY : updated);
        return toExtract;
    }
}
