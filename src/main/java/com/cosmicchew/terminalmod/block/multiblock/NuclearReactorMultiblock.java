package com.cosmicchew.terminalmod.block.multiblock;

import com.cosmicchew.terminalmod.block.NuclearReactorBlock;
import com.cosmicchew.terminalmod.block.ReactorControlRodBlock;
import com.cosmicchew.terminalmod.block.ReactorCopperBusbarBlock;
import com.cosmicchew.terminalmod.block.ReactorFuelRodBlock;
import com.cosmicchew.terminalmod.block.ReactorPortBlock;
import com.cosmicchew.terminalmod.block.entity.NuclearReactorBlockEntity;
import com.cosmicchew.terminalmod.init.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.List;

/**
 * Variable-size Multiblock Nuclear Reactor validator supporting 3x3x3 up to 18x18x18 rectangular structures.
 * - 3x3x3 starter core: 1 Fuel Rod Assembly in the center.
 * - Larger reactors (>3x3x3): full-height checkerboard Fuel Rod columns ((lx+lz)%2 == 0) with minimum count
 *   ceil((W_in * D_in) / 3.0), optional full-height Graphite Moderator columns ((lx+lz)%2 == 1),
 *   and open interior air spaces for Heavy Water coolant.
 */
public final class NuclearReactorMultiblock {
    public static final int MIN_SIZE = 3;
    public static final int MAX_SIZE = 18;

