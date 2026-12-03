package com.cosmicchew.terminalmod.storage.network;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

/**
 * Common conduit interface for block entities that can carry items across
 * the Storage Grid network (e.g., ItemPipeBlockEntity and UniversalCableBlockEntity).
 */
public interface IItemConduit {
    /**
     * Whether this conduit can currently conduct items through the storage network.
     * Returns false if the item channel is disabled.
     */
    default boolean canConductItems() {
        return true;
    }

    /**
     * Whether this conduit allows item connection in the given direction.
     * Returns false if that side is disabled.
     */
    default boolean canConnectItemSide(Direction direction) {
        return true;
    }

    /**
     * Filter check for items transferred or accessed through this conduit.
     */
    default boolean shouldTransferItem(ItemStack stack) {
        return true;
    }

    /**
     * Per-face filter check for items transferred or accessed through a specific conduit face.
     */
    default boolean shouldTransferItem(Direction direction, ItemStack stack) {
        return shouldTransferItem(stack);
    }

    /**
     * Whether this conduit side can be indexed as a passive external storage bus
     * for the Terminal Storage network.
     * When false (e.g. Extract, Request, or Insert mode on an Item Pipe), adjacent
     * inventories are treated strictly as logistical endpoints, NOT virtual storage buses.
     */
    default boolean canIndexSideAsStorage(Direction direction) {
        return true;
    }
}
