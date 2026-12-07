package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.SeismicVeinEntry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public record SeismicThumperSyncPayload(
        BlockPos pos,
        int storedEnergy,
        int scanProgress,
        boolean active,
        int selectedIndex,
        List<SeismicVeinEntry> veins
) implements CustomPacketPayload {

    public static Consumer<SeismicThumperSyncPayload> clientHandler = p -> {};

    public static final Type<SeismicThumperSyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "seismic_thumper_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SeismicThumperSyncPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public SeismicThumperSyncPayload decode(RegistryFriendlyByteBuf buf) {
                    BlockPos pos = buf.readBlockPos();
                    int energy = buf.readVarInt();
                    int progress = buf.readVarInt();
                    boolean active = buf.readBoolean();
                    int selected = buf.readVarInt();
                    int count = Math.min(buf.readVarInt(), 64);
                    List<SeismicVeinEntry> veins = new ArrayList<>(count);
                    for (int i = 0; i < count; i++) {
                        veins.add(SeismicVeinEntry.STREAM_CODEC.decode(buf));
                    }
                    return new SeismicThumperSyncPayload(pos, energy, progress, active, selected, veins);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, SeismicThumperSyncPayload value) {
                    buf.writeBlockPos(value.pos());
                    buf.writeVarInt(value.storedEnergy());
                    buf.writeVarInt(value.scanProgress());
                    buf.writeBoolean(value.active());
                    buf.writeVarInt(value.selectedIndex());
                    buf.writeVarInt(value.veins().size());
                    for (var v : value.veins()) {
                        SeismicVeinEntry.STREAM_CODEC.encode(buf, v);
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SeismicThumperSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}
