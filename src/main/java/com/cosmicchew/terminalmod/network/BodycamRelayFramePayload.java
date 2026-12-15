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
import java.util.function.Consumer;

/**
 * Compressed PNG snapshot relay packet (<= 32 KB) for cross-dimension SIGNAL RELAY bodycam feeds.
 * Sent C2S by the target wearer's client upon server request, validated on the server, and
 * forwarded S2C to authorized viewers in other dimensions.
 */
public record BodycamRelayFramePayload(
        UUID targetUuid,
        int width,
        int height,
        byte[] imageBytes
) implements CustomPacketPayload {
    public static final int MAX_RELAY_BYTES = 32 * 1024;
    private static final UUID ZERO_UUID = new UUID(0L, 0L);

    public static final Type<BodycamRelayFramePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "bodycam_relay_frame"));

    public static Consumer<BodycamRelayFramePayload> clientHandler = payload -> {};

    public static final StreamCodec<RegistryFriendlyByteBuf, BodycamRelayFramePayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public BodycamRelayFramePayload decode(RegistryFriendlyByteBuf buf) {
            UUID targetUuid = UUIDUtil.STREAM_CODEC.decode(buf);
            int width = buf.readVarInt();
            int height = buf.readVarInt();
            int len = buf.readVarInt();
            if (len < 0 || len > MAX_RELAY_BYTES) {
                throw new IllegalArgumentException("Bodycam relay frame exceeds max allowed size: " + len);
            }
            byte[] bytes = new byte[len];
            buf.readBytes(bytes);
            return new BodycamRelayFramePayload(targetUuid, width, height, bytes);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, BodycamRelayFramePayload v) {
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

    public static void handleServer(BodycamRelayFramePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer sender) {
                BodycamServerManager.handleRelayFrameFromTarget(sender, payload);
            }
        });
    }

    public static void handleClient(BodycamRelayFramePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}
