package com.cosmicchew.terminalmod.menu.slot;

import com.cosmicchew.terminalmod.item.UpgradeCardItem;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class UpgradeSlot extends Slot {
    private final Runnable onUpgradeChanged;
    private final boolean isBlock;

    public UpgradeSlot(Container container, int slot, int x, int y, Runnable onUpgradeChanged, boolean isBlock) {
        super(container, slot, x, y);
        this.onUpgradeChanged = onUpgradeChanged;
        this.isBlock = isBlock;
    }

    public UpgradeSlot(Container container, int slot, int x, int y, Runnable onUpgradeChanged) {
        this(container, slot, x, y, onUpgradeChanged, false);
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof UpgradeCardItem upgradeItem)) {
            return false;
        }
        com.cosmicchew.terminalmod.item.UpgradeType type = upgradeItem.getUpgradeType();
        if (isBlock) {
            // Terminal Block UI: Disallow handheld Magnet Card, allow Terminal Block Magnet Card
            if (type == com.cosmicchew.terminalmod.item.UpgradeType.MAGNET) {
                return false;
            }
        } else {
            // Handheld Terminal UI: Disallow Terminal Block Magnet Card, allow handheld Magnet Card
            if (type == com.cosmicchew.terminalmod.item.UpgradeType.BLOCK_MAGNET) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return 1;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (onUpgradeChanged != null) {
            onUpgradeChanged.run();
        }
    }

    @Override
    public void onTake(net.minecraft.world.entity.player.Player player, ItemStack stack) {
        super.onTake(player, stack);
        if (onUpgradeChanged != null) {
            onUpgradeChanged.run();
        }
    }

    @Override
    public ItemStack remove(int amount) {
        ItemStack result = super.remove(amount);
        if (onUpgradeChanged != null) {
            onUpgradeChanged.run();
        }
        return result;
    }
}
