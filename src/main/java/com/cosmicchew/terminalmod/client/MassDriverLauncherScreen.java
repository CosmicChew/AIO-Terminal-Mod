package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.block.entity.MassDriverLauncherBlockEntity;
import com.cosmicchew.terminalmod.menu.MassDriverLauncherMenu;
import com.cosmicchew.terminalmod.network.MassDriverLauncherActionPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.Locale;

public class MassDriverLauncherScreen extends AbstractContainerScreen<MassDriverLauncherMenu> {
    private Button modeBtn;

    public MassDriverLauncherScreen(MassDriverLauncherMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 186, 202);
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;
        int x = this.leftPos, y = this.topPos;

        this.addRenderableWidget(Button.builder(Component.literal("Launch"), b ->
                ClientPacketDistributor.sendToServer(new MassDriverLauncherActionPayload(
                        this.menu.getPos(), MassDriverLauncherActionPayload.ACTION_LAUNCH))
        ).bounds(x + 36, y + 26, 52, 16).build());

        this.modeBtn = Button.builder(Component.literal("Manual"), b ->
                ClientPacketDistributor.sendToServer(new MassDriverLauncherActionPayload(
                        this.menu.getPos(), MassDriverLauncherActionPayload.ACTION_CYCLE_MODE))
        ).bounds(x + 92, y + 26, 82, 16).build();
        this.addRenderableWidget(this.modeBtn);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos, y = this.topPos;
        graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF141923);
        drawOutline(graphics, x, y, this.imageWidth, this.imageHeight, 0xFF2D384B);
        graphics.fill(x + 2, y + 2, x + this.imageWidth - 2, y + 4, 0xFF00E5FF);

        int energy = this.menu.getData().get(0);
        int fluid = this.menu.getData().get(1);
        int mode = this.menu.getData().get(2);
        boolean linked = this.menu.getData().get(3) != 0;
        int tx = this.menu.getData().get(4), ty = this.menu.getData().get(5), tz = this.menu.getData().get(6);
        int cost = this.menu.getData().get(7);

        if (this.modeBtn != null) {
            this.modeBtn.setMessage(Component.literal(switch (mode) {
                case MassDriverLauncherBlockEntity.MODE_AUTO_FULL -> "Auto: Full";
                case MassDriverLauncherBlockEntity.MODE_REDSTONE -> "Auto: Redstone";
                default -> "Manual";
            }));
        }

        // FE Gauge at top right
        int bx = x + 98, by = y + 8, bw = 76, bh = 7;
        drawOutline(graphics, bx - 1, by - 1, bw + 2, bh + 2, 0xFF2A3548);
        graphics.fill(bx, by, bx + bw, by + bh, 0xFF0A0D12);
        int eFill = Math.round(bw * Mth.clamp((float) energy / (float) MassDriverLauncherBlockEntity.MAX_ENERGY, 0.0F, 1.0F));
        if (eFill > 0) graphics.fill(bx, by, bx + eFill, by + bh, 0xFF00E5FF);

        String targetText = linked
                ? String.format(Locale.US, "Target (%d,%d,%d) | Cost: %,d FE | Fluid: %,d mB", tx, ty, tz, cost, fluid)
                : "Not Linked — Shift-RClick Catcher then Launcher w/ Pod";
        graphics.text(this.font, targetText, x + 12, y + 109, linked ? 0xFF4ADE80 : 0xFFFACC15, false);

        for (int i = 0; i < this.menu.slots.size(); i++) {
            Slot s = this.menu.slots.get(i);
            int sx = x + s.x - 1, sy = y + s.y - 1;
            graphics.fill(sx, sy, sx + 18, sy + 18, 0xFF0E121A);
            drawOutline(graphics, sx, sy, 18, 18, i == 0 ? 0xFF00E5FF : 0xFF2A3548);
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
