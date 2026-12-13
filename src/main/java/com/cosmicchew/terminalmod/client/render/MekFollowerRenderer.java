package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.MekFollowerEntity;
import com.cosmicchew.terminalmod.item.MindChipType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/**
 * Renders {@link MekFollowerEntity} using {@link HumanoidMobRenderer} + {@link HumanoidArmorLayer}
 * so all vanilla, modded, AIO Mek Suit, and Hazmat Suit 3D armor pieces and held items align cleanly
 * with the humanoid skeleton, plus a dynamic emissive Mind-Chip visor & core overlay.
 */
public class MekFollowerRenderer extends HumanoidMobRenderer<MekFollowerEntity, MekFollowerRenderer.MekFollowerRenderState, HumanoidModel<MekFollowerRenderer.MekFollowerRenderState>> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/entity/mek_follower.png");

    public static class MekFollowerRenderState extends HumanoidRenderState {
        public int mindChipOrdinal = -1;
        public int status = 0;
        public boolean isInWater = false;
        public float swimSpeed = 0.0F;
    }

    public MekFollowerRenderer(EntityRendererProvider.Context context) {
        super(context, new MekFollowerModel(context.bakeLayer(ModelLayers.PLAYER)), 0.45F);
        this.addLayer(new HumanoidArmorLayer<>(
                this,
                ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, context.getModelSet(), HumanoidModel::new),
                context.getEquipmentRenderer()
        ));
        this.addLayer(new MekFollowerVisorLayer(this));
    }

    @Override
    public MekFollowerRenderState createRenderState() {
        return new MekFollowerRenderState();
    }

    @Override
    public Identifier getTextureLocation(MekFollowerRenderState state) {
        return TEXTURE;
    }

    @Override
    public void extractRenderState(MekFollowerEntity entity, MekFollowerRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        MindChipType chip = entity.getInstalledMindChip();
        state.mindChipOrdinal = chip != null ? chip.ordinal() : -1;
        state.status = entity.getStatus();
        state.isInWater = entity.isInWater();
        state.swimSpeed = (float) entity.getDeltaMovement().horizontalDistance();
        state.swimAmount = entity.getSwimAmount(partialTick);
        state.isVisuallySwimming = entity.isVisuallySwimming()
                || entity.getPose() == net.minecraft.world.entity.Pose.SWIMMING;
    }

    @Override
    protected void setupRotations(MekFollowerRenderState state, PoseStack poseStack, float bodyRot, float scale) {
        float swimAmount = state.swimAmount;
        if (swimAmount > 0.0F) {
            super.setupRotations(state, poseStack, bodyRot, scale);
            float targetPitch = state.isInWater ? -90.0F - state.xRot : -90.0F;
            float pitch = Mth.lerp(swimAmount, 0.0F, targetPitch);
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
            if (state.isVisuallySwimming) {
                poseStack.translate(0.0F, -1.0F, 0.3F);
            }
            return;
        }
        super.setupRotations(state, poseStack, bodyRot, scale);
    }

    private static class MekFollowerModel extends HumanoidModel<MekFollowerRenderState> {
        MekFollowerModel(net.minecraft.client.model.geom.ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(MekFollowerRenderState state) {
            // HumanoidModel#setupAnim handles Pose.SWIMMING (head-up tilt, arm pull, flutter kick)
            // identically across both MekFollowerModel and HumanoidArmorLayer.
            super.setupAnim(state);
        }
    }

    private static int resolveAccentColor(MekFollowerRenderState state) {
        if (state.status == MekFollowerEntity.STATUS_DISABLED) {
            return ARGB.color(255, 110, 25, 25);
        }
        if (state.status == MekFollowerEntity.STATUS_LOW_BATTERY || state.status == MekFollowerEntity.STATUS_CHARGING) {
            return ARGB.color(255, 250, 204, 21);
        }
        MindChipType chip = MindChipType.byIndex(state.mindChipOrdinal);
        return chip != null ? chip.getVisorArgb() : ARGB.color(255, 90, 110, 130);
    }

    private static class MekFollowerVisorLayer extends RenderLayer<MekFollowerRenderState, HumanoidModel<MekFollowerRenderState>> {
        MekFollowerVisorLayer(MekFollowerRenderer parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int packedLight,
                           MekFollowerRenderState state, float yRot, float xRot) {
            int accent = resolveAccentColor(state);
            int full = LightCoordsUtil.FULL_BRIGHT;

            // Emissive Visor Strip (only when no helmet obscures it)
            if (state.headEquipment.isEmpty()) {
                poseStack.pushPose();
                getParentModel().head.translateAndRotate(poseStack);
                collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(TEXTURE), (pose, vc) ->
                        EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, -0.25F, -0.26F, 0.34F, 0.08F, 0.03F, accent, full));
                poseStack.popPose();
            }

            // Emissive Chest Core
            if (state.chestEquipment.isEmpty()) {
                poseStack.pushPose();
                getParentModel().body.translateAndRotate(poseStack);
                collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(TEXTURE), (pose, vc) ->
                        EntityMeshHelper.emitCenteredBox(pose, vc, 0.0F, 0.25F, -0.14F, 0.14F, 0.14F, 0.03F, accent, full));
                poseStack.popPose();
            }
        }
    }
}
