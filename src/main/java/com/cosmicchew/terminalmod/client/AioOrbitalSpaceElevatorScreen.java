package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.block.entity.AioSpaceElevatorControllerBlockEntity;
import com.cosmicchew.terminalmod.menu.AioSpaceElevatorMenu;
import com.cosmicchew.terminalmod.network.AioSpaceElevatorActionPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.List;
import java.util.Locale;

public class AioOrbitalSpaceElevatorScreen extends AbstractContainerScreen<AioSpaceElevatorMenu> {
    private int activeTab = 0; // 0 = Project Assembly, 1 = Orbital Missions
    private Button launchBtn;
    private Button m1Btn, m2Btn, m3Btn;

    public AioOrbitalSpaceElevatorScreen(AioSpaceElevatorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 186, 210);
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;

        this.addRenderableWidget(Button.builder(Component.literal("Assembly"), b -> {
            activeTab = 0;
            updateTabVisibility();
        }).bounds(this.leftPos + 12, this.topPos + 16, 78, 12).build());

        this.addRenderableWidget(Button.builder(Component.literal("Missions"), b -> {
            activeTab = 1;
            updateTabVisibility();
        }).bounds(this.leftPos + 96, this.topPos + 16, 78, 12).build());

        this.launchBtn = Button.builder(Component.literal("Launch Phase"), b ->
                ClientPacketDistributor.sendToServer(new AioSpaceElevatorActionPayload(
                        this.menu.getPos(), AioSpaceElevatorActionPayload.ACTION_LAUNCH_PHASE))
        ).bounds(this.leftPos + 36, this.topPos + 30, 138, 14).build();
        this.addRenderableWidget(this.launchBtn);

        this.m1Btn = Button.builder(Component.literal("Lunar Harvest (500k FE)"), b ->
                ClientPacketDistributor.sendToServer(new AioSpaceElevatorActionPayload(
                        this.menu.getPos(), AioSpaceElevatorActionPayload.ACTION_MISSION_1))
        ).bounds(this.leftPos + 12, this.topPos + 64, 162, 16).build();
        this.addRenderableWidget(this.m1Btn);

        this.m2Btn = Button.builder(Component.literal("Asteroid Mine (1.5M FE)"), b ->
                ClientPacketDistributor.sendToServer(new AioSpaceElevatorActionPayload(
                        this.menu.getPos(), AioSpaceElevatorActionPayload.ACTION_MISSION_2))
        ).bounds(this.leftPos + 12, this.topPos + 84, 162, 16).build();
        this.addRenderableWidget(this.m2Btn);

        this.m3Btn = Button.builder(Component.literal("Zero-G Synth (3.0M FE)"), b ->
                ClientPacketDistributor.sendToServer(new AioSpaceElevatorActionPayload(
                        this.menu.getPos(), AioSpaceElevatorActionPayload.ACTION_MISSION_3))
        ).bounds(this.leftPos + 12, this.topPos + 104, 162, 16).build();
        this.addRenderableWidget(this.m3Btn);

        updateTabVisibility();
    }

    private void updateTabVisibility() {
        if (launchBtn != null) launchBtn.visible = (activeTab == 0);
        if (m1Btn != null) m1Btn.visible = (activeTab == 1);
        if (m2Btn != null) m2Btn.visible = (activeTab == 1);
        if (m3Btn != null) m3Btn.visible = (activeTab == 1);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos, y = this.topPos;
        graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF141923);
        drawOutline(graphics, x, y, this.imageWidth, this.imageHeight, 0xFF2D384B);
        graphics.fill(x + 2, y + 2, x + this.imageWidth - 2, y + 4, 0xFF00E5FF);

        int energy = this.menu.getData().get(0);
        int coolant = this.menu.getData().get(1);
        int phase = this.menu.getData().get(2);
        int activeMission = this.menu.getData().get(9);
        int missionTicks = this.menu.getData().get(10);

        int bx = x + 12, by = y + 48, bw = 78, bh = 6;
        drawOutline(graphics, bx - 1, by - 1, bw + 2, bh + 2, 0xFF2A3548);
        graphics.fill(bx, by, bx + bw, by + bh, 0xFF0A0D12);
        int eFill = Math.round(bw * Mth.clamp((float) energy / (float) AioSpaceElevatorControllerBlockEntity.MAX_ENERGY, 0.0F, 1.0F));
        if (eFill > 0) graphics.fill(bx, by, bx + eFill, by + bh, 0xFF00E5FF);

        int cx = x + 96, cy = y + 48, cw = 78, ch = 6;
        drawOutline(graphics, cx - 1, cy - 1, cw + 2, ch + 2, 0xFF2A3548);
        graphics.fill(cx, cy, cx + cw, cy + ch, 0xFF0A0D12);
        int cFill = Math.round(cw * Mth.clamp((float) coolant / (float) AioSpaceElevatorControllerBlockEntity.MAX_COOLANT, 0.0F, 1.0F));
        if (cFill > 0) graphics.fill(cx, cy, cx + cFill, cy + ch, 0xFF38BDF8);

        graphics.text(this.font, String.format(Locale.US, "%,dM FE | %,d mB HW", energy / 1_000_000, coolant),
                x + 12, y + 56, 0xFF7DD3FC, false);

        if (activeTab == 0) {
            if (phase > 5) {
                if (this.launchBtn != null) this.launchBtn.setMessage(Component.literal("Orbital Station Complete"));
                graphics.centeredText(this.font, "All 5 Project Assembly Phases Complete!", x + 93, y + 86, 0xFF4ADE80);
            } else {
                if (this.launchBtn != null) this.launchBtn.setMessage(Component.literal("Launch Phase " + phase));
                List<AioSpaceElevatorControllerBlockEntity.PhaseRequirement> reqs = AioSpaceElevatorControllerBlockEntity.getRequirementsForPhase(phase);
                for (int i = 0; i < reqs.size(); i++) {
                    var req = reqs.get(i);
                    int deliv = this.menu.getData().get(3 + i);
                    String name = new net.minecraft.world.item.ItemStack(req.item().get()).getHoverName().getString().replace("AIO ", "");
                    if (name.length() > 18) name = name.substring(0, 17) + "…";
                    int color = deliv >= req.count() ? 0xFF4ADE80 : 0xFFE2E8F0;
                    graphics.text(this.font, String.format(Locale.US, "%s: %,d / %,d", name, deliv, req.count()),
                            x + 12, y + 69 + i * 13, color, false);
                }
            }
        } else {
            if (activeMission > 0) {
                String constText = "Shuttle Mission " + activeMission + " In Flight (" + (missionTicks / 20) + "s)";
                graphics.centeredText(this.font, constText, x + 93, y + 120, 0xFF7DD3FC);
            }
        }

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
