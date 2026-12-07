package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.FluidPipeBlockEntity;
import com.cosmicchew.terminalmod.block.entity.ItemPipeBlockEntity;
import com.cosmicchew.terminalmod.block.entity.PipeMode;
import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PipeConfigPayload(
        BlockPos pos,
        int mode,
        boolean blacklist,
        int transferAmount,
        String filterFluid,
        boolean matchNbt,
        boolean matchTag,
        boolean roundRobin,
        int face
) implements CustomPacketPayload {
    public static final Type<PipeConfigPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "pipe_config"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PipeConfigPayload> STREAM_CODEC = StreamCodec.of(
            (buf, p) -> {
                BlockPos.STREAM_CODEC.encode(buf, p.pos());
                ByteBufCodecs.VAR_INT.encode(buf, p.mode());
                ByteBufCodecs.BOOL.encode(buf, p.blacklist());
                ByteBufCodecs.VAR_INT.encode(buf, p.transferAmount());
                ByteBufCodecs.STRING_UTF8.encode(buf, p.filterFluid());
                ByteBufCodecs.BOOL.encode(buf, p.matchNbt());
                ByteBufCodecs.BOOL.encode(buf, p.matchTag());
                ByteBufCodecs.BOOL.encode(buf, p.roundRobin());
                ByteBufCodecs.VAR_INT.encode(buf, p.face());
            },
            buf -> new PipeConfigPayload(
                    BlockPos.STREAM_CODEC.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf)
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PipeConfigPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp) || !sp.isAlive()) return;
            if (!(sp.level() instanceof ServerLevel level)) return;
            if (sp.distanceToSqr(Vec3.atCenterOf(payload.pos())) <= 64.0
                    && level.isLoaded(payload.pos())
                    && NetworkSecurityHelper.canOpenDriveBay(level, payload.pos(), sp)) {
                BlockEntity be = level.getBlockEntity(payload.pos());
                if (be instanceof ItemPipeBlockEntity itemPipe) {
                    Direction targetFace = (payload.face() >= 0 && payload.face() < 6)
                            ? Direction.from3DDataValue(payload.face())
                            : Direction.NORTH;
                    itemPipe.setMode(targetFace, PipeMode.fromOrdinal(payload.mode()));
                    itemPipe.setBlacklist(targetFace, payload.blacklist());
                    int clampedAmount = Math.max(1, Math.min(ServerConfig.getItemPipeTransferRate(), payload.transferAmount()));
                    itemPipe.setTransferAmount(targetFace, clampedAmount);
                    itemPipe.setMatchNbt(targetFace, payload.matchNbt());
                    itemPipe.setMatchTag(targetFace, payload.matchTag());
                    itemPipe.setRoundRobin(targetFace, payload.roundRobin());
                    itemPipe.setChanged();
                    BlockState state = level.getBlockState(payload.pos());
                    level.sendBlockUpdated(payload.pos(), state, state, 3);
                } else if (be instanceof FluidPipeBlockEntity fluidPipe) {
                    Direction targetFace = (payload.face() >= 0 && payload.face() < 6)
                            ? Direction.from3DDataValue(payload.face())
                            : Direction.NORTH;
                    fluidPipe.setMode(targetFace, PipeMode.fromOrdinal(payload.mode()));
                    int clampedAmount = Math.max(100, Math.min(ServerConfig.getFluidPipeTransferRate(), payload.transferAmount()));
                    fluidPipe.setTransferAmount(targetFace, clampedAmount);
                    fluidPipe.setRoundRobin(targetFace, payload.roundRobin());
                    if (!payload.filterFluid().isEmpty()) {
                        Identifier fluidId = Identifier.tryParse(payload.filterFluid());
                        if (fluidId != null) {
                            fluidPipe.setFilterFluid(targetFace, BuiltInRegistries.FLUID.get(fluidId)
                                    .map(net.minecraft.core.Holder::value)
                                    .orElse(Fluids.EMPTY));
                        } else {
                            fluidPipe.setFilterFluid(targetFace, Fluids.EMPTY);
                        }
                    } else {
                        fluidPipe.setFilterFluid(targetFace, Fluids.EMPTY);
                    }
                    fluidPipe.setChanged();
                    BlockState state = level.getBlockState(payload.pos());
                    level.sendBlockUpdated(payload.pos(), state, state, 3);
                }
            }
        });
    }
}
