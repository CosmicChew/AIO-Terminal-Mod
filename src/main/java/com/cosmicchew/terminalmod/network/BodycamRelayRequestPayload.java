package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.function.Consumer;

/**
 * S2C request sent to a tracked target player's client when an authorized viewer in another
 * dimension is watching their bodycam in SIGNAL RELAY mode.
 */
public record BodycamRelayRequestPayload(int visionMode, int zoomLevel) implements CustomPacketPayload {
    public static final Type<BodycamRelayRequestPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "bodycam_relay_request"));

    public static Consumer<BodycamRelayRequestPayload> clientHandler = payload -> {};

    public static final StreamCodec<RegistryFriendlyByteBuf, BodycamRelayRequestPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, BodycamRelayRequestPayload::visionMode,
                    ByteBufCodecs.VAR_INT, BodycamRelayRequestPayload::zoomLevel,
                    BodycamRelayRequestPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(BodycamRelayRequestPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}
