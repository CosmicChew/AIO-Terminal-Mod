package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.AioDimensionalRiftEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

import java.util.Locale;

/**
 * Client-only 3D portal renderer ({@code Dist.CLIENT}) for {@link AioDimensionalRiftEntity}.
 * Renders two distinct custom-geometry layers directly via {@link SubmitNodeCollector}:
 * 1) A beveled 3D dark titanium/obsidian dimensional stargate frame (1.8m x 2.8m) with glowing
 *    fullbright cyan & violet energy conduits and corner power nodes.
 * 2) A double-sided, fullbright, translucent swirling cyan-and-magenta dimensional vortex window
 *    with counter-rotating parallax plasma layers, smooth open/close scaling, and zero backface culling.
 */
public class AioDimensionalRiftRenderer extends EntityRenderer<AioDimensionalRiftEntity, AioDimensionalRiftRenderer.RiftRenderState> {
    private static final Identifier FRAME_TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/entity/dimensional_rift_frame.png");
    private static final Identifier VORTEX_TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/entity/dimensional_rift_vortex.png");

    public static class RiftRenderState extends EntityRenderState {
        public float yaw = 0.0F;
        public String targetDim = "minecraft:the_nether";
        public int remainingTicks = 600;
        public int totalTicks = 600;
    }

    public AioDimensionalRiftRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public RiftRenderState createRenderState() {
        return new RiftRenderState();
    }

    @Override
    protected AABB getBoundingBoxForCulling(AioDimensionalRiftEntity entity) {
        // Prevent premature frustum culling when the 1.8m x 2.8m doorway sits near screen edges
        return entity.getBoundingBox().inflate(1.6, 1.0, 1.6);
    }

    @Override
    public void extractRenderState(AioDimensionalRiftEntity entity, RiftRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yaw = entity.getPortalYaw();
        state.targetDim = entity.getTargetDimension();
        state.remainingTicks = entity.getRemainingTicks();
        state.totalTicks = entity.getTotalTicks();
    }

