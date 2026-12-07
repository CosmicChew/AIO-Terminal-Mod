package com.cosmicchew.terminalmod.compat.ftb;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public class FtbSecurityCompat {
    public static final String FTB_TEAMS_MODID = "ftbteams";
    public static final String FTB_CHUNKS_MODID = "ftbchunks";

    private static volatile boolean teamsResolved = false;
    @Nullable
    private static Method teamsApiMethod;
    @Nullable
    private static Method teamsGetManagerMethod;

    private static volatile boolean chunksResolved = false;
    @Nullable
    private static Method chunksApiMethod;
    @Nullable
    private static Method chunksGetManagerMethod;
    @Nullable
    private static Class<?> chunkDimPosClass;
    @Nullable
    private static Constructor<?> chunkDimPosBlockCtor;
    @Nullable
    private static Constructor<?> chunkDimPosChunkCtor;

    public static boolean isFtbTeamsLoaded() {
        return ModList.get().isLoaded(FTB_TEAMS_MODID);
    }

    public static boolean isFtbChunksLoaded() {
        return ModList.get().isLoaded(FTB_CHUNKS_MODID);
    }

    @Nullable
    private static Object getFtbTeamsManager() {
        if (!isFtbTeamsLoaded()) return null;
        if (!teamsResolved) {
            synchronized (FtbSecurityCompat.class) {
                if (!teamsResolved) {
                    try {
                        Class<?> apiClass = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI");
                        Method apiM = apiClass.getMethod("api");
                        Object api = apiM.invoke(null);
                        teamsGetManagerMethod = api.getClass().getMethod("getManager");
                        teamsApiMethod = apiM;
                    } catch (Throwable ignored) {
                        teamsApiMethod = null;
                        teamsGetManagerMethod = null;
                    } finally {
                        teamsResolved = true;
                    }
                }
            }
        }
        if (teamsApiMethod == null || teamsGetManagerMethod == null) return null;
        try {
            Object api = teamsApiMethod.invoke(null);
            return api != null ? teamsGetManagerMethod.invoke(api) : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Resolves the FTB Team UUID that the given player belongs to, or null if player is not in a team.
     */
    public static UUID getPlayerTeamId(ServerPlayer player) {
        if (!isFtbTeamsLoaded() || player == null) return null;
        try {
            Object manager = getFtbTeamsManager();
            if (manager == null) return null;
            Object teamOpt = manager.getClass().getMethod("getTeamForPlayer", ServerPlayer.class).invoke(manager, player);
            if (teamOpt instanceof Optional<?> opt) {
                if (opt.isPresent()) {
                    Object team = opt.get();
                    return (UUID) team.getClass().getMethod("getId").invoke(team);
                }
            } else if (teamOpt != null) {
                return (UUID) teamOpt.getClass().getMethod("getId").invoke(teamOpt);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /**
     * Resolves the display name of the specified FTB Team.
     */
    public static String getTeamName(UUID teamId, Level level) {
        if (!isFtbTeamsLoaded() || teamId == null) return "";
        try {
            Object team = resolveTeamById(teamId);
            if (team != null) {
                Object nameObj = team.getClass().getMethod("getName").invoke(team);
                if (nameObj instanceof Component comp) return comp.getString();
                if (nameObj != null) return nameObj.toString();
            }
        } catch (Throwable ignored) {
        }
        return "FTB Team (" + teamId.toString().substring(0, Math.min(8, teamId.toString().length())) + ")";
    }

    /**
     * Checks if the player is a recognized member of the specified FTB Team.
     */
    public static boolean isTeamMember(UUID teamId, ServerPlayer player) {
        if (!isFtbTeamsLoaded() || teamId == null || player == null) return false;
        return isPlayerMemberOfTeam(teamId, player.getUUID());
    }

    /**
     * Checks if the player UUID is a member of the specified FTB Team.
     */
    public static boolean isPlayerMemberOfTeam(UUID teamId, UUID playerUuid) {
        if (!isFtbTeamsLoaded() || teamId == null || playerUuid == null) return false;
        try {
            Object team = resolveTeamById(teamId);
            if (team != null) {
                try {
                    return (boolean) team.getClass().getMethod("isMember", UUID.class).invoke(team, playerUuid);
                } catch (NoSuchMethodException e) {
                    Object members = team.getClass().getMethod("getMembers").invoke(team);
                    if (members instanceof Collection<?> col) {
                        return col.contains(playerUuid);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /**
     * Checks if the player is recognized as an Ally of the specified FTB Team.
     */
    public static boolean isTeamAlly(UUID teamId, ServerPlayer player) {
        if (!isFtbTeamsLoaded() || teamId == null || player == null) return false;
        return isPlayerAllyOfTeam(teamId, player.getUUID());
    }

    /**
     * Checks if the player UUID is recognized as an Ally (or higher) of the specified FTB Team.
     */
    public static boolean isPlayerAllyOfTeam(UUID teamId, UUID playerUuid) {
        if (!isFtbTeamsLoaded() || teamId == null || playerUuid == null) return false;
        try {
            Object team = resolveTeamById(teamId);
            if (team != null) {
                try {
                    return (boolean) team.getClass().getMethod("isAlly", UUID.class).invoke(team, playerUuid);
                } catch (Throwable ignored) {
                    Object rank = team.getClass().getMethod("getRankForPlayer", UUID.class).invoke(team, playerUuid);
                    if (rank != null) {
                        return (boolean) rank.getClass().getMethod("isAllyOrBetter").invoke(rank);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /**
     * Checks if the given player UUID is a member or ally of the given FTB Team.
     */
    public static boolean isPlayerInOrAlliedWithTeam(UUID teamId, UUID playerUuid) {
        if (teamId == null || playerUuid == null) return false;
        if (teamId.equals(playerUuid)) return true;
        return isPlayerMemberOfTeam(teamId, playerUuid) || isPlayerAllyOfTeam(teamId, playerUuid);
    }

    /**
     * Checks whether two FTB Teams are the same team or allied.
     */
    public static boolean areTeamsAlliedOrSame(@Nullable UUID teamA, @Nullable UUID teamB) {
        if (teamA == null || teamB == null) return false;
        if (teamA.equals(teamB)) return true;
        if (!isFtbTeamsLoaded()) return false;
        try {
            Object teamObjA = resolveTeamById(teamA);
            Object teamObjB = resolveTeamById(teamB);
            if (teamObjA == null || teamObjB == null) return false;

            // Check if any member of teamA is an ally or member of teamB
            Object membersObj = teamObjA.getClass().getMethod("getMembers").invoke(teamObjA);
            if (membersObj instanceof Collection<?> members) {
                for (Object member : members) {
                    if (member instanceof UUID memberUuid && isPlayerInOrAlliedWithTeam(teamB, memberUuid)) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /**
     * Resolves the owning FTB Team UUID for a claimed chunk at `pos`, or null if unclaimed or FTB Chunks is not loaded.
     */
    @Nullable
    public static UUID getChunkClaimOwnerTeamId(Level level, BlockPos pos) {
        if (!isFtbChunksLoaded() || !(level instanceof ServerLevel) || pos == null) return null;
        try {
            Object chunk = resolveClaimedChunk(level, pos);
            if (chunk == null) return null;

            // Common FTB Chunks API path: ClaimedChunk#getTeamData() -> ChunkTeamData#getTeam().getId() / getTeamId()
            try {
                Object teamData = chunk.getClass().getMethod("getTeamData").invoke(chunk);
                if (teamData != null) {
                    try {
                        Object team = teamData.getClass().getMethod("getTeam").invoke(teamData);
                        if (team != null) {
                            Object id = team.getClass().getMethod("getId").invoke(team);
                            if (id instanceof UUID uuid) return uuid;
                        }
                    } catch (Throwable ignored) {
                    }
                    try {
                        Object id = teamData.getClass().getMethod("getTeamId").invoke(teamData);
                        if (id instanceof UUID uuid) return uuid;
                    } catch (Throwable ignored) {
                    }
                }
            } catch (Throwable ignored) {
            }

            // Alternate path: ClaimedChunk#getTeam() -> Team#getId()
            try {
                Object team = chunk.getClass().getMethod("getTeam").invoke(chunk);
                if (team != null) {
                    Object id = team.getClass().getMethod("getId").invoke(team);
                    if (id instanceof UUID uuid) return uuid;
                }
            } catch (Throwable ignored) {
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /**
     * Soft-dependency FTB Chunks / FTB Teams automation check for pipes, pumps, tanks, and Terminals.
     * - Always returns true if FTB Chunks is not loaded, on client side, or within the same chunk.
     * - Always returns true if the target chunk is unclaimed wilderness.
     * - Returns true if the target chunk belongs to the same or allied team as the actor chunk, the linked network team,
     *   or the linked network owner.
     * - Returns false only when crossing into a DIFFERENT, non-allied team's FTB claimed chunk.
     */
    public static boolean canAutomateAcrossPositions(
            Level level,
            BlockPos actorPos,
            BlockPos targetPos,
            @Nullable UUID networkOwnerUuid,
            @Nullable UUID networkTeamId
    ) {
        if (!isFtbChunksLoaded() || !(level instanceof ServerLevel) || actorPos == null || targetPos == null) {
            return true;
        }
        // Same-chunk automation is always permitted (e.g., player/team base inside their claimed chunk)
        if ((actorPos.getX() >> 4) == (targetPos.getX() >> 4)
                && (actorPos.getZ() >> 4) == (targetPos.getZ() >> 4)) {
            return true;
        }

        UUID targetTeamId = getChunkClaimOwnerTeamId(level, targetPos);
        if (targetTeamId == null) {
            return true; // Unclaimed wilderness
        }

        UUID actorTeamId = getChunkClaimOwnerTeamId(level, actorPos);
        if (actorTeamId != null && areTeamsAlliedOrSame(actorTeamId, targetTeamId)) {
            return true;
        }
        if (networkTeamId != null && areTeamsAlliedOrSame(networkTeamId, targetTeamId)) {
            return true;
        }
        if (networkOwnerUuid != null && isPlayerInOrAlliedWithTeam(targetTeamId, networkOwnerUuid)) {
            return true;
        }

        return false;
    }

    public static boolean canAutomateAt(Level level, BlockPos actorPos, BlockPos targetPos) {
        return canAutomateAcrossPositions(level, actorPos, targetPos, null, null);
    }

    /**
     * Checks if FTB Chunks claim settings allow the player to interact with blocks at pos.
     * Returns true if unclaimed, or if the player is allowed by FTB Chunks claim rules.
     */
    public static boolean canInteractInClaim(ServerPlayer player, BlockPos pos) {
        if (!isFtbChunksLoaded() || player == null || pos == null) return true;
        try {
            Object chunk = resolveClaimedChunk(player.level(), pos);
            if (chunk == null) return true; // Unclaimed / wilderness
            try {
                return (boolean) chunk.getClass().getMethod("canPlayerUseBlock", ServerPlayer.class, BlockPos.class).invoke(chunk, player, pos);
            } catch (Throwable ignored) {
                UUID claimOwner = getChunkClaimOwnerTeamId(player.level(), pos);
                return claimOwner == null || isPlayerInOrAlliedWithTeam(claimOwner, player.getUUID());
            }
        } catch (Throwable ignored) {
            return true;
        }
    }

    @Nullable
    private static Object resolveTeamById(UUID teamId) {
        try {
            Object manager = getFtbTeamsManager();
            if (manager == null) return null;
            Object teamOpt = manager.getClass().getMethod("getTeamByID", UUID.class).invoke(manager, teamId);
            return (teamOpt instanceof Optional<?> opt) ? opt.orElse(null) : teamOpt;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void ensureChunksResolved() {
        if (chunksResolved) return;
        synchronized (FtbSecurityCompat.class) {
            if (chunksResolved) return;
            try {
                Class<?> apiClass = Class.forName("dev.ftb.mods.ftbchunks.api.FTBChunksAPI");
                Method apiM = apiClass.getMethod("api");
                Object api = apiM.invoke(null);
                chunksGetManagerMethod = api.getClass().getMethod("getManager");
                chunksApiMethod = apiM;

                try {
                    Class<?> dimPosCls = Class.forName("dev.ftb.mods.ftblibrary.math.ChunkDimPos");
                    chunkDimPosClass = dimPosCls;
                    try {
                        chunkDimPosBlockCtor = dimPosCls.getConstructor(Level.class, BlockPos.class);
                    } catch (NoSuchMethodException ignored) {
                        chunkDimPosBlockCtor = null;
                    }
                    try {
                        chunkDimPosChunkCtor = dimPosCls.getConstructor(ResourceKey.class, ChunkPos.class);
                    } catch (NoSuchMethodException ignored) {
                        chunkDimPosChunkCtor = null;
                    }
                } catch (Throwable ignored) {
                    chunkDimPosClass = null;
                }
            } catch (Throwable ignored) {
                chunksApiMethod = null;
                chunksGetManagerMethod = null;
            } finally {
                chunksResolved = true;
            }
        }
    }

    @Nullable
    private static Object resolveClaimedChunk(Level level, BlockPos pos) {
        if (!isFtbChunksLoaded()) return null;
        ensureChunksResolved();
        if (chunksApiMethod == null || chunksGetManagerMethod == null) return null;
        try {
            Object api = chunksApiMethod.invoke(null);
            Object manager = api != null ? chunksGetManagerMethod.invoke(api) : null;
            if (manager == null) return null;

            ChunkPos chunkPos = new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4);

            // Preferred FTB Chunks API: ClaimedChunkManager#getChunk(ChunkDimPos)
            if (chunkDimPosClass != null) {
                try {
                    Object chunkDimPos = null;
                    if (chunkDimPosBlockCtor != null) {
                        chunkDimPos = chunkDimPosBlockCtor.newInstance(level, pos);
                    } else if (chunkDimPosChunkCtor != null) {
                        chunkDimPos = chunkDimPosChunkCtor.newInstance(level.dimension(), chunkPos);
                    }
                    if (chunkDimPos != null) {
                        Method getChunk = manager.getClass().getMethod("getChunk", chunkDimPosClass);
                        return getChunk.invoke(manager, chunkDimPos);
                    }
                } catch (Throwable ignored) {
                }
            }

            // Fallback: ClaimedChunkManager#getChunk(ChunkPos)
            try {
                Method getChunk = manager.getClass().getMethod("getChunk", ChunkPos.class);
                return getChunk.invoke(manager, chunkPos);
            } catch (Throwable ignored) {
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
