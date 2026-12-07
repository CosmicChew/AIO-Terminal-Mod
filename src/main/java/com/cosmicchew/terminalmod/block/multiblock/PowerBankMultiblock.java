package com.cosmicchew.terminalmod.block.multiblock;

import com.cosmicchew.terminalmod.block.PowerBankBlock;
import com.cosmicchew.terminalmod.block.PowerBankPortBlock;
import com.cosmicchew.terminalmod.block.TransformerBushingBlock;
import com.cosmicchew.terminalmod.block.entity.PowerBankBlockEntity;
import com.cosmicchew.terminalmod.init.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.List;

/**
 * Variable-size Multiblock validator (3x3x3 up to 18x18x18) for Power Banks & Transformer Substations.
 * - Outer 12 edges must be Transformer Casing
 * - Outer faces accept Transformer Casing, Transformer Winding Core, Power Bank Controllers (max 1),
 *   Power Bank I/O Ports, and HV Transformer Bushings (top/sides)
 * - Interior counts Transformer Winding Cores and HV Bushings to scale FE storage & transfer throughput
 */
public final class PowerBankMultiblock {
    public static final int MIN_SIZE = 3;
    public static final int MAX_SIZE = 18;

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
            int windingCores,
            int bushings,
            List<BlockPos> portPositions,
            List<BlockPos> shellPositions,
            List<DiagnosticIssue> issues,
            String message
    ) {
        public static ValidationResult invalid(String msg) {
            return new ValidationResult(false, 0, 0, 0, 0, 0, 0, 1, 1, 1,
                    0, 0, List.of(), List.of(), List.of(), msg);
        }

        public static ValidationResult invalid(String msg, List<DiagnosticIssue> issues) {
            return new ValidationResult(false, 0, 0, 0, 0, 0, 0, 1, 1, 1,
                    0, 0, List.of(), List.of(), issues, msg);
        }

        public long computeCapacity(long baseCapacity) {
            if (!valid) return baseCapacity;
            int interiorVol = Math.max(1, (sizeX - 2) * (sizeY - 2) * (sizeZ - 2));
            double scale = 1.0 + (interiorVol * 0.15) + (windingCores * 0.25) + (bushings * 0.10);
            return Math.round((double) baseCapacity * scale);
        }

        public int computeTransferRate(int baseTransfer) {
            if (!valid) return baseTransfer;
            long scaled = Math.round((double) baseTransfer * (1.0 + windingCores * 0.10 + bushings * 0.08));
            return (int) Math.min(2_000_000_000L, Math.max(baseTransfer, scaled));
        }
    }

    private PowerBankMultiblock() {}

    public static boolean isCasing(BlockState state) {
        return state.is(ModBlocks.TRANSFORMER_CASING.get());
    }

    public static boolean isShellBlock(BlockState state) {
        Block b = state.getBlock();
        return isCasing(state)
                || state.is(ModBlocks.TRANSFORMER_CORE.get())
                || b instanceof PowerBankBlock
                || b instanceof PowerBankPortBlock
                || b instanceof TransformerBushingBlock;
    }

    public static void notifyNearbyPowerBanks(Level level, BlockPos changedPos) {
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
                    if (be instanceof PowerBankBlockEntity bank) {
                        BlockPos bp = bank.getBlockPos();
                        if (Math.abs(bp.getX() - changedPos.getX()) <= MAX_SIZE
                                && Math.abs(bp.getY() - changedPos.getY()) <= MAX_SIZE
                                && Math.abs(bp.getZ() - changedPos.getZ()) <= MAX_SIZE) {
                            bank.revalidateMultiblock();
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
                level, originPos, MAX_SIZE, PowerBankMultiblock::isShellBlock);
        int minX = bounds.minX(), maxX = bounds.maxX();
        int minY = bounds.minY(), maxY = bounds.maxY();
        int minZ = bounds.minZ(), maxZ = bounds.maxZ();

        int sizeX = bounds.sizeX();
        int sizeY = bounds.sizeY();
        int sizeZ = bounds.sizeZ();

        if (sizeX < MIN_SIZE || sizeY < MIN_SIZE || sizeZ < MIN_SIZE) {
            if (!collectAllDiagnostics) {
                return ValidationResult.invalid("Standalone 1x1x1 bank (build 3x3x3 to 18x18x18 for massive storage)");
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
                            issues.add(new DiagnosticIssue(pos, "Transformer Casing", false));
                        } else if (edgeCount == 1 && !isShellBlock(st)) {
                            issues.add(new DiagnosticIssue(pos, "Transformer Casing / Winding Core / Port", false));
                        }
                    }
                }
            }
            return ValidationResult.invalid("Shell smaller than 3x3x3 minimum (build 3x3x3 to 18x18x18)", issues);
        }
        if (sizeX > MAX_SIZE || sizeY > MAX_SIZE || sizeZ > MAX_SIZE) {
            return ValidationResult.invalid("Exceeds max 18x18x18 dimensions");
        }

        int controllers = 0;
        int windingCores = 0;
        int bushings = 0;
        List<BlockPos> ports = new ArrayList<>();
        List<BlockPos> shellPositions = new ArrayList<>();
        List<DiagnosticIssue> issues = new ArrayList<>();
        String firstFailureMsg = null;

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    cursor.set(x, y, z);
                    BlockState st = level.getBlockState(cursor);
                    boolean onX = (x == minX || x == maxX);
                    boolean onY = (y == minY || y == maxY);
                    boolean onZ = (z == minZ || z == maxZ);
                    int edgeCount = (onX ? 1 : 0) + (onY ? 1 : 0) + (onZ ? 1 : 0);

                    if (edgeCount >= 2) {
                        if (!isCasing(st)) {
                            String msg = "Edge at " + x + "," + y + "," + z + " must be Transformer Casing";
                            if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
                            if (firstFailureMsg == null) firstFailureMsg = msg;
                            issues.add(new DiagnosticIssue(cursor.immutable(), "Transformer Casing", false));
                        } else {
                            shellPositions.add(cursor.immutable());
                        }
                    } else if (edgeCount == 1) {
                        if (!isShellBlock(st)) {
                            String msg = "Shell block at " + x + "," + y + "," + z + " is invalid/air";
                            if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
                            if (firstFailureMsg == null) firstFailureMsg = msg;
                            issues.add(new DiagnosticIssue(cursor.immutable(), "Transformer Casing / Winding Core / Port", false));
                            continue;
                        }
                        shellPositions.add(cursor.immutable());
                        if (st.getBlock() instanceof PowerBankBlock) {
                            controllers++;
                            if (controllers > 1) {
                                String msg = "Only 1 Power Bank Controller allowed per multiblock";
                                if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
                                if (firstFailureMsg == null) firstFailureMsg = msg;
                                issues.add(new DiagnosticIssue(cursor.immutable(), "Remove extra Power Bank Controller", false));
                            }
                        } else if (st.getBlock() instanceof PowerBankPortBlock) {
                            ports.add(cursor.immutable());
                        } else if (st.getBlock() instanceof TransformerBushingBlock) {
                            bushings++;
                        } else if (st.is(ModBlocks.TRANSFORMER_CORE.get())) {
                            windingCores++;
                        }
                    } else {
                        if (st.is(ModBlocks.TRANSFORMER_CORE.get())) {
                            windingCores++;
                        } else if (st.getBlock() instanceof TransformerBushingBlock) {
                            bushings++;
                        }
                    }
                }
            }
        }

        if (controllers == 0) {
            String msg = "Missing Power Bank Controller on shell";
            if (!collectAllDiagnostics) return ValidationResult.invalid(msg);
            if (firstFailureMsg == null) firstFailureMsg = msg;
            issues.add(new DiagnosticIssue(originPos.immutable(), "Power Bank Controller on shell", false));
        }

        if (collectAllDiagnostics && !issues.isEmpty()) {
            return ValidationResult.invalid(firstFailureMsg != null ? firstFailureMsg : "Invalid Power Bank multiblock", issues);
        }

        return new ValidationResult(
                true, minX, minY, minZ, maxX, maxY, maxZ,
                sizeX, sizeY, sizeZ,
                windingCores, bushings, ports, shellPositions, List.of(),
                String.format("Valid %dx%dx%d Bank (%d Cores, %d Bushings)", sizeX, sizeY, sizeZ, windingCores, bushings)
        );
    }
}