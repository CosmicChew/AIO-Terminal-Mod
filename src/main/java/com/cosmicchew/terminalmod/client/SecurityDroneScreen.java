package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.cosmicchew.terminalmod.item.RobotPowerCellTier;
import com.cosmicchew.terminalmod.menu.SecurityDroneMenu;
import com.cosmicchew.terminalmod.network.SecurityDroneActionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.Locale;

public class SecurityDroneScreen extends AbstractContainerScreen<SecurityDroneMenu> {
    private EditBox nameBox;
    private Button lockBtn;
    private Button modeBtn;
    private Button patrolBtn;
    private Button followBtn;
    private Button hoverBtn;
    private Button recallBtn;
    private Button sonarBtn;
    private Button alertsBtn;
    private Button pvpBtn;
    private Button wireframeBtn;
    private Button ghostBtn;
    private Button strictBtn;

    public SecurityDroneScreen(SecurityDroneMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 214, 268);
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;

        AioSecurityDroneEntity drone = getClientDrone();
        String initialName = drone != null && drone.hasCustomName() ? drone.getCustomName().getString() : "";

        this.lockBtn = Button.builder(Component.literal("OWNER"), b ->
                sendAction(SecurityDroneActionPayload.ACTION_CYCLE_ACCESS_LOCK, 0)
        ).bounds(this.leftPos + 144, this.topPos + 6, 58, 12).build();
        this.addRenderableWidget(this.lockBtn);

        this.nameBox = new EditBox(this.font, this.leftPos + 34, this.topPos + 22, 128, 14, Component.literal("Drone Name"));
        this.nameBox.setMaxLength(32);
        this.nameBox.setValue(initialName);
        this.nameBox.setHint(Component.literal("Custom Drone Name..."));
        this.addRenderableWidget(this.nameBox);

        this.addRenderableWidget(Button.builder(Component.literal("Set"), b ->
                ClientPacketDistributor.sendToServer(new SecurityDroneActionPayload(
                        this.menu.getEntityId(), SecurityDroneActionPayload.ACTION_RENAME, 0, this.nameBox.getValue()))
        ).bounds(this.leftPos + 166, this.topPos + 22, 36, 14).build());

        this.modeBtn = Button.builder(Component.literal("Sentry + Repair"), b ->
                sendAction(SecurityDroneActionPayload.ACTION_CYCLE_MODE, 0)
        ).bounds(this.leftPos + 34, this.topPos + 42, 146, 16).build();
        this.addRenderableWidget(this.modeBtn);

        // 4 Flight Duty Modes
        this.patrolBtn = Button.builder(Component.literal("Patrol"), b ->
                sendAction(SecurityDroneActionPayload.ACTION_SET_FLIGHT_MODE, AioSecurityDroneEntity.FLIGHT_PATROL)
        ).bounds(this.leftPos + 12, this.topPos + 100, 46, 15).build();
        this.followBtn = Button.builder(Component.literal("Follow"), b ->
                sendAction(SecurityDroneActionPayload.ACTION_SET_FLIGHT_MODE, AioSecurityDroneEntity.FLIGHT_FOLLOW)
        ).bounds(this.leftPos + 60, this.topPos + 100, 46, 15).build();
        this.hoverBtn = Button.builder(Component.literal("Hover"), b ->
                sendAction(SecurityDroneActionPayload.ACTION_SET_FLIGHT_MODE, AioSecurityDroneEntity.FLIGHT_HOVER)
        ).bounds(this.leftPos + 108, this.topPos + 100, 46, 15).build();
        this.recallBtn = Button.builder(Component.literal("Recall"), b ->
                sendAction(SecurityDroneActionPayload.ACTION_SET_FLIGHT_MODE, AioSecurityDroneEntity.FLIGHT_RETURN)
        ).bounds(this.leftPos + 156, this.topPos + 100, 46, 15).build();
        this.addRenderableWidget(this.patrolBtn);
        this.addRenderableWidget(this.followBtn);
        this.addRenderableWidget(this.hoverBtn);
        this.addRenderableWidget(this.recallBtn);

