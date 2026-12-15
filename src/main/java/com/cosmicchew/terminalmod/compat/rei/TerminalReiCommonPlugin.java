package com.cosmicchew.terminalmod.compat.rei;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.recipe.AlloySmeltingRecipe;
import com.cosmicchew.terminalmod.recipe.CentrifugingRecipe;
import com.cosmicchew.terminalmod.recipe.ChanceOutput;
import com.cosmicchew.terminalmod.recipe.CrushingRecipe;
import com.cosmicchew.terminalmod.recipe.CrystallizingRecipe;
import com.cosmicchew.terminalmod.recipe.DistillingRecipe;
import com.cosmicchew.terminalmod.recipe.ElectrolyzingRecipe;
import com.cosmicchew.terminalmod.recipe.LiquidMixingRecipe;
import com.cosmicchew.terminalmod.recipe.RoboticAssemblyRecipe;
import com.cosmicchew.terminalmod.recipe.SlicingRecipe;
import dev.architectury.fluid.FluidStack;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.DisplaySerializerRegistry;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.plugins.REICommonPlugin;
import me.shedaniel.rei.api.common.registry.display.ServerDisplayRegistry;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.forge.REIPluginCommon;
import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@REIPluginCommon
public class TerminalReiCommonPlugin implements REICommonPlugin {
    public static final CategoryIdentifier<TerminalReiDisplay> CRUSHING =
            CategoryIdentifier.of(TerminalMod.MODID, "crushing");
    public static final CategoryIdentifier<TerminalReiDisplay> ALLOY_SMELTING =
            CategoryIdentifier.of(TerminalMod.MODID, "alloy_smelting");
    public static final CategoryIdentifier<TerminalReiDisplay> LIQUID_MIXING =
            CategoryIdentifier.of(TerminalMod.MODID, "liquid_mixing");
    public static final CategoryIdentifier<TerminalReiDisplay> CENTRIFUGING =
            CategoryIdentifier.of(TerminalMod.MODID, "centrifuging");
    public static final CategoryIdentifier<TerminalReiDisplay> CRYSTALLIZING =
            CategoryIdentifier.of(TerminalMod.MODID, "crystallizing");
    public static final CategoryIdentifier<TerminalReiDisplay> SLICING =
            CategoryIdentifier.of(TerminalMod.MODID, "slicing");
    public static final CategoryIdentifier<TerminalReiDisplay> ELECTROLYZING =
            CategoryIdentifier.of(TerminalMod.MODID, "electrolyzing");
    public static final CategoryIdentifier<TerminalReiDisplay> DISTILLING =
            CategoryIdentifier.of(TerminalMod.MODID, "distilling");
    public static final CategoryIdentifier<TerminalReiDisplay> ROBOTIC_ASSEMBLY =
            CategoryIdentifier.of(TerminalMod.MODID, "robotic_assembly");
    public static final CategoryIdentifier<TerminalReiDisplay> ESSENCE_CHAMBER =
            CategoryIdentifier.of(TerminalMod.MODID, "essence_chamber");
    public static final CategoryIdentifier<TerminalReiDisplay> COMPRESSION_MACHINE =
            CategoryIdentifier.of(TerminalMod.MODID, "compression_machine");
    public static final CategoryIdentifier<TerminalReiDisplay> MOB_GRINDER =
            CategoryIdentifier.of(TerminalMod.MODID, "mob_grinder");

    @Override
    public void registerDisplaySerializer(DisplaySerializerRegistry registry) {
        registry.register(net.minecraft.resources.Identifier.fromNamespaceAndPath(TerminalMod.MODID, "terminal_rei_display"),
                TerminalReiDisplay.SERIALIZER);
    }

    @Override
    public void registerDisplays(ServerDisplayRegistry registry) {
        registry.beginRecipeFiller(CrushingRecipe.class).fill(TerminalReiCommonPlugin::fromCrushing);
        registry.beginRecipeFiller(AlloySmeltingRecipe.class).fill(TerminalReiCommonPlugin::fromAlloySmelting);
        registry.beginRecipeFiller(LiquidMixingRecipe.class).fill(TerminalReiCommonPlugin::fromLiquidMixing);
        registry.beginRecipeFiller(CentrifugingRecipe.class).fill(TerminalReiCommonPlugin::fromCentrifuging);
        registry.beginRecipeFiller(CrystallizingRecipe.class).fill(TerminalReiCommonPlugin::fromCrystallizing);
        registry.beginRecipeFiller(SlicingRecipe.class).fill(TerminalReiCommonPlugin::fromSlicing);
        registry.beginRecipeFiller(ElectrolyzingRecipe.class).fill(TerminalReiCommonPlugin::fromElectrolyzing);
        registry.beginRecipeFiller(DistillingRecipe.class).fill(TerminalReiCommonPlugin::fromDistilling);
        registry.beginRecipeFiller(RoboticAssemblyRecipe.class).fill(TerminalReiCommonPlugin::fromRoboticAssembly);
    }

