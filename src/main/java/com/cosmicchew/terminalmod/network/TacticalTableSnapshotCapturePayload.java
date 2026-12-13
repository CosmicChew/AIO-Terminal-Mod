package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.AioTacticalTableBlockEntity;
import com.cosmicchew.terminalmod.item.SurveillanceSnapshotData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/**
 * C2S size-capped RGB565 thumbnail capture packet sent from the AIO Tactical Table Focused View
 * to archive a surveillance snapshot onto the inserted AIO Storage Drive.
 */
public record TacticalTableSnapshotCapturePayload(
        BlockPos tablePos,
        UUID targetUuid,
        int visionMode,
        String targetSummary,
        int width,
        int height,
        byte[] rgb565Bytes
) implements CustomPacketPayload {
    public static final Type<TacticalTableSnapshotCapturePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "tactical_table_snapshot_capture"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TacticalTableSnapshotCapturePayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public TacticalTableSnapshotCapturePayload decode(RegistryFriendlyByteBuf buf) {
            BlockPos pos = buf.readBlockPos();
            UUID uuid = UUIDUtil.STREAM_CODEC.decode(buf);
            int vision = buf.readVarInt();
            String summary = buf.readUtf(96);
            int w = Mth.clamp(buf.readVarInt(), 8, SurveillanceSnapshotData.SNAPSHOT_WIDTH);
            int h = Mth.clamp(buf.readVarInt(), 8, SurveillanceSnapshotData.SNAPSHOT_HEIGHT);
            int len = Mth.clamp(buf.readVarInt(), 0, SurveillanceSnapshotData.MAX_SNAPSHOT_BYTES);
            byte[] bytes = new byte[len];
            buf.readBytes(bytes);
            return new TacticalTableSnapshotCapturePayload(pos, uuid, vision, summary, w, h, bytes);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, TacticalTableSnapshotCapturePayload v) {
            buf.writeBlockPos(v.tablePos());
            UUIDUtil.STREAM_CODEC.encode(buf, v.targetUuid());
            buf.writeVarInt(v.visionMode());
            buf.writeUtf(v.targetSummary() != null ? v.targetSummary() : "", 96);
            buf.writeVarInt(Mth.clamp(v.width(), 8, SurveillanceSnapshotData.SNAPSHOT_WIDTH));
            buf.writeVarInt(Mth.clamp(v.height(), 8, SurveillanceSnapshotData.SNAPSHOT_HEIGHT));
            byte[] data = v.rgb565Bytes() != null ? v.rgb565Bytes() : new byte[0];
            int len = Math.min(data.length, SurveillanceSnapshotData.MAX_SNAPSHOT_BYTES);
            buf.writeVarInt(len);
            buf.writeBytes(data, 0, len);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TacticalTableSnapshotCapturePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer sp
                    && sp.level().isLoaded(payload.tablePos())
                    && sp.level().getBlockEntity(payload.tablePos()) instanceof AioTacticalTableBlockEntity table) {
                table.handleSnapshotCapture(sp, payload);
            }
        });
    }
}
