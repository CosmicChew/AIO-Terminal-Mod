package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.entity.MekFollowerEntity;
import com.cosmicchew.terminalmod.init.ModBlocks;
import com.cosmicchew.terminalmod.item.MindChipType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders {@link MekFollowerEntity} as a bipedal dark-slate armored Mek unit with dynamic emissive
 * visor and chest core colors matching the installed Mind-Chip, animated limbs, and equipped items.
 */
public class MekFollowerRenderer extends EntityRenderer<MekFollowerEntity, MekFollowerRenderer.MekFollowerRenderState> {
    private final ItemModelResolver itemModelResolver;

    public static class MekFollowerRenderState extends EntityRenderState {
        public float yRot = 0.0F;
        public float walkPos = 0.0F;
        public float walkSpeed = 0.0F;
        public float attackAnim = 0.0F;
        public int mindChipOrdinal = -1;
        public int status = 0;
        public boolean hasHelmet = false;
        public boolean hasChest = false;
        public boolean hasLegs = false;
        public boolean hasBoots = false;
        public final ItemStackRenderState mainHandItem = new ItemStackRenderState();
        public final ItemStackRenderState offHandItem = new ItemStackRenderState();
    }

    public MekFollowerRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.45F;
        this.itemModelResolver = context.getItemModelResolver();
    }

    @Override
    public MekFollowerRenderState createRenderState() {
        return new MekFollowerRenderState();
    }

    @Override
    public void extractRenderState(MekFollowerEntity entity, MekFollowerRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yRot = entity.getYRot();
        state.walkPos = entity.walkAnimation.position(partialTick);
        state.walkSpeed = entity.walkAnimation.speed(partialTick);
        state.attackAnim = entity.getAttackAnim(partialTick);
        MindChipType chip = entity.getInstalledMindChip();
        state.mindChipOrdinal = chip != null ? chip.ordinal() : -1;
        state.status = entity.getStatus();
        state.hasHelmet = !entity.getItemBySlot(EquipmentSlot.HEAD).isEmpty();
        state.hasChest = !entity.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        state.hasLegs = !entity.getItemBySlot(EquipmentSlot.LEGS).isEmpty();
        state.hasBoots = !entity.getItemBySlot(EquipmentSlot.FEET).isEmpty();

        ItemStack main = entity.getItemBySlot(EquipmentSlot.MAINHAND);
        if (!main.isEmpty()) {
            this.itemModelResolver.updateForLiving(state.mainHandItem, main, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, entity);
        } else {
            state.mainHandItem.clear();
        }
        ItemStack off = entity.getItemBySlot(EquipmentSlot.OFFHAND);
        if (!off.isEmpty()) {
            this.itemModelResolver.updateForLiving(state.offHandItem, off, ItemDisplayContext.THIRD_PERSON_LEFT_HAND, entity);
        } else {
            state.offHandItem.clear();
        }
    }

    @Override
    public void submit(MekFollowerRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        BlockStateModel chassisModel = Minecraft.getInstance().getModelManager()
                .getBlockStateModelSet().get(ModBlocks.TRANSFORMER_CASING.get().defaultBlockState());

        int accentColor = resolveAccentColor(state);
        int slateDark = ARGB.color(255, 48, 58, 74);
        int slateMid = ARGB.color(255, 84, 98, 118);
        int armorTint = ARGB.color(255, 130, 150, 175);

        float legSwing = Mth.cos(state.walkPos * 0.6662F) * 40.0F * state.walkSpeed;
        float armSwing = Mth.cos(state.walkPos * 0.6662F + (float) Math.PI) * 35.0F * state.walkSpeed;
        float attackSwing = Mth.sin(state.attackAnim * (float) Math.PI) * 65.0F;

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-state.yRot));

        // Legs (pivot at hip y = 0.72)
        submitLimb(poseStack, collector, chassisModel, -0.14F, 0.72F, 0.0F, legSwing, 0.22F, 0.70F, 0.22F,
                state.hasLegs ? armorTint : slateDark, state.hasBoots ? accentColor : slateMid, 0.16F);
        submitLimb(poseStack, collector, chassisModel, 0.14F, 0.72F, 0.0F, -legSwing, 0.22F, 0.70F, 0.22F,
                state.hasLegs ? armorTint : slateDark, state.hasBoots ? accentColor : slateMid, 0.16F);

        // Armored Torso (y = 0.72..1.42)
        submitBox(poseStack, collector, chassisModel, 0.0F, 1.08F, 0.0F,
                state.hasChest ? 0.56F : 0.48F, 0.70F, state.hasChest ? 0.34F : 0.28F,
                state.hasChest ? armorTint : slateMid);
        // Emissive Chest Reactor Core
        submitBox(poseStack, collector, chassisModel, 0.0F, 1.14F, 0.16F, 0.16F, 0.16F, 0.06F, accentColor);

        // Shoulder Pauldrons
        submitBox(poseStack, collector, chassisModel, -0.34F, 1.36F, 0.0F, 0.20F, 0.18F, 0.28F, slateDark);
        submitBox(poseStack, collector, chassisModel, 0.34F, 1.36F, 0.0F, 0.20F, 0.18F, 0.28F, slateDark);

        // Head & Helmet (y = 1.44..1.90)
        submitBox(poseStack, collector, chassisModel, 0.0F, 1.66F, 0.0F,
                state.hasHelmet ? 0.46F : 0.42F, 0.44F, state.hasHelmet ? 0.46F : 0.42F,
                state.hasHelmet ? armorTint : slateMid);
        // Emissive Visor Strip (front)
        submitBox(poseStack, collector, chassisModel, 0.0F, 1.68F, 0.22F, 0.32F, 0.10F, 0.05F, accentColor);

        // Right Arm + Mainhand Item
        poseStack.pushPose();
        poseStack.translate(-0.34F, 1.34F, 0.0F);
        poseStack.mulPose(Axis.XP.rotationDegrees(-armSwing - attackSwing));
        submitBox(poseStack, collector, chassisModel, 0.0F, -0.28F, 0.0F, 0.18F, 0.62F, 0.20F, slateDark);
        if (!state.mainHandItem.isEmpty()) {
            poseStack.pushPose();
            poseStack.translate(0.0F, -0.58F, 0.14F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.scale(0.85F, 0.85F, 0.85F);
            state.mainHandItem.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
        poseStack.popPose();

        // Left Arm + Offhand Item
        poseStack.pushPose();
        poseStack.translate(0.34F, 1.34F, 0.0F);
        poseStack.mulPose(Axis.XP.rotationDegrees(armSwing));
        submitBox(poseStack, collector, chassisModel, 0.0F, -0.28F, 0.0F, 0.18F, 0.62F, 0.20F, slateDark);
        if (!state.offHandItem.isEmpty()) {
            poseStack.pushPose();
            poseStack.translate(0.0F, -0.58F, 0.14F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.scale(0.85F, 0.85F, 0.85F);
            state.offHandItem.submit(poseStack, collector, state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
            poseStack.popPose();
        }
        poseStack.popPose();

        poseStack.popPose();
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

    private static void submitLimb(PoseStack poseStack, SubmitNodeCollector collector, BlockStateModel model,
                                   float x, float hipY, float z, float swingDeg,
                                   float sx, float sy, float sz, int legTint, int bootTint, float bootH) {
        poseStack.pushPose();
        poseStack.translate(x, hipY, z);
        poseStack.mulPose(Axis.XP.rotationDegrees(swingDeg));
        submitBox(poseStack, collector, model, 0.0F, -sy * 0.5F, 0.0F, sx, sy, sz, legTint);
        submitBox(poseStack, collector, model, 0.0F, -sy + bootH * 0.5F, 0.02F, sx + 0.03F, bootH, sz + 0.04F, bootTint);
        poseStack.popPose();
    }

    private static void submitBox(PoseStack poseStack, SubmitNodeCollector collector, BlockStateModel model,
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
