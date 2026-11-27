package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.FluidPipeBlockEntity;
import com.cosmicchew.terminalmod.block.entity.PipeMode;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.item.PipeUpgradeItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;

public class FluidPipeMenu extends AbstractContainerMenu {
    private final BlockPos pipePos;
    private final FluidPipeBlockEntity pipeBe;
    private final SimpleContainer upgradeContainer;
    private PipeMode mode;
    private int transferAmount;
    private Fluid filterFluid;
    private boolean roundRobin;

    // Client-side Constructor
    public FluidPipeMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        super(ModMenuTypes.FLUID_PIPE_MENU.get(), containerId);
        ProblemReporter reporter = ProblemReporter.DISCARDING;
        ValueInput in = TagValueInput.create(reporter, playerInventory.player.level().registryAccess(), initialData);
        this.pipePos = BlockPos.of(in.getLongOr("PipePos", 0L));
        this.pipeBe = null;
        this.mode = PipeMode.fromOrdinal(in.getIntOr("Mode", 0));
        this.transferAmount = in.getIntOr("TransferAmount", 1000);
        this.roundRobin = in.getBooleanOr("RoundRobin", false);
        this.upgradeContainer = new SimpleContainer(2);

        String fluidId = in.getStringOr("FilterFluid", "");
        if (!fluidId.isEmpty()) {
            this.filterFluid = BuiltInRegistries.FLUID.get(Identifier.parse(fluidId))
                    .map(net.minecraft.core.Holder::value)
                    .orElse(Fluids.EMPTY);
        } else {
            this.filterFluid = Fluids.EMPTY;
        }

        NonNullList<ItemStack> upgList = NonNullList.withSize(2, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(in.childOrEmpty("Upgrades"), upgList);
        for (int i = 0; i < 2; i++) {
            upgradeContainer.setItem(i, upgList.get(i));
        }

        buildSlots(playerInventory);
    }

    // Server-side Constructor
    public FluidPipeMenu(int containerId, Inventory playerInventory, FluidPipeBlockEntity pipeBe) {
        super(ModMenuTypes.FLUID_PIPE_MENU.get(), containerId);
        this.pipePos = pipeBe.getBlockPos();
        this.pipeBe = pipeBe;
        this.mode = pipeBe.getMode();
        this.transferAmount = pipeBe.getTransferAmount();
        this.filterFluid = pipeBe.getFilterFluid();
        this.roundRobin = pipeBe.isRoundRobin();
        this.upgradeContainer = pipeBe.getUpgradeContainer();

        buildSlots(playerInventory);
    }

    private void buildSlots(Inventory playerInventory) {
        // 2 Dedicated Upgrade Slots at x: 192, y: 84 and y: 104
        this.addSlot(new Slot(this.upgradeContainer, 0, 192, 84) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof PipeUpgradeItem;
            }
        });
        this.addSlot(new Slot(this.upgradeContainer, 1, 192, 104) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof PipeUpgradeItem;
            }
        });

        int invX = 27;
        // Player Inventory (3 rows of 9 at y: 84)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, invX + col * 18, 84 + row * 18));
            }
        }

        // Hotbar (1 row of 9 at y: 142)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, invX + col * 18, 142));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack slotStack = slot.getItem();
        ItemStack copy = slotStack.copy();

        // 0..1: Upgrade slots
        // 2..28: Player inventory
        // 29..37: Hotbar
        if (index >= 0 && index <= 1) {
            if (!this.moveItemStackTo(slotStack, 2, 38, true)) {
                return ItemStack.EMPTY;
            }
        } else if (index >= 2) {
            if (slotStack.getItem() instanceof PipeUpgradeItem) {
                if (!this.moveItemStackTo(slotStack, 0, 2, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                return ItemStack.EMPTY;
            }
        }

        if (slotStack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }

        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.distanceToSqr(pipePos.getX() + 0.5, pipePos.getY() + 0.5, pipePos.getZ() + 0.5) <= 64.0;
    }

    public BlockPos getPipePos() {
        return pipePos;
    }

    public PipeMode getMode() {
        return mode;
    }

    public void setMode(PipeMode mode) {
        this.mode = mode;
        if (pipeBe != null) pipeBe.setMode(mode);
    }

    public int getTransferAmount() {
        return transferAmount;
    }

    public void setTransferAmount(int amount) {
        this.transferAmount = Math.max(100, Math.min(32000, amount));
        if (pipeBe != null) pipeBe.setTransferAmount(this.transferAmount);
    }

    public Fluid getFilterFluid() {
        return filterFluid;
    }

    public void setFilterFluid(Fluid fluid) {
        this.filterFluid = fluid;
        if (pipeBe != null) pipeBe.setFilterFluid(fluid);
    }

    public boolean isRoundRobin() {
        return roundRobin;
    }

    public void setRoundRobin(boolean roundRobin) {
        this.roundRobin = roundRobin;
        if (pipeBe != null) pipeBe.setRoundRobin(roundRobin);
    }

    public SimpleContainer getUpgradeContainer() {
        return upgradeContainer;
    }
}
