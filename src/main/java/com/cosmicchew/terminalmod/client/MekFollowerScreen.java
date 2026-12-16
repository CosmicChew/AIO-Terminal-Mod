package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.entity.MekFollowerEntity;
import com.cosmicchew.terminalmod.item.MekFollowerCommandMode;
import com.cosmicchew.terminalmod.item.MindChipData;
import com.cosmicchew.terminalmod.item.MindChipItem;
import com.cosmicchew.terminalmod.item.MindChipType;
import com.cosmicchew.terminalmod.menu.MekFollowerMenu;
import com.cosmicchew.terminalmod.network.MekFollowerActionPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.Locale;

/**
 * Follower Management GUI for {@link MekFollowerEntity}:
 * 3D entity preview, FE bar, Mind-Chip & Power Cell slots, armor/hand slots, 18-slot cargo pack,
 * command mode buttons (Follow / Hold / Guard / Charge), PvP Guard toggle, and Terminal link status.
 */
public class MekFollowerScreen extends AbstractContainerScreen<MekFollowerMenu> {
    private final Button[] modeButtons = new Button[4];
    private Button pvpGuardBtn;

    public MekFollowerScreen(MekFollowerMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title, 240, 208);
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;

        String[] shortLabels = {"Follow", "Hold", "Guard", "Charge"};
        int[] widths = {33, 25, 31, 35};
        int curX = this.leftPos + 104;
        for (int i = 0; i < 4; i++) {
            final int modeIdx = i;
            modeButtons[i] = Button.builder(Component.literal(shortLabels[i]), b ->
                    ClientPacketDistributor.sendToServer(new MekFollowerActionPayload(
                            this.menu.getEntityId(), MekFollowerActionPayload.ACTION_SET_MODE, modeIdx))
            ).bounds(curX, this.topPos + 82, widths[i], 14).build();
            this.addRenderableWidget(modeButtons[i]);
            curX += widths[i] + 2;
        }

