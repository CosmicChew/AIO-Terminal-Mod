package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.MachineType;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModRecipeTypes;
import com.cosmicchew.terminalmod.menu.CrystallizerMenu;
import com.cosmicchew.terminalmod.recipe.CrystallizingRecipe;
import com.cosmicchew.terminalmod.recipe.MachineRecipeInput;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Tiered Crystallizer: 1 input fluid tank, 2 input item slots, 1 output item slot.
 */
public class CrystallizerBlockEntity extends AbstractTieredMachineBlockEntity {
    public static final int INPUT_SLOTS = 2;
    public static final int SLOT_OUTPUT = 2;
    public static final int TOTAL_SLOTS = 3;
    public static final int INPUT_TANKS = 1;
    public static final int TOTAL_TANKS = 1;

    public CrystallizerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CRYSTALLIZER_BLOCK_ENTITY.get(), pos, state,
                MachineType.CRYSTALLIZER, INPUT_SLOTS, TOTAL_SLOTS, INPUT_TANKS, TOTAL_TANKS);
    }

    @Override
    protected boolean tickMachine(ServerLevel level, BlockPos pos, BlockState state) {
        List<ItemStack> inputItems = getInputItemView();
        List<FluidStack> inputFluids = getInputFluidView();
        MachineRecipeInput recipeInput = new MachineRecipeInput(inputItems, inputFluids, tier.getTierIndex());

        Optional<RecipeHolder<CrystallizingRecipe>> opt = level.recipeAccess()
                .getRecipeFor(ModRecipeTypes.CRYSTALLIZING.get(), recipeInput, level);

        if (opt.isEmpty()) {
            boolean wasActive = progress > 0 || isProcessing;
            resetProcessingState();
            return wasActive;
        }

        CrystallizingRecipe recipe = opt.get().value();
        ItemStack result = recipe.createResult();
        if (!canInsertSingleItem(SLOT_OUTPUT, result)) {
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
            int[] itemAssign = MachineRecipeInput.matchItemsOrderIndependent(inputItems, recipe.getItemInputs());
            if (itemAssign != null) {
                fluidTanks[0].shrink(recipe.getFluidInput().amount());
                if (fluidTanks[0].isEmpty()) {
                    fluidTanks[0] = FluidStack.EMPTY;
                }
                List<SizedIngredient> reqs = recipe.getItemInputs();
                for (int i = 0; i < reqs.size(); i++) {
                    items.get(itemAssign[i]).shrink(reqs.get(i).count());
                }
                insertSingleItem(SLOT_OUTPUT, result);
            }
            this.progress = 0;
        }
        return true;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new CrystallizerMenu(containerId, playerInventory, this, this.dataAccess);
    }
}
