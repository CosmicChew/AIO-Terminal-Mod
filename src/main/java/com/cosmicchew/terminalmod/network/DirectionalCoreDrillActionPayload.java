package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.DirectionalCoreDrillBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record DirectionalCoreDrillActionPayload(
        BlockPos pos,
        int action, // 0 = Toggle, 1 = Link Nearest Thumper, 2 = Adjust Target Offset (dx, dy, dz)
        int dx,
        int dy,
        int dz
) implements CustomPacketPayload {
    public static final int ACTION_TOGGLE = 0;
    public static final int ACTION_LINK_THUMPER = 1;
    public static final int ACTION_OFFSET = 2;

    public static final Type<DirectionalCoreDrillActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "directional_core_drill_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DirectionalCoreDrillActionPayload> STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC, DirectionalCoreDrillActionPayload::pos,
                    ByteBufCodecs.VAR_INT, DirectionalCoreDrillActionPayload::action,
                    ByteBufCodecs.VAR_INT, DirectionalCoreDrillActionPayload::dx,
                    ByteBufCodecs.VAR_INT, DirectionalCoreDrillActionPayload::dy,
                    ByteBufCodecs.VAR_INT, DirectionalCoreDrillActionPayload::dz,
                    DirectionalCoreDrillActionPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(DirectionalCoreDrillActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp)) return;
            if (sp.distanceToSqr(payload.pos().getX() + 0.5, payload.pos().getY() + 0.5, payload.pos().getZ() + 0.5) > 64.0) {
                return;
            }
            if (sp.level().getBlockEntity(payload.pos()) instanceof DirectionalCoreDrillBlockEntity be) {
                switch (payload.action()) {
                    case ACTION_TOGGLE -> be.setActive(!be.isActive());
                    case ACTION_LINK_THUMPER -> be.linkNearestThumper();
                    case ACTION_OFFSET -> be.adjustTargetOffset(payload.dx(), payload.dy(), payload.dz());
                    default -> {}
                }
            }
        });
    }
}
