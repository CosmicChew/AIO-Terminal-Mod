package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.block.entity.SteamTurbineControllerBlockEntity;
import com.cosmicchew.terminalmod.init.ModBlocks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.extensions.IBlockEntityRendererExtension;

/**
 * Dynamically renders a unified industrial turbine impeller assembly inside a formed
 * Steam Turbine multiblock: a thick central rotary drive shaft with bearing collars
 * and large, pitched radial airfoil blades sweeping through the surrounding air chamber.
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
        state.tiers.clear();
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
        int minX = be.getMbMinX(), maxX = be.getMbMaxX();
        int minY = be.getMbMinY(), maxY = be.getMbMaxY();
        int minZ = be.getMbMinZ(), maxZ = be.getMbMaxZ();

        int shaftX = (minX + maxX) / 2;
        int shaftZ = (minZ + maxZ) / 2;

        // Locate actual central rotor column if placed at another interior coordinate
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        boolean foundAtMid = false;
        for (int y = minY + 1; y < maxY; y++) {
            cursor.set(shaftX, y, shaftZ);
            if (level.getBlockState(cursor).is(ModBlocks.TURBINE_ROTOR_BLADE.get())) {
                foundAtMid = true;
                break;
            }
        }
        if (!foundAtMid) {
            outer:
            for (int y = minY + 1; y < maxY; y++) {
                for (int x = minX + 1; x < maxX; x++) {
                    for (int z = minZ + 1; z < maxZ; z++) {
                        cursor.set(x, y, z);
                        if (level.getBlockState(cursor).is(ModBlocks.TURBINE_ROTOR_BLADE.get())) {
                            shaftX = x;
                            shaftZ = z;
                            break outer;
                        }
                    }
                }
            }
        }

        state.centerX = (shaftX + 0.5F) - ctrlPos.getX();
        state.centerZ = (shaftZ + 0.5F) - ctrlPos.getZ();

        // Compute safe blade tip radius inside the sealed interior walls around the shaft
        float clearWest = shaftX - minX - 0.5F;
        float clearEast = maxX - shaftX - 0.5F;
        float clearNorth = shaftZ - minZ - 0.5F;
        float clearSouth = maxZ - shaftZ - 0.5F;
        float minWallClearance = Math.min(Math.min(clearWest, clearEast), Math.min(clearNorth, clearSouth));
        state.bladeTipRadius = Math.min(1.85F, Math.max(0.45F, minWallClearance - 0.15F));

        for (int y = minY + 1; y < maxY; y++) {
            cursor.set(shaftX, y, shaftZ);
            if (!level.getBlockState(cursor).is(ModBlocks.TURBINE_ROTOR_BLADE.get())) {
                continue;
            }
            // Only render wide radial blades on tiers where the surrounding 3x3 ring is clear air
            boolean clearRing = minWallClearance >= 1.0F;
            if (clearRing) {
                ringCheck:
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dz == 0) continue;
                        cursor.set(shaftX + dx, y, shaftZ + dz);
                        BlockState adj = level.getBlockState(cursor);
                        if (!adj.isAir()) {
                            clearRing = false;
                            break ringCheck;
                        }
                    }
                }
            }
            state.tiers.add(new SteamTurbineRenderState.RotorTier(y - ctrlPos.getY(), clearRing));
        }

        if (!state.tiers.isEmpty()) {
            BlockPos samplePos = new BlockPos(shaftX, ctrlPos.getY() + state.tiers.get(0).relY(), shaftZ);
            state.lightCoords = LevelRenderer.getLightCoords(level, samplePos);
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
        if (!state.formed || state.tiers.isEmpty()) return;

        var modelSet = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
        TextureAtlasSprite shaftSprite = modelSet.get(ModBlocks.TURBINE_CASING.get().defaultBlockState()).particleMaterial().sprite();
        TextureAtlasSprite bladeSprite = modelSet.get(ModBlocks.TURBINE_ROTOR_BLADE.get().defaultBlockState()).particleMaterial().sprite();

        final int light = Math.max(state.lightCoords, 0x00B000B0);
        final float tipR = state.bladeTipRadius;

        for (int tierIdx = 0; tierIdx < state.tiers.size(); tierIdx++) {
            SteamTurbineRenderState.RotorTier tier = state.tiers.get(tierIdx);

            poseStack.pushPose();
            poseStack.translate(state.centerX, tier.relY() + 0.5, state.centerZ);
            poseStack.mulPose(Axis.YP.rotationDegrees(state.spinAngle));

            // 1. Central Rotary Drive Shaft (6x16x6 px) + Bearing Collars (8x2x8 px)
            collector.submitCustomGeometry(poseStack, Sheets.cutoutBlockSheet(), (pose, vc) -> {
                addTexturedBox(pose, vc, shaftSprite, -0.1875F, -0.5F, -0.1875F, 0.1875F, 0.5F, 0.1875F, 0xFFE6ECF2, light);
                addTexturedBox(pose, vc, shaftSprite, -0.25F, -0.5F, -0.25F, 0.25F, -0.375F, 0.25F, 0xFF9EA8B4, light);
                addTexturedBox(pose, vc, shaftSprite, -0.25F, 0.375F, -0.25F, 0.25F, 0.5F, 0.25F, 0xFF9EA8B4, light);
            });

            // 2. Large Radial Airfoil Blades (4 blades at 90 deg, staggered 45 deg on alternate tiers)
            if (tier.renderBlades()) {
                if ((tierIdx & 1) == 1) {
                    poseStack.mulPose(Axis.YP.rotationDegrees(45.0F));
                }
                for (int b = 0; b < 4; b++) {
                    poseStack.pushPose();
                    poseStack.mulPose(Axis.YP.rotationDegrees(b * 90.0F));
                    poseStack.mulPose(Axis.XP.rotationDegrees(25.0F));

                    collector.submitCustomGeometry(poseStack, Sheets.cutoutBlockSheet(), (pose, vc) -> {
                        // Root mounting flange
                        addTexturedBox(pose, vc, shaftSprite, 0.18F, -0.055F, -0.14F, 0.36F, 0.055F, 0.14F, 0xFFAAB4C0, light);
                        // Main wide airfoil blade
                        float mainEnd = Math.max(0.45F, tipR - 0.16F);
                        addTexturedBox(pose, vc, bladeSprite, 0.34F, -0.032F, -0.20F, mainEnd, 0.032F, 0.20F, 0xFFF2F6FA, light);
                        // Reinforced leading-edge titanium rib
                        addTexturedBox(pose, vc, bladeSprite, 0.34F, -0.042F, -0.22F, Math.max(0.47F, tipR - 0.10F), 0.042F, -0.13F, 0xFFFFFFFF, light);
                        // Tapered wingtip
                        addTexturedBox(pose, vc, bladeSprite, mainEnd - 0.02F, -0.022F, -0.13F, tipR, 0.022F, 0.13F, 0xFFD8E0EA, light);
                    });

                    poseStack.popPose();
                }
            }

            poseStack.popPose();
        }
    }

    private static void addTexturedBox(PoseStack.Pose pose, VertexConsumer vc, TextureAtlasSprite sprite,
                                       float x0, float y0, float z0, float x1, float y1, float z1,
                                       int color, int light) {
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();

        // Top (+Y)
        quad(pose, vc, x0, y1, z0, u0, v0, x0, y1, z1, u0, v1, x1, y1, z1, u1, v1, x1, y1, z0, u1, v0, 0, 1, 0, color, light);
        // Bottom (-Y)
        quad(pose, vc, x0, y0, z0, u0, v0, x1, y0, z0, u1, v0, x1, y0, z1, u1, v1, x0, y0, z1, u0, v1, 0, -1, 0, color, light);
        // North (-Z)
        quad(pose, vc, x0, y0, z0, u0, v1, x0, y1, z0, u0, v0, x1, y1, z0, u1, v0, x1, y0, z0, u1, v1, 0, 0, -1, color, light);
        // South (+Z)
        quad(pose, vc, x1, y0, z1, u0, v1, x1, y1, z1, u0, v0, x0, y1, z1, u1, v0, x0, y0, z1, u1, v1, 0, 0, 1, color, light);
        // West (-X)
        quad(pose, vc, x0, y0, z1, u0, v1, x0, y1, z1, u0, v0, x0, y1, z0, u1, v0, x0, y0, z0, u1, v1, -1, 0, 0, color, light);
        // East (+X)
        quad(pose, vc, x1, y0, z0, u0, v1, x1, y1, z0, u0, v0, x1, y1, z1, u1, v0, x1, y0, z1, u1, v1, 1, 0, 0, color, light);
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vc,
                             float x0, float y0, float z0, float u0, float v0,
                             float x1, float y1, float z1, float u1, float v1,
                             float x2, float y2, float z2, float u2, float v2,
                             float x3, float y3, float z3, float u3, float v3,
                             float nx, float ny, float nz, int color, int light) {
        vc.addVertex(pose, x0, y0, z0).setColor(color).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(color).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(color).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(color).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
