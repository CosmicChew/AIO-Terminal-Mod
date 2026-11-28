package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TerminalGlobalTagBlockPayload(int containerId, int action, String tag) implements CustomPacketPayload {
    public static final Type<TerminalGlobalTagBlockPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "terminal_global_tag_block"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalGlobalTagBlockPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TerminalGlobalTagBlockPayload::containerId,
            ByteBufCodecs.VAR_INT, TerminalGlobalTagBlockPayload::action,
            ByteBufCodecs.STRING_UTF8, TerminalGlobalTagBlockPayload::tag,
            TerminalGlobalTagBlockPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalGlobalTagBlockPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player.containerMenu instanceof TerminalMenu menu && menu.containerId == payload.containerId()) {
                TerminalBlockEntity be = menu.isBlock() ? menu.getBlockEntity() : null;
                if (be != null) {
                    switch (payload.action()) {
                        case 0 -> be.setGlobalTagBlockEnabled(!be.isGlobalTagBlockEnabled());
                        case 1 -> be.setGlobalBlockUnstackableNbt(!be.isGlobalBlockUnstackableNbt());
                        case 2 -> be.toggleGlobalTag(payload.tag());
                    }
                    menu.broadcastFullSync();
                    menu.broadcastChanges();
                }
            }
        });
    }
}
