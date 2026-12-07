package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.entity.CargoPodEntity;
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
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders the flying 3D Titanium Cargo Pod capsule with glowing cyan stabilizer fins.
 */
public class CargoPodRenderer extends EntityRenderer<CargoPodEntity, CargoPodRenderer.PodRenderState> {

    public static class PodRenderState extends EntityRenderState {
        public float yaw = 0.0F;
        public float pitch = 0.0F;
    }

    public CargoPodRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public PodRenderState createRenderState() {
        return new PodRenderState();
    }

    @Override
    public void extractRenderState(CargoPodEntity entity, PodRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yaw = entity.getPodYaw();
        state.pitch = entity.getPodPitch();
    }

    @Override
    public void submit(PodRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        BlockStateModel model = Minecraft.getInstance().getModelManager()
                .getBlockStateModelSet().get(ModBlocks.TRANSFORMER_CASING.get().defaultBlockState());

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(-state.pitch));

        // Titanium Capsule Hull
        poseStack.pushPose();
        poseStack.scale(0.55F, 0.55F, 1.05F);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        submitScaledCube(poseStack, collector, model, ARGB.color(255, 200, 215, 230));
        poseStack.popPose();

        // Cyan Electromagnetic Tail Ring
        poseStack.pushPose();
        poseStack.translate(0.0, 0.0, -0.45);
        poseStack.scale(0.68F, 0.68F, 0.16F);
        poseStack.translate(-0.5F, -0.5F, -0.5F);
        submitScaledCube(poseStack, collector, model, ARGB.color(255, 0, 229, 255));
        poseStack.popPose();

        poseStack.popPose();
    }

    private static void submitScaledCube(PoseStack poseStack, SubmitNodeCollector collector, BlockStateModel model, int tint) {
        RandomSource rand = RandomSource.create(31L);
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
