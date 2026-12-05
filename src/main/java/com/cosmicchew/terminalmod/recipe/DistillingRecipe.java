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
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidStackTemplate;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.List;
import java.util.Optional;

public class DistillingRecipe implements Recipe<MachineRecipeInput> {
    private final SizedFluidIngredient fluidInput;
    private final List<FluidStackTemplate> fluidOutputs;
    private final Optional<ChanceOutput> byproduct;
    private final int processingTime;
    private final int energy;
    private final int minTier;

    public static final MapCodec<DistillingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            SizedFluidIngredient.CODEC.fieldOf("fluid_input").forGetter(DistillingRecipe::getFluidInput),
            FluidStackTemplate.CODEC.listOf(1, 3).fieldOf("fluid_outputs").forGetter(DistillingRecipe::getFluidOutputTemplates),
            ChanceOutput.CODEC.optionalFieldOf("byproduct").forGetter(DistillingRecipe::getByproduct),
            Codec.INT.optionalFieldOf("processing_time", 160).forGetter(DistillingRecipe::getProcessingTime),
            Codec.INT.optionalFieldOf("energy", 3200).forGetter(DistillingRecipe::getEnergy),
            Codec.INT.optionalFieldOf("min_tier", 0).forGetter(DistillingRecipe::getMinTier)
    ).apply(instance, DistillingRecipe::new));

    private static final StreamCodec<RegistryFriendlyByteBuf, List<FluidStackTemplate>> FLUID_OUT_LIST =
            FluidStackTemplate.STREAM_CODEC.apply(ByteBufCodecs.list());
    private static final StreamCodec<RegistryFriendlyByteBuf, Optional<ChanceOutput>> OPT_BYPRODUCT =
            ByteBufCodecs.optional(ChanceOutput.STREAM_CODEC);

    public static final StreamCodec<RegistryFriendlyByteBuf, DistillingRecipe> STREAM_CODEC = StreamCodec.of(
            (buf, recipe) -> {
                SizedFluidIngredient.STREAM_CODEC.encode(buf, recipe.fluidInput);
                FLUID_OUT_LIST.encode(buf, recipe.fluidOutputs);
                OPT_BYPRODUCT.encode(buf, recipe.byproduct);
                buf.writeVarInt(recipe.processingTime);
                buf.writeVarInt(recipe.energy);
                buf.writeVarInt(recipe.minTier);
            },
            buf -> new DistillingRecipe(
                    SizedFluidIngredient.STREAM_CODEC.decode(buf),
                    FLUID_OUT_LIST.decode(buf),
                    OPT_BYPRODUCT.decode(buf),
                    buf.readVarInt(),
                    buf.readVarInt(),
                    buf.readVarInt()
            )
    );

    public DistillingRecipe(
            SizedFluidIngredient fluidInput,
            List<FluidStackTemplate> fluidOutputs,
            Optional<ChanceOutput> byproduct,
            int processingTime,
            int energy,
            int minTier
    ) {
        this.fluidInput = fluidInput;
        this.fluidOutputs = List.copyOf(fluidOutputs);
        this.byproduct = byproduct;
        this.processingTime = processingTime;
        this.energy = energy;
        this.minTier = minTier;
    }

    public SizedFluidIngredient getFluidInput() { return fluidInput; }
    public List<FluidStackTemplate> getFluidOutputTemplates() { return fluidOutputs; }
    public List<FluidStack> getFluidOutputs() { return fluidOutputs.stream().map(FluidStackTemplate::create).toList(); }
    public Optional<ChanceOutput> getByproduct() { return byproduct; }
    public int getProcessingTime() { return processingTime; }
    public int getEnergy() { return energy; }
    public int getMinTier() { return minTier; }

    @Override
    public boolean matches(MachineRecipeInput input, Level level) {
        if (input.machineTierIndex() < this.minTier) return false;
        return !input.fluids().isEmpty() && fluidInput.test(input.fluids().getFirst());
    }

    @Override
    public ItemStack assemble(MachineRecipeInput input) {
        return byproduct.map(ChanceOutput::createStack).orElse(ItemStack.EMPTY);
    }

    @Override
    public boolean showNotification() { return false; }

    @Override
    public String group() { return ""; }

    @Override
    public boolean isSpecial() { return true; }

    @Override
    public PlacementInfo placementInfo() { return PlacementInfo.NOT_PLACEABLE; }

    @Override
    public RecipeBookCategory recipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }

    @Override
    public RecipeSerializer<? extends Recipe<MachineRecipeInput>> getSerializer() {
        return ModRecipeSerializers.DISTILLING_SERIALIZER.get();
    }

    @Override
    public RecipeType<? extends Recipe<MachineRecipeInput>> getType() {
        return ModRecipeTypes.DISTILLING.get();
    }
}
