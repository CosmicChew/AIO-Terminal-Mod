package com.cosmicchew.terminalmod.menu.slot;

import com.cosmicchew.terminalmod.item.FluidDiskDriveItem;
import com.cosmicchew.terminalmod.item.ItemDiskDriveItem;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.function.BooleanSupplier;

public class DriveSlot extends Slot {
    private final Runnable onDriveChanged;
    private final int bayIndex;
    private final BooleanSupplier isWirelessLinked;

    public DriveSlot(Container container, int slot, int x, int y, Runnable onDriveChanged, BooleanSupplier isWirelessLinked) {
        super(container, slot, x, y);
        this.bayIndex = slot;
        this.onDriveChanged = onDriveChanged;
        this.isWirelessLinked = isWirelessLinked;
    }

    public DriveSlot(Container container, int slot, int x, int y, Runnable onDriveChanged) {
        this(container, slot, x, y, onDriveChanged, () -> false);
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        if (isWirelessLinked != null && isWirelessLinked.getAsBoolean()) {
            return false;
        }
        if (bayIndex == 0) {
            return stack.getItem() instanceof ItemDiskDriveItem;
        } else if (bayIndex == 1) {
            return stack.getItem() instanceof FluidDiskDriveItem;
        }
        return isDriveItem(stack);
    }

    public static boolean isDriveItem(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() instanceof ItemDiskDriveItem || stack.getItem() instanceof FluidDiskDriveItem);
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
        if (onDriveChanged != null) {
            onDriveChanged.run();
        }
    }

    @Override
    public void onTake(net.minecraft.world.entity.player.Player player, ItemStack stack) {
        super.onTake(player, stack);
        if (onDriveChanged != null) {
            onDriveChanged.run();
        }
    }

    @Override
    public ItemStack remove(int amount) {
        ItemStack result = super.remove(amount);
        if (onDriveChanged != null) {
            onDriveChanged.run();
        }
        return result;
    }
}
