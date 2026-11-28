package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.CableSideMode;
import com.cosmicchew.terminalmod.block.FluidPipeBlock;
import com.cosmicchew.terminalmod.block.TerminalBlock;
import com.cosmicchew.terminalmod.block.UniversalCableBlock;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.menu.FluidPipeMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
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
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.extensions.IPlayerExtension;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;

public class FluidPipeBlockEntity extends BlockEntity implements MenuProvider {
    public static final int BUFFER_CAPACITY = 1000;

    public record AttachedFluidEndpoint(BlockPos pipePos, BlockPos handlerPos, Direction handlerSide, boolean isConsumerOnly) {
        @Nullable
        public IFluidHandler getHandler(Level level) {
            return FluidPipeBlockEntity.getFluidHandlerAt(level, handlerPos, handlerSide);
        }
    }

    private PipeMode mode = PipeMode.EXTRACT;
    private int transferAmount = 1000; // in mB (default 1000 mB = 1 bucket)
    private Fluid filterFluid = Fluids.EMPTY;
    private boolean roundRobin = false;
    private int roundRobinIndex = 0;

    private boolean topologyDirty = true;
    private List<AttachedFluidEndpoint> cachedEndpoints = new ArrayList<>();
    private Set<BlockPos> connectedPipes = new HashSet<>();

    private final SimpleContainer upgradeContainer = new net.minecraft.world.SimpleContainer(2) {
        @Override
        public void setChanged() {
            super.setChanged();
            FluidPipeBlockEntity.this.setChanged();
        }
    };

    private final FluidStacksResourceHandler buffer = new FluidStacksResourceHandler(1, BUFFER_CAPACITY) {
        @Override
        protected void onContentsChanged(int index, FluidStack previousContents) {
            setChanged();
        }
    };

    private final CableSideMode[] sideModes = new CableSideMode[6];

