package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.config.ServerConfig;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side bandwidth & rate governor for AIO Mek Suit Helmet Tactical Bodycam packets.
 * Enforces per-player C2S action rate limits and S2C telemetry/remote-frame budgets so
 * multiplayer bodycam relays stay lightweight and DoS-resistant.
 */
public final class PipBandwidthGovernor {
    private static final class PlayerBudget {
        long windowStartMs = 0L;
        int packetsInWindow = 0;
        long lastTelemetryTick = Long.MIN_VALUE;
        long lastRemoteFrameTick = Long.MIN_VALUE;
        long lastRelayRequestTick = Long.MIN_VALUE;
        long lastRelayUploadMs = 0L;
        long lastTableSyncTick = Long.MIN_VALUE;
        long lastSnapshotCaptureMs = 0L;
        long pilotWindowStartMs = 0L;
        int pilotPacketsInWindow = 0;
    }

    private static final Map<UUID, PlayerBudget> BUDGETS = new ConcurrentHashMap<>();

    private PipBandwidthGovernor() {}

    /**
     * Returns true if a C2S bodycam control packet is permitted under the per-second budget.
     */
    public static boolean allowC2SAction(UUID playerUuid) {
        if (playerUuid == null) return false;
        long nowMs = System.currentTimeMillis();
        int maxPerSec = Math.max(1, ServerConfig.getBodycamMaxPacketsPerSecond());
        PlayerBudget b = BUDGETS.computeIfAbsent(playerUuid, k -> new PlayerBudget());
        synchronized (b) {
            if (nowMs - b.windowStartMs >= 1000L) {
                b.windowStartMs = nowMs;
                b.packetsInWindow = 0;
            }
            if (b.packetsInWindow >= maxPerSec) {
                return false;
            }
            b.packetsInWindow++;
            return true;
        }
    }

    /**
     * Returns true if an S2C bodycam telemetry packet should be sent on this server tick.
     */
    public static boolean allowS2CTelemetry(UUID playerUuid, long gameTick, boolean force) {
        if (playerUuid == null) return false;
        int minInterval = Math.max(2, ServerConfig.getBodycamSyncIntervalTicks());
        int maxPerSec = Math.max(1, ServerConfig.getBodycamMaxPacketsPerSecond());
        int rateFloorTicks = Math.max(minInterval, (int) Math.ceil(20.0 / maxPerSec));
        PlayerBudget b = BUDGETS.computeIfAbsent(playerUuid, k -> new PlayerBudget());
        synchronized (b) {
            if (!force && (gameTick - b.lastTelemetryTick) < rateFloorTicks) {
                return false;
            }
            b.lastTelemetryTick = gameTick;
            return true;
        }
    }

    /**
     * Returns true if a compact cross-dimensional/distant server-sampled voxel thumbnail
     * may be attached to the telemetry packet (capped at <= 2.5 Hz per viewer).
     */
    public static boolean allowRemoteFrameSample(UUID playerUuid, long gameTick) {
        if (playerUuid == null) return false;
        int minTicks = Math.max(8, ServerConfig.getBodycamSyncIntervalTicks() * 2);
        PlayerBudget b = BUDGETS.computeIfAbsent(playerUuid, k -> new PlayerBudget());
        synchronized (b) {
            if ((gameTick - b.lastRemoteFrameTick) < minTicks) {
                return false;
            }
            b.lastRemoteFrameTick = gameTick;
            return true;
        }
    }

    public static boolean allowRelayRequestToTarget(UUID targetUuid, long gameTick) {
        if (targetUuid == null) return false;
        int minTicks = Math.max(30, ServerConfig.getBodycamRelayIntervalTicks());
        PlayerBudget b = BUDGETS.computeIfAbsent(targetUuid, k -> new PlayerBudget());
        synchronized (b) {
            if ((gameTick - b.lastRelayRequestTick) < minTicks) {
                return false;
            }
            b.lastRelayRequestTick = gameTick;
            return true;
        }
    }

    public static boolean allowRelayUploadFromTarget(UUID targetUuid) {
        if (targetUuid == null) return false;
        int maxFps = Math.max(1, Math.min(20, ServerConfig.getRelayMaxFps()));
        // Allow 15% jitter tolerance so 1-2ms OS timer variance does not drop every second frame
        long minIntervalMs = Math.max(40L, (1000L / maxFps) * 85L / 100L);
        long nowMs = System.currentTimeMillis();
        PlayerBudget b = BUDGETS.computeIfAbsent(targetUuid, k -> new PlayerBudget());
        synchronized (b) {
            if (nowMs - b.lastRelayUploadMs < minIntervalMs) {
                return false;
            }
            b.lastRelayUploadMs = nowMs;
            return true;
        }
    }

    public static boolean allowTableSync(UUID playerUuid, long gameTick, boolean force) {
        if (playerUuid == null) return false;
        int minInterval = Math.max(3, ServerConfig.getBodycamSyncIntervalTicks());
        PlayerBudget b = BUDGETS.computeIfAbsent(playerUuid, k -> new PlayerBudget());
        synchronized (b) {
            if (!force && (gameTick - b.lastTableSyncTick) < minInterval) {
                return false;
            }
            b.lastTableSyncTick = gameTick;
            return true;
        }
    }

    public static boolean allowPilotInput(UUID playerUuid) {
        if (playerUuid == null) return false;
        long nowMs = System.currentTimeMillis();
        PlayerBudget b = BUDGETS.computeIfAbsent(playerUuid, k -> new PlayerBudget());
        synchronized (b) {
            if (nowMs - b.pilotWindowStartMs >= 1000L) {
                b.pilotWindowStartMs = nowMs;
                b.pilotPacketsInWindow = 0;
            }
            if (b.pilotPacketsInWindow >= 24) {
                return false;
            }
            b.pilotPacketsInWindow++;
            return true;
        }
    }

    public static boolean allowSnapshotCapture(UUID playerUuid) {
        if (playerUuid == null) return false;
        long nowMs = System.currentTimeMillis();
        PlayerBudget b = BUDGETS.computeIfAbsent(playerUuid, k -> new PlayerBudget());
        synchronized (b) {
            if (nowMs - b.lastSnapshotCaptureMs < 1500L) {
                return false; // Rate-limit snapshot writes to 1 per 1.5s
            }
            b.lastSnapshotCaptureMs = nowMs;
            return true;
        }
    }

    public static void clearPlayer(UUID playerUuid) {
        if (playerUuid != null) {
            BUDGETS.remove(playerUuid);
        }
    }

    public static void clearAll() {
        BUDGETS.clear();
    }
}
