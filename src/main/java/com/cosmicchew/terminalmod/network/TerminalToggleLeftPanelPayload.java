package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.menu.LeftPanel;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TerminalToggleLeftPanelPayload(int containerId, int panelOrdinal) implements CustomPacketPayload {
    public static final Type<TerminalToggleLeftPanelPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "terminal_toggle_left_panel"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalToggleLeftPanelPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TerminalToggleLeftPanelPayload::containerId,
            ByteBufCodecs.VAR_INT, TerminalToggleLeftPanelPayload::panelOrdinal,
            TerminalToggleLeftPanelPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalToggleLeftPanelPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player.containerMenu instanceof TerminalMenu menu && menu.containerId == payload.containerId()) {
                LeftPanel next = LeftPanel.fromOrdinal(payload.panelOrdinal());
                menu.toggleLeftPanel(next);
                if (next == LeftPanel.ROBOTS && player instanceof net.minecraft.server.level.ServerPlayer sp
                        && menu.getBlockEntity() != null) {
                    TerminalRobotActionPayload.sendSync(sp, menu.containerId, menu.getBlockEntity());
                } else if (next == LeftPanel.SQUAD && player instanceof net.minecraft.server.level.ServerPlayer sp
                        && sp.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                    var squad = com.cosmicchew.terminalmod.entity.MekSquadManager.getSquadData(sp);
                    var owned = com.cosmicchew.terminalmod.entity.MekSquadManager.getOwnedFollowers(sl, sp.getUUID());
                    TerminalSquadActionPayload.sendSync(sp, sl, squad, owned, false);
                }
            }
        });
    }
}
