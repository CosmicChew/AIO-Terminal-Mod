package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;

/**
 * Custom Cybernetic AIO Mech Exosuit model for {@link com.cosmicchew.terminalmod.entity.MekFollowerEntity}.
 * Extends {@link HumanoidModel} so {@code HumanoidArmorLayer}, held items, and {@code Pose.SWIMMING}
 * align cleanly with the articulated mech frame.
 */
public class MekFollowerModel extends HumanoidModel<MekFollowerRenderer.MekFollowerRenderState> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "mek_follower"), "main");

    public MekFollowerModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0.0F);
        PartDefinition root = mesh.getRoot();

        // Head: tactical brow crest + left/right side sensor ears
        PartDefinition head = root.getChild("head");
        head.addOrReplaceChild("brow_crest",
                CubeListBuilder.create().texOffs(40, 8).addBox(-3.5F, -8.8F, -4.5F, 7.0F, 1.8F, 5.0F),
                PartPose.ZERO);
        head.addOrReplaceChild("sensor_ear_l",
                CubeListBuilder.create().texOffs(7, 10).addBox(4.0F, -6.0F, -1.5F, 1.2F, 3.5F, 3.0F),
                PartPose.ZERO);
        head.addOrReplaceChild("sensor_ear_r",
                CubeListBuilder.create().texOffs(7, 10).addBox(-5.2F, -6.0F, -1.5F, 1.2F, 3.5F, 3.0F),
                PartPose.ZERO);

        // Torso: beveled chestplate, central reactor housing, dorsal thruster/battery pack, waist belt
        PartDefinition body = root.getChild("body");
        body.addOrReplaceChild("chest_plate",
                CubeListBuilder.create().texOffs(18, 18).addBox(-4.3F, 0.5F, -2.6F, 8.6F, 6.5F, 5.2F),
                PartPose.ZERO);
        body.addOrReplaceChild("reactor_housing",
                CubeListBuilder.create().texOffs(22, 22).addBox(-1.6F, 2.2F, -3.1F, 3.2F, 3.2F, 1.0F),
                PartPose.ZERO);
        body.addOrReplaceChild("dorsal_pack",
                CubeListBuilder.create().texOffs(32, 20).addBox(-3.2F, 1.0F, 2.0F, 6.4F, 8.0F, 2.6F),
                PartPose.ZERO);
        body.addOrReplaceChild("waist_belt",
                CubeListBuilder.create().texOffs(20, 28).addBox(-4.2F, 9.5F, -2.3F, 8.4F, 2.0F, 4.6F),
                PartPose.ZERO);

        // Arms: shoulder pauldrons & wrist emitter gauntlets
        PartDefinition rightArm = root.getChild("right_arm");
        rightArm.addOrReplaceChild("pauldron_r",
                CubeListBuilder.create().texOffs(40, 32).addBox(-3.6F, -2.5F, -2.5F, 5.0F, 4.2F, 5.0F),
                PartPose.ZERO);
        rightArm.addOrReplaceChild("gauntlet_r",
                CubeListBuilder.create().texOffs(42, 26).addBox(-3.3F, 5.5F, -2.3F, 4.6F, 4.2F, 4.6F),
                PartPose.ZERO);

        PartDefinition leftArm = root.getChild("left_arm");
        leftArm.addOrReplaceChild("pauldron_l",
                CubeListBuilder.create().texOffs(40, 32).mirror().addBox(-1.4F, -2.5F, -2.5F, 5.0F, 4.2F, 5.0F),
                PartPose.ZERO);
        leftArm.addOrReplaceChild("gauntlet_l",
                CubeListBuilder.create().texOffs(42, 26).mirror().addBox(-1.3F, 5.5F, -2.3F, 4.6F, 4.2F, 4.6F),
                PartPose.ZERO);

        // Legs: armored knee/greave plates & heavy mech boots
        PartDefinition rightLeg = root.getChild("right_leg");
        rightLeg.addOrReplaceChild("greave_r",
                CubeListBuilder.create().texOffs(0, 20).addBox(-2.3F, 4.0F, -2.3F, 4.6F, 5.0F, 4.6F),
                PartPose.ZERO);
        rightLeg.addOrReplaceChild("boot_r",
                CubeListBuilder.create().texOffs(2, 27).addBox(-2.4F, 9.2F, -2.6F, 4.8F, 2.8F, 5.0F),
                PartPose.ZERO);

        PartDefinition leftLeg = root.getChild("left_leg");
        leftLeg.addOrReplaceChild("greave_l",
                CubeListBuilder.create().texOffs(16, 52).addBox(-2.3F, 4.0F, -2.3F, 4.6F, 5.0F, 4.6F),
                PartPose.ZERO);
        leftLeg.addOrReplaceChild("boot_l",
                CubeListBuilder.create().texOffs(18, 59).addBox(-2.4F, 9.2F, -2.6F, 4.8F, 2.8F, 5.0F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(MekFollowerRenderer.MekFollowerRenderState state) {
        super.setupAnim(state);
    }
}
