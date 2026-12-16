package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.menu.AioCommandTabletMenu;
import com.cosmicchew.terminalmod.network.AioCommandTabletActionPayload;
import com.cosmicchew.terminalmod.network.AioCommandTabletSyncPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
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

    private static final int INNER_MARGIN = 12;
    private static final int RECALL_GAP = 4;
    private int panelWidth = 300;
    private int panelLeft = 0;

    public AioCommandTabletScreen(AioCommandTabletMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title, 300, 218);
        this.titleLabelX = 1000;
        this.inventoryLabelX = 1000;
    }

    @Override
    protected void init() {
        super.init();
        this.panelWidth = Math.min(300, Math.max(240, this.width - 24));
        this.panelLeft = (this.width - this.panelWidth) / 2;
        this.leftPos = this.panelLeft;
        this.topPos = (this.height - this.imageHeight) / 2;
        ClientPacketDistributor.sendToServer(new AioCommandTabletActionPayload(AioCommandTabletActionPayload.ACTION_REFRESH, 0));
    }

    private int innerLeft() {
        return this.panelLeft + INNER_MARGIN;
    }

    private int innerWidth() {
        return Math.max(180, this.panelWidth - INNER_MARGIN * 2);
    }

    private int recallBtnX(int index) {
        int iw = innerWidth();
        int baseW = (iw - RECALL_GAP * 3) / 4;
        return innerLeft() + index * (baseW + RECALL_GAP);
    }

    private int recallBtnW(int index) {
        int iw = innerWidth();
        int baseW = (iw - RECALL_GAP * 3) / 4;
        return index == 3 ? (iw - 3 * (baseW + RECALL_GAP)) : baseW;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int x = this.panelLeft, y = this.topPos, w = this.panelWidth, h = this.imageHeight;
        int innerLeft = innerLeft();
        int innerWidth = innerWidth();
        int innerRight = innerLeft + innerWidth;

        g.fill(x, y, x + w, y + h, 0xFF141923);
        drawOutline(g, x, y, w, h, 0xFF2D384B);
        g.fill(x + 2, y + 2, x + w - 2, y + 4, 0xFF00E5FF);

        Component titleComp = Component.translatable("gui.aioterminalmod.command_tablet.title");
        String titleStr = titleComp.getString();
        if (this.font.width(titleStr) > innerWidth) {
            titleStr = this.font.plainSubstrByWidth(titleStr, Math.max(20, innerWidth - 8)) + "...";
        }
        g.text(this.font, titleStr, innerLeft, y + 9, 0xFF00E5FF, false);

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

        Component capsComp = Component.translatable("gui.aioterminalmod.command_tablet.caps",
                mekCur, mekMax, droneCur, droneMax, robotCur, robotMax);

        int listTop = y + 24;
        int listBottom = y + h - 42;

        if (units.isEmpty()) {
            Component emptyComp = Component.translatable("gui.aioterminalmod.command_tablet.empty");
            List<FormattedCharSequence> lines = this.font.split(emptyComp, innerWidth);
            int totalH = lines.size() * 11;
            int startY = listTop + Math.max(4, (listBottom - listTop - totalH) / 2);
            for (int i = 0; i < lines.size(); i++) {
                FormattedCharSequence line = lines.get(i);
                int lw = this.font.width(line);
                g.text(this.font, line, x + (w - lw) / 2, startY + i * 11, 0xFF94A3B8, false);
            }

            String capsStr = capsComp.getString();
            if (this.font.width(capsStr) > innerWidth) {
                capsStr = this.font.plainSubstrByWidth(capsStr, Math.max(20, innerWidth - 8)) + "...";
            }
            int capsW = this.font.width(capsStr);
            g.text(this.font, capsStr, x + (w - capsW) / 2, y + h - 35, 0xFF94A3B8, false);
            drawRecallRow(g, y, h, mouseX, mouseY);
            return;
        }

        scrollOffset = Mth.clamp(scrollOffset, 0, Math.max(0, units.size() - 4));
        List<Component> pendingTooltip = null;
        g.enableScissor(innerLeft, listTop, innerRight, listBottom);
        for (int row = 0; row < 4; row++) {
            int idx = scrollOffset + row;
            if (idx >= units.size()) break;
            var u = units.get(idx);
            int cy = listTop + row * 38;
            g.fill(innerLeft, cy, innerRight, cy + 34, 0xFF0E131D);
            int accent = u.unitType() == AioCommandTabletSyncPayload.UNIT_MEK ? 0xFF00E5FF
                    : (u.unitType() == AioCommandTabletSyncPayload.UNIT_DRONE ? 0xFFEF4444 : 0xFFF59E0B);
            drawOutline(g, innerLeft, cy, innerWidth, 34, accent);

            String modePill = "[" + getShortModeTag(u.unitType(), u.modeOrStatus()) + "]";
            int pillW = this.font.width(modePill) + 6;
            int pillX = innerRight - 4 - pillW;
            int pillColor = getModeColor(u.unitType(), u.modeOrStatus());
            g.fill(pillX, cy + 3, pillX + pillW, cy + 13, 0xFF132230);
            drawOutline(g, pillX, cy + 3, pillW, 10, pillColor);
            g.text(this.font, modePill, pillX + 3, cy + 4, pillColor, false);

            String tag = u.unitType() == 0 ? "[MEK]" : (u.unitType() == 1 ? "[DRONE]" : "[ROBOT]");
            String snapSuffix = "";
            if (u.unitType() == AioCommandTabletSyncPayload.UNIT_DRONE) {
                snapSuffix = u.monitoredBlocks() > 0
                        ? (" | MON:" + u.monitoredBlocks())
                        : " | NO SNAP";
            }
            String cardHeader = tag + " " + u.name() + snapSuffix;
            int maxHeaderW = Math.max(24, pillX - (innerLeft + 8));
            if (this.font.width(cardHeader) > maxHeaderW) {
                cardHeader = this.font.plainSubstrByWidth(cardHeader, Math.max(12, maxHeaderW - 8)) + "...";
            }
            g.text(this.font, cardHeader, innerLeft + 5, cy + 4, accent, false);

            int pingX = innerRight - 4 - 26;
            int chgX = pingX - 2 - 32;
            int modeX = chgX - 2 - 32;

            int hpPct = u.maxHp() > 0 ? Math.round((u.hp() * 100.0F) / u.maxHp()) : 0;
            int fePct = u.maxEnergy() > 0 ? Math.round((u.energy() * 100.0F) / u.maxEnergy()) : 0;
            if (u.unitType() == AioCommandTabletSyncPayload.UNIT_DRONE) {
                g.text(this.font, String.format("FE:%d%%", fePct), innerLeft + 5, cy + 18, 0xFFCBD5E1, false);
                int gX = innerLeft + 50;
                int zoneX = gX + 20;
                int snapX = zoneX + 34;
                drawBtn(g, gX, cy + 16, 18, 13, "G", mouseX, mouseY);
                drawBtn(g, zoneX, cy + 16, 32, 13, "Zone", mouseX, mouseY);
                drawBtn(g, snapX, cy + 16, 32, 13, "Snap", mouseX, mouseY);
            } else {
                String unitStats = String.format("HP:%d%% FE:%d%% (%d,%d,%d)",
                        hpPct, fePct, u.pos().getX(), u.pos().getY(), u.pos().getZ());
                int maxStatsW = Math.max(30, modeX - (innerLeft + 8));
                if (this.font.width(unitStats) > maxStatsW) {
                    unitStats = this.font.plainSubstrByWidth(unitStats, Math.max(12, maxStatsW - 8)) + "...";
                }
                g.text(this.font, unitStats, innerLeft + 5, cy + 18, 0xFFCBD5E1, false);
            }
            drawBtn(g, modeX, cy + 16, 32, 13, "Mode", mouseX, mouseY);
            drawBtn(g, chgX, cy + 16, 32, 13, "Chg", mouseX, mouseY);
            drawBtn(g, pingX, cy + 16, 26, 13, "Ping", mouseX, mouseY);

            if (pendingTooltip == null && inside(mouseX, mouseY, innerLeft, cy, innerWidth, 34)) {
                if (inside(mouseX, mouseY, modeX, cy + 16, 32, 13)) {
                    pendingTooltip = buildModeTooltip(u);
                } else if (inside(mouseX, mouseY, chgX, cy + 16, 32, 13)) {
                    pendingTooltip = List.of(
                            Component.translatable("tooltip.aioterminalmod.command_tablet.chg.title").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                            Component.translatable("tooltip.aioterminalmod.command_tablet.chg.desc").withStyle(ChatFormatting.GRAY)
                    );
                } else if (inside(mouseX, mouseY, pingX, cy + 16, 26, 13)) {
                    pendingTooltip = List.of(
                            Component.translatable("tooltip.aioterminalmod.command_tablet.ping.title").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                            Component.translatable("tooltip.aioterminalmod.command_tablet.ping.desc").withStyle(ChatFormatting.GRAY)
                    );
                } else {
                    pendingTooltip = buildCardTooltip(u);
                }
            }
        }
        g.disableScissor();

        if (pendingTooltip != null) {
            g.setComponentTooltipForNextFrame(this.font, pendingTooltip, mouseX, mouseY);
        }

        drawBtn(g, innerLeft, y + h - 38, 34, 13, "Prev", mouseX, mouseY);
        drawBtn(g, innerLeft + 36, y + h - 38, 34, 13, "Next", mouseX, mouseY);
        int capsLeft = innerLeft + 74;
        int capsMaxW = Math.max(40, innerRight - capsLeft);
        String capsStr = capsComp.getString();
        if (this.font.width(capsStr) > capsMaxW) {
            capsStr = this.font.plainSubstrByWidth(capsStr, Math.max(16, capsMaxW - 8)) + "...";
        }
        int capsW = this.font.width(capsStr);
        g.text(this.font, capsStr, innerRight - capsW, y + h - 35, 0xFF94A3B8, false);
        drawRecallRow(g, y, h, mouseX, mouseY);
    }

    private void drawRecallRow(GuiGraphicsExtractor g, int y, int h, int mouseX, int my) {
        int ry = y + h - 20;
        String[] labels = {"Recall All", "Rcl Drones", "Rcl Meks", "Rcl Robots"};
        String[] tooltips = {
                "gui.aioterminalmod.command_tablet.recall_all",
                "gui.aioterminalmod.command_tablet.recall_drones",
                "gui.aioterminalmod.command_tablet.recall_meks",
                "gui.aioterminalmod.command_tablet.recall_robots"
        };
        for (int i = 0; i < 4; i++) {
            int bx = recallBtnX(i);
            int bw = recallBtnW(i);
            drawBtn(g, bx, ry, bw, 13, labels[i], mouseX, my);
        }
        for (int i = 0; i < 4; i++) {
            int bx = recallBtnX(i);
            int bw = recallBtnW(i);
            if (inside(mouseX, my, bx, ry, bw, 13)) {
                g.setComponentTooltipForNextFrame(this.font,
                        List.of(Component.translatable(tooltips[i])), mouseX, my);
                break;
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            int y = this.topPos, h = this.imageHeight;
            int innerLeft = innerLeft();
            int innerRight = innerLeft + innerWidth();
            double mx = event.x(), my = event.y();
            List<AioCommandTabletSyncPayload.UnitEntry> units = latestSync != null ? latestSync.units() : List.of();
            for (int row = 0; row < 4; row++) {
                int idx = scrollOffset + row;
                if (idx >= units.size()) break;
                var u = units.get(idx);
                int cy = y + 24 + row * 38;
                int pingX = innerRight - 4 - 26;
                int chgX = pingX - 2 - 32;
                int modeX = chgX - 2 - 32;
                int gX = innerLeft + 50;
                int zoneX = gX + 20;
                int snapX = zoneX + 34;

                if (u.unitType() == AioCommandTabletSyncPayload.UNIT_DRONE && inside(mx, my, gX, cy + 16, 18, 13)) {
                    ClientPacketDistributor.sendToServer(new AioCommandTabletActionPayload(AioCommandTabletActionPayload.ACTION_TOGGLE_GHOST_PREVIEW, u.entityId(), u.entityUuid()));
                    return true;
                }
                if (u.unitType() == AioCommandTabletSyncPayload.UNIT_DRONE && inside(mx, my, zoneX, cy + 16, 32, 13)) {
                    ClientPacketDistributor.sendToServer(new AioCommandTabletActionPayload(AioCommandTabletActionPayload.ACTION_TOGGLE_WIREFRAME, u.entityId(), u.entityUuid()));
                    return true;
                }
                if (u.unitType() == AioCommandTabletSyncPayload.UNIT_DRONE && inside(mx, my, snapX, cy + 16, 32, 13)) {
                    ClientPacketDistributor.sendToServer(new AioCommandTabletActionPayload(AioCommandTabletActionPayload.ACTION_RECORD_SNAPSHOT, u.entityId(), u.entityUuid()));
                    return true;
                }
                if (inside(mx, my, modeX, cy + 16, 32, 13)) {
                    ClientPacketDistributor.sendToServer(new AioCommandTabletActionPayload(AioCommandTabletActionPayload.ACTION_CYCLE_MODE, u.entityId(), u.entityUuid()));
                    return true;
                }
                if (inside(mx, my, chgX, cy + 16, 32, 13)) {
                    ClientPacketDistributor.sendToServer(new AioCommandTabletActionPayload(AioCommandTabletActionPayload.ACTION_RECALL_CHARGE, u.entityId(), u.entityUuid()));
                    return true;
                }
                if (inside(mx, my, pingX, cy + 16, 26, 13)) {
                    ClientPacketDistributor.sendToServer(new AioCommandTabletActionPayload(AioCommandTabletActionPayload.ACTION_PING, u.entityId(), u.entityUuid()));
                    return true;
                }
            }
            if (inside(mx, my, innerLeft, y + h - 38, 34, 13) && scrollOffset > 0) {
                scrollOffset--;
                return true;
            }
            if (inside(mx, my, innerLeft + 36, y + h - 38, 34, 13) && scrollOffset + 4 < units.size()) {
                scrollOffset++;
                return true;
            }
            int ry = y + h - 20;
            int[] recallActions = {
                    AioCommandTabletActionPayload.ACTION_RECALL_ALL,
                    AioCommandTabletActionPayload.ACTION_RECALL_SECURITY_DRONES,
                    AioCommandTabletActionPayload.ACTION_RECALL_MEK_FOLLOWERS,
                    AioCommandTabletActionPayload.ACTION_RECALL_CONSTRUCTOR_ROBOTS
            };
            for (int i = 0; i < 4; i++) {
                if (inside(mx, my, recallBtnX(i), ry, recallBtnW(i), 13)) {
                    ClientPacketDistributor.sendToServer(new AioCommandTabletActionPayload(recallActions[i], 0));
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private static String getShortModeTag(int unitType, int modeIdx) {
        return switch (unitType) {
            case AioCommandTabletSyncPayload.UNIT_MEK -> switch (modeIdx) {
                case 1 -> "HOLD";
                case 2 -> "GUARD";
                case 3 -> "CHARGE";
                default -> "FOLLOW";
            };
            case AioCommandTabletSyncPayload.UNIT_DRONE -> switch (modeIdx) {
                case 1 -> "SENTRY";
                case 2 -> "REPAIR";
                case 3 -> "CHARGING";
                case 4 -> "DOCKED";
                case 5 -> "RETURN TO PAD";
                default -> "SENTRY+REP";
            };
            default -> switch (modeIdx) {
                case 1 -> "ACTIVE";
                case 2 -> "RETURN TO PAD";
                case 3 -> "CHARGING";
                case 4 -> "DOCKED";
                default -> "STANDBY";
            };
        };
    }

    private static int getModeColor(int unitType, int modeIdx) {
        return switch (unitType) {
            case AioCommandTabletSyncPayload.UNIT_MEK -> switch (modeIdx) {
                case 1 -> 0xFFF59E0B;
                case 2 -> 0xFFEF4444;
                case 3 -> 0xFF2ECC71;
                default -> 0xFF00E5FF;
            };
            case AioCommandTabletSyncPayload.UNIT_DRONE -> switch (modeIdx) {
                case 1 -> 0xFFEF4444;
                case 2, 4 -> 0xFF2ECC71;
                case 3, 5 -> 0xFF38BDF8;
                default -> 0xFF38BDF8;
            };
            default -> switch (modeIdx) {
                case 1, 4 -> 0xFF2ECC71;
                case 2, 3 -> 0xFF38BDF8;
                default -> 0xFFF59E0B;
            };
        };
    }

    private static Component getModeNameComponent(int unitType, int modeIdx) {
        return switch (unitType) {
            case AioCommandTabletSyncPayload.UNIT_MEK -> Component.translatable("mode.aioterminalmod.mek." + Mth.clamp(modeIdx, 0, 3));
            case AioCommandTabletSyncPayload.UNIT_DRONE -> Component.translatable("mode.aioterminalmod.drone." + Mth.clamp(modeIdx, 0, 5));
            default -> Component.translatable("mode.aioterminalmod.robot." + Mth.clamp(modeIdx, 0, 4));
        };
    }

    private static List<Component> buildModeTooltip(AioCommandTabletSyncPayload.UnitEntry u) {
        List<Component> lines = new ArrayList<>();
        int cycleCount = u.unitType() == AioCommandTabletSyncPayload.UNIT_MEK ? 4 : 3;
        int maxState = u.unitType() == AioCommandTabletSyncPayload.UNIT_MEK ? 3
                : (u.unitType() == AioCommandTabletSyncPayload.UNIT_DRONE ? 5 : 4);
        int cur = Mth.clamp(u.modeOrStatus(), 0, maxState);
        int next = (cur < cycleCount ? (cur + 1) % cycleCount : 0);

        lines.add(Component.translatable("tooltip.aioterminalmod.command_tablet.mode.title")
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        lines.add(Component.translatable("tooltip.aioterminalmod.command_tablet.mode.current",
                getModeNameComponent(u.unitType(), cur)).withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("tooltip.aioterminalmod.command_tablet.mode.next",
                getModeNameComponent(u.unitType(), next)).withStyle(ChatFormatting.AQUA));

        String prefix = u.unitType() == AioCommandTabletSyncPayload.UNIT_MEK ? "mek"
                : (u.unitType() == AioCommandTabletSyncPayload.UNIT_DRONE ? "drone" : "robot");
        for (int i = 0; i < cycleCount; i++) {
            lines.add(Component.literal("• ")
                    .withStyle(i == cur ? ChatFormatting.GOLD : ChatFormatting.DARK_GRAY)
                    .append(Component.translatable("mode.aioterminalmod." + prefix + "." + i)
                            .withStyle(i == cur ? ChatFormatting.GOLD : ChatFormatting.WHITE))
                    .append(Component.literal(": ").withStyle(ChatFormatting.GRAY))
                    .append(Component.translatable("mode.aioterminalmod." + prefix + "." + i + ".desc")
                            .withStyle(ChatFormatting.GRAY)));
        }
        return lines;
    }

    private static List<Component> buildCardTooltip(AioCommandTabletSyncPayload.UnitEntry u) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(u.name()).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        if (u.ownerName() != null && !u.ownerName().isEmpty()) {
            lines.add(Component.translatable("tooltip.aioterminalmod.command_tablet.card.owner", u.ownerName())
                    .withStyle(ChatFormatting.GRAY));
        }
        if (u.dimension() != null && !u.dimension().isEmpty()) {
            lines.add(Component.translatable("tooltip.aioterminalmod.command_tablet.card.pos",
                    u.dimension(), u.pos().getX(), u.pos().getY(), u.pos().getZ())
                    .withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("tooltip.aioterminalmod.command_tablet.card.mode",
                getModeNameComponent(u.unitType(), u.modeOrStatus())).withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("tooltip.aioterminalmod.command_tablet.card.hp",
                Math.round(u.hp()), Math.round(u.maxHp())).withStyle(ChatFormatting.GREEN));
        lines.add(Component.translatable("tooltip.aioterminalmod.command_tablet.card.fe",
                u.energy(), u.maxEnergy()).withStyle(ChatFormatting.AQUA));
        return lines;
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
