package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.block.entity.FluidTankBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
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
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension;

public class FluidTankRenderer implements BlockEntityRenderer<FluidTankBlockEntity, FluidTankRenderState>, IBlockEntityRendererExtension<FluidTankBlockEntity> {

    public FluidTankRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public FluidTankRenderState createRenderState() {
        return new FluidTankRenderState();
    }

    @Override
    public void extractRenderState(FluidTankBlockEntity be, FluidTankRenderState state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        state.isController = be.isController();
        if (state.isController) {
            state.fluid = be.getLockedFluid();
            state.amount = be.getStoredAmount();
            state.capacity = be.getCapacity();
            state.width = be.getMultiblockWidth();
            state.height = be.getMultiblockHeight();
            state.depth = be.getMultiblockDepth();
            state.minPos = be.getMinPos();
            state.maxPos = be.getMaxPos();
        } else {
            state.amount = 0L;
            state.fluid = Fluids.EMPTY;
            state.minPos = null;
            state.maxPos = null;
        }
    }

    @Override
    public AABB getRenderBoundingBox(FluidTankBlockEntity blockEntity) {
        if (!blockEntity.isController()) {
            return new AABB(blockEntity.getBlockPos());
        }
        BlockPos min = blockEntity.getMinPos();
        BlockPos max = blockEntity.getMaxPos();
        if (min == null || max == null) {
            return AABB.INFINITE;
        }
        return new AABB(
                min.getX() - 0.5, min.getY() - 0.5, min.getZ() - 0.5,
                max.getX() + 1.5, max.getY() + 1.5, max.getZ() + 1.5
        );
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    public boolean shouldRenderOffScreen(FluidTankBlockEntity blockEntity) {
        return blockEntity.isController();
    }

    @Override
    public int getViewDistance() {
        return com.cosmicchew.terminalmod.config.ClientConfig.getTankFluidRenderDistance();
    }

    @Override
    public boolean shouldRender(FluidTankBlockEntity blockEntity, Vec3 cameraPos) {
        if (!blockEntity.isController()) {
            return false;
        }
        BlockPos min = blockEntity.getMinPos();
        BlockPos max = blockEntity.getMaxPos();
        if (min != null && max != null) {
            double centerX = (min.getX() + max.getX() + 1) * 0.5;
            double centerY = (min.getY() + max.getY() + 1) * 0.5;
            double centerZ = (min.getZ() + max.getZ() + 1) * 0.5;
            return cameraPos.closerThan(new Vec3(centerX, centerY, centerZ), getViewDistance());
        }
        return Vec3.atCenterOf(blockEntity.getBlockPos()).closerThan(cameraPos, getViewDistance());
    }

    @Override
    public void submit(FluidTankRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.isController || state.amount <= 0 || state.fluid == Fluids.EMPTY || state.capacity <= 0) {
            return;
        }

        int width = (state.maxPos != null && state.minPos != null) ? (state.maxPos.getX() - state.minPos.getX() + 1) : state.width;
        int height = (state.maxPos != null && state.minPos != null) ? (state.maxPos.getY() - state.minPos.getY() + 1) : state.height;
        int depth = (state.maxPos != null && state.minPos != null) ? (state.maxPos.getZ() - state.minPos.getZ() + 1) : state.depth;

        float pct = Math.min(1.0f, Math.max(0.001f, (float) state.amount / (float) state.capacity));
        float totalHeight = (float) height;
        float totalWidth = (float) width;
        float totalDepth = (float) depth;

        float yMin = 1.01f / 16.0f;
        float yMax = yMin + pct * (totalHeight - 2.02f / 16.0f);
        float xMin = 1.01f / 16.0f;
        float xMax = totalWidth - 1.01f / 16.0f;
        float zMin = 1.01f / 16.0f;
        float zMax = totalDepth - 1.01f / 16.0f;

        TextureAtlasSprite sprite = null;
        int color = 0xFFFFFFFF;

        var fluidModel = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(state.fluid.defaultFluidState());
        if (fluidModel != null && fluidModel.stillMaterial() != null) {
            sprite = fluidModel.stillMaterial().sprite();
        }

        // Fallback to water sprite if fluid has no blockstate model (e.g. milk, xp, or virtual fluids)
        if (sprite == null) {
            var waterModel = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(Fluids.WATER.defaultFluidState());
            if (waterModel != null && waterModel.stillMaterial() != null) {
                sprite = waterModel.stillMaterial().sprite();
            }
        }
        if (sprite == null) return;

        net.minecraft.resources.Identifier fluidKey = net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(state.fluid);
        String path = fluidKey != null ? fluidKey.getPath() : "";
        String namespace = fluidKey != null ? fluidKey.getNamespace() : "";

        if (state.fluid == Fluids.WATER) {
            color = 0xFF3F76E4;
        } else if (state.fluid == Fluids.LAVA) {
            color = 0xFFFFFFFF;
        } else if (path.equals("milk") || path.contains("milk")) {
            color = 0xFFFFFFFF; // Milk is pure white
        } else if ((namespace.equals("sophisticatedcore") && path.contains("xp")) || path.contains("xp") || path.contains("experience")) {
            color = 0xFF55FF22; // Lime green experience fluid
        } else if (fluidModel != null && fluidModel.tintSource() != null) {
            color = fluidModel.tintSource().color(state.fluid.defaultFluidState().createLegacyBlock());
        }

        final int renderColor = color;
        final int light = state.lightCoords;
        final TextureAtlasSprite renderSprite = sprite;

        collector.submitCustomGeometry(poseStack, Sheets.translucentBlockSheet(), (pose, consumer) -> {
            renderTiledFluidBox(pose, consumer, renderSprite, width, height, depth,
                    xMin, xMax, yMin, yMax, zMin, zMax, renderColor, light);
        });
    }

    private void renderTiledFluidBox(PoseStack.Pose pose, VertexConsumer consumer, TextureAtlasSprite sprite,
                                     int width, int height, int depth,
                                     float xMin, float xMax, float yMin, float yMax, float zMin, float zMax,
                                     int color, int light) {
        float minU = sprite.getU0();
        float maxU = sprite.getU1();
        float minV = sprite.getV0();
        float maxV = sprite.getV1();

        // 1. Top Face (Y = yMax, Normal = [0, 1, 0])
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

        // 2. Bottom Face (Y = yMin, Normal = [0, -1, 0])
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

        // 3. North Face (Z = zMin, Normal = [0, 0, -1])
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

        // 4. South Face (Z = zMax, Normal = [0, 0, 1])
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
                        qx1, qy0, zMax, u0, v1,
                        qx1, qy1, zMax, u0, v0,
                        qx0, qy1, zMax, u1, v0,
                        qx0, qy0, zMax, u1, v1,
                        0, 0, 1, color, light);
            }
        }

        // 5. West Face (X = xMin, Normal = [-1, 0, 0])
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
                        xMin, qy0, qz1, u0, v1,
                        xMin, qy1, qz1, u0, v0,
                        xMin, qy1, qz0, u1, v0,
                        xMin, qy0, qz0, u1, v1,
                        -1, 0, 0, color, light);
            }
        }

        // 6. East Face (X = xMax, Normal = [1, 0, 0])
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

    private void addQuad(PoseStack.Pose pose, VertexConsumer consumer,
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
