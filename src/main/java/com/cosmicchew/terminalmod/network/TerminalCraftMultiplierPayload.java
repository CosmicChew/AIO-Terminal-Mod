package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.menu.TerminalMenu;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TerminalCraftMultiplierPayload(int containerId, int multiplier) implements CustomPacketPayload {
    public static final Type<TerminalCraftMultiplierPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath("aioterminalmod", "craft_multiplier"));

    public static final StreamCodec<ByteBuf, TerminalCraftMultiplierPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, TerminalCraftMultiplierPayload::containerId,
                    ByteBufCodecs.VAR_INT, TerminalCraftMultiplierPayload::multiplier,
                    TerminalCraftMultiplierPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalCraftMultiplierPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player.containerMenu instanceof TerminalMenu menu && menu.containerId == payload.containerId()) {
                menu.setCraftMultiplier(payload.multiplier());
            }
        });
    }
}

