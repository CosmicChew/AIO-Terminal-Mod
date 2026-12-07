package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.recipe.AlloySmeltingRecipe;
import com.cosmicchew.terminalmod.recipe.CentrifugingRecipe;
import com.cosmicchew.terminalmod.recipe.CrushingRecipe;
import com.cosmicchew.terminalmod.recipe.CrystallizingRecipe;
import com.cosmicchew.terminalmod.recipe.DistillingRecipe;
import com.cosmicchew.terminalmod.recipe.ElectrolyzingRecipe;
import com.cosmicchew.terminalmod.recipe.LiquidMixingRecipe;
import com.cosmicchew.terminalmod.recipe.MekSuitModuleRecipe;
import com.cosmicchew.terminalmod.recipe.RoboticAssemblyRecipe;
import com.cosmicchew.terminalmod.recipe.SlicingRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModRecipeSerializers {
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, TerminalMod.MODID);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CrushingRecipe>> CRUSHING_SERIALIZER =
            RECIPE_SERIALIZERS.register("crushing", () -> new RecipeSerializer<>(CrushingRecipe.CODEC, CrushingRecipe.STREAM_CODEC));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<AlloySmeltingRecipe>> ALLOY_SMELTING_SERIALIZER =
            RECIPE_SERIALIZERS.register("alloy_smelting", () -> new RecipeSerializer<>(AlloySmeltingRecipe.CODEC, AlloySmeltingRecipe.STREAM_CODEC));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<LiquidMixingRecipe>> LIQUID_MIXING_SERIALIZER =
            RECIPE_SERIALIZERS.register("liquid_mixing", () -> new RecipeSerializer<>(LiquidMixingRecipe.CODEC, LiquidMixingRecipe.STREAM_CODEC));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CentrifugingRecipe>> CENTRIFUGING_SERIALIZER =
            RECIPE_SERIALIZERS.register("centrifuging", () -> new RecipeSerializer<>(CentrifugingRecipe.CODEC, CentrifugingRecipe.STREAM_CODEC));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CrystallizingRecipe>> CRYSTALLIZING_SERIALIZER =
            RECIPE_SERIALIZERS.register("crystallizing", () -> new RecipeSerializer<>(CrystallizingRecipe.CODEC, CrystallizingRecipe.STREAM_CODEC));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<SlicingRecipe>> SLICING_SERIALIZER =
            RECIPE_SERIALIZERS.register("slicing", () -> new RecipeSerializer<>(SlicingRecipe.CODEC, SlicingRecipe.STREAM_CODEC));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ElectrolyzingRecipe>> ELECTROLYZING_SERIALIZER =
            RECIPE_SERIALIZERS.register("electrolyzing", () -> new RecipeSerializer<>(ElectrolyzingRecipe.CODEC, ElectrolyzingRecipe.STREAM_CODEC));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<DistillingRecipe>> DISTILLING_SERIALIZER =
            RECIPE_SERIALIZERS.register("distilling", () -> new RecipeSerializer<>(DistillingRecipe.CODEC, DistillingRecipe.STREAM_CODEC));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<MekSuitModuleRecipe>> MEK_SUIT_MODULE_SERIALIZER =
            RECIPE_SERIALIZERS.register("mek_suit_module_install", () -> new RecipeSerializer<>(MekSuitModuleRecipe.CODEC, MekSuitModuleRecipe.STREAM_CODEC));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<RoboticAssemblyRecipe>> ROBOTIC_ASSEMBLY_SERIALIZER =
            RECIPE_SERIALIZERS.register("robotic_assembly", () -> new RecipeSerializer<>(RoboticAssemblyRecipe.CODEC, RoboticAssemblyRecipe.STREAM_CODEC));
}
