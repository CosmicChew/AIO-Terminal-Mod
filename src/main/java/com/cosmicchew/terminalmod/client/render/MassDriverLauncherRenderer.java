package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.block.entity.MassDriverLauncherBlockEntity;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders the angled electromagnetic railgun dish aimed toward the linked Catcher Dish.
 */
public class MassDriverLauncherRenderer implements BlockEntityRenderer<MassDriverLauncherBlockEntity, MassDriverLauncherRenderer.LauncherRenderState> {

    public static class LauncherRenderState extends BlockEntityRenderState {
        public float aimYaw = 0.0F;
    }

    public MassDriverLauncherRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public LauncherRenderState createRenderState() { return new LauncherRenderState(); }

    @Override
    public void extractRenderState(MassDriverLauncherBlockEntity be, LauncherRenderState state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        BlockPos target = be.getLinkedCatcherPos();
        if (target != null) {
            double dx = target.getX() - be.getBlockPos().getX();
            double dz = target.getZ() - be.getBlockPos().getZ();
            state.aimYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        }
    }

    @Override
    public void submit(LauncherRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        BlockStateModel model = Minecraft.getInstance().getModelManager()
                .getBlockStateModelSet().get(ModBlocks.TRANSFORMER_CASING.get().defaultBlockState());

        poseStack.pushPose();
        poseStack.translate(0.5, 1.0, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.aimYaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(-42.0F));

        // Dual electromagnetic accelerator rails
        for (float offset : new float[]{-0.22F, 0.22F}) {
            poseStack.pushPose();
            poseStack.translate(offset, 0.0, 0.0);
            poseStack.scale(0.12F, 0.14F, 1.15F);
            poseStack.translate(-0.5F, 0.0F, -0.25F);
            submitScaledCube(poseStack, collector, model, ARGB.color(255, 0, 229, 255));
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    private static void submitScaledCube(PoseStack poseStack, SubmitNodeCollector collector, BlockStateModel model, int tint) {
        RandomSource rand = RandomSource.create(37L);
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
