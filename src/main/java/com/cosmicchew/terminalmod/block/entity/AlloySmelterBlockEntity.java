package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.MachineType;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModRecipeTypes;
import com.cosmicchew.terminalmod.menu.AlloySmelterMenu;
import com.cosmicchew.terminalmod.recipe.AlloySmeltingRecipe;
import com.cosmicchew.terminalmod.recipe.ChanceOutput;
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
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Tiered Alloy Smelter: 3 input item slots, 1 output slot, 1 optional byproduct/slag slot.
 */
public class AlloySmelterBlockEntity extends AbstractTieredMachineBlockEntity {
    public static final int INPUT_SLOTS = 3;
    public static final int SLOT_OUTPUT = 3;
    public static final int SLOT_BYPRODUCT = 4;
    public static final int TOTAL_SLOTS = 5;

    public AlloySmelterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ALLOY_SMELTER_BLOCK_ENTITY.get(), pos, state,
                MachineType.ALLOY_SMELTER, INPUT_SLOTS, TOTAL_SLOTS, 0, 0);
    }

    @Override
    protected boolean tickMachine(ServerLevel level, BlockPos pos, BlockState state) {
        List<ItemStack> inputView = getInputItemView();
        MachineRecipeInput recipeInput = new MachineRecipeInput(inputView, List.of(), tier.getTierIndex());

        Optional<RecipeHolder<AlloySmeltingRecipe>> opt = level.recipeAccess()
                .getRecipeFor(ModRecipeTypes.ALLOY_SMELTING.get(), recipeInput, level);

        if (opt.isEmpty()) {
            boolean wasActive = progress > 0 || isProcessing;
            resetProcessingState();
            return wasActive;
        }

        AlloySmeltingRecipe recipe = opt.get().value();
        ItemStack primaryResult = recipe.createResult();
        boolean canOutPrimary = canInsertSingleItem(SLOT_OUTPUT, primaryResult);
        boolean canOutByproduct = recipe.getByproduct().isEmpty()
                || canInsertSingleItem(SLOT_BYPRODUCT, recipe.getByproduct().get().createStack());

        if (!canOutPrimary || !canOutByproduct) {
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
            int[] assignment = MachineRecipeInput.matchItemsOrderIndependent(inputView, recipe.getIngredients());
            if (assignment != null) {
                List<SizedIngredient> reqs = recipe.getIngredients();
                for (int i = 0; i < reqs.size(); i++) {
                    items.get(assignment[i]).shrink(reqs.get(i).count());
                }
                insertSingleItem(SLOT_OUTPUT, primaryResult);
                if (recipe.getByproduct().isPresent()) {
                    ChanceOutput byp = recipe.getByproduct().get();
                    ItemStack rolled = byp.roll(level.getRandom());
                    if (!rolled.isEmpty()) {
                        insertSingleItem(SLOT_BYPRODUCT, rolled);
                    }
                }
            }
            this.progress = 0;
        }
        return true;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new AlloySmelterMenu(containerId, playerInventory, this, this.dataAccess);
    }
}
