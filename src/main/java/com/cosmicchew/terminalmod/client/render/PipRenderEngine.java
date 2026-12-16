package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.config.ClientConfig;
import com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.cosmicchew.terminalmod.entity.MekFollowerEntity;
import com.cosmicchew.terminalmod.item.BodycamVisionMode;
import com.cosmicchew.terminalmod.mobgrind.DynamicMobCatalog;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Shared decoupled {@code Dist.CLIENT} offscreen PiP ray-marcher, 2D tactical callout projector,
 * Scout Drone waypoint projector, and RGB565 snapshot codec.
 * Strictly avoids {@code LevelRenderer.renderLevel} — all rendering runs into pooled
 * {@link PipStreamPool.StreamHandle} {@link NativeImage} textures.
 */
public final class PipRenderEngine {
    public enum CalloutCategory {
        HOSTILE(0xFFEF4444, "HOSTILE"),
        SQUAD(0xFF22D3EE, "SQUAD"),
        NEUTRAL(0xFFF59E0B, "NEUTRAL");

        public final int color;
        public final String tag;

        CalloutCategory(int color, String tag) {
            this.color = color;
            this.tag = tag;
        }
    }

    public record ProjectedCallout(
            float uMin, float vMin, float uMax, float vMax,
            int distanceMeters,
            String shortTag,
            CalloutCategory category
    ) {}

    public record ProjectedWaypoint(
            int index,
            float u,
            float v,
            boolean inFront,
            int distanceMeters
    ) {}

    public record RenderResult(
            List<ProjectedCallout> callouts,
            List<ProjectedWaypoint> waypoints,
            String targetSummary
    ) {
        public static final RenderResult EMPTY = new RenderResult(List.of(), List.of(), "Clear");
    }

    public record FeedSpec(
            String poolKey,
            int entityId,
            String sourceKind,
            double x, double y, double z,
            float yaw, float pitch, float eyeHeight,
            boolean sameDimension,
            int visionMode,
            int zoomLevel,
            boolean calloutsEnabled,
            List<BlockPos> waypoints,
            int remoteW,
            int remoteH,
            int[] remotePixels
    ) {}

    private record CachedSprite(int[] argb, int width, int frameHeight) {
        int sample(float u, float v) {
            if (width <= 0 || frameHeight <= 0 || argb.length == 0) return 0;
            int tx = Mth.clamp((int) (u * width), 0, width - 1);
            int ty = Mth.clamp((int) (v * frameHeight), 0, frameHeight - 1);
            return argb[ty * width + tx];
        }
    }

    private record CachedFace(@Nullable CachedSprite sprite, int tintIndex, boolean translucent) {
        static final CachedFace MISSING = new CachedFace(null, -1, false);
    }

    private static final Map<String, Float> SMOOTH_NEAR_PLANES = new ConcurrentHashMap<>();
    private static final Map<Identifier, CachedSprite> SPRITE_CACHE = new ConcurrentHashMap<>();
    private static final Map<BlockState, CachedFace[]> FACE_CACHE = new ConcurrentHashMap<>();
    private static final CachedSprite MISSING_SPRITE = new CachedSprite(new int[0], 0, 0);

    private PipRenderEngine() {}

    public static void clearState() {
        SMOOTH_NEAR_PLANES.clear();
        SPRITE_CACHE.clear();
        FACE_CACHE.clear();
    }

    public static RenderResult renderFeed(
            ClientLevel level,
            FeedSpec spec,
            PipStreamPool.StreamHandle handle,
            float partialTick
    ) {
        NativeImage img = handle.getPixels();
        if (img == null) return RenderResult.EMPTY;

        int w = handle.getWidth();
        int h = handle.getHeight();
        BodycamVisionMode vision = BodycamVisionMode.fromOrdinal(spec.visionMode());
        int zoom = Math.max(1, spec.zoomLevel());
        boolean scanlines = ClientConfig.isBodycamShowScanlines();

        Entity liveTarget = (spec.sameDimension() && spec.entityId() >= 0)
                ? level.getEntity(spec.entityId())
                : null;
        BlockPos targetBlockPos = liveTarget != null
                ? liveTarget.blockPosition()
                : BlockPos.containing(spec.x(), spec.y(), spec.z());
        boolean localLoaded = spec.sameDimension() && level.isLoaded(targetBlockPos);

        RenderResult result;
        if (localLoaded) {
            result = renderClientLevelRaymarch(level, liveTarget, spec, img, w, h, vision, zoom, scanlines, partialTick);
        } else if (spec.remotePixels() != null && spec.remotePixels().length > 0 && spec.remoteW() > 0 && spec.remoteH() > 0) {
            renderUpscaledRemoteFrame(img, w, h, spec.remotePixels(), spec.remoteW(), spec.remoteH(), scanlines);
            result = RenderResult.EMPTY;
        } else {
            renderNoSignalBackdrop(img, w, h, vision, scanlines);
            result = RenderResult.EMPTY;
        }

        handle.upload();
        return result;
    }

