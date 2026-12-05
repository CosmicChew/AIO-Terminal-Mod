package com.cosmicchew.terminalmod.block.multiblock;

import com.cosmicchew.terminalmod.block.NuclearReactorBlock;
import com.cosmicchew.terminalmod.block.ReactorControlRodBlock;
import com.cosmicchew.terminalmod.block.ReactorCopperBusbarBlock;
import com.cosmicchew.terminalmod.block.ReactorFuelRodBlock;
import com.cosmicchew.terminalmod.block.ReactorPortBlock;
import com.cosmicchew.terminalmod.init.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * Variable-size Multiblock Nuclear Reactor validator supporting 3x3x3 up to 18x18x18 rectangular structures.
 * - Outer 12 frame edges must be Reactor Casing (Steel + Lead shielding)
 * - Outer walls/floor/ceiling accept Reactor Casing, Leaded Reactor Glass (sides/top), Reactor Ports, Control Rod Caps (top), and 1 Controller
 * - Interior counts Fuel Rod Assemblies, adjacent Graphite Moderators, Control Rod Caps, and Copper Busbars
 */
public final class NuclearReactorMultiblock {
    public static final int MIN_SIZE = 3;
    public static final int MAX_SIZE = 18;

    public record ValidationResult(
            boolean valid,
            int sizeX,
            int sizeY,
            int sizeZ,
            int fuelRods,
            int adjacentGraphite,
            int controlRods,
            int busbars,
            List<BlockPos> portPositions,
            String message
    ) {
        public static ValidationResult invalid(String msg) {
            return new ValidationResult(false, 1, 1, 1, 0, 0, 0, 0, List.of(), msg);
        }

        public double computeOutputMultiplier() {
            if (!valid) return 1.0;
            return 1.0 + (fuelRods * 0.12) + (adjacentGraphite * 0.08) + (controlRods * 0.05) + (busbars * 0.03);
        }

        public int computeCoolantCapacity() {
            if (!valid) return 16_000;
            int interiorVol = Math.max(1, (sizeX - 2) * (sizeY - 2) * (sizeZ - 2));
            return (int) Math.min(10_000_000L, 16_000L + (long) interiorVol * 4_000L);
        }
    }

    private NuclearReactorMultiblock() {}

    public static boolean isCasing(BlockState state) {
        return state.is(ModBlocks.REACTOR_CASING.get());
    }

    public static boolean isGlass(BlockState state) {
        return state.is(ModBlocks.REACTOR_GLASS.get());
    }

    public static boolean isShellBlock(BlockState state) {
        Block b = state.getBlock();
        return isCasing(state)
                || isGlass(state)
                || b instanceof ReactorPortBlock
                || b instanceof NuclearReactorBlock
                || b instanceof ReactorControlRodBlock;
    }

    public static ValidationResult validate(Level level, BlockPos controllerPos) {
        if (level == null) return ValidationResult.invalid("No level");

        // Expand outward along shell blocks to find bounding box (up to MAX_SIZE)
        int minX = controllerPos.getX(), maxX = controllerPos.getX();
        int minY = controllerPos.getY(), maxY = controllerPos.getY();
        int minZ = controllerPos.getZ(), maxZ = controllerPos.getZ();

        while (maxX - minX + 1 < MAX_SIZE && isShellBlock(level.getBlockState(new BlockPos(minX - 1, controllerPos.getY(), controllerPos.getZ())))) minX--;
        while (maxX - minX + 1 < MAX_SIZE && isShellBlock(level.getBlockState(new BlockPos(maxX + 1, controllerPos.getY(), controllerPos.getZ())))) maxX++;
        while (maxY - minY + 1 < MAX_SIZE && isShellBlock(level.getBlockState(new BlockPos(controllerPos.getX(), minY - 1, controllerPos.getZ())))) minY--;
        while (maxY - minY + 1 < MAX_SIZE && isShellBlock(level.getBlockState(new BlockPos(controllerPos.getX(), maxY + 1, controllerPos.getZ())))) maxY++;
        while (maxZ - minZ + 1 < MAX_SIZE && isShellBlock(level.getBlockState(new BlockPos(controllerPos.getX(), controllerPos.getY(), minZ - 1)))) minZ--;
        while (maxZ - minZ + 1 < MAX_SIZE && isShellBlock(level.getBlockState(new BlockPos(controllerPos.getX(), controllerPos.getY(), maxZ + 1)))) maxZ++;

        // Secondary expansion from corners in case controller is on a face perpendicular to the scanned axis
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
            return ValidationResult.invalid("Standalone 1x1x1 mode (build 3x3x3 to 18x18x18 shell for multiblock)");
        }
        if (sizeX > MAX_SIZE || sizeY > MAX_SIZE || sizeZ > MAX_SIZE) {
            return ValidationResult.invalid("Structure exceeds max 18x18x18 dimensions");
        }

        int controllers = 0;
        int fuelRods = 0;
        int adjacentGraphite = 0;
        int controlRods = 0;
        int busbars = 0;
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
                        // Outer 12 structural edges MUST be Reactor Casing
                        if (!isCasing(st)) {
                            return ValidationResult.invalid("Frame edge at " + x + "," + y + "," + z + " must be Reactor Casing");
                        }
                    } else if (edgeCount == 1) {
                        // Outer shell face
                        if (y == minY && isGlass(st)) {
                            return ValidationResult.invalid("Floor at " + x + "," + y + "," + z + " cannot be Glass");
                        }
                        if (!isShellBlock(st)) {
                            return ValidationResult.invalid("Shell face at " + x + "," + y + "," + z + " is incomplete");
                        }
                        if (st.getBlock() instanceof NuclearReactorBlock) {
                            controllers++;
                            if (controllers > 1) {
                                return ValidationResult.invalid("Only 1 Nuclear Reactor Controller allowed per multiblock");
                            }
                        } else if (st.getBlock() instanceof ReactorPortBlock) {
                            ports.add(cursor.immutable());
                        } else if (st.getBlock() instanceof ReactorControlRodBlock) {
                            controlRods++;
                        }
                    } else {
                        // Interior volume
                        Block b = st.getBlock();
                        if (b instanceof ReactorFuelRodBlock) {
                            fuelRods++;
                            for (Direction d : Direction.Plane.HORIZONTAL) {
                                if (level.getBlockState(cursor.relative(d)).is(ModBlocks.GRAPHITE_MODERATOR.get())) {
                                    adjacentGraphite++;
                                }
                            }
                        } else if (b instanceof ReactorControlRodBlock) {
                            controlRods++;
                        } else if (b instanceof ReactorCopperBusbarBlock) {
                            busbars++;
                        }
                    }
                }
            }
        }

        if (fuelRods <= 0) {
            return ValidationResult.invalid("Place at least 1 Fuel Rod Assembly inside the " + sizeX + "x" + sizeY + "x" + sizeZ + " core");
        }

        return new ValidationResult(
                true, sizeX, sizeY, sizeZ,
                fuelRods, adjacentGraphite, controlRods, busbars,
                ports,
                String.format("Valid %dx%dx%d Multiblock (%d Rods, %d Graphite Adj, %d Caps, %d Busbars)",
                        sizeX, sizeY, sizeZ, fuelRods, adjacentGraphite, controlRods, busbars)
        );
    }
}