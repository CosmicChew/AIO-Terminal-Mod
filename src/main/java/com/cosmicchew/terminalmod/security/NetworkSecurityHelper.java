package com.cosmicchew.terminalmod.security;

import com.cosmicchew.terminalmod.block.*;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.storage.network.StorageNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;

/**
 * Propagates terminal network security across all adjacent and cable-linked network blocks (Refined Storage style).
 */
public final class NetworkSecurityHelper {
    private NetworkSecurityHelper() {}

    /**
     * Traverses adjacent blocks and conduits (bounded BFS, max 128 hops) to locate the controlling TerminalBlockEntity.
     * Returns null if the block is standalone (not connected to any Terminal network).
     */
    public static TerminalBlockEntity getNetworkTerminal(Level level, BlockPos pos) {
        if (level == null || !level.isLoaded(pos)) return null;

        if (level.getBlockEntity(pos) instanceof TerminalBlockEntity directTerminal) {
            return directTerminal;
        }

        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        visited.add(pos);
        queue.add(pos);

        int maxHops = 128;
        int hops = 0;

        while (!queue.isEmpty() && hops < maxHops) {
            BlockPos cur = queue.poll();
            hops++;

            for (Direction dir : Direction.values()) {
                BlockPos nPos = cur.relative(dir);
                if (visited.contains(nPos) || !level.isLoaded(nPos)) continue;
                visited.add(nPos);

                BlockState state = level.getBlockState(nPos);
                Block block = state.getBlock();

                if (level.getBlockEntity(nPos) instanceof TerminalBlockEntity tbe) {
                    return tbe;
                }

                if (isConduitOrNetworkDevice(level, nPos, block)) {
                    queue.add(nPos);
                }
            }
        }
        return null;
    }

    /**
     * Returns whether the given block is a conduit or terminal network block capable of conducting network traffic.
     */
    public static boolean isConduitOrNetworkDevice(Level level, BlockPos pos, Block block) {
        if (StorageNetwork.isConduitNode(level, pos, block)) return true;
        return isTerminalNetworkBlock(block);
    }

    /**
     * Returns whether the given block is an official terminal network block.
     */
    public static boolean isTerminalNetworkBlock(Block block) {
        return block instanceof DriveBayBlock
                || block instanceof UniversalCableBlock
                || block instanceof ItemPipeBlock
                || block instanceof FluidPipeBlock
                || block instanceof PowerCableBlock
                || block instanceof EnergyCellBlock
                || block instanceof CreativeEnergyCellBlock
                || block instanceof DiskWorkbenchBlock
                || block instanceof SolidGeneratorBlock
                || block instanceof FluidGeneratorBlock
                || block instanceof FluidTankBlock
                || block instanceof TankValveBlock
                || block instanceof TieredMachineBlock
                || block instanceof SolarPanelBlock
                || block instanceof NuclearReactorBlock
                || block instanceof ChargeStationPlateBlock;
    }

    /**
     * Resolves the authoritative AccessRole for a player interacting with any block in the network.
     * Returns AccessRole.OWNER if the block is standalone (unlinked).
     */
    public static AccessRole getNetworkAccessRole(Level level, BlockPos pos, Player player) {
        TerminalBlockEntity terminal = getNetworkTerminal(level, pos);
        if (terminal == null) {
            return AccessRole.OWNER; // Standalone fallback
        }
        return terminal.getAccessRole(player);
    }

    /**
     * Determines if a player can open a Drive Bay block's GUI.
     * Allows OWNER, FULL_ACCESS, and OP. Strictly blocks NONE, READ_ONLY, and DEPOSIT_ONLY when linked.
     */
    public static boolean canOpenDriveBay(Level level, BlockPos pos, Player player) {
        TerminalBlockEntity terminal = getNetworkTerminal(level, pos);
        if (terminal == null) {
            return true; // Standalone fallback
        }
        if (isOp(player)) return true;
        AccessRole role = terminal.getAccessRole(player);
        return role == AccessRole.OWNER || role == AccessRole.FULL_ACCESS;
    }

    /**
     * Determines if a player can break a block connected to a protected Terminal network.
     * Only the Terminal's OWNER (or OP) can dismantle network blocks. Standalone blocks can be broken freely.
     */
    public static boolean canBreakNetworkBlock(Level level, BlockPos pos, Player player) {
        TerminalBlockEntity terminal = getNetworkTerminal(level, pos);
        if (terminal == null) {
            return true; // Standalone fallback
        }
        if (isOp(player)) return true;
        AccessRole role = terminal.getAccessRole(player);
        return role == AccessRole.OWNER;
    }