    @Override
    public void submit(RiftRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float age = state.ageInTicks;
        int elapsedTicks = Math.max(0, state.totalTicks - state.remainingTicks);

        // Smooth 10-tick opening expansion and final 5-second aperture narrowing/flicker
        float widthScale = 1.0F;
        float heightScale = 1.0F;
        if (elapsedTicks < 10) {
            float t = Mth.clamp((elapsedTicks + (age % 1.0F)) / 10.0F, 0.12F, 1.0F);
            widthScale = t;
            heightScale = 0.35F + 0.65F * t;
        } else if (state.remainingTicks <= 100) {
            float collapseFrac = Mth.clamp(state.remainingTicks / 100.0F, 0.10F, 1.0F);
            float flicker = 0.88F + 0.12F * Mth.sin(age * 0.9F);
            widthScale = collapseFrac * flicker;
            heightScale = Mth.clamp(0.45F + 0.55F * collapseFrac, 0.15F, 1.0F);
        }

        // Dimension-accented luminous tint (always vivid, high-contrast, never washed out)
        int primaryVortexTint;
        int secondaryVortexTint;
        int nodeGlowTint;
        switch (state.targetDim) {
            case "minecraft:the_nether" -> {
                primaryVortexTint = ARGB.color(230, 255, 165, 190);
                secondaryVortexTint = ARGB.color(170, 255, 120, 75);
                nodeGlowTint = ARGB.color(235, 255, 140, 90);
            }
            case "minecraft:the_end" -> {
                primaryVortexTint = ARGB.color(235, 210, 155, 255);
                secondaryVortexTint = ARGB.color(175, 110, 240, 255);
                nodeGlowTint = ARGB.color(240, 216, 110, 255);
            }
            default -> {
                primaryVortexTint = ARGB.color(235, 150, 245, 255);
                secondaryVortexTint = ARGB.color(175, 235, 130, 255);
                nodeGlowTint = ARGB.color(240, 0, 235, 255);
            }
        }

        if (state.remainingTicks <= 100 && ((int) (age * 0.65F) & 1) == 0) {
            primaryVortexTint = ARGB.color(155, ARGB.red(primaryVortexTint), ARGB.green(primaryVortexTint), ARGB.blue(primaryVortexTint));
        }

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.yaw));
        poseStack.scale(widthScale, heightScale, 1.0F);

        // --- LAYER 1: 3D Extruded Outer Dimensional Frame (beveled titanium/obsidian + energy conduits) ---
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(FRAME_TEXTURE), (pose, vc) -> {
            int full = LightCoordsUtil.FULL_BRIGHT;
            int solidWhite = 0xFFFFFFFF;
            // Left vertical pillar (x: -0.90..-0.72, y: 0.00..2.76, z: -0.11..0.11)
            emitSolidBox(pose, vc, -0.90F, 0.00F, -0.11F, -0.72F, 2.76F, 0.11F, solidWhite, full);
            // Right vertical pillar (x: 0.72..0.90, y: 0.00..2.76, z: -0.11..0.11)
            emitSolidBox(pose, vc, 0.72F, 0.00F, -0.11F, 0.90F, 2.76F, 0.11F, solidWhite, full);
            // Top arch header beam (x: -0.96..0.96, y: 2.62..2.84, z: -0.13..0.13)
            emitSolidBox(pose, vc, -0.96F, 2.62F, -0.13F, 0.96F, 2.84F, 0.13F, solidWhite, full);
            // Bottom emitter threshold sill (x: -0.96..0.96, y: 0.00..0.14, z: -0.13..0.13)
            emitSolidBox(pose, vc, -0.96F, 0.00F, -0.13F, 0.96F, 0.14F, 0.13F, solidWhite, full);
        });

        // Glowing corner energy nodes & inner cyan/violet trim rails
        final int nodeCol = nodeGlowTint;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(FRAME_TEXTURE), (pose, vc) -> {
            int full = LightCoordsUtil.FULL_BRIGHT;
            // 4 corner emitter nodes
            emitSolidBox(pose, vc, -0.98F, 2.60F, -0.15F, -0.70F, 2.86F, 0.15F, nodeCol, full);
            emitSolidBox(pose, vc, 0.70F, 2.60F, -0.15F, 0.98F, 2.86F, 0.15F, nodeCol, full);
            emitSolidBox(pose, vc, -0.98F, 0.00F, -0.15F, -0.70F, 0.22F, 0.15F, nodeCol, full);
            emitSolidBox(pose, vc, 0.70F, 0.00F, -0.15F, 0.98F, 0.22F, 0.15F, nodeCol, full);
        });

        // --- LAYER 2: Double-Sided Swirling Dimensional Portal Window (2 counter-rotating parallax layers) ---
        final int c1 = primaryVortexTint;
        final int c2 = secondaryVortexTint;
        final float angle1 = age * 0.055F;
        final float angle2 = -age * 0.085F;
        final float pulseScale = 0.96F + 0.04F * Mth.sin(age * 0.18F);

        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(VORTEX_TEXTURE), (pose, vc) -> {
            // Core plasma window (double-sided at z = 0)
            emitDoubleSidedRotatedPortalQuad(pose, vc, -0.74F, 0.13F, 0.74F, 2.63F, 0.00F, angle1, pulseScale, c1);
            // Counter-swirling outer parallax depth shimmer (front & back offset planes)
            emitDoubleSidedRotatedPortalQuad(pose, vc, -0.72F, 0.15F, 0.72F, 2.61F, 0.032F, angle2, 1.0F / pulseScale, c2);
            emitDoubleSidedRotatedPortalQuad(pose, vc, -0.72F, 0.15F, 0.72F, 2.61F, -0.032F, angle2 + 1.57F, 1.0F / pulseScale, c2);
        });

        poseStack.popPose();

        // --- LAYER 3: Floating World-Space Countdown Timer Badge ---
        Minecraft mc = Minecraft.getInstance();
        float secs = Math.max(0.0F, state.remainingTicks / 20.0F);
        String timerText = String.format(Locale.US, "RIFT CLOSING: %.1fs", secs);
        int textColor;
        if (secs < 5.0F) {
            boolean flash = ((int) (age * 0.4F) & 1) == 0;
            textColor = flash ? 0xFFEF4444 : 0xFFFCA5A5;
        } else if (secs < 10.0F) {
            textColor = 0xFFF59E0B;
        } else {
            textColor = 0xFF00E5FF;
        }

        poseStack.pushPose();
        poseStack.translate(0.0F, 3.12F, 0.0F);
        poseStack.mulPose(camera.orientation);
        poseStack.scale(0.024F, -0.024F, 0.024F);
        float tx = -mc.font.width(timerText) / 2.0F;
        collector.submitText(
                poseStack, tx, 0.0F,
                Component.literal(timerText).getVisualOrderText(),
                false, Font.DisplayMode.SEE_THROUGH,
                LightCoordsUtil.FULL_BRIGHT, textColor, 0xAA0A0E14, 0
        );
        poseStack.popPose();

        super.submit(state, poseStack, collector, camera);
    }

    /**
     * Emits a double-sided vertical portal window quad with smoothly rotating UV coordinates around (0.5, 0.5)
     * so the swirling cyan/magenta plasma vortex animates seamlessly from both front and back.
     */
    private static void emitDoubleSidedRotatedPortalQuad(
            PoseStack.Pose pose, VertexConsumer vc,
            float x0, float y0, float x1, float y1, float z,
            float uvAngleRad, float uvZoom, int color
    ) {
        float cos = Mth.cos(uvAngleRad) * 0.5F * uvZoom;
        float sin = Mth.sin(uvAngleRad) * 0.5F * uvZoom;

        float uBL = 0.5F + (-cos - (-sin));
        float vBL = 0.5F + (-sin + (-cos));
        float uBR = 0.5F + (cos - (-sin));
        float vBR = 0.5F + (sin + (-cos));
        float uTR = 0.5F + (cos - sin);
        float vTR = 0.5F + (sin + cos);
        float uTL = 0.5F + (-cos - sin);
        float vTL = 0.5F + (-sin + cos);

        int full = LightCoordsUtil.FULL_BRIGHT;
        // Front face (+Z)
        vc.addVertex(pose, x0, y0, z).setColor(color).setUv(uBL, vBL).setOverlay(OverlayTexture.NO_OVERLAY).setLight(full).setNormal(pose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(pose, x1, y0, z).setColor(color).setUv(uBR, vBR).setOverlay(OverlayTexture.NO_OVERLAY).setLight(full).setNormal(pose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(pose, x1, y1, z).setColor(color).setUv(uTR, vTR).setOverlay(OverlayTexture.NO_OVERLAY).setLight(full).setNormal(pose, 0.0F, 0.0F, 1.0F);
        vc.addVertex(pose, x0, y1, z).setColor(color).setUv(uTL, vTL).setOverlay(OverlayTexture.NO_OVERLAY).setLight(full).setNormal(pose, 0.0F, 0.0F, 1.0F);

        // Mirrored back face (-Z) so the portal is always brightly visible from behind
        vc.addVertex(pose, x0, y1, z).setColor(color).setUv(uTL, vTL).setOverlay(OverlayTexture.NO_OVERLAY).setLight(full).setNormal(pose, 0.0F, 0.0F, -1.0F);
        vc.addVertex(pose, x1, y1, z).setColor(color).setUv(uTR, vTR).setOverlay(OverlayTexture.NO_OVERLAY).setLight(full).setNormal(pose, 0.0F, 0.0F, -1.0F);
        vc.addVertex(pose, x1, y0, z).setColor(color).setUv(uBR, vBR).setOverlay(OverlayTexture.NO_OVERLAY).setLight(full).setNormal(pose, 0.0F, 0.0F, -1.0F);
        vc.addVertex(pose, x0, y0, z).setColor(color).setUv(uBL, vBL).setOverlay(OverlayTexture.NO_OVERLAY).setLight(full).setNormal(pose, 0.0F, 0.0F, -1.0F);
    }

    /**
     * Emits a 6-faced 3D axis-aligned box with clean UVs and outward normals.
     */
    private static void emitSolidBox(
            PoseStack.Pose pose, VertexConsumer vc,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            int col, int light
    ) {
        // Front (+Z)
        emitQuad(pose, vc, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1, col, light);
        // Back (-Z)
        emitQuad(pose, vc, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1, col, light);
        // Left (-X)
        emitQuad(pose, vc, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0, col, light);
        // Right (+X)
        emitQuad(pose, vc, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0, col, light);
        // Top (+Y)
        emitQuad(pose, vc, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 0, col, light);
        // Bottom (-Y)
        emitQuad(pose, vc, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0, col, light);
    }

    private static void emitQuad(
            PoseStack.Pose pose, VertexConsumer vc,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float nx, float ny, float nz,
            int col, int light
    ) {
        vc.addVertex(pose, x0, y0, z0).setColor(col).setUv(0.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(col).setUv(1.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(col).setUv(1.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(col).setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
