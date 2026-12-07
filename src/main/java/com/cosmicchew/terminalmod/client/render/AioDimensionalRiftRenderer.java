package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.entity.AioDimensionalRiftEntity;
import com.cosmicchew.terminalmod.init.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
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
import java.util.Locale;

/**
 * Renders the glowing sci-fi dimensional portal doorway for {@link AioDimensionalRiftEntity}:
 * chamfered cyan hard-light frame pillars + header, dimension-tinted animated plasma curtain,
 * final 5-second aperture narrowing/flicker, and floating world-space countdown badge.
 */
public class AioDimensionalRiftRenderer extends EntityRenderer<AioDimensionalRiftEntity, AioDimensionalRiftRenderer.RiftRenderState> {

    public static class RiftRenderState extends EntityRenderState {
        public float yaw = 0.0F;
        public String targetDim = "minecraft:the_nether";
        public int remainingTicks = 600;
        public int totalTicks = 600;
    }

    public AioDimensionalRiftRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public RiftRenderState createRenderState() {
        return new RiftRenderState();
    }

    @Override
    public void extractRenderState(AioDimensionalRiftEntity entity, RiftRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yaw = entity.getYRot();
        state.targetDim = entity.getTargetDimension();
        state.remainingTicks = entity.getRemainingTicks();
        state.totalTicks = entity.getTotalTicks();
    }

    @Override
    public void submit(RiftRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int age = Math.max(0, state.totalTicks - state.remainingTicks);
        long ms = System.currentTimeMillis();

        // Smooth 10-tick open, final 5s (100-tick) aperture narrowing + flicker
        float widthScale = 1.0F;
        float heightScale = 1.0F;
        if (age < 10) {
            float s = Math.max(0.08F, age / 10.0F);
            widthScale = s;
            heightScale = s;
        } else if (state.remainingTicks <= 100) {
            float collapseFrac = Mth.clamp(state.remainingTicks / 100.0F, 0.08F, 1.0F);
            float flicker = 0.88F + 0.12F * Mth.sin(ms * 0.045F);
            widthScale = collapseFrac * flicker;
            heightScale = Mth.clamp(0.45F + 0.55F * collapseFrac, 0.12F, 1.0F);
        }

        int frameCol = ARGB.color(220, 0, 229, 255);
        int curtainAlpha = 145 + Math.round(45.0F * Mth.sin(ms * 0.01F));
        if (state.remainingTicks <= 100 && ((ms / 75L) % 2L == 0L)) {
            curtainAlpha = Math.max(70, curtainAlpha - 65);
        }
        int curtainCol = switch (state.targetDim) {
            case "minecraft:the_nether" -> ARGB.color(curtainAlpha, 255, 110, 45);
            case "minecraft:the_end" -> ARGB.color(curtainAlpha, 168, 85, 247);
            default -> ARGB.color(curtainAlpha, 56, 189, 248);
        };

        BlockStateModel model = Minecraft.getInstance().getModelManager()
                .getBlockStateModelSet().get(ModBlocks.TRANSFORMER_CASING.get().defaultBlockState());

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.yaw));
        poseStack.scale(widthScale, heightScale, 1.0F);

        submitBox(poseStack, collector, model, -0.74F, 0.0F, 0.0F, 0.16F, 2.75F, 0.18F, frameCol);
        submitBox(poseStack, collector, model, 0.74F, 0.0F, 0.0F, 0.16F, 2.75F, 0.18F, frameCol);
        submitBox(poseStack, collector, model, 0.0F, 2.66F, 0.0F, 1.66F, 0.18F, 0.22F, frameCol);
        submitBox(poseStack, collector, model, 0.0F, 0.0F, 0.0F, 1.66F, 0.08F, 0.22F, frameCol);
        submitBox(poseStack, collector, model, 0.0F, 0.08F, 0.0F, 1.32F, 2.58F, 0.06F, curtainCol);
        poseStack.popPose();

        // Floating world-space countdown timer badge above the doorway
        Minecraft mc = Minecraft.getInstance();
        float secs = Math.max(0.0F, state.remainingTicks / 20.0F);
        String timerText = String.format(Locale.US, "RIFT CLOSING: %.1fs", secs);
        int textColor;
        if (secs < 5.0F) {
            boolean flash = (ms / 150L) % 2L == 0L;
            textColor = flash ? 0xFFEF4444 : 0xFFFCA5A5;
        } else if (secs < 10.0F) {
            textColor = 0xFFF59E0B;
        } else {
            textColor = 0xFF00E5FF;
        }

        poseStack.pushPose();
        poseStack.translate(0.0, 3.1, 0.0);
        poseStack.mulPose(mc.gameRenderer.getMainCamera().rotation());
        poseStack.scale(0.024F, -0.024F, 0.024F);
        float tx = -mc.font.width(timerText) / 2.0F;
        var buf = mc.renderBuffers().bufferSource();
        mc.font.drawInBatch(
                timerText, tx, 0, textColor, false,
                poseStack.last().pose(), buf, Font.DisplayMode.SEE_THROUGH, 0xAA0A0E14, 0x00F000F0
        );
        buf.endBatch();
        poseStack.popPose();

        super.submit(state, poseStack, collector, camera);
    }

    private static void submitBox(PoseStack poseStack, SubmitNodeCollector collector, BlockStateModel model,
                                  float cx, float y0, float cz, float sx, float sy, float sz, int tint) {
        poseStack.pushPose();
        poseStack.translate(cx, y0, cz);
        poseStack.scale(sx, sy, sz);
        poseStack.translate(-0.5F, 0.0F, -0.5F);
        RandomSource rand = RandomSource.create(53L);
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(rand, parts);
        QuadInstance qi = new QuadInstance();
        qi.setLightCoords(0x00F000F0);
        qi.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        qi.setColor(tint);
        collector.submitCustomGeometry(poseStack, Sheets.translucentItemSheet(), (pose, vc) -> {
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
