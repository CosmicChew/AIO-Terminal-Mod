package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, TerminalMod.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> STEAM_TURBINE_HUM =
            register("block.steam_turbine.hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> NUCLEAR_REACTOR_HUM =
            register("block.nuclear_reactor.hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> NUCLEAR_REACTOR_GEIGER =
            register("block.nuclear_reactor.geiger");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUND_EVENTS.register(name,
                () -> SoundEvent.createVariableRangeEvent(
                        Identifier.fromNamespaceAndPath(TerminalMod.MODID, name)));
    }
}
