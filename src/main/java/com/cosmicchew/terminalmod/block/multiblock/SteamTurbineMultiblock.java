package com.cosmicchew.terminalmod.block.multiblock;

import com.cosmicchew.terminalmod.block.SteamTurbineControllerBlock;
import com.cosmicchew.terminalmod.block.SteamTurbinePortBlock;
import com.cosmicchew.terminalmod.block.TurbineCasingBlock;
import com.cosmicchew.terminalmod.block.entity.SteamTurbineControllerBlockEntity;
import com.cosmicchew.terminalmod.init.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.List;

/**
 * Variable-size Industrial Steam Turbine Multiblock Validator (3x3x3 up to 18x18x18):
 * - Frame edges (>= 2 boundary planes) must be Turbine Casing.
 * - Outer faces can be Turbine Casing, Turbine Glass, Steam Turbine Controller (exactly 1),
 *   or Steam Turbine Port (fluid Steam input / Condensate output + FE export).
 * - Interior must contain at least 1 Turbine Rotor Blade and 1 Turbine Copper Coil.
 */
public final class SteamTurbineMultiblock {
    public static final int MIN_SIZE = 3;
    public static final int MAX_SIZE = 18;

    private SteamTurbineMultiblock() {}

    public record DiagnosticIssue(BlockPos pos, String expected, boolean interior) {}

    public record ValidationResult(
            boolean valid,
            int minX, int maxX,
            int minY, int maxY,
            int minZ, int maxZ,
            int rotorCount,
            int rotorShaftHeight,
            int coilCount,
            List<BlockPos> portPositions,
            List<BlockPos> shellPositions,
            String message,
            List<DiagnosticIssue> issues
    ) {
        public static ValidationResult invalid(String reason) {
            return new ValidationResult(false, 0, 0, 0, 0, 0, 0, 0, 0, 0, List.of(), List.of(), reason, List.of());
        }

        public static ValidationResult invalid(String reason, List<DiagnosticIssue> issues) {
            return new ValidationResult(false, 0, 0, 0, 0, 0, 0, 0, 0, 0, List.of(), List.of(), reason, issues);
        }

        public int sizeX() { return valid ? (maxX - minX + 1) : 1; }
        public int sizeY() { return valid ? (maxY - minY + 1) : 1; }
        public int sizeZ() { return valid ? (maxZ - minZ + 1) : 1; }

        public int computeMaxSteamPerTick() {
            if (!valid) return 0;
            int stages = Math.max(1, rotorShaftHeight);
            return Math.max(75, Math.min(8000, stages * 125 + Math.max(0, rotorCount - stages) * 25));
        }

        public long computeMaxGeneration() {
            if (!valid) return 0L;
            int stages = Math.max(1, rotorShaftHeight);
            double stageEfficiency = Math.min(2.0, 1.0 + Math.max(0, stages - 3) * 0.08);
            double baseFe = 25_000.0 * stages * stageEfficiency;
            double extraRotors = Math.max(0, rotorCount - stages) * 5_000.0;
            double coilMult = 1.0 + coilCount * 0.20;
            return Math.min(2_000_000_000L, Math.max(50_000L, Math.round((baseFe + extraRotors) * coilMult)));
        }

        public long computeEnergyCapacity() {
            if (!valid) return 50_000_000L;
            long vol = (long) sizeX() * sizeY() * sizeZ();
            return Math.min(2_000_000_000L, Math.max(50_000_000L, vol * 350_000L + (long) rotorShaftHeight * 25_000_000L));
        }
    }

    public static boolean isCasing(BlockState st) {
        return st.is(ModBlocks.TURBINE_CASING.get());
    }

    public static boolean isGlass(BlockState st) {
        return st.is(ModBlocks.TURBINE_GLASS.get());
    }

    public static boolean isShellBlock(BlockState st) {
        Block b = st.getBlock();
        return isCasing(st)
                || isGlass(st)
                || b instanceof SteamTurbineControllerBlock
                || b instanceof SteamTurbinePortBlock;
    }

