package com.cosmicchew.terminalmod.block.multiblock;

import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Single unified registry of all AIO Terminal controller-based multiblock definitions,
 * backed by {@link MultiblockBlueprintRegistry}.
 */
public final class AioMultiblockRegistry {
    private static final Map<Integer, AioMultiblockDefinition> BY_TYPE = new LinkedHashMap<>();
    private static final Map<String, AioMultiblockDefinition> BY_ID = new LinkedHashMap<>();
    private static final Map<String, AioMultiblockDefinition> BY_CHAPTER = new LinkedHashMap<>();

    public static final AioMultiblockDefinition NUCLEAR_REACTOR = register(new AioMultiblockDefinition(
            MultiblockBlueprintRegistry.STRUCTURE_REACTOR,
            "nuclear_reactor",
            "multiblock.aioterminalmod.nuclear_reactor",
            NuclearReactorMultiblock.MIN_SIZE,
            NuclearReactorMultiblock.MAX_SIZE,
            true,
            0,
            "multiblock_structure_index"
    ));

    public static final AioMultiblockDefinition POWER_BANK = register(new AioMultiblockDefinition(
            MultiblockBlueprintRegistry.STRUCTURE_POWER_BANK,
            "power_bank",
            "multiblock.aioterminalmod.power_bank",
            PowerBankMultiblock.MIN_SIZE,
            PowerBankMultiblock.MAX_SIZE,
            true,
            1,
            "power_bank_multiblock"
    ));

    public static final AioMultiblockDefinition SPACE_ELEVATOR = register(new AioMultiblockDefinition(
            MultiblockBlueprintRegistry.STRUCTURE_SPACE_ELEVATOR,
            "space_elevator",
            "multiblock.aioterminalmod.space_elevator",
            SpaceElevatorMultiblock.WIDTH,
            SpaceElevatorMultiblock.WIDTH,
            false,
            2,
            "aio_orbital_space_elevator"
    ));

    public static final AioMultiblockDefinition STEAM_TURBINE = register(new AioMultiblockDefinition(
            MultiblockBlueprintRegistry.STRUCTURE_STEAM_TURBINE,
            "steam_turbine",
            "multiblock.aioterminalmod.steam_turbine",
            5,
            SteamTurbineMultiblock.MAX_SIZE,
            true,
            3,
            "steam_turbine"
    ));

    private AioMultiblockRegistry() {}

    private static AioMultiblockDefinition register(AioMultiblockDefinition def) {
        BY_TYPE.put(def.structureType(), def);
        BY_ID.put(def.id(), def);
        BY_CHAPTER.put(def.guidebookChapterId(), def);
        return def;
    }

    @Nullable
    public static AioMultiblockDefinition getByType(int structureType) {
        return BY_TYPE.get(structureType);
    }

    @Nullable
    public static AioMultiblockDefinition getById(String id) {
        return BY_ID.get(id);
    }

    @Nullable
    public static AioMultiblockDefinition getByChapterId(String chapterId) {
        return BY_CHAPTER.get(chapterId);
    }

    public static Collection<AioMultiblockDefinition> all() {
        return Collections.unmodifiableCollection(BY_TYPE.values());
    }
}
