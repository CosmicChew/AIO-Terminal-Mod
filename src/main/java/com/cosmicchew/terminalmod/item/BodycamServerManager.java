package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.block.entity.AioSpaceElevatorControllerBlockEntity;
import com.cosmicchew.terminalmod.block.entity.HolographicProjectorPylonBlockEntity;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity;
import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.cosmicchew.terminalmod.entity.MekFollowerEntity;
import com.cosmicchew.terminalmod.mobgrind.DynamicMobCatalog;
import com.cosmicchew.terminalmod.network.BodycamActionPayload;
import com.cosmicchew.terminalmod.network.BodycamFeedSyncPayload;
import com.cosmicchew.terminalmod.network.BodycamRelayFramePayload;
import com.cosmicchew.terminalmod.network.PipBandwidthGovernor;
import com.cosmicchew.terminalmod.network.SyncBodycamRelayDemandPayload;
import com.cosmicchew.terminalmod.security.BodycamConsentSavedData;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-authoritative surveillance hub for both the AIO Mek Suit Helmet Tactical Bodycam
 * and the AIO Tactical Table multi-feed grid.
 * Handles unified channel discovery (Squad-Linked Players -> AIO Mek Followers -> Scout Drones),
 * range/relay/cross-dimensional checks, continuous FE upkeep, throttled server-side motion detection,
 * and PipBandwidthGovernor budgets.
 */
public final class BodycamServerManager {
    private static final int RELAY_SCAN_RADIUS_CHUNKS = 3; // 48 blocks around viewer/table or target
    private static final int RELAY_CACHE_TICKS = 20;
    public static final int REMOTE_FRAME_W = 24;
    public static final int REMOTE_FRAME_H = 14;
    public static final int DEFAULT_RELAY_CAPTURE_W = 256;
    public static final int DEFAULT_RELAY_CAPTURE_H = 144;
    private static final long MOTION_ALERT_BANNER_TICKS = 100L; // 5s active banner

    /** Wired on Dist.CLIENT for optional singleplayer solo-testing self-preview. */
    public static volatile java.util.function.BooleanSupplier selfPreviewAllowed = () -> false;

    public record DiscoveredChannel(
            UUID entityUuid,
            String sourceKind,
            String displayName,
            boolean dimensionalAllowed,
            @Nullable LivingEntity liveEntity
    ) {}

    public record RangeCheckResult(
            boolean inRange,
            String failureReason,
            boolean sameDimension,
            boolean crossDimensionalLink,
            float distance,
            int signalStrength
    ) {}

    private static final class RelayStatus {
        int localRelayCount = 0;
        boolean hasSubspaceRelay = false;
        long lastScanTick = Long.MIN_VALUE;
    }

    private static final class MotionChannelState {
        long lastScanTick = Long.MIN_VALUE;
        long lastAlertTriggeredTick = Long.MIN_VALUE;
        long alertExpiresTick = Long.MIN_VALUE;
        String lastThreatName = "";
    }

    private static final class PlayerAlertMemory {
        @Nullable UUID lastAlertTargetUuid = null;
        String lastAlertSourceName = "";
        long alertExpiresTick = Long.MIN_VALUE;
    }

    private record RelayDemandState(boolean active, int maxFps, int width, int height) {}

    private static final class BodycamSession {
        final UUID viewerUuid;
        UUID targetUuid;
        String lastDimension;
        boolean remoteRelayActive;
        long lastUpdatedTick;

        BodycamSession(UUID viewerUuid, UUID targetUuid, String lastDimension, boolean remoteRelayActive, long lastUpdatedTick) {
            this.viewerUuid = viewerUuid;
            this.targetUuid = targetUuid;
            this.lastDimension = lastDimension;
            this.remoteRelayActive = remoteRelayActive;
            this.lastUpdatedTick = lastUpdatedTick;
        }
    }

    private static final Map<UUID, BodycamSession> ACTIVE_SESSIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, java.util.Set<UUID>> TABLE_RELAY_SUBSCRIPTIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, RelayDemandState> ACTIVE_RELAY_DEMAND = new ConcurrentHashMap<>();
    private static final Map<UUID, RelayStatus> RELAY_CACHE = new ConcurrentHashMap<>();
    private static final Map<UUID, MotionChannelState> MOTION_STATES = new ConcurrentHashMap<>();
    private static final Map<UUID, PlayerAlertMemory> PLAYER_ALERTS = new ConcurrentHashMap<>();

    public enum ConsentRequestResult {
        ALREADY_AUTHORIZED,
        REQUEST_SENT,
        BLOCKED_PVP,
        COOLDOWN,
        INVALID
    }

    private record PendingConsentRequest(UUID viewerUuid, String viewerName, UUID targetUuid, long expiresAtMs) {}

    private static final long PVP_COMBAT_WINDOW_MS = 15_000L;
    private static final long REQUEST_COOLDOWN_MS = 10_000L;
    private static final Map<UUID, Map<UUID, PendingConsentRequest>> PENDING_CONSENT_REQUESTS = new ConcurrentHashMap<>();
    private static final Map<String, Long> CONSENT_REQUEST_COOLDOWNS = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> LAST_PVP_DAMAGE_MS = new ConcurrentHashMap<>();

    private BodycamServerManager() {}

    public static String classifySourceKind(@Nullable LivingEntity entity) {
        if (entity instanceof Player) return "PLAYER";
        if (entity instanceof MekFollowerEntity) return "MEK";
        if (entity instanceof AioSecurityDroneEntity) return "DRONE";
        if (entity instanceof AioConstructorRobotEntity) return "ROBOT";
        return "UNIT";
    }

    /**
     * Prunes any invalid or legacy non-squad entries (e.g. vanilla/modded passive or hostile mobs,
     * self-UUIDs, or unsupported kinds) from a {@link BodycamLinkData} payload on the server.
     */
    public static BodycamLinkData pruneInvalidCardTargets(
            @Nullable MinecraftServer server,
            @Nullable ServerPlayer viewer,
            BodycamLinkData data
    ) {
        if (data == null || data.targets().isEmpty()) return data != null ? data : BodycamLinkData.EMPTY;
        List<BodycamLinkData.TargetEntry> valid = new ArrayList<>(data.targets().size());
        boolean changed = false;
        for (BodycamLinkData.TargetEntry entry : data.targets()) {
            if (entry == null || entry.entityUuid() == null
                    || !NetworkSecurityHelper.isValidSquadLinkKind(entry.entityKind())) {
                changed = true;
                continue;
            }
            if (viewer != null && entry.entityUuid().equals(viewer.getUUID())) {
                changed = true;
                continue;
            }
            if (server != null) {
                LivingEntity live = findLivingTarget(server, entry.entityUuid());
                if (live != null) {
                    if (!NetworkSecurityHelper.isValidSquadLinkEntityType(live)) {
                        changed = true;
                        continue;
                    }
                    if (viewer != null && !NetworkSecurityHelper.canStreamBodycamTarget(viewer, live)) {
                        changed = true;
                        continue;
                    }
                }
            }
            valid.add(entry);
        }
        return changed ? data.withFilteredTargets(valid) : data;
    }

    /**
     * Builds the unified, deduplicated, authorized channel roster for a player in deterministic order:
     * 1) Squad-Linked Players (from Squad Link Cards)
     * 2) Owned/Allied Active AIO Mek Followers
     * 3) Owned/Allied Active Scout / Security Drones
     */
    public static List<DiscoveredChannel> discoverChannels(
            ServerPlayer viewer,
            List<BodycamLinkData.TargetEntry> cardTargets,
            boolean hasDimensionalCard
    ) {
        return discoverChannels(viewer, cardTargets, hasDimensionalCard, true);
    }

    public static List<DiscoveredChannel> discoverChannels(
            ServerPlayer viewer,
            List<BodycamLinkData.TargetEntry> cardTargets,
            boolean hasDimensionalCard,
            boolean includeSelf
    ) {
        if (viewer == null) return List.of();
        MinecraftServer server = viewer.level().getServer();
        if (server == null) return List.of();

        Map<UUID, DiscoveredChannel> players = new LinkedHashMap<>();
        Map<UUID, DiscoveredChannel> meks = new LinkedHashMap<>();
        Map<UUID, DiscoveredChannel> drones = new LinkedHashMap<>();

        // 0. Optional self channel (Tactical Table or explicit solo-testing self-preview)
        if (includeSelf) {
            players.put(viewer.getUUID(), new DiscoveredChannel(
                    viewer.getUUID(),
                    "PLAYER",
                    viewer.getDisplayName().getString(),
                    true,
                    viewer
            ));
        }

        // 1. Card-linked targets (Squad Link Cards — strictly validated against squad whitelist)
        if (cardTargets != null) {
            for (BodycamLinkData.TargetEntry entry : cardTargets) {
                if (entry == null || entry.entityUuid() == null) continue;
                if (entry.entityUuid().equals(viewer.getUUID())) continue;
                if (!NetworkSecurityHelper.isValidSquadLinkKind(entry.entityKind())) continue;

                LivingEntity live = findLivingTarget(server, entry.entityUuid());
                if (live != null) {
                    if (!NetworkSecurityHelper.canStreamBodycamTarget(viewer, live)) {
                        continue;
                    }
                }
                String kind = live != null ? classifySourceKind(live)
                        : normalizeKind(entry.entityKind());
                String name = live != null ? live.getDisplayName().getString() : entry.displayName();
                DiscoveredChannel ch = new DiscoveredChannel(entry.entityUuid(), kind, name, hasDimensionalCard, live);
                switch (kind) {
                    case "PLAYER" -> players.putIfAbsent(entry.entityUuid(), ch);
                    case "MEK" -> meks.putIfAbsent(entry.entityUuid(), ch);
                    case "DRONE" -> drones.putIfAbsent(entry.entityUuid(), ch);
                    default -> {} // Reject any non-squad entity kind
                }
            }
        }

        // 1b. Biometric Access Cards carried in viewer inventory (online & authorized targets)
        var inv = viewer.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack cardStack = inv.getItem(i);
            if (cardStack.getItem() instanceof AccessCardItem && AccessCardItem.isBound(cardStack)) {
                UUID boundUuid = AccessCardItem.getBoundUUID(cardStack);
                if (boundUuid == null || boundUuid.equals(viewer.getUUID()) || players.containsKey(boundUuid)) continue;
                ServerPlayer targetPlayer = server.getPlayerList().getPlayer(boundUuid);
                if (targetPlayer != null && targetPlayer.isAlive()
                        && NetworkSecurityHelper.canStreamBodycamTarget(viewer, targetPlayer)) {
                    players.put(boundUuid, new DiscoveredChannel(
                            boundUuid, "PLAYER", targetPlayer.getDisplayName().getString(), hasDimensionalCard, targetPlayer
                    ));
                }
            }
        }

