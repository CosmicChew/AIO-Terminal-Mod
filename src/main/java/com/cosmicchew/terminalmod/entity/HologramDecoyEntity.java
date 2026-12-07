package com.cosmicchew.terminalmod.entity;

import com.cosmicchew.terminalmod.block.entity.HolographicProjectorPylonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

/**
 * Invisible hard-light aggro target maintained by {@link HolographicProjectorPylonBlockEntity}.
 * Absorbs hostile mob attacks by draining FE from the parent Pylon.
 */
public class HologramDecoyEntity extends PathfinderMob {
    private static final DustParticleOptions HOLO_CYAN = new DustParticleOptions(0xFF00E5FF, 1.0F);
    @Nullable
    private BlockPos pylonPos = null;

    public HologramDecoyEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.setInvisible(true);
        this.setSilent(true);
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

    @Override
    public boolean isPushable() { return false; }

    @Override
    public boolean isPickable() { return false; }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) return;
        if (pylonPos == null || !(level().getBlockEntity(pylonPos) instanceof HolographicProjectorPylonBlockEntity pylon)
                || !pylon.isActivePowered()) {
            this.discard();
            return;
        }
        var targetPos = pylon.getProjectedWorldPos();
        if (this.position().distanceToSqr(targetPos) > 0.25) {
            this.setPos(targetPos.x, targetPos.y, targetPos.z);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (pylonPos != null && level.getBlockEntity(pylonPos) instanceof HolographicProjectorPylonBlockEntity pylon) {
            if (pylon.absorbDecoyHit()) {
                level.sendParticles(HOLO_CYAN, getX(), getY() + 0.9, getZ(), 10, 0.35, 0.45, 0.35, 0.04);
                return false;
            }
        }
        this.discard();
        return false;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        if (pylonPos != null) output.putLong("PylonPos", pylonPos.asLong());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        long p = input.getLongOr("PylonPos", Long.MIN_VALUE);
        this.pylonPos = p != Long.MIN_VALUE ? BlockPos.of(p) : null;
    }
}
