package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.block.entity.DirectionalCoreDrillBlockEntity;
import com.cosmicchew.terminalmod.init.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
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
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders the spinning titanium core drill shaft on the Directional Core Drill Rig.
 */
public class DirectionalCoreDrillRenderer implements BlockEntityRenderer<DirectionalCoreDrillBlockEntity, DirectionalCoreDrillRenderer.DrillRenderState> {

    public static class DrillRenderState extends BlockEntityRenderState {
        public boolean active = false;
    }

    public DirectionalCoreDrillRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public DrillRenderState createRenderState() {
        return new DrillRenderState();
    }

    @Override
    public void extractRenderState(DirectionalCoreDrillBlockEntity be, DrillRenderState state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        state.active = be.isActive();
    }

    @Override
    public void submit(DrillRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float spin = state.active ? (System.currentTimeMillis() % 3600L) * 0.45F : 0.0F;
        BlockStateModel shaftModel = Minecraft.getInstance().getModelManager()
                .getBlockStateModelSet().get(ModBlocks.TRANSFORMER_CASING.get().defaultBlockState());

        poseStack.pushPose();
        poseStack.translate(0.5, 0.98, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(spin));
        poseStack.scale(0.24F, 0.42F, 0.24F);
        poseStack.translate(-0.5F, 0.0F, -0.5F);
        submitScaledCube(poseStack, collector, shaftModel, state.active ? ARGB.color(255, 0, 229, 255) : ARGB.color(255, 130, 145, 165));
        poseStack.popPose();
    }

    private static void submitScaledCube(PoseStack poseStack, SubmitNodeCollector collector, BlockStateModel model, int tint) {
        RandomSource rand = RandomSource.create(23L);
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
