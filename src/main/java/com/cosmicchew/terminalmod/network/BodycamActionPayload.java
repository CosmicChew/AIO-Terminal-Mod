package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.item.BodycamServerManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * C2S control packet for toggling the AIO Mek Suit Helmet Tactical Bodycam feed,
 * cycling linked Squad Link Card channels, switching vision modes, and stepping optical zoom.
 */
public record BodycamActionPayload(int action, int value) implements CustomPacketPayload {
    public static final int ACTION_TOGGLE_FEED = 0;
    public static final int ACTION_CYCLE_CHANNEL = 1;
    public static final int ACTION_CYCLE_VISION = 2;
    public static final int ACTION_CYCLE_ZOOM = 3;
    public static final int ACTION_JUMP_ALERT = 4;
    public static final int ACTION_TOGGLE_MOTION_ARM = 5;
    public static final int ACTION_TOGGLE_CALLOUTS = 6;
    public static final int ACTION_REVOKE_ALL = 7;

    public static final Type<BodycamActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "bodycam_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BodycamActionPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, BodycamActionPayload::action,
                    ByteBufCodecs.VAR_INT, BodycamActionPayload::value,
                    BodycamActionPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(BodycamActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                BodycamServerManager.handleClientAction(serverPlayer, payload);
            }
        });
    }
}
