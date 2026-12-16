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
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/**
 * Client-only 3D renderer ({@code Dist.CLIENT}) for {@link AioConstructorRobotEntity}.
 * Renders {@link ConstructorRobotModel} with {@code textures/entity/aio_constructor_robot.png}
 * and {@code RenderTypes.eyes} emissive blueprint dome &amp; LIDAR visor.
 */
public class AioConstructorRobotRenderer extends EntityRenderer<AioConstructorRobotEntity, AioConstructorRobotRenderState> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/entity/aio_constructor_robot.png");
    private static final Identifier EMISSIVE_TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/entity/aio_constructor_robot_emissive.png");

    private final ConstructorRobotModel model;

    public AioConstructorRobotRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.35F;
        this.model = new ConstructorRobotModel(context.bakeLayer(ConstructorRobotModel.LAYER_LOCATION));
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
        state.horizontalSpeed = (float) entity.getDeltaMovement().horizontalDistance();
        float time = (entity.tickCount + partialTick);
        boolean charging = entity.getStatus() == AioConstructorRobotEntity.STATUS_CHARGING;
        state.bobOffset = charging ? Mth.sin(time * 0.08F) * 0.025F : Mth.sin(time * 0.14F) * 0.06F;
        state.rotorSpin = time * (entity.isActiveWork() ? 38.0F : (charging ? 8.0F : 18.0F));
        state.active = entity.isActiveWork() || charging;
    }

    @Override
    public void submit(AioConstructorRobotRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int visorTint = state.active ? ARGB.color(255, 0, 240, 255) : ARGB.color(255, 45, 185, 225);

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - state.yRot));
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.45F, 0.0F);

        collector.submitModel(
                this.model,
                state,
                poseStack,
                RenderTypes.entityCutout(TEXTURE),
                state.lightCoords,
                OverlayTexture.NO_OVERLAY,
                0xFFFFFFFF,
                null,
                0,
                null
        );
        collector.submitModel(
                this.model,
                state,
                poseStack,
                RenderTypes.entityTranslucentEmissive(EMISSIVE_TEXTURE),
                LightCoordsUtil.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                visorTint,
                null,
                0,
                null
        );

        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
