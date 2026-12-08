package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.cosmicchew.terminalmod.entity.MekFollowerEntity;
import com.cosmicchew.terminalmod.item.MekFollowerCommandMode;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Client -> Server action payload for the unified AIO Drone & Mek Command Tablet GUI.
 */
public record AioCommandTabletActionPayload(int action, int entityId) implements CustomPacketPayload {
    public static final int ACTION_REFRESH = 0;
    public static final int ACTION_CYCLE_MODE = 1;
    public static final int ACTION_RECALL_CHARGE = 2;
    public static final int ACTION_PING = 3;
    public static final int ACTION_RECORD_SNAPSHOT = 4;
    public static final int ACTION_TOGGLE_WIREFRAME = 5;
    public static final int ACTION_TOGGLE_GHOST_PREVIEW = 6;
    public static final int ACTION_RECALL_ALL = 7;
    public static final int ACTION_RECALL_SECURITY_DRONES = 8;
    public static final int ACTION_RECALL_MEK_FOLLOWERS = 9;
    public static final int ACTION_RECALL_CONSTRUCTOR_ROBOTS = 10;

    public static final Type<AioCommandTabletActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "aio_command_tablet_action"));

    public static final StreamCodec<FriendlyByteBuf, AioCommandTabletActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, AioCommandTabletActionPayload::action,
            ByteBufCodecs.VAR_INT, AioCommandTabletActionPayload::entityId,
            AioCommandTabletActionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(AioCommandTabletActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp) || !sp.isAlive() || !(sp.level() instanceof ServerLevel level)) return;

            switch (payload.action()) {
                case ACTION_RECALL_ALL -> {
                    com.cosmicchew.terminalmod.entity.DeployedUnitTracker.recallUnits(sp, true, true, true);
                    sendSync(sp, level);
                    return;
                }
                case ACTION_RECALL_SECURITY_DRONES -> {
                    com.cosmicchew.terminalmod.entity.DeployedUnitTracker.recallUnits(sp, false, true, false);
                    sendSync(sp, level);
                    return;
                }
                case ACTION_RECALL_MEK_FOLLOWERS -> {
                    com.cosmicchew.terminalmod.entity.DeployedUnitTracker.recallUnits(sp, true, false, false);
                    sendSync(sp, level);
                    return;
                }
                case ACTION_RECALL_CONSTRUCTOR_ROBOTS -> {
                    com.cosmicchew.terminalmod.entity.DeployedUnitTracker.recallUnits(sp, false, false, true);
                    sendSync(sp, level);
                    return;
                }
            }

            Entity target = payload.entityId() > 0 ? level.getEntity(payload.entityId()) : null;

            if (target != null && target.isAlive() && target.level() == level && isOwnedBy(target, sp.getUUID())) {
                switch (payload.action()) {
                    case ACTION_CYCLE_MODE -> {
                        if (target instanceof MekFollowerEntity f) {
                            f.setCommandMode(f.getCommandMode().next());
                        } else if (target instanceof AioSecurityDroneEntity d) {
                            d.cycleMode();
                        }
                    }
                    case ACTION_RECALL_CHARGE -> {
                        if (target instanceof MekFollowerEntity f) {
                            f.setCommandMode(MekFollowerCommandMode.CHARGE);
                        } else if (target instanceof AioSecurityDroneEntity d) {
                            d.setFlightMode(AioSecurityDroneEntity.FLIGHT_RETURN);
                        } else if (target instanceof AioConstructorRobotEntity r) {
                            r.returnToChargePad(level);
                        }
                    }
                    case ACTION_PING -> {
                        var pt = new SonarPulseResultPayload.PulsedPlayerTarget(target.getId(), target.getX(), target.getY(), target.getZ());
                        PacketDistributor.sendToPlayer(sp, new SonarPulseResultPayload(
                                target.getX(), target.getY() + 1.0, target.getZ(), 12.0F, 200, List.of(), List.of(pt)));
                    }
                    case ACTION_RECORD_SNAPSHOT -> {
                        if (target instanceof AioSecurityDroneEntity d) {
                            int count = d.recordBaseSnapshot(level);
                            sp.sendOverlayMessage(net.minecraft.network.chat.Component.literal(
                                    "Recorded Base Snapshot: MONITORING " + count + " BLOCKS")
                                    .withStyle(net.minecraft.ChatFormatting.GREEN));
                        }
                    }
                    case ACTION_TOGGLE_WIREFRAME -> {
                        if (target instanceof AioSecurityDroneEntity d) {
                            d.toggleZoneWireframe();
                        }
                    }
                    case ACTION_TOGGLE_GHOST_PREVIEW -> {
                        if (target instanceof AioSecurityDroneEntity d) {
                            d.toggleGhostPreview();
                        }
                    }
                }
            }

            sendSync(sp, level);
        });
    }

    private static boolean isOwnedBy(Entity e, UUID ownerUuid) {
        if (e instanceof MekFollowerEntity f) return ownerUuid.equals(f.getOwnerUUID());
        if (e instanceof AioSecurityDroneEntity d) return ownerUuid.equals(d.getOwnerUUID());
        if (e instanceof AioConstructorRobotEntity r) return ownerUuid.equals(r.getOwnerUUID());
        return false;
    }

    public static void sendSync(ServerPlayer sp, ServerLevel level) {
        UUID uuid = sp.getUUID();
        List<AioCommandTabletSyncPayload.UnitEntry> units = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (!e.isAlive()) continue;
            if (e instanceof MekFollowerEntity f && uuid.equals(f.getOwnerUUID())) {
                units.add(new AioCommandTabletSyncPayload.UnitEntry(
                        AioCommandTabletSyncPayload.UNIT_MEK, f.getId(), f.getDisplayName().getString(),
                        f.getHealth(), f.getMaxHealth(), f.getEnergy(), f.getMaxEnergy(),
                        f.getCommandMode().getIndex(), f.blockPosition(), 0));
            } else if (e instanceof AioSecurityDroneEntity d && uuid.equals(d.getOwnerUUID())) {
                units.add(new AioCommandTabletSyncPayload.UnitEntry(
                        AioCommandTabletSyncPayload.UNIT_DRONE, d.getId(), d.getDisplayName().getString(),
                        d.getHealth(), d.getMaxHealth(), d.getEnergy(), d.getMaxEnergy(),
                        d.getMode(), d.blockPosition(), d.getMonitoredBlockCount()));
            } else if (e instanceof AioConstructorRobotEntity r && uuid.equals(r.getOwnerUUID())) {
                units.add(new AioCommandTabletSyncPayload.UnitEntry(
                        AioCommandTabletSyncPayload.UNIT_ROBOT, r.getId(), r.getDisplayName().getString(),
                        r.getHealth(), r.getMaxHealth(), r.getEnergy(), r.getMaxEnergy(),
                        r.getStatus(), r.blockPosition(), 0));
            }
        }
        int mekDeployed = com.cosmicchew.terminalmod.entity.DeployedUnitTracker.countMekFollowers(level, uuid);
        int mekMax = com.cosmicchew.terminalmod.entity.DeployedUnitTracker.getMekFollowerCap();
        int droneDeployed = com.cosmicchew.terminalmod.entity.DeployedUnitTracker.countSecurityDrones(level, uuid);
        int droneMax = com.cosmicchew.terminalmod.entity.DeployedUnitTracker.getSecurityDroneCap();
        int robotDeployed = com.cosmicchew.terminalmod.entity.DeployedUnitTracker.countConstructorRobots(level, uuid);
        int robotMax = com.cosmicchew.terminalmod.entity.DeployedUnitTracker.getConstructorRobotCap();
        PacketDistributor.sendToPlayer(sp, new AioCommandTabletSyncPayload(
                units, mekDeployed, mekMax, droneDeployed, droneMax, robotDeployed, robotMax));
    }
}
