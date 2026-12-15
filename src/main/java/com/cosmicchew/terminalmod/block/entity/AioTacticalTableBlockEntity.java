package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.AioTacticalTableBlock;
import com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat;
import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModDataComponents;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.item.BodycamLinkData;
import com.cosmicchew.terminalmod.item.BodycamServerManager;
import com.cosmicchew.terminalmod.item.BodycamVisionMode;
import com.cosmicchew.terminalmod.item.ItemDiskDriveItem;
import com.cosmicchew.terminalmod.item.SquadLinkCardItem;
import com.cosmicchew.terminalmod.item.SurveillanceSnapshotData;
import com.cosmicchew.terminalmod.menu.AioTacticalTableMenu;
import com.cosmicchew.terminalmod.network.PipBandwidthGovernor;
import com.cosmicchew.terminalmod.network.TacticalTableActionPayload;
import com.cosmicchew.terminalmod.network.TacticalTablePilotInputPayload;
import com.cosmicchew.terminalmod.network.TacticalTableSnapshotCapturePayload;
import com.cosmicchew.terminalmod.network.TacticalTableSyncPayload;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-authoritative AIO Tactical Table BlockEntity:
 * - 500,000 FE buffer ({@link EnergyHandler}) draining scaled FE per active grid stream, remote pilot, and snapshot write.
 * - 4 Squad Link Card slots (0..3) + 1 AIO Storage Drive slot (4) for Snapshot Archives & Patrol Route Presets.
 * - Simultaneous 2x2 live multi-feed routing (Squad-Linked Players + owned Mek Followers + owned Scout Drones).
 * - Server-side throttled Motion Detection on armed channels, Remote Scout Drone Pilot locking, and Waypoint/Patrol validation.
 */
public class AioTacticalTableBlockEntity extends BlockEntity implements MenuProvider {
    public static final int SLOT_CARD_0 = 0;
    public static final int SLOT_CARD_1 = 1;
    public static final int SLOT_CARD_2 = 2;
    public static final int SLOT_CARD_3 = 3;
    public static final int SLOT_STORAGE_DRIVE = 4;
    public static final int INV_SIZE = 5;

    public static final int MAX_ENERGY = 500_000;
    public static final int MAX_RECEIVE = 5_000;

    private static final class ViewerState {
        final UUID[] gridBindings = new UUID[4]; // UUID per grid tile 0..3
        @Nullable UUID focusedUuid = null;
        @Nullable UUID remotePilotDroneUuid = null;
        boolean calloutsEnabled = true;
        final Map<UUID, Integer> visionModes = new ConcurrentHashMap<>();
        final Map<UUID, Integer> zoomLevels = new ConcurrentHashMap<>();
        String selectedSnapshotId = "";
        boolean dirtySnapshotPixels = false;
        int remoteSampleSlotCursor = 0;
        int viewMode = 0; // 0 = 2x2 grid, 1 = 1x1 focus, 2 = snapshots
    }

