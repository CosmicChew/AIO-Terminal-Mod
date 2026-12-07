package com.cosmicchew.terminalmod.block.multiblock;

import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.block.NuclearReactorBlock;
import com.cosmicchew.terminalmod.block.ReactorPortBlock;
import com.cosmicchew.terminalmod.init.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Single canonical multiblock blueprint source of truth shared across:
 * 1. AIO Constructor Robot task & placement plan generation ({@code RobotBlueprintHelper}),
 * 2. Multiblock I/O Port & Controller validators ({@code NuclearReactorMultiblock}, {@code PowerBankMultiblock}),
 * 3. In-world 3D silhouette renderers ({@code ReactorSilhouetteRenderer}, {@code ConstructorRobotGhostRenderer}),
 * 4. AIO Terminal Manual 3D preview & Bill-of-Materials ({@code MultiblockPreviewPipRenderer}, {@code GuidebookScreen}).
 */
public final class MultiblockBlueprintRegistry {
    public static final int STRUCTURE_REACTOR = 0;
    public static final int STRUCTURE_POWER_BANK = 1;
    public static final int STRUCTURE_CUSTOM = 2;
    public static final int STRUCTURE_SPACE_ELEVATOR = 3;
    public static final int STRUCTURE_STEAM_TURBINE = 4;

    public enum Role {
        AIR, CASING, GLASS, CONTROLLER, PORT, FUEL_ROD, GRAPHITE, CONTROL_ROD, BUSBAR
    }

    public record LocalEntry(int x, int y, int z, BlockState state, Role role) {}
    public record WorldEntry(BlockPos pos, BlockState state, Role role) {}

    private MultiblockBlueprintRegistry() {}

    public static BlockPos rotateLocal(BlockPos origin, int lx, int ly, int lz, int size, Direction facing) {
        int max = size - 1;
        Direction dir = (facing != null && facing.getAxis().isHorizontal()) ? facing : Direction.SOUTH;
        return switch (dir) {
            case SOUTH -> origin.offset(lx, ly, lz);
            case NORTH -> origin.offset(max - lx, ly, max - lz);
            case EAST -> origin.offset(lz, ly, max - lx);
            case WEST -> origin.offset(max - lz, ly, lx);
            default -> origin.offset(lx, ly, lz);
        };
    }

    public static @Nullable BlockState getExpectedState(int structureType, int x, int y, int z, int size, Direction facing) {
        Direction dir = (facing != null && facing.getAxis().isHorizontal()) ? facing : Direction.SOUTH;
        if (structureType == STRUCTURE_POWER_BANK) {
            return getPowerBankState(x, y, z, size, dir);
        }
        if (structureType == STRUCTURE_STEAM_TURBINE) {
            return getSteamTurbineState(x, y, z, size, dir);
        }
        return getReactorState(x, y, z, size, dir);
    }

    public static Role classifyRole(int structureType, int x, int y, int z, int size) {
        if (structureType == STRUCTURE_SPACE_ELEVATOR || structureType == 2) {
            BlockState s = SpaceElevatorMultiblock.expectedStateAt(x, y, z, Direction.SOUTH);
            if (s == null) return Role.AIR;
            if (s.is(ModBlocks.AIO_ORBITAL_SPACE_ELEVATOR_CONTROLLER.get())) return Role.CONTROLLER;
            if (s.is(ModBlocks.AIO_ELEVATOR_INPUT_PORT.get())) return Role.PORT;
            if (s.is(ModBlocks.AIO_HEAVY_WATER_COOLING_MANIFOLD.get())) return Role.CONTROL_ROD;
            if (s.is(ModBlocks.AIO_SUPERCONDUCTING_TETHER_CORE.get())) return Role.FUEL_ROD;
            if (s.is(ModBlocks.AIO_CARBON_TETHER_CABLE_BLOCK.get())) return Role.GRAPHITE;
            return Role.CASING;
        }
        BlockState state = getExpectedState(structureType, x, y, z, size, Direction.SOUTH);
        return roleFromState(state);
    }

