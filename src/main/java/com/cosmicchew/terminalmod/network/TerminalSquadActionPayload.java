package com.cosmicchew.terminalmod.network;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.entity.MekFollowerEntity;
import com.cosmicchew.terminalmod.entity.MekSquadManager;
import com.cosmicchew.terminalmod.item.MekFollowerCommandMode;
import com.cosmicchew.terminalmod.item.SquadFormation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Client -> Server squad command payload for formations, spacing, global squad orders, and per-follower actions.
 */
public record TerminalSquadActionPayload(int action, int entityId, int value) implements CustomPacketPayload {
    public static final int ACTION_REQUEST_SYNC = 0;
    public static final int ACTION_SET_FORMATION = 1;
    public static final int ACTION_SET_SPACING = 2; // value = spacing * 10
    public static final int ACTION_SQUAD_ORDER = 3; // 0=FOLLOW, 1=HOLD, 2=GUARD HERE, 3=CHARGE, 4=RALLY @ME
    public static final int ACTION_FOLLOWER_CYCLE_POSTURE = 4;
    public static final int ACTION_FOLLOWER_OPEN_GUI = 5;
    public static final int ACTION_FOLLOWER_PING = 6;
    public static final int ACTION_CYCLE_FORMATION_KEY = 7;
    public static final int ACTION_TOGGLE_TACTICAL_KEY = 8;
    public static final int ACTION_RESET_STATS = 9;
    public static final int ACTION_FOLLOWER_PACKAGE = 10;

