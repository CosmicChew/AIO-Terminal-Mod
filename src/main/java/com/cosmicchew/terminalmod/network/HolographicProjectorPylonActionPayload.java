package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.HolographicProjectorPylonBlockEntity;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record HolographicProjectorPylonActionPayload(BlockPos pos, int action) implements CustomPacketPayload {
    public static final int ACTION_TOGGLE_ACTIVE = 0;
    public static final int ACTION_TOGGLE_MODE = 1;
    public static final int ACTION_RANGE_MINUS = 2;
    public static final int ACTION_RANGE_PLUS = 3;
    public static final int ACTION_ROTATE_BP = 4;
    public static final int ACTION_OFFSET_X_MINUS = 5;
    public static final int ACTION_OFFSET_X_PLUS = 6;
    public static final int ACTION_OFFSET_Y_MINUS = 7;
    public static final int ACTION_OFFSET_Y_PLUS = 8;
    public static final int ACTION_OFFSET_Z_MINUS = 9;
    public static final int ACTION_OFFSET_Z_PLUS = 10;
    public static final int ACTION_TOGGLE_BROADCAST = 11;

    public static final Type<HolographicProjectorPylonActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "holographic_pylon_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HolographicProjectorPylonActionPayload> STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC, HolographicProjectorPylonActionPayload::pos,
                    ByteBufCodecs.VAR_INT, HolographicProjectorPylonActionPayload::action,
                    HolographicProjectorPylonActionPayload::new
            );

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(HolographicProjectorPylonActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp) || !sp.isAlive()) return;
            if (!(sp.level() instanceof ServerLevel level)) return;
            if (!level.isLoaded(payload.pos())) return;
            if (sp.distanceToSqr(payload.pos().getX() + 0.5, payload.pos().getY() + 0.5, payload.pos().getZ() + 0.5) > 64.0) {
                return;
            }
            if (!NetworkSecurityHelper.canOpenDriveBay(level, payload.pos(), sp)) return;
            if (level.getBlockEntity(payload.pos()) instanceof HolographicProjectorPylonBlockEntity be) {
                switch (payload.action()) {
                    case ACTION_TOGGLE_ACTIVE -> be.setActive(!be.isActiveSetting());
                    case ACTION_TOGGLE_MODE -> be.toggleMode();
                    case ACTION_RANGE_MINUS -> be.adjustRange(-1);
                    case ACTION_RANGE_PLUS -> be.adjustRange(1);
                    case ACTION_ROTATE_BP -> be.rotateBlueprint();
                    case ACTION_OFFSET_X_MINUS -> be.adjustOffset(-1, 0, 0);
                    case ACTION_OFFSET_X_PLUS -> be.adjustOffset(1, 0, 0);
                    case ACTION_OFFSET_Y_MINUS -> be.adjustOffset(0, -1, 0);
                    case ACTION_OFFSET_Y_PLUS -> be.adjustOffset(0, 1, 0);
                    case ACTION_OFFSET_Z_MINUS -> be.adjustOffset(0, 0, -1);
                    case ACTION_OFFSET_Z_PLUS -> be.adjustOffset(0, 0, 1);
                    case ACTION_TOGGLE_BROADCAST -> be.toggleBroadcast();
                    default -> {}
                }
            }
        });
    }
}
