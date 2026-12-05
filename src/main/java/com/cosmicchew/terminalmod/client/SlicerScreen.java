package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.menu.SlicerMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

public class SlicerScreen extends AbstractTieredMachineScreen<SlicerMenu> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/gui/slicer.png");

    public SlicerScreen(SlicerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, TEXTURE, 82, 35, List.of());
    }
}
