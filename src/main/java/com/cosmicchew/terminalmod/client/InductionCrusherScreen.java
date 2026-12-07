package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.InductionCrusherBlockEntity;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.menu.InductionCrusherMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

public class InductionCrusherScreen extends AbstractCrusherScreen<InductionCrusherMenu> {
    private static final Identifier GUI_TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/gui/induction_crusher.png");

    public InductionCrusherScreen(InductionCrusherMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos;
        int y = this.topPos;

        graphics.blit(RenderPipelines.GUI_TEXTURED, GUI_TEXTURE, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);

        int waterX = x + 16;
        int waterY = y + 17;
        int waterW = 12;
        int waterH = 44;
        drawWaterTank(graphics, waterX, waterY, waterW, waterH, 2);

        // FE Energy Bar
        int energyX = x + 55;
        int energyY = y + 17;
        int energyW = 14;
        int energyH = 28;
        drawBoxOutline(graphics, energyX - 1, energyY - 1, energyW + 2, energyH + 2, 0xFF373737);
        graphics.fill(energyX, energyY, energyX + energyW, energyY + energyH, 0xFF1C1313);

        int filledEnergy = Math.round(energyH * Math.clamp(this.menu.getEnergyRatio(), 0f, 1f));
        if (filledEnergy > 0) {
            int ey = energyY + (energyH - filledEnergy);
            graphics.fill(energyX, ey, energyX + energyW, energyY + energyH, 0xFFB01B1B);
            graphics.fill(energyX + 1, ey, energyX + 3, energyY + energyH, 0xFFFF6363);
            graphics.fill(energyX + energyW - 2, ey, energyX + energyW, energyY + energyH, 0xFF730C0C);
            graphics.fill(energyX, ey, energyX + energyW, ey + 1, 0xFFFFB3B3);
        }

        int boltX = energyX + 4;
        int boltY = energyY + 6;
        graphics.fill(boltX + 3, boltY, boltX + 6, boltY + 6, 0x60FFFFFF);
        graphics.fill(boltX, boltY + 6, boltX + 5, boltY + 8, 0x60FFFFFF);
        graphics.fill(boltX + 2, boltY + 8, boltX + 4, boltY + 15, 0x60FFFFFF);

        int pressX = x + 76;
        int pressY = y + 17;
        int pressW = 12;
        int pressH = 44;
        drawPressureGauge(graphics, pressX, pressY, pressW, pressH,
                InductionCrusherBlockEntity.OPERATING_PRESSURE_THRESHOLD, 4, 2);

        int arrowX = x + 119;
        int arrowY = y + 34;
        int arrowW = 24;
        int arrowH = 16;
        drawProgressArrow(graphics, arrowX, arrowY);

        // Ghost Slot Hints
        drawGhostSlot(graphics, InductionCrusherMenu.SLOT_INPUT, x + 100, y + 34, new ItemStack(ModItems.RAW_TIN.get()));
        drawGhostSlot(graphics, InductionCrusherMenu.SLOT_OUTPUT, x + 147, y + 34, new ItemStack(ModItems.TIN_DUST.get()));
        drawGhostSlot(graphics, InductionCrusherMenu.SLOT_BUCKET, x + 32, y + 50, new ItemStack(Items.WATER_BUCKET));
        drawGhostSlot(graphics, InductionCrusherMenu.SLOT_CHARGE, x + 55, y + 50, new ItemStack(ModItems.ENERGY_CELL_ITEM.get()));

        renderTooltips(graphics, mouseX, mouseY, waterX, waterY, waterW, waterH,
                energyX, energyY, energyW, energyH, pressX, pressY, pressW, pressH, arrowX, arrowY, arrowW, arrowH);
    }

    private void renderTooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                int waterX, int waterY, int waterW, int waterH,
                                int energyX, int energyY, int energyW, int energyH,
                                int pressX, int pressY, int pressW, int pressH,
                                int arrowX, int arrowY, int arrowW, int arrowH) {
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

        if (insideRect(mouseX, mouseY, waterX, waterY, waterW, waterH)) {
            showWaterTooltip(graphics, mouseX, mouseY);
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
}
