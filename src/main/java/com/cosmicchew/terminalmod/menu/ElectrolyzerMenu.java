package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.AbstractTieredMachineBlockEntity;
import com.cosmicchew.terminalmod.block.entity.ElectrolyzerBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;

public class ElectrolyzerMenu extends AbstractTieredMachineMenu {
    public static final int INPUT_START = 0;
    public static final int INPUT_COUNT = 1;
    public static final int INV_START = ElectrolyzerBlockEntity.TOTAL_SLOTS;

    public ElectrolyzerMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory,
                new SimpleContainer(ElectrolyzerBlockEntity.TOTAL_SLOTS),
                new SimpleContainerData(AbstractTieredMachineBlockEntity.BASE_DATA_COUNT + ElectrolyzerBlockEntity.TOTAL_TANKS * 2),
                BlockPos.of(initialData.getLongOr("BlockPos", 0L)));
    }

    public ElectrolyzerMenu(int containerId, Inventory playerInventory, ElectrolyzerBlockEntity be, ContainerData data) {
        this(containerId, playerInventory, be, data, be.getBlockPos());
    }

    private ElectrolyzerMenu(int containerId, Inventory playerInventory, Container container, ContainerData data, BlockPos pos) {
        super(ModMenuTypes.ELECTROLYZER_MENU.get(), containerId, playerInventory, container, data, pos,
                ElectrolyzerBlockEntity.INPUT_SLOTS, ElectrolyzerBlockEntity.TOTAL_SLOTS, ElectrolyzerBlockEntity.TOTAL_TANKS);
    }

    @Override
    protected void addMachineSlots() {
        this.addSlot(new Slot(container, 0, 46, 35));
        addOutputSlot(1, 98, 24);
        addOutputSlot(2, 98, 46);
    }
}
