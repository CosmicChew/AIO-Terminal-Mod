package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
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

/**
 * Server -> Client sync payload for the AIO Terminal Squad Command Panel and 5s formation preview slots.
 */
public record TerminalSquadSyncPayload(
        int formationIndex,
        float spacing,
        float maxSpacing,
        List<FollowerEntry> followers,
        List<BlockPos> previewSlots,
        boolean showPreview
) implements CustomPacketPayload {

    public record FollowerEntry(
            int entityId,
            String name,
            int chipOrdinal,
            int chipTier,
            float hp,
            float maxHp,
            int energy,
            int maxEnergy,
            int status,
            int commandMode,
            BlockPos pos,
            int kills,
            int dmgDealt,
            int dmgTaken,
            int blocksMined,
            int itemsRestocked,
            int stimsApplied,
            long feConsumed
    ) {}

    public static Consumer<TerminalSquadSyncPayload> clientHandler = p -> {};

    public static final Type<TerminalSquadSyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "terminal_squad_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalSquadSyncPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public TerminalSquadSyncPayload decode(RegistryFriendlyByteBuf buf) {
            int fIdx = ByteBufCodecs.VAR_INT.decode(buf);
            float spacing = buf.readFloat();
            float maxSpacing = buf.readFloat();
            int fCount = Math.min(16, Math.max(0, ByteBufCodecs.VAR_INT.decode(buf)));
            List<FollowerEntry> list = new ArrayList<>(fCount);
            for (int i = 0; i < fCount; i++) {
                list.add(new FollowerEntry(
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.STRING_UTF8.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        buf.readFloat(),
                        buf.readFloat(),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        BlockPos.STREAM_CODEC.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_LONG.decode(buf)
                ));
            }
            int pCount = Math.min(16, Math.max(0, ByteBufCodecs.VAR_INT.decode(buf)));
            List<BlockPos> slots = new ArrayList<>(pCount);
            for (int i = 0; i < pCount; i++) {
                slots.add(BlockPos.STREAM_CODEC.decode(buf));
            }
            boolean showPreview = buf.readBoolean();
            return new TerminalSquadSyncPayload(fIdx, spacing, maxSpacing, list, slots, showPreview);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, TerminalSquadSyncPayload val) {
            ByteBufCodecs.VAR_INT.encode(buf, val.formationIndex());
            buf.writeFloat(val.spacing());
            buf.writeFloat(val.maxSpacing());
            int fCount = Math.min(16, val.followers().size());
            ByteBufCodecs.VAR_INT.encode(buf, fCount);
            for (int i = 0; i < fCount; i++) {
                FollowerEntry e = val.followers().get(i);
                ByteBufCodecs.VAR_INT.encode(buf, e.entityId());
                ByteBufCodecs.STRING_UTF8.encode(buf, e.name());
                ByteBufCodecs.VAR_INT.encode(buf, e.chipOrdinal());
                ByteBufCodecs.VAR_INT.encode(buf, e.chipTier());
                buf.writeFloat(e.hp());
                buf.writeFloat(e.maxHp());
                ByteBufCodecs.VAR_INT.encode(buf, e.energy());
                ByteBufCodecs.VAR_INT.encode(buf, e.maxEnergy());
                ByteBufCodecs.VAR_INT.encode(buf, e.status());
                ByteBufCodecs.VAR_INT.encode(buf, e.commandMode());
                BlockPos.STREAM_CODEC.encode(buf, e.pos());
                ByteBufCodecs.VAR_INT.encode(buf, e.kills());
                ByteBufCodecs.VAR_INT.encode(buf, e.dmgDealt());
                ByteBufCodecs.VAR_INT.encode(buf, e.dmgTaken());
                ByteBufCodecs.VAR_INT.encode(buf, e.blocksMined());
                ByteBufCodecs.VAR_INT.encode(buf, e.itemsRestocked());
                ByteBufCodecs.VAR_INT.encode(buf, e.stimsApplied());
                ByteBufCodecs.VAR_LONG.encode(buf, e.feConsumed());
            }
            int pCount = Math.min(16, val.previewSlots().size());
            ByteBufCodecs.VAR_INT.encode(buf, pCount);
            for (int i = 0; i < pCount; i++) {
                BlockPos.STREAM_CODEC.encode(buf, val.previewSlots().get(i));
            }
            buf.writeBoolean(val.showPreview());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalSquadSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}
