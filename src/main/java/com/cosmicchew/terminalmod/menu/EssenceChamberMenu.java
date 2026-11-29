package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.EssenceChamberBlockEntity;
import com.cosmicchew.terminalmod.init.ModBlocks;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.item.MobCoreItem;
import com.cosmicchew.terminalmod.item.MobEssenceItem;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class EssenceChamberMenu extends AbstractContainerMenu {
    private final Container container;
    private final ContainerLevelAccess access;
    @Nullable
    private final EssenceChamberBlockEntity blockEntity;
    private final BlockPos blockPos;

    // Client-side constructor
    public EssenceChamberMenu(int containerId, Inventory playerInventory, CompoundTag extraData) {
        this(containerId, playerInventory, new SimpleContainer(EssenceChamberBlockEntity.TOTAL_SLOTS), null,
                extraData != null && extraData.contains("BlockPos") ? BlockPos.of(extraData.getLongOr("BlockPos", 0L)) : BlockPos.ZERO);
    }

    // Server-side constructor
    public EssenceChamberMenu(int containerId, Inventory playerInventory, EssenceChamberBlockEntity blockEntity) {
        this(containerId, playerInventory, blockEntity, blockEntity, blockEntity.getBlockPos());
    }

    private EssenceChamberMenu(int containerId, Inventory playerInventory, Container container,
                               @Nullable EssenceChamberBlockEntity blockEntity, BlockPos pos) {
        super(ModMenuTypes.ESSENCE_CHAMBER_MENU.get(), containerId);
        checkContainerSize(container, EssenceChamberBlockEntity.TOTAL_SLOTS);
        this.container = container;
        this.blockEntity = blockEntity;
        this.blockPos = pos;
        this.access = ContainerLevelAccess.create(playerInventory.player.level(), pos);

        // Input Slot 0: [Mob] Essence at (38, 35)
        this.addSlot(new Slot(container, EssenceChamberBlockEntity.SLOT_ESSENCE, 38, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof MobEssenceItem;
            }
        });

        // Input Slot 1: Mob's Signature Drop at (66, 35)
        this.addSlot(new Slot(container, EssenceChamberBlockEntity.SLOT_DROP, 66, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !(stack.getItem() instanceof MobEssenceItem) && !(stack.getItem() instanceof MobCoreItem);
            }
        });

        // Output Slot 2: [Mob] Core at (134, 35) (read-only output)
        this.addSlot(new Slot(container, EssenceChamberBlockEntity.SLOT_OUTPUT, 134, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });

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

    public @Nullable EssenceChamberBlockEntity getBlockEntity() {
        return blockEntity;
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public void triggerCraft(Player player) {
        if (blockEntity != null) {
            blockEntity.craft(player);
        } else if (player.level().getBlockEntity(blockPos) instanceof EssenceChamberBlockEntity be) {
            be.craft(player);
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(this.access, player, ModBlocks.ESSENCE_CHAMBER.get());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack current = slot.getItem();
            itemstack = current.copy();

            if (index == EssenceChamberBlockEntity.SLOT_OUTPUT) {
                // Moving from output to player inventory
                if (!this.moveItemStackTo(current, 3, 39, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(current, itemstack);
            } else if (index == EssenceChamberBlockEntity.SLOT_ESSENCE || index == EssenceChamberBlockEntity.SLOT_DROP) {
                // Moving from input to player inventory
                if (!this.moveItemStackTo(current, 3, 39, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                // Moving from player inventory to machine
                if (current.getItem() instanceof MobEssenceItem) {
                    if (!this.moveItemStackTo(current, EssenceChamberBlockEntity.SLOT_ESSENCE, EssenceChamberBlockEntity.SLOT_ESSENCE + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else {
                    if (!this.moveItemStackTo(current, EssenceChamberBlockEntity.SLOT_DROP, EssenceChamberBlockEntity.SLOT_DROP + 1, false)) {
                        return ItemStack.EMPTY;
                    }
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
