package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.block.entity.NuclearReactorBlockEntity;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import net.minecraft.core.BlockPos;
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

public class NuclearReactorMenu extends AbstractContainerMenu {
    public static final int SLOT_FUEL = 0;
    public static final int SLOT_DEPLETED = 1;
    public static final int SLOT_WASTE = 2;
    public static final int INV_START = 3;
    public static final int INV_END = 39;

    private final Container container;
    private final ContainerData data;
    private final BlockPos blockPos;
    @Nullable
    private final NuclearReactorBlockEntity serverReactor;

    public NuclearReactorMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(containerId, playerInventory,
                new SimpleContainer(NuclearReactorBlockEntity.TOTAL_SLOTS),
                new SimpleContainerData(NuclearReactorBlockEntity.DATA_COUNT),
                BlockPos.of(initialData.getLongOr("BlockPos", 0L)),
                null);
    }

    public NuclearReactorMenu(int containerId, Inventory playerInventory, NuclearReactorBlockEntity be, ContainerData data) {
        this(containerId, playerInventory, be, data, be.getBlockPos(), be);
    }

    private NuclearReactorMenu(
            int containerId,
            Inventory playerInventory,
            Container container,
            ContainerData data,
            BlockPos blockPos,
            @Nullable NuclearReactorBlockEntity serverReactor
    ) {
        super(ModMenuTypes.NUCLEAR_REACTOR_MENU.get(), containerId);
        checkContainerSize(container, NuclearReactorBlockEntity.TOTAL_SLOTS);
        checkContainerDataCount(data, NuclearReactorBlockEntity.DATA_COUNT);
        this.container = container;
        this.data = data;
        this.blockPos = blockPos;
        this.serverReactor = serverReactor;

        this.addSlot(new Slot(container, SLOT_FUEL, 54, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return NuclearReactorBlockEntity.isValidFuelRod(stack);
            }
        });
        this.addSlot(new Slot(container, SLOT_DEPLETED, 112, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        this.addSlot(new Slot(container, SLOT_WASTE, 132, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });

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

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == 0 && serverReactor != null) {
            serverReactor.cycleRedstoneMode();
            return true;
        }
        if (id == 1 && serverReactor != null) {
            serverReactor.cycleScramMode();
            return true;
        }
        if (id == 2 && serverReactor != null) {
            serverReactor.toggleScram();
            return true;
        }
        return false;
    }

    public int getSteamAmount() {
        return ((data.get(1) & 0xFFFF) << 16) | (data.get(0) & 0xFFFF);
    }

    public int getMaxSteamCapacity() {
        int max = ((data.get(3) & 0xFFFF) << 16) | (data.get(2) & 0xFFFF);
        return max > 0 ? max : NuclearReactorBlockEntity.STEAM_CAPACITY;
    }

    public int getCoolant() { return data.get(4); }
    public int getFuelRemaining() { return data.get(5); }
    public int getFuelMax() { return Math.max(1, data.get(6)); }
    public int getTemperature() { return data.get(7); }

    public int getActiveSteamGeneration() {
        return ((data.get(9) & 0xFFFF) << 16) | (data.get(8) & 0xFFFF);
    }

    public int getStatus() { return data.get(10); }
    public int getRedstoneMode() { return data.get(11); }
    public int getScramMode() { return data.get(15); }
    public boolean isScrammed() { return data.get(16) != 0; }
    public MachineTier getTier() { return MachineTier.byIndex(data.get(12)); }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack copy = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            copy = stack.copy();
            if (index < INV_START) {
                if (!this.moveItemStackTo(stack, INV_START, INV_END, true)) return ItemStack.EMPTY;
                slot.onQuickCraft(stack, copy);
            } else if (stack.is(ModItems.URANIUM_FUEL_ROD.get())) {
                if (!this.moveItemStackTo(stack, SLOT_FUEL, SLOT_FUEL + 1, false)) return ItemStack.EMPTY;
            } else {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
            if (stack.getCount() == copy.getCount()) return ItemStack.EMPTY;
            slot.onTake(player, stack);
        }
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }
}
