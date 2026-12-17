package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.client.render.BodycamPipClientRenderer;
import com.cosmicchew.terminalmod.client.render.PipRenderEngine;
import com.cosmicchew.terminalmod.client.render.PipStreamPool;
import com.cosmicchew.terminalmod.client.render.SquadFormationPreviewRenderer;
import com.cosmicchew.terminalmod.config.ClientConfig;
import com.cosmicchew.terminalmod.item.BodycamVisionMode;
import com.cosmicchew.terminalmod.item.SquadFormation;
import com.cosmicchew.terminalmod.item.TacticalTabletItem;
import com.cosmicchew.terminalmod.menu.TacticalTabletMenu;
import com.cosmicchew.terminalmod.network.TacticalTabletActionPayload;
import com.cosmicchew.terminalmod.network.TacticalTabletSyncPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Client-only ({@code Dist.CLIENT}) GUI for the AIO Tactical Command Tablet ({@code aioterminalmod:tactical_tablet}).
 * Displays a 2x2 live tactical camera quad-view backed by {@link PipStreamPool} &amp; {@link PipRenderEngine}
 * alongside a right-hand Fleet Management sidebar with hazard-striped mass recall, scissor-clipped scrollable
 * active unit roster, 4 server-authoritative fleet orders, 4 formation presets, and a live telemetry log.
 */
public class TacticalTabletScreen extends AbstractContainerScreen<TacticalTabletMenu> {
    private static final Identifier WIDGETS_TEX =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/gui/tactical_tablet_widgets.png");
    private static final int WIDGETS_TEX_SIZE = 128;

    private static final int DEFAULT_W = 420;
    private static final int DEFAULT_H = 244;
    private static final int HEADER_H = 24;
    private static final int ROW_H = 16;

    @Nullable
    private static TacticalTabletSyncPayload latestSync = null;

    private final PipStreamPool.StreamHandle[] camHandles = new PipStreamPool.StreamHandle[4];
    private final PipRenderEngine.RenderResult[] camResults = new PipRenderEngine.RenderResult[4];
    private final int[][] cachedRemotePixels = new int[4][];
    private final int[] cachedRemoteW = new int[4];
    private final int[] cachedRemoteH = new int[4];

    private int panelW = DEFAULT_W;
    private int panelH = DEFAULT_H;
    private int sidebarW = 148;
    private int rosterScrollPx = 0;
    private boolean draggingScrollbar = false;
    private long lastPipRenderMs = 0L;

    public TacticalTabletScreen(TacticalTabletMenu menu, Inventory playerInv, Component title) {
        super(menu, playerInv, title, DEFAULT_W, DEFAULT_H);
        this.titleLabelX = 10000;
        this.inventoryLabelX = 10000;
        for (int i = 0; i < 4; i++) {
            camResults[i] = PipRenderEngine.RenderResult.EMPTY;
            cachedRemotePixels[i] = new int[0];
        }
    }

    public static void clearClientCache() {
        latestSync = null;
    }

    public static void onSyncReceived(TacticalTabletSyncPayload payload) {
        latestSync = payload;
        if (payload != null && payload.showFormationPreview() && !payload.formationPreviewSlots().isEmpty()) {
            SquadFormationPreviewRenderer.showPreview(payload.formationPreviewSlots());
        }
    }

    @Override
    protected void init() {
        super.init();
        this.panelW = Math.min(DEFAULT_W, Math.max(344, this.width - 10));
        this.panelH = Math.min(DEFAULT_H, Math.max(216, this.height - 8));
        this.sidebarW = this.panelW >= 390 ? 148 : 136;
        this.leftPos = (this.width - this.panelW) / 2;
        this.topPos = (this.height - this.panelH) / 2;
        ClientPacketDistributor.sendToServer(new TacticalTabletActionPayload(TacticalTabletActionPayload.ACTION_REFRESH));
    }

    @Override
    public void removed() {
        super.removed();
        releaseAllHandles();
    }

    private void releaseAllHandles() {
        for (int i = 0; i < 4; i++) {
            if (camHandles[i] != null) {
                PipStreamPool.release(camHandles[i]);
                camHandles[i] = null;
            }
            camResults[i] = PipRenderEngine.RenderResult.EMPTY;
        }
    }