    public static Role roleFromState(@Nullable BlockState state) {
        if (state == null || state.isAir()) return Role.AIR;
        if (state.is(ModBlocks.REACTOR_CASING.get())
                || state.is(ModBlocks.TRANSFORMER_CASING.get())
                || state.is(ModBlocks.TURBINE_CASING.get())) return Role.CASING;
        if (state.is(ModBlocks.REACTOR_GLASS.get()) || state.is(ModBlocks.TURBINE_GLASS.get())) return Role.GLASS;
        if (state.getBlock() instanceof NuclearReactorBlock
                || state.getBlock() instanceof com.cosmicchew.terminalmod.block.PowerBankBlock
                || state.getBlock() instanceof com.cosmicchew.terminalmod.block.SteamTurbineControllerBlock) return Role.CONTROLLER;
        if (state.getBlock() instanceof ReactorPortBlock
                || state.getBlock() instanceof com.cosmicchew.terminalmod.block.ReactorSteamPortBlock
                || state.is(ModBlocks.POWER_BANK_PORT.get())
                || state.getBlock() instanceof com.cosmicchew.terminalmod.block.SteamTurbinePortBlock) return Role.PORT;
        if (state.is(ModBlocks.REACTOR_FUEL_ROD.get()) || state.is(ModBlocks.TURBINE_ROTOR_BLADE.get())) return Role.FUEL_ROD;
        if (state.is(ModBlocks.GRAPHITE_MODERATOR.get())
                || state.is(ModBlocks.TRANSFORMER_CORE.get())
                || state.is(ModBlocks.TURBINE_COPPER_COIL.get())) return Role.GRAPHITE;
        if (state.is(ModBlocks.REACTOR_CONTROL_ROD.get()) || state.is(ModBlocks.TRANSFORMER_BUSHING.get())) return Role.CONTROL_ROD;
        if (state.is(ModBlocks.REACTOR_COPPER_BUSBAR.get())) return Role.BUSBAR;
        return Role.CASING;
    }

    /**
     * Canonical Nuclear Reactor blueprint (3x3x3 to 18x18x18, including 5x5x5, 7x7x7, 9x9x9, 11x11x11).
     * Guaranteed to pass {@link NuclearReactorMultiblock} validation 1:1:
     * - 12 outer frame edges + floor: {@code reactor_casing}
     * - Roof: {@code reactor_casing} with central {@code reactor_control_rod} cap
     * - Side walls: {@code reactor_glass}, with {@code NuclearReactorBlock} (BASIC, facing outward) at (mid, 1, size-1)
     *   and {@code ReactorPortBlock} (facing outward) at (mid-1, 1, size-1) for size >= 5 (or (0, 1, mid) for 3x3x3)
     * - Interior: 3x3x3 uses 1 central Fuel Rod; >=5x5x5 uses full-interior checkerboard
     *   Fuel Rod columns ((ix+iz)%2 == 0, topped with Control Rod Cap) and Graphite Moderator columns
     *   ((ix+iz)%2 == 1, with Copper Busbar at top of (mid-1, size-2, mid)).
     */
    public static @Nullable BlockState getReactorState(int x, int y, int z, int size, Direction facing) {
        int clamped = Math.clamp(size, NuclearReactorMultiblock.MIN_SIZE, NuclearReactorMultiblock.MAX_SIZE);
        int mid = clamped / 2;
        boolean onX = (x == 0 || x == clamped - 1);
        boolean onY = (y == 0 || y == clamped - 1);
        boolean onZ = (z == 0 || z == clamped - 1);
        int edgeCount = (onX ? 1 : 0) + (onY ? 1 : 0) + (onZ ? 1 : 0);

        if (edgeCount >= 2) {
            return ModBlocks.REACTOR_CASING.get().defaultBlockState();
        }
        if (edgeCount == 1) {
            if (y == 0) {
                return ModBlocks.REACTOR_CASING.get().defaultBlockState();
            }
            if (y == clamped - 1) {
                if (x == mid && z == mid) {
                    return ModBlocks.REACTOR_CONTROL_ROD.get().defaultBlockState();
                }
                return ModBlocks.REACTOR_CASING.get().defaultBlockState();
            }
            if (z == clamped - 1 && y == 1 && x == mid) {
                return ModBlocks.NUCLEAR_REACTORS.get(MachineTier.BASIC).get().defaultBlockState()
                        .setValue(NuclearReactorBlock.FACING, facing);
            }
            if (clamped >= 5 && z == clamped - 1 && y == 1 && x == mid - 1) {
                return ModBlocks.REACTOR_PORT.get().defaultBlockState()
                        .setValue(ReactorPortBlock.FACING, facing);
            }
            if (clamped >= 5 && z == clamped - 1 && y == 1 && x == mid + 1) {
                return ModBlocks.REACTOR_STEAM_PORT.get().defaultBlockState()
                        .setValue(com.cosmicchew.terminalmod.block.ReactorSteamPortBlock.FACING, facing);
            }
            if (clamped == 3 && x == 0 && y == 1 && z == mid) {
                return ModBlocks.REACTOR_PORT.get().defaultBlockState()
                        .setValue(ReactorPortBlock.FACING, facing.getClockWise());
            }
            return ModBlocks.REACTOR_GLASS.get().defaultBlockState();
        }

        // Interior
        if (clamped == 3) {
            return (x == mid && z == mid) ? ModBlocks.REACTOR_FUEL_ROD.get().defaultBlockState() : null;
        }
        int ix = x - 1;
        int iz = z - 1;
        if ((ix + iz) % 2 == 0) {
            return (y == clamped - 2)
                    ? ModBlocks.REACTOR_CONTROL_ROD.get().defaultBlockState()
                    : ModBlocks.REACTOR_FUEL_ROD.get().defaultBlockState();
        }
        return (y == clamped - 2 && x == mid - 1 && z == mid)
                ? ModBlocks.REACTOR_COPPER_BUSBAR.get().defaultBlockState()
                : ModBlocks.GRAPHITE_MODERATOR.get().defaultBlockState();
    }

