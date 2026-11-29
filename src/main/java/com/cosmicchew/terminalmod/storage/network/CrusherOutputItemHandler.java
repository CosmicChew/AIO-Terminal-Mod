package com.cosmicchew.terminalmod.storage.network;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Dedicated IItemHandler adapter for BasicCrusher and InductionCrusher when connected to the AIO Terminal network.
 * Exposes ONLY the finished machine output slot for terminal display and extraction.
 * Strictly disallows insertion so the Terminal never treats the machine as a generic dump chest.
 */
public class CrusherOutputItemHandler implements IItemHandler {
    private final Container container;
    private final int outputSlot;

    public CrusherOutputItemHandler(Container container, int outputSlot) {
        this.container = container;
        this.outputSlot = outputSlot;
    }

    @Override
    public int getSlots() {
        return 1;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        if (slot == 0) {
            return container.getItem(outputSlot);
        }
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        // Disallow any storage deposits into the crusher via the terminal network
        return stack;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (slot != 0 || amount <= 0) return ItemStack.EMPTY;
        ItemStack current = container.getItem(outputSlot);
        if (current.isEmpty()) return ItemStack.EMPTY;

        int toExtract = Math.min(amount, current.getCount());
        ItemStack extracted = current.copyWithCount(toExtract);

        if (!simulate) {
            container.removeItem(outputSlot, toExtract);
        }
        return extracted;
    }

    @Override
    public int getSlotLimit(int slot) {
        return 64;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return false;
    }
}
