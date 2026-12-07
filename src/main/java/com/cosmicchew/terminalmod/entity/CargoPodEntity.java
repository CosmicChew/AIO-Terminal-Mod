package com.cosmicchew.terminalmod.entity;

import com.cosmicchew.terminalmod.block.entity.MassDriverCatcherBlockEntity;
import com.cosmicchew.terminalmod.init.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Physical ballistic Cargo Pod launched by a {@link com.cosmicchew.terminalmod.block.entity.MassDriverLauncherBlockEntity}
 * along a high parabolic arc toward a {@link MassDriverCatcherBlockEntity}.
 */
public class CargoPodEntity extends Entity {
    private static final EntityDataAccessor<Float> DATA_YAW =
            SynchedEntityData.defineId(CargoPodEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_PITCH =
            SynchedEntityData.defineId(CargoPodEntity.class, EntityDataSerializers.FLOAT);

    private BlockPos originPos = BlockPos.ZERO;
    private BlockPos targetPos = BlockPos.ZERO;
    private ItemStack podStack = ItemStack.EMPTY;
    private int flightTicks = 0;
    private int totalFlightTicks = 80;
    private float arcHeight = 28.0F;
    private boolean forcedChunks = false;

    public CargoPodEntity(EntityType<? extends CargoPodEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public void configureBallistics(BlockPos origin, BlockPos target, ItemStack podStack) {
        this.originPos = origin.immutable();
        this.targetPos = target.immutable();
        this.podStack = podStack.copy();
        double dist = Math.sqrt(origin.distSqr(target));
        this.totalFlightTicks = Mth.clamp((int) Math.round(dist * 0.65), 40, 180);
        this.arcHeight = Mth.clamp((float) (dist * 0.35), 18.0F, 96.0F);
        this.flightTicks = 0;
        setPos(origin.getX() + 0.5, origin.getY() + 1.4, origin.getZ() + 0.5);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_YAW, 0.0F);
        builder.define(DATA_PITCH, 0.0F);
    }

    public float getPodYaw() { return entityData.get(DATA_YAW); }
    public float getPodPitch() { return entityData.get(DATA_PITCH); }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            level().addParticle(ParticleTypes.END_ROD, getX(), getY(), getZ(), 0, -0.02, 0);
            return;
        }

        if (!(level() instanceof ServerLevel serverLevel)) return;

        if (!forcedChunks) {
            setEndpointChunksForced(serverLevel, true);
            forcedChunks = true;
        }

        this.flightTicks++;
        float t = Mth.clamp((float) this.flightTicks / (float) Math.max(1, this.totalFlightTicks), 0.0F, 1.0F);

        double x0 = originPos.getX() + 0.5, y0 = originPos.getY() + 1.4, z0 = originPos.getZ() + 0.5;
        double x1 = targetPos.getX() + 0.5, y1 = targetPos.getY() + 1.2, z1 = targetPos.getZ() + 0.5;

        double nx = Mth.lerp(t, x0, x1);
        double nz = Mth.lerp(t, z0, z1);
        double ny = Mth.lerp(t, y0, y1) + Math.sin(t * Math.PI) * arcHeight;

        Vec3 prev = this.position();
        this.setPos(nx, ny, nz);

        double dx = nx - prev.x, dy = ny - prev.y, dz = nz - prev.z;
        double horiz = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(Math.atan2(dy, Math.max(1e-4, horiz)));
        entityData.set(DATA_YAW, yaw);
        entityData.set(DATA_PITCH, pitch);

        if (flightTicks % 2 == 0) {
            serverLevel.sendParticles(ParticleTypes.CLOUD, nx, ny, nz, 1, 0.08, 0.08, 0.08, 0.01);
        }

        if (t >= 1.0F) {
            deliverAtCatcher(serverLevel);
        }
    }

    private void deliverAtCatcher(ServerLevel level) {
        setEndpointChunksForced(level, false);
        forcedChunks = false;

        if (level.getBlockEntity(targetPos) instanceof MassDriverCatcherBlockEntity catcher) {
            catcher.receiveBallisticPod(podStack);
        } else if (!podStack.isEmpty()) {
            level.addFreshEntity(new ItemEntity(level, targetPos.getX() + 0.5, targetPos.getY() + 1.5, targetPos.getZ() + 0.5, podStack.copy()));
        }

        level.sendParticles(ParticleTypes.CLOUD, targetPos.getX() + 0.5, targetPos.getY() + 1.4, targetPos.getZ() + 0.5,
                22, 0.45, 0.35, 0.45, 0.08);
        level.playSound(null, targetPos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.9F, 0.85F);
        this.discard();
    }

    private void setEndpointChunksForced(ServerLevel level, boolean force) {
        ChunkPos c0 = new ChunkPos(originPos.getX() >> 4, originPos.getZ() >> 4);
        ChunkPos c1 = new ChunkPos(targetPos.getX() >> 4, targetPos.getZ() >> 4);
        level.setChunkForced(c0.x(), c0.z(), force);
        if (!c1.equals(c0)) {
            level.setChunkForced(c1.x(), c1.z(), force);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (forcedChunks && level() instanceof ServerLevel serverLevel) {
            setEndpointChunksForced(serverLevel, false);
            forcedChunks = false;
        }
        super.remove(reason);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.originPos = BlockPos.of(input.getLongOr("OriginPos", 0L));
        this.targetPos = BlockPos.of(input.getLongOr("TargetPos", 0L));
        this.flightTicks = input.getIntOr("FlightTicks", 0);
        this.totalFlightTicks = input.getIntOr("TotalTicks", 80);
        this.arcHeight = input.getFloatOr("ArcHeight", 28.0F);
        input.read("PodStack", ItemStack.OPTIONAL_CODEC).ifPresent(s -> this.podStack = s);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putLong("OriginPos", originPos.asLong());
        output.putLong("TargetPos", targetPos.asLong());
        output.putInt("FlightTicks", flightTicks);
        output.putInt("TotalTicks", totalFlightTicks);
        output.putFloat("ArcHeight", arcHeight);
        output.store("PodStack", ItemStack.OPTIONAL_CODEC, podStack);
    }
}
