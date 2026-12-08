package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.function.Consumer;

/**
 * Server -> Client sync payload carrying the player's authoritative deployed/max
 * counts for AIO Mek Followers and AIO Security & Repair Drones.
 */
public record DeployedUnitCountSyncPayload(
        int mekDeployed,
        int mekMax,
        int droneDeployed,
        int droneMax,
        int robotDeployed,
        int robotMax
) implements CustomPacketPayload {

    public static Consumer<DeployedUnitCountSyncPayload> clientHandler = p -> {};

    public static final Type<DeployedUnitCountSyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "deployed_unit_count_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DeployedUnitCountSyncPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, DeployedUnitCountSyncPayload::mekDeployed,
                    ByteBufCodecs.VAR_INT, DeployedUnitCountSyncPayload::mekMax,
                    ByteBufCodecs.VAR_INT, DeployedUnitCountSyncPayload::droneDeployed,
                    ByteBufCodecs.VAR_INT, DeployedUnitCountSyncPayload::droneMax,
                    ByteBufCodecs.VAR_INT, DeployedUnitCountSyncPayload::robotDeployed,
                    ByteBufCodecs.VAR_INT, DeployedUnitCountSyncPayload::robotMax,
                    DeployedUnitCountSyncPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DeployedUnitCountSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}
