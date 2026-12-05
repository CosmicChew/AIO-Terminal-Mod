package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.AbstractTieredMachineBlockEntity;
import com.cosmicchew.terminalmod.block.entity.CentrifugeBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;

public class CentrifugeMenu extends AbstractTieredMachineMenu {
    public static final int INPUT_START = 0;
    public static final int INPUT_COUNT = 1;
    public static final int INV_START = CentrifugeBlockEntity.TOTAL_SLOTS;

    public CentrifugeMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory,
                new SimpleContainer(CentrifugeBlockEntity.TOTAL_SLOTS),
                new SimpleContainerData(AbstractTieredMachineBlockEntity.BASE_DATA_COUNT + CentrifugeBlockEntity.TOTAL_TANKS * 2),
                BlockPos.of(initialData.getLongOr("BlockPos", 0L)));
    }

    public CentrifugeMenu(int containerId, Inventory playerInventory, CentrifugeBlockEntity be, ContainerData data) {
        this(containerId, playerInventory, be, data, be.getBlockPos());
    }

    private CentrifugeMenu(int containerId, Inventory playerInventory, Container container, ContainerData data, BlockPos pos) {
        super(ModMenuTypes.CENTRIFUGE_MENU.get(), containerId, playerInventory, container, data, pos,
                CentrifugeBlockEntity.INPUT_SLOTS, CentrifugeBlockEntity.TOTAL_SLOTS, CentrifugeBlockEntity.TOTAL_TANKS);
    }

    @Override
    protected void addMachineSlots() {
        this.addSlot(new Slot(container, 0, 46, 35));
        addOutputSlot(1, 96, 22);
        addOutputSlot(2, 116, 22);
        addOutputSlot(3, 106, 44);
    }
}
