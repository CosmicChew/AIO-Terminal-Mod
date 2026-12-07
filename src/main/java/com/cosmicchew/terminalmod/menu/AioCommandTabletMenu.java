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
    private final net.minecraft.server.level.ServerPlayer serverPlayer;
    private int syncTickCounter = 0;

    public AioCommandTabletMenu(int containerId, Inventory playerInv, CompoundTag data) {
        super(ModMenuTypes.AIO_COMMAND_TABLET_MENU.get(), containerId);
        this.serverPlayer = playerInv.player instanceof net.minecraft.server.level.ServerPlayer sp ? sp : null;
    }

    public AioCommandTabletMenu(int containerId, Inventory playerInv) {
        super(ModMenuTypes.AIO_COMMAND_TABLET_MENU.get(), containerId);
        this.serverPlayer = playerInv.player instanceof net.minecraft.server.level.ServerPlayer sp ? sp : null;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        if (serverPlayer != null && serverPlayer.isAlive()
                && serverPlayer.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            if (syncTickCounter == 0 || syncTickCounter >= 20) {
                syncTickCounter = 0;
                com.cosmicchew.terminalmod.network.AioCommandTabletActionPayload.sendSync(serverPlayer, serverLevel);
            }
            syncTickCounter++;
        }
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
