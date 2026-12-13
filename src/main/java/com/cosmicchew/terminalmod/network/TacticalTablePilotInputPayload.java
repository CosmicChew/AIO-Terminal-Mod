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
 * C2S real-time WASD + vertical + yaw/pitch steering packet for remote-piloting an owned Scout Drone
 * from the AIO Tactical Table. All velocities and angles are validated and clamped server-side.
 */
public record TacticalTablePilotInputPayload(
        BlockPos tablePos,
        UUID droneUuid,
        float forward,
        float strafe,
        float vertical,
        float yawDelta,
        float pitchDelta
) implements CustomPacketPayload {
    public static final Type<TacticalTablePilotInputPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "tactical_table_pilot_input"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TacticalTablePilotInputPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public TacticalTablePilotInputPayload decode(RegistryFriendlyByteBuf buf) {
            return new TacticalTablePilotInputPayload(
                    buf.readBlockPos(),
                    UUIDUtil.STREAM_CODEC.decode(buf),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat()
            );
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, TacticalTablePilotInputPayload v) {
            buf.writeBlockPos(v.tablePos());
            UUIDUtil.STREAM_CODEC.encode(buf, v.droneUuid());
            buf.writeFloat(v.forward());
            buf.writeFloat(v.strafe());
            buf.writeFloat(v.vertical());
            buf.writeFloat(v.yawDelta());
            buf.writeFloat(v.pitchDelta());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TacticalTablePilotInputPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer sp
                    && sp.level().isLoaded(payload.tablePos())
                    && sp.level().getBlockEntity(payload.tablePos()) instanceof AioTacticalTableBlockEntity table) {
                table.handlePilotInput(sp, payload);
            }
        });
    }
}
