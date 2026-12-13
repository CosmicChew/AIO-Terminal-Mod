package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.AioTacticalTableBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.item.ItemDiskDriveItem;
import com.cosmicchew.terminalmod.item.SquadLinkCardItem;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * ContainerMenu for the AIO Tactical Table:
 * - Slots 0..3: Squad Link Card bays (left rail)
 * - Slot 4: AIO Storage Drive slot for Snapshot Archive & Patrol Presets
 * - Slots 5..40: Compact player inventory (hidden in focused/pilot mode or docked cleanly at bottom)
 */
public class AioTacticalTableMenu extends AbstractContainerMenu {
    public static final int SCREEN_W = 356;
    public static final int SCREEN_H = 248;

    public static final int CARD_SLOT_X = 9;
    public static final int CARD_SLOT_START_Y = 38;
    public static final int DRIVE_SLOT_X = 9;
    public static final int DRIVE_SLOT_Y = 128;

    public static final int PLAYER_INV_X = 188;
    public static final int PLAYER_INV_Y = 166;

    private final BlockPos tablePos;
    private final Container tableContainer;
    @Nullable private final AioTacticalTableBlockEntity blockEntity;

    public AioTacticalTableMenu(int containerId, Inventory playerInv, @Nullable CompoundTag data) {
        this(containerId, playerInv, readPos(data), null);
    }

    private static BlockPos readPos(@Nullable CompoundTag tag) {
        if (tag != null && tag.contains("BlockPos")) {
            return BlockPos.of(tag.getLongOr("BlockPos", 0L));
        }
        return BlockPos.ZERO;
    }

    public AioTacticalTableMenu(int containerId, Inventory playerInv, AioTacticalTableBlockEntity be) {
        this(containerId, playerInv, be.getBlockPos(), be);
    }

    private AioTacticalTableMenu(int containerId, Inventory playerInv, BlockPos pos, @Nullable AioTacticalTableBlockEntity be) {
        super(ModMenuTypes.AIO_TACTICAL_TABLE_MENU.get(), containerId);
        this.tablePos = pos;
        this.blockEntity = be;
        this.tableContainer = be != null ? be.getInventory() : new SimpleContainer(AioTacticalTableBlockEntity.INV_SIZE);

        // 4 Squad Link Card slots (0..3)
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            this.addSlot(new Slot(tableContainer, idx, CARD_SLOT_X, CARD_SLOT_START_Y + i * 20) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getItem() instanceof SquadLinkCardItem;
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }

        // 1 AIO Storage Drive slot (4)
        this.addSlot(new Slot(tableContainer, AioTacticalTableBlockEntity.SLOT_STORAGE_DRIVE, DRIVE_SLOT_X, DRIVE_SLOT_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof ItemDiskDriveItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // Player Inventory (27 slots)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, PLAYER_INV_X + col * 18, PLAYER_INV_Y + row * 18));
            }
        }
        // Player Hotbar (9 slots)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, PLAYER_INV_X + col * 18, PLAYER_INV_Y + 58));
        }

        if (be != null && playerInv.player instanceof ServerPlayer sp) {
            be.onViewerOpened(sp);
        }
    }

    public BlockPos getTablePos() {
        return tablePos;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (blockEntity != null && player instanceof ServerPlayer sp) {
            blockEntity.onViewerClosed(sp);
        }
    }

    @Override
    public boolean stillValid(Player player) {
        if (blockEntity != null && blockEntity.isRemoved()) return false;
        return player.distanceToSqr(tablePos.getX() + 0.5, tablePos.getY() + 0.5, tablePos.getZ() + 0.5) <= 64.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            if (index < AioTacticalTableBlockEntity.INV_SIZE) {
                if (!this.moveItemStackTo(stack, AioTacticalTableBlockEntity.INV_SIZE, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (stack.getItem() instanceof SquadLinkCardItem) {
                    if (!this.moveItemStackTo(stack, 0, 4, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (stack.getItem() instanceof ItemDiskDriveItem) {
                    if (!this.moveItemStackTo(stack, 4, 5, false)) {
                        return ItemStack.EMPTY;
                    }
                } else {
                    return ItemStack.EMPTY;
                }
            }
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return result;
    }
}
