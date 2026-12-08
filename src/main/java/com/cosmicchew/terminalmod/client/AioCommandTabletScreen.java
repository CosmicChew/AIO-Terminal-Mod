package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.menu.AioCommandTabletMenu;
import com.cosmicchew.terminalmod.network.AioCommandTabletActionPayload;
import com.cosmicchew.terminalmod.network.AioCommandTabletSyncPayload;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Unified AIO Drone & Mek Command Tablet GUI listing active Mek Followers, Security Drones, and Constructor Robots.
 */
public class AioCommandTabletScreen extends AbstractContainerScreen<AioCommandTabletMenu> {
    @Nullable
    private static AioCommandTabletSyncPayload latestSync = null;
    private int scrollOffset = 0;
    private int refreshTicks = 0;

    public static void onSyncReceived(AioCommandTabletSyncPayload payload) {
        latestSync = payload;
    }

    public AioCommandTabletScreen(AioCommandTabletMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title, 256, 218);
        this.titleLabelX = 1000;
        this.inventoryLabelX = 1000;
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;
        ClientPacketDistributor.sendToServer(new AioCommandTabletActionPayload(AioCommandTabletActionPayload.ACTION_REFRESH, 0));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos, y = this.topPos, w = this.imageWidth, h = this.imageHeight;
        g.fill(x, y, x + w, y + h, 0xFF141923);
        drawOutline(g, x, y, w, h, 0xFF2D384B);
        g.fill(x + 2, y + 2, x + w - 2, y + 4, 0xFF00E5FF);

        g.text(this.font, Component.translatable("gui.aioterminalmod.command_tablet.title"), x + 10, y + 9, 0xFF00E5FF, false);

        List<AioCommandTabletSyncPayload.UnitEntry> units = latestSync != null ? latestSync.units() : List.of();
        int mekCur = DeployedUnitClientStore.isSynced() ? DeployedUnitClientStore.getMekDeployed()
                : (latestSync != null ? latestSync.mekDeployed() : 0);
        int mekMax = DeployedUnitClientStore.isSynced() ? DeployedUnitClientStore.getMekMax()
                : (latestSync != null ? latestSync.mekMax() : 5);
        int droneCur = DeployedUnitClientStore.isSynced() ? DeployedUnitClientStore.getDroneDeployed()
                : (latestSync != null ? latestSync.droneDeployed() : 0);
        int droneMax = DeployedUnitClientStore.isSynced() ? DeployedUnitClientStore.getDroneMax()
                : (latestSync != null ? latestSync.droneMax() : 2);
        int robotCur = DeployedUnitClientStore.isSynced() ? DeployedUnitClientStore.getRobotDeployed()
                : (latestSync != null ? latestSync.robotDeployed() : 0);
        int robotMax = DeployedUnitClientStore.isSynced() ? DeployedUnitClientStore.getRobotMax()
                : (latestSync != null ? latestSync.robotMax() : 2);

        if (units.isEmpty()) {
            g.text(this.font, Component.translatable("gui.aioterminalmod.command_tablet.empty"), x + 28, y + 92, 0xFF94A3B8, false);
            g.text(this.font, Component.translatable("gui.aioterminalmod.command_tablet.caps",
                            mekCur, mekMax, droneCur, droneMax, robotCur, robotMax),
                    x + 82, y + h - 35, 0xFF94A3B8, false);
            drawRecallRow(g, x, y, h, mouseX, mouseY);
            return;
        }

