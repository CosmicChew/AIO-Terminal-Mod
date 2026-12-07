package com.cosmicchew.terminalmod.entity;

import com.cosmicchew.terminalmod.block.multiblock.AioMultiblockDefinition;
import com.cosmicchew.terminalmod.block.multiblock.AioMultiblockRegistry;
import com.cosmicchew.terminalmod.block.multiblock.MultiblockBlueprintRegistry;
import com.cosmicchew.terminalmod.item.ConstructorRobotData;
import com.cosmicchew.terminalmod.item.StructureBlueprintData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Generates deterministic, bottom-to-top multiblock placement plans for the
 * {@link AioConstructorRobotEntity} directly from {@link MultiblockBlueprintRegistry}.
 */
public final class RobotBlueprintHelper {
    public record PlacementStep(BlockPos pos, BlockState state) {}

    private RobotBlueprintHelper() {}

    public static List<PlacementStep> buildPlan(ConstructorRobotData.RobotBuildTask task) {
        if (task.structureType() == MultiblockBlueprintRegistry.STRUCTURE_CUSTOM && task.blueprint().isPresent()) {
            var worldBlocks = task.blueprint().get().transformToWorld(task.origin(), task.facing());
            List<PlacementStep> customSteps = new ArrayList<>(worldBlocks.size());
            for (var wb : worldBlocks) {
                customSteps.add(new PlacementStep(wb.pos(), wb.state()));
            }
            customSteps.sort(Comparator.comparingInt(s -> s.pos().getY()));
            return customSteps;
        }
        Direction facing = task.facing().getAxis().isHorizontal() ? task.facing() : Direction.SOUTH;
        AioMultiblockDefinition def = AioMultiblockRegistry.getByType(task.structureType());
        var worldEntries = (def != null)
                ? def.buildOrderedWorldPlan(task.origin(), task.size(), facing)
                : MultiblockBlueprintRegistry.buildWorldBlueprint(
                        task.structureType(), task.origin(), Math.clamp(task.size(), 3, 18), facing);
        List<PlacementStep> steps = new ArrayList<>(worldEntries.size());
        for (var entry : worldEntries) {
            steps.add(new PlacementStep(entry.pos(), entry.state()));
        }
        return steps;
    }

    public static Map<Item, Integer> computeRequiredCounts(List<PlacementStep> plan) {
        Map<Item, Integer> counts = new LinkedHashMap<>();
        for (PlacementStep step : plan) {
            Item item = step.state().getBlock().asItem();
            counts.merge(item, 1, Integer::sum);
        }
        return counts;
    }

    /**
     * Generates a canonical {@link StructureBlueprintData} for one of the built-in multiblocks:
     * 0 = AIO Nuclear Reactor (3..18), 1 = AIO Power Bank (3..18),
     * 3 = AIO Orbital Space Elevator (11x9x11), 4 = AIO Steam Turbine (5..18).
     */
    public static StructureBlueprintData buildBuiltinBlueprint(int structureType, int size) {
        int minSize = (structureType == MultiblockBlueprintRegistry.STRUCTURE_STEAM_TURBINE) ? 5 : 3;
        int clamped = Math.clamp(size, minSize, 18);
        var localEntries = MultiblockBlueprintRegistry.buildLocalBlueprint(structureType, clamped, Direction.SOUTH);
        Map<BlockState, Integer> paletteMap = new LinkedHashMap<>();
        List<BlockState> palette = new ArrayList<>();
        List<StructureBlueprintData.BlueprintBlockEntry> entries = new ArrayList<>(localEntries.size());
        for (var le : localEntries) {
            Integer idx = paletteMap.get(le.state());
            if (idx == null) {
                idx = palette.size();
                paletteMap.put(le.state(), idx);
                palette.add(le.state());
            }
            entries.add(new StructureBlueprintData.BlueprintBlockEntry(
                    new BlockPos(le.x(), le.y(), le.z()), idx));
        }
        if (structureType == MultiblockBlueprintRegistry.STRUCTURE_SPACE_ELEVATOR) {
            return new StructureBlueprintData(
                    "AIO Orbital Space Elevator",
                    new BlockPos(11, 9, 11),
                    palette,
                    entries
            );
        }
        String prefix = switch (structureType) {
            case MultiblockBlueprintRegistry.STRUCTURE_POWER_BANK -> "AIO Power Bank ";
            case MultiblockBlueprintRegistry.STRUCTURE_STEAM_TURBINE -> "AIO Steam Turbine ";
            default -> "AIO Nuclear Reactor ";
        };
        String label = prefix + clamped + "x" + clamped + "x" + clamped;
        return new StructureBlueprintData(
                label,
                new BlockPos(clamped, clamped, clamped),
                palette,
                entries
        );
    }
}
