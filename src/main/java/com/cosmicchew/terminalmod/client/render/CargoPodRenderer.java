package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.CargoPodEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;

/**
 * Client-only 3D renderer ({@code Dist.CLIENT}) for {@link CargoPodEntity}.
 * Renders a titanium ballistic capsule hull, nosecone, stabilizer fins, and glowing
 * cyan electromagnetic tail thruster ring via {@code textures/entity/cargo_pod.png}.
 */
public class CargoPodRenderer extends EntityRenderer<CargoPodEntity, CargoPodRenderer.PodRenderState> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/entity/cargo_pod.png");

    public static class PodRenderState extends EntityRenderState {
        public float yaw = 0.0F;
        public float pitch = 0.0F;
    }

    public CargoPodRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.25F;
    }

    @Override
    public PodRenderState createRenderState() {
        return new PodRenderState();
    }

    @Override
    protected AABB getBoundingBoxForCulling(CargoPodEntity entity) {
        return entity.getBoundingBox().inflate(0.8);
    }

    @Override
    public void extractRenderState(CargoPodEntity entity, PodRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yaw = entity.getPodYaw();
        state.pitch = entity.getPodPitch();
    }

    @Override
    public void submit(PodRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = state.lightCoords;
        int full = LightCoordsUtil.FULL_BRIGHT;

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(-state.pitch));

        // Armored Titanium Ballistic Hull, Nosecone & 4 Stabilizer Fins
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEXTURE), (pose, vc) -> {
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, 0.0F, 0.0F, 0.54F, 0.54F, 0.96F, 0xFFFFFFFF, light);
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, 0.0F, 0.56F, 0.36F, 0.36F, 0.24F, ARGB.color(255, 225, 235, 248), light);
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, 0.34F, -0.30F, 0.06F, 0.20F, 0.32F, ARGB.color(255, 130, 145, 165), light);
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, -0.34F, -0.30F, 0.06F, 0.20F, 0.32F, ARGB.color(255, 130, 145, 165), light);
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.34F, 0.0F, -0.30F, 0.20F, 0.06F, 0.32F, ARGB.color(255, 130, 145, 165), light);
            EntityMeshHelper.emitCenteredBox(pose, vc, -0.34F, 0.0F, -0.30F, 0.20F, 0.06F, 0.32F, ARGB.color(255, 130, 145, 165), light);
        });

        // Glowing Cyan Electromagnetic Tail Ring & Engine Plume Core
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(TEXTURE), (pose, vc) -> {
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, 0.0F, -0.46F, 0.66F, 0.66F, 0.16F, ARGB.color(240, 0, 229, 255), full);
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, 0.0F, -0.58F, 0.30F, 0.30F, 0.12F, ARGB.color(230, 150, 250, 255), full);
        });

        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
