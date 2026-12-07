package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.CableSideMode;
import com.cosmicchew.terminalmod.block.entity.UniversalCableBlockEntity;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record UniversalCableConfigPayload(BlockPos pos, int action, int value, int face) implements CustomPacketPayload {
    public static final Type<UniversalCableConfigPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "universal_cable_config"));

    public static final StreamCodec<RegistryFriendlyByteBuf, UniversalCableConfigPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, UniversalCableConfigPayload::pos,
            ByteBufCodecs.VAR_INT, UniversalCableConfigPayload::action,
            ByteBufCodecs.VAR_INT, UniversalCableConfigPayload::value,
            ByteBufCodecs.VAR_INT, UniversalCableConfigPayload::face,
            UniversalCableConfigPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(UniversalCableConfigPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp) || !sp.isAlive()) return;
            if (!(sp.level() instanceof ServerLevel level)) return;
            if (sp.distanceToSqr(Vec3.atCenterOf(payload.pos())) <= 64.0
                    && level.isLoaded(payload.pos())
                    && NetworkSecurityHelper.canOpenDriveBay(level, payload.pos(), sp)) {
                BlockEntity be = level.getBlockEntity(payload.pos());
                if (be instanceof UniversalCableBlockEntity cableBe) {
                    Direction targetFace = (payload.face() >= 0 && payload.face() < 6)
                            ? Direction.from3DDataValue(payload.face())
                            : Direction.NORTH;

                    if (payload.action() >= 0 && payload.action() < 6) {
                        Direction dir = Direction.from3DDataValue(payload.action());
                        if (payload.value() >= 0 && payload.value() < CableSideMode.values().length) {
                            cableBe.setSideMode(dir, CableSideMode.values()[payload.value()]);
                        } else {
                            cableBe.cycleSideMode(dir, null);
                        }
                    } else if (payload.action() == 10) {
                        cableBe.setItemChannelEnabled(targetFace, !cableBe.isItemChannelEnabled(targetFace));
                    } else if (payload.action() == 11) {
                        cableBe.setFluidChannelEnabled(targetFace, !cableBe.isFluidChannelEnabled(targetFace));
                    } else if (payload.action() == 12) {
                        cableBe.setEnergyChannelEnabled(targetFace, !cableBe.isEnergyChannelEnabled(targetFace));
                    } else if (payload.action() == 13) {
                        cableBe.setBlacklist(targetFace, !cableBe.isBlacklist(targetFace));
                    } else if (payload.action() == 14) {
                        cableBe.setMatchNbt(targetFace, !cableBe.isMatchNbt(targetFace));
                    } else if (payload.action() == 15) {
                        cableBe.setMatchTag(targetFace, !cableBe.isMatchTag(targetFace));
                    } else if (payload.action() == 16) {
                        cableBe.setRoundRobin(targetFace, !cableBe.isRoundRobin(targetFace));
                    }
                    cableBe.setChanged();
                    BlockState state = level.getBlockState(payload.pos());
                    level.sendBlockUpdated(payload.pos(), state, state, 3);
                }
            }
        });
    }
}
