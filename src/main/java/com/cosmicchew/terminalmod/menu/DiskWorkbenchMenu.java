package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.DiskWorkbenchBlockEntity;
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

public class DiskWorkbenchMenu extends AbstractContainerMenu {
    public static final int SLOT_ACTIVE = 0;
    public static final int SLOT_TARGET = 1;
    public static final int PLAYER_INV_START = 2;
    public static final int PLAYER_INV_END = 38;

    // Layout dimensions (spacious 256px wide GUI for zero overflow)
    public static final int IMAGE_WIDTH = 256;
    public static final int IMAGE_HEIGHT = 244;

    // Transfer Tab Slot Coordinates (Centered around centerX = 128)
    public static final int TRANSFER_SOURCE_SLOT_X = 76;
    public static final int TRANSFER_SOURCE_SLOT_Y = 40;
    public static final int TRANSFER_TARGET_SLOT_X = 162;
    public static final int TRANSFER_TARGET_SLOT_Y = 40;

    // Partition & Purge Tab Slot Coordinates
    public static final int PARTITION_DRIVE_SLOT_X = 18;
    public static final int PARTITION_DRIVE_SLOT_Y = 32;
    public static final int PURGE_DRIVE_SLOT_X = 18;
    public static final int PURGE_DRIVE_SLOT_Y = 32;

    public static final int DRIVE_SLOT_X = PARTITION_DRIVE_SLOT_X;
    public static final int DRIVE_SLOT_Y = PARTITION_DRIVE_SLOT_Y;
    public static final int TARGET_DRIVE_SLOT_X = TRANSFER_TARGET_SLOT_X;
    public static final int TARGET_DRIVE_SLOT_Y = TRANSFER_TARGET_SLOT_Y;
    public static final int SLOT_ACTIVE_X = DRIVE_SLOT_X;
    public static final int SLOT_ACTIVE_Y = DRIVE_SLOT_Y;
    public static final int SLOT_TARGET_X = TARGET_DRIVE_SLOT_X;
    public static final int SLOT_TARGET_Y = TARGET_DRIVE_SLOT_Y;

    // Player Inventory & Hotbar (centered in 256px wide GUI: (256 - 162) / 2 = 47)
    public static final int INV_X = 47;
    public static final int INV_Y = 162;
    public static final int HOTBAR_Y = 221;

    private final Container container;
    @Nullable
    private final DiskWorkbenchBlockEntity blockEntity;
    private int activeTab = 0;

    // Client-side constructor
    public DiskWorkbenchMenu(int containerId, Inventory playerInventory, CompoundTag data) {
        this(containerId, playerInventory, getBlockEntityFromData(playerInventory.player, data));
        if (data.contains("ActiveTab")) {
            this.activeTab = data.getIntOr("ActiveTab", 0);
        }
    }

    // Server-side constructor
    public DiskWorkbenchMenu(int containerId, Inventory playerInventory, @Nullable DiskWorkbenchBlockEntity blockEntity) {
        super(ModMenuTypes.DISK_WORKBENCH_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.container = blockEntity != null ? blockEntity : new SimpleContainer(2);
        if (blockEntity != null) {
            this.activeTab = blockEntity.getActiveTab();
        }

        // Slot 0: Source / Active Disk (shared across Transfer, Partition, and Purge tabs)
        this.addSlot(new Slot(this.container, SLOT_ACTIVE, DRIVE_SLOT_X, DRIVE_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof ItemDiskDriveItem || stack.getItem() instanceof FluidDiskDriveItem;
            }
        });

        // Slot 1: Target Disk (active exclusively in Tab 0: Transfer)
        this.addSlot(new Slot(this.container, SLOT_TARGET, TARGET_DRIVE_SLOT_X, TARGET_DRIVE_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof ItemDiskDriveItem || stack.getItem() instanceof FluidDiskDriveItem;
            }

            @Override
            public boolean isActive() {
                return activeTab == 0;
            }
        });

        // Player Inventory (3 rows x 9) - centered
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, INV_X + col * 18, INV_Y + row * 18));
            }
        }

        // Player Hotbar (1 row x 9) - centered
        for (int col = 0; col < 9; ++col) {
            this.addSlot(new Slot(playerInventory, col, INV_X + col * 18, HOTBAR_Y));
        }

        updateSlotPositions();
    }

    public void updateSlotPositions() {
        if (this.slots.size() > SLOT_TARGET) {
            Slot slot0 = this.getSlot(SLOT_ACTIVE);
            Slot slot1 = this.getSlot(SLOT_TARGET);
            if (this.activeTab == 0) {
                TerminalMenu.setSlotCoordinates(slot0, TRANSFER_SOURCE_SLOT_X, TRANSFER_SOURCE_SLOT_Y);
                TerminalMenu.setSlotCoordinates(slot1, TRANSFER_TARGET_SLOT_X, TRANSFER_TARGET_SLOT_Y);
            } else {
                TerminalMenu.setSlotCoordinates(slot0, PARTITION_DRIVE_SLOT_X, PARTITION_DRIVE_SLOT_Y);
                TerminalMenu.setSlotCoordinates(slot1, -9999, -9999);
            }
        }
    }

    private static DiskWorkbenchBlockEntity getBlockEntityFromData(Player player, CompoundTag data) {
        if (data != null && data.contains("BlockPos")) {
            BlockPos pos = BlockPos.of(data.getLongOr("BlockPos", 0L));
            if (player.level().getBlockEntity(pos) instanceof DiskWorkbenchBlockEntity be) {
                return be;
            }
        }
        return null;
    }

    public int getActiveTab() {
        return activeTab;
    }

    public void setActiveTab(int tab) {
        this.activeTab = Math.max(0, Math.min(2, tab));
        updateSlotPositions();
        if (blockEntity != null) {
            blockEntity.setActiveTab(this.activeTab);
        }
    }

    @Nullable
    public DiskWorkbenchBlockEntity getBlockEntity() {
        return blockEntity;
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

            if (index == SLOT_ACTIVE || index == SLOT_TARGET) {
                if (!this.moveItemStackTo(slotStack, PLAYER_INV_START, PLAYER_INV_END, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(slotStack, itemstack);
            } else {
                if (slotStack.getItem() instanceof ItemDiskDriveItem || slotStack.getItem() instanceof FluidDiskDriveItem) {
                    if (!this.moveItemStackTo(slotStack, SLOT_ACTIVE, SLOT_ACTIVE + 1, false)) {
                        if (activeTab == 0 && !this.moveItemStackTo(slotStack, SLOT_TARGET, SLOT_TARGET + 1, false)) {
                            return ItemStack.EMPTY;
                        }
                    }
                } else if (index >= PLAYER_INV_START && index < PLAYER_INV_START + 27) {
                    if (!this.moveItemStackTo(slotStack, PLAYER_INV_START + 27, PLAYER_INV_END, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (index >= PLAYER_INV_START + 27 && index < PLAYER_INV_END) {
                    if (!this.moveItemStackTo(slotStack, PLAYER_INV_START, PLAYER_INV_START + 27, false)) {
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
