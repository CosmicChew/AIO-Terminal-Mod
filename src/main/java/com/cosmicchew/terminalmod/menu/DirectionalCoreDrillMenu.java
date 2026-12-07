package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.DirectionalCoreDrillBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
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
import org.jetbrains.annotations.Nullable;

public class DirectionalCoreDrillMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final ContainerData data;
    @Nullable
    private final DirectionalCoreDrillBlockEntity blockEntity;

    public DirectionalCoreDrillMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory, BlockPos.of(initialData.getLongOr("BlockPos", 0L)), new SimpleContainer(DirectionalCoreDrillBlockEntity.OUTPUT_SLOTS), new SimpleContainerData(6), null);
    }

    public DirectionalCoreDrillMenu(int containerId, Inventory playerInventory, DirectionalCoreDrillBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be, be.getContainerData(), be);
    }

    private DirectionalCoreDrillMenu(int containerId, Inventory playerInventory, BlockPos pos, Container output, ContainerData data, @Nullable DirectionalCoreDrillBlockEntity be) {
        super(ModMenuTypes.DIRECTIONAL_CORE_DRILL_MENU.get(), containerId);
        checkContainerSize(output, DirectionalCoreDrillBlockEntity.OUTPUT_SLOTS);
        this.pos = pos;
        this.data = data;
        this.blockEntity = be;
        addDataSlots(data);

        // 3x3 output slots (x = 114..168, y = 44..98)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                int idx = r * 3 + c;
                this.addSlot(new Slot(output, idx, 114 + c * 18, 44 + r * 18) {
                    @Override
                    public boolean mayPlace(ItemStack stack) { return false; }
                });
            }
        }

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 12 + col * 18, 122 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 12 + col * 18, 180));
        }
    }

    public BlockPos getPos() { return pos; }
    public ContainerData getData() { return data; }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack inSlot = slot.getItem();
            copy = inSlot.copy();
            if (index < DirectionalCoreDrillBlockEntity.OUTPUT_SLOTS) {
                if (!this.moveItemStackTo(inSlot, DirectionalCoreDrillBlockEntity.OUTPUT_SLOTS, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                return ItemStack.EMPTY;
            }
            if (inSlot.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        if (blockEntity != null) {
            return !blockEntity.isRemoved() && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
        }
        return true;
    }
}
