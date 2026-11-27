package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.item.FarmType;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TerminalSelectFarmPayload(int containerId, int farmOrdinal) implements CustomPacketPayload {
    public static final Type<TerminalSelectFarmPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "terminal_select_farm"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalSelectFarmPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TerminalSelectFarmPayload::containerId,
            ByteBufCodecs.VAR_INT, TerminalSelectFarmPayload::farmOrdinal,
            TerminalSelectFarmPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalSelectFarmPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player.containerMenu instanceof TerminalMenu menu && menu.containerId == payload.containerId()) {
                if (payload.farmOrdinal() < 0) {
                    menu.openRightFarmStation(null);
                } else {
                    FarmType[] values = FarmType.values();
                    if (payload.farmOrdinal() >= 0 && payload.farmOrdinal() < values.length) {
                        menu.openRightFarmStation(values[payload.farmOrdinal()]);
                    }
                }
            }
        });
    }
}
