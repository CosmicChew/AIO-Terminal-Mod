package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.MekFollowerEntity;
import com.cosmicchew.terminalmod.item.MekFollowerCommandMode;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> Server command payload for {@link MekFollowerEntity} (mode switching, PvP guard toggle, keybind cycle).
 */
public record MekFollowerActionPayload(int entityId, int action, int value) implements CustomPacketPayload {
    public static final int ACTION_SET_MODE = 0;
    public static final int ACTION_TOGGLE_PVP_GUARD = 1;
    public static final int ACTION_CYCLE_ALL_FOLLOWERS = 2;

    public static final Type<MekFollowerActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "mek_follower_action"));

    public static final StreamCodec<FriendlyByteBuf, MekFollowerActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MekFollowerActionPayload::entityId,
            ByteBufCodecs.VAR_INT, MekFollowerActionPayload::action,
            ByteBufCodecs.VAR_INT, MekFollowerActionPayload::value,
            MekFollowerActionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MekFollowerActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp) || !sp.isAlive() || !(sp.level() instanceof ServerLevel level)) return;

            if (payload.action() == ACTION_CYCLE_ALL_FOLLOWERS) {
                MekFollowerCommandMode nextMode = null;
                int updated = 0;
                for (var entity : level.getAllEntities()) {
                    if (entity instanceof MekFollowerEntity follower && sp.getUUID().equals(follower.getOwnerUUID())) {
                        if (!follower.hasCompletedMindChip()) {
                            follower.setCommandMode(MekFollowerCommandMode.HOLD);
                            continue;
                        }
                        if (nextMode == null) nextMode = follower.getCommandMode().next();
                        follower.setCommandMode(nextMode);
                        updated++;
                    }
                }
                if (updated > 0 && nextMode != null) {
                    sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.mek_follower.mode_cycled",
                            nextMode.getLabel(), updated).withStyle(ChatFormatting.AQUA));
                } else {
                    sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.mek_follower.requires_full_chip")
                            .withStyle(ChatFormatting.RED));
                }
                return;
            }

            if (!(level.getEntity(payload.entityId()) instanceof MekFollowerEntity follower) || !follower.isAlive()) return;
            if (!sp.getUUID().equals(follower.getOwnerUUID()) && !follower.isAlliedEntity(sp)) return;

            if (payload.action() == ACTION_SET_MODE) {
                MekFollowerCommandMode requested = MekFollowerCommandMode.byIndex(payload.value());
                if (requested != MekFollowerCommandMode.HOLD && !follower.hasCompletedMindChip()) {
                    follower.setCommandMode(MekFollowerCommandMode.HOLD);
                    sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.mek_follower.requires_full_chip")
                            .withStyle(ChatFormatting.RED));
                    return;
                }
                follower.setCommandMode(requested);
            } else if (payload.action() == ACTION_TOGGLE_PVP_GUARD) {
                follower.setPvpGuard(!follower.isPvpGuard());
            }
        });
    }
}
