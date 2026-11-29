package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.BasicCrusherBlockEntity;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.menu.BasicCrusherMenu;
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

public class BasicCrusherScreen extends AbstractContainerScreen<BasicCrusherMenu> {
    private static final Identifier GUI_TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/gui/basic_crusher.png");

    private static final Identifier LIT_PROGRESS_SPRITE =
            Identifier.withDefaultNamespace("container/furnace/lit_progress");
    private static final Identifier BURN_PROGRESS_SPRITE =
            Identifier.withDefaultNamespace("container/furnace/burn_progress");

    public BasicCrusherScreen(BasicCrusherMenu menu, Inventory playerInventory, Component title) {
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
        // 1. Water Tank Reservoir (x + 16, y + 17, w: 12, h: 36)
        // ==========================================
        int waterX = x + 16;
        int waterY = y + 17;
        int waterW = 12;
        int waterH = 36;

        // Dark cavity background and inset frame
        drawBoxOutline(graphics, waterX - 1, waterY - 1, waterW + 2, waterH + 2, 0xFF373737);
        graphics.fill(waterX, waterY, waterX + waterW, waterY + waterH, 0xFF141920);

        // Water fluid fill
        float waterRatio = this.menu.getWaterRatio();
        int filledWater = Math.round(waterH * Math.clamp(waterRatio, 0f, 1f));
        if (filledWater > 0) {
            int fy = waterY + (waterH - filledWater);
            // Deep base blue
            graphics.fill(waterX, fy, waterX + waterW, waterY + waterH, 0xFF2471A3);
            // Highlight specular stripe
            graphics.fill(waterX + 1, fy, waterX + 3, waterY + waterH, 0xFF5DADE2);
            // Deep shadow stripe
            graphics.fill(waterX + waterW - 2, fy, waterX + waterW, waterY + waterH, 0xFF1B4F72);
            // Top fluid meniscus line
            graphics.fill(waterX, fy, waterX + waterW, fy + 1, 0xFF85C1E9);
        }

        // Graduation tick marks (25%, 50%, 75%)
        int y25 = waterY + waterH - 9;
        int y50 = waterY + waterH - 18;
        int y75 = waterY + waterH - 27;
        graphics.fill(waterX, y25, waterX + 3, y25 + 1, 0x80FFFFFF);
        graphics.fill(waterX + waterW - 3, y25, waterX + waterW, y25 + 1, 0x80FFFFFF);
        graphics.fill(waterX, y50, waterX + 4, y50 + 1, 0xAAFFFFFF);
        graphics.fill(waterX + waterW - 4, y50, waterX + waterW, y50 + 1, 0xAAFFFFFF);
        graphics.fill(waterX, y75, waterX + 3, y75 + 1, 0x80FFFFFF);
        graphics.fill(waterX + waterW - 3, y75, waterX + waterW, y75 + 1, 0x80FFFFFF);

        // Water label below tank cleanly shifted above player inventory title (zero overlap)
        int h2oWidth = this.font.width("H2O");
        int h2oX = waterX + (waterW - h2oWidth) / 2;
        graphics.text(this.font, Component.literal("H2O"), h2oX, waterY + waterH + 3, 0xFF3498DB, false);

        // ==========================================
        // 2. Combustion Flame Indicator (x + 55, y + 34, w: 14, h: 14)
        // ==========================================
        int flameX = x + 55;
        int flameY = y + 34;
        int flameW = 14;
        int flameH = 14;

        // Dark flame background silhouette
        graphics.fill(flameX, flameY, flameX + flameW, flameY + flameH, 0xFF2B221B);
        drawBoxOutline(graphics, flameX - 1, flameY - 1, flameW + 2, flameH + 2, 0xFF3A3028);

        // Faint unlit silhouette embers inside
        graphics.fill(flameX + 5, flameY + 3, flameX + 9, flameY + 6, 0x55E67E22);
        graphics.fill(flameX + 3, flameY + 6, flameX + 11, flameY + 11, 0x55E67E22);
        graphics.fill(flameX + 2, flameY + 11, flameX + 12, flameY + 13, 0x55E67E22);

        // Animated lit flame
        float burnRatio = this.menu.getBurnProgress();
        if (this.menu.isBurning() && burnRatio > 0f) {
            int litH = Math.round(burnRatio * 14f);
            if (litH > 0) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, LIT_PROGRESS_SPRITE, 14, 14, 0, 14 - litH, flameX, flameY + 14 - litH, 14, litH);
            }
        }

        // ==========================================
        // 3. Steam Pressure Gauge (x + 76, y + 17, w: 12, h: 36)
        // ==========================================
        int pressX = x + 76;
        int pressY = y + 17;
        int pressW = 12;
        int pressH = 36;

        // Dark cavity background and inset frame
        drawBoxOutline(graphics, pressX - 1, pressY - 1, pressW + 2, pressH + 2, 0xFF373737);
        graphics.fill(pressX, pressY, pressX + pressW, pressY + pressH, 0xFF181818);

        int pressure = this.menu.getPressure();
        float pressRatio = this.menu.getPressureRatio();
        int filledPress = Math.round(pressH * Math.clamp(pressRatio, 0f, 1f));
        boolean isReady = pressure >= BasicCrusherBlockEntity.OPERATING_PRESSURE_THRESHOLD;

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
        graphics.fill(pressX + pressW - 3, pressY + pressH - 9, pressX + pressW, pressY + pressH - 8, 0x60FFFFFF);
        graphics.fill(pressX + pressW - 4, pressY + pressH - 18, pressX + pressW, pressY + pressH - 17, 0x80FFFFFF);
        graphics.fill(pressX + pressW - 3, pressY + pressH - 27, pressX + pressW, pressY + pressH - 26, 0x60FFFFFF);

        // Min Operating Threshold Line (650 / 1000 PSI = 65% mark)
        int threshY = pressY + pressH - Math.round(pressH * 0.65f);
        graphics.fill(pressX - 1, threshY, pressX + pressW + 1, threshY + 1, 0xFFFF3333);
        // Small indicator tick pip on left
        graphics.fill(pressX - 3, threshY - 1, pressX - 1, threshY + 2, 0xFFFF3333);

        // PSI label below pressure gauge cleanly shifted above player inventory title (zero overlap)
        int psiWidth = this.font.width("PSI");
        int psiX = pressX + (pressW - psiWidth) / 2;
        int psiColor = isReady ? 0xFFE67E22 : 0xFF7F8C8D;
        graphics.text(this.font, Component.literal("PSI"), psiX, pressY + pressH + 3, psiColor, false);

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
        Slot inputSlot = this.menu.getSlot(BasicCrusherMenu.SLOT_INPUT);
        if (!inputSlot.hasItem()) {
            int sx = x + 100;
            int sy = y + 34;
            graphics.item(new ItemStack(Items.RAW_IRON), sx, sy);
            graphics.fill(sx, sy, sx + 16, sy + 16, 0xABC6C6C6);
        }

        Slot outputSlot = this.menu.getSlot(BasicCrusherMenu.SLOT_OUTPUT);
        if (!outputSlot.hasItem()) {
            int sx = x + 147;
            int sy = y + 34;
            graphics.item(new ItemStack(ModItems.IRON_DUST.get()), sx, sy);
            graphics.fill(sx, sy, sx + 16, sy + 16, 0xABC6C6C6);
        }

        Slot fuelSlot = this.menu.getSlot(BasicCrusherMenu.SLOT_FUEL);
        if (!fuelSlot.hasItem()) {
            int sx = x + 54;
            int sy = y + 50;
            graphics.item(new ItemStack(Items.COAL), sx, sy);
            graphics.fill(sx, sy, sx + 16, sy + 16, 0xABC6C6C6);
        }

        Slot bucketSlot = this.menu.getSlot(BasicCrusherMenu.SLOT_BUCKET);
        if (!bucketSlot.hasItem()) {
            int sx = x + 32;
            int sy = y + 50;
            graphics.item(new ItemStack(Items.WATER_BUCKET), sx, sy);
            graphics.fill(sx, sy, sx + 16, sy + 16, 0xABC6C6C6);
        }

        // ==========================================
        // 6. Comprehensive Hover Tooltips
        // ==========================================
        renderTooltips(graphics, mouseX, mouseY, x, y, waterX, waterY, waterW, waterH,
                pressX, pressY, pressW, pressH, flameX, flameY, flameW, flameH, arrowX, arrowY, arrowW, arrowH);
    }

    private void renderTooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int x, int y,
                                int waterX, int waterY, int waterW, int waterH,
                                int pressX, int pressY, int pressW, int pressH,
                                int flameX, int flameY, int flameW, int flameH,
                                int arrowX, int arrowY, int arrowW, int arrowH) {
        // Priority 1: Empty slot tooltips
        if (this.hoveredSlot != null && !this.hoveredSlot.hasItem()) {
            int slotIdx = this.hoveredSlot.index;
            if (slotIdx == BasicCrusherMenu.SLOT_BUCKET) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("Water Bucket Slot").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                        Component.literal("• Place a Water Bucket to add 1,000 mB").withStyle(ChatFormatting.GRAY),
                        Component.literal("• Returns an Empty Bucket").withStyle(ChatFormatting.DARK_GRAY),
                        Component.literal("• Alternatively, pipe water in from any side").withStyle(ChatFormatting.DARK_AQUA)
                ), mouseX, mouseY);
                return;
            } else if (slotIdx == BasicCrusherMenu.SLOT_FUEL) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("Solid Fuel Slot").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                        Component.literal("• Accepts Coal, Charcoal, Blaze Rods, Wood, etc.").withStyle(ChatFormatting.GRAY),
                        Component.literal("• Generates heat to boil water into steam pressure").withStyle(ChatFormatting.DARK_GRAY)
                ), mouseX, mouseY);
                return;
            } else if (slotIdx == BasicCrusherMenu.SLOT_INPUT) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("Crushing Input").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD),
                        Component.literal("• Raw Iron → 2x Iron Dust").withStyle(ChatFormatting.WHITE),
                        Component.literal("• Raw Copper → 2x Copper Dust").withStyle(ChatFormatting.WHITE),
                        Component.literal("• Cobblestone → Gravel → Sand").withStyle(ChatFormatting.GRAY),
                        Component.literal("• Requires ≥" + BasicCrusherBlockEntity.OPERATING_PRESSURE_THRESHOLD + " PSI operating pressure").withStyle(ChatFormatting.GOLD)
                ), mouseX, mouseY);
                return;
            } else if (slotIdx == BasicCrusherMenu.SLOT_OUTPUT) {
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
        } else if (insideRect(mouseX, mouseY, pressX, pressY, pressW, pressH)) {
            int press = this.menu.getPressure();
            int maxPress = this.menu.getMaxPressure();
            int minThresh = BasicCrusherBlockEntity.OPERATING_PRESSURE_THRESHOLD;
            boolean ready = press >= minThresh;
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.literal("Steam Pressure").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.literal("Pressure: " + press + " / " + maxPress + " PSI").withStyle(ready ? ChatFormatting.GREEN : ChatFormatting.WHITE),
                    Component.literal("• Status: " + (ready ? "Ready (Pressurized)" : "Low Pressure (< " + minThresh + " PSI)")).withStyle(ready ? ChatFormatting.GREEN : ChatFormatting.RED),
                    Component.literal("• Operating Threshold: " + minThresh + " PSI").withStyle(ChatFormatting.YELLOW),
                    Component.literal("• Boils water with burning fuel to build steam").withStyle(ChatFormatting.DARK_GRAY)
            ), mouseX, mouseY);
        } else if (insideRect(mouseX, mouseY, flameX, flameY, flameW, flameH)) {
            int burnTicks = this.menu.getBurnTime();
            float burnSec = burnTicks / 20.0f;
            boolean burning = this.menu.isBurning();
            List<Component> flameTip = new ArrayList<>();
            flameTip.add(Component.literal("Combustion Chamber").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            if (burning) {
                flameTip.add(Component.literal("Fuel Burn Time: " + String.format("%.1f", burnSec) + "s (" + burnTicks + "t)").withStyle(ChatFormatting.YELLOW));
                flameTip.add(Component.literal("• Status: Actively Heating Boiler").withStyle(ChatFormatting.GREEN));
            } else {
                flameTip.add(Component.literal("Fuel Burn Time: 0.0s").withStyle(ChatFormatting.GRAY));
                flameTip.add(Component.literal("• Status: Idle - Add solid fuel").withStyle(ChatFormatting.RED));
            }
            flameTip.add(Component.literal("• Consumes solid fuel to generate heat").withStyle(ChatFormatting.DARK_GRAY));
            graphics.setComponentTooltipForNextFrame(this.font, flameTip, mouseX, mouseY);
        } else if (insideRect(mouseX, mouseY, arrowX, arrowY, arrowW, arrowH)) {
            int pct = Math.round(this.menu.getCrushProgressRatio() * 100f);
            int minThresh = BasicCrusherBlockEntity.OPERATING_PRESSURE_THRESHOLD;
            Slot inSlot = this.menu.getSlot(BasicCrusherMenu.SLOT_INPUT);
            Slot outSlot = this.menu.getSlot(BasicCrusherMenu.SLOT_OUTPUT);
            boolean hasInput = inSlot.hasItem();
            boolean outFull = outSlot.hasItem() && outSlot.getItem().getCount() >= outSlot.getItem().getMaxStackSize();

            List<Component> arrowTip = new ArrayList<>();
            arrowTip.add(Component.literal("Crushing Mechanism").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            arrowTip.add(Component.literal("Progress: " + pct + "%").withStyle(ChatFormatting.AQUA));
            if (this.menu.getCrushProgress() > 0) {
                arrowTip.add(Component.literal("• Status: Crushing in progress...").withStyle(ChatFormatting.GREEN));
            } else if (hasInput) {
                if (this.menu.getWater() <= 0 && this.menu.getPressure() < minThresh) {
                    arrowTip.add(Component.literal("• Status: Halted - Needs Water & Steam").withStyle(ChatFormatting.RED));
                } else if (this.menu.getPressure() < minThresh) {
                    arrowTip.add(Component.literal("• Status: Halted - Low Pressure (< " + minThresh + " PSI)").withStyle(ChatFormatting.RED));
                } else if (outFull) {
                    arrowTip.add(Component.literal("• Status: Halted - Output Full").withStyle(ChatFormatting.RED));
                } else {
                    arrowTip.add(Component.literal("• Status: Preparing cycle...").withStyle(ChatFormatting.YELLOW));
                }
            } else {
                arrowTip.add(Component.literal("• Status: Idle - Insert crushable material").withStyle(ChatFormatting.GRAY));
            }
            arrowTip.add(Component.literal("• Requires ≥" + minThresh + " PSI per cycle").withStyle(ChatFormatting.DARK_GRAY));
            arrowTip.add(Component.literal("• Click arrow to view recipes in JEI").withStyle(ChatFormatting.DARK_AQUA));
            graphics.setComponentTooltipForNextFrame(this.font, arrowTip, mouseX, mouseY);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(this.font, this.title, 8, 6, 0xFF404040, false);
        graphics.text(this.font, this.playerInventoryTitle, 8, 74, 0xFF404040, false);
    }

    private void drawBoxOutline(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y + 1, x + 1, y + h - 1, color);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    private boolean insideRect(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }
}
