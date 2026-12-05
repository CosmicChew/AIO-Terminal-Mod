package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * S2C payload sent exclusively to the player who triggered a Sonar Pulse.
 * Carries the pulse origin & radius (for the animated ground ripple), duration,
 * detected ore BlockPos list, and pulsed player entity targets (for caster-only X-ray highlights).
 */
public record SonarPulseResultPayload(
        double originX,
        double originY,
        double originZ,
        float radius,
        int durationTicks,
        List<BlockPos> orePositions,
        List<PulsedPlayerTarget> playerTargets
) implements CustomPacketPayload {

    public record PulsedPlayerTarget(int entityId, double x, double y, double z) {}

    /** Wired by ClientModEvents on Dist.CLIENT so dedicated servers never load client rendering classes. */
    public static Consumer<SonarPulseResultPayload> clientHandler = payload -> {};

    public static final Type<SonarPulseResultPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "sonar_pulse_result"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SonarPulseResultPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public SonarPulseResultPayload decode(RegistryFriendlyByteBuf buf) {
                    double ox = buf.readDouble();
                    double oy = buf.readDouble();
                    double oz = buf.readDouble();
                    float radius = buf.readFloat();
                    int duration = buf.readVarInt();

                    int oreCount = Math.max(0, Math.min(4096, buf.readVarInt()));
                    List<BlockPos> ores = new ArrayList<>(oreCount);
                    for (int i = 0; i < oreCount; i++) {
                        ores.add(buf.readBlockPos());
                    }

                    int playerCount = Math.max(0, Math.min(256, buf.readVarInt()));
                    List<PulsedPlayerTarget> players = new ArrayList<>(playerCount);
                    for (int i = 0; i < playerCount; i++) {
                        int id = buf.readVarInt();
                        double px = buf.readDouble();
                        double py = buf.readDouble();
                        double pz = buf.readDouble();
                        players.add(new PulsedPlayerTarget(id, px, py, pz));
                    }

                    return new SonarPulseResultPayload(ox, oy, oz, radius, duration, ores, players);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, SonarPulseResultPayload value) {
                    buf.writeDouble(value.originX);
                    buf.writeDouble(value.originY);
                    buf.writeDouble(value.originZ);
                    buf.writeFloat(value.radius);
                    buf.writeVarInt(value.durationTicks);

                    buf.writeVarInt(value.orePositions.size());
                    for (BlockPos pos : value.orePositions) {
                        buf.writeBlockPos(pos);
                    }

                    buf.writeVarInt(value.playerTargets.size());
                    for (PulsedPlayerTarget target : value.playerTargets) {
                        buf.writeVarInt(target.entityId());
                        buf.writeDouble(target.x());
                        buf.writeDouble(target.y());
                        buf.writeDouble(target.z());
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SonarPulseResultPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}
