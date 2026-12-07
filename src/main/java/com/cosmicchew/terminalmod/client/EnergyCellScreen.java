package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.menu.EnergyCellMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

public class EnergyCellScreen extends AbstractContainerScreen<EnergyCellMenu> {

    public EnergyCellScreen(EnergyCellMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 166);
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Draw centered title cleanly in header bar
        int titleX = (this.imageWidth - this.font.width(this.title)) / 2;
        graphics.text(this.font, this.title, titleX, 7, 0xFFFFFFFF, false);

        // Draw Inventory label once cleanly above player inventory slots
        graphics.text(this.font, this.playerInventoryTitle, 8, 75, 0xFF8899A6, false);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos;
        int y = this.topPos;
        int w = this.imageWidth;
        int h = this.imageHeight;

        // 1. Main Metallic Chassis
        drawMainChassis(graphics, x, y, w, h);

        // 2. Header Title Plate
        graphics.fill(x + 7, y + 5, x + w - 7, y + 18, 0xFF353E4A);
        graphics.fill(x + 7, y + 17, x + w - 7, y + 18, 0xFF222830);
        graphics.fill(x + 7, y + 5, x + 8, y + 18, 0xFF5A6674);

        // Groove Divider
        drawGroove(graphics, x + 6, y + 19, w - 12);

        // 3. Stored Energy Gauge (x: 18, y: 24, w: 20, h: 48)
        int eMeterX = x + 18;
        int eMeterY = y + 24;
        int eMeterW = 20;
        int eMeterH = 48;
        boolean energyHover = insideRect(mouseX, mouseY, eMeterX, eMeterY, eMeterW, eMeterH);

        graphics.fill(eMeterX, eMeterY, eMeterX + eMeterW, eMeterY + eMeterH, 0xFF141A22);
        drawBoxOutline(graphics, eMeterX, eMeterY, eMeterW, eMeterH, energyHover ? 0xFF00E5FF : 0xFF2A3644);

        int energy = this.menu.getEnergy();
        int maxEnergy = this.menu.getMaxEnergy();
        boolean isCreative = maxEnergy == Integer.MAX_VALUE;
        float energyPct = isCreative ? 1f : (maxEnergy > 0 ? Math.clamp((float) energy / (float) maxEnergy, 0f, 1f) : 0f);
        int barH = Math.round(energyPct * (eMeterH - 4));
        int barColor = isCreative ? 0xFFD055FF : ((energy <= 0) ? 0xFF444444 : (energyPct < 0.1f ? 0xFFFF3333 : 0xFF00E5FF));

        graphics.fill(eMeterX + 2, eMeterY + 2, eMeterX + eMeterW - 2, eMeterY + eMeterH - 2, 0xFF1E242C);
        if (barH > 0) {
            graphics.fill(eMeterX + 2, eMeterY + eMeterH - 2 - barH, eMeterX + eMeterW - 2, eMeterY + eMeterH - 2, barColor);
        }
        drawFlatCenteredText(graphics, "⚡", eMeterX + eMeterW / 2, eMeterY + eMeterH / 2 - 4, energy > 0 ? 0xFF00E5FF : 0xFFFF3333);

        // 4. Charge Slot Section (x: 60, y: 47)
        int chargeSlotX = x + 60;
        int chargeSlotY = y + 47;
        drawFlatCenteredText(graphics, "Charge", chargeSlotX + 8, y + 21, 0xFF8899A6);
        drawFlatCenteredText(graphics, "⚡↓", chargeSlotX + 8, y + 33, 0xFF00E5FF);
        drawTechSlot(graphics, chargeSlotX, chargeSlotY);
        boolean chargeHover = insideRect(mouseX, mouseY, chargeSlotX, y + 20, 18, 25);

        // 5. Discharge Slot Section (x: 96, y: 47)
        int dischargeSlotX = x + 96;
        int dischargeSlotY = y + 47;
        drawFlatCenteredText(graphics, "Drain", dischargeSlotX + 8, y + 21, 0xFF8899A6);
        drawFlatCenteredText(graphics, "⚡↑", dischargeSlotX + 8, y + 33, 0xFFFF9900);
        drawTechSlot(graphics, dischargeSlotX, dischargeSlotY);
        boolean dischargeHover = insideRect(mouseX, mouseY, dischargeSlotX, y + 20, 18, 25);

