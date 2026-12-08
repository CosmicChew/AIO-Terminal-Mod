package com.cosmicchew.terminalmod.entity;

import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.init.ModAttachments;
import com.cosmicchew.terminalmod.item.MekFollowerCommandMode;
import com.cosmicchew.terminalmod.item.MindChipType;
import com.cosmicchew.terminalmod.item.SquadFormation;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Manages per-player {@link MekFollowerEntity} squad formations, deterministic tactical slot assignment,
 * terrain-snapped formation target coordinates, and squad-wide tactical orders.
 */
public final class MekSquadManager {
    private MekSquadManager() {}

    public record SquadData(int formationIndex, float spacing) {
        public static final SquadData DEFAULT = new SquadData(SquadFormation.FREE_ROAM.getIndex(), 5.0F);

        public static final Codec<SquadData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.optionalFieldOf("formation", 0).forGetter(SquadData::formationIndex),
                Codec.FLOAT.optionalFieldOf("spacing", 5.0F).forGetter(SquadData::spacing)
        ).apply(instance, SquadData::new));

        public SquadFormation formation() {
            return SquadFormation.byIndex(formationIndex);
        }

        public float clampedSpacing() {
            float maxR = (float) ServerConfig.getMekSquadMaxFormationRadius();
            return Mth.clamp(spacing, 3.0F, Math.max(4.0F, maxR));
        }

        public SquadData withFormation(SquadFormation f) {
            return new SquadData(f.getIndex(), clampedSpacing());
        }

        public SquadData withSpacing(float s) {
            return new SquadData(formationIndex, Mth.clamp(s, 3.0F, (float) ServerConfig.getMekSquadMaxFormationRadius()));
        }
    }

    public static SquadData getSquadData(ServerPlayer player) {
        return player.getData(ModAttachments.MEK_SQUAD_DATA.get());
    }

    public static void setSquadData(ServerPlayer player, SquadData data) {
        player.setData(ModAttachments.MEK_SQUAD_DATA.get(), data);
    }

    public static List<MekFollowerEntity> getOwnedFollowers(ServerLevel level, UUID ownerUuid) {
        List<MekFollowerEntity> list = new ArrayList<>();
        for (var e : level.getAllEntities()) {
            if (e instanceof MekFollowerEntity follower && follower.isAlive() && ownerUuid.equals(follower.getOwnerUUID())) {
                list.add(follower);
            }
        }
        // Sort deterministically by tactical priority: Combat -> Sentry -> Medic -> Logistics -> Miner -> None, then UUID
        list.sort(Comparator.comparingInt((MekFollowerEntity f) -> tacticalPriority(f.getInstalledMindChip()))
                .thenComparing(MekFollowerEntity::getUUID));
        return list;
    }

    private static int tacticalPriority(@Nullable MindChipType type) {
        if (type == null) return 5;
        return switch (type) {
            case COMBAT -> 0;
            case SENTRY -> 1;
            case MEDIC -> 2;
            case LOGISTICS -> 3;
            case MINER -> 4;
        };
    }

    /**
     * Computes the formation target position for a specific follower, snapped to walkable ground (±4 Y).
     */
    public static Vec3 computeFormationTarget(ServerLevel level, ServerPlayer owner, MekFollowerEntity follower,
                                              List<MekFollowerEntity> orderedSquad, SquadData squad) {
        int total = Math.max(1, orderedSquad.size());
        int slot = Math.max(0, orderedSquad.indexOf(follower));
        SquadFormation formation = squad.formation();
        float spacing = squad.clampedSpacing();

        Vec3 anchor = (follower.getCommandMode() == MekFollowerCommandMode.GUARD && !follower.getGuardAnchor().equals(BlockPos.ZERO))
                ? Vec3.atBottomCenterOf(follower.getGuardAnchor())
                : owner.position();

        float yawRad = owner.getYRot() * Mth.DEG_TO_RAD;
        double fwdX = -Mth.sin(yawRad);
        double fwdZ = Mth.cos(yawRad);
        double rightX = -fwdZ;
        double rightZ = fwdX;

        double targetX = anchor.x;
        double targetZ = anchor.z;

        switch (formation) {
            case FREE_ROAM -> {
                double angle = (2.0 * Math.PI * slot) / total;
                double r = Math.min(spacing, 3.0 + (slot % 2) * 1.5);
                targetX += Math.cos(angle) * r;
                targetZ += Math.sin(angle) * r;
            }
            case WEDGE -> {
                if (slot == 0) {
                    // Vanguard point 3.5 blocks ahead
                    targetX += fwdX * 3.5;
                    targetZ += fwdZ * 3.5;
                } else {
                    int rank = (slot + 1) / 2;
                    boolean leftSide = (slot % 2 == 1);
                    double sideSign = leftSide ? -1.0 : 1.0;
                    MindChipType chip = follower.getInstalledMindChip();
                    if (chip == MindChipType.MEDIC || chip == MindChipType.LOGISTICS) {
                        // Support/medic units centered behind owner
                        targetX -= fwdX * (2.5 + rank * 1.5);
                        targetZ -= fwdZ * (2.5 + rank * 1.5);
                    } else {
                        // Flanking wingmen fanning backward at ±40 deg
                        double backDist = rank * 3.0 * Math.cos(40.0 * Mth.DEG_TO_RAD);
                        double sideDist = rank * 3.0 * Math.sin(40.0 * Mth.DEG_TO_RAD) * sideSign;
                        targetX += fwdX * (2.5 - backDist) + rightX * sideDist;
                        targetZ += fwdZ * (2.5 - backDist) + rightZ * sideDist;
                    }
                }
            }
            case PERIMETER_RING -> {
                double angle = (2.0 * Math.PI * slot) / total;
                targetX += Math.cos(angle) * spacing;
                targetZ += Math.sin(angle) * spacing;
            }
            case ESCORT_LINE -> {
                double trail = (slot + 1) * 2.5;
                targetX -= fwdX * trail;
                targetZ -= fwdZ * trail;
            }
        }

        if (owner.isInWater() || owner.isUnderWater()) {
            BlockPos waterPos = BlockPos.containing(targetX, anchor.y, targetZ);
            if (level.isLoaded(waterPos) && level.getBlockState(waterPos).getCollisionShape(level, waterPos).isEmpty()) {
                return new Vec3(targetX, anchor.y, targetZ);
            }
        }
        return snapToWalkableGround(level, targetX, anchor.y, targetZ);
    }

    public static Vec3 snapToWalkableGround(ServerLevel level, double x, double baseY, double z) {
        int bx = Mth.floor(x);
        int by = Mth.floor(baseY);
        int bz = Mth.floor(z);
        for (int dy = 0; dy <= 4; dy++) {
            for (int sign : (dy == 0 ? new int[]{0} : new int[]{1, -1})) {
                BlockPos feet = new BlockPos(bx, by + dy * sign, bz);
                if (!level.isLoaded(feet)) continue;
                BlockState below = level.getBlockState(feet.below());
                BlockState atFeet = level.getBlockState(feet);
                BlockState head = level.getBlockState(feet.above());
                if (!below.getCollisionShape(level, feet.below()).isEmpty()
                        && atFeet.getCollisionShape(level, feet).isEmpty()
                        && head.getCollisionShape(level, feet.above()).isEmpty()) {
                    return new Vec3(x, feet.getY(), z);
                }
            }
        }
        return new Vec3(x, baseY, z);
    }

    public static List<Vec3> previewFormationPositions(ServerLevel level, ServerPlayer owner, SquadData squad, int count) {
        List<MekFollowerEntity> owned = getOwnedFollowers(level, owner.getUUID());
        int n = Math.max(1, count > 0 ? count : owned.size());
        List<Vec3> pts = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            if (i < owned.size()) {
                pts.add(computeFormationTarget(level, owner, owned.get(i), owned, squad));
            } else {
                // Synthetic preview slot
                double angle = (2.0 * Math.PI * i) / n;
                pts.add(snapToWalkableGround(level,
                        owner.getX() + Math.cos(angle) * squad.clampedSpacing(),
                        owner.getY(),
                        owner.getZ() + Math.sin(angle) * squad.clampedSpacing()));
            }
        }
        return pts;
    }
}
