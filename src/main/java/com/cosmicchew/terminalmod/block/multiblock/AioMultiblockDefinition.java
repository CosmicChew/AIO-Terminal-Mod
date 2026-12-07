package com.cosmicchew.terminalmod.block.multiblock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Canonical single-source-of-truth descriptor for a registered AIO Terminal multiblock structure,
 * unifying Guidebook 3D visualization, Construction Robot build ordering, BOM calculation,
 * and in-world silhouette rendering.
 */
public record AioMultiblockDefinition(
        int structureType,
        String id,
        String translationKey,
        int minSize,
        int maxSize,
        boolean scalable,
        int guidebookMode,
        String guidebookChapterId
) {
    /**
     * Returns an ordered world placement plan (bottom-to-top by Y, then structural casings/glass
     * before internal components, and ports/controller last within each Y layer) so multiblock
     * formation triggers cleanly on final block placement.
     */
    public List<MultiblockBlueprintRegistry.WorldEntry> buildOrderedWorldPlan(BlockPos origin, int requestedSize, Direction facing) {
        int clamped = Math.clamp(requestedSize, minSize, maxSize);
        List<MultiblockBlueprintRegistry.WorldEntry> entries = new ArrayList<>(
                MultiblockBlueprintRegistry.buildWorldBlueprint(structureType, origin, clamped, facing));
        entries.sort(Comparator
                .comparingInt((MultiblockBlueprintRegistry.WorldEntry e) -> e.pos().getY())
                .thenComparingInt(e -> buildPriority(e.role())));
        return entries;
    }

    public Map<Item, Integer> computeBillOfMaterials(int requestedSize) {
        int clamped = Math.clamp(requestedSize, minSize, maxSize);
        return MultiblockBlueprintRegistry.computeBillOfMaterials(structureType, clamped);
    }

    private static int buildPriority(MultiblockBlueprintRegistry.Role role) {
        return switch (role) {
            case CASING, GLASS -> 0;
            case FUEL_ROD, GRAPHITE, CONTROL_ROD, BUSBAR -> 1;
            case PORT -> 2;
            case CONTROLLER -> 3;
            default -> 4;
        };
    }
}
