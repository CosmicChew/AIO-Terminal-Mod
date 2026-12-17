package com.cosmicchew.terminalmod.entity;

import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.init.ModAttachments;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.item.AioSecurityDroneItem;
import com.cosmicchew.terminalmod.network.DeployedUnitCountSyncPayload;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative cross-dimension & unloaded-chunk tracker for deployed
 * {@link AioSecurityDroneEntity} and {@link MekFollowerEntity} units per owner UUID.
 * Persisted on the Overworld {@link ServerLevel} via {@link ModAttachments#DEPLOYED_UNIT_TRACKER}.
 */
public class DeployedUnitTracker {

    public record TrackedEntry(UUID entityUuid, UUID ownerUuid, String dimensionId, long chunkPos) {
        static final Codec<TrackedEntry> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                UUIDUtil.CODEC.fieldOf("entity").forGetter(TrackedEntry::entityUuid),
                UUIDUtil.CODEC.fieldOf("owner").forGetter(TrackedEntry::ownerUuid),
                Codec.STRING.fieldOf("dim").forGetter(TrackedEntry::dimensionId),
                Codec.LONG.fieldOf("chunk").forGetter(TrackedEntry::chunkPos)
        ).apply(inst, TrackedEntry::new));
    }

    public static final Codec<DeployedUnitTracker> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            TrackedEntry.CODEC.listOf().optionalFieldOf("security_drones", List.of())
                    .forGetter(t -> new ArrayList<>(t.securityDrones.values())),
            TrackedEntry.CODEC.listOf().optionalFieldOf("mek_followers", List.of())
                    .forGetter(t -> new ArrayList<>(t.mekFollowers.values())),
            TrackedEntry.CODEC.listOf().optionalFieldOf("constructor_robots", List.of())
                    .forGetter(t -> new ArrayList<>(t.constructorRobots.values()))
    ).apply(inst, DeployedUnitTracker::fromLists));

    private final Map<UUID, TrackedEntry> securityDrones = new HashMap<>();
    private final Map<UUID, TrackedEntry> mekFollowers = new HashMap<>();
    private final Map<UUID, TrackedEntry> constructorRobots = new HashMap<>();

    public DeployedUnitTracker() {}

    private static DeployedUnitTracker fromLists(
            List<TrackedEntry> drones,
            List<TrackedEntry> followers,
            List<TrackedEntry> robots
    ) {
        DeployedUnitTracker tracker = new DeployedUnitTracker();
        for (TrackedEntry e : drones) {
            tracker.securityDrones.put(e.entityUuid(), e);
        }
        for (TrackedEntry e : followers) {
            tracker.mekFollowers.put(e.entityUuid(), e);
        }
        for (TrackedEntry e : robots) {
            tracker.constructorRobots.put(e.entityUuid(), e);
        }
        return tracker;
    }

    @Nullable
    public static DeployedUnitTracker get(ServerLevel anyLevel) {
        if (anyLevel == null) return null;
        MinecraftServer server = anyLevel.getServer();
        ServerLevel overworld = server.overworld();
        return overworld.getData(ModAttachments.DEPLOYED_UNIT_TRACKER.get());
    }

    private static long packChunkPos(BlockPos pos) {
        int cx = pos.getX() >> 4;
        int cz = pos.getZ() >> 4;
        return ((long) cx & 0xFFFFFFFFL) | (((long) cz & 0xFFFFFFFFL) << 32);
    }

    public static void registerSecurityDrone(ServerLevel level, AioSecurityDroneEntity drone) {
        if (level == null || drone == null || !drone.isAlive() || drone.getOwnerUUID() == null) return;
        DeployedUnitTracker tracker = get(level);
        if (tracker == null) return;
        tracker.securityDrones.put(drone.getUUID(), new TrackedEntry(
                drone.getUUID(),
                drone.getOwnerUUID(),
                level.dimension().identifier().toString(),
                packChunkPos(drone.blockPosition())
        ));
        syncToOwner(level, drone.getOwnerUUID());
    }

    public static void registerMekFollower(ServerLevel level, MekFollowerEntity follower) {
        if (level == null || follower == null || !follower.isAlive() || follower.getOwnerUUID() == null) return;
        DeployedUnitTracker tracker = get(level);
        if (tracker == null) return;
        tracker.mekFollowers.put(follower.getUUID(), new TrackedEntry(
                follower.getUUID(),
                follower.getOwnerUUID(),
                level.dimension().identifier().toString(),
                packChunkPos(follower.blockPosition())
        ));
        syncToOwner(level, follower.getOwnerUUID());
    }

    public static void registerConstructorRobot(ServerLevel level, AioConstructorRobotEntity robot) {
        if (level == null || robot == null || !robot.isAlive() || robot.getOwnerUUID() == null) return;
        DeployedUnitTracker tracker = get(level);
        if (tracker == null) return;
        tracker.constructorRobots.put(robot.getUUID(), new TrackedEntry(
                robot.getUUID(),
                robot.getOwnerUUID(),
                level.dimension().identifier().toString(),
                packChunkPos(robot.blockPosition())
        ));
        syncToOwner(level, robot.getOwnerUUID());
    }

    public static void unregisterEntity(ServerLevel level, UUID entityUuid) {
        if (level == null || entityUuid == null) return;
        DeployedUnitTracker tracker = get(level);
        if (tracker == null) return;
        TrackedEntry removedDrone = tracker.securityDrones.remove(entityUuid);
        TrackedEntry removedFollower = tracker.mekFollowers.remove(entityUuid);
        TrackedEntry removedRobot = tracker.constructorRobots.remove(entityUuid);
        if (removedDrone != null) {
            syncToOwner(level, removedDrone.ownerUuid());
        }
        if (removedFollower != null && (removedDrone == null || !removedFollower.ownerUuid().equals(removedDrone.ownerUuid()))) {
            syncToOwner(level, removedFollower.ownerUuid());
        }
        if (removedRobot != null
                && (removedDrone == null || !removedRobot.ownerUuid().equals(removedDrone.ownerUuid()))
                && (removedFollower == null || !removedRobot.ownerUuid().equals(removedFollower.ownerUuid()))) {
            syncToOwner(level, removedRobot.ownerUuid());
        }
    }

    public static void syncToOwner(ServerLevel anyLevel, @Nullable UUID ownerUuid) {
        if (anyLevel == null || ownerUuid == null) return;
        ServerPlayer sp = anyLevel.getServer().getPlayerList().getPlayer(ownerUuid);
        if (sp != null) {
            syncToPlayer(sp);
        }
    }

    public static void syncToPlayer(ServerPlayer sp) {
        if (sp == null || !(sp.level() instanceof ServerLevel sl)) return;
        UUID owner = sp.getUUID();
        PacketDistributor.sendToPlayer(sp, new DeployedUnitCountSyncPayload(
                countMekFollowers(sl, owner),
                getMekFollowerCap(),
                countSecurityDrones(sl, owner),
                getSecurityDroneCap(),
                countConstructorRobots(sl, owner),
                getConstructorRobotCap()
        ));
    }

    /**
     * Counts all deployed Security & Repair Drones owned by {@code ownerUuid} across all dimensions
     * (including unloaded chunks), reconciling any loaded chunks for dead/removed entities and
     * adopting any pre-existing loaded drones not yet in the tracker.
     */
    public static int countSecurityDrones(ServerLevel anyLevel, UUID ownerUuid) {
        if (anyLevel == null || ownerUuid == null) return 0;
        DeployedUnitTracker tracker = get(anyLevel);
        if (tracker == null) return 0;
        MinecraftServer server = anyLevel.getServer();

        reconcileMap(server, tracker.securityDrones, ownerUuid, AioSecurityDroneEntity.class);

        // Adopt any loaded Security Drones owned by ownerUuid that pre-dated this tracker
        for (ServerLevel sl : server.getAllLevels()) {
            for (Entity e : sl.getAllEntities()) {
                if (e instanceof AioSecurityDroneEntity drone && drone.isAlive() && ownerUuid.equals(drone.getOwnerUUID())) {
                    tracker.securityDrones.put(drone.getUUID(), new TrackedEntry(
                            drone.getUUID(),
                            ownerUuid,
                            sl.dimension().identifier().toString(),
                            packChunkPos(drone.blockPosition())
                    ));
                }
            }
        }

        int count = 0;
        for (TrackedEntry entry : tracker.securityDrones.values()) {
            if (ownerUuid.equals(entry.ownerUuid())) count++;
        }
        return count;
    }

    /**
     * Counts all deployed AIO Mek Followers owned by {@code ownerUuid} across all dimensions
     * (including unloaded chunks), reconciling any loaded chunks for dead/removed entities and
     * adopting any pre-existing loaded followers not yet in the tracker.
     */
    public static int countMekFollowers(ServerLevel anyLevel, UUID ownerUuid) {
        if (anyLevel == null || ownerUuid == null) return 0;
        DeployedUnitTracker tracker = get(anyLevel);
        if (tracker == null) return 0;
        MinecraftServer server = anyLevel.getServer();

        reconcileMap(server, tracker.mekFollowers, ownerUuid, MekFollowerEntity.class);

        // Adopt any loaded Mek Followers owned by ownerUuid that pre-dated this tracker
        for (ServerLevel sl : server.getAllLevels()) {
            for (Entity e : sl.getAllEntities()) {
                if (e instanceof MekFollowerEntity follower && follower.isAlive() && ownerUuid.equals(follower.getOwnerUUID())) {
                    tracker.mekFollowers.put(follower.getUUID(), new TrackedEntry(
                            follower.getUUID(),
                            ownerUuid,
                            sl.dimension().identifier().toString(),
                            packChunkPos(follower.blockPosition())
                    ));
                }
            }
        }

        int count = 0;
        for (TrackedEntry entry : tracker.mekFollowers.values()) {
            if (ownerUuid.equals(entry.ownerUuid())) count++;
        }
        return count;
    }

    public static int countConstructorRobots(ServerLevel anyLevel, UUID ownerUuid) {
        if (anyLevel == null || ownerUuid == null) return 0;
        DeployedUnitTracker tracker = get(anyLevel);
        if (tracker == null) return 0;
        MinecraftServer server = anyLevel.getServer();

        reconcileMap(server, tracker.constructorRobots, ownerUuid, AioConstructorRobotEntity.class);

        for (ServerLevel sl : server.getAllLevels()) {
            for (Entity e : sl.getAllEntities()) {
                if (e instanceof AioConstructorRobotEntity robot && robot.isAlive() && ownerUuid.equals(robot.getOwnerUUID())) {
                    tracker.constructorRobots.put(robot.getUUID(), new TrackedEntry(
                            robot.getUUID(),
                            ownerUuid,
                            sl.dimension().identifier().toString(),
                            packChunkPos(robot.blockPosition())
                    ));
                }
            }
        }

        int count = 0;
        for (TrackedEntry entry : tracker.constructorRobots.values()) {
            if (ownerUuid.equals(entry.ownerUuid())) count++;
        }
        return count;
    }

    public static int getSecurityDroneCap() {
        return Math.max(0, ServerConfig.getMaxDeployedSecurityRepairDronesPerPlayer());
    }

    public static int getMekFollowerCap() {
        return Math.max(0, ServerConfig.getMaxActiveMekFollowersPerPlayer());
    }

    public static int getConstructorRobotCap() {
        return Math.max(0, ServerConfig.getMaxDeployedDronesPerPlayer());
    }

    private static <T extends Entity> void reconcileMap(
            MinecraftServer server,
            Map<UUID, TrackedEntry> map,
            UUID ownerUuid,
            Class<T> expectedClass
    ) {
        List<TrackedEntry> updates = null;
        Iterator<Map.Entry<UUID, TrackedEntry>> it = map.entrySet().iterator();
        while (it.hasNext()) {
            TrackedEntry entry = it.next().getValue();
            if (!ownerUuid.equals(entry.ownerUuid())) continue;

            ServerLevel targetLevel = findLevelById(server, entry.dimensionId());
            if (targetLevel == null) continue;

            int cx = (int) (entry.chunkPos() & 0xFFFFFFFFL);
            int cz = (int) ((entry.chunkPos() >>> 32) & 0xFFFFFFFFL);
            if (!targetLevel.hasChunk(cx, cz)) {
                // Chunk is unloaded: keep entry so players cannot bypass caps by leaving chunks
                continue;
            }

            Entity found = targetLevel.getEntity(entry.entityUuid());
            if (found == null || !found.isAlive() || !expectedClass.isInstance(found)) {
                it.remove();
            } else {
                long curChunk = packChunkPos(found.blockPosition());
                if (curChunk != entry.chunkPos()) {
                    if (updates == null) updates = new ArrayList<>();
                    updates.add(new TrackedEntry(
                            entry.entityUuid(), entry.ownerUuid(), entry.dimensionId(), curChunk));
                }
            }
        }
        if (updates != null) {
            for (TrackedEntry u : updates) {
                map.put(u.entityUuid(), u);
            }
        }
    }

    @Nullable
    private static ServerLevel findLevelById(MinecraftServer server, String dimId) {
        Identifier targetId = Identifier.tryParse(dimId);
        if (targetId == null) return null;
        for (ServerLevel sl : server.getAllLevels()) {
            if (sl.dimension().identifier().equals(targetId)) {
                return sl;
            }
        }
        return null;
    }

    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getLevel() instanceof ServerLevel sl)) return;
        Entity entity = event.getEntity();
        if (entity instanceof AioSecurityDroneEntity drone && drone.getOwnerUUID() != null) {
            registerSecurityDrone(sl, drone);
        } else if (entity instanceof MekFollowerEntity follower && follower.getOwnerUUID() != null) {
            registerMekFollower(sl, follower);
        } else if (entity instanceof AioConstructorRobotEntity robot && robot.getOwnerUUID() != null) {
            registerConstructorRobot(sl, robot);
        }
    }

    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getLevel() instanceof ServerLevel sl)) return;
        Entity entity = event.getEntity();
        if (!(entity instanceof AioSecurityDroneEntity)
                && !(entity instanceof MekFollowerEntity)
                && !(entity instanceof AioConstructorRobotEntity)) return;

        Entity.RemovalReason reason = entity.getRemovalReason();
        if (reason != null && reason.shouldDestroy()) {
            unregisterEntity(sl, entity.getUUID());
        }
    }

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            syncToPlayer(sp);
        }
    }

    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            syncToPlayer(sp);
        }
    }

    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            syncToPlayer(sp);
        }
    }

    /**
     * Server-authoritative recall of deployed units owned by {@code sp} across all loaded dimensions.
     * Recalls entities cleanly into {@code sp}'s inventory (or drops at {@code sp} if full) without duplication.
     */
    public static int recallUnits(ServerPlayer sp, boolean recallMeks, boolean recallDrones, boolean recallRobots) {
        if (sp == null || !sp.isAlive() || !(sp.level() instanceof ServerLevel sl)) return 0;
        UUID ownerUuid = sp.getUUID();
        MinecraftServer server = sl.getServer();

        List<MekFollowerEntity> meksToRecall = new ArrayList<>();
        List<AioSecurityDroneEntity> dronesToRecall = new ArrayList<>();
        List<AioConstructorRobotEntity> robotsToRecall = new ArrayList<>();

        for (ServerLevel lvl : server.getAllLevels()) {
            for (Entity e : lvl.getAllEntities()) {
                if (!e.isAlive()) continue;
                if (recallMeks && e instanceof MekFollowerEntity f && ownerUuid.equals(f.getOwnerUUID())) {
                    meksToRecall.add(f);
                } else if (recallDrones && e instanceof AioSecurityDroneEntity d && ownerUuid.equals(d.getOwnerUUID())) {
                    dronesToRecall.add(d);
                } else if (recallRobots && e instanceof AioConstructorRobotEntity r && ownerUuid.equals(r.getOwnerUUID())) {
                    robotsToRecall.add(r);
                }
            }
        }

        int total = 0;
        for (MekFollowerEntity f : meksToRecall) {
            if (!f.isAlive()) continue;
            if (sp.containerMenu instanceof com.cosmicchew.terminalmod.menu.MekFollowerMenu) {
                sp.closeContainer();
            }
            ItemStack dropped = f.createDroppedChassisItem();
            if (!sp.getInventory().add(dropped)) {
                sp.drop(dropped, false);
            }
            f.discard();
            total++;
        }

        for (AioSecurityDroneEntity d : dronesToRecall) {
            if (!d.isAlive()) continue;
            if (sp.containerMenu instanceof com.cosmicchew.terminalmod.menu.SecurityDroneMenu) {
                sp.closeContainer();
            }
            ItemStack drop = new ItemStack(ModItems.AIO_SECURITY_DRONE.get());
            AioSecurityDroneItem.setDroneData(drop, d.saveToData());
            if (d.hasCustomName()) {
                drop.set(DataComponents.CUSTOM_NAME, d.getCustomName());
            }
            if (!sp.getInventory().add(drop)) {
                sp.drop(drop, false);
            }
            ItemStack bp = d.getPowerCellContainer().getItem(1);
            if (!bp.isEmpty()) {
                ItemStack bpCopy = bp.copy();
                d.getPowerCellContainer().setItem(1, ItemStack.EMPTY);
                if (!sp.getInventory().add(bpCopy)) {
                    sp.drop(bpCopy, false);
                }
            }
            d.discard();
            total++;
        }

        for (AioConstructorRobotEntity r : robotsToRecall) {
            if (!r.isAlive()) continue;
            r.recallToPlayer(sp);
            total++;
        }

        if (total > 0) {
            sl.playSound(null, sp.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.85F, 1.15F);
            sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.recall.success", total)
                    .withStyle(ChatFormatting.GREEN));
        } else {
            sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.recall.none")
                    .withStyle(ChatFormatting.YELLOW));
        }
        syncToPlayer(sp);
        return total;
    }

    /**
     * Server-authoritative recall of a single owned deployed unit (Mek Follower, Security/Scout/Repair Drone,
     * or Constructor Robot) cleanly packaged into {@code sp}'s inventory (or dropped at feet if full).
     *
     * @return {@code true} if the unit was recalled and removed
     */
    public static boolean recallSingleUnit(ServerPlayer sp, Entity target) {
        if (sp == null || !sp.isAlive() || target == null || !target.isAlive()
                || !(sp.level() instanceof ServerLevel sl)) {
            return false;
        }
        UUID ownerUuid = sp.getUUID();
        boolean isOp = com.cosmicchew.terminalmod.security.NetworkSecurityHelper.isOp(sp);

        if (target instanceof MekFollowerEntity f) {
            if (!isOp && !ownerUuid.equals(f.getOwnerUUID())) return false;
            if (sp.containerMenu instanceof com.cosmicchew.terminalmod.menu.MekFollowerMenu) {
                sp.closeContainer();
            }
            ItemStack dropped = f.createDroppedChassisItem();
            if (!sp.getInventory().add(dropped)) {
                sp.drop(dropped, false);
            }
            f.discard();
        } else if (target instanceof AioSecurityDroneEntity d) {
            if (!isOp && !ownerUuid.equals(d.getOwnerUUID()) && !d.canAccess(sp)) return false;
            if (sp.containerMenu instanceof com.cosmicchew.terminalmod.menu.SecurityDroneMenu) {
                sp.closeContainer();
            }
            ItemStack drop = new ItemStack(ModItems.AIO_SECURITY_DRONE.get());
            AioSecurityDroneItem.setDroneData(drop, d.saveToData());
            if (d.hasCustomName()) {
                drop.set(DataComponents.CUSTOM_NAME, d.getCustomName());
            }
            if (!sp.getInventory().add(drop)) {
                sp.drop(drop, false);
            }
            ItemStack bp = d.getPowerCellContainer().getItem(1);
            if (!bp.isEmpty()) {
                ItemStack bpCopy = bp.copy();
                d.getPowerCellContainer().setItem(1, ItemStack.EMPTY);
                if (!sp.getInventory().add(bpCopy)) {
                    sp.drop(bpCopy, false);
                }
            }
            d.discard();
        } else if (target instanceof AioConstructorRobotEntity r) {
            if (!isOp && !ownerUuid.equals(r.getOwnerUUID())) return false;
            r.recallToPlayer(sp);
        } else {
            return false;
        }

        sl.playSound(null, sp.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.85F, 1.15F);
        syncToPlayer(sp);
        return true;
    }
}
