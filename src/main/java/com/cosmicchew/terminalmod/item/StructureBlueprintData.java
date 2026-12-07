package com.cosmicchew.terminalmod.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable DataComponent payload storing a scanned player-built structure blueprint
 * (up to 32x32x32), with deduplicated BlockState palette and bottom-to-top relative entries.
 */
public record StructureBlueprintData(
        String name,
        BlockPos dimensions,
        List<BlockState> palette,
        List<BlueprintBlockEntry> blocks
) {
    public static final int MAX_AXIS_SIZE = 32;

    public record BlueprintBlockEntry(BlockPos relPos, int paletteIndex) {
        public static final Codec<BlueprintBlockEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(BlueprintBlockEntry::relPos),
                Codec.INT.fieldOf("idx").forGetter(BlueprintBlockEntry::paletteIndex)
        ).apply(instance, BlueprintBlockEntry::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, BlueprintBlockEntry> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, BlueprintBlockEntry::relPos,
                ByteBufCodecs.VAR_INT, BlueprintBlockEntry::paletteIndex,
                BlueprintBlockEntry::new
        );
    }

    public static final Codec<StructureBlueprintData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.optionalFieldOf("name", "Scanned Structure").forGetter(StructureBlueprintData::name),
            BlockPos.CODEC.fieldOf("dimensions").forGetter(StructureBlueprintData::dimensions),
            BlockState.CODEC.listOf().fieldOf("palette").forGetter(StructureBlueprintData::palette),
            BlueprintBlockEntry.CODEC.listOf().fieldOf("blocks").forGetter(StructureBlueprintData::blocks)
    ).apply(instance, StructureBlueprintData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, StructureBlueprintData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, StructureBlueprintData::name,
            BlockPos.STREAM_CODEC, StructureBlueprintData::dimensions,
            ByteBufCodecs.fromCodecWithRegistries(BlockState.CODEC).apply(ByteBufCodecs.list()), StructureBlueprintData::palette,
            BlueprintBlockEntry.STREAM_CODEC.apply(ByteBufCodecs.list()), StructureBlueprintData::blocks,
            StructureBlueprintData::new
    );

    public static boolean isBaseExcludedBlock(BlockState state) {
        if (state.isAir() || !state.getFluidState().isEmpty()) return true;
        Block b = state.getBlock();
        return b == Blocks.BEDROCK || b == Blocks.COMMAND_BLOCK || b == Blocks.CHAIN_COMMAND_BLOCK
                || b == Blocks.REPEATING_COMMAND_BLOCK || b == Blocks.SPAWNER
                || b == Blocks.BARRIER || b == Blocks.STRUCTURE_BLOCK || b == Blocks.JIGSAW;
    }

    public static boolean isExcludedBlock(BlockState state) {
        return isBaseExcludedBlock(state) || state.hasBlockEntity();
    }

    public static StructureBlueprintData capture(
            String name,
            BlockPos min,
            BlockPos max,
            java.util.function.Function<BlockPos, BlockState> stateLookup
    ) {
        return capture(name, min, max, stateLookup, false);
    }

    public static StructureBlueprintData capture(
            String name,
            BlockPos min,
            BlockPos max,
            java.util.function.Function<BlockPos, BlockState> stateLookup,
            boolean allowBlockEntities
    ) {
        int sizeX = max.getX() - min.getX() + 1;
        int sizeY = max.getY() - min.getY() + 1;
        int sizeZ = max.getZ() - min.getZ() + 1;

        Map<BlockState, Integer> paletteMap = new LinkedHashMap<>();
        List<BlockState> palette = new ArrayList<>();
        List<BlueprintBlockEntry> entries = new ArrayList<>();

        for (int y = 0; y < sizeY; y++) {
            for (int x = 0; x < sizeX; x++) {
                for (int z = 0; z < sizeZ; z++) {
                    BlockPos worldPos = min.offset(x, y, z);
                    BlockState st = stateLookup.apply(worldPos);
                    if (allowBlockEntities ? isBaseExcludedBlock(st) : isExcludedBlock(st)) continue;
                    Integer idx = paletteMap.get(st);
                    if (idx == null) {
                        idx = palette.size();
                        paletteMap.put(st, idx);
                        palette.add(st);
                    }
                    entries.add(new BlueprintBlockEntry(new BlockPos(x, y, z), idx));
                }
            }
        }
        entries.sort(Comparator.comparingInt(e -> e.relPos().getY()));
        return new StructureBlueprintData(name, new BlockPos(sizeX, sizeY, sizeZ), List.copyOf(palette), List.copyOf(entries));
    }

    public StructureBlueprintData withName(String newName) {
        String clean = (newName == null || newName.isBlank()) ? this.name : newName.trim();
        return new StructureBlueprintData(clean, this.dimensions, this.palette, this.blocks);
    }

    public record WorldBlock(BlockPos pos, BlockState state) {}

    public List<WorldBlock> transformToWorld(BlockPos anchor, Direction facing) {
        Rotation rot = switch (facing) {
            case EAST -> Rotation.CLOCKWISE_90;
            case SOUTH -> Rotation.CLOCKWISE_180;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        int maxX = Math.max(0, dimensions.getX() - 1);
        int maxZ = Math.max(0, dimensions.getZ() - 1);
        List<WorldBlock> out = new ArrayList<>(blocks.size());
        for (BlueprintBlockEntry entry : blocks) {
            if (entry.paletteIndex() < 0 || entry.paletteIndex() >= palette.size()) continue;
            BlockState st = palette.get(entry.paletteIndex()).rotate(rot);
            int rx = entry.relPos().getX();
            int ry = entry.relPos().getY();
            int rz = entry.relPos().getZ();
            BlockPos rotatedRel = switch (rot) {
                case CLOCKWISE_90 -> new BlockPos(maxZ - rz, ry, rx);
                case CLOCKWISE_180 -> new BlockPos(maxX - rx, ry, maxZ - rz);
                case COUNTERCLOCKWISE_90 -> new BlockPos(rz, ry, maxX - rx);
                default -> new BlockPos(rx, ry, rz);
            };
            out.add(new WorldBlock(anchor.offset(rotatedRel), st));
        }
        return out;
    }
}
