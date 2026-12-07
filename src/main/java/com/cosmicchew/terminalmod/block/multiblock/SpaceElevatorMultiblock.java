package com.cosmicchew.terminalmod.block.multiblock;

import com.cosmicchew.terminalmod.block.AioSpaceElevatorControllerBlock;
import com.cosmicchew.terminalmod.init.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared 11x11x9 Ground Anchor geometry & validator for the AIO Orbital Space Elevator.
 * Local coordinates: x in 0..10, y in 0..8, z in 0..10.
 * Central Superconducting Tether Core column is at (5, 0..8, 5).
 * Controller sits at (5, 0, 10) facing SOUTH (rotated by multiblock facing).
 */
public final class SpaceElevatorMultiblock {
    public static final int WIDTH = 11;
    public static final int HEIGHT = 9;

    public record ValidationResult(
            boolean valid,
            BlockPos minCorner,
            BlockPos corePos,
            List<BlockPos> portPositions,
            List<BlockPos> outputPortPositions,
            String message
    ) {}

    public record LocalBlock(int x, int y, int z, BlockState state) {}

    private SpaceElevatorMultiblock() {}

    @Nullable
    public static BlockState expectedStateAt(int x, int y, int z, Direction facing) {
        if (x < 0 || x >= WIDTH || z < 0 || z >= WIDTH || y < 0 || y >= HEIGHT) return null;

        // Central Superconducting Tether Core column (5, 0..8, 5)
        if (x == 5 && z == 5) {
            return ModBlocks.AIO_SUPERCONDUCTING_TETHER_CORE.get().defaultBlockState();
        }

        // Base 11x11 platform at y = 0
        if (y == 0) {
            if (x == 5 && z == 10) {
                return ModBlocks.AIO_ORBITAL_SPACE_ELEVATOR_CONTROLLER.get().defaultBlockState()
                        .setValue(AioSpaceElevatorControllerBlock.FACING, facing);
            }
            if (x == 3 && z == 10) {
                return ModBlocks.AIO_ELEVATOR_INPUT_PORT.get().defaultBlockState();
            }
            if (x == 7 && z == 10) {
                return ModBlocks.AIO_ELEVATOR_OUTPUT_PORT.get().defaultBlockState();
            }
            if ((x == 0 || x == 10) && z == 5) {
                return ModBlocks.AIO_HEAVY_WATER_COOLING_MANIFOLD.get().defaultBlockState();
            }
            return ModBlocks.AIO_REINFORCED_TITANIUM_TRUSS.get().defaultBlockState();
        }

        // Top anchor collar (y = 8, 3x3 truss ring around central core)
        if (y == 8 && Math.abs(x - 5) <= 1 && Math.abs(z - 5) <= 1) {
            return ModBlocks.AIO_REINFORCED_TITANIUM_TRUSS.get().defaultBlockState();
        }

        // 4 Carbon Tether Guy-Cable pillars angling inward from corners at y = 1..7
        int offset = y <= 3 ? 1 : (y <= 6 ? 2 : 3);
        boolean isCornerCable = (x == offset || x == WIDTH - 1 - offset) && (z == offset || z == WIDTH - 1 - offset);
        if (isCornerCable) {
            return ModBlocks.AIO_CARBON_TETHER_CABLE_BLOCK.get().defaultBlockState();
        }

        // Outer corner titanium truss buttresses at y = 1..2
        if (y <= 2 && (x == 0 || x == 10) && (z == 0 || z == 10)) {
            return ModBlocks.AIO_REINFORCED_TITANIUM_TRUSS.get().defaultBlockState();
        }

        return null;
    }

    public static List<LocalBlock> getBlueprintBlocks(Direction facing) {
        List<LocalBlock> list = new ArrayList<>();
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                for (int z = 0; z < WIDTH; z++) {
                    BlockState s = expectedStateAt(x, y, z, facing);
                    if (s != null) list.add(new LocalBlock(x, y, z, s));
                }
            }
        }
        return list;
    }

    public static BlockPos localToWorld(BlockPos origin, int lx, int ly, int lz, Direction facing) {
        int dx = lx - 5;
        int dz = lz - 10;
        return switch (facing) {
            case SOUTH -> origin.offset(dx, ly, dz);
            case NORTH -> origin.offset(-dx, ly, -dz);
            case EAST -> origin.offset(dz, ly, -dx);
            case WEST -> origin.offset(-dz, ly, dx);
            default -> origin.offset(dx, ly, dz);
        };
    }

    public static ValidationResult validate(Level level, BlockPos controllerPos) {
        BlockState ctrlState = level.getBlockState(controllerPos);
        Direction facing = ctrlState.hasProperty(AioSpaceElevatorControllerBlock.FACING)
                ? ctrlState.getValue(AioSpaceElevatorControllerBlock.FACING)
                : Direction.SOUTH;

        List<BlockPos> ports = new ArrayList<>();
        List<BlockPos> outputPorts = new ArrayList<>();
        BlockPos corePos = localToWorld(controllerPos, 5, 0, 5, facing);
        BlockPos minCorner = localToWorld(controllerPos, 0, 0, 0, facing);

        for (LocalBlock lb : getBlueprintBlocks(facing)) {
            BlockPos wp = localToWorld(controllerPos, lb.x(), lb.y(), lb.z(), facing);
            Block actual = level.getBlockState(wp).getBlock();
            Block expected = lb.state().getBlock();
            boolean validOutputAlt = (expected == ModBlocks.AIO_ELEVATOR_OUTPUT_PORT.get() && actual == ModBlocks.AIO_ELEVATOR_INPUT_PORT.get());
            if (actual != expected && !validOutputAlt) {
                return new ValidationResult(false, minCorner, corePos, ports, outputPorts,
                        "Missing/invalid " + expected.getName().getString() + " at (" + wp.getX() + ", " + wp.getY() + ", " + wp.getZ() + ")");
            }
            if (actual == ModBlocks.AIO_ELEVATOR_INPUT_PORT.get()
                    || actual == ModBlocks.AIO_HEAVY_WATER_COOLING_MANIFOLD.get()) {
                ports.add(wp.immutable());
            } else if (actual == ModBlocks.AIO_ELEVATOR_OUTPUT_PORT.get()) {
                outputPorts.add(wp.immutable());
            }
        }

        // Require open sky access directly above the central Superconducting Tether Core column
        BlockPos skyCheck = localToWorld(controllerPos, 5, HEIGHT, 5, facing);
        if (!level.canSeeSky(skyCheck)) {
            return new ValidationResult(false, minCorner, corePos, ports, outputPorts,
                    "Central Superconducting Tether Core requires unobstructed sky access!");
        }

        return new ValidationResult(true, minCorner, corePos, ports, outputPorts, "AIO Orbital Space Elevator Formed");
    }
}
