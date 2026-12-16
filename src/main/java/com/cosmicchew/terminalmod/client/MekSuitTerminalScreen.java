package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.menu.MekSuitTerminalMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Dedicated client screen ({@code Dist.CLIENT}) for the equipped AIO Mek Suit {@link MekSuitTerminalMenu} ("AIO Mek Suit Terminal").
 * Hosts the integrated suit drive storage, Suit Magnet Upgrade, and scrollable {@code SUIT MODS} left rail.
 */
public class MekSuitTerminalScreen extends TerminalScreen<MekSuitTerminalMenu> {
    public MekSuitTerminalScreen(MekSuitTerminalMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }
}
