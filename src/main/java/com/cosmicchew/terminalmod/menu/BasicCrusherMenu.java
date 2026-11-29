package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.BasicCrusherBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class BasicCrusherMenu extends AbstractContainerMenu {
    public static final int SLOT_INPUT = 0;
    public static final int SLOT_OUTPUT = 1;
    public static final int SLOT_FUEL = 2;
    public static final int SLOT_BUCKET = 3;

    public static final int INV_START = 4;
    public static final int INV_END = 31;
    public static final int HOTBAR_START = 31;
    public static final int HOTBAR_END = 40;

    private final Container container;
    private final ContainerData data;
    private final BlockPos blockPos;

    // Client-side Constructor
    public BasicCrusherMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory, new SimpleContainer(BasicCrusherBlockEntity.TOTAL_SLOTS), new SimpleContainerData(8), BlockPos.of(initialData.getLongOr("BlockPos", 0L)));
    }

    // Server-side Constructor
    public BasicCrusherMenu(int containerId, Inventory playerInventory, BasicCrusherBlockEntity be, ContainerData data) {
        this(containerId, playerInventory, be, data, be.getBlockPos());
    }

    private BasicCrusherMenu(int containerId, Inventory playerInventory, Container container, ContainerData data, BlockPos pos) {
        super(ModMenuTypes.BASIC_CRUSHER_MENU.get(), containerId);
        checkContainerSize(container, BasicCrusherBlockEntity.TOTAL_SLOTS);
        checkContainerDataCount(data, 8);
        this.container = container;
        this.data = data;
        this.blockPos = pos;

        // Slot 0: Crushing Input
        this.addSlot(new Slot(container, SLOT_INPUT, 100, 34));

        // Slot 1: Crushing Output (Read-only for player placement)
        this.addSlot(new Slot(container, SLOT_OUTPUT, 147, 34) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });

        // Slot 2: Solid Fuel
        this.addSlot(new Slot(container, SLOT_FUEL, 54, 50) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return BasicCrusherBlockEntity.isFuelStatic(stack, playerInventory.player.level());
            }
        });

        // Slot 3: Water Bucket
        this.addSlot(new Slot(container, SLOT_BUCKET, 32, 50) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Items.WATER_BUCKET);
            }
        });

        // Player Inventory (3 rows x 9 columns)
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }

        // Player Hotbar (9 columns)
        for (int col = 0; col < 9; ++col) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }

        this.addDataSlots(data);
    }

    public int getBurnTime() {
        return data.get(0);
    }

    public int getMaxBurnTime() {
        return data.get(1);
    }

    public int getPressure() {
        return data.get(2);
    }

    public int getMaxPressure() {
        return data.get(3);
    }

    public int getWater() {
        return data.get(4);
    }

    public int getWaterCapacity() {
        return data.get(5);
    }

    public int getCrushProgress() {
        return data.get(6);
    }

    public int getMaxCrushProgress() {
        return data.get(7);
    }

    public boolean isBurning() {
        return getBurnTime() > 0;
    }

    public float getBurnProgress() {
        int max = getMaxBurnTime();
        if (max <= 0) return 0f;
        return (float) getBurnTime() / (float) max;
    }

    public float getPressureRatio() {
        int max = getMaxPressure();
        if (max <= 0) return 0f;
        return (float) getPressure() / (float) max;
    }

    public float getWaterRatio() {
        int max = getWaterCapacity();
        if (max <= 0) return 0f;
        return (float) getWater() / (float) max;
    }

    public float getCrushProgressRatio() {
        int max = getMaxCrushProgress();
        if (max <= 0) return 0f;
        return (float) getCrushProgress() / (float) max;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);

        if (slot != null && slot.hasItem()) {
            ItemStack stackInSlot = slot.getItem();
            itemstack = stackInSlot.copy();

            // Machine slots -> Player inventory
            if (index < INV_START) {
                if (!this.moveItemStackTo(stackInSlot, INV_START, HOTBAR_END, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(stackInSlot, itemstack);
            }
            // Player inventory -> Machine slots
            else {
                // If fuel, try fuel slot
                if (BasicCrusherBlockEntity.isFuelStatic(stackInSlot, player.level())) {
                    if (!this.moveItemStackTo(stackInSlot, SLOT_FUEL, SLOT_FUEL + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                }
                // If water bucket, try bucket slot
                else if (stackInSlot.is(Items.WATER_BUCKET)) {
                    if (!this.moveItemStackTo(stackInSlot, SLOT_BUCKET, SLOT_BUCKET + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                }
                // Else try crushing input slot
                else {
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

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }
}
