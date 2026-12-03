package com.cosmicchew.terminalmod.storage.network;

import com.cosmicchew.terminalmod.block.DriveBayBlock;
import com.cosmicchew.terminalmod.block.ItemPipeBlock;
import com.cosmicchew.terminalmod.block.TerminalBlock;
import com.cosmicchew.terminalmod.block.UniversalCableBlock;
import com.cosmicchew.terminalmod.block.entity.BasicCrusherBlockEntity;
import com.cosmicchew.terminalmod.block.entity.DriveBayBlockEntity;
import com.cosmicchew.terminalmod.block.entity.InductionCrusherBlockEntity;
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
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class StorageNetwork {
    private final TerminalBlockEntity terminal;
    private final List<AttachedStorageBus> buses = new ArrayList<>();
    private final Set<BlockPos> connectedPipes = new HashSet<>();
    private final List<BlockPos> connectedDriveBays = new ArrayList<>();
    private final Map<BlockPos, Long> driveBayLastTicks = new HashMap<>();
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
            connectedDriveBays.clear();
            driveBayLastTicks.clear();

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

                if (nBlock instanceof DriveBayBlock) {
                    visited.add(nPos);
                    connectedDriveBays.add(nPos);
                } else if (isConduitNode(level, nPos, nBlock)) {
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

                    if (nBlock instanceof DriveBayBlock) {
                        visited.add(nPos);
                        if (!connectedDriveBays.contains(nPos)) {
                            connectedDriveBays.add(nPos);
                        }
                    } else if (isConduitNode(level, nPos, nBlock)) {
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
                        if (conduit != null && (!conduit.canConnectItemSide(dir) || !conduit.canIndexSideAsStorage(dir))) {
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

            for (BlockPos p : connectedDriveBays) {
                if (level.isLoaded(p) && level.getBlockEntity(p) instanceof DriveBayBlockEntity bay) {
                    driveBayLastTicks.put(p, bay.getLastChangeTick());
                }
            }

            topologyDirty = false;
            networkDirty = true;
        }
    }

    private boolean isValidInventory(Level level, BlockPos pos, Direction side) {
        if (!level.isLoaded(pos)) return false;
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        if (block instanceof TerminalBlock || block instanceof ItemPipeBlock || block instanceof UniversalCableBlock || block instanceof IItemConduitBlock || block instanceof DriveBayBlock) {
            return false;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof TerminalBlockEntity || be instanceof IItemConduit || be instanceof DriveBayBlockEntity) return false;
        if (level.getCapability(Capabilities.Item.BLOCK, pos, side) != null
                || level.getCapability(Capabilities.Item.BLOCK, pos, null) != null) {
            return true;
        }
        return be instanceof net.minecraft.world.WorldlyContainer || be instanceof Container;
    }

    public synchronized List<DriveBayBlockEntity> getConnectedDriveBays(Level level) {
        if (level == null) return Collections.emptyList();
        List<DriveBayBlockEntity> list = new ArrayList<>();
        Iterator<BlockPos> it = connectedDriveBays.iterator();
        while (it.hasNext()) {
            BlockPos p = it.next();
            if (!level.isLoaded(p)) continue;
            if (level.getBlockEntity(p) instanceof DriveBayBlockEntity bay) {
                list.add(bay);
            } else {
                it.remove();
            }
        }
        list.sort((a, b) -> Integer.compare(b.getPriority(), a.getPriority()));
        return list;
    }

    public synchronized boolean hasConnectedDrives(Level level) {
        if (level == null) return false;
        for (DriveBayBlockEntity bay : getConnectedDriveBays(level)) {
            if (bay.getActiveDriveCount() > 0) return true;
        }
        return false;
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
                IItemConduit c = bus.getConduit(level);
                if (c != null && (!c.canConductItems() || !c.canConnectItemSide(bus.getTargetSide().getOpposite()) || !c.canIndexSideAsStorage(bus.getTargetSide().getOpposite()))) {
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

            for (BlockPos p : connectedDriveBays) {
                if (level.isLoaded(p) && level.getBlockEntity(p) instanceof DriveBayBlockEntity bay) {
                    long prev = driveBayLastTicks.getOrDefault(p, -1L);
                    long cur = bay.getLastChangeTick();
                    if (prev != cur) {
                        driveBayLastTicks.put(p, cur);
                        changed = true;
                    }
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
                IItemConduit c = bus.getConduit(level);
                if (c != null && (!c.canConductItems() || !c.canConnectItemSide(bus.getTargetSide().getOpposite()) || !c.canIndexSideAsStorage(bus.getTargetSide().getOpposite()))) {
                    continue;
                }
                IItemHandler handler = bus.getHandler(level);
                if (handler == null) continue;

                int slots = handler.getSlots();
                for (int s = 0; s < slots; s++) {
                    ItemStack inSlot = handler.getStackInSlot(s);
                    if (!inSlot.isEmpty() && bus.shouldTransfer(inSlot, level)) {
                        ItemStackKey key = new ItemStackKey(inSlot);
                        map.merge(key, (long) inSlot.getCount(), Long::sum);
                    }
                }
            }
        }

        return map;
    }

    public int getAttachedItemCount(Level level, ItemStack prototype) {
        return getAttachedItemCount(level, prototype, true);
    }

    public int getAttachedItemCount(Level level, ItemStack prototype, boolean matchComponents) {
        if (prototype.isEmpty() || level == null) return 0;
        int total = 0;

        synchronized (this) {
            for (AttachedStorageBus bus : buses) {
                IItemConduit c = bus.getConduit(level);
                if (c != null && (!c.canConductItems() || !c.canConnectItemSide(bus.getTargetSide().getOpposite()) || !c.canIndexSideAsStorage(bus.getTargetSide().getOpposite()))) {
                    continue;
                }
                if (!bus.shouldTransfer(prototype, level)) continue;
                IItemHandler handler = bus.getHandler(level);
                if (handler == null) continue;

                int slots = handler.getSlots();
                for (int s = 0; s < slots; s++) {
                    ItemStack inSlot = handler.getStackInSlot(s);
                    if (!inSlot.isEmpty()) {
                        boolean match = matchComponents
                                ? ItemStack.isSameItemSameComponents(inSlot, prototype)
                                : ItemStack.isSameItem(inSlot, prototype);
                        if (match) {
                            total += inSlot.getCount();
                        }
                    }
                }
            }
        }

        return total;
    }

    @SuppressWarnings("deprecation")
    private static Transaction openTransaction(@Nullable TransactionContext tx) {
        if (tx != null) {
            return Transaction.open(tx);
        }
        if (Transaction.getLifecycle() == Transaction.Lifecycle.OPEN) {
            return Transaction.open(Transaction.getCurrentOpenedTransaction());
        }
        return Transaction.open(null);
    }

    public ItemStack insertItemToAttached(Level level, ItemStack stack, boolean simulate) {
        return insertItemToAttached(level, stack, simulate, null);
    }

    public ItemStack insertItemToAttached(Level level, ItemStack stack, boolean simulate, @Nullable TransactionContext tx) {
        if (stack.isEmpty() || level == null) return stack;
        ItemStack remainder = stack.copy();

        synchronized (this) {
            List<AttachedStorageBus> modifiedBuses = simulate ? null : new ArrayList<>();
            try (Transaction nested = openTransaction(tx)) {
                // Pass 1: Try merging into existing matching stacks in attached inventories
                for (AttachedStorageBus bus : buses) {
                    BlockEntity targetBe = level.getBlockEntity(bus.getTargetPos());
                    if (targetBe instanceof BasicCrusherBlockEntity || targetBe instanceof InductionCrusherBlockEntity) {
                        continue; // Crushers only expose output to the network; never accept general storage deposits
                    }
                    IItemConduit c = bus.getConduit(level);
                    if (c != null && (!c.canConductItems() || !c.canConnectItemSide(bus.getTargetSide().getOpposite()) || !c.canIndexSideAsStorage(bus.getTargetSide().getOpposite()))) {
                        continue;
                    }
                    if (!bus.shouldTransfer(remainder, level)) continue;
                    ResourceHandler<ItemResource> handler = bus.getResourceHandler(level);
                    if (handler == null) continue;

                    ItemResource resource = ItemResource.of(remainder);
                    int slots = handler.size();
                    boolean busModified = false;
                    for (int s = 0; s < slots && !remainder.isEmpty(); s++) {
                        ItemResource inSlot = handler.getResource(s);
                        if (!inSlot.isEmpty() && handler.getAmountAsLong(s) > 0L && inSlot.equals(resource)) {
                            int inserted = handler.insert(s, resource, remainder.getCount(), nested);
                            if (inserted > 0) {
                                remainder.shrink(inserted);
                                busModified = true;
                            }
                        }
                    }
                    if (busModified && modifiedBuses != null) {
                        modifiedBuses.add(bus);
                    }
                    if (remainder.isEmpty()) {
                        break;
                    }
                }

                // Pass 2: Try inserting into empty slots in attached inventories
                if (!remainder.isEmpty()) {
                    for (AttachedStorageBus bus : buses) {
                        BlockEntity targetBe = level.getBlockEntity(bus.getTargetPos());
                        if (targetBe instanceof BasicCrusherBlockEntity || targetBe instanceof InductionCrusherBlockEntity) {
                            continue; // Crushers only expose output to the network; never accept general storage deposits
                        }
                        IItemConduit c = bus.getConduit(level);
                        if (c != null && (!c.canConductItems() || !c.canConnectItemSide(bus.getTargetSide().getOpposite()) || !c.canIndexSideAsStorage(bus.getTargetSide().getOpposite()))) {
                            continue;
                        }
                        if (!bus.shouldTransfer(remainder, level)) continue;
                        ResourceHandler<ItemResource> handler = bus.getResourceHandler(level);
                        if (handler == null) continue;

                        ItemResource resource = ItemResource.of(remainder);
                        int slots = handler.size();
                        boolean busModified = false;
                        for (int s = 0; s < slots && !remainder.isEmpty(); s++) {
                            ItemResource inSlot = handler.getResource(s);
                            if (inSlot.isEmpty() || handler.getAmountAsLong(s) <= 0L) {
                                int inserted = handler.insert(s, resource, remainder.getCount(), nested);
                                if (inserted > 0) {
                                    remainder.shrink(inserted);
                                    busModified = true;
                                }
                            }
                        }
                        if (busModified && modifiedBuses != null) {
                            modifiedBuses.add(bus);
                        }
                        if (remainder.isEmpty()) {
                            break;
                        }
                    }
                }

                if (!simulate && remainder.getCount() != stack.getCount()) {
                    nested.commit();
                }
            }

            if (!simulate && remainder.getCount() != stack.getCount()) {
                if (modifiedBuses != null) {
                    for (AttachedStorageBus bus : modifiedBuses) {
                        bus.checkAndUpdateHash(level);
                    }
                }
                markDirty();
            }
        }

        return remainder.isEmpty() ? ItemStack.EMPTY : remainder;
    }

    public ItemStack extractItemFromAttached(Level level, ItemStack prototype, int amount, boolean simulate) {
        return extractItemFromAttached(level, prototype, amount, simulate, true, null);
    }

    public ItemStack extractItemFromAttached(Level level, ItemStack prototype, int amount, boolean simulate, boolean matchComponents) {
        return extractItemFromAttached(level, prototype, amount, simulate, matchComponents, null);
    }

    public ItemStack extractItemFromAttached(Level level, ItemStack prototype, int amount, boolean simulate, boolean matchComponents, @Nullable TransactionContext tx) {
        if (prototype.isEmpty() || amount <= 0 || level == null) return ItemStack.EMPTY;
        int needed = amount;
        ItemStack totalExtracted = ItemStack.EMPTY;

        synchronized (this) {
            List<AttachedStorageBus> modifiedBuses = simulate ? null : new ArrayList<>();
            try (Transaction nested = openTransaction(tx)) {
                for (AttachedStorageBus bus : buses) {
                    IItemConduit c = bus.getConduit(level);
                    if (c != null && (!c.canConductItems() || !c.canConnectItemSide(bus.getTargetSide().getOpposite()) || !c.canIndexSideAsStorage(bus.getTargetSide().getOpposite()))) {
                        continue;
                    }
                    if (!bus.shouldTransfer(prototype, level)) continue;

                    BlockEntity targetBe = level.getBlockEntity(bus.getTargetPos());
                    if (targetBe instanceof BasicCrusherBlockEntity || targetBe instanceof InductionCrusherBlockEntity) {
                        IItemHandler crusherHandler = bus.getHandler(level);
                        if (crusherHandler == null) continue;
                        ItemStack inSlot = crusherHandler.getStackInSlot(0);
                        if (!inSlot.isEmpty()) {
                            boolean match = matchComponents
                                    ? ItemStack.isSameItemSameComponents(inSlot, prototype)
                                    : ItemStack.isSameItem(inSlot, prototype);
                            if (match) {
                                ItemStack extracted = crusherHandler.extractItem(0, needed, simulate);
                                if (!extracted.isEmpty()) {
                                    if (totalExtracted.isEmpty()) {
                                        totalExtracted = extracted.copy();
                                    } else {
                                        totalExtracted.grow(extracted.getCount());
                                    }
                                    needed -= extracted.getCount();
                                    if (modifiedBuses != null) {
                                        modifiedBuses.add(bus);
                                    }
                                    if (needed <= 0) {
                                        break;
                                    }
                                }
                            }
                        }
                        continue;
                    }

                    ResourceHandler<ItemResource> handler = bus.getResourceHandler(level);
                    if (handler == null) continue;

                    int slots = handler.size();
                    boolean busModified = false;
                    for (int s = 0; s < slots && needed > 0; s++) {
                        ItemResource inSlotRes = handler.getResource(s);
                        long inSlotAmt = handler.getAmountAsLong(s);
                        if (!inSlotRes.isEmpty() && inSlotAmt > 0L) {
                            ItemStack inSlotStack = inSlotRes.toStack(1);
                            boolean match = matchComponents
                                    ? ItemStack.isSameItemSameComponents(inSlotStack, prototype)
                                    : ItemStack.isSameItem(inSlotStack, prototype);
                            if (match) {
                                int toExtract = (int) Math.min((long) needed, inSlotAmt);
                                int extracted = handler.extract(s, inSlotRes, toExtract, nested);
                                if (extracted > 0) {
                                    if (totalExtracted.isEmpty()) {
                                        totalExtracted = inSlotRes.toStack(extracted);
                                    } else {
                                        totalExtracted.grow(extracted);
                                    }
                                    needed -= extracted;
                                    busModified = true;
                                }
                            }
                        }
                    }
                    if (busModified && modifiedBuses != null) {
                        modifiedBuses.add(bus);
                    }
                    if (needed <= 0) {
                        break;
                    }
                }

                if (!simulate && !totalExtracted.isEmpty()) {
                    nested.commit();
                }
            }

            if (!simulate && !totalExtracted.isEmpty()) {
                if (modifiedBuses != null) {
                    for (AttachedStorageBus bus : modifiedBuses) {
                        bus.checkAndUpdateHash(level);
                    }
                }
                markDirty();
            }
        }

        return totalExtracted;
    }
}
