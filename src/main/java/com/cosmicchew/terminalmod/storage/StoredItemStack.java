package com.cosmicchew.terminalmod.storage;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;

public class StoredItemStack {
    private final int slotIndex;
    private final ItemStack prototype; // 1-count prototype storing exact components, NBT, damage, enchantments
    private long count;
    private String metadataHash;

    public StoredItemStack(int slotIndex, ItemStack prototype, long count) {
        this.slotIndex = slotIndex;
        this.prototype = prototype.isEmpty() ? ItemStack.EMPTY : prototype.copyWithCount(1);
        this.count = Math.max(0, count);
        this.metadataHash = computeMetadataHash();
    }

    public int getSlotIndex() {
        return slotIndex;
    }

    public ItemStack getPrototype() {
        return prototype.copy();
    }

    public long getCount() {
        return count;
    }

    public void setCount(long count) {
        this.count = Math.max(0, count);
        this.metadataHash = computeMetadataHash();
    }

    public void grow(long amount) {
        setCount(this.count + amount);
    }

    public void shrink(long amount) {
        setCount(Math.max(0, this.count - amount));
    }

    public boolean isEmpty() {
        return prototype.isEmpty() || count <= 0;
    }

    public String getMetadataHash() {
        return metadataHash;
    }

    public String computeMetadataHash() {
        if (isEmpty()) {
            return "";
        }
        int compHash = ItemStack.hashItemAndComponents(prototype);
        return slotIndex + ":" + compHash + ":" + count;
    }

    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Slot", slotIndex);
        tag.putLong("Count", count);
        tag.putString("Hash", metadataHash);

        if (!prototype.isEmpty()) {
            ItemStack.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), prototype)
                    .resultOrPartial()
                    .ifPresent(itemTag -> tag.put("Item", itemTag));
        }

        return tag;
    }

    public static StoredItemStack load(HolderLookup.Provider registries, CompoundTag tag) {
        int slot = tag.getIntOr("Slot", -1);
        long count = tag.getLongOr("Count", 0L);

        if (slot < 0 || count <= 0) {
            return null;
        }

        ItemStack item = com.cosmicchew.terminalmod.item.TerminalItem.loadItem(tag, "Item", registries);

        if (item.isEmpty()) {
            return null;
        }

        return new StoredItemStack(slot, item, count);
    }
}
