package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.menu.FluidGeneratorMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

public class FluidGeneratorScreen extends AbstractContainerScreen<FluidGeneratorMenu> {

    public FluidGeneratorScreen(FluidGeneratorMenu menu, Inventory playerInventory, Component title) {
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
        // Draw centered title cleanly in header bar with zero duplicate text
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

        com.cosmicchew.terminalmod.block.GeneratorTier tier = this.menu.getTier();
        int accent = tier.getAccentColor();

        // 1. Main Metallic Chassis
        drawMainChassis(graphics, x, y, w, h);

        // 2. Header Title Plate
        graphics.fill(x + 7, y + 5, x + w - 7, y + 18, 0xFF353E4A);
        graphics.fill(x + 7, y + 17, x + w - 7, y + 18, tier.isLavaOnly() ? accent : 0xFF222830);
        graphics.fill(x + 7, y + 5, x + 8, y + 18, 0xFF5A6674);

        // Groove Divider
        drawGroove(graphics, x + 6, y + 19, w - 12);

        // 3. Fluid Tank Gauge (x: 16, y: 24, w: 18, h: 48)
        int fTankX = x + 16;
        int fTankY = y + 24;
        int fTankW = 18;
        int fTankH = 48;
        boolean fluidHover = insideRect(mouseX, mouseY, fTankX, fTankY, fTankW, fTankH);

        graphics.fill(fTankX, fTankY, fTankX + fTankW, fTankY + fTankH, 0xFF141A22);
        drawBoxOutline(graphics, fTankX, fTankY, fTankW, fTankH, fluidHover ? 0xFF00E5FF : 0xFF2A3644);

        int fluidAmt = this.menu.getFluidAmount();
        int fluidCap = this.menu.getFluidCapacity();
        float fluidPct = fluidCap > 0 ? Math.clamp((float) fluidAmt / (float) fluidCap, 0f, 1f) : 0f;
        int fluidBarH = Math.round(fluidPct * (fTankH - 4));
        int fluidColor = this.menu.getFluidColor();

        graphics.fill(fTankX + 2, fTankY + 2, fTankX + fTankW - 2, fTankY + fTankH - 2, 0xFF1E242C);
        if (fluidBarH > 0) {
            graphics.fill(fTankX + 2, fTankY + fTankH - 2 - fluidBarH, fTankX + fTankW - 2, fTankY + fTankH - 2, fluidColor);
        }
        drawFlatCenteredText(graphics, "💧", fTankX + fTankW / 2, fTankY + fTankH / 2 - 4, fluidAmt > 0 ? 0xFF00E5FF : 0xFF5A6674);

        // 4. Center Combustion Chamber & Output Section (x: 40, y: 24, w: 68, h: 48)
        int chamberX = x + 40;
        int chamberY = y + 24;
        int chamberW = 68;
        int chamberH = 48;
        boolean chamberHover = insideRect(mouseX, mouseY, chamberX, chamberY, chamberW, chamberH);

        boolean burning = this.menu.isBurning();
        int activeRate = this.menu.getActiveRate();
        int chamberBg = burning ? 0xFF14241C : 0xFF181E26;
        int chamberBorder = burning ? 0xFF2ECC71 : (chamberHover ? 0xFF00E5FF : 0xFF2A3644);

        graphics.fill(chamberX, chamberY, chamberX + chamberW, chamberY + chamberH, chamberBg);
        drawBoxOutline(graphics, chamberX, chamberY, chamberW, chamberH, chamberBorder);

        if (burning) {
            drawFlatCenteredText(graphics, "⚡ ACTIVE", chamberX + chamberW / 2, chamberY + 6, 0xFF2ECC71);
            drawFlatCenteredText(graphics, "+" + formatCompact(activeRate) + " FE/t", chamberX + chamberW / 2, chamberY + 18, 0xFF00E5FF);
            drawFlatCenteredText(graphics, this.menu.getFluidName(), chamberX + chamberW / 2, chamberY + 30, fluidColor);
        } else {
            drawFlatCenteredText(graphics, "IDLE", chamberX + chamberW / 2, chamberY + 8, 0xFF8899A6);
            drawFlatCenteredText(graphics, "0 FE/t", chamberX + chamberW / 2, chamberY + 20, 0xFF5A6674);
            drawFlatCenteredText(graphics, tier.isLavaOnly() ? "Lava Only" : "No Fuel", chamberX + chamberW / 2, chamberY + 32, tier.isLavaOnly() ? 0xFFFF7733 : 0xFF4A5562);
        }

        // 4b. Generator Upgrade Slots (x: 106, y: 24 & 46)
        drawTechSlot(graphics, x + 106, y + 24);
        drawTechSlot(graphics, x + 106, y + 46);
        drawFlatCenteredText(graphics, "U", x + 106 + 8, y + 24 + 4, 0xFF5A6674);
        drawFlatCenteredText(graphics, "U", x + 106 + 8, y + 46 + 4, 0xFF5A6674);

        // 5. Item Charging Slot Section (x: 128, y: 46)
        int chargeSlotX = x + 128;
        int chargeSlotY = y + 46;
        drawFlatCenteredText(graphics, "Charge", chargeSlotX + 8, y + 21, 0xFF8899A6);
        drawFlatCenteredText(graphics, "⚡", chargeSlotX + 8, y + 33, 0xFF00E5FF);
        drawTechSlot(graphics, chargeSlotX, chargeSlotY);
        boolean chargeHover = insideRect(mouseX, mouseY, chargeSlotX, y + 20, 18, 45);

        // 6. Stored Energy Gauge (x: 152, y: 24, w: 16, h: 48)
        int eMeterX = x + 152;
        int eMeterY = y + 24;
        int eMeterW = 16;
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
        if (fluidHover) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal(tier.isLavaOnly() ? "Internal Lava Tank" : "Stored Liquid Fuel").withStyle(tier.isLavaOnly() ? ChatFormatting.GOLD : ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD),
                    Component.literal("Type: " + this.menu.getFluidName()).withStyle(ChatFormatting.WHITE),
                    Component.literal(String.format(java.util.Locale.US, "%,d / %,d mB (%.1f%%)", fluidAmt, fluidCap, fluidPct * 100f)).withStyle(ChatFormatting.GRAY),
                    Component.literal(tier.isLavaOnly() ? "Accepts Lava only (bucket in-world or fluid pipe)" : "Click with bucket in-world or pipe to insert").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
        } else if (chamberHover) {
            java.util.List<Component> chamberTips = new java.util.ArrayList<>();
            if (burning) {
                chamberTips.add(Component.literal("🔥 Active Combustion").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
                chamberTips.add(Component.literal(String.format(java.util.Locale.US, "Generating: %,d FE/t", activeRate)).withStyle(ChatFormatting.GREEN));
                chamberTips.add(Component.literal("Consuming: " + this.menu.getFluidName()).withStyle(ChatFormatting.WHITE));
                if (this.menu.getSpeedUpgradeCount() > 0) {
                    chamberTips.add(Component.literal("Speed Upgrades: " + this.menu.getSpeedUpgradeCount() + " (+" + (this.menu.getSpeedUpgradeCount() * 100) + "% FE/t)").withStyle(ChatFormatting.AQUA));
                }
                if (this.menu.getEfficiencyUpgradeCount() > 0) {
                    chamberTips.add(Component.literal("Efficiency Upgrades: " + this.menu.getEfficiencyUpgradeCount() + " (+" + (this.menu.getEfficiencyUpgradeCount() * 50) + "% Total FE)").withStyle(ChatFormatting.GREEN));
                }
                chamberTips.add(Component.literal(String.format(java.util.Locale.US, "Auto-Pushes: up to %,d FE/t to adjacent blocks", tier.getMaxExtract())).withStyle(ChatFormatting.GRAY));
            } else {
                chamberTips.add(Component.literal("Combustion Chamber Idle").withStyle(ChatFormatting.GRAY));
                if (this.menu.getSpeedUpgradeCount() > 0) {
                    chamberTips.add(Component.literal("Speed Upgrades: " + this.menu.getSpeedUpgradeCount()).withStyle(ChatFormatting.AQUA));
                }
                if (this.menu.getEfficiencyUpgradeCount() > 0) {
                    chamberTips.add(Component.literal("Efficiency Upgrades: " + this.menu.getEfficiencyUpgradeCount()).withStyle(ChatFormatting.GREEN));
                }
                if (tier.isLavaOnly()) {
                    chamberTips.add(Component.literal("Supported Fuel:").withStyle(ChatFormatting.YELLOW));
                    chamberTips.add(Component.literal(String.format(java.util.Locale.US, "• Lava Only (%,d FE/t base)", tier.getBaseFePerTick())).withStyle(ChatFormatting.GOLD));
                } else {
                    chamberTips.add(Component.literal("Supported Fuels:").withStyle(ChatFormatting.YELLOW));
                    chamberTips.add(Component.literal("• Lava (100 FE/t)").withStyle(ChatFormatting.GOLD));
                    chamberTips.add(Component.literal("• Liquid Experience (250 FE/t)").withStyle(ChatFormatting.GREEN));
                    chamberTips.add(Component.literal("• Milk (40 FE/t)").withStyle(ChatFormatting.WHITE));
                }
            }
            graphics.setComponentTooltipForNextFrame(this.font, chamberTips, mouseX, mouseY);
        } else if (insideRect(mouseX, mouseY, x + 106, y + 24, 18, 18) || insideRect(mouseX, mouseY, x + 106, y + 46, 18, 18)) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Generator Upgrade Slot").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD),
                    Component.literal("Accepts Speed or Efficiency Upgrades").withStyle(ChatFormatting.WHITE),
                    Component.literal("Speed: Increases burn rate & FE/t").withStyle(ChatFormatting.AQUA),
                    Component.literal("Efficiency: Increases total FE yield per mB").withStyle(ChatFormatting.GREEN)
            ), mouseX, mouseY);
        } else if (chargeHover) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("⚡ Dedicated Item Charging Slot").withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD),
                    Component.literal("Insert Handheld Terminal or any FE-chargeable item").withStyle(ChatFormatting.WHITE),
                    Component.literal(String.format(java.util.Locale.US, "Charging speed: up to %,d FE/t", tier.getChargeSlotRate())).withStyle(ChatFormatting.GREEN)
            ), mouseX, mouseY);
        } else if (energyHover) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("⚡ Stored Power").withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD),
                    Component.literal(String.format(java.util.Locale.US, "%,d / %,d FE (%.1f%%)", energy, maxEnergy, energyPct * 100f)).withStyle(ChatFormatting.WHITE),
                    Component.literal(String.format(java.util.Locale.US, "Auto-Pushes: up to %,d FE/t to adjacent blocks", tier.getMaxExtract())).withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
        }
    }

    private static String formatCompact(int val) {
        if (val >= 1_000_000) return String.format(java.util.Locale.US, "%.1fM", val / 1_000_000.0);
        if (val >= 10_000) return String.format(java.util.Locale.US, "%.0fk", val / 1_000.0);
        if (val >= 1_000) return String.format(java.util.Locale.US, "%.1fk", val / 1_000.0);
        return String.valueOf(val);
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

    private void drawFlatCenteredText(GuiGraphicsExtractor graphics, String text, int centerX, int y, int color) {
        int width = this.font.width(text);
        graphics.text(this.font, text, centerX - (width / 2), y, color, false);
    }
}
