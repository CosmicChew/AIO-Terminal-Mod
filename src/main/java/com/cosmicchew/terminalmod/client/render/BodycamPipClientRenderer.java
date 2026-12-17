package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.config.ClientConfig;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.item.BodycamVisionMode;
import com.cosmicchew.terminalmod.item.MekSuitUpgrade;
import com.cosmicchew.terminalmod.network.BodycamFeedSyncPayload;
import com.cosmicchew.terminalmod.network.BodycamRelayFramePayload;
import com.cosmicchew.terminalmod.network.BodycamRelayRequestPayload;
import com.cosmicchew.terminalmod.network.BodycamRelayUploadPayload;
import com.cosmicchew.terminalmod.network.SyncBodycamRelayDemandPayload;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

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
    public record RelayFrame(int width, int height, int[] pixels) {}

    private static final Map<UUID, RelayFrame> RELAY_FRAME_CACHE = new ConcurrentHashMap<>();
    private static final Map<UUID, ArrayDeque<Long>> RELAY_FRAME_TIMESTAMPS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_RELAY_FRAME_MS = new ConcurrentHashMap<>();

    private static final ExecutorService RELAY_ENCODER_EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "aioterminalmod-relay-encode");
        t.setDaemon(true);
        return t;
    });
    private static final ExecutorService RELAY_DECODER_EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "aioterminalmod-relay-decode");
        t.setDaemon(true);
        return t;
    });
    private static final AtomicBoolean RELAY_ENCODE_IN_FLIGHT = new AtomicBoolean(false);

    private static volatile boolean relayDemandActive = false;
    private static volatile int relayServerMaxFps = 10;
    private static volatile int relayBaseW = 160;
    private static volatile int relayBaseH = 90;
    private static long lastRelayCaptureMs = 0L;
    @Nullable
    private static PipStreamPool.StreamHandle relayCaptureHandle = null;

    @Nullable
    public static RelayFrame getCachedRelayFrame(@Nullable UUID targetUuid) {
        return targetUuid != null ? RELAY_FRAME_CACHE.get(targetUuid) : null;
    }

    public static void clearCachedRelayFrame(@Nullable UUID targetUuid) {
        if (targetUuid != null) {
            RELAY_FRAME_CACHE.remove(targetUuid);
            RELAY_FRAME_TIMESTAMPS.remove(targetUuid);
            LAST_RELAY_FRAME_MS.remove(targetUuid);
        }
    }

    public static int getRelayFps(@Nullable UUID targetUuid) {
        if (targetUuid == null) return 0;
        long now = System.currentTimeMillis();
        Long last = LAST_RELAY_FRAME_MS.get(targetUuid);
        if (last == null || (now - last) > 1500L) {
            return 0;
        }
        ArrayDeque<Long> deque = RELAY_FRAME_TIMESTAMPS.get(targetUuid);
        if (deque == null) return 0;
        synchronized (deque) {
            long cutoff = now - 1000L;
            while (!deque.isEmpty() && deque.peekFirst() < cutoff) {
                deque.pollFirst();
            }
            return deque.size();
        }
    }

    public static boolean isRenderingBodycam() {
        return isRenderingBodycam;
    }

    public static void setRenderingBodycam(boolean active) {
        isRenderingBodycam = active;
    }

    private static int[] lastRemotePixels = new int[0];
    private static int lastRemoteW = 0;
    private static int lastRemoteH = 0;
    @Nullable
    private static UUID lastRelayTargetUuid = null;
    private static int[] lastRelayPixels = new int[0];
    private static int lastRelayW = 0;
    private static int lastRelayH = 0;
    private static volatile boolean isRenderingBodycam = false;
    private static long lastMekEquipSoundMs = 0L;
    private static final net.minecraft.world.item.Item[] LAST_CLIENT_ARMOR = new net.minecraft.world.item.Item[4];

    private BodycamPipClientRenderer() {}

    public static void onFeedSync(BodycamFeedSyncPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (payload == null || !payload.active()
                || (mc != null && mc.player != null && payload.targetUuid() != null
                && payload.targetUuid().equals(mc.player.getUUID())
                && !ClientConfig.ALLOW_SELF_BODYCAM_PREVIEW.get())) {
            if (lastRelayTargetUuid != null) {
                clearCachedRelayFrame(lastRelayTargetUuid);
            }
            if (latestSync != null && latestSync.targetUuid() != null) {
                clearCachedRelayFrame(latestSync.targetUuid());
            }
            latestSync = (payload != null && !payload.active()) ? payload : null;
            releasePoolHandle();
            latestRenderResult = PipRenderEngine.RenderResult.EMPTY;
            lastRemotePixels = new int[0];
            lastRemoteW = 0;
            lastRemoteH = 0;
            lastRelayTargetUuid = null;
            lastRelayPixels = new int[0];
            lastRelayW = 0;
            lastRelayH = 0;
            wasMotionAlertActive = false;
            return;
        }
        if (lastRelayTargetUuid != null && !lastRelayTargetUuid.equals(payload.targetUuid())) {
            lastRelayTargetUuid = payload.targetUuid();
            lastRelayPixels = new int[0];
            lastRelayW = 0;
            lastRelayH = 0;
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
        lastRelayTargetUuid = null;
        lastRelayPixels = new int[0];
        lastRelayW = 0;
        lastRelayH = 0;
        RELAY_FRAME_CACHE.clear();
        RELAY_FRAME_TIMESTAMPS.clear();
        LAST_RELAY_FRAME_MS.clear();
        relayDemandActive = false;
        lastRelayCaptureMs = 0L;
        RELAY_ENCODE_IN_FLIGHT.set(false);
        releaseRelayCaptureHandle();
        lastRenderTimeMs = 0L;
        isRenderingBodycam = false;
        wasMotionAlertActive = false;
        lastMekEquipSoundMs = 0L;
        java.util.Arrays.fill(LAST_CLIENT_ARMOR, null);
        releasePoolHandle();
        com.cosmicchew.terminalmod.client.AioTacticalTableScreen.clearClientCache();
        com.cosmicchew.terminalmod.client.TacticalTabletScreen.clearClientCache();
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

    private static void releaseRelayCaptureHandle() {
        if (relayCaptureHandle != null) {
            PipStreamPool.release(relayCaptureHandle);
            relayCaptureHandle = null;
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
        if (sync.targetUuid() != null && sync.targetUuid().equals(mc.player.getUUID())
                && !ClientConfig.ALLOW_SELF_BODYCAM_PREVIEW.get()) {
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

        boolean liveCamMode = sync.sameDimension() && mc.level != null
                && sync.targetEntityId() >= 0 && mc.level.getEntity(sync.targetEntityId()) != null;
        int texW = liveCamMode ? ClientConfig.getLiveCamRenderWidth() : ClientConfig.getRelayCaptureWidth();
        int texH = liveCamMode ? ClientConfig.getLiveCamRenderHeight() : ClientConfig.getRelayCaptureHeight();

        if (streamHandle == null) {
            streamHandle = PipStreamPool.acquire(POOL_KEY, texW, texH);
        } else {
            streamHandle = PipStreamPool.ensureResolution(streamHandle, texW, texH);
        }
        if (streamHandle == null) return;
        streamHandle.setLinearFiltering(liveCamMode && ClientConfig.isLiveCamSmoothFiltering());

        int fpsCap = liveCamMode ? ClientConfig.getLiveCamFpsCap() : Math.max(5, ClientConfig.getBodycamPipFps());
        long frameIntervalMs = Math.max(16L, 1000L / fpsCap);
        if (nowMs - lastRenderTimeMs >= frameIntervalMs && !isRenderingBodycam) {
            lastRenderTimeMs = nowMs;
            float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
            boolean hasRelay = lastRelayPixels.length > 0 && lastRelayW > 0 && lastRelayH > 0;
            int[] fallbackPixels = hasRelay ? lastRelayPixels : lastRemotePixels;
            int fallbackW = hasRelay ? lastRelayW : lastRemoteW;
            int fallbackH = hasRelay ? lastRelayH : lastRemoteH;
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
                    fallbackW,
                    fallbackH,
                    fallbackPixels
            );
            isRenderingBodycam = true;
            try {
                latestRenderResult = PipRenderEngine.renderFeed(mc.level, spec, streamHandle, partialTick);
            } finally {
                isRenderingBodycam = false;
            }
        }

        renderHudFrame(graphics, mc, sync, streamHandle, texW, texH);
    }

    public static void onRelayDemandSync(SyncBodycamRelayDemandPayload payload) {
        if (payload == null || !payload.active()) {
            relayDemandActive = false;
            lastRelayCaptureMs = 0L;
            releaseRelayCaptureHandle();
            return;
        }
        relayServerMaxFps = Mth.clamp(payload.maxFps(), 1, 20);
        relayBaseW = Mth.clamp(payload.width(), 64, 384);
        relayBaseH = Mth.clamp(payload.height(), 36, 216);
        if (!relayDemandActive) {
            lastRelayCaptureMs = 0L;
        }
        relayDemandActive = true;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!relayDemandActive) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.level == null || isRenderingBodycam) return;

        int effectiveFps = Math.max(1, Math.min(relayServerMaxFps, ClientConfig.getRelayCaptureFps()));
        long intervalMs = Math.max(50L, 1000L / effectiveFps);
        long nowMs = System.currentTimeMillis();
        if (nowMs - lastRelayCaptureMs < intervalMs) return;

        if (!RELAY_ENCODE_IN_FLIGHT.compareAndSet(false, true)) {
            return;
        }
        lastRelayCaptureMs = nowMs;

        double scale = Mth.clamp(ClientConfig.getRelayResolutionScale(), 0.5, 1.0);
        int baseW = ClientConfig.getRelayCaptureWidth();
        int baseH = ClientConfig.getRelayCaptureHeight();
        int capW = Math.max(96, Math.min(426, (int) Math.round(baseW * scale)));
        int capH = Math.max(54, Math.min(240, (int) Math.round(baseH * scale)));

        if (relayCaptureHandle == null) {
            relayCaptureHandle = PipStreamPool.acquire("relay_capture", capW, capH);
        } else {
            relayCaptureHandle = PipStreamPool.ensureResolution(relayCaptureHandle, capW, capH);
        }
        if (relayCaptureHandle == null) {
            RELAY_ENCODE_IN_FLIGHT.set(false);
            return;
        }

        int visionMode = 0;
        int zoomLevel = 1;
        if (latestSync != null && latestSync.active() && mc.player.getUUID().equals(latestSync.targetUuid())) {
            visionMode = latestSync.visionMode();
            zoomLevel = latestSync.zoomLevel();
        }

        int[] copiedPixels;
        isRenderingBodycam = true;
        try {
            PipRenderEngine.FeedSpec spec = new PipRenderEngine.FeedSpec(
                    "relay_capture",
                    mc.player.getId(),
                    "PLAYER",
                    mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                    mc.player.getYHeadRot(), mc.player.getXRot(), mc.player.getEyeHeight(),
                    true,
                    visionMode,
                    zoomLevel,
                    false,
                    java.util.List.of(),
                    0, 0, new int[0]
            );
            PipRenderEngine.renderFeed(mc.level, spec, relayCaptureHandle, 1.0F);
            NativeImage img = relayCaptureHandle.getPixels();
            if (img == null) {
                RELAY_ENCODE_IN_FLIGHT.set(false);
                return;
            }
            copiedPixels = new int[capW * capH];
            for (int y = 0; y < capH; y++) {
                for (int x = 0; x < capW; x++) {
                    copiedPixels[y * capW + x] = img.getPixel(x, y);
                }
            }
        } finally {
            isRenderingBodycam = false;
        }

        final UUID selfUuid = mc.player.getUUID();
        final int finalCapW = capW;
        final int finalCapH = capH;
        CompletableFuture.runAsync(() -> {
            try {
                int outW = finalCapW;
                int outH = finalCapH;
                byte[] png = encodePixelsToPng(copiedPixels, outW, outH);
                if (png.length > BodycamRelayUploadPayload.MAX_RELAY_BYTES && outW >= 96 && outH >= 54) {
                    int halfW = Math.max(48, outW / 2);
                    int halfH = Math.max(27, outH / 2);
                    int[] downscaled = downscalePixels(copiedPixels, outW, outH, halfW, halfH);
                    png = encodePixelsToPng(downscaled, halfW, halfH);
                    outW = halfW;
                    outH = halfH;
                }
                if (png.length > 0 && png.length <= BodycamRelayUploadPayload.MAX_RELAY_BYTES) {
                    final byte[] finalPng = png;
                    final int sendW = outW;
                    final int sendH = outH;
                    mc.execute(() -> {
                        if (relayDemandActive && mc.player != null && mc.getConnection() != null) {
                            ClientPacketDistributor.sendToServer(
                                    new BodycamRelayUploadPayload(selfUuid, sendW, sendH, finalPng)
                            );
                        }
                    });
                }
            } finally {
                RELAY_ENCODE_IN_FLIGHT.set(false);
            }
        }, RELAY_ENCODER_EXEC);
    }

    public static void onRelayRequest(BodycamRelayRequestPayload payload) {
        if (payload == null) return;
        onRelayDemandSync(new SyncBodycamRelayDemandPayload(true, relayServerMaxFps, relayBaseW, relayBaseH));
    }

    public static void onRelayFrameReceived(BodycamRelayFramePayload payload) {
        if (payload == null || payload.imageBytes() == null || payload.imageBytes().length == 0) return;
        final UUID targetUuid = payload.targetUuid();
        final byte[] bytes = payload.imageBytes();
        CompletableFuture.runAsync(() -> {
            try (NativeImage decoded = NativeImage.read(new ByteArrayInputStream(bytes))) {
                int w = decoded.getWidth();
                int h = decoded.getHeight();
                if (w <= 0 || h <= 0) return;
                int[] pixels = new int[w * h];
                for (int y = 0; y < h; y++) {
                    for (int x = 0; x < w; x++) {
                        pixels[y * w + x] = decoded.getPixel(x, y);
                    }
                }
                Minecraft mc = Minecraft.getInstance();
                if (mc == null) return;
                mc.execute(() -> {
                    long now = System.currentTimeMillis();
                    LAST_RELAY_FRAME_MS.put(targetUuid, now);
                    ArrayDeque<Long> deque = RELAY_FRAME_TIMESTAMPS.computeIfAbsent(targetUuid, k -> new ArrayDeque<>());
                    synchronized (deque) {
                        deque.addLast(now);
                        long cutoff = now - 1000L;
                        while (!deque.isEmpty() && deque.peekFirst() < cutoff) {
                            deque.pollFirst();
                        }
                    }

                    RELAY_FRAME_CACHE.put(targetUuid, new RelayFrame(w, h, pixels));
                    if (latestSync != null && latestSync.active() && targetUuid.equals(latestSync.targetUuid())) {
                        lastRelayTargetUuid = targetUuid;
                        lastRelayW = w;
                        lastRelayH = h;
                        lastRelayPixels = pixels;
                        if (streamHandle != null && mc.level != null) {
                            boolean liveCamMode = latestSync.sameDimension()
                                    && latestSync.targetEntityId() >= 0
                                    && mc.level.getEntity(latestSync.targetEntityId()) != null;
                            if (!liveCamMode) {
                                NativeImage dst = streamHandle.getPixels();
                                if (dst != null) {
                                    PipRenderEngine.renderUpscaledRemoteFrame(
                                            dst,
                                            streamHandle.getWidth(),
                                            streamHandle.getHeight(),
                                            pixels,
                                            w,
                                            h,
                                            ClientConfig.isBodycamShowScanlines()
                                    );
                                    streamHandle.upload();
                                }
                            }
                        }
                    }
                });
            } catch (IOException ignored) {
            }
        }, RELAY_DECODER_EXEC);
    }

    private static int[] downscalePixels(int[] src, int srcW, int srcH, int dstW, int dstH) {
        int[] out = new int[dstW * dstH];
        for (int y = 0; y < dstH; y++) {
            int sy = Math.min(srcH - 1, (y * srcH) / dstH);
            for (int x = 0; x < dstW; x++) {
                int sx = Math.min(srcW - 1, (x * srcW) / dstW);
                out[y * dstW + x] = src[sy * srcW + sx];
            }
        }
        return out;
    }

    private static byte[] encodePixelsToPng(int[] pixels, int w, int h) {
        try {
            ByteArrayOutputStream raw = new ByteArrayOutputStream(h * (1 + w * 3));
            for (int y = 0; y < h; y++) {
                raw.write(0); // filter type 0
                int rowOff = y * w;
                for (int x = 0; x < w; x++) {
                    int argb = pixels[rowOff + x];
                    raw.write((argb >> 16) & 0xFF);
                    raw.write((argb >> 8) & 0xFF);
                    raw.write(argb & 0xFF);
                }
            }
            ByteArrayOutputStream compressed = new ByteArrayOutputStream();
            Deflater deflater = new Deflater(Deflater.BEST_SPEED);
            try (DeflaterOutputStream def = new DeflaterOutputStream(compressed, deflater)) {
                def.write(raw.toByteArray());
            } finally {
                deflater.end();
            }
            ByteArrayOutputStream png = new ByteArrayOutputStream();
            DataOutputStream out = new DataOutputStream(png);
            out.write(new byte[]{(byte) 137, 80, 78, 71, 13, 10, 26, 10});
            ByteArrayOutputStream ihdr = new ByteArrayOutputStream(13);
            DataOutputStream ihdrOut = new DataOutputStream(ihdr);
            ihdrOut.writeInt(w);
            ihdrOut.writeInt(h);
            ihdrOut.writeByte(8); // bit depth
            ihdrOut.writeByte(2); // RGB
            ihdrOut.writeByte(0);
            ihdrOut.writeByte(0);
            ihdrOut.writeByte(0);
            writePngChunk(out, "IHDR", ihdr.toByteArray());
            writePngChunk(out, "IDAT", compressed.toByteArray());
            writePngChunk(out, "IEND", new byte[0]);
            return png.toByteArray();
        } catch (IOException e) {
            return new byte[0];
        }
    }

    private static void writePngChunk(DataOutputStream out, String type, byte[] data) throws IOException {
        out.writeInt(data.length);
        byte[] typeBytes = type.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        out.write(typeBytes);
        out.write(data);
        CRC32 crc = new CRC32();
        crc.update(typeBytes);
        crc.update(data);
        out.writeInt((int) crc.getValue());
    }

    private static void renderHudFrame(
            GuiGraphicsExtractor graphics,
            Minecraft mc,
            BodycamFeedSyncPayload sync,
            PipStreamPool.StreamHandle handle,
            int texW,
            int texH
    ) {
        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();

        double scale = Mth.clamp(ClientConfig.getBodycamPipScale(), 0.6, 2.0);
        int viewW = Mth.clamp((int) Math.round(200.0 * scale), 120, Math.max(120, screenW / 2 - 20));
        int viewH = Mth.clamp((int) Math.round(viewW * 9.0 / 16.0), 68, Math.max(68, screenH / 2 - 40));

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

        // --- TOP HEADER BAR (LIVE CAM | Name [WxH] or SIGNAL RELAY | Name + Signal Bars) ---
        int headY = curY;
        boolean liveCamMode = sync.sameDimension() && mc.level != null
                && sync.targetEntityId() >= 0 && mc.level.getEntity(sync.targetEntityId()) != null;
        boolean blinkOn = ((System.currentTimeMillis() / 550L) & 1L) == 0L;
        int recColor = liveCamMode
                ? (blinkOn ? 0xFFEF4444 : 0xFF7F1D1D)
                : (blinkOn ? 0xFFC084FC : 0xFF581C87);
        graphics.fill(fx + pad + 1, headY + 3, fx + pad + 5, headY + 7, recColor);

        int relayFps = liveCamMode ? 0 : getRelayFps(sync.targetUuid());
        String headerTitle = liveCamMode
                ? ("LIVE CAM | " + sync.targetName() + " [200x112]")
                : I18n.get("hud.aioterminalmod.bodycam.signal_relay_fps", sync.targetName(), relayFps);
        int barsW = 14;
        int maxHeaderW = Math.max(40, viewW - 7 - barsW - 4);
        String headerLabel = PipRenderEngine.truncateToWidth(mc, headerTitle, maxHeaderW);
        graphics.text(mc.font, headerLabel, fx + pad + 7, headY + 1,
                liveCamMode ? 0xFFE2E8F0 : 0xFFD8B4FE, false);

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

        // Top-left viewport telemetry: [DIMENSION] (in SIGNAL RELAY), HP/SUIT %, and TGT: <target>
        int telY = vy + 4;
        if (!liveCamMode) {
            String dimBadge = "[" + formatDimensionBadge(sync.targetDim()) + "]";
            int dimW = mc.font.width(dimBadge) + 4;
            graphics.fill(vx + 4, telY, vx + 4 + dimW, telY + 10, 0xAA080E16);
            graphics.text(mc.font, dimBadge, vx + 6, telY + 1, 0xFFD8B4FE, false);
            telY += 11;
        }
        String hpSuitLine = String.format(Locale.US, "HP %.0f/%.0f | SUIT %d%%",
                Math.max(0.0F, sync.targetHealth()),
                Math.max(1.0F, sync.targetMaxHealth()),
                Mth.clamp(sync.targetSuitPct(), 0, 100));
        int hsW = Math.min(viewW - 40, mc.font.width(hpSuitLine) + 4);
        graphics.fill(vx + 4, telY, vx + 4 + hsW, telY + 10, 0x99080E16);
        graphics.text(mc.font, PipRenderEngine.truncateToWidth(mc, hpSuitLine, viewW - 44), vx + 6, telY + 1, 0xFFE2E8F0, false);
        telY += 11;

        String tgtLine = "TGT: " + (sync.targetLookAt() != null && !sync.targetLookAt().isEmpty() ? sync.targetLookAt() : "—");
        String tgtTrimmed = PipRenderEngine.truncateToWidth(mc, tgtLine, viewW - 12);
        int tgtW = mc.font.width(tgtTrimmed) + 4;
        graphics.fill(vx + 4, telY, vx + 4 + tgtW, telY + 10, 0x99080E16);
        graphics.text(mc.font, tgtTrimmed, vx + 6, telY + 1, accent, false);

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

        // --- BOTTOM FOOTER BAR (HP <hp>/<maxHp> | FE <fePct>% | Threats <threatCount>) ---
        int footY = vy + viewH + 2;
        String footerText = String.format(Locale.US, "HP %.0f/%.0f | FE %d%% | Threats %d",
                Math.max(0.0F, sync.targetHealth()),
                Math.max(1.0F, sync.targetMaxHealth()),
                Mth.clamp(sync.viewerFePct(), 0, 100),
                Math.max(0, sync.threatCount()));
        String footerTrimmed = PipRenderEngine.truncateToWidth(mc, footerText, viewW - 2);
        int threatCol = sync.threatCount() > 0 ? 0xFFF59E0B : 0xFF94A3B8;
        graphics.text(mc.font, footerTrimmed, vx + 1, footY + 1, threatCol, false);
    }

    private static String formatDimensionBadge(String dimId) {
        if (dimId == null || dimId.isEmpty()) return "UNKNOWN";
        int colon = dimId.indexOf(':');
        String path = colon >= 0 ? dimId.substring(colon + 1) : dimId;
        return path.toUpperCase(Locale.ROOT);
    }
}
