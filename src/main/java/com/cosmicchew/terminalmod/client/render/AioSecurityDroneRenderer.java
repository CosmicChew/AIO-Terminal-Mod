package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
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
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * Client-only 3D renderer ({@code Dist.CLIENT}) for {@link AioSecurityDroneEntity}.
 * Renders the armored titanium Security & Repair Scout Drone with gold antenna fin,
 * 4 animated quad-rotors, dynamic status visor (Cyan Patrol / Red Combat / Amber Repair),
 * and underside repair claw directly via {@code textures/entity/aio_security_drone.png}.
 */
public class AioSecurityDroneRenderer extends EntityRenderer<AioSecurityDroneEntity, AioSecurityDroneRenderer.DroneRenderState> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/entity/aio_security_drone.png");

    public static class DroneRenderState extends EntityRenderState {
        public float yRot = 0.0F;
        public float xRot = 0.0F;
        public int status = 0;
    }

    public AioSecurityDroneRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.30F;
    }

    @Override
    public DroneRenderState createRenderState() {
        return new DroneRenderState();
    }

    @Override
    protected AABB getBoundingBoxForCulling(AioSecurityDroneEntity entity) {
        return entity.getBoundingBox().inflate(0.6);
    }

    @Override
    public void extractRenderState(AioSecurityDroneEntity entity, DroneRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yRot = entity.getViewYRot(partialTick);
        state.xRot = entity.getViewXRot(partialTick);
        state.status = entity.getStatus();
    }

    @Override
    public void submit(DroneRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float age = state.ageInTicks;
        float bob = Mth.sin(age * 0.16F) * 0.05F;
        float rotorSpin = (age * 36.0F) % 360.0F;
        int light = state.lightCoords;
        int full = LightCoordsUtil.FULL_BRIGHT;

        int visorColor = switch (state.status) {
            case AioSecurityDroneEntity.STATUS_COMBAT -> ARGB.color(255, 239, 68, 68);
            case AioSecurityDroneEntity.STATUS_REPAIRING -> ARGB.color(255, 245, 158, 11);
            case AioSecurityDroneEntity.STATUS_LOW_BATTERY, AioSecurityDroneEntity.STATUS_DEPLETED -> ARGB.color(255, 160, 75, 45);
            default -> ARGB.color(255, 0, 229, 255);
        };

        poseStack.pushPose();
        poseStack.translate(0.0F, 0.32F + bob, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.yRot));
        poseStack.mulPose(Axis.XP.rotationDegrees(Mth.clamp(state.xRot * 0.35F, -20.0F, 20.0F)));

        // Armored Titanium Chassis, Antenna Fin, Rotor Struts & Repair Claw
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEXTURE), (pose, vc) -> {
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, 0.0F, 0.0F, 0.44F, 0.24F, 0.48F, 0xFFFFFFFF, light);
            // Gold top telemetry antenna fin
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, 0.18F, -0.06F, 0.06F, 0.14F, 0.14F, ARGB.color(255, 245, 185, 45), light);
            // 4 Rotor boom struts
            EntityMeshHelper.emitCenteredBox(pose, vc, -0.24F, 0.08F, -0.20F, 0.16F, 0.05F, 0.14F, ARGB.color(255, 95, 110, 130), light);
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.24F, 0.08F, -0.20F, 0.16F, 0.05F, 0.14F, ARGB.color(255, 95, 110, 130), light);
            EntityMeshHelper.emitCenteredBox(pose, vc, -0.24F, 0.08F, 0.20F, 0.16F, 0.05F, 0.14F, ARGB.color(255, 95, 110, 130), light);
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.24F, 0.08F, 0.20F, 0.16F, 0.05F, 0.14F, ARGB.color(255, 95, 110, 130), light);
            // Underside repair/stun emitter assembly
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, -0.16F, 0.04F, 0.14F, 0.10F, 0.16F, ARGB.color(255, 115, 130, 150), light);
        });

        // Emissive Optical Status Visor & Arc Emitter Lens
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(TEXTURE), (pose, vc) -> {
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, 0.02F, 0.25F, 0.30F, 0.11F, 0.06F, visorColor, full);
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, -0.21F, 0.08F, 0.07F, 0.05F, 0.07F, visorColor, full);
        });

        // 4 Animated Quad-Rotor Thrusters
        for (float[] rPos : new float[][]{{-0.30F, -0.26F}, {0.30F, -0.26F}, {-0.30F, 0.26F}, {0.30F, 0.26F}}) {
            poseStack.pushPose();
            poseStack.translate(rPos[0], 0.14F, rPos[1]);
            poseStack.mulPose(Axis.YP.rotationDegrees(rotorSpin));
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(TEXTURE), (pose, vc) -> {
                EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, 0.0F, 0.0F, 0.24F, 0.03F, 0.05F, ARGB.color(235, 56, 189, 248), full);
                EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, 0.0F, 0.0F, 0.05F, 0.03F, 0.24F, ARGB.color(235, 56, 189, 248), full);
            });
            poseStack.popPose();
        }

        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
