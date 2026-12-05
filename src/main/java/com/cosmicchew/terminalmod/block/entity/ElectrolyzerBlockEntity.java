package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.MachineType;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModRecipeTypes;
import com.cosmicchew.terminalmod.menu.ElectrolyzerMenu;
import com.cosmicchew.terminalmod.recipe.ChanceOutput;
import com.cosmicchew.terminalmod.recipe.ElectrolyzingRecipe;
import com.cosmicchew.terminalmod.recipe.MachineRecipeInput;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Tiered Electrolyzer: 1 input item slot, 1 input fluid tank (8,000 mB),
 * 2 output item slots, 2 output fluid tanks (8,000 mB each).
 */
public class ElectrolyzerBlockEntity extends AbstractTieredMachineBlockEntity {
    public static final int INPUT_SLOTS = 1;
    public static final int OUTPUT_SLOT_START = 1;
    public static final int OUTPUT_SLOT_END = 3;
    public static final int TOTAL_SLOTS = 3;
    public static final int INPUT_TANKS = 1;
    public static final int TOTAL_TANKS = 3;

    public ElectrolyzerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ELECTROLYZER_BLOCK_ENTITY.get(), pos, state,
                MachineType.ELECTROLYZER, INPUT_SLOTS, TOTAL_SLOTS, INPUT_TANKS, TOTAL_TANKS);
    }

    @Override
    protected boolean tickMachine(ServerLevel level, BlockPos pos, BlockState state) {
        List<ItemStack> inputItems = getInputItemView();
        List<FluidStack> inputFluids = getInputFluidView();
        MachineRecipeInput recipeInput = new MachineRecipeInput(inputItems, inputFluids, tier.getTierIndex());

        Optional<RecipeHolder<ElectrolyzingRecipe>> opt = level.recipeAccess()
                .getRecipeFor(ModRecipeTypes.ELECTROLYZING.get(), recipeInput, level);

        if (opt.isEmpty()) {
            boolean wasActive = progress > 0 || isProcessing;
            resetProcessingState();
            return wasActive;
        }

        ElectrolyzingRecipe recipe = opt.get().value();
        List<ItemStack> potentialItems = recipe.getItemOutputs().stream()
                .map(ChanceOutput::createStack)
                .toList();

        boolean canOutItems = potentialItems.isEmpty()
                || canInsertItemsIntoOutputSlots(potentialItems, OUTPUT_SLOT_START, OUTPUT_SLOT_END);
        boolean canOutFluids = recipe.getFluidOutputs().isEmpty()
                || canInsertOutputFluids(recipe.getFluidOutputs());

        if (!canOutItems || !canOutFluids) {
            boolean wasActive = isProcessing;
            isProcessing = false;
            activeFePerTick = 0;
            return wasActive;
        }

        int effTime = tier.getEffectiveProcessingTime(recipe.getProcessingTime());
        int fePerTick = tier.getEffectiveFePerTick(recipe.getEnergy(), recipe.getProcessingTime());
        this.maxProgress = effTime;

        if (this.storedEnergy < fePerTick) {
            boolean wasActive = isProcessing;
            this.isProcessing = false;
            this.activeFePerTick = 0;
            return wasActive;
        }

        this.storedEnergy -= fePerTick;
        this.activeFePerTick = fePerTick;
        this.isProcessing = true;
        this.progress++;

        if (this.progress >= this.maxProgress) {
            if (recipe.getItemInput().isPresent()) {
                items.get(0).shrink(recipe.getItemInput().get().count());
            }
            if (recipe.getFluidInput().isPresent()) {
                fluidTanks[0].shrink(recipe.getFluidInput().get().amount());
                if (fluidTanks[0].isEmpty()) {
                    fluidTanks[0] = FluidStack.EMPTY;
                }
            }

            List<ItemStack> rolledItems = new ArrayList<>();
            for (ChanceOutput co : recipe.getItemOutputs()) {
                ItemStack rolled = co.roll(level.getRandom());
                if (!rolled.isEmpty()) {
                    rolledItems.add(rolled);
                }
            }
            if (!rolledItems.isEmpty()) {
                insertItemsIntoOutputSlots(rolledItems, OUTPUT_SLOT_START, OUTPUT_SLOT_END);
            }
            if (!recipe.getFluidOutputs().isEmpty()) {
                insertOutputFluids(recipe.getFluidOutputs());
            }
            this.progress = 0;
        }
        return true;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ElectrolyzerMenu(containerId, playerInventory, this, this.dataAccess);
    }
}
