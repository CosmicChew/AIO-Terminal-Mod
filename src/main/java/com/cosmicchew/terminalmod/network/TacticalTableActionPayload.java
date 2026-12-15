package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.AioTacticalTableBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/**
 * C2S control packet for the AIO Tactical Table Surveillance Grid, Focused View,
 * Remote Drone Pilot locking, Waypoint/Patrol Route commands, and Snapshot Gallery management.
 */
public record TacticalTableActionPayload(
        BlockPos tablePos,
        int action,
        int paramA,
        int paramB,
        UUID targetUuid,
        String textParam
) implements CustomPacketPayload {
    public static final int ACTION_CYCLE_GRID_SLOT = 0;       // paramA = slot 0..3, paramB = delta (-1/+1)
    public static final int ACTION_FOCUS_CHANNEL = 1;         // targetUuid = channel UUID
    public static final int ACTION_SET_VISION = 2;            // targetUuid, paramA = vision ordinal
    public static final int ACTION_SET_ZOOM = 3;              // targetUuid, paramA = 1/2/4
    public static final int ACTION_TOGGLE_CALLOUTS = 4;       // paramA = 0/1
    public static final int ACTION_TOGGLE_MOTION_ARM = 5;     // targetUuid
    public static final int ACTION_PIN_TO_HELMET = 6;         // targetUuid
    public static final int ACTION_TOGGLE_REMOTE_PILOT = 7;   // targetUuid, paramA = 1 enable / 0 disable
    public static final int ACTION_WP_DROP_HERE = 8;          // targetUuid (drone current pos)
    public static final int ACTION_WP_DROP_AIMED = 9;         // targetUuid (crosshair raycast + hover offset)
    public static final int ACTION_WP_SET_MODE = 10;          // targetUuid, paramA = PATROL_ROUTE_*
    public static final int ACTION_WP_REMOVE = 11;            // targetUuid, paramA = wp index
    public static final int ACTION_WP_MOVE = 12;              // targetUuid, paramA = wp index, paramB = delta
    public static final int ACTION_WP_CLEAR = 13;             // targetUuid
    public static final int ACTION_WP_SAVE_PRESET = 14;       // targetUuid, textParam = preset name
    public static final int ACTION_WP_LOAD_PRESET = 15;       // targetUuid, paramA = preset index
    public static final int ACTION_SNAPSHOT_DELETE = 16;      // textParam = snapshot id
    public static final int ACTION_SNAPSHOT_SELECT = 17;      // textParam = snapshot id (request pixels)
    public static final int ACTION_JUMP_ALERT = 18;           // jump focus to alerted channel
    public static final int ACTION_REQUEST_REFRESH = 19;      // force immediate sync
    public static final int ACTION_SET_VIEW_MODE = 20;        // paramA = 0 (2x2 grid), 1 (1x1 focus), 2 (snapshots)

    public static final UUID ZERO_UUID = new UUID(0L, 0L);

    public static final Type<TacticalTableActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "tactical_table_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TacticalTableActionPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public TacticalTableActionPayload decode(RegistryFriendlyByteBuf buf) {
            BlockPos pos = buf.readBlockPos();
            int action = buf.readVarInt();
            int paramA = buf.readVarInt();
            int paramB = buf.readVarInt();
            UUID uuid = UUIDUtil.STREAM_CODEC.decode(buf);
            String text = buf.readUtf(64);
            return new TacticalTableActionPayload(pos, action, paramA, paramB, uuid, text);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, TacticalTableActionPayload v) {
            buf.writeBlockPos(v.tablePos());
            buf.writeVarInt(v.action());
            buf.writeVarInt(v.paramA());
            buf.writeVarInt(v.paramB());
            UUIDUtil.STREAM_CODEC.encode(buf, v.targetUuid() != null ? v.targetUuid() : ZERO_UUID);
            buf.writeUtf(v.textParam() != null ? v.textParam() : "", 64);
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TacticalTableActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer sp
                    && sp.level().isLoaded(payload.tablePos())
                    && sp.level().getBlockEntity(payload.tablePos()) instanceof AioTacticalTableBlockEntity table) {
                table.handleClientAction(sp, payload);
            }
        });
    }
}
