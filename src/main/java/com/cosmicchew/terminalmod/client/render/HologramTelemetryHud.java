package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.HolographicProjectorPylonBlockEntity;
import com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.item.StructureBlueprintData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Real-time Holographic Build Telemetry HUD overlay for the AIO Mek Suit Helmet.
 * Raycasts up to 32 blocks against active Holographic Projector Pylons and their
 * 1:1 projected ghost blocks, displaying completion progress, active robots, and top missing materials.
 */
@EventBusSubscriber(modid = TerminalMod.MODID, value = Dist.CLIENT)
public final class HologramTelemetryHud {
    private static final double GAZE_REACH = 32.0;
    private static final int SCAN_RADIUS = 48;

    private record MissingEntry(ItemStack stack, int count) {}

    private record TelemetrySnapshot(
            BlockPos pylonPos,
            String structureName,
            int placed,
            int total,
            int activeBots,
            List<MissingEntry> missing
    ) {}

    @Nullable
    private static TelemetrySnapshot cachedSnapshot = null;
    @Nullable
    private static BlockPos hoveredGhostPos = null;
    private static float fadeAlpha = 0.0F;

    private HologramTelemetryHud() {}

    public static boolean isHelmetTelemetryActive(Player player) {
        if (player == null) return false;
        ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
        if (!(helmet.getItem() instanceof AioMekArmorItem)) return false;
        return player.getAbilities().instabuild || AioMekArmorItem.getStoredEnergy(helmet) > 0;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null || mc.screen != null || !isHelmetTelemetryActive(player)) {
            cachedSnapshot = null;
            hoveredGhostPos = null;
            fadeAlpha = Math.max(0.0F, fadeAlpha - 0.15F);
            return;
        }

        if (player.tickCount % 5 == 0) {
            updateGazeTarget(player, level);
        }

