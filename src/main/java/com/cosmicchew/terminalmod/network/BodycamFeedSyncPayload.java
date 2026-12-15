package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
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
 * S2C server-authoritative Tactical Bodycam telemetry, motion alert status, drone patrol state,
 * and optional compact cross-dimensional remote frame synced to the viewing player's HUD PiP renderer.
 */
public record BodycamFeedSyncPayload(
        boolean active,
        String statusReason,
        int targetEntityId,
        UUID targetUuid,
        String sourceKind,
        String targetName,
        String targetDim,
        double targetX,
        double targetY,
        double targetZ,
        float targetYaw,
        float targetPitch,
        float targetEyeHeight,
        float distance,
        int signalStrength,
        int visionMode,
        int zoomLevel,
        int fePerTick,
        int activeIndex,
        int totalChannels,
        boolean crossDimensional,
        boolean sameDimension,
        float targetHealth,
        float targetMaxHealth,
        int targetSuitPct,
        int viewerFePct,
        String targetLookAt,
        int threatCount,
        boolean motionArmed,
        boolean motionAlertActive,
        String motionAlertSource,
        boolean calloutsEnabled,
        int patrolMode,
        int patrolIndex,
        int patrolTotal,
        List<BlockPos> droneWaypoints,
        int remoteWidth,
        int remoteHeight,
        int[] remotePixels
) implements CustomPacketPayload {
    public static final int MAX_REMOTE_PIXELS = 48 * 32;
    public static final int MAX_WAYPOINTS = 16;
    private static final UUID ZERO_UUID = new UUID(0L, 0L);

    public static final Type<BodycamFeedSyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "bodycam_feed_sync"));

    /** Wired by ClientModEvents on Dist.CLIENT so server never loads client HUD/render classes. */
    public static Consumer<BodycamFeedSyncPayload> clientHandler = payload -> {};

    public static final StreamCodec<RegistryFriendlyByteBuf, BodycamFeedSyncPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public BodycamFeedSyncPayload decode(RegistryFriendlyByteBuf buf) {
            boolean active = buf.readBoolean();
            String statusReason = buf.readUtf(64);
            int targetEntityId = buf.readVarInt();
            UUID targetUuid = UUIDUtil.STREAM_CODEC.decode(buf);
            String sourceKind = buf.readUtf(16);
            String targetName = buf.readUtf(64);
            String targetDim = buf.readUtf(64);
            double targetX = buf.readDouble();
            double targetY = buf.readDouble();
            double targetZ = buf.readDouble();
            float targetYaw = buf.readFloat();
            float targetPitch = buf.readFloat();
            float targetEyeHeight = buf.readFloat();
            float distance = buf.readFloat();
            int signalStrength = buf.readVarInt();
            int visionMode = buf.readVarInt();
            int zoomLevel = buf.readVarInt();
            int fePerTick = buf.readVarInt();
            int activeIndex = buf.readVarInt();
            int totalChannels = buf.readVarInt();
            boolean crossDimensional = buf.readBoolean();
            boolean sameDimension = buf.readBoolean();
            float targetHealth = buf.readFloat();
            float targetMaxHealth = buf.readFloat();
            int targetSuitPct = buf.readVarInt();
            int viewerFePct = buf.readVarInt();
            String targetLookAt = buf.readUtf(64);
            int threatCount = buf.readVarInt();
            boolean motionArmed = buf.readBoolean();
            boolean motionAlertActive = buf.readBoolean();
            String motionAlertSource = buf.readUtf(64);
            boolean calloutsEnabled = buf.readBoolean();
            int patrolMode = buf.readVarInt();
            int patrolIndex = buf.readVarInt();
            int patrolTotal = buf.readVarInt();
            int wpCount = Math.min(Math.max(0, buf.readVarInt()), MAX_WAYPOINTS);
            List<BlockPos> waypoints = new ArrayList<>(wpCount);
            for (int i = 0; i < wpCount; i++) {
                waypoints.add(buf.readBlockPos());
            }
            int remoteW = buf.readVarInt();
            int remoteH = buf.readVarInt();
            int pixelCount = Math.min(Math.max(0, buf.readVarInt()), MAX_REMOTE_PIXELS);
            int[] pixels = new int[pixelCount];
            for (int i = 0; i < pixelCount; i++) {
                pixels[i] = buf.readInt();
            }
            return new BodycamFeedSyncPayload(
                    active, statusReason, targetEntityId, targetUuid, sourceKind, targetName, targetDim,
                    targetX, targetY, targetZ, targetYaw, targetPitch, targetEyeHeight,
                    distance, signalStrength, visionMode, zoomLevel, fePerTick,
                    activeIndex, totalChannels, crossDimensional, sameDimension,
                    targetHealth, targetMaxHealth,
                    targetSuitPct, viewerFePct, targetLookAt, threatCount,
                    motionArmed, motionAlertActive, motionAlertSource, calloutsEnabled,
                    patrolMode, patrolIndex, patrolTotal, List.copyOf(waypoints),
                    remoteW, remoteH, pixels
            );
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, BodycamFeedSyncPayload v) {
            buf.writeBoolean(v.active());
            buf.writeUtf(v.statusReason() != null ? v.statusReason() : "", 64);
            buf.writeVarInt(v.targetEntityId());
            UUIDUtil.STREAM_CODEC.encode(buf, v.targetUuid() != null ? v.targetUuid() : ZERO_UUID);
            buf.writeUtf(v.sourceKind() != null ? v.sourceKind() : "UNIT", 16);
            buf.writeUtf(v.targetName() != null ? v.targetName() : "", 64);
            buf.writeUtf(v.targetDim() != null ? v.targetDim() : "", 64);
            buf.writeDouble(v.targetX());
            buf.writeDouble(v.targetY());
            buf.writeDouble(v.targetZ());
            buf.writeFloat(v.targetYaw());
            buf.writeFloat(v.targetPitch());
            buf.writeFloat(v.targetEyeHeight());
            buf.writeFloat(v.distance());
            buf.writeVarInt(v.signalStrength());
            buf.writeVarInt(v.visionMode());
            buf.writeVarInt(v.zoomLevel());
            buf.writeVarInt(v.fePerTick());
            buf.writeVarInt(v.activeIndex());
            buf.writeVarInt(v.totalChannels());
            buf.writeBoolean(v.crossDimensional());
            buf.writeBoolean(v.sameDimension());
            buf.writeFloat(v.targetHealth());
            buf.writeFloat(v.targetMaxHealth());
            buf.writeVarInt(v.targetSuitPct());
            buf.writeVarInt(v.viewerFePct());
            buf.writeUtf(v.targetLookAt() != null ? v.targetLookAt() : "—", 64);
            buf.writeVarInt(v.threatCount());
            buf.writeBoolean(v.motionArmed());
            buf.writeBoolean(v.motionAlertActive());
            buf.writeUtf(v.motionAlertSource() != null ? v.motionAlertSource() : "", 64);
            buf.writeBoolean(v.calloutsEnabled());
            buf.writeVarInt(v.patrolMode());
            buf.writeVarInt(v.patrolIndex());
            buf.writeVarInt(v.patrolTotal());
            List<BlockPos> wps = v.droneWaypoints() != null ? v.droneWaypoints() : List.of();
            int wpCount = Math.min(wps.size(), MAX_WAYPOINTS);
            buf.writeVarInt(wpCount);
            for (int i = 0; i < wpCount; i++) {
                buf.writeBlockPos(wps.get(i));
            }
            int[] pixels = v.remotePixels() != null ? v.remotePixels() : new int[0];
            int count = Math.min(pixels.length, MAX_REMOTE_PIXELS);
            buf.writeVarInt(count > 0 ? v.remoteWidth() : 0);
            buf.writeVarInt(count > 0 ? v.remoteHeight() : 0);
            buf.writeVarInt(count);
            for (int i = 0; i < count; i++) {
                buf.writeInt(pixels[i]);
            }
        }
    };

    public static BodycamFeedSyncPayload inactive(String reason) {
        return new BodycamFeedSyncPayload(
                false, reason != null ? reason : "", -1, ZERO_UUID, "UNIT", "", "",
                0, 0, 0, 0, 0, 1.6F,
                -1.0F, 0, 0, 1, 0,
                0, 0, false, false,
                0.0F, 0.0F,
                0, 0, "—", 0,
                false, false, "", true,
                0, 0, 0, List.of(),
                0, 0, new int[0]
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(BodycamFeedSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}
