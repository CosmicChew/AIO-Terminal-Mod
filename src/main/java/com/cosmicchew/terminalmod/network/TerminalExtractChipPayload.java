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

public record TerminalExtractChipPayload(int containerId, int chipType) implements CustomPacketPayload {
    public static final Type<TerminalExtractChipPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "terminal_extract_chip"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalExtractChipPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TerminalExtractChipPayload::containerId,
            ByteBufCodecs.VAR_INT, TerminalExtractChipPayload::chipType,
            TerminalExtractChipPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalExtractChipPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player.containerMenu instanceof TerminalMenu menu && menu.containerId == payload.containerId()) {
                if (!menu.getEffectiveAccessRole().canModifyModules()) {
                    return;
                }
                if (payload.chipType() == 0) {
                    menu.extractModularCard();
                } else if (payload.chipType() == 1) {
                    menu.extractTradingHallCard();
                } else if (payload.chipType() == 2) {
                    menu.extractFarmChip();
                } else if (payload.chipType() == 3) {
                    menu.extractRanchingCard();
                } else if (payload.chipType() == 4) {
                    menu.extractMobGrindModule();
                } else if (payload.chipType() == 5) {
                    menu.extractMobCanister();
                }
            }
        });
    }
}
