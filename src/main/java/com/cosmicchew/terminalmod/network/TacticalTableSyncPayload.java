package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.item.SurveillanceSnapshotData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * S2C server-authoritative state synchronization for the AIO Tactical Table:
 * FE status, discovered channel roster, up to 4 active grid streams, motion alert state,
 * remote pilot lock status, active drone waypoints/presets, and Storage Drive snapshot gallery.
 */
public record TacticalTableSyncPayload(
        BlockPos tablePos,
        int storedEnergy,
        int maxEnergy,
        int fePerTick,
        int maxGridStreams,
        boolean calloutsEnabled,
        UUID focusedUuid,
        UUID remotePilotDroneUuid,
        boolean remotePilotOwnedByViewer,
        boolean alertActive,
        UUID alertTargetUuid,
        String alertSourceName,
        List<ChannelInfo> discoveredChannels,
        List<GridStreamFrame> gridStreams,
        List<BlockPos> focusedDroneWaypoints,
        int focusedDronePatrolMode,
        int focusedDronePatrolIndex,
        boolean driveInserted,
        int snapshotCapacity,
        List<SnapshotMeta> snapshots,
        List<String> presetNames,
        String selectedSnapshotId,
        int selectedSnapshotW,
        int selectedSnapshotH,
        byte[] selectedSnapshotRgb565
) implements CustomPacketPayload {
    public static final int MAX_CHANNELS = 32;
    public static final int MAX_GRID_STREAMS = 4;
    public static final int MAX_WAYPOINTS = 16;
    public static final int MAX_SNAPSHOT_METAS = 128;
    public static final int MAX_PRESETS = 16;
    public static final int MAX_REMOTE_PIXELS = 24 * 14;
    public static final UUID ZERO_UUID = new UUID(0L, 0L);

    public record ChannelInfo(
            UUID uuid,
            String sourceKind,
            String displayName,
            boolean online,
            boolean motionArmed,
            boolean motionAlert
    ) {}

    public record GridStreamFrame(
            int slotIndex,
            boolean active,
            String statusReason,
            int entityId,
            UUID targetUuid,
            String sourceKind,
            String targetName,
            String targetDim,
            double x, double y, double z,
            float yaw, float pitch, float eyeHeight,
            float distance,
            int signalStrength,
            int visionMode,
            int zoomLevel,
            boolean crossDimensional,
            boolean sameDimension,
            float health, float maxHealth,
            int suitPct,
            int viewerFePct,
            String targetLookAt,
            int threatCount,
            boolean motionArmed,
            boolean motionAlert,
            boolean remotePiloted,
            int patrolMode,
            int patrolIndex,
            int patrolTotal,
            int remoteW,
            int remoteH,
            int[] remotePixels
    ) {}

    public record SnapshotMeta(
            String id,
            long timestampMs,
            String dimension,
            double x, double y, double z,
            String sourceKind,
            String sourceName,
            int visionMode,
            String targetSummary
    ) {}

    public static final Type<TacticalTableSyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "tactical_table_sync"));

    public static Consumer<TacticalTableSyncPayload> clientHandler = payload -> {};

    public static final StreamCodec<RegistryFriendlyByteBuf, TacticalTableSyncPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public TacticalTableSyncPayload decode(RegistryFriendlyByteBuf buf) {
            BlockPos tablePos = buf.readBlockPos();
            int storedEnergy = buf.readVarInt();
            int maxEnergy = buf.readVarInt();
            int fePerTick = buf.readVarInt();
            int maxGridStreams = buf.readVarInt();
            boolean calloutsEnabled = buf.readBoolean();
            UUID focusedUuid = UUIDUtil.STREAM_CODEC.decode(buf);
            UUID pilotUuid = UUIDUtil.STREAM_CODEC.decode(buf);
            boolean pilotOwned = buf.readBoolean();
            boolean alertActive = buf.readBoolean();
            UUID alertUuid = UUIDUtil.STREAM_CODEC.decode(buf);
            String alertName = buf.readUtf(64);

            int chCount = Math.min(Math.max(0, buf.readVarInt()), MAX_CHANNELS);
            List<ChannelInfo> channels = new ArrayList<>(chCount);
            for (int i = 0; i < chCount; i++) {
                channels.add(new ChannelInfo(
                        UUIDUtil.STREAM_CODEC.decode(buf),
                        buf.readUtf(16),
                        buf.readUtf(48),
                        buf.readBoolean(),
                        buf.readBoolean(),
                        buf.readBoolean()
                ));
            }

            int streamCount = Math.min(Math.max(0, buf.readVarInt()), MAX_GRID_STREAMS);
            List<GridStreamFrame> streams = new ArrayList<>(streamCount);
            for (int i = 0; i < streamCount; i++) {
                int slotIdx = buf.readVarInt();
                boolean active = buf.readBoolean();
                String reason = buf.readUtf(48);
                int entityId = buf.readVarInt();
                UUID tUuid = UUIDUtil.STREAM_CODEC.decode(buf);
                String kind = buf.readUtf(16);
                String name = buf.readUtf(48);
                String dim = buf.readUtf(64);
                double x = buf.readDouble();
                double y = buf.readDouble();
                double z = buf.readDouble();
                float yaw = buf.readFloat();
                float pitch = buf.readFloat();
                float eyeH = buf.readFloat();
                float dist = buf.readFloat();
                int sig = buf.readVarInt();
                int vis = buf.readVarInt();
                int zoom = buf.readVarInt();
                boolean xdim = buf.readBoolean();
                boolean sdim = buf.readBoolean();
                float hp = buf.readFloat();
                float maxHp = buf.readFloat();
                int suitPct = buf.readVarInt();
                int viewerFePct = buf.readVarInt();
                String targetLookAt = buf.readUtf(64);
                int threatCount = buf.readVarInt();
                boolean armed = buf.readBoolean();
                boolean alerted = buf.readBoolean();
                boolean piloted = buf.readBoolean();
                int pMode = buf.readVarInt();
                int pIdx = buf.readVarInt();
                int pTot = buf.readVarInt();
                int rw = buf.readVarInt();
                int rh = buf.readVarInt();
                int pixLen = Math.min(Math.max(0, buf.readVarInt()), MAX_REMOTE_PIXELS);
                int[] pix = new int[pixLen];
                for (int p = 0; p < pixLen; p++) pix[p] = buf.readInt();
                streams.add(new GridStreamFrame(
                        slotIdx, active, reason, entityId, tUuid, kind, name, dim,
                        x, y, z, yaw, pitch, eyeH, dist, sig, vis, zoom, xdim, sdim,
                        hp, maxHp, suitPct, viewerFePct, targetLookAt, threatCount,
                        armed, alerted, piloted, pMode, pIdx, pTot, rw, rh, pix
                ));
            }

            int wpCount = Math.min(Math.max(0, buf.readVarInt()), MAX_WAYPOINTS);
            List<BlockPos> wps = new ArrayList<>(wpCount);
            for (int i = 0; i < wpCount; i++) wps.add(buf.readBlockPos());
            int focusedPatrolMode = buf.readVarInt();
            int focusedPatrolIdx = buf.readVarInt();

            boolean driveInserted = buf.readBoolean();
            int snapCap = buf.readVarInt();
            int snapCount = Math.min(Math.max(0, buf.readVarInt()), MAX_SNAPSHOT_METAS);
            List<SnapshotMeta> snaps = new ArrayList<>(snapCount);
            for (int i = 0; i < snapCount; i++) {
                snaps.add(new SnapshotMeta(
                        buf.readUtf(32),
                        buf.readVarLong(),
                        buf.readUtf(64),
                        buf.readDouble(),
                        buf.readDouble(),
                        buf.readDouble(),
                        buf.readUtf(16),
                        buf.readUtf(48),
                        buf.readVarInt(),
                        buf.readUtf(96)
                ));
            }

            int presetCount = Math.min(Math.max(0, buf.readVarInt()), MAX_PRESETS);
            List<String> presets = new ArrayList<>(presetCount);
            for (int i = 0; i < presetCount; i++) presets.add(buf.readUtf(32));

            String selSnapId = buf.readUtf(32);
            int selW = buf.readVarInt();
            int selH = buf.readVarInt();
            int selLen = Math.min(Math.max(0, buf.readVarInt()), SurveillanceSnapshotData.MAX_SNAPSHOT_BYTES);
            byte[] selBytes = new byte[selLen];
            buf.readBytes(selBytes);

            return new TacticalTableSyncPayload(
                    tablePos, storedEnergy, maxEnergy, fePerTick, maxGridStreams, calloutsEnabled,
                    focusedUuid, pilotUuid, pilotOwned, alertActive, alertUuid, alertName,
                    List.copyOf(channels), List.copyOf(streams), List.copyOf(wps),
                    focusedPatrolMode, focusedPatrolIdx,
                    driveInserted, snapCap, List.copyOf(snaps), List.copyOf(presets),
                    selSnapId, selW, selH, selBytes
            );
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, TacticalTableSyncPayload v) {
            buf.writeBlockPos(v.tablePos());
            buf.writeVarInt(v.storedEnergy());
            buf.writeVarInt(v.maxEnergy());
            buf.writeVarInt(v.fePerTick());
            buf.writeVarInt(v.maxGridStreams());
            buf.writeBoolean(v.calloutsEnabled());
            UUIDUtil.STREAM_CODEC.encode(buf, v.focusedUuid() != null ? v.focusedUuid() : ZERO_UUID);
            UUIDUtil.STREAM_CODEC.encode(buf, v.remotePilotDroneUuid() != null ? v.remotePilotDroneUuid() : ZERO_UUID);
            buf.writeBoolean(v.remotePilotOwnedByViewer());
            buf.writeBoolean(v.alertActive());
            UUIDUtil.STREAM_CODEC.encode(buf, v.alertTargetUuid() != null ? v.alertTargetUuid() : ZERO_UUID);
            buf.writeUtf(v.alertSourceName() != null ? v.alertSourceName() : "", 64);

            int chCount = Math.min(v.discoveredChannels().size(), MAX_CHANNELS);
            buf.writeVarInt(chCount);
            for (int i = 0; i < chCount; i++) {
                ChannelInfo c = v.discoveredChannels().get(i);
                UUIDUtil.STREAM_CODEC.encode(buf, c.uuid());
                buf.writeUtf(c.sourceKind() != null ? c.sourceKind() : "UNIT", 16);
                buf.writeUtf(c.displayName() != null ? c.displayName() : "", 48);
                buf.writeBoolean(c.online());
                buf.writeBoolean(c.motionArmed());
                buf.writeBoolean(c.motionAlert());
            }

            int streamCount = Math.min(v.gridStreams().size(), MAX_GRID_STREAMS);
            buf.writeVarInt(streamCount);
            for (int i = 0; i < streamCount; i++) {
                GridStreamFrame f = v.gridStreams().get(i);
                buf.writeVarInt(f.slotIndex());
                buf.writeBoolean(f.active());
                buf.writeUtf(f.statusReason() != null ? f.statusReason() : "", 48);
                buf.writeVarInt(f.entityId());
                UUIDUtil.STREAM_CODEC.encode(buf, f.targetUuid() != null ? f.targetUuid() : ZERO_UUID);
                buf.writeUtf(f.sourceKind() != null ? f.sourceKind() : "UNIT", 16);
                buf.writeUtf(f.targetName() != null ? f.targetName() : "", 48);
                buf.writeUtf(f.targetDim() != null ? f.targetDim() : "", 64);
                buf.writeDouble(f.x());
                buf.writeDouble(f.y());
                buf.writeDouble(f.z());
                buf.writeFloat(f.yaw());
                buf.writeFloat(f.pitch());
                buf.writeFloat(f.eyeHeight());
                buf.writeFloat(f.distance());
                buf.writeVarInt(f.signalStrength());
                buf.writeVarInt(f.visionMode());
                buf.writeVarInt(f.zoomLevel());
                buf.writeBoolean(f.crossDimensional());
                buf.writeBoolean(f.sameDimension());
                buf.writeFloat(f.health());
                buf.writeFloat(f.maxHealth());
                buf.writeVarInt(f.suitPct());
                buf.writeVarInt(f.viewerFePct());
                buf.writeUtf(f.targetLookAt() != null ? f.targetLookAt() : "—", 64);
                buf.writeVarInt(f.threatCount());
                buf.writeBoolean(f.motionArmed());
                buf.writeBoolean(f.motionAlert());
                buf.writeBoolean(f.remotePiloted());
                buf.writeVarInt(f.patrolMode());
                buf.writeVarInt(f.patrolIndex());
                buf.writeVarInt(f.patrolTotal());
                int[] pix = f.remotePixels() != null ? f.remotePixels() : new int[0];
                int pixLen = Math.min(pix.length, MAX_REMOTE_PIXELS);
                buf.writeVarInt(pixLen > 0 ? f.remoteW() : 0);
                buf.writeVarInt(pixLen > 0 ? f.remoteH() : 0);
                buf.writeVarInt(pixLen);
                for (int p = 0; p < pixLen; p++) buf.writeInt(pix[p]);
            }

            int wpCount = Math.min(v.focusedDroneWaypoints().size(), MAX_WAYPOINTS);
            buf.writeVarInt(wpCount);
            for (int i = 0; i < wpCount; i++) buf.writeBlockPos(v.focusedDroneWaypoints().get(i));
            buf.writeVarInt(v.focusedDronePatrolMode());
            buf.writeVarInt(v.focusedDronePatrolIndex());

            buf.writeBoolean(v.driveInserted());
            buf.writeVarInt(v.snapshotCapacity());
            int snapCount = Math.min(v.snapshots().size(), MAX_SNAPSHOT_METAS);
            buf.writeVarInt(snapCount);
            for (int i = 0; i < snapCount; i++) {
                SnapshotMeta m = v.snapshots().get(i);
                buf.writeUtf(m.id() != null ? m.id() : "", 32);
                buf.writeVarLong(m.timestampMs());
                buf.writeUtf(m.dimension() != null ? m.dimension() : "", 64);
                buf.writeDouble(m.x());
                buf.writeDouble(m.y());
                buf.writeDouble(m.z());
                buf.writeUtf(m.sourceKind() != null ? m.sourceKind() : "DRONE", 16);
                buf.writeUtf(m.sourceName() != null ? m.sourceName() : "", 48);
                buf.writeVarInt(m.visionMode());
                buf.writeUtf(m.targetSummary() != null ? m.targetSummary() : "", 96);
            }

            int presetCount = Math.min(v.presetNames().size(), MAX_PRESETS);
            buf.writeVarInt(presetCount);
            for (int i = 0; i < presetCount; i++) {
                buf.writeUtf(v.presetNames().get(i) != null ? v.presetNames().get(i) : "", 32);
            }

            buf.writeUtf(v.selectedSnapshotId() != null ? v.selectedSnapshotId() : "", 32);
            byte[] sel = v.selectedSnapshotRgb565() != null ? v.selectedSnapshotRgb565() : new byte[0];
            int selLen = Math.min(sel.length, SurveillanceSnapshotData.MAX_SNAPSHOT_BYTES);
            buf.writeVarInt(selLen > 0 ? v.selectedSnapshotW() : 0);
            buf.writeVarInt(selLen > 0 ? v.selectedSnapshotH() : 0);
            buf.writeVarInt(selLen);
            buf.writeBytes(sel, 0, selLen);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TacticalTableSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}
