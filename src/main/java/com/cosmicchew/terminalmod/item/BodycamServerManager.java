package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.block.entity.AioSpaceElevatorControllerBlockEntity;
import com.cosmicchew.terminalmod.block.entity.HolographicProjectorPylonBlockEntity;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.network.BodycamActionPayload;
import com.cosmicchew.terminalmod.network.BodycamFeedSyncPayload;
import com.cosmicchew.terminalmod.network.PipBandwidthGovernor;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-authoritative controller for AIO Mek Suit Helmet Tactical Bodycam feeds.
 * Validates equipped hardware, Squad Link Card bindings, NetworkSecurityHelper permissions,
 * range/relay/cross-dimensional rules, continuous FE upkeep, and PipBandwidthGovernor budgets.
 */
public final class BodycamServerManager {
    private static final int RELAY_SCAN_RADIUS_CHUNKS = 3; // 48 blocks around viewer or target
    private static final int RELAY_CACHE_TICKS = 20;
    private static final int REMOTE_FRAME_W = 24;
    private static final int REMOTE_FRAME_H = 14;

    private static final class RelayStatus {
        int localRelayCount = 0;
        boolean hasSubspaceRelay = false;
        long lastScanTick = Long.MIN_VALUE;
    }

    private static final Map<UUID, Boolean> ACTIVE_SESSIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, RelayStatus> RELAY_CACHE = new ConcurrentHashMap<>();

    private BodycamServerManager() {}

