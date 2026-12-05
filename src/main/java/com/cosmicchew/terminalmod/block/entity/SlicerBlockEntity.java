package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.MachineType;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModRecipeTypes;
import com.cosmicchew.terminalmod.menu.SlicerMenu;
import com.cosmicchew.terminalmod.recipe.MachineRecipeInput;
import com.cosmicchew.terminalmod.recipe.SlicingRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Tiered Slicer: 1 input item slot, 1 output item slot.
 */
public class SlicerBlockEntity extends AbstractTieredMachineBlockEntity {
    public static final int INPUT_SLOTS = 1;
    public static final int SLOT_OUTPUT = 1;
    public static final int TOTAL_SLOTS = 2;

    public SlicerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SLICER_BLOCK_ENTITY.get(), pos, state,
                MachineType.SLICER, INPUT_SLOTS, TOTAL_SLOTS, 0, 0);
    }

    @Override
    protected boolean tickMachine(ServerLevel level, BlockPos pos, BlockState state) {
        List<ItemStack> inputItems = getInputItemView();
        MachineRecipeInput recipeInput = new MachineRecipeInput(inputItems, List.of(), tier.getTierIndex());

        Optional<RecipeHolder<SlicingRecipe>> opt = level.recipeAccess()
                .getRecipeFor(ModRecipeTypes.SLICING.get(), recipeInput, level);

        if (opt.isEmpty()) {
            boolean wasActive = progress > 0 || isProcessing;
            resetProcessingState();
            return wasActive;
        }

        SlicingRecipe recipe = opt.get().value();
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
            items.get(0).shrink(recipe.getInput().count());
            insertSingleItem(SLOT_OUTPUT, result);
            this.progress = 0;
        }
        return true;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new SlicerMenu(containerId, playerInventory, this, this.dataAccess);
    }
}
