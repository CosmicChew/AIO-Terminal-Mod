package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.network.ReactorDiagnosticPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Backwards-compatible facade delegating to {@link MultiblockSilhouetteRenderer}.
 */
public final class ReactorSilhouetteRenderer {
    public enum BlueprintType { NUCLEAR_REACTOR, POWER_BANK, SPACE_ELEVATOR, STEAM_TURBINE }

    private ReactorSilhouetteRenderer() {}

    private static MultiblockSilhouetteRenderer.BlueprintType toUnified(BlueprintType type) {
        return switch (type) {
            case POWER_BANK -> MultiblockSilhouetteRenderer.BlueprintType.POWER_BANK;
            case SPACE_ELEVATOR -> MultiblockSilhouetteRenderer.BlueprintType.SPACE_ELEVATOR;
            case STEAM_TURBINE -> MultiblockSilhouetteRenderer.BlueprintType.STEAM_TURBINE;
            case NUCLEAR_REACTOR -> MultiblockSilhouetteRenderer.BlueprintType.NUCLEAR_REACTOR;
        };
    }

    public static int getSelectedSize() {
        return MultiblockSilhouetteRenderer.getSelectedSize();
    }

    public static void showGuideAt(Level level, BlockPos portPos) {
        MultiblockSilhouetteRenderer.showGuideAt(level, portPos);
    }

    public static void showGuideAt(Level level, BlockPos portPos, Direction clickedFace) {
        MultiblockSilhouetteRenderer.showGuideAt(level, portPos, clickedFace);
    }

    public static void showGuideAt(Level level, BlockPos portPos, Direction clickedFace, BlueprintType type) {
        MultiblockSilhouetteRenderer.showGuideAt(level, portPos, clickedFace, toUnified(type));
    }

    public static void showSnappedGuideAt(
            Level level,
            BlockPos anchorMin,
            int detectedSize,
            BlockPos controllerOrPortPos,
            Direction facing,
            BlueprintType type
    ) {
        MultiblockSilhouetteRenderer.showSnappedGuideAt(level, anchorMin, detectedSize, controllerOrPortPos, facing, toUnified(type));
    }

    public static boolean toggleGuideAt(Level level, BlockPos portPos, Direction clickedFace, BlueprintType type) {
        return MultiblockSilhouetteRenderer.toggleGuideAt(level, portPos, clickedFace, toUnified(type));
    }

    public static boolean toggleAutoGuideAt(Level level, BlockPos clickedPos, Direction clickedFace, BlueprintType type) {
        return MultiblockSilhouetteRenderer.toggleAutoGuideAt(level, clickedPos, clickedFace, toUnified(type));
    }

    public static boolean toggleForController(Level level, BlockPos pos, BlockState state, Direction fallbackFace) {
        return MultiblockSilhouetteRenderer.toggleForController(level, pos, state, fallbackFace);
    }

    public static void showSpaceElevatorGuideAt(Level level, BlockPos controllerPos, Direction facing) {
        MultiblockSilhouetteRenderer.showSpaceElevatorGuideAt(level, controllerPos, facing);
    }

    public static void clearPinned() {
        MultiblockSilhouetteRenderer.clearPinned();
    }

    public static void onDiagnosticResult(ReactorDiagnosticPayload payload) {
        MultiblockSilhouetteRenderer.onDiagnosticResult(payload);
    }

    public static void drawBoxOutline(VertexConsumer vc, PoseStack.Pose pose, BlockPos pos, float pad, int color, float lineWidth) {
        MultiblockSilhouetteRenderer.drawBoxOutline(vc, pose, pos, pad, color, lineWidth);
    }
}
