package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.block.entity.FluidGeneratorBlockEntity;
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
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension;

public class FluidGeneratorRenderer implements BlockEntityRenderer<FluidGeneratorBlockEntity, FluidGeneratorRenderState>, IBlockEntityRendererExtension<FluidGeneratorBlockEntity> {

    public FluidGeneratorRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public FluidGeneratorRenderState createRenderState() {
        return new FluidGeneratorRenderState();
    }

    @Override
    public void extractRenderState(FluidGeneratorBlockEntity be, FluidGeneratorRenderState state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        state.fluid = be.getLockedFluid();
        state.amount = be.getStoredAmount();
        state.capacity = be.getTankCapacity();
    }

    @Override
    public AABB getRenderBoundingBox(FluidGeneratorBlockEntity blockEntity) {
        return new AABB(blockEntity.getBlockPos());
    }

    @Override
    public int getViewDistance() {
        return 64;
    }

    @Override
    public void submit(FluidGeneratorRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.amount <= 0 || state.fluid == Fluids.EMPTY || state.capacity <= 0) {
            return;
        }

        float pct = Math.min(1.0f, Math.max(0.001f, (float) state.amount / (float) state.capacity));

        // Glass cavity dimensions inside standard 1x1x1 block
        // Slightly inset from 1/16 and 15/16 to avoid z-fighting with the block model geometry
        float xMin = 1.51f / 16.0f;
        float xMax = 14.49f / 16.0f;
        float zMin = 1.51f / 16.0f;
        float zMax = 14.49f / 16.0f;
        float yMin = 1.51f / 16.0f;
        float yMax = yMin + pct * (14.49f / 16.0f - yMin);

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

        Identifier fluidKey = net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(state.fluid);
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
            renderFluidBox(pose, consumer, renderSprite, xMin, xMax, yMin, yMax, zMin, zMax, renderColor, light);
        });
    }

    private void renderFluidBox(PoseStack.Pose pose, VertexConsumer consumer, TextureAtlasSprite sprite,
                                float xMin, float xMax, float yMin, float yMax, float zMin, float zMax,
                                int color, int light) {
        float minU = sprite.getU0();
        float maxU = sprite.getU1();
        float minV = sprite.getV0();
        float maxV = sprite.getV1();

        float u0 = minU + xMin * (maxU - minU);
        float u1 = minU + xMax * (maxU - minU);
        float v0 = minV + zMin * (maxV - minV);
        float v1 = minV + zMax * (maxV - minV);

        // 1. Top Face (Y = yMax, Normal = [0, 1, 0])
        addQuad(pose, consumer,
                xMin, yMax, zMin, u0, v0,
                xMin, yMax, zMax, u0, v1,
                xMax, yMax, zMax, u1, v1,
                xMax, yMax, zMin, u1, v0,
                0, 1, 0, color, light);

        // 2. Bottom Face (Y = yMin, Normal = [0, -1, 0])
        addQuad(pose, consumer,
                xMin, yMin, zMin, u0, v0,
                xMax, yMin, zMin, u1, v0,
                xMax, yMin, zMax, u1, v1,
                xMin, yMin, zMax, u0, v1,
                0, -1, 0, color, light);

        // 3. North Face (Z = zMin, Normal = [0, 0, -1])
        float vy0 = minV + (1.0f - yMax) * (maxV - minV);
        float vy1 = minV + (1.0f - yMin) * (maxV - minV);
        addQuad(pose, consumer,
                xMin, yMin, zMin, u0, vy1,
                xMin, yMax, zMin, u0, vy0,
                xMax, yMax, zMin, u1, vy0,
                xMax, yMin, zMin, u1, vy1,
                0, 0, -1, color, light);

        // 4. South Face (Z = zMax, Normal = [0, 0, 1])
        addQuad(pose, consumer,
                xMax, yMin, zMax, u0, vy1,
                xMax, yMax, zMax, u0, vy0,
                xMin, yMax, zMax, u1, vy0,
                xMin, yMin, zMax, u1, vy1,
                0, 0, 1, color, light);

        // 5. West Face (X = xMin, Normal = [-1, 0, 0])
        float uz0 = minU + zMin * (maxU - minU);
        float uz1 = minU + zMax * (maxU - minU);
        addQuad(pose, consumer,
                xMin, yMin, zMax, uz0, vy1,
                xMin, yMax, zMax, uz0, vy0,
                xMin, yMax, zMin, uz1, vy0,
                xMin, yMin, zMin, uz1, vy1,
                -1, 0, 0, color, light);

        // 6. East Face (X = xMax, Normal = [1, 0, 0])
        addQuad(pose, consumer,
                xMax, yMin, zMin, uz0, vy1,
                xMax, yMax, zMin, uz0, vy0,
                xMax, yMax, zMax, uz1, vy0,
                xMax, yMin, zMax, uz1, vy1,
                1, 0, 0, color, light);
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
