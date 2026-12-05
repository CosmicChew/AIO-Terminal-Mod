package com.cosmicchew.terminalmod.worldgen;

import com.cosmicchew.terminalmod.TerminalMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;

import java.util.Optional;

public final class ModTreeGrowers {
    private ModTreeGrowers() {}

    public static final ResourceKey<ConfiguredFeature<?, ?>> RUBBER_TREE_KEY =
            ResourceKey.create(Registries.CONFIGURED_FEATURE, Identifier.fromNamespaceAndPath(TerminalMod.MODID, "rubber_tree"));

    public static final TreeGrower RUBBER = new TreeGrower(
            TerminalMod.MODID + ":rubber",
            Optional.empty(),
            Optional.of(RUBBER_TREE_KEY),
            Optional.empty()
    );
}