    /**
     * Canonical Industrial Steam Turbine blueprint (3x3x3 to 18x18x18).
     * Guaranteed to pass {@link SteamTurbineMultiblock} validation 1:1.
     */
    public static @Nullable BlockState getSteamTurbineState(int x, int y, int z, int size, Direction facing) {
        int clamped = Math.clamp(size, SteamTurbineMultiblock.MIN_SIZE, SteamTurbineMultiblock.MAX_SIZE);
        int mid = clamped / 2;
        boolean onX = (x == 0 || x == clamped - 1);
        boolean onY = (y == 0 || y == clamped - 1);
        boolean onZ = (z == 0 || z == clamped - 1);
        int edgeCount = (onX ? 1 : 0) + (onY ? 1 : 0) + (onZ ? 1 : 0);

        if (edgeCount >= 2) {
            return ModBlocks.TURBINE_CASING.get().defaultBlockState();
        }
        if (edgeCount == 1) {
            if (y == 0 || y == clamped - 1) {
                return ModBlocks.TURBINE_CASING.get().defaultBlockState();
            }
            if (z == clamped - 1 && y == 1 && x == mid) {
                return ModBlocks.STEAM_TURBINE_CONTROLLER.get().defaultBlockState()
                        .setValue(com.cosmicchew.terminalmod.block.SteamTurbineControllerBlock.FACING, facing);
            }
            if (clamped >= 5 && z == clamped - 1 && y == 1 && x == mid - 1) {
                return ModBlocks.STEAM_TURBINE_PORT.get().defaultBlockState()
                        .setValue(com.cosmicchew.terminalmod.block.SteamTurbinePortBlock.FACING, facing);
            }
            if (clamped == 3 && x == 0 && y == 1 && z == mid) {
                return ModBlocks.STEAM_TURBINE_PORT.get().defaultBlockState()
                        .setValue(com.cosmicchew.terminalmod.block.SteamTurbinePortBlock.FACING, facing.getClockWise());
            }
            return ModBlocks.TURBINE_GLASS.get().defaultBlockState();
        }
        // Interior: central rotor shaft + electromagnetic copper coils
        if (x == mid && z == mid) {
            return ModBlocks.TURBINE_ROTOR_BLADE.get().defaultBlockState();
        }
        if (clamped == 3) {
            return (y == 1 && Math.abs(x - mid) + Math.abs(z - mid) == 1)
                    ? ModBlocks.TURBINE_COPPER_COIL.get().defaultBlockState()
                    : null;
        }
        if (y == clamped - 2 && Math.abs(x - mid) <= 1 && Math.abs(z - mid) <= 1) {
            return ModBlocks.TURBINE_COPPER_COIL.get().defaultBlockState();
        }
        return (Math.abs(x - mid) <= 1 && Math.abs(z - mid) <= 1 && y < clamped - 2)
                ? ModBlocks.TURBINE_ROTOR_BLADE.get().defaultBlockState()
                : null;
    }

