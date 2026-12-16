package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.client.render.BodycamPipClientRenderer;
import com.cosmicchew.terminalmod.client.render.PipRenderEngine;
import com.cosmicchew.terminalmod.client.render.PipStreamPool;
import com.cosmicchew.terminalmod.config.ClientConfig;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.cosmicchew.terminalmod.item.BodycamLinkData;
import com.cosmicchew.terminalmod.item.BodycamVisionMode;
import com.cosmicchew.terminalmod.item.SurveillanceSnapshotData;
import com.cosmicchew.terminalmod.menu.AioTacticalTableMenu;
import com.cosmicchew.terminalmod.network.TacticalTableActionPayload;
import com.cosmicchew.terminalmod.network.TacticalTablePilotInputPayload;
import com.cosmicchew.terminalmod.network.TacticalTableSnapshotCapturePayload;
import com.cosmicchew.terminalmod.network.TacticalTableSyncPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * AIO Tactical Table Console UI:
 * - Tab 0: 2x2 Multi-Feed Live Surveillance Grid (up to 4 simultaneous decoupled PiP feeds)
 * - Tab 1: Focused Single-Feed View with Vision/Zoom/Callouts/Motion Arm/Pin-to-Helmet,
 *          Storage Drive Snapshot Capture, Scout Drone Remote WASD/Mouse Steering,
 *          and Interactive Waypoint / Patrol Route Assignment (Loiter / Loop / Ping-Pong + Drive Presets)
 * - Tab 2: Storage Drive Snapshot Archive Gallery with decoded RGB565 preview & delete controls
 */
public class AioTacticalTableScreen extends AbstractContainerScreen<AioTacticalTableMenu> {
    private static final int TAB_GRID = 0;
    private static final int TAB_FOCUS = 1;
    private static final int TAB_SNAPSHOTS = 2;

    @Nullable
    private static TacticalTableSyncPayload latestSync = null;
    private static boolean wasAlertActive = false;
    private static long lastAlertChimeMs = 0L;

    private int activeTab = TAB_GRID;
    private final PipStreamPool.StreamHandle[] gridHandles = new PipStreamPool.StreamHandle[4];
    private final PipRenderEngine.RenderResult[] gridResults = new PipRenderEngine.RenderResult[4];
    private final int[][] cachedRemotePixels = new int[4][];
    private final int[] cachedRemoteW = new int[4];
    private final int[] cachedRemoteH = new int[4];

    @Nullable private PipStreamPool.StreamHandle focusHandle = null;
    private PipRenderEngine.RenderResult focusResult = PipRenderEngine.RenderResult.EMPTY;
    @Nullable private PipStreamPool.StreamHandle snapshotHandle = null;
    private String renderedSnapshotId = "";

    private long lastRenderMs = 0L;
    private boolean draggingPilotLook = false;
    private double lastDragX = 0.0;
    private double lastDragY = 0.0;
    private float pendingYawDelta = 0.0F;
    private float pendingPitchDelta = 0.0F;
    private int snapshotScroll = 0;
    private int presetLoadCycle = 0;