    public static final Type<TerminalSquadActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(TerminalMod.MODID, "terminal_squad_action"));

    public static final StreamCodec<FriendlyByteBuf, TerminalSquadActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TerminalSquadActionPayload::action,
            ByteBufCodecs.VAR_INT, TerminalSquadActionPayload::entityId,
            ByteBufCodecs.VAR_INT, TerminalSquadActionPayload::value,
            TerminalSquadActionPayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TerminalSquadActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp) || !sp.isAlive() || !(sp.level() instanceof ServerLevel level)) return;

            MekSquadManager.SquadData squad = MekSquadManager.getSquadData(sp);
            List<MekFollowerEntity> owned = MekSquadManager.getOwnedFollowers(level, sp.getUUID());
            boolean showPreview = false;

            switch (payload.action()) {
                case ACTION_REQUEST_SYNC -> {
                    sendSync(sp, level, squad, owned, false);
                    return;
                }
                case ACTION_SET_FORMATION -> {
                    SquadFormation next = SquadFormation.byIndex(payload.value());
                    squad = squad.withFormation(next);
                    MekSquadManager.setSquadData(sp, squad);
                    showPreview = true;
                }
                case ACTION_CYCLE_FORMATION_KEY -> {
                    SquadFormation next = squad.formation().next();
                    squad = squad.withFormation(next);
                    MekSquadManager.setSquadData(sp, squad);
                    showPreview = true;
                    sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.squad.formation_cycled",
                            next.getDisplayName()).withStyle(ChatFormatting.AQUA));
                }
                case ACTION_SET_SPACING -> {
                    squad = squad.withSpacing(payload.value() / 10.0F);
                    MekSquadManager.setSquadData(sp, squad);
                    showPreview = true;
                }
                case ACTION_SQUAD_ORDER -> applySquadOrder(sp, level, owned, squad, payload.value());
                case ACTION_TOGGLE_TACTICAL_KEY -> {
                    boolean anyMoving = owned.stream().anyMatch(f -> f.getCommandMode() == MekFollowerCommandMode.FOLLOW);
                    int order = anyMoving ? 1 : 4; // Toggle between HOLD and RALLY @ME (FOLLOW)
                    applySquadOrder(sp, level, owned, squad, order);
                    sp.sendOverlayMessage(Component.translatable(anyMoving
                                    ? "message.aioterminalmod.squad.order_hold"
                                    : "message.aioterminalmod.squad.order_rally", owned.size())
                            .withStyle(ChatFormatting.AQUA));
                }
                case ACTION_FOLLOWER_CYCLE_POSTURE -> {
                    if (level.getEntity(payload.entityId()) instanceof MekFollowerEntity f && f.isAlive() && f.isAlliedEntity(sp)) {
                        if (f.getCommandMode() == MekFollowerCommandMode.HOLD) {
                            if (!f.hasCompletedMindChip()) {
                                sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.mek.mind_chip_required")
                                        .withStyle(ChatFormatting.RED));
                            } else {
                                f.setCommandMode(MekFollowerCommandMode.FOLLOW);
                                sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.squad.unit_mode",
                                        f.getDisplayName(), "FOLLOW").withStyle(ChatFormatting.AQUA));
                            }
                        } else {
                            f.setGuardAnchor(f.blockPosition());
                            f.setCommandMode(MekFollowerCommandMode.HOLD);
                            f.getNavigation().stop();
                            f.setTarget(null);
                            sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.squad.unit_mode",
                                    f.getDisplayName(), "HOLD").withStyle(ChatFormatting.YELLOW));
                        }
                    }
                }
                case ACTION_FOLLOWER_OPEN_GUI -> {
                    if (level.getEntity(payload.entityId()) instanceof MekFollowerEntity f && f.isAlive() && f.isAlliedEntity(sp)) {
                        sp.openMenu(f, buf -> {
                            CompoundTag tag = new CompoundTag();
                            tag.putInt("EntityId", f.getId());
                            buf.writeNbt(tag);
                        });
                    }
                    return;
                }
                case ACTION_FOLLOWER_PACKAGE -> {
                    if (level.getEntity(payload.entityId()) instanceof MekFollowerEntity f && f.isAlive()
                            && (sp.getUUID().equals(f.getOwnerUUID()) || f.isAlliedEntity(sp))) {
                        net.minecraft.world.item.ItemStack dropped = f.createDroppedChassisItem();
                        if (!sp.getInventory().add(dropped)) {
                            sp.drop(dropped, false);
                        }
                        Component unitName = f.getDisplayName();
                        f.discard();
                        owned = MekSquadManager.getOwnedFollowers(level, sp.getUUID());
                        sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.squad.unit_packaged", unitName)
                                .withStyle(ChatFormatting.GREEN));
                    }
                }
                case ACTION_FOLLOWER_PING -> {
                    if (level.getEntity(payload.entityId()) instanceof MekFollowerEntity f && f.isAlive() && f.isAlliedEntity(sp)) {
                        var target = new SonarPulseResultPayload.PulsedPlayerTarget(f.getId(), f.getX(), f.getY(), f.getZ());
                        PacketDistributor.sendToPlayer(sp, new SonarPulseResultPayload(
                                f.getX(), f.getY() + 1.0, f.getZ(), 12.0F, 200, List.of(), List.of(target)));
                    }
                    return;
                }
                case ACTION_RESET_STATS -> {
                    for (MekFollowerEntity f : owned) f.resetSortieStats();
                }
            }
            sendSync(sp, level, squad, owned, showPreview);
        });
    }

    private static void applySquadOrder(ServerPlayer sp, ServerLevel level, List<MekFollowerEntity> owned,
                                        MekSquadManager.SquadData squad, int order) {
        BlockPos ownerPos = sp.blockPosition();
        int applied = 0;
        int unchipped = 0;
        for (MekFollowerEntity f : owned) {
            if (order != 1 && !f.hasCompletedMindChip()) {
                unchipped++;
                continue;
            }
            switch (order) {
                case 0 -> {
                    f.setCommandMode(MekFollowerCommandMode.FOLLOW);
                    applied++;
                }
                case 1 -> {
                    f.setGuardAnchor(f.blockPosition());
                    f.setCommandMode(MekFollowerCommandMode.HOLD);
                    f.getNavigation().stop();
                    f.setTarget(null);
                    applied++;
                }
                case 2 -> {
                    f.setGuardAnchor(ownerPos);
                    f.setCommandMode(MekFollowerCommandMode.GUARD);
                    applied++;
                }
                case 3 -> {
                    f.setCommandMode(MekFollowerCommandMode.CHARGE);
                    applied++;
                }
                case 4 -> {
                    f.setTarget(null);
                    f.setCommandMode(MekFollowerCommandMode.FOLLOW);
                    Vec3 dst = MekSquadManager.computeFormationTarget(level, sp, f, owned, squad);
                    if (f.distanceToSqr(dst) > 16.0) {
                        f.teleportTo(dst.x, dst.y, dst.z);
                    } else {
                        f.getNavigation().moveTo(dst.x, dst.y, dst.z, 1.25);
                    }
                    applied++;
                }
            }
        }
        if (unchipped > 0 && applied == 0) {
            sp.sendOverlayMessage(Component.translatable("message.aioterminalmod.mek.mind_chip_required")
                    .withStyle(ChatFormatting.RED));
        } else if (applied > 0) {
            String key = switch (order) {
                case 0 -> "message.aioterminalmod.squad.order_follow";
                case 1 -> "message.aioterminalmod.squad.order_hold";
                case 2 -> "message.aioterminalmod.squad.order_guard";
                case 3 -> "message.aioterminalmod.squad.order_charge";
                default -> "message.aioterminalmod.squad.order_rally";
            };
            sp.sendOverlayMessage(Component.translatable(key, applied).withStyle(ChatFormatting.AQUA));
        }
    }

    public static void sendSync(ServerPlayer sp, ServerLevel level, MekSquadManager.SquadData squad,
                                List<MekFollowerEntity> owned, boolean showPreview) {
        List<TerminalSquadSyncPayload.FollowerEntry> entries = new ArrayList<>(owned.size());
        for (MekFollowerEntity f : owned) {
            entries.add(new TerminalSquadSyncPayload.FollowerEntry(
                    f.getId(),
                    f.getDisplayName().getString(),
                    f.getInstalledChipOrdinal(),
                    f.getInstalledMindChipData().chipTier(),
                    f.getHealth(),
                    f.getMaxHealth(),
                    f.getEnergy(),
                    f.getMaxEnergy(),
                    f.getStatus(),
                    f.getCommandMode().getIndex(),
                    f.blockPosition(),
                    f.getStatKills(),
                    f.getStatDamageDealt(),
                    f.getStatDamageTaken(),
                    f.getStatBlocksMined(),
                    f.getStatItemsRestocked(),
                    f.getStatStimsApplied(),
                    f.getStatFeConsumed()
            ));
        }
        List<BlockPos> previews = new ArrayList<>();
        if (showPreview) {
            for (Vec3 v : MekSquadManager.previewFormationPositions(level, sp, squad, owned.size())) {
                previews.add(BlockPos.containing(v.x, v.y, v.z));
            }
        }
        PacketDistributor.sendToPlayer(sp, new TerminalSquadSyncPayload(
                squad.formationIndex(),
                squad.clampedSpacing(),
                (float) ServerConfig.getMekSquadMaxFormationRadius(),
                entries,
                previews,
                showPreview
        ));
    }
}
