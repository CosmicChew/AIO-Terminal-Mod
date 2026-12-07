package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.function.Consumer;

/**
 * Server -> Client rate-limited tactical callout packet emitted by {@link com.cosmicchew.terminalmod.entity.MekFollowerEntity}.
 */
public record MekCalloutPayload(
        int followerEntityId,
        String followerName,
        int chipOrdinal,
        int categoryOrdinal,
        int severityOrdinal,
        String message,
        BlockPos pos,
        long gameTime
) implements CustomPacketPayload {

    public enum Category {
        COMBAT_CONTACT(0, "COMBAT", 0xFFFF552D),
        COMBAT_KILL(1, "COMBAT", 0xFFFF552D),
        MINING_HAUL(2, "MINING", 0xFFF59E0B),
        LOGISTICS_RESTOCK(3, "SUPPORT", 0xFF00E5FF),
        MEDIC_TRIAGE(4, "SUPPORT", 0xFF10B981),
        LOW_SUPPLIES(5, "WARNING", 0xFFFACC15),
        UNIT_DOWNED(6, "CRITICAL", 0xFFEF4444);

        private final int idx;
        private final String filterGroup;
        private final int color;

        Category(int idx, String filterGroup, int color) {
            this.idx = idx;
            this.filterGroup = filterGroup;
            this.color = color;
        }

        public int getIdx() { return idx; }
        public String getFilterGroup() { return filterGroup; }
        public int getColor() { return color; }

        public static Category byIndex(int i) {
            Category[] vals = values();
            return (i >= 0 && i < vals.length) ? vals[i] : COMBAT_CONTACT;
        }
    }

    public enum Severity {
        ROUTINE,
        WARNING,
        CRITICAL;

        public static Severity byIndex(int i) {
            Severity[] vals = values();
            return (i >= 0 && i < vals.length) ? vals[i] : ROUTINE;
        }
    }

    public static Consumer<MekCalloutPayload> clientHandler = p -> {};

    public static final Type<MekCalloutPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "mek_callout"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MekCalloutPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MekCalloutPayload::followerEntityId,
            ByteBufCodecs.STRING_UTF8, MekCalloutPayload::followerName,
            ByteBufCodecs.VAR_INT, MekCalloutPayload::chipOrdinal,
            ByteBufCodecs.VAR_INT, MekCalloutPayload::categoryOrdinal,
            ByteBufCodecs.VAR_INT, MekCalloutPayload::severityOrdinal,
            ByteBufCodecs.STRING_UTF8, MekCalloutPayload::message,
            BlockPos.STREAM_CODEC, MekCalloutPayload::pos,
            ByteBufCodecs.VAR_LONG, MekCalloutPayload::gameTime,
            MekCalloutPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public Category category() {
        return Category.byIndex(categoryOrdinal);
    }

    public Severity severity() {
        return Severity.byIndex(severityOrdinal);
    }

    public static void handle(MekCalloutPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}
