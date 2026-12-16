package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.menu.HandheldTerminalMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/**
 * Dedicated client screen ({@code Dist.CLIENT}) for the portable {@link HandheldTerminalMenu} ("AIO Handheld Terminal").
 * Never renders {@code SUIT MODS} or accesses equipped AIO Mek Suit armor state.
 */
public class HandheldTerminalScreen extends TerminalScreen<HandheldTerminalMenu> {
    public HandheldTerminalScreen(HandheldTerminalMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }
}
