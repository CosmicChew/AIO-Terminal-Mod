package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.RoboticConstructorBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class RoboticConstructorMenu extends AbstractContainerMenu {
    private final Container container;
    private final ContainerData data;

    public RoboticConstructorMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory,
                new SimpleContainer(RoboticConstructorBlockEntity.TOTAL_SLOTS),
                new SimpleContainerData(RoboticConstructorBlockEntity.DATA_COUNT));
    }

    public RoboticConstructorMenu(int containerId, Inventory playerInventory, RoboticConstructorBlockEntity be, ContainerData data) {
        this(containerId, playerInventory, (Container) be, data);
    }

    private RoboticConstructorMenu(int containerId, Inventory playerInventory, Container container, ContainerData data) {
        super(ModMenuTypes.ROBOTIC_CONSTRUCTOR_MENU.get(), containerId);
        checkContainerSize(container, RoboticConstructorBlockEntity.TOTAL_SLOTS);
        checkContainerDataCount(data, RoboticConstructorBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;

        // 6-slot input grid (3x2)
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 3; col++) {
                this.addSlot(new Slot(container, row * 3 + col, 34 + col * 18, 25 + row * 18));
            }
        }

        // Output slot
        this.addSlot(new Slot(container, RoboticConstructorBlockEntity.SLOT_OUTPUT, 132, 34) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });

        // Player inventory
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; ++col) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }

        this.addDataSlots(data);
    }

    public int getEnergy() {
        return (data.get(0) & 0xFFFF) | ((data.get(1) & 0xFFFF) << 16);
    }

    public int getMaxEnergy() {
        return (data.get(2) & 0xFFFF) | ((data.get(3) & 0xFFFF) << 16);
    }

    public int getProgress() { return data.get(4); }
    public int getMaxProgress() { return Math.max(1, data.get(5)); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stackInSlot = slot.getItem();
            itemstack = stackInSlot.copy();
            if (index == RoboticConstructorBlockEntity.SLOT_OUTPUT) {
                if (!this.moveItemStackTo(stackInSlot, 7, 43, true)) return ItemStack.EMPTY;
                slot.onQuickCraft(stackInSlot, itemstack);
            } else if (index >= 7) {
                if (!this.moveItemStackTo(stackInSlot, 0, 6, false)) {
                    if (index < 34) {
                        if (!this.moveItemStackTo(stackInSlot, 34, 43, false)) return ItemStack.EMPTY;
                    } else if (!this.moveItemStackTo(stackInSlot, 7, 34, false)) {
                        return ItemStack.EMPTY;
                    }
                }
            } else if (!this.moveItemStackTo(stackInSlot, 7, 43, false)) {
                return ItemStack.EMPTY;
            }
            if (stackInSlot.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
        }
        return itemstack;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }
}
