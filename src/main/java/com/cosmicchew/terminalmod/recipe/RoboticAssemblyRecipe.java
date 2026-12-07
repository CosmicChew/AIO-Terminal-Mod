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

/**
 * Custom recipe type ({@code aioterminalmod:robotic_assembly}) for the Robotic Constructor Workstation.
 * Consumes up to 6 robotic sub-components + Forge Energy to assemble robots and advanced modules.
 */
public class RoboticAssemblyRecipe implements Recipe<MachineRecipeInput> {
    private final List<SizedIngredient> ingredients;
    private final ItemStackTemplate result;
    private final int processingTime;
    private final int energy;

    public static final MapCodec<RoboticAssemblyRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            SizedIngredient.NESTED_CODEC.listOf(1, 6).fieldOf("ingredients").forGetter(RoboticAssemblyRecipe::getIngredients),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(RoboticAssemblyRecipe::getResultTemplate),
            Codec.INT.optionalFieldOf("processing_time", 200).forGetter(RoboticAssemblyRecipe::getProcessingTime),
            Codec.INT.optionalFieldOf("energy", 50000).forGetter(RoboticAssemblyRecipe::getEnergy)
    ).apply(instance, RoboticAssemblyRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, RoboticAssemblyRecipe> STREAM_CODEC = StreamCodec.composite(
            SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), RoboticAssemblyRecipe::getIngredients,
            ItemStackTemplate.STREAM_CODEC, RoboticAssemblyRecipe::getResultTemplate,
            ByteBufCodecs.VAR_INT, RoboticAssemblyRecipe::getProcessingTime,
            ByteBufCodecs.VAR_INT, RoboticAssemblyRecipe::getEnergy,
            RoboticAssemblyRecipe::new
    );

    public RoboticAssemblyRecipe(
            List<SizedIngredient> ingredients,
            ItemStackTemplate result,
            int processingTime,
            int energy
    ) {
        this.ingredients = List.copyOf(ingredients);
        this.result = result;
        this.processingTime = processingTime;
        this.energy = energy;
    }

    public List<SizedIngredient> getIngredients() { return ingredients; }
    public ItemStackTemplate getResultTemplate() { return result; }
    public int getProcessingTime() { return processingTime; }
    public int getEnergy() { return energy; }

    public ItemStack createResult() {
        return result.create();
    }

    @Override
    public boolean matches(MachineRecipeInput input, Level level) {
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
        return ModRecipeSerializers.ROBOTIC_ASSEMBLY_SERIALIZER.get();
    }

    @Override
    public RecipeType<? extends Recipe<MachineRecipeInput>> getType() {
        return ModRecipeTypes.ROBOTIC_ASSEMBLY.get();
    }
}
