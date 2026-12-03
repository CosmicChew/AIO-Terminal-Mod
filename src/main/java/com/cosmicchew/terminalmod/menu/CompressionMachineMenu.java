package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.CompressionMachineBlockEntity;
import com.cosmicchew.terminalmod.init.ModBlocks;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.item.EmptyCanisterItem;
import com.cosmicchew.terminalmod.item.MobCanisterItem;
import com.cosmicchew.terminalmod.item.MobCoreItem;
import com.cosmicchew.terminalmod.item.MobEssenceItem;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class CompressionMachineMenu extends AbstractContainerMenu {
    private final Container container;
    private final ContainerLevelAccess access;
    private final ContainerData data;
    @Nullable
    private final CompressionMachineBlockEntity blockEntity;
    private final BlockPos blockPos;

    // Client-side constructor
    public CompressionMachineMenu(int containerId, Inventory playerInventory, CompoundTag extraData) {
        this(containerId, playerInventory, new SimpleContainer(CompressionMachineBlockEntity.TOTAL_SLOTS),
                new SimpleContainerData(3), null,
                extraData != null && extraData.contains("BlockPos") ? BlockPos.of(extraData.getLongOr("BlockPos", 0L)) : BlockPos.ZERO);
    }

    // Server-side constructor
    public CompressionMachineMenu(int containerId, Inventory playerInventory, CompressionMachineBlockEntity blockEntity, ContainerData data) {
        this(containerId, playerInventory, blockEntity, data, blockEntity, blockEntity.getBlockPos());
    }

    private CompressionMachineMenu(int containerId, Inventory playerInventory, Container container,
                                   ContainerData data, @Nullable CompressionMachineBlockEntity blockEntity, BlockPos pos) {
        super(ModMenuTypes.COMPRESSION_MACHINE_MENU.get(), containerId);
        checkContainerSize(container, CompressionMachineBlockEntity.TOTAL_SLOTS);
        checkContainerDataCount(data, 3);
        this.container = container;
        this.data = data;
        this.blockEntity = blockEntity;
        this.blockPos = pos;
        this.access = ContainerLevelAccess.create(playerInventory.player.level(), pos);

        // Input Slot 0: [Mob] Core or [Mob] Essence at (44, 35)
        this.addSlot(new Slot(container, CompressionMachineBlockEntity.SLOT_CORE, 44, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof MobCoreItem || stack.getItem() instanceof MobEssenceItem;
            }
        });

        // Input Slot 1: Empty Canister or Damaged/Depleted [Mob] Canister at (68, 35)
        this.addSlot(new Slot(container, CompressionMachineBlockEntity.SLOT_CANISTER, 68, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof EmptyCanisterItem
                        || (stack.getItem() instanceof MobCanisterItem && MobCanisterItem.isDamagedCanister(stack));
            }
        });

        // Output Slot 2: [Mob] Canister at (130, 35) (read-only output)
        this.addSlot(new Slot(container, CompressionMachineBlockEntity.SLOT_OUTPUT, 130, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });

        // Sync progress data
        this.addDataSlots(data);

        // Player Inventory (3 rows x 9 cols at x: 8, y: 84)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                this.addSlot(new Slot(playerInventory, c + r * 9 + 9, 8 + c * 18, 84 + r * 18));
            }
        }

        // Player Hotbar (1 row x 9 cols at x: 8, y: 142)
        for (int c = 0; c < 9; c++) {
            this.addSlot(new Slot(playerInventory, c, 8 + c * 18, 142));
        }
    }

    public int getProgress() {
        return this.data.get(0);
    }

    public int getMaxProgress() {
        return Math.max(1, this.data.get(1));
    }

    public float getProgressRatio() {
        return (float) getProgress() / (float) getMaxProgress();
    }

    public int getActiveMode() {
        return this.data.get(2);
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(this.access, player, ModBlocks.COMPRESSION_MACHINE.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack current = slot.getItem();
            itemstack = current.copy();

            if (index == CompressionMachineBlockEntity.SLOT_OUTPUT) {
                // Moving from output to player inventory
                if (!this.moveItemStackTo(current, 3, 39, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(current, itemstack);
            } else if (index == CompressionMachineBlockEntity.SLOT_CORE || index == CompressionMachineBlockEntity.SLOT_CANISTER) {
                // Moving from input to player inventory
                if (!this.moveItemStackTo(current, 3, 39, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                // Moving from player inventory to machine
                if (current.getItem() instanceof MobCoreItem || current.getItem() instanceof MobEssenceItem) {
                    if (!this.moveItemStackTo(current, CompressionMachineBlockEntity.SLOT_CORE, CompressionMachineBlockEntity.SLOT_CORE + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (current.getItem() instanceof EmptyCanisterItem
                        || (current.getItem() instanceof MobCanisterItem && MobCanisterItem.isDamagedCanister(current))) {
                    if (!this.moveItemStackTo(current, CompressionMachineBlockEntity.SLOT_CANISTER, CompressionMachineBlockEntity.SLOT_CANISTER + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else {
                    return ItemStack.EMPTY;
                }
            }

            if (current.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }

            if (current.getCount() == itemstack.getCount()) {
                return ItemStack.EMPTY;
            }

            slot.onTake(player, current);
        }
        return itemstack;
    }
}
