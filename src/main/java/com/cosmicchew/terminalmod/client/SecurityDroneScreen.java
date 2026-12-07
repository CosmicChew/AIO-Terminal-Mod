package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.cosmicchew.terminalmod.item.RobotPowerCellTier;
import com.cosmicchew.terminalmod.menu.SecurityDroneMenu;
import com.cosmicchew.terminalmod.network.SecurityDroneActionPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.Locale;

public class SecurityDroneScreen extends AbstractContainerScreen<SecurityDroneMenu> {
    private Button modeBtn;

    public SecurityDroneScreen(SecurityDroneMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 186, 174);
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;
        this.modeBtn = Button.builder(Component.literal("Sentry + Repair"), b ->
                ClientPacketDistributor.sendToServer(new SecurityDroneActionPayload(
                        this.menu.getEntityId(), SecurityDroneActionPayload.ACTION_CYCLE_MODE))
        ).bounds(this.leftPos + 36, this.topPos + 26, 138, 16).build();
        this.addRenderableWidget(this.modeBtn);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos, y = this.topPos;
        graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF141923);
        drawOutline(graphics, x, y, this.imageWidth, this.imageHeight, 0xFF2D384B);
        graphics.fill(x + 2, y + 2, x + this.imageWidth - 2, y + 4, 0xFF00E5FF);

        int energy = this.menu.getData().get(0);
        int maxE = this.menu.getData().get(1);
        int tierIdx = this.menu.getData().get(2);
        int status = this.menu.getData().get(3);
        int mode = this.menu.getData().get(4);
        int repairCount = this.menu.getData().get(5);

        if (this.modeBtn != null) {
            this.modeBtn.setMessage(Component.literal(switch (mode) {
                case AioSecurityDroneEntity.MODE_SENTRY_ONLY -> "Mode: Sentry Only";
                case AioSecurityDroneEntity.MODE_REPAIR_ONLY -> "Mode: Repair Only";
                default -> "Mode: Sentry + Repair";
            }));
        }

        RobotPowerCellTier tier = tierIdx >= 0 ? RobotPowerCellTier.byIndex(tierIdx) : null;
        int bx = x + 12, by = y + 52, bw = 162, bh = 8;
        drawOutline(graphics, bx - 1, by - 1, bw + 2, bh + 2, 0xFF2A3548);
        graphics.fill(bx, by, bx + bw, by + bh, 0xFF0A0D12);
        float ratio = maxE > 0 ? Mth.clamp((float) energy / (float) maxE, 0.0F, 1.0F) : 0.0F;
        int eFill = Math.round(bw * ratio);
        if (eFill > 0) graphics.fill(bx, by, bx + eFill, by + bh, tier != null ? tier.getAccentColor() : 0xFF00E5FF);

        String cellInfo = tier != null
                ? String.format(Locale.US, "%s | %,d / %,d FE | Repairs: %d", tier.getShortLabel(), energy, maxE, repairCount)
                : "No Power Cell — Insert Cell";
        graphics.text(this.font, cellInfo, x + 12, y + 64, tier != null ? 0xFF7DD3FC : 0xFFF87171, false);
        graphics.text(this.font, "Status: " + statusLabel(status), x + 12, y + 76, 0xFFE2E8F0, false);

        for (int i = 0; i < this.menu.slots.size(); i++) {
            Slot s = this.menu.slots.get(i);
            int sx = x + s.x - 1, sy = y + s.y - 1;
            graphics.fill(sx, sy, sx + 18, sy + 18, 0xFF0E121A);
            drawOutline(graphics, sx, sy, 18, 18, i == 0 ? 0xFF00E5FF : 0xFF2A3548);
        }
    }

    private static String statusLabel(int status) {
        return switch (status) {
            case AioSecurityDroneEntity.STATUS_PATROL -> "Patrolling Perimeter";
            case AioSecurityDroneEntity.STATUS_COMBAT -> "Engaging Hostile";
            case AioSecurityDroneEntity.STATUS_REPAIRING -> "Welding Structural Damage";
            case AioSecurityDroneEntity.STATUS_LOW_BATTERY -> "Low Battery — Returning to Pad";
            case AioSecurityDroneEntity.STATUS_CHARGING -> "Charging on Pad";
            case AioSecurityDroneEntity.STATUS_DEPLETED -> "Depleted (0 FE)";
            case AioSecurityDroneEntity.STATUS_NO_POWER_CELL -> "No Power Cell";
            default -> "Idle";
        };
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
