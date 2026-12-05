package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.menu.ElectrolyzerMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

public class ElectrolyzerScreen extends AbstractTieredMachineScreen<ElectrolyzerMenu> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/gui/electrolyzer.png");

    public ElectrolyzerScreen(ElectrolyzerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, TEXTURE, 68, 35, List.of(
                new TankWidget(0, 26, 18, 14, 48, "Input Tank"),
                new TankWidget(1, 126, 18, 14, 48, "Output Tank 1"),
                new TankWidget(2, 148, 18, 14, 48, "Output Tank 2")
        ));
    }
}
