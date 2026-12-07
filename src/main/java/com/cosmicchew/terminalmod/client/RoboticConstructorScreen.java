package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.menu.RoboticConstructorMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;
import java.util.Locale;

public class RoboticConstructorScreen extends AbstractContainerScreen<RoboticConstructorMenu> {

    public RoboticConstructorScreen(RoboticConstructorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 166);
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos;
        int y = this.topPos;

        // AE2-inspired dark-slate panel
        graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF141923);
        drawOutline(graphics, x, y, this.imageWidth, this.imageHeight, 0xFF2D384B);
        graphics.fill(x + 2, y + 2, x + this.imageWidth - 2, y + 4, 0xFF00E5FF);

        // Slots background
        for (Slot s : this.menu.slots) {
            int sx = x + s.x - 1;
            int sy = y + s.y - 1;
            graphics.fill(sx, sy, sx + 18, sy + 18, 0xFF0E121A);
            drawOutline(graphics, sx, sy, 18, 18, s.index == 6 ? 0xFF00E5FF : 0xFF2A3548);
        }

        // Energy Bar (10, 18, 12x48)
        int ex = x + 10, ey = y + 18, ew = 12, eh = 48;
        drawOutline(graphics, ex - 1, ey - 1, ew + 2, eh + 2, 0xFF2A3548);
        graphics.fill(ex, ey, ex + ew, ey + eh, 0xFF0B0E14);
        float eRatio = Math.clamp((float) this.menu.getEnergy() / (float) Math.max(1, this.menu.getMaxEnergy()), 0.0F, 1.0F);
        int eFill = Math.round(eh * eRatio);
        if (eFill > 0) {
            graphics.fill(ex, ey + (eh - eFill), ex + ew, ey + eh, 0xFF00B4D8);
            graphics.fill(ex + 1, ey + (eh - eFill), ex + 3, ey + eh, 0xFF7DD3FC);
        }

        // Assembly Progress Bar (94, 38, 30x8)
        int px = x + 94, py = y + 38, pw = 30, ph = 8;
        drawOutline(graphics, px - 1, py - 1, pw + 2, ph + 2, 0xFF2A3548);
        graphics.fill(px, py, px + pw, py + ph, 0xFF0B0E14);
        int prog = this.menu.getProgress();
        if (prog > 0) {
            float pRatio = Math.clamp((float) prog / (float) this.menu.getMaxProgress(), 0.0F, 1.0F);
            graphics.fill(px, py, px + Math.max(1, Math.round(pw * pRatio)), py + ph, 0xFF00E5FF);
        }

        if (mouseX >= ex && mouseX < ex + ew && mouseY >= ey && mouseY < ey + eh) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Workstation Buffer").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.literal(String.format(Locale.US, "%,d / %,d FE", this.menu.getEnergy(), this.menu.getMaxEnergy())).withStyle(ChatFormatting.WHITE)
            ), mouseX, mouseY);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(this.font, this.title, 8, 7, 0xFF00E5FF, false);
        graphics.text(this.font, this.playerInventoryTitle, 8, 73, 0xFF94A3B8, false);
    }

    private static void drawOutline(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y + 1, x + 1, y + h - 1, color);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }
}