    /**
     * Canonical Power Bank / Substation blueprint (3x3x3 to 18x18x18).
     * Guaranteed to pass {@link PowerBankMultiblock} validation 1:1.
     */
    public static @Nullable BlockState getPowerBankState(int x, int y, int z, int size, Direction facing) {
        int clamped = Math.clamp(size, PowerBankMultiblock.MIN_SIZE, PowerBankMultiblock.MAX_SIZE);
        int mid = clamped / 2;
        boolean onX = (x == 0 || x == clamped - 1);
        boolean onY = (y == 0 || y == clamped - 1);
        boolean onZ = (z == 0 || z == clamped - 1);
        int edgeCount = (onX ? 1 : 0) + (onY ? 1 : 0) + (onZ ? 1 : 0);

        if (edgeCount >= 2) {
            return ModBlocks.TRANSFORMER_CASING.get().defaultBlockState();
        }
        if (edgeCount == 1) {
            if (y == 0) {
                return ModBlocks.TRANSFORMER_CASING.get().defaultBlockState();
            }
            if (y == clamped - 1) {
                if (x == mid && z == mid) {
                    return ModBlocks.TRANSFORMER_BUSHING.get().defaultBlockState();
                }
                return ModBlocks.TRANSFORMER_CASING.get().defaultBlockState();
            }
            if (z == clamped - 1 && y == 1 && x == mid) {
                return ModBlocks.LEAD_ACID_POWER_BANK.get().defaultBlockState();
            }
            if ((clamped >= 5 && z == clamped - 1 && y == 1 && x == mid - 1)
                    || (clamped == 3 && x == 0 && y == 1 && z == mid)) {
                return ModBlocks.POWER_BANK_PORT.get().defaultBlockState();
            }
            return ModBlocks.TRANSFORMER_CORE.get().defaultBlockState();
        }
        if (clamped == 3) {
            return ModBlocks.TRANSFORMER_CORE.get().defaultBlockState();
        }
        int ix = x - 1;
        int iz = z - 1;
        if ((ix + iz) % 2 == 0) {
            return (y == clamped - 2)
                    ? ModBlocks.TRANSFORMER_BUSHING.get().defaultBlockState()
                    : ModBlocks.TRANSFORMER_CORE.get().defaultBlockState();
        }
        return null;
    }

    public static List<LocalEntry> buildLocalBlueprint(int structureType, int size, Direction facing) {
        if (structureType == STRUCTURE_SPACE_ELEVATOR) {
            var blocks = SpaceElevatorMultiblock.getBlueprintBlocks(facing);
            List<LocalEntry> list = new ArrayList<>(blocks.size());
            for (var lb : blocks) {
                list.add(new LocalEntry(lb.x(), lb.y(), lb.z(), lb.state(), roleFromState(lb.state())));
            }
            list.sort(Comparator.comparingInt(LocalEntry::y));
            return list;
        }
        int clamped = Math.clamp(size, 3, 18);
        Direction dir = (facing != null && facing.getAxis().isHorizontal()) ? facing : Direction.SOUTH;
        List<LocalEntry> list = new ArrayList<>();
        for (int y = 0; y < clamped; y++) {
            for (int x = 0; x < clamped; x++) {
                for (int z = 0; z < clamped; z++) {
                    BlockState state = getExpectedState(structureType, x, y, z, clamped, dir);
                    if (state != null) {
                        list.add(new LocalEntry(x, y, z, state, roleFromState(state)));
                    }
                }
            }
        }
        return list;
    }