    private static RenderResult renderClientLevelRaymarch(
            ClientLevel level,
            @Nullable Entity liveTarget,
            FeedSpec spec,
            NativeImage img,
            int w,
            int h,
            BodycamVisionMode vision,
            int zoom,
            boolean scanlines,
            float partialTick
    ) {
        Vec3 baseEye;
        float yawDeg;
        float pitchDeg;
        double halfWidth;
        double sourceForwardOffset;
        AABB selfExcludedBox;

        if (liveTarget != null) {
            yawDeg = liveTarget.getViewYRot(partialTick);
            pitchDeg = liveTarget.getViewXRot(partialTick);
            halfWidth = Math.max(0.30, liveTarget.getBbWidth() * 0.5);
            if (liveTarget instanceof AioSecurityDroneEntity) {
                // Scout Drone: forward optic lens offset excluding drone chassis & rotors
                Vec3 pos = liveTarget.getPosition(partialTick);
                baseEye = new Vec3(pos.x, pos.y + liveTarget.getBbHeight() * 0.52, pos.z);
                sourceForwardOffset = halfWidth + 0.22;
                selfExcludedBox = liveTarget.getBoundingBox().inflate(0.18);
            } else if (liveTarget instanceof MekFollowerEntity) {
                // AIO Mek Follower: head/visor eye offset excluding helmet & armor
                baseEye = liveTarget.getEyePosition(partialTick);
                sourceForwardOffset = halfWidth + 0.24;
                selfExcludedBox = liveTarget.getBoundingBox().inflate(0.16);
            } else {
                // Squad-Linked Player / Living entity: eye pos excluding head & helmet mesh
                baseEye = liveTarget.getEyePosition(partialTick);
                sourceForwardOffset = halfWidth + 0.16;
                selfExcludedBox = liveTarget.getBoundingBox().inflate(0.12);
            }
        } else {
            baseEye = new Vec3(spec.x(), spec.y() + spec.eyeHeight(), spec.z());
            yawDeg = spec.yaw();
            pitchDeg = spec.pitch();
            halfWidth = 0.34;
            sourceForwardOffset = "DRONE".equals(spec.sourceKind()) ? 0.52 : ("MEK".equals(spec.sourceKind()) ? 0.54 : 0.48);
            selfExcludedBox = new AABB(
                    spec.x() - 0.45, spec.y() - 0.05, spec.z() - 0.45,
                    spec.x() + 0.45, spec.y() + spec.eyeHeight() + 0.35, spec.z() + 0.45
            );
        }

        double yawRad = Math.toRadians(yawDeg);
        double pitchRad = Math.toRadians(pitchDeg);
        double cosPitch = Math.cos(pitchRad);
        Vec3 forward = new Vec3(
                -Math.sin(yawRad) * cosPitch,
                -Math.sin(pitchRad),
                Math.cos(yawRad) * cosPitch
        ).normalize();

        Vec3 worldUp = new Vec3(0.0, 1.0, 0.0);
        Vec3 right = forward.cross(worldUp);
        if (right.lengthSqr() < 1.0E-5) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }
        Vec3 up = right.cross(forward).normalize();

        // Close-range near-plane hysteresis to clear target's own helmet/chassis without wall clipping
        double probeClearance = probeForwardWallDistance(level, baseEye, forward, selfExcludedBox, 1.25);
        float desiredNear = (float) Mth.clamp(sourceForwardOffset, 0.36, 0.68);
        if (probeClearance < 0.85) {
            desiredNear = (float) Math.max(0.24, probeClearance * 0.55);
        }
        float prevNear = SMOOTH_NEAR_PLANES.getOrDefault(spec.poolKey(), 0.48F);
        float smoothNear = prevNear + (desiredNear - prevNear) * 0.30F;
        SMOOTH_NEAR_PLANES.put(spec.poolKey(), smoothNear);

        Vec3 camOrigin = baseEye.add(forward.scale(smoothNear));
        double baseRange = ClientConfig.getLiveCamRange();
        double maxDist = zoom >= 4 ? baseRange * 1.6 : (zoom >= 2 ? baseRange * 1.25 : baseRange);
        double tanHalfFov = Math.tan(Math.toRadians(36.0 / zoom));
        double aspect = (double) w / (double) h;

        AABB entityQueryBox = new AABB(camOrigin, camOrigin.add(forward.scale(maxDist))).inflate(14.0);
        List<Entity> rawEntities = level.getEntities(liveTarget, entityQueryBox, e -> e.isAlive() && !e.isSpectator());

        // Precompute entity boxes for fast ray intersection
        List<EntityHitCandidate> hitCandidates = new ArrayList<>(rawEntities.size());
        for (Entity e : rawEntities) {
            if (liveTarget != null && e.getId() == liveTarget.getId()) continue;
            AABB bb = e.getBoundingBox();
            if (bb.intersects(selfExcludedBox)) continue;
            boolean hostile = isClientHostile(e);
            boolean squad = !hostile && isClientSquadOrAlly(e);
            hitCandidates.add(new EntityHitCandidate(e, bb, hostile, squad));
        }

        Minecraft mc = Minecraft.getInstance();
        float skyDayFactor = computeDayLightFactor(level);
        BlockPos.MutableBlockPos mPos = new BlockPos.MutableBlockPos();
        BlockPos.MutableBlockPos lightPos = new BlockPos.MutableBlockPos();

        for (int py = 0; py < h; py++) {
            double ny = (1.0 - 2.0 * (py + 0.5) / h) * tanHalfFov;
            boolean scanDim = scanlines && ((py & 1) == 1);
            for (int px = 0; px < w; px++) {
                double nx = (2.0 * (px + 0.5) / w - 1.0) * tanHalfFov * aspect;
                Vec3 dir = forward.add(right.scale(nx)).add(up.scale(ny)).normalize();

                int argb = traceClientRay(
                        mc, level, camOrigin, dir, maxDist,
                        selfExcludedBox, hitCandidates, mPos, lightPos, vision, skyDayFactor
                );
                if (scanDim) argb = darkenScanline(argb);
                img.setPixel(px, py, argb);
            }
        }

