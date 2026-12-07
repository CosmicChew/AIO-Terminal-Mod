package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.menu.TerminalHeight;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TerminalHeightPayload(int containerId, int heightOrdinal) implements CustomPacketPayload {
    public static final Type<TerminalHeightPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("aioterminalmod", "terminal_height"));

    public static final StreamCodec<ByteBuf, TerminalHeightPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, TerminalHeightPayload::containerId,
                    ByteBufCodecs.VAR_INT, TerminalHeightPayload::heightOrdinal,
                    TerminalHeightPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalHeightPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player.containerMenu instanceof TerminalMenu menu && menu.containerId == payload.containerId()) {
                menu.setTerminalHeight(TerminalHeight.fromOrdinal(payload.heightOrdinal()));
            }
        });
    }
}
