package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.radiation.NuclearPoisoningEffect;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEffects {
    private ModEffects() {}

    public static final DeferredRegister<MobEffect> MOB_EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, TerminalMod.MODID);

    public static final DeferredHolder<MobEffect, MobEffect> NUCLEAR_POISONING =
            MOB_EFFECTS.register("nuclear_poisoning", NuclearPoisoningEffect::new);
}
