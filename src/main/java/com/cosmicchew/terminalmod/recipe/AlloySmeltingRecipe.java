package com.cosmicchew.terminalmod.recipe;

import com.cosmicchew.terminalmod.init.ModRecipeSerializers;
import com.cosmicchew.terminalmod.init.ModRecipeTypes;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeBookCategories;
import net.minecraft.world.item.crafting.RecipeBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import java.util.List;
import java.util.Optional;

public class AlloySmeltingRecipe implements Recipe<MachineRecipeInput> {
    private final List<SizedIngredient> ingredients;
    private final ItemStackTemplate result;
    private final Optional<ChanceOutput> byproduct;
    private final int processingTime;
    private final int energy;
    private final int minTier;

    public static final MapCodec<AlloySmeltingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            SizedIngredient.NESTED_CODEC.listOf(1, 3).fieldOf("ingredients").forGetter(AlloySmeltingRecipe::getIngredients),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(AlloySmeltingRecipe::getResultTemplate),
            ChanceOutput.CODEC.optionalFieldOf("byproduct").forGetter(AlloySmeltingRecipe::getByproduct),
            Codec.INT.optionalFieldOf("processing_time", 160).forGetter(AlloySmeltingRecipe::getProcessingTime),
            Codec.INT.optionalFieldOf("energy", 3200).forGetter(AlloySmeltingRecipe::getEnergy),
            Codec.INT.optionalFieldOf("min_tier", 0).forGetter(AlloySmeltingRecipe::getMinTier)
    ).apply(instance, AlloySmeltingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, AlloySmeltingRecipe> STREAM_CODEC = StreamCodec.composite(
            SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), AlloySmeltingRecipe::getIngredients,
            ItemStackTemplate.STREAM_CODEC, AlloySmeltingRecipe::getResultTemplate,
            ByteBufCodecs.optional(ChanceOutput.STREAM_CODEC), AlloySmeltingRecipe::getByproduct,
            ByteBufCodecs.VAR_INT, AlloySmeltingRecipe::getProcessingTime,
            ByteBufCodecs.VAR_INT, AlloySmeltingRecipe::getEnergy,
            ByteBufCodecs.VAR_INT, AlloySmeltingRecipe::getMinTier,
            AlloySmeltingRecipe::new
    );

    public AlloySmeltingRecipe(
            List<SizedIngredient> ingredients,
            ItemStackTemplate result,
            Optional<ChanceOutput> byproduct,
            int processingTime,
            int energy,
            int minTier
    ) {
        this.ingredients = List.copyOf(ingredients);
        this.result = result;
        this.byproduct = byproduct;
        this.processingTime = processingTime;
        this.energy = energy;
        this.minTier = minTier;
    }

    public List<SizedIngredient> getIngredients() { return ingredients; }
    public ItemStackTemplate getResultTemplate() { return result; }
    public Optional<ChanceOutput> getByproduct() { return byproduct; }
    public int getProcessingTime() { return processingTime; }
    public int getEnergy() { return energy; }
    public int getMinTier() { return minTier; }

    public ItemStack createResult() {
        return result.create();
    }

    @Override
    public boolean matches(MachineRecipeInput input, Level level) {
        if (input.machineTierIndex() < this.minTier) return false;
        return MachineRecipeInput.matchItemsOrderIndependent(input.items(), this.ingredients) != null;
    }

    @Override
    public ItemStack assemble(MachineRecipeInput input) {
        return result.create();
    }

    @Override
    public boolean showNotification() {
        return false;
    }

    @Override
    public String group() {
        return "";
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public PlacementInfo placementInfo() {
        return PlacementInfo.NOT_PLACEABLE;
    }

    @Override
    public RecipeBookCategory recipeBookCategory() {
        return RecipeBookCategories.CRAFTING_MISC;
    }

    @Override
    public RecipeSerializer<? extends Recipe<MachineRecipeInput>> getSerializer() {
        return ModRecipeSerializers.ALLOY_SMELTING_SERIALIZER.get();
    }

    @Override
    public RecipeType<? extends Recipe<MachineRecipeInput>> getType() {
        return ModRecipeTypes.ALLOY_SMELTING.get();
    }
}
