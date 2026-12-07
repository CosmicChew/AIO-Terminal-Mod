package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.block.entity.DirectionalCoreDrillBlockEntity;
import com.cosmicchew.terminalmod.menu.DirectionalCoreDrillMenu;
import com.cosmicchew.terminalmod.network.DirectionalCoreDrillActionPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.Locale;

public class DirectionalCoreDrillScreen extends AbstractContainerScreen<DirectionalCoreDrillMenu> {
    private Button toggleBtn;

    public DirectionalCoreDrillScreen(DirectionalCoreDrillMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 186, 204);
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;
        int x = this.leftPos, y = this.topPos;

        this.toggleBtn = Button.builder(Component.literal("Start Drill"), b ->
                ClientPacketDistributor.sendToServer(new DirectionalCoreDrillActionPayload(
                        this.menu.getPos(), DirectionalCoreDrillActionPayload.ACTION_TOGGLE, 0, 0, 0))
        ).bounds(x + 12, y + 22, 66, 15).build();
        this.addRenderableWidget(this.toggleBtn);

        this.addRenderableWidget(Button.builder(Component.literal("Link Thumper"), b ->
                ClientPacketDistributor.sendToServer(new DirectionalCoreDrillActionPayload(
                        this.menu.getPos(), DirectionalCoreDrillActionPayload.ACTION_LINK_THUMPER, 0, 0, 0))
        ).bounds(x + 82, y + 22, 92, 15).build());

        // Manual target offset +/- buttons (X, Y, Z)
        this.addRenderableWidget(Button.builder(Component.literal("-X"), b -> sendOffset(-1, 0, 0)).bounds(x + 12, y + 76, 20, 13).build());
        this.addRenderableWidget(Button.builder(Component.literal("+X"), b -> sendOffset(1, 0, 0)).bounds(x + 34, y + 76, 20, 13).build());
        this.addRenderableWidget(Button.builder(Component.literal("-Y"), b -> sendOffset(0, -1, 0)).bounds(x + 58, y + 76, 20, 13).build());
        this.addRenderableWidget(Button.builder(Component.literal("+Y"), b -> sendOffset(0, 1, 0)).bounds(x + 80, y + 76, 20, 13).build());
        this.addRenderableWidget(Button.builder(Component.literal("-Z"), b -> sendOffset(0, 0, -1)).bounds(x + 12, y + 92, 20, 13).build());
        this.addRenderableWidget(Button.builder(Component.literal("+Z"), b -> sendOffset(0, 0, 1)).bounds(x + 34, y + 92, 20, 13).build());
    }

    private void sendOffset(int dx, int dy, int dz) {
        ClientPacketDistributor.sendToServer(new DirectionalCoreDrillActionPayload(
                this.menu.getPos(), DirectionalCoreDrillActionPayload.ACTION_OFFSET, dx, dy, dz));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos, y = this.topPos;
        graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF141923);
        drawOutline(graphics, x, y, this.imageWidth, this.imageHeight, 0xFF2D384B);
        graphics.fill(x + 2, y + 2, x + this.imageWidth - 2, y + 4, 0xFF00E5FF);

        int energy = this.menu.getData().get(0);
        int fluid = this.menu.getData().get(1);
        boolean active = this.menu.getData().get(2) != 0;
        int tx = this.menu.getData().get(3);
        int ty = this.menu.getData().get(4);
        int tz = this.menu.getData().get(5);

        if (this.toggleBtn != null) {
            this.toggleBtn.setMessage(Component.literal(active ? "Stop Drill" : "Start Drill"));
        }

        // FE Gauge
        int bx = x + 12, by = y + 44, bw = 92, bh = 7;
        drawOutline(graphics, bx - 1, by - 1, bw + 2, bh + 2, 0xFF2A3548);
        graphics.fill(bx, by, bx + bw, by + bh, 0xFF0A0D12);
        int eFill = Math.round(bw * Mth.clamp((float) energy / (float) DirectionalCoreDrillBlockEntity.MAX_ENERGY, 0.0F, 1.0F));
        if (eFill > 0) graphics.fill(bx, by, bx + eFill, by + bh, 0xFF00E5FF);

        // Fluid Gauge (Water / Lubricant)
        int fx = x + 12, fy = y + 56, fw = 92, fh = 7;
        drawOutline(graphics, fx - 1, fy - 1, fw + 2, fh + 2, 0xFF2A3548);
        graphics.fill(fx, fy, fx + fw, fy + fh, 0xFF0A0D12);
        int fFill = Math.round(fw * Mth.clamp((float) fluid / (float) DirectionalCoreDrillBlockEntity.MAX_FLUID, 0.0F, 1.0F));
        if (fFill > 0) graphics.fill(fx, fy, fx + fFill, fy + fh, 0xFF38BDF8);

        graphics.text(this.font, String.format(Locale.US, "Target: %d, %d, %d", tx, ty, tz), x + 12, y + 66, 0xFFE2E8F0, false);

        for (Slot s : this.menu.slots) {
            int sx = x + s.x - 1, sy = y + s.y - 1;
            graphics.fill(sx, sy, sx + 18, sy + 18, 0xFF0E121A);
            drawOutline(graphics, sx, sy, 18, 18, 0xFF2A3548);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(this.font, this.title, 12, 8, 0xFF00E5FF, false);
    }

    private static void drawOutline(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y + 1, x + 1, y + h - 1, c);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, c);
    }
}
