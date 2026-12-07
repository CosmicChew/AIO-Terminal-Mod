package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.block.entity.MassDriverCatcherBlockEntity;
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
 * Renders the Mass Driver Catcher Dish's hydraulic shock-absorber arms (which compress on pod landing).
 */
public class MassDriverCatcherRenderer implements BlockEntityRenderer<MassDriverCatcherBlockEntity, MassDriverCatcherRenderer.CatcherRenderState> {

    public static class CatcherRenderState extends BlockEntityRenderState {
        public long ageSinceCatch = 100L;
    }

    public MassDriverCatcherRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public CatcherRenderState createRenderState() { return new CatcherRenderState(); }

    @Override
    public void extractRenderState(MassDriverCatcherBlockEntity be, CatcherRenderState state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        long now = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        state.ageSinceCatch = be.getLastCatchGameTime() > 0 ? Math.max(0L, now - be.getLastCatchGameTime()) : 100L;
    }

    @Override
    public void submit(CatcherRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float compress = state.ageSinceCatch < 16 ? (1.0F - state.ageSinceCatch / 16.0F) * 0.18F : 0.0F;
        BlockStateModel model = Minecraft.getInstance().getModelManager()
                .getBlockStateModelSet().get(ModBlocks.TRANSFORMER_CASING.get().defaultBlockState());

        for (float[] offset : new float[][]{{-0.35F, -0.35F}, {0.35F, -0.35F}, {-0.35F, 0.35F}, {0.35F, 0.35F}}) {
            poseStack.pushPose();
            poseStack.translate(0.5 + offset[0], 0.95 - compress, 0.5 + offset[1]);
            poseStack.scale(0.14F, 0.38F - compress, 0.14F);
            poseStack.translate(-0.5F, 0.0F, -0.5F);
            submitScaledCube(poseStack, collector, model, ARGB.color(255, 245, 158, 11));
            poseStack.popPose();
        }
    }

    private static void submitScaledCube(PoseStack poseStack, SubmitNodeCollector collector, BlockStateModel model, int tint) {
        RandomSource rand = RandomSource.create(41L);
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
