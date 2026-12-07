package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.HolographicProjectorPylonBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.item.AioBlueprintItem;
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

public class HolographicProjectorPylonMenu extends AbstractContainerMenu {
    public static final int BLUEPRINT_SLOT = 0;

    private final BlockPos pos;
    private final ContainerData data;
    private final Container blueprintInv;
    @Nullable
    private final HolographicProjectorPylonBlockEntity blockEntity;

    public HolographicProjectorPylonMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory, BlockPos.of(initialData.getLongOr("BlockPos", 0L)),
                new SimpleContainerData(10), new SimpleContainer(1), null);
    }

    public HolographicProjectorPylonMenu(int containerId, Inventory playerInventory, HolographicProjectorPylonBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be.getContainerData(), be.getBlueprintInventory(), be);
    }

    private HolographicProjectorPylonMenu(int containerId, Inventory playerInventory, BlockPos pos,
                                          ContainerData data, Container blueprintInv,
                                          @Nullable HolographicProjectorPylonBlockEntity be) {
        super(ModMenuTypes.HOLOGRAPHIC_PYLON_MENU.get(), containerId);
        checkContainerSize(blueprintInv, 1);
        this.pos = pos;
        this.data = data;
        this.blueprintInv = blueprintInv;
        this.blockEntity = be;
        addDataSlots(data);

        // Slot 0: Blueprint / Scanner slot
        this.addSlot(new Slot(blueprintInv, 0, 12, 24) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return AioBlueprintItem.isBlueprintSource(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 12 + col * 18, 114 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 12 + col * 18, 172));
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
            } else if (AioBlueprintItem.isBlueprintSource(inSlot)) {
                if (!this.moveItemStackTo(inSlot, 0, 1, false)) return ItemStack.EMPTY;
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
