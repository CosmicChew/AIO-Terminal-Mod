package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.block.entity.FluidTankBlockEntity;
import com.cosmicchew.terminalmod.init.ModDataComponents;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

@OnlyIn(Dist.CLIENT)
public class FluidTankItemRenderer implements SpecialModelRenderer<FluidTankItemRenderer.FluidTankItemState> {

    public record FluidTankItemState(Fluid fluid, long amount, long capacity) {
        public static final FluidTankItemState EMPTY = new FluidTankItemState(Fluids.EMPTY, 0L, FluidTankBlockEntity.BASE_CAPACITY_MB);
    }

    @Override
    public void submit(
            @Nullable FluidTankItemState state,
            PoseStack poseStack,
            SubmitNodeCollector collector,
            int lightCoords,
            int overlayCoords,
            boolean hasFoil,
            int outlineColor
    ) {
        if (state == null || state.amount() <= 0 || state.fluid() == Fluids.EMPTY || state.capacity() <= 0) {
            return;
        }

        // Query IClientFluidTypeExtensions for fluid type details
        IClientFluidTypeExtensions extensions = IClientFluidTypeExtensions.of(state.fluid());

        float pct = Math.min(1.0f, Math.max(0.001f, (float) state.amount() / (float) state.capacity()));
        float yMin = 1.05f / 16.0f;
        float yMax = yMin + pct * (14.95f / 16.0f - yMin);
        float xMin = 1.05f / 16.0f;
        float xMax = 14.95f / 16.0f;
        float zMin = 1.05f / 16.0f;
        float zMax = 14.95f / 16.0f;

        TextureAtlasSprite sprite = null;
        int color = 0xFFFFFFFF;

        var fluidModel = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(state.fluid().defaultFluidState());
        if (fluidModel != null && fluidModel.stillMaterial() != null) {
            sprite = fluidModel.stillMaterial().sprite();
        }
        if (sprite == null) {
            var waterModel = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(Fluids.WATER.defaultFluidState());
            if (waterModel != null && waterModel.stillMaterial() != null) {
                sprite = waterModel.stillMaterial().sprite();
            }
        }
        if (sprite == null) return;

        Identifier fluidKey = BuiltInRegistries.FLUID.getKey(state.fluid());
        String path = fluidKey != null ? fluidKey.getPath() : "";
        String namespace = fluidKey != null ? fluidKey.getNamespace() : "";

        if (state.fluid() == Fluids.WATER) {
            color = 0xFF3F76E4;
        } else if (state.fluid() == Fluids.LAVA) {
            color = 0xFFFFFFFF;
        } else if (path.equals("milk") || path.contains("milk")) {
            color = 0xFFFFFFFF;
        } else if ((namespace.equals("sophisticatedcore") && path.contains("xp")) || path.contains("xp") || path.contains("experience")) {
            color = 0xFF55FF22;
        } else if (fluidModel != null && fluidModel.tintSource() != null) {
            color = fluidModel.tintSource().color(state.fluid().defaultFluidState().createLegacyBlock());
        }

        final int renderColor = color;
        final int light = lightCoords;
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

        float uX0 = minU + xMin * (maxU - minU);
        float uX1 = minU + xMax * (maxU - minU);
        float vZ0 = minV + zMin * (maxV - minV);
        float vZ1 = minV + zMax * (maxV - minV);

        float vYTop = minV + (1.0f - yMax) * (maxV - minV);
        float vYBot = minV + (1.0f - yMin) * (maxV - minV);

        // 1. Top Face (Y = yMax, Normal = [0, 1, 0])
        addQuad(pose, consumer,
                xMin, yMax, zMin, uX0, vZ0,
                xMin, yMax, zMax, uX0, vZ1,
                xMax, yMax, zMax, uX1, vZ1,
                xMax, yMax, zMin, uX1, vZ0,
                0, 1, 0, color, light);

        // 2. Bottom Face (Y = yMin, Normal = [0, -1, 0])
        addQuad(pose, consumer,
                xMin, yMin, zMin, uX0, vZ0,
                xMax, yMin, zMin, uX1, vZ0,
                xMax, yMin, zMax, uX1, vZ1,
                xMin, yMin, zMax, uX0, vZ1,
                0, -1, 0, color, light);

        // 3. North Face (Z = zMin, Normal = [0, 0, -1])
        addQuad(pose, consumer,
                xMin, yMin, zMin, uX0, vYBot,
                xMin, yMax, zMin, uX0, vYTop,
                xMax, yMax, zMin, uX1, vYTop,
                xMax, yMin, zMin, uX1, vYBot,
                0, 0, -1, color, light);

        // 4. South Face (Z = zMax, Normal = [0, 0, 1])
        addQuad(pose, consumer,
                xMax, yMin, zMax, uX0, vYBot,
                xMax, yMax, zMax, uX0, vYTop,
                xMin, yMax, zMax, uX1, vYTop,
                xMin, yMin, zMax, uX1, vYBot,
                0, 0, 1, color, light);

        // 5. West Face (X = xMin, Normal = [-1, 0, 0])
        addQuad(pose, consumer,
                xMin, yMin, zMax, uX0, vYBot,
                xMin, yMax, zMax, uX0, vYTop,
                xMin, yMax, zMin, uX1, vYTop,
                xMin, yMin, zMin, uX1, vYBot,
                -1, 0, 0, color, light);

        // 6. East Face (X = xMax, Normal = [1, 0, 0])
        addQuad(pose, consumer,
                xMax, yMin, zMin, uX0, vYBot,
                xMax, yMax, zMin, uX0, vYTop,
                xMax, yMax, zMax, uX1, vYTop,
                xMax, yMin, zMax, uX1, vYBot,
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

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        output.accept(new Vector3f(0f, 0f, 0f));
        output.accept(new Vector3f(1f, 1f, 1f));
    }

    @Nullable
    @Override
    public FluidTankItemState extractArgument(ItemStack stack) {
        if (stack.has(ModDataComponents.STORED_FLUID.get())) {
            FluidStack fs = stack.get(ModDataComponents.STORED_FLUID.get());
            if (fs != null && !fs.isEmpty()) {
                return new FluidTankItemState(fs.getFluid(), fs.getAmount(), FluidTankBlockEntity.BASE_CAPACITY_MB);
            }
        }
        if (stack.has(DataComponents.CUSTOM_DATA)) {
            CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
            if (customData != null) {
                CompoundTag tag = customData.copyTag();
                String fluidId = tag.getStringOr("LockedFluid", "");
                if (!fluidId.isEmpty()) {
                    Fluid fluid = BuiltInRegistries.FLUID.get(Identifier.parse(fluidId))
                            .map(net.minecraft.core.Holder::value)
                            .orElse(Fluids.EMPTY);
                    long amount = tag.getLongOr("StoredAmount", 0L);
                    if (fluid != Fluids.EMPTY && amount > 0) {
                        return new FluidTankItemState(fluid, amount, FluidTankBlockEntity.BASE_CAPACITY_MB);
                    }
                }
            }
        }
        return FluidTankItemState.EMPTY;
    }

    @OnlyIn(Dist.CLIENT)
    public record Unbaked() implements SpecialModelRenderer.Unbaked<FluidTankItemState> {
        public static final MapCodec<FluidTankItemRenderer.Unbaked> MAP_CODEC = MapCodec.unit(new FluidTankItemRenderer.Unbaked());

        @Override
        public MapCodec<FluidTankItemRenderer.Unbaked> type() {
            return MAP_CODEC;
        }

        @Nullable
        @Override
        public SpecialModelRenderer<FluidTankItemState> bake(SpecialModelRenderer.BakingContext context) {
            return new FluidTankItemRenderer();
        }
    }
}
