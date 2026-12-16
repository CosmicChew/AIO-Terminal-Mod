package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.config.ClientConfig;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.cosmicchew.terminalmod.network.RepairSnapshotOverlayPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Renders the toggleable Holographic Cyan Wireframe Overlay (#00E5FF) for AIO Security & Repair Drone
 * base snapshots, Amber-Red (#FF5252) / Warm Amber (#FFB300) discrepancy wireframes,
 * and translucent holographic ghost-block previews inside missing/mismatched slots.
 */
@EventBusSubscriber(modid = TerminalMod.MODID, value = Dist.CLIENT)
public final class RepairDroneWireframeRenderer {
    private static final int MAX_GHOST_BLOCKS_PER_FRAME = 128;
    private static final Map<Integer, RepairSnapshotOverlayPayload> ACTIVE_ZONES = new LinkedHashMap<>();

    private record GhostDrawTask(BlockPos pos, BlockState state, byte status, boolean activeTarget, double distSq) {}

    private RepairDroneWireframeRenderer() {}

    public static void onOverlayReceived(RepairSnapshotOverlayPayload payload) {
        if (!payload.hasSnapshot() || !payload.showOverlay()) {
            ACTIVE_ZONES.remove(payload.entityId());
        } else {
            ACTIVE_ZONES.put(payload.entityId(), payload);
        }
    }

    @SubscribeEvent
    public static void onDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        ACTIVE_ZONES.clear();
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent.AfterTranslucentBlocks event) {
        if (ACTIVE_ZONES.isEmpty() || !ClientConfig.isPipShowRepairDroneWireframe()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        Vec3 camPos = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        VertexConsumer vc = bufferSource.getBuffer(SonarPulseClientRenderer.SONAR_LINES_NO_DEPTH);
        PoseStack.Pose pose = poseStack.last();

        float pulse = 0.65F + 0.30F * Mth.sin(System.currentTimeMillis() * 0.004F);
        int cyanAlpha = Math.round(pulse * 255.0F);
        int renderedBoxes = 0;
        boolean renderGhosts = ClientConfig.isPipShowRepairDroneGhostBlocks();
        List<GhostDrawTask> ghostTasks = renderGhosts ? new ArrayList<>() : List.of();

        Iterator<Map.Entry<Integer, RepairSnapshotOverlayPayload>> it = ACTIVE_ZONES.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            RepairSnapshotOverlayPayload zone = entry.getValue();
            if (!(mc.level.getEntity(zone.entityId()) instanceof AioSecurityDroneEntity drone)
                    || !drone.isAlive()
                    || !drone.isShowZoneWireframe()) {
                it.remove();
                continue;
            }
            double droneDistSq = drone.distanceToSqr(camPos);
            if (droneDistSq > 4096.0) continue;

            float x0 = (float) (zone.minPos().getX() - camPos.x);
            float y0 = (float) (zone.minPos().getY() - camPos.y);
            float z0 = (float) (zone.minPos().getZ() - camPos.z);
            float x1 = (float) (zone.maxPos().getX() + 1.0 - camPos.x);
            float y1 = (float) (zone.maxPos().getY() + 1.0 - camPos.y);
            float z1 = (float) (zone.maxPos().getZ() + 1.0 - camPos.z);

            // Outer Cyan (#00E5FF) bounding box + corner bracket ticks
            drawBox(vc, pose, x0, y0, z0, x1, y1, z1, 0, 229, 255, cyanAlpha);
            drawCornerBrackets(vc, pose, x0, y0, z0, x1, y1, z1, 0.55F, 0, 229, 255, 255);

            // Dashed link line from drone to zone center
            float dx = (float) (drone.getX() - camPos.x);
            float dy = (float) (drone.getY() + 0.35 - camPos.y);
            float dz = (float) (drone.getZ() - camPos.z);
            float cx = (x0 + x1) * 0.5F;
            float cy = (y0 + y1) * 0.5F;
            float cz = (z0 + z1) * 0.5F;
            drawDashedLine(vc, pose, dx, dy, dz, cx, cy, cz, 12, 0, 229, 255, 175);

            // Active repair emitter beam
            BlockPos activeTarget = zone.activeTargetPos();
            if (activeTarget != null && activeTarget.distToCenterSqr(camPos) <= 2304.0) {
                line(vc, pose, dx, dy, dz,
                        (float) (activeTarget.getX() + 0.5 - camPos.x),
                        (float) (activeTarget.getY() + 0.5 - camPos.y),
                        (float) (activeTarget.getZ() + 0.5 - camPos.z),
                        40, 255, 220, 220);
            }

            boolean droneInGhostRange = renderGhosts && drone.isShowGhostPreview() && droneDistSq <= 2304.0;
            List<BlockState> palette = zone.palette();

            // Discrepancy block boxes (capped at 256 per frame)
            for (var diff : zone.discrepancies()) {
                if (renderedBoxes >= RepairSnapshotOverlayPayload.MAX_DISCREPANCIES) break;
                BlockPos bp = diff.pos();
                double bDistSq = bp.distToCenterSqr(camPos);
                if (bDistSq > 4096.0) continue;

                float bx0 = (float) (bp.getX() + 0.02 - camPos.x);
                float by0 = (float) (bp.getY() + 0.02 - camPos.y);
                float bz0 = (float) (bp.getZ() + 0.02 - camPos.z);
                float bx1 = (float) (bp.getX() + 0.98 - camPos.x);
                float by1 = (float) (bp.getY() + 0.98 - camPos.y);
                float bz1 = (float) (bp.getZ() + 0.98 - camPos.z);

                if (diff.status() == RepairSnapshotOverlayPayload.STATUS_MISSING) {
                    drawBox(vc, pose, bx0, by0, bz0, bx1, by1, bz1, 255, 82, 82, 235);
                } else {
                    drawBox(vc, pose, bx0, by0, bz0, bx1, by1, bz1, 255, 179, 0, 220);
                }
                renderedBoxes++;

                if (droneInGhostRange && bDistSq <= 2304.0
                        && diff.paletteIndex() >= 0 && diff.paletteIndex() < palette.size()) {
                    boolean isActive = activeTarget != null && activeTarget.equals(bp);
                    ghostTasks.add(new GhostDrawTask(bp, palette.get(diff.paletteIndex()), diff.status(), isActive, bDistSq));
                }
            }
        }

        bufferSource.endBatch(SonarPulseClientRenderer.SONAR_LINES_NO_DEPTH);

        if (!ghostTasks.isEmpty()) {
            renderGhostBlocks(mc, poseStack, bufferSource, camPos, ghostTasks);
        }
    }

    private static void renderGhostBlocks(Minecraft mc, PoseStack poseStack, MultiBufferSource.BufferSource bufferSource,
                                          Vec3 camPos, List<GhostDrawTask> tasks) {
        if (tasks.size() > MAX_GHOST_BLOCKS_PER_FRAME) {
            tasks.sort(Comparator.comparingDouble(GhostDrawTask::distSq));
        }

        var modelSet = mc.getModelManager().getBlockStateModelSet();
        RandomSource rand = RandomSource.create(109L);
        List<BlockStateModelPart> parts = new ArrayList<>();
        VertexConsumer blockVc = bufferSource.getBuffer(Sheets.translucentBlockSheet());
        QuadInstance qi = new QuadInstance();
        qi.setLightCoords(0x00F000F0);
        qi.setOverlayCoords(OverlayTexture.NO_OVERLAY);

        float activePulse = 0.56F + 0.12F * Mth.sin(System.currentTimeMillis() * 0.008F);
        int limit = Math.min(MAX_GHOST_BLOCKS_PER_FRAME, tasks.size());

        for (int i = 0; i < limit; i++) {
            GhostDrawTask task = tasks.get(i);
            BlockStateModel model = modelSet.get(task.state());
            parts.clear();
            model.collectParts(rand, parts);
            if (parts.isEmpty()) continue;

            float scale = task.status() == RepairSnapshotOverlayPayload.STATUS_MISMATCHED ? 0.75F : 0.94F;
            if (task.activeTarget()) {
                qi.setColor(ARGB.color(Math.round(activePulse * 255.0F), 50, 255, 220));
            } else if (task.status() == RepairSnapshotOverlayPayload.STATUS_MISSING) {
                qi.setColor(ARGB.color(107, 100, 235, 255)); // ~0.42f cyan
            } else {
                qi.setColor(ARGB.color(107, 255, 200, 80)); // ~0.42f warm amber
            }

            BlockPos bp = task.pos();
            poseStack.pushPose();
            poseStack.translate(bp.getX() + 0.5 - camPos.x, bp.getY() + 0.5 - camPos.y, bp.getZ() + 0.5 - camPos.z);
            poseStack.scale(scale, scale, scale);
            poseStack.translate(-0.5, -0.5, -0.5);
            PoseStack.Pose bPose = poseStack.last();
            for (BlockStateModelPart part : parts) {
                for (Direction d : Direction.values()) {
                    for (BakedQuad quad : part.getQuads(d)) blockVc.putBakedQuad(bPose, quad, qi);
                }
                for (BakedQuad quad : part.getQuads(null)) blockVc.putBakedQuad(bPose, quad, qi);
            }
            poseStack.popPose();
        }

        bufferSource.endBatch(Sheets.translucentBlockSheet());
    }

    private static void drawBox(VertexConsumer vc, PoseStack.Pose pose,
                                float x0, float y0, float z0, float x1, float y1, float z1,
                                int r, int g, int b, int a) {
        line(vc, pose, x0, y0, z0, x1, y0, z0, r, g, b, a);
        line(vc, pose, x1, y0, z0, x1, y0, z1, r, g, b, a);
        line(vc, pose, x1, y0, z1, x0, y0, z1, r, g, b, a);
        line(vc, pose, x0, y0, z1, x0, y0, z0, r, g, b, a);

        line(vc, pose, x0, y1, z0, x1, y1, z0, r, g, b, a);
        line(vc, pose, x1, y1, z0, x1, y1, z1, r, g, b, a);
        line(vc, pose, x1, y1, z1, x0, y1, z1, r, g, b, a);
        line(vc, pose, x0, y1, z1, x0, y1, z0, r, g, b, a);

        line(vc, pose, x0, y0, z0, x0, y1, z0, r, g, b, a);
        line(vc, pose, x1, y0, z0, x1, y1, z0, r, g, b, a);
        line(vc, pose, x1, y0, z1, x1, y1, z1, r, g, b, a);
        line(vc, pose, x0, y0, z1, x0, y1, z1, r, g, b, a);
    }

    private static void drawCornerBrackets(VertexConsumer vc, PoseStack.Pose pose,
                                           float x0, float y0, float z0, float x1, float y1, float z1,
                                           float len, int r, int g, int b, int a) {
        for (int cx = 0; cx <= 1; cx++) {
            float x = cx == 0 ? x0 : x1;
            float sx = cx == 0 ? len : -len;
            for (int cy = 0; cy <= 1; cy++) {
                float y = cy == 0 ? y0 : y1;
                float sy = cy == 0 ? len : -len;
                for (int cz = 0; cz <= 1; cz++) {
                    float z = cz == 0 ? z0 : z1;
                    float sz = cz == 0 ? len : -len;
                    line(vc, pose, x, y, z, x + sx, y, z, r, g, b, a);
                    line(vc, pose, x, y, z, x, y + sy, z, r, g, b, a);
                    line(vc, pose, x, y, z, x, y, z + sz, r, g, b, a);
                }
            }
        }
    }

    private static void drawDashedLine(VertexConsumer vc, PoseStack.Pose pose,
                                       float x0, float y0, float z0, float x1, float y1, float z1,
                                       int segments, int r, int g, int b, int a) {
        for (int i = 0; i < segments; i += 2) {
            float t0 = (float) i / segments;
            float t1 = Math.min(1.0F, (float) (i + 1) / segments);
            line(vc, pose,
                    Mth.lerp(t0, x0, x1), Mth.lerp(t0, y0, y1), Mth.lerp(t0, z0, z1),
                    Mth.lerp(t1, x0, x1), Mth.lerp(t1, y0, y1), Mth.lerp(t1, z0, z1),
                    r, g, b, a);
        }
    }

    private static void line(VertexConsumer vc, PoseStack.Pose pose,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             int r, int g, int b, int a) {
        float dx = x2 - x1, dy = y2 - y1, dz = z2 - z1;
        float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float nx = len > 1e-5F ? dx / len : 0.0F;
        float ny = len > 1e-5F ? dy / len : 1.0F;
        float nz = len > 1e-5F ? dz / len : 0.0F;
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setNormal(pose, nx, ny, nz).setLineWidth(2.0F);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setNormal(pose, nx, ny, nz).setLineWidth(2.0F);
    }
}
