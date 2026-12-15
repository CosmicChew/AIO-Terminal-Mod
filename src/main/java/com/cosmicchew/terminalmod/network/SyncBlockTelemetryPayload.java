package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.function.Consumer;

/**
 * S2C payload delivering authoritative server-side block energy and fluid telemetry
 * to the AIO Mek Helmet Telemetry Visor.
 */
public record SyncBlockTelemetryPayload(
        BlockPos pos,
        boolean hasEnergy,
        long storedFe,
        long maxFe,
        String fluidLabel
) implements CustomPacketPayload {
    public static final Type<SyncBlockTelemetryPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "sync_block_telemetry"));

    public static Consumer<SyncBlockTelemetryPayload> clientHandler = payload -> {};

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncBlockTelemetryPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public SyncBlockTelemetryPayload decode(RegistryFriendlyByteBuf buf) {
                    BlockPos pos = buf.readBlockPos();
                    boolean hasEnergy = buf.readBoolean();
                    long storedFe = buf.readVarLong();
                    long maxFe = buf.readVarLong();
                    String fluidLabel = buf.readUtf(96);
                    return new SyncBlockTelemetryPayload(pos, hasEnergy, storedFe, maxFe, fluidLabel);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, SyncBlockTelemetryPayload value) {
                    buf.writeBlockPos(value.pos());
                    buf.writeBoolean(value.hasEnergy());
                    buf.writeVarLong(value.storedFe());
                    buf.writeVarLong(value.maxFe());
                    buf.writeUtf(value.fluidLabel() != null ? value.fluidLabel() : "", 96);
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncBlockTelemetryPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}
