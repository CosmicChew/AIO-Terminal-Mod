package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.NuclearReactorBlockEntity;
import com.cosmicchew.terminalmod.block.entity.PowerBankBlockEntity;
import com.cosmicchew.terminalmod.block.entity.PowerBankPortBlockEntity;
import com.cosmicchew.terminalmod.block.entity.ReactorPortBlockEntity;
import com.cosmicchew.terminalmod.block.entity.ReactorSteamPortBlockEntity;
import com.cosmicchew.terminalmod.block.entity.SteamTurbineControllerBlockEntity;
import com.cosmicchew.terminalmod.block.entity.SteamTurbinePortBlockEntity;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.item.MekSuitUpgrade;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * C2S request sent by the AIO Mek Helmet Telemetry Visor when targeting a block
 * to fetch authoritative server-side Forge Energy and fluid storage values.
 */
public record RequestBlockTelemetryPayload(BlockPos pos, Direction face) implements CustomPacketPayload {
    public static final Type<RequestBlockTelemetryPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "request_block_telemetry"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RequestBlockTelemetryPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public RequestBlockTelemetryPayload decode(RegistryFriendlyByteBuf buf) {
                    BlockPos pos = buf.readBlockPos();
                    Direction face = Direction.from3DDataValue(buf.readVarInt());
                    return new RequestBlockTelemetryPayload(pos, face);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, RequestBlockTelemetryPayload value) {
                    buf.writeBlockPos(value.pos());
                    buf.writeVarInt((value.face() != null ? value.face() : Direction.UP).get3DDataValue());
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(RequestBlockTelemetryPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp)) return;
            if (!AioMekArmorItem.isUpgradeEnabledInSlot(sp, EquipmentSlot.HEAD, MekSuitUpgrade.TELEMETRY_VISOR)) {
                return;
            }
            if (!sp.getAbilities().instabuild && AioMekArmorItem.getTotalSuitEnergy(sp) <= 0) {
                return;
            }
            ServerLevel level = (ServerLevel) sp.level();
            BlockPos pos = payload.pos();
            if (!level.isLoaded(pos)) return;
            if (sp.distanceToSqr(Vec3.atCenterOf(pos)) > 36.0 * 36.0) return;

            BlockState state = level.getBlockState(pos);
            BlockEntity be = level.getBlockEntity(pos);
            if (be == null) return;

            boolean hasEnergy = false;
            long storedFe = 0L;
            long maxFe = 0L;
            String fluidLabel = "";

            if (be instanceof PowerBankBlockEntity bank) {
                hasEnergy = true;
                storedFe = bank.getStoredEnergyLong();
                maxFe = bank.getEffectiveCapacity();
            } else if (be instanceof PowerBankPortBlockEntity port) {
                PowerBankBlockEntity ctrl = port.getController();
                if (ctrl != null && ctrl.isFormed()) {
                    hasEnergy = true;
                    storedFe = ctrl.getStoredEnergyLong();
                    maxFe = ctrl.getEffectiveCapacity();
                }
            } else if (be instanceof SteamTurbinePortBlockEntity tPort) {
                SteamTurbineControllerBlockEntity ctrl = tPort.getController();
                if (ctrl != null && ctrl.isFormed()) {
                    hasEnergy = true;
                    storedFe = ctrl.getStoredEnergyLong();
                    maxFe = ctrl.getEnergyCapacity();
                    fluidLabel = String.format(Locale.US, "Steam: %,d mB | RPM: %,d", ctrl.getSteamAmount(), ctrl.getRpm());
                }
            } else if (be instanceof NuclearReactorBlockEntity reactor) {
                fluidLabel = String.format(Locale.US, "Steam: %,d / %,d mB | HW: %,d mB",
                        reactor.getSteamAmount(), reactor.getMaxSteamCapacity(), reactor.getCoolantAmount());
            } else if (be instanceof ReactorPortBlockEntity rPort) {
                NuclearReactorBlockEntity ctrl = rPort.getController();
                if (ctrl != null && ctrl.isMultiblockFormed()) {
                    fluidLabel = String.format(Locale.US, "Steam: %,d / %,d mB | HW: %,d mB",
                            ctrl.getSteamAmount(), ctrl.getMaxSteamCapacity(), ctrl.getCoolantAmount());
                }
            } else if (be instanceof ReactorSteamPortBlockEntity sPort) {
                NuclearReactorBlockEntity ctrl = sPort.getController();
                if (ctrl != null && ctrl.isMultiblockFormed()) {
                    fluidLabel = String.format(Locale.US, "Steam: %,d / %,d mB | HW: %,d mB",
                            ctrl.getSteamAmount(), ctrl.getMaxSteamCapacity(), ctrl.getCoolantAmount());
                }
            }

            if (!hasEnergy) {
                EnergyHandler eh = queryEnergyHandler(level, pos, state, be, payload.face());
                if (eh != null) {
                    hasEnergy = true;
                    storedFe = eh.getAmountAsLong();
                    maxFe = eh.getCapacityAsLong();
                }
            }

            if (fluidLabel.isEmpty()) {
                var fh = queryFluidHandler(level, pos, state, be, payload.face());
                if (fh != null && fh.size() > 0) {
                    long fAmt = fh.getAmountAsLong(0);
                    long fCap = fh.getCapacityAsLong(0, fh.getResource(0));
                    if (fCap > 0) {
                        fluidLabel = String.format(Locale.US, "Fluid: %,d / %,d mB", fAmt, fCap);
                    }
                }
            }

            PacketDistributor.sendToPlayer(sp, new SyncBlockTelemetryPayload(
                    pos, hasEnergy, storedFe, maxFe, fluidLabel
            ));
        });
    }

    @Nullable
    private static EnergyHandler queryEnergyHandler(
            ServerLevel level, BlockPos pos, BlockState state, BlockEntity be, @Nullable Direction face
    ) {
        if (face != null) {
            EnergyHandler eh = level.getCapability(Capabilities.Energy.BLOCK, pos, state, be, face);
            if (eh != null) return eh;
        }
        EnergyHandler internal = level.getCapability(Capabilities.Energy.BLOCK, pos, state, be, null);
        if (internal != null) return internal;
        for (Direction dir : Direction.values()) {
            EnergyHandler eh = level.getCapability(Capabilities.Energy.BLOCK, pos, state, be, dir);
            if (eh != null) return eh;
        }
        return null;
    }

    @Nullable
    private static net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.fluid.FluidResource> queryFluidHandler(
            ServerLevel level, BlockPos pos, BlockState state, BlockEntity be, @Nullable Direction face
    ) {
        if (face != null) {
            var fh = level.getCapability(Capabilities.Fluid.BLOCK, pos, state, be, face);
            if (fh != null) return fh;
        }
        var internal = level.getCapability(Capabilities.Fluid.BLOCK, pos, state, be, null);
        if (internal != null) return internal;
        for (Direction dir : Direction.values()) {
            var fh = level.getCapability(Capabilities.Fluid.BLOCK, pos, state, be, dir);
            if (fh != null) return fh;
        }
        return null;
    }
}