    private static TerminalReiDisplay fromCrushing(RecipeHolder<CrushingRecipe> holder) {
        CrushingRecipe r = holder.value();
        List<EntryIngredient> inputs = List.of(EntryIngredients.ofIngredient(r.getInput()));
        List<EntryIngredient> outputs = List.of(EntryIngredients.of(r.getResult()));
        return new TerminalReiDisplay(CRUSHING, inputs, outputs, Optional.of(holder.id().identifier()),
                r.getProcessingTime(), r.getPressureCost(), "");
    }

    private static TerminalReiDisplay fromAlloySmelting(RecipeHolder<AlloySmeltingRecipe> holder) {
        AlloySmeltingRecipe r = holder.value();
        List<EntryIngredient> inputs = new ArrayList<>();
        for (SizedIngredient si : r.getIngredients()) inputs.add(toEntryIngredient(si));
        List<EntryIngredient> outputs = new ArrayList<>();
        outputs.add(EntryIngredients.of(r.createResult()));
        r.getByproduct().ifPresent(bp -> outputs.add(EntryIngredients.of(bp.createStack())));
        return new TerminalReiDisplay(ALLOY_SMELTING, inputs, outputs, Optional.of(holder.id().identifier()),
                r.getProcessingTime(), r.getEnergy(), tierLabel(r.getMinTier()));
    }

    private static TerminalReiDisplay fromLiquidMixing(RecipeHolder<LiquidMixingRecipe> holder) {
        LiquidMixingRecipe r = holder.value();
        List<EntryIngredient> inputs = new ArrayList<>();
        for (SizedFluidIngredient fi : r.getFluidInputs()) inputs.add(toFluidEntryIngredient(fi));
        for (SizedIngredient si : r.getItemInputs()) inputs.add(toEntryIngredient(si));
        List<EntryIngredient> outputs = new ArrayList<>();
        var flOut = r.getFluidOutput();
        if (!flOut.isEmpty()) outputs.add(toFluidEntryIngredient(flOut));
        r.getItemOutput().ifPresent(it -> outputs.add(EntryIngredients.of(it.create())));
        return new TerminalReiDisplay(LIQUID_MIXING, inputs, outputs, Optional.of(holder.id().identifier()),
                r.getProcessingTime(), r.getEnergy(), tierLabel(r.getMinTier()));
    }

    private static TerminalReiDisplay fromCentrifuging(RecipeHolder<CentrifugingRecipe> holder) {
        CentrifugingRecipe r = holder.value();
        List<EntryIngredient> inputs = new ArrayList<>();
        r.getItemInput().ifPresent(si -> inputs.add(toEntryIngredient(si)));
        r.getFluidInput().ifPresent(fi -> inputs.add(toFluidEntryIngredient(fi)));
        List<EntryIngredient> outputs = new ArrayList<>();
        for (ChanceOutput co : r.getItemOutputs()) outputs.add(EntryIngredients.of(co.createStack()));
        for (var fs : r.getFluidOutputs()) {
            if (!fs.isEmpty()) outputs.add(toFluidEntryIngredient(fs));
        }
        return new TerminalReiDisplay(CENTRIFUGING, inputs, outputs, Optional.of(holder.id().identifier()),
                r.getProcessingTime(), r.getEnergy(), tierLabel(r.getMinTier()));
    }

    private static TerminalReiDisplay fromCrystallizing(RecipeHolder<CrystallizingRecipe> holder) {
        CrystallizingRecipe r = holder.value();
        List<EntryIngredient> inputs = new ArrayList<>();
        inputs.add(toFluidEntryIngredient(r.getFluidInput()));
        for (SizedIngredient si : r.getItemInputs()) inputs.add(toEntryIngredient(si));
        List<EntryIngredient> outputs = List.of(EntryIngredients.of(r.getResultTemplate().create()));
        return new TerminalReiDisplay(CRYSTALLIZING, inputs, outputs, Optional.of(holder.id().identifier()),
                r.getProcessingTime(), r.getEnergy(), tierLabel(r.getMinTier()));
    }

