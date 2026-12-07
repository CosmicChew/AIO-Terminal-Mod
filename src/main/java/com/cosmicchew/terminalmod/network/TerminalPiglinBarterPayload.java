package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.menu.TerminalMenu;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TerminalPiglinBarterPayload(int containerId, int barterCount) implements CustomPacketPayload {
    public static final Type<TerminalPiglinBarterPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("aioterminalmod", "piglin_barter"));

    public static final StreamCodec<ByteBuf, TerminalPiglinBarterPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, TerminalPiglinBarterPayload::containerId,
                    ByteBufCodecs.VAR_INT, TerminalPiglinBarterPayload::barterCount,
                    TerminalPiglinBarterPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalPiglinBarterPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player.containerMenu instanceof TerminalMenu menu && menu.containerId == payload.containerId()) {
                menu.executePiglinBarter(payload.barterCount());
            }
        });
    }
}
