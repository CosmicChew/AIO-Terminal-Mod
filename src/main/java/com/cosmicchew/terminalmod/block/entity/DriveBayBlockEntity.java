package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.item.FluidDiskDriveItem;
import com.cosmicchew.terminalmod.item.ItemDiskDriveItem;
import com.cosmicchew.terminalmod.menu.DriveBayMenu;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.core.Direction;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

public class DriveBayBlockEntity extends BlockEntity implements MenuProvider, WorldlyContainer {
    public static final int TOTAL_SLOTS = 16;
    private final NonNullList<ItemStack> items = NonNullList.withSize(TOTAL_SLOTS, ItemStack.EMPTY);
    private int priority = 0;
    private long lastChangeTick = 0;

    public DriveBayBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DRIVE_BAY_BLOCK_ENTITY.get(), pos, state);
    }

    public int getPriority() {
        return priority;
    }

    public void setPriority(int priority) {
        this.priority = Math.max(-99, Math.min(99, priority));
        setChanged();
    }

    public int getActiveDriveCount() {
        int count = 0;
        for (ItemStack s : items) {
            if (!s.isEmpty()) count++;
        }
        return count;
    }

    public List<ItemStack> getDrives() {
        return Collections.unmodifiableList(items);
    }

    public long getLastChangeTick() {
        return lastChangeTick;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (level != null) {
            this.lastChangeTick = level.getGameTime();
        }
    }

    /** Called when an in-place drive's stored FE changes (persists & bumps sync tick without invalidating external capability caches). */
    public void markEnergyChanged() {
        super.setChanged();
        if (level != null) {
            this.lastChangeTick = level.getGameTime();
        }
    }

    private void onDriveSlotStructureChanged() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.invalidateCapabilities(worldPosition);
            for (Direction dir : Direction.values()) {
                BlockPos nPos = worldPosition.relative(dir);
                if (level.isLoaded(nPos) && level.getBlockEntity(nPos) instanceof TerminalBlockEntity tbe) {
                    tbe.invalidateNetworkTopology();
                }
            }
        }
    }

    private final net.neoforged.neoforge.transfer.energy.EnergyHandler energyHandler = new net.neoforged.neoforge.transfer.energy.EnergyHandler() {
        @Override
        public long getAmountAsLong() {
            long total = 0L;
            for (ItemStack stack : items) {
                if (!stack.isEmpty() && stack.getItem() instanceof com.cosmicchew.terminalmod.item.PowerBankDriveItem driveItem) {
                    if (driveItem.getTier().isCreative()) return Long.MAX_VALUE;
                    long stored = com.cosmicchew.terminalmod.item.PowerBankDriveItem.getStoredEnergy(stack);
                    total = (total > Long.MAX_VALUE - stored) ? Long.MAX_VALUE : total + stored;
                }
            }
            return total;
        }

        @Override
        public long getCapacityAsLong() {
            long total = 0L;
            for (ItemStack stack : items) {
                if (!stack.isEmpty() && stack.getItem() instanceof com.cosmicchew.terminalmod.item.PowerBankDriveItem driveItem) {
                    if (driveItem.getTier().isCreative()) return Long.MAX_VALUE;
                    long cap = driveItem.getCapacity();
                    total = (total > Long.MAX_VALUE - cap) ? Long.MAX_VALUE : total + cap;
                }
            }
            return total;
        }

        @Override
        public int insert(int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            if (amount <= 0) return 0;
            int sim = insertEnergyToDrives(amount, true);
            if (sim <= 0) return 0;
            new net.neoforged.neoforge.transfer.transaction.RootCommitJournal(() -> {
                insertEnergyToDrives(sim, false);
            }).updateSnapshots(transaction);
            return sim;
        }

        @Override
        public int extract(int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            if (amount <= 0) return 0;
            int sim = extractEnergyFromDrives(amount, true);
            if (sim <= 0) return 0;
            new net.neoforged.neoforge.transfer.transaction.RootCommitJournal(() -> {
                extractEnergyFromDrives(sim, false);
            }).updateSnapshots(transaction);
            return sim;
        }
    };

    public net.neoforged.neoforge.transfer.energy.EnergyHandler getEnergyHandler(@Nullable Direction side) {
        return this.energyHandler;
    }

    public int insertEnergyToDrives(int amount, boolean simulate) {
        if (amount <= 0) return 0;
        int remaining = amount;
        int inserted = 0;
        for (int i = 0; i < TOTAL_SLOTS && remaining > 0; i++) {
            ItemStack stack = items.get(i);
            if (!stack.isEmpty() && stack.getItem() instanceof com.cosmicchew.terminalmod.item.PowerBankDriveItem driveItem) {
                if (driveItem.getTier().isCreative()) {
                    inserted = amount;
                    remaining = 0;
                    break;
                }
                int added = com.cosmicchew.terminalmod.item.PowerBankDriveItem.receiveEnergy(stack, remaining, simulate);
                if (added > 0) {
                    inserted += added;
                    remaining -= added;
                }
            }
        }
        if (!simulate && inserted > 0) {
            markEnergyChanged();
        }
        return inserted;
    }

    public int extractEnergyFromDrives(int amount, boolean simulate) {
        if (amount <= 0) return 0;
        int remaining = amount;
        int extracted = 0;
        for (int i = 0; i < TOTAL_SLOTS && remaining > 0; i++) {
            ItemStack stack = items.get(i);
            if (!stack.isEmpty() && stack.getItem() instanceof com.cosmicchew.terminalmod.item.PowerBankDriveItem driveItem) {
                if (driveItem.getTier().isCreative()) {
                    extracted = amount;
                    remaining = 0;
                    break;
                }
                int taken = com.cosmicchew.terminalmod.item.PowerBankDriveItem.extractEnergy(stack, remaining, simulate);
                if (taken > 0) {
                    extracted += taken;
                    remaining -= taken;
                }
            }
        }
        if (!simulate && extracted > 0) {
            markEnergyChanged();
        }
        return extracted;
    }

    public void openMenu(Player player) {
        if (player instanceof net.neoforged.neoforge.common.extensions.IPlayerExtension neoforgePlayer) {
            CompoundTag syncTag = new CompoundTag();
            syncTag.putLong("BlockPos", getBlockPos().asLong());
            syncTag.putInt("Priority", priority);
            syncTag.putBoolean("Linked", isLinkedToTerminal(level, worldPosition));
            neoforgePlayer.openMenu(this, buffer -> buffer.writeNbt(syncTag));
        }
    }

    public static boolean isLinkedToTerminal(Level level, BlockPos pos) {
        if (level == null || !level.isLoaded(pos)) return false;
        java.util.Set<BlockPos> visited = new java.util.HashSet<>();
        java.util.Queue<BlockPos> queue = new java.util.ArrayDeque<>();
        visited.add(pos);
        queue.add(pos);
        int maxHops = 128;
        int hops = 0;
        while (!queue.isEmpty() && hops < maxHops) {
            BlockPos cur = queue.poll();
            hops++;
            for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
                BlockPos nPos = cur.relative(dir);
                if (visited.contains(nPos) || !level.isLoaded(nPos)) continue;
                visited.add(nPos);
                var state = level.getBlockState(nPos);
                if (state.getBlock() instanceof com.cosmicchew.terminalmod.block.TerminalBlock) {
                    return true;
                }
                if (com.cosmicchew.terminalmod.storage.network.StorageNetwork.isConduitNode(level, nPos, state.getBlock())) {
                    queue.add(nPos);
                }
            }
        }
        return false;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.aioterminalmod.drive_bay");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new DriveBayMenu(containerId, playerInventory, this);
    }

    // --- WorldlyContainer Implementation (Never expose drives to hoppers/pipes) ---

    private static final int[] NO_SLOTS = new int[0];

    @Override
    public int[] getSlotsForFace(Direction side) {
        return NO_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    // --- Container Implementation ---

    @Override
    public int getContainerSize() {
        return TOTAL_SLOTS;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack s : items) {
            if (!s.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return (slot >= 0 && slot < TOTAL_SLOTS) ? items.get(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack result = ContainerHelper.removeItem(this.items, slot, count);
        if (!result.isEmpty()) onDriveSlotStructureChanged();
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(this.items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot >= 0 && slot < TOTAL_SLOTS) {
            if (level != null && !level.isClientSide() && !stack.isEmpty()) {
                if (stack.getItem() instanceof ItemDiskDriveItem drive && drive.getTier().isCreative()) {
                    ItemDiskDriveItem.ensureStockedCreativeDrive(level.registryAccess(), stack);
                } else if (stack.getItem() instanceof FluidDiskDriveItem fDrive && fDrive.getTier().isCreative()) {
                    FluidDiskDriveItem.ensureStockedCreativeFluidDrive(stack);
                }
            }
            ItemStack prev = this.items.get(slot);
            boolean structureChanged = (prev.isEmpty() != stack.isEmpty()) || (prev.getItem() != stack.getItem());
            this.items.set(slot, stack);
            if (structureChanged) {
                onDriveSlotStructureChanged();
            } else {
                setChanged();
            }
        }
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean stillValid(Player player) {
        if (level != null && !level.isClientSide()) {
            if (!NetworkSecurityHelper.canOpenDriveBay(level, worldPosition, player)) {
                return false;
            }
        }
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        this.items.clear();
        setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return com.cosmicchew.terminalmod.menu.slot.DriveSlot.isDriveItem(stack);
    }

    // --- Persistence ---

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items.clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("Items"), this.items);
        this.priority = input.getIntOr("Priority", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output.child("Items"), this.items);
        output.putInt("Priority", this.priority);
    }
}
