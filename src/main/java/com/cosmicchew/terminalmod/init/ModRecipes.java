package com.cosmicchew.terminalmod.init;

import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.data.event.GatherDataEvent;

import java.util.concurrent.CompletableFuture;

public class ModRecipes extends RecipeProvider.Runner {

    public ModRecipes(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    public static void onGatherData(GatherDataEvent.Client event) {
        event.createProvider(ModRecipes::new);
    }

    @Override
    public String getName() {
        return "Terminal Mod Recipes";
    }

    @Override
    protected RecipeProvider createRecipeProvider(HolderLookup.Provider registries, RecipeOutput output) {
        return new RecipeProvider(registries, output) {
            @Override
            protected void buildRecipes() {
                registerForestChipRecipe(Items.OAK_SAPLING, ModItems.OAK_FOREST_CHIP.get());
                registerForestChipRecipe(Items.BIRCH_SAPLING, ModItems.BIRCH_FOREST_CHIP.get());
                registerForestChipRecipe(Items.SPRUCE_SAPLING, ModItems.SPRUCE_FOREST_CHIP.get());
                registerForestChipRecipe(Items.JUNGLE_SAPLING, ModItems.JUNGLE_FOREST_CHIP.get());
                registerForestChipRecipe(Items.ACACIA_SAPLING, ModItems.ACACIA_FOREST_CHIP.get());
                registerForestChipRecipe(Items.DARK_OAK_SAPLING, ModItems.DARK_OAK_FOREST_CHIP.get());
                registerForestChipRecipe(Items.CHERRY_SAPLING, ModItems.CHERRY_FOREST_CHIP.get());
                registerForestChipRecipe(Items.MANGROVE_PROPAGULE, ModItems.MANGROVE_FOREST_CHIP.get());
                registerForestChipRecipe(Items.PALE_OAK_SAPLING, ModItems.PALE_OAK_FOREST_CHIP.get());
            }

            private void registerForestChipRecipe(ItemLike sapling, ItemLike resultChip) {
                shaped(RecipeCategory.MISC, resultChip)
                        .pattern("SDA")
                        .pattern("PCP")
                        .define('S', sapling)
                        .define('D', Items.DIAMOND_AXE)
                        .define('A', Items.SHEARS)
                        .define('P', Items.PAPER)
                        .define('C', ModItems.BASIC_CHIP.get())
                        .unlockedBy("has_sapling", has(sapling))
                        .save(this.output);
            }
        };
    }
}
