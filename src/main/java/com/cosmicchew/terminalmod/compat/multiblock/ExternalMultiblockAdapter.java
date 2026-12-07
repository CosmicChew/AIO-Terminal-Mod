package com.cosmicchew.terminalmod.compat.multiblock;

import com.cosmicchew.terminalmod.item.StructureBlueprintData;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;

/**
 * Zero-hard-dependency external multiblock introspection and 4-way orientation-aware repair engine.
 * Supports Patchouli data-driven multiblocks, Mekanism multiblocks, AE2 Crafting CPUs / Quantum Rings,
 * and Create Fluid Tanks / Item Vaults / Steam Engines via ModList guards, ResourceManager JSON parsing,
 * and safe reflection.
 */
public final class ExternalMultiblockAdapter {
    private static volatile List<ExternalStructureTemplate> cachedPatchouliTemplates = null;

    public record ExternalStructureTemplate(
            String modId,
            String specName,
            BlockPos dimensions,
            Map<BlockPos, BlockState> relativeBlocks,
            Direction canonicalFacing
    ) {}

    public record MatchResult(
            String specName,
            Direction alignedFacing,
            BlockPos worldOrigin,
            StructureBlueprintData blueprintData,
            int matchScore
    ) {}

    private ExternalMultiblockAdapter() {}

    public static void invalidateCache() {
        cachedPatchouliTemplates = null;
    }

    /**
     * Flood-fills connected structure blocks around {@code seedPos} (up to 32x32x32, max 4096 blocks),
     * skipping air, liquids, and natural terrain.
     */
    public static Map<BlockPos, BlockState> floodFillStructure(Level level, BlockPos seedPos) {
        Map<BlockPos, BlockState> found = new LinkedHashMap<>();
        BlockState seedState = level.getBlockState(seedPos);
        if (isIgnoredScanBlock(seedState)) return found;

        Queue<BlockPos> queue = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        queue.add(seedPos.immutable());
        visited.add(seedPos.immutable());

        int minX = seedPos.getX(), maxX = seedPos.getX();
        int minY = seedPos.getY(), maxY = seedPos.getY();
        int minZ = seedPos.getZ(), maxZ = seedPos.getZ();

        while (!queue.isEmpty() && found.size() < 4096) {
            BlockPos cur = queue.poll();
            if (!level.isLoaded(cur)) continue;
            BlockState st = level.getBlockState(cur);
            if (isIgnoredScanBlock(st)) continue;

            int nMinX = Math.min(minX, cur.getX()), nMaxX = Math.max(maxX, cur.getX());
            int nMinY = Math.min(minY, cur.getY()), nMaxY = Math.max(maxY, cur.getY());
            int nMinZ = Math.min(minZ, cur.getZ()), nMaxZ = Math.max(maxZ, cur.getZ());
            if (nMaxX - nMinX + 1 > StructureBlueprintData.MAX_AXIS_SIZE
                    || nMaxY - nMinY + 1 > StructureBlueprintData.MAX_AXIS_SIZE
                    || nMaxZ - nMinZ + 1 > StructureBlueprintData.MAX_AXIS_SIZE) {
                continue;
            }
            minX = nMinX; maxX = nMaxX;
            minY = nMinY; maxY = nMaxY;
            minZ = nMinZ; maxZ = nMaxZ;
            found.put(cur, st);

            for (Direction dir : Direction.values()) {
                BlockPos next = cur.relative(dir);
                if (!visited.contains(next)) {
                    visited.add(next);
                    queue.add(next);
                }
            }
        }
        return found;
    }

    private static boolean isIgnoredScanBlock(BlockState state) {
        if (state.isAir() || !state.getFluidState().isEmpty()) return true;
        Block b = state.getBlock();
        String path = BuiltInRegistries.BLOCK.getKey(b).getPath();
        if (path.contains("contraption") || path.contains("moving_piston") || path.contains("piston_head")) {
            return true;
        }
        return b == Blocks.DIRT || b == Blocks.GRASS_BLOCK || b == Blocks.STONE || b == Blocks.DEEPSLATE
                || b == Blocks.SAND || b == Blocks.GRAVEL || b == Blocks.BEDROCK
                || b == Blocks.OAK_LEAVES || b == Blocks.SPRUCE_LEAVES || b == Blocks.BIRCH_LEAVES;
    }

