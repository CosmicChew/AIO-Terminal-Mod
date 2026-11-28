package com.cosmicchew.terminalmod.compat.ftb;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public class FtbSecurityCompat {
    public static final String FTB_TEAMS_MODID = "ftbteams";
    public static final String FTB_CHUNKS_MODID = "ftbchunks";

    public static boolean isFtbTeamsLoaded() {
        return ModList.get().isLoaded(FTB_TEAMS_MODID);
    }

    public static boolean isFtbChunksLoaded() {
        return ModList.get().isLoaded(FTB_CHUNKS_MODID);
    }

    /**
     * Resolves the FTB Team UUID that the given player belongs to, or null if player is not in a team.
     */
    public static UUID getPlayerTeamId(ServerPlayer player) {
        if (!isFtbTeamsLoaded() || player == null) return null;
        try {
            Class<?> apiClass = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI");
            Object api = apiClass.getMethod("api").invoke(null);
            Object manager = api.getClass().getMethod("getManager").invoke(api);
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
            Class<?> apiClass = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI");
            Object api = apiClass.getMethod("api").invoke(null);
            Object manager = api.getClass().getMethod("getManager").invoke(api);
            Object teamOpt = manager.getClass().getMethod("getTeamByID", UUID.class).invoke(manager, teamId);
            Object team = (teamOpt instanceof Optional<?> opt) ? opt.orElse(null) : teamOpt;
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
        try {
            Class<?> apiClass = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI");
            Object api = apiClass.getMethod("api").invoke(null);
            Object manager = api.getClass().getMethod("getManager").invoke(api);
            Object teamOpt = manager.getClass().getMethod("getTeamByID", UUID.class).invoke(manager, teamId);
            Object team = (teamOpt instanceof Optional<?> opt) ? opt.orElse(null) : teamOpt;
            if (team != null) {
                try {
                    return (boolean) team.getClass().getMethod("isMember", UUID.class).invoke(team, player.getUUID());
                } catch (NoSuchMethodException e) {
                    Object members = team.getClass().getMethod("getMembers").invoke(team);
                    if (members instanceof Collection<?> col) {
                        return col.contains(player.getUUID());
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
        try {
            Class<?> apiClass = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI");
            Object api = apiClass.getMethod("api").invoke(null);
            Object manager = api.getClass().getMethod("getManager").invoke(api);
            Object teamOpt = manager.getClass().getMethod("getTeamByID", UUID.class).invoke(manager, teamId);
            Object team = (teamOpt instanceof Optional<?> opt) ? opt.orElse(null) : teamOpt;
            if (team != null) {
                try {
                    return (boolean) team.getClass().getMethod("isAlly", UUID.class).invoke(team, player.getUUID());
                } catch (Throwable ignored) {
                    Object rank = team.getClass().getMethod("getRankForPlayer", UUID.class).invoke(team, player.getUUID());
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
     * Checks if FTB Chunks claim settings allow the player to interact with blocks at pos.
     * Returns true if unclaimed, or if the player is allowed by FTB Chunks claim rules.
     */
    public static boolean canInteractInClaim(ServerPlayer player, BlockPos pos) {
        if (!isFtbChunksLoaded() || player == null || pos == null) return true;
        try {
            Class<?> apiClass = Class.forName("dev.ftb.mods.ftbchunks.api.FTBChunksAPI");
            Object api = apiClass.getMethod("api").invoke(null);
            Object manager = api.getClass().getMethod("getManager").invoke(api);
            ChunkPos chunkPos = new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4);
            Object chunk = manager.getClass().getMethod("getChunk", ChunkPos.class).invoke(manager, chunkPos);
            if (chunk == null) return true; // Unclaimed / wilderness
            try {
                return (boolean) chunk.getClass().getMethod("canPlayerUseBlock", ServerPlayer.class, BlockPos.class).invoke(chunk, player, pos);
            } catch (Throwable ignored) {
                return true;
            }
        } catch (Throwable ignored) {
            return true;
        }
    }
}
