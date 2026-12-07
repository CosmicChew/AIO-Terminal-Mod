package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.block.entity.AioSpaceElevatorControllerBlockEntity;
import com.cosmicchew.terminalmod.init.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders the Sky-Tether Beam extending from the central Superconducting Tether Core to Y = 384+,
 * the ascending AIO Orbital Cargo Shuttle during phase launches, and the permanent orbital ring after Phase 5.
 */
public class AioSpaceElevatorRenderer implements BlockEntityRenderer<AioSpaceElevatorControllerBlockEntity, AioSpaceElevatorRenderer.ElevatorRenderState> {

    public static class ElevatorRenderState extends BlockEntityRenderState {
        public boolean formed = false;
        public int phase = 1;
        public int launchTicks = 0;
        public BlockPos coreOffset = BlockPos.ZERO;
    }

    public AioSpaceElevatorRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public ElevatorRenderState createRenderState() { return new ElevatorRenderState(); }

    @Override
    public void extractRenderState(AioSpaceElevatorControllerBlockEntity be, ElevatorRenderState state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        state.formed = be.isFormed();
        state.phase = be.getCurrentPhase();
        state.launchTicks = be.getLaunchAnimTicks();
        state.coreOffset = be.getCorePos().subtract(be.getBlockPos());
    }

    @Override
    public void submit(ElevatorRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.formed) return;

        float cx = state.coreOffset.getX() + 0.5F;
        float cy = state.coreOffset.getY() + 9.0F;
        float cz = state.coreOffset.getZ() + 0.5F;
        float beamHeight = 320.0F;

        // 1. Towering Sky-Tether Energy Beam (Y = +9 up to Y = 384+)
        int beamCol = ARGB.color(175, 0, 229, 255);
        int coreCol = ARGB.color(230, 186, 230, 253);
        collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, vc) -> {
            float r = 0.28F;
            emitBeamFace(pose, vc, cx - r, cy, cz - r, cx + r, cy + beamHeight, cz - r, beamCol);
            emitBeamFace(pose, vc, cx + r, cy, cz - r, cx + r, cy + beamHeight, cz + r, coreCol);
            emitBeamFace(pose, vc, cx + r, cy, cz + r, cx - r, cy + beamHeight, cz + r, beamCol);
            emitBeamFace(pose, vc, cx - r, cy, cz + r, cx - r, cy + beamHeight, cz - r, coreCol);
        });

        BlockStateModel model = Minecraft.getInstance().getModelManager()
                .getBlockStateModelSet().get(ModBlocks.AIO_REINFORCED_TITANIUM_TRUSS.get().defaultBlockState());

        // 2. Ascending AIO Orbital Cargo Shuttle during phase launches
        if (state.launchTicks > 0) {
            float t = 1.0F - (state.launchTicks / (float) AioSpaceElevatorControllerBlockEntity.LAUNCH_ANIM_TICKS);
            float shuttleY = cy + (t * t) * 160.0F;
            poseStack.pushPose();
            poseStack.translate(cx, shuttleY, cz);
            poseStack.scale(1.6F, 3.2F, 1.6F);
            poseStack.translate(-0.5F, 0.0F, -0.5F);
            submitScaledCube(poseStack, collector, model, ARGB.color(255, 226, 232, 240));
            poseStack.popPose();
        }

        // 3. Permanent Glowing Orbital Station Ring at top of tether after Phase 5
        if (state.phase > 5) {
            float rot = (System.currentTimeMillis() % 18000L) * 0.02F;
            poseStack.pushPose();
            poseStack.translate(cx, cy + 120.0F, cz);
            poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(rot));
            for (int i = 0; i < 8; i++) {
                double ang = (Math.PI * 2.0 * i) / 8.0;
                float rx = (float) Math.cos(ang) * 12.0F;
                float rz = (float) Math.sin(ang) * 12.0F;
                poseStack.pushPose();
                poseStack.translate(rx, 0.0F, rz);
                poseStack.scale(3.0F, 1.5F, 3.0F);
                poseStack.translate(-0.5F, -0.5F, -0.5F);
                submitScaledCube(poseStack, collector, model, ARGB.color(255, 0, 229, 255));
                poseStack.popPose();
            }
            poseStack.popPose();
        }
    }

    private static void emitBeamFace(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer vc,
                                     float x0, float y0, float z0, float x1, float y1, float z1, int col) {
        vc.addVertex(pose, x0, y0, z0).setColor(col);
        vc.addVertex(pose, x1, y0, z1).setColor(col);
        vc.addVertex(pose, x1, y1, z1).setColor(col);
        vc.addVertex(pose, x0, y1, z0).setColor(col);
    }

    private static void submitScaledCube(PoseStack poseStack, SubmitNodeCollector collector, BlockStateModel model, int tint) {
        RandomSource rand = RandomSource.create(61L);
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
