package com.cosmicchew.terminalmod.storage.network;

import com.cosmicchew.terminalmod.block.ItemPipeBlock;
import com.cosmicchew.terminalmod.block.TerminalBlock;
import com.cosmicchew.terminalmod.block.UniversalCableBlock;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.*;

public class StorageNetwork {
    private final TerminalBlockEntity terminal;
    private final List<AttachedStorageBus> buses = new ArrayList<>();
    private final Set<BlockPos> connectedPipes = new HashSet<>();
    private volatile boolean topologyDirty = true;
    private volatile boolean networkDirty = false;

    public StorageNetwork(TerminalBlockEntity terminal) {
        this.terminal = terminal;
    }

    public synchronized void invalidateTopology() {
        this.topologyDirty = true;
        this.networkDirty = true;
    }

    public synchronized void markDirty() {
        this.networkDirty = true;
    }

    public synchronized boolean isDirty() {
        return this.topologyDirty || this.networkDirty;
    }

    public synchronized boolean hasAttachedInventories() {
        return !buses.isEmpty();
    }

    public synchronized List<AttachedStorageBus> getBuses() {
        return Collections.unmodifiableList(new ArrayList<>(buses));
    }

    public synchronized Set<BlockPos> getConnectedPipes() {
        return Collections.unmodifiableSet(new HashSet<>(connectedPipes));
    }

    public static boolean isConduitNode(Level level, BlockPos pos, Block block) {
        if (block instanceof IItemConduitBlock || block instanceof ItemPipeBlock || block instanceof UniversalCableBlock) {
            if (level != null && level.isLoaded(pos)) {
                BlockEntity be = level.getBlockEntity(pos);
                if (be instanceof IItemConduit conduit) {
                    return conduit.canConductItems();
                }
            }
            return true;
        }
        return false;
    }

    public void updateTopology(Level level, BlockPos gridPos) {
        if (!topologyDirty || level == null || level.isClientSide()) return;

        synchronized (this) {
            buses.clear();
            connectedPipes.clear();

            Set<BlockPos> visited = new HashSet<>();
            Set<BlockPos> registeredInventories = new HashSet<>();
            Queue<BlockPos> queue = new ArrayDeque<>();

            visited.add(gridPos);

            // 1. Check direct neighbors around grid
            for (Direction dir : Direction.values()) {
                BlockPos nPos = gridPos.relative(dir);
                if (!level.isLoaded(nPos)) continue;

                BlockState nState = level.getBlockState(nPos);
                Block nBlock = nState.getBlock();

                if (isConduitNode(level, nPos, nBlock)) {
                    visited.add(nPos);
                    connectedPipes.add(nPos);
                    queue.add(nPos);
                } else if (nBlock instanceof TerminalBlock) {
                    // Loop safety: skip other grid blocks
                    visited.add(nPos);
                } else {
                    Direction targetSide = dir.getOpposite();
                    if (isValidInventory(level, nPos, targetSide)) {
                        visited.add(nPos);
                        registeredInventories.add(nPos);
                        buses.add(new AttachedStorageBus(gridPos, nPos, targetSide, null));
                    }
                }
            }

            // 2. Visited-set BFS across connected item conduits (Item Pipes & Universal Cables)
            int maxPipes = 1024;
            int inspected = 0;

            while (!queue.isEmpty() && inspected < maxPipes) {
                BlockPos curPipe = queue.poll();
                inspected++;

                IItemConduit conduit = level.getBlockEntity(curPipe) instanceof IItemConduit c ? c : null;
                if (conduit != null && !conduit.canConductItems()) {
                    continue;
                }

                for (Direction dir : Direction.values()) {
                    BlockPos nPos = curPipe.relative(dir);
                    if (visited.contains(nPos) || !level.isLoaded(nPos)) continue;

                    BlockState nState = level.getBlockState(nPos);
                    Block nBlock = nState.getBlock();

                    if (isConduitNode(level, nPos, nBlock)) {
                        if (conduit != null && !conduit.canConnectItemSide(dir)) {
                            continue;
                        }
                        visited.add(nPos);
                        connectedPipes.add(nPos);
                        queue.add(nPos);
                    } else if (nBlock instanceof TerminalBlock) {
                        // Loop safety: skip self and other grid blocks
                        visited.add(nPos);
                    } else {
                        if (conduit != null && !conduit.canConnectItemSide(dir)) {
                            continue;
                        }
                        Direction targetSide = dir.getOpposite();
                        if (isValidInventory(level, nPos, targetSide)) {
                            visited.add(nPos);
                            if (registeredInventories.add(nPos)) {
                                buses.add(new AttachedStorageBus(curPipe, nPos, targetSide, conduit));
                            }
                        }
                    }
                }
            }

            // Calculate initial signature hashes
            for (AttachedStorageBus bus : buses) {
                bus.checkAndUpdateHash(level);
            }

            topologyDirty = false;
            networkDirty = true;
        }
    }

    private boolean isValidInventory(Level level, BlockPos pos, Direction side) {
        if (!level.isLoaded(pos)) return false;
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        if (block instanceof TerminalBlock || block instanceof ItemPipeBlock || block instanceof UniversalCableBlock || block instanceof IItemConduitBlock) {
            return false;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof TerminalBlockEntity || be instanceof IItemConduit) return false;
        if (level.getCapability(Capabilities.Item.BLOCK, pos, side) != null) return true;
        return be instanceof Container;
    }

