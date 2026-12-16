package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;

/**
 * Client-only 3D renderer ({@code Dist.CLIENT}) for {@link AioSecurityDroneEntity}.
 * Selects between {@link SecurityDroneModel}, {@link RepairDroneModel}, and {@link ScoutDroneModel}
 * based on the drone's active mode/role, with dedicated {@code textures/entity/*.png} + {@code RenderTypes.eyes} emissives.
 */
public class AioSecurityDroneRenderer extends EntityRenderer<AioSecurityDroneEntity, AioSecurityDroneRenderer.DroneRenderState> {
    private static final Identifier SECURITY_TEX =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/entity/aio_security_drone.png");
    private static final Identifier SECURITY_EMI =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/entity/aio_security_drone_emissive.png");
    private static final Identifier REPAIR_TEX =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/entity/aio_repair_drone.png");
    private static final Identifier REPAIR_EMI =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/entity/aio_repair_drone_emissive.png");
    private static final Identifier SCOUT_TEX =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/entity/aio_scout_drone.png");
    private static final Identifier SCOUT_EMI =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/entity/aio_scout_drone_emissive.png");

    private final SecurityDroneModel securityModel;
    private final RepairDroneModel repairModel;
    private final ScoutDroneModel scoutModel;

    public static class DroneRenderState extends EntityRenderState {
        public float yRot = 0.0F;
        public float xRot = 0.0F;
        public float horizontalSpeed = 0.0F;
        public int status = 0;
        public int mode = 0;
        public int patrolMode = 0;
    }

    public AioSecurityDroneRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.30F;
        this.securityModel = new SecurityDroneModel(context.bakeLayer(SecurityDroneModel.LAYER_LOCATION));
        this.repairModel = new RepairDroneModel(context.bakeLayer(RepairDroneModel.LAYER_LOCATION));
        this.scoutModel = new ScoutDroneModel(context.bakeLayer(ScoutDroneModel.LAYER_LOCATION));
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
        state.horizontalSpeed = (float) entity.getDeltaMovement().horizontalDistance();
        state.status = entity.getStatus();
        state.mode = entity.getMode();
        state.patrolMode = entity.getCustomPatrolMode();
    }

    @Override
    public void submit(DroneRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        EntityModel<DroneRenderState> activeModel;
        Identifier tex;
        Identifier emi;
        if (state.mode == AioSecurityDroneEntity.MODE_REPAIR_ONLY
                || (state.mode == AioSecurityDroneEntity.MODE_SENTRY_AND_REPAIR && state.status == AioSecurityDroneEntity.STATUS_REPAIRING)) {
            activeModel = this.repairModel;
            tex = REPAIR_TEX;
            emi = REPAIR_EMI;
        } else if (state.mode == AioSecurityDroneEntity.MODE_SENTRY_AND_REPAIR
                && state.patrolMode != AioSecurityDroneEntity.PATROL_ROUTE_NONE
                && state.status != AioSecurityDroneEntity.STATUS_COMBAT) {
            activeModel = this.scoutModel;
            tex = SCOUT_TEX;
            emi = SCOUT_EMI;
        } else {
            activeModel = this.securityModel;
            tex = SECURITY_TEX;
            emi = SECURITY_EMI;
        }

        int visorColor = switch (state.status) {
            case AioSecurityDroneEntity.STATUS_COMBAT -> ARGB.color(255, 239, 68, 68);
            case AioSecurityDroneEntity.STATUS_REPAIRING -> ARGB.color(255, 46, 204, 113);
            case AioSecurityDroneEntity.STATUS_LOW_BATTERY, AioSecurityDroneEntity.STATUS_DEPLETED -> ARGB.color(255, 245, 158, 11);
            default -> 0xFFFFFFFF;
        };

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - state.yRot));
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        poseStack.translate(0.0F, -1.45F, 0.0F);

        collector.submitModel(
                activeModel,
                state,
                poseStack,
                RenderTypes.entityCutout(tex),
                state.lightCoords,
                OverlayTexture.NO_OVERLAY,
                0xFFFFFFFF,
                null,
                0,
                null
        );
        collector.submitModel(
                activeModel,
                state,
                poseStack,
                RenderTypes.entityTranslucentEmissive(emi),
                LightCoordsUtil.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY,
                visorColor,
                null,
                0,
                null
        );

        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }
}
