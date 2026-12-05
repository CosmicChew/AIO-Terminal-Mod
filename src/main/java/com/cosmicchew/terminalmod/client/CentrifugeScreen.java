package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.menu.CentrifugeMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

public class CentrifugeScreen extends AbstractTieredMachineScreen<CentrifugeMenu> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/gui/centrifuge.png");

    public CentrifugeScreen(CentrifugeMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, TEXTURE, 68, 35, List.of(
                new TankWidget(0, 26, 18, 14, 48, "Input Tank"),
                new TankWidget(1, 138, 18, 14, 48, "Output Tank 1"),
                new TankWidget(2, 156, 18, 14, 48, "Output Tank 2")
        ));
    }
}