    /**
     * Attempts to match a scanned block cluster against external mod specifications (AE2, Create,
     * Mekanism, Patchouli), selecting the optimal 4-way horizontal rotation aligned to surviving
     * directional blocks or {@code fallbackFacing}.
     */
    @Nullable
    public static MatchResult matchAndComplete(
            Level level,
            BlockPos anchorClickPos,
            Map<BlockPos, BlockState> scannedBlocks,
            Direction fallbackFacing
    ) {
        if (scannedBlocks.isEmpty()) return null;

        Direction detectedFacing = detectAnchorFacing(level, anchorClickPos, scannedBlocks, fallbackFacing);

        // 1. AE2 Crafting CPU / Quantum Ring Adapter
        if (ModList.get().isLoaded("ae2")) {
            MatchResult ae2 = tryMatchAe2(scannedBlocks, detectedFacing);
            if (ae2 != null) return ae2;
        }

        // 2. Create Fluid Tank / Item Vault / Steam Engine Adapter
        if (ModList.get().isLoaded("create")) {
            MatchResult create = tryMatchCreate(scannedBlocks, detectedFacing);
            if (create != null) return create;
        }

        // 3. Mekanism Multiblock Cuboid Spec Adapter
        if (ModList.get().isLoaded("mekanism") || ModList.get().isLoaded("mekanismgenerators")) {
            MatchResult mek = tryMatchMekanism(scannedBlocks, detectedFacing);
            if (mek != null) return mek;
        }

        // 4. Patchouli Data-Driven Multiblock Templates (via ResourceManager + optional API probe)
        if (ModList.get().isLoaded("patchouli") && level.getServer() != null) {
            MatchResult patchouli = tryMatchPatchouli(level.getServer().getResourceManager(), scannedBlocks, detectedFacing);
            if (patchouli != null) return patchouli;
        }

        return null;
    }

    private static Direction detectAnchorFacing(
            Level level,
            BlockPos anchorClickPos,
            Map<BlockPos, BlockState> scannedBlocks,
            Direction fallback
    ) {
        BlockState clicked = level.getBlockState(anchorClickPos);
        Direction d = extractHorizontalFacing(clicked);
        if (d != null) return d;
        for (BlockState st : scannedBlocks.values()) {
            d = extractHorizontalFacing(st);
            if (d != null) return d;
        }
        return fallback.getAxis().isHorizontal() ? fallback : Direction.NORTH;
    }

