package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.AbstractTieredMachineBlockEntity;
import com.cosmicchew.terminalmod.block.entity.SlicerBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;

public class SlicerMenu extends AbstractTieredMachineMenu {
    public static final int INPUT_START = 0;
    public static final int INPUT_COUNT = 1;
    public static final int INV_START = SlicerBlockEntity.TOTAL_SLOTS;

    public SlicerMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory,
                new SimpleContainer(SlicerBlockEntity.TOTAL_SLOTS),
                new SimpleContainerData(AbstractTieredMachineBlockEntity.BASE_DATA_COUNT),
                BlockPos.of(initialData.getLongOr("BlockPos", 0L)));
    }

    public SlicerMenu(int containerId, Inventory playerInventory, SlicerBlockEntity be, ContainerData data) {
        this(containerId, playerInventory, be, data, be.getBlockPos());
    }

    private SlicerMenu(int containerId, Inventory playerInventory, Container container, ContainerData data, BlockPos pos) {
        super(ModMenuTypes.SLICER_MENU.get(), containerId, playerInventory, container, data, pos,
                SlicerBlockEntity.INPUT_SLOTS, SlicerBlockEntity.TOTAL_SLOTS, 0);
    }

    @Override
    protected void addMachineSlots() {
        this.addSlot(new Slot(container, 0, 54, 35));
        addOutputSlot(1, 116, 35);
    }
}
