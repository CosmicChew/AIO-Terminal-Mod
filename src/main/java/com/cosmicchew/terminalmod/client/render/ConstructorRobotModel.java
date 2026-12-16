package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/**
 * Heavy Industrial Gantry / Constructor Robot 3D model with quad lift thrusters,
 * dorsal Holographic Blueprint Projector Dome, and articulated front clamp/welder arms.
 */
public class ConstructorRobotModel extends EntityModel<AioConstructorRobotRenderState> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "aio_constructor_robot"), "main");

    private final ModelPart chassis;
    private final ModelPart rotorFl;
    private final ModelPart rotorFr;
    private final ModelPart rotorBl;
    private final ModelPart rotorBr;
    private final ModelPart leftClamp;
    private final ModelPart rightClamp;

    public ConstructorRobotModel(ModelPart root) {
        super(root);
        this.chassis = root.getChild("chassis");
        this.rotorFl = this.chassis.getChild("rotor_fl");
        this.rotorFr = this.chassis.getChild("rotor_fr");
        this.rotorBl = this.chassis.getChild("rotor_bl");
        this.rotorBr = this.chassis.getChild("rotor_br");
        this.leftClamp = this.chassis.getChild("left_clamp");
        this.rightClamp = this.chassis.getChild("right_clamp");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition chassis = root.addOrReplaceChild("chassis",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.8F, -2.5F, -5.0F, 9.6F, 4.8F, 10.0F)
                        .texOffs(32, 0).addBox(-3.0F, -4.0F, -3.0F, 6.0F, 1.8F, 6.0F)
                        .texOffs(4, 36).addBox(-3.6F, -1.2F, -5.4F, 7.2F, 1.6F, 0.8F),
                PartPose.offset(0.0F, 17.5F, 0.0F));

        // Dorsal Holographic Blueprint Projector Dome
        chassis.addOrReplaceChild("projector_dome",
                CubeListBuilder.create().texOffs(8, 48).addBox(-1.8F, -5.4F, -1.8F, 3.6F, 1.6F, 3.6F),
                PartPose.ZERO);

        // Quad thruster struts + rotors
        chassis.addOrReplaceChild("struts",
                CubeListBuilder.create()
                        .texOffs(32, 16).addBox(3.5F, -2.0F, -5.8F, 3.0F, 1.2F, 2.6F)
                        .texOffs(32, 16).addBox(-6.5F, -2.0F, -5.8F, 3.0F, 1.2F, 2.6F)
                        .texOffs(32, 16).addBox(3.5F, -2.0F, 3.2F, 3.0F, 1.2F, 2.6F)
                        .texOffs(32, 16).addBox(-6.5F, -2.0F, 3.2F, 3.0F, 1.2F, 2.6F),
                PartPose.ZERO);

        CubeListBuilder blade = CubeListBuilder.create()
                .texOffs(36, 36).addBox(-3.0F, -0.3F, -0.6F, 6.0F, 0.6F, 1.2F)
                .texOffs(36, 36).addBox(-0.6F, -0.3F, -3.0F, 1.2F, 0.6F, 6.0F);
        chassis.addOrReplaceChild("rotor_fl", blade, PartPose.offset(5.5F, -2.4F, -4.6F));
        chassis.addOrReplaceChild("rotor_fr", blade, PartPose.offset(-5.5F, -2.4F, -4.6F));
        chassis.addOrReplaceChild("rotor_bl", blade, PartPose.offset(5.5F, -2.4F, 4.6F));
        chassis.addOrReplaceChild("rotor_br", blade, PartPose.offset(-5.5F, -2.4F, 4.6F));

        // Dual front articulated clamp/welder arms
        chassis.addOrReplaceChild("left_clamp",
                CubeListBuilder.create()
                        .texOffs(32, 32).addBox(-0.8F, 0.0F, -1.0F, 1.6F, 3.8F, 2.0F)
                        .texOffs(36, 50).addBox(-0.6F, 3.2F, -3.2F, 1.2F, 1.2F, 2.6F),
                PartPose.offset(2.8F, 2.0F, -2.0F));
        chassis.addOrReplaceChild("right_clamp",
                CubeListBuilder.create()
                        .texOffs(32, 32).addBox(-0.8F, 0.0F, -1.0F, 1.6F, 3.8F, 2.0F)
                        .texOffs(36, 50).addBox(-0.6F, 3.2F, -3.2F, 1.2F, 1.2F, 2.6F),
                PartPose.offset(-2.8F, 2.0F, -2.0F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(AioConstructorRobotRenderState state) {
        super.setupAnim(state);
        this.chassis.y = 17.5F + state.bobOffset * 16.0F;
        this.chassis.yRot = 0.0F;
        this.chassis.xRot = state.horizontalSpeed > 0.05F ? 0.10F : 0.0F;

        float spin = (state.rotorSpin * Mth.DEG_TO_RAD) % Mth.TWO_PI;
        this.rotorFl.yRot = spin;
        this.rotorFr.yRot = -spin;
        this.rotorBl.yRot = -spin;
        this.rotorBr.yRot = spin;

        float wave = state.active ? Mth.sin(state.ageInTicks * 0.35F) * 0.25F : 0.0F;
        this.leftClamp.xRot = (state.active ? -0.45F : -0.15F) + wave;
        this.rightClamp.xRot = (state.active ? -0.45F : -0.15F) - wave;
    }
}
