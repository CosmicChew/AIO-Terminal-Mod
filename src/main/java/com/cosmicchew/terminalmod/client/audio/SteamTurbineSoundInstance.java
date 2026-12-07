package com.cosmicchew.terminalmod.client.audio;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.SteamTurbineControllerBlockEntity;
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
 * Client-only looping positional hum sound for active Industrial Steam Turbine multiblocks.
 * Smoothly ramps pitch (0.55 -> 1.35) and volume (0.0 -> 0.65) with live rotor RPM.
 */
@EventBusSubscriber(modid = TerminalMod.MODID, value = Dist.CLIENT)
public class SteamTurbineSoundInstance extends AbstractTickableSoundInstance {
    private static final Map<BlockPos, SteamTurbineSoundInstance> ACTIVE_SOUNDS = new ConcurrentHashMap<>();

    private final Level level;
    private final BlockPos controllerPos;

    public SteamTurbineSoundInstance(Level level, SteamTurbineControllerBlockEntity turbine) {
        super(ModSounds.STEAM_TURBINE_HUM.get(), SoundSource.BLOCKS, RandomSource.create());
        this.level = level;
        this.controllerPos = turbine.getBlockPos().immutable();
        this.looping = true;
        this.delay = 0;
        this.attenuation = Attenuation.LINEAR;

        if (turbine.getMbMaxX() > turbine.getMbMinX()) {
            this.x = (turbine.getMbMinX() + turbine.getMbMaxX() + 1) * 0.5;
            this.y = (turbine.getMbMinY() + turbine.getMbMaxY() + 1) * 0.5;
            this.z = (turbine.getMbMinZ() + turbine.getMbMaxZ() + 1) * 0.5;
        } else {
            this.x = this.controllerPos.getX() + 0.5;
            this.y = this.controllerPos.getY() + 0.5;
            this.z = this.controllerPos.getZ() + 0.5;
        }

        float speedRatio = Math.clamp((float) turbine.getRpm() / (float) SteamTurbineControllerBlockEntity.MAX_RPM, 0.0F, 1.0F);
        this.pitch = Mth.lerp(speedRatio, 0.55F, 1.35F);
        this.volume = Mth.clamp(speedRatio * 0.65F, 0.01F, 0.65F);
    }

    public static void ensurePlaying(Level level, SteamTurbineControllerBlockEntity turbine) {
        BlockPos pos = turbine.getBlockPos();
        SteamTurbineSoundInstance existing = ACTIVE_SOUNDS.get(pos);
        if (existing != null && !existing.isStopped()) {
            return;
        }
        SteamTurbineSoundInstance instance = new SteamTurbineSoundInstance(level, turbine);
        ACTIVE_SOUNDS.put(pos.immutable(), instance);
        Minecraft.getInstance().getSoundManager().play(instance);
    }

    @Override
    public void tick() {
        if (this.level == null || !this.level.isLoaded(this.controllerPos)
                || !(this.level.getBlockEntity(this.controllerPos) instanceof SteamTurbineControllerBlockEntity turbine)
                || !turbine.isFormed()) {
            stopAndRemove();
            return;
        }

        float speedRatio = Math.clamp((float) turbine.getRpm() / (float) SteamTurbineControllerBlockEntity.MAX_RPM, 0.0F, 1.0F);
        if (speedRatio <= 0.01F) {
            stopAndRemove();
            return;
        }

        if (turbine.getMbMaxX() > turbine.getMbMinX()) {
            this.x = (turbine.getMbMinX() + turbine.getMbMaxX() + 1) * 0.5;
            this.y = (turbine.getMbMinY() + turbine.getMbMaxY() + 1) * 0.5;
            this.z = (turbine.getMbMinZ() + turbine.getMbMaxZ() + 1) * 0.5;
        }
        this.pitch = Mth.lerp(speedRatio, 0.55F, 1.35F);
        this.volume = Mth.clamp(speedRatio * 0.65F, 0.0F, 0.65F);
    }

    private void stopAndRemove() {
        this.stop();
        ACTIVE_SOUNDS.remove(this.controllerPos, this);
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            ACTIVE_SOUNDS.values().forEach(SteamTurbineSoundInstance::stop);
            ACTIVE_SOUNDS.clear();
        }
    }

    @SubscribeEvent
    public static void onDisconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        ACTIVE_SOUNDS.values().forEach(SteamTurbineSoundInstance::stop);
        ACTIVE_SOUNDS.clear();
    }
}
