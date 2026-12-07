package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.entity.MekFollowerEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.item.MindChipItem;
import com.cosmicchew.terminalmod.item.RobotPowerCellItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Container menu for {@link MekFollowerEntity}:
 * 0-3: Boots/Legs/Chest/Helmet, 4-5: Mainhand/Offhand, 6: Mind-Chip, 7: Power Cell, 8-25: 18-slot Cargo Pack.
 */
public class MekFollowerMenu extends AbstractContainerMenu {
    private final int entityId;
    private final ContainerData data;
    @Nullable
    private final MekFollowerEntity serverFollower;

    public MekFollowerMenu(int containerId, Inventory playerInv, CompoundTag initialData) {
        this(containerId, playerInv, new SimpleContainer(MekFollowerEntity.INVENTORY_SIZE),
                new SimpleContainerData(7), initialData.getIntOr("EntityId", -1), null);
    }

    public MekFollowerMenu(int containerId, Inventory playerInv, MekFollowerEntity follower) {
        this(containerId, playerInv, follower.getFollowerInventory(), follower.getMenuData(), follower.getId(), follower);
    }

    private MekFollowerMenu(int containerId, Inventory playerInv, Container followerInv,
                            ContainerData data, int entityId, @Nullable MekFollowerEntity serverFollower) {
        super(ModMenuTypes.MEK_FOLLOWER_MENU.get(), containerId);
        checkContainerSize(followerInv, MekFollowerEntity.INVENTORY_SIZE);
        this.entityId = entityId;
        this.data = data;
        this.serverFollower = serverFollower;
        addDataSlots(data);

        // Armor column (left of 3D preview): Helmet(3), Chest(2), Legs(1), Boots(0)
        this.addSlot(new ArmorSlot(followerInv, MekFollowerEntity.SLOT_BOOTS, 8, 80, EquipmentSlot.FEET));
        this.addSlot(new ArmorSlot(followerInv, MekFollowerEntity.SLOT_LEGS, 8, 62, EquipmentSlot.LEGS));
        this.addSlot(new ArmorSlot(followerInv, MekFollowerEntity.SLOT_CHEST, 8, 44, EquipmentSlot.CHEST));
        this.addSlot(new ArmorSlot(followerInv, MekFollowerEntity.SLOT_HEAD, 8, 26, EquipmentSlot.HEAD));

        // Hands + Mind-Chip + Power Cell (right of 3D preview)
        this.addSlot(new Slot(followerInv, MekFollowerEntity.SLOT_MAINHAND, 80, 26));
        this.addSlot(new Slot(followerInv, MekFollowerEntity.SLOT_OFFHAND, 80, 44));
        this.addSlot(new Slot(followerInv, MekFollowerEntity.SLOT_MIND_CHIP, 80, 62) {
            @Override public boolean mayPlace(ItemStack stack) { return stack.getItem() instanceof MindChipItem; }
            @Override public int getMaxStackSize() { return 1; }
        });
        this.addSlot(new Slot(followerInv, MekFollowerEntity.SLOT_POWER_CELL, 80, 80) {
            @Override public boolean mayPlace(ItemStack stack) { return RobotPowerCellItem.isPowerCell(stack); }
            @Override public int getMaxStackSize() { return 1; }
        });

        // 18-slot Cargo Pack (6 cols x 3 rows)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 6; col++) {
                int idx = MekFollowerEntity.CARGO_START + row * 6 + col;
                this.addSlot(new Slot(followerInv, idx, 106 + col * 18, 26 + row * 18));
            }
        }

        // Player Inventory (3x9 + hotbar)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInv, col + row * 9 + 9, 28 + col * 18, 126 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInv, col, 28 + col * 18, 184));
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
            int followerEnd = MekFollowerEntity.INVENTORY_SIZE;
            if (index < followerEnd) {
                if (!this.moveItemStackTo(inSlot, followerEnd, this.slots.size(), true)) return ItemStack.EMPTY;
            } else if (inSlot.getItem() instanceof MindChipItem) {
                if (!this.moveItemStackTo(inSlot, MekFollowerEntity.SLOT_MIND_CHIP, MekFollowerEntity.SLOT_MIND_CHIP + 1, false))
                    return ItemStack.EMPTY;
            } else if (RobotPowerCellItem.isPowerCell(inSlot)) {
                if (!this.moveItemStackTo(inSlot, MekFollowerEntity.SLOT_POWER_CELL, MekFollowerEntity.SLOT_POWER_CELL + 1, false))
                    return ItemStack.EMPTY;
            } else {
                if (!this.moveItemStackTo(inSlot, MekFollowerEntity.CARGO_START, followerEnd, false))
                    return ItemStack.EMPTY;
            }
            if (inSlot.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        if (serverFollower != null) {
            return serverFollower.isAlive() && serverFollower.distanceToSqr(player) <= 64.0;
        }
        return true;
    }

    private static class ArmorSlot extends Slot {
        private final EquipmentSlot equipSlot;

        ArmorSlot(Container container, int index, int x, int y, EquipmentSlot equipSlot) {
            super(container, index, x, y);
            this.equipSlot = equipSlot;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            var equippable = stack.get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
            return equippable != null && equippable.slot() == this.equipSlot;
        }
    }
}
