package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.init.ModMenuTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/**
 * Menu for the unified AIO Drone & Mek Command Tablet GUI.
 */
public class AioCommandTabletMenu extends AbstractContainerMenu {
    public AioCommandTabletMenu(int containerId, Inventory playerInv, CompoundTag data) {
        super(ModMenuTypes.AIO_COMMAND_TABLET_MENU.get(), containerId);
    }

    public AioCommandTabletMenu(int containerId, Inventory playerInv) {
        super(ModMenuTypes.AIO_COMMAND_TABLET_MENU.get(), containerId);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }
}
