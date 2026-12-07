package com.cosmicchew.terminalmod.client.audio;

import com.cosmicchew.terminalmod.block.entity.SteamTurbineControllerBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

/**
 * Client-only audiovisual effects (rising steam plumes, interior rotor condensation wisps,
 * and pitch-scaled turbine hum trigger) for {@link SteamTurbineControllerBlockEntity}.
 */
public final class SteamTurbineClientEffects {
    private SteamTurbineClientEffects() {}

    public static void tickEffects(Level level, SteamTurbineControllerBlockEntity turbine, float speedRatio) {
        if (level == null || !level.isClientSide() || !turbine.isFormed()) return;

        if (speedRatio > 0.02F) {
            SteamTurbineSoundInstance.ensurePlaying(level, turbine);
        }

        if (speedRatio <= 0.05F) return;

        ParticleStatus status = Minecraft.getInstance().options.particles().get();
        if (status == ParticleStatus.MINIMAL) return;

        RandomSource rand = level.getRandom();
        if (status == ParticleStatus.DECREASED && rand.nextBoolean()) return;

        int minX = turbine.getMbMinX(), maxX = turbine.getMbMaxX();
        int minY = turbine.getMbMinY(), maxY = turbine.getMbMaxY();
        int minZ = turbine.getMbMinZ(), maxZ = turbine.getMbMaxZ();
        if (maxX <= minX) return;

        double cx = (minX + maxX + 1) * 0.5;
        double cz = (minZ + maxZ + 1) * 0.5;

        // 1. Top exhaust plumes scaled by RPM (1..3 particles/tick at full speed, throttled at lower RPM)
        int maxPlumes = Math.max(1, Math.round(speedRatio * 3.0F));
        for (int i = 0; i < maxPlumes; i++) {
            if (rand.nextFloat() > speedRatio) continue;
            double ox = cx + (rand.nextDouble() - 0.5) * Math.max(1.0, (maxX - minX - 1) * 0.5);
            double oy = maxY + 1.05;
            double oz = cz + (rand.nextDouble() - 0.5) * Math.max(1.0, (maxZ - minZ - 1) * 0.5);
            double vx = (rand.nextDouble() - 0.5) * 0.015;
            double vy = 0.04 + 0.05 * speedRatio;
            double vz = (rand.nextDouble() - 0.5) * 0.015;
            level.addParticle(
                    rand.nextFloat() < 0.35F ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.CLOUD,
                    ox, oy, oz, vx, vy, vz
            );
        }

        // 2. Subtle internal condensation wisps around the spinning rotor shaft behind Turbine Glass
        if (speedRatio > 0.25F && rand.nextFloat() < speedRatio * 0.75F) {
            double rx = cx + (rand.nextDouble() - 0.5) * 1.4;
            double ry = minY + 1.2 + rand.nextDouble() * Math.max(0.5, (maxY - minY - 1.5));
            double rz = cz + (rand.nextDouble() - 0.5) * 1.4;
            level.addParticle(
                    ParticleTypes.CLOUD,
                    rx, ry, rz,
                    (rand.nextDouble() - 0.5) * 0.02,
                    0.015 + 0.02 * speedRatio,
                    (rand.nextDouble() - 0.5) * 0.02
            );
        }
    }
}
