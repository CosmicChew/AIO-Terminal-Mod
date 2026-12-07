package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.SeismicThumperBlockEntity;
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

public record SeismicThumperActionPayload(
        BlockPos pos,
        int action, // 0 = Toggle Scan, 1 = Select Vein, 2 = Request Sync
        int arg
) implements CustomPacketPayload {
    public static final int ACTION_TOGGLE = 0;
    public static final int ACTION_SELECT_VEIN = 1;
    public static final int ACTION_SYNC = 2;

    public static final Type<SeismicThumperActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "seismic_thumper_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SeismicThumperActionPayload> STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC, SeismicThumperActionPayload::pos,
                    ByteBufCodecs.VAR_INT, SeismicThumperActionPayload::action,
                    ByteBufCodecs.VAR_INT, SeismicThumperActionPayload::arg,
                    SeismicThumperActionPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SeismicThumperActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp) || !sp.isAlive()) return;
            if (!(sp.level() instanceof ServerLevel level)) return;
            if (!level.isLoaded(payload.pos())) return;
            if (sp.distanceToSqr(payload.pos().getX() + 0.5, payload.pos().getY() + 0.5, payload.pos().getZ() + 0.5) > 64.0) {
                return;
            }
            if (!NetworkSecurityHelper.canOpenDriveBay(level, payload.pos(), sp)) return;
            if (level.getBlockEntity(payload.pos()) instanceof SeismicThumperBlockEntity be) {
                switch (payload.action()) {
                    case ACTION_TOGGLE -> be.setActive(!be.isActive());
                    case ACTION_SELECT_VEIN -> be.setSelectedVeinIndex(payload.arg());
                    default -> {}
                }
                be.sendSyncToPlayer(sp);
            }
        });
    }
}
