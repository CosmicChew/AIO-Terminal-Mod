package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.block.entity.NuclearReactorBlockEntity;
import com.cosmicchew.terminalmod.client.FluidClientHelper;
import com.cosmicchew.terminalmod.init.ModFluids;
import com.cosmicchew.terminalmod.material.FluidType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension;

/**
 * Renders the dynamic Heavy Water coolant volume inside a formed Nuclear Reactor multiblock,
 * synced in real time with the Controller UI fluid tank level.
 */
public class NuclearReactorRenderer implements BlockEntityRenderer<NuclearReactorBlockEntity, NuclearReactorRenderState>, IBlockEntityRendererExtension<NuclearReactorBlockEntity> {

    public NuclearReactorRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public NuclearReactorRenderState createRenderState() {
        return new NuclearReactorRenderState();
    }

    @Override
    public void extractRenderState(NuclearReactorBlockEntity be, NuclearReactorRenderState state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        if (cameraPos.distanceToSqr(be.getBlockPos().getX() + 0.5, be.getBlockPos().getY() + 0.5, be.getBlockPos().getZ() + 0.5) > 64.0 * 64.0) {
            state.formed = false;
            return;
        }
        state.formed = be.isFormed();
        state.coolantAmount = be.getCoolantAmount();
        state.coolantCapacity = NuclearReactorBlockEntity.COOLANT_CAPACITY;
        state.minX = be.getMbMinX();
        state.minY = be.getMbMinY();
        state.minZ = be.getMbMinZ();
        state.maxX = be.getMbMaxX();
        state.maxY = be.getMbMaxY();
        state.maxZ = be.getMbMaxZ();
    }

    @Override
    public AABB getRenderBoundingBox(NuclearReactorBlockEntity be) {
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
        return com.cosmicchew.terminalmod.config.ClientConfig.getTankFluidRenderDistance();
    }

    @Override
    public boolean shouldRender(NuclearReactorBlockEntity be, Vec3 cameraPos) {
        if (!be.isFormed() || be.getCoolantAmount() <= 0) return false;
        if (be.getMbMaxX() > be.getMbMinX()) {
            double cx = (be.getMbMinX() + be.getMbMaxX() + 1) * 0.5;
            double cy = (be.getMbMinY() + be.getMbMaxY() + 1) * 0.5;
            double cz = (be.getMbMinZ() + be.getMbMaxZ() + 1) * 0.5;
            return cameraPos.closerThan(new Vec3(cx, cy, cz), getViewDistance());
        }
        return Vec3.atCenterOf(be.getBlockPos()).closerThan(cameraPos, getViewDistance());
    }

    @Override
    public void submit(NuclearReactorRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.formed || state.coolantAmount <= 0 || state.coolantCapacity <= 0) return;

        int wIn = state.maxX - state.minX - 1;
        int hIn = state.maxY - state.minY - 1;
        int dIn = state.maxZ - state.minZ - 1;
        if (wIn <= 0 || hIn <= 0 || dIn <= 0) return;

        Fluid heavyWater = ModFluids.SOURCES.get(FluidType.HEAVY_WATER).get();
        TextureAtlasSprite sprite = FluidClientHelper.sprite(heavyWater);
        if (sprite == null) return;
        int color = FluidClientHelper.tint(heavyWater);

        float fillRatio = Math.clamp((float) state.coolantAmount / (float) state.coolantCapacity, 0.0F, 1.0F);
        float pad = 0.003F;
        float xMin = pad;
        float xMax = wIn - pad;
        float zMin = pad;
        float zMax = dIn - pad;
        float yMin = pad;
        float yMax = Math.max(yMin + 0.01F, yMin + (hIn - 2 * pad) * fillRatio);

        BlockPos ctrlPos = state.blockPos;
        double offX = (state.minX + 1) - ctrlPos.getX();
        double offY = (state.minY + 1) - ctrlPos.getY();
        double offZ = (state.minZ + 1) - ctrlPos.getZ();

