package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.menu.TacticalTabletMenu;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/**
 * Client -> Server action payload for the AIO Tactical Command Tablet.
 * All actions are validated server-side against ownership, Mind-Chip readiness, and FE power.
 */
public record TacticalTabletActionPayload(
        int action,
        int paramA,
        int paramB,
        UUID targetUuid
) implements CustomPacketPayload {

    public static final UUID ZERO_UUID = new UUID(0L, 0L);

    public static final int ACTION_REFRESH = 0;
    public static final int ACTION_RECALL_UNIT = 1;
    public static final int ACTION_RECALL_ALL = 2;
    public static final int ACTION_ORDER_RALLY = 3;
    public static final int ACTION_ORDER_HOLD = 4;
    public static final int ACTION_ORDER_GUARD = 5;
    public static final int ACTION_ORDER_CHARGE = 6;
    public static final int ACTION_SET_FORMATION = 7;
    public static final int ACTION_CYCLE_CAM_SLOT = 8;
    public static final int ACTION_PIN_UNIT_TO_CAM = 9;

    public TacticalTabletActionPayload(int action) {
        this(action, 0, 0, ZERO_UUID);
    }

    public TacticalTabletActionPayload(int action, int paramA) {
        this(action, paramA, 0, ZERO_UUID);
    }

    public TacticalTabletActionPayload(int action, UUID targetUuid) {
        this(action, 0, 0, targetUuid != null ? targetUuid : ZERO_UUID);
    }

    public static final Type<TacticalTabletActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "tactical_tablet_action"));

    public static final StreamCodec<FriendlyByteBuf, TacticalTabletActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TacticalTabletActionPayload::action,
            ByteBufCodecs.VAR_INT, TacticalTabletActionPayload::paramA,
            ByteBufCodecs.VAR_INT, TacticalTabletActionPayload::paramB,
            UUIDUtil.STREAM_CODEC, p -> p.targetUuid() != null ? p.targetUuid() : ZERO_UUID,
            TacticalTabletActionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TacticalTabletActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp)
                    || !sp.isAlive()
                    || !(sp.level() instanceof ServerLevel level)) {
                return;
            }
            if (!(sp.containerMenu instanceof TacticalTabletMenu menu)) {
                return;
            }
            menu.handleServerAction(sp, level, payload);
        });
    }
}
