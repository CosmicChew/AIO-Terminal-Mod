package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.SteamTurbineControllerBlockEntity;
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

public class SteamTurbineMenu extends AbstractContainerMenu {
    private final ContainerData data;
    private final BlockPos blockPos;
    @org.jetbrains.annotations.Nullable
    private final SteamTurbineControllerBlockEntity serverTurbine;

    public SteamTurbineMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory,
                new SimpleContainerData(SteamTurbineControllerBlockEntity.DATA_COUNT),
                BlockPos.of(initialData.getLongOr("BlockPos", 0L)), null);
    }

    public SteamTurbineMenu(int containerId, Inventory playerInventory, SteamTurbineControllerBlockEntity be, ContainerData data) {
        this(containerId, playerInventory, data, be.getBlockPos(), be);
    }

    private SteamTurbineMenu(int containerId, Inventory playerInventory, ContainerData data, BlockPos blockPos,
                             @org.jetbrains.annotations.Nullable SteamTurbineControllerBlockEntity serverTurbine) {
        super(ModMenuTypes.STEAM_TURBINE_MENU.get(), containerId);
        checkContainerDataCount(data, SteamTurbineControllerBlockEntity.DATA_COUNT);
        this.data = data;
        this.blockPos = blockPos;
        this.serverTurbine = serverTurbine;

        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; ++col) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }

        this.addDataSlots(data);
    }

    public long getEnergy() {
        return ((long) (data.get(0) & 0xFFFF)) | (((long) (data.get(1) & 0xFFFF)) << 16);
    }

    public long getMaxEnergy() {
        return Math.max(1L, ((long) (data.get(2) & 0xFFFF)) | (((long) (data.get(3) & 0xFFFF)) << 16));
    }

    public int getSteam() {
        return (data.get(4) & 0xFFFF) | ((data.get(5) & 0xFFFF) << 16);
    }

    public int getCondensate() {
        return data.get(6) & 0xFFFF;
    }

    public int getRpm() {
        return data.get(7);
    }

    public long getActiveGeneration() {
        return ((long) (data.get(8) & 0xFFFF)) | (((long) (data.get(9) & 0xFFFF)) << 16);
    }

    public boolean isFormed() {
        return data.get(10) != 0;
    }

    public int getSizeX() { return data.get(11) & 0x1F; }
    public int getSizeY() { return (data.get(11) >>> 5) & 0x1F; }
    public int getSizeZ() { return (data.get(11) >>> 10) & 0x1F; }
    public int getExcessMode() { return data.get(12); }
    public int getRotorStages() { return data.get(13); }
    public int getSteamFlow() { return data.get(14); }
    public int getMaxSteamFlow() { return data.get(15); }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == 0 && serverTurbine != null) {
            serverTurbine.cycleExcessMode();
            return true;
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.distanceToSqr(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5) <= 64.0;
    }
}
