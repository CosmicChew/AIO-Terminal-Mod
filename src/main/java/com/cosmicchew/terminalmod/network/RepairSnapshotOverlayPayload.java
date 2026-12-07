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
 * S2C compact payload syncing a Repair Drone's recorded snapshot bounding box
 * and capped discrepancy block positions (missing / mismatched).
 */
public record RepairSnapshotOverlayPayload(
        int entityId,
        boolean hasSnapshot,
        boolean showOverlay,
        BlockPos minPos,
        BlockPos maxPos,
        List<DiscrepancyEntry> discrepancies
) implements CustomPacketPayload {
    public static final byte STATUS_MISSING = 0;
    public static final byte STATUS_MISMATCHED = 1;
    public static final int MAX_DISCREPANCIES = 256;

    public record DiscrepancyEntry(BlockPos pos, byte status) {}

    public static Consumer<RepairSnapshotOverlayPayload> clientHandler = p -> {};

    public static final Type<RepairSnapshotOverlayPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "repair_snapshot_overlay"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RepairSnapshotOverlayPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public RepairSnapshotOverlayPayload decode(RegistryFriendlyByteBuf buf) {
                    int entityId = buf.readVarInt();
                    boolean hasSnap = buf.readBoolean();
                    boolean show = buf.readBoolean();
                    BlockPos min = buf.readBlockPos();
                    BlockPos max = buf.readBlockPos();
                    int count = Math.clamp(buf.readVarInt(), 0, MAX_DISCREPANCIES);
                    List<DiscrepancyEntry> list = new ArrayList<>(count);
                    for (int i = 0; i < count; i++) {
                        list.add(new DiscrepancyEntry(buf.readBlockPos(), buf.readByte()));
                    }
                    return new RepairSnapshotOverlayPayload(entityId, hasSnap, show, min, max, list);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, RepairSnapshotOverlayPayload val) {
                    buf.writeVarInt(val.entityId());
                    buf.writeBoolean(val.hasSnapshot());
                    buf.writeBoolean(val.showOverlay());
                    buf.writeBlockPos(val.minPos());
                    buf.writeBlockPos(val.maxPos());
                    int count = Math.min(MAX_DISCREPANCIES, val.discrepancies().size());
                    buf.writeVarInt(count);
                    for (int i = 0; i < count; i++) {
                        DiscrepancyEntry e = val.discrepancies().get(i);
                        buf.writeBlockPos(e.pos());
                        buf.writeByte(e.status());
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(RepairSnapshotOverlayPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}
