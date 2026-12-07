package com.cosmicchew.terminalmod.radiation;

import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.init.ModAttachments;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Sparse per-dimension chunk radiation contamination store with exponential half-life decay.
 * Automatically prunes chunks once decayed below 0.1 mSv/h.
 */
public class ChunkRadiationSavedData {
    public static final float PRUNE_THRESHOLD = 0.1F;

    public record Entry(float rateMsvPerHour, long lastTick) {}

    private record SerializedEntry(long chunkPos, float rate, long lastTick) {
        static final Codec<SerializedEntry> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.LONG.fieldOf("pos").forGetter(SerializedEntry::chunkPos),
                Codec.FLOAT.fieldOf("rate").forGetter(SerializedEntry::rate),
                Codec.LONG.fieldOf("tick").forGetter(SerializedEntry::lastTick)
        ).apply(inst, SerializedEntry::new));
    }

    public static final Codec<ChunkRadiationSavedData> CODEC = SerializedEntry.CODEC.listOf()
            .xmap(ChunkRadiationSavedData::fromList, ChunkRadiationSavedData::toList);

    private final Map<Long, Entry> chunks = new HashMap<>();

    public ChunkRadiationSavedData() {}

    private static ChunkRadiationSavedData fromList(List<SerializedEntry> list) {
        ChunkRadiationSavedData data = new ChunkRadiationSavedData();
        for (SerializedEntry e : list) {
            if (e.rate() >= PRUNE_THRESHOLD) {
                data.chunks.put(e.chunkPos(), new Entry(e.rate(), e.lastTick()));
            }
        }
        return data;
    }

    private List<SerializedEntry> toList() {
        List<SerializedEntry> out = new ArrayList<>(chunks.size());
        for (var e : chunks.entrySet()) {
            out.add(new SerializedEntry(e.getKey(), e.getValue().rateMsvPerHour(), e.getValue().lastTick()));
        }
        return out;
    }

    public static ChunkRadiationSavedData get(ServerLevel level) {
        return level.getData(ModAttachments.CHUNK_RADIATION.get());
    }

    public static ChunkPos fromBlockPos(BlockPos pos) {
        return new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4);
    }

    private static long packChunkPos(ChunkPos cp) {
        return ((long) cp.x() & 0xFFFFFFFFL) | (((long) cp.z() & 0xFFFFFFFFL) << 32);
    }

    public float getDecayedRate(ServerLevel level, ChunkPos cp) {
        long key = packChunkPos(cp);
        Entry e = chunks.get(key);
        if (e == null) return 0.0F;
        long now = level.getGameTime();
        long elapsed = Math.max(0L, now - e.lastTick());
        double halfLife = Math.max(200.0, ServerConfig.getRadiationHalfLifeTicks());
        float decayed = (float) (e.rateMsvPerHour() * Math.pow(0.5, elapsed / halfLife));
        if (decayed < PRUNE_THRESHOLD) {
            chunks.remove(key);
            return 0.0F;
        }
        return decayed;
    }

    public int getRemainingCooldownSeconds(ServerLevel level, ChunkPos cp) {
        float rate = getDecayedRate(level, cp);
        if (rate < PRUNE_THRESHOLD) return 0;
        double halfLife = Math.max(200.0, ServerConfig.getRadiationHalfLifeTicks());
        double ticksLeft = halfLife * (Math.log(rate / PRUNE_THRESHOLD) / Math.log(2.0));
        return Math.max(1, (int) Math.ceil(ticksLeft / 20.0));
    }

    public void addRadiation(ServerLevel level, BlockPos pos, float amountMsvPerHour, boolean spreadNeighbors) {
        if (amountMsvPerHour <= 0.0F) return;
        ChunkPos center = fromBlockPos(pos);
        addToChunk(level, center, amountMsvPerHour);
        if (spreadNeighbors) {
            float neighborAmt = amountMsvPerHour * 0.35F;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    addToChunk(level, new ChunkPos(center.x() + dx, center.z() + dz), neighborAmt);
                }
            }
        }
    }

    private void addToChunk(ServerLevel level, ChunkPos cp, float amount) {
        float cur = getDecayedRate(level, cp);
        float next = Math.min(2000.0F, cur + amount);
        if (next >= PRUNE_THRESHOLD) {
            chunks.put(packChunkPos(cp), new Entry(next, level.getGameTime()));
        }
    }

    public void accelerateDecay(ServerLevel level, BlockPos centerPos, int radiusChunks, float multiplier) {
        ChunkPos center = fromBlockPos(centerPos);
        long now = level.getGameTime();
        double halfLife = Math.max(200.0, ServerConfig.getRadiationHalfLifeTicks());
        // Apply extra decay equivalent to (multiplier - 1) seconds per second
        double extraTicks = 20.0 * Math.max(1.0, multiplier - 1.0);
        double factor = Math.pow(0.5, extraTicks / halfLife);

        for (int dx = -radiusChunks; dx <= radiusChunks; dx++) {
            for (int dz = -radiusChunks; dz <= radiusChunks; dz++) {
                ChunkPos cp = new ChunkPos(center.x() + dx, center.z() + dz);
                float cur = getDecayedRate(level, cp);
                if (cur >= PRUNE_THRESHOLD) {
                    float next = (float) (cur * factor);
                    if (next < PRUNE_THRESHOLD) {
                        chunks.remove(packChunkPos(cp));
                    } else {
                        chunks.put(packChunkPos(cp), new Entry(next, now));
                    }
                }
            }
        }
    }

    public void pruneExpired(ServerLevel level) {
        long now = level.getGameTime();
        double halfLife = Math.max(200.0, ServerConfig.getRadiationHalfLifeTicks());
        Iterator<Map.Entry<Long, Entry>> it = chunks.entrySet().iterator();
        while (it.hasNext()) {
            Entry e = it.next().getValue();
            long elapsed = Math.max(0L, now - e.lastTick());
            float decayed = (float) (e.rateMsvPerHour() * Math.pow(0.5, elapsed / halfLife));
            if (decayed < PRUNE_THRESHOLD) {
                it.remove();
            }
        }
    }
}
