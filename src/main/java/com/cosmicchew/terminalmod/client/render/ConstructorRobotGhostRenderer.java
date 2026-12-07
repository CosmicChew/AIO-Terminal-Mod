package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity;
import com.cosmicchew.terminalmod.entity.RobotBlueprintHelper;
import com.cosmicchew.terminalmod.item.ConstructorRobotData;
import com.cosmicchew.terminalmod.network.ConstructorRobotSyncPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Renders a translucent 3D holographic ghost silhouette of an {@link AioConstructorRobotEntity}'s
 * active queued blueprint at its exact target {@code (X, Y, Z)} origin and rotation,
 * skipping already-placed matching blocks and tinting obstructing blocks warm amber.
 */
@EventBusSubscriber(modid = TerminalMod.MODID, value = Dist.CLIENT)
public final class ConstructorRobotGhostRenderer {
    private static final Map<Integer, ConstructorRobotData.RobotBuildTask> GHOST_TASKS = new ConcurrentHashMap<>();
    private static final Set<Integer> DISABLED_PREVIEWS = ConcurrentHashMap.newKeySet();
    private static final Set<Integer> HIGHLIGHT_MISSING = ConcurrentHashMap.newKeySet();

    private ConstructorRobotGhostRenderer() {}

    public static void onSyncReceived(ConstructorRobotSyncPayload payload) {
        if (payload.tasks().isEmpty()) {
            GHOST_TASKS.remove(payload.entityId());
            HIGHLIGHT_MISSING.remove(payload.entityId());
        } else {
            GHOST_TASKS.put(payload.entityId(), payload.tasks().get(0));
        }
    }

    public static boolean isPreviewEnabled(int entityId) {
        return !DISABLED_PREVIEWS.contains(entityId);
    }

    public static void togglePreview(int entityId) {
        if (!DISABLED_PREVIEWS.remove(entityId)) {
            DISABLED_PREVIEWS.add(entityId);
        }
    }

    public static boolean isHighlightMissingEnabled(int entityId) {
        return HIGHLIGHT_MISSING.contains(entityId);
    }

    public static void toggleHighlightMissing(int entityId) {
        if (!HIGHLIGHT_MISSING.remove(entityId)) {
            HIGHLIGHT_MISSING.add(entityId);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            GHOST_TASKS.clear();
        }
    }

