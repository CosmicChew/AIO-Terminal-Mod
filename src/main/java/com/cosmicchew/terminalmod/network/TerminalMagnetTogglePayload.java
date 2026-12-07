package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.menu.TerminalMenu;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TerminalMagnetTogglePayload(int containerId, int mode) implements CustomPacketPayload {
    public static final Type<TerminalMagnetTogglePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("aioterminalmod", "magnet_toggle"));

    public static final StreamCodec<ByteBuf, TerminalMagnetTogglePayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, TerminalMagnetTogglePayload::containerId,
                    ByteBufCodecs.VAR_INT, TerminalMagnetTogglePayload::mode,
                    TerminalMagnetTogglePayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalMagnetTogglePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player.containerMenu instanceof TerminalMenu menu && menu.containerId == payload.containerId()) {
                menu.setMagnetMode(payload.mode());
            }
        });
    }
}