    public static List<WorldEntry> buildWorldBlueprint(int structureType, BlockPos origin, int size, Direction facing) {
        if (structureType == STRUCTURE_SPACE_ELEVATOR) {
            var blocks = SpaceElevatorMultiblock.getBlueprintBlocks(facing);
            List<WorldEntry> list = new ArrayList<>(blocks.size());
            for (var lb : blocks) {
                BlockPos wp = SpaceElevatorMultiblock.localToWorld(origin, lb.x(), lb.y(), lb.z(), facing);
                list.add(new WorldEntry(wp, lb.state(), roleFromState(lb.state())));
            }
            list.sort(Comparator.comparingInt(e -> e.pos().getY()));
            return list;
        }
        int clamped = Math.clamp(size, 3, 18);
        Direction dir = (facing != null && facing.getAxis().isHorizontal()) ? facing : Direction.SOUTH;
        List<WorldEntry> list = new ArrayList<>();
        for (int y = 0; y < clamped; y++) {
            for (int x = 0; x < clamped; x++) {
                for (int z = 0; z < clamped; z++) {
                    BlockState state = getExpectedState(structureType, x, y, z, clamped, dir);
                    if (state != null) {
                        BlockPos wp = rotateLocal(origin, x, y, z, clamped, dir);
                        list.add(new WorldEntry(wp, state, roleFromState(state)));
                    }
                }
            }
        }
        return list;
    }

    public static Map<Item, Integer> computeBillOfMaterials(int structureType, int size) {
        Map<Item, Integer> counts = new LinkedHashMap<>();
        for (LocalEntry entry : buildLocalBlueprint(structureType, size, Direction.SOUTH)) {
            counts.merge(entry.state().getBlock().asItem(), 1, Integer::sum);
        }
        return counts;
    }

    /**
     * Computes Guidebook BOM counts [casing, glass, fuel, graphite, cap/bushing, port]
     * directly from the canonical blueprint.
     */
    public static int[] computeGuidebookCounts(int mode, int size, int layerFilter) {
        int structureType = switch (mode) {
            case 1 -> STRUCTURE_POWER_BANK;
            case 2 -> STRUCTURE_SPACE_ELEVATOR;
            case 3 -> STRUCTURE_STEAM_TURBINE;
            default -> STRUCTURE_REACTOR;
        };
        int casing = 0, glass = 0, fuel = 0, graphite = 0, cap = 0, port = 0;
        if (structureType == STRUCTURE_SPACE_ELEVATOR) {
            for (LocalEntry entry : buildLocalBlueprint(STRUCTURE_SPACE_ELEVATOR, 11, Direction.SOUTH)) {
                if (layerFilter > 0 && (entry.y() + 1) != layerFilter) continue;
                switch (entry.role()) {
                    case CASING -> casing++;
                    case GLASS -> glass++;
                    case FUEL_ROD -> fuel++;
                    case GRAPHITE -> graphite++;
                    case CONTROL_ROD, BUSBAR -> cap++;
                    case PORT -> port++;
                    default -> {}
                }
            }
            return new int[]{casing, glass, fuel, graphite, cap, port};
        }
        int clamped = Math.clamp(size, 3, 18);
        for (int y = 0; y < clamped; y++) {
            if (layerFilter > 0 && (y + 1) != layerFilter) continue;
            for (int x = 0; x < clamped; x++) {
                for (int z = 0; z < clamped; z++) {
                    switch (classifyRole(structureType, x, y, z, clamped)) {
                        case CASING -> casing++;
                        case GLASS -> glass++;
                        case FUEL_ROD -> fuel++;
                        case GRAPHITE -> graphite++;
                        case CONTROL_ROD, BUSBAR -> cap++;
                        case PORT -> port++;
                        default -> {}
                    }
                }
            }
        }
        return new int[]{casing, glass, fuel, graphite, cap, port};
    }
}