    /**
     * Determines if a player can attach automation (hoppers, pipes, etc.) to a Terminal network.
     * Standalone fallback allows placement. On linked networks, requires OWNER or FULL_ACCESS (or OP).
     * Strictly rejects NONE, READ_ONLY, and DEPOSIT_ONLY.
     */
    public static boolean canAttachAutomation(Level level, BlockPos pos, Player player) {
        TerminalBlockEntity terminal = getNetworkTerminal(level, pos);
        if (terminal == null) {
            return true; // Standalone fallback
        }
        if (isOp(player)) return true;
        AccessRole role = terminal.getAccessRole(player);
        return role == AccessRole.OWNER || role == AccessRole.FULL_ACCESS;
    }

    /**
     * Checks if a placed block is an automation block (hopper, pipe, conduit, duct, or capability provider).
     */
    public static boolean isAutomationBlock(Level level, BlockPos pos, BlockState state) {
        Block block = state.getBlock();
        if (block instanceof net.minecraft.world.level.block.HopperBlock) return true;
        if (block instanceof ItemPipeBlock || block instanceof FluidPipeBlock || block instanceof UniversalCableBlock || block instanceof PowerCableBlock) return true;
        String name = block.getClass().getSimpleName().toLowerCase();
        if (name.contains("pipe") || name.contains("hopper") || name.contains("cable") || name.contains("conduit") || name.contains("duct") || name.contains("chute") || name.contains("importer")) {
            return true;
        }
        for (Direction dir : Direction.values()) {
            if (level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, pos, dir) != null) return true;
            if (level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK, pos, dir) != null) return true;
        }
        return false;
    }

    private static final TagKey<Item> C_TOOLS_WRENCH = TagKey.create(Registries.ITEM, Identifier.parse("c:tools/wrench"));
    private static final TagKey<Item> C_WRENCHES = TagKey.create(Registries.ITEM, Identifier.parse("c:wrenches"));
    private static final TagKey<Item> FORGE_TOOLS_WRENCH = TagKey.create(Registries.ITEM, Identifier.parse("forge:tools/wrench"));

    /**
     * Checks if a player has server operator privileges.
     */
    public static boolean isOp(Player player) {
        if (player == null) return false;
        if (player.level().getServer() == null) return false;
        return player.level().getServer().getPlayerList().isOp(player.nameAndId());
    }

    /**
     * Determines if a player can dismantle or rotate a Terminal or network block with a wrench.
     * Only the Terminal's OWNER (or OP) can dismantle or rotate. Standalone blocks can be dismantled/rotated freely.
     */
    public static boolean canDismantleOrRotate(Level level, BlockPos pos, Player player) {
        TerminalBlockEntity terminal = getNetworkTerminal(level, pos);
        if (terminal == null) {
            return true; // Standalone fallback
        }
        if (terminal.getOwnerUuid() == null) {
            return true; // Unclaimed network allows owner setup
        }
        if (isOp(player)) return true;
        AccessRole role = terminal.getAccessRole(player);
        return role == AccessRole.OWNER;
    }

    /**
     * Identifies if an item is an Engineer's Wrench or any third-party modded wrench.
     */
    public static boolean isWrench(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.getItem() instanceof com.cosmicchew.terminalmod.item.WrenchItem) return true;
        if (stack.is(C_TOOLS_WRENCH)) return true;
        if (stack.is(C_WRENCHES)) return true;
        if (stack.is(FORGE_TOOLS_WRENCH)) return true;
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().toLowerCase();
        return path.contains("wrench") || path.contains("configurator") || path.contains("crowbar") || path.contains("hammer");
    }

    /**
     * Returns true if the stack is a Squad Link Card, Biometric Access Card, or Command Tablet
     * that must bind/interact with Drones or Mek Followers rather than picking them up.
     */
    public static boolean isEntityBindingOrCommandTool(ItemStack stack) {
        if (stack.isEmpty()) return false;
        var item = stack.getItem();
        return item instanceof com.cosmicchew.terminalmod.item.SquadLinkCardItem
                || item instanceof com.cosmicchew.terminalmod.item.AccessCardItem
                || item instanceof com.cosmicchew.terminalmod.item.AioCommandTabletItem
                || item instanceof com.cosmicchew.terminalmod.item.TacticalTabletItem;
    }

    public static boolean hasEntityBindingOrCommandTool(Player player) {
        if (player == null) return false;
        return isEntityBindingOrCommandTool(player.getMainHandItem())
                || isEntityBindingOrCommandTool(player.getOffhandItem());
    }

    /**
     * Strict entity-type whitelist for Squad Link Cards and Tactical Bodycam / Tactical Table feeds:
     * ONLY Players, AIO Mek Followers, and Scout/Security Drones are valid squad targets.
     */
    public static boolean isValidSquadLinkEntityType(@org.jetbrains.annotations.Nullable net.minecraft.world.entity.LivingEntity target) {
        return target instanceof net.minecraft.world.entity.player.Player
                || target instanceof com.cosmicchew.terminalmod.entity.MekFollowerEntity
                || target instanceof com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
    }

    /**
     * Strict stored kind-string whitelist used to prune legacy/invalid card entries even when unloaded.
     */
    public static boolean isValidSquadLinkKind(@org.jetbrains.annotations.Nullable String entityKind) {
        if (entityKind == null) return false;
        String k = entityKind.trim().toLowerCase(java.util.Locale.ROOT);
        return k.equals("player") || k.equals("mek") || k.equals("drone");
    }

    /**
     * Server-authoritative permission check for linking a Squad Link Card or streaming a Tactical Bodycam
     * feed from a target entity. Enforces the strict squad whitelist (other Players, owned/allied AIO Mek
     * Followers, and owned/allied Scout Drones) BEFORE any OP/team checks.
     */
    public static boolean canLinkBodycamTarget(net.minecraft.server.level.ServerPlayer viewer, net.minecraft.world.entity.LivingEntity target) {
        if (viewer == null || target == null) return false;
        if (target instanceof net.minecraft.world.entity.player.Player tp && viewer.getUUID().equals(tp.getUUID())) {
            return false;
        }
        return canStreamBodycamTarget(viewer, target);
    }

    public static boolean canStreamBodycamTarget(net.minecraft.server.level.ServerPlayer viewer, net.minecraft.world.entity.LivingEntity target) {
        if (viewer == null || target == null || !target.isAlive()) return false;
        // Strict entity whitelist FIRST (even OPs/singleplayer cannot link/stream passive or hostile mobs)
        if (!isValidSquadLinkEntityType(target)) return false;

        // Players: self allowed for server-side validation; other players strictly require BodycamConsentSavedData authorization
        if (target instanceof net.minecraft.world.entity.player.Player targetPlayer) {
            if (viewer.getUUID().equals(targetPlayer.getUUID())) return true;
            return BodycamConsentSavedData.isAuthorized(viewer.level().getServer(), targetPlayer.getUUID(), viewer.getUUID());
        }

        // AIO Mek Followers: owner, allied/same team, or OP
        if (target instanceof com.cosmicchew.terminalmod.entity.MekFollowerEntity mek) {
            if (isOp(viewer)) return true;
            java.util.UUID unitOwner = mek.getOwnerUUID();
            return unitOwner != null && (unitOwner.equals(viewer.getUUID()) || arePlayersAllied(viewer, unitOwner));
        }

        // Scout / Security Drones: owner, allied/same team, drone access policy, or OP
        if (target instanceof com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity drone) {
            if (isOp(viewer)) return true;
            if (drone.canAccess(viewer)) return true;
            java.util.UUID unitOwner = drone.getOwnerUUID();
            return unitOwner != null && (unitOwner.equals(viewer.getUUID()) || arePlayersAllied(viewer, unitOwner));
        }

        return false;
    }

    private static boolean arePlayersAllied(net.minecraft.server.level.ServerPlayer viewer, java.util.UUID otherPlayerUuid) {
        if (viewer == null || otherPlayerUuid == null) return false;
        if (viewer.getUUID().equals(otherPlayerUuid)) return true;
        java.util.UUID viewerTeam = com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat.getPlayerTeamId(viewer);
        if (viewerTeam != null
                && com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat.isPlayerInOrAlliedWithTeam(viewerTeam, otherPlayerUuid)) {
            return true;
        }
        var server = viewer.level().getServer();
        if (server != null) {
            net.minecraft.server.level.ServerPlayer other = server.getPlayerList().getPlayer(otherPlayerUuid);
            if (other != null && viewer.isAlliedTo(other)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Checks whether the viewer carries a bound Biometric Access Card for the given player UUID.
     */
    public static boolean hasBiometricAccessCardFor(net.minecraft.server.level.ServerPlayer viewer, java.util.UUID targetPlayerUuid) {
        if (viewer == null || targetPlayerUuid == null) return false;
        var inv = viewer.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.getItem() instanceof com.cosmicchew.terminalmod.item.AccessCardItem
                    && com.cosmicchew.terminalmod.item.AccessCardItem.isBound(stack)) {
                java.util.UUID bound = com.cosmicchew.terminalmod.item.AccessCardItem.getBoundUUID(stack);
                if (targetPlayerUuid.equals(bound)) {
                    return true;
                }
            }
        }
        return false;
    }
}