    @Nullable
    private static Direction extractHorizontalFacing(BlockState state) {
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        }
        if (state.hasProperty(BlockStateProperties.FACING)) {
            Direction d = state.getValue(BlockStateProperties.FACING);
            if (d.getAxis().isHorizontal()) return d;
        }
        if (state.hasProperty(BlockStateProperties.AXIS)) {
            Direction.Axis ax = state.getValue(BlockStateProperties.AXIS);
            if (ax == Direction.Axis.X) return Direction.EAST;
            if (ax == Direction.Axis.Z) return Direction.NORTH;
        }
        return null;
    }

    @Nullable
    private static MatchResult tryMatchAe2(Map<BlockPos, BlockState> scanned, Direction facing) {
        boolean hasCpu = false;
        boolean hasQuantum = false;
        BlockState defaultCpu = null;
        BlockState quantumRing = null;
        BlockState quantumLink = null;

        for (BlockState st : scanned.values()) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(st.getBlock());
            if (!"ae2".equals(id.getNamespace())) continue;
            String path = id.getPath();
            if (path.contains("crafting_unit") || path.contains("crafting_accelerator")
                    || path.contains("crafting_storage") || path.contains("crafting_monitor")) {
                hasCpu = true;
                if (path.contains("crafting_unit") || defaultCpu == null) defaultCpu = st;
            } else if (path.equals("quantum_ring")) {
                hasQuantum = true;
                quantumRing = st;
            } else if (path.equals("quantum_link")) {
                hasQuantum = true;
                quantumLink = st;
            }
        }

        if (hasQuantum && quantumRing != null) {
            BlockPos min = minPos(scanned.keySet());
            Map<BlockPos, BlockState> completed = new LinkedHashMap<>();
            BlockState link = quantumLink != null ? quantumLink
                    : BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("ae2", "quantum_link"))
                    .map(Block::defaultBlockState).orElse(quantumRing);
            boolean zPlane = facing == Direction.NORTH || facing == Direction.SOUTH;
            for (int a = 0; a < 3; a++) {
                for (int b = 0; b < 3; b++) {
                    BlockPos p = zPlane ? min.offset(a, b, 0) : min.offset(0, b, a);
                    BlockState existing = scanned.get(p);
                    if (existing != null) {
                        completed.put(p, existing);
                    } else {
                        completed.put(p, (a == 1 && b == 1) ? link : quantumRing);
                    }
                }
            }
            return buildMatchResult("AE2 Quantum Ring", facing, completed, scanned.size());
        }

        if (hasCpu && defaultCpu != null) {
            BlockPos min = minPos(scanned.keySet());
            BlockPos max = maxPos(scanned.keySet());
            Map<BlockPos, BlockState> completed = new LinkedHashMap<>();
            BlockState filler = BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("ae2", "crafting_unit"))
                    .map(Block::defaultBlockState).orElse(defaultCpu);
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int x = min.getX(); x <= max.getX(); x++) {
                    for (int z = min.getZ(); z <= max.getZ(); z++) {
                        BlockPos p = new BlockPos(x, y, z);
                        completed.put(p, scanned.getOrDefault(p, filler));
                    }
                }
            }
            return buildMatchResult("AE2 Crafting CPU", facing, completed, scanned.size());
        }

        return null;
    }

    @Nullable
    private static MatchResult tryMatchCreate(Map<BlockPos, BlockState> scanned, Direction facing) {
        String matchedType = null;
        BlockState primaryState = null;
        for (BlockState st : scanned.values()) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(st.getBlock());
            if (!"create".equals(id.getNamespace())) continue;
            String path = id.getPath();
            if (path.equals("fluid_tank")) {
                matchedType = "Create Fluid Tank";
                primaryState = st;
                break;
            } else if (path.equals("item_vault")) {
                matchedType = "Create Item Vault";
                primaryState = st;
                break;
            } else if (path.equals("steam_engine")) {
                matchedType = "Create Steam Engine";
                primaryState = st;
                break;
            }
        }
        if (matchedType == null || primaryState == null) return null;

        Map<BlockPos, BlockState> completed = new LinkedHashMap<>(scanned);
        if (!matchedType.equals("Create Steam Engine")) {
            BlockPos min = minPos(scanned.keySet());
            BlockPos max = maxPos(scanned.keySet());
            int sx = max.getX() - min.getX() + 1;
            int sz = max.getZ() - min.getZ() + 1;
            if (sx <= 3 && sz <= 3) {
                for (int y = min.getY(); y <= max.getY(); y++) {
                    for (int x = min.getX(); x <= max.getX(); x++) {
                        for (int z = min.getZ(); z <= max.getZ(); z++) {
                            BlockPos p = new BlockPos(x, y, z);
                            completed.putIfAbsent(p, primaryState);
                        }
                    }
                }
            }
        }
        return buildMatchResult(matchedType, facing, completed, scanned.size());
    }

    @Nullable
    private static MatchResult tryMatchMekanism(Map<BlockPos, BlockState> scanned, Direction facing) {
        BlockState casing = null;
        String specName = null;
        for (BlockState st : scanned.values()) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(st.getBlock());
            String ns = id.getNamespace();
            if (!"mekanism".equals(ns) && !"mekanismgenerators".equals(ns)) continue;
            String path = id.getPath();
            if (path.contains("fission_reactor_casing")) {
                specName = "Mekanism Fission Reactor";
                casing = st;
                break;
            } else if (path.contains("turbine_casing")) {
                specName = "Mekanism Industrial Turbine";
                casing = st;
                break;
            } else if (path.contains("boiler_casing")) {
                specName = "Mekanism Thermoelectric Boiler";
                casing = st;
                break;
            } else if (path.contains("dynamic_tank")) {
                specName = "Mekanism Dynamic Tank";
                casing = st;
                break;
            } else if (path.contains("induction_casing")) {
                specName = "Mekanism Induction Matrix";
                casing = st;
                break;
            }
        }
        if (specName == null || casing == null) return null;

        BlockPos min = minPos(scanned.keySet());
        BlockPos max = maxPos(scanned.keySet());
        int sx = max.getX() - min.getX() + 1;
        int sy = max.getY() - min.getY() + 1;
        int sz = max.getZ() - min.getZ() + 1;
        Map<BlockPos, BlockState> completed = new LinkedHashMap<>(scanned);

        if (sx >= 3 && sy >= 3 && sz >= 3 && sx <= 18 && sy <= 18 && sz <= 18) {
            for (int y = min.getY(); y <= max.getY(); y++) {
                for (int x = min.getX(); x <= max.getX(); x++) {
                    for (int z = min.getZ(); z <= max.getZ(); z++) {
                        boolean onShell = x == min.getX() || x == max.getX()
                                || y == min.getY() || y == max.getY()
                                || z == min.getZ() || z == max.getZ();
                        if (onShell) {
                            completed.putIfAbsent(new BlockPos(x, y, z), casing);
                        }
                    }
                }
            }
        }
        return buildMatchResult(specName, facing, completed, scanned.size());
    }

    @Nullable
    private static MatchResult tryMatchPatchouli(
            ResourceManager resourceManager,
            Map<BlockPos, BlockState> scanned,
            Direction preferredFacing
    ) {
        List<ExternalStructureTemplate> templates = getPatchouliTemplates(resourceManager);
        if (templates.isEmpty()) return null;

        BlockPos worldMin = minPos(scanned.keySet());
        ExternalStructureTemplate bestTemplate = null;
        Rotation bestRot = Rotation.NONE;
        int bestScore = 0;

        for (ExternalStructureTemplate tpl : templates) {
            for (Rotation rot : Rotation.values()) {
                int score = 0;
                for (var entry : tpl.relativeBlocks().entrySet()) {
                    BlockPos rp = rotateRelPos(entry.getKey(), tpl.dimensions(), rot);
                    BlockPos wp = worldMin.offset(rp);
                    BlockState cur = scanned.get(wp);
                    if (cur != null && cur.getBlock() == entry.getValue().getBlock()) {
                        score++;
                    }
                }
                if (score > bestScore && score >= Math.max(3, tpl.relativeBlocks().size() / 3)) {
                    bestScore = score;
                    bestTemplate = tpl;
                    bestRot = rot;
                }
            }
        }

        if (bestTemplate == null) return null;

        Map<BlockPos, BlockState> completed = new LinkedHashMap<>();
        for (var entry : bestTemplate.relativeBlocks().entrySet()) {
            BlockPos rp = rotateRelPos(entry.getKey(), bestTemplate.dimensions(), bestRot);
            BlockPos wp = worldMin.offset(rp);
            BlockState rotatedExpected = entry.getValue().rotate(bestRot);
            completed.put(wp, scanned.getOrDefault(wp, rotatedExpected));
        }
        Direction aligned = bestRot.rotate(bestTemplate.canonicalFacing());
        return buildMatchResult(bestTemplate.specName(), aligned != null ? aligned : preferredFacing, completed, bestScore);
    }

    private static List<ExternalStructureTemplate> getPatchouliTemplates(ResourceManager resourceManager) {
        List<ExternalStructureTemplate> cached = cachedPatchouliTemplates;
        if (cached != null) return cached;

        // Safe reflective API check so missing/changed Patchouli versions never crash
        try {
            Class<?> apiClass = Class.forName("vazkii.patchouli.api.PatchouliAPI");
            apiClass.getMethod("get").invoke(null);
        } catch (Throwable ignored) {}

        List<ExternalStructureTemplate> parsed = new ArrayList<>();
        try {
            Map<Identifier, Resource> resources = resourceManager.listResources(
                    "patchouli_books", p -> p.getPath().endsWith(".json"));
            for (var entry : resources.entrySet()) {
                if (!entry.getKey().getPath().contains("/entries/")) continue;
                try (var reader = new InputStreamReader(entry.getValue().open(), StandardCharsets.UTF_8)) {
                    JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                    String entryName = root.has("name") ? root.get("name").getAsString() : entry.getKey().getPath();
                    if (!root.has("pages") || !root.get("pages").isJsonArray()) continue;
                    for (JsonElement pageEl : root.getAsJsonArray("pages")) {
                        if (!pageEl.isJsonObject()) continue;
                        JsonObject page = pageEl.getAsJsonObject();
                        if (!page.has("type") || !"patchouli:multiblock".equals(page.get("type").getAsString())) continue;
                        if (!page.has("multiblock") || !page.get("multiblock").isJsonObject()) continue;
                        ExternalStructureTemplate tpl = parsePatchouliMultiblock(
                                entry.getKey().getNamespace(), entryName, page.getAsJsonObject("multiblock"));
                        if (tpl != null) parsed.add(tpl);
                    }
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}

        cachedPatchouliTemplates = parsed;
        return parsed;
    }

    @Nullable
    private static ExternalStructureTemplate parsePatchouliMultiblock(String modId, String name, JsonObject mb) {
        if (!mb.has("pattern") || !mb.has("mapping")) return null;
        JsonObject mapping = mb.getAsJsonObject("mapping");
        Map<Character, BlockState> charMap = new HashMap<>();
        for (var e : mapping.entrySet()) {
            if (e.getKey().isEmpty()) continue;
            char ch = e.getKey().charAt(0);
            String blockSpec = e.getValue().getAsString().split("\\[")[0];
            if (blockSpec.startsWith("#")) continue;
            Optional<Block> opt = BuiltInRegistries.BLOCK.getOptional(Identifier.tryParse(blockSpec));
            opt.ifPresent(b -> charMap.put(ch, b.defaultBlockState()));
        }
        if (charMap.isEmpty()) return null;

        JsonArray layers = mb.getAsJsonArray("pattern");
        Map<BlockPos, BlockState> relBlocks = new LinkedHashMap<>();
        int maxX = 0, maxY = layers.size(), maxZ = 0;
        for (int y = 0; y < layers.size(); y++) {
            JsonArray rows = layers.get(y).getAsJsonArray();
            maxZ = Math.max(maxZ, rows.size());
            for (int z = 0; z < rows.size(); z++) {
                String row = rows.get(z).getAsString();
                maxX = Math.max(maxX, row.length());
                for (int x = 0; x < row.length(); x++) {
                    char c = row.charAt(x);
                    if (c == ' ' || c == '_') continue;
                    BlockState st = charMap.get(c);
                    if (st != null) {
                        relBlocks.put(new BlockPos(x, y, z), st);
                    }
                }
            }
        }
        if (relBlocks.isEmpty() || maxX > 32 || maxY > 32 || maxZ > 32) return null;
        return new ExternalStructureTemplate(modId, name, new BlockPos(maxX, maxY, maxZ), relBlocks, Direction.NORTH);
    }

    private static BlockPos rotateRelPos(BlockPos rel, BlockPos dims, Rotation rot) {
        return switch (rot) {
            case NONE -> rel;
            case CLOCKWISE_90 -> new BlockPos(dims.getZ() - 1 - rel.getZ(), rel.getY(), rel.getX());
            case CLOCKWISE_180 -> new BlockPos(dims.getX() - 1 - rel.getX(), rel.getY(), dims.getZ() - 1 - rel.getZ());
            case COUNTERCLOCKWISE_90 -> new BlockPos(rel.getZ(), rel.getY(), dims.getX() - 1 - rel.getX());
        };
    }

    private static MatchResult buildMatchResult(String specName, Direction facing, Map<BlockPos, BlockState> blocks, int score) {
        BlockPos min = minPos(blocks.keySet());
        BlockPos max = maxPos(blocks.keySet());
        StructureBlueprintData bp = StructureBlueprintData.capture(
                specName + " (" + facing.getName().toUpperCase() + ")",
                min, max,
                pos -> blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState()),
                true
        );
        return new MatchResult(specName, facing, min, bp, score);
    }

    private static BlockPos minPos(Set<BlockPos> positions) {
        int x = Integer.MAX_VALUE, y = Integer.MAX_VALUE, z = Integer.MAX_VALUE;
        for (BlockPos p : positions) {
            x = Math.min(x, p.getX());
            y = Math.min(y, p.getY());
            z = Math.min(z, p.getZ());
        }
        return new BlockPos(x, y, z);
    }

    private static BlockPos maxPos(Set<BlockPos> positions) {
        int x = Integer.MIN_VALUE, y = Integer.MIN_VALUE, z = Integer.MIN_VALUE;
        for (BlockPos p : positions) {
            x = Math.max(x, p.getX());
            y = Math.max(y, p.getY());
            z = Math.max(z, p.getZ());
        }
        return new BlockPos(x, y, z);
    }
}