    public AioTacticalTableScreen(AioTacticalTableMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, AioTacticalTableMenu.SCREEN_W, AioTacticalTableMenu.SCREEN_H);
        for (int i = 0; i < 4; i++) {
            gridResults[i] = PipRenderEngine.RenderResult.EMPTY;
            cachedRemotePixels[i] = new int[0];
        }
    }

    public static void clearClientCache() {
        latestSync = null;
        wasAlertActive = false;
        lastAlertChimeMs = 0L;
    }

    public static void onSyncReceived(TacticalTableSyncPayload payload) {
        latestSync = payload;
        if (payload != null && payload.alertActive() && !wasAlertActive && ClientConfig.isBodycamMotionAlertSound()) {
            long now = System.currentTimeMillis();
            if (now - lastAlertChimeMs > 3000L) {
                lastAlertChimeMs = now;
                Minecraft mc = Minecraft.getInstance();
                if (mc != null && mc.getSoundManager() != null) {
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.5F, 0.35F));
                }
            }
        }
        wasAlertActive = payload != null && payload.alertActive();
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - this.imageWidth) / 2;
        this.topPos = (this.height - this.imageHeight) / 2;
        sendAction(TacticalTableActionPayload.ACTION_REQUEST_REFRESH, 0, 0, TacticalTableActionPayload.ZERO_UUID, "");
    }

    @Override
    public void removed() {
        super.removed();
        releaseAllHandles();
    }

    private void releaseGridHandles() {
        for (int i = 0; i < 4; i++) {
            if (gridHandles[i] != null) {
                PipStreamPool.release(gridHandles[i]);
                gridHandles[i] = null;
            }
        }
    }

    private void releaseFocusHandle() {
        if (focusHandle != null) {
            PipStreamPool.release(focusHandle);
            focusHandle = null;
        }
    }

    private void releaseSnapshotHandle() {
        if (snapshotHandle != null) {
            PipStreamPool.release(snapshotHandle);
            snapshotHandle = null;
        }
        renderedSnapshotId = "";
    }

    private void releaseAllHandles() {
        releaseGridHandles();
        releaseFocusHandle();
        releaseSnapshotHandle();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        TacticalTableSyncPayload sync = getCurrentSync();
        if (sync == null || minecraft == null) return;

        // Send real-time Remote Pilot WASD + Space/Shift + Mouse look inputs while piloting
        if (activeTab == TAB_FOCUS && sync.remotePilotOwnedByViewer() && !isZero(sync.remotePilotDroneUuid())) {
            var win = minecraft.getWindow();
            float fwd = 0.0F;
            float strafe = 0.0F;
            float vert = 0.0F;
            if (InputConstants.isKeyDown(win, GLFW.GLFW_KEY_W)) fwd += 1.0F;
            if (InputConstants.isKeyDown(win, GLFW.GLFW_KEY_S)) fwd -= 1.0F;
            if (InputConstants.isKeyDown(win, GLFW.GLFW_KEY_D)) strafe += 1.0F;
            if (InputConstants.isKeyDown(win, GLFW.GLFW_KEY_A)) strafe -= 1.0F;
            if (InputConstants.isKeyDown(win, GLFW.GLFW_KEY_SPACE)) vert += 1.0F;
            if (InputConstants.isKeyDown(win, GLFW.GLFW_KEY_LEFT_SHIFT)) vert -= 1.0F;

            float yd = pendingYawDelta;
            float pd = pendingPitchDelta;
            pendingYawDelta = 0.0F;
            pendingPitchDelta = 0.0F;

            ClientPacketDistributor.sendToServer(new TacticalTablePilotInputPayload(
                    menu.getTablePos(), sync.remotePilotDroneUuid(), fwd, strafe, vert, yd, pd
            ));
        }
    }

    @Nullable
    private TacticalTableSyncPayload getCurrentSync() {
        if (latestSync != null && latestSync.tablePos().equals(menu.getTablePos())) {
            return latestSync;
        }
        return null;
    }

    private void sendAction(int action, int a, int b, UUID target, String text) {
        ClientPacketDistributor.sendToServer(new TacticalTableActionPayload(
                menu.getTablePos(), action, a, b, target != null ? target : TacticalTableActionPayload.ZERO_UUID, text != null ? text : ""
        ));
    }

    private static boolean isZero(@Nullable UUID u) {
        return u == null || (u.getMostSignificantBits() == 0L && u.getLeastSignificantBits() == 0L);
    }

    @Nullable
    private TacticalTableSyncPayload.GridStreamFrame findFocusedFrame(TacticalTableSyncPayload sync) {
        if (sync == null || sync.gridStreams().isEmpty()) return null;
        if (!isZero(sync.focusedUuid())) {
            for (var f : sync.gridStreams()) {
                if (sync.focusedUuid().equals(f.targetUuid())) return f;
            }
        }
        return sync.gridStreams().get(0);
    }

    private void updatePiPTextures(TacticalTableSyncPayload sync, float partialTick) {
        if (minecraft == null || minecraft.level == null || sync == null) return;

        // Cache any remote server-sampled frames; clear stale relay frames for inactive/unauthorized slots
        for (var f : sync.gridStreams()) {
            int s = Mth.clamp(f.slotIndex(), 0, 3);
            if (!f.active()) {
                cachedRemotePixels[s] = new int[0];
                cachedRemoteW[s] = 0;
                cachedRemoteH[s] = 0;
                if (f.targetUuid() != null && !isZero(f.targetUuid())) {
                    BodycamPipClientRenderer.clearCachedRelayFrame(f.targetUuid());
                }
            } else if (f.remotePixels() != null && f.remotePixels().length > 0 && f.remoteW() > 0 && f.remoteH() > 0) {
                cachedRemotePixels[s] = f.remotePixels();
                cachedRemoteW[s] = f.remoteW();
                cachedRemoteH[s] = f.remoteH();
            }
        }

        // Release off-tab pooled DynamicTexture buffers immediately so VRAM is never held unnecessarily
        if (activeTab != TAB_GRID) {
            releaseGridHandles();
        }
        if (activeTab != TAB_FOCUS) {
            releaseFocusHandle();
        }
        if (activeTab != TAB_SNAPSHOTS || !sync.driveInserted()) {
            releaseSnapshotHandle();
        }

        // Decode selected snapshot thumbnail if on Snapshots tab
        if (activeTab == TAB_SNAPSHOTS
                && sync.driveInserted()
                && !sync.selectedSnapshotId().isEmpty()
                && sync.selectedSnapshotRgb565().length > 0
                && !sync.selectedSnapshotId().equals(renderedSnapshotId)) {
            if (snapshotHandle == null) {
                snapshotHandle = PipStreamPool.acquire("tactical_snap_view",
                        SurveillanceSnapshotData.SNAPSHOT_WIDTH, SurveillanceSnapshotData.SNAPSHOT_HEIGHT);
            }
            if (snapshotHandle != null) {
                PipRenderEngine.decodeRgb565ToHandle(snapshotHandle, sync.selectedSnapshotRgb565(),
                        sync.selectedSnapshotW(), sync.selectedSnapshotH());
                renderedSnapshotId = sync.selectedSnapshotId();
            }
        }

        long nowMs = System.currentTimeMillis();
        int fpsCap = Math.max(5, ClientConfig.getBodycamPipFps());
        long intervalMs = Math.max(40L, 1000L / fpsCap);
        if (nowMs - lastRenderMs < intervalMs || BodycamPipClientRenderer.isRenderingBodycam()) return;
        lastRenderMs = nowMs;

        BodycamPipClientRenderer.setRenderingBodycam(true);
        try {
            if (activeTab == TAB_GRID) {
                int allowed = Math.min(ClientConfig.getBodycamMaxGridStreams(), sync.maxGridStreams());
                for (int i = 0; i < 4; i++) {
                    boolean validTile = i < allowed && i < sync.gridStreams().size() && sync.gridStreams().get(i).active();
                    if (!validTile) {
                        if (gridHandles[i] != null) {
                            PipStreamPool.release(gridHandles[i]);
                            gridHandles[i] = null;
                        }
                        gridResults[i] = PipRenderEngine.RenderResult.EMPTY;
                        continue;
                    }
                    var f = sync.gridStreams().get(i);
                    boolean liveCam = f.sameDimension() && minecraft.level != null
                            && f.entityId() >= 0 && minecraft.level.getEntity(f.entityId()) != null;
                    int tileW = liveCam
                            ? Math.min(320, Math.max(160, ClientConfig.getLiveCamWidth() / 2))
                            : ClientConfig.getRelayCaptureWidth();
                    int tileH = liveCam
                            ? Math.min(180, Math.max(90, ClientConfig.getLiveCamHeight() / 2))
                            : ClientConfig.getRelayCaptureHeight();
                    if (gridHandles[i] == null) {
                        gridHandles[i] = PipStreamPool.acquire("tactical_grid_" + i, tileW, tileH);
                    } else {
                        gridHandles[i] = PipStreamPool.ensureResolution(gridHandles[i], tileW, tileH);
                    }
                    if (gridHandles[i] != null) {
                        gridHandles[i].setLinearFiltering(liveCam && ClientConfig.isLiveCamSmoothFiltering());
                        var relay = !liveCam ? BodycamPipClientRenderer.getCachedRelayFrame(f.targetUuid()) : null;
                        int rw = relay != null ? relay.width() : cachedRemoteW[i];
                        int rh = relay != null ? relay.height() : cachedRemoteH[i];
                        int[] rpix = relay != null ? relay.pixels() : cachedRemotePixels[i];
                        PipRenderEngine.FeedSpec spec = new PipRenderEngine.FeedSpec(
                                "tactical_grid_" + i,
                                f.entityId(), f.sourceKind(),
                                f.x(), f.y(), f.z(), f.yaw(), f.pitch(), f.eyeHeight(),
                                f.sameDimension(), f.visionMode(), f.zoomLevel(),
                                sync.calloutsEnabled(),
                                List.of(),
                                rw, rh, rpix
                        );
                        gridResults[i] = PipRenderEngine.renderFeed(minecraft.level, spec, gridHandles[i], partialTick);
                    }
                }
            } else if (activeTab == TAB_FOCUS) {
                var foc = findFocusedFrame(sync);
                if (foc != null && foc.active()) {
                    boolean liveCam = foc.sameDimension() && minecraft.level != null
                            && foc.entityId() >= 0 && minecraft.level.getEntity(foc.entityId()) != null;
                    int focW = liveCam ? ClientConfig.getLiveCamWidth() : ClientConfig.getRelayCaptureWidth();
                    int focH = liveCam ? ClientConfig.getLiveCamHeight() : ClientConfig.getRelayCaptureHeight();
                    if (focusHandle == null) {
                        focusHandle = PipStreamPool.acquire("tactical_focus", focW, focH);
                    } else {
                        focusHandle = PipStreamPool.ensureResolution(focusHandle, focW, focH);
                    }
                    if (focusHandle != null) {
                        focusHandle.setLinearFiltering(liveCam && ClientConfig.isLiveCamSmoothFiltering());
                        int s = Mth.clamp(foc.slotIndex(), 0, 3);
                        var relay = !liveCam ? BodycamPipClientRenderer.getCachedRelayFrame(foc.targetUuid()) : null;
                        int rw = relay != null ? relay.width() : cachedRemoteW[s];
                        int rh = relay != null ? relay.height() : cachedRemoteH[s];
                        int[] rpix = relay != null ? relay.pixels() : cachedRemotePixels[s];
                        PipRenderEngine.FeedSpec spec = new PipRenderEngine.FeedSpec(
                                "tactical_focus",
                                foc.entityId(), foc.sourceKind(),
                                foc.x(), foc.y(), foc.z(), foc.yaw(), foc.pitch(), foc.eyeHeight(),
                                foc.sameDimension(), foc.visionMode(), foc.zoomLevel(),
                                sync.calloutsEnabled(),
                                sync.focusedDroneWaypoints(),
                                rw, rh, rpix
                        );
                        focusResult = PipRenderEngine.renderFeed(minecraft.level, spec, focusHandle, partialTick);
                    }
                } else {
                    releaseFocusHandle();
                    focusResult = PipRenderEngine.RenderResult.EMPTY;
                }
            }
        } finally {
            BodycamPipClientRenderer.setRenderingBodycam(false);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int x = this.leftPos;
        int y = this.topPos;
        TacticalTableSyncPayload sync = getCurrentSync();

        updatePiPTextures(sync, partialTick);

        // Main dark metallic AE2/Mek console chassis
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF0C121B);
        PipRenderEngine.drawOutline(g, x, y, imageWidth, imageHeight, 0xFF283748);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + 2, 0xFF00E5FF);

        // Header bar (y: 0..20)
        g.fill(x + 2, y + 2, x + imageWidth - 2, y + 20, 0xFF101925);
        g.text(font, "AIO TACTICAL TABLE", x + 8, y + 7, 0xFF00E5FF, false);

        // Tabs in header
        drawTabButton(g, x + 114, y + 4, 54, 14, "2x2 GRID", activeTab == TAB_GRID);
        drawTabButton(g, x + 170, y + 4, 52, 14, "FOCUSED", activeTab == TAB_FOCUS);
        int snapCount = sync != null ? sync.snapshots().size() : 0;
        drawTabButton(g, x + 224, y + 4, 68, 14, "SNAPS (" + snapCount + ")", activeTab == TAB_SNAPSHOTS);

        // Alert jump button in header right
        if (sync != null && sync.alertActive()) {
            boolean pulse = ((System.currentTimeMillis() / 320L) & 1L) == 0L;
            g.fill(x + 295, y + 4, x + 351, y + 18, pulse ? 0xFFDC2626 : 0xFFD97706);
            g.centeredText(font, "! ALERT !", x + 323, y + 7, 0xFFFFFFFF);
        } else {
            int chCount = sync != null ? sync.discoveredChannels().size() : 0;
            g.text(font, chCount + " CH", x + 314, y + 7, 0xFF64748B, false);
        }

        // Left hardware bay (Cards + Drive + FE bar)
        g.fill(x + 4, y + 24, x + 32, y + 242, 0xFF0E1621);
        PipRenderEngine.drawOutline(g, x + 4, y + 24, 28, 218, 0xFF1E2D3D);
        g.centeredText(font, "LNK", x + 18, y + 27, 0xFF38BDF8);
        g.centeredText(font, "DRV", x + 18, y + 118, 0xFFF59E0B);

        // Vertical FE bar under Drive slot (y: 152..234)
        int feX = x + 10;
        int feY = y + 152;
        int feW = 16;
        int feH = 74;
        g.fill(feX, feY, feX + feW, feY + feH, 0xFF070C12);
        PipRenderEngine.drawOutline(g, feX, feY, feW, feH, 0xFF283748);
        if (sync != null && sync.maxEnergy() > 0) {
            float pct = Mth.clamp((float) sync.storedEnergy() / sync.maxEnergy(), 0.0F, 1.0F);
            int fillH = Math.round((feH - 2) * pct);
            if (fillH > 0) {
                int col = pct > 0.25F ? 0xFF00E5FF : 0xFFEF4444;
                g.fill(feX + 1, feY + feH - 1 - fillH, feX + feW - 1, feY + feH - 1, col);
            }
        }
        g.centeredText(font, "FE", x + 18, y + 230, 0xFFFBBF24);

        // Slot backgrounds
        for (Slot s : this.menu.slots) {
            int sx = x + s.x - 1;
            int sy = y + s.y - 1;
            g.fill(sx, sy, sx + 18, sy + 18, 0xFF0A0F17);
            PipRenderEngine.drawOutline(g, sx, sy, 18, 18, 0xFF2A3A4E);
        }

        // Main Surveillance Area (x + 36 .. x + 350, y + 24 .. y + 160)
        if (activeTab == TAB_GRID) {
            renderGridTab(g, x, y, sync);
        } else if (activeTab == TAB_FOCUS) {
            renderFocusedTab(g, x, y, sync);
        } else {
            renderSnapshotsTab(g, x, y, sync);
        }

        // Bottom-left status / telemetry console (beside Player Inventory at x + 36 .. x + 182, y + 164 .. y + 242)
        renderStatusPanel(g, x + 36, y + 164, 146, 78, sync);
    }

    private void renderGridTab(GuiGraphicsExtractor g, int x, int y, @Nullable TacticalTableSyncPayload sync) {
        int baseX = x + 36;
        int baseY = y + 24;
        int tileW = 154;
        int tileH = 66;
        int gapX = 6;
        int gapY = 4;

        int allowed = sync != null ? Math.min(ClientConfig.getBodycamMaxGridStreams(), sync.maxGridStreams()) : 4;
        for (int i = 0; i < 4; i++) {
            int col = i % 2;
            int row = i / 2;
            int tx = baseX + col * (tileW + gapX);
            int ty = baseY + row * (tileH + gapY);

            TacticalTableSyncPayload.GridStreamFrame frame = (sync != null && i < sync.gridStreams().size())
                    ? sync.gridStreams().get(i) : null;
            boolean locked = i >= allowed;
            boolean alert = frame != null && frame.motionAlert();
            boolean pulse = alert && (((System.currentTimeMillis() / 300L) & 1L) == 0L);

            g.fill(tx, ty, tx + tileW, ty + tileH, 0xFF090F17);
            PipRenderEngine.drawOutline(g, tx, ty, tileW, tileH, alert ? (pulse ? 0xFFEF4444 : 0xFFF59E0B) : 0xFF283748);

            // Tile header (11px)
            g.fill(tx + 1, ty + 1, tx + tileW - 1, ty + 12, 0xFF111B28);
            g.text(font, "<", tx + 3, ty + 3, 0xFF7DD3FC, false);
            g.text(font, ">", tx + tileW - 8, ty + 3, 0xFF7DD3FC, false);

            if (locked) {
                g.centeredText(font, "GRID CAP REACHED", tx + tileW / 2, ty + 30, 0xFF64748B);
                continue;
            }
            if (frame == null || !frame.active()) {
                String msg = frame != null && !frame.statusReason().isEmpty() ? frame.statusReason() : "NO FEED";
                g.centeredText(font, "SLOT " + (i + 1), tx + tileW / 2, ty + 3, 0xFF64748B);
                g.centeredText(font, msg, tx + tileW / 2, ty + 32, 0xFF64748B);
                continue;
            }

            boolean isBodycam = "PLAYER".equals(frame.sourceKind());
            boolean liveCam = frame.sameDimension() && minecraft.level != null
                    && frame.entityId() >= 0 && minecraft.level.getEntity(frame.entityId()) != null;
            String kindTag = isBodycam ? "[BODYCAM]" : ("[" + frame.sourceKind() + "]");
            String headerLabel = kindTag + " " + frame.targetName();
            headerLabel = PipRenderEngine.truncateToWidth(minecraft, headerLabel, tileW - 38);
            g.text(font, headerLabel, tx + 11, ty + 3, isBodycam ? 0xFF7DD3FC : 0xFFE2E8F0, false);

            String rightTag = isBodycam
                    ? (liveCam ? "LIVE" : ("RLY " + BodycamPipClientRenderer.getRelayFps(frame.targetUuid())))
                    : (frame.sameDimension() ? String.format(Locale.US, "%.0fm", Math.max(0.0F, frame.distance())) : "XD");
            g.text(font, rightTag, tx + tileW - 10 - font.width(rightTag), ty + 3,
                    (isBodycam && !liveCam) ? 0xFFD8B4FE : 0xFF38BDF8, false);

            // PiP Viewport inside tile
            int vx = tx + 2;
            int vy = ty + 13;
            int vw = tileW - 4;
            int vh = tileH - 15;
            if (gridHandles[i] != null) {
                g.blit(RenderPipelines.GUI_TEXTURED, gridHandles[i].getTextureId(),
                        vx, vy, 0.0F, 0.0F, vw, vh,
                        gridHandles[i].getWidth(), gridHandles[i].getHeight(),
                        gridHandles[i].getWidth(), gridHandles[i].getHeight());
            }
            PipRenderEngine.renderOverlays(g, minecraft, vx, vy, vw, vh, gridResults[i], frame.patrolIndex(), true);

            if (isBodycam) {
                int tyOff = vy + 2;
                if (!liveCam) {
                    String dimTag = "[" + formatDimBadge(frame.targetDim()) + "]";
                    g.fill(vx + 2, tyOff, vx + 6 + font.width(dimTag), tyOff + 9, 0xAA080E16);
                    g.text(font, dimTag, vx + 4, tyOff + 1, 0xFFD8B4FE, false);
                    tyOff += 10;
                }
                String hpSuit = String.format(Locale.US, "HP %.0f | SUIT %d%%",
                        Math.max(0.0F, frame.health()), Mth.clamp(frame.suitPct(), 0, 100));
                String hpSuitTrim = PipRenderEngine.truncateToWidth(minecraft, hpSuit, vw - 6);
                g.fill(vx + 2, tyOff, vx + 5 + font.width(hpSuitTrim), tyOff + 9, 0x99080E16);
                g.text(font, hpSuitTrim, vx + 4, tyOff + 1, 0xFFE2E8F0, false);

                String botBar = String.format(Locale.US, "TGT:%s | FE:%d%% T:%d",
                        frame.targetLookAt() != null ? frame.targetLookAt() : "—",
                        Mth.clamp(frame.viewerFePct(), 0, 100),
                        Math.max(0, frame.threatCount()));
                String botTrim = PipRenderEngine.truncateToWidth(minecraft, botBar, vw - 6);
                g.fill(vx + 2, vy + vh - 10, vx + vw - 2, vy + vh - 1, 0xAA080E16);
                g.text(font, botTrim, vx + 4, vy + vh - 9, frame.threatCount() > 0 ? 0xFFF59E0B : 0xFF94A3B8, false);
            } else if (frame.remotePiloted()) {
                g.fill(vx + 2, vy + 2, vx + 48, vy + 11, 0xBB7C2D12);
                g.text(font, "PILOT", vx + 5, vy + 3, 0xFFFDBA74, false);
            } else if (frame.patrolMode() != AioSecurityDroneEntity.PATROL_ROUTE_NONE && frame.patrolTotal() > 0) {
                String pt = "W" + (frame.patrolIndex() + 1) + "/" + frame.patrolTotal();
                g.fill(vx + 2, vy + vh - 10, vx + 6 + font.width(pt), vy + vh - 1, 0xAA081018);
                g.text(font, pt, vx + 4, vy + vh - 9, 0xFF38BDF8, false);
            }
            if (alert) {
                g.fill(vx + 2, vy + 2, vx + vw - 2, vy + 11, pulse ? 0xCC991B1B : 0xCC92400E);
                g.centeredText(font, "MOTION DETECTED", vx + vw / 2, vy + 3, 0xFFFDE68A);
            }
        }
    }

    private void renderFocusedTab(GuiGraphicsExtractor g, int x, int y, @Nullable TacticalTableSyncPayload sync) {
        int vx = x + 36;
        int vy = y + 24;
        int vw = 204;
        int vh = 114;

        TacticalTableSyncPayload.GridStreamFrame foc = findFocusedFrame(sync);
        boolean alert = foc != null && foc.motionAlert();
        boolean piloting = sync != null && sync.remotePilotOwnedByViewer() && foc != null && sync.remotePilotDroneUuid().equals(foc.targetUuid());

        g.fill(vx, vy, vx + vw, vy + vh, 0xFF080D14);
        PipRenderEngine.drawOutline(g, vx, vy, vw, vh, piloting ? 0xFFF59E0B : (alert ? 0xFFEF4444 : 0xFF283748));

        if (foc != null && foc.active() && focusHandle != null) {
            g.blit(RenderPipelines.GUI_TEXTURED, focusHandle.getTextureId(),
                    vx + 1, vy + 1, 0.0F, 0.0F, vw - 2, vh - 2,
                    focusHandle.getWidth(), focusHandle.getHeight(),
                    focusHandle.getWidth(), focusHandle.getHeight());
            PipRenderEngine.renderOverlays(g, minecraft, vx + 1, vy + 1, vw - 2, vh - 2,
                    focusResult, sync != null ? sync.focusedDronePatrolIndex() : 0, false);

            // Overlay header strip
            boolean isBodycam = "PLAYER".equals(foc.sourceKind());
            boolean liveCam = foc.sameDimension() && minecraft.level != null
                    && foc.entityId() >= 0 && minecraft.level.getEntity(foc.entityId()) != null;
            g.fill(vx + 2, vy + 2, vx + vw - 2, vy + 13, 0xB0080E16);
            String titleStr = isBodycam
                    ? (liveCam
                            ? ("LIVE CAM | " + PipRenderEngine.truncateToWidth(minecraft, foc.targetName(), 68)
                                    + " [" + focusHandle.getWidth() + "x" + focusHandle.getHeight() + "]")
                            : net.minecraft.client.resources.language.I18n.get(
                                    "hud.aioterminalmod.bodycam.signal_relay_fps",
                                    PipRenderEngine.truncateToWidth(minecraft, foc.targetName(), 68),
                                    BodycamPipClientRenderer.getRelayFps(foc.targetUuid())))
                    : ("[" + foc.sourceKind() + "] " + PipRenderEngine.truncateToWidth(minecraft, foc.targetName(), 110));
            g.text(font, titleStr, vx + 5, vy + 4, (isBodycam && !liveCam) ? 0xFFD8B4FE : 0xFFE2E8F0, false);
            String coordStr = String.format(Locale.US, "%d,%d,%d", Mth.floor(foc.x()), Mth.floor(foc.y()), Mth.floor(foc.z()));
            g.text(font, coordStr, vx + vw - 5 - font.width(coordStr), vy + 4, 0xFF7DD3FC, false);

            if (isBodycam) {
                int telY = vy + 15;
                if (!liveCam) {
                    String dimBadge = "[" + formatDimBadge(foc.targetDim()) + "]";
                    g.fill(vx + 4, telY, vx + 8 + font.width(dimBadge), telY + 10, 0xAA080E16);
                    g.text(font, dimBadge, vx + 6, telY + 1, 0xFFD8B4FE, false);
                    telY += 11;
                }
                String hpSuit = String.format(Locale.US, "HP %.0f/%.0f | SUIT %d%%",
                        Math.max(0.0F, foc.health()), Math.max(1.0F, foc.maxHealth()), Mth.clamp(foc.suitPct(), 0, 100));
                String hpSuitTrim = PipRenderEngine.truncateToWidth(minecraft, hpSuit, vw - 12);
                g.fill(vx + 4, telY, vx + 8 + font.width(hpSuitTrim), telY + 10, 0x99080E16);
                g.text(font, hpSuitTrim, vx + 6, telY + 1, 0xFFE2E8F0, false);
                telY += 11;

                String tgtStr = "TGT: " + (foc.targetLookAt() != null && !foc.targetLookAt().isEmpty() ? foc.targetLookAt() : "—");
                String tgtTrim = PipRenderEngine.truncateToWidth(minecraft, tgtStr, vw - 12);
                g.fill(vx + 4, telY, vx + 8 + font.width(tgtTrim), telY + 10, 0x99080E16);
                g.text(font, tgtTrim, vx + 6, telY + 1, 0xFF00E5FF, false);
            }

            // Center reticle (amber expanded reticle when piloting)
            int cx = vx + vw / 2;
            int cy = vy + vh / 2;
            int rCol = piloting ? 0xFFF59E0B : 0xB000E5FF;
            g.fill(cx - 6, cy, cx - 2, cy + 1, rCol);
            g.fill(cx + 3, cy, cx + 7, cy + 1, rCol);
            g.fill(cx, cy - 6, cx + 1, cy - 2, rCol);
            g.fill(cx, cy + 3, cx + 1, cy + 7, rCol);

            if (piloting) {
                g.fill(vx + 4, vy + vh - 14, vx + vw - 4, vy + vh - 3, 0xCC7C2D12);
                String pilotHint = PipRenderEngine.truncateToWidth(minecraft, "[PILOT] WASD/SPC/SHFT + DRAG", vw - 12);
                g.centeredText(font, pilotHint, vx + vw / 2, vy + vh - 12, 0xFFFDE68A);
            } else if (alert) {
                g.fill(vx + 4, vy + vh - 14, vx + vw - 4, vy + vh - 3, 0xCC991B1B);
                String alertTxt = PipRenderEngine.truncateToWidth(minecraft, "[MOTION DETECTED: " + foc.targetName() + "]", vw - 12);
                g.centeredText(font, alertTxt, vx + vw / 2, vy + vh - 12, 0xFFFDE68A);
            } else if (isBodycam) {
                String botStats = String.format(Locale.US, "HP %.0f/%.0f | FE %d%% | Threats %d",
                        Math.max(0.0F, foc.health()),
                        Math.max(1.0F, foc.maxHealth()),
                        Mth.clamp(foc.viewerFePct(), 0, 100),
                        Math.max(0, foc.threatCount()));
                String botTrim = PipRenderEngine.truncateToWidth(minecraft, botStats, vw - 12);
                g.fill(vx + 4, vy + vh - 14, vx + vw - 4, vy + vh - 3, 0xAA080E16);
                g.text(font, botTrim, vx + 6, vy + vh - 12, foc.threatCount() > 0 ? 0xFFF59E0B : 0xFF94A3B8, false);
            } else if (foc.patrolMode() != AioSecurityDroneEntity.PATROL_ROUTE_NONE && foc.patrolTotal() > 0) {
                String modeStr = switch (foc.patrolMode()) {
                    case AioSecurityDroneEntity.PATROL_ROUTE_LOITER -> "LOITER";
                    case AioSecurityDroneEntity.PATROL_ROUTE_LOOP -> "LOOP";
                    default -> "PING-PONG";
                };
                String badge = PipRenderEngine.truncateToWidth(minecraft, "[PATROL " + modeStr + ": W" + (foc.patrolIndex() + 1) + "/W" + foc.patrolTotal() + "]", vw - 12);
                g.fill(vx + 4, vy + vh - 14, vx + 8 + font.width(badge), vy + vh - 3, 0xAA080E16);
                g.text(font, badge, vx + 6, vy + vh - 12, 0xFF38BDF8, false);
            }
        } else {
            g.centeredText(font, foc != null ? foc.statusReason() : "SELECT A FEED FROM 2x2 GRID", vx + vw / 2, vy + vh / 2 - 4, 0xFF64748B);
        }

        // Right-side Focused Controls Column (x + 244 .. x + 350, y + 24 .. y + 158)
        int cx = x + 244;
        int cw = 106;
        BodycamVisionMode vis = foc != null ? BodycamVisionMode.fromOrdinal(foc.visionMode()) : BodycamVisionMode.STANDARD;
        int zoom = foc != null ? foc.zoomLevel() : 1;
        boolean callouts = sync != null && sync.calloutsEnabled();
        boolean armed = foc != null && foc.motionArmed();
        boolean isDrone = foc != null && "DRONE".equals(foc.sourceKind());

        drawActionButton(g, cx, y + 24, 52, 13, "VIS:" + vis.getShortTag(), 0xFF152538, vis.getAccentColor());
        drawActionButton(g, cx + 54, y + 24, 52, 13, "ZOOM:" + zoom + "x", 0xFF152538, 0xFF38BDF8);

        drawActionButton(g, cx, y + 39, 52, 13, callouts ? "BOX:ON" : "BOX:OFF", callouts ? 0xFF12343B : 0xFF18202B, callouts ? 0xFF22D3EE : 0xFF94A3B8);
        drawActionButton(g, cx + 54, y + 39, 52, 13, armed ? "ARM:ON" : "ARM:OFF", armed ? 0xFF422006 : 0xFF18202B, armed ? 0xFFF59E0B : 0xFF94A3B8);

        drawActionButton(g, cx, y + 54, 52, 13, "PIN HUD", 0xFF1A2940, 0xFF7DD3FC);
        boolean canSnap = sync != null && sync.driveInserted() && foc != null && foc.active();
        drawActionButton(g, cx + 54, y + 54, 52, 13, "SNAPSHOT", canSnap ? 0xFF143528 : 0xFF18202B, canSnap ? 0xFF34D399 : 0xFF64748B);

        // Drone-specific Remote Pilot + Waypoint/Patrol Controls
        if (isDrone) {
            drawActionButton(g, cx, y + 71, cw, 14,
                    piloting ? "STOP REMOTE PILOT" : "REMOTE PILOT (WASD)",
                    piloting ? 0xFF7C2D12 : 0xFF1A2E44,
                    piloting ? 0xFFFDE68A : 0xFF38BDF8);

            drawActionButton(g, cx, y + 87, 52, 13, "+WP HERE", 0xFF132638, 0xFF38BDF8);
            drawActionButton(g, cx + 54, y + 87, 52, 13, "+WP AIM", 0xFF132638, 0xFF38BDF8);

            int pMode = sync != null ? sync.focusedDronePatrolMode() : 0;
            drawActionButton(g, cx, y + 102, 34, 13, "LOIT", pMode == 1 ? 0xFF164E63 : 0xFF16202C, pMode == 1 ? 0xFF22D3EE : 0xFF94A3B8);
            drawActionButton(g, cx + 36, y + 102, 34, 13, "LOOP", pMode == 2 ? 0xFF164E63 : 0xFF16202C, pMode == 2 ? 0xFF22D3EE : 0xFF94A3B8);
            drawActionButton(g, cx + 72, y + 102, 34, 13, "PING", pMode == 3 ? 0xFF164E63 : 0xFF16202C, pMode == 3 ? 0xFF22D3EE : 0xFF94A3B8);

            drawActionButton(g, cx, y + 117, 34, 13, "CLR", 0xFF3B1519, 0xFFF87171);
            drawActionButton(g, cx + 36, y + 117, 34, 13, "SAVE", 0xFF143528, 0xFF34D399);
            drawActionButton(g, cx + 72, y + 117, 34, 13, "LOAD", 0xFF1E293B, 0xFFFBBF24);

            // Compact inline waypoint chip strip under focused viewport (y + 141..157)
            List<BlockPos> wps = sync != null ? sync.focusedDroneWaypoints() : List.of();
            g.fill(vx, y + 141, vx + vw, y + 157, 0xFF0D1520);
            PipRenderEngine.drawOutline(g, vx, y + 141, vw, 16, 0xFF1E2D3D);
            if (wps.isEmpty()) {
                String wpHint = PipRenderEngine.truncateToWidth(minecraft, "Waypoints: None (+WP HERE / +WP AIM)", vw - 8);
                g.text(font, wpHint, vx + 4, y + 145, 0xFF64748B, false);
            } else {
                int wx = vx + 4;
                for (int i = 0; i < Math.min(wps.size(), 8); i++) {
                    boolean activeWp = sync != null && i == sync.focusedDronePatrolIndex();
                    int chipW = 22;
                    g.fill(wx, y + 143, wx + chipW, y + 155, activeWp ? 0xFF78350F : 0xFF16273A);
                    g.centeredText(font, "W" + (i + 1), wx + chipW / 2, y + 145, activeWp ? 0xFFFDE68A : 0xFF38BDF8);
                    wx += chipW + 3;
                }
            }
        } else {
            g.fill(cx, y + 71, cx + cw, y + 130, 0xFF0D1520);
            PipRenderEngine.drawOutline(g, cx, y + 71, cw, 59, 0xFF1E2D3D);
            g.text(font, "Focus a Scout", cx + 8, y + 84, 0xFF64748B, false);
            g.text(font, "Drone feed to", cx + 8, y + 96, 0xFF64748B, false);
            g.text(font, "enable Remote", cx + 8, y + 108, 0xFF64748B, false);
            g.text(font, "Pilot & WPs.", cx + 8, y + 120, 0xFF64748B, false);
        }
    }

    private void renderSnapshotsTab(GuiGraphicsExtractor g, int x, int y, @Nullable TacticalTableSyncPayload sync) {
        int lx = x + 36;
        int ly = y + 24;
        int lw = 148;
        int lh = 134;

        g.fill(lx, ly, lx + lw, ly + lh, 0xFF0A1019);
        PipRenderEngine.drawOutline(g, lx, ly, lw, lh, 0xFF283748);

        if (sync == null || !sync.driveInserted()) {
            g.centeredText(font, "Insert AIO Storage Drive", lx + lw / 2, ly + 56, 0xFFF59E0B);
            g.centeredText(font, "in DRV slot to archive", lx + lw / 2, ly + 68, 0xFF64748B);
            return;
        }

        g.text(font, "ARCHIVE (" + sync.snapshots().size() + "/" + sync.snapshotCapacity() + ")", lx + 4, ly + 4, 0xFF00E5FF, false);
        List<TacticalTableSyncPayload.SnapshotMeta> list = sync.snapshots();
        if (list.isEmpty()) {
            g.centeredText(font, "No snapshots saved", lx + lw / 2, ly + 62, 0xFF64748B);
        } else {
            int maxVisible = 6;
            snapshotScroll = Mth.clamp(snapshotScroll, 0, Math.max(0, list.size() - maxVisible));
            for (int i = 0; i < maxVisible && (i + snapshotScroll) < list.size(); i++) {
                var meta = list.get(i + snapshotScroll);
                int ry = ly + 16 + i * 19;
                boolean selected = meta.id().equals(renderedSnapshotId) || (renderedSnapshotId.isEmpty() && i == 0);
                g.fill(lx + 3, ry, lx + lw - 3, ry + 17, selected ? 0xFF193048 : 0xFF101925);
                String line1 = "[" + meta.sourceKind() + "] " + PipRenderEngine.truncateToWidth(minecraft, meta.sourceName(), lw - 30);
                g.text(font, line1, lx + 6, ry + 2, 0xFFE2E8F0, false);
                String line2 = String.format(Locale.US, "%d,%d,%d | %s",
                        Mth.floor(meta.x()), Mth.floor(meta.y()), Mth.floor(meta.z()),
                        PipRenderEngine.truncateToWidth(minecraft, meta.targetSummary(), 68));
                g.text(font, line2, lx + 6, ry + 10, 0xFF7DD3FC, false);
            }
        }

        // Right-side Snapshot Preview & Metadata Panel (x + 188 .. x + 350, y + 24 .. y + 158)
        int px = x + 188;
        int py = y + 24;
        int pw = 162;
        int ph = 134;
        g.fill(px, py, px + pw, py + ph, 0xFF0A1019);
        PipRenderEngine.drawOutline(g, px, py, pw, ph, 0xFF283748);

        int prevW = 152;
        int prevH = 84;
        g.fill(px + 5, py + 5, px + 5 + prevW, py + 5 + prevH, 0xFF05080D);
        if (snapshotHandle != null && !renderedSnapshotId.isEmpty()) {
            g.blit(RenderPipelines.GUI_TEXTURED, snapshotHandle.getTextureId(),
                    px + 5, py + 5, 0.0F, 0.0F, prevW, prevH,
                    snapshotHandle.getWidth(), snapshotHandle.getHeight(),
                    snapshotHandle.getWidth(), snapshotHandle.getHeight());
        } else {
            g.centeredText(font, "Click snapshot to view", px + pw / 2, py + 43, 0xFF64748B);
        }

        TacticalTableSyncPayload.SnapshotMeta activeMeta = null;
        for (var m : list) {
            if (m.id().equals(renderedSnapshotId)) {
                activeMeta = m;
                break;
            }
        }
        if (activeMeta != null) {
            String timeStr = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date(activeMeta.timestampMs()));
            String metaHeader = PipRenderEngine.truncateToWidth(minecraft, activeMeta.sourceName() + " (" + timeStr + ")", pw - 10);
            g.text(font, metaHeader, px + 5, py + 93, 0xFFE2E8F0, false);
            String dimShort = activeMeta.dimension().contains(":") ? activeMeta.dimension().substring(activeMeta.dimension().indexOf(':') + 1) : activeMeta.dimension();
            String metaCoord = PipRenderEngine.truncateToWidth(minecraft,
                    dimShort + " @ " + Mth.floor(activeMeta.x()) + "," + Mth.floor(activeMeta.y()) + "," + Mth.floor(activeMeta.z()),
                    pw - 10);
            g.text(font, metaCoord, px + 5, py + 103, 0xFF7DD3FC, false);
            g.text(font, "Targets: " + PipRenderEngine.truncateToWidth(minecraft, activeMeta.targetSummary(), pw - 62),
                    px + 5, py + 113, 0xFFF59E0B, false);
            drawActionButton(g, px + pw - 52, py + 117, 47, 13, "DELETE", 0xFF451218, 0xFFF87171);
        }
    }

    private void renderStatusPanel(GuiGraphicsExtractor g, int x, int y, int w, int h, @Nullable TacticalTableSyncPayload sync) {
        g.fill(x, y, x + w, y + h, 0xFF0A1019);
        PipRenderEngine.drawOutline(g, x, y, w, h, 0xFF1E2D3D);
        g.text(font, "SURVEILLANCE BUS", x + 5, y + 4, 0xFF00E5FF, false);

        if (sync == null) {
            g.text(font, "Syncing...", x + 5, y + 18, 0xFF64748B, false);
            return;
        }
        g.text(font, PipRenderEngine.truncateToWidth(minecraft, String.format(Locale.US, "FE: %,d / %,d", sync.storedEnergy(), sync.maxEnergy()), w - 10), x + 5, y + 16, 0xFFFBBF24, false);
        g.text(font, PipRenderEngine.truncateToWidth(minecraft, "Draw: " + sync.fePerTick() + " FE/t", w - 10), x + 5, y + 26, 0xFF94A3B8, false);
        g.text(font, PipRenderEngine.truncateToWidth(minecraft, "Channels: " + sync.discoveredChannels().size() + " (Grid " + sync.maxGridStreams() + ")", w - 10), x + 5, y + 36, 0xFF38BDF8, false);
        g.text(font, PipRenderEngine.truncateToWidth(minecraft, "Drive: " + (sync.driveInserted() ? ("OK (" + sync.snapshots().size() + "/" + sync.snapshotCapacity() + ")") : "NONE"), w - 10),
                x + 5, y + 46, sync.driveInserted() ? 0xFF34D399 : 0xFF64748B, false);
        g.text(font, "Presets: " + sync.presetNames().size(), x + 5, y + 56, 0xFFCBD5E1, false);
        if (sync.alertActive()) {
            g.text(font, "ALERT: " + PipRenderEngine.truncateToWidth(minecraft, sync.alertSourceName(), w - 42), x + 5, y + 66, 0xFFEF4444, false);
        } else {
            g.text(font, "Status: NOMINAL", x + 5, y + 66, 0xFF2ECC71, false);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Rendered cleanly in extractBackground with zero overlap
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        int x = this.leftPos;
        int y = this.topPos;
        TacticalTableSyncPayload sync = getCurrentSync();

        // Header tabs
        if (inRect(mx, my, x + 114, y + 4, 54, 14)) {
            if (activeTab == TAB_FOCUS && sync != null && sync.remotePilotOwnedByViewer()) {
                sendAction(TacticalTableActionPayload.ACTION_TOGGLE_REMOTE_PILOT, 0, 0, sync.remotePilotDroneUuid(), "");
            }
            activeTab = TAB_GRID;
            sendAction(TacticalTableActionPayload.ACTION_SET_VIEW_MODE, TAB_GRID, 0, TacticalTableActionPayload.ZERO_UUID, "");
            return true;
        }
        if (inRect(mx, my, x + 170, y + 4, 52, 14)) {
            activeTab = TAB_FOCUS;
            sendAction(TacticalTableActionPayload.ACTION_SET_VIEW_MODE, TAB_FOCUS, 0, TacticalTableActionPayload.ZERO_UUID, "");
            return true;
        }
        if (inRect(mx, my, x + 224, y + 4, 68, 14)) {
            if (activeTab == TAB_FOCUS && sync != null && sync.remotePilotOwnedByViewer()) {
                sendAction(TacticalTableActionPayload.ACTION_TOGGLE_REMOTE_PILOT, 0, 0, sync.remotePilotDroneUuid(), "");
            }
            activeTab = TAB_SNAPSHOTS;
            sendAction(TacticalTableActionPayload.ACTION_SET_VIEW_MODE, TAB_SNAPSHOTS, 0, TacticalTableActionPayload.ZERO_UUID, "");
            if (sync != null && !sync.snapshots().isEmpty() && renderedSnapshotId.isEmpty()) {
                sendAction(TacticalTableActionPayload.ACTION_SNAPSHOT_SELECT, 0, 0, TacticalTableActionPayload.ZERO_UUID, sync.snapshots().get(0).id());
            }
            return true;
        }
        if (sync != null && sync.alertActive() && inRect(mx, my, x + 295, y + 4, 56, 14)) {
            sendAction(TacticalTableActionPayload.ACTION_JUMP_ALERT, 0, 0, TacticalTableActionPayload.ZERO_UUID, "");
            activeTab = TAB_FOCUS;
            return true;
        }

        if (activeTab == TAB_GRID && sync != null) {
            int baseX = x + 36, baseY = y + 24, tileW = 154, tileH = 66, gapX = 6, gapY = 4;
            for (int i = 0; i < 4; i++) {
                int tx = baseX + (i % 2) * (tileW + gapX);
                int ty = baseY + (i / 2) * (tileH + gapY);
                if (inRect(mx, my, tx, ty, 12, 13)) {
                    sendAction(TacticalTableActionPayload.ACTION_CYCLE_GRID_SLOT, i, -1, TacticalTableActionPayload.ZERO_UUID, "");
                    return true;
                }
                if (inRect(mx, my, tx + tileW - 12, ty, 12, 13)) {
                    sendAction(TacticalTableActionPayload.ACTION_CYCLE_GRID_SLOT, i, 1, TacticalTableActionPayload.ZERO_UUID, "");
                    return true;
                }
                if (inRect(mx, my, tx, ty + 13, tileW, tileH - 13) && i < sync.gridStreams().size()) {
                    var f = sync.gridStreams().get(i);
                    if (!isZero(f.targetUuid())) {
                        sendAction(TacticalTableActionPayload.ACTION_FOCUS_CHANNEL, 0, 0, f.targetUuid(), "");
                        activeTab = TAB_FOCUS;
                        return true;
                    }
                }
            }
        } else if (activeTab == TAB_FOCUS && sync != null) {
            var foc = findFocusedFrame(sync);
            UUID focUuid = foc != null ? foc.targetUuid() : TacticalTableActionPayload.ZERO_UUID;
            int vx = x + 36, vy = y + 24, vw = 204, vh = 114;
            int cx = x + 244;

            // Start drag-look inside focused viewport when remote piloting
            if (sync.remotePilotOwnedByViewer() && inRect(mx, my, vx, vy, vw, vh)) {
                draggingPilotLook = true;
                lastDragX = mx;
                lastDragY = my;
                return true;
            }

            if (foc != null && !isZero(focUuid)) {
                if (inRect(mx, my, cx, y + 24, 52, 13)) {
                    int nextVis = (foc.visionMode() + 1) % BodycamVisionMode.values().length;
                    sendAction(TacticalTableActionPayload.ACTION_SET_VISION, nextVis, 0, focUuid, "");
                    return true;
                }
                if (inRect(mx, my, cx + 54, y + 24, 52, 13)) {
                    int nextZoom = BodycamLinkData.nextZoom(foc.zoomLevel());
                    sendAction(TacticalTableActionPayload.ACTION_SET_ZOOM, nextZoom, 0, focUuid, "");
                    return true;
                }
                if (inRect(mx, my, cx, y + 39, 52, 13)) {
                    sendAction(TacticalTableActionPayload.ACTION_TOGGLE_CALLOUTS, sync.calloutsEnabled() ? 0 : 1, 0, focUuid, "");
                    return true;
                }
                if (inRect(mx, my, cx + 54, y + 39, 52, 13)) {
                    sendAction(TacticalTableActionPayload.ACTION_TOGGLE_MOTION_ARM, 0, 0, focUuid, "");
                    return true;
                }
                if (inRect(mx, my, cx, y + 54, 52, 13)) {
                    sendAction(TacticalTableActionPayload.ACTION_PIN_TO_HELMET, 0, 0, focUuid, "");
                    return true;
                }
                if (inRect(mx, my, cx + 54, y + 54, 52, 13)) {
                    if (sync.driveInserted() && foc.active() && focusHandle != null) {
                        byte[] rgb565 = PipRenderEngine.encodeHandleToRgb565(
                                focusHandle, SurveillanceSnapshotData.SNAPSHOT_WIDTH, SurveillanceSnapshotData.SNAPSHOT_HEIGHT);
                        ClientPacketDistributor.sendToServer(new TacticalTableSnapshotCapturePayload(
                                menu.getTablePos(), focUuid, foc.visionMode(), focusResult.targetSummary(),
                                SurveillanceSnapshotData.SNAPSHOT_WIDTH, SurveillanceSnapshotData.SNAPSHOT_HEIGHT, rgb565
                        ));
                    }
                    return true;
                }

                if ("DRONE".equals(foc.sourceKind())) {
                    boolean piloting = sync.remotePilotOwnedByViewer() && sync.remotePilotDroneUuid().equals(focUuid);
                    if (inRect(mx, my, cx, y + 71, 106, 14)) {
                        sendAction(TacticalTableActionPayload.ACTION_TOGGLE_REMOTE_PILOT, piloting ? 0 : 1, 0, focUuid, "");
                        return true;
                    }
                    if (inRect(mx, my, cx, y + 87, 52, 13)) {
                        sendAction(TacticalTableActionPayload.ACTION_WP_DROP_HERE, 0, 0, focUuid, "");
                        return true;
                    }
                    if (inRect(mx, my, cx + 54, y + 87, 52, 13)) {
                        sendAction(TacticalTableActionPayload.ACTION_WP_DROP_AIMED, 0, 0, focUuid, "");
                        return true;
                    }
                    if (inRect(mx, my, cx, y + 102, 34, 13)) {
                        sendAction(TacticalTableActionPayload.ACTION_WP_SET_MODE, AioSecurityDroneEntity.PATROL_ROUTE_LOITER, 0, focUuid, "");
                        return true;
                    }
                    if (inRect(mx, my, cx + 36, y + 102, 34, 13)) {
                        sendAction(TacticalTableActionPayload.ACTION_WP_SET_MODE, AioSecurityDroneEntity.PATROL_ROUTE_LOOP, 0, focUuid, "");
                        return true;
                    }
                    if (inRect(mx, my, cx + 72, y + 102, 34, 13)) {
                        sendAction(TacticalTableActionPayload.ACTION_WP_SET_MODE, AioSecurityDroneEntity.PATROL_ROUTE_PING_PONG, 0, focUuid, "");
                        return true;
                    }
                    if (inRect(mx, my, cx, y + 117, 34, 13)) {
                        sendAction(TacticalTableActionPayload.ACTION_WP_CLEAR, 0, 0, focUuid, "");
                        return true;
                    }
                    if (inRect(mx, my, cx + 36, y + 117, 34, 13)) {
                        sendAction(TacticalTableActionPayload.ACTION_WP_SAVE_PRESET, 0, 0, focUuid, "Patrol-" + (sync.presetNames().size() + 1));
                        return true;
                    }
                    if (inRect(mx, my, cx + 72, y + 117, 34, 13) && !sync.presetNames().isEmpty()) {
                        int pIdx = presetLoadCycle % sync.presetNames().size();
                        presetLoadCycle++;
                        sendAction(TacticalTableActionPayload.ACTION_WP_LOAD_PRESET, pIdx, 0, focUuid, "");
                        return true;
                    }

                    // Click waypoint chip (right-click removes; shift-click moves left)
                    List<BlockPos> wps = sync.focusedDroneWaypoints();
                    int wx = vx + 4;
                    for (int i = 0; i < Math.min(wps.size(), 8); i++) {
                        if (inRect(mx, my, wx, y + 143, 22, 12)) {
                            if (event.button() == 1) {
                                sendAction(TacticalTableActionPayload.ACTION_WP_REMOVE, i, 0, focUuid, "");
                            } else if (i > 0) {
                                sendAction(TacticalTableActionPayload.ACTION_WP_MOVE, i, -1, focUuid, "");
                            }
                            return true;
                        }
                        wx += 25;
                    }
                }
            }
        } else if (activeTab == TAB_SNAPSHOTS && sync != null && sync.driveInserted()) {
            int lx = x + 36, ly = y + 24, lw = 148;
            List<TacticalTableSyncPayload.SnapshotMeta> list = sync.snapshots();
            for (int i = 0; i < 6 && (i + snapshotScroll) < list.size(); i++) {
                int ry = ly + 16 + i * 19;
                if (inRect(mx, my, lx + 3, ry, lw - 6, 17)) {
                    var meta = list.get(i + snapshotScroll);
                    renderedSnapshotId = "";
                    sendAction(TacticalTableActionPayload.ACTION_SNAPSHOT_SELECT, 0, 0, TacticalTableActionPayload.ZERO_UUID, meta.id());
                    return true;
                }
            }
            int px = x + 188, py = y + 24, pw = 162;
            if (!renderedSnapshotId.isEmpty() && inRect(mx, my, px + pw - 52, py + 117, 47, 13)) {
                sendAction(TacticalTableActionPayload.ACTION_SNAPSHOT_DELETE, 0, 0, TacticalTableActionPayload.ZERO_UUID, renderedSnapshotId);
                renderedSnapshotId = "";
                return true;
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (draggingPilotLook) {
            double deltaX = event.x() - lastDragX;
            double deltaY = event.y() - lastDragY;
            lastDragX = event.x();
            lastDragY = event.y();
            pendingYawDelta += (float) (deltaX * 1.15);
            pendingPitchDelta += (float) (deltaY * 1.15);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        TacticalTableSyncPayload sync = getCurrentSync();
        if (activeTab == TAB_SNAPSHOTS && sync != null && sync.driveInserted() && sync.snapshots().size() > 6) {
            int lx = this.leftPos + 36;
            int ly = this.topPos + 24;
            if (inRect(mouseX, mouseY, lx, ly, 148, 134)) {
                int maxScroll = Math.max(0, sync.snapshots().size() - 6);
                snapshotScroll = Mth.clamp(snapshotScroll + (scrollY > 0 ? -1 : 1), 0, maxScroll);
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingPilotLook) {
            draggingPilotLook = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        TacticalTableSyncPayload sync = getCurrentSync();
        if (activeTab == TAB_FOCUS && sync != null && sync.remotePilotOwnedByViewer()) {
            int key = event.key();
            // Suppress inventory key ('E') while actively steering with WASD so players never accidentally exit
            if (key == GLFW.GLFW_KEY_W || key == GLFW.GLFW_KEY_A || key == GLFW.GLFW_KEY_S
                    || key == GLFW.GLFW_KEY_D || key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_LEFT_SHIFT
                    || key == GLFW.GLFW_KEY_E) {
                return true;
            }
        }
        return super.keyPressed(event);
    }

    private void drawTabButton(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, boolean active) {
        g.fill(x, y, x + w, y + h, active ? 0xFF16384C : 0xFF121C28);
        PipRenderEngine.drawOutline(g, x, y, w, h, active ? 0xFF00E5FF : 0xFF283748);
        g.centeredText(font, label, x + w / 2, y + 3, active ? 0xFF00E5FF : 0xFF94A3B8);
    }

    private void drawActionButton(GuiGraphicsExtractor g, int x, int y, int w, int h, String label, int bg, int textCol) {
        g.fill(x, y, x + w, y + h, bg);
        PipRenderEngine.drawOutline(g, x, y, w, h, 0xFF283748);
        g.centeredText(font, label, x + w / 2, y + (h - 8) / 2 + 1, textCol);
    }

    private static boolean inRect(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static String formatDimBadge(String dimId) {
        if (dimId == null || dimId.isEmpty()) return "UNKNOWN";
        int colon = dimId.indexOf(':');
        String path = colon >= 0 ? dimId.substring(colon + 1) : dimId;
        return path.toUpperCase(Locale.ROOT);
    }
}
