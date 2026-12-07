package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SecurityDroneActionPayload(int entityId, int action) implements CustomPacketPayload {
    public static final int ACTION_CYCLE_MODE = 0;

    public static final Type<SecurityDroneActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "security_drone_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SecurityDroneActionPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, SecurityDroneActionPayload::entityId,
                    ByteBufCodecs.VAR_INT, SecurityDroneActionPayload::action,
                    SecurityDroneActionPayload::new
            );

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SecurityDroneActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp)) return;
            if (sp.level().getEntity(payload.entityId()) instanceof AioSecurityDroneEntity drone
                    && drone.distanceToSqr(sp) <= 64.0) {
                if (payload.action() == ACTION_CYCLE_MODE) {
                    drone.cycleMode();
                }
            }
        });
    }
}