        // Project tactical target callout boxes (Hostile / Squad / Neutral)
        List<ProjectedCallout> callouts = List.of();
        int hostileCount = 0;
        int squadCount = 0;
        if (spec.calloutsEnabled() && ClientConfig.isBodycamShowTargetCallouts()) {
            callouts = new ArrayList<>();
            boolean showNeutral = ClientConfig.isBodycamShowNeutralCallouts();
            for (EntityHitCandidate cand : hitCandidates) {
                if (!(cand.entity instanceof LivingEntity living)) continue;
                CalloutCategory cat;
                if (cand.hostile) {
                    cat = CalloutCategory.HOSTILE;
                    hostileCount++;
                } else if (cand.squad) {
                    cat = CalloutCategory.SQUAD;
                    squadCount++;
                } else if (showNeutral) {
                    cat = CalloutCategory.NEUTRAL;
                } else {
                    continue;
                }

                Vec3 center = cand.box.getCenter();
                Vec3 rel = center.subtract(camOrigin);
                double depth = rel.dot(forward);
                if (depth < 0.8 || depth > maxDist) continue;

                double projX = rel.dot(right) / (depth * tanHalfFov * aspect);
                double projY = rel.dot(up) / (depth * tanHalfFov);
                if (Math.abs(projX) > 1.05 || Math.abs(projY) > 1.05) continue;

                // Visual line-of-sight occlusion check
                HitResult clip = level.clip(new ClipContext(
                        camOrigin, living.getEyePosition(), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE,
                        liveTarget != null ? liveTarget : living
                ));
                if (clip.getType() != HitResult.Type.MISS) {
                    double clipDistSq = clip.getLocation().distanceToSqr(camOrigin);
                    if (clipDistSq < center.distanceToSqr(camOrigin) - 1.5) continue;
                }

                float cu = (float) (0.5 + 0.5 * projX);
                float cv = (float) (0.5 - 0.5 * projY);
                float halfU = (float) Mth.clamp((cand.box.getXsize() * 0.55) / (depth * tanHalfFov * aspect) * 0.5, 0.035, 0.28);
                float halfV = (float) Mth.clamp((cand.box.getYsize() * 0.55) / (depth * tanHalfFov) * 0.5, 0.055, 0.36);

                int distM = Math.max(1, (int) Math.round(depth));
                String roleLabel = buildCalloutRoleTag(living, cat, distM);
                callouts.add(new ProjectedCallout(
                        Mth.clamp(cu - halfU, 0.02F, 0.96F),
                        Mth.clamp(cv - halfV, 0.04F, 0.94F),
                        Mth.clamp(cu + halfU, 0.04F, 0.98F),
                        Mth.clamp(cv + halfV, 0.06F, 0.96F),
                        distM,
                        roleLabel,
                        cat
                ));
                if (callouts.size() >= 8) break;
            }
        }

        // Project Scout Drone waypoints into viewport space
        List<ProjectedWaypoint> projectedWps = List.of();
        if (spec.waypoints() != null && !spec.waypoints().isEmpty()) {
            projectedWps = new ArrayList<>(spec.waypoints().size());
            for (int i = 0; i < spec.waypoints().size(); i++) {
                BlockPos wp = spec.waypoints().get(i);
                Vec3 wpVec = new Vec3(wp.getX() + 0.5, wp.getY() + 0.5, wp.getZ() + 0.5);
                Vec3 rel = wpVec.subtract(camOrigin);
                double depth = rel.dot(forward);
                boolean inFront = depth > 0.4;
                double safeDepth = Math.max(0.4, Math.abs(depth));
                double projX = rel.dot(right) / (safeDepth * tanHalfFov * aspect);
                double projY = rel.dot(up) / (safeDepth * tanHalfFov);
                float u = (float) (0.5 + 0.5 * projX);
                float v = (float) (0.5 - 0.5 * projY);
                projectedWps.add(new ProjectedWaypoint(i, u, v, inFront, (int) Math.round(rel.length())));
            }
        }

