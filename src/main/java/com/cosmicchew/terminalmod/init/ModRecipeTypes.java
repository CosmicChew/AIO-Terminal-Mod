package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.recipe.AlloySmeltingRecipe;
import com.cosmicchew.terminalmod.recipe.CentrifugingRecipe;
import com.cosmicchew.terminalmod.recipe.CrushingRecipe;
import com.cosmicchew.terminalmod.recipe.CrystallizingRecipe;
import com.cosmicchew.terminalmod.recipe.DistillingRecipe;
import com.cosmicchew.terminalmod.recipe.ElectrolyzingRecipe;
import com.cosmicchew.terminalmod.recipe.LiquidMixingRecipe;
import com.cosmicchew.terminalmod.recipe.RoboticAssemblyRecipe;
import com.cosmicchew.terminalmod.recipe.SlicingRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModRecipeTypes {
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, TerminalMod.MODID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<CrushingRecipe>> CRUSHING =
            RECIPE_TYPES.register("crushing", () -> new RecipeType<CrushingRecipe>() {
                @Override
                public String toString() {
                    return TerminalMod.MODID + ":crushing";
                }
            });

    public static final DeferredHolder<RecipeType<?>, RecipeType<AlloySmeltingRecipe>> ALLOY_SMELTING =
            RECIPE_TYPES.register("alloy_smelting", () -> new RecipeType<AlloySmeltingRecipe>() {
                @Override
                public String toString() {
                    return TerminalMod.MODID + ":alloy_smelting";
                }
            });

    public static final DeferredHolder<RecipeType<?>, RecipeType<LiquidMixingRecipe>> LIQUID_MIXING =
            RECIPE_TYPES.register("liquid_mixing", () -> new RecipeType<LiquidMixingRecipe>() {
                @Override
                public String toString() {
                    return TerminalMod.MODID + ":liquid_mixing";
                }
            });

    public static final DeferredHolder<RecipeType<?>, RecipeType<CentrifugingRecipe>> CENTRIFUGING =
            RECIPE_TYPES.register("centrifuging", () -> new RecipeType<CentrifugingRecipe>() {
                @Override
                public String toString() {
                    return TerminalMod.MODID + ":centrifuging";
                }
            });

    public static final DeferredHolder<RecipeType<?>, RecipeType<CrystallizingRecipe>> CRYSTALLIZING =
            RECIPE_TYPES.register("crystallizing", () -> new RecipeType<CrystallizingRecipe>() {
                @Override
                public String toString() {
                    return TerminalMod.MODID + ":crystallizing";
                }
            });

    public static final DeferredHolder<RecipeType<?>, RecipeType<SlicingRecipe>> SLICING =
            RECIPE_TYPES.register("slicing", () -> new RecipeType<SlicingRecipe>() {
                @Override
                public String toString() {
                    return TerminalMod.MODID + ":slicing";
                }
            });

    public static final DeferredHolder<RecipeType<?>, RecipeType<ElectrolyzingRecipe>> ELECTROLYZING =
            RECIPE_TYPES.register("electrolyzing", () -> new RecipeType<ElectrolyzingRecipe>() {
                @Override
                public String toString() {
                    return TerminalMod.MODID + ":electrolyzing";
                }
            });

    public static final DeferredHolder<RecipeType<?>, RecipeType<DistillingRecipe>> DISTILLING =
            RECIPE_TYPES.register("distilling", () -> new RecipeType<DistillingRecipe>() {
                @Override
                public String toString() {
                    return TerminalMod.MODID + ":distilling";
                }
            });

    public static final DeferredHolder<RecipeType<?>, RecipeType<RoboticAssemblyRecipe>> ROBOTIC_ASSEMBLY =
            RECIPE_TYPES.register("robotic_assembly", () -> new RecipeType<RoboticAssemblyRecipe>() {
                @Override
                public String toString() {
                    return TerminalMod.MODID + ":robotic_assembly";
                }
            });
}
