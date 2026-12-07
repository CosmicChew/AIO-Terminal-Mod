package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.MassDriverLauncherBlockEntity;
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

public record MassDriverLauncherActionPayload(BlockPos pos, int action) implements CustomPacketPayload {
    public static final int ACTION_LAUNCH = 0;
    public static final int ACTION_CYCLE_MODE = 1;

    public static final Type<MassDriverLauncherActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "mass_driver_launcher_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MassDriverLauncherActionPayload> STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC, MassDriverLauncherActionPayload::pos,
                    ByteBufCodecs.VAR_INT, MassDriverLauncherActionPayload::action,
                    MassDriverLauncherActionPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(MassDriverLauncherActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp) || !sp.isAlive()) return;
            if (!(sp.level() instanceof ServerLevel level)) return;
            if (!level.isLoaded(payload.pos())) return;
            if (sp.distanceToSqr(payload.pos().getX() + 0.5, payload.pos().getY() + 0.5, payload.pos().getZ() + 0.5) > 64.0) {
                return;
            }
            if (!NetworkSecurityHelper.canOpenDriveBay(level, payload.pos(), sp)) return;
            if (level.getBlockEntity(payload.pos()) instanceof MassDriverLauncherBlockEntity be) {
                if (payload.action() == ACTION_LAUNCH) {
                    be.launchPod();
                } else if (payload.action() == ACTION_CYCLE_MODE) {
                    be.cycleAutoLaunchMode();
                }
            }
        });
    }
}
