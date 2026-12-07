package com.cosmicchew.terminalmod.menu;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Shared base container menu for Basic and Induction Crushers.
 */
public abstract class AbstractCrusherMenu extends AbstractContainerMenu {
    public static final int SLOT_INPUT = 0;
    public static final int SLOT_OUTPUT = 1;

    public static final int INV_START = 4;
    public static final int INV_END = 31;
    public static final int HOTBAR_START = 31;
    public static final int HOTBAR_END = 40;

    protected final Container container;
    protected final ContainerData data;
    protected final BlockPos blockPos;

    protected AbstractCrusherMenu(
            MenuType<?> menuType,
            int containerId,
            Inventory playerInventory,
            Container container,
            ContainerData data,
            BlockPos pos,
            int totalSlots,
            int dataCount
    ) {
        super(menuType, containerId);
        checkContainerSize(container, totalSlots);
        checkContainerDataCount(data, dataCount);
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

        addMachineSpecificSlots(playerInventory);
        addPlayerInventorySlots(playerInventory);
        this.addDataSlots(data);
    }

    protected abstract void addMachineSpecificSlots(Inventory playerInventory);

    protected void addPlayerInventorySlots(Inventory playerInventory) {
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; ++col) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }
    }

    protected static float getRatio(int value, int max) {
        if (max <= 0) return 0f;
        return (float) value / (float) max;
    }

    public abstract int getPressure();

    public abstract int getMaxPressure();

    public abstract int getWater();

    public abstract int getWaterCapacity();

    public abstract int getCrushProgress();

    public abstract int getMaxCrushProgress();

    public float getPressureRatio() {
        return getRatio(getPressure(), getMaxPressure());
    }

    public float getWaterRatio() {
        return getRatio(getWater(), getWaterCapacity());
    }

    public float getCrushProgressRatio() {
        return getRatio(getCrushProgress(), getMaxCrushProgress());
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }
}
