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
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;

public class CrushingRecipe implements Recipe<SingleRecipeInput> {
    private final Ingredient input;
    private final ItemStackTemplate resultTemplate;
    private final int processingTime;
    private final int pressureCost;

    private ItemStack cachedResult;

    public static final MapCodec<CrushingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                    Ingredient.CODEC.fieldOf("ingredient").forGetter(CrushingRecipe::getInput),
                    ItemStackTemplate.CODEC.fieldOf("result").forGetter(CrushingRecipe::getResultTemplate),
                    Codec.INT.optionalFieldOf("processing_time", 100).forGetter(CrushingRecipe::getProcessingTime),
                    Codec.INT.optionalFieldOf("pressure_cost", 20).forGetter(CrushingRecipe::getPressureCost)
            ).apply(instance, CrushingRecipe::new)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, CrushingRecipe> STREAM_CODEC = StreamCodec.composite(
            Ingredient.CONTENTS_STREAM_CODEC, CrushingRecipe::getInput,
            ItemStackTemplate.STREAM_CODEC, CrushingRecipe::getResultTemplate,
            ByteBufCodecs.VAR_INT, CrushingRecipe::getProcessingTime,
            ByteBufCodecs.VAR_INT, CrushingRecipe::getPressureCost,
            CrushingRecipe::new
    );

    public CrushingRecipe(Ingredient input, ItemStackTemplate resultTemplate, int processingTime, int pressureCost) {
        this.input = input;
        this.resultTemplate = resultTemplate;
        this.processingTime = processingTime;
        this.pressureCost = pressureCost;
    }

    public Ingredient getInput() { return input; }
    public ItemStackTemplate getResultTemplate() { return resultTemplate; }
    public int getProcessingTime() { return processingTime; }
    public int getPressureCost() { return pressureCost; }

    public ItemStack getResult() {
        if (this.cachedResult == null) {
            this.cachedResult = this.resultTemplate.create();
        }
        return this.cachedResult;
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        return this.input.test(input.item());
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input) {
        return getResult().copy();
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
    public RecipeSerializer<? extends Recipe<SingleRecipeInput>> getSerializer() {
        return ModRecipeSerializers.CRUSHING_SERIALIZER.get();
    }

    @Override
    public RecipeType<? extends Recipe<SingleRecipeInput>> getType() {
        return ModRecipeTypes.CRUSHING.get();
    }
}
