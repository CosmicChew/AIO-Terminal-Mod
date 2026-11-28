package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.DriveBayBlockEntity;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record DriveBayPriorityPayload(BlockPos pos, int priority) implements CustomPacketPayload {
    public static final Type<DriveBayPriorityPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "drive_bay_priority"));

    public static final StreamCodec<FriendlyByteBuf, DriveBayPriorityPayload> STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC,
                    DriveBayPriorityPayload::pos,
                    ByteBufCodecs.VAR_INT,
                    DriveBayPriorityPayload::priority,
                    DriveBayPriorityPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DriveBayPriorityPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                if (player.level().isLoaded(payload.pos()) && player.level().getBlockEntity(payload.pos()) instanceof DriveBayBlockEntity bay) {
                    if (!NetworkSecurityHelper.canOpenDriveBay(player.level(), payload.pos(), player)) {
                        return;
                    }
                    if (player.distanceToSqr(payload.pos().getX() + 0.5, payload.pos().getY() + 0.5, payload.pos().getZ() + 0.5) <= 64.0) {
                        bay.setPriority(payload.priority());
                    }
                }
            }
        });
    }
}
