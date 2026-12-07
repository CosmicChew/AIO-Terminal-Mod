package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.item.ConstructorRobotData;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * S2C payload syncing the live Task List and Item List manifest to {@code ConstructorRobotScreen}.
 */
public record ConstructorRobotSyncPayload(
        int entityId,
        int energy,
        int maxEnergy,
        int cellTierIndex,
        int status,
        boolean running,
        int stepIdx,
        int stepTotal,
        Optional<BlockPos> terminalPos,
        boolean terminalAutocraftReady,
        String missingItemName,
        List<ConstructorRobotData.RobotBuildTask> tasks,
        List<ManifestEntry> manifest
) implements CustomPacketPayload {

    public record ManifestEntry(ItemStack stack, int required, int inCargo, int inTerminal, boolean craftable) {
        public static final StreamCodec<RegistryFriendlyByteBuf, ManifestEntry> STREAM_CODEC = StreamCodec.composite(
                ItemStack.OPTIONAL_STREAM_CODEC, ManifestEntry::stack,
                ByteBufCodecs.VAR_INT, ManifestEntry::required,
                ByteBufCodecs.VAR_INT, ManifestEntry::inCargo,
                ByteBufCodecs.VAR_INT, ManifestEntry::inTerminal,
                ByteBufCodecs.BOOL, ManifestEntry::craftable,
                ManifestEntry::new
        );
    }

    public static Consumer<ConstructorRobotSyncPayload> clientHandler = p -> {};

    public static final Type<ConstructorRobotSyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "constructor_robot_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ConstructorRobotSyncPayload> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public ConstructorRobotSyncPayload decode(RegistryFriendlyByteBuf buf) {
                    int entityId = buf.readVarInt();
                    int energy = buf.readVarInt();
                    int maxEnergy = buf.readVarInt();
                    int cellTierIndex = buf.readVarInt();
                    int status = buf.readVarInt();
                    boolean running = buf.readBoolean();
                    int stepIdx = buf.readVarInt();
                    int stepTotal = buf.readVarInt();
                    Optional<BlockPos> termPos = buf.readBoolean() ? Optional.of(buf.readBlockPos()) : Optional.empty();
                    boolean autocraftReady = buf.readBoolean();
                    String missingItemName = buf.readUtf(128);
                    int taskCount = Math.min(buf.readVarInt(), 64);
                    List<ConstructorRobotData.RobotBuildTask> tasks = new ArrayList<>(taskCount);
                    for (int i = 0; i < taskCount; i++) {
                        tasks.add(ConstructorRobotData.RobotBuildTask.STREAM_CODEC.decode(buf));
                    }
                    int manCount = Math.min(buf.readVarInt(), 128);
                    List<ManifestEntry> manifest = new ArrayList<>(manCount);
                    for (int i = 0; i < manCount; i++) {
                        manifest.add(ManifestEntry.STREAM_CODEC.decode(buf));
                    }
                    return new ConstructorRobotSyncPayload(entityId, energy, maxEnergy, cellTierIndex, status, running, stepIdx, stepTotal, termPos, autocraftReady, missingItemName, tasks, manifest);
                }

                @Override
                public void encode(RegistryFriendlyByteBuf buf, ConstructorRobotSyncPayload value) {
                    buf.writeVarInt(value.entityId());
                    buf.writeVarInt(value.energy());
                    buf.writeVarInt(value.maxEnergy());
                    buf.writeVarInt(value.cellTierIndex());
                    buf.writeVarInt(value.status());
                    buf.writeBoolean(value.running());
                    buf.writeVarInt(value.stepIdx());
                    buf.writeVarInt(value.stepTotal());
                    buf.writeBoolean(value.terminalPos().isPresent());
                    value.terminalPos().ifPresent(buf::writeBlockPos);
                    buf.writeBoolean(value.terminalAutocraftReady());
                    buf.writeUtf(value.missingItemName() != null ? value.missingItemName() : "", 128);
                    buf.writeVarInt(value.tasks().size());
                    for (var t : value.tasks()) {
                        ConstructorRobotData.RobotBuildTask.STREAM_CODEC.encode(buf, t);
                    }
                    buf.writeVarInt(value.manifest().size());
                    for (var m : value.manifest()) {
                        ManifestEntry.STREAM_CODEC.encode(buf, m);
                    }
                }
            };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ConstructorRobotSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}
