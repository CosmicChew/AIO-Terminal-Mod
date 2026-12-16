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
 * Field Engineering Repair Drone 3D model with twin coaxial rotors, nano-repair coolant canisters,
 * and articulated welding manipulator arms.
 */
public class RepairDroneModel extends EntityModel<AioSecurityDroneRenderer.DroneRenderState> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "aio_repair_drone"), "main");

    private final ModelPart hull;
    private final ModelPart topRotorA;
    private final ModelPart topRotorB;
    private final ModelPart leftWelder;
    private final ModelPart rightWelder;

    public RepairDroneModel(ModelPart root) {
        super(root);
        this.hull = root.getChild("hull");
        this.topRotorA = this.hull.getChild("top_rotor_a");
        this.topRotorB = this.hull.getChild("top_rotor_b");
        this.leftWelder = this.hull.getChild("left_welder");
        this.rightWelder = this.hull.getChild("right_welder");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition hull = root.addOrReplaceChild("hull",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-4.2F, -2.5F, -4.5F, 8.4F, 4.5F, 9.0F)
                        .texOffs(4, 36).addBox(-3.5F, -1.2F, -5.0F, 7.0F, 1.8F, 0.8F)
                        .texOffs(32, 0).addBox(-1.0F, -4.5F, -1.0F, 2.0F, 2.0F, 2.0F),
                PartPose.offset(0.0F, 18.0F, 0.0F));

        // Side-mounted nano-repair coolant canisters
        hull.addOrReplaceChild("left_canister",
                CubeListBuilder.create().texOffs(8, 48).addBox(4.0F, -1.6F, -2.5F, 2.2F, 3.0F, 5.0F),
                PartPose.ZERO);
        hull.addOrReplaceChild("right_canister",
                CubeListBuilder.create().texOffs(8, 48).addBox(-6.2F, -1.6F, -2.5F, 2.2F, 3.0F, 5.0F),
                PartPose.ZERO);

        // Coaxial top micro-rotors
        hull.addOrReplaceChild("top_rotor_a",
                CubeListBuilder.create()
                        .texOffs(36, 36).addBox(-5.0F, -0.3F, -0.6F, 10.0F, 0.6F, 1.2F)
                        .texOffs(36, 36).addBox(-0.6F, -0.3F, -5.0F, 1.2F, 0.6F, 10.0F),
                PartPose.offset(0.0F, -4.8F, 0.0F));
        hull.addOrReplaceChild("top_rotor_b",
                CubeListBuilder.create()
                        .texOffs(36, 50).addBox(-4.0F, -0.3F, -0.5F, 8.0F, 0.6F, 1.0F)
                        .texOffs(36, 50).addBox(-0.5F, -0.3F, -4.0F, 1.0F, 0.6F, 8.0F),
                PartPose.offset(0.0F, -3.8F, 0.0F));

        // Articulated underslung welding manipulator arms
        hull.addOrReplaceChild("left_welder",
                CubeListBuilder.create()
                        .texOffs(32, 16).addBox(-0.8F, 0.0F, -0.8F, 1.6F, 3.5F, 1.6F)
                        .texOffs(4, 36).addBox(-0.6F, 3.0F, -2.5F, 1.2F, 1.0F, 2.2F),
                PartPose.offset(2.4F, 2.0F, -1.5F));
        hull.addOrReplaceChild("right_welder",
                CubeListBuilder.create()
                        .texOffs(32, 16).addBox(-0.8F, 0.0F, -0.8F, 1.6F, 3.5F, 1.6F)
                        .texOffs(4, 36).addBox(-0.6F, 3.0F, -2.5F, 1.2F, 1.0F, 2.2F),
                PartPose.offset(-2.4F, 2.0F, -1.5F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(AioSecurityDroneRenderer.DroneRenderState state) {
        super.setupAnim(state);
        float age = state.ageInTicks;
        this.hull.y = 18.0F + Mth.sin(age * 0.14F) * 0.65F;
        this.hull.yRot = 0.0F;
        float flightTilt = state.horizontalSpeed > 0.05F ? 0.10F : 0.0F;
        this.hull.xRot = (Mth.clamp(state.xRot * 0.25F, -15.0F, 15.0F) * Mth.DEG_TO_RAD) + flightTilt;

        float spin = (age * 0.72F) % Mth.TWO_PI;
        this.topRotorA.yRot = spin;
        this.topRotorB.yRot = -spin * 1.2F;

        boolean welding = state.status == AioSecurityDroneEntity.STATUS_REPAIRING;
        float armWave = welding ? Mth.sin(age * 0.45F) * 0.35F : 0.0F;
        this.leftWelder.xRot = (welding ? -0.45F : -0.1F) + armWave;
        this.rightWelder.xRot = (welding ? -0.45F : -0.1F) - armWave;
    }
}
