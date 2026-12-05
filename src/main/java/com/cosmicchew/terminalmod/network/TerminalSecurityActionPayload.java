package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat;
import com.cosmicchew.terminalmod.item.AccessCardItem;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.item.TerminalItem;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import com.cosmicchew.terminalmod.security.AccessEntry;
import com.cosmicchew.terminalmod.security.AccessRole;
import com.cosmicchew.terminalmod.security.SecurityMode;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

public record TerminalSecurityActionPayload(
        int containerId,
        int action,
        int intArg,
        String strArg,
        String uuidStr
) implements CustomPacketPayload {
    public static final Type<TerminalSecurityActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "terminal_security_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TerminalSecurityActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TerminalSecurityActionPayload::containerId,
            ByteBufCodecs.VAR_INT, TerminalSecurityActionPayload::action,
            ByteBufCodecs.VAR_INT, TerminalSecurityActionPayload::intArg,
            ByteBufCodecs.STRING_UTF8, TerminalSecurityActionPayload::strArg,
            ByteBufCodecs.STRING_UTF8, TerminalSecurityActionPayload::uuidStr,
            TerminalSecurityActionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalSecurityActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (player instanceof ServerPlayer serverPlayer && player.containerMenu instanceof TerminalMenu menu && menu.containerId == payload.containerId()) {
                TerminalBlockEntity be = menu.getBlockEntity();
                if (be != null) {
                    AccessRole role = be.getAccessRole(serverPlayer);
                    if (role == AccessRole.OWNER || (serverPlayer.level().getServer() != null && serverPlayer.level().getServer().getPlayerList().isOp(serverPlayer.nameAndId()))) {
                        switch (payload.action()) {
                            case 0 -> be.setSecurityMode(SecurityMode.byId(payload.intArg()));
                            case 1 -> {
                                if (FtbSecurityCompat.isFtbTeamsLoaded()) {
                                    UUID teamId = FtbSecurityCompat.getPlayerTeamId(serverPlayer);
                                    if (teamId != null) {
                                        String teamName = FtbSecurityCompat.getTeamName(teamId, serverPlayer.level());
                                        be.setLockedTeam(teamId, teamName);
                                    }
                                }
                            }
                            case 2 -> be.setTeamMemberRole(AccessRole.byId(payload.intArg()));
                            case 3 -> be.setAllyRole(AccessRole.byId(payload.intArg()));
                            case 4 -> be.setRespectFtbClaims(!be.isRespectFtbClaims());
                            case 5 -> {
                                try {
                                    UUID uid = UUID.fromString(payload.uuidStr());
                                    AccessRole r = AccessRole.byId(payload.intArg());
                                    be.addWhitelistEntry(new AccessEntry(uid, payload.strArg(), r));
                                } catch (IllegalArgumentException ignored) {
                                }
                            }
                            case 6 -> {
                                try {
                                    UUID uid = UUID.fromString(payload.uuidStr());
                                    be.removeWhitelistEntry(uid);
                                } catch (IllegalArgumentException ignored) {
                                }
                            }
                            case 7 -> {
                                ItemStack carried = menu.getCarried();
                                if (!carried.isEmpty() && carried.getItem() instanceof AccessCardItem && AccessCardItem.isBound(carried)) {
                                    UUID uid = AccessCardItem.getBoundUUID(carried);
                                    String name = AccessCardItem.getBoundName(carried);
                                    AccessRole r = AccessCardItem.getRole(carried);
                                    if (uid != null) {
                                        be.addWhitelistEntry(new AccessEntry(uid, name, r));
                                    }
                                }
                            }
                            case 8 -> {
                                // Safe Legacy Claiming - STRICT NO-OVERRIDE GUARD:
                                if (be.getOwnerUuid() != null) return;
                                be.setOwner(serverPlayer.getUUID(), serverPlayer.getName().getString());
                            }
                            case 9 -> {
                                // Ownership Transfer:
                                try {
                                    UUID targetUuid = UUID.fromString(payload.uuidStr());
                                    String targetName = payload.strArg();
                                    UUID oldOwnerUuid = be.getOwnerUuid();
                                    String oldOwnerName = be.getOwnerName();

                                    be.setOwner(targetUuid, targetName);
                                    if (oldOwnerUuid != null && !oldOwnerUuid.equals(targetUuid)) {
                                        be.addWhitelistEntry(new AccessEntry(oldOwnerUuid, (oldOwnerName != null && !oldOwnerName.isEmpty()) ? oldOwnerName : "Owner", AccessRole.FULL_ACCESS));
                                    }
                                } catch (IllegalArgumentException ignored) {
                                }
                            }
                            case 10 -> be.setAllowExternalAutomation(!be.isAllowExternalAutomation());
                        }
                        be.setChanged();
                        be.syncAllOpenMenus(null);
                        menu.broadcastFullSync();
                        menu.broadcastChanges();
                    }
                } else {
                    ItemStack stack = menu.findLiveTerminalStack();
                    if (!stack.isEmpty() && (stack.getItem() instanceof TerminalItem || stack.getItem() instanceof AioMekArmorItem)) {
                        AccessRole role = TerminalItem.getStandaloneAccessRole(stack, serverPlayer);
                        boolean isOp = serverPlayer.level().getServer() != null && serverPlayer.level().getServer().getPlayerList().isOp(serverPlayer.nameAndId());

                        if (payload.action() == 8) {
                            // Safe Standalone Claiming - STRICT NO-OVERRIDE GUARD:
                            if (TerminalItem.hasStandaloneOwner(stack)) return;
                            TerminalItem.claimStandaloneOwnership(stack, serverPlayer);
                            if (stack != menu.getTerminalStack() && !menu.getTerminalStack().isEmpty()) {
                                menu.getTerminalStack().set(DataComponents.CUSTOM_DATA, stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY));
                            }
                            serverPlayer.getInventory().setChanged();
                            menu.broadcastFullSync();
                            menu.broadcastChanges();
                            return;
                        }

                        if (role == AccessRole.OWNER || isOp) {
                            switch (payload.action()) {
                                case 0 -> TerminalItem.setStandaloneSecurityMode(stack, SecurityMode.byId(payload.intArg()));
                                case 1 -> {
                                    if (FtbSecurityCompat.isFtbTeamsLoaded()) {
                                        UUID teamId = FtbSecurityCompat.getPlayerTeamId(serverPlayer);
                                        if (teamId != null) {
                                            String teamName = FtbSecurityCompat.getTeamName(teamId, serverPlayer.level());
                                            TerminalItem.setStandaloneLockedTeam(stack, teamId, teamName);
                                        }
                                    }
                                }
                                case 2 -> TerminalItem.setStandaloneTeamMemberRole(stack, AccessRole.byId(payload.intArg()));
                                case 3 -> TerminalItem.setStandaloneAllyRole(stack, AccessRole.byId(payload.intArg()));
                                case 4 -> TerminalItem.setStandaloneRespectFtbClaims(stack, !TerminalItem.isStandaloneRespectFtbClaims(stack));
                                case 5 -> {
                                    try {
                                        UUID uid = UUID.fromString(payload.uuidStr());
                                        AccessRole r = AccessRole.byId(payload.intArg());
                                        TerminalItem.addStandaloneWhitelistEntry(stack, new AccessEntry(uid, payload.strArg(), r));
                                    } catch (IllegalArgumentException ignored) {
                                    }
                                }
                                case 6 -> {
                                    try {
                                        UUID uid = UUID.fromString(payload.uuidStr());
                                        TerminalItem.removeStandaloneWhitelistEntry(stack, uid);
                                    } catch (IllegalArgumentException ignored) {
                                    }
                                }
                                case 7 -> {
                                    ItemStack carried = menu.getCarried();
                                    if (!carried.isEmpty() && carried.getItem() instanceof AccessCardItem && AccessCardItem.isBound(carried)) {
                                        UUID uid = AccessCardItem.getBoundUUID(carried);
                                        String name = AccessCardItem.getBoundName(carried);
                                        AccessRole r = AccessCardItem.getRole(carried);
                                        if (uid != null) {
                                            TerminalItem.addStandaloneWhitelistEntry(stack, new AccessEntry(uid, name, r));
                                        }
                                    }
                                }
                                case 9 -> {
                                    // Standalone Ownership Transfer:
                                    try {
                                        UUID targetUuid = UUID.fromString(payload.uuidStr());
                                        String targetName = payload.strArg();
                                        TerminalItem.transferStandaloneOwnership(stack, targetUuid, targetName);
                                    } catch (IllegalArgumentException ignored) {
                                    }
                                }
                                case 10 -> {
                                    // External automation not applicable to handheld terminal
                                }
                            }
                            if (stack != menu.getTerminalStack() && !menu.getTerminalStack().isEmpty()) {
                                menu.getTerminalStack().set(DataComponents.CUSTOM_DATA, stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY));
                            }
                            serverPlayer.getInventory().setChanged();
                            menu.broadcastFullSync();
                            menu.broadcastChanges();
                        }
                    }
                }
            }
        });
    }
}
