package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TerminalAutocraftPayload(int containerId, ItemStack targetItem, int count) implements CustomPacketPayload {
    public static final Type<TerminalAutocraftPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "terminal_autocraft"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalAutocraftPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TerminalAutocraftPayload::containerId,
            ItemStack.OPTIONAL_STREAM_CODEC, TerminalAutocraftPayload::targetItem,
            ByteBufCodecs.VAR_INT, TerminalAutocraftPayload::count,
            TerminalAutocraftPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalAutocraftPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player.containerMenu instanceof TerminalMenu menu && menu.containerId == payload.containerId()) {
                menu.requestAutocraft(payload.targetItem(), payload.count());
            }
        });
    }
}