        this.pvpGuardBtn = Button.builder(Component.literal("PvP: OFF"), b ->
                ClientPacketDistributor.sendToServer(new MekFollowerActionPayload(
                        this.menu.getEntityId(), MekFollowerActionPayload.ACTION_TOGGLE_PVP_GUARD, 0))
        ).bounds(this.leftPos + 180, this.topPos + 8, 52, 14).build();
        this.addRenderableWidget(this.pvpGuardBtn);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos, y = this.topPos;
        graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF141923);
        drawOutline(graphics, x, y, this.imageWidth, this.imageHeight, 0xFF2D384B);

        int energy = this.menu.getData().get(0);
        int maxE = Math.max(1, this.menu.getData().get(1));
        int status = this.menu.getData().get(2);
        int cmdMode = this.menu.getData().get(3);
        int chipOrd = this.menu.getData().get(4);
        boolean pvp = this.menu.getData().get(5) == 1;
        boolean termLinked = this.menu.getData().get(6) == 1;

        MindChipType chip = MindChipType.byIndex(chipOrd);
        int accent = chip != null ? chip.getGuiColor() : 0xFF00E5FF;
        graphics.fill(x + 2, y + 2, x + this.imageWidth - 2, y + 4, accent);

        // 3D Entity Preview Box
        int px = x + 28, py = y + 26, pw = 48, ph = 70;
        graphics.fill(px, py, px + pw, py + ph, 0xFF0A0E14);
        drawOutline(graphics, px, py, pw, ph, 0xFF2A3548);
        if (this.minecraft != null && this.minecraft.level != null
                && this.minecraft.level.getEntity(this.menu.getEntityId()) instanceof LivingEntity living) {
            InventoryScreen.extractEntityInInventoryFollowsMouse(
                    graphics, px, py, px + pw, py + ph, 26, 0.06F, mouseX, mouseY, living
            );
        }

        // Update buttons (Follow/Guard/Charge require a 100% scanned Mind-Chip; Hold stays active)
        boolean chipReady = isMindChipCompleted();
        for (int i = 0; i < 4; i++) {
            if (modeButtons[i] != null) {
                boolean isHold = (i == MekFollowerCommandMode.HOLD.getIndex());
                modeButtons[i].active = (isHold || chipReady) && (i != cmdMode);
                if (!isHold && !chipReady && modeButtons[i].isHovered()) {
                    graphics.setComponentTooltipForNextFrame(
                            this.font,
                            java.util.List.of(Component.translatable("tooltip.aioterminalmod.mek_follower.requires_full_chip")
                                    .withStyle(net.minecraft.ChatFormatting.RED)),
                            mouseX, mouseY
                    );
                }
            }
        }
        if (pvpGuardBtn != null) {
            pvpGuardBtn.setMessage(Component.literal(pvp ? "PvP: ON" : "PvP: OFF"));
        }

        // FE Bar, Status & Mind-Chip Scan Progress Readout
        int bx = x + 8, by = y + 98, bw = 224, bh = 5;
        drawOutline(graphics, bx - 1, by - 1, bw + 2, bh + 2, 0xFF2A3548);
        graphics.fill(bx, by, bx + bw, by + bh, 0xFF0A0D12);
        float ratio = Mth.clamp((float) energy / (float) maxE, 0.0F, 1.0F);
        int fill = Math.round(bw * ratio);
        if (fill > 0) graphics.fill(bx, by, bx + fill, by + bh, accent);

        String info = String.format(Locale.US, "%,d / %,d FE | %s | %s",
                energy, maxE, statusLabel(status), termLinked ? "Term: Linked" : "Term: None");
        if (this.font.width(info) > bw) {
            info = this.font.plainSubstrByWidth(info, bw - 8) + "...";
        }
        graphics.text(this.font, info, x + 8, y + 105, 0xFF93C5FD, false);

        // Mind-Chip Scan Progress Readout & Mini Progress Bar (y + 115..124)
        var chipStack = (MekFollowerEntity.SLOT_MIND_CHIP < this.menu.slots.size())
                ? this.menu.slots.get(MekFollowerEntity.SLOT_MIND_CHIP).getItem()
                : net.minecraft.world.item.ItemStack.EMPTY;
        boolean hasChip = !chipStack.isEmpty() && chipStack.getItem() instanceof MindChipItem;
        int scans = hasChip ? MindChipItem.getChipData(chipStack).knowledge() : 0;
        int maxScans = MindChipData.MAX_KNOWLEDGE;
        int scanPct = Mth.clamp(Math.round((scans * 100.0F) / maxScans), 0, 100);
        boolean fullChip = hasChip && scans >= maxScans;

        Component scanText;
        int scanColor;
        if (!hasChip) {
            scanText = Component.translatable("gui.aioterminalmod.mek_follower.chip_none");
            scanColor = 0xFFEF4444;
        } else if (!fullChip) {
            scanText = Component.translatable("gui.aioterminalmod.mek_follower.chip_scanning", scans, maxScans, scanPct);
            scanColor = 0xFFF59E0B;
        } else {
            scanText = Component.translatable("gui.aioterminalmod.mek_follower.chip_online", scans, maxScans);
            scanColor = 0xFF2ECC71;
        }
        String scanStr = scanText.getString();
        int barW = 58;
        int maxScanTextW = bw - barW - 6;
        if (this.font.width(scanStr) > maxScanTextW) {
            scanStr = this.font.plainSubstrByWidth(scanStr, Math.max(16, maxScanTextW - 8)) + "...";
        }
        graphics.text(this.font, scanStr, x + 8, y + 115, scanColor, false);

        int barX = x + 8 + bw - barW;
        int barY = y + 117;
        drawOutline(graphics, barX - 1, barY - 1, barW + 2, 7, 0xFF2A3548);
        graphics.fill(barX, barY, barX + barW, barY + 5, 0xFF0A0D12);
        int barFill = Math.round(barW * (scanPct / 100.0F));
        if (barFill > 0) {
            graphics.fill(barX, barY, barX + barFill, barY + 5, scanColor);
        }

        if (mouseX >= x + 8 && mouseX < x + 8 + bw && mouseY >= y + 114 && mouseY < y + 125) {
            graphics.setComponentTooltipForNextFrame(
                    this.font,
                    java.util.List.of(
                            Component.translatable("tooltip.aioterminalmod.mek_follower.chip_progress", scans, maxScans, scanPct)
                                    .withStyle(fullChip ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.GOLD),
                            Component.translatable(fullChip
                                            ? "tooltip.aioterminalmod.mek_follower.chip_unlocked"
                                            : "tooltip.aioterminalmod.mek_follower.chip_locked")
                                    .withStyle(fullChip ? net.minecraft.ChatFormatting.AQUA : net.minecraft.ChatFormatting.GRAY)
                    ),
                    mouseX, mouseY
            );
        }

        // Slot Frames
        for (int i = 0; i < this.menu.slots.size(); i++) {
            Slot s = this.menu.slots.get(i);
            int sx = x + s.x - 1, sy = y + s.y - 1;
            graphics.fill(sx, sy, sx + 18, sy + 18, 0xFF0E121A);
            int border = (i == MekFollowerEntity.SLOT_MIND_CHIP) ? accent
                    : (i == MekFollowerEntity.SLOT_POWER_CELL ? 0xFFF59E0B : 0xFF2A3548);
            drawOutline(graphics, sx, sy, 18, 18, border);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        MindChipType chip = MindChipType.byIndex(this.menu.getData().get(4));
        int accent = chip != null ? chip.getGuiColor() : 0xFF00E5FF;
        String chipLabel = chip != null ? ("[" + chip.getDisplayName() + "]") : "[No Mind-Chip]";
        String header = this.title.getString() + " " + chipLabel;
        if (this.font.width(header) > 168) {
            header = this.font.plainSubstrByWidth(header, 160) + "...";
        }
        graphics.text(this.font, header, 8, 8, accent, false);
    }

    private boolean isMindChipCompleted() {
        if (MekFollowerEntity.SLOT_MIND_CHIP >= this.menu.slots.size()) return false;
        var stack = this.menu.slots.get(MekFollowerEntity.SLOT_MIND_CHIP).getItem();
        if (stack.isEmpty() || !(stack.getItem() instanceof MindChipItem)) return false;
        return MindChipItem.getChipData(stack).knowledge() >= MindChipData.MAX_KNOWLEDGE;
    }

    private static String statusLabel(int status) {
        return switch (status) {
            case MekFollowerEntity.STATUS_ACTIVE -> "Active";
            case MekFollowerEntity.STATUS_FOLLOWING -> "Moving";
            case MekFollowerEntity.STATUS_LOW_BATTERY -> "LOW BATTERY - CHARGING";
            case MekFollowerEntity.STATUS_CHARGING -> "Charging";
            case MekFollowerEntity.STATUS_DISABLED -> "DISABLED - REBOOT REQUIRED";
            case MekFollowerEntity.STATUS_NO_MIND_CHIP -> "No Mind-Chip";
            default -> "Idle";
        };
    }

    private static void drawOutline(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y + 1, x + 1, y + h - 1, c);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, c);
    }
}