    private final SimpleContainer inventory = new SimpleContainer(INV_SIZE) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            if (slot >= SLOT_CARD_0 && slot <= SLOT_CARD_3) {
                return stack.getItem() instanceof SquadLinkCardItem;
            }
            if (slot == SLOT_STORAGE_DRIVE) {
                return stack.getItem() instanceof ItemDiskDriveItem;
            }
            return false;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            AioTacticalTableBlockEntity.this.setChanged();
        }
    };

    private int storedEnergy = 0;
    private int lastFeDrawPerTick = 0;
    @Nullable private UUID ownerUuid = null;
    private final Set<UUID> motionArmedChannels = new HashSet<>();
    private final Map<UUID, ViewerState> activeViewers = new ConcurrentHashMap<>();

    private final EnergyHandler energyHandler = new EnergyHandler() {
        @Override
        public long getAmountAsLong() {
            return storedEnergy;
        }

        @Override
        public long getCapacityAsLong() {
            return MAX_ENERGY;
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            if (amount <= 0 || storedEnergy >= MAX_ENERGY) return 0;
            int toInsert = Math.min(amount, Math.min(MAX_RECEIVE, MAX_ENERGY - storedEnergy));
            if (toInsert <= 0) return 0;
            new RootCommitJournal(() -> {
                storedEnergy = Math.min(MAX_ENERGY, storedEnergy + toInsert);
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            return 0; // Console only consumes energy
        }
    };

    public AioTacticalTableBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AIO_TACTICAL_TABLE_BE.get(), pos, state);
    }

    public SimpleContainer getInventory() {
        return inventory;
    }

    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        return energyHandler;
    }

    public int getStoredEnergy() {
        return storedEnergy;
    }

    public boolean isDroneInPilotRange(AioSecurityDroneEntity drone, long gameTick) {
        if (drone == null || !(level instanceof ServerLevel serverLevel)) return false;
        var range = BodycamServerManager.checkRelayAndRange(
                serverLevel, worldPosition, worldPositionToKey(), drone, hasDimensionalCardInstalled(), gameTick
        );
        return range.inRange();
    }

    private boolean hasOpenTableMenu(ServerPlayer player) {
        return player != null
                && player.containerMenu instanceof AioTacticalTableMenu menu
                && menu.getTablePos().equals(worldPosition);
    }

    private static String sanitizeText(@Nullable String raw, int maxLen) {
        if (raw == null || raw.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(Math.min(raw.length(), maxLen));
        for (int i = 0; i < raw.length() && sb.length() < maxLen; i++) {
            char c = raw.charAt(i);
            if (c >= 0x20 && c != 0x7F) {
                sb.append(c);
            }
        }
        return sb.toString().trim();
    }

    private static void ensureFocusedInGrid(ViewerState vs, @Nullable UUID targetUuid, int maxGrid) {
        if (targetUuid == null || maxGrid <= 0) return;
        int cap = Math.min(maxGrid, vs.gridBindings.length);
        for (int i = 0; i < cap; i++) {
            if (targetUuid.equals(vs.gridBindings[i])) {
                return;
            }
        }
        vs.gridBindings[cap - 1] = targetUuid;
    }

    public void setOwnerUuid(@Nullable UUID ownerUuid) {
        this.ownerUuid = ownerUuid;
        setChanged();
    }

    @Nullable
    public UUID getOwnerUuid() {
        return ownerUuid;
    }

    public boolean canPlayerAccess(ServerPlayer player) {
        if (player == null) return false;
        if (!FtbSecurityCompat.canInteractInClaim(player, worldPosition)) return false;
        if (player.getAbilities().instabuild || NetworkSecurityHelper.isOp(player)) return true;
        if (ownerUuid == null || ownerUuid.equals(player.getUUID())) return true;
        // Allow scoreboard/FTB team allies of table owner
        UUID ownerTeam = FtbSecurityCompat.getPlayerTeamId(player);
        if (ownerTeam != null && FtbSecurityCompat.isPlayerInOrAlliedWithTeam(ownerTeam, ownerUuid)) {
            return true;
        }
        var server = player.level().getServer();
        if (server != null) {
            ServerPlayer ownerSp = server.getPlayerList().getPlayer(ownerUuid);
            if (ownerSp != null && ownerSp.isAlliedTo(player)) return true;
        }
        return false;
    }

    public void onViewerOpened(ServerPlayer player) {
        if (player == null || level == null || level.isClientSide()) return;
        ViewerState vs = activeViewers.computeIfAbsent(player.getUUID(), k -> new ViewerState());
        syncViewer(player, vs, true);
    }

    public void onViewerClosed(ServerPlayer player) {
        if (player == null) return;
        ViewerState vs = activeViewers.remove(player.getUUID());
        if (vs != null && vs.remotePilotDroneUuid != null && level instanceof ServerLevel sl) {
            releaseDronePilot(sl.getServer(), vs.remotePilotDroneUuid, player.getUUID());
        }
    }

    public void onBlockRemoved() {
        if (level instanceof ServerLevel sl) {
            MinecraftServer server = sl.getServer();
            for (var entry : activeViewers.entrySet()) {
                if (entry.getValue().remotePilotDroneUuid != null) {
                    releaseDronePilot(server, entry.getValue().remotePilotDroneUuid, entry.getKey());
                }
            }
        }
        activeViewers.clear();
    }

    private static void releaseDronePilot(@Nullable MinecraftServer server, @Nullable UUID droneUuid, UUID pilotUuid) {
        if (server == null || droneUuid == null) return;
        LivingEntity entity = BodycamServerManager.findLivingTarget(server, droneUuid);
        if (entity instanceof AioSecurityDroneEntity drone) {
            drone.releaseRemotePilotIfOwnedBy(pilotUuid);
        }
    }

    private List<BodycamLinkData.TargetEntry> collectCardTargets() {
        MinecraftServer server = (level instanceof ServerLevel sl) ? sl.getServer() : null;
        List<BodycamLinkData.TargetEntry> list = new ArrayList<>();
        for (int s = SLOT_CARD_0; s <= SLOT_CARD_3; s++) {
            ItemStack st = inventory.getItem(s);
            if (st.getItem() instanceof SquadLinkCardItem) {
                BodycamLinkData raw = SquadLinkCardItem.getCardData(st);
                // Strip only invalid/legacy non-squad entity types from the shared card;
                // per-viewer ownership/team checks run in discoverChannels(viewer, ...).
                BodycamLinkData pruned = BodycamServerManager.pruneInvalidCardTargets(server, null, raw);
                if (!pruned.equals(raw)) {
                    SquadLinkCardItem.setCardData(st, pruned);
                    setChanged();
                }
                list.addAll(pruned.targets());
            }
        }
        return list;
    }

    private boolean hasDimensionalCardInstalled() {
        for (int s = SLOT_CARD_0; s <= SLOT_CARD_3; s++) {
            ItemStack st = inventory.getItem(s);
            if (st.getItem() instanceof SquadLinkCardItem card && card.isDimensional()) {
                return true;
            }
        }
        return false;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AioTacticalTableBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        long gameTick = serverLevel.getGameTime();

        // Prune viewers who disconnected, closed menu, or walked > 10 blocks away
        var it = be.activeViewers.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            ServerPlayer sp = serverLevel.getServer().getPlayerList().getPlayer(entry.getKey());
            if (sp == null || !sp.isAlive()
                    || !(sp.containerMenu instanceof AioTacticalTableMenu menu)
                    || !menu.getTablePos().equals(pos)
                    || sp.distanceToSqr(Vec3.atCenterOf(pos)) > 100.0) {
                if (entry.getValue().remotePilotDroneUuid != null) {
                    releaseDronePilot(serverLevel.getServer(), entry.getValue().remotePilotDroneUuid, entry.getKey());
                }
                BodycamServerManager.clearTableRelaySubscriptions(entry.getKey());
                it.remove();
            }
        }

        boolean active = !be.activeViewers.isEmpty() && be.storedEnergy > 0;
        if (state.hasProperty(AioTacticalTableBlock.ACTIVE) && state.getValue(AioTacticalTableBlock.ACTIVE) != active) {
            serverLevel.setBlock(pos, state.setValue(AioTacticalTableBlock.ACTIVE, active), 3);
        }

        if (be.activeViewers.isEmpty()) {
            be.lastFeDrawPerTick = 0;
            // Background armed motion scan for table owner when online
            if (!be.motionArmedChannels.isEmpty() && be.ownerUuid != null && be.storedEnergy > 0) {
                ServerPlayer owner = serverLevel.getServer().getPlayerList().getPlayer(be.ownerUuid);
                if (owner != null) {
                    for (UUID armed : be.motionArmedChannels) {
                        LivingEntity target = BodycamServerManager.findLivingTarget(serverLevel.getServer(), armed);
                        if (target != null && target.isAlive() && target.level() instanceof ServerLevel tl
                                && NetworkSecurityHelper.canStreamBodycamTarget(owner, target)) {
                            if (BodycamServerManager.evaluateMotionDetection(owner, target, tl, gameTick)) {
                                BodycamServerManager.recordPlayerAlert(owner.getUUID(), armed, target.getDisplayName().getString(), gameTick);
                            }
                        }
                    }
                }
            }
            return;
        }

        // Calculate scaled FE drain across active streams + remote piloting
        int maxGrid = ServerConfig.getTacticalTableMaxGridStreams();
        int activeStreamCount = 0;
        boolean anyPiloting = false;
        boolean anyCreative = false;
        for (var entry : be.activeViewers.entrySet()) {
            ServerPlayer sp = serverLevel.getServer().getPlayerList().getPlayer(entry.getKey());
            if (sp != null && sp.getAbilities().instabuild) anyCreative = true;
            ViewerState vs = entry.getValue();
            int bound = 0;
            for (int i = 0; i < maxGrid; i++) {
                if (vs.gridBindings[i] != null) bound++;
            }
            activeStreamCount = Math.max(activeStreamCount, Math.max(1, bound));
            if (vs.remotePilotDroneUuid != null) anyPiloting = true;
        }

        int feCost = activeStreamCount * ServerConfig.getTacticalTableFePerStream()
                + (anyPiloting ? ServerConfig.getTacticalTablePilotExtraFe() : 0);
        be.lastFeDrawPerTick = feCost;

        if (!anyCreative && feCost > 0) {
            if (be.storedEnergy >= feCost) {
                be.storedEnergy = Math.max(0, be.storedEnergy - feCost);
                be.setChanged();
            } else {
                be.storedEnergy = 0;
                be.setChanged();
                // Release all active remote pilot locks on power loss
                for (var entry : be.activeViewers.entrySet()) {
                    if (entry.getValue().remotePilotDroneUuid != null) {
                        releaseDronePilot(serverLevel.getServer(), entry.getValue().remotePilotDroneUuid, entry.getKey());
                        entry.getValue().remotePilotDroneUuid = null;
                    }
                }
            }
        }

        // Sync each active viewer at throttled bandwidth-governed interval
        for (var entry : be.activeViewers.entrySet()) {
            ServerPlayer sp = serverLevel.getServer().getPlayerList().getPlayer(entry.getKey());
            if (sp != null) {
                if (PipBandwidthGovernor.allowTableSync(sp.getUUID(), gameTick, false)) {
                    be.syncViewer(sp, entry.getValue(), false);
                }
            }
        }
    }

    public void handleClientAction(ServerPlayer player, TacticalTableActionPayload payload) {
        if (player == null || !(level instanceof ServerLevel serverLevel)) return;
        if (!hasOpenTableMenu(player)) return;
        if (!canPlayerAccess(player) || player.distanceToSqr(Vec3.atCenterOf(worldPosition)) > 100.0) return;
        if (!PipBandwidthGovernor.allowC2SAction(player.getUUID())) return;

        ViewerState vs = activeViewers.computeIfAbsent(player.getUUID(), k -> new ViewerState());
        List<BodycamServerManager.DiscoveredChannel> channels = BodycamServerManager.discoverChannels(
                player, collectCardTargets(), hasDimensionalCardInstalled()
        );
        MinecraftServer server = serverLevel.getServer();

        switch (payload.action()) {
            case TacticalTableActionPayload.ACTION_CYCLE_GRID_SLOT -> {
                int slot = Mth.clamp(payload.paramA(), 0, 3);
                if (channels.isEmpty()) {
                    vs.gridBindings[slot] = null;
                } else {
                    int curIdx = -1;
                    if (vs.gridBindings[slot] != null) {
                        for (int i = 0; i < channels.size(); i++) {
                            if (channels.get(i).entityUuid().equals(vs.gridBindings[slot])) {
                                curIdx = i;
                                break;
                            }
                        }
                    }
                    int delta = payload.paramB() < 0 ? -1 : 1;
                    int next = curIdx < 0 ? 0 : ((curIdx + delta) % channels.size() + channels.size()) % channels.size();
                    vs.gridBindings[slot] = channels.get(next).entityUuid();
                }
            }
            case TacticalTableActionPayload.ACTION_FOCUS_CHANNEL -> {
                UUID target = payload.targetUuid();
                if (vs.remotePilotDroneUuid != null && !vs.remotePilotDroneUuid.equals(target)) {
                    releaseDronePilot(server, vs.remotePilotDroneUuid, player.getUUID());
                    vs.remotePilotDroneUuid = null;
                }
                boolean authorized = !isZero(target) && channels.stream().anyMatch(c -> c.entityUuid().equals(target));
                vs.focusedUuid = authorized ? target : null;
                if (authorized) {
                    ensureFocusedInGrid(vs, target, ServerConfig.getTacticalTableMaxGridStreams());
                }
            }
            case TacticalTableActionPayload.ACTION_SET_VISION -> {
                if (!isZero(payload.targetUuid())) {
                    int mode = Mth.clamp(payload.paramA(), 0, BodycamVisionMode.values().length - 1);
                    vs.visionModes.put(payload.targetUuid(), mode);
                }
            }
            case TacticalTableActionPayload.ACTION_SET_ZOOM -> {
                if (!isZero(payload.targetUuid())) {
                    vs.zoomLevels.put(payload.targetUuid(), BodycamLinkData.normalizeZoom(payload.paramA()));
                }
            }
            case TacticalTableActionPayload.ACTION_TOGGLE_CALLOUTS -> {
                vs.calloutsEnabled = payload.paramA() != 0;
            }
            case TacticalTableActionPayload.ACTION_TOGGLE_MOTION_ARM -> {
                UUID target = payload.targetUuid();
                if (!isZero(target)) {
                    if (!motionArmedChannels.remove(target)) {
                        boolean authorized = channels.stream().anyMatch(c -> c.entityUuid().equals(target));
                        if (authorized && motionArmedChannels.size() < 16) {
                            motionArmedChannels.add(target);
                        }
                    }
                    setChanged();
                }
            }
            case TacticalTableActionPayload.ACTION_PIN_TO_HELMET -> {
                UUID target = payload.targetUuid();
                if (!isZero(target)) {
                    int vis = vs.visionModes.getOrDefault(target, 0);
                    int zoom = vs.zoomLevels.getOrDefault(target, 1);
                    BodycamServerManager.pinFeedToHelmet(player, target, vis, zoom);
                }
            }
            case TacticalTableActionPayload.ACTION_TOGGLE_REMOTE_PILOT -> {
                UUID droneUuid = payload.targetUuid();
                boolean wantEnable = payload.paramA() != 0;
                if (!wantEnable) {
                    if (vs.remotePilotDroneUuid != null) {
                        releaseDronePilot(server, vs.remotePilotDroneUuid, player.getUUID());
                        vs.remotePilotDroneUuid = null;
                    }
                } else if (!isZero(droneUuid)) {
                    if (storedEnergy <= 0 && !player.getAbilities().instabuild) {
                        player.sendOverlayMessage(Component.literal("Tactical Table has insufficient FE for Remote Pilot.").withStyle(ChatFormatting.RED));
                        break;
                    }
                    LivingEntity ent = BodycamServerManager.findLivingTarget(server, droneUuid);
                    if (ent instanceof AioSecurityDroneEntity drone && drone.canAccess(player)) {
                        var range = BodycamServerManager.checkRelayAndRange(
                                serverLevel, worldPosition, worldPositionToKey(), drone, hasDimensionalCardInstalled(), serverLevel.getGameTime()
                        );
                        if (!range.inRange()) {
                            player.sendOverlayMessage(Component.literal("Drone out of signal range: " + range.failureReason()).withStyle(ChatFormatting.RED));
                        } else if (drone.tryClaimRemotePilot(player, worldPosition)) {
                            if (vs.remotePilotDroneUuid != null && !vs.remotePilotDroneUuid.equals(droneUuid)) {
                                releaseDronePilot(server, vs.remotePilotDroneUuid, player.getUUID());
                            }
                            vs.remotePilotDroneUuid = droneUuid;
                        } else {
                            player.sendOverlayMessage(Component.literal("Drone is locked by another active pilot or low on battery.").withStyle(ChatFormatting.YELLOW));
                        }
                    }
                }
            }
            case TacticalTableActionPayload.ACTION_WP_DROP_HERE -> {
                AioSecurityDroneEntity drone = resolveAuthorizedDrone(server, player, payload.targetUuid());
                if (drone != null) {
                    BlockPos wp = drone.blockPosition();
                    if (validateWaypointInRange(serverLevel, drone, wp)) {
                        if (drone.addCustomWaypoint(wp, ServerConfig.getDroneMaxWaypoints())) {
                            player.sendOverlayMessage(Component.literal("Waypoint W" + drone.getCustomWaypoints().size() + " dropped at " + wp.toShortString()).withStyle(ChatFormatting.AQUA));
                        } else {
                            player.sendOverlayMessage(Component.literal("Waypoint cap reached (" + ServerConfig.getDroneMaxWaypoints() + ").").withStyle(ChatFormatting.YELLOW));
                        }
                    } else {
                        player.sendOverlayMessage(Component.literal("Waypoint exceeds max range from Tactical Table.").withStyle(ChatFormatting.RED));
                    }
                }
            }
            case TacticalTableActionPayload.ACTION_WP_DROP_AIMED -> {
                AioSecurityDroneEntity drone = resolveAuthorizedDrone(server, player, payload.targetUuid());
                if (drone != null && drone.level() instanceof ServerLevel droneLevel) {
                    Vec3 origin = BodycamServerManager.computeCameraOrigin(drone);
                    Vec3 look = Vec3.directionFromRotation(drone.getXRot(), drone.getYHeadRot()).normalize();
                    BlockHitResult hit = droneLevel.clip(new ClipContext(
                            origin, origin.add(look.scale(48.0)), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, drone
                    ));
                    BlockPos wp = hit.getType() == HitResult.Type.BLOCK
                            ? hit.getBlockPos().above(Math.max(2, drone.getHoverAltitude() / 2))
                            : BlockPos.containing(origin.add(look.scale(12.0)));
                    if (validateWaypointInRange(serverLevel, drone, wp)) {
                        if (drone.addCustomWaypoint(wp, ServerConfig.getDroneMaxWaypoints())) {
                            player.sendOverlayMessage(Component.literal("Aimed Waypoint W" + drone.getCustomWaypoints().size() + " set at " + wp.toShortString()).withStyle(ChatFormatting.AQUA));
                        } else {
                            player.sendOverlayMessage(Component.literal("Waypoint cap reached (" + ServerConfig.getDroneMaxWaypoints() + ").").withStyle(ChatFormatting.YELLOW));
                        }
                    } else {
                        player.sendOverlayMessage(Component.literal("Aimed waypoint exceeds max range from Tactical Table.").withStyle(ChatFormatting.RED));
                    }
                }
            }
            case TacticalTableActionPayload.ACTION_WP_SET_MODE -> {
                AioSecurityDroneEntity drone = resolveAuthorizedDrone(server, player, payload.targetUuid());
                if (drone != null) {
                    drone.setCustomPatrolMode(payload.paramA());
                }
            }
            case TacticalTableActionPayload.ACTION_WP_REMOVE -> {
                AioSecurityDroneEntity drone = resolveAuthorizedDrone(server, player, payload.targetUuid());
                if (drone != null) {
                    drone.removeCustomWaypoint(payload.paramA());
                }
            }
            case TacticalTableActionPayload.ACTION_WP_MOVE -> {
                AioSecurityDroneEntity drone = resolveAuthorizedDrone(server, player, payload.targetUuid());
                if (drone != null) {
                    drone.moveCustomWaypoint(payload.paramA(), payload.paramB());
                }
            }
            case TacticalTableActionPayload.ACTION_WP_CLEAR -> {
                AioSecurityDroneEntity drone = resolveAuthorizedDrone(server, player, payload.targetUuid());
                if (drone != null) {
                    drone.clearCustomWaypoints();
                }
            }
            case TacticalTableActionPayload.ACTION_WP_SAVE_PRESET -> {
                AioSecurityDroneEntity drone = resolveAuthorizedDrone(server, player, payload.targetUuid());
                ItemStack driveStack = inventory.getItem(SLOT_STORAGE_DRIVE);
                if (drone != null && driveStack.getItem() instanceof ItemDiskDriveItem && !drone.getCustomWaypoints().isEmpty()) {
                    String cleaned = sanitizeText(payload.textParam(), 32);
                    String name = cleaned.isEmpty()
                            ? ("Route-" + (serverLevel.getGameTime() % 1000))
                            : cleaned;
                    SurveillanceSnapshotData cur = driveStack.getOrDefault(ModDataComponents.SURVEILLANCE_SNAPSHOTS.get(), SurveillanceSnapshotData.EMPTY);
                    SurveillanceSnapshotData updated = cur.withSavedPreset(new SurveillanceSnapshotData.PatrolPreset(
                            name, drone.getCustomPatrolMode(), drone.getCustomWaypoints()
                    ));
                    driveStack.set(ModDataComponents.SURVEILLANCE_SNAPSHOTS.get(), updated);
                    setChanged();
                    player.sendOverlayMessage(Component.literal("Saved patrol preset '" + name + "' to Storage Drive.").withStyle(ChatFormatting.GREEN));
                }
            }
            case TacticalTableActionPayload.ACTION_WP_LOAD_PRESET -> {
                AioSecurityDroneEntity drone = resolveAuthorizedDrone(server, player, payload.targetUuid());
                ItemStack driveStack = inventory.getItem(SLOT_STORAGE_DRIVE);
                if (drone != null && driveStack.getItem() instanceof ItemDiskDriveItem) {
                    SurveillanceSnapshotData cur = driveStack.getOrDefault(ModDataComponents.SURVEILLANCE_SNAPSHOTS.get(), SurveillanceSnapshotData.EMPTY);
                    int idx = payload.paramA();
                    if (idx >= 0 && idx < cur.patrolPresets().size()) {
                        var preset = cur.patrolPresets().get(idx);
                        List<BlockPos> validWps = new ArrayList<>();
                        for (BlockPos wp : preset.waypoints()) {
                            if (validateWaypointInRange(serverLevel, drone, wp)) {
                                validWps.add(wp);
                            }
                        }
                        if (!validWps.isEmpty()) {
                            drone.setCustomPatrolRoute(preset.patrolMode(), validWps);
                            player.sendOverlayMessage(Component.literal("Loaded patrol preset '" + preset.name() + "' (" + validWps.size() + " WPs).").withStyle(ChatFormatting.AQUA));
                        }
                    }
                }
            }
            case TacticalTableActionPayload.ACTION_SNAPSHOT_DELETE -> {
                ItemStack driveStack = inventory.getItem(SLOT_STORAGE_DRIVE);
                if (driveStack.getItem() instanceof ItemDiskDriveItem && payload.textParam() != null && !payload.textParam().isEmpty()) {
                    SurveillanceSnapshotData cur = driveStack.getOrDefault(ModDataComponents.SURVEILLANCE_SNAPSHOTS.get(), SurveillanceSnapshotData.EMPTY);
                    driveStack.set(ModDataComponents.SURVEILLANCE_SNAPSHOTS.get(), cur.withRemovedSnapshot(payload.textParam()));
                    if (payload.textParam().equals(vs.selectedSnapshotId)) {
                        vs.selectedSnapshotId = "";
                    }
                    setChanged();
                }
            }
            case TacticalTableActionPayload.ACTION_SNAPSHOT_SELECT -> {
                vs.selectedSnapshotId = payload.textParam() != null ? payload.textParam() : "";
                vs.dirtySnapshotPixels = true;
            }
            case TacticalTableActionPayload.ACTION_JUMP_ALERT -> {
                long now = serverLevel.getGameTime();
                for (var ch : channels) {
                    if (BodycamServerManager.isChannelAlertActive(ch.entityUuid(), now)) {
                        if (vs.remotePilotDroneUuid != null && !vs.remotePilotDroneUuid.equals(ch.entityUuid())) {
                            releaseDronePilot(server, vs.remotePilotDroneUuid, player.getUUID());
                            vs.remotePilotDroneUuid = null;
                        }
                        vs.focusedUuid = ch.entityUuid();
                        vs.viewMode = 1;
                        ensureFocusedInGrid(vs, ch.entityUuid(), ServerConfig.getTacticalTableMaxGridStreams());
                        break;
                    }
                }
            }
            case TacticalTableActionPayload.ACTION_SET_VIEW_MODE -> {
                vs.viewMode = Mth.clamp(payload.paramA(), 0, 2);
            }
            default -> {}
        }

        syncViewer(player, vs, true);
    }

    public void handlePilotInput(ServerPlayer player, TacticalTablePilotInputPayload payload) {
        if (player == null || !(level instanceof ServerLevel serverLevel)) return;
        if (!hasOpenTableMenu(player)) return;
        if (!canPlayerAccess(player) || player.distanceToSqr(Vec3.atCenterOf(worldPosition)) > 100.0) return;
        if (!PipBandwidthGovernor.allowPilotInput(player.getUUID())) return;
        if (storedEnergy <= 0 && !player.getAbilities().instabuild) return;

        ViewerState vs = activeViewers.get(player.getUUID());
        if (vs == null || vs.remotePilotDroneUuid == null || !vs.remotePilotDroneUuid.equals(payload.droneUuid())) {
            return;
        }
        AioSecurityDroneEntity drone = resolveAuthorizedDrone(serverLevel.getServer(), player, payload.droneUuid());
        if (drone != null) {
            float fwd = Float.isFinite(payload.forward()) ? payload.forward() : 0.0F;
            float str = Float.isFinite(payload.strafe()) ? payload.strafe() : 0.0F;
            float vert = Float.isFinite(payload.vertical()) ? payload.vertical() : 0.0F;
            float yawD = Float.isFinite(payload.yawDelta()) ? payload.yawDelta() : 0.0F;
            float pitchD = Float.isFinite(payload.pitchDelta()) ? payload.pitchDelta() : 0.0F;
            drone.applyRemotePilotInput(player, fwd, str, vert, yawD, pitchD);
        }
    }

    public void handleSnapshotCapture(ServerPlayer player, TacticalTableSnapshotCapturePayload payload) {
        if (player == null || !(level instanceof ServerLevel serverLevel)) return;
        if (!hasOpenTableMenu(player)) return;
        if (!canPlayerAccess(player) || player.distanceToSqr(Vec3.atCenterOf(worldPosition)) > 100.0) return;
        if (!PipBandwidthGovernor.allowSnapshotCapture(player.getUUID())) return;

        ItemStack driveStack = inventory.getItem(SLOT_STORAGE_DRIVE);
        if (!(driveStack.getItem() instanceof ItemDiskDriveItem driveItem)) {
            player.sendOverlayMessage(Component.literal("Insert an AIO Storage Drive in the Tactical Table to capture snapshots.").withStyle(ChatFormatting.RED));
            return;
        }

        int cap = SurveillanceSnapshotData.getDriveSnapshotCapacity(driveItem, ServerConfig.getSurveillanceMaxSnapshotsPerDrive());
        SurveillanceSnapshotData cur = driveStack.getOrDefault(ModDataComponents.SURVEILLANCE_SNAPSHOTS.get(), SurveillanceSnapshotData.EMPTY);
        if (cur.snapshots().size() >= cap) {
            player.sendOverlayMessage(Component.literal("Storage Drive snapshot archive is full (" + cap + "/" + cap + ").").withStyle(ChatFormatting.RED));
            return;
        }

        LivingEntity target = BodycamServerManager.findLivingTarget(serverLevel.getServer(), payload.targetUuid());
        if (target == null || !target.isAlive() || !NetworkSecurityHelper.canStreamBodycamTarget(player, target)) {
            return;
        }
        var range = BodycamServerManager.checkRelayAndRange(
                serverLevel, worldPosition, worldPositionToKey(), target, hasDimensionalCardInstalled(), serverLevel.getGameTime()
        );
        if (!range.inRange()) {
            player.sendOverlayMessage(Component.literal("Snapshot failed: target out of signal range.").withStyle(ChatFormatting.RED));
            return;
        }

        int w = Mth.clamp(payload.width(), 8, SurveillanceSnapshotData.SNAPSHOT_WIDTH);
        int h = Mth.clamp(payload.height(), 8, SurveillanceSnapshotData.SNAPSHOT_HEIGHT);
        byte[] raw = payload.rgb565Bytes();
        int expectedBytes = w * h * 2;
        if (raw == null || raw.length != expectedBytes || raw.length > SurveillanceSnapshotData.MAX_SNAPSHOT_BYTES) {
            return;
        }

        int feCost = ServerConfig.getTacticalTableSnapshotFeCost();
        if (!player.getAbilities().instabuild && feCost > 0) {
            if (storedEnergy < feCost) {
                player.sendOverlayMessage(Component.literal("Insufficient FE in Tactical Table to archive snapshot (" + feCost + " FE).").withStyle(ChatFormatting.RED));
                return;
            }
            storedEnergy = Math.max(0, storedEnergy - feCost);
        }

        String snapId = Long.toHexString(System.currentTimeMillis() ^ target.getUUID().getLeastSignificantBits());
        if (snapId.length() > 12) snapId = snapId.substring(0, 12);
        SurveillanceSnapshotData.SnapshotEntry entry = new SurveillanceSnapshotData.SnapshotEntry(
                snapId,
                System.currentTimeMillis(),
                target.level().dimension().identifier().toString(),
                target.getX(), target.getY(), target.getZ(),
                BodycamServerManager.classifySourceKind(target),
                target.getDisplayName().getString(),
                Mth.clamp(payload.visionMode(), 0, BodycamVisionMode.values().length - 1),
                sanitizeText(payload.targetSummary(), 96),
                w, h,
                SurveillanceSnapshotData.SnapshotEntry.encodeRgb565(raw)
        );

        driveStack.set(ModDataComponents.SURVEILLANCE_SNAPSHOTS.get(), cur.withAddedSnapshot(entry, cap));
        setChanged();
        player.sendOverlayMessage(Component.literal("Snapshot archived to Storage Drive (" + (cur.snapshots().size() + 1) + "/" + cap + ").").withStyle(ChatFormatting.GREEN));

        ViewerState vs = activeViewers.get(player.getUUID());
        if (vs != null) {
            vs.selectedSnapshotId = snapId;
            vs.dirtySnapshotPixels = true;
            syncViewer(player, vs, true);
        }
    }

    @Nullable
    private AioSecurityDroneEntity resolveAuthorizedDrone(MinecraftServer server, ServerPlayer player, @Nullable UUID droneUuid) {
        if (server == null || player == null || isZero(droneUuid)) return null;
        LivingEntity entity = BodycamServerManager.findLivingTarget(server, droneUuid);
        if (entity instanceof AioSecurityDroneEntity drone && drone.isAlive() && drone.canAccess(player)) {
            return drone;
        }
        return null;
    }

    private boolean validateWaypointInRange(ServerLevel tableLevel, AioSecurityDroneEntity drone, BlockPos wp) {
        if (drone.level() != tableLevel && !hasDimensionalCardInstalled()) {
            return false;
        }
        int maxRange = ServerConfig.getDroneMaxWaypointRange();
        if (hasDimensionalCardInstalled()) {
            maxRange = Math.max(maxRange, 512);
        }
        if (drone.level() == tableLevel) {
            return wp.distSqr(worldPosition) <= (double) maxRange * maxRange;
        }
        // Cross-dimensional with dimensional card: clamp within maxRange of drone's current anchor/pos
        return wp.distSqr(drone.blockPosition()) <= (double) maxRange * maxRange;
    }

    private UUID worldPositionToKey() {
        return new UUID(worldPosition.asLong(), 0x5441435441424C45L);
    }

    private static boolean isZero(@Nullable UUID uuid) {
        return uuid == null || (uuid.getMostSignificantBits() == 0L && uuid.getLeastSignificantBits() == 0L);
    }

    private void syncViewer(ServerPlayer viewer, ViewerState vs, boolean forceRemote) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        long gameTick = serverLevel.getGameTime();
        MinecraftServer server = serverLevel.getServer();
        boolean hasDimCard = hasDimensionalCardInstalled();

        List<BodycamServerManager.DiscoveredChannel> channels = BodycamServerManager.discoverChannels(
                viewer, collectCardTargets(), hasDimCard
        );

        // Auto-populate unbound grid slots with discovered channels
        int maxGrid = ServerConfig.getTacticalTableMaxGridStreams();
        for (int s = 0; s < maxGrid; s++) {
            if (vs.gridBindings[s] != null) {
                UUID cur = vs.gridBindings[s];
                boolean stillKnown = channels.stream().anyMatch(c -> c.entityUuid().equals(cur));
                if (!stillKnown) vs.gridBindings[s] = null;
            }
            if (vs.gridBindings[s] == null) {
                for (var ch : channels) {
                    boolean alreadyUsed = false;
                    for (int k = 0; k < maxGrid; k++) {
                        if (ch.entityUuid().equals(vs.gridBindings[k])) {
                            alreadyUsed = true;
                            break;
                        }
                    }
                    if (!alreadyUsed) {
                        vs.gridBindings[s] = ch.entityUuid();
                        break;
                    }
                }
            }
        }
        if (vs.focusedUuid == null && !channels.isEmpty()) {
            vs.focusedUuid = channels.get(0).entityUuid();
        }

        // Run throttled server-side motion detection on all armed channels
        boolean anyAlert = false;
        UUID alertUuid = TacticalTableSyncPayload.ZERO_UUID;
        String alertSourceName = "";

        List<TacticalTableSyncPayload.ChannelInfo> chInfos = new ArrayList<>(channels.size());
        for (var ch : channels) {
            boolean armed = motionArmedChannels.contains(ch.entityUuid());
            boolean alerted = false;
            if (armed && ch.liveEntity() != null && ch.liveEntity().level() instanceof ServerLevel tl) {
                alerted = BodycamServerManager.evaluateMotionDetection(viewer, ch.liveEntity(), tl, gameTick);
                if (alerted) {
                    BodycamServerManager.recordPlayerAlert(viewer.getUUID(), ch.entityUuid(), ch.displayName(), gameTick);
                }
            } else {
                alerted = BodycamServerManager.isChannelAlertActive(ch.entityUuid(), gameTick);
            }
            if (alerted && !anyAlert) {
                anyAlert = true;
                alertUuid = ch.entityUuid();
                alertSourceName = ch.displayName();
            }
            chInfos.add(new TacticalTableSyncPayload.ChannelInfo(
                    ch.entityUuid(),
                    ch.sourceKind(),
                    ch.displayName(),
                    ch.liveEntity() != null && ch.liveEntity().isAlive(),
                    armed,
                    alerted
            ));
        }

        // Build up to maxGrid active stream frames
        boolean hasPower = storedEnergy > 0 || viewer.getAbilities().instabuild;
        int clientChunkRadiusBlocks = Math.max(48, server.getPlayerList().getViewDistance() * 14);
        boolean remoteBudgetGranted = forceRemote || PipBandwidthGovernor.allowRemoteFrameSample(viewer.getUUID(), gameTick);
        int remoteTargetSlot = Math.floorMod(vs.remoteSampleSlotCursor, Math.max(1, maxGrid));
        boolean sampledRemoteThisSync = false;
        List<TacticalTableSyncPayload.GridStreamFrame> frames = new ArrayList<>(maxGrid);
        Set<UUID> relayTargets = new HashSet<>();
        int viewerFePct = Math.max(0, AioMekArmorItem.getSuitEnergyPercent(viewer));

        for (int s = 0; s < maxGrid; s++) {
            UUID boundUuid = vs.gridBindings[s];
            if (vs.viewMode == 2 || (vs.viewMode == 1 && !isZero(vs.focusedUuid) && !vs.focusedUuid.equals(boundUuid))) {
                frames.add(inactiveFrame(s, "PAUSED"));
                continue;
            }
            if (boundUuid == null) {
                frames.add(inactiveFrame(s, "NO FEED ASSIGNED"));
                continue;
            }
            if (!hasPower) {
                frames.add(inactiveFrame(s, "LOW POWER"));
                continue;
            }
            LivingEntity target = BodycamServerManager.findLivingTarget(server, boundUuid);
            if (target == null || !target.isAlive() || target.isRemoved()) {
                frames.add(inactiveFrame(s, "TARGET OFFLINE"));
                continue;
            }
            if (!NetworkSecurityHelper.canStreamBodycamTarget(viewer, target)) {
                frames.add(inactiveFrame(s, "UNAUTHORIZED"));
                continue;
            }
            var range = BodycamServerManager.checkRelayAndRange(
                    serverLevel, worldPosition, worldPositionToKey(), target, hasDimCard, gameTick
            );
            if (!range.inRange()) {
                frames.add(inactiveFrame(s, range.failureReason()));
                continue;
            }

            int vision = vs.visionModes.getOrDefault(boundUuid, 0);
            int zoom = vs.zoomLevels.getOrDefault(boundUuid, 1);
            boolean needRemote = !range.sameDimension() || range.distance() > clientChunkRadiusBlocks;
            int rw = 0;
            int rh = 0;
            int[] rpix = new int[0];
            if (!range.sameDimension() && target instanceof ServerPlayer targetSp) {
                relayTargets.add(targetSp.getUUID());
                if (PipBandwidthGovernor.allowRelayRequestToTarget(targetSp.getUUID(), gameTick)) {
                    PacketDistributor.sendToPlayer(targetSp,
                            new com.cosmicchew.terminalmod.network.BodycamRelayRequestPayload(vision, zoom));
                }
            } else if (needRemote && remoteBudgetGranted && (forceRemote || (!sampledRemoteThisSync && s >= remoteTargetSlot))) {
                rw = BodycamServerManager.REMOTE_FRAME_W;
                rh = BodycamServerManager.REMOTE_FRAME_H;
                rpix = BodycamServerManager.sampleRemoteServerFrame(
                        (ServerLevel) target.level(), target, BodycamVisionMode.fromOrdinal(vision), zoom
                );
                sampledRemoteThisSync = true;
                vs.remoteSampleSlotCursor = (s + 1) % Math.max(1, maxGrid);
            }

            boolean piloted = target instanceof AioSecurityDroneEntity d && d.isRemotePiloted();
            int pMode = 0, pIdx = 0, pTot = 0;
            if (target instanceof AioSecurityDroneEntity d) {
                pMode = d.getCustomPatrolMode();
                pIdx = d.getCustomWaypointIndex();
                pTot = d.getCustomWaypoints().size();
            }

            int targetSuitPct = (target instanceof net.minecraft.world.entity.player.Player tp)
                    ? Math.max(0, AioMekArmorItem.getSuitEnergyPercent(tp)) : 0;
            String targetLookAt = BodycamServerManager.resolveTargetLookAt((ServerLevel) target.level(), target, 16.0);
            int threatCount = BodycamServerManager.countNearbyThreats(
                    (ServerLevel) target.level(), target, ServerConfig.getSurveillanceMotionDetectRadius());

            frames.add(new TacticalTableSyncPayload.GridStreamFrame(
                    s, true, "",
                    range.sameDimension() ? target.getId() : -1,
                    boundUuid,
                    BodycamServerManager.classifySourceKind(target),
                    target.getDisplayName().getString(),
                    target.level().dimension().identifier().toString(),
                    target.getX(), target.getY(), target.getZ(),
                    target.getYHeadRot(), target.getXRot(), target.getEyeHeight(),
                    range.distance(),
                    range.signalStrength(),
                    vision, zoom,
                    range.crossDimensionalLink(),
                    range.sameDimension(),
                    target.getHealth(), target.getMaxHealth(),
                    targetSuitPct, viewerFePct, targetLookAt, threatCount,
                    motionArmedChannels.contains(boundUuid),
                    BodycamServerManager.isChannelAlertActive(boundUuid, gameTick),
                    piloted, pMode, pIdx, pTot,
                    rw, rh, rpix
            ));
        }
        BodycamServerManager.setTableRelaySubscriptions(viewer.getUUID(), relayTargets);
        if (remoteBudgetGranted && !sampledRemoteThisSync) {
            vs.remoteSampleSlotCursor = 0;
        }

        // Focused drone waypoints & pilot state
        List<BlockPos> focusedWps = List.of();
        int focusedPatrolMode = 0;
        int focusedPatrolIdx = 0;
        if (!isZero(vs.focusedUuid)) {
            LivingEntity foc = BodycamServerManager.findLivingTarget(server, vs.focusedUuid);
            if (foc instanceof AioSecurityDroneEntity d && d.canAccess(viewer)) {
                focusedWps = d.getCustomWaypoints();
                focusedPatrolMode = d.getCustomPatrolMode();
                focusedPatrolIdx = d.getCustomWaypointIndex();
            }
        }
        boolean pilotOwnedByViewer = false;
        if (vs.remotePilotDroneUuid != null) {
            LivingEntity pEnt = BodycamServerManager.findLivingTarget(server, vs.remotePilotDroneUuid);
            if (pEnt instanceof AioSecurityDroneEntity d && viewer.getUUID().equals(d.getActivePilotUuid())) {
                pilotOwnedByViewer = true;
            } else {
                vs.remotePilotDroneUuid = null;
            }
        }

        // Storage Drive snapshots & patrol presets
        ItemStack driveStack = inventory.getItem(SLOT_STORAGE_DRIVE);
        boolean driveInserted = driveStack.getItem() instanceof ItemDiskDriveItem;
        int snapCap = 0;
        List<TacticalTableSyncPayload.SnapshotMeta> snapMetas = new ArrayList<>();
        List<String> presetNames = new ArrayList<>();
        String selSnapId = "";
        int selW = 0;
        int selH = 0;
        byte[] selBytes = new byte[0];

        if (driveInserted) {
            ItemDiskDriveItem driveItem = (ItemDiskDriveItem) driveStack.getItem();
            snapCap = SurveillanceSnapshotData.getDriveSnapshotCapacity(driveItem, ServerConfig.getSurveillanceMaxSnapshotsPerDrive());
            SurveillanceSnapshotData data = driveStack.getOrDefault(ModDataComponents.SURVEILLANCE_SNAPSHOTS.get(), SurveillanceSnapshotData.EMPTY);
            for (var s : data.snapshots()) {
                snapMetas.add(new TacticalTableSyncPayload.SnapshotMeta(
                        s.id(), s.timestampMs(), s.dimension(),
                        s.x(), s.y(), s.z(),
                        s.sourceKind(), s.sourceName(), s.visionMode(), s.targetSummary()
                ));
                if (vs.dirtySnapshotPixels && s.id().equals(vs.selectedSnapshotId)) {
                    selSnapId = s.id();
                    selW = s.width();
                    selH = s.height();
                    selBytes = s.decodeRgb565();
                }
            }
            for (var p : data.patrolPresets()) {
                presetNames.add(p.name());
            }
            vs.dirtySnapshotPixels = false;
        }

        TacticalTableSyncPayload payload = new TacticalTableSyncPayload(
                worldPosition,
                storedEnergy,
                MAX_ENERGY,
                lastFeDrawPerTick,
                maxGrid,
                vs.calloutsEnabled,
                vs.focusedUuid != null ? vs.focusedUuid : TacticalTableSyncPayload.ZERO_UUID,
                vs.remotePilotDroneUuid != null ? vs.remotePilotDroneUuid : TacticalTableSyncPayload.ZERO_UUID,
                pilotOwnedByViewer,
                anyAlert,
                alertUuid,
                alertSourceName,
                chInfos,
                frames,
                focusedWps,
                focusedPatrolMode,
                focusedPatrolIdx,
                driveInserted,
                snapCap,
                snapMetas,
                presetNames,
                selSnapId,
                selW,
                selH,
                selBytes
        );
        PacketDistributor.sendToPlayer(viewer, payload);
    }

    private static TacticalTableSyncPayload.GridStreamFrame inactiveFrame(int slot, String reason) {
        return new TacticalTableSyncPayload.GridStreamFrame(
                slot, false, reason, -1, TacticalTableSyncPayload.ZERO_UUID,
                "UNIT", "", "", 0, 0, 0, 0, 0, 1.6F, -1.0F, 0, 0, 1,
                false, false, 0, 0, 0, 0, "—", 0, false, false, false, 0, 0, 0, 0, 0, new int[0]
        );
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", storedEnergy);
        if (ownerUuid != null) {
            output.putString("OwnerUUID", ownerUuid.toString());
        }
        ContainerHelper.saveAllItems(output, inventory.getItems());
        if (!motionArmedChannels.isEmpty()) {
            ValueOutput.TypedOutputList<String> list = output.list("MotionArmed", com.mojang.serialization.Codec.STRING);
            for (UUID u : motionArmedChannels) {
                list.add(u.toString());
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        storedEnergy = Mth.clamp(input.getIntOr("StoredEnergy", 0), 0, MAX_ENERGY);
        String ownerStr = input.getStringOr("OwnerUUID", "");
        if (!ownerStr.isEmpty()) {
            try {
                ownerUuid = UUID.fromString(ownerStr);
            } catch (IllegalArgumentException ignored) {}
        }
        ContainerHelper.loadAllItems(input, inventory.getItems());
        motionArmedChannels.clear();
        input.list("MotionArmed", com.mojang.serialization.Codec.STRING).ifPresent(list -> {
            for (String s : list) {
                try {
                    motionArmedChannels.add(UUID.fromString(s));
                } catch (IllegalArgumentException ignored) {}
            }
        });
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.aioterminalmod.aio_tactical_table");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new AioTacticalTableMenu(containerId, playerInventory, this);
    }
}
