package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.block.entity.HolographicProjectorPylonBlockEntity;
import com.cosmicchew.terminalmod.menu.HolographicProjectorPylonMenu;
import com.cosmicchew.terminalmod.network.HolographicProjectorPylonActionPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HolographicProjectorPylonScreen extends AbstractContainerScreen<HolographicProjectorPylonMenu> {
    private Button activeBtn;
    private Button modeBtn;
    private Button rangeMinusBtn;
    private Button rangePlusBtn;

    private Button rotateBtn;
    private Button broadcastBtn;
    private final List<Button> blueprintButtons = new ArrayList<>();

    public HolographicProjectorPylonScreen(HolographicProjectorPylonMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 186, 196);
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;
        int x = this.leftPos, y = this.topPos;
        this.blueprintButtons.clear();

        // Top row: Active + Mode (to the right of Blueprint Slot at x+12, y+24)
        this.activeBtn = Button.builder(Component.literal("ON"), b -> send(HolographicProjectorPylonActionPayload.ACTION_TOGGLE_ACTIVE))
                .bounds(x + 34, y + 24, 38, 16).build();
        this.addRenderableWidget(this.activeBtn);

        this.modeBtn = Button.builder(Component.literal("Player Decoy"), b -> send(HolographicProjectorPylonActionPayload.ACTION_TOGGLE_MODE))
                .bounds(x + 76, y + 24, 98, 16).build();
        this.addRenderableWidget(this.modeBtn);

        // Decoy range controls
        this.rangeMinusBtn = Button.builder(Component.literal("-"), b -> send(HolographicProjectorPylonActionPayload.ACTION_RANGE_MINUS))
                .bounds(x + 12, y + 46, 20, 16).build();
        this.addRenderableWidget(this.rangeMinusBtn);
        this.rangePlusBtn = Button.builder(Component.literal("+"), b -> send(HolographicProjectorPylonActionPayload.ACTION_RANGE_PLUS))
                .bounds(x + 154, y + 46, 20, 16).build();
        this.addRenderableWidget(this.rangePlusBtn);

        // Blueprint Hologram Mode controls: Rotation + Broadcast + X/Y/Z Offset nudges
        this.rotateBtn = Button.builder(Component.literal("Rot: 0°"), b -> send(HolographicProjectorPylonActionPayload.ACTION_ROTATE_BP))
                .bounds(x + 12, y + 45, 62, 15).build();
        this.addRenderableWidget(this.rotateBtn);
        this.blueprintButtons.add(this.rotateBtn);

        this.broadcastBtn = Button.builder(Component.literal("Robots: ON"), b -> send(HolographicProjectorPylonActionPayload.ACTION_TOGGLE_BROADCAST))
                .bounds(x + 78, y + 45, 96, 15).build();
        this.addRenderableWidget(this.broadcastBtn);
        this.blueprintButtons.add(this.broadcastBtn);

        // Offset X / Y / Z compact nudges (y+64)
        addNudgePair(x + 12, y + 64, HolographicProjectorPylonActionPayload.ACTION_OFFSET_X_MINUS, HolographicProjectorPylonActionPayload.ACTION_OFFSET_X_PLUS);
        addNudgePair(x + 68, y + 64, HolographicProjectorPylonActionPayload.ACTION_OFFSET_Y_MINUS, HolographicProjectorPylonActionPayload.ACTION_OFFSET_Y_PLUS);
        addNudgePair(x + 124, y + 64, HolographicProjectorPylonActionPayload.ACTION_OFFSET_Z_MINUS, HolographicProjectorPylonActionPayload.ACTION_OFFSET_Z_PLUS);
    }

    private void addNudgePair(int bx, int by, int actMinus, int actPlus) {
        Button m = Button.builder(Component.literal("-"), b -> send(actMinus)).bounds(bx, by, 14, 14).build();
        Button p = Button.builder(Component.literal("+"), b -> send(actPlus)).bounds(bx + 36, by, 14, 14).build();
        this.addRenderableWidget(m);
        this.addRenderableWidget(p);
        this.blueprintButtons.add(m);
        this.blueprintButtons.add(p);
    }

    private void send(int action) {
        ClientPacketDistributor.sendToServer(new HolographicProjectorPylonActionPayload(this.menu.getPos(), action));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos, y = this.topPos;
        graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF141923);
        drawOutline(graphics, x, y, this.imageWidth, this.imageHeight, 0xFF2D384B);
        graphics.fill(x + 2, y + 2, x + this.imageWidth - 2, y + 4, 0xFF00E5FF);

        int energy = this.menu.getData().get(0);
        boolean active = this.menu.getData().get(1) != 0;
        int mode = this.menu.getData().get(2);
        int range = this.menu.getData().get(3);
        int rot = this.menu.getData().get(4) & 3;
        int ox = this.menu.getData().get(5);
        int oy = this.menu.getData().get(6);
        int oz = this.menu.getData().get(7);
        boolean broadcast = this.menu.getData().get(8) != 0;

        boolean bpMode = (mode == HolographicProjectorPylonBlockEntity.MODE_BLUEPRINT);
        this.rangeMinusBtn.visible = !bpMode;
        this.rangePlusBtn.visible = !bpMode;
        for (Button b : this.blueprintButtons) b.visible = bpMode;

        if (this.activeBtn != null) this.activeBtn.setMessage(Component.literal(active ? "ON" : "OFF"));
        if (this.modeBtn != null) {
            this.modeBtn.setMessage(Component.literal(switch (mode) {
                case HolographicProjectorPylonBlockEntity.MODE_TURRET -> "Decoy Turret";
                case HolographicProjectorPylonBlockEntity.MODE_BLUEPRINT -> "Blueprint Holo";
                default -> "Player Decoy";
            }));
        }

        if (bpMode) {
            this.rotateBtn.setMessage(Component.literal("Rot: " + (rot * 90) + "°"));
            this.broadcastBtn.setMessage(Component.literal("Robots: " + (broadcast ? "ON" : "OFF")));
            graphics.centeredText(this.font, "X" + ox, x + 37, y + 67, 0xFF7DD3FC);
            graphics.centeredText(this.font, "Y" + oy, x + 93, y + 67, 0xFF7DD3FC);
            graphics.centeredText(this.font, "Z" + oz, x + 149, y + 67, 0xFF7DD3FC);
        } else {
            graphics.centeredText(this.font, "Projection Range: " + range + "m", x + 93, y + 50, 0xFF7DD3FC);
        }

        int bx = x + 12, by = y + 86, bw = 162, bh = 8;
        drawOutline(graphics, bx - 1, by - 1, bw + 2, bh + 2, 0xFF2A3548);
        graphics.fill(bx, by, bx + bw, by + bh, 0xFF0A0D12);
        int eFill = Math.round(bw * Mth.clamp((float) energy / (float) HolographicProjectorPylonBlockEntity.MAX_ENERGY, 0.0F, 1.0F));
        if (eFill > 0) graphics.fill(bx, by, bx + eFill, by + bh, 0xFF00E5FF);
        graphics.centeredText(this.font, String.format(Locale.US, "%,d / %,d FE", energy, HolographicProjectorPylonBlockEntity.MAX_ENERGY),
                x + 93, y + 97, 0xFFE2E8F0);
        graphics.centeredText(this.font, bpMode ? "1:1 Blueprint Projection (150 FE/t)" : "Taunts hostiles in 24m (150 FE/t)",
                x + 93, y + 106, 0xFF94A3B8);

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
