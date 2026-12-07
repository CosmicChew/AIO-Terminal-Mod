package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * S2C payload sending Nuclear Reactor diagnostic highlight positions (missing or invalid interior blocks)
 * to the client for 10-second wireframe rendering.
 */
public record ReactorDiagnosticPayload(
        List<BlockPos> positions,
        List<Boolean> invalidInteriorFlags,
        List<String> reasons
) implements CustomPacketPayload {

    public static Consumer<ReactorDiagnosticPayload> clientHandler = payload -> {};

    public static final Type<ReactorDiagnosticPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "reactor_diagnostic"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ReactorDiagnosticPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public ReactorDiagnosticPayload decode(RegistryFriendlyByteBuf buf) {
                    int count = Math.min(buf.readVarInt(), 2048);
                    List<BlockPos> positions = new ArrayList<>(count);
                    List<Boolean> flags = new ArrayList<>(count);
                    List<String> reasons = new ArrayList<>(count);
                    for (int i = 0; i < count; i++) {
                        positions.add(buf.readBlockPos());
                        flags.add(buf.readBoolean());
                        reasons.add(buf.readUtf(128));
                    }
                    return new ReactorDiagnosticPayload(positions, flags, reasons);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, ReactorDiagnosticPayload value) {
                    int count = Math.min(value.positions().size(), 2048);
                    buf.writeVarInt(count);
                    for (int i = 0; i < count; i++) {
                        buf.writeBlockPos(value.positions().get(i));
                        buf.writeBoolean(i < value.invalidInteriorFlags().size() && value.invalidInteriorFlags().get(i));
                        buf.writeUtf(i < value.reasons().size() ? value.reasons().get(i) : "", 128);
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ReactorDiagnosticPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}
