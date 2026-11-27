package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.CableSideMode;
import com.cosmicchew.terminalmod.block.entity.UniversalCableBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record UniversalCableConfigPayload(BlockPos pos, int action, int value) implements CustomPacketPayload {
    public static final Type<UniversalCableConfigPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "universal_cable_config"));

    public static final StreamCodec<RegistryFriendlyByteBuf, UniversalCableConfigPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, UniversalCableConfigPayload::pos,
            ByteBufCodecs.VAR_INT, UniversalCableConfigPayload::action,
            ByteBufCodecs.VAR_INT, UniversalCableConfigPayload::value,
            UniversalCableConfigPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(UniversalCableConfigPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            Level level = player.level();
            if (player.distanceToSqr(Vec3.atCenterOf(payload.pos())) <= 64.0 && level.isLoaded(payload.pos())) {
                BlockEntity be = level.getBlockEntity(payload.pos());
                if (be instanceof UniversalCableBlockEntity cableBe) {
                    if (payload.action() >= 0 && payload.action() < 6) {
                        Direction dir = Direction.from3DDataValue(payload.action());
                        if (payload.value() >= 0 && payload.value() < CableSideMode.values().length) {
                            cableBe.setSideMode(dir, CableSideMode.values()[payload.value()]);
                        } else {
                            cableBe.cycleSideMode(dir, null);
                        }
                    } else if (payload.action() == 10) {
                        cableBe.setItemChannelEnabled(!cableBe.isItemChannelEnabled());
                    } else if (payload.action() == 11) {
                        cableBe.setFluidChannelEnabled(!cableBe.isFluidChannelEnabled());
                    } else if (payload.action() == 12) {
                        cableBe.setEnergyChannelEnabled(!cableBe.isEnergyChannelEnabled());
                    } else if (payload.action() == 13) {
                        cableBe.setBlacklist(!cableBe.isBlacklist());
                    } else if (payload.action() == 14) {
                        cableBe.setMatchNbt(!cableBe.isMatchNbt());
                    } else if (payload.action() == 15) {
                        cableBe.setMatchTag(!cableBe.isMatchTag());
                    } else if (payload.action() == 16) {
                        cableBe.setRoundRobin(!cableBe.isRoundRobin());
                    }
                    cableBe.setChanged();
                    BlockState state = level.getBlockState(payload.pos());
                    level.sendBlockUpdated(payload.pos(), state, state, 3);
                }
            }
        });
    }
}
