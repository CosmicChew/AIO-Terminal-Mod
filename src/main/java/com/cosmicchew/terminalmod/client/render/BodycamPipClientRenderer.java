package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.config.ClientConfig;
import com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.cosmicchew.terminalmod.entity.MekFollowerEntity;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.item.BodycamVisionMode;
import com.cosmicchew.terminalmod.item.MekSuitUpgrade;
import com.cosmicchew.terminalmod.network.BodycamFeedSyncPayload;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Decoupled client-side offscreen PiP ray-marched renderer & AE2/Mek-styled HUD frame
 * for the AIO Mek Suit Helmet Tactical Bodycam module.
 * - Zero recursive {@code LevelRenderer.renderLevel} calls (zero main framebuffer or HUD flicker).
 * - Uses a reference-counted {@link PipStreamPool} {@code DynamicTexture} updated at the configured FPS cap.
 * - Excludes the camera source entity's bounding box & helmet/head mesh with smooth close-range near-plane hysteresis.
 * - Supports Standard, Night-Vision, Thermal, and 1x/2x/4x Optical Zoom modes.
 */
@EventBusSubscriber(modid = TerminalMod.MODID, value = Dist.CLIENT)
public final class BodycamPipClientRenderer {
    private static final String POOL_KEY = "helmet_bodycam";

    @Nullable
    private static BodycamFeedSyncPayload latestSync = null;
    @Nullable
    private static PipStreamPool.StreamHandle streamHandle = null;
    private static long lastRenderTimeMs = 0L;
    private static long lastSyncReceivedMs = 0L;
    private static float smoothNearPlane = 0.48F;
    private static int[] lastRemotePixels = new int[0];
    private static int lastRemoteW = 0;
    private static int lastRemoteH = 0;

    private BodycamPipClientRenderer() {}

    public static void onFeedSync(BodycamFeedSyncPayload payload) {
        if (payload == null || !payload.active()) {
            latestSync = payload;
            releasePoolHandle();
            lastRemotePixels = new int[0];
            lastRemoteW = 0;
            lastRemoteH = 0;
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
    }

    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        latestSync = null;
        lastRemotePixels = new int[0];
        lastRemoteW = 0;
        lastRemoteH = 0;
        lastRenderTimeMs = 0L;
        smoothNearPlane = 0.48F;
        releasePoolHandle();
        PipStreamPool.releaseAll();
    }

    private static void releasePoolHandle() {
        if (streamHandle != null) {
            PipStreamPool.release(streamHandle);
            streamHandle = null;
        }
    }

    /**
     * Registered on {@code RegisterGuiLayersEvent} above all layers.
     */
    public static void renderHud(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) return;

        BodycamFeedSyncPayload sync = latestSync;
        if (sync == null || !sync.active()) {
            releasePoolHandle();
            return;
        }

        // Guard against stale client state if helmet or chip was removed before next sync
        if (!AioMekArmorItem.isUpgradeEnabledInSlot(mc.player, EquipmentSlot.HEAD, MekSuitUpgrade.TACTICAL_BODYCAM)) {
            releasePoolHandle();
            return;
        }

        // Stale timeout safeguard (5s without server heartbeat -> drop display)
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

        // Throttle offscreen ray-march updates to configured FPS cap
        int fpsCap = Math.max(5, ClientConfig.getBodycamPipFps());
        long frameIntervalMs = Math.max(33L, 1000L / fpsCap);
        if (nowMs - lastRenderTimeMs >= frameIntervalMs) {
            lastRenderTimeMs = nowMs;
            float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
            updateOffscreenFrame(mc.level, sync, streamHandle, partialTick);
        }

