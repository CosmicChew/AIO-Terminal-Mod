package com.cosmicchew.terminalmod.block.multiblock;

import com.cosmicchew.terminalmod.block.PowerBankBlock;
import com.cosmicchew.terminalmod.block.PowerBankPortBlock;
import com.cosmicchew.terminalmod.block.TransformerBushingBlock;
import com.cosmicchew.terminalmod.init.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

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

    public record ValidationResult(
            boolean valid,
            int sizeX,
            int sizeY,
            int sizeZ,
            int windingCores,
            int bushings,
            List<BlockPos> portPositions,
            String message
    ) {
        public static ValidationResult invalid(String msg) {
            return new ValidationResult(false, 1, 1, 1, 0, 0, List.of(), msg);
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

    public static ValidationResult validate(Level level, BlockPos controllerPos) {
        if (level == null) return ValidationResult.invalid("No level");

        int minX = controllerPos.getX(), maxX = controllerPos.getX();
        int minY = controllerPos.getY(), maxY = controllerPos.getY();
        int minZ = controllerPos.getZ(), maxZ = controllerPos.getZ();

        while (maxX - minX + 1 < MAX_SIZE && isShellBlock(level.getBlockState(new BlockPos(minX - 1, controllerPos.getY(), controllerPos.getZ())))) minX--;
        while (maxX - minX + 1 < MAX_SIZE && isShellBlock(level.getBlockState(new BlockPos(maxX + 1, controllerPos.getY(), controllerPos.getZ())))) maxX++;
        while (maxY - minY + 1 < MAX_SIZE && isShellBlock(level.getBlockState(new BlockPos(controllerPos.getX(), minY - 1, controllerPos.getZ())))) minY--;
        while (maxY - minY + 1 < MAX_SIZE && isShellBlock(level.getBlockState(new BlockPos(controllerPos.getX(), maxY + 1, controllerPos.getZ())))) maxY++;
        while (maxZ - minZ + 1 < MAX_SIZE && isShellBlock(level.getBlockState(new BlockPos(controllerPos.getX(), controllerPos.getY(), minZ - 1)))) minZ--;
        while (maxZ - minZ + 1 < MAX_SIZE && isShellBlock(level.getBlockState(new BlockPos(controllerPos.getX(), controllerPos.getY(), maxZ + 1)))) maxZ++;

        if (maxX == minX) {
            BlockPos probe = new BlockPos(minX, minY, minZ);
            if (isShellBlock(level.getBlockState(probe.west()))) {
                while (maxX - minX + 1 < MAX_SIZE && isShellBlock(level.getBlockState(new BlockPos(minX - 1, minY, minZ)))) minX--;
            } else if (isShellBlock(level.getBlockState(probe.east()))) {
                while (maxX - minX + 1 < MAX_SIZE && isShellBlock(level.getBlockState(new BlockPos(maxX + 1, minY, minZ)))) maxX++;
            }
        }
        if (maxZ == minZ) {
            BlockPos probe = new BlockPos(minX, minY, minZ);
            if (isShellBlock(level.getBlockState(probe.north()))) {
                while (maxZ - minZ + 1 < MAX_SIZE && isShellBlock(level.getBlockState(new BlockPos(minX, minY, minZ - 1)))) minZ--;
            } else if (isShellBlock(level.getBlockState(probe.south()))) {
                while (maxZ - minZ + 1 < MAX_SIZE && isShellBlock(level.getBlockState(new BlockPos(minX, minY, maxZ + 1)))) maxZ++;
            }
        }

        int sizeX = maxX - minX + 1;
        int sizeY = maxY - minY + 1;
        int sizeZ = maxZ - minZ + 1;

        if (sizeX < MIN_SIZE || sizeY < MIN_SIZE || sizeZ < MIN_SIZE) {
            return ValidationResult.invalid("Standalone 1x1x1 bank (build 3x3x3 to 18x18x18 for massive storage)");
        }
        if (sizeX > MAX_SIZE || sizeY > MAX_SIZE || sizeZ > MAX_SIZE) {
            return ValidationResult.invalid("Exceeds max 18x18x18 dimensions");
        }

        int controllers = 0;
        int windingCores = 0;
        int bushings = 0;
        List<BlockPos> ports = new ArrayList<>();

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
                            return ValidationResult.invalid("Edge at " + x + "," + y + "," + z + " must be Transformer Casing");
                        }
                    } else if (edgeCount == 1) {
                        if (!isShellBlock(st)) {
                            return ValidationResult.invalid("Shell block at " + x + "," + y + "," + z + " is invalid/air");
                        }
                        if (st.getBlock() instanceof PowerBankBlock) {
                            controllers++;
                            if (controllers > 1) {
                                return ValidationResult.invalid("Only 1 Power Bank Controller allowed per multiblock");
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

        return new ValidationResult(
                true, sizeX, sizeY, sizeZ,
                windingCores, bushings, ports,
                String.format("Valid %dx%dx%d Bank (%d Cores, %d Bushings)", sizeX, sizeY, sizeZ, windingCores, bushings)
        );
    }
}