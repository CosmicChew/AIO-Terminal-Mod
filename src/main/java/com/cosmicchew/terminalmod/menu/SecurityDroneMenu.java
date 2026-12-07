package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.item.RobotPowerCellItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class SecurityDroneMenu extends AbstractContainerMenu {
    private final int entityId;
    private final ContainerData data;
    @Nullable
    private final AioSecurityDroneEntity serverDrone;

    public SecurityDroneMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory, new SimpleContainer(2), new SimpleContainerData(16),
                initialData.getIntOr("EntityId", -1), null);
    }

    public SecurityDroneMenu(int containerId, Inventory playerInventory, AioSecurityDroneEntity drone) {
        this(containerId, playerInventory, drone.getPowerCellContainer(), drone.getMenuData(), drone.getId(), drone);
    }

    private SecurityDroneMenu(int containerId, Inventory playerInventory, Container powerCell,
                              ContainerData data, int entityId, @Nullable AioSecurityDroneEntity serverDrone) {
        super(ModMenuTypes.SECURITY_DRONE_MENU.get(), containerId);
        checkContainerSize(powerCell, 2);
        this.entityId = entityId;
        this.data = data;
        this.serverDrone = serverDrone;
        addDataSlots(data);

        // Slot 0: Modular Power Cell slot
        this.addSlot(new Slot(powerCell, 0, 12, 42) {
            @Override public boolean mayPlace(ItemStack stack) { return RobotPowerCellItem.isPowerCell(stack); }
            @Override public int getMaxStackSize() { return 1; }
        });

        // Slot 1: Custom Blueprint / Scanner slot
        this.addSlot(new Slot(powerCell, 1, 186, 42) {
            @Override public boolean mayPlace(ItemStack stack) {
                return com.cosmicchew.terminalmod.item.AioBlueprintItem.isBlueprintSource(stack);
            }
            @Override public int getMaxStackSize() { return 1; }
        });

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 26 + col * 18, 180 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 26 + col * 18, 238));
        }
    }

    public int getEntityId() { return entityId; }
    public ContainerData getData() { return data; }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack inSlot = slot.getItem();
            copy = inSlot.copy();
            if (index < 2) {
                if (!this.moveItemStackTo(inSlot, 2, this.slots.size(), true)) return ItemStack.EMPTY;
            } else if (RobotPowerCellItem.isPowerCell(inSlot)) {
                if (!this.moveItemStackTo(inSlot, 0, 1, false)) return ItemStack.EMPTY;
            } else if (com.cosmicchew.terminalmod.item.AioBlueprintItem.isBlueprintSource(inSlot)) {
                if (!this.moveItemStackTo(inSlot, 1, 2, false)) return ItemStack.EMPTY;
            } else {
                return ItemStack.EMPTY;
            }
            if (inSlot.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        if (serverDrone != null) {
            return serverDrone.isAlive() && serverDrone.distanceToSqr(player) <= 64.0;
        }
        return true;
    }
}
