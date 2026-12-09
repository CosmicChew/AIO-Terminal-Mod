package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.item.AioMekSwordItem;
import com.cosmicchew.terminalmod.item.BodycamLinkData;
import com.cosmicchew.terminalmod.item.MekSuitUpgrade;
import com.cosmicchew.terminalmod.item.MekSuitUpgradeData;
import com.cosmicchew.terminalmod.item.MekSwordModuleData;
import com.cosmicchew.terminalmod.item.MindChipData;
import com.cosmicchew.terminalmod.item.MindChipItem;
import com.cosmicchew.terminalmod.item.MindChipType;
import com.cosmicchew.terminalmod.item.SuitChargeModule;
import com.cosmicchew.terminalmod.item.SwordEnchantModule;
import com.cosmicchew.terminalmod.menu.AioWorkbenchMenu;
import com.cosmicchew.terminalmod.network.MindChipWorkbenchPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorType;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Dynamic per-piece GUI screen for the AIO Workbench:
 * - Left panel: AIO Mek Suit dock + Charge Tier Upgrade slot (Solar/Nuclear, works on all 4 suit pieces) + telemetry
 * - Right panel: Dynamically renders ONLY the valid module slots for the docked piece
 *   (4 for Helmet, 5 for Chestplate, 2 for Leggings, 2 for Boots, 0 when empty)
 */
public class AioWorkbenchScreen extends AbstractContainerScreen<AioWorkbenchMenu> {

    public AioWorkbenchScreen(AioWorkbenchMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, AioWorkbenchMenu.IMAGE_WIDTH, AioWorkbenchMenu.IMAGE_HEIGHT);
        this.titleLabelX = 1000;
        this.inventoryLabelX = 1000;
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

        drawMainChassis(graphics, x, y, w, h);

        // Header bar
        graphics.fill(x + 6, y + 5, x + w - 6, y + 19, 0xFF141B24);
        drawBoxOutline(graphics, x + 6, y + 5, w - 12, 14, 0xFF2D3E50);
        graphics.fill(x + 7, y + 5, x + w - 7, y + 6, 0xFF00E5FF);
        drawCenteredText(graphics, "AIO MEK SUIT WORKBENCH", x + w / 2, y + 8, 0xFF00E5FF);

        // Left Suit Inspection & Tier Upgrade Panel (x: 8..102, y: 23..148)
        int leftPanelX = x + 8;
        int leftPanelY = y + 23;
        int leftPanelW = 94;
        int leftPanelH = 125;
        graphics.fill(leftPanelX, leftPanelY, leftPanelX + leftPanelW, leftPanelY + leftPanelH, 0xFF121820);
        drawBoxOutline(graphics, leftPanelX, leftPanelY, leftPanelW, leftPanelH, 0xFF2B3847);

        ItemStack dockedSuit = this.menu.getDockedSuit();
        boolean hasArmor = !dockedSuit.isEmpty() && dockedSuit.getItem() instanceof AioMekArmorItem;
        boolean hasSword = !dockedSuit.isEmpty() && dockedSuit.getItem() instanceof AioMekSwordItem;
        boolean hasMindChip = !dockedSuit.isEmpty() && dockedSuit.getItem() instanceof MindChipItem;
        boolean hasGear = hasArmor || hasSword || hasMindChip;
        List<MekSuitUpgrade> allowed = this.menu.getAllowedUpgradesForDockedSuit();

        int suitSlotX = x + AioWorkbenchMenu.SUIT_SLOT_X;
        int suitSlotY = y + AioWorkbenchMenu.SUIT_SLOT_Y;
        int tierSlotX = x + AioWorkbenchMenu.TIER_SLOT_X;
        int tierSlotY = y + AioWorkbenchMenu.TIER_SLOT_Y;

        drawCenteredText(graphics, "GEAR", suitSlotX + 8, leftPanelY + 4, 0xFF8CA0B3);
        drawTechSlot(graphics, suitSlotX, suitSlotY, hasGear ? 0xFF00E5FF : 0xFF3A4450);

        if (hasMindChip) {
            MindChipItem chipItem = (MindChipItem) dockedSuit.getItem();
            MindChipType chipType = chipItem.getChipType();
            MindChipData chipData = MindChipItem.getChipData(dockedSuit);
            int tierColor = chipData.chipTier() == 3 ? 0xFFC084FC : (chipData.chipTier() == 2 ? 0xFF00E5FF : 0xFFFFD43B);

            drawCenteredText(graphics, "TIER", tierSlotX + 8, leftPanelY + 4, 0xFF475360);
            drawTechSlot(graphics, tierSlotX, tierSlotY, 0xFF242E38);
            drawCenteredText(graphics, chipType.getDisplayName(), leftPanelX + leftPanelW / 2, suitSlotY + 21, chipType.getGuiColor());
            drawCenteredText(graphics, "Tier: " + chipData.getTierRoman(), leftPanelX + leftPanelW / 2, suitSlotY + 34, tierColor);
            drawCenteredText(graphics, "Charge < " + chipData.returnToChargePercent() + "%", leftPanelX + leftPanelW / 2, suitSlotY + 46, 0xFF93C5FD);
            drawCenteredText(graphics, "Sleep: " + (chipData.idleSleepMode() ? "ON" : "OFF"), leftPanelX + leftPanelW / 2, suitSlotY + 57, 0xFF9FB3C8);

            // Upgrade Tier Button
            int upX = leftPanelX + 5, upY = leftPanelY + 99, upW = leftPanelW - 10, upH = 16;
            boolean canUpgrade = chipData.chipTier() < MindChipData.MAX_TIER;
            boolean upHov = insideRect(mouseX, mouseY, upX, upY, upW, upH);
            graphics.fill(upX, upY, upX + upW, upY + upH, canUpgrade ? (upHov ? 0xFF1D3549 : 0xFF132230) : 0xFF1A1F26);
            drawBoxOutline(graphics, upX, upY, upW, upH, canUpgrade ? (upHov ? 0xFF00E5FF : 0xFF2E5A78) : 0xFF2B3440);
            String upLabel = chipData.chipTier() == 1 ? "UPGRADE MK-II" : (chipData.chipTier() == 2 ? "UPGRADE MK-III" : "MAX TIER");
            drawCenteredText(graphics, upLabel, upX + upW / 2, upY + 4, canUpgrade ? 0xFF00E5FF : 0xFF687888);
        } else if (hasSword) {
            int energy = AioMekSwordItem.getStoredEnergy(dockedSuit);
            float pct = Math.clamp((float) energy / (float) AioMekSwordItem.MAX_ENERGY, 0.0F, 1.0F);
            MekSwordModuleData swordData = AioMekSwordItem.getModuleData(dockedSuit);

            drawCenteredText(graphics, "TIER", tierSlotX + 8, leftPanelY + 4, 0xFF475360);
            drawTechSlot(graphics, tierSlotX, tierSlotY, 0xFF242E38);
            drawCenteredText(graphics, "AIO MEK SWORD", leftPanelX + leftPanelW / 2, suitSlotY + 21, 0xFFE2E8F0);

            int barX = leftPanelX + 8;
            int barY = suitSlotY + 33;
            int barW = leftPanelW - 16;
            int barH = 8;
            graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF0A0F14);
            drawBoxOutline(graphics, barX, barY, barW, barH, 0xFF2E4052);
            int fillW = Math.round((barW - 2) * pct);
            if (fillW > 0) {
                int barColor = pct > 0.5F ? 0xFF00E5FF : (pct > 0.15F ? 0xFFFFD43B : 0xFFE74C3C);
                graphics.fill(barX + 1, barY + 1, barX + 1 + fillW, barY + barH - 1, barColor);
            }
            drawCenteredText(graphics, String.format(Locale.US, "%.1f%% FE", pct * 100.0F),
                    leftPanelX + leftPanelW / 2, barY + 11, 0xFF67E8F9);

