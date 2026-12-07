package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * S2C payload syncing player radiation dose (0..1000 mSv), ambient rate,
 * current chunk radiation rate (mSv/h), chunk half-life cooldown (seconds), and shielding %.
 */
public record RadiationSyncPayload(
        int doseMsv,
        int ambientRateMsv,
        int chunkRateMsvH,
        int chunkCooldownSeconds,
        int shieldingPct
) implements CustomPacketPayload {
    public static final Type<RadiationSyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "radiation_sync"));

    public static final StreamCodec<ByteBuf, RadiationSyncPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RadiationSyncPayload::doseMsv,
            ByteBufCodecs.VAR_INT, RadiationSyncPayload::ambientRateMsv,
            ByteBufCodecs.VAR_INT, RadiationSyncPayload::chunkRateMsvH,
            ByteBufCodecs.VAR_INT, RadiationSyncPayload::chunkCooldownSeconds,
            ByteBufCodecs.VAR_INT, RadiationSyncPayload::shieldingPct,
            RadiationSyncPayload::new
    );

    public static volatile int clientDoseMsv = 0;
    public static volatile int clientAmbientRateMsv = 0;
    public static volatile int clientChunkRateMsvH = 0;
    public static volatile int clientChunkCooldownSec = 0;
    public static volatile int clientShieldingPct = 0;

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(RadiationSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            clientDoseMsv = Math.clamp(payload.doseMsv(), 0, 1000);
            clientAmbientRateMsv = Math.max(0, payload.ambientRateMsv());
            clientChunkRateMsvH = Math.max(0, payload.chunkRateMsvH());
            clientChunkCooldownSec = Math.max(0, payload.chunkCooldownSeconds());
            clientShieldingPct = Math.clamp(payload.shieldingPct(), 0, 100);
        });
    }
}
