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
 * High-Speed Recon Scout Drone 3D model with delta tri-rotor frame, twin vertical stabilizer fins,
 * dorsal telemetry whip antenna, and forward gimbaled optical recon camera lens.
 */
public class ScoutDroneModel extends EntityModel<AioSecurityDroneRenderer.DroneRenderState> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "aio_scout_drone"), "main");

    private final ModelPart frame;
    private final ModelPart rotorFl;
    private final ModelPart rotorFr;
    private final ModelPart rotorRear;
    private final ModelPart cameraGimbal;

    public ScoutDroneModel(ModelPart root) {
        super(root);
        this.frame = root.getChild("frame");
        this.rotorFl = this.frame.getChild("rotor_fl");
        this.rotorFr = this.frame.getChild("rotor_fr");
        this.rotorRear = this.frame.getChild("rotor_rear");
        this.cameraGimbal = this.frame.getChild("camera_gimbal");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition frame = root.addOrReplaceChild("frame",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-3.5F, -1.6F, -5.0F, 7.0F, 2.8F, 10.0F)
                        .texOffs(32, 0).addBox(-6.0F, -1.0F, -3.0F, 12.0F, 1.4F, 4.0F),
                PartPose.offset(0.0F, 18.0F, 0.0F));

        // Twin vertical stabilizer fins + dorsal whip antenna
        frame.addOrReplaceChild("fin_l",
                CubeListBuilder.create().texOffs(36, 50).addBox(2.6F, -4.0F, 2.0F, 0.8F, 2.8F, 3.0F),
                PartPose.rotation(0.0F, 0.0F, 0.18F));
        frame.addOrReplaceChild("fin_r",
                CubeListBuilder.create().texOffs(36, 50).addBox(-3.4F, -4.0F, 2.0F, 0.8F, 2.8F, 3.0F),
                PartPose.rotation(0.0F, 0.0F, -0.18F));
        frame.addOrReplaceChild("antenna",
                CubeListBuilder.create().texOffs(8, 48).addBox(-0.4F, -6.5F, 1.0F, 0.8F, 5.0F, 0.8F),
                PartPose.rotation(-0.18F, 0.0F, 0.0F));

        // Tri-rotor blades
        CubeListBuilder blade = CubeListBuilder.create()
                .texOffs(36, 36).addBox(-2.8F, -0.3F, -0.5F, 5.6F, 0.6F, 1.0F)
                .texOffs(36, 36).addBox(-0.5F, -0.3F, -2.8F, 1.0F, 0.6F, 5.6F);
        frame.addOrReplaceChild("rotor_fl", blade, PartPose.offset(5.8F, -1.5F, -1.5F));
        frame.addOrReplaceChild("rotor_fr", blade, PartPose.offset(-5.8F, -1.5F, -1.5F));
        frame.addOrReplaceChild("rotor_rear", blade, PartPose.offset(0.0F, -1.5F, 5.5F));

        // Gimbaled Optical Recon Camera Lens
        frame.addOrReplaceChild("camera_gimbal",
                CubeListBuilder.create()
                        .texOffs(0, 32).addBox(-2.0F, -0.8F, -3.2F, 4.0F, 3.2F, 3.2F)
                        .texOffs(4, 36).addBox(-1.4F, -0.2F, -3.8F, 2.8F, 2.0F, 0.8F),
                PartPose.offset(0.0F, 0.8F, -4.5F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(AioSecurityDroneRenderer.DroneRenderState state) {
        super.setupAnim(state);
        float age = state.ageInTicks;
        this.frame.y = 18.0F + Mth.sin(age * 0.18F) * 0.6F;
        this.frame.yRot = 0.0F;
        float flightTilt = state.horizontalSpeed > 0.05F ? 0.14F : 0.0F;
        this.frame.xRot = (Mth.clamp(state.xRot * 0.35F, -20.0F, 20.0F) * Mth.DEG_TO_RAD) + flightTilt;

        float spin = (age * 0.85F) % Mth.TWO_PI;
        this.rotorFl.yRot = spin;
        this.rotorFr.yRot = -spin;
        this.rotorRear.yRot = spin;

        this.cameraGimbal.xRot = Mth.clamp(state.xRot * 0.55F, -30.0F, 35.0F) * Mth.DEG_TO_RAD;
        this.cameraGimbal.yRot = Mth.sin(age * 0.08F) * 0.18F;
    }
}
