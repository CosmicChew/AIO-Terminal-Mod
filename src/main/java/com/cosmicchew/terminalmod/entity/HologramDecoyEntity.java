package com.cosmicchew.terminalmod.entity;

import com.cosmicchew.terminalmod.block.HolographicProjectorPylonBlock;
import com.cosmicchew.terminalmod.block.entity.HolographicProjectorPylonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * Server-authoritative Hard-Light Decoy maintained by {@link HolographicProjectorPylonBlockEntity}.
 * Syncs owner UUID, decoy mode, active state, and hit-flash state via {@link SynchedEntityData}
 * so clients render a glowing translucent cyan holographic player (or turret) figure while the
 * server absorbs hostile mob attacks by draining FE from the parent Pylon.
 */
public class HologramDecoyEntity extends PathfinderMob {
    private static final DustParticleOptions HOLO_CYAN = new DustParticleOptions(0xFF00E5FF, 1.0F);

    private static final EntityDataAccessor<String> DATA_OWNER_UUID =
            SynchedEntityData.defineId(HologramDecoyEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_DECOY_MODE =
            SynchedEntityData.defineId(HologramDecoyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_HIT_FLASH =
            SynchedEntityData.defineId(HologramDecoyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_HOLO_ACTIVE =
            SynchedEntityData.defineId(HologramDecoyEntity.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private BlockPos pylonPos = null;
    @Nullable
    private UUID cachedOwnerUuid = null;
    private String cachedOwnerRaw = "";

    public HologramDecoyEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.setSilent(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_OWNER_UUID, "");
        builder.define(DATA_DECOY_MODE, HolographicProjectorPylonBlockEntity.MODE_PLAYER);
        builder.define(DATA_HIT_FLASH, 0);
        builder.define(DATA_HOLO_ACTIVE, true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 200.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    public void setPylonPos(BlockPos pos) {
        this.pylonPos = pos.immutable();
    }

    public void setOwnerUuid(@Nullable UUID ownerUuid) {
        String str = ownerUuid != null ? ownerUuid.toString() : "";
        if (!str.equals(this.entityData.get(DATA_OWNER_UUID))) {
            this.entityData.set(DATA_OWNER_UUID, str);
        }
        this.cachedOwnerRaw = str;
        this.cachedOwnerUuid = ownerUuid;
    }

    @Nullable
    public UUID getOwnerUuid() {
        String raw = this.entityData.get(DATA_OWNER_UUID);
        if (!raw.equals(this.cachedOwnerRaw)) {
            this.cachedOwnerRaw = raw;
            if (raw.isEmpty()) {
                this.cachedOwnerUuid = null;
            } else {
                try {
                    this.cachedOwnerUuid = UUID.fromString(raw);
                } catch (IllegalArgumentException e) {
                    this.cachedOwnerUuid = null;
                }
            }
        }
        return this.cachedOwnerUuid;
    }

    public void setDecoyMode(int mode) {
        if (this.entityData.get(DATA_DECOY_MODE) != mode) {
            this.entityData.set(DATA_DECOY_MODE, mode);
        }
    }

    public int getDecoyMode() {
        return this.entityData.get(DATA_DECOY_MODE);
    }

    public int getHitFlashTicks() {
        return this.entityData.get(DATA_HIT_FLASH);
    }

    public boolean isHoloActive() {
        return this.entityData.get(DATA_HOLO_ACTIVE);
    }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public boolean isPickable() { return false; }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) return;

        if (pylonPos == null || !(level().getBlockEntity(pylonPos) instanceof HolographicProjectorPylonBlockEntity pylon)
                || !pylon.isActivePowered()
                || pylon.getDecoyMode() == HolographicProjectorPylonBlockEntity.MODE_BLUEPRINT) {
            this.entityData.set(DATA_HOLO_ACTIVE, false);
            this.discard();
            return;
        }

        if (!this.entityData.get(DATA_HOLO_ACTIVE)) {
            this.entityData.set(DATA_HOLO_ACTIVE, true);
        }
        setDecoyMode(pylon.getDecoyMode());
        if (pylon.getOwnerUuid() != null) {
            setOwnerUuid(pylon.getOwnerUuid());
        }

        int flash = this.entityData.get(DATA_HIT_FLASH);
        if (flash > 0) {
            this.entityData.set(DATA_HIT_FLASH, flash - 1);
        }

        var targetPos = pylon.getProjectedWorldPos();
        if (this.position().distanceToSqr(targetPos) > 0.04) {
            this.setPos(targetPos.x, targetPos.y, targetPos.z);
        }

        // Orient hologram outward from Pylon, or track nearest taunted hostile mob for lifelike presence
        float desiredYaw;
        float desiredPitch = 0.0F;
        if (this.tickCount % 5 == 0 && level() instanceof ServerLevel sl) {
            Monster nearest = findNearestThreat(sl);
            if (nearest != null) {
                double dx = nearest.getX() - getX();
                double dz = nearest.getZ() - getZ();
                double dy = nearest.getEyeY() - getEyeY();
                double horiz = Math.sqrt(dx * dx + dz * dz);
                desiredYaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
                desiredPitch = (float) (-(Mth.atan2(dy, Math.max(0.1, horiz)) * (180.0 / Math.PI)));
                desiredPitch = Mth.clamp(desiredPitch, -30.0F, 30.0F);
            } else {
                Direction facing = pylon.getBlockState().hasProperty(HolographicProjectorPylonBlock.FACING)
                        ? pylon.getBlockState().getValue(HolographicProjectorPylonBlock.FACING)
                        : Direction.NORTH;
                desiredYaw = facing.toYRot();
            }
            this.setYRot(desiredYaw);
            this.setYHeadRot(desiredYaw);
            this.yBodyRot = desiredYaw;
            this.setXRot(desiredPitch);
        }
    }

    @Nullable
    private Monster findNearestThreat(ServerLevel level) {
        AABB box = getBoundingBox().inflate(16.0, 6.0, 16.0);
        List<Monster> mobs = level.getEntitiesOfClass(Monster.class, box, Monster::isAlive);
        Monster closest = null;
        double bestDistSq = Double.MAX_VALUE;
        for (Monster mob : mobs) {
            double dSq = mob.distanceToSqr(this);
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                closest = mob;
            }
        }
        return closest;
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (pylonPos != null && level.getBlockEntity(pylonPos) instanceof HolographicProjectorPylonBlockEntity pylon) {
            if (pylon.absorbDecoyHit()) {
                this.entityData.set(DATA_HIT_FLASH, 8);
                level.sendParticles(HOLO_CYAN, getX(), getY() + 0.9, getZ(), 10, 0.35, 0.45, 0.35, 0.04);
                return false;
            }
        }
        this.entityData.set(DATA_HOLO_ACTIVE, false);
        this.discard();
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (pylonPos != null) output.putLong("PylonPos", pylonPos.asLong());
        UUID owner = getOwnerUuid();
        if (owner != null) output.putString("OwnerUUID", owner.toString());
        output.putInt("DecoyMode", getDecoyMode());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        long p = input.getLongOr("PylonPos", Long.MIN_VALUE);
        this.pylonPos = p != Long.MIN_VALUE ? BlockPos.of(p) : null;
        String ownerStr = input.getStringOr("OwnerUUID", "");
        if (!ownerStr.isEmpty()) {
            try {
                setOwnerUuid(UUID.fromString(ownerStr));
            } catch (IllegalArgumentException ignored) {}
        }
        setDecoyMode(input.getIntOr("DecoyMode", HolographicProjectorPylonBlockEntity.MODE_PLAYER));
        this.setInvisible(false); // Ensure pre-1.1.0 saved invisible decoys become visible immediately
    }
}