    private static final TagKey<Block> C_GRAPHITE_STORAGE_BLOCKS =
            TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "storage_blocks/graphite"));

    public record DiagnosticIssue(BlockPos pos, String expected, boolean invalidInterior) {}

    public record ValidationResult(
            boolean valid,
            int minX,
            int minY,
            int minZ,
            int maxX,
            int maxY,
            int maxZ,
            int sizeX,
            int sizeY,
            int sizeZ,
            int fuelRods,
            int fuelRodColumns,
            int adjacentGraphite,
            int controlRods,
            int busbars,
            List<BlockPos> portPositions,
            List<BlockPos> shellPositions,
            List<DiagnosticIssue> issues,
            String message
    ) {
        public static ValidationResult invalid(String msg) {
            return new ValidationResult(false, 0, 0, 0, 0, 0, 0, 1, 1, 1,
                    0, 0, 0, 0, 0, List.of(), List.of(), List.of(), msg);
        }

        public static ValidationResult invalid(String msg, List<DiagnosticIssue> issues) {
            return new ValidationResult(false, 0, 0, 0, 0, 0, 0, 1, 1, 1,
                    0, 0, 0, 0, 0, List.of(), List.of(), issues, msg);
        }

        /**
         * Scales base FE/t with total valid Fuel Rod blocks (+25% per rod beyond the 1st)
         * and +20% neutron moderation bonus per orthogonally adjacent Graphite Moderator block.
         */
        public double computeOutputMultiplier() {
            if (!valid) return 1.0;
            double rodScale = 1.0 + Math.max(0, fuelRods - 1) * 0.25;
            double moderationBonus = 1.0 + (adjacentGraphite * com.cosmicchew.terminalmod.config.ServerConfig.getGraphiteModerationBonusPerBlock()) + (controlRods * 0.05) + (busbars * 0.03);
            return rodScale * moderationBonus * com.cosmicchew.terminalmod.config.ServerConfig.getReactorFeOutputMultiplier();
        }

        public int computeCoolantCapacity() {
            if (!valid) return 16_000;
            int interiorVol = Math.max(1, (sizeX - 2) * (sizeY - 2) * (sizeZ - 2));
            return (int) Math.min(10_000_000L, 16_000L + (long) interiorVol * 4_000L);
        }
    }

    private NuclearReactorMultiblock() {}

    private static String foundBlockName(BlockState st) {
        return st.isAir() ? "Air" : st.getBlock().getName().getString();
    }

    public static boolean isCasing(BlockState state) {
        return state.is(ModBlocks.REACTOR_CASING.get());
    }

    public static boolean isGlass(BlockState state) {
        return state.is(ModBlocks.REACTOR_GLASS.get());
    }

    public static boolean isGraphite(BlockState state) {
        return state.is(ModBlocks.GRAPHITE_MODERATOR.get()) || state.is(C_GRAPHITE_STORAGE_BLOCKS);
    }

    public static boolean isShellBlock(BlockState state) {
        Block b = state.getBlock();
        return isCasing(state)
                || isGlass(state)
                || b instanceof ReactorPortBlock
                || b instanceof com.cosmicchew.terminalmod.block.ReactorSteamPortBlock
                || b instanceof NuclearReactorBlock
                || b instanceof ReactorControlRodBlock;
    }

    public static void notifyNearbyReactors(Level level, BlockPos changedPos) {
        if (level == null || level.isClientSide() || changedPos == null) return;
        int minChunkX = (changedPos.getX() - MAX_SIZE) >> 4;
        int maxChunkX = (changedPos.getX() + MAX_SIZE) >> 4;
        int minChunkZ = (changedPos.getZ() - MAX_SIZE) >> 4;
        int maxChunkZ = (changedPos.getZ() + MAX_SIZE) >> 4;

        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof NuclearReactorBlockEntity reactor) {
                        BlockPos rp = reactor.getBlockPos();
                        if (Math.abs(rp.getX() - changedPos.getX()) <= MAX_SIZE
                                && Math.abs(rp.getY() - changedPos.getY()) <= MAX_SIZE
                                && Math.abs(rp.getZ() - changedPos.getZ()) <= MAX_SIZE) {
                            reactor.revalidateMultiblock();
                        }
                    }
                }
            }
        }
    }

    public static ValidationResult validate(Level level, BlockPos controllerPos) {
        return validateInternal(level, controllerPos, false);
    }

    public static ValidationResult validateWithDiagnostics(Level level, BlockPos originPos) {
        return validateInternal(level, originPos, true);
    }

    private static ValidationResult validateInternal(Level level, BlockPos originPos, boolean collectAllDiagnostics) {
        if (level == null) return ValidationResult.invalid("No level");

        int maxOuter = Math.max(MAX_SIZE, com.cosmicchew.terminalmod.config.ServerConfig.getMaxReactorOuterSize());
        MultiblockHelper.Bounds bounds = MultiblockHelper.findShellBounds(
                level, originPos, maxOuter, NuclearReactorMultiblock::isShellBlock);
        int minX = bounds.minX(), maxX = bounds.maxX();
        int minY = bounds.minY(), maxY = bounds.maxY();
        int minZ = bounds.minZ(), maxZ = bounds.maxZ();

        int sizeX = bounds.sizeX();
        int sizeY = bounds.sizeY();
        int sizeZ = bounds.sizeZ();

        if (sizeX < MIN_SIZE || sizeY < MIN_SIZE || sizeZ < MIN_SIZE) {
            if (!collectAllDiagnostics) {
                return ValidationResult.invalid("Standalone 1x1x1 mode (build 3x3x3 to 18x18x18 shell for multiblock)");
            }
            List<DiagnosticIssue> issues = new ArrayList<>();
            int pMinX = originPos.getX() - 1;
            int pMaxX = originPos.getX() + 1;
            int pMinY = originPos.getY();
            int pMaxY = originPos.getY() + 2;
            int pMinZ = originPos.getZ() - 1;
            int pMaxZ = originPos.getZ() + 1;
            for (int x = pMinX; x <= pMaxX; x++) {
                for (int y = pMinY; y <= pMaxY; y++) {
                    for (int z = pMinZ; z <= pMaxZ; z++) {
                        BlockPos pos = new BlockPos(x, y, z);
                        BlockState st = level.getBlockState(pos);
                        boolean onX = (x == pMinX || x == pMaxX);
                        boolean onY = (y == pMinY || y == pMaxY);
                        boolean onZ = (z == pMinZ || z == pMaxZ);
                        int edgeCount = (onX ? 1 : 0) + (onY ? 1 : 0) + (onZ ? 1 : 0);
                        if (edgeCount >= 2 && !isCasing(st)) {
                            issues.add(new DiagnosticIssue(pos, "Reactor Casing", false));
                        } else if (edgeCount == 1 && !isShellBlock(st)) {
                            issues.add(new DiagnosticIssue(pos, "Reactor Casing / Glass / Port", false));
                        } else if (edgeCount == 0 && !(st.getBlock() instanceof ReactorFuelRodBlock)) {
                            issues.add(new DiagnosticIssue(pos, "Fuel Rod Assembly", true));
                        }
                    }
                }
            }
            return ValidationResult.invalid("Shell smaller than 3x3x3 minimum (build 3x3x3 to 18x18x18)", issues);
        }

        if (sizeX > maxOuter || sizeY > maxOuter || sizeZ > maxOuter) {
            return ValidationResult.invalid("Structure exceeds server max " + maxOuter + "x" + maxOuter + "x" + maxOuter + " dimensions");
        }

        int controllers = 0;
        int controlRods = 0;
        int busbars = 0;
        List<BlockPos> ports = new ArrayList<>();
        List<BlockPos> shellPositions = new ArrayList<>();
        List<DiagnosticIssue> issues = new ArrayList<>();
        String firstFailureMsg = null;

        // 1. Validate Outer Shell (Edges + Faces)
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    boolean onX = (x == minX || x == maxX);
                    boolean onY = (y == minY || y == maxY);
                    boolean onZ = (z == minZ || z == maxZ);
                    int edgeCount = (onX ? 1 : 0) + (onY ? 1 : 0) + (onZ ? 1 : 0);
                    if (edgeCount == 0) continue;

                    cursor.set(x, y, z);
                    BlockState st = level.getBlockState(cursor);

                    if (edgeCount >= 2) {
                        if (!isCasing(st)) {
                            String msg = "Frame edge at " + x + "," + y + "," + z + " must be Reactor Casing";
                            if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
                            if (firstFailureMsg == null) firstFailureMsg = msg;
                            issues.add(new DiagnosticIssue(cursor.immutable(), "Reactor Casing (found " + foundBlockName(st) + ")", false));
                        } else {
                            shellPositions.add(cursor.immutable());
                        }
                    } else {
                        if (y == minY && isGlass(st)) {
                            String msg = "Floor at " + x + "," + y + "," + z + " cannot be Glass";
                            if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
                            if (firstFailureMsg == null) firstFailureMsg = msg;
                            issues.add(new DiagnosticIssue(cursor.immutable(), "Reactor Casing (found " + foundBlockName(st) + ")", false));
                            continue;
                        }
                        if (!isShellBlock(st)) {
                            String msg = "Shell face at " + x + "," + y + "," + z + " is incomplete";
                            if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
                            if (firstFailureMsg == null) firstFailureMsg = msg;
                            issues.add(new DiagnosticIssue(cursor.immutable(), "Reactor Casing / Glass / Port (found " + foundBlockName(st) + ")", false));
                            continue;
                        }
                        shellPositions.add(cursor.immutable());
                        if (st.getBlock() instanceof NuclearReactorBlock) {
                            controllers++;
                            if (controllers > 1) {
                                String msg = "Only 1 Nuclear Reactor Controller allowed per multiblock";
                                if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
                                if (firstFailureMsg == null) firstFailureMsg = msg;
                                issues.add(new DiagnosticIssue(cursor.immutable(), "Remove extra Controller", false));
                            }
                        } else if (st.getBlock() instanceof ReactorPortBlock
                                || st.getBlock() instanceof com.cosmicchew.terminalmod.block.ReactorSteamPortBlock) {
                            ports.add(cursor.immutable());
                        } else if (st.getBlock() instanceof ReactorControlRodBlock) {
                            controlRods++;
                        }
                    }
                }
            }
        }

        // 2. Validate Interior Columns
        int wIn = sizeX - 2;
        int hIn = sizeY - 2;
        int dIn = sizeZ - 2;
        int minIntX = minX + 1, maxIntX = maxX - 1;
        int minIntY = minY + 1, maxIntY = maxY - 1;
        int minIntZ = minZ + 1, maxIntZ = maxZ - 1;
        boolean isStarter3x3x3 = (sizeX == 3 && sizeY == 3 && sizeZ == 3);

        int fuelRods = 0;
        int fuelRodColumns = 0;
        int adjacentGraphite = 0;

        for (int x = minIntX; x <= maxIntX; x++) {
            for (int z = minIntZ; z <= maxIntZ; z++) {
                int lx = x - minIntX;
                int lz = z - minIntZ;
                boolean fuelParity = ((lx + lz) % 2 == 0);

                int colRods = 0;
                int colGraphite = 0;
                int colCapsTop = 0;
                int colBusbarsTop = 0;
                BlockPos firstBadInCol = null;
                String badReason = null;

                for (int y = minIntY; y <= maxIntY; y++) {
                    cursor.set(x, y, z);
                    BlockState st = level.getBlockState(cursor);
                    Block b = st.getBlock();

                    if (b instanceof ReactorFuelRodBlock) {
                        colRods++;
                        for (Direction d : Direction.Plane.HORIZONTAL) {
                            if (isGraphite(level.getBlockState(cursor.relative(d)))) {
                                adjacentGraphite++;
                            }
                        }
                    } else if (isGraphite(st)) {
                        colGraphite++;
                    } else if (b instanceof ReactorControlRodBlock) {
                        if (y == maxIntY) {
                            colCapsTop++;
                            controlRods++;
                        } else {
                            if (firstBadInCol == null) {
                                firstBadInCol = cursor.immutable();
                                badReason = "Control Rod Cap only allowed at top of column";
                            }
                        }
                    } else if (b instanceof ReactorCopperBusbarBlock) {
                        if (y == maxIntY) {
                            colBusbarsTop++;
                            busbars++;
                        } else {
                            if (firstBadInCol == null) {
                                firstBadInCol = cursor.immutable();
                                badReason = "Copper Busbar only allowed at top of interior";
                            }
                        }
                    } else if (!st.isAir()) {
                        if (firstBadInCol == null) {
                            firstBadInCol = cursor.immutable();
                            badReason = "Remove invalid interior block";
                        }
                    }
                }

                if (firstBadInCol != null) {
                    if (!collectAllDiagnostics) return ValidationResult.invalid(badReason + " at " + firstBadInCol.toShortString());
                    if (firstFailureMsg == null) firstFailureMsg = badReason + " at " + firstBadInCol.toShortString();
                    issues.add(new DiagnosticIssue(firstBadInCol, badReason, true));
                    continue;
                }

                if (isStarter3x3x3) {
                    fuelRods += colRods;
                    if (colRods > 0) fuelRodColumns++;
                    continue;
                }

                // Larger reactors (>3x3x3): enforce full-height columns & checkerboard parity
                boolean hasAnyAssembly = (colRods > 0 || colGraphite > 0);
                if (!hasAnyAssembly) continue; // Open coolant air cavity

                if (colRods > 0 && colGraphite > 0) {
                    String msg = "Mixed Fuel Rod and Graphite in column (" + x + "," + z + ")";
                    if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
                    if (firstFailureMsg == null) firstFailureMsg = msg;
                    issues.add(new DiagnosticIssue(new BlockPos(x, minIntY, z), "Do not mix Fuel Rod & Graphite in one column", true));
                } else if (colRods > 0) {
                    if (!fuelParity) {
                        String msg = "Checkerboard: Fuel Rod column at (" + x + "," + z + ") must be on even (x+z)%2==0 tile";
                        if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
                        if (firstFailureMsg == null) firstFailureMsg = msg;
                        issues.add(new DiagnosticIssue(new BlockPos(x, minIntY, z), "Graphite Moderator or Air (odd tile)", true));
                    } else {
                        int requiredRods = (hIn >= 2 && colCapsTop == 1) ? (hIn - 1) : hIn;
                        if (colRods < requiredRods) {
                            String msg = "Incomplete Fuel Rod column at (" + x + "," + z + "): " + colRods + "/" + requiredRods + " tall";
                            if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
                            if (firstFailureMsg == null) firstFailureMsg = msg;
                            for (int y = minIntY; y <= maxIntY; y++) {
                                BlockPos p = new BlockPos(x, y, z);
                                if (level.getBlockState(p).isAir()) {
                                    issues.add(new DiagnosticIssue(p, "Fuel Rod Assembly (full-height column)", true));
                                }
                            }
                        } else {
                            fuelRods += colRods;
                            fuelRodColumns++;
                        }
                    }
                } else {
                    // colGraphite > 0
                    if (fuelParity) {
                        String msg = "Checkerboard: Graphite column at (" + x + "," + z + ") must be on odd (x+z)%2==1 tile";
                        if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
                        if (firstFailureMsg == null) firstFailureMsg = msg;
                        issues.add(new DiagnosticIssue(new BlockPos(x, minIntY, z), "Fuel Rod Assembly or Air (even tile)", true));
                    } else if (colGraphite < hIn && colBusbarsTop == 0) {
                        String msg = "Incomplete Graphite column at (" + x + "," + z + "): " + colGraphite + "/" + hIn + " tall";
                        if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
                        if (firstFailureMsg == null) firstFailureMsg = msg;
                        for (int y = minIntY; y <= maxIntY; y++) {
                            BlockPos p = new BlockPos(x, y, z);
                            if (level.getBlockState(p).isAir()) {
                                issues.add(new DiagnosticIssue(p, "Graphite Moderator (full-height column)", true));
                            }
                        }
                    }
                }
            }
        }

        int minRequiredRodCols = isStarter3x3x3 ? 1 : (int) Math.ceil((wIn * dIn) / 3.0);
        if (fuelRodColumns < minRequiredRodCols) {
            String msg = isStarter3x3x3
                    ? "Place 1 Fuel Rod Assembly inside the 3x3x3 core"
                    : "Need at least " + minRequiredRodCols + " full-height checkerboard Fuel Rod columns (found " + fuelRodColumns + ")";
            if (firstFailureMsg == null) firstFailureMsg = msg;
            if (collectAllDiagnostics) {
                // Highlight suggested checkerboard rod positions that are currently empty
                int highlighted = 0;
                for (int x = minIntX; x <= maxIntX && highlighted < (minRequiredRodCols - fuelRodColumns); x++) {
                    for (int z = minIntZ; z <= maxIntZ && highlighted < (minRequiredRodCols - fuelRodColumns); z++) {
                        if (((x - minIntX) + (z - minIntZ)) % 2 == 0) {
                            BlockPos base = new BlockPos(x, minIntY, z);
                            if (level.getBlockState(base).isAir()) {
                                issues.add(new DiagnosticIssue(base, "Fuel Rod Column", true));
                                highlighted++;
                            }
                        }
                    }
                }
            }
            return ValidationResult.invalid(firstFailureMsg, issues);
        }

        if (controllers == 0 && collectAllDiagnostics) {
            issues.add(new DiagnosticIssue(originPos.immutable(), "Nuclear Reactor Controller", false));
            if (firstFailureMsg == null) {
                firstFailureMsg = "Missing Nuclear Reactor Controller on shell";
            }
        }

        if (!issues.isEmpty()) {
            return ValidationResult.invalid(firstFailureMsg != null ? firstFailureMsg : "Multiblock incomplete", issues);
        }

        return new ValidationResult(
                true, minX, minY, minZ, maxX, maxY, maxZ,
                sizeX, sizeY, sizeZ,
                fuelRods, fuelRodColumns, adjacentGraphite, controlRods, busbars,
                ports, shellPositions, List.of(),
                String.format("Valid %dx%dx%d Multiblock (%d Rods in %d Cols, %d Graphite Adj, %d Caps, %d Busbars)",
                        sizeX, sizeY, sizeZ, fuelRods, fuelRodColumns, adjacentGraphite, controlRods, busbars)
        );
    }
}
