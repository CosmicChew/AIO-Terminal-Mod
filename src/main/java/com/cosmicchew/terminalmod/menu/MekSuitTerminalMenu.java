package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Dedicated {@link TerminalMenu} subclass for the equipped AIO Mek Suit integrated terminal ("AIO Mek Suit Terminal").
 * Reads/writes drives, Suit Magnet Upgrade, and SUIT MODS directly to the equipped {@link AioMekArmorItem}.
 */
public class MekSuitTerminalMenu extends TerminalMenu {
    // Client-side constructor
    public MekSuitTerminalMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        super(ModMenuTypes.MEK_SUIT_TERMINAL_MENU.get(), containerId, playerInventory, initialData, TerminalKind.MEK_SUIT);
    }

    // Server-side constructor
    public MekSuitTerminalMenu(int containerId, Inventory playerInventory, ItemStack armorStack) {
        super(ModMenuTypes.MEK_SUIT_TERMINAL_MENU.get(), containerId, playerInventory, armorStack, TerminalKind.MEK_SUIT);
        if (!(armorStack.getItem() instanceof AioMekArmorItem)) {
            throw new IllegalArgumentException("MekSuitTerminalMenu requires an AioMekArmorItem host stack");
        }
    }
}
