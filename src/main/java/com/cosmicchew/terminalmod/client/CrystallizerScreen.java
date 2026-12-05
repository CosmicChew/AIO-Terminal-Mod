package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.menu.CrystallizerMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

public class CrystallizerScreen extends AbstractTieredMachineScreen<CrystallizerMenu> {
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/gui/crystallizer.png");

    public CrystallizerScreen(CrystallizerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, TEXTURE, 86, 35, List.of(
                new TankWidget(0, 32, 18, 14, 48, "Input Tank")
        ));
    }
}
