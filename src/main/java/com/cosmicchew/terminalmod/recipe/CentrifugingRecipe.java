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

public class CentrifugingRecipe implements Recipe<MachineRecipeInput> {
    private final Optional<SizedIngredient> itemInput;
    private final Optional<SizedFluidIngredient> fluidInput;
    private final List<ChanceOutput> itemOutputs;
    private final List<FluidStackTemplate> fluidOutputs;
    private final int processingTime;
    private final int energy;
    private final int minTier;

    public static final MapCodec<CentrifugingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            SizedIngredient.NESTED_CODEC.optionalFieldOf("item_input").forGetter(CentrifugingRecipe::getItemInput),
            SizedFluidIngredient.CODEC.optionalFieldOf("fluid_input").forGetter(CentrifugingRecipe::getFluidInput),
            ChanceOutput.CODEC.listOf(0, 3).optionalFieldOf("item_outputs", List.of()).forGetter(CentrifugingRecipe::getItemOutputs),
            FluidStackTemplate.CODEC.listOf(0, 2).optionalFieldOf("fluid_outputs", List.of()).forGetter(CentrifugingRecipe::getFluidOutputTemplates),
            Codec.INT.optionalFieldOf("processing_time", 140).forGetter(CentrifugingRecipe::getProcessingTime),
            Codec.INT.optionalFieldOf("energy", 2800).forGetter(CentrifugingRecipe::getEnergy),
            Codec.INT.optionalFieldOf("min_tier", 0).forGetter(CentrifugingRecipe::getMinTier)
    ).apply(instance, CentrifugingRecipe::new));

    private static final StreamCodec<RegistryFriendlyByteBuf, Optional<SizedIngredient>> OPT_ITEM_IN =
            ByteBufCodecs.optional(SizedIngredient.STREAM_CODEC);
    private static final StreamCodec<RegistryFriendlyByteBuf, Optional<SizedFluidIngredient>> OPT_FLUID_IN =
            ByteBufCodecs.optional(SizedFluidIngredient.STREAM_CODEC);
    private static final StreamCodec<RegistryFriendlyByteBuf, List<ChanceOutput>> ITEM_OUT_LIST =
            ChanceOutput.STREAM_CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<RegistryFriendlyByteBuf, List<FluidStackTemplate>> FLUID_OUT_LIST =
            FluidStackTemplate.STREAM_CODEC.apply(ByteBufCodecs.list());

    public static final StreamCodec<RegistryFriendlyByteBuf, CentrifugingRecipe> STREAM_CODEC = StreamCodec.of(
            (buf, recipe) -> {
                OPT_ITEM_IN.encode(buf, recipe.itemInput);
                OPT_FLUID_IN.encode(buf, recipe.fluidInput);
                ITEM_OUT_LIST.encode(buf, recipe.itemOutputs);
                FLUID_OUT_LIST.encode(buf, recipe.fluidOutputs);
                buf.writeVarInt(recipe.processingTime);
                buf.writeVarInt(recipe.energy);
                buf.writeVarInt(recipe.minTier);
            },
            buf -> new CentrifugingRecipe(
                    OPT_ITEM_IN.decode(buf),
                    OPT_FLUID_IN.decode(buf),
                    ITEM_OUT_LIST.decode(buf),
                    FLUID_OUT_LIST.decode(buf),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt()
            )
    );

    public CentrifugingRecipe(
            Optional<SizedIngredient> itemInput,
            Optional<SizedFluidIngredient> fluidInput,
            List<ChanceOutput> itemOutputs,
            List<FluidStackTemplate> fluidOutputs,
            int processingTime,
            int energy,
            int minTier
    ) {
        this.itemInput = itemInput;
        this.fluidInput = fluidInput;
        this.itemOutputs = List.copyOf(itemOutputs);
        this.fluidOutputs = List.copyOf(fluidOutputs);
        this.processingTime = processingTime;
        this.energy = energy;
        this.minTier = minTier;
    }

    public Optional<SizedIngredient> getItemInput() { return itemInput; }
    public Optional<SizedFluidIngredient> getFluidInput() { return fluidInput; }
    public List<ChanceOutput> getItemOutputs() { return itemOutputs; }
    public List<FluidStackTemplate> getFluidOutputTemplates() { return fluidOutputs; }
    public List<FluidStack> getFluidOutputs() { return fluidOutputs.stream().map(FluidStackTemplate::create).toList(); }
    public int getProcessingTime() { return processingTime; }
    public int getEnergy() { return energy; }
    public int getMinTier() { return minTier; }

    @Override
    public boolean matches(MachineRecipeInput input, Level level) {
        if (input.machineTierIndex() < this.minTier) return false;
        if (itemInput.isPresent()) {
            if (input.items().isEmpty() || !itemInput.get().test(input.items().getFirst())) {
                return false;
            }
        }
        if (fluidInput.isPresent()) {
            if (input.fluids().isEmpty() || !fluidInput.get().test(input.fluids().getFirst())) {
                return false;
            }
        }
        return itemInput.isPresent() || fluidInput.isPresent();
    }

    @Override
    public ItemStack assemble(MachineRecipeInput input) {
        return itemOutputs.isEmpty() ? ItemStack.EMPTY : itemOutputs.getFirst().createStack();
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
        return ModRecipeSerializers.CENTRIFUGING_SERIALIZER.get();
    }

    @Override
    public RecipeType<? extends Recipe<MachineRecipeInput>> getType() {
        return ModRecipeTypes.CENTRIFUGING.get();
    }
}
