package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.AbstractTieredMachineBlockEntity;
import com.cosmicchew.terminalmod.block.entity.LiquidMixerBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;

public class LiquidMixerMenu extends AbstractTieredMachineMenu {
    public static final int INPUT_START = 0;
    public static final int INPUT_COUNT = 2;
    public static final int INV_START = LiquidMixerBlockEntity.TOTAL_SLOTS;

    public LiquidMixerMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory,
                new SimpleContainer(LiquidMixerBlockEntity.TOTAL_SLOTS),
                new SimpleContainerData(AbstractTieredMachineBlockEntity.BASE_DATA_COUNT + LiquidMixerBlockEntity.TOTAL_TANKS * 2),
                BlockPos.of(initialData.getLongOr("BlockPos", 0L)));
    }

    public LiquidMixerMenu(int containerId, Inventory playerInventory, LiquidMixerBlockEntity be, ContainerData data) {
        this(containerId, playerInventory, be, data, be.getBlockPos());
    }

    private LiquidMixerMenu(int containerId, Inventory playerInventory, Container container, ContainerData data, BlockPos pos) {
        super(ModMenuTypes.LIQUID_MIXER_MENU.get(), containerId, playerInventory, container, data, pos,
                LiquidMixerBlockEntity.INPUT_SLOTS, LiquidMixerBlockEntity.TOTAL_SLOTS, LiquidMixerBlockEntity.TOTAL_TANKS);
    }

    @Override
    protected void addMachineSlots() {
        this.addSlot(new Slot(container, 0, 64, 24));
        this.addSlot(new Slot(container, 1, 64, 46));
        addOutputSlot(2, 140, 35);
    }
}
