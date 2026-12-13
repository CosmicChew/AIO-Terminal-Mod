package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.config.ClientConfig;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.item.BodycamVisionMode;
import com.cosmicchew.terminalmod.item.MekSuitUpgrade;
import com.cosmicchew.terminalmod.network.BodycamFeedSyncPayload;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Decoupled client-side offscreen PiP renderer & AE2/Mek-styled HUD frame
 * for the AIO Mek Suit Helmet Tactical Bodycam module.
 * Uses {@link PipRenderEngine} + {@link PipStreamPool} (zero {@code LevelRenderer.renderLevel} calls).
 * Renders source type badges ([PLAYER]/[MEK]/[DRONE]), tactical target callout brackets,
 * Scout Drone patrol waypoints, and pulsing motion-detection alert banners with optional chime.
 */
@EventBusSubscriber(modid = TerminalMod.MODID, value = Dist.CLIENT)
public final class BodycamPipClientRenderer {
    private static final String POOL_KEY = "helmet_bodycam";

    @Nullable
    private static BodycamFeedSyncPayload latestSync = null;
    @Nullable
    private static PipStreamPool.StreamHandle streamHandle = null;
    private static PipRenderEngine.RenderResult latestRenderResult = PipRenderEngine.RenderResult.EMPTY;
    private static long lastRenderTimeMs = 0L;
    private static long lastSyncReceivedMs = 0L;
    private static boolean wasMotionAlertActive = false;
    private static long lastAlertChimeMs = 0L;
    private static int[] lastRemotePixels = new int[0];
    private static int lastRemoteW = 0;
    private static int lastRemoteH = 0;
    private static long lastMekEquipSoundMs = 0L;
    private static final net.minecraft.world.item.Item[] LAST_CLIENT_ARMOR = new net.minecraft.world.item.Item[4];

    private BodycamPipClientRenderer() {}