    public FluidPipeBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.FLUID_PIPE_BLOCK_ENTITY.get(), pos, blockState);
        for (int i = 0; i < 6; i++) {
            sideModes[i] = CableSideMode.NORMAL;
        }
    }

    public net.minecraft.world.SimpleContainer getUpgradeContainer() {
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

    public boolean isRoundRobin() {
        return roundRobin;
    }

    public void setRoundRobin(boolean roundRobin) {
        this.roundRobin = roundRobin;
        setChanged();
    }

    public CableSideMode getSideMode(Direction direction) {
        return sideModes[direction.get3DDataValue()];
    }

    public void setSideMode(Direction direction, CableSideMode mode) {
        sideModes[direction.get3DDataValue()] = mode;
        setChanged();
        if (level != null && !level.isClientSide()) {
            FluidPipeBlock.notifyConnectedPipes(level, worldPosition);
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
        setChanged();

        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            boolean shouldConnect = (next != CableSideMode.DISABLED) && FluidPipeBlock.canConnectTo(level, worldPosition, side);
            BlockState newState = state.setValue(FluidPipeBlock.getPropertyForDirection(side), shouldConnect);
            level.setBlock(worldPosition, newState, 3);
            level.sendBlockUpdated(worldPosition, state, newState, 3);

            BlockPos neighborPos = worldPosition.relative(side);
            level.updateNeighborsAt(worldPosition, state.getBlock());
            level.updateNeighborsAt(neighborPos, level.getBlockState(neighborPos).getBlock());
            FluidPipeBlock.notifyConnectedPipes(level, worldPosition);
        }
        return next;
    }

    public void invalidateTopology() {
        this.topologyDirty = true;
    }

    public void setCachedNetwork(Set<BlockPos> pipes, List<AttachedFluidEndpoint> endpoints) {
        this.connectedPipes = pipes;
        this.cachedEndpoints = endpoints;
        this.topologyDirty = false;
    }

    public PipeMode getMode() {
        return mode;
    }

    public void setMode(PipeMode mode) {
        this.mode = mode;
        invalidateTopology();
        setChanged();
    }

    public int getTransferAmount() {
        return transferAmount;
    }

    public void setTransferAmount(int amount) {
        int max = com.cosmicchew.terminalmod.config.ServerConfig.getFluidPipeTransferRate();
        this.transferAmount = Math.max(100, Math.min(max, amount));
        invalidateTopology();
        setChanged();
    }

    public Fluid getFilterFluid() {
        return filterFluid;
    }

    public void setFilterFluid(Fluid fluid) {
        this.filterFluid = fluid;
        invalidateTopology();
        setChanged();
    }

    public ResourceHandler<FluidResource> getFluidResourceHandler(@Nullable Direction side) {
        return this.buffer;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("gui.terminalmod.fluid_pipe");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new FluidPipeMenu(containerId, playerInventory, this);
    }

    public void openMenu(Player player) {
        if (player instanceof IPlayerExtension neoforgePlayer && !player.level().isClientSide()) {
            CompoundTag syncTag = createFullSyncTag(player.level().registryAccess());
            neoforgePlayer.openMenu(this, buffer -> buffer.writeNbt(syncTag));
        }
    }

    public CompoundTag createFullSyncTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("PipePos", getBlockPos().asLong());
        tag.putInt("Mode", mode.ordinal());
        tag.putInt("TransferAmount", transferAmount);
        tag.putBoolean("RoundRobin", roundRobin);
        if (filterFluid != Fluids.EMPTY) {
            tag.putString("FilterFluid", BuiltInRegistries.FLUID.getKey(filterFluid).toString());
        } else {
            tag.putString("FilterFluid", "");
        }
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
        this.mode = PipeMode.fromOrdinal(input.getIntOr("Mode", 0));
        int max = com.cosmicchew.terminalmod.config.ServerConfig.getFluidPipeTransferRate();
        this.transferAmount = Math.max(100, Math.min(max, input.getIntOr("TransferAmount", 1000)));
        this.roundRobin = input.getBooleanOr("RoundRobin", false);
        this.roundRobinIndex = input.getIntOr("RoundRobinIndex", 0);
        for (Direction dir : Direction.values()) {
            this.sideModes[dir.get3DDataValue()] = CableSideMode.fromOrdinal(input.getIntOr("Mode_" + dir.getName(), CableSideMode.NORMAL.ordinal()));
        }
        String fluidId = input.getStringOr("FilterFluid", "");
        if (!fluidId.isEmpty()) {
            this.filterFluid = BuiltInRegistries.FLUID.get(Identifier.parse(fluidId))
                    .map(net.minecraft.core.Holder::value)
                    .orElse(Fluids.EMPTY);
        } else {
            this.filterFluid = Fluids.EMPTY;
        }

        NonNullList<ItemStack> upgList = NonNullList.withSize(2, ItemStack.EMPTY);
        net.minecraft.world.ContainerHelper.loadAllItems(input.childOrEmpty("Upgrades"), upgList);
        for (int i = 0; i < 2; i++) upgradeContainer.setItem(i, upgList.get(i));

        this.topologyDirty = true;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("Mode", mode.ordinal());
        output.putInt("TransferAmount", transferAmount);
        output.putBoolean("RoundRobin", roundRobin);
        output.putInt("RoundRobinIndex", roundRobinIndex);
        for (Direction dir : Direction.values()) {
            output.putInt("Mode_" + dir.getName(), sideModes[dir.get3DDataValue()].ordinal());
        }
        if (filterFluid != Fluids.EMPTY) {
            output.putString("FilterFluid", BuiltInRegistries.FLUID.getKey(filterFluid).toString());
        } else {
            output.putString("FilterFluid", "");
        }

        NonNullList<ItemStack> upgList = NonNullList.withSize(2, ItemStack.EMPTY);
        for (int i = 0; i < 2; i++) upgList.set(i, upgradeContainer.getItem(i));
        net.minecraft.world.ContainerHelper.saveAllItems(output.child("Upgrades"), upgList);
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
            for (Direction dir : Direction.values()) {
                this.sideModes[dir.get3DDataValue()] = CableSideMode.fromOrdinal(tag.getIntOr("Mode_" + dir.getName(), CableSideMode.NORMAL.ordinal()));
            }
            this.topologyDirty = true;
            setChanged();
        }
    }

    /**
     * Network BFS traversal: finds any Terminal Block connected through contiguous fluid pipes
     */
    public static TerminalBlockEntity findConnectedTerminal(Level level, BlockPos startPos) {
        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        queue.add(startPos);
        visited.add(startPos);

        int maxSearch = 128;
        while (!queue.isEmpty() && maxSearch-- > 0) {
            BlockPos current = queue.poll();
            for (Direction dir : Direction.values()) {
                BlockPos neighbor = current.relative(dir);
                if (visited.contains(neighbor)) continue;

                BlockState neighborState = level.getBlockState(neighbor);
                Block block = neighborState.getBlock();

                if (block instanceof TerminalBlock) {
                    BlockEntity be = level.getBlockEntity(neighbor);
                    if (be instanceof TerminalBlockEntity terminalBe) {
                        return terminalBe;
                    }
                } else if (block instanceof FluidPipeBlock) {
                    visited.add(neighbor);
                    queue.add(neighbor);
                }
            }
        }
        return null;
    }

    @Nullable
    public IFluidHandler getAdjacentFluidHandler(Level level, BlockPos pos, Direction dir) {
        return getFluidHandlerAt(level, pos.relative(dir), dir.getOpposite());
    }

    @Nullable
    public static IFluidHandler getFluidHandlerAt(Level level, BlockPos pos, @Nullable Direction side) {
        if (level == null || pos == null || !level.isLoaded(pos)) return null;
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        if (block instanceof FluidPipeBlock || block instanceof UniversalCableBlock) {
            return null;
        }

        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof DriveBayBlockEntity) return null;
        if (be instanceof FluidTankBlockEntity tankBe) {
            return tankBe.getFluidHandler(side);
        }
        if (be instanceof FluidGeneratorBlockEntity genBe) {
            return genBe.getFluidHandler(side);
        }
        if (be instanceof TerminalBlockEntity termBe) {
            return termBe.getFluidHandler(side);
        }

        ResourceHandler<FluidResource> resHandler = level.getCapability(Capabilities.Fluid.BLOCK, pos, side);
        if (resHandler != null) {
            return wrapResourceHandler(resHandler);
        }
        return null;
    }

    public static IFluidHandler wrapResourceHandler(ResourceHandler<FluidResource> resHandler) {
        return new IFluidHandler() {
            @Override
            public int getTanks() {
                return resHandler.size();
            }

            @Override
            public FluidStack getFluidInTank(int tank) {
                if (tank < 0 || tank >= resHandler.size()) return FluidStack.EMPTY;
                FluidResource res = resHandler.getResource(tank);
                if (res.isEmpty()) return FluidStack.EMPTY;
                int amt = (int) Math.min(resHandler.getAmountAsLong(tank), Integer.MAX_VALUE);
                return new FluidStack(res.getFluid(), amt);
            }

            @Override
            public int getTankCapacity(int tank) {
                if (tank < 0 || tank >= resHandler.size()) return 0;
                return (int) Math.min(resHandler.getCapacityAsLong(tank, resHandler.getResource(tank)), Integer.MAX_VALUE);
            }

            @Override
            public boolean isFluidValid(int tank, FluidStack stack) {
                if (tank < 0 || tank >= resHandler.size()) return false;
                return resHandler.isValid(tank, FluidResource.of(stack.getFluid()));
            }

            @Override
            public int fill(FluidStack resource, FluidAction action) {
                if (resource.isEmpty()) return 0;
                FluidResource fr = FluidResource.of(resource.getFluid());
                if (action.simulate()) {
                    try (var tx = Transaction.openRoot()) {
                        return resHandler.insert(fr, resource.getAmount(), tx);
                    }
                } else {
                    try (var tx = Transaction.openRoot()) {
                        int inserted = resHandler.insert(fr, resource.getAmount(), tx);
                        if (inserted > 0) tx.commit();
                        return inserted;
                    }
                }
            }

            @Override
            public FluidStack drain(FluidStack resource, FluidAction action) {
                if (resource.isEmpty()) return FluidStack.EMPTY;
                FluidResource fr = FluidResource.of(resource.getFluid());
                if (action.simulate()) {
                    try (var tx = Transaction.openRoot()) {
                        int extracted = resHandler.extract(fr, resource.getAmount(), tx);
                        return extracted > 0 ? new FluidStack(resource.getFluid(), extracted) : FluidStack.EMPTY;
                    }
                } else {
                    try (var tx = Transaction.openRoot()) {
                        int extracted = resHandler.extract(fr, resource.getAmount(), tx);
                        if (extracted > 0) {
                            tx.commit();
                            return new FluidStack(resource.getFluid(), extracted);
                        }
                        return FluidStack.EMPTY;
                    }
                }
            }

            @Override
            public FluidStack drain(int maxDrain, FluidAction action) {
                if (maxDrain <= 0) return FluidStack.EMPTY;
                for (int s = 0; s < resHandler.size(); s++) {
                    FluidResource res = resHandler.getResource(s);
                    if (!res.isEmpty() && resHandler.getAmountAsLong(s) > 0) {
                        return drain(new FluidStack(res.getFluid(), maxDrain), action);
                    }
                }
                return FluidStack.EMPTY;
            }
        };
    }

    public void updateTopology(Level level) {
        if (level == null || level.isClientSide()) return;

        Set<BlockPos> visitedPipes = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        List<AttachedFluidEndpoint> discoveredEndpoints = new ArrayList<>();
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

                // 1. Is neighbor another contiguous fluid pipe or universal cable?
                if (neighborBlock instanceof FluidPipeBlock) {
                    BlockEntity neighborBe = level.getBlockEntity(neighborPos);
                    if (neighborBe instanceof FluidPipeBlockEntity nPipe && nPipe.getSideMode(dir.getOpposite()) == CableSideMode.DISABLED) {
                        continue;
                    }
                    if (visitedPipes.add(neighborPos)) {
                        queue.add(neighborPos);
                    }
                    continue;
                } else if (neighborBlock instanceof UniversalCableBlock) {
                    BlockEntity neighborBe = level.getBlockEntity(neighborPos);
                    if (neighborBe instanceof UniversalCableBlockEntity uce && uce.isFluidChannelEnabled() && uce.getSideMode(dir.getOpposite()) != CableSideMode.DISABLED) {
                        if (visitedPipes.add(neighborPos)) {
                            queue.add(neighborPos);
                        }
                    }
                    continue;
                }

                // 2. Neighbor is not a pipe/cable - check if it has a fluid handler
                Direction handlerSide = dir.getOpposite();
                long endpointKey = neighborPos.asLong() ^ ((long) handlerSide.get3DDataValue() << 32);
                if (!recordedEndpoints.add(endpointKey)) {
                    continue;
                }

                IFluidHandler handler = getFluidHandlerAt(level, neighborPos, handlerSide);
                if (handler != null) {
                    BlockEntity be = level.getBlockEntity(neighborPos);
                    boolean isConsumerOnly = (be instanceof FluidGeneratorBlockEntity);
                    discoveredEndpoints.add(new AttachedFluidEndpoint(currentPipe, neighborPos, handlerSide, isConsumerOnly));
                }
            }
        }

        // Share discovered network across all contiguous FluidPipeBlockEntity nodes
        for (BlockPos p : visitedPipes) {
            BlockEntity be = level.getBlockEntity(p);
            if (be instanceof FluidPipeBlockEntity pipeBe) {
                pipeBe.setCachedNetwork(visitedPipes, discoveredEndpoints);
            }
        }
    }

    private void flushInternalBuffer(Level level) {
        if (this.buffer.getAmountAsLong(0) <= 0) return;
        FluidResource res = this.buffer.getResource(0);
        if (res.isEmpty()) return;
        int amount = (int) Math.min(this.buffer.getAmountAsLong(0), transferAmount);
        if (amount <= 0) return;

        FluidStack stack = new FluidStack(res.getFluid(), amount);
        for (AttachedFluidEndpoint ep : this.cachedEndpoints) {
            IFluidHandler h = ep.getHandler(level);
            if (h != null) {
                int filled = h.fill(stack, IFluidHandler.FluidAction.EXECUTE);
                if (filled > 0) {
                    try (var tx = Transaction.openRoot()) {
                        this.buffer.extract(res, filled, tx);
                        tx.commit();
                    }
                    setChanged();
                    break;
                }
            }
        }
    }

    public void serverTick(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide()) return;
        int baseInterval = Math.max(1, com.cosmicchew.terminalmod.config.ServerConfig.getCableTickInterval());
        int speedUpgrades = getSpeedUpgradeCount();
        int interval = Math.max(1, baseInterval / (1 + speedUpgrades * 2));
        if (level.getGameTime() % interval != 0) return; // Process logistics smoothly at configured interval

        if (this.topologyDirty) {
            updateTopology(level);
        }

        flushInternalBuffer(level);

        if (mode == PipeMode.EXTRACT) {
            tickExtract(level);
        } else if (mode == PipeMode.REQUEST) {
            tickRequest(level);
        }
    }

    private void tickExtract(Level level) {
        // 1. Find local adjacent sources (connected directly to THIS pipe, and NOT consumer-only)
        List<AttachedFluidEndpoint> localSources = new ArrayList<>();
        for (AttachedFluidEndpoint ep : this.cachedEndpoints) {
            if (ep.pipePos().equals(this.worldPosition) && !ep.isConsumerOnly()) {
                localSources.add(ep);
            }
        }
        if (localSources.isEmpty()) return;

        // 2. Candidate destinations across the whole network (prioritizing consumer-only blocks like FluidGeneratorBlock)
        List<AttachedFluidEndpoint> destinations = new ArrayList<>();
        for (AttachedFluidEndpoint ep : this.cachedEndpoints) {
            if (ep.isConsumerOnly()) {
                destinations.add(ep);
            }
        }
        for (AttachedFluidEndpoint ep : this.cachedEndpoints) {
            if (!ep.isConsumerOnly()) {
                destinations.add(ep);
            }
        }
        if (destinations.isEmpty()) return;

        int stackUpgrades = getStackUpgradeCount();
        int bonusPerCard = com.cosmicchew.terminalmod.config.ServerConfig.getFluidPipeStackUpgradeBonus();
        int effectiveTransfer = Math.min(32000, this.transferAmount + stackUpgrades * bonusPerCard);
        int numDests = destinations.size();

        for (AttachedFluidEndpoint srcEp : localSources) {
            IFluidHandler srcHandler = srcEp.getHandler(level);
            if (srcHandler == null) continue;

            // Query source via SIMULATE drain to see what is ACTUALLY available
            FluidStack availableStack;
            if (filterFluid != Fluids.EMPTY) {
                availableStack = srcHandler.drain(
                        new FluidStack(filterFluid, effectiveTransfer),
                        IFluidHandler.FluidAction.SIMULATE
                );
            } else {
                availableStack = srcHandler.drain(effectiveTransfer, IFluidHandler.FluidAction.SIMULATE);
            }

            if (availableStack.isEmpty() || availableStack.getAmount() <= 0) continue;

            int startOffset = this.roundRobin ? Math.floorMod(this.roundRobinIndex, numDests) : 0;
            for (int step = 0; step < numDests; step++) {
                int destIndex = (startOffset + step) % numDests;
                AttachedFluidEndpoint destEp = destinations.get(destIndex);
                if (destEp.handlerPos().equals(srcEp.handlerPos())) {
                    continue; // Do not push back into the same block entity
                }

                IFluidHandler destHandler = destEp.getHandler(level);
                if (destHandler == null) continue;

                // Check space in destination via SIMULATE fill
                int spaceInDest = destHandler.fill(availableStack, IFluidHandler.FluidAction.SIMULATE);
                if (spaceInDest <= 0) continue;

                // Cap transfer amount
                int actualTransfer = Math.min(effectiveTransfer, Math.min(availableStack.getAmount(), spaceInDest));
                if (actualTransfer <= 0) continue;

                // Execute drain on source FIRST
                FluidStack drainTarget = new FluidStack(availableStack.getFluid(), actualTransfer);
                FluidStack extractedStack = srcHandler.drain(drainTarget, IFluidHandler.FluidAction.EXECUTE);
                if (extractedStack.isEmpty() || extractedStack.getAmount() <= 0) continue;

                // Pass actual returned FluidStack into destination
                int filled = destHandler.fill(extractedStack, IFluidHandler.FluidAction.EXECUTE);
                if (filled < extractedStack.getAmount()) {
                    // Refund any excess back to source
                    int leftover = extractedStack.getAmount() - filled;
                    srcHandler.fill(new FluidStack(extractedStack.getFluid(), leftover), IFluidHandler.FluidAction.EXECUTE);
                }

                if (this.roundRobin) {
                    this.roundRobinIndex = (destIndex + 1) % numDests;
                }
                setChanged();
                return;
            }
        }
    }

    private void tickRequest(Level level) {
        // 1. Find local adjacent destinations (connected directly to THIS pipe)
        List<AttachedFluidEndpoint> localDests = new ArrayList<>();
        for (AttachedFluidEndpoint ep : this.cachedEndpoints) {
            if (ep.pipePos().equals(this.worldPosition)) {
                localDests.add(ep);
            }
        }
        if (localDests.isEmpty()) return;

        // 2. Candidate sources across the whole network (NOT consumer-only)
        List<AttachedFluidEndpoint> networkSources = new ArrayList<>();
        for (AttachedFluidEndpoint ep : this.cachedEndpoints) {
            if (!ep.isConsumerOnly()) {
                networkSources.add(ep);
            }
        }
        if (networkSources.isEmpty()) return;

        for (AttachedFluidEndpoint destEp : localDests) {
            IFluidHandler destHandler = destEp.getHandler(level);
            if (destHandler == null) continue;

            // Determine target fluid
            Fluid candidateFluid = filterFluid;
            if (candidateFluid == Fluids.EMPTY) {
                // Check if destination already holds a fluid in any tank
                for (int t = 0; t < destHandler.getTanks(); t++) {
                    FluidStack inTank = destHandler.getFluidInTank(t);
                    if (!inTank.isEmpty() && inTank.getFluid() != Fluids.EMPTY) {
                        candidateFluid = inTank.getFluid();
                        break;
                    }
                }

                // If destination is empty, probe network sources for fluids accepted by destination
                if (candidateFluid == Fluids.EMPTY) {
                    for (AttachedFluidEndpoint srcEp : networkSources) {
                        if (srcEp.handlerPos().equals(destEp.handlerPos())) continue;
                        IFluidHandler srcHandler = srcEp.getHandler(level);
                        if (srcHandler == null) continue;
                        for (int t = 0; t < srcHandler.getTanks(); t++) {
                            FluidStack inTank = srcHandler.getFluidInTank(t);
                            if (!inTank.isEmpty() && inTank.getFluid() != Fluids.EMPTY) {
                                if (destHandler.fill(new FluidStack(inTank.getFluid(), 1), IFluidHandler.FluidAction.SIMULATE) > 0) {
                                    candidateFluid = inTank.getFluid();
                                    break;
                                }
                            }
                        }
                        if (candidateFluid != Fluids.EMPTY) break;
                    }
                }
            }

            if (candidateFluid == Fluids.EMPTY) continue;

            // Check if destination can accept this fluid
            int spaceInDest = destHandler.fill(new FluidStack(candidateFluid, transferAmount), IFluidHandler.FluidAction.SIMULATE);
            if (spaceInDest <= 0) continue;

            // Find a source with this fluid
            for (AttachedFluidEndpoint srcEp : networkSources) {
                if (srcEp.handlerPos().equals(destEp.handlerPos())) continue;

                IFluidHandler srcHandler = srcEp.getHandler(level);
                if (srcHandler == null) continue;

                int queryAmount = Math.min(transferAmount, spaceInDest);
                FluidStack simDrain = srcHandler.drain(new FluidStack(candidateFluid, queryAmount), IFluidHandler.FluidAction.SIMULATE);
                if (simDrain.isEmpty() || simDrain.getAmount() <= 0) continue;

                int actualTransfer = Math.min(simDrain.getAmount(), spaceInDest);
                if (actualTransfer <= 0) continue;

                // Execute drain on source FIRST
                FluidStack extracted = srcHandler.drain(new FluidStack(candidateFluid, actualTransfer), IFluidHandler.FluidAction.EXECUTE);
                if (extracted.isEmpty() || extracted.getAmount() <= 0) continue;

                // Execute fill into destination
                int filled = destHandler.fill(extracted, IFluidHandler.FluidAction.EXECUTE);
                if (filled < extracted.getAmount()) {
                    int leftover = extracted.getAmount() - filled;
                    srcHandler.fill(new FluidStack(candidateFluid, leftover), IFluidHandler.FluidAction.EXECUTE);
                }
                setChanged();
                return;
            }
        }
    }
}
