package com.cosmicchew.terminalmod.entity;

import com.cosmicchew.terminalmod.item.MekSwordModuleData;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Piercing red crescent energy slash projectile fired by the AIO Mek Sword.
 * Flies in the player's aim direction, damages each mob/player once per cast,
 * and despawns on solid block impact or after max range/lifetime.
 */
public class RazorSlashEntity extends Entity {
    private static final double SPEED = 1.85;
    private static final double MAX_RANGE = 28.0;
    private static final int MAX_LIFETIME_TICKS = 22;

    private static final DustParticleOptions TRAIL_BRIGHT = new DustParticleOptions(0xFFFF1A2E, 1.1F);
    private static final DustParticleOptions TRAIL_DEEP = new DustParticleOptions(0xFF990014, 0.85F);

    private static final EntityDataAccessor<Float> DATA_YAW =
            SynchedEntityData.defineId(RazorSlashEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_PITCH =
            SynchedEntityData.defineId(RazorSlashEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ROLL =
            SynchedEntityData.defineId(RazorSlashEntity.class, EntityDataSerializers.FLOAT);

    @Nullable
    private UUID ownerUuid;
    private float baseDamage = 16.0F;
    private int sharpnessLevel = 0;
    private int smiteLevel = 0;
    private int baneLevel = 0;
    private int knockbackLevel = 0;
    private int fireAspectLevel = 0;
    private double distanceTraveled = 0.0;
    private final Set<Integer> hitEntityIds = new HashSet<>();

    public RazorSlashEntity(EntityType<? extends RazorSlashEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_YAW, 0.0F);
        builder.define(DATA_PITCH, 0.0F);
        builder.define(DATA_ROLL, 25.0F);
    }

    public void configure(LivingEntity owner, Vec3 direction, float baseDamage, MekSwordModuleData modules, float rollAngle) {
        this.ownerUuid = owner.getUUID();
        this.baseDamage = baseDamage;
        this.sharpnessLevel = modules.sharpness();
        this.smiteLevel = modules.smite();
        this.baneLevel = modules.baneOfArthropods();
        this.knockbackLevel = modules.knockback();
        this.fireAspectLevel = modules.fireAspect();

        Vec3 dir = direction.normalize();
        this.setDeltaMovement(dir.scale(SPEED));

        float yaw = (float) (Math.atan2(dir.x, dir.z) * (180.0 / Math.PI));
        float horiz = (float) Math.sqrt(dir.x * dir.x + dir.z * dir.z);
        float pitch = (float) (Math.atan2(dir.y, horiz) * (180.0 / Math.PI));
        this.setYRot(yaw);
        this.setXRot(pitch);
        this.entityData.set(DATA_YAW, yaw);
        this.entityData.set(DATA_PITCH, pitch);
        this.entityData.set(DATA_ROLL, rollAngle);
    }

    public float getSlashYaw() {
        return this.entityData.get(DATA_YAW);
    }

    public float getSlashPitch() {
        return this.entityData.get(DATA_PITCH);
    }

    public float getSlashRoll() {
        return this.entityData.get(DATA_ROLL);
    }

    @Nullable
    public Player getOwnerPlayer() {
        if (ownerUuid == null) return null;
        return this.level().getPlayerByUUID(ownerUuid);
    }

    @Override
    public void tick() {
        super.tick();

        Vec3 motion = this.getDeltaMovement();
        if (motion.lengthSqr() < 1e-6) {
            if (!this.level().isClientSide()) {
                this.discard();
            }
            return;
        }

        Vec3 start = this.position();
        Vec3 end = start.add(motion);

        // Check solid block collision along this tick's flight segment
        BlockHitResult blockHit = this.level().clip(new ClipContext(
                start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (blockHit.getType() != HitResult.Type.MISS) {
            if (this.level() instanceof ServerLevel serverLevel) {
                Vec3 hitPos = blockHit.getLocation();
                serverLevel.sendParticles(TRAIL_BRIGHT, hitPos.x, hitPos.y, hitPos.z, 12, 0.35, 0.25, 0.35, 0.05);
                this.discard();
            }
            return;
        }

        if (!this.level().isClientSide() && this.level() instanceof ServerLevel serverLevel) {
            hitEntitiesAlongSegment(serverLevel, start, end, motion);
        } else if (this.level().isClientSide()) {
            spawnClientArcParticles(motion);
        }

        this.setPos(end.x, end.y, end.z);
        this.distanceTraveled += motion.length();

        if (!this.level().isClientSide() && (this.distanceTraveled >= MAX_RANGE || this.tickCount >= MAX_LIFETIME_TICKS)) {
            this.discard();
        }
    }

    private void hitEntitiesAlongSegment(ServerLevel serverLevel, Vec3 start, Vec3 end, Vec3 motion) {
        Entity ownerEntity = ownerUuid != null ? serverLevel.getEntity(ownerUuid) : null;
        Player owner = ownerEntity instanceof Player p ? p : getOwnerPlayer();
        MekFollowerEntity mekOwner = ownerEntity instanceof MekFollowerEntity m ? m : null;
        AABB sweepBox = this.getBoundingBox().expandTowards(motion).inflate(0.65);
        List<LivingEntity> candidates = serverLevel.getEntitiesOfClass(LivingEntity.class, sweepBox,
                e -> e.isAlive() && !e.isSpectator() && !hitEntityIds.contains(e.getId()));

        for (LivingEntity target : candidates) {
            if (ownerUuid != null && target.getUUID().equals(ownerUuid)) {
                continue;
            }
            if (mekOwner != null && mekOwner.isAlliedEntity(target)) {
                continue;
            }
            if (target instanceof Player targetPlayer && owner != null && !owner.canHarmPlayer(targetPlayer)) {
                continue;
            }
            AABB targetBox = target.getBoundingBox().inflate(0.45);
            if (!targetBox.intersects(sweepBox) && targetBox.clip(start, end).isEmpty()) {
                continue;
            }

            hitEntityIds.add(target.getId());
            float damage = computeDamageFor(target);
            DamageSource source = owner != null
                    ? serverLevel.damageSources().playerAttack(owner)
                    : (mekOwner != null
                        ? serverLevel.damageSources().mobAttack(mekOwner)
                        : serverLevel.damageSources().thrown(this, null));

            if (target.hurtServer(serverLevel, source, damage)) {
                if (fireAspectLevel > 0) {
                    target.igniteForSeconds(4 * fireAspectLevel);
                }
                if (knockbackLevel > 0) {
                    Vec3 norm = motion.normalize();
                    target.knockback(0.45 * knockbackLevel, -norm.x, -norm.z);
                }
                serverLevel.sendParticles(TRAIL_BRIGHT, target.getX(), target.getY(0.5), target.getZ(), 8, 0.25, 0.25, 0.25, 0.02);
            }
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    private float computeDamageFor(LivingEntity target) {
        float dmg = baseDamage;
        if (sharpnessLevel > 0) {
            dmg += 0.5F * sharpnessLevel + 0.5F;
        }
        var typeHolder = BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(target.getType());
        if (smiteLevel > 0 && typeHolder.is(EntityTypeTags.UNDEAD)) {
            dmg += 2.5F * smiteLevel;
        }
        if (baneLevel > 0 && typeHolder.is(EntityTypeTags.ARTHROPOD)) {
            dmg += 2.5F * baneLevel;
        }
        return dmg;
    }

    private void spawnClientArcParticles(Vec3 motion) {
        Vec3 forward = motion.normalize();
        Vec3 right = forward.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() < 1e-4) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }
        Vec3 up = right.cross(forward).normalize();
        double rollRad = Math.toRadians(getSlashRoll());
        Vec3 arcAxis = right.scale(Math.cos(rollRad)).add(up.scale(Math.sin(rollRad)));

        for (int i = -2; i <= 2; i++) {
            double offset = i * 0.35;
            Vec3 p = this.position().add(arcAxis.scale(offset)).subtract(forward.scale(Math.abs(i) * 0.14));
            this.level().addParticle(i % 2 == 0 ? TRAIL_BRIGHT : TRAIL_DEEP, p.x, p.y, p.z, 0.0, 0.0, 0.0);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.baseDamage = input.getFloatOr("BaseDamage", 16.0F);
        this.sharpnessLevel = input.getIntOr("Sharpness", 0);
        this.smiteLevel = input.getIntOr("Smite", 0);
        this.baneLevel = input.getIntOr("Bane", 0);
        this.knockbackLevel = input.getIntOr("Knockback", 0);
        this.fireAspectLevel = input.getIntOr("FireAspect", 0);
        this.distanceTraveled = input.getDoubleOr("Distance", 0.0);
        String rawOwner = input.getStringOr("OwnerUuid", "");
        if (!rawOwner.isEmpty()) {
            try {
                this.ownerUuid = UUID.fromString(rawOwner);
            } catch (IllegalArgumentException ignored) {
                this.ownerUuid = null;
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putFloat("BaseDamage", this.baseDamage);
        output.putInt("Sharpness", this.sharpnessLevel);
        output.putInt("Smite", this.smiteLevel);
        output.putInt("Bane", this.baneLevel);
        output.putInt("Knockback", this.knockbackLevel);
        output.putInt("FireAspect", this.fireAspectLevel);
        output.putDouble("Distance", this.distanceTraveled);
        if (this.ownerUuid != null) {
            output.putString("OwnerUuid", this.ownerUuid.toString());
        }
    }
}