        String summary = (hostileCount == 0 && squadCount == 0)
                ? "Clear"
                : String.format(Locale.US, "%d Hostile, %d Squad", hostileCount, squadCount);
        return new RenderResult(callouts, projectedWps, summary);
    }

    private static String buildCalloutRoleTag(LivingEntity living, CalloutCategory cat, int distM) {
        if (cat == CalloutCategory.HOSTILE) {
            return "HOSTILE " + distM + "m";
        }
        if (living instanceof MekFollowerEntity) {
            return "MEK " + distM + "m";
        }
        if (living instanceof AioSecurityDroneEntity) {
            return "DRONE " + distM + "m";
        }
        if (living instanceof AioConstructorRobotEntity) {
            return "BOT " + distM + "m";
        }
        if (cat == CalloutCategory.SQUAD) {
            return "SQUAD " + distM + "m";
        }
        return "NEUT " + distM + "m";
    }

    private static boolean isClientHostile(Entity e) {
        if (e instanceof Monster || e instanceof Enemy) return true;
        if (e instanceof LivingEntity living && DynamicMobCatalog.isHostileMob(living)) return true;
        return false;
    }

    private static boolean isClientSquadOrAlly(Entity e) {
        Minecraft mc = Minecraft.getInstance();
        if (e instanceof MekFollowerEntity || e instanceof AioSecurityDroneEntity || e instanceof AioConstructorRobotEntity) {
            return true;
        }
        if (e instanceof Player p && mc.player != null) {
            return p == mc.player || mc.player.isAlliedTo(p);
        }
        return false;
    }

    /**
     * Draws 2D projected tactical target callout corner brackets + compact tags AND Scout Drone
     * waypoint markers & path lines inside any PiP viewport rect {@code (vx, vy, vw, vh)}.
     */
    public static void renderOverlays(
            GuiGraphicsExtractor g,
            Minecraft mc,
            int vx, int vy, int vw, int vh,
            RenderResult result,
            int activePatrolIdx,
            boolean compact
    ) {
        if (result == null) return;

        // 1. Waypoint flight path lines & numbered markers (for Scout Drones)
        List<ProjectedWaypoint> wps = result.waypoints();
        if (!wps.isEmpty()) {
            for (int i = 0; i < wps.size(); i++) {
                ProjectedWaypoint a = wps.get(i);
                ProjectedWaypoint b = wps.get((i + 1) % wps.size());
                if (wps.size() > 1 && a.inFront() && b.inFront()) {
                    int ax = vx + Math.round(a.u() * vw);
                    int ay = vy + Math.round(a.v() * vh);
                    int bx = vx + Math.round(b.u() * vw);
                    int by = vy + Math.round(b.v() * vh);
                    drawClippedLine(g, ax, ay, bx, by, vx + 2, vy + 2, vx + vw - 3, vy + vh - 3, 0x9922D3EE);
                }
            }
            for (ProjectedWaypoint wp : wps) {
                if (!wp.inFront()) continue;
                int px = vx + Math.round(wp.u() * vw);
                int py = vy + Math.round(wp.v() * vh);
                if (px < vx + 4 || px > vx + vw - 4 || py < vy + 4 || py > vy + vh - 4) continue;
                boolean isCurrent = (wp.index() == activePatrolIdx);
                int col = isCurrent ? 0xFFF59E0B : 0xFF22D3EE;
                g.fill(px - 2, py - 2, px + 3, py + 3, 0xCC081018);
                g.fill(px - 1, py - 1, px + 2, py + 2, col);
                String tag = "W" + (wp.index() + 1);
                int tw = mc.font.width(tag);
                int tx = Mth.clamp(px + 4, vx + 2, vx + vw - tw - 2);
                int ty = Mth.clamp(py - 4, vy + 2, vy + vh - 10);
                g.fill(tx - 1, ty - 1, tx + tw + 1, ty + 8, 0xA0081018);
                g.text(mc.font, tag, tx, ty, col, false);
            }
        }

        // 2. Tactical Target Callout Brackets (Hostile / Squad / Neutral)
        List<ProjectedCallout> callouts = result.callouts();
        int maxShown = compact ? 3 : 6;
        int shown = 0;
        for (ProjectedCallout c : callouts) {
            if (shown++ >= maxShown) break;
            int x1 = vx + Math.round(c.uMin() * vw);
            int y1 = vy + Math.round(c.vMin() * vh);
            int x2 = vx + Math.round(c.uMax() * vw);
            int y2 = vy + Math.round(c.vMax() * vh);
            if (x2 - x1 < 6) {
                int mid = (x1 + x2) / 2;
                x1 = mid - 3;
                x2 = mid + 3;
            }
            if (y2 - y1 < 6) {
                int mid = (y1 + y2) / 2;
                y1 = mid - 3;
                y2 = mid + 3;
            }
            x1 = Mth.clamp(x1, vx + 2, vx + vw - 8);
            y1 = Mth.clamp(y1, vy + 2, vy + vh - 8);
            x2 = Mth.clamp(x2, x1 + 6, vx + vw - 2);
            y2 = Mth.clamp(y2, y1 + 6, vy + vh - 2);

            int col = c.category().color;
            int arm = Math.min(4, Math.max(2, (x2 - x1) / 3));
            // Top-left
            g.fill(x1, y1, x1 + arm, y1 + 1, col);
            g.fill(x1, y1, x1 + 1, y1 + arm, col);
            // Top-right
            g.fill(x2 - arm, y1, x2, y1 + 1, col);
            g.fill(x2 - 1, y1, x2, y1 + arm, col);
            // Bottom-left
            g.fill(x1, y2 - 1, x1 + arm, y2, col);
            g.fill(x1, y2 - arm, x1 + 1, y2, col);
            // Bottom-right
            g.fill(x2 - arm, y2 - 1, x2, y2, col);
            g.fill(x2 - 1, y2 - arm, x2, y2, col);

            if (!compact || c.category() == CalloutCategory.HOSTILE) {
                String tag = "[" + c.shortTag() + "]";
                int tw = mc.font.width(tag);
                if (tw < vw - 8) {
                    int tx = Mth.clamp(x1, vx + 2, vx + vw - tw - 2);
                    int ty = (y1 - 10 >= vy + 2) ? (y1 - 10) : Math.min(y2 + 2, vy + vh - 10);
                    g.fill(tx - 1, ty - 1, tx + tw + 1, ty + 8, 0xAA081018);
                    g.text(mc.font, tag, tx, ty, col, false);
                }
            }
        }
    }

    private static void drawClippedLine(GuiGraphicsExtractor g, int x0, int y0, int x1, int y1, int minX, int minY, int maxX, int maxY, int col) {
        int steps = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
        if (steps <= 0) return;
        steps = Math.min(steps, 160);
        for (int i = 0; i <= steps; i += 2) { // dashed tactical path line
            int px = x0 + ((x1 - x0) * i) / steps;
            int py = y0 + ((y1 - y0) * i) / steps;
            if (px >= minX && px <= maxX && py >= minY && py <= maxY) {
                g.fill(px, py, px + 1, py + 1, col);
            }
        }
    }

    /**
     * Scales a pooled offscreen PiP {@link NativeImage} into compact RGB565 bytes for Storage Drive archiving.
     */
    public static byte[] encodeHandleToRgb565(PipStreamPool.StreamHandle handle, int outW, int outH) {
        NativeImage img = handle != null ? handle.getPixels() : null;
        if (img == null) return new byte[0];
        int srcW = handle.getWidth();
        int srcH = handle.getHeight();
        byte[] out = new byte[outW * outH * 2];
        int p = 0;
        for (int y = 0; y < outH; y++) {
            int sy = Math.min(srcH - 1, (y * srcH) / outH);
            for (int x = 0; x < outW; x++) {
                int sx = Math.min(srcW - 1, (x * srcW) / outW);
                int argb = img.getPixel(sx, sy);
                int r = (argb >> 16) & 0xFF;
                int g = (argb >> 8) & 0xFF;
                int b = argb & 0xFF;
                int rgb565 = ((r & 0xF8) << 8) | ((g & 0xFC) << 3) | (b >> 3);
                out[p++] = (byte) ((rgb565 >> 8) & 0xFF);
                out[p++] = (byte) (rgb565 & 0xFF);
            }
        }
        return out;
    }

    /**
     * Decodes compact RGB565 bytes from a Storage Drive snapshot into a pooled {@link DynamicTexture}.
     */
    public static void decodeRgb565ToHandle(PipStreamPool.StreamHandle handle, byte[] raw, int srcW, int srcH) {
        NativeImage img = handle != null ? handle.getPixels() : null;
        if (img == null || raw == null || raw.length < srcW * srcH * 2) return;
        int dstW = handle.getWidth();
        int dstH = handle.getHeight();
        for (int y = 0; y < dstH; y++) {
            int sy = Math.min(srcH - 1, (y * srcH) / dstH);
            for (int x = 0; x < dstW; x++) {
                int sx = Math.min(srcW - 1, (x * srcW) / dstW);
                int idx = (sy * srcW + sx) * 2;
                int rgb565 = ((raw[idx] & 0xFF) << 8) | (raw[idx + 1] & 0xFF);
                int r = ((rgb565 >> 11) & 0x1F) * 255 / 31;
                int g = ((rgb565 >> 5) & 0x3F) * 255 / 63;
                int b = (rgb565 & 0x1F) * 255 / 31;
                img.setPixel(x, y, 0xFF000000 | (r << 16) | (g << 8) | b);
            }
        }
        handle.upload();
    }

    private record EntityHitCandidate(Entity entity, AABB box, boolean hostile, boolean squad) {}

    private static double probeForwardWallDistance(ClientLevel level, Vec3 eyePos, Vec3 forward, AABB selfBox, double maxProbe) {
        BlockPos.MutableBlockPos mPos = new BlockPos.MutableBlockPos();
        for (double d = 0.25; d <= maxProbe; d += 0.12) {
            double px = eyePos.x + forward.x * d;
            double py = eyePos.y + forward.y * d;
            double pz = eyePos.z + forward.z * d;
            if (selfBox.contains(px, py, pz)) continue;
            mPos.set(Mth.floor(px), Mth.floor(py), Mth.floor(pz));
            if (!level.isLoaded(mPos)) return maxProbe;
            BlockState st = level.getBlockState(mPos);
            if (!st.isAir() && st.getFluidState().isEmpty() && st.isSolidRender()) {
                return d;
            }
        }
        return maxProbe;
    }

    private static CachedFace getFaceTexture(Minecraft mc, BlockState state, Direction face) {
        CachedFace[] faces = FACE_CACHE.get(state);
        if (faces == null) {
            faces = new CachedFace[6];
            FACE_CACHE.put(state, faces);
        }
        int idx = face.ordinal();
        if (faces[idx] != null) {
            return faces[idx];
        }
        CachedFace resolved = resolveFaceTexture(mc, state, face);
        faces[idx] = resolved;
        return resolved;
    }

    private static CachedFace resolveFaceTexture(Minecraft mc, BlockState state, Direction face) {
        if (mc == null || mc.getModelManager() == null) return CachedFace.MISSING;
        try {
            var modelSet = mc.getModelManager().getBlockStateModelSet();
            BlockStateModel model = modelSet.get(state);
            List<BlockStateModelPart> parts = new ArrayList<>(2);
            model.collectParts(RandomSource.create(42L), parts);

            BakedQuad chosen = null;
            for (BlockStateModelPart part : parts) {
                List<BakedQuad> quads = part.getQuads(face);
                if (!quads.isEmpty()) {
                    chosen = quads.get(0);
                    break;
                }
            }
            if (chosen == null) {
                for (BlockStateModelPart part : parts) {
                    List<BakedQuad> quads = part.getQuads(null);
                    if (!quads.isEmpty()) {
                        chosen = quads.get(0);
                        break;
                    }
                }
            }

            Identifier spriteId;
            int tintIndex = -1;
            boolean translucent = false;
            if (chosen != null) {
                var mat = chosen.materialInfo();
                spriteId = mat.sprite().contents().name();
                tintIndex = mat.tintIndex();
                translucent = mat.layer() == ChunkSectionLayer.TRANSLUCENT;
            } else {
                var particle = modelSet.getParticleMaterial(state);
                spriteId = particle.sprite().contents().name();
            }

            CachedSprite sprite = loadSprite(mc, spriteId);
            if (sprite == MISSING_SPRITE) {
                return CachedFace.MISSING;
            }
            return new CachedFace(sprite, tintIndex, translucent);
        } catch (Exception e) {
            return CachedFace.MISSING;
        }
    }

    private static CachedSprite loadSprite(Minecraft mc, Identifier spriteId) {
        if (spriteId == null) return MISSING_SPRITE;
        CachedSprite cached = SPRITE_CACHE.get(spriteId);
        if (cached != null) return cached;

        Identifier pngLoc = Identifier.fromNamespaceAndPath(
                spriteId.getNamespace(),
                "textures/" + spriteId.getPath() + ".png"
        );
        try {
            var resOpt = mc.getResourceManager().getResource(pngLoc);
            if (resOpt.isPresent()) {
                try (var is = resOpt.get().open(); NativeImage img = NativeImage.read(is)) {
                    int w = img.getWidth();
                    int h = img.getHeight();
                    if (w > 0 && h > 0) {
                        int frameH = (h > w && h % w == 0) ? w : h;
                        int[] pixels = new int[w * frameH];
                        for (int y = 0; y < frameH; y++) {
                            for (int x = 0; x < w; x++) {
                                pixels[y * w + x] = img.getPixel(x, y);
                            }
                        }
                        CachedSprite loaded = new CachedSprite(pixels, w, frameH);
                        SPRITE_CACHE.put(spriteId, loaded);
                        return loaded;
                    }
                }
            }
        } catch (Exception ignored) {}
        SPRITE_CACHE.put(spriteId, MISSING_SPRITE);
        return MISSING_SPRITE;
    }

    private static int traceClientRay(
            Minecraft mc,
            ClientLevel level,
            Vec3 origin,
            Vec3 dir,
            double maxDist,
            AABB selfExcludedBox,
            List<EntityHitCandidate> entities,
            BlockPos.MutableBlockPos mPos,
            BlockPos.MutableBlockPos lightPos,
            BodycamVisionMode vision,
            float skyDayFactor
    ) {
        double hitDist = maxDist;
        EntityHitCandidate hitEntity = null;
        double entityHitY = 0.5;
        Vec3 rayEnd = origin.add(dir.scale(maxDist));

        for (EntityHitCandidate cand : entities) {
            var clip = cand.box.clip(origin, rayEnd);
            if (clip.isPresent()) {
                Vec3 hitPos = clip.get();
                double d = hitPos.distanceTo(origin);
                if (d > 0.25 && d < hitDist) {
                    hitDist = d;
                    hitEntity = cand;
                    double hSpan = Math.max(0.1, cand.box.maxY - cand.box.minY);
                    entityHitY = Mth.clamp((hitPos.y - cand.box.minY) / hSpan, 0.0, 1.0);
                }
            }
        }

        // Fast 3D Amanatides-Woo DDA voxel traversal
        int bx = Mth.floor(origin.x);
        int by = Mth.floor(origin.y);
        int bz = Mth.floor(origin.z);

        int stepX = dir.x > 0 ? 1 : -1;
        int stepY = dir.y > 0 ? 1 : -1;
        int stepZ = dir.z > 0 ? 1 : -1;

        double tDeltaX = Math.abs(dir.x) < 1.0E-6 ? 1.0E9 : Math.abs(1.0 / dir.x);
        double tDeltaY = Math.abs(dir.y) < 1.0E-6 ? 1.0E9 : Math.abs(1.0 / dir.y);
        double tDeltaZ = Math.abs(dir.z) < 1.0E-6 ? 1.0E9 : Math.abs(1.0 / dir.z);

        double tMaxX = Math.abs(dir.x) < 1.0E-6 ? 1.0E9 : ((dir.x > 0 ? (bx + 1.0 - origin.x) : (origin.x - bx)) * tDeltaX);
        double tMaxY = Math.abs(dir.y) < 1.0E-6 ? 1.0E9 : ((dir.y > 0 ? (by + 1.0 - origin.y) : (origin.y - by)) * tDeltaY);
        double tMaxZ = Math.abs(dir.z) < 1.0E-6 ? 1.0E9 : ((dir.z > 0 ? (bz + 1.0 - origin.z) : (origin.z - bz)) * tDeltaZ);

        double t = 0.0;
        int hitFaceAxis = 1;
        float transR = 0.0F;
        float transG = 0.0F;
        float transB = 0.0F;
        float transA = 0.0F;
        int translucentHits = 0;

        for (int iter = 0; iter < 112 && t < hitDist; iter++) {
            if (tMaxX < tMaxY) {
                if (tMaxX < tMaxZ) {
                    bx += stepX;
                    t = tMaxX;
                    tMaxX += tDeltaX;
                    hitFaceAxis = 0;
                } else {
                    bz += stepZ;
                    t = tMaxZ;
                    tMaxZ += tDeltaZ;
                    hitFaceAxis = 2;
                }
            } else {
                if (tMaxY < tMaxZ) {
                    by += stepY;
                    t = tMaxY;
                    tMaxY += tDeltaY;
                    hitFaceAxis = 1;
                } else {
                    bz += stepZ;
                    t = tMaxZ;
                    tMaxZ += tDeltaZ;
                    hitFaceAxis = 2;
                }
            }

            if (t >= hitDist) break;
            if (by < level.getMinY() || by >= level.getMaxY()) break;

            double wx = origin.x + dir.x * t;
            double wy = origin.y + dir.y * t;
            double wz = origin.z + dir.z * t;
            if (selfExcludedBox.contains(wx, wy, wz)) continue;

            mPos.set(bx, by, bz);
            if (!level.isLoaded(mPos)) break;
            BlockState st = level.getBlockState(mPos);
            if (st.isAir()) continue;

            boolean isWater = st.getFluidState().is(Fluids.WATER) || st.getFluidState().is(Fluids.FLOWING_WATER);
            Direction hitFace = switch (hitFaceAxis) {
                case 1 -> (stepY < 0 ? Direction.UP : Direction.DOWN);
                case 0 -> (stepX < 0 ? Direction.EAST : Direction.WEST);
                default -> (stepZ < 0 ? Direction.SOUTH : Direction.NORTH);
            };

            float faceShade = switch (hitFace) {
                case UP -> 1.00F;
                case NORTH, SOUTH -> 0.85F;
                case EAST, WEST -> 0.75F;
                case DOWN -> 0.60F;
            };

            int lx = bx + hitFace.getStepX();
            int ly = Mth.clamp(by + hitFace.getStepY(), level.getMinY(), level.getMaxY() - 1);
            int lz = bz + hitFace.getStepZ();
            lightPos.set(lx, ly, lz);
            int light = Math.max(level.getBrightness(LightLayer.BLOCK, lightPos), level.getBrightness(LightLayer.SKY, lightPos));
            float lightShade = (0.30F + 0.70F * (light / 15.0F)) * faceShade;
            float fog = (float) Mth.clamp(t / maxDist, 0.0, 1.0);
            boolean hotBlock = st.is(Blocks.LAVA) || st.is(Blocks.FIRE) || st.is(Blocks.MAGMA_BLOCK) || st.is(Blocks.TORCH) || st.is(Blocks.GLOWSTONE);

            if (isWater) {
                if (translucentHits < 2) {
                    int waterTint = resolveBlockTint(mc, level, st, mPos, 0, 0x3F76E4);
                    int wr = (waterTint >> 16) & 0xFF;
                    int wg = (waterTint >> 8) & 0xFF;
                    int wb = waterTint & 0xFF;
                    float a = 0.38F * (1.0F - transA);
                    transR += wr * lightShade * a;
                    transG += wg * lightShade * a;
                    transB += wb * lightShade * a;
                    transA = Math.min(0.85F, transA + a);
                    translucentHits++;
                }
                continue;
            }

            int baseRgb;
            int texAlpha = 255;
            CachedFace faceTex = getFaceTexture(mc, st, hitFace);
            boolean isTranslucent = faceTex.translucent;

            if (faceTex.sprite != null) {
                float fx = Mth.clamp((float) (wx - bx), 0.0F, 0.9999F);
                float fy = Mth.clamp((float) (wy - by), 0.0F, 0.9999F);
                float fz = Mth.clamp((float) (wz - bz), 0.0F, 0.9999F);
                float u;
                float v;
                switch (hitFace) {
                    case UP, DOWN -> { u = fx; v = fz; }
                    case NORTH, SOUTH -> { u = fx; v = 1.0F - fy; }
                    default -> { u = fz; v = 1.0F - fy; }
                }
                int texel = faceTex.sprite.sample(u, v);
                texAlpha = (texel >>> 24) & 0xFF;
                if (texAlpha < 16) {
                    continue;
                }
                int r = (texel >> 16) & 0xFF;
                int g = (texel >> 8) & 0xFF;
                int b = texel & 0xFF;
                if (faceTex.tintIndex >= 0 && mc != null) {
                    int tint = resolveBlockTint(mc, level, st, mPos, faceTex.tintIndex, -1);
                    if (tint != -1) {
                        r = (r * ((tint >> 16) & 0xFF)) / 255;
                        g = (g * ((tint >> 8) & 0xFF)) / 255;
                        b = (b * (tint & 0xFF)) / 255;
                    }
                }
                baseRgb = (r << 16) | (g << 8) | b;
            } else {
                MapColor mapCol = st.getMapColor(level, mPos);
                baseRgb = mapCol != null ? mapCol.col : 0x5E6B78;
                if (baseRgb == 0 && !st.is(Blocks.OBSIDIAN) && !st.is(Blocks.COAL_BLOCK)) {
                    baseRgb = 0x3D4C5C;
                }
            }

            int pxCol = shadeBlockPixel(baseRgb, lightShade, fog, hotBlock, vision);
            if ((isTranslucent || texAlpha < 245) && translucentHits < 3) {
                float a = (texAlpha / 255.0F) * (1.0F - transA);
                transR += ((pxCol >> 16) & 0xFF) * a;
                transG += ((pxCol >> 8) & 0xFF) * a;
                transB += (pxCol & 0xFF) * a;
                transA = Math.min(0.92F, transA + a);
                translucentHits++;
                continue;
            }

            return compositeTranslucent(pxCol, transR, transG, transB, transA);
        }

        if (hitEntity != null) {
            float fog = (float) Mth.clamp(hitDist / maxDist, 0.0, 1.0);
            int entityCol = shadeEntityPixel(hitEntity.hostile, hitEntity.squad, fog, entityHitY, vision);
            return compositeTranslucent(entityCol, transR, transG, transB, transA);
        }

        int skyCol = sampleClientSky(dir.y, level, vision, skyDayFactor);
        return compositeTranslucent(skyCol, transR, transG, transB, transA);
    }

    private static int resolveBlockTint(
            @Nullable Minecraft mc,
            ClientLevel level,
            BlockState st,
            BlockPos pos,
            int tintIndex,
            int fallback
    ) {
        if (mc == null || mc.getBlockColors() == null) return fallback;
        var src = mc.getBlockColors().getTintSource(st, tintIndex);
        if (src == null) return fallback;
        return src.colorInWorld(st, level, pos);
    }

    private static int compositeTranslucent(int bgArgb, float transR, float transG, float transB, float transA) {
        if (transA <= 0.001F) return bgArgb;
        float inv = 1.0F - transA;
        int r = Mth.clamp((int) (transR + ((bgArgb >> 16) & 0xFF) * inv), 0, 255);
        int g = Mth.clamp((int) (transG + ((bgArgb >> 8) & 0xFF) * inv), 0, 255);
        int b = Mth.clamp((int) (transB + (bgArgb & 0xFF) * inv), 0, 255);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static float computeDayLightFactor(ClientLevel level) {
        if (level.dimension() == ClientLevel.NETHER) return 0.55F;
        if (level.dimension() == ClientLevel.END) return 0.45F;
        return Mth.clamp(1.0F - (level.getSkyDarken() / 15.0F), 0.22F, 1.0F);
    }

    private static int shadeBlockPixel(int rgb, float shade, float fog, boolean hotBlock, BodycamVisionMode vision) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        if (vision == BodycamVisionMode.NIGHT_VISION) {
            float lum = (0.299F * r + 0.587F * g + 0.114F * b) / 255.0F;
            float boosted = (float) Math.sqrt(Mth.clamp(lum * 0.78F + 0.22F, 0.0F, 1.0F)) * (1.0F - fog * 0.35F);
            int nr = Mth.clamp((int) (boosted * 85.0F), 0, 255);
            int ng = Mth.clamp((int) (boosted * 255.0F), 0, 255);
            int nb = Mth.clamp((int) (boosted * 118.0F), 0, 255);
            return 0xFF000000 | (nr << 16) | (ng << 8) | nb;
        }
        if (vision == BodycamVisionMode.THERMAL) {
            if (hotBlock) return 0xFFFF8811;
            float lum = (0.299F * r + 0.587F * g + 0.114F * b) / 255.0F;
            float depth = Mth.clamp((1.0F - fog) * 0.65F + lum * 0.35F, 0.05F, 1.0F);
            int nr = Mth.clamp((int) (16 + depth * 44), 0, 255);
            int ng = Mth.clamp((int) (24 + depth * 58), 0, 255);
            int nb = Mth.clamp((int) (60 + depth * 125), 0, 255);
            return 0xFF000000 | (nr << 16) | (ng << 8) | nb;
        }
        float keep = 1.0F - fog * 0.42F;
        int nr = Mth.clamp((int) (r * shade * keep + 36 * fog * 0.42F), 0, 255);
        int ng = Mth.clamp((int) (g * shade * keep + 50 * fog * 0.42F), 0, 255);
        int nb = Mth.clamp((int) (b * shade * keep + 70 * fog * 0.42F), 0, 255);
        return 0xFF000000 | (nr << 16) | (ng << 8) | nb;
    }

    private static int shadeEntityPixel(boolean hostile, boolean squad, float fog, double normY, BodycamVisionMode vision) {
        float headHighlight = normY > 0.72 ? 1.15F : (0.78F + 0.22F * (float) normY);
        if (vision == BodycamVisionMode.THERMAL) {
            return hostile ? 0xFFFF381E : (squad ? 0xFFFFE04A : 0xFFFFA826);
        }
        if (vision == BodycamVisionMode.NIGHT_VISION) {
            return hostile ? 0xFFA7FF7A : (squad ? 0xFF5CFFD6 : 0xFF8CFF9B);
        }
        int base = hostile ? 0xEF4444 : (squad ? 0x22D3EE : 0xF59E0B);
        float keep = (1.0F - fog * 0.35F) * headHighlight;
        int r = Mth.clamp((int) (((base >> 16) & 0xFF) * keep), 0, 255);
        int g = Mth.clamp((int) (((base >> 8) & 0xFF) * keep), 0, 255);
        int b = Mth.clamp((int) ((base & 0xFF) * keep), 0, 255);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int sampleClientSky(double dirY, ClientLevel level, BodycamVisionMode vision, float dayFactor) {
        if (vision == BodycamVisionMode.THERMAL) {
            int v = (int) Mth.clamp(20 + (1.0 - Math.max(0.0, dirY)) * 28, 12, 58);
            return 0xFF000000 | (v / 2 << 16) | (v << 8) | (v + 38);
        }
        if (vision == BodycamVisionMode.NIGHT_VISION) {
            int g = (int) Mth.clamp(38 + (1.0 - Math.abs(dirY)) * 34, 24, 92);
            return 0xFF000000 | (10 << 16) | (g << 8) | (g / 3);
        }
        if (level.dimension() == ClientLevel.NETHER) return 0xFF3A1414;
        if (level.dimension() == ClientLevel.END) return 0xFF151024;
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

    public static void renderUpscaledRemoteFrame(
            NativeImage img, int dstW, int dstH,
            int[] srcPixels, int srcW, int srcH,
            boolean scanlines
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

    public static void renderNoSignalBackdrop(NativeImage img, int w, int h, BodycamVisionMode vision, boolean scanlines) {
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

    public static void drawOutline(GuiGraphicsExtractor g, int x, int y, int w, int h, int col) {
        g.fill(x, y, x + w, y + 1, col);
        g.fill(x, y + h - 1, x + w, y + h, col);
        g.fill(x, y + 1, x + 1, y + h - 1, col);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, col);
    }

    public static String truncateToWidth(Minecraft mc, String text, int maxW) {
        if (text == null || text.isEmpty()) return "UNIT";
        if (mc.font.width(text) <= maxW) return text;
        String t = text;
        while (t.length() > 1 && mc.font.width(t + "..") > maxW) {
            t = t.substring(0, t.length() - 1);
        }
        return t + "..";
    }
}
