package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.MassDriverLauncherBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.item.TitaniumCargoPodItem;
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

public class MassDriverLauncherMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final ContainerData data;
    @Nullable
    private final MassDriverLauncherBlockEntity blockEntity;

    public MassDriverLauncherMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory, BlockPos.of(initialData.getLongOr("BlockPos", 0L)),
                new SimpleContainer(MassDriverLauncherBlockEntity.TOTAL_SLOTS), new SimpleContainerData(8), null);
    }

    public MassDriverLauncherMenu(int containerId, Inventory playerInventory, MassDriverLauncherBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be, be.getContainerData(), be);
    }

    private MassDriverLauncherMenu(int containerId, Inventory playerInventory, BlockPos pos,
                                   Container container, ContainerData data, @Nullable MassDriverLauncherBlockEntity be) {
        super(ModMenuTypes.MASS_DRIVER_LAUNCHER_MENU.get(), containerId);
        checkContainerSize(container, MassDriverLauncherBlockEntity.TOTAL_SLOTS);
        this.pos = pos;
        this.data = data;
        this.blockEntity = be;
        addDataSlots(data);

        // Slot 0: Titanium Cargo Pod slot (x = 12, y = 26)
        this.addSlot(new Slot(container, 0, 12, 26) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof TitaniumCargoPodItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // Slots 1..27: 9x3 Staging Cargo Grid (x = 12..156, y = 54..90)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                this.addSlot(new Slot(container, 1 + r * 9 + c, 12 + c * 18, 54 + r * 18));
            }
        }

        // Player Inventory
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 12 + col * 18, 120 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 12 + col * 18, 178));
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
            int total = MassDriverLauncherBlockEntity.TOTAL_SLOTS;
            if (index < total) {
                if (!this.moveItemStackTo(inSlot, total, this.slots.size(), true)) return ItemStack.EMPTY;
            } else if (inSlot.getItem() instanceof TitaniumCargoPodItem) {
                if (!this.moveItemStackTo(inSlot, 0, 1, false)) return ItemStack.EMPTY;
            } else if (!this.moveItemStackTo(inSlot, 1, total, false)) {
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