        // 2. Auto-discover owned & allied active AIO Mek Followers and Scout/Security Drones
        for (ServerLevel sl : server.getAllLevels()) {
            for (Entity e : sl.getAllEntities()) {
                if (!e.isAlive() || e.isRemoved()) continue;
                if (e instanceof MekFollowerEntity mek) {
                    if (NetworkSecurityHelper.canStreamBodycamTarget(viewer, mek)) {
                        meks.putIfAbsent(mek.getUUID(), new DiscoveredChannel(
                                mek.getUUID(), "MEK", mek.getDisplayName().getString(), hasDimensionalCard, mek
                        ));
                    }
                } else if (e instanceof AioSecurityDroneEntity drone) {
                    if (drone.canAccess(viewer) || NetworkSecurityHelper.canStreamBodycamTarget(viewer, drone)) {
                        drones.putIfAbsent(drone.getUUID(), new DiscoveredChannel(
                                drone.getUUID(), "DRONE", drone.getDisplayName().getString(), hasDimensionalCard, drone
                        ));
                    }
                }
            }
        }

        List<DiscoveredChannel> combined = new ArrayList<>(players.size() + meks.size() + drones.size());
        combined.addAll(players.values());
        combined.addAll(meks.values());
        combined.addAll(drones.values());
        return combined;
    }

    private static boolean isSelfPreviewAllowed(ServerPlayer viewer) {
        if (viewer == null) return false;
        MinecraftServer server = viewer.level().getServer();
        return server != null && server.isSingleplayer() && selfPreviewAllowed.getAsBoolean();
    }

    private static void enterStandbyNoSquad(ServerPlayer player) {
        shutOffFeed(player, "STANDBY — NO SQUAD SIGNALS", false);
        player.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.no_squad_signals")
                .withStyle(ChatFormatting.YELLOW));
    }

    private static String normalizeKind(String raw) {
        if (raw == null) return "UNIT";
        String u = raw.toUpperCase(java.util.Locale.ROOT);
        if (u.contains("PLAYER")) return "PLAYER";
        if (u.contains("MEK")) return "MEK";
        if (u.contains("DRONE")) return "DRONE";
        return "UNIT";
    }

    public static void handleClientAction(ServerPlayer player, BodycamActionPayload payload) {
        if (player == null || player.level().isClientSide()) return;
        if (!PipBandwidthGovernor.allowC2SAction(player.getUUID())) return;

        if (payload.action() == BodycamActionPayload.ACTION_REVOKE_ALL) {
            int count = revokeBodycamConsent(player, null);
            if (count == 0) {
                player.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.revoke_none")
                        .withStyle(ChatFormatting.GRAY));
            }
            return;
        }

        if (!ServerConfig.isBodycamEnabled()) {
            shutOffFeed(player, "DISABLED BY SERVER", true);
            return;
        }

        ItemStack helmet = getEquippedMekHelmet(player);
        if (helmet.isEmpty()) {
            shutOffFeed(player, "NO MEK HELMET", true);
            return;
        }

        MekSuitUpgradeData upgrades = AioMekArmorItem.getUpgradeData(helmet);
        if (!upgrades.isInstalled(MekSuitUpgrade.TACTICAL_BODYCAM)) {
            shutOffFeed(player, "NO BODYCAM CHIP", true);
            return;
        }

        BodycamLinkData rawLinkData = AioMekArmorItem.getBodycamLinkData(helmet);
        BodycamLinkData linkData = pruneInvalidCardTargets(player.level().getServer(), player, rawLinkData);
        if (!linkData.equals(rawLinkData)) {
            AioMekArmorItem.setBodycamLinkData(helmet, linkData);
        }
        List<DiscoveredChannel> channels = discoverChannels(
                player,
                linkData.targets(),
                linkData.cardInstalled() && linkData.dimensional(),
                isSelfPreviewAllowed(player)
        );
        if (channels.isEmpty()) {
            enterStandbyNoSquad(player);
            return;
        }

        switch (payload.action()) {
            case BodycamActionPayload.ACTION_TOGGLE_FEED -> {
                boolean nextActive = !linkData.feedActive();
                if (nextActive && !upgrades.isEnabled(MekSuitUpgrade.TACTICAL_BODYCAM)) {
                    AioMekArmorItem.setUpgradeData(helmet, upgrades.withEnabled(MekSuitUpgrade.TACTICAL_BODYCAM, true));
                }
                BodycamLinkData updated = linkData.withFeedActive(nextActive);
                AioMekArmorItem.setBodycamLinkData(helmet, updated);
                if (!nextActive) {
                    BodycamSession prev = ACTIVE_SESSIONS.remove(player.getUUID());
                    if (prev != null) {
                        updateRelayDemand(player.level().getServer(), prev.targetUuid);
                    }
                    PacketDistributor.sendToPlayer(player, BodycamFeedSyncPayload.inactive("OFFLINE"));
                    player.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.feed_off")
                            .withStyle(ChatFormatting.GRAY));
                } else {
                    player.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.feed_on")
                            .withStyle(ChatFormatting.AQUA));
                    evaluateAndSync(player, helmet, updated, channels, true);
                }
            }
            case BodycamActionPayload.ACTION_CYCLE_CHANNEL -> {
                int delta = payload.value() < 0 ? -1 : 1;
                int n = channels.size();
                int nextIdx = ((linkData.activeIndex() + delta) % n + n) % n;
                BodycamLinkData updated = linkData.withActiveIndex(nextIdx);
                if (!updated.feedActive()) {
                    if (!upgrades.isEnabled(MekSuitUpgrade.TACTICAL_BODYCAM)) {
                        AioMekArmorItem.setUpgradeData(helmet, upgrades.withEnabled(MekSuitUpgrade.TACTICAL_BODYCAM, true));
                    }
                    updated = updated.withFeedActive(true);
                }
                AioMekArmorItem.setBodycamLinkData(helmet, updated);
                evaluateAndSync(player, helmet, updated, channels, true);
            }
            case BodycamActionPayload.ACTION_CYCLE_VISION -> {
                BodycamVisionMode next = payload.value() < 0
                        ? linkData.getVisionModeEnum().previous()
                        : linkData.getVisionModeEnum().next();
                BodycamLinkData updated = linkData.withVisionMode(next);
                AioMekArmorItem.setBodycamLinkData(helmet, updated);
                player.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.vision_mode", next.getDisplayName())
                        .withStyle(next.getChatColor()));
                if (updated.feedActive()) {
                    evaluateAndSync(player, helmet, updated, channels, true);
                }
            }
            case BodycamActionPayload.ACTION_CYCLE_ZOOM -> {
                int nextZoom = BodycamLinkData.nextZoom(linkData.zoomLevel());
                BodycamLinkData updated = linkData.withZoomLevel(nextZoom);
                AioMekArmorItem.setBodycamLinkData(helmet, updated);
                player.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.zoom_level", nextZoom)
                        .withStyle(ChatFormatting.AQUA));
                if (updated.feedActive()) {
                    evaluateAndSync(player, helmet, updated, channels, true);
                }
            }
            case BodycamActionPayload.ACTION_JUMP_ALERT -> {
                PlayerAlertMemory mem = PLAYER_ALERTS.get(player.getUUID());
                if (mem == null || mem.lastAlertTargetUuid == null) {
                    player.sendOverlayMessage(Component.literal("No active motion alert to jump to.").withStyle(ChatFormatting.GRAY));
                    return;
                }
                int foundIdx = -1;
                for (int i = 0; i < channels.size(); i++) {
                    if (channels.get(i).entityUuid().equals(mem.lastAlertTargetUuid)) {
                        foundIdx = i;
                        break;
                    }
                }
                if (foundIdx < 0) {
                    player.sendOverlayMessage(Component.literal("Alerted feed source is no longer available.").withStyle(ChatFormatting.RED));
                    return;
                }
                if (!upgrades.isEnabled(MekSuitUpgrade.TACTICAL_BODYCAM)) {
                    AioMekArmorItem.setUpgradeData(helmet, upgrades.withEnabled(MekSuitUpgrade.TACTICAL_BODYCAM, true));
                }
                BodycamLinkData updated = linkData.withActiveIndex(foundIdx).withFeedActive(true);
                AioMekArmorItem.setBodycamLinkData(helmet, updated);
                player.sendOverlayMessage(Component.literal("Switched HUD to alerted feed: " + channels.get(foundIdx).displayName())
                        .withStyle(ChatFormatting.GOLD));
                evaluateAndSync(player, helmet, updated, channels, true);
            }
            case BodycamActionPayload.ACTION_TOGGLE_MOTION_ARM -> {
                int idx = Mth.clamp(linkData.activeIndex(), 0, channels.size() - 1);
                DiscoveredChannel activeCh = channels.get(idx);
                BodycamLinkData updated = linkData.withToggledMotionArmed(activeCh.entityUuid());
                AioMekArmorItem.setBodycamLinkData(helmet, updated);
                boolean nowArmed = updated.isMotionArmed(activeCh.entityUuid());
                player.sendOverlayMessage(Component.literal("Motion Alert [" + activeCh.displayName() + "]: " + (nowArmed ? "ARMED" : "DISARMED"))
                        .withStyle(nowArmed ? ChatFormatting.GOLD : ChatFormatting.GRAY));
                if (updated.feedActive()) {
                    evaluateAndSync(player, helmet, updated, channels, true);
                }
            }
            case BodycamActionPayload.ACTION_TOGGLE_CALLOUTS -> {
                BodycamLinkData updated = linkData.withCalloutsEnabled(!linkData.calloutsEnabled());
                AioMekArmorItem.setBodycamLinkData(helmet, updated);
                player.sendOverlayMessage(Component.literal("Tactical Callouts: " + (updated.calloutsEnabled() ? "ON" : "OFF"))
                        .withStyle(updated.calloutsEnabled() ? ChatFormatting.AQUA : ChatFormatting.GRAY));
                if (updated.feedActive()) {
                    evaluateAndSync(player, helmet, updated, channels, true);
                }
            }
            default -> {}
        }
    }

    /**
     * Server-validated action invoked by the AIO Tactical Table "[PIN TO HELMET]" button.
     */
    public static boolean pinFeedToHelmet(ServerPlayer player, UUID targetUuid, int visionMode, int zoomLevel) {
        if (player == null || targetUuid == null || player.level().isClientSide()) return false;
        ItemStack helmet = getEquippedMekHelmet(player);
        if (helmet.isEmpty()) {
            player.sendOverlayMessage(Component.literal("Equip an AIO Mek Suit Helmet with a Tactical Bodycam Chip to pin feeds.").withStyle(ChatFormatting.RED));
            return false;
        }
        MekSuitUpgradeData upgrades = AioMekArmorItem.getUpgradeData(helmet);
        if (!upgrades.isInstalled(MekSuitUpgrade.TACTICAL_BODYCAM)) {
            player.sendOverlayMessage(Component.literal("Install a Tactical Bodycam Chip in your AIO Mek Suit Helmet first.").withStyle(ChatFormatting.RED));
            return false;
        }
        if (!upgrades.isEnabled(MekSuitUpgrade.TACTICAL_BODYCAM)) {
            AioMekArmorItem.setUpgradeData(helmet, upgrades.withEnabled(MekSuitUpgrade.TACTICAL_BODYCAM, true));
        }

        BodycamLinkData linkData = AioMekArmorItem.getBodycamLinkData(helmet);
        MinecraftServer server = player.level().getServer();
        LivingEntity live = server != null ? findLivingTarget(server, targetUuid) : null;
        if (live == null || !live.isAlive() || !NetworkSecurityHelper.canStreamBodycamTarget(player, live)) {
            return false;
        }
        boolean helmetDimAllowed = linkData.cardInstalled() && linkData.dimensional();
        RangeCheckResult range = checkRelayAndRange(
                (ServerLevel) player.level(), player.blockPosition(), player.getUUID(),
                live, helmetDimAllowed, player.level().getGameTime()
        );
        if (!range.inRange()) {
            player.sendOverlayMessage(Component.literal("Cannot pin feed to Helmet HUD: " + range.failureReason())
                    .withStyle(ChatFormatting.RED));
            return false;
        }

        List<DiscoveredChannel> channels = discoverChannels(
                player,
                linkData.targets(),
                helmetDimAllowed
        );
        int idx = -1;
        for (int i = 0; i < channels.size(); i++) {
            if (channels.get(i).entityUuid().equals(targetUuid)) {
                idx = i;
                break;
            }
        }
        BodycamLinkData updated = linkData;
        if (idx < 0) {
            // Add to helmet targets so pinned Squad Link Card feeds from the Tactical Table remain routable
            BodycamLinkData.TargetEntry entry = new BodycamLinkData.TargetEntry(
                    targetUuid,
                    live.getDisplayName().getString(),
                    classifySourceKind(live),
                    live.level().dimension().identifier().toString()
            );
            updated = updated.withAddedOrUpdatedTarget(entry);
            channels = discoverChannels(player, updated.targets(), helmetDimAllowed);
            for (int i = 0; i < channels.size(); i++) {
                if (channels.get(i).entityUuid().equals(targetUuid)) {
                    idx = i;
                    break;
                }
            }
        }
        updated = updated
                .withActiveIndex(Math.max(0, idx))
                .withVisionMode(BodycamVisionMode.fromOrdinal(visionMode))
                .withZoomLevel(zoomLevel)
                .withFeedActive(true);
        AioMekArmorItem.setBodycamLinkData(helmet, updated);
        evaluateAndSync(player, helmet, updated, channels, true);
        player.sendOverlayMessage(Component.literal("Pinned feed to Mek Helmet HUD: " + live.getDisplayName().getString())
                .withStyle(ChatFormatting.AQUA));
        return true;
    }

    /**
     * Called once per server tick from {@link MekSuitEventHandler} for every online player.
     */
    public static void tickServerPlayer(ServerPlayer player) {
        if (player == null || player.level().isClientSide()) return;
        UUID uuid = player.getUUID();
        boolean hadSession = ACTIVE_SESSIONS.containsKey(uuid);

        ItemStack helmet = getEquippedMekHelmet(player);
        if (helmet.isEmpty()) {
            if (hadSession) {
                shutOffFeed(player, "HELMET UNEQUIPPED", true);
            }
            return;
        }

        MekSuitUpgradeData upgrades = AioMekArmorItem.getUpgradeData(helmet);
        BodycamLinkData rawLinkData = AioMekArmorItem.getBodycamLinkData(helmet);
        BodycamLinkData linkData = pruneInvalidCardTargets(player.level().getServer(), player, rawLinkData);
        if (!linkData.equals(rawLinkData)) {
            AioMekArmorItem.setBodycamLinkData(helmet, linkData);
        }
        boolean wantsStream = linkData.feedActive();

        if (!wantsStream && !hadSession) {
            // Still scan armed motion channels quietly at throttled intervals if chip is enabled
            if (ServerConfig.isBodycamEnabled()
                    && upgrades.isInstalled(MekSuitUpgrade.TACTICAL_BODYCAM)
                    && upgrades.isEnabled(MekSuitUpgrade.TACTICAL_BODYCAM)
                    && !linkData.motionArmedUuids().isEmpty()) {
                scanArmedHelmetChannels(player, linkData);
            }
            return;
        }

        if (!ServerConfig.isBodycamEnabled()) {
            shutOffFeed(player, "DISABLED BY SERVER", true);
            return;
        }
        if (!upgrades.isInstalled(MekSuitUpgrade.TACTICAL_BODYCAM) || !upgrades.isEnabled(MekSuitUpgrade.TACTICAL_BODYCAM)) {
            shutOffFeed(player, "MODULE OFF", hadSession);
            return;
        }
        if (!wantsStream) {
            BodycamSession prev = ACTIVE_SESSIONS.remove(uuid);
            if (prev != null) {
                updateRelayDemand(player.level().getServer(), prev.targetUuid);
            }
            PacketDistributor.sendToPlayer(player, BodycamFeedSyncPayload.inactive(""));
            return;
        }

        List<DiscoveredChannel> channels = discoverChannels(
                player,
                linkData.targets(),
                linkData.cardInstalled() && linkData.dimensional(),
                isSelfPreviewAllowed(player)
        );
        if (channels.isEmpty()) {
            enterStandbyNoSquad(player);
            return;
        }

        scanArmedHelmetChannels(player, linkData);
        evaluateAndSync(player, helmet, linkData, channels, false);
    }

    private static void scanArmedHelmetChannels(ServerPlayer viewer, BodycamLinkData linkData) {
        MinecraftServer server = viewer.level().getServer();
        if (server == null) return;
        long gameTick = viewer.level().getGameTime();
        for (UUID armedUuid : linkData.motionArmedUuids()) {
            LivingEntity target = findLivingTarget(server, armedUuid);
            if (target == null || !target.isAlive() || !(target.level() instanceof ServerLevel targetLevel)) continue;
            if (!NetworkSecurityHelper.canStreamBodycamTarget(viewer, target)) continue;
            if (evaluateMotionDetection(viewer, target, targetLevel, gameTick)) {
                recordPlayerAlert(viewer.getUUID(), armedUuid, target.getDisplayName().getString(), gameTick);
            }
        }
    }

    public static void recordPlayerAlert(UUID viewerUuid, UUID sourceUuid, String sourceName, long gameTick) {
        if (viewerUuid == null || sourceUuid == null) return;
        PlayerAlertMemory mem = PLAYER_ALERTS.computeIfAbsent(viewerUuid, k -> new PlayerAlertMemory());
        mem.lastAlertTargetUuid = sourceUuid;
        mem.lastAlertSourceName = sourceName != null ? sourceName : "CAM";
        mem.alertExpiresTick = gameTick + MOTION_ALERT_BANNER_TICKS;
    }

    public static boolean isChannelAlertActive(UUID sourceUuid, long gameTick) {
        if (sourceUuid == null) return false;
        MotionChannelState st = MOTION_STATES.get(sourceUuid);
        return st != null && gameTick <= st.alertExpiresTick;
    }

    /**
     * Server-authoritative motion detection evaluation on a camera source (Player / Mek Follower / Scout Drone).
     * Runs at throttled interval ({@code surveillanceMotionScanIntervalTicks}) with per-channel alert cooldown.
     * Returns true when a fresh motion alert triggers or while the alert banner window is active.
     */
    public static boolean evaluateMotionDetection(ServerPlayer viewer, LivingEntity source, ServerLevel targetLevel, long gameTick) {
        if (viewer == null || source == null || targetLevel == null || !source.isAlive()) return false;
        MotionChannelState st = MOTION_STATES.computeIfAbsent(source.getUUID(), k -> new MotionChannelState());

        int scanInterval = ServerConfig.getSurveillanceMotionScanIntervalTicks();
        if ((gameTick - st.lastScanTick) < scanInterval) {
            return gameTick <= st.alertExpiresTick;
        }
        st.lastScanTick = gameTick;

        int cooldown = ServerConfig.getSurveillanceMotionAlertCooldownTicks();
        if ((gameTick - st.lastAlertTriggeredTick) < cooldown) {
            return gameTick <= st.alertExpiresTick;
        }

        int radius = ServerConfig.getSurveillanceMotionDetectRadius();
        Vec3 camPos = computeCameraOrigin(source);
        Vec3 camLook = Vec3.directionFromRotation(source.getXRot(), source.getYHeadRot()).normalize();
        AABB scanBox = new AABB(camPos.x - radius, camPos.y - radius * 0.6, camPos.z - radius,
                camPos.x + radius, camPos.y + radius * 0.6, camPos.z + radius);

        List<LivingEntity> candidates = targetLevel.getEntitiesOfClass(LivingEntity.class, scanBox,
                e -> e.isAlive() && !e.isSpectator() && e != source && isHostileOrUnalliedForSurveillance(viewer, source, e));

        for (LivingEntity cand : candidates) {
            Vec3 toCand = cand.getEyePosition().subtract(camPos);
            double distSq = toCand.lengthSqr();
            if (distSq > (double) radius * radius || distSq < 0.25) continue;

            // Check forward detection cone (~120 deg FOV -> dot > 0.35) or close proximity (< 6m)
            double dot = toCand.normalize().dot(camLook);
            if (dot < 0.35 && distSq > 36.0) continue;

            // Require actual movement or close threat presence
            double speedSq = cand.getDeltaMovement().lengthSqr();
            boolean moving = speedSq > 0.0004 || cand.walkAnimation.speed() > 0.05F || distSq < 64.0;
            if (!moving) continue;

            // Visual line-of-sight check
            HitResult clip = targetLevel.clip(new ClipContext(
                    camPos, cand.getEyePosition(), ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, source
            ));
            if (clip.getType() != HitResult.Type.MISS) continue;

            st.lastAlertTriggeredTick = gameTick;
            st.alertExpiresTick = gameTick + MOTION_ALERT_BANNER_TICKS;
            st.lastThreatName = cand.getDisplayName().getString();
            return true;
        }
        return gameTick <= st.alertExpiresTick;
    }

    public static boolean isHostileOrUnalliedForSurveillance(ServerPlayer viewer, LivingEntity source, LivingEntity candidate) {
        if (candidate == null || candidate == source || candidate == viewer) return false;
        if (source instanceof AioSecurityDroneEntity drone && drone.isAlliedEntity(candidate)) return false;
        if (candidate instanceof MekFollowerEntity mek && viewer.getUUID().equals(mek.getOwnerUUID())) return false;
        if (candidate instanceof AioSecurityDroneEntity d && viewer.getUUID().equals(d.getOwnerUUID())) return false;
        if (candidate instanceof AioConstructorRobotEntity bot && viewer.getUUID().equals(bot.getOwnerUUID())) return false;
        if (candidate instanceof Player p) {
            if (p.isCreative() || p.isSpectator()) return false;
            return !NetworkSecurityHelper.canStreamBodycamTarget(viewer, p);
        }
        return candidate instanceof Monster || candidate instanceof Enemy || DynamicMobCatalog.isHostileMob(candidate);
    }

    private static void evaluateAndSync(
            ServerPlayer viewer,
            ItemStack helmet,
            BodycamLinkData linkData,
            List<DiscoveredChannel> channels,
            boolean forceSync
    ) {
        int clampedIdx = Mth.clamp(linkData.activeIndex(), 0, channels.size() - 1);
        DiscoveredChannel channel = channels.get(clampedIdx);
        LivingEntity target = channel.liveEntity();
        if (target == null || !target.isAlive() || target.isRemoved()) {
            MinecraftServer server = viewer.level().getServer();
            if (server != null) {
                target = findLivingTarget(server, channel.entityUuid());
            }
        }
        if (target == null || !target.isAlive() || target.isRemoved()) {
            shutOffFeed(viewer, "TARGET OFFLINE", true);
            return;
        }
        if (target.getUUID().equals(viewer.getUUID()) && !isSelfPreviewAllowed(viewer)) {
            enterStandbyNoSquad(viewer);
            return;
        }

        if (!NetworkSecurityHelper.canStreamBodycamTarget(viewer, target)) {
            shutOffFeed(viewer, "UNAUTHORIZED", true);
            return;
        }

        ServerLevel viewerLevel = (ServerLevel) viewer.level();
        ServerLevel targetLevel = (ServerLevel) target.level();
        long gameTick = viewerLevel.getGameTime();

        RangeCheckResult range = checkRelayAndRange(
                viewerLevel, viewer.blockPosition(), viewer.getUUID(),
                target, channel.dimensionalAllowed(), gameTick
        );
        if (!range.inRange()) {
            shutOffFeed(viewer, range.failureReason(), true);
            return;
        }

        // Continuous server-authoritative FE upkeep drain (batched every 10 ticks to avoid per-tick armor component churn)
        int baseFe = ServerConfig.getBodycamFePerTick();
        int fePerTick = range.sameDimension()
                ? baseFe
                : (int) Math.round(baseFe * ServerConfig.getBodycamCrossDimFeMultiplier());
        if (!viewer.getAbilities().instabuild && fePerTick > 0) {
            if (AioMekArmorItem.getTotalSuitEnergy(viewer) < fePerTick) {
                shutOffFeed(viewer, "LOW POWER", true);
                return;
            }
            if (viewer.tickCount % 10 == 0 && viewer.containerMenu.getCarried().isEmpty()) {
                int batchCost = fePerTick * 10;
                int drained = AioMekArmorItem.consumeSuitEnergy(viewer, batchCost);
                if (drained < fePerTick) {
                    shutOffFeed(viewer, "LOW POWER", true);
                    return;
                }
            }
        }

        if (!PipBandwidthGovernor.allowS2CTelemetry(viewer.getUUID(), gameTick, forceSync)) {
            return;
        }

        // Track active viewer-to-target session on server
        MinecraftServer server = viewerLevel.getServer();
        int clientChunkRadiusBlocks = Math.max(48, server.getPlayerList().getViewDistance() * 14);
        boolean needRemoteSample = !range.sameDimension() || range.distance() > clientChunkRadiusBlocks;
        String targetDimStr = targetLevel.dimension().identifier().toString();
        BodycamSession prevSession = ACTIVE_SESSIONS.put(
                viewer.getUUID(),
                new BodycamSession(viewer.getUUID(), target.getUUID(), targetDimStr, needRemoteSample, gameTick)
        );
        if (prevSession != null && !prevSession.targetUuid.equals(target.getUUID())) {
            updateRelayDemand(server, prevSession.targetUuid);
        }
        updateRelayDemand(server, target.getUUID());

        int remoteW = 0;
        int remoteH = 0;
        int[] remotePixels = new int[0];
        if (needRemoteSample && !(target instanceof ServerPlayer)
                && (forceSync || PipBandwidthGovernor.allowRemoteFrameSample(viewer.getUUID(), gameTick))) {
            remoteW = REMOTE_FRAME_W;
            remoteH = REMOTE_FRAME_H;
            remotePixels = sampleRemoteServerFrame(targetLevel, target, linkData.getVisionModeEnum(), linkData.zoomLevel());
        }

        int targetSuitPct = (target instanceof Player tp) ? Math.max(0, AioMekArmorItem.getSuitEnergyPercent(tp)) : 0;
        int viewerFePct = Math.max(0, AioMekArmorItem.getSuitEnergyPercent(viewer));
        String targetLookAt = resolveTargetLookAt(targetLevel, target, 16.0);
        int threatCount = countNearbyThreats(targetLevel, target, ServerConfig.getSurveillanceMotionDetectRadius());

        boolean armed = linkData.isMotionArmed(target.getUUID());
        PlayerAlertMemory alertMem = PLAYER_ALERTS.get(viewer.getUUID());
        boolean alertActive = isChannelAlertActive(target.getUUID(), gameTick)
                || (alertMem != null && gameTick <= alertMem.alertExpiresTick);
        String alertSource = isChannelAlertActive(target.getUUID(), gameTick)
                ? target.getDisplayName().getString()
                : (alertMem != null && gameTick <= alertMem.alertExpiresTick ? alertMem.lastAlertSourceName : "");

        int patrolMode = 0;
        int patrolIndex = 0;
        int patrolTotal = 0;
        List<BlockPos> droneWps = List.of();
        if (target instanceof AioSecurityDroneEntity drone) {
            patrolMode = drone.getCustomPatrolMode();
            patrolIndex = drone.getCustomWaypointIndex();
            droneWps = drone.getCustomWaypoints();
            patrolTotal = droneWps.size();
        }

        int entityIdForClient = range.sameDimension() ? target.getId() : -1;
        BodycamFeedSyncPayload sync = new BodycamFeedSyncPayload(
                true,
                "",
                entityIdForClient,
                target.getUUID(),
                channel.sourceKind(),
                target.getDisplayName().getString(),
                targetLevel.dimension().identifier().toString(),
                target.getX(),
                target.getY(),
                target.getZ(),
                target.getYHeadRot(),
                target.getXRot(),
                target.getEyeHeight(),
                range.distance(),
                range.signalStrength(),
                linkData.visionMode(),
                linkData.zoomLevel(),
                viewer.getAbilities().instabuild ? 0 : fePerTick,
                clampedIdx,
                channels.size(),
                range.crossDimensionalLink(),
                range.sameDimension(),
                target.getHealth(),
                target.getMaxHealth(),
                targetSuitPct,
                viewerFePct,
                targetLookAt,
                threatCount,
                armed,
                alertActive,
                alertSource,
                linkData.calloutsEnabled(),
                patrolMode,
                patrolIndex,
                patrolTotal,
                droneWps,
                remoteW,
                remoteH,
                remotePixels
        );
        PacketDistributor.sendToPlayer(viewer, sync);
    }

    public static RangeCheckResult checkRelayAndRange(
            ServerLevel originLevel,
            BlockPos originPos,
            UUID cacheKey,
            LivingEntity target,
            boolean dimensionalCardAllowed,
            long gameTick
    ) {
        ServerLevel targetLevel = (ServerLevel) target.level();
        boolean sameDim = originLevel.dimension().equals(targetLevel.dimension());
        RelayStatus relay = getRelayStatus(cacheKey, originLevel, originPos, target, gameTick);
        float distance = sameDim ? (float) Vec3.atCenterOf(originPos).distanceTo(target.position()) : -1.0F;

        if (!sameDim) {
            boolean allowCross = ServerConfig.isBodycamAllowCrossDimensional()
                    && (dimensionalCardAllowed || relay.hasSubspaceRelay);
            if (!allowCross) {
                return new RangeCheckResult(false, "DIMENSIONAL LINK REQ", false, false, -1.0F, 0);
            }
            int sig = relay.hasSubspaceRelay ? 96 : 82;
            return new RangeCheckResult(true, "", false, true, -1.0F, sig);
        }

        int baseRange = ServerConfig.getBodycamLocalRange();
        int relayBonus = relay.localRelayCount * ServerConfig.getBodycamRelayRangeBonus();
        int maxRange = dimensionalCardAllowed
                ? Math.max(baseRange + relayBonus, 2048)
                : (baseRange + relayBonus);
        if (distance > maxRange) {
            return new RangeCheckResult(false, "OUT OF RANGE", true, dimensionalCardAllowed, distance, 0);
        }
        float ratio = maxRange > 0 ? Mth.clamp(1.0F - (distance / (float) maxRange) * 0.78F, 0.20F, 1.0F) : 1.0F;
        return new RangeCheckResult(true, "", true, dimensionalCardAllowed, distance, Math.round(ratio * 100.0F));
    }

    private static void shutOffFeed(ServerPlayer player, String reason, boolean notifyChat) {
        BodycamSession prev = ACTIVE_SESSIONS.remove(player.getUUID());
        if (prev != null) {
            updateRelayDemand(player.level().getServer(), prev.targetUuid);
        }
        ItemStack helmet = getEquippedMekHelmet(player);
        if (!helmet.isEmpty()) {
            BodycamLinkData data = AioMekArmorItem.getBodycamLinkData(helmet);
            if (data.feedActive()) {
                AioMekArmorItem.setBodycamLinkData(helmet, data.withFeedActive(false));
            }
        }
        PacketDistributor.sendToPlayer(player, BodycamFeedSyncPayload.inactive(reason));
        if (notifyChat && reason != null && !reason.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.shutoff", reason)
                    .withStyle(ChatFormatting.RED));
        }
    }

    public static ItemStack getEquippedMekHelmet(ServerPlayer player) {
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        if (head.getItem() instanceof AioMekArmorItem armor && armor.getArmorType() == ArmorType.HELMET) {
            return head;
        }
        return ItemStack.EMPTY;
    }

    @Nullable
    public static LivingEntity findLivingTarget(MinecraftServer server, UUID targetUuid) {
        if (server == null || targetUuid == null) return null;
        ServerPlayer onlinePlayer = server.getPlayerList().getPlayer(targetUuid);
        if (onlinePlayer != null) return onlinePlayer;
        for (ServerLevel level : server.getAllLevels()) {
            Entity found = level.getEntity(targetUuid);
            if (found instanceof LivingEntity living) {
                return living;
            }
        }
        return null;
    }

    private static RelayStatus getRelayStatus(UUID cacheKey, ServerLevel originLevel, BlockPos originPos, LivingEntity target, long gameTick) {
        RelayStatus cached = RELAY_CACHE.computeIfAbsent(cacheKey, k -> new RelayStatus());
        if (gameTick - cached.lastScanTick < RELAY_CACHE_TICKS) {
            return cached;
        }
        cached.lastScanTick = gameTick;
        int relays = 0;
        boolean subspace = false;

        int[] viewerScan = scanRelaysNear(originLevel, originPos);
        relays += viewerScan[0];
        subspace |= viewerScan[1] > 0;

        int[] targetScan = scanRelaysNear((ServerLevel) target.level(), target.blockPosition());
        relays += targetScan[0];
        subspace |= targetScan[1] > 0;

        cached.localRelayCount = Math.min(relays, 8);
        cached.hasSubspaceRelay = subspace;
        return cached;
    }

    private static int[] scanRelaysNear(ServerLevel level, BlockPos center) {
        int count = 0;
        int subspace = 0;
        int cx = center.getX() >> 4;
        int cz = center.getZ() >> 4;
        for (int dx = -RELAY_SCAN_RADIUS_CHUNKS; dx <= RELAY_SCAN_RADIUS_CHUNKS; dx++) {
            for (int dz = -RELAY_SCAN_RADIUS_CHUNKS; dz <= RELAY_SCAN_RADIUS_CHUNKS; dz++) {
                if (!level.hasChunk(cx + dx, cz + dz)) continue;
                LevelChunk chunk = level.getChunk(cx + dx, cz + dz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be.getBlockPos().distSqr(center) > 48.0 * 48.0) continue;
                    if (be instanceof AioSpaceElevatorControllerBlockEntity) {
                        subspace = 1;
                        count++;
                    } else if (be instanceof HolographicProjectorPylonBlockEntity || be instanceof TerminalBlockEntity) {
                        count++;
                    } else {
                        String id = BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock()).getPath();
                        if (id.contains("subspace")) {
                            subspace = 1;
                            count++;
                        } else if (id.contains("signal_relay") || id.contains("antenna")) {
                            count++;
                        }
                    }
                    if (count >= 6 && subspace > 0) {
                        return new int[]{count, subspace};
                    }
                }
            }
        }
        return new int[]{count, subspace};
    }

    /**
     * Computes the source-specific camera origin with self-mesh clearance for:
     * - Squad-Linked Player (eye position clearing helmet)
     * - AIO Mek Follower (head visor eye offset clearing armor/helmet)
     * - Scout / Security Drone (forward optic lens offset clearing chassis/rotors)
     */
    public static Vec3 computeCameraOrigin(LivingEntity target) {
        Vec3 forward = Vec3.directionFromRotation(target.getXRot(), target.getYHeadRot()).normalize();
        double halfW = Math.max(0.30, target.getBbWidth() * 0.5);
        if (target instanceof AioSecurityDroneEntity) {
            Vec3 lensBase = new Vec3(target.getX(), target.getY() + target.getBbHeight() * 0.52, target.getZ());
            return lensBase.add(forward.scale(halfW + 0.24));
        } else if (target instanceof MekFollowerEntity) {
            return target.getEyePosition().add(forward.scale(halfW + 0.24));
        }
        return target.getEyePosition().add(forward.scale(halfW + 0.18));
    }

    /**
     * Ultra-lightweight server-side ray-sampled frame (24x14 = 336 pixels) used strictly for
     * cross-dimensional or beyond-client-view-distance bodycam targets, governed by PipBandwidthGovernor.
     */
    public static int[] sampleRemoteServerFrame(ServerLevel level, LivingEntity target, BodycamVisionMode mode, int zoomLevel) {
        int[] out = new int[REMOTE_FRAME_W * REMOTE_FRAME_H];
        float yawRad = (float) Math.toRadians(target.getYHeadRot());
        float pitchRad = (float) Math.toRadians(target.getXRot());
        double cosPitch = Math.cos(pitchRad);
        double fx = -Math.sin(yawRad) * cosPitch;
        double fy = -Math.sin(pitchRad);
        double fz = Math.cos(yawRad) * cosPitch;
        Vec3 forward = new Vec3(fx, fy, fz).normalize();
        Vec3 worldUp = new Vec3(0.0, 1.0, 0.0);
        Vec3 right = forward.cross(worldUp);
        if (right.lengthSqr() < 1.0E-5) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }
        Vec3 up = right.cross(forward).normalize();

        Vec3 origin = computeCameraOrigin(target);
        AABB selfExcludedBox = target.getBoundingBox().inflate(0.14);

        double maxDist = zoomLevel >= 4 ? 44.0 : (zoomLevel >= 2 ? 36.0 : 28.0);
        double tanHalfFov = Math.tan(Math.toRadians(35.0 / Math.max(1, zoomLevel)));
        double aspect = (double) REMOTE_FRAME_W / (double) REMOTE_FRAME_H;

        AABB entityQueryBox = new AABB(origin, origin.add(forward.scale(maxDist))).inflate(12.0);
        List<Entity> nearbyEntities = level.getEntities(target, entityQueryBox, e -> e.isAlive() && !e.isSpectator());
        BlockPos.MutableBlockPos mPos = new BlockPos.MutableBlockPos();

        for (int py = 0; py < REMOTE_FRAME_H; py++) {
            double ny = (1.0 - 2.0 * (py + 0.5) / REMOTE_FRAME_H) * tanHalfFov;
            for (int px = 0; px < REMOTE_FRAME_W; px++) {
                double nx = (2.0 * (px + 0.5) / REMOTE_FRAME_W - 1.0) * tanHalfFov * aspect;
                Vec3 dir = forward.add(right.scale(nx)).add(up.scale(ny)).normalize();

                int argb = traceRemoteRay(level, origin, dir, maxDist, selfExcludedBox, nearbyEntities, mPos, mode);
                out[py * REMOTE_FRAME_W + px] = argb;
            }
        }
        return out;
    }

    private static int traceRemoteRay(
            ServerLevel level, Vec3 origin, Vec3 dir, double maxDist,
            AABB selfExcludedBox, List<Entity> entities,
            BlockPos.MutableBlockPos mPos, BodycamVisionMode mode
    ) {
        double hitDist = maxDist;
        int baseColor = sampleSkyColor(dir.y, level, mode);
        boolean hitEntity = false;
        boolean hostileEntity = false;

        for (Entity e : entities) {
            AABB bb = e.getBoundingBox();
            if (bb.intersects(selfExcludedBox)) continue;
            var hitOpt = bb.clip(origin, origin.add(dir.scale(hitDist)));
            if (hitOpt.isPresent()) {
                double d = hitOpt.get().distanceTo(origin);
                if (d > 0.35 && d < hitDist) {
                    hitDist = d;
                    hitEntity = true;
                    hostileEntity = e instanceof Enemy;
                }
            }
        }

        double step = 0.65;
        for (double t = 0.45; t < hitDist; t += step) {
            double x = origin.x + dir.x * t;
            double y = origin.y + dir.y * t;
            double z = origin.z + dir.z * t;
            if (selfExcludedBox.contains(x, y, z)) continue;
            mPos.set(Mth.floor(x), Mth.floor(y), Mth.floor(z));
            if (!level.isLoaded(mPos)) break;
            BlockState st = level.getBlockState(mPos);
            if (st.isAir()) continue;
            MapColor mc = st.getMapColor(level, mPos);
            int rgb = mc != null ? mc.col : 0x5A6674;
            if (rgb == 0 && !st.is(Blocks.OBSIDIAN) && !st.is(Blocks.COAL_BLOCK)) {
                rgb = 0x3C4B5A;
            }
            int light = Math.max(level.getBrightness(LightLayer.BLOCK, mPos), level.getBrightness(LightLayer.SKY, mPos));
            float shade = 0.35F + 0.65F * (light / 15.0F);
            float fog = (float) Mth.clamp(t / maxDist, 0.0, 1.0);
            baseColor = shadePixel(rgb, shade, fog, st.is(Blocks.LAVA) || st.is(Blocks.FIRE), mode);
            hitEntity = false;
            break;
        }

        if (hitEntity) {
            if (mode == BodycamVisionMode.THERMAL) {
                return hostileEntity ? 0xFFFF3B1F : 0xFFFFE04A;
            } else if (mode == BodycamVisionMode.NIGHT_VISION) {
                return hostileEntity ? 0xFF9BFF7A : 0xFF66FFAA;
            } else {
                return hostileEntity ? 0xFFEF4444 : 0xFF38BDF8;
            }
        }
        return baseColor;
    }

    private static int sampleSkyColor(double dirY, ServerLevel level, BodycamVisionMode mode) {
        if (mode == BodycamVisionMode.THERMAL) {
            int v = (int) Mth.clamp(22 + (1.0 - Math.max(0.0, dirY)) * 28, 12, 60);
            return 0xFF000000 | (v / 2 << 16) | (v << 8) | (v + 38);
        }
        if (mode == BodycamVisionMode.NIGHT_VISION) {
            int g = (int) Mth.clamp(40 + (1.0 - Math.abs(dirY)) * 35, 25, 95);
            return 0xFF000000 | (10 << 16) | (g << 8) | (g / 3);
        }
        if (level.dimension() == ServerLevel.NETHER) return 0xFF3A1414;
        if (level.dimension() == ServerLevel.END) return 0xFF141022;
        float t = (float) Mth.clamp(dirY * 0.5 + 0.5, 0.0, 1.0);
        int r = (int) Mth.lerp(t, 128, 72);
        int g = (int) Mth.lerp(t, 175, 132);
        int b = (int) Mth.lerp(t, 220, 215);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int shadePixel(int rgb, float shade, float fog, boolean hotBlock, BodycamVisionMode mode) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        if (mode == BodycamVisionMode.NIGHT_VISION) {
            float lum = (0.299F * r + 0.587F * g + 0.114F * b) / 255.0F;
            float boosted = (float) Math.sqrt(Mth.clamp(lum * 0.75F + 0.25F, 0.0F, 1.0F)) * (1.0F - fog * 0.4F);
            int nr = Mth.clamp((int) (boosted * 90.0F), 0, 255);
            int ng = Mth.clamp((int) (boosted * 255.0F), 0, 255);
            int nb = Mth.clamp((int) (boosted * 125.0F), 0, 255);
            return 0xFF000000 | (nr << 16) | (ng << 8) | nb;
        }
        if (mode == BodycamVisionMode.THERMAL) {
            if (hotBlock) return 0xFFFF8811;
            float lum = (0.299F * r + 0.587F * g + 0.114F * b) / 255.0F;
            float depth = Mth.clamp((1.0F - fog) * 0.65F + lum * 0.35F, 0.05F, 1.0F);
            int nr = Mth.clamp((int) (18 + depth * 45), 0, 255);
            int ng = Mth.clamp((int) (26 + depth * 60), 0, 255);
            int nb = Mth.clamp((int) (64 + depth * 120), 0, 255);
            return 0xFF000000 | (nr << 16) | (ng << 8) | nb;
        }
        float keep = 1.0F - fog * 0.45F;
        int nr = Mth.clamp((int) (r * shade * keep + 38 * fog * 0.45F), 0, 255);
        int ng = Mth.clamp((int) (g * shade * keep + 52 * fog * 0.45F), 0, 255);
        int nb = Mth.clamp((int) (b * shade * keep + 72 * fog * 0.45F), 0, 255);
        return 0xFF000000 | (nr << 16) | (ng << 8) | nb;
    }

    public static boolean isSignalRelayMode(MinecraftServer server, ServerPlayer viewer, LivingEntity target) {
        if (server == null || viewer == null || target == null) return false;
        if (!viewer.level().dimension().equals(target.level().dimension())) return true;
        int clientChunkRadiusBlocks = Math.max(48, server.getPlayerList().getViewDistance() * 14);
        return viewer.distanceTo(target) > clientChunkRadiusBlocks;
    }

    private static boolean hasActiveRemoteRelaySubscribers(MinecraftServer server, ServerPlayer targetSp) {
        UUID targetUuid = targetSp.getUUID();
        for (BodycamSession session : ACTIVE_SESSIONS.values()) {
            if (!session.targetUuid.equals(targetUuid) || !session.remoteRelayActive) continue;
            ServerPlayer viewer = server.getPlayerList().getPlayer(session.viewerUuid);
            if (viewer == null || !viewer.isAlive()) continue;
            if (!NetworkSecurityHelper.canStreamBodycamTarget(viewer, targetSp)) continue;
            if (isSignalRelayMode(server, viewer, targetSp)) {
                return true;
            }
        }
        for (var entry : TABLE_RELAY_SUBSCRIPTIONS.entrySet()) {
            if (!entry.getValue().contains(targetUuid)) continue;
            ServerPlayer viewer = server.getPlayerList().getPlayer(entry.getKey());
            if (viewer == null || !viewer.isAlive()) continue;
            if (!NetworkSecurityHelper.canStreamBodycamTarget(viewer, targetSp)) continue;
            if (isSignalRelayMode(server, viewer, targetSp)) {
                return true;
            }
        }
        return false;
    }

    public static void updateRelayDemand(@Nullable MinecraftServer server, @Nullable UUID targetUuid) {
        if (server == null || targetUuid == null) return;
        ServerPlayer targetSp = server.getPlayerList().getPlayer(targetUuid);
        if (targetSp == null || !targetSp.isAlive()) {
            ACTIVE_RELAY_DEMAND.remove(targetUuid);
            return;
        }
        boolean shouldBeActive = hasActiveRemoteRelaySubscribers(server, targetSp);
        int maxFps = ServerConfig.getRelayMaxFps();
        int width = DEFAULT_RELAY_CAPTURE_W;
        int height = DEFAULT_RELAY_CAPTURE_H;

        RelayDemandState prev = ACTIVE_RELAY_DEMAND.get(targetUuid);
        if (!shouldBeActive) {
            if (prev != null && prev.active()) {
                ACTIVE_RELAY_DEMAND.remove(targetUuid);
                PacketDistributor.sendToPlayer(targetSp, new SyncBodycamRelayDemandPayload(false, maxFps, width, height));
            }
            return;
        }
        RelayDemandState next = new RelayDemandState(true, maxFps, width, height);
        if (!next.equals(prev)) {
            ACTIVE_RELAY_DEMAND.put(targetUuid, next);
            PacketDistributor.sendToPlayer(targetSp, new SyncBodycamRelayDemandPayload(true, maxFps, width, height));
        }
    }

    public static void handleRelayFrameFromTarget(ServerPlayer sender, com.cosmicchew.terminalmod.network.BodycamRelayUploadPayload payload) {
        if (sender == null || sender.level().isClientSide() || payload == null) return;
        byte[] bytes = payload.imageBytes();
        int maxBytes = Math.min(BodycamRelayFramePayload.MAX_RELAY_BYTES, ServerConfig.getRelayMaxPacketBytes());
        if (bytes == null || bytes.length == 0 || bytes.length > maxBytes) return;
        if (payload.width() <= 0 || payload.width() > 426 || payload.height() <= 0 || payload.height() > 240) return;

        MinecraftServer server = sender.level().getServer();
        if (server == null) return;

        java.util.List<ServerPlayer> authorizedRelayViewers = new java.util.ArrayList<>();
        java.util.Set<UUID> seenViewerUuids = new java.util.HashSet<>();
        for (BodycamSession session : ACTIVE_SESSIONS.values()) {
            if (!session.targetUuid.equals(sender.getUUID()) || !session.remoteRelayActive) continue;
            ServerPlayer viewer = server.getPlayerList().getPlayer(session.viewerUuid);
            if (viewer == null || !viewer.isAlive()) continue;
            if (!isSignalRelayMode(server, viewer, sender)) continue;
            if (!NetworkSecurityHelper.canStreamBodycamTarget(viewer, sender)) continue;
            if (seenViewerUuids.add(viewer.getUUID())) {
                authorizedRelayViewers.add(viewer);
            }
        }

        for (var entry : TABLE_RELAY_SUBSCRIPTIONS.entrySet()) {
            UUID viewerUuid = entry.getKey();
            if (seenViewerUuids.contains(viewerUuid) || !entry.getValue().contains(sender.getUUID())) continue;
            ServerPlayer viewer = server.getPlayerList().getPlayer(viewerUuid);
            if (viewer == null || !viewer.isAlive()) continue;
            if (!isSignalRelayMode(server, viewer, sender)) continue;
            if (!NetworkSecurityHelper.canStreamBodycamTarget(viewer, sender)) continue;
            if (seenViewerUuids.add(viewer.getUUID())) {
                authorizedRelayViewers.add(viewer);
            }
        }

        if (authorizedRelayViewers.isEmpty()) {
            updateRelayDemand(server, sender.getUUID());
            return;
        }

        if (!PipBandwidthGovernor.allowRelayUploadFromTarget(sender.getUUID())) {
            return;
        }

        BodycamRelayFramePayload outPayload = new BodycamRelayFramePayload(
                sender.getUUID(), payload.width(), payload.height(), bytes
        );
        for (ServerPlayer viewer : authorizedRelayViewers) {
            PacketDistributor.sendToPlayer(viewer, outPayload);
        }
    }

    public static void setTableRelaySubscriptions(UUID viewerUuid, java.util.Set<UUID> targetUuids) {
        if (viewerUuid == null) return;
        java.util.Set<UUID> prev;
        java.util.Set<UUID> next;
        if (targetUuids == null || targetUuids.isEmpty()) {
            prev = TABLE_RELAY_SUBSCRIPTIONS.remove(viewerUuid);
            next = java.util.Set.of();
        } else {
            next = java.util.Set.copyOf(targetUuids);
            prev = TABLE_RELAY_SUBSCRIPTIONS.put(viewerUuid, next);
        }
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            java.util.Set<UUID> affected = new java.util.HashSet<>(next);
            if (prev != null) affected.addAll(prev);
            for (UUID targetUuid : affected) {
                updateRelayDemand(server, targetUuid);
            }
        }
    }

    public static void clearTableRelaySubscriptions(UUID viewerUuid) {
        if (viewerUuid != null) {
            java.util.Set<UUID> prev = TABLE_RELAY_SUBSCRIPTIONS.remove(viewerUuid);
            MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
            if (server != null && prev != null) {
                for (UUID targetUuid : prev) {
                    updateRelayDemand(server, targetUuid);
                }
            }
        }
    }

    public static String resolveTargetLookAt(ServerLevel level, LivingEntity target, double range) {
        if (level == null || target == null) return "—";
        Vec3 eye = target.getEyePosition();
        Vec3 look = Vec3.directionFromRotation(target.getXRot(), target.getYHeadRot()).normalize();
        Vec3 end = eye.add(look.scale(range));

        HitResult blockHit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, target));
        double blockDistSq = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation().distanceToSqr(eye) : range * range;

        AABB box = target.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0);
        var entityHit = net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(
                target, eye, end, box, e -> !e.isSpectator() && e.isPickable() && e != target, blockDistSq
        );
        if (entityHit != null) {
            return entityHit.getEntity().getDisplayName().getString();
        }
        if (blockHit instanceof net.minecraft.world.phys.BlockHitResult bhr && blockHit.getType() == HitResult.Type.BLOCK) {
            BlockState st = level.getBlockState(bhr.getBlockPos());
            if (!st.isAir()) {
                return st.getBlock().getName().getString();
            }
        }
        return "—";
    }

    public static int countNearbyThreats(ServerLevel level, LivingEntity target, int radius) {
        if (level == null || target == null || radius <= 0) return 0;
        AABB box = target.getBoundingBox().inflate(radius);
        double maxDistSq = (double) radius * radius;
        List<LivingEntity> list = level.getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && !e.isSpectator() && e != target
                        && e.distanceToSqr(target) <= maxDistSq
                        && (e instanceof Monster || e instanceof Enemy || DynamicMobCatalog.isHostileMob(e)));
        return list.size();
    }

    public static void onPlayerLoggedOut(UUID playerUuid) {
        if (playerUuid != null) {
            BodycamSession prevSession = ACTIVE_SESSIONS.remove(playerUuid);
            java.util.Set<UUID> prevTable = TABLE_RELAY_SUBSCRIPTIONS.remove(playerUuid);
            ACTIVE_RELAY_DEMAND.remove(playerUuid);
            RELAY_CACHE.remove(playerUuid);
            PLAYER_ALERTS.remove(playerUuid);
            PipBandwidthGovernor.clearPlayer(playerUuid);

            MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
            if (server != null) {
                if (prevSession != null) {
                    updateRelayDemand(server, prevSession.targetUuid);
                }
                if (prevTable != null) {
                    for (UUID targetUuid : prevTable) {
                        updateRelayDemand(server, targetUuid);
                    }
                }
            }
        }
    }

    public static void onServerStopping() {
        ACTIVE_SESSIONS.clear();
        TABLE_RELAY_SUBSCRIPTIONS.clear();
        ACTIVE_RELAY_DEMAND.clear();
        RELAY_CACHE.clear();
        MOTION_STATES.clear();
        PLAYER_ALERTS.clear();
        PipBandwidthGovernor.clearAll();
        PENDING_CONSENT_REQUESTS.clear();
        CONSENT_REQUEST_COOLDOWNS.clear();
        LAST_PVP_DAMAGE_MS.clear();
    }

    // --- Bodycam Consent Handshake, PvP Safeguard & Instant Revocation ---

    public static void recordPvpDamage(ServerPlayer victim, @Nullable net.minecraft.world.entity.Entity attacker) {
        if (victim == null || attacker == null) return;
        if (attacker instanceof Player p && !p.getUUID().equals(victim.getUUID())) {
            LAST_PVP_DAMAGE_MS.put(victim.getUUID(), System.currentTimeMillis());
        }
    }

    public static boolean isInPvpCombat(UUID playerUuid) {
        if (playerUuid == null || !ServerConfig.isBlockBodycamRequestsInPvp()) return false;
        Long last = LAST_PVP_DAMAGE_MS.get(playerUuid);
        return last != null && (System.currentTimeMillis() - last) < PVP_COMBAT_WINDOW_MS;
    }

    public static ConsentRequestResult requestBodycamConsent(ServerPlayer viewer, ServerPlayer target) {
        if (viewer == null || target == null || viewer.getUUID().equals(target.getUUID())) {
            return ConsentRequestResult.INVALID;
        }
        MinecraftServer server = viewer.level().getServer();
        if (server == null) return ConsentRequestResult.INVALID;

        if (BodycamConsentSavedData.isAuthorized(server, target.getUUID(), viewer.getUUID())) {
            return ConsentRequestResult.ALREADY_AUTHORIZED;
        }
        if (isInPvpCombat(target.getUUID())) {
            viewer.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.pvp_blocked")
                    .withStyle(ChatFormatting.RED));
            return ConsentRequestResult.BLOCKED_PVP;
        }

        long nowMs = System.currentTimeMillis();
        String cdKey = viewer.getUUID() + ":" + target.getUUID();
        Long lastReq = CONSENT_REQUEST_COOLDOWNS.get(cdKey);
        if (lastReq != null && (nowMs - lastReq) < REQUEST_COOLDOWN_MS) {
            viewer.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.request_cooldown")
                    .withStyle(ChatFormatting.YELLOW));
            return ConsentRequestResult.COOLDOWN;
        }
        CONSENT_REQUEST_COOLDOWNS.put(cdKey, nowMs);

        long timeoutSec = ServerConfig.getBodycamRequestTimeoutSeconds();
        long expiresAt = nowMs + timeoutSec * 1000L;
        String viewerName = viewer.getScoreboardName();
        PENDING_CONSENT_REQUESTS
                .computeIfAbsent(target.getUUID(), k -> new ConcurrentHashMap<>())
                .put(viewer.getUUID(), new PendingConsentRequest(viewer.getUUID(), viewerName, target.getUUID(), expiresAt));

        viewer.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.request_sent",
                target.getDisplayName().getString()).withStyle(ChatFormatting.AQUA));

        Component acceptBtn = Component.translatable("message.aioterminalmod.bodycam.btn_accept")
                .withStyle(style -> style
                        .withColor(ChatFormatting.GREEN)
                        .withBold(true)
                        .withClickEvent(new ClickEvent.RunCommand("/aioterminalmod bodycam accept " + viewerName))
                        .withHoverEvent(new HoverEvent.ShowText(
                                Component.translatable("message.aioterminalmod.bodycam.btn_accept_hover", viewerName))));
        Component denyBtn = Component.translatable("message.aioterminalmod.bodycam.btn_deny")
                .withStyle(style -> style
                        .withColor(ChatFormatting.RED)
                        .withBold(true)
                        .withClickEvent(new ClickEvent.RunCommand("/aioterminalmod bodycam deny " + viewerName))
                        .withHoverEvent(new HoverEvent.ShowText(
                                Component.translatable("message.aioterminalmod.bodycam.btn_deny_hover", viewerName))));

        Component prompt = Component.translatable("message.aioterminalmod.bodycam.consent_prompt",
                viewer.getDisplayName().getString(), timeoutSec)
                .withStyle(ChatFormatting.AQUA)
                .append(Component.literal(" "))
                .append(acceptBtn)
                .append(Component.literal(" "))
                .append(denyBtn);
        target.sendSystemMessage(prompt);
        target.level().playSound(null, target.blockPosition(), SoundEvents.NOTE_BLOCK_PLING.value(),
                SoundSource.PLAYERS, 0.8F, 1.35F);
        return ConsentRequestResult.REQUEST_SENT;
    }

    public static boolean acceptBodycamConsent(ServerPlayer target, String viewerName) {
        if (target == null || viewerName == null || viewerName.isBlank()) return false;
        MinecraftServer server = target.level().getServer();
        if (server == null) return false;

        Map<UUID, PendingConsentRequest> map = PENDING_CONSENT_REQUESTS.get(target.getUUID());
        if (map == null || map.isEmpty()) {
            target.sendSystemMessage(Component.translatable("message.aioterminalmod.bodycam.no_pending_request", viewerName)
                    .withStyle(ChatFormatting.RED));
            return false;
        }

        long now = System.currentTimeMillis();
        PendingConsentRequest matched = null;
        for (var it = map.entrySet().iterator(); it.hasNext(); ) {
            PendingConsentRequest req = it.next().getValue();
            if (now > req.expiresAtMs()) {
                it.remove();
                continue;
            }
            if (req.viewerName().equalsIgnoreCase(viewerName)) {
                matched = req;
                it.remove();
                break;
            }
        }
        if (matched == null) {
            target.sendSystemMessage(Component.translatable("message.aioterminalmod.bodycam.no_pending_request", viewerName)
                    .withStyle(ChatFormatting.RED));
            return false;
        }

        BodycamConsentSavedData.get(server).authorize(server, target.getUUID(), matched.viewerUuid());
        target.sendSystemMessage(Component.translatable("message.aioterminalmod.bodycam.consent_accepted_target", matched.viewerName())
                .withStyle(ChatFormatting.GREEN));

        ServerPlayer viewer = server.getPlayerList().getPlayer(matched.viewerUuid());
        if (viewer != null) {
            viewer.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.consent_accepted_viewer",
                    target.getDisplayName().getString()).withStyle(ChatFormatting.GREEN));
            viewer.level().playSound(null, viewer.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP,
                    SoundSource.PLAYERS, 0.7F, 1.4F);
        }
        return true;
    }

    public static boolean denyBodycamConsent(ServerPlayer target, String viewerName) {
        if (target == null || viewerName == null || viewerName.isBlank()) return false;
        MinecraftServer server = target.level().getServer();
        Map<UUID, PendingConsentRequest> map = PENDING_CONSENT_REQUESTS.get(target.getUUID());
        if (map == null || map.isEmpty()) {
            target.sendSystemMessage(Component.translatable("message.aioterminalmod.bodycam.no_pending_request", viewerName)
                    .withStyle(ChatFormatting.RED));
            return false;
        }

        PendingConsentRequest matched = null;
        for (var it = map.entrySet().iterator(); it.hasNext(); ) {
            PendingConsentRequest req = it.next().getValue();
            if (req.viewerName().equalsIgnoreCase(viewerName)) {
                matched = req;
                it.remove();
                break;
            }
        }
        if (matched == null) {
            target.sendSystemMessage(Component.translatable("message.aioterminalmod.bodycam.no_pending_request", viewerName)
                    .withStyle(ChatFormatting.RED));
            return false;
        }

        target.sendSystemMessage(Component.translatable("message.aioterminalmod.bodycam.consent_denied_target", matched.viewerName())
                .withStyle(ChatFormatting.YELLOW));
        if (server != null) {
            ServerPlayer viewer = server.getPlayerList().getPlayer(matched.viewerUuid());
            if (viewer != null) {
                viewer.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.consent_denied_viewer",
                        target.getDisplayName().getString()).withStyle(ChatFormatting.RED));
            }
        }
        return true;
    }

    /**
     * Revokes one viewer (by username) or all viewers (if {@code viewerNameOrAll} is null or "all").
     * Immediately shuts down active PiP sessions, clears Tactical Table relay subscriptions, and cancels
     * Signal Relay demand if no authorized viewers remain.
     */
    public static int revokeBodycamConsent(ServerPlayer target, @Nullable String viewerNameOrAll) {
        if (target == null) return 0;
        MinecraftServer server = target.level().getServer();
        if (server == null) return 0;

        BodycamConsentSavedData data = BodycamConsentSavedData.get(server);
        java.util.Set<UUID> revoked = new java.util.HashSet<>();
        if (viewerNameOrAll == null || viewerNameOrAll.isBlank() || viewerNameOrAll.equalsIgnoreCase("all")) {
            revoked.addAll(data.revokeAll(server, target.getUUID()));
        } else {
            ServerPlayer online = server.getPlayerList().getPlayerByName(viewerNameOrAll);
            if (online != null && data.revoke(server, target.getUUID(), online.getUUID())) {
                revoked.add(online.getUUID());
            } else {
                // Fallback: resolve offline player UUID from cached profile if present
                var profileOpt = server.services().nameToIdCache().get(viewerNameOrAll);
                if (profileOpt.isPresent() && data.revoke(server, target.getUUID(), profileOpt.get().id())) {
                    revoked.add(profileOpt.get().id());
                }
            }
        }

        if (revoked.isEmpty()) {
            return 0;
        }

        String targetName = target.getDisplayName().getString();
        for (UUID viewerUuid : revoked) {
            BodycamSession session = ACTIVE_SESSIONS.get(viewerUuid);
            ServerPlayer viewer = server.getPlayerList().getPlayer(viewerUuid);
            if (session != null && session.targetUuid.equals(target.getUUID()) && viewer != null) {
                shutOffFeed(viewer, "ACCESS REVOKED", false);
            }
            java.util.Set<UUID> tableTargets = TABLE_RELAY_SUBSCRIPTIONS.get(viewerUuid);
            if (tableTargets != null && tableTargets.contains(target.getUUID())) {
                java.util.Set<UUID> updated = new java.util.HashSet<>(tableTargets);
                updated.remove(target.getUUID());
                if (updated.isEmpty()) {
                    TABLE_RELAY_SUBSCRIPTIONS.remove(viewerUuid);
                } else {
                    TABLE_RELAY_SUBSCRIPTIONS.put(viewerUuid, java.util.Set.copyOf(updated));
                }
            }
            if (viewer != null) {
                viewer.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.revoked_viewer", targetName)
                        .withStyle(ChatFormatting.RED));
            }
        }

        updateRelayDemand(server, target.getUUID());
        target.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.revoked_target", revoked.size())
                .withStyle(ChatFormatting.AQUA));
        return revoked.size();
    }
}