        // 6. I/O Transfer Rate Badge (x: 124, y: 24, w: 44, h: 48)
        int rateBoxX = x + 124;
        int rateBoxY = y + 24;
        int rateBoxW = 44;
        int rateBoxH = 48;
        boolean rateHover = insideRect(mouseX, mouseY, rateBoxX, rateBoxY, rateBoxW, rateBoxH);

        int inputRate = this.menu.getInputRate();
        int outputRate = this.menu.getOutputRate();
        int netRate = this.menu.getNetRate();

        graphics.fill(rateBoxX, rateBoxY, rateBoxX + rateBoxW, rateBoxY + rateBoxH, 0xFF181E26);
        drawBoxOutline(graphics, rateBoxX, rateBoxY, rateBoxW, rateBoxH, rateHover ? 0xFF00E5FF : 0xFF2A3644);

        drawFlatCenteredText(graphics, "TRANSFER", rateBoxX + rateBoxW / 2, rateBoxY + 4, 0xFF8899A6);
        drawFlatCenteredText(graphics, "+" + inputRate, rateBoxX + rateBoxW / 2, rateBoxY + 14, 0xFF2ECC71);
        drawFlatCenteredText(graphics, "-" + outputRate, rateBoxX + rateBoxW / 2, rateBoxY + 24, 0xFFFF9900);
        String netStr = (netRate >= 0 ? "+" : "") + netRate;
        drawFlatCenteredText(graphics, netStr + " FE/t", rateBoxX + rateBoxW / 2, rateBoxY + 36, netRate > 0 ? 0xFF2ECC71 : (netRate < 0 ? 0xFFFF3333 : 0xFF687482));

        // Groove Divider
        drawGroove(graphics, x + 6, y + 74, w - 12);