        poseStack.pushPose();
        poseStack.translate(offX, offY, offZ);
        final int light = 0x00F000F0;
        collector.submitCustomGeometry(poseStack, Sheets.translucentBlockSheet(), (pose, consumer) -> {
            renderTiledFluidBox(pose, consumer, sprite, wIn, hIn, dIn,
                    xMin, xMax, yMin, yMax, zMin, zMax, color, light);
        });
        poseStack.popPose();
    }

    private static void renderTiledFluidBox(PoseStack.Pose pose, VertexConsumer consumer, TextureAtlasSprite sprite,
                                            int width, int height, int depth,
                                            float xMin, float xMax, float yMin, float yMax, float zMin, float zMax,
                                            int color, int light) {
        float minU = sprite.getU0();
        float maxU = sprite.getU1();
        float minV = sprite.getV0();
        float maxV = sprite.getV1();

        // Top Face
        for (int ix = 0; ix < width; ix++) {
            float qx0 = Math.max(xMin, (float) ix);
            float qx1 = Math.min(xMax, (float) (ix + 1));
            float u0 = minU + (qx0 - ix) * (maxU - minU);
            float u1 = minU + (qx1 - ix) * (maxU - minU);
            for (int iz = 0; iz < depth; iz++) {
                float qz0 = Math.max(zMin, (float) iz);
                float qz1 = Math.min(zMax, (float) (iz + 1));
                float v0 = minV + (qz0 - iz) * (maxV - minV);
                float v1 = minV + (qz1 - iz) * (maxV - minV);
                addQuad(pose, consumer,
                        qx0, yMax, qz0, u0, v0,
                        qx0, yMax, qz1, u0, v1,
                        qx1, yMax, qz1, u1, v1,
                        qx1, yMax, qz0, u1, v0,
                        0, 1, 0, color, light);
            }
        }

        // Bottom Face
        for (int ix = 0; ix < width; ix++) {
            float qx0 = Math.max(xMin, (float) ix);
            float qx1 = Math.min(xMax, (float) (ix + 1));
            float u0 = minU + (qx0 - ix) * (maxU - minU);
            float u1 = minU + (qx1 - ix) * (maxU - minU);
            for (int iz = 0; iz < depth; iz++) {
                float qz0 = Math.max(zMin, (float) iz);
                float qz1 = Math.min(zMax, (float) (iz + 1));
                float v0 = minV + (qz0 - iz) * (maxV - minV);
                float v1 = minV + (qz1 - iz) * (maxV - minV);
                addQuad(pose, consumer,
                        qx0, yMin, qz0, u0, v0,
                        qx1, yMin, qz0, u1, v0,
                        qx1, yMin, qz1, u1, v1,
                        qx0, yMin, qz1, u0, v1,
                        0, -1, 0, color, light);
            }
        }

        // North Face (Z = zMin)
        for (int ix = 0; ix < width; ix++) {
            float qx0 = Math.max(xMin, (float) ix);
            float qx1 = Math.min(xMax, (float) (ix + 1));
            float u0 = minU + (qx0 - ix) * (maxU - minU);
            float u1 = minU + (qx1 - ix) * (maxU - minU);
            for (int iy = 0; iy < height; iy++) {
                float qy0 = Math.max(yMin, (float) iy);
                float qy1 = Math.min(yMax, (float) (iy + 1));
                if (qy1 <= qy0) continue;
                float v0 = minV + (1.0f - (qy1 - iy)) * (maxV - minV);
                float v1 = minV + (1.0f - (qy0 - iy)) * (maxV - minV);
                addQuad(pose, consumer,
                        qx0, qy0, zMin, u0, v1,
                        qx0, qy1, zMin, u0, v0,
                        qx1, qy1, zMin, u1, v0,
                        qx1, qy0, zMin, u1, v1,
                        0, 0, -1, color, light);
            }
        }

        // South Face (Z = zMax)
        for (int ix = 0; ix < width; ix++) {
            float qx0 = Math.max(xMin, (float) ix);
            float qx1 = Math.min(xMax, (float) (ix + 1));
            float u0 = minU + (qx0 - ix) * (maxU - minU);
            float u1 = minU + (qx1 - ix) * (maxU - minU);
            for (int iy = 0; iy < height; iy++) {
                float qy0 = Math.max(yMin, (float) iy);
                float qy1 = Math.min(yMax, (float) (iy + 1));
                if (qy1 <= qy0) continue;
                float v0 = minV + (1.0f - (qy1 - iy)) * (maxV - minV);
                float v1 = minV + (1.0f - (qy0 - iy)) * (maxV - minV);
                addQuad(pose, consumer,
                        qx1, qy0, zMax, u1, v1,
                        qx1, qy1, zMax, u1, v0,
                        qx0, qy1, zMax, u0, v0,
                        qx0, qy0, zMax, u0, v1,
                        0, 0, 1, color, light);
            }
        }

        // West Face (X = xMin)
        for (int iz = 0; iz < depth; iz++) {
            float qz0 = Math.max(zMin, (float) iz);
            float qz1 = Math.min(zMax, (float) (iz + 1));
            float u0 = minU + (qz0 - iz) * (maxU - minU);
            float u1 = minU + (qz1 - iz) * (maxU - minU);
            for (int iy = 0; iy < height; iy++) {
                float qy0 = Math.max(yMin, (float) iy);
                float qy1 = Math.min(yMax, (float) (iy + 1));
                if (qy1 <= qy0) continue;
                float v0 = minV + (1.0f - (qy1 - iy)) * (maxV - minV);
                float v1 = minV + (1.0f - (qy0 - iy)) * (maxV - minV);
                addQuad(pose, consumer,
                        xMin, qy0, qz1, u1, v1,
                        xMin, qy1, qz1, u1, v0,
                        xMin, qy1, qz0, u0, v0,
                        xMin, qy0, qz0, u0, v1,
                        -1, 0, 0, color, light);
            }
        }

        // East Face (X = xMax)
        for (int iz = 0; iz < depth; iz++) {
            float qz0 = Math.max(zMin, (float) iz);
            float qz1 = Math.min(zMax, (float) (iz + 1));
            float u0 = minU + (qz0 - iz) * (maxU - minU);
            float u1 = minU + (qz1 - iz) * (maxU - minU);
            for (int iy = 0; iy < height; iy++) {
                float qy0 = Math.max(yMin, (float) iy);
                float qy1 = Math.min(yMax, (float) (iy + 1));
                if (qy1 <= qy0) continue;
                float v0 = minV + (1.0f - (qy1 - iy)) * (maxV - minV);
                float v1 = minV + (1.0f - (qy0 - iy)) * (maxV - minV);
                addQuad(pose, consumer,
                        xMax, qy0, qz0, u0, v1,
                        xMax, qy1, qz0, u0, v0,
                        xMax, qy1, qz1, u1, v0,
                        xMax, qy0, qz1, u1, v1,
                        1, 0, 0, color, light);
            }
        }
    }

    private static void addQuad(PoseStack.Pose pose, VertexConsumer consumer,
                                float x0, float y0, float z0, float u0, float v0,
                                float x1, float y1, float z1, float u1, float v1,
                                float x2, float y2, float z2, float u2, float v2,
                                float x3, float y3, float z3, float u3, float v3,
                                float nx, float ny, float nz, int color, int light) {
        consumer.addVertex(pose, x0, y0, z0).setColor(color).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        consumer.addVertex(pose, x1, y1, z1).setColor(color).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        consumer.addVertex(pose, x2, y2, z2).setColor(color).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        consumer.addVertex(pose, x3, y3, z3).setColor(color).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
