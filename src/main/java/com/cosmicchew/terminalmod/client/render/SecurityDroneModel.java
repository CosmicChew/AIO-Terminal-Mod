package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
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
 * Interceptor Gunship Drone 3D model for {@link AioSecurityDroneEntity} in Security / Sentry mode.
 */
public class SecurityDroneModel extends EntityModel<AioSecurityDroneRenderer.DroneRenderState> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "aio_security_drone"), "main");

    private final ModelPart root;
    private final ModelPart leftRotor;
    private final ModelPart rightRotor;
    private final ModelPart turret;
    private final ModelPart leftBarrel;
    private final ModelPart rightBarrel;

    public SecurityDroneModel(ModelPart root) {
        super(root);
        this.root = root.getChild("chassis");
        this.leftRotor = this.root.getChild("left_rotor");
        this.rightRotor = this.root.getChild("right_rotor");
        this.turret = this.root.getChild("turret");
        this.leftBarrel = this.turret.getChild("left_barrel");
        this.rightBarrel = this.turret.getChild("right_barrel");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition chassis = root.addOrReplaceChild("chassis",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.5F, -2.0F, -5.5F, 9.0F, 4.0F, 11.0F)
                        .texOffs(32, 0).addBox(-3.0F, -3.2F, -3.5F, 6.0F, 1.5F, 7.0F)
                        .texOffs(4, 36).addBox(-3.2F, -1.2F, -6.0F, 6.4F, 1.8F, 1.0F),
                PartPose.offset(0.0F, 18.0F, 0.0F));

        // Swept side thruster pods
        chassis.addOrReplaceChild("left_pod",
                CubeListBuilder.create().texOffs(32, 16).addBox(4.5F, -1.5F, -2.5F, 4.5F, 2.5F, 5.5F),
                PartPose.rotation(0.0F, 0.0F, -0.15F));
        chassis.addOrReplaceChild("right_pod",
                CubeListBuilder.create().texOffs(32, 16).mirror().addBox(-9.0F, -1.5F, -2.5F, 4.5F, 2.5F, 5.5F),
                PartPose.rotation(0.0F, 0.0F, 0.15F));

        // Ducted rotor blades
        chassis.addOrReplaceChild("left_rotor",
                CubeListBuilder.create()
                        .texOffs(36, 36).addBox(-3.5F, -0.4F, -0.6F, 7.0F, 0.8F, 1.2F)
                        .texOffs(36, 36).addBox(-0.6F, -0.4F, -3.5F, 1.2F, 0.8F, 7.0F),
                PartPose.offset(6.8F, -2.2F, 0.0F));
        chassis.addOrReplaceChild("right_rotor",
                CubeListBuilder.create()
                        .texOffs(36, 36).addBox(-3.5F, -0.4F, -0.6F, 7.0F, 0.8F, 1.2F)
                        .texOffs(36, 36).addBox(-0.6F, -0.4F, -3.5F, 1.2F, 0.8F, 7.0F),
                PartPose.offset(-6.8F, -2.2F, 0.0F));

        // Underslung articulated dual-barrel plasma turret
        PartDefinition turret = chassis.addOrReplaceChild("turret",
                CubeListBuilder.create()
                        .texOffs(0, 20).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 2.4F, 4.0F),
                PartPose.offset(0.0F, 2.0F, -1.0F));
        turret.addOrReplaceChild("left_barrel",
                CubeListBuilder.create()
                        .texOffs(8, 48).addBox(-1.6F, 0.8F, -5.2F, 1.0F, 1.0F, 3.6F),
                PartPose.ZERO);
        turret.addOrReplaceChild("right_barrel",
                CubeListBuilder.create()
                        .texOffs(8, 48).addBox(0.6F, 0.8F, -5.2F, 1.0F, 1.0F, 3.6F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(AioSecurityDroneRenderer.DroneRenderState state) {
        super.setupAnim(state);
        float age = state.ageInTicks;
        float bob = Mth.sin(age * 0.16F) * 0.75F;
        this.root.y = 18.0F + bob;
        this.root.yRot = 0.0F;
        float flightTilt = state.horizontalSpeed > 0.05F ? 0.12F : 0.0F;
        this.root.xRot = (Mth.clamp(state.xRot * 0.3F, -18.0F, 18.0F) * Mth.DEG_TO_RAD) + flightTilt;

        float spin = (age * 0.65F) % Mth.TWO_PI;
        this.leftRotor.yRot = spin;
        this.rightRotor.yRot = -spin;

        this.turret.xRot = Mth.clamp(state.xRot * 0.5F, -25.0F, 35.0F) * Mth.DEG_TO_RAD;
        this.turret.z = -1.0F;

        float recoil = (state.recoilTicks >= 0.0F && state.recoilTicks < 5.0F)
                ? (1.0F - (state.recoilTicks / 5.0F)) * 1.35F
                : 0.0F;
        this.leftBarrel.z = (state.fireSide == 0 || state.fireSide == 2) ? recoil : 0.0F;
        this.rightBarrel.z = (state.fireSide == 1 || state.fireSide == 2) ? recoil : 0.0F;
    }
}
