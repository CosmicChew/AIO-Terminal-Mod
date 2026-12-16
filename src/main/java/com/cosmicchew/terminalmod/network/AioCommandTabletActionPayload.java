package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.cosmicchew.terminalmod.entity.MekFollowerEntity;
import com.cosmicchew.terminalmod.item.MekFollowerCommandMode;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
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
public record AioCommandTabletActionPayload(int action, int entityId, UUID entityUuid) implements CustomPacketPayload {
    public static final UUID ZERO_UUID = new UUID(0L, 0L);

    public AioCommandTabletActionPayload(int action, int entityId) {
        this(action, entityId, ZERO_UUID);
    }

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
            UUIDUtil.STREAM_CODEC, p -> p.entityUuid() != null ? p.entityUuid() : ZERO_UUID,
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

            Entity target = resolveTargetEntity(sp, level, payload.entityId(), payload.entityUuid());

            if (target != null && target.isAlive() && target.level() instanceof ServerLevel targetLevel && isOwnedBy(target, sp)) {
                switch (payload.action()) {
                    case ACTION_CYCLE_MODE -> {
                        String newModeLabel = null;
                        if (target instanceof MekFollowerEntity f) {
                            if (!f.hasCompletedMindChip()) {
                                f.setCommandMode(MekFollowerCommandMode.HOLD);
                                sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.mek_follower.requires_full_chip")
                                        .withStyle(ChatFormatting.RED));
                            } else {
                                MekFollowerCommandMode nextMode = f.getCommandMode().next();
                                f.setCommandMode(nextMode);
                                newModeLabel = nextMode.getLabel();
                            }
                        } else if (target instanceof AioSecurityDroneEntity d) {
                            if (d.getFlightMode() == AioSecurityDroneEntity.FLIGHT_RETURN) {
                                d.setFlightMode(AioSecurityDroneEntity.FLIGHT_PATROL);
                            }
                            d.cycleMode();
                            newModeLabel = switch (d.getMode()) {
                                case AioSecurityDroneEntity.MODE_SENTRY_ONLY -> "Sentry Only";
                                case AioSecurityDroneEntity.MODE_REPAIR_ONLY -> "Repair Only";
                                default -> "Sentry & Repair";
                            };
                        } else if (target instanceof AioConstructorRobotEntity r) {
                            r.cycleCommandMode(targetLevel);
                            newModeLabel = switch (r.getCommandModeIndex()) {
                                case 1 -> "Active / Build";
                                case 2 -> "Return to Pad";
                                default -> "Standby";
                            };
                        }
                        if (newModeLabel != null) {
                            sp.sendOverlayMessage(Component.translatable(
                                    "message.aioterminalmod.command_tablet.mode_changed",
                                    target.getDisplayName().getString(),
                                    newModeLabel
                            ).withStyle(ChatFormatting.AQUA));
                        }
                    }
                    case ACTION_RECALL_CHARGE -> {
                        String unitName = target.getDisplayName().getString();
                        if (target instanceof MekFollowerEntity f) {
                            if (!f.hasCompletedMindChip()) {
                                f.setCommandMode(MekFollowerCommandMode.HOLD);
                                sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.mek_follower.requires_full_chip")
                                        .withStyle(ChatFormatting.RED));
                            } else {
                                f.setCommandMode(MekFollowerCommandMode.CHARGE);
                                sp.sendOverlayMessage(Component.translatable(
                                        "message.aioterminalmod.command_tablet.returning_to_pad", unitName)
                                        .withStyle(ChatFormatting.AQUA));
                            }
                        } else if (target instanceof AioSecurityDroneEntity d) {
                            if (d.returnToChargePadCommand(targetLevel)) {
                                sp.sendOverlayMessage(Component.translatable(
                                        "message.aioterminalmod.command_tablet.returning_to_pad", unitName)
                                        .withStyle(ChatFormatting.AQUA));
                            } else {
                                sp.sendOverlayMessage(Component.translatable(
                                        "message.aioterminalmod.command_tablet.no_charge_pad", unitName)
                                        .withStyle(ChatFormatting.RED));
                            }
                        } else if (target instanceof AioConstructorRobotEntity r) {
                            if (r.tryReturnToChargePad(targetLevel)) {
                                sp.sendOverlayMessage(Component.translatable(
                                        "message.aioterminalmod.command_tablet.returning_to_pad", unitName)
                                        .withStyle(ChatFormatting.AQUA));
                            } else {
                                sp.sendOverlayMessage(Component.translatable(
                                        "message.aioterminalmod.command_tablet.no_charge_pad", unitName)
                                        .withStyle(ChatFormatting.RED));
                            }
                        }
                    }
                    case ACTION_PING -> {
                        var pt = new SonarPulseResultPayload.PulsedPlayerTarget(target.getId(), target.getX(), target.getY(), target.getZ());
                        PacketDistributor.sendToPlayer(sp, new SonarPulseResultPayload(
                                target.getX(), target.getY() + 1.0, target.getZ(), 12.0F, 200, List.of(), List.of(pt)));
                        sp.sendOverlayMessage(Component.translatable(
                                "message.aioterminalmod.command_tablet.pinged",
                                target.getDisplayName().getString(),
                                target.blockPosition().getX(),
                                target.blockPosition().getY(),
                                target.blockPosition().getZ(),
                                targetLevel.dimension().identifier().getPath()
                        ).withStyle(ChatFormatting.AQUA));
                    }
                    case ACTION_RECORD_SNAPSHOT -> {
                        if (target instanceof AioSecurityDroneEntity d) {
                            int count = d.recordBaseSnapshot(targetLevel);
                            sp.sendOverlayMessage(Component.literal(
                                    "Recorded Base Snapshot: MONITORING " + count + " BLOCKS")
                                    .withStyle(ChatFormatting.GREEN));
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

    private static Entity resolveTargetEntity(ServerPlayer sp, ServerLevel currentLevel, int entityId, UUID entityUuid) {
        if (entityId > 0) {
            Entity local = currentLevel.getEntity(entityId);
            if (local != null) return local;
        }
        MinecraftServer server = currentLevel.getServer();
        if (server != null && entityUuid != null && !ZERO_UUID.equals(entityUuid)) {
            for (ServerLevel sl : server.getAllLevels()) {
                Entity found = sl.getEntity(entityUuid);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static boolean isOwnedBy(Entity e, ServerPlayer sp) {
        UUID ownerUuid = sp.getUUID();
        if (NetworkSecurityHelper.isOp(sp)) return true;
        if (e instanceof MekFollowerEntity f) return ownerUuid.equals(f.getOwnerUUID());
        if (e instanceof AioSecurityDroneEntity d) return ownerUuid.equals(d.getOwnerUUID()) || d.canAccess(sp);
        if (e instanceof AioConstructorRobotEntity r) return ownerUuid.equals(r.getOwnerUUID());
        return false;
    }

    public static void sendSync(ServerPlayer sp, ServerLevel level) {
        UUID uuid = sp.getUUID();
        String ownerName = sp.getDisplayName().getString();
        String dimName = level.dimension().identifier().getPath();
        List<AioCommandTabletSyncPayload.UnitEntry> units = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (!e.isAlive()) continue;
            if (e instanceof MekFollowerEntity f && uuid.equals(f.getOwnerUUID())) {
                units.add(new AioCommandTabletSyncPayload.UnitEntry(
                        AioCommandTabletSyncPayload.UNIT_MEK, f.getId(), f.getUUID(), f.getDisplayName().getString(),
                        ownerName, dimName, f.getHealth(), f.getMaxHealth(), f.getEnergy(), f.getMaxEnergy(),
                        f.getCommandMode().getIndex(), f.blockPosition(), 0));
            } else if (e instanceof AioSecurityDroneEntity d && uuid.equals(d.getOwnerUUID())) {
                int droneMode = d.getMode();
                if (d.getStatus() == AioSecurityDroneEntity.STATUS_CHARGING) {
                    droneMode = d.getEnergy() >= d.getMaxEnergy() ? 4 : 3;
                } else if (d.getFlightMode() == AioSecurityDroneEntity.FLIGHT_RETURN
                        || d.getStatus() == AioSecurityDroneEntity.STATUS_LOW_BATTERY) {
                    droneMode = 5;
                }
                units.add(new AioCommandTabletSyncPayload.UnitEntry(
                        AioCommandTabletSyncPayload.UNIT_DRONE, d.getId(), d.getUUID(), d.getDisplayName().getString(),
                        ownerName, dimName, d.getHealth(), d.getMaxHealth(), d.getEnergy(), d.getMaxEnergy(),
                        droneMode, d.blockPosition(), d.getMonitoredBlockCount()));
            } else if (e instanceof AioConstructorRobotEntity r && uuid.equals(r.getOwnerUUID())) {
                units.add(new AioCommandTabletSyncPayload.UnitEntry(
                        AioCommandTabletSyncPayload.UNIT_ROBOT, r.getId(), r.getUUID(), r.getDisplayName().getString(),
                        ownerName, dimName, r.getHealth(), r.getMaxHealth(), r.getEnergy(), r.getMaxEnergy(),
                        r.getCommandModeIndex(), r.blockPosition(), 0));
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
