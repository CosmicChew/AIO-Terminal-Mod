package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.block.entity.IonosphericLightningSpireBlockEntity;
import com.cosmicchew.terminalmod.init.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
 * Renders the tall conductive Ionospheric Lightning Spire mast and animated blue-violet
 * corona discharge arcs during thunderstorms.
 */
public class IonosphericLightningSpireRenderer implements BlockEntityRenderer<IonosphericLightningSpireBlockEntity, IonosphericLightningSpireRenderer.SpireRenderState> {

    public static class SpireRenderState extends BlockEntityRenderState {
        public boolean thundering = false;
        public boolean raining = false;
    }

    public IonosphericLightningSpireRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public SpireRenderState createRenderState() { return new SpireRenderState(); }

    @Override
    public void extractRenderState(IonosphericLightningSpireBlockEntity be, SpireRenderState state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        if (be.getLevel() != null) {
            state.thundering = be.getLevel().isThundering();
            state.raining = be.getLevel().isRaining();
        }
    }

    @Override
    public void submit(SpireRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        BlockStateModel model = Minecraft.getInstance().getModelManager()
                .getBlockStateModelSet().get(ModBlocks.TRANSFORMER_CASING.get().defaultBlockState());

        // Conductive titanium mast (up to y + 2.8)
        poseStack.pushPose();
        poseStack.translate(0.5, 0.9, 0.5);
        poseStack.scale(0.18F, 1.9F, 0.18F);
        poseStack.translate(-0.5F, 0.0F, -0.5F);
        submitScaledCube(poseStack, collector, model, ARGB.color(255, 165, 190, 215));
        poseStack.popPose();

        // Copper induction rings along mast
        for (float ry : new float[]{1.35F, 1.95F, 2.55F}) {
            poseStack.pushPose();
            poseStack.translate(0.5, ry, 0.5);
            poseStack.scale(0.34F, 0.10F, 0.34F);
            poseStack.translate(-0.5F, 0.0F, -0.5F);
            submitScaledCube(poseStack, collector, model, ARGB.color(255, 217, 119, 6));
            poseStack.popPose();
        }

        // Blue-violet corona discharge arcs shooting upward during thunderstorms
        if (state.thundering || state.raining) {
            long ms = System.currentTimeMillis();
            int arcCount = state.thundering ? 4 : 1;
            int col = state.thundering ? ARGB.color(235, 139, 92, 246) : ARGB.color(150, 56, 189, 248);
            collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, vc) -> {
                for (int a = 0; a < arcCount; a++) {
                    double angle = (ms * 0.004) + a * (Math.PI * 2.0 / arcCount);
                    float x0 = 0.5F, y0 = 2.8F, z0 = 0.5F;
                    for (int seg = 1; seg <= 5; seg++) {
                        float t = seg / 5.0F;
                        float jitter = Mth.sin((ms * 0.02F) + seg * 1.9F + a) * 0.16F * t;
                        float x1 = 0.5F + (float) Math.cos(angle) * 0.45F * t + jitter;
                        float y1 = 2.8F + t * (state.thundering ? 2.6F : 1.1F);
                        float z1 = 0.5F + (float) Math.sin(angle) * 0.45F * t - jitter;
                        emitLine(pose, vc, x0, y0, z0, x1, y1, z1, col);
                        x0 = x1; y0 = y1; z0 = z1;
                    }
                }
            });
        }
    }

    private static void emitLine(PoseStack.Pose pose, VertexConsumer vc,
                                 float x0, float y0, float z0, float x1, float y1, float z1, int col) {
        vc.addVertex(pose, x0, y0, z0).setColor(col).setNormal(pose, 0, 1, 0).setLineWidth(2.5F);
        vc.addVertex(pose, x1, y1, z1).setColor(col).setNormal(pose, 0, 1, 0).setLineWidth(2.5F);
    }

    private static void submitScaledCube(PoseStack poseStack, SubmitNodeCollector collector, BlockStateModel model, int tint) {
        RandomSource rand = RandomSource.create(43L);
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(rand, parts);
        QuadInstance qi = new QuadInstance();
        qi.setLightCoords(0x00F000F0);
        qi.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        qi.setColor(tint);
        collector.submitCustomGeometry(poseStack, Sheets.cutoutBlockSheet(), (pose, vc) -> {
            for (BlockStateModelPart part : parts) {
                for (Direction dir : Direction.values()) {
                    for (BakedQuad quad : part.getQuads(dir)) vc.putBakedQuad(pose, quad, qi);
                }
                for (BakedQuad quad : part.getQuads(null)) vc.putBakedQuad(pose, quad, qi);
            }
        });
    }
}
