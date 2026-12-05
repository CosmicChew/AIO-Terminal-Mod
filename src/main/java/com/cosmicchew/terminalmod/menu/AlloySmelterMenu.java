package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.AbstractTieredMachineBlockEntity;
import com.cosmicchew.terminalmod.block.entity.AlloySmelterBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;

public class AlloySmelterMenu extends AbstractTieredMachineMenu {
    public static final int INPUT_START = 0;
    public static final int INPUT_COUNT = 3;
    public static final int INV_START = AlloySmelterBlockEntity.TOTAL_SLOTS;

    public AlloySmelterMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory,
                new SimpleContainer(AlloySmelterBlockEntity.TOTAL_SLOTS),
                new SimpleContainerData(AbstractTieredMachineBlockEntity.BASE_DATA_COUNT),
                BlockPos.of(initialData.getLongOr("BlockPos", 0L)));
    }

    public AlloySmelterMenu(int containerId, Inventory playerInventory, AlloySmelterBlockEntity be, ContainerData data) {
        this(containerId, playerInventory, be, data, be.getBlockPos());
    }

    private AlloySmelterMenu(int containerId, Inventory playerInventory, Container container, ContainerData data, BlockPos pos) {
        super(ModMenuTypes.ALLOY_SMELTER_MENU.get(), containerId, playerInventory, container, data, pos,
                AlloySmelterBlockEntity.INPUT_SLOTS, AlloySmelterBlockEntity.TOTAL_SLOTS, 0);
    }

    @Override
    protected void addMachineSlots() {
        this.addSlot(new Slot(container, 0, 36, 35));
        this.addSlot(new Slot(container, 1, 56, 35));
        this.addSlot(new Slot(container, 2, 76, 35));
        addOutputSlot(3, 130, 35);
        addOutputSlot(4, 152, 35);
    }
}
