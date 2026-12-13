package com.cosmicchew.terminalmod.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Persistent surveillance archive stored on an AIO Storage Drive ({@link ItemDiskDriveItem}):
 * holds compressed RGB565 PiP snapshots and named Scout Drone patrol route presets.
 */
public record SurveillanceSnapshotData(
        List<SnapshotEntry> snapshots,
        List<PatrolPreset> patrolPresets
) {
    public static final int SNAPSHOT_WIDTH = 48;
    public static final int SNAPSHOT_HEIGHT = 27;
    public static final int MAX_SNAPSHOT_BYTES = SNAPSHOT_WIDTH * SNAPSHOT_HEIGHT * 2; // 2592 bytes RGB565
    public static final int MAX_SNAPSHOTS_HARD_CAP = 128;
    public static final int MAX_PRESETS_HARD_CAP = 16;
    public static final int MAX_PRESET_WAYPOINTS = 16;

    public static final SurveillanceSnapshotData EMPTY = new SurveillanceSnapshotData(List.of(), List.of());

    public record SnapshotEntry(
            String id,
            long timestampMs,
            String dimension,
            double x,
            double y,
            double z,
            String sourceKind,
            String sourceName,
            int visionMode,
            String targetSummary,
            int width,
            int height,
            String rgb565Base64
    ) {
        public static final Codec<SnapshotEntry> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.STRING.fieldOf("id").forGetter(SnapshotEntry::id),
                Codec.LONG.optionalFieldOf("ts", 0L).forGetter(SnapshotEntry::timestampMs),
                Codec.STRING.optionalFieldOf("dim", "minecraft:overworld").forGetter(SnapshotEntry::dimension),
                Codec.DOUBLE.optionalFieldOf("x", 0.0).forGetter(SnapshotEntry::x),
                Codec.DOUBLE.optionalFieldOf("y", 0.0).forGetter(SnapshotEntry::y),
                Codec.DOUBLE.optionalFieldOf("z", 0.0).forGetter(SnapshotEntry::z),
                Codec.STRING.optionalFieldOf("kind", "DRONE").forGetter(SnapshotEntry::sourceKind),
                Codec.STRING.optionalFieldOf("name", "Feed").forGetter(SnapshotEntry::sourceName),
                Codec.INT.optionalFieldOf("vision", 0).forGetter(SnapshotEntry::visionMode),
                Codec.STRING.optionalFieldOf("summary", "").forGetter(SnapshotEntry::targetSummary),
                Codec.INT.optionalFieldOf("w", SNAPSHOT_WIDTH).forGetter(SnapshotEntry::width),
                Codec.INT.optionalFieldOf("h", SNAPSHOT_HEIGHT).forGetter(SnapshotEntry::height),
                Codec.STRING.optionalFieldOf("img", "").forGetter(SnapshotEntry::rgb565Base64)
        ).apply(inst, SnapshotEntry::new));

        public static final StreamCodec<ByteBuf, SnapshotEntry> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public SnapshotEntry decode(ByteBuf buf) {
                String id = ByteBufCodecs.STRING_UTF8.decode(buf);
                long ts = ByteBufCodecs.VAR_LONG.decode(buf);
                String dim = ByteBufCodecs.STRING_UTF8.decode(buf);
                double x = buf.readDouble();
                double y = buf.readDouble();
                double z = buf.readDouble();
                String kind = ByteBufCodecs.STRING_UTF8.decode(buf);
                String name = ByteBufCodecs.STRING_UTF8.decode(buf);
                int vision = ByteBufCodecs.VAR_INT.decode(buf);
                String summary = ByteBufCodecs.STRING_UTF8.decode(buf);
                int w = Mth.clamp(ByteBufCodecs.VAR_INT.decode(buf), 8, SNAPSHOT_WIDTH);
                int h = Mth.clamp(ByteBufCodecs.VAR_INT.decode(buf), 8, SNAPSHOT_HEIGHT);
                String img = ByteBufCodecs.STRING_UTF8.decode(buf);
                if (img.length() > 4096) img = img.substring(0, 4096);
                return new SnapshotEntry(id, ts, dim, x, y, z, kind, name, vision, summary, w, h, img);
            }

            @Override
            public void encode(ByteBuf buf, SnapshotEntry v) {
                ByteBufCodecs.STRING_UTF8.encode(buf, trim(v.id(), 32));
                ByteBufCodecs.VAR_LONG.encode(buf, v.timestampMs());
                ByteBufCodecs.STRING_UTF8.encode(buf, trim(v.dimension(), 64));
                buf.writeDouble(v.x());
                buf.writeDouble(v.y());
                buf.writeDouble(v.z());
                ByteBufCodecs.STRING_UTF8.encode(buf, trim(v.sourceKind(), 16));
                ByteBufCodecs.STRING_UTF8.encode(buf, trim(v.sourceName(), 48));
                ByteBufCodecs.VAR_INT.encode(buf, v.visionMode());
                ByteBufCodecs.STRING_UTF8.encode(buf, trim(v.targetSummary(), 96));
                ByteBufCodecs.VAR_INT.encode(buf, Mth.clamp(v.width(), 8, SNAPSHOT_WIDTH));
                ByteBufCodecs.VAR_INT.encode(buf, Mth.clamp(v.height(), 8, SNAPSHOT_HEIGHT));
                ByteBufCodecs.STRING_UTF8.encode(buf, trim(v.rgb565Base64(), 4096));
            }
        };

        public byte[] decodeRgb565() {
            if (rgb565Base64 == null || rgb565Base64.isEmpty()) return new byte[0];
            try {
                byte[] decoded = Base64.getDecoder().decode(rgb565Base64);
                return decoded.length <= MAX_SNAPSHOT_BYTES ? decoded : new byte[0];
            } catch (IllegalArgumentException e) {
                return new byte[0];
            }
        }

        public static String encodeRgb565(byte[] raw) {
            if (raw == null || raw.length == 0 || raw.length > MAX_SNAPSHOT_BYTES) return "";
            return Base64.getEncoder().encodeToString(raw);
        }
    }

    public record PatrolPreset(
            String name,
            int patrolMode,
            List<BlockPos> waypoints
    ) {
        public static final Codec<PatrolPreset> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.STRING.fieldOf("name").forGetter(PatrolPreset::name),
                Codec.INT.optionalFieldOf("mode", 2).forGetter(PatrolPreset::patrolMode),
                BlockPos.CODEC.listOf().optionalFieldOf("waypoints", List.of()).forGetter(PatrolPreset::waypoints)
        ).apply(inst, PatrolPreset::new));

        public static final StreamCodec<ByteBuf, PatrolPreset> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public PatrolPreset decode(ByteBuf buf) {
                String name = ByteBufCodecs.STRING_UTF8.decode(buf);
                int mode = ByteBufCodecs.VAR_INT.decode(buf);
                int count = Mth.clamp(ByteBufCodecs.VAR_INT.decode(buf), 0, MAX_PRESET_WAYPOINTS);
                List<BlockPos> wps = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    wps.add(BlockPos.STREAM_CODEC.decode(buf));
                }
                return new PatrolPreset(name, mode, List.copyOf(wps));
            }

            @Override
            public void encode(ByteBuf buf, PatrolPreset v) {
                ByteBufCodecs.STRING_UTF8.encode(buf, trim(v.name(), 32));
                ByteBufCodecs.VAR_INT.encode(buf, v.patrolMode());
                int count = Math.min(v.waypoints().size(), MAX_PRESET_WAYPOINTS);
                ByteBufCodecs.VAR_INT.encode(buf, count);
                for (int i = 0; i < count; i++) {
                    BlockPos.STREAM_CODEC.encode(buf, v.waypoints().get(i));
                }
            }
        };
    }

    public static final Codec<SurveillanceSnapshotData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            SnapshotEntry.CODEC.listOf().optionalFieldOf("snapshots", List.of()).forGetter(SurveillanceSnapshotData::snapshots),
            PatrolPreset.CODEC.listOf().optionalFieldOf("patrol_presets", List.of()).forGetter(SurveillanceSnapshotData::patrolPresets)
    ).apply(inst, SurveillanceSnapshotData::new));

    public static final StreamCodec<ByteBuf, SurveillanceSnapshotData> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public SurveillanceSnapshotData decode(ByteBuf buf) {
            int sc = Mth.clamp(ByteBufCodecs.VAR_INT.decode(buf), 0, MAX_SNAPSHOTS_HARD_CAP);
            List<SnapshotEntry> snaps = new ArrayList<>(sc);
            for (int i = 0; i < sc; i++) {
                snaps.add(SnapshotEntry.STREAM_CODEC.decode(buf));
            }
            int pc = Mth.clamp(ByteBufCodecs.VAR_INT.decode(buf), 0, MAX_PRESETS_HARD_CAP);
            List<PatrolPreset> presets = new ArrayList<>(pc);
            for (int i = 0; i < pc; i++) {
                presets.add(PatrolPreset.STREAM_CODEC.decode(buf));
            }
            return new SurveillanceSnapshotData(List.copyOf(snaps), List.copyOf(presets));
        }

        @Override
        public void encode(ByteBuf buf, SurveillanceSnapshotData v) {
            int sc = Math.min(v.snapshots().size(), MAX_SNAPSHOTS_HARD_CAP);
            ByteBufCodecs.VAR_INT.encode(buf, sc);
            for (int i = 0; i < sc; i++) {
                SnapshotEntry.STREAM_CODEC.encode(buf, v.snapshots().get(i));
            }
            int pc = Math.min(v.patrolPresets().size(), MAX_PRESETS_HARD_CAP);
            ByteBufCodecs.VAR_INT.encode(buf, pc);
            for (int i = 0; i < pc; i++) {
                PatrolPreset.STREAM_CODEC.encode(buf, v.patrolPresets().get(i));
            }
        }
    };

    public SurveillanceSnapshotData withAddedSnapshot(SnapshotEntry entry, int maxCapacity) {
        if (entry == null) return this;
        int cap = Mth.clamp(maxCapacity, 1, MAX_SNAPSHOTS_HARD_CAP);
        if (snapshots.size() >= cap) return this;
        List<SnapshotEntry> next = new ArrayList<>(snapshots);
        next.add(0, entry); // newest first
        return new SurveillanceSnapshotData(List.copyOf(next), patrolPresets);
    }

    public SurveillanceSnapshotData withRemovedSnapshot(String id) {
        if (id == null || id.isEmpty()) return this;
        List<SnapshotEntry> next = new ArrayList<>(snapshots.size());
        for (SnapshotEntry e : snapshots) {
            if (!id.equals(e.id())) next.add(e);
        }
        return new SurveillanceSnapshotData(List.copyOf(next), patrolPresets);
    }

    public SurveillanceSnapshotData withSavedPreset(PatrolPreset preset) {
        if (preset == null || preset.waypoints().isEmpty()) return this;
        List<PatrolPreset> next = new ArrayList<>(patrolPresets);
        next.removeIf(p -> p.name().equalsIgnoreCase(preset.name()));
        if (next.size() >= MAX_PRESETS_HARD_CAP) {
            next.remove(next.size() - 1);
        }
        next.add(0, preset);
        return new SurveillanceSnapshotData(snapshots, List.copyOf(next));
    }

    public static int getDriveSnapshotCapacity(ItemDiskDriveItem drive, int configCap) {
        int tierBonus = switch (drive.getTier()) {
            case COPPER -> 8;
            case IRON -> 16;
            case GOLD -> 24;
            case EMERALD -> 40;
            case DIAMOND -> 64;
            case NETHERITE -> 96;
            case CREATIVE -> 128;
        };
        return Math.min(Math.max(4, configCap), tierBonus);
    }

    private static String trim(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }
}
