package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.RazorSlashEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/**
 * Renders the {@link RazorSlashEntity} as a glowing, tilted red crescent energy wave.
 */
public class RazorSlashRenderer extends EntityRenderer<RazorSlashEntity, RazorSlashRenderState> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/entity/razor_slash.png");

    private static final int SEGMENTS = 12;
    private static final float RADIUS = 1.25F;
    private static final float MAX_THICKNESS = 0.42F;

    public RazorSlashRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public RazorSlashRenderState createRenderState() {
        return new RazorSlashRenderState();
    }

    @Override
    protected net.minecraft.world.phys.AABB getBoundingBoxForCulling(RazorSlashEntity entity) {
        return entity.getBoundingBox().inflate(1.2);
    }

    @Override
    public void extractRenderState(RazorSlashEntity entity, RazorSlashRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yaw = entity.getSlashYaw();
        state.pitch = entity.getSlashPitch();
        state.roll = entity.getSlashRoll();
    }

    @Override
    public void submit(RazorSlashRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(state.yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(-state.pitch));
        poseStack.mulPose(Axis.ZP.rotationDegrees(state.roll));

        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(TEXTURE), (pose, consumer) -> {
            double startAngle = Math.toRadians(-72.0);
            double endAngle = Math.toRadians(72.0);
            double step = (endAngle - startAngle) / SEGMENTS;

            for (int i = 0; i < SEGMENTS; i++) {
                double a0 = startAngle + i * step;
                double a1 = startAngle + (i + 1) * step;

                float t0 = (float) i / (float) SEGMENTS;
                float t1 = (float) (i + 1) / (float) SEGMENTS;

                // Taper crescent thickness smoothly to sharp tips at both ends
                float w0 = MAX_THICKNESS * (float) Math.sin(t0 * Math.PI);
                float w1 = MAX_THICKNESS * (float) Math.sin(t1 * Math.PI);

                float xOut0 = (float) Math.sin(a0) * RADIUS;
                float zOut0 = (float) Math.cos(a0) * RADIUS - RADIUS * 0.55F;
                float xIn0 = (float) Math.sin(a0) * (RADIUS - w0);
                float zIn0 = (float) Math.cos(a0) * (RADIUS - w0) - RADIUS * 0.55F;

                float xOut1 = (float) Math.sin(a1) * RADIUS;
                float zOut1 = (float) Math.cos(a1) * RADIUS - RADIUS * 0.55F;
                float xIn1 = (float) Math.sin(a1) * (RADIUS - w1);
                float zIn1 = (float) Math.cos(a1) * (RADIUS - w1) - RADIUS * 0.55F;

                int alpha0 = Math.max(40, Math.round(235.0F * (float) Math.sin(t0 * Math.PI)));
                int alpha1 = Math.max(40, Math.round(235.0F * (float) Math.sin(t1 * Math.PI)));
                int colOut0 = (alpha0 << 24) | 0xFF1E2E;
                int colOut1 = (alpha1 << 24) | 0xFF1E2E;
                int colIn0 = (alpha0 << 24) | 0xFF8A8A;
                int colIn1 = (alpha1 << 24) | 0xFF8A8A;

                // Top face
                emitQuad(pose, consumer,
                        xIn0, 0.02F, zIn0, t0, 0.0F, colIn0,
                        xOut0, 0.0F, zOut0, t0, 1.0F, colOut0,
                        xOut1, 0.0F, zOut1, t1, 1.0F, colOut1,
                        xIn1, 0.02F, zIn1, t1, 0.0F, colIn1,
                        0.0F, 1.0F, 0.0F);

                // Bottom face (double-sided visibility from below)
                emitQuad(pose, consumer,
                        xIn1, -0.02F, zIn1, t1, 0.0F, colIn1,
                        xOut1, 0.0F, zOut1, t1, 1.0F, colOut1,
                        xOut0, 0.0F, zOut0, t0, 1.0F, colOut0,
                        xIn0, -0.02F, zIn0, t0, 0.0F, colIn0,
                        0.0F, -1.0F, 0.0F);
            }
        });

        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    private static void emitQuad(
            PoseStack.Pose pose, VertexConsumer consumer,
            float x0, float y0, float z0, float u0, float v0, int c0,
            float x1, float y1, float z1, float u1, float v1, int c1,
            float x2, float y2, float z2, float u2, float v2, int c2,
            float x3, float y3, float z3, float u3, float v3, int c3,
            float nx, float ny, float nz
    ) {
        int fullBright = 0x00F000F0;
        consumer.addVertex(pose, x0, y0, z0).setColor(c0).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(pose, nx, ny, nz);
        consumer.addVertex(pose, x1, y1, z1).setColor(c1).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(pose, nx, ny, nz);
        consumer.addVertex(pose, x2, y2, z2).setColor(c2).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(pose, nx, ny, nz);
        consumer.addVertex(pose, x3, y3, z3).setColor(c3).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(fullBright).setNormal(pose, nx, ny, nz);
    }
}
