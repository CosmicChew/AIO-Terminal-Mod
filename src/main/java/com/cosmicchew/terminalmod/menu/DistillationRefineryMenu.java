package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.AbstractTieredMachineBlockEntity;
import com.cosmicchew.terminalmod.block.entity.DistillationRefineryBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;

public class DistillationRefineryMenu extends AbstractTieredMachineMenu {
    public static final int INPUT_START = 0;
    public static final int INPUT_COUNT = 0;
    public static final int INV_START = DistillationRefineryBlockEntity.TOTAL_SLOTS;

    public DistillationRefineryMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory,
                new SimpleContainer(DistillationRefineryBlockEntity.TOTAL_SLOTS),
                new SimpleContainerData(AbstractTieredMachineBlockEntity.BASE_DATA_COUNT + DistillationRefineryBlockEntity.TOTAL_TANKS * 2),
                BlockPos.of(initialData.getLongOr("BlockPos", 0L)));
    }

    public DistillationRefineryMenu(int containerId, Inventory playerInventory, DistillationRefineryBlockEntity be, ContainerData data) {
        this(containerId, playerInventory, be, data, be.getBlockPos());
    }

    private DistillationRefineryMenu(int containerId, Inventory playerInventory, Container container, ContainerData data, BlockPos pos) {
        super(ModMenuTypes.DISTILLATION_REFINERY_MENU.get(), containerId, playerInventory, container, data, pos,
                DistillationRefineryBlockEntity.INPUT_SLOTS, DistillationRefineryBlockEntity.TOTAL_SLOTS, DistillationRefineryBlockEntity.TOTAL_TANKS);
    }

    @Override
    public int getTankCapacity(int tankIdx) {
        return tankIdx == 0
                ? DistillationRefineryBlockEntity.INPUT_TANK_CAPACITY
                : DistillationRefineryBlockEntity.OUTPUT_TANK_CAPACITY;
    }

    @Override
    protected void addMachineSlots() {
        addOutputSlot(0, 150, 35);
    }
}
