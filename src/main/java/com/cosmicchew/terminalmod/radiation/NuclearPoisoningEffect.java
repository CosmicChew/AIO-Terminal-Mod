package com.cosmicchew.terminalmod.radiation;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * Escalating Nuclear Poisoning status effect applied at >=150 mSv accumulated radiation dose.
 */
public class NuclearPoisoningEffect extends MobEffect {
    public NuclearPoisoningEffect() {
        super(MobEffectCategory.HARMFUL, 0xFF84CC16);
    }
}
