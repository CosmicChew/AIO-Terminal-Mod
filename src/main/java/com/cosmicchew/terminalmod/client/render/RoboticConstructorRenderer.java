package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.block.entity.RoboticConstructorBlockEntity;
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
 * Renders an animated articulated robotic assembly arm above the Robotic Constructor Workstation.
 */
public class RoboticConstructorRenderer implements BlockEntityRenderer<RoboticConstructorBlockEntity, RoboticConstructorRenderState> {

    public RoboticConstructorRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public RoboticConstructorRenderState createRenderState() {
        return new RoboticConstructorRenderState();
    }

    @Override
    public void extractRenderState(RoboticConstructorBlockEntity be, RoboticConstructorRenderState state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        state.crafting = be.isCrafting();
        state.progress = be.getProgress();
    }

    @Override
    public void submit(RoboticConstructorRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        long timeMs = System.currentTimeMillis();
        float swing = state.crafting ? Mth.sin(timeMs * 0.008F) * 28.0F : 0.0F;
        float dip = state.crafting ? Mth.cos(timeMs * 0.014F) * 14.0F : -12.0F;

        BlockStateModel armModel = Minecraft.getInstance().getModelManager()
                .getBlockStateModelSet().get(ModBlocks.TRANSFORMER_CASING.get().defaultBlockState());

        poseStack.pushPose();
        poseStack.translate(0.5, 1.02, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(swing));

        // Base shoulder pivot
        poseStack.pushPose();
        poseStack.scale(0.16F, 0.34F, 0.16F);
        poseStack.translate(-0.5F, 0.0F, -0.5F);
        submitScaledCube(poseStack, collector, armModel, ARGB.color(255, 70, 88, 110));
        poseStack.popPose();

        // Forearm + laser head
        poseStack.translate(0.0, 0.32, 0.0);
        poseStack.mulPose(Axis.XP.rotationDegrees(35.0F + dip));
        poseStack.pushPose();
        poseStack.scale(0.11F, 0.36F, 0.11F);
        poseStack.translate(-0.5F, 0.0F, -0.5F);
        submitScaledCube(poseStack, collector, armModel, ARGB.color(255, 0, 229, 255));
        poseStack.popPose();

        poseStack.popPose();
    }

    private static void submitScaledCube(PoseStack poseStack, SubmitNodeCollector collector, BlockStateModel model, int tint) {
        RandomSource rand = RandomSource.create(17L);
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(rand, parts);
        QuadInstance qi = new QuadInstance();
        qi.setLightCoords(0x00F000F0);
        qi.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        qi.setColor(tint);
        collector.submitCustomGeometry(poseStack, Sheets.cutoutBlockSheet(), (pose, vc) -> {
            for (BlockStateModelPart part : parts) {
                for (Direction d : Direction.values()) {
                    for (BakedQuad quad : part.getQuads(d)) {
                        vc.putBakedQuad(pose, quad, qi);
                    }
                }
            }
        });
    }
}
