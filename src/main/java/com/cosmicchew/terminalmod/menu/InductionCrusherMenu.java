package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.InductionCrusherBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class InductionCrusherMenu extends AbstractContainerMenu {
    public static final int SLOT_INPUT = 0;
    public static final int SLOT_OUTPUT = 1;
    public static final int SLOT_BUCKET = 2;
    public static final int SLOT_CHARGE = 3;

    public static final int INV_START = 4;
    public static final int INV_END = 31;
    public static final int HOTBAR_START = 31;
    public static final int HOTBAR_END = 40;

    private final Container container;
    private final ContainerData data;
    private final BlockPos blockPos;

    // Client-side Constructor
    public InductionCrusherMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory, new SimpleContainer(InductionCrusherBlockEntity.TOTAL_SLOTS), new SimpleContainerData(11), BlockPos.of(initialData.getLongOr("BlockPos", 0L)));
    }

    // Server-side Constructor
    public InductionCrusherMenu(int containerId, Inventory playerInventory, InductionCrusherBlockEntity be, ContainerData data) {
        this(containerId, playerInventory, be, data, be.getBlockPos());
    }

    private InductionCrusherMenu(int containerId, Inventory playerInventory, Container container, ContainerData data, BlockPos pos) {
        super(ModMenuTypes.INDUCTION_CRUSHER_MENU.get(), containerId);
        checkContainerSize(container, InductionCrusherBlockEntity.TOTAL_SLOTS);
        checkContainerDataCount(data, 11);
        this.container = container;
        this.data = data;
        this.blockPos = pos;

        // Slot 0: Crushing Input
        this.addSlot(new Slot(container, SLOT_INPUT, 100, 34));

        // Slot 1: Crushing Output (Read-only for player placement)
        this.addSlot(new Slot(container, SLOT_OUTPUT, 147, 34) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });

        // Slot 2: Water Bucket
        this.addSlot(new Slot(container, SLOT_BUCKET, 32, 50) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Items.WATER_BUCKET);
            }
        });

        // Slot 3: Energy Item Discharge Slot
        this.addSlot(new Slot(container, SLOT_CHARGE, 55, 50) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return InductionCrusherBlockEntity.isEnergyItem(stack);
            }
        });

        // Player Inventory (3 rows x 9 columns)
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }

        // Player Hotbar (9 columns)
        for (int col = 0; col < 9; ++col) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }

        this.addDataSlots(data);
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

    public int getPressure() {
        return data.get(4);
    }

    public int getMaxPressure() {
        int max = data.get(5);
        return max > 0 ? max : InductionCrusherBlockEntity.MAX_PRESSURE;
    }

    public int getWater() {
        return data.get(6);
    }

    public int getWaterCapacity() {
        int cap = data.get(7);
        return cap > 0 ? cap : InductionCrusherBlockEntity.TANK_CAPACITY;
    }

    public int getCrushProgress() {
        return data.get(8);
    }

    public int getMaxCrushProgress() {
        int max = data.get(9);
        return max > 0 ? max : 100;
    }

    public boolean isBoiling() {
        return data.get(10) > 0;
    }

    public float getEnergyRatio() {
        int max = getMaxEnergy();
        if (max <= 0) return 0f;
        return (float) getEnergy() / (float) max;
    }

    public float getPressureRatio() {
        int max = getMaxPressure();
        if (max <= 0) return 0f;
        return (float) getPressure() / (float) max;
    }

    public float getWaterRatio() {
        int cap = getWaterCapacity();
        if (cap <= 0) return 0f;
        return (float) getWater() / (float) cap;
    }

    public float getCrushProgressRatio() {
        int max = getMaxCrushProgress();
        if (max <= 0) return 0f;
        return (float) getCrushProgress() / (float) max;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);

        if (slot != null && slot.hasItem()) {
            ItemStack stackInSlot = slot.getItem();
            itemstack = stackInSlot.copy();

            // Machine slots -> Player inventory
            if (index < INV_START) {
                if (!this.moveItemStackTo(stackInSlot, INV_START, HOTBAR_END, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(stackInSlot, itemstack);
            }
            // Player inventory -> Machine slots
            else {
                // If water bucket, try bucket slot
                if (stackInSlot.is(Items.WATER_BUCKET)) {
                    if (!this.moveItemStackTo(stackInSlot, SLOT_BUCKET, SLOT_BUCKET + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                }
                // If energy item, try charge slot
                else if (InductionCrusherBlockEntity.isEnergyItem(stackInSlot)) {
                    if (!this.moveItemStackTo(stackInSlot, SLOT_CHARGE, SLOT_CHARGE + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                }
                // Else try crushing input slot
                else {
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

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }
}
