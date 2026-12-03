package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.menu.SolidGeneratorMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

public class SolidGeneratorScreen extends AbstractContainerScreen<SolidGeneratorMenu> {
    private static final Identifier LIT_PROGRESS_SPRITE =
            Identifier.withDefaultNamespace("container/furnace/lit_progress");

    public SolidGeneratorScreen(SolidGeneratorMenu menu, Inventory playerInventory, Component title) {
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
        int w = this.imageWidth;
        int h = this.imageHeight;

        com.cosmicchew.terminalmod.block.GeneratorTier tier = this.menu.getTier();
        int accent = tier.getAccentColor();

        // 1. Main Metallic Chassis
        drawMainChassis(graphics, x, y, w, h);

        // 2. Header Title Plate
        graphics.fill(x + 7, y + 5, x + w - 7, y + 18, 0xFF353E4A);
        graphics.fill(x + 7, y + 17, x + w - 7, y + 18, tier.isNetherStar() ? accent : 0xFF222830);
        graphics.fill(x + 7, y + 5, x + 8, y + 18, 0xFF5A6674);

        // Groove Divider
        drawGroove(graphics, x + 6, y + 19, w - 12);

        // 3. Stored Energy Gauge (x: 18, y: 24, w: 14, h: 48)
        int eMeterX = x + 18;
        int eMeterY = y + 24;
        int eMeterW = 14;
        int eMeterH = 48;
        boolean energyHover = insideRect(mouseX, mouseY, eMeterX, eMeterY, eMeterW, eMeterH);

        graphics.fill(eMeterX, eMeterY, eMeterX + eMeterW, eMeterY + eMeterH, 0xFF141A22);
        drawBoxOutline(graphics, eMeterX, eMeterY, eMeterW, eMeterH, energyHover ? 0xFF00E5FF : 0xFF2A3644);

        int energy = this.menu.getEnergy();
        int maxEnergy = this.menu.getMaxEnergy();
        float energyPct = maxEnergy > 0 ? Math.clamp((float) energy / (float) maxEnergy, 0f, 1f) : 0f;
        int barH = Math.round(energyPct * (eMeterH - 4));
        int barColor = (energy <= 0) ? 0xFF444444 : (energyPct < 0.2f ? 0xFFFF3333 : 0xFF00E5FF);

        graphics.fill(eMeterX + 2, eMeterY + 2, eMeterX + eMeterW - 2, eMeterY + eMeterH - 2, 0xFF1E242C);
        if (barH > 0) {
            graphics.fill(eMeterX + 2, eMeterY + eMeterH - 2 - barH, eMeterX + eMeterW - 2, eMeterY + eMeterH - 2, barColor);
        }
        drawFlatCenteredText(graphics, "⚡", eMeterX + eMeterW / 2, eMeterY + eMeterH / 2 - 4, energy > 0 ? 0xFF00E5FF : 0xFFFF3333);

        // 4. Fuel & Burn Flame Section
        int fuelSlotX = x + 60;
        int fuelSlotY = y + 47;
        drawFlatCenteredText(graphics, "Fuel", fuelSlotX + 8, y + 21, 0xFF8899A6);
        drawTechSlot(graphics, fuelSlotX, fuelSlotY);

        int flameX = x + 61;
        int flameY = y + 31;
        boolean flameHover = insideRect(mouseX, mouseY, flameX, flameY, 14, 14);

        // Flame background silhouette
        graphics.fill(flameX, flameY, flameX + 14, flameY + 14, 0xFF2A221C);
        drawBoxOutline(graphics, flameX - 1, flameY - 1, 16, 16, flameHover ? 0xFFFF9900 : 0xFF3A3028);

        if (this.menu.isBurning()) {
            int flameH = this.menu.getBurnProgress(14);
            if (flameH > 0) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, LIT_PROGRESS_SPRITE, 14, 14, 0, 14 - flameH, flameX, flameY + 14 - flameH, 14, flameH);
            }
        }

        // 4b. Generator Upgrade Slots (x: 38, y: 26 & 48)
        drawTechSlot(graphics, x + 38, y + 26);
        drawTechSlot(graphics, x + 38, y + 48);
        drawFlatCenteredText(graphics, "U", x + 38 + 8, y + 26 + 4, 0xFF5A6674);
        drawFlatCenteredText(graphics, "U", x + 38 + 8, y + 48 + 4, 0xFF5A6674);

        // 5. Item Charging Slot Section
        int chargeSlotX = x + 104;
        int chargeSlotY = y + 47;
        drawFlatCenteredText(graphics, "Charge", chargeSlotX + 8, y + 21, 0xFF8899A6);
        drawTechSlot(graphics, chargeSlotX, chargeSlotY);

        int chargeIconX = chargeSlotX + 8;
        int chargeIconY = y + 33;
        boolean chargeHover = insideRect(mouseX, mouseY, chargeSlotX, y + 20, 18, 45);
        drawFlatCenteredText(graphics, "⚡", chargeIconX, chargeIconY, 0xFF00E5FF);

        // 6. Generation Rate Badge
        int rateBoxX = x + 130;
        int rateBoxY = y + 31;
        int rateBoxW = 38;
        int rateBoxH = 32;
        boolean rateHover = insideRect(mouseX, mouseY, rateBoxX, rateBoxY, rateBoxW, rateBoxH);

        boolean burning = this.menu.isBurning();
        int currentRate = this.menu.getGenerationRate();
        int rateBorder = burning ? 0xFF2ECC71 : 0xFF3A4450;
        int rateBg = burning ? 0xFF143022 : 0xFF1E242C;
        graphics.fill(rateBoxX, rateBoxY, rateBoxX + rateBoxW, rateBoxY + rateBoxH, rateBg);
        drawBoxOutline(graphics, rateBoxX, rateBoxY, rateBoxW, rateBoxH, rateBorder);

        drawFlatCenteredText(graphics, burning ? "+" + formatCompact(currentRate) : "0", rateBoxX + rateBoxW / 2, rateBoxY + 5, burning ? 0xFF2ECC71 : 0xFF8899A6);
        drawFlatCenteredText(graphics, "FE/t", rateBoxX + rateBoxW / 2, rateBoxY + 14, burning ? 0xFF00E5FF : 0xFF687482);
        drawFlatCenteredText(graphics, burning ? "ACTIVE" : "IDLE", rateBoxX + rateBoxW / 2, rateBoxY + 23, burning ? 0xFF2ECC71 : 0xFF5A6674);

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
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("⚡ Stored Power").withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD),
                    Component.literal(String.format(java.util.Locale.US, "%,d / %,d FE (%.1f%%)", energy, maxEnergy, energyPct * 100f)).withStyle(ChatFormatting.WHITE),
                    Component.literal(String.format(java.util.Locale.US, "Auto-Pushes: up to %,d FE/t to adjacent blocks", tier.getMaxExtract())).withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        } else if (flameHover) {
            int burnTime = this.menu.getBurnTime();
            int maxBurn = this.menu.getMaxBurnTime();
            if (burning) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal(tier.isNetherStar() ? "★ Active Nether Star Core" : "🔥 Active Combustion").withStyle(tier.isNetherStar() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD),
                        Component.literal(String.format(java.util.Locale.US, "Remaining: %,d / %,d ticks", burnTime, maxBurn)).withStyle(ChatFormatting.WHITE),
                        Component.literal(String.format(java.util.Locale.US, "Generating: %,d FE/t", currentRate)).withStyle(ChatFormatting.GREEN)
                ), mouseX, mouseY);
            } else {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal(tier.isNetherStar() ? "Nether Star Reactor Idle" : "Combustion Chamber Idle").withStyle(ChatFormatting.GRAY),
                        Component.literal(tier.isNetherStar()
                                ? "Insert Nether Stars to generate " + String.format(java.util.Locale.US, "%,d FE/t", tier.getBaseFePerTick())
                                : "Insert furnace fuel (coal, charcoal, wood) to generate power").withStyle(ChatFormatting.DARK_GRAY)
                ), mouseX, mouseY);
            }
        } else if (chargeHover) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("⚡ Dedicated Item Charging Slot").withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD),
                    Component.literal("Insert Handheld Terminal or any FE-chargeable item").withStyle(ChatFormatting.WHITE),
                    Component.literal(String.format(java.util.Locale.US, "Charging speed: up to %,d FE/t", tier.getChargeSlotRate())).withStyle(ChatFormatting.GREEN)
            ), mouseX, mouseY);
        } else if (insideRect(mouseX, mouseY, x + 38, y + 26, 18, 18) || insideRect(mouseX, mouseY, x + 38, y + 48, 18, 18)) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Generator Upgrade Slot").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD),
                    Component.literal("Accepts Speed or Efficiency Upgrades").withStyle(ChatFormatting.WHITE),
                    Component.literal("Speed: Increases burn rate & FE/t").withStyle(ChatFormatting.AQUA),
                    Component.literal("Efficiency: Increases total FE yield per fuel").withStyle(ChatFormatting.GREEN)
            ), mouseX, mouseY);
        } else if (rateHover) {
            java.util.List<Component> rateTips = new java.util.ArrayList<>();
            rateTips.add(Component.literal(burning ? "⚡ Generating Power" : "Generator Idle").withStyle(burning ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            rateTips.add(Component.literal(burning ? String.format(java.util.Locale.US, "Output: %,d FE/t", currentRate) : "Output: 0 FE/t").withStyle(ChatFormatting.WHITE));
            rateTips.add(Component.literal(String.format(java.util.Locale.US, "Base Rate: %,d FE/t", tier.getBaseFePerTick())).withStyle(ChatFormatting.GRAY));
            if (this.menu.getSpeedUpgradeCount() > 0) {
                rateTips.add(Component.literal("Speed Upgrades: " + this.menu.getSpeedUpgradeCount() + " (+" + (this.menu.getSpeedUpgradeCount() * 100) + "% FE/t)").withStyle(ChatFormatting.AQUA));
            }
            if (this.menu.getEfficiencyUpgradeCount() > 0) {
                rateTips.add(Component.literal("Efficiency Upgrades: " + this.menu.getEfficiencyUpgradeCount() + " (+" + (this.menu.getEfficiencyUpgradeCount() * 50) + "% Total FE)").withStyle(ChatFormatting.GREEN));
            }
            rateTips.add(Component.literal(String.format(java.util.Locale.US, "Buffer: %,d FE max", maxEnergy)).withStyle(ChatFormatting.DARK_GRAY));
            graphics.setComponentTooltipForNextFrame(this.font, rateTips, mouseX, mouseY);
        }
    }

    private static String formatCompact(int val) {
        if (val >= 1_000_000) return String.format(java.util.Locale.US, "%.1fM", val / 1_000_000.0);
        if (val >= 10_000) return String.format(java.util.Locale.US, "%.0fk", val / 1_000.0);
        if (val >= 1_000) return String.format(java.util.Locale.US, "%.1fk", val / 1_000.0);
        return String.valueOf(val);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Draw centered title cleanly in header bar
        int titleX = (this.imageWidth - this.font.width(this.title)) / 2;
        graphics.text(this.font, this.title, titleX, 7, 0xFFFFFFFF, false);

        // Draw Inventory label once above player inventory slots
        graphics.text(this.font, this.playerInventoryTitle, 8, 75, 0xFF8899A6, false);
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
        graphics.fill(x, y + 1, x + 1, y + h - 1, color);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    private void drawFlatText(GuiGraphicsExtractor graphics, String text, int x, int y, int color) {
        graphics.text(this.font, text, x, y, color, false);
    }

    private void drawFlatCenteredText(GuiGraphicsExtractor graphics, String text, int centerX, int y, int color) {
        int width = this.font.width(text);
        graphics.text(this.font, text, centerX - (width / 2), y, color, false);
    }
}
