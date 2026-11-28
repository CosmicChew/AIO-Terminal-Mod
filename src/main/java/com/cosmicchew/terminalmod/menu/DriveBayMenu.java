package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.DriveBayBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.item.FluidDiskDriveItem;
import com.cosmicchew.terminalmod.item.ItemDiskDriveItem;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class DriveBayMenu extends AbstractContainerMenu {
    public static final int DRIVE_SLOTS_COUNT = 16;
    public static final int PLAYER_INV_START = 16;
    public static final int PLAYER_INV_END = 52;

    private final Container container;
    @Nullable
    private final DriveBayBlockEntity blockEntity;
    private int priority = 0;
    private boolean linked = false;
    private BlockPos blockPos = BlockPos.ZERO;

    // Client-side constructor
    public DriveBayMenu(int containerId, Inventory playerInventory, CompoundTag data) {
        this(containerId, playerInventory, getBlockEntityFromData(playerInventory.player, data));
        if (data != null) {
            if (data.contains("Priority")) {
                this.priority = data.getIntOr("Priority", 0);
            }
            if (data.contains("Linked")) {
                this.linked = data.getBooleanOr("Linked", false);
            }
            if (data.contains("BlockPos")) {
                this.blockPos = BlockPos.of(data.getLongOr("BlockPos", 0L));
            }
        }
    }

    private static @Nullable DriveBayBlockEntity getBlockEntityFromData(Player player, CompoundTag data) {
        if (data != null && data.contains("BlockPos")) {
            BlockPos pos = BlockPos.of(data.getLongOr("BlockPos", 0L));
            if (player.level().getBlockEntity(pos) instanceof DriveBayBlockEntity be) {
                return be;
            }
        }
        return null;
    }

    // Server-side constructor
    public DriveBayMenu(int containerId, Inventory playerInventory, @Nullable DriveBayBlockEntity blockEntity) {
        super(ModMenuTypes.DRIVE_BAY_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.container = blockEntity != null ? blockEntity : new SimpleContainer(DRIVE_SLOTS_COUNT);
        if (blockEntity != null) {
            this.priority = blockEntity.getPriority();
            this.blockPos = blockEntity.getBlockPos();
            this.linked = DriveBayBlockEntity.isLinkedToTerminal(blockEntity.getLevel(), blockEntity.getBlockPos());
        }

        // 4x4 Grid of Drive Slots
        // Centered horizontally: 176 - 72 = 104 -> x = 52 + col * 18
        // Vertical placement: y = 24 + row * 18 (rows: 24, 42, 60, 78)
        for (int row = 0; row < 4; row++) {
            for (int col = 0; col < 4; col++) {
                int slotIndex = row * 4 + col;
                this.addSlot(new Slot(this.container, slotIndex, 52 + col * 18, 24 + row * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return stack.getItem() instanceof ItemDiskDriveItem || stack.getItem() instanceof FluidDiskDriveItem;
                    }

                    @Override
                    public int getMaxStackSize() {
                        return 1;
                    }
                });
            }
        }

        // Player Inventory (3 rows x 9 cols, y = 104)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 104 + row * 18));
            }
        }

        // Player Hotbar (1 row x 9 cols, y = 162)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 162));
        }
    }

    public @Nullable DriveBayBlockEntity getBlockEntity() {
        return blockEntity;
    }

    public BlockPos getBlockPos() {
        return blockEntity != null ? blockEntity.getBlockPos() : blockPos;
    }

    public int getPriority() {
        return blockEntity != null ? blockEntity.getPriority() : priority;
    }

    public void setPriorityClient(int p) {
        this.priority = p;
    }

    public boolean isLinked() {
        return blockEntity != null ? DriveBayBlockEntity.isLinkedToTerminal(blockEntity.getLevel(), blockEntity.getBlockPos()) : linked;
    }

    public int getActiveDriveCount() {
        int count = 0;
        for (int i = 0; i < DRIVE_SLOTS_COUNT; i++) {
            if (!this.container.getItem(i).isEmpty()) count++;
        }
        return count;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;

        ItemStack original = slot.getItem();
        ItemStack copy = original.copy();

        if (index < DRIVE_SLOTS_COUNT) {
            // From Drive Bay -> Player Inventory
            if (!this.moveItemStackTo(original, PLAYER_INV_START, PLAYER_INV_END, true)) {
                return ItemStack.EMPTY;
            }
        } else {
            // From Player Inventory -> Drive Bay (only accept drive items)
            if (original.getItem() instanceof ItemDiskDriveItem || original.getItem() instanceof FluidDiskDriveItem) {
                if (!this.moveItemStackTo(original, 0, DRIVE_SLOTS_COUNT, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                return ItemStack.EMPTY;
            }
        }

        if (original.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }

        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }
}
