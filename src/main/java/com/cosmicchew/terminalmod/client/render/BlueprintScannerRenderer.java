package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.item.AioBlueprintScannerItem;
import com.cosmicchew.terminalmod.item.StructureBlueprintData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Renders the 3D selection bounding box (Corner 1 -> Corner 2) and rotatable 90-degree
 * translucent placement ghost when holding {@link AioBlueprintScannerItem}.
 */
@EventBusSubscriber(modid = TerminalMod.MODID, value = Dist.CLIENT)
public final class BlueprintScannerRenderer {
    private static Direction previewFacing = Direction.NORTH;

    private BlueprintScannerRenderer() {}

    public static Direction getPreviewFacing() {
        return previewFacing;
    }

    private static ItemStack getHeldScanner(Player player) {
        if (player == null) return ItemStack.EMPTY;
        if (player.getMainHandItem().is(ModItems.AIO_BLUEPRINT_SCANNER.get())
                || player.getMainHandItem().is(ModItems.AIO_BLUEPRINT.get())) return player.getMainHandItem();
        if (player.getOffhandItem().is(ModItems.AIO_BLUEPRINT_SCANNER.get())
                || player.getOffhandItem().is(ModItems.AIO_BLUEPRINT.get())) return player.getOffhandItem();
        return ItemStack.EMPTY;
    }

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.screen != null || !player.isShiftKeyDown()) return;
        ItemStack scanner = getHeldScanner(player);
        if (scanner.isEmpty() || AioBlueprintScannerItem.getBlueprint(scanner) == null) return;
        if (event.getScrollDeltaY() == 0.0) return;

        previewFacing = event.getScrollDeltaY() > 0 ? previewFacing.getClockWise() : previewFacing.getCounterClockWise();
        player.sendOverlayMessage(Component.translatable("aioterminalmod.message.scanner.rotated",
                previewFacing.getName().toUpperCase(Locale.ROOT)).withStyle(ChatFormatting.AQUA));
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentBlocks event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null) return;

        ItemStack scanner = getHeldScanner(player);
        if (scanner.isEmpty()) return;

        BlockPos c1 = AioBlueprintScannerItem.getCorner1(scanner);
        BlockPos c2 = AioBlueprintScannerItem.getCorner2(scanner);
        StructureBlueprintData bp = AioBlueprintScannerItem.getBlueprint(scanner);

        if (c1 == null && bp == null) return;

        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);

        // 1. Selection Box
        if (c1 != null) {
            PoseStack.Pose linePose = poseStack.last();
            VertexConsumer lineVc = bufferSource.getBuffer(RenderTypes.linesTranslucent());
            if (c2 != null) {
                BlockPos min = new BlockPos(Math.min(c1.getX(), c2.getX()), Math.min(c1.getY(), c2.getY()), Math.min(c1.getZ(), c2.getZ()));
                BlockPos max = new BlockPos(Math.max(c1.getX(), c2.getX()), Math.max(c1.getY(), c2.getY()), Math.max(c1.getZ(), c2.getZ()));
                drawRegionBox(lineVc, linePose, min, max, ARGB.color(235, 0, 229, 255), 2.5F);
            } else {
                drawRegionBox(lineVc, linePose, c1, c1, ARGB.color(235, 56, 224, 120), 2.5F);
            }
            bufferSource.endBatch(RenderTypes.linesTranslucent());
        }

        // 2. Captured Blueprint Placement Ghost
        if (bp != null && c1 == null) {
            float partialTick = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
            Vec3 eye = player.getEyePosition(partialTick);
            Vec3 look = player.getLookAngle().normalize();
            Vec3 reachEnd = eye.add(look.scale(8.0));
            BlockHitResult hit = level.clip(new ClipContext(eye, reachEnd, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
            BlockPos anchor = (hit.getType() == HitResult.Type.BLOCK)
                    ? hit.getBlockPos().relative(hit.getDirection())
                    : BlockPos.containing(reachEnd);

            var modelSet = mc.getModelManager().getBlockStateModelSet();
            RandomSource rand = RandomSource.create(109L);
            List<BlockStateModelPart> parts = new ArrayList<>();
            QuadInstance qi = new QuadInstance();
            qi.setLightCoords(0x00F000F0);
            qi.setOverlayCoords(OverlayTexture.NO_OVERLAY);

            VertexConsumer blockVc = bufferSource.getBuffer(Sheets.translucentBlockSheet());
            List<BlockPos> obstructed = new ArrayList<>();
            int maxRender = Math.min(bp.blocks().size(), 1500);
            List<StructureBlueprintData.WorldBlock> worldBlocks = bp.transformToWorld(anchor, previewFacing);

            for (int i = 0; i < Math.min(maxRender, worldBlocks.size()); i++) {
                var wb = worldBlocks.get(i);
                BlockState existing = level.getBlockState(wb.pos());
                boolean blocked = !existing.isAir() && !existing.canBeReplaced();
                if (blocked) obstructed.add(wb.pos());

                BlockStateModel model = modelSet.get(wb.state());
                poseStack.pushPose();
                poseStack.translate(wb.pos().getX(), wb.pos().getY(), wb.pos().getZ());
                PoseStack.Pose bPose = poseStack.last();
                qi.setColor(blocked ? ARGB.color(155, 255, 70, 70) : ARGB.color(120, 175, 235, 255));
                parts.clear();
                rand.setSeed(wb.pos().asLong());
                model.collectParts(rand, parts);
                for (BlockStateModelPart part : parts) {
                    for (Direction d : Direction.values()) {
                        for (BakedQuad quad : part.getQuads(d)) blockVc.putBakedQuad(bPose, quad, qi);
                    }
                    for (BakedQuad quad : part.getQuads(null)) blockVc.putBakedQuad(bPose, quad, qi);
                }
                poseStack.popPose();
            }
            bufferSource.endBatch(Sheets.translucentBlockSheet());

            if (!obstructed.isEmpty()) {
                PoseStack.Pose linePose = poseStack.last();
                VertexConsumer lineVc = bufferSource.getBuffer(RenderTypes.linesTranslucent());
                for (BlockPos op : obstructed) {
                    drawRegionBox(lineVc, linePose, op, op, ARGB.color(220, 255, 60, 60), 2.0F);
                }
                bufferSource.endBatch(RenderTypes.linesTranslucent());
            }
        }

        poseStack.popPose();
    }

    private static void drawRegionBox(VertexConsumer vc, PoseStack.Pose pose, BlockPos min, BlockPos max, int color, float lw) {
        float x0 = min.getX() - 0.01F, y0 = min.getY() - 0.01F, z0 = min.getZ() - 0.01F;
        float x1 = max.getX() + 1.01F, y1 = max.getY() + 1.01F, z1 = max.getZ() + 1.01F;
        line(vc, pose, x0, y0, z0, x1, y0, z0, color, lw);
        line(vc, pose, x1, y0, z0, x1, y0, z1, color, lw);
        line(vc, pose, x1, y0, z1, x0, y0, z1, color, lw);
        line(vc, pose, x0, y0, z1, x0, y0, z0, color, lw);
        line(vc, pose, x0, y1, z0, x1, y1, z0, color, lw);
        line(vc, pose, x1, y1, z0, x1, y1, z1, color, lw);
        line(vc, pose, x1, y1, z1, x0, y1, z1, color, lw);
        line(vc, pose, x0, y1, z1, x0, y1, z0, color, lw);
        line(vc, pose, x0, y0, z0, x0, y1, z0, color, lw);
        line(vc, pose, x1, y0, z0, x1, y1, z0, color, lw);
        line(vc, pose, x1, y0, z1, x1, y1, z1, color, lw);
        line(vc, pose, x0, y0, z1, x0, y1, z1, color, lw);
    }

    private static void line(VertexConsumer vc, PoseStack.Pose pose, float x0, float y0, float z0, float x1, float y1, float z1, int color, float lw) {
        float dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
        float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        float nx = len > 1e-5F ? dx / len : 0.0F;
        float ny = len > 1e-5F ? dy / len : 1.0F;
        float nz = len > 1e-5F ? dz / len : 0.0F;
        vc.addVertex(pose, x0, y0, z0).setColor(color).setNormal(pose, nx, ny, nz).setLineWidth(lw);
        vc.addVertex(pose, x1, y1, z1).setColor(color).setNormal(pose, nx, ny, nz).setLineWidth(lw);
    }
}
