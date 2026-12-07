package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.init.ModItems;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import com.cosmicchew.terminalmod.item.MekSuitEventHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;

/**
 * Renders the AIO Mek Chestplate's mechanical armor sleeve in first-person view
 * whenever the local player has {@link ModItems#AIO_MEK_CHESTPLATE} equipped.
 *
 * <p>Uses dedicated wide (4x12x4) and slim (3x12x4) arm geometries mapped to the
 * standard 64x32 humanoid armor layer 1 arm UV region ({@code texOffs(40, 16)})
 * with a 0.25F sleeve deformation so the suit arm matches vanilla first-person
 * proportions and alignment without Z-fighting.</p>
 */
@EventBusSubscriber(modid = TerminalMod.MODID, value = Dist.CLIENT)
public final class AioMekArmRenderer {

    private static final Identifier AIO_MEK_ARMOR_TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/entity/equipment/humanoid/aio_mek.png");

    private static final Identifier AIO_HAZMAT_ARMOR_TEXTURE =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "textures/entity/equipment/humanoid/aio_hazmat.png");

    public static final ModelLayerLocation WIDE_ARM_LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "aio_mek_arm"), "main");

    public static final ModelLayerLocation SLIM_ARM_LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "aio_mek_arm_slim"), "main");

    // Matches vanilla PlayerModel's outer sleeve deformation (0.25F) for crisp first-person alignment
    private static final CubeDeformation ARM_DEFORMATION = new CubeDeformation(0.25F);

    private static ModelPart wideRightArm;
    private static ModelPart wideLeftArm;
    private static ModelPart slimRightArm;
    private static ModelPart slimLeftArm;

    private AioMekArmRenderer() {
    }

    public static LayerDefinition createArmLayer(boolean slim) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        if (slim) {
            root.addOrReplaceChild(
                    "right_arm",
                    CubeListBuilder.create().texOffs(40, 16).addBox(-2.0F, -2.0F, -2.0F, 3.0F, 12.0F, 4.0F, ARM_DEFORMATION),
                    PartPose.offset(-5.0F, 2.0F, 0.0F)
            );
            root.addOrReplaceChild(
                    "left_arm",
                    CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1.0F, -2.0F, -2.0F, 3.0F, 12.0F, 4.0F, ARM_DEFORMATION),
                    PartPose.offset(5.0F, 2.0F, 0.0F)
            );
        } else {
            root.addOrReplaceChild(
                    "right_arm",
                    CubeListBuilder.create().texOffs(40, 16).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, ARM_DEFORMATION),
                    PartPose.offset(-5.0F, 2.0F, 0.0F)
            );
            root.addOrReplaceChild(
                    "left_arm",
                    CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, ARM_DEFORMATION),
                    PartPose.offset(5.0F, 2.0F, 0.0F)
            );
        }
        return LayerDefinition.create(mesh, 64, 32);
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(WIDE_ARM_LAYER, () -> createArmLayer(false));
        event.registerLayerDefinition(SLIM_ARM_LAYER, () -> createArmLayer(true));
    }

    @SubscribeEvent
    public static void bakeArmLayers(EntityRenderersEvent.AddLayers event) {
        ModelPart wideRoot = event.getEntityModels().bakeLayer(WIDE_ARM_LAYER);
        wideRightArm = wideRoot.getChild("right_arm");
        wideLeftArm = wideRoot.getChild("left_arm");

        ModelPart slimRoot = event.getEntityModels().bakeLayer(SLIM_ARM_LAYER);
        slimRightArm = slimRoot.getChild("right_arm");
        slimLeftArm = slimRoot.getChild("left_arm");
    }

    private static ModelPart getArmPart(boolean slim, HumanoidArm arm) {
        if (slim) {
            if (slimRightArm == null || slimLeftArm == null) {
                ModelPart root = createArmLayer(true).bakeRoot();
                slimRightArm = root.getChild("right_arm");
                slimLeftArm = root.getChild("left_arm");
            }
            return arm == HumanoidArm.RIGHT ? slimRightArm : slimLeftArm;
        } else {
            if (wideRightArm == null || wideLeftArm == null) {
                ModelPart root = createArmLayer(false).bakeRoot();
                wideRightArm = root.getChild("right_arm");
                wideLeftArm = root.getChild("left_arm");
            }
            return arm == HumanoidArm.RIGHT ? wideRightArm : wideLeftArm;
        }
    }

    @SubscribeEvent
    public static void onRenderArm(RenderArmEvent event) {
        AbstractClientPlayer player = event.getPlayer();
        if (player == null) {
            return;
        }

        if (MekSuitEventHandler.isTrueInvisibilityActive(player)) {
            event.setCanceled(true);
            return;
        }

        ItemStack chestStack = player.getItemBySlot(EquipmentSlot.CHEST);
        Identifier armorTexture;
        if (chestStack.is(ModItems.AIO_MEK_CHESTPLATE.get())) {
            armorTexture = AIO_MEK_ARMOR_TEXTURE;
        } else if (chestStack.is(ModItems.HAZMAT_CHESTPLATE.get())) {
            armorTexture = AIO_HAZMAT_ARMOR_TEXTURE;
        } else {
            return;
        }

        HumanoidArm arm = event.getArm();
        boolean slim = player.getSkin().model() == PlayerModelType.SLIM;
        ModelPart armPart = getArmPart(slim, arm);

        // Match vanilla AvatarRenderer#renderHand arm pose exactly
        armPart.resetPose();
        armPart.visible = true;
        armPart.zRot = (arm == HumanoidArm.RIGHT) ? 0.1F : -0.1F;

        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        collector.submitModelPart(
                armPart,
                event.getPoseStack(),
                RenderTypes.armorCutoutNoCull(armorTexture),
                event.getPackedLight(),
                OverlayTexture.NO_OVERLAY,
                null
        );

        if (chestStack.hasFoil()) {
            collector.order(1).submitModelPart(
                    armPart,
                    event.getPoseStack(),
                    RenderTypes.armorEntityGlint(),
                    event.getPackedLight(),
                    OverlayTexture.NO_OVERLAY,
                    null
            );
        }

        // Cancel vanilla arm render so player skin and sleeve do not Z-fight or clip through the suit arm
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRenderPlayerPre(RenderPlayerEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (event.getRenderState() instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState avatarState && mc.level.getEntity(avatarState.id) instanceof Player player
                && MekSuitEventHandler.isTrueInvisibilityActive(player)) {
            event.setCanceled(true);
        }
    }
}
