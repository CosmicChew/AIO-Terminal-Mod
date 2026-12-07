package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.network.SonarPulseResultPayload;
import com.cosmicchew.terminalmod.network.TriggerSonarPulsePayload;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Strictly client-side renderer for the AIO Mek Suit Sonar Pulse Card:
 * 1. Expanding translucent cyan ground sonar ripple (0 -> radius over ~1.5s, fading out).
 * 2. Depth-disabled glowing cyan wireframe block outlines around detected #c:ores for 30s
 *    (removed early when broken/mined).
 * 3. Caster-only depth-disabled amber/red-gold wireframe outlines around pulsed players for 30s
 *    (targets are never given MobEffects.GLOWING).
 */
@EventBusSubscriber(modid = TerminalMod.MODID, value = Dist.CLIENT)
public final class SonarPulseClientRenderer {

    private static final long RIPPLE_DURATION_MS = 1500L;
    private static final int RIPPLE_SEGMENTS = 72;

    public static final RenderPipeline SONAR_LINES_NO_DEPTH_PIPELINE = RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "pipeline/sonar_lines_no_depth"))
            .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
            .withCull(false)
            .build();

    public static final RenderType SONAR_LINES_NO_DEPTH = RenderType.create(
            "terminalmod_sonar_lines_no_depth",
            RenderSetup.builder(SONAR_LINES_NO_DEPTH_PIPELINE)
                    .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
                    .createRenderSetup()
    );

    private record SonarRipple(double x, double y, double z, float maxRadius, long startTimeMs) {}

    private static final List<SonarRipple> ACTIVE_RIPPLES = new ArrayList<>();
    private static final Set<BlockPos> HIGHLIGHTED_ORES = new LinkedHashSet<>();
    private static final Map<Integer, Vec3> HIGHLIGHTED_PLAYERS = new LinkedHashMap<>();

    private static long oreExpireMs = 0L;
    private static long playerExpireMs = 0L;
    private static ResourceKey<Level> activeDimension = null;

    private SonarPulseClientRenderer() {}

    @SubscribeEvent
    public static void registerPipelines(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(SONAR_LINES_NO_DEPTH_PIPELINE);
    }

    public static void onSonarPulseResult(SonarPulseResultPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        long now = System.currentTimeMillis();
        long durationMs = Math.max(1000L, payload.durationTicks() * 50L);
        activeDimension = mc.level.dimension();

        // Trigger animated ground ripple centered on caster's pulse origin (skip for passive drone threat syncs)
        if (payload.radius() > 0.0F) {
            ACTIVE_RIPPLES.add(new SonarRipple(
                    payload.originX(),
                    payload.originY(),
                    payload.originZ(),
                    Math.max(4.0F, payload.radius()),
                    now
            ));

            // Update detected ore block positions (replace with latest scan & refresh 30s timer)
            HIGHLIGHTED_ORES.clear();
            if (!payload.orePositions().isEmpty()) {
                HIGHLIGHTED_ORES.addAll(payload.orePositions());
                oreExpireMs = now + durationMs;
            } else {
                oreExpireMs = 0L;
            }
        }

        // Update caster-only pulsed player highlights (replace with latest scan & refresh 30s timer)
        HIGHLIGHTED_PLAYERS.clear();
        if (!payload.playerTargets().isEmpty()) {
            for (SonarPulseResultPayload.PulsedPlayerTarget target : payload.playerTargets()) {
                HIGHLIGHTED_PLAYERS.put(target.entityId(), new Vec3(target.x(), target.y(), target.z()));
            }
            playerExpireMs = now + durationMs;
        } else {
            playerExpireMs = 0L;
        }
    }

    public static void clearAll() {
        ACTIVE_RIPPLES.clear();
        HIGHLIGHTED_ORES.clear();
        HIGHLIGHTED_PLAYERS.clear();
        oreExpireMs = 0L;
        playerExpireMs = 0L;
        activeDimension = null;
    }

    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        clearAll();
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            if (!ACTIVE_RIPPLES.isEmpty() || !HIGHLIGHTED_ORES.isEmpty() || !HIGHLIGHTED_PLAYERS.isEmpty()) {
                clearAll();
            }
            return;
        }

        if (activeDimension != null && !activeDimension.equals(mc.level.dimension())) {
            clearAll();
            return;
        }

        long now = System.currentTimeMillis();
        ACTIVE_RIPPLES.removeIf(r -> (now - r.startTimeMs()) >= RIPPLE_DURATION_MS);

        if (!HIGHLIGHTED_ORES.isEmpty()) {
            if (now >= oreExpireMs) {
                HIGHLIGHTED_ORES.clear();
            } else {
                // Remove ore highlights early when the ore block is mined/broken
                Iterator<BlockPos> it = HIGHLIGHTED_ORES.iterator();
                while (it.hasNext()) {
                    BlockPos pos = it.next();
                    if (mc.level.isLoaded(pos) && !mc.level.getBlockState(pos).is(TriggerSonarPulsePayload.C_ORES_TAG)) {
                        it.remove();
                    }
                }
            }
        }

        if (!HIGHLIGHTED_PLAYERS.isEmpty() && now >= playerExpireMs) {
            HIGHLIGHTED_PLAYERS.clear();
        }
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentBlocks event) {
        if (ACTIVE_RIPPLES.isEmpty() && HIGHLIGHTED_ORES.isEmpty() && HIGHLIGHTED_PLAYERS.isEmpty()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        long now = System.currentTimeMillis();
        Vec3 camPos = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

        // 1. Expanding translucent cyan ground sonar ripples
        if (!ACTIVE_RIPPLES.isEmpty()) {
            renderGroundRipples(poseStack, bufferSource, now);
        }

        // 2. Depth-disabled glowing cyan wireframes for detected ores & caster-only pulsed players
        if (!HIGHLIGHTED_ORES.isEmpty() || !HIGHLIGHTED_PLAYERS.isEmpty()) {
            float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
            renderDepthDisabledHighlights(poseStack, bufferSource, mc.level, now, partialTick);
        }

        poseStack.popPose();
    }

    private static void renderGroundRipples(PoseStack poseStack, MultiBufferSource.BufferSource bufferSource, long now) {
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer quadBuf = bufferSource.getBuffer(RenderTypes.debugQuads());
        boolean drewAny = false;

        for (SonarRipple ripple : ACTIVE_RIPPLES) {
            long elapsed = now - ripple.startTimeMs();
            if (elapsed < 0 || elapsed >= RIPPLE_DURATION_MS) continue;

            float t = (float) elapsed / (float) RIPPLE_DURATION_MS;
            // Smooth ease-out expansion from radius 0 to maxRadius
            float eased = 1.0F - (1.0F - t) * (1.0F - t);
            float outerR = Math.max(0.25F, ripple.maxRadius() * eased);
            float bandWidth = Math.min(outerR, 1.85F);
            float innerR = Math.max(0.0F, outerR - bandWidth);

            // Fade smoothly to 0 as ripple approaches max radius
            float fade = (1.0F - t) * (1.0F - t * 0.25F);
            int outerAlpha = Mth.clamp(Math.round(fade * 190.0F), 0, 255);
            if (outerAlpha <= 2) continue;

            int outerColor = ARGB.color(outerAlpha, 0, 240, 255);
            int innerColor = ARGB.color(0, 0, 180, 255);

            float y = (float) ripple.y() + 0.08F;
            float ox = (float) ripple.x();
            float oz = (float) ripple.z();

            for (int i = 0; i < RIPPLE_SEGMENTS; i++) {
                double a0 = (2.0 * Math.PI * i) / RIPPLE_SEGMENTS;
                double a1 = (2.0 * Math.PI * (i + 1)) / RIPPLE_SEGMENTS;
                float c0 = (float) Math.cos(a0);
                float s0 = (float) Math.sin(a0);
                float c1 = (float) Math.cos(a1);
                float s1 = (float) Math.sin(a1);

                float ix0 = ox + c0 * innerR;
                float iz0 = oz + s0 * innerR;
                float ix1 = ox + c1 * innerR;
                float iz1 = oz + s1 * innerR;

                float ox0 = ox + c0 * outerR;
                float oz0 = oz + s0 * outerR;
                float ox1 = ox + c1 * outerR;
                float oz1 = oz + s1 * outerR;

                quadBuf.addVertex(pose, ix0, y, iz0).setColor(innerColor);
                quadBuf.addVertex(pose, ox0, y, oz0).setColor(outerColor);
                quadBuf.addVertex(pose, ox1, y, oz1).setColor(outerColor);
                quadBuf.addVertex(pose, ix1, y, iz1).setColor(innerColor);
            }
            drewAny = true;
        }

        if (drewAny) {
            bufferSource.endBatch(RenderTypes.debugQuads());

            // Crisp bright leading-edge cyan ring
            VertexConsumer lineBuf = bufferSource.getBuffer(RenderTypes.linesTranslucent());
            for (SonarRipple ripple : ACTIVE_RIPPLES) {
                long elapsed = now - ripple.startTimeMs();
                if (elapsed < 0 || elapsed >= RIPPLE_DURATION_MS) continue;

                float t = (float) elapsed / (float) RIPPLE_DURATION_MS;
                float eased = 1.0F - (1.0F - t) * (1.0F - t);
                float outerR = Math.max(0.25F, ripple.maxRadius() * eased);
                float fade = (1.0F - t);
                int alpha = Mth.clamp(Math.round(fade * 245.0F), 0, 255);
                if (alpha <= 2) continue;

                int edgeColor = ARGB.color(alpha, 120, 255, 255);
                float y = (float) ripple.y() + 0.10F;
                float ox = (float) ripple.x();
                float oz = (float) ripple.z();

                for (int i = 0; i < RIPPLE_SEGMENTS; i++) {
                    double a0 = (2.0 * Math.PI * i) / RIPPLE_SEGMENTS;
                    double a1 = (2.0 * Math.PI * (i + 1)) / RIPPLE_SEGMENTS;
                    float x0 = ox + (float) Math.cos(a0) * outerR;
                    float z0 = oz + (float) Math.sin(a0) * outerR;
                    float x1 = ox + (float) Math.cos(a1) * outerR;
                    float z1 = oz + (float) Math.sin(a1) * outerR;
                    addLine(pose, lineBuf, x0, y, z0, x1, y, z1, edgeColor, 2.5F);
                }
            }
            bufferSource.endBatch(RenderTypes.linesTranslucent());
        }
    }

    private static void renderDepthDisabledHighlights(
            PoseStack poseStack,
            MultiBufferSource.BufferSource bufferSource,
            Level level,
            long now,
            float partialTick
    ) {
        PoseStack.Pose pose = poseStack.last();
        VertexConsumer lineBuf = bufferSource.getBuffer(SONAR_LINES_NO_DEPTH);
        boolean drewAny = false;

        // Subtle pulse breathing effect
        float pulse = 0.82F + 0.18F * Mth.sin((now % 2000L) / 2000.0F * (float) (Math.PI * 2.0));

        // 1. Ore wireframe outlines (glowing cyan, visible through walls)
        if (!HIGHLIGHTED_ORES.isEmpty() && now < oreExpireMs) {
            long remMs = oreExpireMs - now;
            float fade = remMs < 3000L ? (remMs / 3000.0F) : 1.0F;
            int alpha = Mth.clamp(Math.round(235.0F * pulse * fade), 20, 255);
            int oreColor = ARGB.color(alpha, 0, 240, 255);

            for (BlockPos pos : HIGHLIGHTED_ORES) {
                float x0 = pos.getX() + 0.015F;
                float y0 = pos.getY() + 0.015F;
                float z0 = pos.getZ() + 0.015F;
                float x1 = pos.getX() + 0.985F;
                float y1 = pos.getY() + 0.985F;
                float z1 = pos.getZ() + 0.985F;
                addWireframeBox(pose, lineBuf, x0, y0, z0, x1, y1, z1, oreColor, 2.0F);
                drewAny = true;
            }
        }

        // 2. Caster-only pulsed player wireframe outlines (warm amber/red-gold, visible through walls)
        if (!HIGHLIGHTED_PLAYERS.isEmpty() && now < playerExpireMs) {
            long remMs = playerExpireMs - now;
            float fade = remMs < 3000L ? (remMs / 3000.0F) : 1.0F;
            int alpha = Mth.clamp(Math.round(245.0F * pulse * fade), 25, 255);
            int playerColor = ARGB.color(alpha, 255, 110, 30);

            for (Map.Entry<Integer, Vec3> entry : HIGHLIGHTED_PLAYERS.entrySet()) {
                Entity target = level.getEntity(entry.getKey());
                AABB box;
                if (target != null && target.isAlive()) {
                    Vec3 interp = target.getPosition(partialTick);
                    Vec3 delta = interp.subtract(target.position());
                    box = target.getBoundingBox().move(delta).inflate(0.06);
                } else {
                    Vec3 fallback = entry.getValue();
                    box = new AABB(
                            fallback.x - 0.35, fallback.y, fallback.z - 0.35,
                            fallback.x + 0.35, fallback.y + 1.85, fallback.z + 0.35
                    );
                }
                addWireframeBox(
                        pose, lineBuf,
                        (float) box.minX, (float) box.minY, (float) box.minZ,
                        (float) box.maxX, (float) box.maxY, (float) box.maxZ,
                        playerColor, 3.0F
                );
                drewAny = true;
            }
        }

        if (drewAny) {
            bufferSource.endBatch(SONAR_LINES_NO_DEPTH);
        }
    }

    private static void addWireframeBox(
            PoseStack.Pose pose,
            VertexConsumer buf,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            int color,
            float lineWidth
    ) {
        // Bottom face edges
        addLine(pose, buf, x0, y0, z0, x1, y0, z0, color, lineWidth);
        addLine(pose, buf, x1, y0, z0, x1, y0, z1, color, lineWidth);
        addLine(pose, buf, x1, y0, z1, x0, y0, z1, color, lineWidth);
        addLine(pose, buf, x0, y0, z1, x0, y0, z0, color, lineWidth);
        // Top face edges
        addLine(pose, buf, x0, y1, z0, x1, y1, z0, color, lineWidth);
        addLine(pose, buf, x1, y1, z0, x1, y1, z1, color, lineWidth);
        addLine(pose, buf, x1, y1, z1, x0, y1, z1, color, lineWidth);
        addLine(pose, buf, x0, y1, z1, x0, y1, z0, color, lineWidth);
        // Vertical pillars
        addLine(pose, buf, x0, y0, z0, x0, y1, z0, color, lineWidth);
        addLine(pose, buf, x1, y0, z0, x1, y1, z0, color, lineWidth);
        addLine(pose, buf, x1, y0, z1, x1, y1, z1, color, lineWidth);
        addLine(pose, buf, x0, y0, z1, x0, y1, z1, color, lineWidth);
    }

    private static void addLine(
            PoseStack.Pose pose,
            VertexConsumer buf,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            int color,
            float lineWidth
    ) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float dz = z1 - z0;
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        float nx = len > 1e-5F ? dx / len : 0.0F;
        float ny = len > 1e-5F ? dy / len : 1.0F;
        float nz = len > 1e-5F ? dz / len : 0.0F;
        buf.addVertex(pose, x0, y0, z0).setColor(color).setNormal(pose, nx, ny, nz).setLineWidth(lineWidth);
        buf.addVertex(pose, x1, y1, z1).setColor(color).setNormal(pose, nx, ny, nz).setLineWidth(lineWidth);
    }
}
