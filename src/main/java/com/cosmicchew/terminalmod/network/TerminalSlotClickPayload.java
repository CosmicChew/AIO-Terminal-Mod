package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TerminalSlotClickPayload(int containerId, int absoluteSlotId, int button, int clickType) implements CustomPacketPayload {
    public static final Type<TerminalSlotClickPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "terminal_slot_click"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalSlotClickPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TerminalSlotClickPayload::containerId,
            ByteBufCodecs.VAR_INT, TerminalSlotClickPayload::absoluteSlotId,
            ByteBufCodecs.VAR_INT, TerminalSlotClickPayload::button,
            ByteBufCodecs.VAR_INT, TerminalSlotClickPayload::clickType,
            TerminalSlotClickPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalSlotClickPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player.containerMenu instanceof TerminalMenu menu && menu.containerId == payload.containerId()) {
                menu.handleVirtualSlotClick(payload.absoluteSlotId(), payload.button(), payload.clickType());
            }
        });
    }
}
