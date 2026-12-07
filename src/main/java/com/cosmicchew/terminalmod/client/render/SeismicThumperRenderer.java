package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.block.entity.SeismicThumperBlockEntity;
import com.cosmicchew.terminalmod.block.entity.SeismicVeinEntry;
import com.cosmicchew.terminalmod.init.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders:
 * 1. Animated hydraulic thumper piston slamming downward every 40 ticks.
 * 2. Expanding cyan/amber ground-ripple shockwave ring across the surface terrain.
 * 3. Rotating translucent 3D wireframe hologram above the Thumper showing detected ore veins & Crude Oil pockets.
 */
public class SeismicThumperRenderer implements BlockEntityRenderer<SeismicThumperBlockEntity, SeismicThumperRenderState> {

    public SeismicThumperRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public SeismicThumperRenderState createRenderState() {
        return new SeismicThumperRenderState();
    }

    @Override
    public void extractRenderState(SeismicThumperBlockEntity be, SeismicThumperRenderState state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        state.active = be.isActive();
        state.scanProgress = be.getScanProgress();
        state.lastThumpGameTime = be.getLastThumpGameTime();
        state.levelGameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        state.selectedVeinIndex = be.getSelectedVeinIndex();
        state.originPos = be.getBlockPos();
        state.veins.clear();
        state.veins.addAll(be.getVeins());
    }

