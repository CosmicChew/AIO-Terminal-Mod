package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.InductionCrusherBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class InductionCrusherMenu extends AbstractCrusherMenu {
    public static final int SLOT_BUCKET = 2;
    public static final int SLOT_CHARGE = 3;

    // Client-side Constructor
    public InductionCrusherMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory, new SimpleContainer(InductionCrusherBlockEntity.TOTAL_SLOTS), new SimpleContainerData(11), BlockPos.of(initialData.getLongOr("BlockPos", 0L)));
    }

    // Server-side Constructor
    public InductionCrusherMenu(int containerId, Inventory playerInventory, InductionCrusherBlockEntity be, ContainerData data) {
        this(containerId, playerInventory, be, data, be.getBlockPos());
    }

    private InductionCrusherMenu(int containerId, Inventory playerInventory, Container container, ContainerData data, BlockPos pos) {
        super(ModMenuTypes.INDUCTION_CRUSHER_MENU.get(), containerId, playerInventory, container, data, pos,
                InductionCrusherBlockEntity.TOTAL_SLOTS, 11);
    }

    @Override
    protected void addMachineSpecificSlots(Inventory playerInventory) {
        // Slot 2: Water Bucket
        this.addSlot(new Slot(this.container, SLOT_BUCKET, 32, 50) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Items.WATER_BUCKET);
            }
        });

        // Slot 3: Energy Item Discharge Slot
        this.addSlot(new Slot(this.container, SLOT_CHARGE, 55, 50) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return InductionCrusherBlockEntity.isEnergyItem(stack);
            }
        });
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
        return max > 0 ? max : InductionCrusherBlockEntity.MAX_ENERGY;
    }

    @Override
    public int getPressure() {
        return data.get(4);
    }

    @Override
    public int getMaxPressure() {
        int max = data.get(5);
        return max > 0 ? max : InductionCrusherBlockEntity.MAX_PRESSURE;
    }

    @Override
    public int getWater() {
        return data.get(6);
    }

    @Override
    public int getWaterCapacity() {
        int cap = data.get(7);
        return cap > 0 ? cap : InductionCrusherBlockEntity.TANK_CAPACITY;
    }

    @Override
    public int getCrushProgress() {
        return data.get(8);
    }

    @Override
    public int getMaxCrushProgress() {
        int max = data.get(9);
        return max > 0 ? max : 100;
    }

    public boolean isBoiling() {
        return data.get(10) > 0;
    }

    public float getEnergyRatio() {
        return getRatio(getEnergy(), getMaxEnergy());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);

        if (slot != null && slot.hasItem()) {
            ItemStack stackInSlot = slot.getItem();
            itemstack = stackInSlot.copy();

            if (index < INV_START) {
                if (!this.moveItemStackTo(stackInSlot, INV_START, HOTBAR_END, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(stackInSlot, itemstack);
            } else {
                if (stackInSlot.is(Items.WATER_BUCKET)) {
                    if (!this.moveItemStackTo(stackInSlot, SLOT_BUCKET, SLOT_BUCKET + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (InductionCrusherBlockEntity.isEnergyItem(stackInSlot)) {
                    if (!this.moveItemStackTo(stackInSlot, SLOT_CHARGE, SLOT_CHARGE + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else {
                    if (!this.moveItemStackTo(stackInSlot, SLOT_INPUT, SLOT_INPUT + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                }
            }

            if (stackInSlot.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }

            if (stackInSlot.getCount() == itemstack.getCount()) {
                return ItemStack.EMPTY;
            }

            slot.onTake(player, stackInSlot);
        }

        return itemstack;
    }
}
