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
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidStackTemplate;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.List;
import java.util.Optional;

public class LiquidMixingRecipe implements Recipe<MachineRecipeInput> {
    private final List<SizedFluidIngredient> fluidInputs;
    private final List<SizedIngredient> itemInputs;
    private final Optional<FluidStackTemplate> fluidOutput;
    private final Optional<ItemStackTemplate> itemOutput;
    private final int processingTime;
    private final int energy;
    private final int minTier;

    public static final MapCodec<LiquidMixingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            SizedFluidIngredient.CODEC.listOf(1, 2).fieldOf("fluid_inputs").forGetter(LiquidMixingRecipe::getFluidInputs),
            SizedIngredient.NESTED_CODEC.listOf(0, 2).optionalFieldOf("item_inputs", List.of()).forGetter(LiquidMixingRecipe::getItemInputs),
            FluidStackTemplate.CODEC.optionalFieldOf("fluid_output").forGetter(LiquidMixingRecipe::getFluidOutputTemplate),
            ItemStackTemplate.CODEC.optionalFieldOf("item_output").forGetter(LiquidMixingRecipe::getItemOutput),
            Codec.INT.optionalFieldOf("processing_time", 120).forGetter(LiquidMixingRecipe::getProcessingTime),
            Codec.INT.optionalFieldOf("energy", 2400).forGetter(LiquidMixingRecipe::getEnergy),
            Codec.INT.optionalFieldOf("min_tier", 0).forGetter(LiquidMixingRecipe::getMinTier)
    ).apply(instance, LiquidMixingRecipe::new));

    private static final StreamCodec<RegistryFriendlyByteBuf, List<SizedFluidIngredient>> FLUID_IN_LIST =
            SizedFluidIngredient.STREAM_CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<RegistryFriendlyByteBuf, List<SizedIngredient>> ITEM_IN_LIST =
            SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<RegistryFriendlyByteBuf, Optional<FluidStackTemplate>> OPT_FLUID_OUT =
            ByteBufCodecs.optional(FluidStackTemplate.STREAM_CODEC);
    private static final StreamCodec<RegistryFriendlyByteBuf, Optional<ItemStackTemplate>> OPT_ITEM_OUT =
            ByteBufCodecs.optional(ItemStackTemplate.STREAM_CODEC);

    public static final StreamCodec<RegistryFriendlyByteBuf, LiquidMixingRecipe> STREAM_CODEC = StreamCodec.of(
            (buf, recipe) -> {
                FLUID_IN_LIST.encode(buf, recipe.fluidInputs);
                ITEM_IN_LIST.encode(buf, recipe.itemInputs);
                OPT_FLUID_OUT.encode(buf, recipe.fluidOutput);
                OPT_ITEM_OUT.encode(buf, recipe.itemOutput);
                buf.writeVarInt(recipe.processingTime);
                buf.writeVarInt(recipe.energy);
                buf.writeVarInt(recipe.minTier);
            },
            buf -> new LiquidMixingRecipe(
                    FLUID_IN_LIST.decode(buf),
                    ITEM_IN_LIST.decode(buf),
                    OPT_FLUID_OUT.decode(buf),
                    OPT_ITEM_OUT.decode(buf),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt()
            )
    );

    public LiquidMixingRecipe(
            List<SizedFluidIngredient> fluidInputs,
            List<SizedIngredient> itemInputs,
            Optional<FluidStackTemplate> fluidOutput,
            Optional<ItemStackTemplate> itemOutput,
            int processingTime,
            int energy,
            int minTier
    ) {
        this.fluidInputs = List.copyOf(fluidInputs);
        this.itemInputs = List.copyOf(itemInputs);
        this.fluidOutput = fluidOutput;
        this.itemOutput = itemOutput;
        this.processingTime = processingTime;
        this.energy = energy;
        this.minTier = minTier;
    }

    public List<SizedFluidIngredient> getFluidInputs() { return fluidInputs; }
    public List<SizedIngredient> getItemInputs() { return itemInputs; }
    public Optional<FluidStackTemplate> getFluidOutputTemplate() { return fluidOutput; }
    public FluidStack getFluidOutput() { return fluidOutput.map(FluidStackTemplate::create).orElse(FluidStack.EMPTY); }
    public Optional<ItemStackTemplate> getItemOutput() { return itemOutput; }
    public int getProcessingTime() { return processingTime; }
    public int getEnergy() { return energy; }
    public int getMinTier() { return minTier; }

    public ItemStack createItemOutput() {
        return itemOutput.map(ItemStackTemplate::create).orElse(ItemStack.EMPTY);
    }

    @Override
    public boolean matches(MachineRecipeInput input, Level level) {
        if (input.machineTierIndex() < this.minTier) return false;
        if (MachineRecipeInput.matchFluidsOrderIndependent(input.fluids(), this.fluidInputs) == null) return false;
        return MachineRecipeInput.matchItemsOrderIndependent(input.items(), this.itemInputs) != null;
    }

    @Override
    public ItemStack assemble(MachineRecipeInput input) {
        return createItemOutput();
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
        return ModRecipeSerializers.LIQUID_MIXING_SERIALIZER.get();
    }

    @Override
    public RecipeType<? extends Recipe<MachineRecipeInput>> getType() {
        return ModRecipeTypes.LIQUID_MIXING.get();
    }
}
