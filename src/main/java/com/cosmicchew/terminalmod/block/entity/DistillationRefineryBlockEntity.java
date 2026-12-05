package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.MachineType;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModRecipeTypes;
import com.cosmicchew.terminalmod.menu.DistillationRefineryMenu;
import com.cosmicchew.terminalmod.recipe.ChanceOutput;
import com.cosmicchew.terminalmod.recipe.DistillingRecipe;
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

import java.util.List;
import java.util.Optional;

/**
 * Tiered Distillation Refinery: 1 input fluid tank (16,000 mB),
 * 3 output fluid tanks (8,000 mB each), 1 optional solid byproduct output slot.
 */
public class DistillationRefineryBlockEntity extends AbstractTieredMachineBlockEntity {
    public static final int INPUT_SLOTS = 0;
    public static final int OUTPUT_SLOT_START = 0;
    public static final int OUTPUT_SLOT_END = 1;
    public static final int TOTAL_SLOTS = 1;
    public static final int INPUT_TANKS = 1;
    public static final int TOTAL_TANKS = 4;
    public static final int INPUT_TANK_CAPACITY = 16_000;
    public static final int OUTPUT_TANK_CAPACITY = 8_000;

    public DistillationRefineryBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DISTILLATION_REFINERY_BLOCK_ENTITY.get(), pos, state,
                MachineType.DISTILLATION_REFINERY, INPUT_SLOTS, TOTAL_SLOTS, INPUT_TANKS, TOTAL_TANKS);
    }

    @Override
    public int getTankCapacity(int index) {
        return index == 0 ? INPUT_TANK_CAPACITY : OUTPUT_TANK_CAPACITY;
    }

    @Override
    protected boolean tickMachine(ServerLevel level, BlockPos pos, BlockState state) {
        List<FluidStack> inputFluids = getInputFluidView();
        MachineRecipeInput recipeInput = new MachineRecipeInput(List.of(), inputFluids, tier.getTierIndex());

        Optional<RecipeHolder<DistillingRecipe>> opt = level.recipeAccess()
                .getRecipeFor(ModRecipeTypes.DISTILLING.get(), recipeInput, level);

        if (opt.isEmpty()) {
            boolean wasActive = progress > 0 || isProcessing;
            resetProcessingState();
            return wasActive;
        }

        DistillingRecipe recipe = opt.get().value();
        boolean canOutFluids = canInsertOutputFluids(recipe.getFluidOutputs());
        boolean canOutByproduct = recipe.getByproduct().isEmpty()
                || canInsertItemsIntoOutputSlots(List.of(recipe.getByproduct().get().createStack()), OUTPUT_SLOT_START, OUTPUT_SLOT_END);

        if (!canOutFluids || !canOutByproduct) {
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
            fluidTanks[0].shrink(recipe.getFluidInput().amount());
            if (fluidTanks[0].isEmpty()) {
                fluidTanks[0] = FluidStack.EMPTY;
            }

            insertOutputFluids(recipe.getFluidOutputs());
            if (recipe.getByproduct().isPresent()) {
                ItemStack rolled = recipe.getByproduct().get().roll(level.getRandom());
                if (!rolled.isEmpty()) {
                    insertItemsIntoOutputSlots(List.of(rolled), OUTPUT_SLOT_START, OUTPUT_SLOT_END);
                }
            }
            this.progress = 0;
        }
        return true;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new DistillationRefineryMenu(containerId, playerInventory, this, this.dataAccess);
    }
}
