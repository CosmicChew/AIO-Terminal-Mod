package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.SpentFuelCaskBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class SpentFuelCaskMenu extends AbstractContainerMenu {
    private final Container container;
    private final BlockPos blockPos;

    public SpentFuelCaskMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory, new SimpleContainer(SpentFuelCaskBlockEntity.TOTAL_SLOTS),
                BlockPos.of(initialData.getLongOr("BlockPos", 0L)));
    }

    public SpentFuelCaskMenu(int containerId, Inventory playerInventory, SpentFuelCaskBlockEntity be) {
        this(containerId, playerInventory, be, be.getBlockPos());
    }

    private SpentFuelCaskMenu(int containerId, Inventory playerInventory, Container container, BlockPos blockPos) {
        super(ModMenuTypes.SPENT_FUEL_CASK_MENU.get(), containerId);
        checkContainerSize(container, SpentFuelCaskBlockEntity.TOTAL_SLOTS);
        this.container = container;
        this.blockPos = blockPos;

        for (int row = 0; row < 2; ++row) {
            for (int col = 0; col < 9; ++col) {
                this.addSlot(new Slot(container, col + row * 9, 8 + col * 18, 26 + row * 18));
            }
        }
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; ++col) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack ret = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            ret = stack.copy();
            if (index < 18) {
                if (!this.moveItemStackTo(stack, 18, 54, true)) return ItemStack.EMPTY;
            } else if (!this.moveItemStackTo(stack, 0, 18, false)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
        }
        return ret;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= 64.0;
    }
}
