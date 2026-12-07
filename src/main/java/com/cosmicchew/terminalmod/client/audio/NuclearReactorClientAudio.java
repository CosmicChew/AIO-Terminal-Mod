package com.cosmicchew.terminalmod.client.audio;

import com.cosmicchew.terminalmod.block.entity.NuclearReactorBlockEntity;
import com.cosmicchew.terminalmod.init.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;

/**
 * Client-only audio controller for Heavy Water Nuclear Reactor multiblocks:
 * manages the continuous core hum, startup/shutdown cues, and high-heat Geiger clicks.
 */
public final class NuclearReactorClientAudio {
    private NuclearReactorClientAudio() {}

    public static void tickAudio(Level level, NuclearReactorBlockEntity reactor) {
        if (level == null || !level.isClientSide() || !reactor.isFormed()) return;

        BlockPos pos = reactor.getBlockPos();
        boolean active = reactor.isActiveFission();
        float heatRatio = Mth.clamp((reactor.getTemperature() - 200) / 800.0F, 0.0F, 1.0F);

        if (reactor.wasClientActiveFission() != active) {
            reactor.setClientActiveFission(active);
            level.playLocalSound(
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    active ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE,
                    SoundSource.BLOCKS, 0.35F, active ? 1.15F : 0.85F, false
            );
        }

        if (active || heatRatio > 0.02F) {
            NuclearReactorSoundInstance.ensurePlaying(level, reactor);
        }

        if (heatRatio > 0.75F) {
            int cooldown = reactor.decrementClientGeigerCooldown();
            if (cooldown <= 0) {
                float t = Mth.clamp((heatRatio - 0.75F) / 0.20F, 0.0F, 1.0F);
                int nextInterval = Math.round(Mth.lerp(t, 40.0F, 15.0F));
                reactor.setClientGeigerCooldown(nextInterval);

                RandomSource rand = level.getRandom();
                float vol = Mth.lerp(t, 0.25F, 0.45F);
                float pitch = 0.90F + rand.nextFloat() * 0.30F;
                double cx = reactor.getMbMaxX() > reactor.getMbMinX()
                        ? (reactor.getMbMinX() + reactor.getMbMaxX() + 1) * 0.5
                        : pos.getX() + 0.5;
                double cy = reactor.getMbMaxY() > reactor.getMbMinY()
                        ? (reactor.getMbMinY() + reactor.getMbMaxY() + 1) * 0.5
                        : pos.getY() + 0.5;
                double cz = reactor.getMbMaxZ() > reactor.getMbMinZ()
                        ? (reactor.getMbMinZ() + reactor.getMbMaxZ() + 1) * 0.5
                        : pos.getZ() + 0.5;

                level.playLocalSound(
                        cx, cy, cz,
                        ModSounds.NUCLEAR_REACTOR_GEIGER.get(),
                        SoundSource.BLOCKS, vol, pitch, false
                );
            }
        }
    }
}
