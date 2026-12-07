package com.cosmicchew.terminalmod.block.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Common descriptor implemented by all multiblock controller blocks so the unified
 * client-side {@code MultiblockSilhouetteRenderer} can project face-aligned 3D
 * placement silhouettes, size presets, and formed-state auto-clearing consistently.
 */
public interface IMultiblockPreviewProvider {
    /**
     * @return {@link MultiblockBlueprintRegistry} structure type constant.
     */
    int getBlueprintStructureType();

    /**
     * @return horizontal facing direction of the placed controller block.
     */
    default Direction getPreviewFacing(BlockState state) {
        return Direction.SOUTH;
    }

    /**
     * @return true once the multiblock structure is validated and formed.
     */
    boolean isPreviewFormed(BlockState state, Level level, BlockPos pos);

    /**
     * @return minimum valid cubic size (or width for fixed-footprint structures).
     */
    default int getMinPreviewSize() {
        return 3;
    }

    /**
     * @return maximum valid cubic size (or width for fixed-footprint structures).
     */
    default int getMaxPreviewSize() {
        return 18;
    }

    /**
     * @return true if Shift+Scroll size stepping is supported.
     */
    default boolean isScalablePreview() {
        return true;
    }
}
