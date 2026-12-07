package com.cosmicchew.terminalmod.client.audio;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.NuclearReactorBlockEntity;
import com.cosmicchew.terminalmod.init.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Client-only looping positional hum for active or hot Heavy Water Nuclear Reactor multiblocks.
 */
@EventBusSubscriber(modid = TerminalMod.MODID, value = Dist.CLIENT)
public class NuclearReactorSoundInstance extends AbstractTickableSoundInstance {
    private static final Map<BlockPos, NuclearReactorSoundInstance> ACTIVE_SOUNDS = new ConcurrentHashMap<>();

    private final Level level;
    private final BlockPos controllerPos;

    public NuclearReactorSoundInstance(Level level, NuclearReactorBlockEntity reactor) {
        super(ModSounds.NUCLEAR_REACTOR_HUM.get(), SoundSource.BLOCKS, RandomSource.create());
        this.level = level;
        this.controllerPos = reactor.getBlockPos().immutable();
        this.looping = true;
        this.delay = 0;
        this.attenuation = Attenuation.LINEAR;

        updatePosition(reactor);
        float heatRatio = Mth.clamp((reactor.getTemperature() - 200) / 800.0F, 0.0F, 1.0F);
        float activeRatio = reactor.isActiveFission() ? 1.0F : 0.0F;
        float ratio = Math.max(activeRatio, heatRatio);
        this.pitch = Mth.lerp(ratio, 0.60F, 1.25F);
        this.volume = Mth.clamp(Math.max(activeRatio * 0.55F, heatRatio * 0.70F), 0.01F, 0.70F);
    }

    private void updatePosition(NuclearReactorBlockEntity reactor) {
        if (reactor.getMbMaxX() > reactor.getMbMinX()) {
            this.x = (reactor.getMbMinX() + reactor.getMbMaxX() + 1) * 0.5;
            this.y = (reactor.getMbMinY() + reactor.getMbMaxY() + 1) * 0.5;
            this.z = (reactor.getMbMinZ() + reactor.getMbMaxZ() + 1) * 0.5;
        } else {
            this.x = this.controllerPos.getX() + 0.5;
            this.y = this.controllerPos.getY() + 0.5;
            this.z = this.controllerPos.getZ() + 0.5;
        }
    }

    public static void ensurePlaying(Level level, NuclearReactorBlockEntity reactor) {
        BlockPos pos = reactor.getBlockPos();
        NuclearReactorSoundInstance existing = ACTIVE_SOUNDS.get(pos);
        if (existing != null && !existing.isStopped()) {
            return;
        }
        NuclearReactorSoundInstance instance = new NuclearReactorSoundInstance(level, reactor);
        ACTIVE_SOUNDS.put(pos.immutable(), instance);
        Minecraft.getInstance().getSoundManager().play(instance);
    }

    @Override
    public void tick() {
        if (this.level == null || !this.level.isLoaded(this.controllerPos)
                || !(this.level.getBlockEntity(this.controllerPos) instanceof NuclearReactorBlockEntity reactor)
                || !reactor.isFormed()) {
            stopAndRemove();
            return;
        }

        float heatRatio = Mth.clamp((reactor.getTemperature() - 200) / 800.0F, 0.0F, 1.0F);
        boolean active = reactor.isActiveFission();
        if (!active && heatRatio <= 0.02F) {
            stopAndRemove();
            return;
        }

        updatePosition(reactor);
        float activeRatio = active ? 1.0F : 0.0F;
        float ratio = Math.max(activeRatio, heatRatio);
        this.pitch = Mth.lerp(ratio, 0.60F, 1.25F);
        this.volume = Mth.clamp(Math.max(activeRatio * 0.55F, heatRatio * 0.70F), 0.0F, 0.70F);
    }

    private void stopAndRemove() {
        this.stop();
        ACTIVE_SOUNDS.remove(this.controllerPos, this);
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            ACTIVE_SOUNDS.values().forEach(NuclearReactorSoundInstance::stop);
            ACTIVE_SOUNDS.clear();
        }
    }

    @SubscribeEvent
    public static void onDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        ACTIVE_SOUNDS.values().forEach(NuclearReactorSoundInstance::stop);
        ACTIVE_SOUNDS.clear();
    }
}
