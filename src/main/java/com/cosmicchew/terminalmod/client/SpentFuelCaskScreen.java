package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.menu.SpentFuelCaskMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

public class SpentFuelCaskScreen extends AbstractContainerScreen<SpentFuelCaskMenu> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/gui/nuclear_reactor.png");

    public SpentFuelCaskScreen(SpentFuelCaskMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 166);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos;
        int y = this.topPos;
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);
        graphics.fill(x + 3, y + 2, x + this.imageWidth - 3, y + 4, 0xFF64748B);
        graphics.fill(x + 6, y + 16, x + 170, y + 68, 0xFF1A2029);
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 9; col++) {
                int sx = x + 7 + col * 18;
                int sy = y + 25 + row * 18;
                graphics.fill(sx, sy, sx + 18, sy + 18, 0xFF8B8B8B);
                graphics.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0xFF373737);
            }
        }
        graphics.text(this.font, "100% Lead Radiation Shielded", x + 10, y + 17, 0xFF4ADE80, false);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFF404040, false);
        graphics.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFF404040, false);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        this.extractTooltip(graphics, mouseX, mouseY);
    }
}