        if (cachedSnapshot != null) {
            fadeAlpha = Math.min(1.0F, fadeAlpha + 0.18F);
        } else {
            fadeAlpha = Math.max(0.0F, fadeAlpha - 0.12F);
        }
    }

    private static void updateGazeTarget(Player player, Level level) {
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = player.getLookAngle().normalize();
        Vec3 reachEnd = eye.add(look.scale(GAZE_REACH));

        double bestDistSq = GAZE_REACH * GAZE_REACH + 1.0;
        HolographicProjectorPylonBlockEntity bestPylon = null;
        BlockPos bestGhost = null;

        // 1. Check direct physical block hit on a Holographic Projector Pylon
        BlockHitResult hit = level.clip(new ClipContext(eye, reachEnd, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.BLOCK) {
            if (level.getBlockEntity(hit.getBlockPos()) instanceof HolographicProjectorPylonBlockEntity pylon
                    && pylon.isBlueprintModeActive()) {
                bestDistSq = eye.distanceToSqr(hit.getLocation());
                bestPylon = pylon;
            }
        }

        // 2. Check ghost blocks of nearby active Blueprint Hologram pylons
        BlockPos center = player.blockPosition();
        int minCx = (center.getX() - SCAN_RADIUS) >> 4;
        int maxCx = (center.getX() + SCAN_RADIUS) >> 4;
        int minCz = (center.getZ() - SCAN_RADIUS) >> 4;
        int maxCz = (center.getZ() + SCAN_RADIUS) >> 4;

        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                var chunk = level.getChunk(cx, cz);
                for (var be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof HolographicProjectorPylonBlockEntity pylon) || !pylon.isBlueprintModeActive()) {
                        continue;
                    }
                    StructureBlueprintData bp = pylon.getBlueprintData();
                    if (bp == null) continue;
                    var worldBlocks = bp.transformToWorld(pylon.getBlueprintAnchorWorldPos(), pylon.getBlueprintFacing());
                    for (var wb : worldBlocks) {
                        BlockState existing = level.getBlockState(wb.pos());
                        if (existing.is(wb.state().getBlock())) continue;
                        var clipOpt = new AABB(wb.pos()).clip(eye, reachEnd);
                        if (clipOpt.isPresent()) {
                            double dSq = eye.distanceToSqr(clipOpt.get());
                            if (dSq < bestDistSq) {
                                bestDistSq = dSq;
                                bestPylon = pylon;
                                bestGhost = wb.pos();
                            }
                        }
                    }
                }
            }
        }

        if (bestPylon == null) {
            cachedSnapshot = null;
            hoveredGhostPos = null;
            return;
        }

        hoveredGhostPos = bestGhost;
        StructureBlueprintData bp = bestPylon.getBlueprintData();
        if (bp == null) {
            cachedSnapshot = null;
            return;
        }

        var worldBlocks = bp.transformToWorld(bestPylon.getBlueprintAnchorWorldPos(), bestPylon.getBlueprintFacing());
        int total = worldBlocks.size();
        int placed = 0;
        Map<Item, Integer> missingCounts = new LinkedHashMap<>();
        for (var wb : worldBlocks) {
            BlockState existing = level.getBlockState(wb.pos());
            if (existing.is(wb.state().getBlock())) {
                placed++;
            } else {
                Item item = wb.state().getBlock().asItem();
                missingCounts.merge(item, 1, Integer::sum);
            }
        }

        List<MissingEntry> missing = new ArrayList<>();
        for (var e : missingCounts.entrySet()) {
            missing.add(new MissingEntry(new ItemStack(e.getKey()), e.getValue()));
        }
        missing.sort(Comparator.comparingInt(MissingEntry::count).reversed());

        BlockPos pylonPos = bestPylon.getBlockPos();
        int bots = 0;
        AABB botBox = new AABB(pylonPos).inflate(64.0);
        for (AioConstructorRobotEntity bot : level.getEntitiesOfClass(AioConstructorRobotEntity.class, botBox)) {
            var opt = bot.getActiveHologramPylonPos();
            if (opt.isPresent() && opt.get().equals(pylonPos)) {
                bots++;
            }
        }

        cachedSnapshot = new TelemetrySnapshot(pylonPos, bp.name(), placed, total, bots, missing);
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentBlocks event) {
        if (hoveredGhostPos == null || fadeAlpha <= 0.05F) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        Vec3 cam = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack poseStack = event.getPoseStack();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();

        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);
        VertexConsumer lineBuf = bufferSource.getBuffer(RenderTypes.linesTranslucent());
        int a = Math.round(230 * fadeAlpha);
        ReactorSilhouetteRenderer.drawBoxOutline(
                lineBuf, poseStack.last(), hoveredGhostPos, 0.01F, ARGB.color(a, 125, 245, 255), 2.5F);
        bufferSource.endBatch(RenderTypes.linesTranslucent());
        poseStack.popPose();
    }

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null) return;
        TelemetrySnapshot snap = cachedSnapshot;
        if (snap == null || fadeAlpha <= 0.05F) return;

        int screenH = mc.getWindow().getGuiScaledHeight();
        int visibleItems = Math.min(5, snap.missing().size());
        boolean complete = snap.placed() >= snap.total() && snap.total() > 0;
        int extraRows = complete ? 1 : (visibleItems + (snap.missing().size() > 5 ? 1 : 0));

        int w = 188;
        int h = 44 + extraRows * 18;
        int x = 12;
        int y = Math.max(16, (screenH - h) / 2);

        int bgAlpha = Math.round(205 * fadeAlpha);
        int borderAlpha = Math.round(255 * fadeAlpha);
        int bgCol = (bgAlpha << 24) | 0x101622;
        int borderCol = (borderAlpha << 24) | (complete ? 0x4ADE80 : 0x00E5FF);

        graphics.fill(x, y, x + w, y + h, bgCol);
        drawOutline(graphics, x, y, w, h, borderCol);
        graphics.fill(x + 2, y + 2, x + w - 2, y + 4, borderCol);

        // Header
        String title = snap.structureName();
        if (title.length() > 24) title = title.substring(0, 23) + ".";
        graphics.text(mc.font, "[HOLOGRAM TELEMETRY]", x + 6, y + 7, 0xFF00E5FF, false);
        graphics.text(mc.font, title, x + 6, y + 17, 0xFFE2E8F0, false);

        // Progress bar
        float pct = snap.total() > 0 ? (snap.placed() * 100.0F) / snap.total() : 0.0F;
        int bx = x + 6, by = y + 28, bw = w - 12, bh = 6;
        graphics.fill(bx, by, bx + bw, by + bh, 0xFF0A0E14);
        drawOutline(graphics, bx - 1, by - 1, bw + 2, bh + 2, 0xFF2A3548);
        int fill = Math.round(bw * Mth.clamp(pct / 100.0F, 0.0F, 1.0F));
        if (fill > 0) {
            graphics.fill(bx, by, bx + fill, by + bh, complete ? 0xFF4ADE80 : 0xFF00E5FF);
        }

        String stats = String.format(Locale.US, "%.1f%% (%d/%d) | Bots: %d",
                pct, snap.placed(), snap.total(), snap.activeBots());
        graphics.text(mc.font, stats, x + 6, y + 37, 0xFF7DD3FC, false);

        if (complete) {
            graphics.text(mc.font, "Structure Complete!", x + 6, y + 49, 0xFF4ADE80, false);
        } else {
            int rowY = y + 48;
            for (int i = 0; i < visibleItems; i++) {
                MissingEntry me = snap.missing().get(i);
                graphics.item(me.stack(), x + 6, rowY);
                String name = me.stack().getHoverName().getString();
                if (name.length() > 17) name = name.substring(0, 16) + ".";
                graphics.text(mc.font, name, x + 26, rowY + 4, 0xFFE2E8F0, false);
                String qty = "x" + me.count();
                graphics.text(mc.font, qty, x + w - 6 - mc.font.width(qty), rowY + 4, 0xFFFCA5A5, false);
                rowY += 18;
            }
            if (snap.missing().size() > 5) {
                graphics.text(mc.font, "...and " + (snap.missing().size() - 5) + " more",
                        x + 6, rowY + 4, 0xFF94A3B8, false);
            }
        }
    }

    private static void drawOutline(GuiGraphicsExtractor g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c);
        g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y + 1, x + 1, y + h - 1, c);
        g.fill(x + w - 1, y + 1, x + w, y + h - 1, c);
    }
}