        renderHudFrame(graphics, mc, sync, streamHandle);
    }

    private static void updateOffscreenFrame(
            ClientLevel level,
            BodycamFeedSyncPayload sync,
            PipStreamPool.StreamHandle handle,
            float partialTick
    ) {
        NativeImage img = handle.getPixels();
        if (img == null) return;

        int w = handle.getWidth();
        int h = handle.getHeight();
        BodycamVisionMode vision = BodycamVisionMode.fromOrdinal(sync.visionMode());
        int zoom = Math.max(1, sync.zoomLevel());
        boolean scanlines = ClientConfig.isBodycamShowScanlines();

        // Try local ClientLevel ray-marching if in same dimension and target chunk is loaded
        Entity liveTarget = (sync.sameDimension() && sync.targetEntityId() >= 0)
                ? level.getEntity(sync.targetEntityId())
                : null;
        BlockPos targetBlockPos = liveTarget != null
                ? liveTarget.blockPosition()
                : BlockPos.containing(sync.targetX(), sync.targetY(), sync.targetZ());
        boolean localLoaded = sync.sameDimension() && level.isLoaded(targetBlockPos);

        if (localLoaded) {
            renderClientLevelRaymarch(level, liveTarget, sync, img, w, h, vision, zoom, scanlines, partialTick);
        } else if (lastRemotePixels.length > 0 && lastRemoteW > 0 && lastRemoteH > 0) {
            renderUpscaledRemoteFrame(img, w, h, lastRemotePixels, lastRemoteW, lastRemoteH, vision, scanlines);
        } else {
            renderNoSignalBackdrop(img, w, h, vision, scanlines);
        }

        handle.upload();
    }

    /**
     * Decoupled 3D Amanatides-Woo DDA voxel ray-marcher + entity silhouette intersector
     * running strictly against {@link ClientLevel} into a {@link NativeImage}.
     */
    private static void renderClientLevelRaymarch(
            ClientLevel level,
            @Nullable Entity liveTarget,
            BodycamFeedSyncPayload sync,
            NativeImage img,
            int w,
            int h,
            BodycamVisionMode vision,
            int zoom,
            boolean scanlines,
            float partialTick
    ) {
        Vec3 eyePos;
        float yawDeg;
        float pitchDeg;
        double halfWidth;
        AABB selfExcludedBox;

        if (liveTarget != null) {
            eyePos = liveTarget.getEyePosition(partialTick);
            yawDeg = liveTarget.getViewYRot(partialTick);
            pitchDeg = liveTarget.getViewXRot(partialTick);
            halfWidth = Math.max(0.30, liveTarget.getBbWidth() * 0.5);
            selfExcludedBox = liveTarget.getBoundingBox().inflate(0.12);
        } else {
            eyePos = new Vec3(sync.targetX(), sync.targetY() + sync.targetEyeHeight(), sync.targetZ());
            yawDeg = sync.targetYaw();
            pitchDeg = sync.targetPitch();
            halfWidth = 0.34;
            selfExcludedBox = new AABB(
                    sync.targetX() - 0.45, sync.targetY() - 0.05, sync.targetZ() - 0.45,
                    sync.targetX() + 0.45, sync.targetY() + sync.targetEyeHeight() + 0.35, sync.targetZ() + 0.45
            );
        }

        double yawRad = Math.toRadians(yawDeg);
        double pitchRad = Math.toRadians(pitchDeg);
        double cosPitch = Math.cos(pitchRad);
        double fx = -Math.sin(yawRad) * cosPitch;
        double fy = -Math.sin(pitchRad);
        double fz = Math.cos(yawRad) * cosPitch;
        Vec3 forward = new Vec3(fx, fy, fz).normalize();

        Vec3 worldUp = new Vec3(0.0, 1.0, 0.0);
        Vec3 right = forward.cross(worldUp);
        if (right.lengthSqr() < 1.0E-5) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }
        Vec3 up = right.cross(forward).normalize();

        // Close-range near-plane hysteresis so camera clears target's own helmet/head mesh
        // without clipping into adjacent walls when standing face-first against blocks.
        double probeClearance = probeForwardWallDistance(level, eyePos, forward, selfExcludedBox, 1.25);
        float desiredNear = (float) Mth.clamp(halfWidth * 0.65 + 0.16, 0.36, 0.62);
        if (probeClearance < 0.85) {
            desiredNear = (float) Math.max(0.28, Math.min(desiredNear, probeClearance * 0.65));
        }
        smoothNearPlane = Mth.lerp(0.25F, smoothNearPlane, desiredNear);

        // Advance ray origin cleanly in front of target's head/visor (capped safely before solid wall)
        double forwardOffset = Math.min(halfWidth * 0.55 + 0.18, Math.max(0.10, probeClearance - 0.14));
        Vec3 camOrigin = eyePos.add(forward.scale(forwardOffset));

        double maxDist = zoom >= 4 ? 76.0 : (zoom >= 2 ? 60.0 : 44.0);
        double baseHalfFovDeg = 35.0 / Math.max(1, zoom);
        double tanHalfFov = Math.tan(Math.toRadians(baseHalfFovDeg));
        double aspect = (double) w / (double) h;

        // Gather nearby entities ONCE per frame (strictly excluding camera source entity!)
        AABB queryBox = new AABB(camOrigin, camOrigin.add(forward.scale(maxDist))).inflate(14.0);
        List<EntitySnapshot> visibleEntities = collectVisibleEntities(level, liveTarget, selfExcludedBox, queryBox, partialTick);

        BlockPos.MutableBlockPos mPos = new BlockPos.MutableBlockPos();
        float dayTimeFactor = computeSkyBrightnessFactor(level);

        for (int py = 0; py < h; py++) {
            double ny = (1.0 - 2.0 * (py + 0.5) / h) * tanHalfFov;
            boolean dimScanline = scanlines && ((py & 1) == 1);
            for (int px = 0; px < w; px++) {
                double nx = (2.0 * (px + 0.5) / w - 1.0) * tanHalfFov * aspect;

                double dx = forward.x + right.x * nx + up.x * ny;
                double dy = forward.y + right.y * nx + up.y * ny;
                double dz = forward.z + right.z * nx + up.z * ny;
                double invLen = 1.0 / Math.sqrt(dx * dx + dy * dy + dz * dz);
                dx *= invLen;
                dy *= invLen;
                dz *= invLen;

                int argb = traceDdaRay(
                        level, camOrigin.x, camOrigin.y, camOrigin.z,
                        dx, dy, dz, maxDist, smoothNearPlane,
                        selfExcludedBox, visibleEntities, mPos, vision, dayTimeFactor
                );

                if (dimScanline) {
                    argb = darkenScanline(argb);
                }
                img.setPixel(px, py, argb);
            }
        }
    }

    private record EntitySnapshot(
            double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ,
            int baseColor,
            boolean isLiving,
            boolean isHostile,
            boolean isFriendlyUnit
    ) {}

    private static List<EntitySnapshot> collectVisibleEntities(
            ClientLevel level,
            @Nullable Entity excluded,
            AABB selfExcludedBox,
            AABB queryBox,
            float partialTick
    ) {
        List<Entity> raw = level.getEntities(excluded, queryBox, e -> e.isAlive() && !e.isSpectator());
        List<EntitySnapshot> out = new ArrayList<>(Math.min(raw.size(), 48));
        for (Entity e : raw) {
            if (out.size() >= 48) break;
            if (excluded != null && e.getId() == excluded.getId()) continue;
            AABB bb = e.getBoundingBox();
            // Interpolate slightly for smooth motion
            double ox = Mth.lerp(partialTick, e.xo, e.getX()) - e.getX();
            double oy = Mth.lerp(partialTick, e.yo, e.getY()) - e.getY();
            double oz = Mth.lerp(partialTick, e.zo, e.getZ()) - e.getZ();
            AABB moved = bb.move(ox, oy, oz);
            if (moved.intersects(selfExcludedBox)) continue;

            boolean living = e instanceof LivingEntity;
            boolean hostile = e instanceof Enemy;
            boolean friendlyUnit = (e instanceof Player)
                    || (e instanceof MekFollowerEntity)
                    || (e instanceof AioSecurityDroneEntity)
                    || (e instanceof AioConstructorRobotEntity);
            int col;
            if (e instanceof Player) {
                col = 0xFF38BDF8;
            } else if (e instanceof MekFollowerEntity) {
                col = 0xFF00E5FF;
            } else if (e instanceof AioSecurityDroneEntity || e instanceof AioConstructorRobotEntity) {
                col = 0xFF22D3EE;
            } else if (hostile) {
                col = 0xFFEF4444;
            } else if (living) {
                col = 0xFFD9B26F;
            } else {
                col = 0xFF94A3B8;
            }
            out.add(new EntitySnapshot(
                    moved.minX, moved.minY, moved.minZ,
                    moved.maxX, moved.maxY, moved.maxZ,
                    col, living, hostile, friendlyUnit
            ));
        }
        return out;
    }

    private static double probeForwardWallDistance(
            ClientLevel level, Vec3 eyePos, Vec3 forward, AABB selfExcludedBox, double maxProbe
    ) {
        BlockPos.MutableBlockPos mPos = new BlockPos.MutableBlockPos();
        for (double t = 0.20; t <= maxProbe; t += 0.12) {
            double x = eyePos.x + forward.x * t;
            double y = eyePos.y + forward.y * t;
            double z = eyePos.z + forward.z * t;
            if (selfExcludedBox.contains(x, y, z)) continue;
            mPos.set(Mth.floor(x), Mth.floor(y), Mth.floor(z));
            if (!level.isLoaded(mPos)) return maxProbe;
            BlockState st = level.getBlockState(mPos);
            if (!st.isAir() && st.getFluidState().isEmpty() && st.canOcclude()) {
                return t;
            }
        }
        return maxProbe;
    }

    private static int traceDdaRay(
            ClientLevel level,
            double ox, double oy, double oz,
            double dx, double dy, double dz,
            double maxDist,
            double nearPlane,
            AABB selfExcludedBox,
            List<EntitySnapshot> entities,
            BlockPos.MutableBlockPos mPos,
            BodycamVisionMode vision,
            float dayTimeFactor
    ) {
        // 1. Check entity hits first to establish upper distance bound
        double bestEntDist = maxDist;
        EntitySnapshot hitEnt = null;
        double hitEntRelY = 0.5;
        for (int i = 0; i < entities.size(); i++) {
            EntitySnapshot es = entities.get(i);
            double t = intersectRayAabb(ox, oy, oz, dx, dy, dz, es.minX, es.minY, es.minZ, es.maxX, es.maxY, es.maxZ, nearPlane, bestEntDist);
            if (t >= nearPlane && t < bestEntDist) {
                bestEntDist = t;
                hitEnt = es;
                double hy = oy + dy * t;
                hitEntRelY = Mth.clamp((hy - es.minY) / Math.max(0.05, es.maxY - es.minY), 0.0, 1.0);
            }
        }

        // 2. Amanatides-Woo 3D DDA block traversal up to bestEntDist
        int bx = Mth.floor(ox);
        int by = Mth.floor(oy);
        int bz = Mth.floor(oz);

        int stepX = dx >= 0 ? 1 : -1;
        int stepY = dy >= 0 ? 1 : -1;
        int stepZ = dz >= 0 ? 1 : -1;

        double tDeltaX = Math.abs(dx) > 1.0E-6 ? Math.abs(1.0 / dx) : 1.0E9;
        double tDeltaY = Math.abs(dy) > 1.0E-6 ? Math.abs(1.0 / dy) : 1.0E9;
        double tDeltaZ = Math.abs(dz) > 1.0E-6 ? Math.abs(1.0 / dz) : 1.0E9;

        double tMaxX = Math.abs(dx) > 1.0E-6 ? ((stepX > 0 ? (bx + 1.0 - ox) : (ox - bx)) * tDeltaX) : 1.0E9;
        double tMaxY = Math.abs(dy) > 1.0E-6 ? ((stepY > 0 ? (by + 1.0 - oy) : (oy - by)) * tDeltaY) : 1.0E9;
        double tMaxZ = Math.abs(dz) > 1.0E-6 ? ((stepZ > 0 ? (bz + 1.0 - oz) : (oz - bz)) * tDeltaZ) : 1.0E9;

        double t = 0.0;
        int hitFaceAxis = 1; // 0=X, 1=Y, 2=Z
        boolean hitWaterTint = false;
        int maxSteps = (int) (bestEntDist * 1.85) + 4;

        for (int step = 0; step < maxSteps && t < bestEntDist; step++) {
            if (t >= nearPlane) {
                double px = ox + dx * t;
                double py = oy + dy * t;
                double pz = oz + dz * t;
                if (!selfExcludedBox.contains(px, py, pz)) {
                    mPos.set(bx, by, bz);
                    if (!level.isLoaded(mPos)) {
                        break;
                    }
                    BlockState st = level.getBlockState(mPos);
                    if (!st.isAir()) {
                        boolean isWater = st.getFluidState().is(Fluids.WATER) || st.getFluidState().is(Fluids.FLOWING_WATER);
                        if (isWater) {
                            hitWaterTint = true;
                        } else if (!st.getCollisionShape(level, mPos).isEmpty() || !st.getFluidState().isEmpty() || st.is(Blocks.GLASS) || st.is(Blocks.TORCH) || st.is(Blocks.WALL_TORCH)) {
                            int rgb = resolveBlockRgb(level, mPos, st);
                            boolean hot = isHotBlock(st);
                            float faceShade = switch (hitFaceAxis) {
                                case 1 -> (stepY > 0 ? 0.62F : 1.0F);
                                case 0 -> 0.78F;
                                default -> 0.86F;
                            };
                            int blockLight = level.getBrightness(LightLayer.BLOCK, mPos);
                            int skyLight = level.getBrightness(LightLayer.SKY, mPos);
                            float lightFactor = Math.max(blockLight / 15.0F, (skyLight / 15.0F) * dayTimeFactor);
                            float shade = faceShade * (0.28F + 0.72F * lightFactor);
                            if (hot) shade = Math.max(shade, 0.95F);
                            float fog = (float) Mth.clamp(t / maxDist, 0.0, 1.0);
                            int color = shadeWorldPixel(rgb, shade, fog, hot, hitWaterTint, vision);
                            return color;
                        }
                    }
                }
            }

            if (tMaxX < tMaxY) {
                if (tMaxX < tMaxZ) {
                    t = tMaxX;
                    tMaxX += tDeltaX;
                    bx += stepX;
                    hitFaceAxis = 0;
                } else {
                    t = tMaxZ;
                    tMaxZ += tDeltaZ;
                    bz += stepZ;
                    hitFaceAxis = 2;
                }
            } else {
                if (tMaxY < tMaxZ) {
                    t = tMaxY;
                    tMaxY += tDeltaY;
                    by += stepY;
                    hitFaceAxis = 1;
                } else {
                    t = tMaxZ;
                    tMaxZ += tDeltaZ;
                    bz += stepZ;
                    hitFaceAxis = 2;
                }
            }
        }

        // 3. Entity hit closer than any solid block
        if (hitEnt != null) {
            return shadeEntityPixel(hitEnt, hitEntRelY, (float) (bestEntDist / maxDist), vision);
        }

        // 4. Escaped to sky
        int sky = sampleSkyColor(level, dy, dayTimeFactor, vision);
        return hitWaterTint ? blendWaterTint(sky, vision) : sky;
    }

    private static double intersectRayAabb(
            double ox, double oy, double oz,
            double dx, double dy, double dz,
            double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ,
            double tMinLimit, double tMaxLimit
    ) {
        double tmin = tMinLimit;
        double tmax = tMaxLimit;

        if (Math.abs(dx) < 1.0E-7) {
            if (ox < minX || ox > maxX) return -1.0;
        } else {
            double invD = 1.0 / dx;
            double t0 = (minX - ox) * invD;
            double t1 = (maxX - ox) * invD;
            if (invD < 0.0) { double tmp = t0; t0 = t1; t1 = tmp; }
            tmin = Math.max(tmin, t0);
            tmax = Math.min(tmax, t1);
            if (tmax < tmin) return -1.0;
        }

        if (Math.abs(dy) < 1.0E-7) {
            if (oy < minY || oy > maxY) return -1.0;
        } else {
            double invD = 1.0 / dy;
            double t0 = (minY - oy) * invD;
            double t1 = (maxY - oy) * invD;
            if (invD < 0.0) { double tmp = t0; t0 = t1; t1 = tmp; }
            tmin = Math.max(tmin, t0);
            tmax = Math.min(tmax, t1);
            if (tmax < tmin) return -1.0;
        }

        if (Math.abs(dz) < 1.0E-7) {
            if (oz < minZ || oz > maxZ) return -1.0;
        } else {
            double invD = 1.0 / dz;
            double t0 = (minZ - oz) * invD;
            double t1 = (maxZ - oz) * invD;
            if (invD < 0.0) { double tmp = t0; t0 = t1; t1 = tmp; }
            tmin = Math.max(tmin, t0);
            tmax = Math.min(tmax, t1);
            if (tmax < tmin) return -1.0;
        }
        return tmin;
    }

    private static int resolveBlockRgb(ClientLevel level, BlockPos pos, BlockState st) {
        if (st.is(Blocks.GRASS_BLOCK)) return 0x62A844;
        if (st.is(Blocks.LAVA)) return 0xFF6B1A;
        if (st.is(Blocks.FIRE) || st.is(Blocks.SOUL_FIRE) || st.is(Blocks.TORCH) || st.is(Blocks.WALL_TORCH)) return 0xFFBF3C;
        MapColor mc = st.getMapColor(level, pos);
        int col = mc != null ? mc.col : 0x5E6B7A;
        if (col == 0 && !st.is(Blocks.OBSIDIAN) && !st.is(Blocks.COAL_BLOCK) && !st.is(Blocks.BLACK_CONCRETE)) {
            col = 0x4B5B6E;
        }
        return col;
    }

    private static boolean isHotBlock(BlockState st) {
        return st.is(Blocks.LAVA) || st.is(Blocks.FIRE) || st.is(Blocks.MAGMA_BLOCK)
                || st.is(Blocks.CAMPFIRE) || st.is(Blocks.TORCH) || st.is(Blocks.WALL_TORCH)
                || st.is(Blocks.GLOWSTONE) || st.is(Blocks.SHROOMLIGHT) || st.is(Blocks.LANTERN);
    }

    private static float computeSkyBrightnessFactor(ClientLevel level) {
        if (level.dimension() == ClientLevel.NETHER) return 0.55F;
        if (level.dimension() == ClientLevel.END) return 0.45F;
        return Mth.clamp(1.0F - (level.getSkyDarken() / 15.0F), 0.22F, 1.0F);
    }

    private static int shadeWorldPixel(int rgb, float shade, float fog, boolean hot, boolean waterTint, BodycamVisionMode vision) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;

        if (vision == BodycamVisionMode.NIGHT_VISION) {
            // High-gain phosphor NVG gamma boost: dark caves become crisp and bright
            float lum = (0.299F * r + 0.587F * g + 0.114F * b) / 255.0F;
            float boosted = (float) Math.sqrt(Mth.clamp(lum * 0.68F + shade * 0.34F + 0.12F, 0.0F, 1.0F));
            boosted *= (1.0F - fog * 0.42F);
            int nr = Mth.clamp((int) (boosted * 82.0F), 0, 255);
            int ng = Mth.clamp((int) (boosted * 255.0F), 0, 255);
            int nb = Mth.clamp((int) (boosted * 130.0F), 0, 255);
            return 0xFF000000 | (nr << 16) | (ng << 8) | nb;
        }

        if (vision == BodycamVisionMode.THERMAL) {
            if (hot) {
                float heat = 1.0F - fog * 0.35F;
                int nr = Mth.clamp((int) (255 * heat), 120, 255);
                int ng = Mth.clamp((int) (185 * heat), 50, 240);
                int nb = Mth.clamp((int) (35 * heat), 10, 90);
                return 0xFF000000 | (nr << 16) | (ng << 8) | nb;
            }
            // Cool indigo-slate FLIR terrain depth gradient
            float lum = (0.299F * r + 0.587F * g + 0.114F * b) / 255.0F;
            float depth = Mth.clamp((1.0F - fog) * 0.62F + lum * 0.25F + shade * 0.13F, 0.06F, 1.0F);
            int nr = Mth.clamp((int) (12 + depth * 44), 0, 255);
            int ng = Mth.clamp((int) (22 + depth * 64), 0, 255);
            int nb = Mth.clamp((int) (58 + depth * 132), 0, 255);
            return 0xFF000000 | (nr << 16) | (ng << 8) | nb;
        }

        float keep = 1.0F - fog * 0.48F;
        int nr = Mth.clamp((int) (r * shade * keep + 42 * fog * 0.48F), 0, 255);
        int ng = Mth.clamp((int) (g * shade * keep + 60 * fog * 0.48F), 0, 255);
        int nb = Mth.clamp((int) (b * shade * keep + 84 * fog * 0.48F), 0, 255);
        int out = 0xFF000000 | (nr << 16) | (ng << 8) | nb;
        return waterTint ? blendWaterTint(out, vision) : out;
    }

    private static int shadeEntityPixel(EntitySnapshot ent, double relY, float fog, BodycamVisionMode vision) {
        float headBoost = relY > 0.72 ? 1.15F : (relY < 0.28 ? 0.80F : 1.0F);
        if (vision == BodycamVisionMode.THERMAL) {
            if (!ent.isLiving) {
                return 0xFF476998;
            }
            // Bright thermal heat signature: white-hot core/head, orange-yellow body
            if (ent.isHostile) {
                return relY > 0.65 ? 0xFFFFF4C2 : (relY > 0.30 ? 0xFFFF6B1A : 0xFFE52414);
            }
            return relY > 0.68 ? 0xFFFFFFFF : (relY > 0.30 ? 0xFFFFD84D : 0xFFFF8C24);
        }
        if (vision == BodycamVisionMode.NIGHT_VISION) {
            if (ent.isHostile) return relY > 0.7 ? 0xFFD9FF80 : 0xFFA3FF5E;
            if (ent.isFriendlyUnit) return 0xFF80FFD4;
            return 0xFF72EE9A;
        }
        int r = (ent.baseColor >> 16) & 0xFF;
        int g = (ent.baseColor >> 8) & 0xFF;
        int b = ent.baseColor & 0xFF;
        float keep = (1.0F - fog * 0.35F) * headBoost;
        int nr = Mth.clamp((int) (r * keep), 0, 255);
        int ng = Mth.clamp((int) (g * keep), 0, 255);
        int nb = Mth.clamp((int) (b * keep), 0, 255);
        return 0xFF000000 | (nr << 16) | (ng << 8) | nb;
    }

    private static int sampleSkyColor(ClientLevel level, double dirY, float dayFactor, BodycamVisionMode vision) {
        if (vision == BodycamVisionMode.THERMAL) {
            int v = (int) Mth.clamp(16 + (1.0 - Math.max(0.0, dirY)) * 26, 10, 52);
            return 0xFF000000 | ((v / 2) << 16) | (v << 8) | (v + 36);
        }
        if (vision == BodycamVisionMode.NIGHT_VISION) {
            int g = (int) Mth.clamp(38 + (1.0 - Math.abs(dirY)) * 38, 22, 92);
            return 0xFF000000 | (12 << 16) | (g << 8) | (g / 3);
        }
        if (level.dimension() == ClientLevel.NETHER) {
            return 0xFF3E1515;
        }
        if (level.dimension() == ClientLevel.END) {
            return 0xFF151024;
        }
        float t = (float) Mth.clamp(dirY * 0.5 + 0.5, 0.0, 1.0);
        int r = (int) (Mth.lerp(t, 138, 66) * dayFactor + 12 * (1.0F - dayFactor));
        int g = (int) (Mth.lerp(t, 184, 134) * dayFactor + 18 * (1.0F - dayFactor));
        int b = (int) (Mth.lerp(t, 232, 220) * dayFactor + 36 * (1.0F - dayFactor));
        return 0xFF000000 | (Mth.clamp(r, 0, 255) << 16) | (Mth.clamp(g, 0, 255) << 8) | Mth.clamp(b, 0, 255);
    }

    private static int blendWaterTint(int argb, BodycamVisionMode vision) {
        if (vision != BodycamVisionMode.STANDARD) return argb;
        int r = ((argb >> 16) & 0xFF) * 6 / 10 + 10;
        int g = ((argb >> 8) & 0xFF) * 7 / 10 + 36;
        int b = Math.min(255, (argb & 0xFF) * 8 / 10 + 58);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static void renderUpscaledRemoteFrame(
            NativeImage img, int dstW, int dstH,
            int[] srcPixels, int srcW, int srcH,
            BodycamVisionMode vision, boolean scanlines
    ) {
        for (int y = 0; y < dstH; y++) {
            int sy = Math.min(srcH - 1, (y * srcH) / dstH);
            boolean dim = scanlines && ((y & 1) == 1);
            for (int x = 0; x < dstW; x++) {
                int sx = Math.min(srcW - 1, (x * srcW) / dstW);
                int idx = sy * srcW + sx;
                int c = idx < srcPixels.length ? srcPixels[idx] : 0xFF0A1018;
                if (dim) c = darkenScanline(c);
                img.setPixel(x, y, c);
            }
        }
    }

    private static void renderNoSignalBackdrop(NativeImage img, int w, int h, BodycamVisionMode vision, boolean scanlines) {
        int base = switch (vision) {
            case NIGHT_VISION -> 0xFF0A1E12;
            case THERMAL -> 0xFF0E1428;
            default -> 0xFF0B141E;
        };
        int grid = switch (vision) {
            case NIGHT_VISION -> 0xFF143C24;
            case THERMAL -> 0xFF1E2D52;
            default -> 0xFF152A3C;
        };
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                boolean line = (x % 16 == 0) || (y % 12 == 0);
                int c = line ? grid : base;
                if (scanlines && (y & 1) == 1) c = darkenScanline(c);
                img.setPixel(x, y, c);
            }
        }
    }

    private static int darkenScanline(int argb) {
        int r = (((argb >> 16) & 0xFF) * 88) / 100;
        int g = (((argb >> 8) & 0xFF) * 88) / 100;
        int b = ((argb & 0xFF) * 88) / 100;
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /**
     * Renders the sleek AE2/Mek-styled HUD frame around the PiP viewport with zero overlapping text.
     */
    private static void renderHudFrame(
            GuiGraphicsExtractor graphics,
            Minecraft mc,
            BodycamFeedSyncPayload sync,
            PipStreamPool.StreamHandle handle
    ) {
        int screenW = mc.getWindow().getGuiScaledWidth();
        int screenH = mc.getWindow().getGuiScaledHeight();

        double scale = Mth.clamp(ClientConfig.getBodycamPipScale(), 0.6, 2.0);
        int viewW = Mth.clamp((int) Math.round(148.0 * scale), 96, Math.max(96, screenW / 2 - 20));
        int viewH = Mth.clamp((int) Math.round(viewW * 9.0 / 16.0), 54, Math.max(54, screenH / 2 - 40));

        int headerH = 14;
        int footerH = 13;
        int pad = 3;
        int frameW = viewW + pad * 2;
        int frameH = headerH + viewH + footerH + pad * 2;

        int margin = 8;
        int fx;
        int fy;
        switch (ClientConfig.getBodycamPipCorner()) {
            case TOP_LEFT -> {
                fx = margin;
                fy = margin;
            }
            case BOTTOM_LEFT -> {
                fx = margin;
                fy = screenH - frameH - margin - 18;
            }
            case BOTTOM_RIGHT -> {
                fx = screenW - frameW - margin;
                fy = screenH - frameH - margin - 18;
            }
            default -> { // TOP_RIGHT
                fx = screenW - frameW - margin;
                fy = margin + 4;
            }
        }
        fx = Mth.clamp(fx, 4, Math.max(4, screenW - frameW - 4));
        fy = Mth.clamp(fy, 4, Math.max(4, screenH - frameH - 4));

        BodycamVisionMode vision = BodycamVisionMode.fromOrdinal(sync.visionMode());
        int accent = sync.crossDimensional() && !sync.sameDimension() ? 0xFFC084FC : vision.getAccentColor();

        // Outer AE2/Mek metallic dark chassis
        graphics.fill(fx, fy, fx + frameW, fy + frameH, 0xD80B1018);
        drawOutline(graphics, fx, fy, frameW, frameH, 0xFF283748);
        // Accent top rail
        graphics.fill(fx + 1, fy + 1, fx + frameW - 1, fy + 2, accent);
        // Corner anchor pips
        graphics.fill(fx + 1, fy + 1, fx + 4, fy + 3, accent);
        graphics.fill(fx + frameW - 4, fy + 1, fx + frameW - 1, fy + 3, accent);
        graphics.fill(fx + 1, fy + frameH - 3, fx + 4, fy + frameH - 1, accent);
        graphics.fill(fx + frameW - 4, fy + frameH - 3, fx + frameW - 1, fy + frameH - 1, accent);

        // --- TOP HEADER BAR (Target Name + Signal Strength / Distance) ---
        int headY = fy + pad;
        boolean blinkOn = ((System.currentTimeMillis() / 550L) & 1L) == 0L;
        int recColor = blinkOn ? 0xFFEF4444 : 0xFF7F1D1D;
        graphics.fill(fx + pad + 1, headY + 3, fx + pad + 5, headY + 7, recColor);

        String distStr = sync.sameDimension()
                ? String.format(Locale.US, "%.0fm", Math.max(0.0F, sync.distance()))
                : "X-DIM";
        int distW = mc.font.width(distStr);
        int barsW = 14; // 4 signal bars
        int rightBlockW = distW + barsW + 4;

        int nameX = fx + pad + 8;
        int maxNameW = Math.max(24, viewW - 8 - rightBlockW - 4);
        String targetLabel = truncateToWidth(mc, sync.targetName(), maxNameW);
        graphics.text(mc.font, targetLabel, nameX, headY + 1, 0xFFE2E8F0, false);

        // Signal strength bars + distance (right-aligned, guaranteed no overlap)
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
        int vy = fy + pad + headerH;
        drawOutline(graphics, vx - 1, vy - 1, viewW + 2, viewH + 2, 0xFF1F2D3C);
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                handle.getTextureId(),
                vx, vy,
                0.0F, 0.0F,
                viewW, viewH,
                handle.getWidth(), handle.getHeight(),
                handle.getWidth(), handle.getHeight()
        );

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

        // Zoom badge inside top-left of viewport (compact pill)
        String zoomTag = Math.max(1, sync.zoomLevel()) + "x";
        int zW = mc.font.width(zoomTag) + 4;
        graphics.fill(vx + 4, vy + 4, vx + 4 + zW, vy + 14, 0x99080E16);
        graphics.text(mc.font, zoomTag, vx + 6, vy + 5, accent, false);

        // Target HP mini-bar inside top-right of viewport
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

        // Render channel counter centered only if it fits cleanly between modeTag and feTag
        int leftEdge = vx + 1 + modeW + 4;
        int rightEdge = vx + viewW - feW - 5;
        if (rightEdge - leftEdge >= chW) {
            int chX = leftEdge + (rightEdge - leftEdge - chW) / 2;
            graphics.text(mc.font, chTag, chX, footY + 1, 0xFF94A3B8, false);
        }
    }

    private static String truncateToWidth(Minecraft mc, String text, int maxW) {
        if (text == null || text.isEmpty()) return "UNIT";
        if (mc.font.width(text) <= maxW) return text;
        String t = text;
        while (t.length() > 1 && mc.font.width(t + "..") > maxW) {
            t = t.substring(0, t.length() - 1);
        }
        return t + "..";
    }

    private static void drawOutline(GuiGraphicsExtractor g, int x, int y, int w, int h, int col) {
        g.fill(x, y, x + w, y + 1, col);
        g.fill(x, y + h - 1, x + w, y + h, col);
        g.fill(x, y + 1, x + 1, y + h - 1, col);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, col);
    }
}
