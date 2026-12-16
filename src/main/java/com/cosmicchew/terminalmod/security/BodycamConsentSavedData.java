package com.cosmicchew.terminalmod.security;

import com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat;
import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.init.ModAttachments;
import com.mojang.serialization.Codec;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Persistent server-authoritative allowlist of authorized bodycam viewers per target player.
 * Stored on {@code server.overworld()} via {@link ModAttachments#BODYCAM_CONSENT}.
 */
public class BodycamConsentSavedData {
    public static final Codec<BodycamConsentSavedData> CODEC = Codec.unboundedMap(
            Codec.STRING,
            Codec.STRING.listOf()
    ).xmap(BodycamConsentSavedData::fromSerialized, BodycamConsentSavedData::toSerialized);

    private final Map<UUID, Set<UUID>> authorizedViewers = new ConcurrentHashMap<>();

    public BodycamConsentSavedData() {}

    private static BodycamConsentSavedData fromSerialized(Map<String, List<String>> raw) {
        BodycamConsentSavedData data = new BodycamConsentSavedData();
        if (raw == null) return data;
        for (var entry : raw.entrySet()) {
            try {
                UUID targetUuid = UUID.fromString(entry.getKey());
                Set<UUID> viewers = ConcurrentHashMap.newKeySet();
                if (entry.getValue() != null) {
                    for (String v : entry.getValue()) {
                        try {
                            viewers.add(UUID.fromString(v));
                        } catch (IllegalArgumentException ignored) {}
                    }
                }
                if (!viewers.isEmpty()) {
                    data.authorizedViewers.put(targetUuid, viewers);
                }
            } catch (IllegalArgumentException ignored) {}
        }
        return data;
    }

    private Map<String, List<String>> toSerialized() {
        Map<String, List<String>> out = new HashMap<>(authorizedViewers.size());
        for (var entry : authorizedViewers.entrySet()) {
            Set<UUID> viewers = entry.getValue();
            if (viewers == null || viewers.isEmpty()) continue;
            List<String> list = new ArrayList<>(viewers.size());
            for (UUID v : viewers) {
                list.add(v.toString());
            }
            out.put(entry.getKey().toString(), list);
        }
        return out;
    }

    public static BodycamConsentSavedData get(MinecraftServer server) {
        return server.overworld().getData(ModAttachments.BODYCAM_CONSENT.get());
    }

    private static void markDirty(MinecraftServer server, BodycamConsentSavedData data) {
        server.overworld().setData(ModAttachments.BODYCAM_CONSENT.get(), data);
    }

    public boolean isExplicitlyAuthorized(UUID targetUuid, UUID viewerUuid) {
        if (targetUuid == null || viewerUuid == null) return false;
        Set<UUID> viewers = authorizedViewers.get(targetUuid);
        return viewers != null && viewers.contains(viewerUuid);
    }

    public Set<UUID> getAuthorizedViewers(UUID targetUuid) {
        if (targetUuid == null) return Set.of();
        Set<UUID> viewers = authorizedViewers.get(targetUuid);
        return viewers != null ? Collections.unmodifiableSet(new HashSet<>(viewers)) : Set.of();
    }

    public void authorize(MinecraftServer server, UUID targetUuid, UUID viewerUuid) {
        if (targetUuid == null || viewerUuid == null || targetUuid.equals(viewerUuid)) return;
        authorizedViewers.computeIfAbsent(targetUuid, k -> ConcurrentHashMap.newKeySet()).add(viewerUuid);
        markDirty(server, this);
    }

    public boolean revoke(MinecraftServer server, UUID targetUuid, UUID viewerUuid) {
        if (targetUuid == null || viewerUuid == null) return false;
        Set<UUID> viewers = authorizedViewers.get(targetUuid);
        if (viewers == null || !viewers.remove(viewerUuid)) {
            return false;
        }
        if (viewers.isEmpty()) {
            authorizedViewers.remove(targetUuid);
        }
        markDirty(server, this);
        return true;
    }

    public Set<UUID> revokeAll(MinecraftServer server, UUID targetUuid) {
        if (targetUuid == null) return Set.of();
        Set<UUID> removed = authorizedViewers.remove(targetUuid);
        if (removed == null || removed.isEmpty()) {
            return Set.of();
        }
        markDirty(server, this);
        return new HashSet<>(removed);
    }

    /**
     * Authoritative check for whether {@code viewerUuid} is permitted to view {@code targetUuid}'s
     * personal bodycam feed (explicitly approved in {@link BodycamConsentSavedData}, or optional
     * FTB Teams auto-consent if enabled by the server).
     */
    public static boolean isAuthorized(@Nullable MinecraftServer server, @Nullable UUID targetUuid, @Nullable UUID viewerUuid) {
        if (targetUuid == null || viewerUuid == null) return false;
        if (targetUuid.equals(viewerUuid)) return true;
        if (!ServerConfig.isRequireBodycamConsent()) return true;
        if (server == null) return false;

        if (get(server).isExplicitlyAuthorized(targetUuid, viewerUuid)) {
            return true;
        }
        if (ServerConfig.isAllowFtbTeamsAutoConsent() && ModList.get().isLoaded("ftbteams")) {
            ServerPlayer viewer = server.getPlayerList().getPlayer(viewerUuid);
            ServerPlayer target = server.getPlayerList().getPlayer(targetUuid);
            if (viewer != null && target != null) {
                UUID viewerTeam = FtbSecurityCompat.getPlayerTeamId(viewer);
                UUID targetTeam = FtbSecurityCompat.getPlayerTeamId(target);
                if (viewerTeam != null && targetTeam != null
                        && FtbSecurityCompat.areTeamsAlliedOrSame(viewerTeam, targetTeam)) {
                    return true;
                }
            }
        }
        return false;
    }
}