    public static void notifyNearbyTurbines(Level level, BlockPos changedPos) {
        if (level == null || level.isClientSide()) return;
        int minChunkX = (changedPos.getX() - MAX_SIZE) >> 4;
        int maxChunkX = (changedPos.getX() + MAX_SIZE) >> 4;
        int minChunkZ = (changedPos.getZ() - MAX_SIZE) >> 4;
        int maxChunkZ = (changedPos.getZ() + MAX_SIZE) >> 4;

        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                for (var be : chunk.getBlockEntities().values()) {
                    if (be instanceof SteamTurbineControllerBlockEntity turbine) {
                        BlockPos tp = turbine.getBlockPos();
                        if (Math.abs(tp.getX() - changedPos.getX()) <= MAX_SIZE
                                && Math.abs(tp.getY() - changedPos.getY()) <= MAX_SIZE
                                && Math.abs(tp.getZ() - changedPos.getZ()) <= MAX_SIZE) {
                            turbine.revalidateMultiblock();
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

        MultiblockHelper.Bounds bounds = MultiblockHelper.findShellBounds(
                level, originPos, MAX_SIZE, SteamTurbineMultiblock::isShellBlock);
        int minX = bounds.minX(), maxX = bounds.maxX();
        int minY = bounds.minY(), maxY = bounds.maxY();
        int minZ = bounds.minZ(), maxZ = bounds.maxZ();
        int sizeX = bounds.sizeX();
        int sizeY = bounds.sizeY();
        int sizeZ = bounds.sizeZ();

        if (sizeX < MIN_SIZE || sizeY < MIN_SIZE || sizeZ < MIN_SIZE) {
            return ValidationResult.invalid("Standalone mode (build 3x3x3 to 18x18x18 Turbine shell)");
        }
        if (sizeX > MAX_SIZE || sizeY > MAX_SIZE || sizeZ > MAX_SIZE) {
            return ValidationResult.invalid("Turbine exceeds max " + MAX_SIZE + "x" + MAX_SIZE + "x" + MAX_SIZE);
        }

        int controllers = 0;
        int rotors = 0;
        int coils = 0;
        boolean[] rotorLayers = new boolean[sizeY];
        List<BlockPos> ports = new ArrayList<>();
        List<BlockPos> shellPositions = new ArrayList<>();
        List<DiagnosticIssue> issues = new ArrayList<>();
        String firstFailureMsg = null;

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    boolean onX = (x == minX || x == maxX);
                    boolean onY = (y == minY || y == maxY);
                    boolean onZ = (z == minZ || z == maxZ);
                    int edgeCount = (onX ? 1 : 0) + (onY ? 1 : 0) + (onZ ? 1 : 0);

                    cursor.set(x, y, z);
                    BlockState st = level.getBlockState(cursor);

                    if (edgeCount == 0) {
                        if (st.is(ModBlocks.TURBINE_ROTOR_BLADE.get())) {
                            rotors++;
                            rotorLayers[y - minY] = true;
                        } else if (st.is(ModBlocks.TURBINE_COPPER_COIL.get())) {
                            coils++;
                        } else if (!st.isAir()) {
                            String msg = "Invalid interior block at " + x + "," + y + "," + z;
                            if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
                            if (firstFailureMsg == null) firstFailureMsg = msg;
                            issues.add(new DiagnosticIssue(cursor.immutable(), "Rotor Blade / Copper Coil / Air", true));
                        }
                        continue;
                    }

                    if (edgeCount >= 2) {
                        if (!isCasing(st)) {
                            String msg = "Frame edge at " + x + "," + y + "," + z + " must be Turbine Casing";
                            if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
                            if (firstFailureMsg == null) firstFailureMsg = msg;
                            issues.add(new DiagnosticIssue(cursor.immutable(), "Turbine Casing", false));
                        } else {
                            shellPositions.add(cursor.immutable());
                        }
                    } else {
                        if (y == minY && isGlass(st)) {
                            String msg = "Floor at " + x + "," + y + "," + z + " cannot be Glass";
                            if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
                            if (firstFailureMsg == null) firstFailureMsg = msg;
                            issues.add(new DiagnosticIssue(cursor.immutable(), "Turbine Casing", false));
                            continue;
                        }
                        if (!isShellBlock(st)) {
                            String msg = "Shell face at " + x + "," + y + "," + z + " is incomplete";
                            if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
                            if (firstFailureMsg == null) firstFailureMsg = msg;
                            issues.add(new DiagnosticIssue(cursor.immutable(), "Turbine Casing / Glass / Port", false));
                            continue;
                        }
                        shellPositions.add(cursor.immutable());
                        if (st.getBlock() instanceof SteamTurbineControllerBlock) {
                            controllers++;
                            if (controllers > 1) {
                                String msg = "Only 1 Steam Turbine Controller allowed per multiblock";
                                if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
                                if (firstFailureMsg == null) firstFailureMsg = msg;
                                issues.add(new DiagnosticIssue(cursor.immutable(), "Remove extra Controller", false));
                            }
                        } else if (st.getBlock() instanceof SteamTurbinePortBlock) {
                            ports.add(cursor.immutable());
                        }
                    }
                }
            }
        }

        if (controllers != 1) {
            String msg = "Turbine shell requires 1 Steam Turbine Controller";
            if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
            if (firstFailureMsg == null) firstFailureMsg = msg;
        }
        if (rotors <= 0) {
            String msg = "Turbine interior requires at least 1 Turbine Rotor Blade";
            if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
            if (firstFailureMsg == null) firstFailureMsg = msg;
            issues.add(new DiagnosticIssue(new BlockPos((minX + maxX) / 2, (minY + maxY) / 2, (minZ + maxZ) / 2), "Turbine Rotor Blade", true));
        }
        if (coils <= 0) {
            String msg = "Turbine interior requires at least 1 Turbine Copper Coil";
            if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
            if (firstFailureMsg == null) firstFailureMsg = msg;
            issues.add(new DiagnosticIssue(new BlockPos((minX + maxX) / 2, minY + 1, (minZ + maxZ) / 2), "Turbine Copper Coil", true));
        }

        if (!issues.isEmpty() || firstFailureMsg != null) {
            return ValidationResult.invalid(firstFailureMsg != null ? firstFailureMsg : "Invalid Turbine structure", issues);
        }

        int rotorShaftHeight = 0;
        for (boolean hasRotor : rotorLayers) {
            if (hasRotor) rotorShaftHeight++;
        }

        return new ValidationResult(
                true, minX, maxX, minY, maxY, minZ, maxZ,
                rotors, rotorShaftHeight, coils, List.copyOf(ports), List.copyOf(shellPositions),
                sizeX + "x" + sizeY + "x" + sizeZ + " Turbine Online",
                List.of()
        );
    }
}
