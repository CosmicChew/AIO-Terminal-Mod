package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.block.HolographicProjectorPylonBlock;
import com.cosmicchew.terminalmod.block.entity.HolographicProjectorPylonBlockEntity;
import com.cosmicchew.terminalmod.item.StructureBlueprintData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import net.minecraft.client.Minecraft;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders the shimmering translucent cyan hard-light hologram (Player Decoy, Decoy Turret,
 * or 1:1 walkable Blueprint Hologram projection) from the Holographic Projector Pylon.
 */
public class HolographicProjectorPylonRenderer implements BlockEntityRenderer<HolographicProjectorPylonBlockEntity, HolographicProjectorPylonRenderer.PylonRenderState> {

    public static class PylonRenderState extends BlockEntityRenderState {
        public boolean active = false;
        public int mode = 0;
        public int range = 3;
        public Direction facing = Direction.NORTH;
        public BlockPos pylonPos = BlockPos.ZERO;
        public BlockPos anchorWorldPos = BlockPos.ZERO;
        public Direction bpFacing = Direction.NORTH;
        @Nullable
        public StructureBlueprintData blueprint = null;
        public long completionPulseUntil = 0L;
    }

    public HolographicProjectorPylonRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public AABB getRenderBoundingBox(HolographicProjectorPylonBlockEntity be) {
        if (be.getDecoyMode() == HolographicProjectorPylonBlockEntity.MODE_BLUEPRINT) {
            return AABB.INFINITE;
        }
        return new AABB(be.getBlockPos());
    }

    @Override
    public PylonRenderState createRenderState() { return new PylonRenderState(); }

    @Override
    public void extractRenderState(HolographicProjectorPylonBlockEntity be, PylonRenderState state, float partialTick, Vec3 cameraPos, ModelFeatureRenderer.CrumblingOverlay crumbling) {
        BlockEntityRenderState.extractBase(be, state, crumbling);
        state.active = be.isActivePowered();
        state.mode = be.getDecoyMode();
        state.range = be.getProjectionRange();
        state.facing = be.getBlockState().hasProperty(HolographicProjectorPylonBlock.FACING)
                ? be.getBlockState().getValue(HolographicProjectorPylonBlock.FACING)
                : Direction.NORTH;
        state.pylonPos = be.getBlockPos();
        state.anchorWorldPos = be.getBlueprintAnchorWorldPos();
        state.bpFacing = be.getBlueprintFacing();
        state.blueprint = be.getBlueprintData();
        state.completionPulseUntil = be.getCompletionPulseUntil();
    }

    @Override
    public void submit(PylonRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.active) return;
        double distSq = camera.pos.distanceToSqr(
                state.pylonPos.getX() + 0.5, state.pylonPos.getY() + 0.5, state.pylonPos.getZ() + 0.5);
        if (distSq > 64.0 * 64.0) return;

        long ms = System.currentTimeMillis();
        if (state.mode == HolographicProjectorPylonBlockEntity.MODE_BLUEPRINT && state.blueprint != null) {
            renderBlueprintHologram(state, poseStack, collector, ms);
        }
        // Player Decoy & Decoy Turret holograms are rendered directly on HologramDecoyEntity
        // via HologramDecoyRenderer so they never suffer Pylon BE frustum culling or duplicate silhouettes.
    }

    private static void renderBlueprintHologram(PylonRenderState state, PoseStack poseStack, SubmitNodeCollector collector, long ms) {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null || state.blueprint == null) return;

        var modelSet = mc.getModelManager().getBlockStateModelSet();
        boolean greenPulse = level.getGameTime() <= state.completionPulseUntil;
        int alpha = greenPulse
                ? (120 + Math.round(50.0F * Mth.sin(ms * 0.015F)))
                : (95 + Math.round(25.0F * Mth.sin(ms * 0.008F)));

        List<StructureBlueprintData.WorldBlock> worldBlocks =
                state.blueprint.transformToWorld(state.anchorWorldPos, state.bpFacing);
        if (worldBlocks.isEmpty()) return;

        java.util.Set<BlockPos> unplacedSet = new java.util.HashSet<>(worldBlocks.size());
        List<StructureBlueprintData.WorldBlock> toRender = new ArrayList<>(worldBlocks.size());
        for (var wb : worldBlocks) {
            BlockState existing = level.getBlockState(wb.pos());
            if (!existing.is(wb.state().getBlock()) || greenPulse) {
                unplacedSet.add(wb.pos());
                toRender.add(wb);
            }
        }
        if (toRender.isEmpty()) return;

        RandomSource rand = RandomSource.create(42L);
        List<BlockStateModelPart> parts = new ArrayList<>();

        collector.submitCustomGeometry(poseStack, Sheets.translucentBlockSheet(), (pose, vc) -> {
            QuadInstance qi = new QuadInstance();
            qi.setLightCoords(0x00F000F0);
            qi.setOverlayCoords(OverlayTexture.NO_OVERLAY);
            PoseStack localStack = new PoseStack();

            for (var wb : toRender) {
                BlockState existing = level.getBlockState(wb.pos());
                boolean blocked = !existing.isAir() && !existing.canBeReplaced() && !existing.is(wb.state().getBlock());
                int tint = greenPulse
                        ? ARGB.color(alpha, 74, 222, 128)
                        : (blocked ? ARGB.color(150, 255, 70, 70) : ARGB.color(alpha, 0, 229, 255));

                BlockStateModel model = modelSet.get(wb.state());
                parts.clear();
                model.collectParts(rand, parts);
                qi.setColor(tint);

                float rx = (wb.pos().getX() - state.pylonPos.getX()) + 0.002F;
                float ry = (wb.pos().getY() - state.pylonPos.getY()) + 0.002F;
                float rz = (wb.pos().getZ() - state.pylonPos.getZ()) + 0.002F;

                localStack.pushPose();
                localStack.last().pose().set(pose.pose());
                localStack.last().normal().set(pose.normal());
                localStack.translate(rx, ry, rz);
                localStack.scale(0.996F, 0.996F, 0.996F);
                for (BlockStateModelPart part : parts) {
                    for (Direction dir : Direction.values()) {
                        // Cull interior shared faces between adjacent ghost blocks
                        if (!unplacedSet.contains(wb.pos().relative(dir))) {
                            for (BakedQuad quad : part.getQuads(dir)) vc.putBakedQuad(localStack.last(), quad, qi);
                        }
                    }
                    for (BakedQuad quad : part.getQuads(null)) vc.putBakedQuad(localStack.last(), quad, qi);
                }
                localStack.popPose();
            }
        });
    }
}
