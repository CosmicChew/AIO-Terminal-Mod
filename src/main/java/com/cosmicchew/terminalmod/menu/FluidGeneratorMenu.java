package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.FluidGeneratorBlockEntity;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.item.TerminalItem;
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

public class FluidGeneratorMenu extends AbstractContainerMenu {
    public static final int SLOT_CHARGE = 0;
    public static final int SLOT_UPGRADE_1 = 1;
    public static final int SLOT_UPGRADE_2 = 2;
    public static final int INV_START = 3;
    public static final int INV_END = 30;
    public static final int HOTBAR_START = 30;
    public static final int HOTBAR_END = 39;

    private final Container container;
    private final ContainerData data;
    private final BlockPos blockPos;
    private final com.cosmicchew.terminalmod.block.GeneratorTier tier;

    // Client-side Constructor
    public FluidGeneratorMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(
                containerId,
                playerInventory,
                new SimpleContainer(FluidGeneratorBlockEntity.TOTAL_SLOTS),
                new SimpleContainerData(14),
                BlockPos.of(initialData.getLongOr("BlockPos", 0L)),
                com.cosmicchew.terminalmod.block.GeneratorTier.byOrdinal(initialData.getIntOr("Tier", com.cosmicchew.terminalmod.block.GeneratorTier.BASIC_FLUID.ordinal()))
        );
    }

    // Server-side Constructor
    public FluidGeneratorMenu(int containerId, Inventory playerInventory, FluidGeneratorBlockEntity be, ContainerData data) {
        this(containerId, playerInventory, be, data, be.getBlockPos(), be.getTier());
    }

    private FluidGeneratorMenu(int containerId, Inventory playerInventory, Container container, ContainerData data, BlockPos pos, com.cosmicchew.terminalmod.block.GeneratorTier tier) {
        super(ModMenuTypes.FLUID_GENERATOR_MENU.get(), containerId);
        checkContainerSize(container, FluidGeneratorBlockEntity.TOTAL_SLOTS);
        checkContainerDataCount(data, 14);
        this.container = container;
        this.data = data;
        this.blockPos = pos;
        this.tier = tier;

        // Slot 0: Item Charging Slot
        this.addSlot(new Slot(container, SLOT_CHARGE, 128, 46) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                if (stack.getItem() instanceof TerminalItem) return true;
                if (!stack.isEmpty()) {
                    var itemAccess = net.neoforged.neoforge.transfer.access.ItemAccess.forStack(stack);
                    return itemAccess.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM) != null;
                }
                return false;
            }
        });

        // Slot 1: Upgrade 1 (Speed or Efficiency)
        this.addSlot(new Slot(container, SLOT_UPGRADE_1, 106, 24) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof com.cosmicchew.terminalmod.item.GeneratorUpgradeItem;
            }
        });

        // Slot 2: Upgrade 2 (Speed or Efficiency)
        this.addSlot(new Slot(container, SLOT_UPGRADE_2, 106, 46) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof com.cosmicchew.terminalmod.item.GeneratorUpgradeItem;
            }
        });

        // Player Inventory (3 rows of 9)
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 9; c++) {
                this.addSlot(new Slot(playerInventory, c + r * 9 + 9, 8 + c * 18, 84 + r * 18));
            }
        }

        // Hotbar (1 row of 9)
        for (int c = 0; c < 9; c++) {
            this.addSlot(new Slot(playerInventory, c, 8 + c * 18, 142));
        }

        this.addDataSlots(data);
    }

    public BlockPos getBlockPos() {
        return blockPos;
    }

    public com.cosmicchew.terminalmod.block.GeneratorTier getTier() {
        int synced = data.get(13);
        if (synced > 0) {
            return com.cosmicchew.terminalmod.block.GeneratorTier.byOrdinal(synced);
        }
        return tier;
    }

    public int getEnergy() {
        return (data.get(1) << 16) | (data.get(0) & 0xFFFF);
    }

    public int getMaxEnergy() {
        int max = (data.get(3) << 16) | (data.get(2) & 0xFFFF);
        return max > 0 ? max : getTier().getEnergyBuffer();
    }

    public int getFluidAmount() {
        return (data.get(5) << 16) | (data.get(4) & 0xFFFF);
    }

    public int getFluidCapacity() {
        int cap = (data.get(7) << 16) | (data.get(6) & 0xFFFF);
        return cap > 0 ? cap : getTier().getTankCapacity();
    }

    public int getFluidType() {
        return data.get(8);
    }

    public int getActiveRate() {
        return (data.get(10) << 16) | (data.get(9) & 0xFFFF);
    }

    public boolean isBurning() {
        return getActiveRate() > 0;
    }

    public String getFluidName() {
        if (getFluidAmount() <= 0) return "Empty";
        return switch (getFluidType()) {
            case 1 -> "Lava";
            case 2 -> "Liquid Experience";
            case 3 -> "Milk";
            case 4 -> "Liquid Fuel";
            default -> "Empty";
        };
    }

    public int getFluidColor() {
        if (getFluidAmount() <= 0) return 0xFF222C38;
        return switch (getFluidType()) {
            case 1 -> 0xFFFF5500; // Lava bright orange
            case 2 -> 0xFF55FF55; // XP bright lime
            case 3 -> 0xFFF0F0EE; // Milk warm white
            default -> 0xFF00E5FF;
        };
    }

    public int getSpeedUpgradeCount() {
        return data.get(11);
    }

    public int getEfficiencyUpgradeCount() {
        return data.get(12);
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack slotStack = slot.getItem();
            itemstack = slotStack.copy();

            if (index < INV_START) {
                // Moving from generator slots (charge, upgrades) to player inventory
                if (!this.moveItemStackTo(slotStack, INV_START, HOTBAR_END, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onQuickCraft(slotStack, itemstack);
            } else {
                // Moving from player inventory to generator slots
                if (slotStack.getItem() instanceof com.cosmicchew.terminalmod.item.GeneratorUpgradeItem) {
                    if (!this.moveItemStackTo(slotStack, SLOT_UPGRADE_1, SLOT_UPGRADE_2 + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (slotStack.getItem() instanceof TerminalItem || (!slotStack.isEmpty() && net.neoforged.neoforge.transfer.access.ItemAccess.forStack(slotStack).getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM) != null)) {
                    if (!this.moveItemStackTo(slotStack, SLOT_CHARGE, SLOT_CHARGE + 1, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (index >= INV_START && index < INV_END) {
                    if (!this.moveItemStackTo(slotStack, HOTBAR_START, HOTBAR_END, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (index >= HOTBAR_START && index < HOTBAR_END) {
                    if (!this.moveItemStackTo(slotStack, INV_START, INV_END, false)) {
                        return ItemStack.EMPTY;
                    }
                }
            }

            if (slotStack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }

            if (slotStack.getCount() == itemstack.getCount()) {
                return ItemStack.EMPTY;
            }

            slot.onTake(player, slotStack);
        }

        return itemstack;
    }
}
