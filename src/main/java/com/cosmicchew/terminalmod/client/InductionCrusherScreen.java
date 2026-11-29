package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.InductionCrusherBlockEntity;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.menu.InductionCrusherMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

public class InductionCrusherScreen extends AbstractContainerScreen<InductionCrusherMenu> {
    private static final Identifier GUI_TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/gui/induction_crusher.png");

    private static final Identifier BURN_PROGRESS_SPRITE =
            Identifier.withDefaultNamespace("container/furnace/burn_progress");

    public InductionCrusherScreen(InductionCrusherMenu menu, Inventory playerInventory, Component title) {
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

        // Base textured frame
        graphics.blit(RenderPipelines.GUI_TEXTURED, GUI_TEXTURE, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);

        // ==========================================
        // 1. Water Tank Reservoir (x + 16, y + 17, w: 12, h: 44)
        // ==========================================
        int waterX = x + 16;
        int waterY = y + 17;
        int waterW = 12;
        int waterH = 44;

        // Dark cavity background and inset frame
        drawBoxOutline(graphics, waterX - 1, waterY - 1, waterW + 2, waterH + 2, 0xFF373737);
        graphics.fill(waterX, waterY, waterX + waterW, waterY + waterH, 0xFF141920);

        // Water fluid fill
        float waterRatio = this.menu.getWaterRatio();
        int filledWater = Math.round(waterH * Math.clamp(waterRatio, 0f, 1f));
        if (filledWater > 0) {
            int fy = waterY + (waterH - filledWater);
            graphics.fill(waterX, fy, waterX + waterW, waterY + waterH, 0xFF2471A3);
            graphics.fill(waterX + 1, fy, waterX + 3, waterY + waterH, 0xFF5DADE2);
            graphics.fill(waterX + waterW - 2, fy, waterX + waterW, waterY + waterH, 0xFF1B4F72);
            graphics.fill(waterX, fy, waterX + waterW, fy + 1, 0xFF85C1E9);
        }

        // Graduation tick marks (25%, 50%, 75%)
        int y25 = waterY + waterH - 11;
        int y50 = waterY + waterH - 22;
        int y75 = waterY + waterH - 33;
        graphics.fill(waterX, y25, waterX + 3, y25 + 1, 0x80FFFFFF);
        graphics.fill(waterX + waterW - 3, y25, waterX + waterW, y25 + 1, 0x80FFFFFF);
        graphics.fill(waterX, y50, waterX + 4, y50 + 1, 0xAAFFFFFF);
        graphics.fill(waterX + waterW - 4, y50, waterX + waterW, y50 + 1, 0xAAFFFFFF);
        graphics.fill(waterX, y75, waterX + 3, y75 + 1, 0x80FFFFFF);
        graphics.fill(waterX + waterW - 3, y75, waterX + waterW, y75 + 1, 0x80FFFFFF);

        // Water label below tank cleanly shifted above player inventory title
        int h2oWidth = this.font.width("H2O");
        int h2oX = waterX + (waterW - h2oWidth) / 2;
        graphics.text(this.font, Component.literal("H2O"), h2oX, waterY + waterH + 2, 0xFF3498DB, false);

        // ==========================================
        // 2. FE Energy Bar (x + 55, y + 17, w: 14, h: 28)
        // ==========================================
        int energyX = x + 55;
        int energyY = y + 17;
        int energyW = 14;
        int energyH = 28;

        drawBoxOutline(graphics, energyX - 1, energyY - 1, energyW + 2, energyH + 2, 0xFF373737);
        graphics.fill(energyX, energyY, energyX + energyW, energyY + energyH, 0xFF1C1313);

        // FE Bar Fill
        float energyRatio = this.menu.getEnergyRatio();
        int filledEnergy = Math.round(energyH * Math.clamp(energyRatio, 0f, 1f));
        if (filledEnergy > 0) {
            int ey = energyY + (energyH - filledEnergy);
            // Red energy gradient fill
            graphics.fill(energyX, ey, energyX + energyW, energyY + energyH, 0xFFB01B1B);
            graphics.fill(energyX + 1, ey, energyX + 3, energyY + energyH, 0xFFFF6363);
            graphics.fill(energyX + energyW - 2, ey, energyX + energyW, energyY + energyH, 0xFF730C0C);
            graphics.fill(energyX, ey, energyX + energyW, ey + 1, 0xFFFFB3B3);
        }

        // Lightning bolt icon silhouette in energy bar
        int boltX = energyX + 4;
        int boltY = energyY + 6;
        graphics.fill(boltX + 3, boltY, boltX + 6, boltY + 6, 0x60FFFFFF);
        graphics.fill(boltX, boltY + 6, boltX + 5, boltY + 8, 0x60FFFFFF);
        graphics.fill(boltX + 2, boltY + 8, boltX + 4, boltY + 15, 0x60FFFFFF);

        // ==========================================
        // 3. Steam Pressure Gauge (x + 76, y + 17, w: 12, h: 44)
        // ==========================================
        int pressX = x + 76;
        int pressY = y + 17;
        int pressW = 12;
        int pressH = 44;

        // Dark cavity background and inset frame
        drawBoxOutline(graphics, pressX - 1, pressY - 1, pressW + 2, pressH + 2, 0xFF373737);
        graphics.fill(pressX, pressY, pressX + pressW, pressY + pressH, 0xFF181818);

        int pressure = this.menu.getPressure();
        float pressRatio = this.menu.getPressureRatio();
        int filledPress = Math.round(pressH * Math.clamp(pressRatio, 0f, 1f));
        boolean isReady = pressure >= InductionCrusherBlockEntity.OPERATING_PRESSURE_THRESHOLD;

        if (filledPress > 0) {
            int py = pressY + (pressH - filledPress);
            if (isReady) {
                // High pressurized steam: fiery orange/yellow
                graphics.fill(pressX, py, pressX + pressW, pressY + pressH, 0xFFE67E22);
                graphics.fill(pressX + 1, py, pressX + 3, pressY + pressH, 0xFFFAD7A0);
                graphics.fill(pressX + pressW - 2, py, pressX + pressW, pressY + pressH, 0xFFD35400);
                graphics.fill(pressX, py, pressX + pressW, py + 1, 0xFFFFF176);
            } else {
                // Low building steam: smoky silvery grey
                graphics.fill(pressX, py, pressX + pressW, pressY + pressH, 0xFF7F8C8D);
                graphics.fill(pressX + 1, py, pressX + 3, pressY + pressH, 0xFFBDC3C7);
                graphics.fill(pressX + pressW - 2, py, pressX + pressW, pressY + pressH, 0xFF5D6D7E);
                graphics.fill(pressX, py, pressX + pressW, py + 1, 0xFFEAEDED);
            }
        }

        // Graduation tick marks on pressure gauge (250, 500, 750 PSI)
        graphics.fill(pressX + pressW - 3, pressY + pressH - 11, pressX + pressW, pressY + pressH - 10, 0x60FFFFFF);
        graphics.fill(pressX + pressW - 4, pressY + pressH - 22, pressX + pressW, pressY + pressH - 21, 0x80FFFFFF);
        graphics.fill(pressX + pressW - 3, pressY + pressH - 33, pressX + pressW, pressY + pressH - 32, 0x60FFFFFF);

        // Min Operating Threshold Line (100 / 1000 PSI = ~4px from bottom)
        int threshY = pressY + pressH - 4;
        graphics.fill(pressX - 1, threshY, pressX + pressW + 1, threshY + 1, 0xFFFF3333);
        graphics.fill(pressX - 3, threshY - 1, pressX - 1, threshY + 2, 0xFFFF3333);

        // PSI label below pressure gauge cleanly shifted above player inventory title
        int psiWidth = this.font.width("PSI");
        int psiX = pressX + (pressW - psiWidth) / 2;
        int psiColor = isReady ? 0xFFE67E22 : 0xFF7F8C8D;
        graphics.text(this.font, Component.literal("PSI"), psiX, pressY + pressH + 2, psiColor, false);

        // ==========================================
        // 4. Crushing Progress Arrow (x + 119, y + 34, w: 24, h: 16)
        // ==========================================
        int arrowX = x + 119;
        int arrowY = y + 34;
        int arrowW = 24;
        int arrowH = 16;

        // Faint dark arrow silhouette in background
        graphics.fill(arrowX, arrowY + 5, arrowX + 15, arrowY + 11, 0xFF282F36);
        for (int i = 0; i < 8; i++) {
            graphics.fill(arrowX + 15 + i, arrowY + 8 - i, arrowX + 16 + i, arrowY + 8 + i + 1, 0xFF282F36);
        }

        // Active animated crushing progress
        float crushRatio = this.menu.getCrushProgressRatio();
        if (crushRatio > 0f) {
            int progressW = Math.round(crushRatio * 24f);
            if (progressW > 0) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BURN_PROGRESS_SPRITE, 24, 16, 0, 0, arrowX, arrowY, progressW, 16);
            }
        }

        // ==========================================
        // 5. Ghost Slot Hints (Empty Slot Silhouettes)
        // ==========================================
        Slot inputSlot = this.menu.getSlot(InductionCrusherMenu.SLOT_INPUT);
        if (!inputSlot.hasItem()) {
            int sx = x + 100;
            int sy = y + 34;
            graphics.item(new ItemStack(ModItems.RAW_TIN.get()), sx, sy);
            graphics.fill(sx, sy, sx + 16, sy + 16, 0xABC6C6C6);
        }

        Slot outputSlot = this.menu.getSlot(InductionCrusherMenu.SLOT_OUTPUT);
        if (!outputSlot.hasItem()) {
            int sx = x + 147;
            int sy = y + 34;
            graphics.item(new ItemStack(ModItems.TIN_DUST.get()), sx, sy);
            graphics.fill(sx, sy, sx + 16, sy + 16, 0xABC6C6C6);
        }

        Slot bucketSlot = this.menu.getSlot(InductionCrusherMenu.SLOT_BUCKET);
        if (!bucketSlot.hasItem()) {
            int sx = x + 32;
            int sy = y + 50;
            graphics.item(new ItemStack(Items.WATER_BUCKET), sx, sy);
            graphics.fill(sx, sy, sx + 16, sy + 16, 0xABC6C6C6);
        }

        Slot chargeSlot = this.menu.getSlot(InductionCrusherMenu.SLOT_CHARGE);
        if (!chargeSlot.hasItem()) {
            int sx = x + 55;
            int sy = y + 50;
            graphics.item(new ItemStack(ModItems.ENERGY_CELL_ITEM.get()), sx, sy);
            graphics.fill(sx, sy, sx + 16, sy + 16, 0xABC6C6C6);
        }

        // ==========================================
        // 6. Comprehensive Hover Tooltips
        // ==========================================
        renderTooltips(graphics, mouseX, mouseY, x, y, waterX, waterY, waterW, waterH,
                energyX, energyY, energyW, energyH, pressX, pressY, pressW, pressH, arrowX, arrowY, arrowW, arrowH);
    }

    private void renderTooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int x, int y,
                                int waterX, int waterY, int waterW, int waterH,
                                int energyX, int energyY, int energyW, int energyH,
                                int pressX, int pressY, int pressW, int pressH,
                                int arrowX, int arrowY, int arrowW, int arrowH) {
        // Priority 1: Empty slot tooltips
        if (this.hoveredSlot != null && !this.hoveredSlot.hasItem()) {
            int slotIdx = this.hoveredSlot.index;
            if (slotIdx == InductionCrusherMenu.SLOT_BUCKET) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("Water Bucket Slot").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                        Component.literal("• Place a Water Bucket to add 1,000 mB").withStyle(ChatFormatting.GRAY),
                        Component.literal("• Returns an Empty Bucket").withStyle(ChatFormatting.DARK_GRAY),
                        Component.literal("• Alternatively, pipe water in from any side").withStyle(ChatFormatting.DARK_AQUA)
                ), mouseX, mouseY);
                return;
            } else if (slotIdx == InductionCrusherMenu.SLOT_CHARGE) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("Energy Discharge Slot").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                        Component.literal("• Place an Energy Cell or Battery to discharge FE").withStyle(ChatFormatting.GRAY),
                        Component.literal("• Alternatively, connect Power Cables or Universal Cables").withStyle(ChatFormatting.DARK_GRAY)
                ), mouseX, mouseY);
                return;
            } else if (slotIdx == InductionCrusherMenu.SLOT_INPUT) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("Crushing Input (2x Speed)").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD),
                        Component.literal("• Raw Tin → 2x Tin Dust").withStyle(ChatFormatting.WHITE),
                        Component.literal("• Raw Iron → 2x Iron Dust").withStyle(ChatFormatting.WHITE),
                        Component.literal("• Raw Copper → 2x Copper Dust").withStyle(ChatFormatting.WHITE),
                        Component.literal("• Cobblestone → Gravel → Sand").withStyle(ChatFormatting.GRAY),
                        Component.literal("• Requires ≥100 PSI operating pressure").withStyle(ChatFormatting.GOLD)
                ), mouseX, mouseY);
                return;
            } else if (slotIdx == InductionCrusherMenu.SLOT_OUTPUT) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("Crushing Output").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                        Component.literal("• Doubled ore dusts & crushed materials appear here").withStyle(ChatFormatting.GRAY),
                        Component.literal("• Can be automatically extracted from below").withStyle(ChatFormatting.DARK_GRAY)
                ), mouseX, mouseY);
                return;
            }
        }

        // Priority 2: Gauge & Indicator tooltips
        if (insideRect(mouseX, mouseY, waterX, waterY, waterW, waterH)) {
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
        } else if (insideRect(mouseX, mouseY, energyX, energyY, energyW, energyH)) {
            int energy = this.menu.getEnergy();
            int maxEnergy = this.menu.getMaxEnergy();
            boolean isBoiling = this.menu.isBoiling();
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Energy Buffer (FE)").withStyle(ChatFormatting.RED, ChatFormatting.BOLD),
                    Component.literal("Energy: " + String.format("%,d", energy) + " / " + String.format("%,d", maxEnergy) + " FE").withStyle(ChatFormatting.WHITE),
                    Component.literal("• Usage: " + (isBoiling ? "40 FE/t (Electric Heating)" : "0 FE/t (Idle)")).withStyle(isBoiling ? ChatFormatting.GOLD : ChatFormatting.GRAY),
                    Component.literal("• Discharge energy items below or wire cables in").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
        } else if (insideRect(mouseX, mouseY, pressX, pressY, pressW, pressH)) {
            int press = this.menu.getPressure();
            int maxPress = this.menu.getMaxPressure();
            int minThresh = InductionCrusherBlockEntity.OPERATING_PRESSURE_THRESHOLD;
            boolean ready = press >= minThresh;
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Steam Pressure").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.literal("Pressure: " + press + " / " + maxPress + " PSI").withStyle(ready ? ChatFormatting.GREEN : ChatFormatting.WHITE),
                    Component.literal("• Status: " + (ready ? "Ready (Pressurized)" : "Low Pressure (< " + minThresh + " PSI)")).withStyle(ready ? ChatFormatting.GREEN : ChatFormatting.RED),
                    Component.literal("• Operating Threshold: " + minThresh + " PSI").withStyle(ChatFormatting.YELLOW),
                    Component.literal("• Crushes at 2x speed!").withStyle(ChatFormatting.AQUA),
                    Component.literal("• Boils water with electric induction to build steam").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
        } else if (insideRect(mouseX, mouseY, arrowX, arrowY, arrowW, arrowH)) {
            int progress = this.menu.getCrushProgress();
            int maxProgress = this.menu.getMaxCrushProgress();
            int percent = maxProgress > 0 ? (progress * 100 / maxProgress) : 0;
            boolean crushing = progress > 0;
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Induction Crushing (2x Speed)").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                    Component.literal("• Progress: " + percent + "% (" + progress + "/" + maxProgress + ")").withStyle(ChatFormatting.WHITE),
                    Component.literal("• Status: " + (crushing ? "Crushing..." : "Idle")).withStyle(crushing ? ChatFormatting.GREEN : ChatFormatting.GRAY),
                    Component.literal("• Click arrow to view all recipes in JEI").withStyle(ChatFormatting.DARK_AQUA)
            ), mouseX, mouseY);
        }
    }

    private static boolean insideRect(int mouseX, int mouseY, int rx, int ry, int rw, int rh) {
        return mouseX >= rx && mouseX < rx + rw && mouseY >= ry && mouseY < ry + rh;
    }

    private static void drawBoxOutline(GuiGraphicsExtractor graphics, int bx, int by, int bw, int bh, int color) {
        graphics.fill(bx, by, bx + bw, by + 1, color);
        graphics.fill(bx, by + bh - 1, bx + bw, by + bh, color);
        graphics.fill(bx, by, bx + 1, by + bh, color);
        graphics.fill(bx + bw - 1, by, bx + bw, by + bh, color);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(this.font, this.title, 8, 6, 0xFF404040, false);
        graphics.text(this.font, this.playerInventoryTitle, 8, 74, 0xFF404040, false);
    }
}
