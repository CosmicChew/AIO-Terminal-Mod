package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.item.TerminalItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Dedicated {@link TerminalMenu} subclass for the portable {@link TerminalItem} ("AIO Handheld Terminal").
 * Never wraps an equipped {@code AioMekArmorItem} or a placed {@code TerminalBlockEntity}.
 */
public class HandheldTerminalMenu extends TerminalMenu {
    // Client-side constructor
    public HandheldTerminalMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        super(ModMenuTypes.HANDHELD_TERMINAL_MENU.get(), containerId, playerInventory, initialData, TerminalKind.HANDHELD);
    }

    // Server-side constructor
    public HandheldTerminalMenu(int containerId, Inventory playerInventory, ItemStack handheldStack) {
        super(ModMenuTypes.HANDHELD_TERMINAL_MENU.get(), containerId, playerInventory, handheldStack, TerminalKind.HANDHELD);
        if (!(handheldStack.getItem() instanceof TerminalItem)) {
            throw new IllegalArgumentException("HandheldTerminalMenu requires a TerminalItem host stack");
        }
    }
}