    public static void onFeedSync(BodycamFeedSyncPayload payload) {
        if (payload == null || !payload.active()) {
            latestSync = payload;
            releasePoolHandle();
            latestRenderResult = PipRenderEngine.RenderResult.EMPTY;
            lastRemotePixels = new int[0];
            lastRemoteW = 0;
            lastRemoteH = 0;
            wasMotionAlertActive = false;
            return;
        }
        latestSync = payload;
        lastSyncReceivedMs = System.currentTimeMillis();
        if (payload.remotePixels() != null && payload.remotePixels().length > 0
                && payload.remoteWidth() > 0 && payload.remoteHeight() > 0) {
            lastRemotePixels = payload.remotePixels();
            lastRemoteW = payload.remoteWidth();
            lastRemoteH = payload.remoteHeight();
        }
        // Edge-triggered subtle motion alert chime
        boolean nowAlert = payload.motionAlertActive();
        if (nowAlert && !wasMotionAlertActive && ClientConfig.isBodycamMotionAlertSound()) {
            long now = System.currentTimeMillis();
            if (now - lastAlertChimeMs > 3000L) {
                lastAlertChimeMs = now;
                Minecraft mc = Minecraft.getInstance();
                if (mc != null && mc.getSoundManager() != null) {
                    mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_CHIME.value(), 1.6F, 0.35F));
                }
            }
        }
        wasMotionAlertActive = nowAlert;
    }

    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        latestSync = null;
        latestRenderResult = PipRenderEngine.RenderResult.EMPTY;
        lastRemotePixels = new int[0];
        lastRemoteW = 0;
        lastRemoteH = 0;
        lastRenderTimeMs = 0L;
        wasMotionAlertActive = false;
        lastMekEquipSoundMs = 0L;
        java.util.Arrays.fill(LAST_CLIENT_ARMOR, null);
        releasePoolHandle();
        com.cosmicchew.terminalmod.client.AioTacticalTableScreen.clearClientCache();
        PipRenderEngine.clearState();
        PipStreamPool.releaseAll();
    }

    /**
     * Client-side safety throttle: suppresses duplicate {@code item.armor.equip_netherite} sounds
     * if Creative Inventory or container slot sync echoes an identical already-equipped AIO Mek Suit piece.
     */
    @SubscribeEvent
    public static void onClientPlaySound(net.neoforged.neoforge.client.event.sound.PlaySoundEvent event) {
        if (event.getSound() == null) return;
        String name = event.getName();
        if (name == null || !name.endsWith("armor.equip_netherite")) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) return;

        boolean wearingMek = false;
        boolean armorTypeChanged = false;
        for (int i = 0; i < AioMekArmorItem.ARMOR_SLOTS.length; i++) {
            var stack = mc.player.getItemBySlot(AioMekArmorItem.ARMOR_SLOTS[i]);
            var item = stack.isEmpty() ? null : stack.getItem();
            if (item instanceof AioMekArmorItem) {
                wearingMek = true;
            }
            if (LAST_CLIENT_ARMOR[i] != item) {
                LAST_CLIENT_ARMOR[i] = item;
                armorTypeChanged = true;
            }
        }
        if (!wearingMek) return;

        long now = System.currentTimeMillis();
        if (armorTypeChanged) {
            lastMekEquipSoundMs = now;
            return;
        }
        // Same armor items already equipped -> suppress redundant Creative/component-update equip SFX
        if (now - lastMekEquipSoundMs < 350L || mc.player.getAbilities().instabuild) {
            event.setSound(null);
        } else {
            lastMekEquipSoundMs = now;
        }
    }

    private static void releasePoolHandle() {
        if (streamHandle != null) {
            PipStreamPool.release(streamHandle);
            streamHandle = null;
        }
    }

    public static void renderHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;

        BodycamFeedSyncPayload sync = latestSync;
        if (sync == null || !sync.active()) {
            releasePoolHandle();
            return;
        }

        if (!AioMekArmorItem.isUpgradeEnabledInSlot(mc.player, EquipmentSlot.HEAD, MekSuitUpgrade.TACTICAL_BODYCAM)) {
            releasePoolHandle();
            return;
        }

        long nowMs = System.currentTimeMillis();
        if (nowMs - lastSyncReceivedMs > 5000L) {
            latestSync = null;
            releasePoolHandle();
            return;
        }

        ClientConfig.PipResolution res = ClientConfig.getBodycamPipResolution();
        int texW = res.getWidth();
        int texH = res.getHeight();

        if (streamHandle == null) {
            streamHandle = PipStreamPool.acquire(POOL_KEY, texW, texH);
        } else {
            streamHandle = PipStreamPool.ensureResolution(streamHandle, texW, texH);
        }
        if (streamHandle == null) return;

        int fpsCap = Math.max(5, ClientConfig.getBodycamPipFps());
        long frameIntervalMs = Math.max(33L, 1000L / fpsCap);
        if (nowMs - lastRenderTimeMs >= frameIntervalMs) {
            lastRenderTimeMs = nowMs;
            float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
            PipRenderEngine.FeedSpec spec = new PipRenderEngine.FeedSpec(
                    POOL_KEY,
                    sync.targetEntityId(),
                    sync.sourceKind(),
                    sync.targetX(), sync.targetY(), sync.targetZ(),
                    sync.targetYaw(), sync.targetPitch(), sync.targetEyeHeight(),
                    sync.sameDimension(),
                    sync.visionMode(),
                    sync.zoomLevel(),
                    sync.calloutsEnabled(),
                    sync.droneWaypoints(),
                    lastRemoteW,
                    lastRemoteH,
                    lastRemotePixels
            );
            latestRenderResult = PipRenderEngine.renderFeed(mc.level, spec, streamHandle, partialTick);
        }

        renderHudFrame(graphics, mc, sync, streamHandle);
    }

    private static void renderHudFrame(
            GuiGraphicsExtractor graphics,
            Minecraft mc,
            BodycamFeedSyncPayload sync,
            PipStreamPool.StreamHandle handle
    ) {
        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();

        double scale = Mth.clamp(ClientConfig.getBodycamPipScale(), 0.6, 2.0);
        int viewW = Mth.clamp((int) Math.round(156.0 * scale), 104, Math.max(104, screenW / 2 - 20));
        int viewH = Mth.clamp((int) Math.round(viewW * 9.0 / 16.0), 58, Math.max(58, screenH / 2 - 40));

        int headerH = 14;
        int footerH = 13;
        int alertBannerH = sync.motionAlertActive() ? 13 : 0;
        int pad = 3;
        int frameW = viewW + pad * 2;
        int frameH = alertBannerH + headerH + viewH + footerH + pad * 2;

        int margin = 8;
        int fx;
        int fy;
        switch (ClientConfig.getBodycamPipCorner()) {
            case TOP_LEFT -> { fx = margin; fy = margin; }
            case BOTTOM_LEFT -> { fx = margin; fy = screenH - frameH - margin - 18; }
            case BOTTOM_RIGHT -> { fx = screenW - frameW - margin; fy = screenH - frameH - margin - 18; }
            default -> { fx = screenW - frameW - margin; fy = margin + 4; }
        }
        fx = Mth.clamp(fx, 4, Math.max(4, screenW - frameW - 4));
        fy = Mth.clamp(fy, 4, Math.max(4, screenH - frameH - 4));

        BodycamVisionMode vision = BodycamVisionMode.fromOrdinal(sync.visionMode());
        boolean pulseAlert = sync.motionAlertActive() && (((System.currentTimeMillis() / 300L) & 1L) == 0L);
        int accent = sync.motionAlertActive()
                ? (pulseAlert ? 0xFFEF4444 : 0xFFF59E0B)
                : (sync.crossDimensional() && !sync.sameDimension() ? 0xFFC084FC : vision.getAccentColor());

        // Outer AE2/Mek metallic dark chassis
        graphics.fill(fx, fy, fx + frameW, fy + frameH, 0xD80B1018);
        PipRenderEngine.drawOutline(graphics, fx, fy, frameW, frameH, sync.motionAlertActive() ? accent : 0xFF283748);
        graphics.fill(fx + 1, fy + 1, fx + frameW - 1, fy + 2, accent);
        graphics.fill(fx + 1, fy + 1, fx + 4, fy + 3, accent);
        graphics.fill(fx + frameW - 4, fy + 1, fx + frameW - 1, fy + 3, accent);
        graphics.fill(fx + 1, fy + frameH - 3, fx + 4, fy + frameH - 1, accent);
        graphics.fill(fx + frameW - 4, fy + frameH - 3, fx + frameW - 1, fy + frameH - 1, accent);

        // Optional pulsing motion-detection banner
        int curY = fy + pad;
        if (sync.motionAlertActive()) {
            graphics.fill(fx + pad, curY, fx + frameW - pad, curY + 11, pulseAlert ? 0xCC7F1D1D : 0xCC78350F);
            String alertTxt = "[MOTION DETECTED: " + (sync.motionAlertSource().isEmpty() ? sync.targetName() : sync.motionAlertSource()) + "]";
            alertTxt = PipRenderEngine.truncateToWidth(mc, alertTxt, viewW - 4);
            graphics.text(mc.font, alertTxt, fx + pad + 2, curY + 2, 0xFFFDE68A, false);
            curY += alertBannerH;
        }

        // --- TOP HEADER BAR ([KIND] Target Name + Distance + Signal Bars) ---
        int headY = curY;
        boolean blinkOn = ((System.currentTimeMillis() / 550L) & 1L) == 0L;
        int recColor = blinkOn ? 0xFFEF4444 : 0xFF7F1D1D;
        graphics.fill(fx + pad + 1, headY + 3, fx + pad + 5, headY + 7, recColor);

        String kindTag = "[" + (sync.sourceKind() != null && !sync.sourceKind().isEmpty() ? sync.sourceKind() : "UNIT") + "]";
        int kindCol = switch (sync.sourceKind() != null ? sync.sourceKind() : "") {
            case "DRONE" -> 0xFF38BDF8;
            case "MEK" -> 0xFF34D399;
            case "PLAYER" -> 0xFFFBBF24;
            default -> 0xFF94A3B8;
        };
        int kindW = mc.font.width(kindTag);

        String distStr = sync.sameDimension()
                ? String.format(Locale.US, "%.0fm", Math.max(0.0F, sync.distance()))
                : "X-DIM";
        int distW = mc.font.width(distStr);
        int barsW = 14;
        int rightBlockW = distW + barsW + 4;

        int kindX = fx + pad + 7;
        graphics.text(mc.font, kindTag, kindX, headY + 1, kindCol, false);

        int nameX = kindX + kindW + 3;
        int maxNameW = Math.max(20, viewW - (nameX - (fx + pad)) - rightBlockW - 3);
        String targetLabel = PipRenderEngine.truncateToWidth(mc, sync.targetName(), maxNameW);
        graphics.text(mc.font, targetLabel, nameX, headY + 1, 0xFFE2E8F0, false);

        int distX = fx + frameW - pad - distW - barsW - 3;
        graphics.text(mc.font, distStr, distX, headY + 1,
                sync.sameDimension() ? 0xFF7DD3FC : 0xFFD8B4FE, false);

        int sig = Mth.clamp(sync.signalStrength(), 0, 100);
        int activeBars = sig >= 80 ? 4 : (sig >= 55 ? 3 : (sig >= 30 ? 2 : (sig > 0 ? 1 : 0)));
        int barColor = activeBars >= 3 ? 0xFF2ECC71 : (activeBars == 2 ? 0xFFF59E0B : 0xFFEF4444);
        int barsX = fx + frameW - pad - barsW;
        for (int b = 0; b < 4; b++) {
            int bh = 2 + b * 2;
            int bx = barsX + b * 3;
            int by = headY + 9 - bh;
            graphics.fill(bx, by, bx + 2, headY + 9, b < activeBars ? barColor : 0xFF283544);
        }

        // --- MAIN OFFSCREEN PiP VIEWPORT ---
        int vx = fx + pad;
        int vy = headY + headerH;
        PipRenderEngine.drawOutline(graphics, vx - 1, vy - 1, viewW + 2, viewH + 2, 0xFF1F2D3C);
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                handle.getTextureId(),
                vx, vy,
                0.0F, 0.0F,
                viewW, viewH,
                handle.getWidth(), handle.getHeight(),
                handle.getWidth(), handle.getHeight()
        );

        // Tactical Target Callouts & Scout Drone Waypoint overlays
        PipRenderEngine.renderOverlays(graphics, mc, vx, vy, viewW, viewH, latestRenderResult, sync.patrolIndex(), false);

        // Subtle tactical corner brackets inside viewport
        int brk = 6;
        int brkCol = (accent & 0x00FFFFFF) | 0xB0000000;
        graphics.fill(vx + 2, vy + 2, vx + 2 + brk, vy + 3, brkCol);
        graphics.fill(vx + 2, vy + 2, vx + 3, vy + 2 + brk, brkCol);
        graphics.fill(vx + viewW - 2 - brk, vy + 2, vx + viewW - 2, vy + 3, brkCol);
        graphics.fill(vx + viewW - 3, vy + 2, vx + viewW - 2, vy + 2 + brk, brkCol);
        graphics.fill(vx + 2, vy + viewH - 3, vx + 2 + brk, vy + viewH - 2, brkCol);
        graphics.fill(vx + 2, vy + viewH - 2 - brk, vx + 3, vy + viewH - 2, brkCol);
        graphics.fill(vx + viewW - 2 - brk, vy + viewH - 3, vx + viewW - 2, vy + viewH - 2, brkCol);
        graphics.fill(vx + viewW - 3, vy + viewH - 2 - brk, vx + viewW - 2, vy + viewH - 2, brkCol);

        // Center optical crosshair reticle
        int cx = vx + viewW / 2;
        int cy = vy + viewH / 2;
        graphics.fill(cx - 4, cy, cx - 1, cy + 1, brkCol);
        graphics.fill(cx + 2, cy, cx + 5, cy + 1, brkCol);
        graphics.fill(cx, cy - 4, cx + 1, cy - 1, brkCol);
        graphics.fill(cx, cy + 2, cx + 1, cy + 5, brkCol);

        // Zoom badge top-left + Motion Armed pill
        String zoomTag = Math.max(1, sync.zoomLevel()) + "x" + (sync.motionArmed() ? " [ARM]" : "");
        int zW = mc.font.width(zoomTag) + 4;
        graphics.fill(vx + 4, vy + 4, vx + 4 + zW, vy + 14, 0x99080E16);
        graphics.text(mc.font, zoomTag, vx + 6, vy + 5, sync.motionArmed() ? 0xFFF59E0B : accent, false);

        // Patrol status pill bottom-left inside viewport for patrolling Scout Drones
        if (sync.patrolMode() != AioSecurityDroneEntity.PATROL_ROUTE_NONE && sync.patrolTotal() > 0) {
            String patTag = "[PATROL: W" + (sync.patrolIndex() + 1) + "/W" + sync.patrolTotal() + "]";
            int pW = mc.font.width(patTag) + 4;
            graphics.fill(vx + 4, vy + viewH - 13, vx + 4 + pW, vy + viewH - 3, 0xAA080E16);
            graphics.text(mc.font, patTag, vx + 6, vy + viewH - 12, 0xFF38BDF8, false);
        }

        // Target HP mini-bar top-right
        if (sync.targetMaxHealth() > 0.0F) {
            int hpW = 28;
            int hpX = vx + viewW - hpW - 4;
            int hpY = vy + 6;
            float hpPct = Mth.clamp(sync.targetHealth() / sync.targetMaxHealth(), 0.0F, 1.0F);
            int hpCol = hpPct > 0.5F ? 0xFF2ECC71 : (hpPct > 0.25F ? 0xFFF59E0B : 0xFFEF4444);
            graphics.fill(hpX - 1, hpY - 1, hpX + hpW + 1, hpY + 4, 0xB0080E16);
            int fillW = Math.round(hpW * hpPct);
            if (fillW > 0) {
                graphics.fill(hpX, hpY, hpX + fillW, hpY + 3, hpCol);
            }
        }

        // --- BOTTOM FOOTER BAR (Vision Mode + Channel + FE Draw) ---
        int footY = vy + viewH + 2;
        String modeTag = "[" + vision.getShortTag() + "]";
        String chTag = "CH " + (sync.activeIndex() + 1) + "/" + Math.max(1, sync.totalChannels());
        String feTag = sync.fePerTick() > 0 ? (sync.fePerTick() + " FE/t") : "CREATIVE";

        int modeW = mc.font.width(modeTag);
        int chW = mc.font.width(chTag);
        int feW = mc.font.width(feTag);

        graphics.text(mc.font, modeTag, vx + 1, footY + 1, vision.getAccentColor(), false);
        graphics.text(mc.font, feTag, vx + viewW - feW - 1, footY + 1, 0xFFFBBF24, false);

        int leftEdge = vx + 1 + modeW + 4;
        int rightEdge = vx + viewW - feW - 5;
        if (rightEdge - leftEdge >= chW) {
            int chX = leftEdge + (rightEdge - leftEdge - chW) / 2;
            graphics.text(mc.font, chTag, chX, footY + 1, 0xFF94A3B8, false);
        }
    }
}
