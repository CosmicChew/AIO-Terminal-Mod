package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.BasicCrusherBlockEntity;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.menu.BasicCrusherMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

public class BasicCrusherScreen extends AbstractCrusherScreen<BasicCrusherMenu> {
    private static final Identifier GUI_TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/gui/basic_crusher.png");

    private static final Identifier LIT_PROGRESS_SPRITE =
            Identifier.withDefaultNamespace("container/furnace/lit_progress");

    public BasicCrusherScreen(BasicCrusherMenu menu, Inventory playerInventory, Component title) {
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
        int waterH = 36;
        drawWaterTank(graphics, waterX, waterY, waterW, waterH, 3);

        // Combustion Flame Indicator
        int flameX = x + 55;
        int flameY = y + 34;
        int flameW = 14;
        int flameH = 14;
        graphics.fill(flameX, flameY, flameX + flameW, flameY + flameH, 0xFF2B221B);
        drawBoxOutline(graphics, flameX - 1, flameY - 1, flameW + 2, flameH + 2, 0xFF3A3028);
        graphics.fill(flameX + 5, flameY + 3, flameX + 9, flameY + 6, 0x55E67E22);
        graphics.fill(flameX + 3, flameY + 6, flameX + 11, flameY + 11, 0x55E67E22);
        graphics.fill(flameX + 2, flameY + 11, flameX + 12, flameY + 13, 0x55E67E22);

        float burnRatio = this.menu.getBurnProgress();
        if (this.menu.isBurning() && burnRatio > 0f) {
            int litH = Math.round(burnRatio * 14f);
            if (litH > 0) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, LIT_PROGRESS_SPRITE, 14, 14, 0, 14 - litH, flameX, flameY + 14 - litH, 14, litH);
            }
        }

        int pressX = x + 76;
        int pressY = y + 17;
        int pressW = 12;
        int pressH = 36;
        drawPressureGauge(graphics, pressX, pressY, pressW, pressH,
                BasicCrusherBlockEntity.OPERATING_PRESSURE_THRESHOLD, Math.round(pressH * 0.65f), 3);

        int arrowX = x + 119;
        int arrowY = y + 34;
        int arrowW = 24;
        int arrowH = 16;
        drawProgressArrow(graphics, arrowX, arrowY);

        // Ghost Slot Hints
        drawGhostSlot(graphics, BasicCrusherMenu.SLOT_INPUT, x + 100, y + 34, new ItemStack(Items.RAW_IRON));
        drawGhostSlot(graphics, BasicCrusherMenu.SLOT_OUTPUT, x + 147, y + 34, new ItemStack(ModItems.IRON_DUST.get()));
        drawGhostSlot(graphics, BasicCrusherMenu.SLOT_FUEL, x + 54, y + 50, new ItemStack(Items.COAL));
        drawGhostSlot(graphics, BasicCrusherMenu.SLOT_BUCKET, x + 32, y + 50, new ItemStack(Items.WATER_BUCKET));

        renderTooltips(graphics, mouseX, mouseY, waterX, waterY, waterW, waterH,
                pressX, pressY, pressW, pressH, flameX, flameY, flameW, flameH, arrowX, arrowY, arrowW, arrowH);
    }

    private void renderTooltips(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                int waterX, int waterY, int waterW, int waterH,
                                int pressX, int pressY, int pressW, int pressH,
                                int flameX, int flameY, int flameW, int flameH,
                                int arrowX, int arrowY, int arrowW, int arrowH) {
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

        if (insideRect(mouseX, mouseY, waterX, waterY, waterW, waterH)) {
            showWaterTooltip(graphics, mouseX, mouseY);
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
}
