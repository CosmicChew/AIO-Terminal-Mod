package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.loot.GrassCropSeedLootModifier;
import com.cosmicchew.terminalmod.mobgrind.MobEssenceLootModifier;
import com.mojang.serialization.MapCodec;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class ModLootModifiers {
    public static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.GLOBAL_LOOT_MODIFIER_SERIALIZERS, TerminalMod.MODID);

    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<MobEssenceLootModifier>> MOB_ESSENCE_DROP =
            LOOT_MODIFIERS.register("mob_essence_drop", () -> MobEssenceLootModifier.CODEC.get());

    public static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<GrassCropSeedLootModifier>> GRASS_CROP_SEEDS =
            LOOT_MODIFIERS.register("grass_crop_seeds", () -> GrassCropSeedLootModifier.CODEC.get());
}
