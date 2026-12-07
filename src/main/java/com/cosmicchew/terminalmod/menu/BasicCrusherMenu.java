package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.BasicCrusherBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class BasicCrusherMenu extends AbstractCrusherMenu {
    public static final int SLOT_FUEL = 2;
    public static final int SLOT_BUCKET = 3;

    // Client-side Constructor
    public BasicCrusherMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory, new SimpleContainer(BasicCrusherBlockEntity.TOTAL_SLOTS), new SimpleContainerData(8), BlockPos.of(initialData.getLongOr("BlockPos", 0L)));
    }

    // Server-side Constructor
    public BasicCrusherMenu(int containerId, Inventory playerInventory, BasicCrusherBlockEntity be, ContainerData data) {
        this(containerId, playerInventory, be, data, be.getBlockPos());
    }

    private BasicCrusherMenu(int containerId, Inventory playerInventory, Container container, ContainerData data, BlockPos pos) {
        super(ModMenuTypes.BASIC_CRUSHER_MENU.get(), containerId, playerInventory, container, data, pos,
                BasicCrusherBlockEntity.TOTAL_SLOTS, 8);
    }

    @Override
    protected void addMachineSpecificSlots(Inventory playerInventory) {
        // Slot 2: Solid Fuel
        this.addSlot(new Slot(this.container, SLOT_FUEL, 54, 50) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return BasicCrusherBlockEntity.isFuelStatic(stack, playerInventory.player.level());
            }
        });

        // Slot 3: Water Bucket
        this.addSlot(new Slot(this.container, SLOT_BUCKET, 32, 50) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Items.WATER_BUCKET);
            }
        });
    }

    public int getBurnTime() {
        return data.get(0);
    }

    public int getMaxBurnTime() {
        return data.get(1);
    }

    @Override
    public int getPressure() {
        return data.get(2);
    }

    @Override
    public int getMaxPressure() {
        return data.get(3);
    }

    @Override
    public int getWater() {
        return data.get(4);
    }

    @Override
    public int getWaterCapacity() {
        return data.get(5);
    }

    @Override
    public int getCrushProgress() {
        return data.get(6);
    }

    @Override
    public int getMaxCrushProgress() {
        return data.get(7);
    }

    public boolean isBurning() {
        return getBurnTime() > 0;
    }

    public float getBurnProgress() {
        return getRatio(getBurnTime(), getMaxBurnTime());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);

        if (slot != null && slot.hasItem()) {
            ItemStack stackInSlot = slot.getItem();
            itemstack = stackInSlot.copy();

            if (index < INV_START) {
                if (!this.moveItemStackTo(stackInSlot, INV_START, HOTBAR_END, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(stackInSlot, itemstack);
            } else {
                if (BasicCrusherBlockEntity.isFuelStatic(stackInSlot, player.level())) {
                    if (!this.moveItemStackTo(stackInSlot, SLOT_FUEL, SLOT_FUEL + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (stackInSlot.is(Items.WATER_BUCKET)) {
                    if (!this.moveItemStackTo(stackInSlot, SLOT_BUCKET, SLOT_BUCKET + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else {
                    if (!this.moveItemStackTo(stackInSlot, SLOT_INPUT, SLOT_INPUT + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                }
            }

            if (stackInSlot.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }

            if (stackInSlot.getCount() == itemstack.getCount()) {
                return ItemStack.EMPTY;
            }

            slot.onTake(player, stackInSlot);
        }

        return itemstack;
    }
}
