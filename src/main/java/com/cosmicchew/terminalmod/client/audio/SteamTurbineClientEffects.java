package com.cosmicchew.terminalmod.client.audio;

import com.cosmicchew.terminalmod.block.entity.SteamTurbineControllerBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

/**
 * Client-only audiovisual effects (sealed interior rotor steam wisps and pitch-scaled
 * turbine hum trigger) for {@link SteamTurbineControllerBlockEntity}.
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
        if (maxX - minX < 2 || maxY - minY < 2 || maxZ - minZ < 2) return;

        // Sealed interior bounds (blocks min+1 .. max-1 span world coords [min+1.0, max.0])
        double intMinX = minX + 1.25;
        double intMaxX = maxX - 0.25;
        double intMinY = minY + 1.15;
        double intMaxY = maxY - 0.35;
        double intMinZ = minZ + 1.25;
        double intMaxZ = maxZ - 0.25;
        if (intMaxX <= intMinX || intMaxY <= intMinY || intMaxZ <= intMinZ) return;

        double cx = (minX + maxX + 1) * 0.5;
        double cz = (minZ + maxZ + 1) * 0.5;
        double maxRadiusX = (intMaxX - intMinX) * 0.45;
        double maxRadiusZ = (intMaxZ - intMinZ) * 0.45;

        // Spawn subtle internal steam wisps around the spinning rotor shaft, strictly inside the chamber
        if (rand.nextFloat() < 0.35F + 0.50F * speedRatio) {
            double angle = rand.nextDouble() * (Math.PI * 2.0);
            double radialFraction = 0.15 + rand.nextDouble() * 0.70;
            double rx = Mth.clamp(cx + Math.cos(angle) * maxRadiusX * radialFraction, intMinX, intMaxX);
            double rz = Mth.clamp(cz + Math.sin(angle) * maxRadiusZ * radialFraction, intMinZ, intMaxZ);

            // Bias spawn height into lower/mid chamber so particles dissipate before reaching the roof
            double spawnCeiling = Math.max(intMinY + 0.1, intMaxY - 0.35);
            double ry = intMinY + rand.nextDouble() * (spawnCeiling - intMinY);

            // Gentle swirling outward + upward drift clamped below the roof
            double tangentSpeed = 0.015 * speedRatio;
            double vx = -Math.sin(angle) * tangentSpeed + (rand.nextDouble() - 0.5) * 0.008;
            double vz = Math.cos(angle) * tangentSpeed + (rand.nextDouble() - 0.5) * 0.008;
            double vy = (ry > intMaxY - 0.5) ? 0.005 : (0.010 + 0.014 * speedRatio);

            level.addParticle(ParticleTypes.CLOUD, rx, ry, rz, vx, vy, vz);
        }
    }
}