    private static TerminalReiDisplay fromSlicing(RecipeHolder<SlicingRecipe> holder) {
        SlicingRecipe r = holder.value();
        List<EntryIngredient> inputs = List.of(toEntryIngredient(r.getInput()));
        List<EntryIngredient> outputs = List.of(EntryIngredients.of(r.getResultTemplate().create()));
        return new TerminalReiDisplay(SLICING, inputs, outputs, Optional.of(holder.id().identifier()),
                r.getProcessingTime(), r.getEnergy(), tierLabel(r.getMinTier()));
    }

    private static TerminalReiDisplay fromElectrolyzing(RecipeHolder<ElectrolyzingRecipe> holder) {
        ElectrolyzingRecipe r = holder.value();
        List<EntryIngredient> inputs = new ArrayList<>();
        r.getItemInput().ifPresent(si -> inputs.add(toEntryIngredient(si)));
        r.getFluidInput().ifPresent(fi -> inputs.add(toFluidEntryIngredient(fi)));
        List<EntryIngredient> outputs = new ArrayList<>();
        for (ChanceOutput co : r.getItemOutputs()) outputs.add(EntryIngredients.of(co.createStack()));
        for (var fs : r.getFluidOutputs()) {
            if (!fs.isEmpty()) outputs.add(toFluidEntryIngredient(fs));
        }
        return new TerminalReiDisplay(ELECTROLYZING, inputs, outputs, Optional.of(holder.id().identifier()),
                r.getProcessingTime(), r.getEnergy(), tierLabel(r.getMinTier()));
    }

    private static TerminalReiDisplay fromDistilling(RecipeHolder<DistillingRecipe> holder) {
        DistillingRecipe r = holder.value();
        List<EntryIngredient> inputs = List.of(toFluidEntryIngredient(r.getFluidInput()));
        List<EntryIngredient> outputs = new ArrayList<>();
        for (var fs : r.getFluidOutputs()) {
            if (!fs.isEmpty()) outputs.add(toFluidEntryIngredient(fs));
        }
        r.getByproduct().ifPresent(bp -> outputs.add(EntryIngredients.of(bp.createStack())));
        return new TerminalReiDisplay(DISTILLING, inputs, outputs, Optional.of(holder.id().identifier()),
                r.getProcessingTime(), r.getEnergy(), tierLabel(r.getMinTier()));
    }

    private static TerminalReiDisplay fromRoboticAssembly(RecipeHolder<RoboticAssemblyRecipe> holder) {
        RoboticAssemblyRecipe r = holder.value();
        List<EntryIngredient> inputs = new ArrayList<>();
        for (SizedIngredient si : r.getIngredients()) inputs.add(toEntryIngredient(si));
        List<EntryIngredient> outputs = List.of(EntryIngredients.of(r.createResult()));
        return new TerminalReiDisplay(ROBOTIC_ASSEMBLY, inputs, outputs, Optional.of(holder.id().identifier()),
                r.getProcessingTime(), r.getEnergy(), "");
    }

    private static EntryIngredient toEntryIngredient(SizedIngredient si) {
        List<ItemStack> stacks = new ArrayList<>();
        for (Holder<Item> h : si.ingredient().getValues()) {
            stacks.add(new ItemStack(h.value(), si.count()));
        }
        return EntryIngredients.ofItemStacks(stacks);
    }

    private static EntryIngredient toFluidEntryIngredient(SizedFluidIngredient fi) {
        List<me.shedaniel.rei.api.common.entry.EntryStack<FluidStack>> stacks = new ArrayList<>();
        fi.ingredient().fluids().forEach(h -> stacks.add(EntryStacks.of(h.value(), fi.amount())));
        return EntryIngredient.of(stacks);
    }

    private static EntryIngredient toFluidEntryIngredient(net.neoforged.neoforge.fluids.FluidStack fs) {
        return EntryIngredients.of(fs.getFluid(), fs.getAmount());
    }

    private static String tierLabel(int minTier) {
        return minTier > 0 ? ("Tier " + (minTier + 1) + "+") : "";
    }
}
