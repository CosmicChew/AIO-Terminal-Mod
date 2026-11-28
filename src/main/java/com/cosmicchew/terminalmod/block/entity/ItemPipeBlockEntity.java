package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.CableSideMode;
import com.cosmicchew.terminalmod.block.ItemPipeBlock;
import com.cosmicchew.terminalmod.block.TerminalBlock;
import com.cosmicchew.terminalmod.block.UniversalCableBlock;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.menu.ItemPipeMenu;
import com.cosmicchew.terminalmod.storage.network.IItemConduit;
import com.cosmicchew.terminalmod.storage.network.IItemConduitBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import org.jetbrains.annotations.Nullable;

import java.util.*;

public class ItemPipeBlockEntity extends BlockEntity implements MenuProvider, IItemConduit {
    public static final int BUFFER_CAPACITY = 64;

    public record AttachedItemEndpoint(BlockPos pipePos, BlockPos handlerPos, Direction handlerSide) {
        @Nullable
        public IItemHandler getHandler(Level level) {
            return ItemPipeBlockEntity.getAdjacentHandlerAt(level, handlerPos, handlerSide);
        }
    }

    private PipeMode mode = PipeMode.PASSIVE;
    private boolean blacklist = false;
    private boolean matchNbt = false;
    private boolean matchTag = false;
    private boolean roundRobin = false;
    private int roundRobinIndex = 0;
    private int transferAmount = 4;
    private boolean topologyDirty = true;
    private List<AttachedItemEndpoint> cachedEndpoints = new ArrayList<>();
    private Set<BlockPos> connectedPipes = new HashSet<>();

    private final SimpleContainer filterContainer = new SimpleContainer(9) {
        @Override
        public void setChanged() {
            super.setChanged();
            ItemPipeBlockEntity.this.setChanged();
        }
    };

    private final SimpleContainer upgradeContainer = new SimpleContainer(2) {
        @Override
        public void setChanged() {
            super.setChanged();
            ItemPipeBlockEntity.this.setChanged();
        }
    };

    private final ItemStacksResourceHandler buffer = new ItemStacksResourceHandler(1) {
        @Override
        protected void onContentsChanged(int index, ItemStack previousContents) {
            setChanged();
        }
    };

    private final CableSideMode[] sideModes = new CableSideMode[6];

