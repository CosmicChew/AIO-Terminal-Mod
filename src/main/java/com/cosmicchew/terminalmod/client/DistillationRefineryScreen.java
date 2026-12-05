package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.menu.DistillationRefineryMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

public class DistillationRefineryScreen extends AbstractTieredMachineScreen<DistillationRefineryMenu> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/gui/distillation_refinery.png");

    public DistillationRefineryScreen(DistillationRefineryMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, TEXTURE, 56, 35, List.of(
                new TankWidget(0, 30, 18, 16, 48, "Feedstock Tank"),
                new TankWidget(1, 88, 18, 14, 48, "Fraction Tank 1"),
                new TankWidget(2, 108, 18, 14, 48, "Fraction Tank 2"),
                new TankWidget(3, 128, 18, 14, 48, "Fraction Tank 3")
        ));
    }
}
