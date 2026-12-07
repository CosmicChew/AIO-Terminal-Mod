package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity;
import com.cosmicchew.terminalmod.init.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders {@link AioConstructorRobotEntity} with a titanium chassis, 4 animated spinning
 * thruster rotors, glowing cyan LIDAR sensor visor, and underside gripper assembly.
 */
public class AioConstructorRobotRenderer extends EntityRenderer<AioConstructorRobotEntity, AioConstructorRobotRenderState> {

    public AioConstructorRobotRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.35F;
    }

    @Override
    public AioConstructorRobotRenderState createRenderState() {
        return new AioConstructorRobotRenderState();
    }

    @Override
    public void extractRenderState(AioConstructorRobotEntity entity, AioConstructorRobotRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yRot = entity.getYRot();
        float time = (entity.tickCount + partialTick);
        boolean charging = entity.getStatus() == AioConstructorRobotEntity.STATUS_CHARGING;
        state.bobOffset = charging ? Mth.sin(time * 0.08F) * 0.025F : Mth.sin(time * 0.14F) * 0.06F;
        state.rotorSpin = time * (entity.isActiveWork() ? 38.0F : (charging ? 8.0F : 18.0F));
        state.active = entity.isActiveWork() || charging;
    }

    @Override
    public void submit(AioConstructorRobotRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        BlockStateModel chassisModel = Minecraft.getInstance().getModelManager()
                .getBlockStateModelSet().get(ModBlocks.TRANSFORMER_CASING.get().defaultBlockState());

        poseStack.pushPose();
        poseStack.translate(0.0, 0.35 + state.bobOffset, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.yRot));

        // Central Titanium Drone Chassis
        drawBox(poseStack, collector, chassisModel, 0.0F, 0.0F, 0.0F, 0.44F, 0.26F, 0.48F, ARGB.color(255, 195, 210, 225));

        // Glowing Cyan LIDAR Sensor Visor (front)
        int visorTint = state.active ? ARGB.color(255, 0, 240, 255) : ARGB.color(255, 40, 175, 220);
        drawBox(poseStack, collector, chassisModel, 0.0F, 0.02F, 0.24F, 0.30F, 0.10F, 0.06F, visorTint);

        // Underside Micro-Hydraulic Gripper
        drawBox(poseStack, collector, chassisModel, 0.0F, -0.18F, 0.0F, 0.16F, 0.14F, 0.16F, ARGB.color(255, 95, 110, 130));

        // 4 Animated Brushless Thruster Rotors at corners
        float[][] corners = {
                {-0.28F, 0.15F, -0.28F},
                { 0.28F, 0.15F, -0.28F},
                {-0.28F, 0.15F,  0.28F},
                { 0.28F, 0.15F,  0.28F}
        };
        for (float[] c : corners) {
            poseStack.pushPose();
            poseStack.translate(c[0], c[1], c[2]);
            poseStack.mulPose(Axis.YP.rotationDegrees(state.rotorSpin));
            drawBox(poseStack, collector, chassisModel, 0.0F, 0.0F, 0.0F, 0.24F, 0.03F, 0.05F, ARGB.color(255, 0, 229, 255));
            drawBox(poseStack, collector, chassisModel, 0.0F, 0.0F, 0.0F, 0.05F, 0.03F, 0.24F, ARGB.color(255, 0, 229, 255));
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    private static void drawBox(PoseStack poseStack, SubmitNodeCollector collector, BlockStateModel model,
                                float cx, float cy, float cz, float sx, float sy, float sz, int tint) {
        poseStack.pushPose();
        poseStack.translate(cx, cy, cz);
        poseStack.scale(sx, sy, sz);
        poseStack.translate(-0.5F, -0.5F, -0.5F);

        RandomSource rand = RandomSource.create(7L);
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
        poseStack.popPose();
    }
}
