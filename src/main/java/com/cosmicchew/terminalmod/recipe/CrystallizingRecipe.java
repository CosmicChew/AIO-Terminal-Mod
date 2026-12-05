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
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.List;

public class CrystallizingRecipe implements Recipe<MachineRecipeInput> {
    private final SizedFluidIngredient fluidInput;
    private final List<SizedIngredient> itemInputs;
    private final ItemStackTemplate result;
    private final int processingTime;
    private final int energy;
    private final int minTier;

    public static final MapCodec<CrystallizingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            SizedFluidIngredient.CODEC.fieldOf("fluid_input").forGetter(CrystallizingRecipe::getFluidInput),
            SizedIngredient.NESTED_CODEC.listOf(1, 2).fieldOf("item_inputs").forGetter(CrystallizingRecipe::getItemInputs),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(CrystallizingRecipe::getResultTemplate),
            Codec.INT.optionalFieldOf("processing_time", 200).forGetter(CrystallizingRecipe::getProcessingTime),
            Codec.INT.optionalFieldOf("energy", 4000).forGetter(CrystallizingRecipe::getEnergy),
            Codec.INT.optionalFieldOf("min_tier", 0).forGetter(CrystallizingRecipe::getMinTier)
    ).apply(instance, CrystallizingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CrystallizingRecipe> STREAM_CODEC = StreamCodec.composite(
            SizedFluidIngredient.STREAM_CODEC, CrystallizingRecipe::getFluidInput,
            SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), CrystallizingRecipe::getItemInputs,
            ItemStackTemplate.STREAM_CODEC, CrystallizingRecipe::getResultTemplate,
            ByteBufCodecs.VAR_INT, CrystallizingRecipe::getProcessingTime,
            ByteBufCodecs.VAR_INT, CrystallizingRecipe::getEnergy,
            ByteBufCodecs.VAR_INT, CrystallizingRecipe::getMinTier,
            CrystallizingRecipe::new
    );

    public CrystallizingRecipe(
            SizedFluidIngredient fluidInput,
            List<SizedIngredient> itemInputs,
            ItemStackTemplate result,
            int processingTime,
            int energy,
            int minTier
    ) {
        this.fluidInput = fluidInput;
        this.itemInputs = List.copyOf(itemInputs);
        this.result = result;
        this.processingTime = processingTime;
        this.energy = energy;
        this.minTier = minTier;
    }

    public SizedFluidIngredient getFluidInput() { return fluidInput; }
    public List<SizedIngredient> getItemInputs() { return itemInputs; }
    public ItemStackTemplate getResultTemplate() { return result; }
    public int getProcessingTime() { return processingTime; }
    public int getEnergy() { return energy; }
    public int getMinTier() { return minTier; }

    public ItemStack createResult() {
        return result.create();
    }

    @Override
    public boolean matches(MachineRecipeInput input, Level level) {
        if (input.machineTierIndex() < this.minTier) return false;
        if (input.fluids().isEmpty() || !this.fluidInput.test(input.fluids().getFirst())) return false;
        return MachineRecipeInput.matchItemsOrderIndependent(input.items(), this.itemInputs) != null;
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
        return ModRecipeSerializers.CRYSTALLIZING_SERIALIZER.get();
    }

    @Override
    public RecipeType<? extends Recipe<MachineRecipeInput>> getType() {
        return ModRecipeTypes.CRYSTALLIZING.get();
    }
}
