package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.EnergyCellBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.item.TerminalItem;
import net.minecraft.core.BlockPos;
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

public class EnergyCellMenu extends AbstractContainerMenu {
    public static final int SLOT_CHARGE = 0;
    public static final int SLOT_DISCHARGE = 1;
    public static final int INV_START = 2;
    public static final int INV_END = 29;
    public static final int HOTBAR_START = 29;
    public static final int HOTBAR_END = 38;

    private final Container container;
    private final ContainerData data;
    private final BlockPos blockPos;

    // Client-side Constructor
    public EnergyCellMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory, new SimpleContainer(EnergyCellBlockEntity.TOTAL_SLOTS), new SimpleContainerData(8), BlockPos.of(initialData.getLongOr("BlockPos", 0L)));
    }

    // Server-side Constructor
    public EnergyCellMenu(int containerId, Inventory playerInventory, EnergyCellBlockEntity be, ContainerData data) {
        this(containerId, playerInventory, be, data, be.getBlockPos());
    }

    private EnergyCellMenu(int containerId, Inventory playerInventory, Container container, ContainerData data, BlockPos pos) {
        super(ModMenuTypes.ENERGY_CELL_MENU.get(), containerId);
        checkContainerSize(container, EnergyCellBlockEntity.TOTAL_SLOTS);
        checkContainerDataCount(data, 8);
        this.container = container;
        this.data = data;
        this.blockPos = pos;

        // Slot 0: Charge slot (cell -> item)
        this.addSlot(new Slot(container, SLOT_CHARGE, 60, 47) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                if (stack.getItem() instanceof TerminalItem) return true;
                if (!stack.isEmpty()) {
                    var itemAccess = net.neoforged.neoforge.transfer.access.ItemAccess.forStack(stack);
                    return itemAccess.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM) != null;
                }
                return false;
            }
        });

        // Slot 1: Discharge slot (item -> cell)
        this.addSlot(new Slot(container, SLOT_DISCHARGE, 96, 47) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                if (stack.getItem() instanceof TerminalItem) return true;
                if (!stack.isEmpty()) {
                    var itemAccess = net.neoforged.neoforge.transfer.access.ItemAccess.forStack(stack);
                    return itemAccess.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM) != null;
                }
                return false;
            }
        });

        // Player Inventory (3 rows of 9)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                this.addSlot(new Slot(playerInventory, c + r * 9 + 9, 8 + c * 18, 84 + r * 18));
            }
        }

        // Hotbar (1 row of 9)
        for (int c = 0; c < 9; c++) {
            this.addSlot(new Slot(playerInventory, c, 8 + c * 18, 142));
        }

        this.addDataSlots(data);
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public int getEnergy() {
        return (data.get(1) << 16) | (data.get(0) & 0xFFFF);
    }

    public int getMaxEnergy() {
        int max = (data.get(3) << 16) | (data.get(2) & 0xFFFF);
        return max > 0 ? max : EnergyCellBlockEntity.MAX_ENERGY;
    }

    public int getInputRate() {
        return (data.get(5) << 16) | (data.get(4) & 0xFFFF);
    }

    public int getOutputRate() {
        return (data.get(7) << 16) | (data.get(6) & 0xFFFF);
    }

    public int getNetRate() {
        return getInputRate() - getOutputRate();
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack slotStack = slot.getItem();
            itemstack = slotStack.copy();

            if (index == SLOT_CHARGE || index == SLOT_DISCHARGE) {
                // Moving from cell slots to player inventory
                if (!this.moveItemStackTo(slotStack, INV_START, HOTBAR_END, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(slotStack, itemstack);
            } else {
                // Moving from player inventory to cell slots
                boolean isEnergyItem = slotStack.getItem() instanceof TerminalItem
                        || (!slotStack.isEmpty() && net.neoforged.neoforge.transfer.access.ItemAccess.forStack(slotStack).getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM) != null);

                if (isEnergyItem) {
                    if (!this.moveItemStackTo(slotStack, SLOT_CHARGE, SLOT_DISCHARGE + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (index >= INV_START && index < INV_END) {
                    if (!this.moveItemStackTo(slotStack, HOTBAR_START, HOTBAR_END, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (index >= HOTBAR_START && index < HOTBAR_END) {
                    if (!this.moveItemStackTo(slotStack, INV_START, INV_END, false)) {
                        return ItemStack.EMPTY;
                    }
                }
            }

            if (slotStack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }

            if (slotStack.getCount() == itemstack.getCount()) {
                return ItemStack.EMPTY;
            }

            slot.onTake(player, slotStack);
        }

        return itemstack;
    }
}
