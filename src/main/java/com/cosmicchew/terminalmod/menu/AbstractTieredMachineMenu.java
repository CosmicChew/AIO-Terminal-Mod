package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.block.entity.AbstractTieredMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Shared base container menu for all 7 tiered processing machine families.
 * Handles synced FE, progress, tier, and live fluid tank states via ContainerData.
 */
public abstract class AbstractTieredMachineMenu extends AbstractContainerMenu {
    protected final Container container;
    protected final ContainerData data;
    protected final BlockPos blockPos;
    protected final int inputSlotCount;
    protected final int totalMachineSlots;
    protected final int tankCount;

    protected AbstractTieredMachineMenu(
            MenuType<?> menuType,
            int containerId,
            Inventory playerInventory,
            Container container,
            ContainerData data,
            BlockPos blockPos,
            int inputSlotCount,
            int totalMachineSlots,
            int tankCount
    ) {
        super(menuType, containerId);
        checkContainerSize(container, totalMachineSlots);
        checkContainerDataCount(data, AbstractTieredMachineBlockEntity.BASE_DATA_COUNT + tankCount * 2);
        this.container = container;
        this.data = data;
        this.blockPos = blockPos;
        this.inputSlotCount = inputSlotCount;
        this.totalMachineSlots = totalMachineSlots;
        this.tankCount = tankCount;

        addMachineSlots();
        addPlayerInventorySlots(playerInventory);
        this.addDataSlots(data);
    }

    protected abstract void addMachineSlots();

    protected void addOutputSlot(int index, int x, int y) {
        this.addSlot(new Slot(this.container, index, x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
    }

    private void addPlayerInventorySlots(Inventory playerInventory) {
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; ++col) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }
    }

    public int getEnergy() {
        int low = data.get(0) & 0xFFFF;
        int high = data.get(1) & 0xFFFF;
        return (high << 16) | low;
    }

    public int getMaxEnergy() {
        int low = data.get(2) & 0xFFFF;
        int high = data.get(3) & 0xFFFF;
        int max = (high << 16) | low;
        return max > 0 ? max : getTier().getMaxEnergy();
    }

    public int getProgress() {
        return data.get(4);
    }

    public int getMaxProgress() {
        int max = data.get(5);
        return max > 0 ? max : 100;
    }

    public int getActiveFePerTick() {
        return data.get(6);
    }

    public MachineTier getTier() {
        return MachineTier.byIndex(data.get(7));
    }

    public int getTankCount() {
        return tankCount;
    }

    public int getInputSlotCount() {
        return inputSlotCount;
    }

    public int getTotalMachineSlots() {
        return totalMachineSlots;
    }

    public int getTankCapacity() {
        return AbstractTieredMachineBlockEntity.DEFAULT_TANK_CAPACITY;
    }

    public int getTankCapacity(int tankIdx) {
        return getTankCapacity();
    }

    public FluidStack getFluidInTank(int tankIdx) {
        if (tankIdx < 0 || tankIdx >= tankCount) return FluidStack.EMPTY;
        int base = AbstractTieredMachineBlockEntity.BASE_DATA_COUNT + tankIdx * 2;
        int fluidId = data.get(base);
        int amount = data.get(base + 1);
        if (amount <= 0) return FluidStack.EMPTY;
        Fluid fluid = BuiltInRegistries.FLUID.byId(fluidId);
        if (fluid == null || fluid == Fluids.EMPTY) return FluidStack.EMPTY;
        return new FluidStack(fluid, amount);
    }

    public float getEnergyRatio() {
        int max = getMaxEnergy();
        return max > 0 ? Math.clamp((float) getEnergy() / (float) max, 0.0F, 1.0F) : 0.0F;
    }

    public float getProgressRatio() {
        int max = getMaxProgress();
        return max > 0 ? Math.clamp((float) getProgress() / (float) max, 0.0F, 1.0F) : 0.0F;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            copy = stack.copy();
            int invStart = totalMachineSlots;
            int invEnd = totalMachineSlots + 36;

            if (index < invStart) {
                if (!this.moveItemStackTo(stack, invStart, invEnd, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(stack, copy);
            } else {
                if (inputSlotCount <= 0 || !this.moveItemStackTo(stack, 0, inputSlotCount, false)) {
                    return ItemStack.EMPTY;
                }
            }

            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            if (stack.getCount() == copy.getCount()) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, stack);
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }
}