    public boolean checkAndSyncIfChanged(Level level) {
        if (level == null || level.isClientSide()) return false;

        if (topologyDirty) {
            updateTopology(level, terminal.getBlockPos());
            return true;
        }

        boolean changed = false;

        synchronized (this) {
            Iterator<AttachedStorageBus> it = buses.iterator();
            while (it.hasNext()) {
                AttachedStorageBus bus = it.next();
                if (!level.isLoaded(bus.getTargetPos())) {
                    it.remove();
                    changed = true;
                    continue;
                }
                IItemHandler handler = bus.getHandler(level);
                if (handler == null) {
                    it.remove();
                    changed = true;
                    continue;
                }
                if (bus.checkAndUpdateHash(level)) {
                    changed = true;
                }
            }

            if (networkDirty) {
                networkDirty = false;
                changed = true;
            }
        }

        return changed;
    }

    public Map<ItemStackKey, Long> getAllAttachedItems(Level level) {
        Map<ItemStackKey, Long> map = new LinkedHashMap<>();
        if (level == null) return map;

        synchronized (this) {
            for (AttachedStorageBus bus : buses) {
                IItemHandler handler = bus.getHandler(level);
                if (handler == null) continue;

                int slots = handler.getSlots();
                for (int s = 0; s < slots; s++) {
                    ItemStack inSlot = handler.getStackInSlot(s);
                    if (!inSlot.isEmpty() && bus.shouldTransfer(inSlot)) {
                        ItemStackKey key = new ItemStackKey(inSlot);
                        map.merge(key, (long) inSlot.getCount(), Long::sum);
                    }
                }
            }
        }

        return map;
    }

    public int getAttachedItemCount(Level level, ItemStack prototype) {
        if (prototype.isEmpty() || level == null) return 0;
        int total = 0;

        synchronized (this) {
            for (AttachedStorageBus bus : buses) {
                if (!bus.shouldTransfer(prototype)) continue;
                IItemHandler handler = bus.getHandler(level);
                if (handler == null) continue;

                int slots = handler.getSlots();
                for (int s = 0; s < slots; s++) {
                    ItemStack inSlot = handler.getStackInSlot(s);
                    if (!inSlot.isEmpty() && ItemStack.isSameItemSameComponents(inSlot, prototype)) {
                        total += inSlot.getCount();
                    }
                }
            }
        }

        return total;
    }

    public ItemStack insertItemToAttached(Level level, ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || level == null) return stack;
        ItemStack remainder = stack.copy();

        synchronized (this) {
            // Pass 1: Try merging into existing matching stacks in attached inventories
            for (AttachedStorageBus bus : buses) {
                if (!bus.shouldTransfer(remainder)) continue;
                IItemHandler handler = bus.getHandler(level);
                if (handler == null) continue;

                int slots = handler.getSlots();
                for (int s = 0; s < slots; s++) {
                    ItemStack inSlot = handler.getStackInSlot(s);
                    if (!inSlot.isEmpty() && ItemStack.isSameItemSameComponents(inSlot, remainder)) {
                        remainder = handler.insertItem(s, remainder, simulate);
                        if (remainder.isEmpty()) {
                            if (!simulate) {
                                bus.checkAndUpdateHash(level);
                                markDirty();
                            }
                            return ItemStack.EMPTY;
                        }
                    }
                }
            }

            // Pass 2: Try inserting into empty slots in attached inventories
            for (AttachedStorageBus bus : buses) {
                if (!bus.shouldTransfer(remainder)) continue;
                IItemHandler handler = bus.getHandler(level);
                if (handler == null) continue;

                int slots = handler.getSlots();
                for (int s = 0; s < slots; s++) {
                    ItemStack inSlot = handler.getStackInSlot(s);
                    if (inSlot.isEmpty()) {
                        remainder = handler.insertItem(s, remainder, simulate);
                        if (remainder.isEmpty()) {
                            if (!simulate) {
                                bus.checkAndUpdateHash(level);
                                markDirty();
                            }
                            return ItemStack.EMPTY;
                        }
                    }
                }
            }

            if (!simulate && remainder.getCount() != stack.getCount()) {
                markDirty();
            }
        }

        return remainder;
    }

    public ItemStack extractItemFromAttached(Level level, ItemStack prototype, int amount, boolean simulate) {
        if (prototype.isEmpty() || amount <= 0 || level == null) return ItemStack.EMPTY;
        int needed = amount;
        ItemStack totalExtracted = ItemStack.EMPTY;

        synchronized (this) {
            for (AttachedStorageBus bus : buses) {
                if (!bus.shouldTransfer(prototype)) continue;
                IItemHandler handler = bus.getHandler(level);
                if (handler == null) continue;

                int slots = handler.getSlots();
                for (int s = 0; s < slots; s++) {
                    ItemStack inSlot = handler.getStackInSlot(s);
                    if (!inSlot.isEmpty() && ItemStack.isSameItemSameComponents(inSlot, prototype)) {
                        ItemStack extracted = handler.extractItem(s, needed, simulate);
                        if (!extracted.isEmpty()) {
                            if (totalExtracted.isEmpty()) {
                                totalExtracted = extracted.copy();
                            } else {
                                totalExtracted.grow(extracted.getCount());
                            }
                            needed -= extracted.getCount();
                            if (!simulate) {
                                bus.checkAndUpdateHash(level);
                                markDirty();
                            }
                            if (needed <= 0) {
                                return totalExtracted;
                            }
                        }
                    }
                }
            }
        }

        return totalExtracted;
    }
}
