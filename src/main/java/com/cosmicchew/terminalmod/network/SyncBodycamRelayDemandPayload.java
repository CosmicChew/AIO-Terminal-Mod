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
 * S2C notification sent to a bodycam wearer's client whenever their remote Signal Relay
 * viewer demand transitions between 0 and &gt;= 1 active subscribers (or stream parameters change).
 */
public record SyncBodycamRelayDemandPayload(
        boolean active,
        int maxFps,
        int width,
        int height
) implements CustomPacketPayload {
    public static final Type<SyncBodycamRelayDemandPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "sync_bodycam_relay_demand"));

    public static Consumer<SyncBodycamRelayDemandPayload> clientHandler = payload -> {};

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncBodycamRelayDemandPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.BOOL, SyncBodycamRelayDemandPayload::active,
                    ByteBufCodecs.VAR_INT, SyncBodycamRelayDemandPayload::maxFps,
                    ByteBufCodecs.VAR_INT, SyncBodycamRelayDemandPayload::width,
                    ByteBufCodecs.VAR_INT, SyncBodycamRelayDemandPayload::height,
                    SyncBodycamRelayDemandPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncBodycamRelayDemandPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}