        // Radius & Altitude stepper buttons
        this.addRenderableWidget(Button.builder(Component.literal("-"), b ->
                sendAction(SecurityDroneActionPayload.ACTION_SET_PATROL_RADIUS, getPatrolRadiusVal() - 4)
        ).bounds(this.leftPos + 12, this.topPos + 119, 16, 14).build());
        this.addRenderableWidget(Button.builder(Component.literal("+"), b ->
                sendAction(SecurityDroneActionPayload.ACTION_SET_PATROL_RADIUS, getPatrolRadiusVal() + 4)
        ).bounds(this.leftPos + 88, this.topPos + 119, 16, 14).build());

        this.addRenderableWidget(Button.builder(Component.literal("-"), b ->
                sendAction(SecurityDroneActionPayload.ACTION_SET_HOVER_ALTITUDE, getHoverAltitudeVal() - 1)
        ).bounds(this.leftPos + 112, this.topPos + 119, 16, 14).build());
        this.addRenderableWidget(Button.builder(Component.literal("+"), b ->
                sendAction(SecurityDroneActionPayload.ACTION_SET_HOVER_ALTITUDE, getHoverAltitudeVal() + 1)
        ).bounds(this.leftPos + 186, this.topPos + 119, 16, 14).build());

        // Sensor & Alert Toggles
        this.sonarBtn = Button.builder(Component.literal("Sonar: ON"), b ->
                sendAction(SecurityDroneActionPayload.ACTION_TOGGLE_SONAR, 0)
        ).bounds(this.leftPos + 12, this.topPos + 138, 62, 15).build();
        this.alertsBtn = Button.builder(Component.literal("Alerts: ON"), b ->
                sendAction(SecurityDroneActionPayload.ACTION_TOGGLE_ALERTS, 0)
        ).bounds(this.leftPos + 76, this.topPos + 138, 66, 15).build();
        this.pvpBtn = Button.builder(Component.literal("PvP: OFF"), b ->
                sendAction(SecurityDroneActionPayload.ACTION_TOGGLE_PVP_ALERT, 0)
        ).bounds(this.leftPos + 144, this.topPos + 138, 58, 15).build();
        this.addRenderableWidget(this.sonarBtn);
        this.addRenderableWidget(this.alertsBtn);
        this.addRenderableWidget(this.pvpBtn);

        this.addRenderableWidget(Button.builder(Component.literal("Snapshot"), b ->
                sendAction(SecurityDroneActionPayload.ACTION_RECORD_SNAPSHOT, 0)
        ).bounds(this.leftPos + 12, this.topPos + 157, 68, 14).build());

        this.wireframeBtn = Button.builder(Component.literal("Zone: OFF"), b ->
                sendAction(SecurityDroneActionPayload.ACTION_TOGGLE_WIREFRAME, 0)
        ).bounds(this.leftPos + 82, this.topPos + 157, 58, 14).build();
        this.addRenderableWidget(this.wireframeBtn);

        this.ghostBtn = Button.builder(Component.literal("Ghost: ON"), b ->
                sendAction(SecurityDroneActionPayload.ACTION_TOGGLE_GHOST_PREVIEW, 0)
        ).bounds(this.leftPos + 142, this.topPos + 157, 60, 14).build();
        this.addRenderableWidget(this.ghostBtn);

