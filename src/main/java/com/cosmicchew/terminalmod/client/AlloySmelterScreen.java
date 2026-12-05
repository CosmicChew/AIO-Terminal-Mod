package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.menu.AlloySmelterMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

public class AlloySmelterScreen extends AbstractTieredMachineScreen<AlloySmelterMenu> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/gui/alloy_smelter.png");

    public AlloySmelterScreen(AlloySmelterMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, TEXTURE, 100, 35, List.of());
    }
}
