package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.menu.ModuleType;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TerminalModulePayload(int containerId, int moduleOrdinal) implements CustomPacketPayload {
    public static final Type<TerminalModulePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "terminal_module"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalModulePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TerminalModulePayload::containerId,
            ByteBufCodecs.VAR_INT, TerminalModulePayload::moduleOrdinal,
            TerminalModulePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalModulePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player.containerMenu instanceof TerminalMenu menu && menu.containerId == payload.containerId()) {
                if (payload.moduleOrdinal() == -1) {
                    menu.toggleWorkstationPanel();
                } else {
                    ModuleType[] values = ModuleType.values();
                    if (payload.moduleOrdinal() >= 0 && payload.moduleOrdinal() < values.length) {
                        menu.selectModule(values[payload.moduleOrdinal()]);
                    }
                }
            }
        });
    }
}
