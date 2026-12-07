package com.cosmicchew.terminalmod.block.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Shared 3D BFS connected-shell scanner for rectangular shell-based multiblocks.
 */
public final class MultiblockHelper {
    private MultiblockHelper() {}

    public record Bounds(int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
        public int sizeX() {
            return maxX - minX + 1;
        }

        public int sizeY() {
            return maxY - minY + 1;
        }

        public int sizeZ() {
            return maxZ - minZ + 1;
        }

        public BlockPos minPos() {
            return new BlockPos(minX, minY, minZ);
        }

        public int maxSpan() {
            return Math.max(sizeX(), Math.max(sizeY(), sizeZ()));
        }
    }

    /**
     * Performs a 3D BFS connected-shell scan starting from {@code startPos} across all
     * 6-connected blocks matching {@code isShellBlock}, bounded so the discovered box
     * never exceeds {@code maxOuterSize} along X, Y, or Z.
     */
    public static Bounds scanConnectedShell(
            Level level,
            BlockPos startPos,
            int maxOuterSize,
            Predicate<BlockState> isShellBlock
    ) {
        int minX = startPos.getX(), maxX = startPos.getX();
        int minY = startPos.getY(), maxY = startPos.getY();
        int minZ = startPos.getZ(), maxZ = startPos.getZ();

        if (level == null || maxOuterSize < 1 || !isShellBlock.test(level.getBlockState(startPos))) {
            return new Bounds(minX, maxX, minY, maxY, minZ, maxZ);
        }

        int maxVisited = maxOuterSize * maxOuterSize * 6 + 64;
        Set<BlockPos> visited = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        BlockPos root = startPos.immutable();
        visited.add(root);
        queue.add(root);

        while (!queue.isEmpty() && visited.size() < maxVisited) {
            BlockPos cur = queue.poll();
            for (Direction dir : Direction.values()) {
                BlockPos next = cur.relative(dir);
                if (visited.contains(next)) continue;

                int nMinX = Math.min(minX, next.getX());
                int nMaxX = Math.max(maxX, next.getX());
                int nMinY = Math.min(minY, next.getY());
                int nMaxY = Math.max(maxY, next.getY());
                int nMinZ = Math.min(minZ, next.getZ());
                int nMaxZ = Math.max(maxZ, next.getZ());

                if (nMaxX - nMinX + 1 > maxOuterSize
                        || nMaxY - nMinY + 1 > maxOuterSize
                        || nMaxZ - nMinZ + 1 > maxOuterSize) {
                    continue;
                }

                if (isShellBlock.test(level.getBlockState(next))) {
                    visited.add(next);
                    queue.add(next);
                    minX = nMinX;
                    maxX = nMaxX;
                    minY = nMinY;
                    maxY = nMaxY;
                    minZ = nMinZ;
                    maxZ = nMaxZ;
                }
            }
        }

        return new Bounds(minX, maxX, minY, maxY, minZ, maxZ);
    }

    /**
     * Scans the connected shell starting at {@code startPos} to locate any connected
     * controller block matching {@code isControllerBlock}.
     */
    @Nullable
    public static BlockPos findConnectedController(
            Level level,
            BlockPos startPos,
            int maxOuterSize,
            Predicate<BlockState> isShellBlock,
            Predicate<BlockState> isControllerBlock
    ) {
        if (level == null || startPos == null || maxOuterSize < 1) return null;
        BlockState startState = level.getBlockState(startPos);
        if (isControllerBlock.test(startState)) return startPos.immutable();
        if (!isShellBlock.test(startState)) return null;

        int minX = startPos.getX(), maxX = startPos.getX();
        int minY = startPos.getY(), maxY = startPos.getY();
        int minZ = startPos.getZ(), maxZ = startPos.getZ();

        int maxVisited = maxOuterSize * maxOuterSize * 6 + 64;
        Set<BlockPos> visited = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        BlockPos root = startPos.immutable();
        visited.add(root);
        queue.add(root);

        while (!queue.isEmpty() && visited.size() < maxVisited) {
            BlockPos cur = queue.poll();
            for (Direction dir : Direction.values()) {
                BlockPos next = cur.relative(dir);
                if (visited.contains(next)) continue;

                int nMinX = Math.min(minX, next.getX());
                int nMaxX = Math.max(maxX, next.getX());
                int nMinY = Math.min(minY, next.getY());
                int nMaxY = Math.max(maxY, next.getY());
                int nMinZ = Math.min(minZ, next.getZ());
                int nMaxZ = Math.max(maxZ, next.getZ());

                if (nMaxX - nMinX + 1 > maxOuterSize
                        || nMaxY - nMinY + 1 > maxOuterSize
                        || nMaxZ - nMinZ + 1 > maxOuterSize) {
                    continue;
                }

                BlockState st = level.getBlockState(next);
                if (isControllerBlock.test(st)) {
                    return next;
                }
                if (isShellBlock.test(st)) {
                    visited.add(next);
                    queue.add(next);
                    minX = nMinX;
                    maxX = nMaxX;
                    minY = nMinY;
                    maxY = nMaxY;
                    minZ = nMinZ;
                    maxZ = nMaxZ;
                }
            }
        }

        return null;
    }

    public static Bounds findShellBounds(
            Level level,
            BlockPos controllerPos,
            int maxSize,
            Predicate<BlockState> isShellBlock
    ) {
        return scanConnectedShell(level, controllerPos, maxSize, isShellBlock);
    }
}
