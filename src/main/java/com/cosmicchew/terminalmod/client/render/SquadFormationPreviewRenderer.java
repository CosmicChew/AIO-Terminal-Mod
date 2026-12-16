package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders subtle ground-level cyan formation slot indicators for 5 seconds after switching
 * Mek Follower squad formations or spacing.
 */
@EventBusSubscriber(modid = TerminalMod.MODID, value = Dist.CLIENT)
public final class SquadFormationPreviewRenderer {
    private static final List<BlockPos> PREVIEW_SLOTS = new ArrayList<>();
    private static long expireMs = 0L;

    private SquadFormationPreviewRenderer() {}

    public static void showPreview(List<BlockPos> slots) {
        PREVIEW_SLOTS.clear();
        if (slots != null) PREVIEW_SLOTS.addAll(slots);
        expireMs = System.currentTimeMillis() + 5000L;
    }

    @SubscribeEvent
    public static void onDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        PREVIEW_SLOTS.clear();
        expireMs = 0L;
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent.AfterTranslucentBlocks event) {
        long now = System.currentTimeMillis();
        if (PREVIEW_SLOTS.isEmpty() || now >= expireMs) {
            PREVIEW_SLOTS.clear();
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;

        float alpha = Math.clamp((expireMs - now) / 1500.0F, 0.15F, 0.85F);
        int a = Math.round(alpha * 255.0F);
        Vec3 camPos = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        VertexConsumer vc = bufferSource.getBuffer(SonarPulseClientRenderer.SONAR_LINES_NO_DEPTH);
        PoseStack.Pose pose = poseStack.last();

        for (BlockPos p : PREVIEW_SLOTS) {
            float x0 = (float) (p.getX() + 0.1 - camPos.x);
            float x1 = (float) (p.getX() + 0.9 - camPos.x);
            float y = (float) (p.getY() + 0.05 - camPos.y);
            float z0 = (float) (p.getZ() + 0.1 - camPos.z);
            float z1 = (float) (p.getZ() + 0.9 - camPos.z);
            line(vc, pose, x0, y, z0, x1, y, z0, 0, 229, 255, a);
            line(vc, pose, x1, y, z0, x1, y, z1, 0, 229, 255, a);
            line(vc, pose, x1, y, z1, x0, y, z1, 0, 229, 255, a);
            line(vc, pose, x0, y, z1, x0, y, z0, 0, 229, 255, a);
            line(vc, pose, (x0 + x1) * 0.5F, y, (z0 + z1) * 0.5F, (x0 + x1) * 0.5F, y + 0.8F, (z0 + z1) * 0.5F, 0, 229, 255, a);
        }
        bufferSource.endBatch(SonarPulseClientRenderer.SONAR_LINES_NO_DEPTH);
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