        scrollOffset = Mth.clamp(scrollOffset, 0, Math.max(0, units.size() - 4));
        for (int row = 0; row < 4; row++) {
            int idx = scrollOffset + row;
            if (idx >= units.size()) break;
            var u = units.get(idx);
            int cy = y + 24 + row * 38;
            g.fill(x + 8, cy, x + w - 8, cy + 34, 0xFF0E131D);
            int accent = u.unitType() == AioCommandTabletSyncPayload.UNIT_MEK ? 0xFF00E5FF
                    : (u.unitType() == AioCommandTabletSyncPayload.UNIT_DRONE ? 0xFFEF4444 : 0xFFF59E0B);
            drawOutline(g, x + 8, cy, w - 16, 34, accent);

            String tag = u.unitType() == 0 ? "[MEK]" : (u.unitType() == 1 ? "[DRONE]" : "[ROBOT]");
            String snapSuffix = "";
            if (u.unitType() == AioCommandTabletSyncPayload.UNIT_DRONE) {
                snapSuffix = u.monitoredBlocks() > 0
                        ? (" | MON:" + u.monitoredBlocks())
                        : " | NO SNAP";
            }
            String cardHeader = tag + " " + u.name() + snapSuffix;
            int maxHeaderW = w - 24;
            if (this.font.width(cardHeader) > maxHeaderW) {
                cardHeader = this.font.plainSubstrByWidth(cardHeader, maxHeaderW - 8) + "...";
            }
            g.text(this.font, cardHeader, x + 12, cy + 4, accent, false);

            int hpPct = u.maxHp() > 0 ? Math.round((u.hp() * 100.0F) / u.maxHp()) : 0;
            int fePct = u.maxEnergy() > 0 ? Math.round((u.energy() * 100.0F) / u.maxEnergy()) : 0;
            if (u.unitType() == AioCommandTabletSyncPayload.UNIT_DRONE) {
                g.text(this.font, String.format("FE:%d%%", fePct), x + 12, cy + 18, 0xFFCBD5E1, false);
                drawBtn(g, x + 62, cy + 16, 18, 13, "G", mouseX, mouseY);
                drawBtn(g, x + 82, cy + 16, 32, 13, "Zone", mouseX, mouseY);
                drawBtn(g, x + 116, cy + 16, 32, 13, "Snap", mouseX, mouseY);
            } else {
                String unitStats = String.format("HP:%d%% FE:%d%% (%d,%d,%d)",
                        hpPct, fePct, u.pos().getX(), u.pos().getY(), u.pos().getZ());
                if (this.font.width(unitStats) > 134) {
                    unitStats = this.font.plainSubstrByWidth(unitStats, 126) + "...";
                }
                g.text(this.font, unitStats, x + 12, cy + 18, 0xFFCBD5E1, false);
            }
            drawBtn(g, x + 150, cy + 16, 32, 13, "Mode", mouseX, mouseY);
            drawBtn(g, x + 184, cy + 16, 32, 13, "Chg", mouseX, mouseY);
            drawBtn(g, x + 218, cy + 16, 26, 13, "Ping", mouseX, mouseY);
        }

