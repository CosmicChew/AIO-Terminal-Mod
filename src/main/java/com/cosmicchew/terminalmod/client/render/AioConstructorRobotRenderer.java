package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * Client-only 3D renderer ({@code Dist.CLIENT}) for {@link AioConstructorRobotEntity}.
 * Renders a titanium quadcopter chassis, 4 rotor struts + animated spinning cyan brushless rotors,
 * fullbright cyan LIDAR sensor visor, and underside micro-hydraulic gripper directly via
 * entity {@code RenderTypes} and {@code textures/entity/aio_constructor_robot.png}.
 */
public class AioConstructorRobotRenderer extends EntityRenderer<AioConstructorRobotEntity, AioConstructorRobotRenderState> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/entity/aio_constructor_robot.png");

    public AioConstructorRobotRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.35F;
    }

    @Override
    public AioConstructorRobotRenderState createRenderState() {
        return new AioConstructorRobotRenderState();
    }

    @Override
    protected AABB getBoundingBoxForCulling(AioConstructorRobotEntity entity) {
        return entity.getBoundingBox().inflate(0.6);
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
        int light = state.lightCoords;
        int full = LightCoordsUtil.FULL_BRIGHT;
        int visorTint = state.active ? ARGB.color(255, 0, 240, 255) : ARGB.color(255, 45, 185, 225);

        poseStack.pushPose();
        poseStack.translate(0.0F, 0.35F + state.bobOffset, 0.0F);
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.yRot));

        // Solid titanium hull, rotor arms, and underside micro-hydraulic gripper
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEXTURE), (pose, vc) -> {
            // Central Titanium Drone Chassis
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, 0.0F, 0.0F, 0.44F, 0.26F, 0.48F, 0xFFFFFFFF, light);
            // Top sensor dome + amber beacon collar
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, 0.15F, 0.0F, 0.26F, 0.08F, 0.28F, ARGB.color(255, 220, 232, 245), light);
            // Diagonal/corner rotor struts
            EntityMeshHelper.emitCenteredBox(pose, vc, -0.22F, 0.09F, -0.22F, 0.16F, 0.06F, 0.16F, ARGB.color(255, 110, 125, 145), light);
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.22F, 0.09F, -0.22F, 0.16F, 0.06F, 0.16F, ARGB.color(255, 110, 125, 145), light);
            EntityMeshHelper.emitCenteredBox(pose, vc, -0.22F, 0.09F, 0.22F, 0.16F, 0.06F, 0.16F, ARGB.color(255, 110, 125, 145), light);
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.22F, 0.09F, 0.22F, 0.16F, 0.06F, 0.16F, ARGB.color(255, 110, 125, 145), light);
            // Underside Micro-Hydraulic Gripper
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, -0.18F, 0.0F, 0.18F, 0.14F, 0.18F, ARGB.color(255, 115, 130, 150), light);
            EntityMeshHelper.emitCenteredBox(pose, vc, -0.09F, -0.28F, 0.0F, 0.05F, 0.12F, 0.06F, ARGB.color(255, 180, 195, 210), light);
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.09F, -0.28F, 0.0F, 0.05F, 0.12F, 0.06F, ARGB.color(255, 180, 195, 210), light);
        });

        // Emissive front LIDAR visor & side status LEDs
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(TEXTURE), (pose, vc) -> {
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, 0.02F, 0.245F, 0.32F, 0.10F, 0.05F, visorTint, full);
            EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, -0.24F, 0.0F, 0.08F, 0.06F, 0.08F, ARGB.color(220, 0, 229, 255), full);
        });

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
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(TEXTURE), (pose, vc) -> {
                EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, 0.0F, 0.0F, 0.26F, 0.03F, 0.05F, ARGB.color(235, 0, 229, 255), full);
                EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, 0.0F, 0.0F, 0.05F, 0.03F, 0.26F, ARGB.color(235, 0, 229, 255), full);
            });
            poseStack.popPose();
        }

        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
