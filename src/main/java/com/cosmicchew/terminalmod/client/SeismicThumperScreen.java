package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.block.entity.SeismicThumperBlockEntity;
import com.cosmicchew.terminalmod.block.entity.SeismicVeinEntry;
import com.cosmicchew.terminalmod.menu.SeismicThumperMenu;
import com.cosmicchew.terminalmod.network.SeismicThumperActionPayload;
import com.cosmicchew.terminalmod.network.SeismicThumperSyncPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

public class SeismicThumperScreen extends AbstractContainerScreen<SeismicThumperMenu> {
    @Nullable
    private static SeismicThumperSyncPayload latestSync = null;

    public static void onSyncReceived(SeismicThumperSyncPayload payload) {
        latestSync = payload;
    }

    private Button toggleBtn;
    private int scrollOffset = 0;
    private int syncTick = 0;

    public SeismicThumperScreen(SeismicThumperMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 186, 212);
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;

        this.toggleBtn = Button.builder(Component.literal("Start Scan"), b ->
                ClientPacketDistributor.sendToServer(new SeismicThumperActionPayload(
                        this.menu.getPos(), SeismicThumperActionPayload.ACTION_TOGGLE, 0))
        ).bounds(this.leftPos + 10, this.topPos + 22, 86, 16).build();
        this.addRenderableWidget(this.toggleBtn);

        ClientPacketDistributor.sendToServer(new SeismicThumperActionPayload(
                this.menu.getPos(), SeismicThumperActionPayload.ACTION_SYNC, 0));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (++this.syncTick >= 10) {
            this.syncTick = 0;
            ClientPacketDistributor.sendToServer(new SeismicThumperActionPayload(
                    this.menu.getPos(), SeismicThumperActionPayload.ACTION_SYNC, 0));
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos;
        int y = this.topPos;

        graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF141923);
        drawOutline(graphics, x, y, this.imageWidth, this.imageHeight, 0xFF2D384B);
        graphics.fill(x + 2, y + 2, x + this.imageWidth - 2, y + 4, 0xFF00E5FF);

        SeismicThumperSyncPayload sync = (latestSync != null && latestSync.pos().equals(this.menu.getPos())) ? latestSync : null;
        int energy = sync != null ? sync.storedEnergy() : this.menu.getData().get(0);
        int progress = sync != null ? sync.scanProgress() : this.menu.getData().get(2);
        boolean active = sync != null ? sync.active() : (this.menu.getData().get(3) != 0);
        int selectedIdx = sync != null ? sync.selectedIndex() : this.menu.getData().get(4);

        if (this.toggleBtn != null) {
            this.toggleBtn.setMessage(Component.literal(active ? "Stop Scan" : "Start Scan"));
        }

        // FE Bar
        int bx = x + 102, by = y + 22, bw = 74, bh = 8;
        drawOutline(graphics, bx - 1, by - 1, bw + 2, bh + 2, 0xFF2A3548);
        graphics.fill(bx, by, bx + bw, by + bh, 0xFF0A0D12);
        int eFill = Math.round(bw * Math.clamp((float) energy / (float) SeismicThumperBlockEntity.MAX_ENERGY, 0.0F, 1.0F));
        if (eFill > 0) graphics.fill(bx, by, bx + eFill, by + bh, 0xFF00E5FF);
        graphics.text(this.font, String.format(Locale.US, "%,d FE", energy), bx, y + 32, 0xFF7DD3FC, false);

        // Scan Progress Bar
        int px = x + 10, py = y + 44, pw = 166, ph = 8;
        drawOutline(graphics, px - 1, py - 1, pw + 2, ph + 2, 0xFF2A3548);
        graphics.fill(px, py, px + pw, py + ph, 0xFF0A0D12);
        float pRatio = Math.clamp((float) progress / (float) SeismicThumperBlockEntity.SCAN_DURATION_TICKS, 0.0F, 1.0F);
        int pFill = Math.round(pw * pRatio);
        if (pFill > 0) graphics.fill(px, py, px + pFill, py + ph, 0xFFF59E0B);
        graphics.text(this.font, "Scan: " + Math.round(pRatio * 100.0F) + "% (" + (progress / 20) + "s / 30s)",
                x + 10, y + 54, 0xFFE2E8F0, false);

        // Vein List Box (x + 10, y + 66, 166 x 58)
        graphics.fill(x + 10, y + 66, x + 176, y + 124, 0xFF0D1118);
        drawOutline(graphics, x + 10, y + 66, 166, 58, 0xFF253042);

        List<SeismicVeinEntry> veins = sync != null ? sync.veins() : List.of();
        if (veins.isEmpty()) {
            graphics.centeredText(this.font, "No subsurface targets scanned", x + 93, y + 91, 0xFF64748B);
        } else {
            int maxRows = 4;
            this.scrollOffset = Mth.clamp(this.scrollOffset, 0, Math.max(0, veins.size() - maxRows));
            for (int r = 0; r < maxRows && (r + scrollOffset) < veins.size(); r++) {
                int idx = r + scrollOffset;
                SeismicVeinEntry v = veins.get(idx);
                int ry = y + 69 + r * 13;
                if (idx == selectedIdx) {
                    graphics.fill(x + 12, ry - 1, x + 174, ry + 11, 0xFF1E3A5F);
                }
                String tag = v.type() == SeismicVeinEntry.TYPE_OIL ? "[OIL]" : "[ORE]";
                int color = v.type() == SeismicVeinEntry.TYPE_OIL ? 0xFFF59E0B : 0xFF38BDF8;
                String text = String.format("%s (%d,%d,%d) x%d", tag, v.pos().getX(), v.pos().getY(), v.pos().getZ(), v.count());
                graphics.text(this.font, text, x + 14, ry + 1, color, false);
            }
        }

        // Player inventory slots
        for (Slot s : this.menu.slots) {
            int sx = x + s.x - 1;
            int sy = y + s.y - 1;
            graphics.fill(sx, sy, sx + 18, sy + 18, 0xFF0E121A);
            drawOutline(graphics, sx, sy, 18, 18, 0xFF2A3548);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(this.font, this.title, 10, 8, 0xFF00E5FF, false);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        this.scrollOffset = Math.max(0, this.scrollOffset + (scrollY < 0 ? 1 : -1));
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            SeismicThumperSyncPayload sync = (latestSync != null && latestSync.pos().equals(this.menu.getPos())) ? latestSync : null;
            List<SeismicVeinEntry> veins = sync != null ? sync.veins() : List.of();
            int x = this.leftPos, y = this.topPos;
            for (int r = 0; r < 4 && (r + scrollOffset) < veins.size(); r++) {
                int ry = y + 69 + r * 13;
                if (event.x() >= x + 12 && event.x() <= x + 174 && event.y() >= ry - 1 && event.y() <= ry + 11) {
                    ClientPacketDistributor.sendToServer(new SeismicThumperActionPayload(
                            this.menu.getPos(), SeismicThumperActionPayload.ACTION_SELECT_VEIN, r + scrollOffset));
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private static void drawOutline(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y + 1, x + 1, y + h - 1, c);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, c);
    }
}
