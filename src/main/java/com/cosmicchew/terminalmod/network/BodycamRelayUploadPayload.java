package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.item.BodycamServerManager;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/**
 * C2S compressed PNG snapshot upload (<= 32 KB) from a tracked target player's client
 * for cross-dimension SIGNAL RELAY bodycam feeds.
 */
public record BodycamRelayUploadPayload(
        UUID targetUuid,
        int width,
        int height,
        byte[] imageBytes
) implements CustomPacketPayload {
    public static final int MAX_RELAY_BYTES = 32 * 1024;
    private static final UUID ZERO_UUID = new UUID(0L, 0L);

    public static final Type<BodycamRelayUploadPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "bodycam_relay_upload"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BodycamRelayUploadPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public BodycamRelayUploadPayload decode(RegistryFriendlyByteBuf buf) {
            UUID targetUuid = UUIDUtil.STREAM_CODEC.decode(buf);
            int width = buf.readVarInt();
            int height = buf.readVarInt();
            int len = buf.readVarInt();
            if (len < 0 || len > MAX_RELAY_BYTES) {
                throw new IllegalArgumentException("Bodycam relay upload exceeds max allowed size: " + len);
            }
            byte[] bytes = new byte[len];
            buf.readBytes(bytes);
            return new BodycamRelayUploadPayload(targetUuid, width, height, bytes);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, BodycamRelayUploadPayload v) {
            UUIDUtil.STREAM_CODEC.encode(buf, v.targetUuid() != null ? v.targetUuid() : ZERO_UUID);
            buf.writeVarInt(v.width());
            buf.writeVarInt(v.height());
            byte[] bytes = v.imageBytes() != null ? v.imageBytes() : new byte[0];
            int len = Math.min(bytes.length, MAX_RELAY_BYTES);
            buf.writeVarInt(len);
            if (len > 0) {
                buf.writeBytes(bytes, 0, len);
            }
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(BodycamRelayUploadPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer sender) {
                BodycamServerManager.handleRelayFrameFromTarget(sender, payload);
            }
        });
    }
}
