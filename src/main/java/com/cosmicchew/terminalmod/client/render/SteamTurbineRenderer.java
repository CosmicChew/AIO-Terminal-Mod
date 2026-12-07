package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.block.entity.SteamTurbineControllerBlockEntity;
import com.cosmicchew.terminalmod.init.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension;

import java.util.ArrayList;
import java.util.List;

/**
 * Dynamically renders the spinning 3D impeller rotor assembly inside a formed
 * Industrial Steam Turbine multiblock, interpolating rotation smoothly with partialTick.
 */
public class SteamTurbineRenderer implements BlockEntityRenderer<SteamTurbineControllerBlockEntity, SteamTurbineRenderState>, IBlockEntityRendererExtension<SteamTurbineControllerBlockEntity> {

    public SteamTurbineRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public SteamTurbineRenderState createRenderState() {
        return new SteamTurbineRenderState();
    }

    @Override
    public void extractRenderState(SteamTurbineControllerBlockEntity be, SteamTurbineRenderState state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        state.rotorOffsets.clear();
        if (!be.isFormed() || be.getMbMaxX() <= be.getMbMinX()) {
            state.formed = false;
            return;
        }
        Level level = be.getLevel();
        if (level == null) {
            state.formed = false;
            return;
        }

        state.formed = true;
        float prev = be.getPrevRotationAngle();
        float curr = be.getRotationAngle();
        float delta = curr - prev;
        if (delta < 0.0F) delta += 360.0F;
        state.spinAngle = (prev + delta * partialTick) % 360.0F;

        BlockPos ctrlPos = be.getBlockPos();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int minX = be.getMbMinX(), maxX = be.getMbMaxX();
        int minY = be.getMbMinY(), maxY = be.getMbMaxY();
        int minZ = be.getMbMinZ(), maxZ = be.getMbMaxZ();

        for (int x = minX + 1; x < maxX; x++) {
            for (int y = minY + 1; y < maxY; y++) {
                for (int z = minZ + 1; z < maxZ; z++) {
                    cursor.set(x, y, z);
                    if (level.getBlockState(cursor).is(ModBlocks.TURBINE_ROTOR_BLADE.get())) {
                        state.rotorOffsets.add(new BlockPos(x - ctrlPos.getX(), y - ctrlPos.getY(), z - ctrlPos.getZ()));
                    }
                }
            }
        }
        if (!state.rotorOffsets.isEmpty()) {
            BlockPos first = ctrlPos.offset(state.rotorOffsets.get(0));
            state.lightCoords = LevelRenderer.getLightCoords(level, first);
        }
    }

    @Override
    public AABB getRenderBoundingBox(SteamTurbineControllerBlockEntity be) {
        if (!be.isFormed() || be.getMbMaxX() <= be.getMbMinX()) {
            return new AABB(be.getBlockPos());
        }
        return new AABB(
                be.getMbMinX() - 0.5, be.getMbMinY() - 0.5, be.getMbMinZ() - 0.5,
                be.getMbMaxX() + 1.5, be.getMbMaxY() + 1.5, be.getMbMaxZ() + 1.5
        );
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 64;
    }

    @Override
    public boolean shouldRender(SteamTurbineControllerBlockEntity be, Vec3 cameraPos) {
        if (!be.isFormed() || be.getMbMaxX() <= be.getMbMinX()) return false;
        double cx = (be.getMbMinX() + be.getMbMaxX() + 1) * 0.5;
        double cy = (be.getMbMinY() + be.getMbMaxY() + 1) * 0.5;
        double cz = (be.getMbMinZ() + be.getMbMaxZ() + 1) * 0.5;
        return cameraPos.closerThan(new Vec3(cx, cy, cz), getViewDistance());
    }

    @Override
    public void submit(SteamTurbineRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.formed || state.rotorOffsets.isEmpty()) return;

        BlockStateModel rotorModel = Minecraft.getInstance().getModelManager()
                .getBlockStateModelSet()
                .get(ModBlocks.TURBINE_ROTOR_BLADE.get().defaultBlockState());

        RandomSource rand = RandomSource.create(42L);
        List<BlockStateModelPart> parts = new ArrayList<>();
        rotorModel.collectParts(rand, parts);

        int light = Math.max(state.lightCoords, 0x00A000A0);
        QuadInstance qi = new QuadInstance();
        qi.setLightCoords(light);
        qi.setOverlayCoords(OverlayTexture.NO_OVERLAY);
        qi.setColor(ARGB.color(255, 255, 255, 255));

        for (BlockPos offset : state.rotorOffsets) {
            poseStack.pushPose();
            poseStack.translate(offset.getX() + 0.5, offset.getY() + 0.5, offset.getZ() + 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees(state.spinAngle));
            poseStack.translate(-0.5, -0.5, -0.5);

            collector.submitCustomGeometry(poseStack, Sheets.cutoutBlockSheet(), (pose, vc) -> {
                for (BlockStateModelPart part : parts) {
                    for (Direction d : Direction.values()) {
                        for (BakedQuad quad : part.getQuads(d)) {
                            vc.putBakedQuad(pose, quad, qi);
                        }
                    }
                    for (BakedQuad quad : part.getQuads(null)) {
                        vc.putBakedQuad(pose, quad, qi);
                    }
                }
            });

            poseStack.popPose();
        }
    }
}
