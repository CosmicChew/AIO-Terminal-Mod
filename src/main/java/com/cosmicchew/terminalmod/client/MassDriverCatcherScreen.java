package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.block.entity.MassDriverCatcherBlockEntity;
import com.cosmicchew.terminalmod.menu.MassDriverCatcherMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.Locale;

public class MassDriverCatcherScreen extends AbstractContainerScreen<MassDriverCatcherMenu> {
    public MassDriverCatcherScreen(MassDriverCatcherMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 186, 200);
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos, y = this.topPos;
        graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF141923);
        drawOutline(graphics, x, y, this.imageWidth, this.imageHeight, 0xFF2D384B);
        graphics.fill(x + 2, y + 2, x + this.imageWidth - 2, y + 4, 0xFF00E5FF);

        int fluid = this.menu.getData().get(0);
        int fx = x + 38, fy = y + 28, fw = 134, fh = 8;
        drawOutline(graphics, fx - 1, fy - 1, fw + 2, fh + 2, 0xFF2A3548);
        graphics.fill(fx, fy, fx + fw, fy + fh, 0xFF0A0D12);
        int fFill = Math.round(fw * Mth.clamp((float) fluid / (float) MassDriverCatcherBlockEntity.MAX_FLUID, 0.0F, 1.0F));
        if (fFill > 0) graphics.fill(fx, fy, fx + fFill, fy + fh, 0xFF38BDF8);
        graphics.text(this.font, String.format(Locale.US, "Fluid Buffer: %,d / %,d mB", fluid, MassDriverCatcherBlockEntity.MAX_FLUID),
                fx, y + 39, 0xFF7DD3FC, false);

        for (int i = 0; i < this.menu.slots.size(); i++) {
            Slot s = this.menu.slots.get(i);
            int sx = x + s.x - 1, sy = y + s.y - 1;
            graphics.fill(sx, sy, sx + 18, sy + 18, 0xFF0E121A);
            drawOutline(graphics, sx, sy, 18, 18, i == 0 ? 0xFFF59E0B : 0xFF2A3548);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(this.font, this.title, 12, 8, 0xFF00E5FF, false);
    }

    private static void drawOutline(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y + 1, x + 1, y + h - 1, c);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, c);
    }
}