    public static void handleClientAction(ServerPlayer player, BodycamActionPayload payload) {
        if (player == null || player.level().isClientSide()) return;
        if (!PipBandwidthGovernor.allowC2SAction(player.getUUID())) return;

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

        BodycamLinkData linkData = AioMekArmorItem.getBodycamLinkData(helmet);
        if (!linkData.cardInstalled()) {
            shutOffFeed(player, "NO SQUAD LINK CARD", true);
            return;
        }
        if (!linkData.hasTargets()) {
            shutOffFeed(player, "NO LINKED TARGETS", true);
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
                    ACTIVE_SESSIONS.remove(player.getUUID());
                    PacketDistributor.sendToPlayer(player, BodycamFeedSyncPayload.inactive("OFFLINE"));
                    player.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.feed_off")
                            .withStyle(ChatFormatting.GRAY));
                } else {
                    ACTIVE_SESSIONS.put(player.getUUID(), Boolean.TRUE);
                    evaluateAndSync(player, helmet, updated, true);
                }
            }
            case BodycamActionPayload.ACTION_CYCLE_CHANNEL -> {
                int delta = payload.value() < 0 ? -1 : 1;
                BodycamLinkData updated = linkData.withCycledChannel(delta);
                if (!updated.feedActive()) {
                    if (!upgrades.isEnabled(MekSuitUpgrade.TACTICAL_BODYCAM)) {
                        AioMekArmorItem.setUpgradeData(helmet, upgrades.withEnabled(MekSuitUpgrade.TACTICAL_BODYCAM, true));
                    }
                    updated = updated.withFeedActive(true);
                }
                AioMekArmorItem.setBodycamLinkData(helmet, updated);
                ACTIVE_SESSIONS.put(player.getUUID(), Boolean.TRUE);
                evaluateAndSync(player, helmet, updated, true);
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
                    evaluateAndSync(player, helmet, updated, true);
                }
            }
            case BodycamActionPayload.ACTION_CYCLE_ZOOM -> {
                int nextZoom = BodycamLinkData.nextZoom(linkData.zoomLevel());
                BodycamLinkData updated = linkData.withZoomLevel(nextZoom);
                AioMekArmorItem.setBodycamLinkData(helmet, updated);
                player.sendOverlayMessage(Component.translatable("message.aioterminalmod.bodycam.zoom_level", nextZoom)
                        .withStyle(ChatFormatting.AQUA));
                if (updated.feedActive()) {
                    evaluateAndSync(player, helmet, updated, true);
                }
            }
            default -> {}
        }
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
        BodycamLinkData linkData = AioMekArmorItem.getBodycamLinkData(helmet);
        boolean wantsStream = linkData.feedActive();

        if (!wantsStream && !hadSession) {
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
        if (!linkData.cardInstalled() || !linkData.hasTargets()) {
            shutOffFeed(player, "NO LINK CARD", true);
            return;
        }
        if (!wantsStream) {
            ACTIVE_SESSIONS.remove(uuid);
            PacketDistributor.sendToPlayer(player, BodycamFeedSyncPayload.inactive(""));
            return;
        }

        ACTIVE_SESSIONS.put(uuid, Boolean.TRUE);
        evaluateAndSync(player, helmet, linkData, false);
    }

    private static void evaluateAndSync(ServerPlayer viewer, ItemStack helmet, BodycamLinkData linkData, boolean forceSync) {
        BodycamLinkData.TargetEntry entry = linkData.getActiveTarget();
        if (entry == null) {
            shutOffFeed(viewer, "NO TARGET", true);
            return;
        }

        MinecraftServer server = viewer.level().getServer();
        if (server == null) return;

        LivingEntity target = findLivingTarget(server, entry.entityUuid());
        if (target == null || !target.isAlive() || target.isRemoved()) {
            shutOffFeed(viewer, "TARGET OFFLINE", true);
            return;
        }

        if (!NetworkSecurityHelper.canStreamBodycamTarget(viewer, target)) {
            shutOffFeed(viewer, "UNAUTHORIZED", true);
            return;
        }

        ServerLevel viewerLevel = (ServerLevel) viewer.level();
        ServerLevel targetLevel = (ServerLevel) target.level();
        boolean sameDim = viewerLevel.dimension().equals(targetLevel.dimension());

        RelayStatus relay = getRelayStatus(viewer, target, viewerLevel.getGameTime());
        float distance = sameDim ? (float) viewer.position().distanceTo(target.position()) : -1.0F;
        int signalStrength;

        if (!sameDim) {
            boolean allowCross = ServerConfig.isBodycamAllowCrossDimensional()
                    && (linkData.dimensional() || relay.hasSubspaceRelay);
            if (!allowCross) {
                shutOffFeed(viewer, "DIMENSIONAL LINK REQ", true);
                return;
            }
            signalStrength = relay.hasSubspaceRelay ? 96 : 82;
        } else {
            int baseRange = ServerConfig.getBodycamLocalRange();
            int relayBonus = relay.localRelayCount * ServerConfig.getBodycamRelayRangeBonus();
            int maxRange = linkData.dimensional()
                    ? Math.max(baseRange + relayBonus, 2048)
                    : (baseRange + relayBonus);
            if (distance > maxRange) {
                shutOffFeed(viewer, "OUT OF RANGE", true);
                return;
            }
            float ratio = maxRange > 0 ? Mth.clamp(1.0F - (distance / (float) maxRange) * 0.78F, 0.20F, 1.0F) : 1.0F;
            signalStrength = Math.round(ratio * 100.0F);
        }

        // Continuous server-authoritative FE upkeep drain
        int baseFe = ServerConfig.getBodycamFePerTick();
        int fePerTick = sameDim
                ? baseFe
                : (int) Math.round(baseFe * ServerConfig.getBodycamCrossDimFeMultiplier());
        if (!viewer.getAbilities().instabuild && fePerTick > 0) {
            if (AioMekArmorItem.getTotalSuitEnergy(viewer) < fePerTick) {
                shutOffFeed(viewer, "LOW POWER", true);
                return;
            }
            int drained = AioMekArmorItem.consumeSuitEnergy(viewer, fePerTick);
            if (drained < fePerTick) {
                shutOffFeed(viewer, "LOW POWER", true);
                return;
            }
        }

        long gameTick = viewerLevel.getGameTime();
        if (!PipBandwidthGovernor.allowS2CTelemetry(viewer.getUUID(), gameTick, forceSync)) {
            return;
        }

        // Determine whether client likely has the target's chunks loaded
        int clientChunkRadiusBlocks = Math.max(48, server.getPlayerList().getViewDistance() * 14);
        boolean needRemoteSample = !sameDim || distance > clientChunkRadiusBlocks;
        int remoteW = 0;
        int remoteH = 0;
        int[] remotePixels = new int[0];
        if (needRemoteSample && (forceSync || PipBandwidthGovernor.allowRemoteFrameSample(viewer.getUUID(), gameTick))) {
            remoteW = REMOTE_FRAME_W;
            remoteH = REMOTE_FRAME_H;
            remotePixels = sampleRemoteServerFrame(targetLevel, target, linkData.getVisionModeEnum(), linkData.zoomLevel());
        }

        int entityIdForClient = sameDim ? target.getId() : -1;
        BodycamFeedSyncPayload sync = new BodycamFeedSyncPayload(
                true,
                "",
                entityIdForClient,
                target.getDisplayName().getString(),
                targetLevel.dimension().identifier().toString(),
                target.getX(),
                target.getY(),
                target.getZ(),
                target.getYHeadRot(),
                target.getXRot(),
                target.getEyeHeight(),
                distance,
                signalStrength,
                linkData.visionMode(),
                linkData.zoomLevel(),
                viewer.getAbilities().instabuild ? 0 : fePerTick,
                linkData.activeIndex(),
                linkData.targets().size(),
                !sameDim || linkData.dimensional(),
                sameDim,
                target.getHealth(),
                target.getMaxHealth(),
                remoteW,
                remoteH,
                remotePixels
        );
        PacketDistributor.sendToPlayer(viewer, sync);
    }

    private static void shutOffFeed(ServerPlayer player, String reason, boolean notifyChat) {
        ACTIVE_SESSIONS.remove(player.getUUID());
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

    private static ItemStack getEquippedMekHelmet(ServerPlayer player) {
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        if (head.getItem() instanceof AioMekArmorItem armor && armor.getArmorType() == ArmorType.HELMET) {
            return head;
        }
        return ItemStack.EMPTY;
    }

    @Nullable
    private static LivingEntity findLivingTarget(MinecraftServer server, UUID targetUuid) {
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

    /**
     * Scans loaded chunks within 48 blocks of viewer and target (cached every 20 ticks)
     * for AIO Signal Relays, Terminal networks, Holographic Pylons, or Space Elevator Subspace relays.
     */
    private static RelayStatus getRelayStatus(ServerPlayer viewer, LivingEntity target, long gameTick) {
        RelayStatus cached = RELAY_CACHE.computeIfAbsent(viewer.getUUID(), k -> new RelayStatus());
        if (gameTick - cached.lastScanTick < RELAY_CACHE_TICKS) {
            return cached;
        }
        cached.lastScanTick = gameTick;
        int relays = 0;
        boolean subspace = false;

        int[] viewerScan = scanRelaysNear((ServerLevel) viewer.level(), viewer.blockPosition());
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
     * Ultra-lightweight server-side ray-sampled frame (24x14 = 336 pixels) used strictly for
     * cross-dimensional or beyond-client-view-distance bodycam targets, governed by PipBandwidthGovernor.
     * Excludes the target entity's own bounding box with near-plane hysteresis.
     */
    private static int[] sampleRemoteServerFrame(ServerLevel level, LivingEntity target, BodycamVisionMode mode, int zoomLevel) {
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

        // Offset camera origin past target's own head/helmet with near-plane hysteresis
        double halfW = Math.max(0.30, target.getBbWidth() * 0.5);
        Vec3 eyePos = target.getEyePosition();
        Vec3 origin = eyePos.add(forward.scale(halfW + 0.18));
        AABB selfExcludedBox = target.getBoundingBox().inflate(0.10);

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

        // Entity ray-AABB intersection (excluding camera bearer)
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

        // Voxel march with step 0.65m (fast server-safe sampling)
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

    public static void onPlayerLoggedOut(UUID playerUuid) {
        if (playerUuid != null) {
            ACTIVE_SESSIONS.remove(playerUuid);
            RELAY_CACHE.remove(playerUuid);
            PipBandwidthGovernor.clearPlayer(playerUuid);
        }
    }

    public static void onServerStopping() {
        ACTIVE_SESSIONS.clear();
        RELAY_CACHE.clear();
        PipBandwidthGovernor.clearAll();
    }
}
