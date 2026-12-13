package com.cosmicchew.terminalmod.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Immutable DataComponent payload stored on {@link SquadLinkCardItem} stacks and on
 * {@link AioMekArmorItem} (Helmet) stacks when a Squad Link Card is docked in the Helmet's
 * Bodycam Link Bay via the AIO Workbench.
 */
public record BodycamLinkData(
        boolean cardInstalled,
        boolean dimensional,
        List<TargetEntry> targets,
        int activeIndex,
        int visionMode,
        int zoomLevel,
        boolean feedActive,
        boolean calloutsEnabled,
        List<UUID> motionArmedUuids
) {
    public static final int MAX_TARGETS = 8;
    public static final int MAX_ARMED = 16;

    public static final BodycamLinkData EMPTY = new BodycamLinkData(
            false, false, List.of(), 0, BodycamVisionMode.STANDARD.ordinal(), 1, false, true, List.of()
    );

    /** Backward-compatible 7-arg constructor. */
    public BodycamLinkData(
            boolean cardInstalled,
            boolean dimensional,
            List<TargetEntry> targets,
            int activeIndex,
            int visionMode,
            int zoomLevel,
            boolean feedActive
    ) {
        this(cardInstalled, dimensional, targets, activeIndex, visionMode, zoomLevel, feedActive, true, List.of());
    }

    public record TargetEntry(
            UUID entityUuid,
            String displayName,
            String entityKind,
            String lastDimension
    ) {
        public static final Codec<TargetEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.CODEC.fieldOf("uuid").forGetter(TargetEntry::entityUuid),
                Codec.STRING.optionalFieldOf("name", "Unknown").forGetter(TargetEntry::displayName),
                Codec.STRING.optionalFieldOf("kind", "unit").forGetter(TargetEntry::entityKind),
                Codec.STRING.optionalFieldOf("dim", "minecraft:overworld").forGetter(TargetEntry::lastDimension)
        ).apply(instance, TargetEntry::new));

        public static final StreamCodec<ByteBuf, TargetEntry> STREAM_CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, TargetEntry::entityUuid,
                ByteBufCodecs.STRING_UTF8, TargetEntry::displayName,
                ByteBufCodecs.STRING_UTF8, TargetEntry::entityKind,
                ByteBufCodecs.STRING_UTF8, TargetEntry::lastDimension,
                TargetEntry::new
        );
    }

    public static final Codec<BodycamLinkData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("card_installed", false).forGetter(BodycamLinkData::cardInstalled),
            Codec.BOOL.optionalFieldOf("dimensional", false).forGetter(BodycamLinkData::dimensional),
            TargetEntry.CODEC.listOf().optionalFieldOf("targets", List.of()).forGetter(BodycamLinkData::targets),
            Codec.INT.optionalFieldOf("active_index", 0).forGetter(BodycamLinkData::activeIndex),
            Codec.INT.optionalFieldOf("vision_mode", 0).forGetter(BodycamLinkData::visionMode),
            Codec.INT.optionalFieldOf("zoom_level", 1).forGetter(BodycamLinkData::zoomLevel),
            Codec.BOOL.optionalFieldOf("feed_active", false).forGetter(BodycamLinkData::feedActive),
            Codec.BOOL.optionalFieldOf("callouts_enabled", true).forGetter(BodycamLinkData::calloutsEnabled),
            UUIDUtil.CODEC.listOf().optionalFieldOf("motion_armed", List.of()).forGetter(BodycamLinkData::motionArmedUuids)
    ).apply(instance, BodycamLinkData::new));

    public static final StreamCodec<ByteBuf, BodycamLinkData> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public BodycamLinkData decode(ByteBuf buf) {
            boolean cardInstalled = buf.readBoolean();
            boolean dimensional = buf.readBoolean();
            int count = Mth.clamp(ByteBufCodecs.VAR_INT.decode(buf), 0, MAX_TARGETS);
            List<TargetEntry> list = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                list.add(TargetEntry.STREAM_CODEC.decode(buf));
            }
            int activeIndex = ByteBufCodecs.VAR_INT.decode(buf);
            int visionMode = ByteBufCodecs.VAR_INT.decode(buf);
            int zoomLevel = ByteBufCodecs.VAR_INT.decode(buf);
            boolean feedActive = buf.readBoolean();
            boolean calloutsEnabled = buf.readBoolean();
            int armedCount = Mth.clamp(ByteBufCodecs.VAR_INT.decode(buf), 0, MAX_ARMED);
            List<UUID> armed = new ArrayList<>(armedCount);
            for (int i = 0; i < armedCount; i++) {
                armed.add(UUIDUtil.STREAM_CODEC.decode(buf));
            }
            return new BodycamLinkData(cardInstalled, dimensional, list, activeIndex, visionMode, zoomLevel, feedActive, calloutsEnabled, armed);
        }

        @Override
        public void encode(ByteBuf buf, BodycamLinkData value) {
            buf.writeBoolean(value.cardInstalled());
            buf.writeBoolean(value.dimensional());
            int count = Math.min(value.targets().size(), MAX_TARGETS);
            ByteBufCodecs.VAR_INT.encode(buf, count);
            for (int i = 0; i < count; i++) {
                TargetEntry.STREAM_CODEC.encode(buf, value.targets().get(i));
            }
            ByteBufCodecs.VAR_INT.encode(buf, value.activeIndex());
            ByteBufCodecs.VAR_INT.encode(buf, value.visionMode());
            ByteBufCodecs.VAR_INT.encode(buf, value.zoomLevel());
            buf.writeBoolean(value.feedActive());
            buf.writeBoolean(value.calloutsEnabled());
            int armedCount = Math.min(value.motionArmedUuids().size(), MAX_ARMED);
            ByteBufCodecs.VAR_INT.encode(buf, armedCount);
            for (int i = 0; i < armedCount; i++) {
                UUIDUtil.STREAM_CODEC.encode(buf, value.motionArmedUuids().get(i));
            }
        }
    };

    public BodycamLinkData {
        List<TargetEntry> copy = new ArrayList<>();
        if (targets != null) {
            for (TargetEntry e : targets) {
                if (e != null && e.entityUuid() != null && copy.size() < MAX_TARGETS) {
                    copy.add(e);
                }
            }
        }
        targets = List.copyOf(copy);
        activeIndex = Math.max(0, activeIndex);
        visionMode = Mth.clamp(visionMode, 0, BodycamVisionMode.values().length - 1);
        zoomLevel = normalizeZoom(zoomLevel);
        List<UUID> armedCopy = new ArrayList<>();
        if (motionArmedUuids != null) {
            for (UUID u : motionArmedUuids) {
                if (u != null && !armedCopy.contains(u) && armedCopy.size() < MAX_ARMED) {
                    armedCopy.add(u);
                }
            }
        }
        motionArmedUuids = List.copyOf(armedCopy);
    }

    public static int normalizeZoom(int zoom) {
        if (zoom >= 4) return 4;
        if (zoom >= 2) return 2;
        return 1;
    }

    public static int nextZoom(int zoom) {
        return switch (normalizeZoom(zoom)) {
            case 1 -> 2;
            case 2 -> 4;
            default -> 1;
        };
    }

    public BodycamVisionMode getVisionModeEnum() {
        return BodycamVisionMode.fromOrdinal(visionMode);
    }

    public boolean hasTargets() {
        return !targets.isEmpty();
    }

    @Nullable
    public TargetEntry getActiveTarget() {
        if (targets.isEmpty()) return null;
        return targets.get(Mth.clamp(activeIndex, 0, targets.size() - 1));
    }

    public BodycamLinkData withAddedOrUpdatedTarget(TargetEntry entry) {
        if (entry == null || entry.entityUuid() == null) return this;
        List<TargetEntry> list = new ArrayList<>(targets);
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).entityUuid().equals(entry.entityUuid())) {
                list.set(i, entry);
                return new BodycamLinkData(cardInstalled, dimensional, list, i, visionMode, zoomLevel, feedActive, calloutsEnabled, motionArmedUuids);
            }
        }
        if (list.size() >= MAX_TARGETS) {
            list.remove(0);
        }
        list.add(entry);
        return new BodycamLinkData(cardInstalled, dimensional, list, list.size() - 1, visionMode, zoomLevel, feedActive, calloutsEnabled, motionArmedUuids);
    }

    public BodycamLinkData withClearedTargets() {
        return new BodycamLinkData(cardInstalled, dimensional, List.of(), 0, visionMode, zoomLevel, false, calloutsEnabled, motionArmedUuids);
    }

    public BodycamLinkData withFilteredTargets(List<TargetEntry> filtered) {
        List<TargetEntry> safe = filtered != null ? filtered : List.of();
        int nextIdx = safe.isEmpty() ? 0 : Mth.clamp(activeIndex, 0, safe.size() - 1);
        return new BodycamLinkData(cardInstalled, dimensional, safe, nextIdx, visionMode, zoomLevel, feedActive, calloutsEnabled, motionArmedUuids);
    }

    public BodycamLinkData withActiveIndex(int index) {
        return new BodycamLinkData(cardInstalled, dimensional, targets, Math.max(0, index), visionMode, zoomLevel, feedActive, calloutsEnabled, motionArmedUuids);
    }

    public BodycamLinkData withCycledChannel(int delta) {
        if (targets.isEmpty()) return this;
        int n = targets.size();
        int next = ((activeIndex + delta) % n + n) % n;
        return new BodycamLinkData(cardInstalled, dimensional, targets, next, visionMode, zoomLevel, feedActive, calloutsEnabled, motionArmedUuids);
    }

    public BodycamLinkData withVisionMode(BodycamVisionMode mode) {
        BodycamVisionMode safe = mode != null ? mode : BodycamVisionMode.STANDARD;
        return new BodycamLinkData(cardInstalled, dimensional, targets, activeIndex, safe.ordinal(), zoomLevel, feedActive, calloutsEnabled, motionArmedUuids);
    }

    public BodycamLinkData withZoomLevel(int zoom) {
        return new BodycamLinkData(cardInstalled, dimensional, targets, activeIndex, visionMode, normalizeZoom(zoom), feedActive, calloutsEnabled, motionArmedUuids);
    }

    public BodycamLinkData withFeedActive(boolean active) {
        return new BodycamLinkData(cardInstalled, dimensional, targets, activeIndex, visionMode, zoomLevel, active, calloutsEnabled, motionArmedUuids);
    }

    public BodycamLinkData withCalloutsEnabled(boolean enabled) {
        return new BodycamLinkData(cardInstalled, dimensional, targets, activeIndex, visionMode, zoomLevel, feedActive, enabled, motionArmedUuids);
    }

    public boolean isMotionArmed(UUID targetUuid) {
        return targetUuid != null && motionArmedUuids.contains(targetUuid);
    }

    public BodycamLinkData withToggledMotionArmed(UUID targetUuid) {
        if (targetUuid == null) return this;
        List<UUID> next = new ArrayList<>(motionArmedUuids);
        if (next.contains(targetUuid)) {
            next.remove(targetUuid);
        } else {
            if (next.size() >= MAX_ARMED) next.remove(0);
            next.add(targetUuid);
        }
        return new BodycamLinkData(cardInstalled, dimensional, targets, activeIndex, visionMode, zoomLevel, feedActive, calloutsEnabled, next);
    }

    public BodycamLinkData asInstalledOnHelmet(boolean isDimensionalCard) {
        return new BodycamLinkData(true, isDimensionalCard, targets, activeIndex, visionMode, zoomLevel, false, calloutsEnabled, motionArmedUuids);
    }

    public BodycamLinkData asStandaloneCard(boolean isDimensionalCard) {
        return new BodycamLinkData(false, isDimensionalCard, targets, activeIndex, visionMode, zoomLevel, false, calloutsEnabled, motionArmedUuids);
    }
}
