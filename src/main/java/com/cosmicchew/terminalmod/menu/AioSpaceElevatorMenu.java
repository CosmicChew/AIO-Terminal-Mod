package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.AioSpaceElevatorControllerBlockEntity;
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

public class AioSpaceElevatorMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final ContainerData data;
    @Nullable
    private final AioSpaceElevatorControllerBlockEntity blockEntity;

    public AioSpaceElevatorMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory, BlockPos.of(initialData.getLongOr("BlockPos", 0L)),
                new SimpleContainer(1), new SimpleContainerData(12), null);
    }

    public AioSpaceElevatorMenu(int containerId, Inventory playerInventory, AioSpaceElevatorControllerBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be.getInputSlot(), be.getContainerData(), be);
    }

    private AioSpaceElevatorMenu(int containerId, Inventory playerInventory, BlockPos pos,
                                 Container inputSlot, ContainerData data, @Nullable AioSpaceElevatorControllerBlockEntity be) {
        super(ModMenuTypes.SPACE_ELEVATOR_MENU.get(), containerId);
        this.pos = pos;
        this.data = data;
        this.blockEntity = be;
        addDataSlots(data);

        // Slot 0: Project Assembly manual delivery input
        this.addSlot(new Slot(inputSlot, 0, 12, 26));

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 12 + col * 18, 128 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 12 + col * 18, 186));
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
            if (index == 0) {
                if (!this.moveItemStackTo(inSlot, 1, this.slots.size(), true)) return ItemStack.EMPTY;
            } else if (!this.moveItemStackTo(inSlot, 0, 1, false)) {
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