    @SubscribeEvent
    public static void onDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        GHOST_TASKS.clear();
        DISABLED_PREVIEWS.clear();
        HIGHLIGHT_MISSING.clear();
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentBlocks event) {
        if (GHOST_TASKS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null) return;

        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        var modelSet = mc.getModelManager().getBlockStateModelSet();
        RandomSource rand = RandomSource.create(109L);
        List<BlockStateModelPart> parts = new ArrayList<>();
        QuadInstance qi = new QuadInstance();
        qi.setLightCoords(0x00F000F0);
        qi.setOverlayCoords(OverlayTexture.NO_OVERLAY);

        Iterator<Map.Entry<Integer, ConstructorRobotData.RobotBuildTask>> it = GHOST_TASKS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, ConstructorRobotData.RobotBuildTask> entry = it.next();
            int entityId = entry.getKey();
            ConstructorRobotData.RobotBuildTask task = entry.getValue();

            Entity ent = level.getEntity(entityId);
            if (!(ent instanceof AioConstructorRobotEntity) || !ent.isAlive()) {
                it.remove();
                continue;
            }
            if (DISABLED_PREVIEWS.contains(entityId)) continue;
            if (task.origin().distSqr(player.blockPosition()) > 64.0 * 64.0) continue;

            List<RobotBlueprintHelper.PlacementStep> plan = RobotBlueprintHelper.buildPlan(task);
            if (plan.isEmpty()) continue;

            List<RobotBlueprintHelper.PlacementStep> remaining = new ArrayList<>();
            for (var step : plan) {
                BlockState existing = level.getBlockState(step.pos());
                if (!existing.equals(step.state())) {
                    remaining.add(step);
                }
            }
            if (remaining.isEmpty()) {
                it.remove();
                continue;
            }

            poseStack.pushPose();
            poseStack.translate(-cam.x, -cam.y, -cam.z);

            VertexConsumer blockVc = bufferSource.getBuffer(Sheets.translucentBlockSheet());
            List<BlockPos> obstructed = new ArrayList<>();
            int maxRender = Math.min(remaining.size(), 1500);

            for (int i = 0; i < maxRender; i++) {
                var step = remaining.get(i);
                BlockState existing = level.getBlockState(step.pos());
                boolean blocked = !existing.isAir() && !existing.canBeReplaced();
                if (blocked) obstructed.add(step.pos());

                BlockStateModel model = modelSet.get(step.state());
                poseStack.pushPose();
                poseStack.translate(step.pos().getX(), step.pos().getY(), step.pos().getZ());
                PoseStack.Pose bPose = poseStack.last();
                qi.setColor(blocked ? ARGB.color(155, 255, 175, 45) : ARGB.color(115, 90, 225, 255));
                parts.clear();
                rand.setSeed(step.pos().asLong());
                model.collectParts(rand, parts);
                for (BlockStateModelPart part : parts) {
                    for (Direction d : Direction.values()) {
                        for (BakedQuad quad : part.getQuads(d)) blockVc.putBakedQuad(bPose, quad, qi);
                    }
                    for (BakedQuad quad : part.getQuads(null)) blockVc.putBakedQuad(bPose, quad, qi);
                }
                poseStack.popPose();
            }
            bufferSource.endBatch(Sheets.translucentBlockSheet());

            if (!obstructed.isEmpty() || HIGHLIGHT_MISSING.contains(entityId)) {
                PoseStack.Pose linePose = poseStack.last();
                VertexConsumer lineVc = bufferSource.getBuffer(RenderTypes.linesTranslucent());
                if (HIGHLIGHT_MISSING.contains(entityId)) {
                    int maxHighlight = Math.min(remaining.size(), 512);
                    for (int i = 0; i < maxHighlight; i++) {
                        var step = remaining.get(i);
                        BlockState existing = level.getBlockState(step.pos());
                        boolean blocked = !existing.isAir() && !existing.canBeReplaced();
                        int boxColor = blocked ? ARGB.color(225, 255, 170, 40) : ARGB.color(210, 248, 113, 113);
                        drawRegionBox(lineVc, linePose, step.pos(), step.pos(), boxColor, 2.0F);
                    }
                } else {
                    for (BlockPos op : obstructed) {
                        drawRegionBox(lineVc, linePose, op, op, ARGB.color(210, 255, 170, 40), 2.0F);
                    }
                }
                bufferSource.endBatch(RenderTypes.linesTranslucent());
            }

            poseStack.popPose();
        }
    }

    private static void drawRegionBox(VertexConsumer vc, PoseStack.Pose pose, BlockPos min, BlockPos max, int color, float lw) {
        float x0 = min.getX() - 0.01F, y0 = min.getY() - 0.01F, z0 = min.getZ() - 0.01F;
        float x1 = max.getX() + 1.01F, y1 = max.getY() + 1.01F, z1 = max.getZ() + 1.01F;
        line(vc, pose, x0, y0, z0, x1, y0, z0, color, lw);
        line(vc, pose, x1, y0, z0, x1, y0, z1, color, lw);
        line(vc, pose, x1, y0, z1, x0, y0, z1, color, lw);
        line(vc, pose, x0, y0, z1, x0, y0, z0, color, lw);
        line(vc, pose, x0, y1, z0, x1, y1, z0, color, lw);
        line(vc, pose, x1, y1, z0, x1, y1, z1, color, lw);
        line(vc, pose, x1, y1, z1, x0, y1, z1, color, lw);
        line(vc, pose, x0, y1, z1, x0, y1, z0, color, lw);
        line(vc, pose, x0, y0, z0, x0, y1, z0, color, lw);
        line(vc, pose, x1, y0, z0, x1, y1, z0, color, lw);
        line(vc, pose, x1, y0, z1, x1, y1, z1, color, lw);
        line(vc, pose, x0, y0, z1, x0, y1, z1, color, lw);
    }

    private static void line(VertexConsumer vc, PoseStack.Pose pose, float x0, float y0, float z0, float x1, float y1, float z1, int color, float lw) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        float nx = len > 1e-5F ? dx / len : 0.0F;
        float ny = len > 1e-5F ? dy / len : 1.0F;
        float nz = len > 1e-5F ? dz / len : 0.0F;
        vc.addVertex(pose, x0, y0, z0).setColor(color).setNormal(pose, nx, ny, nz).setLineWidth(lw);
        vc.addVertex(pose, x1, y1, z1).setColor(color).setNormal(pose, nx, ny, nz).setLineWidth(lw);
    }
}
