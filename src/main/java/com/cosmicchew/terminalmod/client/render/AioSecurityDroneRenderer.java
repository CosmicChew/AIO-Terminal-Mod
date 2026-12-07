package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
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
import net.minecraft.client.renderer.entity.state.EntityRenderState;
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
 * Renders the sleek 3D Autonomous Sentry & Repair Micro-Drone with rotating rotors and status visor.
 */
public class AioSecurityDroneRenderer extends EntityRenderer<AioSecurityDroneEntity, AioSecurityDroneRenderer.DroneRenderState> {

    public static class DroneRenderState extends EntityRenderState {
        public float yRot = 0.0F;
        public int status = 0;
    }

    public AioSecurityDroneRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public DroneRenderState createRenderState() { return new DroneRenderState(); }

    @Override
    public void extractRenderState(AioSecurityDroneEntity entity, DroneRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yRot = entity.getYRot();
        state.status = entity.getStatus();
    }

    @Override
    public void submit(DroneRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        long ms = System.currentTimeMillis();
        float bob = Mth.sin(ms * 0.006F) * 0.05F;
        float rotorSpin = (ms % 1800L) * 0.8F;
        int visorColor = switch (state.status) {
            case AioSecurityDroneEntity.STATUS_COMBAT -> ARGB.color(255, 239, 68, 68);
            case AioSecurityDroneEntity.STATUS_REPAIRING -> ARGB.color(255, 245, 158, 11);
            default -> ARGB.color(255, 0, 229, 255);
        };

        BlockStateModel model = Minecraft.getInstance().getModelManager()
                .getBlockStateModelSet().get(ModBlocks.TRANSFORMER_CASING.get().defaultBlockState());

        poseStack.pushPose();
        poseStack.translate(0.0, 0.35 + bob, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.yRot));

        // Core Titanium Chassis
        submitCube(poseStack, collector, model, 0.0F, 0.0F, 0.0F, 0.44F, 0.24F, 0.48F, ARGB.color(255, 150, 165, 185));
        // Status Visor / Arc Emitter
        submitCube(poseStack, collector, model, 0.0F, 0.02F, 0.25F, 0.28F, 0.10F, 0.08F, visorColor);

        // 4 Quad-Rotor Thrusters
        for (float[] rPos : new float[][]{{-0.30F, -0.26F}, {0.30F, -0.26F}, {-0.30F, 0.26F}, {0.30F, 0.26F}}) {
            poseStack.pushPose();
            poseStack.translate(rPos[0], 0.14F, rPos[1]);
            poseStack.mulPose(Axis.YP.rotationDegrees(rotorSpin));
            submitCube(poseStack, collector, model, 0.0F, 0.0F, 0.0F, 0.24F, 0.03F, 0.05F, ARGB.color(255, 56, 189, 248));
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    private static void submitCube(PoseStack poseStack, SubmitNodeCollector collector, BlockStateModel model,
                                   float cx, float cy, float cz, float sx, float sy, float sz, int tint) {
        poseStack.pushPose();
        poseStack.translate(cx, cy, cz);
        poseStack.scale(sx, sy, sz);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        RandomSource rand = RandomSource.create(53L);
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
        poseStack.popPose();
    }
}
