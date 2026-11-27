package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.block.entity.ItemPipeBlockEntity;
import com.cosmicchew.terminalmod.block.entity.PipeMode;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.item.PipeUpgradeItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;

public class ItemPipeMenu extends AbstractContainerMenu {
    private final BlockPos pipePos;
    private final ItemPipeBlockEntity pipeBe;
    private final SimpleContainer filterContainer;
    private final SimpleContainer upgradeContainer;
    private PipeMode mode;
    private boolean blacklist;
    private boolean matchNbt;
    private boolean matchTag;
    private boolean roundRobin;
    private int transferAmount;

    // Client-side Constructor
    public ItemPipeMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        super(ModMenuTypes.ITEM_PIPE_MENU.get(), containerId);
        ProblemReporter reporter = ProblemReporter.DISCARDING;
        ValueInput in = TagValueInput.create(reporter, playerInventory.player.level().registryAccess(), initialData);
        this.pipePos = BlockPos.of(in.getLongOr("PipePos", 0L));
        this.pipeBe = null;
        this.mode = PipeMode.fromOrdinal(in.getIntOr("Mode", PipeMode.PASSIVE.ordinal()));
        this.blacklist = in.getBooleanOr("Blacklist", false);
        this.matchNbt = in.getBooleanOr("MatchNbt", false);
        this.matchTag = in.getBooleanOr("MatchTag", false);
        this.roundRobin = in.getBooleanOr("RoundRobin", false);
        this.transferAmount = Math.max(1, Math.min(64, in.getIntOr("TransferAmount", 4)));
        this.filterContainer = new SimpleContainer(9);
        this.upgradeContainer = new SimpleContainer(2);

        NonNullList<ItemStack> list = NonNullList.withSize(9, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(in.childOrEmpty("Filters"), list);
        for (int i = 0; i < 9; i++) {
            filterContainer.setItem(i, list.get(i));
        }

        NonNullList<ItemStack> upgList = NonNullList.withSize(2, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(in.childOrEmpty("Upgrades"), upgList);
        for (int i = 0; i < 2; i++) {
            upgradeContainer.setItem(i, upgList.get(i));
        }

        buildSlots(playerInventory);
    }

    // Server-side Constructor
    public ItemPipeMenu(int containerId, Inventory playerInventory, ItemPipeBlockEntity pipeBe) {
        super(ModMenuTypes.ITEM_PIPE_MENU.get(), containerId);
        this.pipePos = pipeBe.getBlockPos();
        this.pipeBe = pipeBe;
        this.mode = pipeBe.getMode();
        this.blacklist = pipeBe.isBlacklist();
        this.matchNbt = pipeBe.isMatchNbt();
        this.matchTag = pipeBe.isMatchTag();
        this.roundRobin = pipeBe.isRoundRobin();
        this.transferAmount = pipeBe.getTransferAmount();
        this.filterContainer = pipeBe.getFilterContainer();
        this.upgradeContainer = pipeBe.getUpgradeContainer();

        buildSlots(playerInventory);
    }

    private void buildSlots(Inventory playerInventory) {
        // 9 Filter Ghost Slots (Row of 9: 8 + i * 18, y: 52)
        for (int i = 0; i < 9; i++) {
            this.addSlot(new Slot(this.filterContainer, i, 8 + i * 18, 52) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return true;
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
        }

        // 2 Dedicated Upgrade Slots (x: 134, 152 at y: 72)
        this.addSlot(new Slot(this.upgradeContainer, 0, 134, 72) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof PipeUpgradeItem;
            }
        });
        this.addSlot(new Slot(this.upgradeContainer, 1, 152, 72) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof PipeUpgradeItem;
            }
        });

        // Player Inventory (3 rows of 9 at y: 114)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 114 + row * 18));
            }
        }

        // Hotbar (1 row of 9 at y: 172)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 172));
        }
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput clickType, Player player) {
        if (slotId >= 0 && slotId < 9) {
            ItemStack cursorStack = getCarried();
            if (!cursorStack.isEmpty()) {
                filterContainer.setItem(slotId, cursorStack.copyWithCount(1));
            } else {
                filterContainer.setItem(slotId, ItemStack.EMPTY);
            }
            if (pipeBe != null) {
                pipeBe.setChanged();
            }
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }

        ItemStack slotStack = slot.getItem();
        ItemStack copy = slotStack.copy();

        // 0..8: Filter ghost slots (not shift-clickable out)
        // 9..10: Upgrade slots
        // 11..37: Main player inventory
        // 38..46: Hotbar
        if (index >= 9 && index <= 10) {
            // Shift-clicking an upgrade card moves it into player inventory
            if (!this.moveItemStackTo(slotStack, 11, 47, true)) {
                return ItemStack.EMPTY;
            }
        } else if (index >= 11) {
            // Shift-clicking from player inventory
            if (slotStack.getItem() instanceof PipeUpgradeItem) {
                if (!this.moveItemStackTo(slotStack, 9, 11, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                // If not an upgrade, try setting a ghost filter slot
                for (int i = 0; i < 9; i++) {
                    if (filterContainer.getItem(i).isEmpty()) {
                        filterContainer.setItem(i, slotStack.copyWithCount(1));
                        if (pipeBe != null) pipeBe.setChanged();
                        return ItemStack.EMPTY;
                    }
                }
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

    public boolean isBlacklist() {
        return blacklist;
    }

    public void setBlacklist(boolean blacklist) {
        this.blacklist = blacklist;
        if (pipeBe != null) pipeBe.setBlacklist(blacklist);
    }

    public boolean isMatchNbt() {
        return matchNbt;
    }

    public void setMatchNbt(boolean matchNbt) {
        this.matchNbt = matchNbt;
        if (pipeBe != null) pipeBe.setMatchNbt(matchNbt);
    }

    public boolean isMatchTag() {
        return matchTag;
    }

    public void setMatchTag(boolean matchTag) {
        this.matchTag = matchTag;
        if (pipeBe != null) pipeBe.setMatchTag(matchTag);
    }

    public boolean isRoundRobin() {
        return roundRobin;
    }

    public void setRoundRobin(boolean roundRobin) {
        this.roundRobin = roundRobin;
        if (pipeBe != null) pipeBe.setRoundRobin(roundRobin);
    }

    public int getTransferAmount() {
        return transferAmount;
    }

    public void setTransferAmount(int transferAmount) {
        this.transferAmount = Math.max(1, Math.min(64, transferAmount));
        if (pipeBe != null) pipeBe.setTransferAmount(this.transferAmount);
    }

    public SimpleContainer getFilterContainer() {
        return filterContainer;
    }

    public SimpleContainer getUpgradeContainer() {
        return upgradeContainer;
    }
}
