package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.AioSpaceElevatorControllerBlockEntity;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record AioSpaceElevatorActionPayload(BlockPos pos, int action) implements CustomPacketPayload {
    public static final int ACTION_LAUNCH_PHASE = 0;
    public static final int ACTION_MISSION_1 = 1;
    public static final int ACTION_MISSION_2 = 2;
    public static final int ACTION_MISSION_3 = 3;

    public static final Type<AioSpaceElevatorActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "space_elevator_launch"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AioSpaceElevatorActionPayload> STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC, AioSpaceElevatorActionPayload::pos,
                    net.minecraft.network.codec.ByteBufCodecs.VAR_INT, AioSpaceElevatorActionPayload::action,
                    AioSpaceElevatorActionPayload::new
            );

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(AioSpaceElevatorActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp) || !sp.isAlive()) return;
            if (!(sp.level() instanceof ServerLevel level)) return;
            if (!level.isLoaded(payload.pos())) return;
            if (sp.distanceToSqr(payload.pos().getX() + 0.5, payload.pos().getY() + 0.5, payload.pos().getZ() + 0.5) > 64.0) {
                return;
            }
            if (!NetworkSecurityHelper.canOpenDriveBay(level, payload.pos(), sp)) return;
            if (level.getBlockEntity(payload.pos()) instanceof AioSpaceElevatorControllerBlockEntity be) {
                if (payload.action() == ACTION_LAUNCH_PHASE) {
                    be.launchPhase();
                } else if (payload.action() >= 1 && payload.action() <= 3) {
                    be.launchMission(payload.action());
                }
            }
        });
    }
}
