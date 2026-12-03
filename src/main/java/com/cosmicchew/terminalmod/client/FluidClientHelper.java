package com.cosmicchew.terminalmod.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * Generic client-side fluid sprite/tint lookup. In NeoForge 26.1.2 fluid textures and tints are
 * defined by the fluid state model set (IClientFluidTypeExtensions no longer exposes
 * getStillTexture/getTintColor), so this resolves them from the model with no per-mod special cases.
 */
public final class FluidClientHelper {
    private static final TagKey<Fluid> C_WATER = TagKey.create(Registries.FLUID, Identifier.fromNamespaceAndPath("c", "water"));

    private FluidClientHelper() {}

    public static TextureAtlasSprite sprite(Fluid fluid) {
        var models = Minecraft.getInstance().getModelManager().getFluidStateModelSet();
        var model = models.get(fluid.defaultFluidState());
        if (model != null && model.stillMaterial() != null) return model.stillMaterial().sprite();
        var water = models.get(Fluids.WATER.defaultFluidState());
        return (water != null && water.stillMaterial() != null) ? water.stillMaterial().sprite() : null;
    }

    public static int tint(Fluid fluid) {
        var state = fluid.defaultFluidState();
        if (state.is(C_WATER)) return 0xFF3F76E4;
        var model = Minecraft.getInstance().getModelManager().getFluidStateModelSet().get(state);
        if (model != null && model.tintSource() != null) return model.tintSource().color(state.createLegacyBlock());
        return 0xFFFFFFFF;
    }
}

