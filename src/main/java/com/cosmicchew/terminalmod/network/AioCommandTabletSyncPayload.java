package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Server -> Client sync payload for the unified AIO Drone & Mek Command Tablet GUI.
 */
public record AioCommandTabletSyncPayload(
        List<UnitEntry> units,
        int mekDeployed,
        int mekMax,
        int droneDeployed,
        int droneMax,
        int robotDeployed,
        int robotMax
) implements CustomPacketPayload {
    public static final int UNIT_MEK = 0;
    public static final int UNIT_DRONE = 1;
    public static final int UNIT_ROBOT = 2;

    public record UnitEntry(
            int unitType,
            int entityId,
            String name,
            float hp,
            float maxHp,
            int energy,
            int maxEnergy,
            int modeOrStatus,
            BlockPos pos,
            int monitoredBlocks
    ) {}

    public static Consumer<AioCommandTabletSyncPayload> clientHandler = p -> {};

    public static final Type<AioCommandTabletSyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "aio_command_tablet_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AioCommandTabletSyncPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public AioCommandTabletSyncPayload decode(RegistryFriendlyByteBuf buf) {
            int count = Math.min(32, Math.max(0, ByteBufCodecs.VAR_INT.decode(buf)));
            List<UnitEntry> list = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                list.add(new UnitEntry(
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.STRING_UTF8.decode(buf),
                        buf.readFloat(),
                        buf.readFloat(),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf),
                        BlockPos.STREAM_CODEC.decode(buf),
                        ByteBufCodecs.VAR_INT.decode(buf)
                ));
            }
            int mekDeployed = ByteBufCodecs.VAR_INT.decode(buf);
            int mekMax = ByteBufCodecs.VAR_INT.decode(buf);
            int droneDeployed = ByteBufCodecs.VAR_INT.decode(buf);
            int droneMax = ByteBufCodecs.VAR_INT.decode(buf);
            int robotDeployed = ByteBufCodecs.VAR_INT.decode(buf);
            int robotMax = ByteBufCodecs.VAR_INT.decode(buf);
            return new AioCommandTabletSyncPayload(list, mekDeployed, mekMax, droneDeployed, droneMax, robotDeployed, robotMax);
        }

        @Override
        public void encode(RegistryFriendlyByteBuf buf, AioCommandTabletSyncPayload val) {
            int count = Math.min(32, val.units().size());
            ByteBufCodecs.VAR_INT.encode(buf, count);
            for (int i = 0; i < count; i++) {
                UnitEntry u = val.units().get(i);
                ByteBufCodecs.VAR_INT.encode(buf, u.unitType());
                ByteBufCodecs.VAR_INT.encode(buf, u.entityId());
                ByteBufCodecs.STRING_UTF8.encode(buf, u.name());
                buf.writeFloat(u.hp());
                buf.writeFloat(u.maxHp());
                ByteBufCodecs.VAR_INT.encode(buf, u.energy());
                ByteBufCodecs.VAR_INT.encode(buf, u.maxEnergy());
                ByteBufCodecs.VAR_INT.encode(buf, u.modeOrStatus());
                BlockPos.STREAM_CODEC.encode(buf, u.pos());
                ByteBufCodecs.VAR_INT.encode(buf, u.monitoredBlocks());
            }
            ByteBufCodecs.VAR_INT.encode(buf, val.mekDeployed());
            ByteBufCodecs.VAR_INT.encode(buf, val.mekMax());
            ByteBufCodecs.VAR_INT.encode(buf, val.droneDeployed());
            ByteBufCodecs.VAR_INT.encode(buf, val.droneMax());
            ByteBufCodecs.VAR_INT.encode(buf, val.robotDeployed());
            ByteBufCodecs.VAR_INT.encode(buf, val.robotMax());
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(AioCommandTabletSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> clientHandler.accept(payload));
    }
}
