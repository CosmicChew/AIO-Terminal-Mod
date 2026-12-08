package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.MekFollowerEntity;
import com.cosmicchew.terminalmod.init.ModBlocks;
import com.cosmicchew.terminalmod.item.MindChipType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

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
            BlockStateModel model = Minecraft.getInstance().getModelManager()
                    .getBlockStateModelSet().get(ModBlocks.TRANSFORMER_CASING.get().defaultBlockState());

            // Emissive Visor Strip (only when no helmet obscures it, or subtle inner glow)
            if (state.headEquipment.isEmpty()) {
                poseStack.pushPose();
                getParentModel().head.translateAndRotate(poseStack);
                submitGlowBox(poseStack, collector, model, 0.0F, -0.25F, -0.26F, 0.34F, 0.08F, 0.03F, accent);
                poseStack.popPose();
            }

            // Emissive Chest Core
            if (state.chestEquipment.isEmpty()) {
                poseStack.pushPose();
                getParentModel().body.translateAndRotate(poseStack);
                submitGlowBox(poseStack, collector, model, 0.0F, 0.25F, -0.14F, 0.14F, 0.14F, 0.03F, accent);
                poseStack.popPose();
            }
        }

        private static void submitGlowBox(PoseStack poseStack, SubmitNodeCollector collector, BlockStateModel model,
                                          float cx, float cy, float cz, float sx, float sy, float sz, int tint) {
            poseStack.pushPose();
            poseStack.translate(cx, cy, cz);
            poseStack.scale(sx, sy, sz);
            poseStack.translate(-0.5F, -0.5F, -0.5F);
            RandomSource rand = RandomSource.create(42L);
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
            poseStack.popPose();
        }
    }
}