        this.strictBtn = Button.builder(Component.literal("Strict: OFF"), b ->
                sendAction(SecurityDroneActionPayload.ACTION_TOGGLE_STRICT_OVERWRITE, 0)
        ).bounds(this.leftPos + 142, this.topPos + 172, 60, 12).build();
        this.addRenderableWidget(this.strictBtn);
    }

    private void sendAction(int action, int value) {
        ClientPacketDistributor.sendToServer(new SecurityDroneActionPayload(this.menu.getEntityId(), action, value));
    }

    private AioSecurityDroneEntity getClientDrone() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getEntity(this.menu.getEntityId()) instanceof AioSecurityDroneEntity d) {
            return d;
        }
        return null;
    }

    private int getPatrolRadiusVal() {
        AioSecurityDroneEntity d = getClientDrone();
        return d != null ? d.getPatrolRadius() : this.menu.getData().get(7);
    }

    private int getHoverAltitudeVal() {
        AioSecurityDroneEntity d = getClientDrone();
        return d != null ? d.getHoverAltitude() : this.menu.getData().get(8);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos, y = this.topPos;
        graphics.fill(x, y, x + this.imageWidth, y + this.imageHeight, 0xFF141923);
        drawOutline(graphics, x, y, this.imageWidth, this.imageHeight, 0xFF2D384B);
        graphics.fill(x + 2, y + 2, x + this.imageWidth - 2, y + 4, 0xFF00E5FF);

        AioSecurityDroneEntity drone = getClientDrone();
        int energy = drone != null ? drone.getEnergy() : this.menu.getData().get(0);
        int maxE = drone != null ? drone.getMaxEnergy() : this.menu.getData().get(1);
        int tierIdx = drone != null ? drone.getCellTierIndex() : this.menu.getData().get(2);
        int status = drone != null ? drone.getStatus() : this.menu.getData().get(3);
        int mode = drone != null ? drone.getMode() : this.menu.getData().get(4);
        int repairCount = this.menu.getData().get(5);
        int flightMode = drone != null ? drone.getFlightMode() : this.menu.getData().get(6);
        int radius = drone != null ? drone.getPatrolRadius() : this.menu.getData().get(7);
        int altitude = drone != null ? drone.getHoverAltitude() : this.menu.getData().get(8);
        boolean sonar = drone != null ? drone.isSonarHighlight() : this.menu.getData().get(9) != 0;
        boolean alerts = drone != null ? drone.isAlertNotifications() : this.menu.getData().get(10) != 0;
        boolean pvp = drone != null ? drone.isPvpAlert() : this.menu.getData().get(11) != 0;
        int lock = drone != null ? drone.getAccessLock() : this.menu.getData().get(12);

        if (this.lockBtn != null) {
            this.lockBtn.setMessage(Component.literal(switch (lock) {
                case AioSecurityDroneEntity.ACCESS_TEAM_LOCKED -> "TEAM";
                case AioSecurityDroneEntity.ACCESS_PUBLIC -> "PUBLIC";
                default -> "OWNER";
            }));
        }

        if (this.modeBtn != null) {
            this.modeBtn.setMessage(Component.literal(switch (mode) {
                case AioSecurityDroneEntity.MODE_SENTRY_ONLY -> "Combat: Sentry Only";
                case AioSecurityDroneEntity.MODE_REPAIR_ONLY -> "Combat: Repair Only";
                default -> "Combat: Sentry + Repair";
            }));
        }

        if (this.patrolBtn != null) {
            this.patrolBtn.setMessage(Component.literal(flightMode == 0 ? "[Patrol]" : "Patrol"));
            this.followBtn.setMessage(Component.literal(flightMode == 1 ? "[Follow]" : "Follow"));
            this.hoverBtn.setMessage(Component.literal(flightMode == 2 ? "[Hover]" : "Hover"));
            this.recallBtn.setMessage(Component.literal(flightMode == 3 ? "[Recall]" : "Recall"));
        }

        if (this.sonarBtn != null) this.sonarBtn.setMessage(Component.literal("Sonar: " + (sonar ? "ON" : "OFF")));
        if (this.alertsBtn != null) this.alertsBtn.setMessage(Component.literal("Alerts: " + (alerts ? "ON" : "OFF")));
        if (this.pvpBtn != null) this.pvpBtn.setMessage(Component.literal("PvP: " + (pvp ? "ON" : "OFF")));
        boolean wire = drone != null ? drone.isShowZoneWireframe() : this.menu.getData().get(14) != 0;
        if (this.wireframeBtn != null) this.wireframeBtn.setMessage(Component.literal(wire ? "Zone: ON" : "Zone: OFF"));
        boolean ghost = drone != null ? drone.isShowGhostPreview() : this.menu.getData().get(15) != 0;
        if (this.ghostBtn != null) this.ghostBtn.setMessage(Component.literal(ghost ? "Ghost: ON" : "Ghost: OFF"));
        boolean strict = drone != null ? drone.isStrictOverwrite() : this.menu.getData().get(16) != 0;
        if (this.strictBtn != null) this.strictBtn.setMessage(Component.literal(strict ? "Strict: ON" : "Strict: OFF"));

        RobotPowerCellTier tier = tierIdx >= 0 ? RobotPowerCellTier.byIndex(tierIdx) : null;
        int bx = x + 12, by = y + 63, bw = 190, bh = 8;
        drawOutline(graphics, bx - 1, by - 1, bw + 2, bh + 2, 0xFF2A3548);
        graphics.fill(bx, by, bx + bw, by + bh, 0xFF0A0D12);
        float ratio = maxE > 0 ? Mth.clamp((float) energy / (float) maxE, 0.0F, 1.0F) : 0.0F;
        int eFill = Math.round(bw * ratio);
        if (eFill > 0) graphics.fill(bx, by, bx + eFill, by + bh, tier != null ? tier.getAccentColor() : 0xFF00E5FF);

        String runtimeStr = "";
        if (tier != null && energy > 0) {
            int estSec = energy / (AioSecurityDroneEntity.IDLE_DRAIN_PER_TICK * 20);
            runtimeStr = String.format(Locale.US, " | ~%dm", Math.max(1, estSec / 60));
        }
        String cellInfo = tier != null
                ? String.format(Locale.US, "%s | %,d / %,d FE%s", tier.getShortLabel(), energy, maxE, runtimeStr)
                : "No Power Cell — Insert Cell";
        int maxTextW = this.imageWidth - 24;
        if (this.font.width(cellInfo) > maxTextW) {
            cellInfo = this.font.plainSubstrByWidth(cellInfo, maxTextW - 8) + "...";
        }
        graphics.text(this.font, cellInfo, x + 12, y + 74, tier != null ? 0xFF7DD3FC : 0xFFF87171, false);

        String coords = drone != null
                ? String.format(Locale.US, " (%d, %d, %d)", drone.getBlockX(), drone.getBlockY(), drone.getBlockZ())
                : "";
        String statusLine = statusLabel(status) + coords + " | Rep: " + repairCount;
        if (this.font.width(statusLine) > maxTextW) {
            statusLine = this.font.plainSubstrByWidth(statusLine, maxTextW - 8) + "...";
        }
        graphics.text(this.font, statusLine, x + 12, y + 86, 0xFFE2E8F0, false);

        graphics.text(this.font, "Rad: " + radius + "m", x + 32, y + 122, 0xFF94A3B8, false);
        graphics.text(this.font, "Alt: " + altitude + "m", x + 132, y + 122, 0xFF94A3B8, false);

        int monitored = drone != null ? drone.getMonitoredBlockCount() : this.menu.getData().get(13);
        String snapStatus = monitored > 0 ? ("MONITORING " + monitored + " BLOCKS") : "NO BASE SNAPSHOT RECORDED";
        int snapColor = monitored > 0 ? 0xFF34D399 : 0xFFFBBF24;
        graphics.text(this.font, snapStatus, x + 12, y + 174, snapColor, false);

        for (int i = 0; i < this.menu.slots.size(); i++) {
            Slot s = this.menu.slots.get(i);
            int sx = x + s.x - 1, sy = y + s.y - 1;
            graphics.fill(sx, sy, sx + 18, sy + 18, 0xFF0E121A);
            drawOutline(graphics, sx, sy, 18, 18, i < 2 ? 0xFF00E5FF : 0xFF2A3548);
        }
    }

    private static String statusLabel(int status) {
        return switch (status) {
            case AioSecurityDroneEntity.STATUS_PATROL -> "Patrolling";
            case AioSecurityDroneEntity.STATUS_COMBAT -> "Engaging Threat";
            case AioSecurityDroneEntity.STATUS_REPAIRING -> "Welding Repairs";
            case AioSecurityDroneEntity.STATUS_LOW_BATTERY -> "Low Battery";
            case AioSecurityDroneEntity.STATUS_CHARGING -> "Charging";
            case AioSecurityDroneEntity.STATUS_DEPLETED -> "Depleted";
            case AioSecurityDroneEntity.STATUS_NO_POWER_CELL -> "No Cell";
            default -> "Overwatch";
        };
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(this.font, "Security Drone Control", 12, 8, 0xFF00E5FF, false);
        graphics.text(this.font, "Name:", 12, 25, 0xFF94A3B8, false);
    }

    private static void drawOutline(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y + 1, x + 1, y + h - 1, c);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, c);
    }
}