        // 7. Player Inventory & Hotbar
        int invX = x + 8;
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                drawTechSlot(graphics, invX + c * 18, y + 84 + r * 18);
            }
        }

        // Hotbar separator and slots
        graphics.fill(invX, y + 139, invX + 162, y + 140, 0xFF3A4450);
        for (int c = 0; c < 9; c++) {
            drawTechSlot(graphics, invX + c * 18, y + 142);
        }

        // 8. Tooltips
        if (energyHover) {
            if (isCreative) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("⚡ Creative Energy Cell").withStyle(ChatFormatting.LIGHT_PURPLE).withStyle(ChatFormatting.BOLD),
                        Component.literal("Stored: Creative (Infinite FE)").withStyle(ChatFormatting.LIGHT_PURPLE),
                        Component.literal("Max Output: Unlimited FE/t").withStyle(ChatFormatting.AQUA),
                        Component.literal("Actively pushes energy to adjacent blocks on all 6 faces").withStyle(ChatFormatting.GOLD)
                ), mouseX, mouseY);
            } else {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("⚡ Energy Cell Buffer").withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD),
                        Component.literal(String.format(java.util.Locale.US, "%,d / %,d FE (%.1f%%)", energy, maxEnergy, energyPct * 100f)).withStyle(ChatFormatting.WHITE),
                        Component.literal("Max I/O: 5,000 FE/t").withStyle(ChatFormatting.GRAY),
                        Component.literal("Retains energy when dismantled or broken").withStyle(ChatFormatting.GOLD)
                ), mouseX, mouseY);
            }
        } else if (chargeHover) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("⚡ Charging Slot").withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD),
                    Component.literal("Charges inserted items from the Energy Cell").withStyle(ChatFormatting.WHITE),
                    Component.literal("Transfer rate: up to 5,000 FE/t").withStyle(ChatFormatting.GREEN)
            ), mouseX, mouseY);
        } else if (dischargeHover) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("⚡ Discharging Slot").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD),
                    Component.literal("Drains energy from inserted items into the Energy Cell").withStyle(ChatFormatting.WHITE),
                    Component.literal("Transfer rate: up to 5,000 FE/t").withStyle(ChatFormatting.GREEN)
            ), mouseX, mouseY);
        } else if (rateHover) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Energy Transfer Rates").withStyle(ChatFormatting.YELLOW).withStyle(ChatFormatting.BOLD),
                    Component.literal("Input: +" + inputRate + " FE/t").withStyle(ChatFormatting.GREEN),
                    Component.literal("Output: -" + outputRate + " FE/t").withStyle(ChatFormatting.GOLD),
                    Component.literal("Net: " + netStr + " FE/t").withStyle(netRate >= 0 ? ChatFormatting.AQUA : ChatFormatting.RED),
                    Component.literal("Auto-pushes to adjacent blocks on all faces").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);

        if (this.hoveredSlot != null && !this.hoveredSlot.hasItem() && this.menu.getCarried().isEmpty()) {
            if (this.hoveredSlot.index == EnergyCellMenu.SLOT_CHARGE) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.translatable("gui.aioterminalmod.energy_cell.charge_slot.title").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                        Component.translatable("gui.aioterminalmod.energy_cell.charge_slot.desc").withStyle(ChatFormatting.GRAY),
                        Component.translatable("gui.aioterminalmod.energy_cell.charge_slot.accepts").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)
                ), mouseX, mouseY);
            } else if (this.hoveredSlot.index == EnergyCellMenu.SLOT_DISCHARGE) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.translatable("gui.aioterminalmod.energy_cell.drain_slot.title").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                        Component.translatable("gui.aioterminalmod.energy_cell.drain_slot.desc").withStyle(ChatFormatting.GRAY),
                        Component.translatable("gui.aioterminalmod.energy_cell.drain_slot.accepts").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC)
                ), mouseX, mouseY);
            }
        }
    }

    private boolean insideRect(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void drawMainChassis(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
        // Outer dark tech bezel
        graphics.fill(x + 2, y, x + w - 2, y + h, 0xFF161B22);
        graphics.fill(x, y + 2, x + w, y + h - 2, 0xFF161B22);

        // Metallic outer border
        graphics.fill(x + 3, y + 1, x + w - 3, y + h - 1, 0xFF3A4450);
        graphics.fill(x + 1, y + 3, x + w - 1, y + h - 3, 0xFF3A4450);

        // Highlight bevel (top & left)
        graphics.fill(x + 2, y + 2, x + w - 2, y + 3, 0xFF687482);
        graphics.fill(x + 2, y + 2, x + 3, y + h - 2, 0xFF687482);

        // Shadow bevel (bottom & right)
        graphics.fill(x + 2, y + h - 3, x + w - 2, y + h - 2, 0xFF252C34);
        graphics.fill(x + w - 3, y + 2, x + w - 2, y + h - 2, 0xFF252C34);

        // Main metallic grey body fill
        graphics.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFF4A5562);
    }

    private void drawGroove(GuiGraphicsExtractor graphics, int x, int y, int w) {
        graphics.fill(x, y, x + w, y + 1, 0xFF3A4450);
        graphics.fill(x, y + 1, x + w, y + 2, 0xFF5A6674);
    }

    private void drawTechSlot(GuiGraphicsExtractor graphics, int sx, int sy) {
        graphics.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF252C34);
        graphics.fill(sx, sy, sx + 16, sy + 16, 0xFF1E242C);
        graphics.fill(sx, sy, sx + 16, sy + 1, 0xFF14181E);
        graphics.fill(sx, sy, sx + 1, sy + 16, 0xFF14181E);
        graphics.fill(sx + 1, sy + 15, sx + 16, sy + 16, 0xFF2C3540);
        graphics.fill(sx + 15, sy + 1, sx + 16, sy + 16, 0xFF2C3540);
    }

    private void drawBoxOutline(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y, x + 1, y + h, color);
        graphics.fill(x + w - 1, y, x + w, y + h, color);
    }

    private void drawFlatCenteredText(GuiGraphicsExtractor graphics, String text, int cx, int cy, int color) {
        int tw = this.font.width(text);
        graphics.text(this.font, Component.literal(text), cx - tw / 2, cy, color, false);
    }
}
