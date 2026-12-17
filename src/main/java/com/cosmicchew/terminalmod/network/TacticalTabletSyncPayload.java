package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Server -> Client telemetry &amp; quad-camera state payload for the AIO Tactical Command Tablet.
 */
public record TacticalTabletSyncPayload(
        int tabletEnergy,
        int tabletMaxEnergy,
        boolean creativePowered,
        int signalPct,
        boolean signalLinked,
        String ownerName,
        BlockPos playerPos,
        int formationIndex,
        boolean showFormationPreview,
        List<BlockPos> formationPreviewSlots,
        List<UUID> camSlotUuids,
        List<UnitTelemetry> units,
        List<String> telemetryLog
) implements CustomPacketPayload {

    public static final UUID ZERO_UUID = new UUID(0L, 0L);

    public static final int KIND_SECURITY_DRONE = 0;
    public static final int KIND_SCOUT_DRONE = 1;
    public static final int KIND_REPAIR_DRONE = 2;
    public static final int KIND_CONSTRUCTOR_ROBOT = 3;
    public static final int KIND_MEK_FOLLOWER = 4;

    public static final int CHIP_NA = 0;
    public static final int CHIP_ONLINE = 1;
    public static final int CHIP_MISSING = 2;

    public record UnitTelemetry(
            int unitKind,
            String callsign,
            int entityId,
            UUID entityUuid,
            String displayName,
            String dimension,
            boolean sameDimension,
            double x,
            double y,
            double z,
            float yaw,
            float pitch,
            float eyeHeight,
            float hp,
            float maxHp,
            int energy,
            int maxEnergy,
            String statusLabel,
            int mindChipState,
            float distance,
            int signalStrength,
            int remoteW,
            int remoteH,
            int[] remotePixels
    ) {
        public String sourceKindForPip() {
            return switch (unitKind) {
                case KIND_MEK_FOLLOWER -> "MEK";
                case KIND_CONSTRUCTOR_ROBOT -> "ROBOT";
                default -> "DRONE";
            };
        }
    }

    public static Consumer<TacticalTabletSyncPayload> clientHandler = p -> {};

    public static final Type<TacticalTabletSyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "tactical_tablet_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TacticalTabletSyncPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public TacticalTabletSyncPayload decode(RegistryFriendlyByteBuf buf) {
            int tabletEnergy = ByteBufCodecs.VAR_INT.decode(buf);
            int tabletMaxEnergy = ByteBufCodecs.VAR_INT.decode(buf);
            boolean creativePowered = buf.readBoolean();
            int signalPct = ByteBufCodecs.VAR_INT.decode(buf);
            boolean signalLinked = buf.readBoolean();
            String ownerName = ByteBufCodecs.STRING_UTF8.decode(buf);
            BlockPos playerPos = BlockPos.STREAM_CODEC.decode(buf);
            int formationIndex = ByteBufCodecs.VAR_INT.decode(buf);
            boolean showPreview = buf.readBoolean();

            int previewCount = Math.clamp(ByteBufCodecs.VAR_INT.decode(buf), 0, 16);
            List<BlockPos> previews = new ArrayList<>(previewCount);
            for (int i = 0; i < previewCount; i++) {
                previews.add(BlockPos.STREAM_CODEC.decode(buf));
            }

            List<UUID> camSlots = new ArrayList<>(4);
            for (int i = 0; i < 4; i++) {
                camSlots.add(UUIDUtil.STREAM_CODEC.decode(buf));
            }

            int unitCount = Math.clamp(ByteBufCodecs.VAR_INT.decode(buf), 0, 48);
            List<UnitTelemetry> units = new ArrayList<>(unitCount);
            for (int i = 0; i < unitCount; i++) {
                int kind = ByteBufCodecs.VAR_INT.decode(buf);
                String callsign = ByteBufCodecs.STRING_UTF8.decode(buf);
                int entityId = ByteBufCodecs.VAR_INT.decode(buf);
                UUID uuid = UUIDUtil.STREAM_CODEC.decode(buf);
                String displayName = ByteBufCodecs.STRING_UTF8.decode(buf);
                String dim = ByteBufCodecs.STRING_UTF8.decode(buf);
                boolean sameDim = buf.readBoolean();
                double x = buf.readDouble();
                double y = buf.readDouble();
                double z = buf.readDouble();
                float yaw = buf.readFloat();
                float pitch = buf.readFloat();
                float eyeHeight = buf.readFloat();
                float hp = buf.readFloat();
                float maxHp = buf.readFloat();
                int energy = ByteBufCodecs.VAR_INT.decode(buf);
                int maxEnergy = ByteBufCodecs.VAR_INT.decode(buf);
                String statusLabel = ByteBufCodecs.STRING_UTF8.decode(buf);
                int mindChipState = ByteBufCodecs.VAR_INT.decode(buf);
                float dist = buf.readFloat();
                int sig = ByteBufCodecs.VAR_INT.decode(buf);
                int rw = Math.clamp(ByteBufCodecs.VAR_INT.decode(buf), 0, 64);
                int rh = Math.clamp(ByteBufCodecs.VAR_INT.decode(buf), 0, 64);
                int pixLen = Math.clamp(ByteBufCodecs.VAR_INT.decode(buf), 0, 4096);
                int[] pix = new int[pixLen];
                for (int p = 0; p < pixLen; p++) {
                    pix[p] = buf.readInt();
                }
                units.add(new UnitTelemetry(
                        kind, callsign, entityId, uuid, displayName, dim, sameDim,
                        x, y, z, yaw, pitch, eyeHeight,
                        hp, maxHp, energy, maxEnergy,
                        statusLabel, mindChipState, dist, sig,
                        rw, rh, pix
                ));
            }

            int logCount = Math.clamp(ByteBufCodecs.VAR_INT.decode(buf), 0, 12);
            List<String> logs = new ArrayList<>(logCount);
            for (int i = 0; i < logCount; i++) {
                logs.add(ByteBufCodecs.STRING_UTF8.decode(buf));
            }

            return new TacticalTabletSyncPayload(
                    tabletEnergy, tabletMaxEnergy, creativePowered,
                    signalPct, signalLinked, ownerName, playerPos,
                    formationIndex, showPreview, previews, camSlots, units, logs
            );
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, TacticalTabletSyncPayload val) {
            ByteBufCodecs.VAR_INT.encode(buf, val.tabletEnergy());
            ByteBufCodecs.VAR_INT.encode(buf, val.tabletMaxEnergy());
            buf.writeBoolean(val.creativePowered());
            ByteBufCodecs.VAR_INT.encode(buf, val.signalPct());
            buf.writeBoolean(val.signalLinked());
            ByteBufCodecs.STRING_UTF8.encode(buf, val.ownerName() != null ? val.ownerName() : "");
            BlockPos.STREAM_CODEC.encode(buf, val.playerPos() != null ? val.playerPos() : BlockPos.ZERO);
            ByteBufCodecs.VAR_INT.encode(buf, val.formationIndex());
            buf.writeBoolean(val.showFormationPreview());

            int previewCount = Math.min(16, val.formationPreviewSlots().size());
            ByteBufCodecs.VAR_INT.encode(buf, previewCount);
            for (int i = 0; i < previewCount; i++) {
                BlockPos.STREAM_CODEC.encode(buf, val.formationPreviewSlots().get(i));
            }

            for (int i = 0; i < 4; i++) {
                UUID u = (val.camSlotUuids() != null && i < val.camSlotUuids().size() && val.camSlotUuids().get(i) != null)
                        ? val.camSlotUuids().get(i) : ZERO_UUID;
                UUIDUtil.STREAM_CODEC.encode(buf, u);
            }

            int unitCount = Math.min(48, val.units().size());
            ByteBufCodecs.VAR_INT.encode(buf, unitCount);
            for (int i = 0; i < unitCount; i++) {
                UnitTelemetry u = val.units().get(i);
                ByteBufCodecs.VAR_INT.encode(buf, u.unitKind());
                ByteBufCodecs.STRING_UTF8.encode(buf, u.callsign() != null ? u.callsign() : "");
                ByteBufCodecs.VAR_INT.encode(buf, u.entityId());
                UUIDUtil.STREAM_CODEC.encode(buf, u.entityUuid() != null ? u.entityUuid() : ZERO_UUID);
                ByteBufCodecs.STRING_UTF8.encode(buf, u.displayName() != null ? u.displayName() : "");
                ByteBufCodecs.STRING_UTF8.encode(buf, u.dimension() != null ? u.dimension() : "");
                buf.writeBoolean(u.sameDimension());
                buf.writeDouble(u.x());
                buf.writeDouble(u.y());
                buf.writeDouble(u.z());
                buf.writeFloat(u.yaw());
                buf.writeFloat(u.pitch());
                buf.writeFloat(u.eyeHeight());
                buf.writeFloat(u.hp());
                buf.writeFloat(u.maxHp());
                ByteBufCodecs.VAR_INT.encode(buf, u.energy());
                ByteBufCodecs.VAR_INT.encode(buf, u.maxEnergy());
                ByteBufCodecs.STRING_UTF8.encode(buf, u.statusLabel() != null ? u.statusLabel() : "");
                ByteBufCodecs.VAR_INT.encode(buf, u.mindChipState());
                buf.writeFloat(u.distance());
                ByteBufCodecs.VAR_INT.encode(buf, u.signalStrength());
                int[] pix = u.remotePixels() != null ? u.remotePixels() : new int[0];
                int pixLen = Math.min(4096, pix.length);
                ByteBufCodecs.VAR_INT.encode(buf, Math.clamp(u.remoteW(), 0, 64));
                ByteBufCodecs.VAR_INT.encode(buf, Math.clamp(u.remoteH(), 0, 64));
                ByteBufCodecs.VAR_INT.encode(buf, pixLen);
                for (int p = 0; p < pixLen; p++) {
                    buf.writeInt(pix[p]);
                }
            }

            int logCount = Math.min(12, val.telemetryLog().size());
            ByteBufCodecs.VAR_INT.encode(buf, logCount);
            for (int i = 0; i < logCount; i++) {
                ByteBufCodecs.STRING_UTF8.encode(buf, val.telemetryLog().get(i));
            }
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TacticalTabletSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}
