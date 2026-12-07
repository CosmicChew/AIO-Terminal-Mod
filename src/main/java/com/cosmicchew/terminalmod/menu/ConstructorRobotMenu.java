package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.item.ConstructorRobotData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public class ConstructorRobotMenu extends AbstractContainerMenu {
    public static final int IMAGE_WIDTH = 384;
    public static final int IMAGE_HEIGHT = 238;
    public static final int CARGO_SLOTS = ConstructorRobotData.CARGO_SLOTS;
    public static final int POWER_CELL_SLOT_INDEX = CARGO_SLOTS;
    public static final int BLUEPRINT_SLOT_INDEX = CARGO_SLOTS + 1;
    public static final int ROBOT_SLOTS = CARGO_SLOTS + 2;
    private final Container cargo;
    private final Container powerCell;
    private final Container blueprint;
    private final int entityId;
    @Nullable
    private final AioConstructorRobotEntity serverRobot;

    public ConstructorRobotMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory, new SimpleContainer(CARGO_SLOTS), new SimpleContainer(1),
                new SimpleContainer(1), initialData.getIntOr("EntityId", -1), null);
    }

    public ConstructorRobotMenu(int containerId, Inventory playerInventory, AioConstructorRobotEntity robot) {
        this(containerId, playerInventory, robot.getCargo(), robot.getPowerCellContainer(),
                robot.getBlueprintContainer(), robot.getId(), robot);
    }

    private ConstructorRobotMenu(
            int containerId,
            Inventory playerInventory,
            Container cargo,
            Container powerCell,
            Container blueprint,
            int entityId,
            @Nullable AioConstructorRobotEntity serverRobot
    ) {
        super(ModMenuTypes.ROBOT_MENU.get(), containerId);
        checkContainerSize(cargo, CARGO_SLOTS);
        checkContainerSize(powerCell, 1);
        checkContainerSize(blueprint, 1);
        this.cargo = cargo;
        this.powerCell = powerCell;
        this.blueprint = blueprint;
        this.entityId = entityId;
        this.serverRobot = serverRobot;

        // 18 cargo slots (9x2 grid, center-left panel)
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(cargo, row * 9 + col, 10 + col * 18, 82 + row * 18));
            }
        }

        // Slot 18: Hot-swappable Modular Power Cell slot
        this.addSlot(new Slot(powerCell, 0, 12, 46) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return com.cosmicchew.terminalmod.item.RobotPowerCellItem.isPowerCell(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // Slot 19: Blueprint / Scanner slot
        this.addSlot(new Slot(blueprint, 0, 98, 46) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return com.cosmicchew.terminalmod.item.AioBlueprintItem.isBlueprintSource(stack);
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });

        // Player inventory (9x3 + hotbar, bottom-left panel)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 10 + col * 18, 152 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 10 + col * 18, 210));
        }
    }

    public int getEntityId() { return entityId; }
    @Nullable public AioConstructorRobotEntity getServerRobot() { return serverRobot; }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack inSlot = slot.getItem();
            copy = inSlot.copy();
            if (index < ROBOT_SLOTS) {
                if (!this.moveItemStackTo(inSlot, ROBOT_SLOTS, this.slots.size(), true)) return ItemStack.EMPTY;
            } else {
                if (com.cosmicchew.terminalmod.item.RobotPowerCellItem.isPowerCell(inSlot)) {
                    if (!this.moveItemStackTo(inSlot, POWER_CELL_SLOT_INDEX, POWER_CELL_SLOT_INDEX + 1, false)
                            && !this.moveItemStackTo(inSlot, 0, CARGO_SLOTS, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (com.cosmicchew.terminalmod.item.AioBlueprintItem.isBlueprintSource(inSlot)) {
                    if (!this.moveItemStackTo(inSlot, BLUEPRINT_SLOT_INDEX, BLUEPRINT_SLOT_INDEX + 1, false)
                            && !this.moveItemStackTo(inSlot, 0, CARGO_SLOTS, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (!this.moveItemStackTo(inSlot, 0, CARGO_SLOTS, false)) {
                    return ItemStack.EMPTY;
                }
            }
            if (inSlot.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
            if (inSlot.getCount() == copy.getCount()) return ItemStack.EMPTY;
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        if (serverRobot != null) {
            return serverRobot.isAlive() && serverRobot.distanceToSqr(player) <= 64.0;
        }
        return true;
    }
}