        drawBtn(g, x + 8, y + h - 38, 34, 13, "Prev", mouseX, mouseY);
        drawBtn(g, x + 44, y + h - 38, 34, 13, "Next", mouseX, mouseY);
        g.text(this.font, Component.translatable("gui.aioterminalmod.command_tablet.caps",
                        mekCur, mekMax, droneCur, droneMax, robotCur, robotMax),
                x + 82, y + h - 35, 0xFF94A3B8, false);
        drawRecallRow(g, x, y, h, mouseX, mouseY);
    }

    private void drawRecallRow(GuiGraphicsExtractor g, int x, int y, int h, int mouseX, int mouseY) {
        int ry = y + h - 20;
        drawBtn(g, x + 8, ry, 54, 13, "Recall All", mouseX, mouseY);
        drawBtn(g, x + 64, ry, 60, 13, "Rcl Drones", mouseX, mouseY);
        drawBtn(g, x + 126, ry, 56, 13, "Rcl Meks", mouseX, mouseY);
        drawBtn(g, x + 184, ry, 64, 13, "Rcl Robots", mouseX, mouseY);
        if (inside(mouseX, mouseY, x + 8, ry, 54, 13)) {
            g.setComponentTooltipForNextFrame(this.font,
                    List.of(Component.translatable("gui.aioterminalmod.command_tablet.recall_all")), mouseX, mouseY);
        } else if (inside(mouseX, mouseY, x + 64, ry, 60, 13)) {
            g.setComponentTooltipForNextFrame(this.font,
                    List.of(Component.translatable("gui.aioterminalmod.command_tablet.recall_drones")), mouseX, mouseY);
        } else if (inside(mouseX, mouseY, x + 126, ry, 56, 13)) {
            g.setComponentTooltipForNextFrame(this.font,
                    List.of(Component.translatable("gui.aioterminalmod.command_tablet.recall_meks")), mouseX, mouseY);
        } else if (inside(mouseX, mouseY, x + 184, ry, 64, 13)) {
            g.setComponentTooltipForNextFrame(this.font,
                    List.of(Component.translatable("gui.aioterminalmod.command_tablet.recall_robots")), mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            int x = this.leftPos, y = this.topPos, h = this.imageHeight;
            double mx = event.x(), my = event.y();
            List<AioCommandTabletSyncPayload.UnitEntry> units = latestSync != null ? latestSync.units() : List.of();
            for (int row = 0; row < 4; row++) {
                int idx = scrollOffset + row;
                if (idx >= units.size()) break;
                var u = units.get(idx);
                int cy = y + 24 + row * 38;
                if (u.unitType() == AioCommandTabletSyncPayload.UNIT_DRONE && inside(mx, my, x + 62, cy + 16, 18, 13)) {
                    ClientPacketDistributor.sendToServer(new AioCommandTabletActionPayload(AioCommandTabletActionPayload.ACTION_TOGGLE_GHOST_PREVIEW, u.entityId()));
                    return true;
                }
                if (u.unitType() == AioCommandTabletSyncPayload.UNIT_DRONE && inside(mx, my, x + 82, cy + 16, 32, 13)) {
                    ClientPacketDistributor.sendToServer(new AioCommandTabletActionPayload(AioCommandTabletActionPayload.ACTION_TOGGLE_WIREFRAME, u.entityId()));
                    return true;
                }
                if (u.unitType() == AioCommandTabletSyncPayload.UNIT_DRONE && inside(mx, my, x + 116, cy + 16, 32, 13)) {
                    ClientPacketDistributor.sendToServer(new AioCommandTabletActionPayload(AioCommandTabletActionPayload.ACTION_RECORD_SNAPSHOT, u.entityId()));
                    return true;
                }
                if (inside(mx, my, x + 150, cy + 16, 32, 13)) {
                    ClientPacketDistributor.sendToServer(new AioCommandTabletActionPayload(AioCommandTabletActionPayload.ACTION_CYCLE_MODE, u.entityId()));
                    return true;
                }
                if (inside(mx, my, x + 184, cy + 16, 32, 13)) {
                    ClientPacketDistributor.sendToServer(new AioCommandTabletActionPayload(AioCommandTabletActionPayload.ACTION_RECALL_CHARGE, u.entityId()));
                    return true;
                }
                if (inside(mx, my, x + 218, cy + 16, 26, 13)) {
                    ClientPacketDistributor.sendToServer(new AioCommandTabletActionPayload(AioCommandTabletActionPayload.ACTION_PING, u.entityId()));
                    return true;
                }
            }
            if (inside(mx, my, x + 8, y + h - 38, 34, 13) && scrollOffset > 0) {
                scrollOffset--;
                return true;
            }
            if (inside(mx, my, x + 44, y + h - 38, 34, 13) && scrollOffset + 4 < units.size()) {
                scrollOffset++;
                return true;
            }
            int ry = y + h - 20;
            if (inside(mx, my, x + 8, ry, 54, 13)) {
                ClientPacketDistributor.sendToServer(new AioCommandTabletActionPayload(AioCommandTabletActionPayload.ACTION_RECALL_ALL, 0));
                return true;
            }
            if (inside(mx, my, x + 64, ry, 60, 13)) {
                ClientPacketDistributor.sendToServer(new AioCommandTabletActionPayload(AioCommandTabletActionPayload.ACTION_RECALL_SECURITY_DRONES, 0));
                return true;
            }
            if (inside(mx, my, x + 126, ry, 56, 13)) {
                ClientPacketDistributor.sendToServer(new AioCommandTabletActionPayload(AioCommandTabletActionPayload.ACTION_RECALL_MEK_FOLLOWERS, 0));
                return true;
            }
            if (inside(mx, my, x + 184, ry, 64, 13)) {
                ClientPacketDistributor.sendToServer(new AioCommandTabletActionPayload(AioCommandTabletActionPayload.ACTION_RECALL_CONSTRUCTOR_ROBOTS, 0));
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void drawBtn(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, int mx, int my) {
        boolean hov = inside(mx, my, x, y, w, h);
        g.fill(x, y, x + w, y + h, hov ? 0xFF1D3549 : 0xFF132230);
        drawOutline(g, x, y, w, h, hov ? 0xFF00E5FF : 0xFF2E5A78);
        int tw = this.font.width(label);
        g.text(this.font, label, x + (w - tw) / 2, y + 3, 0xFFE2E8F0, false);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static void drawOutline(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y + 1, x + 1, y + h - 1, c);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, c);
    }
}
