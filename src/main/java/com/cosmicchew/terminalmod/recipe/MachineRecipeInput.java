package com.cosmicchew.terminalmod.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.List;

/**
 * Shared multi-item and multi-fluid RecipeInput for tiered processing machines,
 * plus order-independent matching helpers for SizedIngredient and SizedFluidIngredient.
 */
public record MachineRecipeInput(
        List<ItemStack> items,
        List<FluidStack> fluids,
        int machineTierIndex
) implements RecipeInput {

    public MachineRecipeInput {
        items = items != null ? items : List.of();
        fluids = fluids != null ? fluids : List.of();
    }

    @Override
    public ItemStack getItem(int index) {
        return items != null && index >= 0 && index < items.size() ? items.get(index) : ItemStack.EMPTY;
    }

    @Override
    public int size() {
        return items != null ? items.size() : 0;
    }

    @Override
    public boolean isEmpty() {
        if (items != null) {
            for (ItemStack stack : items) {
                if (!stack.isEmpty()) return false;
            }
        }
        if (fluids != null) {
            for (FluidStack fluid : fluids) {
                if (!fluid.isEmpty()) return false;
            }
        }
        return true;
    }

    /**
     * Order-independent assignment of required SizedIngredients to distinct input item slots.
     * Returns an array mapping reqIndex -> slotIndex, or null if no valid assignment exists.
     */
    public static int[] matchItemsOrderIndependent(List<ItemStack> slots, List<SizedIngredient> required) {
        int reqCount = required.size();
        if (reqCount == 0) return new int[0];
        if (slots.size() < reqCount) return null;
        int[] assignment = new int[reqCount];
        boolean[] used = new boolean[slots.size()];
        if (backtrackItems(slots, required, 0, used, assignment)) {
            return assignment;
        }
        return null;
    }

    private static boolean backtrackItems(
            List<ItemStack> slots,
            List<SizedIngredient> required,
            int reqIdx,
            boolean[] used,
            int[] assignment
    ) {
        if (reqIdx >= required.size()) return true;
        SizedIngredient req = required.get(reqIdx);
        for (int s = 0; s < slots.size(); s++) {
            if (!used[s] && req.test(slots.get(s))) {
                used[s] = true;
                assignment[reqIdx] = s;
                if (backtrackItems(slots, required, reqIdx + 1, used, assignment)) {
                    return true;
                }
                used[s] = false;
            }
        }
        return false;
    }

    /**
     * Order-independent assignment of required SizedFluidIngredients to distinct input fluid tanks.
     * Returns an array mapping reqIndex -> tankIndex, or null if no valid assignment exists.
     */
    public static int[] matchFluidsOrderIndependent(List<FluidStack> tanks, List<SizedFluidIngredient> required) {
        int reqCount = required.size();
        if (reqCount == 0) return new int[0];
        if (tanks.size() < reqCount) return null;
        int[] assignment = new int[reqCount];
        boolean[] used = new boolean[tanks.size()];
        if (backtrackFluids(tanks, required, 0, used, assignment)) {
            return assignment;
        }
        return null;
    }

    private static boolean backtrackFluids(
            List<FluidStack> tanks,
            List<SizedFluidIngredient> required,
            int reqIdx,
            boolean[] used,
            int[] assignment
    ) {
        if (reqIdx >= required.size()) return true;
        SizedFluidIngredient req = required.get(reqIdx);
        for (int t = 0; t < tanks.size(); t++) {
            if (!used[t] && req.test(tanks.get(t))) {
                used[t] = true;
                assignment[reqIdx] = t;
                if (backtrackFluids(tanks, required, reqIdx + 1, used, assignment)) {
                    return true;
                }
                used[t] = false;
            }
        }
        return false;
    }
}
