package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.AbstractTieredMachineBlockEntity;
import com.cosmicchew.terminalmod.block.entity.CrystallizerBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;

public class CrystallizerMenu extends AbstractTieredMachineMenu {
    public static final int INPUT_START = 0;
    public static final int INPUT_COUNT = 2;
    public static final int INV_START = CrystallizerBlockEntity.TOTAL_SLOTS;

    public CrystallizerMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory,
                new SimpleContainer(CrystallizerBlockEntity.TOTAL_SLOTS),
                new SimpleContainerData(AbstractTieredMachineBlockEntity.BASE_DATA_COUNT + CrystallizerBlockEntity.TOTAL_TANKS * 2),
                BlockPos.of(initialData.getLongOr("BlockPos", 0L)));
    }

    public CrystallizerMenu(int containerId, Inventory playerInventory, CrystallizerBlockEntity be, ContainerData data) {
        this(containerId, playerInventory, be, data, be.getBlockPos());
    }

    private CrystallizerMenu(int containerId, Inventory playerInventory, Container container, ContainerData data, BlockPos pos) {
        super(ModMenuTypes.CRYSTALLIZER_MENU.get(), containerId, playerInventory, container, data, pos,
                CrystallizerBlockEntity.INPUT_SLOTS, CrystallizerBlockEntity.TOTAL_SLOTS, CrystallizerBlockEntity.TOTAL_TANKS);
    }

    @Override
    protected void addMachineSlots() {
        this.addSlot(new Slot(container, 0, 56, 24));
        this.addSlot(new Slot(container, 1, 56, 46));
        addOutputSlot(2, 122, 35);
    }
}