    private void playClick() {
        if (minecraft != null && minecraft.getSoundManager() != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    private boolean hasPower(@Nullable TacticalTabletSyncPayload sync) {
        if (sync == null) return false;
        return sync.creativePowered() || sync.tabletEnergy() > 0;
    }

    private Map<UUID, TacticalTabletSyncPayload.UnitTelemetry> indexUnits(@Nullable TacticalTabletSyncPayload sync) {
        Map<UUID, TacticalTabletSyncPayload.UnitTelemetry> map = new HashMap<>();
        if (sync != null) {
            for (var u : sync.units()) {
                map.put(u.entityUuid(), u);
            }
        }
        return map;
    }

    @Nullable
    private TacticalTabletSyncPayload.UnitTelemetry resolveCamUnit(
            @Nullable TacticalTabletSyncPayload sync,
            Map<UUID, TacticalTabletSyncPayload.UnitTelemetry> unitMap,
            int slot
    ) {
        if (sync == null || slot < 0 || slot >= 4 || slot >= sync.camSlotUuids().size()) return null;
        UUID u = sync.camSlotUuids().get(slot);
        if (u == null || TacticalTabletSyncPayload.ZERO_UUID.equals(u)) return null;
        return unitMap.get(u);
    }

    private void updatePiPTextures(
            @Nullable TacticalTabletSyncPayload sync,
            Map<UUID, TacticalTabletSyncPayload.UnitTelemetry> unitMap,
            float partialTick
    ) {
        if (minecraft == null || minecraft.level == null || sync == null) return;
        boolean powered = hasPower(sync);
        if (!powered) {
            releaseAllHandles();
            return;
        }

        // Cache remote server-sampled pixels when available
        for (int i = 0; i < 4; i++) {
            var u = resolveCamUnit(sync, unitMap, i);
            if (u == null) {
                cachedRemotePixels[i] = new int[0];
                cachedRemoteW[i] = 0;
                cachedRemoteH[i] = 0;
            } else if (u.remotePixels() != null && u.remotePixels().length > 0 && u.remoteW() > 0 && u.remoteH() > 0) {
                cachedRemotePixels[i] = u.remotePixels();
                cachedRemoteW[i] = u.remoteW();
                cachedRemoteH[i] = u.remoteH();
            }
        }

        long nowMs = System.currentTimeMillis();
        int fpsCap = ClientConfig.getLiveCamFpsCap();
        long intervalMs = Math.max(16L, 1000L / fpsCap);
        if (nowMs - lastPipRenderMs < intervalMs || BodycamPipClientRenderer.isRenderingBodycam()) {
            return;
        }
        lastPipRenderMs = nowMs;

        BodycamPipClientRenderer.setRenderingBodycam(true);
        try {
            for (int i = 0; i < 4; i++) {
                var u = resolveCamUnit(sync, unitMap, i);
                if (u == null) {
                    if (camHandles[i] != null) {
                        PipStreamPool.release(camHandles[i]);
                        camHandles[i] = null;
                    }
                    camResults[i] = PipRenderEngine.RenderResult.EMPTY;
                    continue;
                }
                boolean liveCam = u.sameDimension() && u.entityId() >= 0 && minecraft.level.getEntity(u.entityId()) != null;
                int tileW = liveCam ? Math.min(200, ClientConfig.getLiveCamRenderWidth()) : ClientConfig.getRelayCaptureWidth();
                int tileH = liveCam ? Math.min(112, ClientConfig.getLiveCamRenderHeight()) : ClientConfig.getRelayCaptureHeight();
                if (camHandles[i] == null) {
                    camHandles[i] = PipStreamPool.acquire("tactical_tablet_cam_" + i, tileW, tileH);
                } else {
                    camHandles[i] = PipStreamPool.ensureResolution(camHandles[i], tileW, tileH);
                }
                if (camHandles[i] != null) {
                    camHandles[i].setLinearFiltering(liveCam && ClientConfig.isLiveCamSmoothFiltering());
                    PipRenderEngine.FeedSpec spec = new PipRenderEngine.FeedSpec(
                            "tactical_tablet_cam_" + i,
                            u.entityId(),
                            u.sourceKindForPip(),
                            u.x(), u.y(), u.z(),
                            u.yaw(), u.pitch(), u.eyeHeight(),
                            u.sameDimension(),
                            BodycamVisionMode.STANDARD.ordinal(),
                            1,
                            true,
                            List.of(),
                            cachedRemoteW[i],
                            cachedRemoteH[i],
                            cachedRemotePixels[i]
                    );
                    camResults[i] = PipRenderEngine.renderFeed(minecraft.level, spec, camHandles[i], partialTick);
                }
            }
        } finally {
            BodycamPipClientRenderer.setRenderingBodycam(false);
        }
    }

    // ---- Layout Geometry Helpers ----
    private int contentTop() { return this.topPos + 3 + HEADER_H + 3; }
    private int contentHeight() { return this.panelH - (HEADER_H + 10); }
    private int gridLeft() { return this.leftPos + 5; }
    private int gridWidth() { return this.panelW - this.sidebarW - 14; }
    private int sidebarLeft() { return this.leftPos + this.panelW - this.sidebarW - 5; }

    private int recallAllY() { return contentTop() + 2; }
    private int recallAllH() { return 16; }

    private int rosterHeaderY() { return recallAllY() + recallAllH() + 3; }
    private int rosterTop() { return rosterHeaderY() + 9; }
    private int rosterHeight() {
        // Reserve space below roster for Orders (39px) + Formations (25px) + Log (38px) + gaps
        return Math.max(48, contentHeight() - (16 + 3 + 9 + 4 + 39 + 3 + 25 + 3 + 38 + 3));
    }

    private int ordersHeaderY() { return rosterTop() + rosterHeight() + 3; }
    private int ordersTop() { return ordersHeaderY() + 9; }

    private int formationHeaderY() { return ordersTop() + 30 + 3; }
    private int formationTop() { return formationHeaderY() + 9; }

    private int logHeaderY() { return formationTop() + 14 + 3; }
    private int logTop() { return logHeaderY() + 8; }
    private int logBottom() { return contentTop() + contentHeight() - 2; }

    private int maxRosterScroll(int unitCount) {
        return Math.max(0, unitCount * ROW_H - rosterHeight());
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos;
        int y = this.topPos;
        int w = this.panelW;
        int h = this.panelH;

        TacticalTabletSyncPayload sync = latestSync;
        Map<UUID, TacticalTabletSyncPayload.UnitTelemetry> unitMap = indexUnits(sync);
        updatePiPTextures(sync, unitMap, partialTick);

        List<Component> pendingTooltip = null;

        // 1. Main Dark Slate Beveled Chassis (#0F172A + #1E293B + #22D3EE Corner Brackets)
        g.fill(x, y, x + w, y + h, 0xFF0F172A);
        drawOutline(g, x, y, w, h, 0xFF283748);
        drawOutline(g, x + 1, y + 1, w - 2, h - 2, 0xFF1E293B);
        drawCornerBrackets(g, x, y, w, h, 7, 0xFF22D3EE);
        g.fill(x + 8, y + 1, x + w - 8, y + 2, 0xFF22D3EE);

        // 2. Top Header Telemetry Bar
        pendingTooltip = renderHeaderBar(g, x + 4, y + 3, w - 8, HEADER_H, sync, mouseX, mouseY, pendingTooltip);

        // 3. Left 2x2 Live Tactical Camera Feed Grid
        pendingTooltip = renderQuadCameraGrid(g, sync, unitMap, mouseX, mouseY, pendingTooltip);

        // 4. Right Fleet Management Sidebar
        pendingTooltip = renderFleetSidebar(g, sync, mouseX, mouseY, pendingTooltip);

        if (pendingTooltip != null && !pendingTooltip.isEmpty()) {
            g.setComponentTooltipForNextFrame(this.font, pendingTooltip, mouseX, mouseY);
        }
    }

    @Nullable
    private List<Component> renderHeaderBar(
            GuiGraphicsExtractor g,
            int hx, int hy, int hw, int hh,
            @Nullable TacticalTabletSyncPayload sync,
            int mouseX, int mouseY,
            @Nullable List<Component> pendingTooltip
    ) {
        g.fill(hx, hy, hx + hw, hy + hh, 0xFF111827);
        drawOutline(g, hx, hy, hw, hh, 0xFF1E3A5F);

        boolean powered = hasPower(sync);
        int fe = sync != null ? sync.tabletEnergy() : 0;
        int maxFe = sync != null ? Math.max(1, sync.tabletMaxEnergy()) : TacticalTabletItem.MAX_ENERGY;
        int fePct = Math.round((fe * 100.0F) / maxFe);
        int sigPct = sync != null ? sync.signalPct() : 0;
        boolean sigLinked = sync != null && sync.signalLinked();
        String owner = (sync != null && !sync.ownerName().isEmpty())
                ? sync.ownerName()
                : (minecraft != null && minecraft.player != null ? minecraft.player.getName().getString() : "---");
        BlockPos gps = sync != null ? sync.playerPos()
                : (minecraft != null && minecraft.player != null ? minecraft.player.blockPosition() : BlockPos.ZERO);

        // Row 1: Title on left, OWNER & GPS on right
        String titleStr = Component.translatable("gui.aioterminalmod.tactical_tablet.header").getString();
        g.text(font, titleStr, hx + 5, hy + 3, 0xFF22D3EE, false);

        String ownerGps = String.format(Locale.US, "GPS: %d, %d, %d  |  OWNER: %s",
                gps.getX(), gps.getY(), gps.getZ(), owner);
        int maxRightW = Math.max(80, hw - font.width(titleStr) - 16);
        ownerGps = PipRenderEngine.truncateToWidth(minecraft, ownerGps, maxRightW);
        g.text(font, ownerGps, hx + hw - 5 - font.width(ownerGps), hy + 3, 0xFFCBD5E1, false);

        // Divider
        g.fill(hx + 3, hy + 12, hx + hw - 3, hy + 13, 0xFF1E293B);

        // Row 2: Battery Icon + POWER readout on left, Signal Icon + SIGNAL readout on right
        int batIconIdx = !powered ? 3 : (fePct > 50 ? 0 : (fePct > 15 ? 1 : 2));
        g.blit(RenderPipelines.GUI_TEXTURED, WIDGETS_TEX,
                hx + 5, hy + 14, batIconIdx * 14.0F, 64.0F, 12, 9, WIDGETS_TEX_SIZE, WIDGETS_TEX_SIZE);

        String powerText = (sync != null && sync.creativePowered())
                ? Component.translatable("gui.aioterminalmod.tactical_tablet.power_creative").getString()
                : String.format(Locale.US, "POWER: %,d FE [%d%%]", fe, fePct);
        int powerCol = !powered ? 0xFFEF4444 : (fePct > 25 ? 0xFF22D3EE : 0xFFFBBF24);
        g.text(font, powerText, hx + 20, hy + 14, powerCol, false);

        // Inline slim power bar if space permits
        int barX = hx + 24 + font.width(powerText);
        int sigIconIdx = !powered ? 3 : (sigPct >= 85 ? 0 : (sigPct >= 60 ? 1 : 2));
        String sigState = !powered ? "NO POWER" : (sigLinked ? "LINKED" : "STANDBY");
        String sigText = String.format(Locale.US, "SIGNAL: %d%% [%s]", sigPct, sigState);
        int sigTextW = font.width(sigText);
        int sigRightStart = hx + hw - 6 - sigTextW - 15;
        if (sigRightStart - barX >= 28) {
            int barW = Math.min(54, sigRightStart - barX - 6);
            g.fill(barX, hy + 16, barX + barW, hy + 21, 0xFF070C15);
            drawOutline(g, barX, hy + 16, barW, 5, 0xFF283748);
            int fillW = Math.round((barW - 2) * Mth.clamp(fePct / 100.0F, 0.0F, 1.0F));
            if (fillW > 0) {
                g.fill(barX + 1, hy + 17, barX + 1 + fillW, hy + 20, powerCol);
            }
        }

        g.blit(RenderPipelines.GUI_TEXTURED, WIDGETS_TEX,
                sigRightStart, hy + 14, 64.0F + sigIconIdx * 14.0F, 64.0F, 12, 9, WIDGETS_TEX_SIZE, WIDGETS_TEX_SIZE);
        int sigCol = !powered ? 0xFFEF4444 : (sigLinked ? 0xFF34D399 : 0xFFFBBF24);
        g.text(font, sigText, sigRightStart + 15, hy + 14, sigCol, false);

        if (pendingTooltip == null && inside(mouseX, mouseY, hx + 4, hy + 13, 140, 10)) {
            pendingTooltip = List.of(
                    Component.translatable("tooltip.aioterminalmod.tactical_tablet.power_bar.title")
                            .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.translatable("tooltip.aioterminalmod.tactical_tablet.power_bar.drain",
                            TacticalTabletItem.STREAM_DRAIN_PER_TICK).withStyle(ChatFormatting.GRAY),
                    Component.translatable("tooltip.aioterminalmod.tactical_tablet.solar_charge")
                            .withStyle(ChatFormatting.YELLOW)
            );
        }
        return pendingTooltip;
    }

    @Nullable
    private List<Component> renderQuadCameraGrid(
            GuiGraphicsExtractor g,
            @Nullable TacticalTabletSyncPayload sync,
            Map<UUID, TacticalTabletSyncPayload.UnitTelemetry> unitMap,
            int mouseX, int mouseY,
            @Nullable List<Component> pendingTooltip
    ) {
        int gx = gridLeft();
        int gy = contentTop();
        int gw = gridWidth();
        int gh = contentHeight();
        int gap = 4;
        int tileW = (gw - gap) / 2;
        int tileH = (gh - gap) / 2;
        boolean powered = hasPower(sync);

        for (int i = 0; i < 4; i++) {
            int col = i % 2;
            int row = i / 2;
            int tx = gx + col * (tileW + gap);
            int ty = gy + row * (tileH + gap);
            int tw = (col == 1) ? (gw - tileW - gap) : tileW;
            int th = (row == 1) ? (gh - tileH - gap) : tileH;

            var unit = resolveCamUnit(sync, unitMap, i);
            boolean chipMissing = unit != null && unit.mindChipState() == TacticalTabletSyncPayload.CHIP_MISSING;

            int borderCol = !powered ? 0xFF7F1D1D : (chipMissing ? 0xFFEF4444 : 0xFF283748);
            g.fill(tx, ty, tx + tw, ty + th, 0xFF080D16);
            drawOutline(g, tx, ty, tw, th, borderCol);
            drawCornerBrackets(g, tx, ty, tw, th, 4, !powered ? 0xFFEF4444 : 0xFF22D3EE);

            // Tile Header (11px)
            g.fill(tx + 1, ty + 1, tx + tw - 1, ty + 12, 0xFF111B2B);
            boolean hovPrev = inside(mouseX, mouseY, tx + 1, ty + 1, 9, 11);
            boolean hovNext = inside(mouseX, mouseY, tx + tw - 10, ty + 1, 9, 11);
            g.text(font, "<", tx + 3, ty + 3, hovPrev ? 0xFF22D3EE : 0xFF7DD3FC, false);
            g.text(font, ">", tx + tw - 8, ty + 3, hovNext ? 0xFF22D3EE : 0xFF7DD3FC, false);

            String camId = "CAM-0" + (i + 1);
            if (unit != null) {
                String hdr = camId + " [" + unit.callsign() + "]";
                boolean liveLocal = unit.sameDimension() && minecraft != null && minecraft.level != null
                        && unit.entityId() >= 0 && minecraft.level.getEntity(unit.entityId()) != null;
                String rightBadge = !powered ? "OFF" : (liveLocal ? "LIVE" : "RLY");
                int badgeW = font.width(rightBadge) + 6;
                hdr = PipRenderEngine.truncateToWidth(minecraft, hdr, Math.max(24, tw - 20 - badgeW));
                g.text(font, hdr, tx + 11, ty + 3, 0xFFE2E8F0, false);

                // Pulsing LIVE dot + tag
                int badgeX = tx + tw - 10 - font.width(rightBadge);
                if (powered) {
                    boolean pulse = ((System.currentTimeMillis() / 450L) & 1L) == 0L;
                    int dotCol = liveLocal ? (pulse ? 0xFF34D399 : 0xFF059669) : 0xFFC084FC;
                    g.fill(badgeX - 5, ty + 5, badgeX - 2, ty + 8, dotCol);
                }
                g.text(font, rightBadge, badgeX, ty + 3,
                        !powered ? 0xFFEF4444 : (liveLocal ? 0xFF34D399 : 0xFFD8B4FE), false);
            } else {
                g.centeredText(font, camId + " // IDLE", tx + tw / 2, ty + 3, 0xFF64748B);
            }

            // Viewport rect
            int footerH = 24;
            int vx = tx + 2;
            int vy = ty + 13;
            int vw = tw - 4;
            int vh = Math.max(20, th - 13 - footerH - 1);

            g.fill(vx, vy, vx + vw, vy + vh, 0xFF060B12);

            if (!powered) {
                // Crisp NO POWER scanline overlay
                for (int sy = vy; sy < vy + vh; sy += 3) {
                    g.fill(vx, sy, vx + vw, sy + 1, 0x337F1D1D);
                }
                g.centeredText(font, Component.translatable("gui.aioterminalmod.tactical_tablet.no_power").getString(),
                        vx + vw / 2, vy + vh / 2 - 7, 0xFFEF4444);
                drawScaledTextCentered(g, Component.translatable("gui.aioterminalmod.tactical_tablet.charge_hint").getString(),
                        vx + vw / 2, vy + vh / 2 + 3, 0xFFFCA5A5, 0.72F);
            } else if (unit == null) {
                // Standby subtle reticle grid
                int cx = vx + vw / 2;
                int cy = vy + vh / 2;
                g.fill(vx + 6, cy, vx + vw - 6, cy + 1, 0x2222D3EE);
                g.fill(cx, vy + 4, cx + 1, vy + vh - 4, 0x2222D3EE);
                g.centeredText(font, Component.translatable("gui.aioterminalmod.tactical_tablet.no_unit").getString(),
                        cx, cy - 4, 0xFF475569);
            } else {
                // Render live PiP texture
                if (camHandles[i] != null) {
                    g.blit(RenderPipelines.GUI_TEXTURED, camHandles[i].getTextureId(),
                            vx, vy, 0.0F, 0.0F, vw, vh,
                            camHandles[i].getWidth(), camHandles[i].getHeight(),
                            camHandles[i].getWidth(), camHandles[i].getHeight());
                }
                PipRenderEngine.renderOverlays(g, minecraft, vx, vy, vw, vh, camResults[i], 0, true);

                // Top-left STATUS badge
                String statusBadge = unit.statusLabel();
                int stCol = getStatusColor(statusBadge);
                int stW = Math.min(vw - 4, Math.round(font.width(statusBadge) * 0.75F) + 6);
                g.fill(vx + 2, vy + 2, vx + 2 + stW, vy + 10, 0xB8080E16);
                drawOutline(g, vx + 2, vy + 2, stW, 8, stCol);
                drawScaledText(g, statusBadge, vx + 4, vy + 3, stCol, 0.75F);

                // Mind-Chip Readiness Badge on Mek Followers
                if (unit.mindChipState() != TacticalTabletSyncPayload.CHIP_NA) {
                    boolean online = unit.mindChipState() == TacticalTabletSyncPayload.CHIP_ONLINE;
                    String chipTxt = online
                            ? Component.translatable("gui.aioterminalmod.tactical_tablet.chip_online").getString()
                            : Component.translatable("gui.aioterminalmod.tactical_tablet.chip_missing").getString();
                    int chipCol = online ? 0xFF34D399 : 0xFFEF4444;
                    int chipW = Math.min(vw - 4, Math.round(font.width(chipTxt) * 0.72F) + 6);
                    g.fill(vx + 2, vy + 11, vx + 2 + chipW, vy + 19, online ? 0xB8062019 : 0xCC2A0909);
                    drawOutline(g, vx + 2, vy + 11, chipW, 8, chipCol);
                    drawScaledText(g, chipTxt, vx + 4, vy + 12, chipCol, 0.72F);
                }

                // Bottom-left GPS readout
                String gpsTxt = String.format(Locale.US, "GPS %d,%d,%d",
                        Mth.floor(unit.x()), Mth.floor(unit.y()), Mth.floor(unit.z()));
                int gpsW = Math.min(vw - 4, Math.round(font.width(gpsTxt) * 0.75F) + 5);
                g.fill(vx + 2, vy + vh - 9, vx + 2 + gpsW, vy + vh - 1, 0xAA080E16);
                drawScaledText(g, gpsTxt, vx + 4, vy + vh - 8, 0xFF7DD3FC, 0.75F);
            }

            // Tile Footer: Unit FE% bar + [ RECALL UNIT ] button
            int fy = ty + th - footerH;
            g.fill(tx + 1, fy, tx + tw - 1, ty + th - 1, 0xFF0D1524);

            int fePct = (unit != null && unit.maxEnergy() > 0)
                    ? Mth.clamp(Math.round((unit.energy() * 100.0F) / unit.maxEnergy()), 0, 100) : 0;
            drawScaledText(g, "FE", tx + 3, fy + 2, 0xFF94A3B8, 0.75F);
            int uBarX = tx + 16;
            int uBarW = tw - 42;
            g.fill(uBarX, fy + 2, uBarX + uBarW, fy + 8, 0xFF060A12);
            drawOutline(g, uBarX, fy + 2, uBarW, 6, 0xFF283748);
            if (unit != null && fePct > 0) {
                int fillW = Math.round((uBarW - 2) * (fePct / 100.0F));
                int fCol = fePct > 50 ? 0xFF22D3EE : (fePct > 15 ? 0xFFFBBF24 : 0xFFEF4444);
                g.fill(uBarX + 1, fy + 3, uBarX + 1 + fillW, fy + 7, fCol);
            }
            String pctStr = unit != null ? (fePct + "%") : "--%";
            drawScaledText(g, pctStr, tx + tw - 23, fy + 2, unit != null ? 0xFFCBD5E1 : 0xFF475569, 0.75F);

            // [ RECALL UNIT ] button
            int rbX = tx + 3;
            int rbY = fy + 10;
            int rbW = tw - 6;
            int rbH = 12;
            boolean canRecall = powered && unit != null;
            boolean hovRecall = canRecall && inside(mouseX, mouseY, rbX, rbY, rbW, rbH);
            int btnBg = !canRecall ? 0xFF0B111C : (hovRecall ? 0xFF1E3A5F : 0xFF132238);
            int btnBd = !canRecall ? 0xFF1E293B : (hovRecall ? 0xFF22D3EE : 0xFF334155);
            g.fill(rbX, rbY, rbX + rbW, rbY + rbH, btnBg);
            drawOutline(g, rbX, rbY, rbW, rbH, btnBd);
            String recallLbl = Component.translatable("gui.aioterminalmod.tactical_tablet.recall_unit").getString();
            drawScaledTextCentered(g, recallLbl, rbX + rbW / 2, rbY + 3,
                    !canRecall ? 0xFF475569 : (hovRecall ? 0xFFFFFFFF : 0xFF22D3EE), 0.80F);

            // Tooltips
            if (pendingTooltip == null) {
                if (hovPrev) {
                    pendingTooltip = List.of(Component.translatable("tooltip.aioterminalmod.tactical_tablet.prev_cam")
                            .withStyle(ChatFormatting.AQUA));
                } else if (hovNext) {
                    pendingTooltip = List.of(Component.translatable("tooltip.aioterminalmod.tactical_tablet.next_cam")
                            .withStyle(ChatFormatting.AQUA));
                } else if (inside(mouseX, mouseY, rbX, rbY, rbW, rbH)) {
                    if (canRecall) {
                        pendingTooltip = List.of(
                                Component.translatable("tooltip.aioterminalmod.tactical_tablet.recall_unit.title", unit.callsign())
                                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                                Component.translatable("tooltip.aioterminalmod.tactical_tablet.recall_unit.desc")
                                        .withStyle(ChatFormatting.GRAY)
                        );
                    } else if (!powered) {
                        pendingTooltip = List.of(Component.translatable("message.aioterminalmod.tactical_tablet.no_power")
                                .withStyle(ChatFormatting.RED));
                    }
                } else if (unit != null && inside(mouseX, mouseY, vx, vy, vw, vh)) {
                    pendingTooltip = buildUnitTooltip(unit);
                }
            }
        }
        return pendingTooltip;
    }

    @Nullable
    private List<Component> renderFleetSidebar(
            GuiGraphicsExtractor g,
            @Nullable TacticalTabletSyncPayload sync,
            int mouseX, int mouseY,
            @Nullable List<Component> pendingTooltip
    ) {
        int sx = sidebarLeft();
        int sy = contentTop();
        int sw = this.sidebarW;
        int sh = contentHeight();
        boolean powered = hasPower(sync);

        g.fill(sx, sy, sx + sw, sy + sh, 0xFF0B111E);
        drawOutline(g, sx, sy, sw, sh, 0xFF1E293B);
        drawCornerBrackets(g, sx, sy, sw, sh, 5, 0xFF22D3EE);

        int innerX = sx + 4;
        int innerW = sw - 8;

        // 1. RECALL ALL UNITS (Amber/Gold Hazard-Striped Button)
        int raY = recallAllY();
        int raH = recallAllH();
        boolean hovRecallAll = inside(mouseX, mouseY, innerX, raY, innerW, raH);
        float texV = !powered ? 40.0F : (hovRecallAll ? 20.0F : 0.0F);
        g.blit(RenderPipelines.GUI_TEXTURED, WIDGETS_TEX,
                innerX, raY, 0.0F, texV, innerW, raH, 128, 18, WIDGETS_TEX_SIZE, WIDGETS_TEX_SIZE);
        String recallAllText = Component.translatable("gui.aioterminalmod.tactical_tablet.recall_all").getString();
        drawScaledTextCentered(g, recallAllText, innerX + innerW / 2, raY + 5,
                !powered ? 0xFF64748B : (hovRecallAll ? 0xFFFFFFFF : 0xFFFDE68A), 0.82F);

        if (pendingTooltip == null && hovRecallAll) {
            pendingTooltip = List.of(
                    Component.translatable("tooltip.aioterminalmod.tactical_tablet.recall_all.title")
                            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                    Component.translatable("tooltip.aioterminalmod.tactical_tablet.recall_all.desc")
                            .withStyle(ChatFormatting.GRAY)
            );
        }

        // 2. FLEET STATUS // ACTIVE Scrollable Roster
        List<TacticalTabletSyncPayload.UnitTelemetry> units = sync != null ? sync.units() : List.of();
        String rosterHdr = Component.translatable("gui.aioterminalmod.tactical_tablet.fleet_status", units.size()).getString();
        drawScaledText(g, rosterHdr, innerX, rosterHeaderY() + 1, 0xFF22D3EE, 0.78F);

        int rTop = rosterTop();
        int rH = rosterHeight();
        int sbW = 5;
        int listW = innerW - sbW - 2;

        g.fill(innerX, rTop, innerX + listW, rTop + rH, 0xFF070B14);
        drawOutline(g, innerX, rTop, listW, rH, 0xFF1E293B);

        int maxScroll = maxRosterScroll(units.size());
        rosterScrollPx = Mth.clamp(rosterScrollPx, 0, maxScroll);

        g.enableScissor(innerX + 1, rTop + 1, innerX + listW - 1, rTop + rH - 1);
        if (units.isEmpty()) {
            drawScaledTextCentered(g, Component.translatable("gui.aioterminalmod.tactical_tablet.no_active_units").getString(),
                    innerX + listW / 2, rTop + rH / 2 - 3, 0xFF475569, 0.75F);
        } else {
            for (int i = 0; i < units.size(); i++) {
                var u = units.get(i);
                int ry = rTop + 1 + i * ROW_H - rosterScrollPx;
                if (ry + ROW_H < rTop || ry > rTop + rH) continue;

                boolean rowHover = inside(mouseX, mouseY, innerX + 1, Math.max(rTop + 1, ry),
                        listW - 2, Math.min(rTop + rH - 1, ry + ROW_H) - Math.max(rTop + 1, ry));
                int rowBg = rowHover ? 0xFF152236 : ((i % 2 == 0) ? 0xFF0B1220 : 0xFF0D1627);
                g.fill(innerX + 1, ry, innerX + listW - 1, ry + ROW_H - 1, rowBg);

                // Mini unit silhouette icon (10x10 from 12x12 sprite)
                int iconKind = Mth.clamp(u.unitKind(), 0, 4);
                g.blit(RenderPipelines.GUI_TEXTURED, WIDGETS_TEX,
                        innerX + 3, ry + 2, iconKind * 14.0F, 80.0F, 10, 10, 12, 12, WIDGETS_TEX_SIZE, WIDGETS_TEX_SIZE);

                // Per-unit RECALL button on right
                int btnW = 28;
                int btnH = 11;
                int btnX = innerX + listW - btnW - 2;
                int btnY = ry + 2;
                boolean hovUnitRcl = powered && rowHover && inside(mouseX, mouseY, btnX, btnY, btnW, btnH);
                g.fill(btnX, btnY, btnX + btnW, btnY + btnH,
                        !powered ? 0xFF0F172A : (hovUnitRcl ? 0xFF92400E : 0xFF1E293B));
                drawOutline(g, btnX, btnY, btnW, btnH,
                        !powered ? 0xFF1E293B : (hovUnitRcl ? 0xFFFBBF24 : 0xFF334155));
                drawScaledTextCentered(g, Component.translatable("gui.aioterminalmod.tactical_tablet.recall_short").getString(),
                        btnX + btnW / 2, btnY + 3, !powered ? 0xFF475569 : (hovUnitRcl ? 0xFFFFFFFF : 0xFFFBBF24), 0.70F);

                // Callsign + Mode on top line, HP% + FE% on bottom line
                int hpPct = u.maxHp() > 0 ? Mth.clamp(Math.round((u.hp() * 100.0F) / u.maxHp()), 0, 100) : 0;
                int fePct = u.maxEnergy() > 0 ? Mth.clamp(Math.round((u.energy() * 100.0F) / u.maxEnergy()), 0, 100) : 0;
                int accent = getUnitAccent(u.unitKind());
                String topLine = u.callsign() + " " + abbreviateMode(u.statusLabel());
                drawScaledText(g, topLine, innerX + 15, ry + 1, accent, 0.72F);
                String subLine = String.format(Locale.US, "HP:%d%% FE:%d%%", hpPct, fePct);
                drawScaledText(g, subLine, innerX + 15, ry + 8, 0xFF94A3B8, 0.68F);

                if (pendingTooltip == null && rowHover) {
                    if (inside(mouseX, mouseY, btnX, btnY, btnW, btnH)) {
                        pendingTooltip = List.of(
                                Component.translatable("tooltip.aioterminalmod.tactical_tablet.recall_unit.title", u.callsign())
                                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                                Component.translatable("tooltip.aioterminalmod.tactical_tablet.recall_unit.desc")
                                        .withStyle(ChatFormatting.GRAY)
                        );
                    } else {
                        pendingTooltip = buildUnitTooltip(u);
                    }
                }
            }
        }
        g.disableScissor();

        // Cyan/Slate Scrollbar
        int sbX = innerX + listW + 2;
        g.fill(sbX, rTop, sbX + sbW, rTop + rH, 0xFF0A111D);
        drawOutline(g, sbX, rTop, sbW, rH, 0xFF1E293B);
        if (maxScroll > 0) {
            int trackH = rH - 2;
            int thumbH = Math.max(12, Math.round(trackH * ((float) rH / (units.size() * ROW_H))));
            int thumbY = rTop + 1 + Math.round((trackH - thumbH) * ((float) rosterScrollPx / maxScroll));
            boolean hovSb = inside(mouseX, mouseY, sbX, rTop, sbW, rH);
            g.fill(sbX + 1, thumbY, sbX + sbW - 1, thumbY + thumbH,
                    (draggingScrollbar || hovSb) ? 0xFF22D3EE : 0xFF0E7490);
        } else {
            g.fill(sbX + 1, rTop + 1, sbX + sbW - 1, rTop + rH - 1, 0xFF1E293B);
        }

        // 3. FLEET ORDERS (4 Distinct Server-Authoritative Buttons)
        drawScaledText(g, Component.translatable("gui.aioterminalmod.tactical_tablet.fleet_orders").getString(),
                innerX, ordersHeaderY() + 1, 0xFF22D3EE, 0.78F);

        int oTop = ordersTop();
        int oGap = 2;
        int oBtnW = (innerW - oGap) / 2;
        int oBtnH = 14;
        String[] orderLabels = {
                Component.translatable("gui.aioterminalmod.tactical_tablet.order.rally_short").getString(),
                Component.translatable("gui.aioterminalmod.tactical_tablet.order.hold_short").getString(),
                Component.translatable("gui.aioterminalmod.tactical_tablet.order.guard_short").getString(),
                Component.translatable("gui.aioterminalmod.tactical_tablet.order.charge_short").getString()
        };
        String[] orderTipTitles = {
                "tooltip.aioterminalmod.tactical_tablet.order.rally.title",
                "tooltip.aioterminalmod.tactical_tablet.order.hold.title",
                "tooltip.aioterminalmod.tactical_tablet.order.guard.title",
                "tooltip.aioterminalmod.tactical_tablet.order.charge.title"
        };
        String[] orderTipDescs = {
                "tooltip.aioterminalmod.tactical_tablet.order.rally.desc",
                "tooltip.aioterminalmod.tactical_tablet.order.hold.desc",
                "tooltip.aioterminalmod.tactical_tablet.order.guard.desc",
                "tooltip.aioterminalmod.tactical_tablet.order.charge.desc"
        };
        int[] orderAccents = {0xFF22D3EE, 0xFFFBBF24, 0xFF38BDF8, 0xFF34D399};

        for (int i = 0; i < 4; i++) {
            int col = i % 2;
            int row = i / 2;
            int bx = innerX + col * (oBtnW + oGap);
            int by = oTop + row * (oBtnH + oGap);
            int bw = (col == 1) ? (innerW - oBtnW - oGap) : oBtnW;
            boolean hov = powered && inside(mouseX, mouseY, bx, by, bw, oBtnH);

            g.fill(bx, by, bx + bw, by + oBtnH, !powered ? 0xFF0A101B : (hov ? 0xFF1B334E : 0xFF111C2E));
            drawOutline(g, bx, by, bw, oBtnH, !powered ? 0xFF1E293B : (hov ? orderAccents[i] : 0xFF2C3E57));
            drawScaledTextCentered(g, orderLabels[i], bx + bw / 2, by + 4,
                    !powered ? 0xFF475569 : (hov ? 0xFFFFFFFF : orderAccents[i]), 0.72F);

            if (pendingTooltip == null && inside(mouseX, mouseY, bx, by, bw, oBtnH)) {
                pendingTooltip = List.of(
                        Component.translatable(orderTipTitles[i]).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                        Component.translatable(orderTipDescs[i]).withStyle(ChatFormatting.GRAY)
                );
            }
        }

        // 4. FORMATION PRESET (FREE | WEDGE | RING | LINE)
        drawScaledText(g, Component.translatable("gui.aioterminalmod.tactical_tablet.formation_preset").getString(),
                innerX, formationHeaderY() + 1, 0xFF22D3EE, 0.78F);

        int fTop = formationTop();
        int fH = 14;
        int fGap = 2;
        int fBtnW = (innerW - fGap * 3) / 4;
        int activeFormation = sync != null ? sync.formationIndex() : 0;
        SquadFormation[] formations = SquadFormation.values();

        for (int i = 0; i < formations.length; i++) {
            int bx = innerX + i * (fBtnW + fGap);
            int bw = (i == 3) ? (innerW - 3 * (fBtnW + fGap)) : fBtnW;
            boolean selected = (activeFormation == i);
            boolean hov = powered && inside(mouseX, mouseY, bx, fTop, bw, fH);

            int bg = !powered ? 0xFF0A101B
                    : (selected ? 0xFF084C61 : (hov ? 0xFF1A2F47 : 0xFF111C2E));
            int bd = !powered ? 0xFF1E293B
                    : (selected ? 0xFF22D3EE : (hov ? 0xFF7DD3FC : 0xFF2C3E57));
            int fg = !powered ? 0xFF475569
                    : (selected ? 0xFFFFFFFF : (hov ? 0xFFE2E8F0 : 0xFF94A3B8));

            g.fill(bx, fTop, bx + bw, fTop + fH, bg);
            drawOutline(g, bx, fTop, bw, fH, bd);
            if (selected && powered) {
                g.fill(bx + 1, fTop + 1, bx + bw - 1, fTop + 2, 0xFF22D3EE);
            }
            drawScaledTextCentered(g, formations[i].getShortLabel(), bx + bw / 2, fTop + 4, fg, 0.75F);

            if (pendingTooltip == null && inside(mouseX, mouseY, bx, fTop, bw, fH)) {
                pendingTooltip = List.of(
                        Component.translatable("tooltip.aioterminalmod.tactical_tablet.formation.title",
                                formations[i].getDisplayName()).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                        Component.translatable("tooltip.aioterminalmod.tactical_tablet.formation." + formations[i].getId())
                                .withStyle(ChatFormatting.GRAY)
                );
            }
        }

        // 5. LIVE TELEMETRY LOG (Rolling 4-6 lines)
        drawScaledText(g, Component.translatable("gui.aioterminalmod.tactical_tablet.telemetry_log").getString(),
                innerX, logHeaderY() + 1, 0xFF94A3B8, 0.72F);

        int lTop = logTop();
        int lBot = logBottom();
        int lH = Math.max(18, lBot - lTop);
        g.fill(innerX, lTop, innerX + innerW, lTop + lH, 0xFF050810);
        drawOutline(g, innerX, lTop, innerW, lH, 0xFF1E293B);

        List<String> logs = sync != null ? sync.telemetryLog() : List.of();
        g.enableScissor(innerX + 2, lTop + 1, innerX + innerW - 2, lTop + lH - 1);
        if (logs.isEmpty()) {
            drawScaledText(g, Component.translatable("gui.aioterminalmod.tactical_tablet.log_ready").getString(),
                    innerX + 3, lTop + 3, 0xFF475569, 0.66F);
        } else {
            int lineH = 6;
            int maxLines = Math.max(1, (lH - 3) / lineH);
            int start = Math.max(0, logs.size() - maxLines);
            for (int i = start; i < logs.size(); i++) {
                String line = logs.get(i);
                int ly = lTop + 2 + (i - start) * lineH;
                int col = 0xFF7DD3FC;
                if (line.contains("NO POWER") || line.contains("Low FE") || line.contains("blocked") || line.contains("No Charge")) {
                    col = 0xFFF87171;
                } else if (line.contains("recalled") || line.contains("Recalled") || line.contains("linked")) {
                    col = 0xFF34D399;
                } else if (line.contains("Formation")) {
                    col = 0xFF22D3EE;
                }
                drawScaledText(g, line, innerX + 3, ly, col, 0.65F);
            }
        }
        g.disableScissor();

        return pendingTooltip;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            double mx = event.x();
            double my = event.y();
            TacticalTabletSyncPayload sync = latestSync;
            Map<UUID, TacticalTabletSyncPayload.UnitTelemetry> unitMap = indexUnits(sync);

            // 1. Camera Grid clicks (<, >, [ RECALL UNIT ])
            int gx = gridLeft();
            int gy = contentTop();
            int gw = gridWidth();
            int gh = contentHeight();
            int gap = 4;
            int tileW = (gw - gap) / 2;
            int tileH = (gh - gap) / 2;

            for (int i = 0; i < 4; i++) {
                int col = i % 2;
                int row = i / 2;
                int tx = gx + col * (tileW + gap);
                int ty = gy + row * (tileH + gap);
                int tw = (col == 1) ? (gw - tileW - gap) : tileW;
                int th = (row == 1) ? (gh - tileH - gap) : tileH;

                if (inside(mx, my, tx + 1, ty + 1, 9, 11)) {
                    playClick();
                    ClientPacketDistributor.sendToServer(new TacticalTabletActionPayload(
                            TacticalTabletActionPayload.ACTION_CYCLE_CAM_SLOT, i, -1, TacticalTabletActionPayload.ZERO_UUID));
                    return true;
                }
                if (inside(mx, my, tx + tw - 10, ty + 1, 9, 11)) {
                    playClick();
                    ClientPacketDistributor.sendToServer(new TacticalTabletActionPayload(
                            TacticalTabletActionPayload.ACTION_CYCLE_CAM_SLOT, i, 1, TacticalTabletActionPayload.ZERO_UUID));
                    return true;
                }
                int fy = ty + th - 24;
                if (inside(mx, my, tx + 3, fy + 10, tw - 6, 12)) {
                    var unit = resolveCamUnit(sync, unitMap, i);
                    if (unit != null) {
                        playClick();
                        ClientPacketDistributor.sendToServer(new TacticalTabletActionPayload(
                                TacticalTabletActionPayload.ACTION_RECALL_UNIT, unit.entityUuid()));
                        return true;
                    }
                }
            }

            // 2. Sidebar clicks
            int innerX = sidebarLeft() + 4;
            int innerW = this.sidebarW - 8;

            // RECALL ALL UNITS
            if (inside(mx, my, innerX, recallAllY(), innerW, recallAllH())) {
                playClick();
                ClientPacketDistributor.sendToServer(new TacticalTabletActionPayload(
                        TacticalTabletActionPayload.ACTION_RECALL_ALL));
                return true;
            }

            // Scrollable Roster & Scrollbar
            List<TacticalTabletSyncPayload.UnitTelemetry> units = sync != null ? sync.units() : List.of();
            int rTop = rosterTop();
            int rH = rosterHeight();
            int sbW = 5;
            int listW = innerW - sbW - 2;
            int sbX = innerX + listW + 2;

            if (inside(mx, my, sbX, rTop, sbW, rH) && maxRosterScroll(units.size()) > 0) {
                draggingScrollbar = true;
                updateScrollFromMouseY(my, units.size());
                return true;
            }

            if (inside(mx, my, innerX + 1, rTop + 1, listW - 2, rH - 2)) {
                int relY = (int) (my - (rTop + 1)) + rosterScrollPx;
                int idx = relY / ROW_H;
                if (idx >= 0 && idx < units.size()) {
                    var u = units.get(idx);
                    int btnW = 28;
                    int btnX = innerX + listW - btnW - 2;
                    playClick();
                    if (mx >= btnX && mx <= btnX + btnW) {
                        ClientPacketDistributor.sendToServer(new TacticalTabletActionPayload(
                                TacticalTabletActionPayload.ACTION_RECALL_UNIT, u.entityUuid()));
                    } else {
                        ClientPacketDistributor.sendToServer(new TacticalTabletActionPayload(
                                TacticalTabletActionPayload.ACTION_PIN_UNIT_TO_CAM, -1, 0, u.entityUuid()));
                    }
                    return true;
                }
            }

            // FLEET ORDERS (4 buttons)
            int oTop = ordersTop();
            int oGap = 2;
            int oBtnW = (innerW - oGap) / 2;
            int oBtnH = 14;
            int[] orderActions = {
                    TacticalTabletActionPayload.ACTION_ORDER_RALLY,
                    TacticalTabletActionPayload.ACTION_ORDER_HOLD,
                    TacticalTabletActionPayload.ACTION_ORDER_GUARD,
                    TacticalTabletActionPayload.ACTION_ORDER_CHARGE
            };
            for (int i = 0; i < 4; i++) {
                int col = i % 2;
                int row = i / 2;
                int bx = innerX + col * (oBtnW + oGap);
                int by = oTop + row * (oBtnH + oGap);
                int bw = (col == 1) ? (innerW - oBtnW - oGap) : oBtnW;
                if (inside(mx, my, bx, by, bw, oBtnH)) {
                    playClick();
                    ClientPacketDistributor.sendToServer(new TacticalTabletActionPayload(orderActions[i]));
                    return true;
                }
            }

            // FORMATION PRESETS (FREE | WEDGE | RING | LINE)
            int fTop = formationTop();
            int fH = 14;
            int fGap = 2;
            int fBtnW = (innerW - fGap * 3) / 4;
            for (int i = 0; i < 4; i++) {
                int bx = innerX + i * (fBtnW + fGap);
                int bw = (i == 3) ? (innerW - 3 * (fBtnW + fGap)) : fBtnW;
                if (inside(mx, my, bx, fTop, bw, fH)) {
                    playClick();
                    ClientPacketDistributor.sendToServer(new TacticalTabletActionPayload(
                            TacticalTabletActionPayload.ACTION_SET_FORMATION, i));
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (draggingScrollbar && latestSync != null) {
            updateScrollFromMouseY(event.y(), latestSync.units().size());
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingScrollbar) {
            draggingScrollbar = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int innerX = sidebarLeft() + 4;
        int innerW = this.sidebarW - 8;
        if (inside(mouseX, mouseY, innerX, rosterTop(), innerW, rosterHeight()) && latestSync != null) {
            int max = maxRosterScroll(latestSync.units().size());
            if (max > 0) {
                rosterScrollPx = Mth.clamp(rosterScrollPx - (int) Math.round(scrollY * ROW_H), 0, max);
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void updateScrollFromMouseY(double my, int unitCount) {
        int max = maxRosterScroll(unitCount);
        if (max <= 0) {
            rosterScrollPx = 0;
            return;
        }
        float frac = (float) Mth.clamp((my - rosterTop()) / Math.max(1.0, rosterHeight()), 0.0, 1.0);
        rosterScrollPx = Math.round(frac * max);
    }

    // ---- Drawing & Formatting Utilities ----

    private void drawScaledText(GuiGraphicsExtractor g, String text, int x, int y, int color, float scale) {
        g.pose().pushMatrix();
        g.pose().translate((float) x, (float) y);
        g.pose().scale(scale, scale);
        g.text(font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    private void drawScaledTextCentered(GuiGraphicsExtractor g, String text, int centerX, int y, int color, float scale) {
        int w = font.width(text);
        g.pose().pushMatrix();
        g.pose().translate((float) centerX - (w * scale) * 0.5F, (float) y);
        g.pose().scale(scale, scale);
        g.text(font, text, 0, 0, color, false);
        g.pose().popMatrix();
    }

    private static void drawOutline(GuiGraphicsExtractor g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static void drawCornerBrackets(GuiGraphicsExtractor g, int x, int y, int w, int h, int len, int color) {
        // Top-left
        g.fill(x, y, x + len, y + 1, color);
        g.fill(x, y, x + 1, y + len, color);
        // Top-right
        g.fill(x + w - len, y, x + w, y + 1, color);
        g.fill(x + w - 1, y, x + w, y + len, color);
        // Bottom-left
        g.fill(x, y + h - 1, x + len, y + h, color);
        g.fill(x, y + h - len, x + 1, y + h, color);
        // Bottom-right
        g.fill(x + w - len, y + h - 1, x + w, y + h, color);
        g.fill(x + w - 1, y + h - len, x + w, y + h, color);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static int getUnitAccent(int kind) {
        return switch (kind) {
            case TacticalTabletSyncPayload.KIND_SECURITY_DRONE -> 0xFFF87171;
            case TacticalTabletSyncPayload.KIND_SCOUT_DRONE -> 0xFF22D3EE;
            case TacticalTabletSyncPayload.KIND_REPAIR_DRONE -> 0xFF34D399;
            case TacticalTabletSyncPayload.KIND_CONSTRUCTOR_ROBOT -> 0xFFFBBF24;
            default -> 0xFF38BDF8;
        };
    }

    private static int getStatusColor(String status) {
        if (status == null) return 0xFF94A3B8;
        if (status.contains("COMBAT") || status.contains("MISSING") || status.contains("DEPLETED") || status.contains("NO CELL")) {
            return 0xFFEF4444;
        }
        if (status.contains("REPAIR") || status.contains("CHARG") || status.contains("BUILDING") || status.contains("ACTIVE")) {
            return 0xFF34D399;
        }
        if (status.contains("HOLD") || status.contains("HOVER") || status.contains("STANDBY") || status.contains("PAD")) {
            return 0xFFFBBF24;
        }
        return 0xFF22D3EE;
    }

    private static String abbreviateMode(String mode) {
        if (mode == null) return "";
        return switch (mode) {
            case "REPAIR / READY" -> "REPAIR";
            case "RETURN PAD" -> "CHG-PAD";
            case "CHIP MISSING" -> "NO CHIP";
            default -> mode.length() > 8 ? mode.substring(0, 8) : mode;
        };
    }

    private static List<Component> buildUnitTooltip(TacticalTabletSyncPayload.UnitTelemetry u) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal("[" + u.callsign() + "] " + u.displayName())
                .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        lines.add(Component.translatable("tooltip.aioterminalmod.tactical_tablet.unit.status", u.statusLabel())
                .withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("tooltip.aioterminalmod.tactical_tablet.unit.hp",
                Math.round(u.hp()), Math.round(u.maxHp())).withStyle(ChatFormatting.GREEN));
        lines.add(Component.translatable("tooltip.aioterminalmod.tactical_tablet.unit.fe",
                String.format(Locale.US, "%,d", u.energy()),
                String.format(Locale.US, "%,d", u.maxEnergy())).withStyle(ChatFormatting.AQUA));
        if (u.mindChipState() != TacticalTabletSyncPayload.CHIP_NA) {
            boolean online = u.mindChipState() == TacticalTabletSyncPayload.CHIP_ONLINE;
            lines.add(Component.translatable(online
                            ? "tooltip.aioterminalmod.tactical_tablet.unit.chip_ok"
                            : "tooltip.aioterminalmod.tactical_tablet.unit.chip_missing")
                    .withStyle(online ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        lines.add(Component.translatable("tooltip.aioterminalmod.tactical_tablet.unit.gps",
                u.dimension(), Mth.floor(u.x()), Mth.floor(u.y()), Mth.floor(u.z())).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.aioterminalmod.tactical_tablet.unit.pin_hint")
                .withStyle(ChatFormatting.DARK_GRAY));
        return lines;
    }
}
