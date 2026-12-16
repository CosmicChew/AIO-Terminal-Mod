package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.cosmicchew.terminalmod.network.SecurityDroneFirePayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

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

    private static final DustParticleOptions CYAN_LASER = new DustParticleOptions(0xFF00E5FF, 0.65F);
    private static final DustParticleOptions CRIMSON_LASER = new DustParticleOptions(0xFFFF2A55, 0.65F);
    private static final DustParticleOptions MUZZLE_FLASH = new DustParticleOptions(0xFFFFFFFF, 0.90F);
    private static final DustParticleOptions IMPACT_SPARK = new DustParticleOptions(0xFFFFA500, 0.75F);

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
        public float recoilTicks = -1.0F;
        public int fireSide = 0;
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
        long lastFireTick = entity.getLastFireTick();
        state.recoilTicks = lastFireTick >= 0L ? (entity.tickCount + partialTick) - lastFireTick : -1.0F;
        state.fireSide = entity.getFireBarrelSide();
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

    public static void onDroneFire(SecurityDroneFirePayload payload) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;

        int fireMode = payload.fireMode();
        Vec3 targetPos = payload.targetPos();
        if (fireMode == 0 || fireMode == 2) {
            spawnLaserBeam(level, payload.leftMuzzle(), targetPos, CYAN_LASER);
        }
        if (fireMode == 1 || fireMode == 2) {
            spawnLaserBeam(level, payload.rightMuzzle(), targetPos, CRIMSON_LASER);
        }

        RandomSource rand = level.getRandom();
        for (int i = 0; i < 4; i++) {
            double ox = (rand.nextDouble() - 0.5) * 0.30;
            double oy = (rand.nextDouble() - 0.5) * 0.30;
            double oz = (rand.nextDouble() - 0.5) * 0.30;
            level.addParticle(IMPACT_SPARK,
                    targetPos.x + ox, targetPos.y + oy, targetPos.z + oz,
                    ox * 0.15, oy * 0.15 + 0.04, oz * 0.15);
        }
    }

    private static void spawnLaserBeam(ClientLevel level, Vec3 start, Vec3 end, DustParticleOptions beamColor) {
        Vec3 delta = end.subtract(start);
        double rawLen = delta.length();
        if (rawLen <= 1.0E-3) return;
        double dist = Math.min(24.0, rawLen);
        Vec3 dir = delta.scale(1.0 / rawLen);
        int steps = Math.min(48, Math.max(2, (int) Math.ceil(dist / 0.25)));
        for (int i = 0; i <= steps; i++) {
            double d = (dist * i) / steps;
            level.addParticle(beamColor,
                    start.x + dir.x * d,
                    start.y + dir.y * d,
                    start.z + dir.z * d,
                    0.0, 0.0, 0.0);
        }
        level.addParticle(MUZZLE_FLASH, start.x, start.y, start.z, 0.0, 0.0, 0.0);
    }
}
