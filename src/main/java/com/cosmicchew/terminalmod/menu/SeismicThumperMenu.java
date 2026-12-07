package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.SeismicThumperBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class SeismicThumperMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final ContainerData data;
    @Nullable
    private final SeismicThumperBlockEntity blockEntity;

    public SeismicThumperMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory, BlockPos.of(initialData.getLongOr("BlockPos", 0L)), new SimpleContainerData(5), null);
    }

    public SeismicThumperMenu(int containerId, Inventory playerInventory, SeismicThumperBlockEntity be) {
        this(containerId, playerInventory, be.getBlockPos(), be.getContainerData(), be);
    }

    private SeismicThumperMenu(int containerId, Inventory playerInventory, BlockPos pos, ContainerData data, @Nullable SeismicThumperBlockEntity be) {
        super(ModMenuTypes.SEISMIC_THUMPER_MENU.get(), containerId);
        this.pos = pos;
        this.data = data;
        this.blockEntity = be;
        addDataSlots(data);

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 12 + col * 18, 130 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 12 + col * 18, 188));
        }
    }

    public BlockPos getPos() { return pos; }
    public ContainerData getData() { return data; }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        if (blockEntity != null) {
            return !blockEntity.isRemoved() && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
        }
        return true;
    }
}