    public ItemPipeBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.ITEM_PIPE_BLOCK_ENTITY.get(), pos, blockState);
        for (int i = 0; i < 6; i++) {
            sideModes[i] = CableSideMode.NORMAL;
        }
    }

    public CableSideMode getSideMode(Direction direction) {
        return sideModes[direction.get3DDataValue()];
    }

    public void setSideMode(Direction direction, CableSideMode mode) {
        sideModes[direction.get3DDataValue()] = mode;
        invalidateTopology();
        setChanged();
        if (level != null && !level.isClientSide()) {
            ItemPipeBlock.notifyConnectedTerminals(level, worldPosition);
        }
    }

    public CableSideMode cycleSideMode(Direction side) {
        CableSideMode current = sideModes[side.get3DDataValue()];
        CableSideMode next = switch (current) {
            case NORMAL -> CableSideMode.EXTRACT;
            case EXTRACT -> CableSideMode.INSERT;
            case INSERT -> CableSideMode.DISABLED;
            case DISABLED -> CableSideMode.NORMAL;
        };
        sideModes[side.get3DDataValue()] = next;
        invalidateTopology();
        setChanged();

        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            boolean shouldConnect = (next != CableSideMode.DISABLED) && ItemPipeBlock.canConnectTo(level, worldPosition, side);
            BlockState newState = state.setValue(ItemPipeBlock.getPropertyForDirection(side), shouldConnect);
            level.setBlock(worldPosition, newState, 3);
            level.sendBlockUpdated(worldPosition, state, newState, 3);

            BlockPos neighborPos = worldPosition.relative(side);
            level.updateNeighborsAt(worldPosition, state.getBlock());
            level.updateNeighborsAt(neighborPos, level.getBlockState(neighborPos).getBlock());
            ItemPipeBlock.notifyConnectedTerminals(level, worldPosition);
        }
        return next;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (level != null && !level.isClientSide()) {
            ItemPipeBlock.notifyConnectedTerminals(level, worldPosition);
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Nullable
    public TerminalBlockEntity getConnectedTerminal(Level level) {
        if (level == null) return null;
        return findConnectedTerminal(level, worldPosition);
    }

    public void invalidateTopology() {
        this.topologyDirty = true;
    }

    public void setCachedNetwork(Set<BlockPos> pipes, List<AttachedItemEndpoint> endpoints) {
        this.connectedPipes = pipes;
        this.cachedEndpoints = endpoints;
        this.topologyDirty = false;
    }

    public ResourceHandler<ItemResource> getItemResourceHandler(@Nullable Direction side) {
        return this.buffer;
    }

    public PipeMode getMode() {
        return mode;
    }

    public void setMode(PipeMode mode) {
        this.mode = mode;
        invalidateTopology();
        setChanged();
        if (level != null && !level.isClientSide()) {
            ItemPipeBlock.notifyConnectedTerminals(level, worldPosition);
        }
    }

    public boolean isBlacklist() {
        return blacklist;
    }

    public void setBlacklist(boolean blacklist) {
        this.blacklist = blacklist;
        invalidateTopology();
        setChanged();
    }

    public int getTransferAmount() {
        return transferAmount;
    }

    public void setTransferAmount(int transferAmount) {
        this.transferAmount = Math.max(1, Math.min(64, transferAmount));
        invalidateTopology();
        setChanged();
    }

    public SimpleContainer getFilterContainer() {
        return filterContainer;
    }

    public SimpleContainer getUpgradeContainer() {
        return upgradeContainer;
    }

    public int getSpeedUpgradeCount() {
        int count = 0;
        for (int i = 0; i < upgradeContainer.getContainerSize(); i++) {
            ItemStack stack = upgradeContainer.getItem(i);
            if (stack.getItem() instanceof com.cosmicchew.terminalmod.item.PipeUpgradeItem upg && upg.getType() == com.cosmicchew.terminalmod.item.PipeUpgradeItem.Type.SPEED) {
                count += stack.getCount();
            }
        }
        return count;
    }

    public int getStackUpgradeCount() {
        int count = 0;
        for (int i = 0; i < upgradeContainer.getContainerSize(); i++) {
            ItemStack stack = upgradeContainer.getItem(i);
            if (stack.getItem() instanceof com.cosmicchew.terminalmod.item.PipeUpgradeItem upg && upg.getType() == com.cosmicchew.terminalmod.item.PipeUpgradeItem.Type.STACK) {
                count += stack.getCount();
            }
        }
        return count;
    }

    public boolean isMatchNbt() {
        return matchNbt;
    }

    public void setMatchNbt(boolean matchNbt) {
        this.matchNbt = matchNbt;
        setChanged();
    }

    public boolean isMatchTag() {
        return matchTag;
    }

    public void setMatchTag(boolean matchTag) {
        this.matchTag = matchTag;
        setChanged();
    }

    public boolean isRoundRobin() {
        return roundRobin;
    }

    public void setRoundRobin(boolean roundRobin) {
        this.roundRobin = roundRobin;
        setChanged();
    }

    public boolean hasFilter() {
        for (int i = 0; i < filterContainer.getContainerSize(); i++) {
            if (!filterContainer.getItem(i).isEmpty()) return true;
        }
        return false;
    }

    public boolean matchesFilter(ItemStack stack) {
        if (stack.isEmpty()) return false;
        for (int i = 0; i < filterContainer.getContainerSize(); i++) {
            ItemStack f = filterContainer.getItem(i);
            if (f.isEmpty()) continue;

            if (this.matchTag && f.typeHolder().tags().anyMatch(stack::is)) {
                return true;
            }

            if (this.matchNbt) {
                if (ItemStack.isSameItemSameComponents(f, stack)) return true;
            } else {
                if (ItemStack.isSameItem(f, stack)) return true;
            }
        }
        return false;
    }

    @Override
    public boolean canConductItems() {
        return true;
    }

    @Override
    public boolean canConnectItemSide(Direction side) {
        return getSideMode(side) != CableSideMode.DISABLED;
    }

    @Override
    public boolean canIndexSideAsStorage(Direction side) {
        if (getSideMode(side) != CableSideMode.NORMAL) return false;
        return this.mode == PipeMode.PASSIVE;
    }

    @Override
    public boolean shouldTransferItem(ItemStack stack) {
        return shouldTransfer(stack);
    }

    public boolean shouldTransfer(ItemStack stack) {
        if (stack.isEmpty()) return false;
        boolean matches = matchesFilter(stack);
        if (blacklist) {
            return !matches;
        } else {
            return !hasFilter() || matches;
        }
    }

    public void openMenu(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            CompoundTag syncTag = createFullSyncTag(serverPlayer.level().registryAccess());
            serverPlayer.openMenu(this, buffer -> buffer.writeNbt(syncTag));
        }
    }

    public CompoundTag createFullSyncTag(HolderLookup.Provider registries) {
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        saveAdditional(out);
        CompoundTag tag = out.buildResult();
        tag.putLong("PipePos", getBlockPos().asLong());
        tag.putBoolean("MatchNbt", matchNbt);
        tag.putBoolean("MatchTag", matchTag);
        tag.putBoolean("RoundRobin", roundRobin);
        for (Direction dir : Direction.values()) {
            tag.putInt("Mode_" + dir.getName(), sideModes[dir.get3DDataValue()].ordinal());
        }
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return createFullSyncTag(registries);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.mode = PipeMode.fromOrdinal(input.getIntOr("Mode", PipeMode.PASSIVE.ordinal()));
        this.blacklist = input.getBooleanOr("Blacklist", false);
        this.matchNbt = input.getBooleanOr("MatchNbt", false);
        this.matchTag = input.getBooleanOr("MatchTag", false);
        this.roundRobin = input.getBooleanOr("RoundRobin", false);
        this.roundRobinIndex = input.getIntOr("RoundRobinIndex", 0);
        this.transferAmount = Math.max(1, Math.min(64, input.getIntOr("TransferAmount", 4)));
        for (Direction dir : Direction.values()) {
            this.sideModes[dir.get3DDataValue()] = CableSideMode.fromOrdinal(input.getIntOr("Mode_" + dir.getName(), CableSideMode.NORMAL.ordinal()));
        }

        NonNullList<ItemStack> list = NonNullList.withSize(9, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("Filters"), list);
        for (int i = 0; i < 9; i++) filterContainer.setItem(i, list.get(i));

        NonNullList<ItemStack> upgList = NonNullList.withSize(2, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("Upgrades"), upgList);
        for (int i = 0; i < 2; i++) upgradeContainer.setItem(i, upgList.get(i));

        this.topologyDirty = true;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("Mode", mode.ordinal());
        output.putBoolean("Blacklist", blacklist);
        output.putBoolean("MatchNbt", matchNbt);
        output.putBoolean("MatchTag", matchTag);
        output.putBoolean("RoundRobin", roundRobin);
        output.putInt("RoundRobinIndex", roundRobinIndex);
        output.putInt("TransferAmount", transferAmount);
        for (Direction dir : Direction.values()) {
            output.putInt("Mode_" + dir.getName(), sideModes[dir.get3DDataValue()].ordinal());
        }

        NonNullList<ItemStack> list = NonNullList.withSize(9, ItemStack.EMPTY);
        for (int i = 0; i < 9; i++) list.set(i, filterContainer.getItem(i));
        ContainerHelper.saveAllItems(output.child("Filters"), list);

        NonNullList<ItemStack> upgList = NonNullList.withSize(2, ItemStack.EMPTY);
        for (int i = 0; i < 2; i++) upgList.set(i, upgradeContainer.getItem(i));
        ContainerHelper.saveAllItems(output.child("Upgrades"), upgList);
    }

    public ItemStack createItemWithData(Block block) {
        ItemStack stack = new ItemStack(block);
        if (level != null) {
            net.minecraft.util.ProblemReporter reporter = net.minecraft.util.ProblemReporter.DISCARDING;
            net.minecraft.world.level.storage.TagValueOutput out =
                    net.minecraft.world.level.storage.TagValueOutput.createWithContext(reporter, level.registryAccess());
            this.saveAdditional(out);
            CompoundTag tag = out.buildResult();
            stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                    net.minecraft.world.item.component.CustomData.of(tag));
        }
        return stack;
    }

    public void loadFromItem(ItemStack stack) {
        if (stack.isEmpty() || level == null) return;
        net.minecraft.world.item.component.CustomData customData =
                stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        if (!tag.isEmpty()) {
            net.minecraft.util.ProblemReporter reporter = net.minecraft.util.ProblemReporter.DISCARDING;
            net.minecraft.world.level.storage.ValueInput in =
                    net.minecraft.world.level.storage.TagValueInput.create(reporter, level.registryAccess(), tag);
            this.loadAdditional(in);
            this.topologyDirty = true;
            setChanged();
        }
    }

    // BFS Search across contiguous ItemPipeBlock nodes to find TerminalBlockEntity
    @Nullable
    public static TerminalBlockEntity findConnectedTerminal(Level level, BlockPos startPos) {
        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        queue.add(startPos);
        visited.add(startPos);

        int maxSearch = 128;
        int checked = 0;

        while (!queue.isEmpty() && checked < maxSearch) {
            BlockPos current = queue.poll();
            checked++;

            for (Direction dir : Direction.values()) {
                BlockPos neighborPos = current.relative(dir);
                if (visited.contains(neighborPos) || !level.isLoaded(neighborPos)) continue;

                BlockState neighborState = level.getBlockState(neighborPos);
                Block block = neighborState.getBlock();
                if (block instanceof TerminalBlock) {
                    if (level.getBlockEntity(neighborPos) instanceof TerminalBlockEntity terminalBe) {
                        return terminalBe;
                    }
                } else if (block instanceof ItemPipeBlock || block instanceof UniversalCableBlock || block instanceof IItemConduitBlock) {
                    visited.add(neighborPos);
                    queue.add(neighborPos);
                }
            }
        }
        return null;
    }

    @Nullable
    public static IItemHandler getAdjacentHandlerAt(Level level, BlockPos pos, Direction side) {
        if (level == null || !level.isLoaded(pos)) return null;
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        if (block instanceof ItemPipeBlock || block instanceof UniversalCableBlock || block instanceof IItemConduitBlock) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof IItemConduit || be instanceof DriveBayBlockEntity) return null;

        ResourceHandler<ItemResource> resHandler = level.getCapability(Capabilities.Item.BLOCK, pos, side);
        if (resHandler != null) {
            return IItemHandler.of(resHandler);
        }
        if (be instanceof Container container) {
            return new InvWrapper(container);
        }
        return null;
    }

    @Nullable
    public static IItemHandler getAdjacentHandler(Level level, BlockPos pos, Direction dir) {
        return getAdjacentHandlerAt(level, pos.relative(dir), dir.getOpposite());
    }

    public void updateTopology(Level level) {
        if (level == null || level.isClientSide()) return;

        Set<BlockPos> visitedPipes = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        List<AttachedItemEndpoint> discoveredEndpoints = new ArrayList<>();
        Set<Long> recordedEndpoints = new HashSet<>();

        queue.add(worldPosition);
        visitedPipes.add(worldPosition);

        int maxNodes = 512;
        while (!queue.isEmpty() && visitedPipes.size() < maxNodes) {
            BlockPos currentPipe = queue.poll();

            for (Direction dir : Direction.values()) {
                if (currentPipe.equals(this.worldPosition) && getSideMode(dir) == CableSideMode.DISABLED) {
                    continue;
                }
                BlockPos neighborPos = currentPipe.relative(dir);
                if (!level.isLoaded(neighborPos)) continue;

                BlockState neighborState = level.getBlockState(neighborPos);
                Block neighborBlock = neighborState.getBlock();

                // 1. Is neighbor another contiguous item pipe or universal cable?
                if (neighborBlock instanceof ItemPipeBlock) {
                    BlockEntity neighborBe = level.getBlockEntity(neighborPos);
                    if (neighborBe instanceof ItemPipeBlockEntity nPipe && nPipe.getSideMode(dir.getOpposite()) == CableSideMode.DISABLED) {
                        continue;
                    }
                    if (visitedPipes.add(neighborPos)) {
                        queue.add(neighborPos);
                    }
                    continue;
                } else if (neighborBlock instanceof UniversalCableBlock) {
                    BlockEntity neighborBe = level.getBlockEntity(neighborPos);
                    if (neighborBe instanceof UniversalCableBlockEntity uce && uce.isItemChannelEnabled() && uce.getSideMode(dir.getOpposite()) != CableSideMode.DISABLED) {
                        if (visitedPipes.add(neighborPos)) {
                            queue.add(neighborPos);
                        }
                    }
                    continue;
                }

                // 2. Neighbor is not a conduit - check if it has an item handler
                Direction handlerSide = dir.getOpposite();
                long endpointKey = neighborPos.asLong() ^ ((long) handlerSide.get3DDataValue() << 32);
                if (!recordedEndpoints.add(endpointKey)) {
                    continue;
                }

                // Do not route into unattached terminals
                if (neighborBlock instanceof TerminalBlock) {
                    continue;
                }

                IItemHandler handler = getAdjacentHandlerAt(level, neighborPos, handlerSide);
                if (handler != null) {
                    discoveredEndpoints.add(new AttachedItemEndpoint(currentPipe, neighborPos, handlerSide));
                }
            }
        }

        // Share discovered network across all contiguous ItemPipeBlockEntity nodes
        for (BlockPos p : visitedPipes) {
            BlockEntity be = level.getBlockEntity(p);
            if (be instanceof ItemPipeBlockEntity pipeBe) {
                pipeBe.setCachedNetwork(visitedPipes, discoveredEndpoints);
            }
        }
    }

    public void serverTick(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide()) return;
        int baseInterval = Math.max(1, com.cosmicchew.terminalmod.config.ServerConfig.getCableTickInterval());
        int speedUpgrades = getSpeedUpgradeCount();
        int interval = Math.max(1, baseInterval / (1 + speedUpgrades * 2));
        if (level.getGameTime() % interval != 0) return;

        if (this.topologyDirty) {
            updateTopology(level);
        }

        boolean hasExtractSide = false;
        boolean hasRequestSide = false;
        for (int i = 0; i < 6; i++) {
            if (sideModes[i] == CableSideMode.EXTRACT) hasExtractSide = true;
            if (sideModes[i] == CableSideMode.INSERT) hasRequestSide = true;
        }

        if (mode == PipeMode.PASSIVE && !hasExtractSide && !hasRequestSide) {
            return;
        }
        if (mode == PipeMode.EXTRACT || hasExtractSide) {
            tickExtract(level);
        }
        if (mode == PipeMode.REQUEST || hasRequestSide) {
            tickRequest(level);
        }
    }

    private void tickExtract(Level level) {
        // 1. Find local adjacent sources (connected directly to THIS pipe)
        List<AttachedItemEndpoint> localSources = new ArrayList<>();
        for (AttachedItemEndpoint ep : this.cachedEndpoints) {
            if (ep.pipePos().equals(this.worldPosition)) {
                Direction dir = ep.handlerSide().getOpposite();
                if (getSideMode(dir) == CableSideMode.EXTRACT || (this.mode == PipeMode.EXTRACT && getSideMode(dir) != CableSideMode.DISABLED)) {
                    localSources.add(ep);
                }
            }
        }
        if (localSources.isEmpty()) return;

        TerminalBlockEntity terminal = getConnectedTerminal(level);

        // Security check: if connected to a Terminal, respect automation permissions
        if (terminal != null && !terminal.isExternalAutomationAllowed()) {
            return;
        }

        int stackUpgrades = getStackUpgradeCount();
        int bonusPerCard = com.cosmicchew.terminalmod.config.ServerConfig.getItemPipeStackUpgradeBonus();
        int effectiveTransfer = Math.min(64, this.transferAmount + stackUpgrades * bonusPerCard);

        for (AttachedItemEndpoint srcEp : localSources) {
            IItemHandler srcHandler = srcEp.getHandler(level);
            if (srcHandler == null) continue;

            for (int slot = 0; slot < srcHandler.getSlots(); slot++) {
                ItemStack stackInSlot = srcHandler.getStackInSlot(slot);
                if (stackInSlot.isEmpty() || !shouldTransfer(stackInSlot)) continue;

                int toPull = Math.min(effectiveTransfer, stackInSlot.getCount());
                if (toPull <= 0) continue;

                // Simulate extract from source
                ItemStack simExtracted = srcHandler.extractItem(slot, toPull, true);
                if (simExtracted.isEmpty()) continue;

                // Priority 1: If connected to a Terminal network, insert into the Terminal (drives & bays)
                if (terminal != null) {
                    int accepted = terminal.insertItemToDrives(simExtracted, true);
                    if (accepted > 0) {
                        ItemStack realExtracted = srcHandler.extractItem(slot, accepted, false);
                        if (!realExtracted.isEmpty()) {
                            ItemStack realRemainder = terminal.insertItemToDrivesAndReturnRemainder(realExtracted);
                            // Anti-voiding refund if any
                            if (!realRemainder.isEmpty()) {
                                for (int s = 0; s < srcHandler.getSlots(); s++) {
                                    realRemainder = srcHandler.insertItem(s, realRemainder, false);
                                    if (realRemainder.isEmpty()) break;
                                }
                            }
                            terminal.consumeOperationEnergy();
                            setChanged();
                            return; // Transferred 1 batch this cycle
                        }
                    }
                }

                // Priority 2: Fallback to physically connected destination chests across the network
                List<AttachedItemEndpoint> destinations = new ArrayList<>();
                for (AttachedItemEndpoint ep : this.cachedEndpoints) {
                    if (ep.pipePos().equals(this.worldPosition) && getSideMode(ep.handlerSide().getOpposite()) == CableSideMode.DISABLED) {
                        continue;
                    }
                    if (!ep.handlerPos().equals(srcEp.handlerPos())) {
                        destinations.add(ep);
                    }
                }

                if (!destinations.isEmpty()) {
                    int numDests = destinations.size();
                    int startOffset = this.roundRobin ? Math.floorMod(this.roundRobinIndex, numDests) : 0;
                    for (int step = 0; step < numDests; step++) {
                        int destIndex = (startOffset + step) % numDests;
                        AttachedItemEndpoint destEp = destinations.get(destIndex);
                        IItemHandler destHandler = destEp.getHandler(level);
                        if (destHandler == null) continue;

                        ItemStack simRemainder = simExtracted.copy();
                        for (int ds = 0; ds < destHandler.getSlots(); ds++) {
                            simRemainder = destHandler.insertItem(ds, simRemainder, true);
                            if (simRemainder.isEmpty()) break;
                        }

                        int accepted = simExtracted.getCount() - simRemainder.getCount();
                        if (accepted <= 0) continue;

                        ItemStack realExtracted = srcHandler.extractItem(slot, accepted, false);
                        if (realExtracted.isEmpty()) continue;

                        ItemStack realRemainder = realExtracted.copy();
                        for (int ds = 0; ds < destHandler.getSlots(); ds++) {
                            realRemainder = destHandler.insertItem(ds, realRemainder, false);
                            if (realRemainder.isEmpty()) break;
                        }

                        if (!realRemainder.isEmpty()) {
                            for (int s = 0; s < srcHandler.getSlots(); s++) {
                                realRemainder = srcHandler.insertItem(s, realRemainder, false);
                                if (realRemainder.isEmpty()) break;
                            }
                        }

                        if (this.roundRobin) {
                            this.roundRobinIndex = (destIndex + 1) % numDests;
                        }
                        setChanged();
                        return;
                    }
                }
            }
        }
    }

    private void tickRequest(Level level) {
        // 1. Find local adjacent destinations (connected directly to THIS pipe)
        List<AttachedItemEndpoint> localDests = new ArrayList<>();
        for (AttachedItemEndpoint ep : this.cachedEndpoints) {
            if (ep.pipePos().equals(this.worldPosition)) {
                Direction dir = ep.handlerSide().getOpposite();
                if (getSideMode(dir) == CableSideMode.INSERT || (this.mode == PipeMode.REQUEST && getSideMode(dir) != CableSideMode.DISABLED)) {
                    localDests.add(ep);
                }
            }
        }
        if (localDests.isEmpty()) return;

        TerminalBlockEntity terminal = getConnectedTerminal(level);

        // Security check: if connected to a Terminal, respect automation permissions
        if (terminal != null && !terminal.isExternalAutomationAllowed()) {
            return;
        }

        int stackUpgrades = getStackUpgradeCount();
        int bonusPerCard = com.cosmicchew.terminalmod.config.ServerConfig.getItemPipeStackUpgradeBonus();
        int effectiveTransfer = Math.min(64, this.transferAmount + stackUpgrades * bonusPerCard);

        for (AttachedItemEndpoint destEp : localDests) {
            IItemHandler destHandler = destEp.getHandler(level);
            if (destHandler == null) continue;

            // Collect candidate prototypes to request
            List<ItemStack> candidates = new ArrayList<>();
            if (hasFilter() && !this.blacklist) {
                // Whitelist mode with filter items: request only the specified items
                for (int f = 0; f < filterContainer.getContainerSize(); f++) {
                    ItemStack fp = filterContainer.getItem(f);
                    if (!fp.isEmpty() && shouldTransfer(fp)) {
                        candidates.add(fp);
                    }
                }
            } else {
                // Blacklist mode or empty filter:
                // 1. Items already in the chest that are not full
                for (int ds = 0; ds < destHandler.getSlots(); ds++) {
                    ItemStack inDest = destHandler.getStackInSlot(ds);
                    if (!inDest.isEmpty() && inDest.getCount() < inDest.getMaxStackSize() && shouldTransfer(inDest)) {
                        boolean exists = false;
                        for (ItemStack c : candidates) {
                            if (ItemStack.isSameItem(c, inDest)) { exists = true; break; }
                        }
                        if (!exists) candidates.add(inDest);
                    }
                }
                // 2. If chest has empty slots, items available in Terminal
                boolean hasEmptySlot = false;
                for (int ds = 0; ds < destHandler.getSlots(); ds++) {
                    if (destHandler.getStackInSlot(ds).isEmpty()) { hasEmptySlot = true; break; }
                }
                if (hasEmptySlot && terminal != null) {
                    for (ItemStack proto : terminal.getDistinctStoredItemPrototypes()) {
                        if (shouldTransfer(proto)) {
                            boolean exists = false;
                            for (ItemStack c : candidates) {
                                if (ItemStack.isSameItem(c, proto)) { exists = true; break; }
                            }
                            if (!exists) candidates.add(proto);
                        }
                    }
                }
            }

            // Priority 1: If connected to a Terminal network, request from Terminal
            if (terminal != null) {
                for (ItemStack proto : candidates) {
                    int maxToRequest = Math.min(effectiveTransfer, proto.getMaxStackSize());
                    ItemStack queryStack = proto.copyWithCount(maxToRequest);

                    // Simulate insert into destination chest
                    ItemStack simRemainder = queryStack.copy();
                    for (int ds = 0; ds < destHandler.getSlots(); ds++) {
                        simRemainder = destHandler.insertItem(ds, simRemainder, true);
                        if (simRemainder.isEmpty()) break;
                    }
                    int accepted = queryStack.getCount() - simRemainder.getCount();
                    if (accepted <= 0) continue;

                    // Check availability in Terminal drives and bays
                    int stored = terminal.getStoredItemCount(proto, this.matchNbt);
                    if (stored <= 0) continue;

                    int toExtract = Math.min(accepted, stored);
                    if (toExtract <= 0) continue;

                    ItemStack extracted = terminal.extractItemFromDrives(proto, toExtract, this.matchNbt);
                    if (extracted.isEmpty()) continue;

                    ItemStack realRemainder = extracted.copy();
                    for (int ds = 0; ds < destHandler.getSlots(); ds++) {
                        realRemainder = destHandler.insertItem(ds, realRemainder, false);
                        if (realRemainder.isEmpty()) break;
                    }

                    if (!realRemainder.isEmpty()) {
                        terminal.insertItemToDrives(realRemainder, false);
                    }

                    terminal.consumeOperationEnergy();
                    setChanged();
                    return; // Transferred 1 batch this cycle
                }
            }

            // Priority 2: Fallback to candidate source chests across the network
            List<AttachedItemEndpoint> networkSources = new ArrayList<>();
            for (AttachedItemEndpoint ep : this.cachedEndpoints) {
                if (ep.pipePos().equals(this.worldPosition) && getSideMode(ep.handlerSide().getOpposite()) == CableSideMode.DISABLED) {
                    continue;
                }
                if (!ep.handlerPos().equals(destEp.handlerPos())) {
                    networkSources.add(ep);
                }
            }

            if (!networkSources.isEmpty()) {
                for (ItemStack proto : candidates) {
                    if (tryRequestItem(level, proto, destHandler, destEp, networkSources)) {
                        setChanged();
                        return;
                    }
                }
            }
        }
    }

    private boolean tryRequestItem(Level level, ItemStack prototype, IItemHandler destHandler, AttachedItemEndpoint destEp, List<AttachedItemEndpoint> sources) {
        int stackUpgrades = getStackUpgradeCount();
        int bonusPerCard = com.cosmicchew.terminalmod.config.ServerConfig.getItemPipeStackUpgradeBonus();
        int effectiveTransfer = Math.min(64, this.transferAmount + stackUpgrades * bonusPerCard);
        int maxToRequest = Math.min(effectiveTransfer, prototype.getMaxStackSize());
        ItemStack queryStack = prototype.copyWithCount(maxToRequest);

        // Simulate insert into destination
        ItemStack simRemainder = queryStack.copy();
        for (int ds = 0; ds < destHandler.getSlots(); ds++) {
            simRemainder = destHandler.insertItem(ds, simRemainder, true);
            if (simRemainder.isEmpty()) break;
        }
        int accepted = queryStack.getCount() - simRemainder.getCount();
        if (accepted <= 0) return false;

        // Search physically connected sources along the conduit path
        for (AttachedItemEndpoint srcEp : sources) {
            if (srcEp.handlerPos().equals(destEp.handlerPos())) continue;
            IItemHandler srcHandler = srcEp.getHandler(level);
            if (srcHandler == null) continue;

            for (int ss = 0; ss < srcHandler.getSlots(); ss++) {
                ItemStack inSrc = srcHandler.getStackInSlot(ss);
                if (inSrc.isEmpty()) continue;
                boolean match = false;
                if (this.matchTag && prototype.typeHolder().tags().anyMatch(inSrc::is)) {
                    match = true;
                } else if (this.matchNbt) {
                    match = ItemStack.isSameItemSameComponents(inSrc, prototype);
                } else {
                    match = ItemStack.isSameItem(inSrc, prototype);
                }
                if (!match) continue;

                int toPull = Math.min(accepted, inSrc.getCount());
                ItemStack extracted = srcHandler.extractItem(ss, toPull, false);
                if (extracted.isEmpty()) continue;

                ItemStack remainder = extracted.copy();
                for (int ds = 0; ds < destHandler.getSlots(); ds++) {
                    remainder = destHandler.insertItem(ds, remainder, false);
                    if (remainder.isEmpty()) break;
                }

                if (!remainder.isEmpty()) {
                    for (int s = 0; s < srcHandler.getSlots(); s++) {
                        remainder = srcHandler.insertItem(s, remainder, false);
                        if (remainder.isEmpty()) break;
                    }
                }

                return true;
            }
        }
        return false;
    }

    @Override
    public Component getDisplayName() {
        return Component.literal("Item Pipe Configuration");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ItemPipeMenu(containerId, playerInventory, this);
    }
}
