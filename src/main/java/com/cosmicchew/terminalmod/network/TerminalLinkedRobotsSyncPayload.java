package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * S2C payload syncing all AIO Constructor Robots linked to the currently open AIO Terminal.
 */
public record TerminalLinkedRobotsSyncPayload(
        int containerId,
        List<RobotEntry> robots
) implements CustomPacketPayload {

    public record RobotEntry(
            int entityId,
            String name,
            int status,
            int energy,
            int maxEnergy,
            BlockPos pos,
            List<ItemStack> cargo
    ) {
        public static final StreamCodec<RegistryFriendlyByteBuf, RobotEntry> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public RobotEntry decode(RegistryFriendlyByteBuf buf) {
                int entityId = buf.readVarInt();
                String name = buf.readUtf(64);
                int status = buf.readVarInt();
                int energy = buf.readVarInt();
                int maxEnergy = buf.readVarInt();
                BlockPos pos = buf.readBlockPos();
                int cargoSize = Math.min(buf.readVarInt(), 18);
                List<ItemStack> cargo = new ArrayList<>(cargoSize);
                for (int i = 0; i < cargoSize; i++) {
                    cargo.add(ItemStack.OPTIONAL_STREAM_CODEC.decode(buf));
                }
                return new RobotEntry(entityId, name, status, energy, maxEnergy, pos, cargo);
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buf, RobotEntry value) {
                buf.writeVarInt(value.entityId());
                buf.writeUtf(value.name(), 64);
                buf.writeVarInt(value.status());
                buf.writeVarInt(value.energy());
                buf.writeVarInt(value.maxEnergy());
                buf.writeBlockPos(value.pos());
                buf.writeVarInt(value.cargo().size());
                for (ItemStack s : value.cargo()) {
                    ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, s);
                }
            }
        };
    }

    public static Consumer<TerminalLinkedRobotsSyncPayload> clientHandler = p -> {};

    public static final Type<TerminalLinkedRobotsSyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "terminal_linked_robots_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalLinkedRobotsSyncPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public TerminalLinkedRobotsSyncPayload decode(RegistryFriendlyByteBuf buf) {
            int containerId = buf.readVarInt();
            int count = Math.min(buf.readVarInt(), 64);
            List<RobotEntry> robots = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                robots.add(RobotEntry.STREAM_CODEC.decode(buf));
            }
            return new TerminalLinkedRobotsSyncPayload(containerId, robots);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, TerminalLinkedRobotsSyncPayload value) {
            buf.writeVarInt(value.containerId());
            buf.writeVarInt(value.robots().size());
            for (RobotEntry r : value.robots()) {
                RobotEntry.STREAM_CODEC.encode(buf, r);
            }
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalLinkedRobotsSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}
