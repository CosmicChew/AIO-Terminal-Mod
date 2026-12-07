package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.AioBlueprintTableBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.item.AioBlueprintItem;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class AioBlueprintTableMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final Container tableInv;

    public AioBlueprintTableMenu(int containerId, Inventory playerInventory, CompoundTag data) {
        this(containerId, playerInventory, BlockPos.of(data.getLongOr("BlockPos", 0L)), new SimpleContainer(2));
    }

    public AioBlueprintTableMenu(int containerId, Inventory playerInventory, AioBlueprintTableBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be.getInventory());
    }

    private AioBlueprintTableMenu(int containerId, Inventory playerInventory, BlockPos pos, Container tableInv) {
        super(ModMenuTypes.AIO_BLUEPRINT_TABLE_MENU.get(), containerId);
        checkContainerSize(tableInv, 2);
        this.pos = pos;
        this.tableInv = tableInv;

        // Slot 0: Master Blueprint / Scanner
        this.addSlot(new Slot(tableInv, AioBlueprintTableBlockEntity.SLOT_MASTER, 14, 42) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return AioBlueprintItem.isBlueprintSource(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // Slot 1: Target AIO Blueprint
        this.addSlot(new Slot(tableInv, AioBlueprintTableBlockEntity.SLOT_TARGET, 14, 72) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof AioBlueprintItem;
            }
        });

        // Player inventory (9x3 + hotbar)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 25 + col * 18, 136 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 25 + col * 18, 194));
        }
    }

    public BlockPos getPos() {
        return pos;
    }

    public Container getTableInventory() {
        return tableInv;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack inSlot = slot.getItem();
            copy = inSlot.copy();
            if (index < 2) {
                if (!this.moveItemStackTo(inSlot, 2, this.slots.size(), true)) return ItemStack.EMPTY;
            } else {
                if (inSlot.getItem() instanceof AioBlueprintItem) {
                    if (!this.moveItemStackTo(inSlot, 1, 2, false)
                            && !this.moveItemStackTo(inSlot, 0, 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (AioBlueprintItem.isBlueprintSource(inSlot)) {
                    if (!this.moveItemStackTo(inSlot, 0, 1, false)) return ItemStack.EMPTY;
                } else {
                    return ItemStack.EMPTY;
                }
            }
            if (inSlot.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
    }
}