            int modCount = swordData.installedCount();
            drawCenteredText(graphics, "Mods: " + modCount + " / 7", leftPanelX + leftPanelW / 2, barY + 22,
                    modCount > 0 ? 0xFF2ECC71 : 0xFF7F8C8D);
            drawCenteredText(graphics, "Razor Slash: ON", leftPanelX + leftPanelW / 2, barY + 34, 0xFFFF4D4D);
            drawCenteredText(graphics, "Dmg: 16.0 Base", leftPanelX + leftPanelW / 2, barY + 45, 0xFF00E5FF);
        } else if (hasArmor) {
            AioMekArmorItem armorItem = (AioMekArmorItem) dockedSuit.getItem();
            int energy = AioMekArmorItem.getStoredEnergy(dockedSuit);
            float pct = Math.clamp((float) energy / (float) AioMekArmorItem.MAX_ENERGY, 0.0F, 1.0F);
            MekSuitUpgradeData data = AioMekArmorItem.getUpgradeData(dockedSuit);
            SuitChargeModule chargeMod = AioMekArmorItem.getChargeModule(dockedSuit);

            // Tier Upgrade Slot (active for all 4 AIO Mek Suit pieces)
            drawCenteredText(graphics, "TIER", tierSlotX + 8, leftPanelY + 4,
                    chargeMod.supportsInventoryPowerSharing() ? 0xFFFFD43B : 0xFF8CA0B3);
            drawCenteredText(graphics, "<-", (suitSlotX + 16 + tierSlotX) / 2, suitSlotY + 4, 0xFF00E5FF);

            int tierBorder = switch (chargeMod) {
                case SOLAR -> 0xFFFFD43B;
                case NUCLEAR -> 0xFF2ECC71;
                default -> insideRect(mouseX, mouseY, tierSlotX - 1, tierSlotY - 1, 18, 18) ? 0xFFFFD43B : 0xFF3A4856;
            };
            drawTechSlot(graphics, tierSlotX, tierSlotY, tierBorder);
            if (chargeMod == SuitChargeModule.STANDARD) {
                graphics.item(new ItemStack(ModItems.MEK_SOLAR_MODULE.get()), tierSlotX, tierSlotY);
                graphics.fill(tierSlotX, tierSlotY, tierSlotX + 16, tierSlotY + 16, 0xA80E141B);
            }

            String pieceLabel = switch (armorItem.getArmorType()) {
                case HELMET -> "MEK HELMET";
                case CHESTPLATE -> "MEK CHESTPLATE";
                case LEGGINGS -> "MEK LEGGINGS";
                case BOOTS -> "MEK BOOTS";
                default -> "MEK ARMOR";
            };
            drawCenteredText(graphics, pieceLabel, leftPanelX + leftPanelW / 2, suitSlotY + 21, 0xFFE2E8F0);

            // Energy meter bar
            int barX = leftPanelX + 8;
            int barY = suitSlotY + 33;
            int barW = leftPanelW - 16;
            int barH = 8;
            graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF0A0F14);
            drawBoxOutline(graphics, barX, barY, barW, barH, 0xFF2E4052);
            int fillW = Math.round((barW - 2) * pct);
            if (fillW > 0) {
                int barColor = pct > 0.5F ? 0xFF00E5FF : (pct > 0.15F ? 0xFFFFD43B : 0xFFE74C3C);
                graphics.fill(barX + 1, barY + 1, barX + 1 + fillW, barY + barH - 1, barColor);
            }
            String feText = String.format(Locale.US, "%.1f%% FE", pct * 100.0F);
            drawCenteredText(graphics, feText, leftPanelX + leftPanelW / 2, barY + 11, 0xFF67E8F9);

            // Installed module counter (exact per-piece capacity)
            boolean isHelmet = armorItem.getArmorType() == ArmorType.HELMET;
            int totalCapacity = isHelmet ? (allowed.size() + 1) : allowed.size();
            int modCount = data.installedCount() + (isHelmet && AioMekArmorItem.getBodycamLinkData(dockedSuit).cardInstalled() ? 1 : 0);
            drawCenteredText(graphics, "Mods: " + modCount + " / " + totalCapacity, leftPanelX + leftPanelW / 2, barY + 22,
                    modCount > 0 ? 0xFF2ECC71 : 0xFF7F8C8D);

            // Charge tier & Inventory Power Sharing status
            int tierColor = switch (chargeMod) {
                case SOLAR -> 0xFFFFD43B;
                case NUCLEAR -> 0xFF2ECC71;
                default -> 0xFF8CA0B3;
            };
            String tierText = switch (chargeMod) {
                case SOLAR -> "Tier: Solar";
                case NUCLEAR -> "Tier: Nuclear";
                default -> "Tier: Standard";
            };
            drawCenteredText(graphics, tierText, leftPanelX + leftPanelW / 2, barY + 34, tierColor);
            drawCenteredText(
                    graphics,
                    chargeMod.supportsInventoryPowerSharing() ? "Inv Share: ON" : "Inv Share: OFF",
                    leftPanelX + leftPanelW / 2,
                    barY + 45,
                    chargeMod.supportsInventoryPowerSharing() ? 0xFF00E5FF : 0xFF556372
            );
        } else {
            drawCenteredText(graphics, "TIER", tierSlotX + 8, leftPanelY + 4, 0xFF475360);
            drawTechSlot(graphics, tierSlotX, tierSlotY, 0xFF242E38);
            drawCenteredText(graphics, "Insert an", leftPanelX + leftPanelW / 2, suitSlotY + 26, 0xFF687888);
            drawCenteredText(graphics, "AIO Mek Suit", leftPanelX + leftPanelW / 2, suitSlotY + 36, 0xFF00B8CC);
            drawCenteredText(graphics, "or Mek Sword", leftPanelX + leftPanelW / 2, suitSlotY + 46, 0xFF687888);
            drawCenteredText(graphics, "for Tier &", leftPanelX + leftPanelW / 2, suitSlotY + 60, 0xFF556372);
            drawCenteredText(graphics, "Module bays", leftPanelX + leftPanelW / 2, suitSlotY + 70, 0xFF556372);
        }

        // Right Dynamic Modular Upgrade Panel (x: 106..308, y: 23..148)
        int rightPanelX = x + 106;
        int rightPanelY = y + 23;
        int rightPanelW = w - 114;
        int rightPanelH = 125;
        graphics.fill(rightPanelX, rightPanelY, rightPanelX + rightPanelW, rightPanelY + rightPanelH, 0xFF121820);
        drawBoxOutline(graphics, rightPanelX, rightPanelY, rightPanelW, rightPanelH, 0xFF2B3847);

        if (!hasGear) {
            drawCenteredText(graphics, "MODULE SLOTS LOCKED", rightPanelX + rightPanelW / 2, rightPanelY + 6, 0xFF687888);
            drawGroove(graphics, rightPanelX + 8, rightPanelY + 18, rightPanelW - 16);
            drawCenteredText(graphics, "Per-Piece Module Bays", rightPanelX + rightPanelW / 2, rightPanelY + 26, 0xFF00D2D3);
            graphics.text(this.font, "Helmet: 8 Slots", rightPanelX + 14, rightPanelY + 42, 0xFF9FB3C8, false);
            graphics.text(this.font, "Chestplate: 5 Slots", rightPanelX + 14, rightPanelY + 54, 0xFF9FB3C8, false);
            graphics.text(this.font, "Leggings: 3 Slots", rightPanelX + 14, rightPanelY + 66, 0xFF9FB3C8, false);
            graphics.text(this.font, "Boots: 2 Slots", rightPanelX + 14, rightPanelY + 78, 0xFF9FB3C8, false);
            graphics.text(this.font, "Mek Sword: 7 Slots", rightPanelX + 14, rightPanelY + 90, 0xFFFF6B6B, false);
            drawCenteredText(graphics, "Suit accepts Tier Upgrades", rightPanelX + rightPanelW / 2, rightPanelY + 107, 0xFFFFD43B);
        } else if (hasMindChip) {
            renderMindChipProgrammerPanel(graphics, rightPanelX, rightPanelY, rightPanelW, rightPanelH,
                    (MindChipItem) dockedSuit.getItem(), MindChipItem.getChipData(dockedSuit), mouseX, mouseY);
        } else if (hasSword) {
            drawCenteredText(graphics, "SWORD MODULES (7)", rightPanelX + rightPanelW / 2, rightPanelY + 5, 0xFFFF5252);
            MekSwordModuleData swordData = AioMekSwordItem.getModuleData(dockedSuit);
            int swordCount = Math.min(SwordEnchantModule.ALL.size(), AioWorkbenchMenu.MODULE_SLOT_X.length);
            for (int i = 0; i < swordCount; i++) {
                SwordEnchantModule mod = SwordEnchantModule.ALL.get(i);
                int sx = x + AioWorkbenchMenu.MODULE_SLOT_X[i];
                int sy = y + AioWorkbenchMenu.MODULE_SLOT_Y[i];
                int lvl = swordData.getLevel(mod);
                boolean installed = lvl > 0;
                boolean canInstall = swordData.canInstall(mod);
                boolean hovered = insideRect(mouseX, mouseY, sx - 13, sy - 6, 42, 36);

                graphics.fill(sx - 13, sy - 6, sx + 29, sy + 30, 0xFF0E141B);
                drawBoxOutline(graphics, sx - 13, sy - 6, 42, 36,
                        installed ? mod.getAccentColor() : (!canInstall ? 0xFF3B1D1D : (hovered ? 0xFF4A6078 : 0xFF202A36)));

                int borderColor = installed
                        ? mod.getAccentColor()
                        : (!canInstall ? 0xFF5C2626 : (hovered ? mod.getAccentColor() : 0xFF3A4856));
                drawTechSlot(graphics, sx, sy, borderColor);

                if (!installed) {
                    graphics.item(mod.createStack(1), sx, sy);
                    graphics.fill(sx, sy, sx + 16, sy + 16, canInstall ? 0xA80E141B : 0xCC1E1010);
                }

                String label = installed ? SwordEnchantModule.toRoman(lvl) : mod.getShortName();
                int labelColor = installed ? mod.getAccentColor() : (canInstall ? 0xFF8CA0B3 : 0xFF6B4848);
                drawCenteredMiniLabel(graphics, label, sx + 8, sy + 20, labelColor);
            }
        } else {
            ArmorType armorType = ((AioMekArmorItem) dockedSuit.getItem()).getArmorType();
            int helmetTotal = allowed.size() + 1;
            String header = switch (armorType) {
                case HELMET -> "HELMET MODULES (" + helmetTotal + ")";
                case CHESTPLATE -> "CHESTPLATE MODULES (" + allowed.size() + ")";
                case LEGGINGS -> "LEGGINGS MODULES (" + allowed.size() + ")";
                case BOOTS -> "BOOTS MODULES (" + allowed.size() + ")";
                default -> "SUIT MODULES";
            };
            drawCenteredText(graphics, header, rightPanelX + rightPanelW / 2, rightPanelY + 5, 0xFF00E5FF);

            MekSuitUpgradeData suitData = AioMekArmorItem.getUpgradeData(dockedSuit);
            int moduleCount = Math.min(allowed.size(), AioWorkbenchMenu.MODULE_SLOT_X.length);
            for (int i = 0; i < moduleCount; i++) {
                MekSuitUpgrade upgrade = allowed.get(i);
                int sx = x + AioWorkbenchMenu.MODULE_SLOT_X[i];
                int sy = y + AioWorkbenchMenu.MODULE_SLOT_Y[i];

                boolean installed = suitData.isInstalled(upgrade);
                boolean enabled = suitData.isEnabled(upgrade);
                boolean hovered = insideRect(mouseX, mouseY, sx - 13, sy - 6, 42, 38);

                graphics.fill(sx - 13, sy - 6, sx + 29, sy + 32, 0xFF0E141B);
                drawBoxOutline(graphics, sx - 13, sy - 6, 42, 38,
                        installed ? upgrade.getAccentColor() : (hovered ? 0xFF4A6078 : 0xFF202A36));

                int borderColor = installed
                        ? (enabled ? upgrade.getAccentColor() : 0xFF7F8C8D)
                        : (hovered ? upgrade.getAccentColor() : 0xFF3A4856);
                drawTechSlot(graphics, sx, sy, borderColor);

                if (!installed) {
                    graphics.item(upgrade.createStack(), sx, sy);
                    graphics.fill(sx, sy, sx + 16, sy + 16, 0xA80E141B);
                } else {
                    int ledCol = enabled ? 0xFF2ECC71 : 0xFFE74C3C;
                    if (upgrade == MekSuitUpgrade.SONAR_PULSE) {
                        ledCol = suitData.getSonarPulseMode().getColor();
                    }
                    graphics.fill(sx + 14, sy - 2, sx + 17, sy + 1, ledCol);
                }

                int labelColor = installed ? upgrade.getAccentColor() : 0xFF8CA0B3;
                drawCenteredMiniLabel(graphics, upgrade.getShortName(), sx + 8, sy + 20, labelColor);
            }

            // Dedicated Helmet Slot 8 (index 7): Squad Link Card / Dimensional Squad Link Card Bay
            if (armorType == ArmorType.HELMET) {
                int linkIdx = AioWorkbenchMenu.HELMET_SQUAD_LINK_MODULE_INDEX;
                int sx = x + AioWorkbenchMenu.MODULE_SLOT_X[linkIdx];
                int sy = y + AioWorkbenchMenu.MODULE_SLOT_Y[linkIdx];
                BodycamLinkData linkData = AioMekArmorItem.getBodycamLinkData(dockedSuit);
                boolean installed = linkData.cardInstalled();
                boolean dim = linkData.dimensional();
                int accent = dim ? 0xFFC084FC : 0xFF00E5FF;
                boolean hovered = insideRect(mouseX, mouseY, sx - 13, sy - 6, 42, 38);

                graphics.fill(sx - 13, sy - 6, sx + 29, sy + 32, 0xFF0E141B);
                drawBoxOutline(graphics, sx - 13, sy - 6, 42, 38,
                        installed ? accent : (hovered ? 0xFF4A6078 : 0xFF202A36));
                drawTechSlot(graphics, sx, sy, installed ? accent : (hovered ? accent : 0xFF3A4856));

                if (!installed) {
                    graphics.item(new ItemStack(ModItems.SQUAD_LINK_CARD.get()), sx, sy);
                    graphics.fill(sx, sy, sx + 16, sy + 16, 0xA80E141B);
                } else {
                    int ledCol = linkData.hasTargets() ? 0xFF2ECC71 : 0xFFFFD43B;
                    graphics.fill(sx + 14, sy - 2, sx + 17, sy + 1, ledCol);
                }

                String cardLabel = installed
                        ? (linkData.targets().size() + "/" + BodycamLinkData.MAX_TARGETS + " CH")
                        : "Squad Link";
                drawCenteredMiniLabel(graphics, cardLabel, sx + 8, sy + 20, installed ? accent : 0xFF8CA0B3);
            }

            if (allowed.size() <= 3) {
                int boxX = rightPanelX + 10;
                int boxY = y + 92;
                int boxW = rightPanelW - 20;
                int boxH = 44;
                graphics.fill(boxX, boxY, boxX + boxW, boxY + boxH, 0xFF0D131A);
                drawBoxOutline(graphics, boxX, boxY, boxW, boxH, 0xFF22303E);
                if (armorType == ArmorType.LEGGINGS) {
                    drawCenteredText(graphics, "Mobility & Rift Bay", boxX + boxW / 2, boxY + 8, 0xFFFFD700);
                    drawCenteredText(graphics, "Accepts Step-Up, Speed", boxX + boxW / 2, boxY + 20, 0xFF7A8B9C);
                    drawCenteredText(graphics, "& Dimensional Rift Cards", boxX + boxW / 2, boxY + 30, 0xFF7A8B9C);
                } else {
                    drawCenteredText(graphics, "Terrain & Thermal Bay", boxX + boxW / 2, boxY + 8, 0xFF38BDF8);
                    drawCenteredText(graphics, "Accepts Liquid Walk &", boxX + boxW / 2, boxY + 20, 0xFF7A8B9C);
                    drawCenteredText(graphics, "Soul Speed Cards", boxX + boxW / 2, boxY + 30, 0xFF7A8B9C);
                }
            }
        }

        drawGroove(graphics, x + 6, y + 152, w - 12);

        int invX = x + AioWorkbenchMenu.INV_X;
        int invY = y + AioWorkbenchMenu.INV_Y;
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                drawTechSlot(graphics, invX + c * 18, invY + r * 18, 0xFF3A4450);
            }
        }
        int hotbarY = y + AioWorkbenchMenu.HOTBAR_Y;
        graphics.fill(invX, hotbarY - 3, invX + 162, hotbarY - 2, 0xFF3A4450);
        for (int c = 0; c < 9; c++) {
            drawTechSlot(graphics, invX + c * 18, hotbarY, 0xFF3A4450);
        }
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        ItemStack dockedSuit = this.menu.getDockedSuit();
        boolean hasArmor = !dockedSuit.isEmpty() && dockedSuit.getItem() instanceof AioMekArmorItem;
        boolean hasSword = !dockedSuit.isEmpty() && dockedSuit.getItem() instanceof AioMekSwordItem;
        boolean hasMindChip = !dockedSuit.isEmpty() && dockedSuit.getItem() instanceof MindChipItem;
        List<MekSuitUpgrade> allowed = this.menu.getAllowedUpgradesForDockedSuit();

        if (hasMindChip) {
            MindChipData chipData = MindChipItem.getChipData(dockedSuit);
            int upX = x + 13, upY = y + 122, upW = 84, upH = 16;
            if (insideRect(mouseX, mouseY, upX, upY, upW, upH) && chipData.chipTier() < MindChipData.MAX_TIER) {
                List<Component> tip = new ArrayList<>();
                if (chipData.chipTier() == 1) {
                    tip.add(Component.literal("Upgrade to MK-II").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
                    tip.add(Component.literal("• 2x Titanium Plate, 2x Silicon Wafer").withStyle(ChatFormatting.GRAY));
                    tip.add(Component.literal("• 1x Polyethylene Sheet, 1x High-Density FE Cell").withStyle(ChatFormatting.GRAY));
                    tip.add(Component.literal("• 25,000 FE (from Suit/Terminal/Cell)").withStyle(ChatFormatting.GOLD));
                } else {
                    tip.add(Component.literal("Upgrade to MK-III").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
                    tip.add(Component.literal("• 2x Positronic Logic Core, 2x Electrum Plate").withStyle(ChatFormatting.GRAY));
                    tip.add(Component.literal("• 2x High-Density FE Cell").withStyle(ChatFormatting.GRAY));
                    tip.add(Component.literal("• 100,000 FE (from Suit/Terminal/Cell)").withStyle(ChatFormatting.GOLD));
                }
                graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                return;
            }
        }

        // Empty Tier Upgrade Slot tooltip
        int tierSlotX = x + AioWorkbenchMenu.TIER_SLOT_X;
        int tierSlotY = y + AioWorkbenchMenu.TIER_SLOT_Y;
        if (insideRect(mouseX, mouseY, tierSlotX - 1, tierSlotY - 1, 18, 18)) {
            ItemStack tierStack = this.menu.getSlot(AioWorkbenchMenu.SLOT_TIER).getItem();
            if (tierStack.isEmpty()) {
                List<Component> tip = new ArrayList<>();
                tip.add(Component.literal("Suit Charge Tier Slot").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                if (hasSword || hasMindChip) {
                    tip.add(Component.literal("Not applicable to this item.").withStyle(ChatFormatting.GRAY));
                } else if (!hasArmor) {
                    tip.add(Component.literal("Dock any AIO Mek Suit piece first.").withStyle(ChatFormatting.RED));
                } else {
                    tip.add(Component.literal("Insert a Solar Charging Module or Nuclear Core Module")
                            .withStyle(ChatFormatting.AQUA));
                    tip.add(Component.literal("• Solar+ enables passive FE/AE/J Inventory Power Sharing")
                            .withStyle(ChatFormatting.GREEN));
                    tip.add(Component.literal("• Preserves all FE, modular cards, enchantments & names")
                            .withStyle(ChatFormatting.GRAY));
                }
                graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                return;
            }
        }

        if (hasSword) {
            MekSwordModuleData swordData = AioMekSwordItem.getModuleData(dockedSuit);
            int swordCount = Math.min(SwordEnchantModule.ALL.size(), AioWorkbenchMenu.MODULE_SLOT_X.length);
            for (int i = 0; i < swordCount; i++) {
                int sx = x + AioWorkbenchMenu.MODULE_SLOT_X[i];
                int sy = y + AioWorkbenchMenu.MODULE_SLOT_Y[i];
                if (insideRect(mouseX, mouseY, sx - 13, sy - 6, 42, 36)) {
                    ItemStack slotStack = this.menu.getSlot(AioWorkbenchMenu.UPGRADE_SLOT_START + i).getItem();
                    if (slotStack.isEmpty()) {
                        SwordEnchantModule mod = SwordEnchantModule.ALL.get(i);
                        List<Component> tip = new ArrayList<>();
                        tip.add(Component.literal(mod.getDisplayName() + " Slot")
                                .withStyle(mod.getChatColor(), ChatFormatting.BOLD));
                        tip.add(Component.literal(mod.getDescription()).withStyle(ChatFormatting.GRAY));
                        if (!swordData.canInstall(mod)) {
                            tip.add(Component.literal("Blocked: Mutually exclusive damage module already installed!")
                                    .withStyle(ChatFormatting.RED));
                        } else {
                            tip.add(Component.literal("Accepts up to " + mod.getMaxLevel() + "x " + mod.getDisplayName())
                                    .withStyle(ChatFormatting.AQUA));
                        }
                        graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                        return;
                    }
                }
            }
        } else if (hasArmor) {
            int armorCount = Math.min(allowed.size(), AioWorkbenchMenu.MODULE_SLOT_X.length);
            for (int i = 0; i < armorCount; i++) {
                int sx = x + AioWorkbenchMenu.MODULE_SLOT_X[i];
                int sy = y + AioWorkbenchMenu.MODULE_SLOT_Y[i];
                if (insideRect(mouseX, mouseY, sx - 13, sy - 6, 42, 38)) {
                    ItemStack slotStack = this.menu.getSlot(AioWorkbenchMenu.UPGRADE_SLOT_START + i).getItem();
                    if (slotStack.isEmpty()) {
                        MekSuitUpgrade upgrade = allowed.get(i);
                        List<Component> tip = new ArrayList<>();
                        tip.add(Component.literal(upgrade.getDisplayName() + " Slot")
                                .withStyle(upgrade.getChatColor(), ChatFormatting.BOLD));
                        tip.add(Component.literal(upgrade.getDescription()).withStyle(ChatFormatting.GRAY));
                        tip.add(Component.literal("Accepts: " + upgrade.getDisplayName())
                                .withStyle(ChatFormatting.AQUA));
                        graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                        return;
                    }
                }
            }
            if (this.menu.getDockedArmorType() == ArmorType.HELMET) {
                int linkIdx = AioWorkbenchMenu.HELMET_SQUAD_LINK_MODULE_INDEX;
                int sx = x + AioWorkbenchMenu.MODULE_SLOT_X[linkIdx];
                int sy = y + AioWorkbenchMenu.MODULE_SLOT_Y[linkIdx];
                if (insideRect(mouseX, mouseY, sx - 13, sy - 6, 42, 38)) {
                    ItemStack slotStack = this.menu.getSlot(AioWorkbenchMenu.UPGRADE_SLOT_START + linkIdx).getItem();
                    if (slotStack.isEmpty()) {
                        List<Component> tip = new ArrayList<>();
                        tip.add(Component.literal("Bodycam Squad Link Bay")
                                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
                        tip.add(Component.literal("Accepts Squad Link Card or Dimensional Squad Link Card.")
                                .withStyle(ChatFormatting.GRAY));
                        tip.add(Component.literal("• Pair with Tactical Bodycam Chip to stream live PiP feeds")
                                .withStyle(ChatFormatting.YELLOW));
                        graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                        return;
                    }
                }
            }
        } else {
            int suitSlotX = x + AioWorkbenchMenu.SUIT_SLOT_X;
            int suitSlotY = y + AioWorkbenchMenu.SUIT_SLOT_Y;
            if (insideRect(mouseX, mouseY, suitSlotX - 1, suitSlotY - 1, 18, 18)) {
                List<Component> tip = List.of(
                        Component.literal("AIO Gear Dock").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                        Component.literal("Place any AIO Mek Suit piece or the AIO Mek Sword")
                                .withStyle(ChatFormatting.GRAY),
                        Component.literal("to install Tier Upgrades and modular chips.").withStyle(ChatFormatting.GRAY)
                );
                graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                return;
            }
        }

        super.extractTooltip(graphics, mouseX, mouseY);
    }

    private void drawMainChassis(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
        graphics.fill(x + 2, y, x + w - 2, y + h, 0xFF10151C);
        graphics.fill(x, y + 2, x + w, y + h - 2, 0xFF10151C);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF3A4450);
        graphics.fill(x + 2, y + 2, x + w - 2, y + h - 2, 0xFF1A222C);
        graphics.fill(x + 3, y + 3, x + 5, y + 5, 0xFF00E5FF);
        graphics.fill(x + w - 5, y + 3, x + w - 3, y + 5, 0xFF00E5FF);
        graphics.fill(x + 3, y + h - 5, x + 5, y + h - 3, 0xFF00E5FF);
        graphics.fill(x + w - 5, y + h - 5, x + w - 3, y + h - 3, 0xFF00E5FF);
    }

    private void drawTechSlot(GuiGraphicsExtractor graphics, int sx, int sy, int borderColor) {
        graphics.fill(sx - 1, sy - 1, sx + 17, sy + 17, borderColor);
        graphics.fill(sx, sy, sx + 16, sy + 16, 0xFF0E141B);
    }

    private void drawBoxOutline(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y, x + 1, y + h, color);
        graphics.fill(x + w - 1, y, x + w, y + h, color);
    }

    private void drawGroove(GuiGraphicsExtractor graphics, int x, int y, int w) {
        graphics.fill(x, y, x + w, y + 1, 0xFF0B0F14);
        graphics.fill(x, y + 1, x + w, y + 2, 0xFF2D3946);
    }

    private void drawCenteredText(GuiGraphicsExtractor graphics, String text, int centerX, int y, int color) {
        int tw = this.font.width(text);
        graphics.text(this.font, text, centerX - tw / 2, y, color, false);
    }

    private void drawCenteredMiniLabel(GuiGraphicsExtractor graphics, String text, int centerX, int y, int color) {
        int tw = this.font.width(text);
        if (tw <= 38) {
            graphics.text(this.font, text, centerX - tw / 2, y, color, false);
            return;
        }
        float scale = Math.max(0.58F, 38.0F / tw);
        graphics.pose().pushMatrix();
        graphics.pose().translate((float) centerX, (float) (y + 1));
        graphics.pose().scale(scale, scale);
        graphics.text(this.font, text, -tw / 2, 0, color, false);
        graphics.pose().popMatrix();
    }

    private void renderMindChipProgrammerPanel(GuiGraphicsExtractor graphics, int rx, int ry, int rw, int rh,
                                               MindChipItem chipItem, MindChipData data, int mouseX, int mouseY) {
        MindChipType type = chipItem.getChipType();
        drawCenteredText(graphics, "MIND-CHIP PROGRAMMER", rx + rw / 2, ry + 5, type.getGuiColor());
        drawGroove(graphics, rx + 6, ry + 16, rw - 12);

        int bx = rx + 6, bw = rw - 12, halfW = (bw - 4) / 2;
        switch (type) {
            case COMBAT, SENTRY -> {
                drawProgrammerBtn(graphics, bx, ry + 21, halfW, 16, "Hostiles:" + onOff(data.targetHostileMobs()), data.targetHostileMobs(), mouseX, mouseY);
                drawProgrammerBtn(graphics, bx + halfW + 4, ry + 21, halfW, 16, "Creeper:" + onOff(data.creeperSafeDistance()), data.creeperSafeDistance(), mouseX, mouseY);
                drawProgrammerBtn(graphics, bx, ry + 41, halfW, 16, "Endermen:" + onOff(data.targetEndermen()), data.targetEndermen(), mouseX, mouseY);
                drawProgrammerBtn(graphics, bx + halfW + 4, ry + 41, halfW, 16, "PvP:" + onOff(data.pvpGuard()), data.pvpGuard(), mouseX, mouseY);
                String prio = switch (data.targetPriority()) {
                    case MindChipData.PRIORITY_CLOSEST -> "Closest";
                    case MindChipData.PRIORITY_LOWEST_HP -> "Low HP";
                    default -> "Owner";
                };
                boolean prioUnlocked = data.chipTier() >= 2;
                drawProgrammerBtn(graphics, bx, ry + 61, halfW, 16,
                        prioUnlocked ? "Prio:" + prio : "Prio(II+)", prioUnlocked, mouseX, mouseY);
                drawProgrammerBtn(graphics, bx + halfW + 4, ry + 61, halfW, 16,
                        "Slash:" + onOff(data.allowAioSwordSpecial()), data.allowAioSwordSpecial(), mouseX, mouseY);
            }
            case MINER -> {
                drawProgrammerBtn(graphics, bx, ry + 21, halfW, 16, "#c:ores:" + onOff(data.oreTagFilter()), data.oreTagFilter(), mouseX, mouseY);
                drawProgrammerBtn(graphics, bx + halfW + 4, ry + 21, halfW, 16, "NoStone:" + onOff(data.skipVanillaStone()), data.skipVanillaStone(), mouseX, mouseY);
                drawProgrammerBtn(graphics, bx, ry + 41, halfW, 16, "+Offhand Filter", !data.blockFilterIds().isEmpty(), mouseX, mouseY);
                drawProgrammerBtn(graphics, bx + halfW + 4, ry + 41, halfW, 16, "Clear (" + data.blockFilterIds().size() + "/4)", false, mouseX, mouseY);
                drawCenteredText(graphics, "Radius: " + (data.chipTier() == 1 ? "16m" : (data.chipTier() == 2 ? "32m" : "64m (Vein)")),
                        rx + rw / 2, ry + 65, 0xFFF59E0B);
            }
            case LOGISTICS -> {
                drawProgrammerBtn(graphics, bx, ry + 21, halfW, 16, "Food:" + data.minFoodThreshold(), true, mouseX, mouseY);
                drawProgrammerBtn(graphics, bx + halfW + 4, ry + 21, halfW, 16, "Ammo:" + data.minAmmoThreshold(), true, mouseX, mouseY);
                drawProgrammerBtn(graphics, bx, ry + 41, halfW, 16, "Torch:" + data.minTorchThreshold(), true, mouseX, mouseY);
                drawProgrammerBtn(graphics, bx + halfW + 4, ry + 41, halfW, 16, "+Offhand (" + data.customRestockIds().size() + "/4)", !data.customRestockIds().isEmpty(), mouseX, mouseY);
                drawCenteredText(graphics, "Range: " + (data.chipTier() == 1 ? "24m" : (data.chipTier() == 2 ? "64m" : "256m+Dump")),
                        rx + rw / 2, ry + 65, 0xFF00E5FF);
            }
            case MEDIC -> {
                drawProgrammerBtn(graphics, bx, ry + 21, bw, 16, "Triage HP < " + data.medicHpPercent() + "%", true, mouseX, mouseY);
                drawProgrammerBtn(graphics, bx, ry + 41, bw, 16, "Scope: " + (data.medicSelfOnly() ? "Owner Only" : "Owner + Team"), !data.medicSelfOnly(), mouseX, mouseY);
                drawCenteredText(graphics, data.chipTier() == 1 ? "Stim: Regen I" : (data.chipTier() == 2 ? "Stim: Regen II + Cleanse" : "Stim: Triage + Aura"),
                        rx + rw / 2, ry + 65, 0xFF10B981);
            }
        }

        // Universal Power Conservation Rules
        drawGroove(graphics, rx + 6, ry + 83, rw - 12);
        drawCenteredMiniLabel(graphics, "POWER CONSERVATION", rx + rw / 2, ry + 88, 0xFF8CA0B3);
        drawProgrammerBtn(graphics, bx, ry + 100, halfW, 16, "Charge<" + data.returnToChargePercent() + "%", true, mouseX, mouseY);
        drawProgrammerBtn(graphics, bx + halfW + 4, ry + 100, halfW, 16, "Sleep:" + onOff(data.idleSleepMode()), data.idleSleepMode(), mouseX, mouseY);
    }

    private void drawProgrammerBtn(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, boolean active, int mx, int my) {
        boolean hov = insideRect(mx, my, x, y, w, h);
        g.fill(x, y, x + w, y + h, active ? (hov ? 0xFF183044 : 0xFF122332) : (hov ? 0xFF1C232C : 0xFF12171E));
        drawBoxOutline(g, x, y, w, h, active ? (hov ? 0xFF00E5FF : 0xFF296588) : (hov ? 0xFF4A5A6E : 0xFF28323E));
        drawCenteredMiniLabel(g, label, x + w / 2, y + 4, active ? 0xFFE2E8F0 : 0xFF7D8E9E);
    }

    private static String onOff(boolean b) {
        return b ? "ON" : "OFF";
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            ItemStack dockedSuit = this.menu.getDockedSuit();
            if (!dockedSuit.isEmpty() && dockedSuit.getItem() instanceof MindChipItem chipItem) {
                MindChipData data = MindChipItem.getChipData(dockedSuit);
                int x = this.leftPos, y = this.topPos;
                double mx = event.x(), my = event.y();

                // Upgrade button
                if (insideRect(mx, my, x + 13, y + 122, 84, 16) && data.chipTier() < MindChipData.MAX_TIER) {
                    ClientPacketDistributor.sendToServer(new MindChipWorkbenchPayload(MindChipWorkbenchPayload.ACTION_UPGRADE_TIER, data));
                    return true;
                }

                int rx = x + 106, ry = y + 23, rw = 142;
                int bx = rx + 6, bw = rw - 12, halfW = (bw - 4) / 2;
                MindChipData next = null;

                switch (chipItem.getChipType()) {
                    case COMBAT, SENTRY -> {
                        if (insideRect(mx, my, bx, ry + 21, halfW, 16))
                            next = data.withCombatFilters(!data.targetHostileMobs(), data.creeperSafeDistance(), data.targetEndermen(), data.pvpGuard(), data.targetPriority());
                        else if (insideRect(mx, my, bx + halfW + 4, ry + 21, halfW, 16))
                            next = data.withCombatFilters(data.targetHostileMobs(), !data.creeperSafeDistance(), data.targetEndermen(), data.pvpGuard(), data.targetPriority());
                        else if (insideRect(mx, my, bx, ry + 41, halfW, 16))
                            next = data.withCombatFilters(data.targetHostileMobs(), data.creeperSafeDistance(), !data.targetEndermen(), data.pvpGuard(), data.targetPriority());
                        else if (insideRect(mx, my, bx + halfW + 4, ry + 41, halfW, 16))
                            next = data.withCombatFilters(data.targetHostileMobs(), data.creeperSafeDistance(), data.targetEndermen(), !data.pvpGuard(), data.targetPriority());
                        else if (insideRect(mx, my, bx, ry + 61, halfW, 16) && data.chipTier() >= 2)
                            next = data.withCombatFilters(data.targetHostileMobs(), data.creeperSafeDistance(), data.targetEndermen(), data.pvpGuard(), (data.targetPriority() + 1) % 3);
                        else if (insideRect(mx, my, bx + halfW + 4, ry + 61, halfW, 16))
                            next = data.withSwordSpecial(!data.allowAioSwordSpecial());
                    }
                    case MINER -> {
                        if (insideRect(mx, my, bx, ry + 21, halfW, 16))
                            next = data.withMinerFilters(!data.oreTagFilter(), data.skipVanillaStone(), data.blockFilterIds());
                        else if (insideRect(mx, my, bx + halfW + 4, ry + 21, halfW, 16))
                            next = data.withMinerFilters(data.oreTagFilter(), !data.skipVanillaStone(), data.blockFilterIds());
                        else if (insideRect(mx, my, bx, ry + 41, halfW, 16) && this.minecraft != null && this.minecraft.player != null) {
                            ItemStack off = this.minecraft.player.getOffhandItem();
                            if (!off.isEmpty()) {
                                String id = BuiltInRegistries.ITEM.getKey(off.getItem()).toString();
                                List<String> list = new ArrayList<>(data.blockFilterIds());
                                if (!list.contains(id) && list.size() < 4) list.add(id);
                                next = data.withMinerFilters(data.oreTagFilter(), data.skipVanillaStone(), list);
                            }
                        } else if (insideRect(mx, my, bx + halfW + 4, ry + 41, halfW, 16)) {
                            next = data.withMinerFilters(data.oreTagFilter(), data.skipVanillaStone(), List.of());
                        }
                    }
                    case LOGISTICS -> {
                        if (insideRect(mx, my, bx, ry + 21, halfW, 16))
                            next = data.withLogisticsFilters(stepThreshold(data.minFoodThreshold()), data.minAmmoThreshold(), data.minTorchThreshold(), data.customRestockIds());
                        else if (insideRect(mx, my, bx + halfW + 4, ry + 21, halfW, 16))
                            next = data.withLogisticsFilters(data.minFoodThreshold(), stepThreshold(data.minAmmoThreshold()), data.minTorchThreshold(), data.customRestockIds());
                        else if (insideRect(mx, my, bx, ry + 41, halfW, 16))
                            next = data.withLogisticsFilters(data.minFoodThreshold(), data.minAmmoThreshold(), stepThreshold(data.minTorchThreshold()), data.customRestockIds());
                        else if (insideRect(mx, my, bx + halfW + 4, ry + 41, halfW, 16) && this.minecraft != null && this.minecraft.player != null) {
                            ItemStack off = this.minecraft.player.getOffhandItem();
                            if (!off.isEmpty()) {
                                String id = BuiltInRegistries.ITEM.getKey(off.getItem()).toString();
                                List<String> list = new ArrayList<>(data.customRestockIds());
                                if (!list.contains(id) && list.size() < 4) list.add(id);
                                next = data.withLogisticsFilters(data.minFoodThreshold(), data.minAmmoThreshold(), data.minTorchThreshold(), list);
                            } else if (!data.customRestockIds().isEmpty()) {
                                next = data.withLogisticsFilters(data.minFoodThreshold(), data.minAmmoThreshold(), data.minTorchThreshold(), List.of());
                            }
                        }
                    }
                    case MEDIC -> {
                        if (insideRect(mx, my, bx, ry + 21, bw, 16)) {
                            int nextHp = data.medicHpPercent() >= 75 ? 25 : data.medicHpPercent() + 5;
                            next = data.withMedicFilters(nextHp, data.medicSelfOnly());
                        } else if (insideRect(mx, my, bx, ry + 41, bw, 16)) {
                            next = data.withMedicFilters(data.medicHpPercent(), !data.medicSelfOnly());
                        }
                    }
                }

                if (insideRect(mx, my, bx, ry + 100, halfW, 16)) {
                    int nextPct = data.returnToChargePercent() >= 40 ? 10 : data.returnToChargePercent() + 5;
                    next = (next != null ? next : data).withPowerRules(nextPct, data.idleSleepMode());
                } else if (insideRect(mx, my, bx + halfW + 4, ry + 100, halfW, 16)) {
                    next = (next != null ? next : data).withPowerRules(data.returnToChargePercent(), !data.idleSleepMode());
                }

                if (next != null) {
                    ClientPacketDistributor.sendToServer(new MindChipWorkbenchPayload(MindChipWorkbenchPayload.ACTION_UPDATE_RULES, next));
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private static int stepThreshold(int cur) {
        if (cur < 16) return 16;
        if (cur < 32) return 32;
        if (cur < 64) return 64;
        return 8;
    }

    private boolean insideRect(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
