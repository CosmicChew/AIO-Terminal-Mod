package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.MachineType;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModRecipeTypes;
import com.cosmicchew.terminalmod.menu.LiquidMixerMenu;
import com.cosmicchew.terminalmod.recipe.LiquidMixingRecipe;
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
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * Tiered Liquid Mixer: 2 input fluid tanks, 2 input item slots, 1 output fluid tank, 1 output item slot.
 */
public class LiquidMixerBlockEntity extends AbstractTieredMachineBlockEntity {
    public static final int INPUT_SLOTS = 2;
    public static final int SLOT_OUTPUT = 2;
    public static final int TOTAL_SLOTS = 3;
    public static final int INPUT_TANKS = 2;
    public static final int TANK_OUTPUT = 2;
    public static final int TOTAL_TANKS = 3;

    public LiquidMixerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.LIQUID_MIXER_BLOCK_ENTITY.get(), pos, state,
                MachineType.LIQUID_MIXER, INPUT_SLOTS, TOTAL_SLOTS, INPUT_TANKS, TOTAL_TANKS);
    }

    @Override
    protected boolean tickMachine(ServerLevel level, BlockPos pos, BlockState state) {
        List<ItemStack> inputItems = getInputItemView();
        List<FluidStack> inputFluids = getInputFluidView();
        MachineRecipeInput recipeInput = new MachineRecipeInput(inputItems, inputFluids, tier.getTierIndex());

        Optional<RecipeHolder<LiquidMixingRecipe>> opt = level.recipeAccess()
                .getRecipeFor(ModRecipeTypes.LIQUID_MIXING.get(), recipeInput, level);

        if (opt.isEmpty()) {
            boolean wasActive = progress > 0 || isProcessing;
            resetProcessingState();
            return wasActive;
        }

        LiquidMixingRecipe recipe = opt.get().value();
        ItemStack outItem = recipe.createItemOutput();
        FluidStack outFluid = recipe.getFluidOutput();

        boolean canOutItem = outItem.isEmpty() || canInsertSingleItem(SLOT_OUTPUT, outItem);
        boolean canOutFluid = outFluid.isEmpty() || canInsertOutputFluids(List.of(outFluid));

        if (!canOutItem || !canOutFluid) {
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
            int[] fluidAssign = MachineRecipeInput.matchFluidsOrderIndependent(inputFluids, recipe.getFluidInputs());
            int[] itemAssign = MachineRecipeInput.matchItemsOrderIndependent(inputItems, recipe.getItemInputs());
            if (fluidAssign != null && itemAssign != null) {
                List<SizedFluidIngredient> fReqs = recipe.getFluidInputs();
                for (int i = 0; i < fReqs.size(); i++) {
                    int tIdx = fluidAssign[i];
                    fluidTanks[tIdx].shrink(fReqs.get(i).amount());
                    if (fluidTanks[tIdx].isEmpty()) {
                        fluidTanks[tIdx] = FluidStack.EMPTY;
                    }
                }
                List<SizedIngredient> iReqs = recipe.getItemInputs();
                for (int i = 0; i < iReqs.size(); i++) {
                    items.get(itemAssign[i]).shrink(iReqs.get(i).count());
                }
                if (!outItem.isEmpty()) {
                    insertSingleItem(SLOT_OUTPUT, outItem);
                }
                if (!outFluid.isEmpty()) {
                    insertOutputFluids(List.of(outFluid));
                }
            }
            this.progress = 0;
        }
        return true;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new LiquidMixerMenu(containerId, playerInventory, this, this.dataAccess);
    }
}