    @Override
    public void submit(SeismicThumperRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        long ageTicks = Math.max(0L, state.levelGameTime - state.lastThumpGameTime);

        // 1. Heavy Hydraulic Piston (slams down on thump, retracts smoothly)
        float pistonOffsetY = 0.25F;
        if (state.active) {
            int cycle = state.scanProgress % SeismicThumperBlockEntity.THUMP_INTERVAL_TICKS;
            if (cycle < 6) {
                pistonOffsetY = 0.25F * (1.0F - cycle / 6.0F);
            } else {
                pistonOffsetY = 0.25F * ((cycle - 6) / 34.0F);
            }
        }

        BlockStateModel pistonModel = Minecraft.getInstance().getModelManager()
                .getBlockStateModelSet().get(ModBlocks.TRANSFORMER_CASING.get().defaultBlockState());

        poseStack.pushPose();
        poseStack.translate(0.5, 0.35 + pistonOffsetY, 0.5);
        poseStack.scale(0.36F, 0.52F, 0.36F);
        poseStack.translate(-0.5F, 0.0F, -0.5F);
        submitScaledCube(poseStack, collector, pistonModel, ARGB.color(255, 210, 145, 45));
        poseStack.popPose();

        // 2. Expanding Cyan/Amber Ground-Ripple Shockwave Ring
        if (state.lastThumpGameTime > 0 && ageTicks < 36) {
            float t = ageTicks / 36.0F;
            float eased = 1.0F - (1.0F - t) * (1.0F - t);
            float outerR = 0.6F + 14.0F * eased;
            float innerR = Math.max(0.0F, outerR - 1.2F);
            int alpha = Mth.clamp(Math.round((1.0F - t) * 185.0F), 0, 255);
            int outerCol = ARGB.color(alpha, 0, 229, 255);
            int innerCol = ARGB.color(0, 245, 158, 11);

            collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, vc) -> {
                int segs = 48;
                float y = 0.06F;
                for (int i = 0; i < segs; i++) {
                    double a0 = (2.0 * Math.PI * i) / segs;
                    double a1 = (2.0 * Math.PI * (i + 1)) / segs;
                    float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0);
                    float c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                    vc.addVertex(pose, 0.5F + c0 * innerR, y, 0.5F + s0 * innerR).setColor(innerCol);
                    vc.addVertex(pose, 0.5F + c0 * outerR, y, 0.5F + s0 * outerR).setColor(outerCol);
                    vc.addVertex(pose, 0.5F + c1 * outerR, y, 0.5F + s1 * outerR).setColor(outerCol);
                    vc.addVertex(pose, 0.5F + c1 * innerR, y, 0.5F + s1 * innerR).setColor(innerCol);
                }
            });
        }

        // 3. Rotating Translucent 3D Wireframe Hologram above the Thumper
        if (!state.veins.isEmpty()) {
            float rotDeg = (System.currentTimeMillis() % 18000L) * 0.02F;
            poseStack.pushPose();
            poseStack.translate(0.5, 1.95, 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees(rotDeg));

            collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, vc) -> {
                int boxCol = ARGB.color(180, 0, 229, 255);
                drawWireBox(pose, vc, -0.45F, -0.45F, -0.45F, 0.45F, 0.45F, 0.45F, boxCol);

                for (int i = 0; i < state.veins.size(); i++) {
                    SeismicVeinEntry v = state.veins.get(i);
                    float rx = Mth.clamp((v.pos().getX() - state.originPos.getX()) / 24.0F, -1.0F, 1.0F) * 0.40F;
                    float rz = Mth.clamp((v.pos().getZ() - state.originPos.getZ()) / 24.0F, -1.0F, 1.0F) * 0.40F;
                    float ry = Mth.clamp((v.pos().getY() - state.originPos.getY()) / 128.0F, -1.0F, 0.0F) * 0.80F + 0.40F;
                    float r = (i == state.selectedVeinIndex) ? 0.06F : 0.03F;
                    int col = (i == state.selectedVeinIndex)
                            ? ARGB.color(255, 74, 222, 128)
                            : (v.type() == SeismicVeinEntry.TYPE_OIL
                                ? ARGB.color(220, 245, 158, 11)
                                : ARGB.color(220, 56, 189, 248));
                    drawWireBox(pose, vc, rx - r, ry - r, rz - r, rx + r, ry + r, rz + r, col);
                }
            });
            poseStack.popPose();
        }
    }

    private static void drawWireBox(PoseStack.Pose pose, VertexConsumer vc,
                                    float x0, float y0, float z0, float x1, float y1, float z1, int col) {
        line(pose, vc, x0, y0, z0, x1, y0, z0, col);
        line(pose, vc, x1, y0, z0, x1, y0, z1, col);
        line(pose, vc, x1, y0, z1, x0, y0, z1, col);
        line(pose, vc, x0, y0, z1, x0, y0, z0, col);

        line(pose, vc, x0, y1, z0, x1, y1, z0, col);
        line(pose, vc, x1, y1, z0, x1, y1, z1, col);
        line(pose, vc, x1, y1, z1, x0, y1, z1, col);
        line(pose, vc, x0, y1, z1, x0, y1, z0, col);

        line(pose, vc, x0, y0, z0, x0, y1, z0, col);
        line(pose, vc, x1, y0, z0, x1, y1, z0, col);
        line(pose, vc, x1, y0, z1, x1, y1, z1, col);
        line(pose, vc, x0, y0, z1, x0, y1, z1, col);
    }

    private static void line(PoseStack.Pose pose, VertexConsumer vc,
                             float x0, float y0, float z0, float x1, float y1, float z1, int col) {
        vc.addVertex(pose, x0, y0, z0).setColor(col).setNormal(pose, 0, 1, 0).setLineWidth(2.0F);
        vc.addVertex(pose, x1, y1, z1).setColor(col).setNormal(pose, 0, 1, 0).setLineWidth(2.0F);
    }

    private static void submitScaledCube(PoseStack poseStack, SubmitNodeCollector collector, BlockStateModel model, int tint) {
        RandomSource rand = RandomSource.create(19L);
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(rand, parts);
        QuadInstance qi = new QuadInstance();
        qi.setLightCoords(0x00F000F0);
        qi.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        qi.setColor(tint);
        collector.submitCustomGeometry(poseStack, Sheets.cutoutBlockSheet(), (pose, vc) -> {
            for (BlockStateModelPart part : parts) {
                for (Direction dir : Direction.values()) {
                    for (BakedQuad quad : part.getQuads(dir)) {
                        vc.putBakedQuad(pose, quad, qi);
                    }
                }
                for (BakedQuad quad : part.getQuads(null)) {
                    vc.putBakedQuad(pose, quad, qi);
                }
            }
        });
    }
}
