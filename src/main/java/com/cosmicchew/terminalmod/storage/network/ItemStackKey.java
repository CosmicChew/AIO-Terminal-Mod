package com.cosmicchew.terminalmod.storage.network;

import net.minecraft.world.item.ItemStack;

public record ItemStackKey(ItemStack stack) {
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ItemStackKey that = (ItemStackKey) o;
        return ItemStack.isSameItemSameComponents(this.stack, that.stack);
    }

    @Override
    public int hashCode() {
        return ItemStack.hashItemAndComponents(this.stack);
    }
}
