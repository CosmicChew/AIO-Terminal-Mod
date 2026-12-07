package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.menu.AbstractCrusherMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Shared base GUI screen for Basic and Induction Crushers providing water tank,
 * steam pressure gauge, progress arrow, ghost slot, and tooltip rendering.
 */
public abstract class AbstractCrusherScreen<T extends AbstractCrusherMenu> extends AbstractContainerScreen<T> {
    protected static final Identifier BURN_PROGRESS_SPRITE =
            Identifier.withDefaultNamespace("container/furnace/burn_progress");

    protected AbstractCrusherScreen(T menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 166);
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;
    }

    protected void drawWaterTank(
            GuiGraphicsExtractor graphics,
            int waterX,
            int waterY,
            int waterW,
            int waterH,
            int labelOffsetY
    ) {
        drawBoxOutline(graphics, waterX - 1, waterY - 1, waterW + 2, waterH + 2, 0xFF373737);
        graphics.fill(waterX, waterY, waterX + waterW, waterY + waterH, 0xFF141920);

        int filledWater = Math.round(waterH * Math.clamp(this.menu.getWaterRatio(), 0f, 1f));
        if (filledWater > 0) {
            int fy = waterY + (waterH - filledWater);
            graphics.fill(waterX, fy, waterX + waterW, waterY + waterH, 0xFF2471A3);
            graphics.fill(waterX + 1, fy, waterX + 3, waterY + waterH, 0xFF5DADE2);
            graphics.fill(waterX + waterW - 2, fy, waterX + waterW, waterY + waterH, 0xFF1B4F72);
            graphics.fill(waterX, fy, waterX + waterW, fy + 1, 0xFF85C1E9);
        }

        drawGaugeTicks(graphics, waterX, waterY, waterW, waterH, true);

        int h2oWidth = this.font.width("H2O");
        int h2oX = waterX + (waterW - h2oWidth) / 2;
        graphics.text(this.font, Component.literal("H2O"), h2oX, waterY + waterH + labelOffsetY, 0xFF3498DB, false);
    }

    protected void drawPressureGauge(
            GuiGraphicsExtractor graphics,
            int pressX,
            int pressY,
            int pressW,
            int pressH,
            int minThreshold,
            int threshOffsetFromBottom,
            int labelOffsetY
    ) {
        drawBoxOutline(graphics, pressX - 1, pressY - 1, pressW + 2, pressH + 2, 0xFF373737);
        graphics.fill(pressX, pressY, pressX + pressW, pressY + pressH, 0xFF181818);

        int pressure = this.menu.getPressure();
        int filledPress = Math.round(pressH * Math.clamp(this.menu.getPressureRatio(), 0f, 1f));
        boolean isReady = pressure >= minThreshold;

        if (filledPress > 0) {
            int py = pressY + (pressH - filledPress);
            if (isReady) {
                graphics.fill(pressX, py, pressX + pressW, pressY + pressH, 0xFFE67E22);
                graphics.fill(pressX + 1, py, pressX + 3, pressY + pressH, 0xFFFAD7A0);
                graphics.fill(pressX + pressW - 2, py, pressX + pressW, pressY + pressH, 0xFFD35400);
                graphics.fill(pressX, py, pressX + pressW, py + 1, 0xFFFFF176);
            } else {
                graphics.fill(pressX, py, pressX + pressW, pressY + pressH, 0xFF7F8C8D);
                graphics.fill(pressX + 1, py, pressX + 3, pressY + pressH, 0xFFBDC3C7);
                graphics.fill(pressX + pressW - 2, py, pressX + pressW, pressY + pressH, 0xFF5D6D7E);
                graphics.fill(pressX, py, pressX + pressW, py + 1, 0xFFEAEDED);
            }
        }

        drawGaugeTicks(graphics, pressX, pressY, pressW, pressH, false);

        int threshY = pressY + pressH - threshOffsetFromBottom;
        graphics.fill(pressX - 1, threshY, pressX + pressW + 1, threshY + 1, 0xFFFF3333);
        graphics.fill(pressX - 3, threshY - 1, pressX - 1, threshY + 2, 0xFFFF3333);

        int psiWidth = this.font.width("PSI");
        int psiX = pressX + (pressW - psiWidth) / 2;
        int psiColor = isReady ? 0xFFE67E22 : 0xFF7F8C8D;
        graphics.text(this.font, Component.literal("PSI"), psiX, pressY + pressH + labelOffsetY, psiColor, false);
    }

    private static void drawGaugeTicks(GuiGraphicsExtractor graphics, int gx, int gy, int gw, int gh, boolean bothSides) {
        int q1 = gy + gh - (gh / 4);
        int q2 = gy + gh - (gh / 2);
        int q3 = gy + gh - ((gh * 3) / 4);
        if (bothSides) {
            graphics.fill(gx, q1, gx + 3, q1 + 1, 0x80FFFFFF);
            graphics.fill(gx + gw - 3, q1, gx + gw, q1 + 1, 0x80FFFFFF);
            graphics.fill(gx, q2, gx + 4, q2 + 1, 0xAAFFFFFF);
            graphics.fill(gx + gw - 4, q2, gx + gw, q2 + 1, 0xAAFFFFFF);
            graphics.fill(gx, q3, gx + 3, q3 + 1, 0x80FFFFFF);
            graphics.fill(gx + gw - 3, q3, gx + gw, q3 + 1, 0x80FFFFFF);
        } else {
            graphics.fill(gx + gw - 3, q1, gx + gw, q1 + 1, 0x60FFFFFF);
            graphics.fill(gx + gw - 4, q2, gx + gw, q2 + 1, 0x80FFFFFF);
            graphics.fill(gx + gw - 3, q3, gx + gw, q3 + 1, 0x60FFFFFF);
        }
    }

    protected void drawProgressArrow(GuiGraphicsExtractor graphics, int arrowX, int arrowY) {
        graphics.fill(arrowX, arrowY + 5, arrowX + 15, arrowY + 11, 0xFF282F36);
        for (int i = 0; i < 8; i++) {
            graphics.fill(arrowX + 15 + i, arrowY + 8 - i, arrowX + 16 + i, arrowY + 8 + i + 1, 0xFF282F36);
        }

        float crushRatio = this.menu.getCrushProgressRatio();
        if (crushRatio > 0f) {
            int progressW = Math.round(crushRatio * 24f);
            if (progressW > 0) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BURN_PROGRESS_SPRITE, 24, 16, 0, 0, arrowX, arrowY, progressW, 16);
            }
        }
    }

    protected void drawGhostSlot(GuiGraphicsExtractor graphics, int slotIndex, int x, int y, ItemStack hint) {
        Slot slot = this.menu.getSlot(slotIndex);
        if (!slot.hasItem()) {
            graphics.item(hint, x, y);
            graphics.fill(x, y, x + 16, y + 16, 0xABC6C6C6);
        }
    }

    protected void showWaterTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int water = this.menu.getWater();
        int waterCap = this.menu.getWaterCapacity();
        String waterStatus = (water >= waterCap) ? "Full" : (water >= 1000 ? "Ready" : (water > 0 ? "Low" : "Empty"));
        ChatFormatting statusColor = (water >= 1000) ? ChatFormatting.GREEN : (water > 0 ? ChatFormatting.YELLOW : ChatFormatting.RED);
        graphics.setComponentTooltipForNextFrame(this.font, List.of(
                Component.literal("Water Reservoir").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                Component.literal("Water: " + String.format("%,d", water) + " / " + String.format("%,d", waterCap) + " mB").withStyle(ChatFormatting.WHITE),
                Component.literal("• Status: " + waterStatus).withStyle(statusColor),
                Component.literal("• Insert Water Bucket or pipe water in").withStyle(ChatFormatting.GRAY)
        ), mouseX, mouseY);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(this.font, this.title, 8, 6, 0xFF404040, false);
        graphics.text(this.font, this.playerInventoryTitle, 8, 74, 0xFF404040, false);
    }

    protected static void drawBoxOutline(GuiGraphicsExtractor graphics, int bx, int by, int bw, int bh, int color) {
        graphics.fill(bx, by, bx + bw, by + 1, color);
        graphics.fill(bx, by + bh - 1, bx + bw, by + bh, color);
        graphics.fill(bx, by + 1, bx + 1, by + bh - 1, color);
        graphics.fill(bx + bw - 1, by + 1, bx + bw, by + bh - 1, color);
    }

    protected static boolean insideRect(double mouseX, double mouseY, int rx, int ry, int rw, int rh) {
        return mouseX >= rx && mouseX < rx + rw && mouseY >= ry && mouseY < ry + rh;
    }
}
