package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.CableSideMode;
import com.cosmicchew.terminalmod.block.ItemPipeBlock;
import com.cosmicchew.terminalmod.block.TerminalBlock;
import com.cosmicchew.terminalmod.block.UniversalCableBlock;
import com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat;
import com.cosmicchew.terminalmod.config.ServerConfig;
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
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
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
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;

public class ItemPipeBlockEntity extends BlockEntity implements MenuProvider, IItemConduit {
    public static final int BUFFER_CAPACITY = 64;

    /**
     * Independent configuration stored per pipe face (Direction).
     * Default mode is PASSIVE ("Normal" / Storage Bus), acting purely as passive pass-through.
     */
    public static final class FaceConfig {
        private PipeMode mode = PipeMode.PASSIVE;
        private boolean blacklist = false;
        private boolean matchNbt = false;
        private boolean matchTag = false;
        private boolean roundRobin = false;
        private int roundRobinIndex = 0;
        private int transferAmount = 4;
        private final SimpleContainer filterContainer;
        private final SimpleContainer upgradeContainer;

        FaceConfig(Runnable onDirty) {
            this.filterContainer = new SimpleContainer(9) {
                @Override
                public void setChanged() {
                    super.setChanged();
                    onDirty.run();
                }
            };
            this.upgradeContainer = new SimpleContainer(2) {
                @Override
                public void setChanged() {
                    super.setChanged();
                    onDirty.run();
                }
            };
        }

        public PipeMode getMode() {
            return mode;
        }

        public void setMode(PipeMode mode) {
            this.mode = mode != null ? mode : PipeMode.PASSIVE;
        }

        public boolean isBlacklist() {
            return blacklist;
        }

        public void setBlacklist(boolean blacklist) {
            this.blacklist = blacklist;
        }

        public boolean isMatchNbt() {
            return matchNbt;
        }

        public void setMatchNbt(boolean matchNbt) {
            this.matchNbt = matchNbt;
        }

        public boolean isMatchTag() {
            return matchTag;
        }

        public void setMatchTag(boolean matchTag) {
            this.matchTag = matchTag;
        }

        public boolean isRoundRobin() {
            return roundRobin;
        }

        public void setRoundRobin(boolean roundRobin) {
            this.roundRobin = roundRobin;
        }

        public int getRoundRobinIndex() {
            return roundRobinIndex;
        }

        public void setRoundRobinIndex(int roundRobinIndex) {
            this.roundRobinIndex = Math.max(0, roundRobinIndex);
        }

        public int getTransferAmount() {
            return transferAmount;
        }

        public void setTransferAmount(int transferAmount) {
            int max = Math.max(64, ServerConfig.getItemPipeTransferRate());
            this.transferAmount = Math.max(1, Math.min(max, transferAmount));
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
                if (stack.getItem() instanceof com.cosmicchew.terminalmod.item.PipeUpgradeItem upg
                        && upg.getType() == com.cosmicchew.terminalmod.item.PipeUpgradeItem.Type.SPEED) {
                    count += stack.getCount();
                }
            }
            return count;
        }

        public int getStackUpgradeCount() {
            int count = 0;
            for (int i = 0; i < upgradeContainer.getContainerSize(); i++) {
                ItemStack stack = upgradeContainer.getItem(i);
                if (stack.getItem() instanceof com.cosmicchew.terminalmod.item.PipeUpgradeItem upg
                        && upg.getType() == com.cosmicchew.terminalmod.item.PipeUpgradeItem.Type.STACK) {
                    count += stack.getCount();
                }
            }
            return count;
        }

        public int getEffectiveTransferAmount() {
            int stackUpgrades = getStackUpgradeCount();
            int bonusPerCard = ServerConfig.getItemPipeStackUpgradeBonus();
            return Math.min(64, Math.max(1, this.transferAmount + stackUpgrades * bonusPerCard));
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

        public boolean shouldTransfer(ItemStack stack) {
            if (stack.isEmpty()) return false;
            boolean matches = matchesFilter(stack);
            if (blacklist) {
                return !matches;
            }
            return !hasFilter() || matches;
        }

        public boolean matchesPrototype(ItemStack candidate, ItemStack prototype) {
            if (candidate.isEmpty() || prototype.isEmpty()) return false;
            if (this.matchTag && prototype.typeHolder().tags().anyMatch(candidate::is)) {
                return true;
            }
            if (this.matchNbt) {
                return ItemStack.isSameItemSameComponents(candidate, prototype);
            }
            return ItemStack.isSameItem(candidate, prototype);
        }

        public void save(ValueOutput out, boolean includeUpgrades) {
            out.putInt("Mode", mode.ordinal());
            out.putBoolean("Blacklist", blacklist);
            out.putBoolean("MatchNbt", matchNbt);
            out.putBoolean("MatchTag", matchTag);
            out.putBoolean("RoundRobin", roundRobin);
            out.putInt("RoundRobinIndex", roundRobinIndex);
            out.putInt("TransferAmount", transferAmount);

            NonNullList<ItemStack> filterList = NonNullList.withSize(9, ItemStack.EMPTY);
            for (int i = 0; i < 9; i++) {
                filterList.set(i, filterContainer.getItem(i));
            }
            ContainerHelper.saveAllItems(out.child("Filters"), filterList);

            if (includeUpgrades) {
                NonNullList<ItemStack> upgList = NonNullList.withSize(2, ItemStack.EMPTY);
                for (int i = 0; i < 2; i++) {
                    upgList.set(i, upgradeContainer.getItem(i));
                }
                ContainerHelper.saveAllItems(out.child("Upgrades"), upgList);
            }
        }

        public void load(ValueInput in) {
            this.mode = PipeMode.fromOrdinal(in.getIntOr("Mode", PipeMode.PASSIVE.ordinal()));
            this.blacklist = in.getBooleanOr("Blacklist", false);
            this.matchNbt = in.getBooleanOr("MatchNbt", false);
            this.matchTag = in.getBooleanOr("MatchTag", false);
            this.roundRobin = in.getBooleanOr("RoundRobin", false);
            this.roundRobinIndex = in.getIntOr("RoundRobinIndex", 0);
            int max = Math.max(64, ServerConfig.getItemPipeTransferRate());
            this.transferAmount = Math.max(1, Math.min(max, in.getIntOr("TransferAmount", 4)));

            NonNullList<ItemStack> filterList = NonNullList.withSize(9, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(in.childOrEmpty("Filters"), filterList);
            for (int i = 0; i < 9; i++) {
                filterContainer.setItem(i, filterList.get(i));
            }

            NonNullList<ItemStack> upgList = NonNullList.withSize(2, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(in.childOrEmpty("Upgrades"), upgList);
            for (int i = 0; i < 2; i++) {
                upgradeContainer.setItem(i, upgList.get(i));
            }
        }

        public CompoundTag toSyncTag(HolderLookup.Provider registries, BlockPos pipePos, Direction face) {
            TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
            save(out, true);
            CompoundTag tag = out.buildResult();
            tag.putLong("PipePos", pipePos.asLong());
            tag.putInt("Face", face.get3DDataValue());
            return tag;
        }
    }

    public record ItemEndpoint(
            BlockPos pipePos,
            Direction pipeFace,
            PipeMode pipeFaceMode,
            @Nullable FaceConfig pipeFaceConfig,
            BlockPos handlerPos,
            Direction handlerSide
    ) {
        @Nullable
        public ResourceHandler<ItemResource> getHandler(Level level) {
            return ItemPipeBlockEntity.getItemResourceHandlerAt(level, handlerPos, handlerSide);
        }
    }

    private record NetworkSnapshot(
            Set<BlockPos> visitedPipes,
            List<ItemEndpoint> endpoints,
            Set<BlockPos> activeExtractSourcePositions,
            @Nullable TerminalBlockEntity connectedTerminal
    ) {}

    private final EnumMap<Direction, FaceConfig> faceConfigs = new EnumMap<>(Direction.class);

    private final ItemStacksResourceHandler buffer = new ItemStacksResourceHandler(1) {
        @Override
        protected void onContentsChanged(int index, ItemStack previousContents) {
            setChanged();
        }
    };

    public ItemPipeBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.ITEM_PIPE_BLOCK_ENTITY.get(), pos, blockState);
        for (Direction dir : Direction.values()) {
            faceConfigs.put(dir, new FaceConfig(this::setChanged));
        }
    }

    public FaceConfig getFaceConfig(Direction face) {
        Direction safe = face != null ? face : Direction.NORTH;
        return faceConfigs.computeIfAbsent(safe, d -> new FaceConfig(this::setChanged));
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
        // Live BFS discovery is used on each transfer tick so topology is never stale.
    }

    public ResourceHandler<ItemResource> getItemResourceHandler(@Nullable Direction side) {
        return this.buffer;
    }

    public PipeMode getMode(Direction face) {
        return getFaceConfig(face).getMode();
    }

    public void setMode(Direction face, PipeMode mode) {
        getFaceConfig(face).setMode(mode);
        setChanged();
    }

    public boolean isBlacklist(Direction face) {
        return getFaceConfig(face).isBlacklist();
    }

    public void setBlacklist(Direction face, boolean blacklist) {
        getFaceConfig(face).setBlacklist(blacklist);
        setChanged();
    }

    public int getTransferAmount(Direction face) {
        return getFaceConfig(face).getTransferAmount();
    }

    public void setTransferAmount(Direction face, int transferAmount) {
        getFaceConfig(face).setTransferAmount(transferAmount);
        setChanged();
    }

    public SimpleContainer getFilterContainer(Direction face) {
        return getFaceConfig(face).getFilterContainer();
    }

    public SimpleContainer getUpgradeContainer(Direction face) {
        return getFaceConfig(face).getUpgradeContainer();
    }

    public int getSpeedUpgradeCount(Direction face) {
        return getFaceConfig(face).getSpeedUpgradeCount();
    }

    public int getStackUpgradeCount(Direction face) {
        return getFaceConfig(face).getStackUpgradeCount();
    }

    public int getEffectiveTransferAmount(Direction face) {
        return getFaceConfig(face).getEffectiveTransferAmount();
    }

    public boolean isMatchNbt(Direction face) {
        return getFaceConfig(face).isMatchNbt();
    }

    public void setMatchNbt(Direction face, boolean matchNbt) {
        getFaceConfig(face).setMatchNbt(matchNbt);
        setChanged();
    }

    public boolean isMatchTag(Direction face) {
        return getFaceConfig(face).isMatchTag();
    }

    public void setMatchTag(Direction face, boolean matchTag) {
        getFaceConfig(face).setMatchTag(matchTag);
        setChanged();
    }

    public boolean isRoundRobin(Direction face) {
        return getFaceConfig(face).isRoundRobin();
    }

    public void setRoundRobin(Direction face, boolean roundRobin) {
        getFaceConfig(face).setRoundRobin(roundRobin);
        setChanged();
    }

    public void dropAllUpgrades(Level level, BlockPos pos) {
        for (Direction dir : Direction.values()) {
            Containers.dropContents(level, pos, getFaceConfig(dir).getUpgradeContainer());
        }
    }

    @Override
    public boolean canConductItems() {
        return true;
    }

    @Override
    public boolean canConnectItemSide(Direction side) {
        return true;
    }

    @Override
    public boolean canIndexSideAsStorage(Direction side) {
        return getFaceConfig(side).getMode() == PipeMode.PASSIVE;
    }

    @Override
    public boolean shouldTransferItem(ItemStack stack) {
        return !stack.isEmpty();
    }

    @Override
    public boolean shouldTransferItem(Direction side, ItemStack stack) {
        return getFaceConfig(side).shouldTransfer(stack);
    }

    public void openMenu(Player player, Direction face) {
        Direction targetFace = face != null ? face : Direction.NORTH;
        if (player instanceof ServerPlayer serverPlayer) {
            CompoundTag syncTag = getFaceConfig(targetFace).toSyncTag(serverPlayer.level().registryAccess(), getBlockPos(), targetFace);
            MenuProvider faceProvider = new MenuProvider() {
                @Override
                public Component getDisplayName() {
                    return ItemPipeBlockEntity.this.getDisplayName();
                }

                @Override
                public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player p) {
                    return new ItemPipeMenu(containerId, playerInventory, ItemPipeBlockEntity.this, targetFace);
                }
            };
            serverPlayer.openMenu(faceProvider, buffer -> buffer.writeNbt(syncTag));
        }
    }

    public CompoundTag createFullSyncTag(HolderLookup.Provider registries) {
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        saveAllFaces(out, false);
        CompoundTag tag = out.buildResult();
        tag.putLong("PipePos", getBlockPos().asLong());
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
        for (Direction dir : Direction.values()) {
            FaceConfig cfg = getFaceConfig(dir);
            var childOpt = input.child("Face_" + dir.getName());
            if (childOpt.isPresent()) {
                cfg.load(childOpt.get());
            } else {
                cfg.setMode(PipeMode.PASSIVE);
                cfg.setBlacklist(false);
                cfg.setMatchNbt(false);
                cfg.setMatchTag(false);
                cfg.setRoundRobin(false);
                cfg.setRoundRobinIndex(0);
                cfg.setTransferAmount(4);
                for (int i = 0; i < 9; i++) cfg.getFilterContainer().setItem(i, ItemStack.EMPTY);
                for (int i = 0; i < 2; i++) cfg.getUpgradeContainer().setItem(i, ItemStack.EMPTY);
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        saveAllFaces(output, true);
    }

    private void saveAllFaces(ValueOutput output, boolean includeUpgrades) {
        for (Direction dir : Direction.values()) {
            getFaceConfig(dir).save(output.child("Face_" + dir.getName()), includeUpgrades);
        }
    }

    public ItemStack createItemWithData(Block block) {
        ItemStack stack = new ItemStack(block);
        if (level != null) {
            TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            saveAllFaces(out, false);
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
            ValueInput in = net.minecraft.world.level.storage.TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag);
            this.loadAdditional(in);
            setChanged();
        }
    }

    // BFS Search across contiguous ItemPipeBlock / UniversalCableBlock nodes to find TerminalBlockEntity
    @Nullable
    public static TerminalBlockEntity findConnectedTerminal(Level level, BlockPos startPos) {
        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        queue.add(startPos);
        visited.add(startPos);

        int maxSearch = Math.max(128, ServerConfig.getMaxCableNetworkSize());
        int checked = 0;

        while (!queue.isEmpty() && checked < maxSearch) {
            BlockPos current = queue.poll();
            checked++;
            BlockEntity currentBe = level.getBlockEntity(current);
            UniversalCableBlockEntity currentUni = (currentBe instanceof UniversalCableBlockEntity uc) ? uc : null;

            for (Direction dir : Direction.values()) {
                if (currentUni != null && (!currentUni.isItemChannelEnabled(dir) || currentUni.getSideMode(dir) == CableSideMode.DISABLED)) {
                    continue;
                }
                BlockPos neighborPos = current.relative(dir);
                if (visited.contains(neighborPos) || !level.isLoaded(neighborPos)) continue;

                BlockState neighborState = level.getBlockState(neighborPos);
                Block block = neighborState.getBlock();
                if (block instanceof TerminalBlock) {
                    if (level.getBlockEntity(neighborPos) instanceof TerminalBlockEntity terminalBe) {
                        return terminalBe;
                    }
                } else if (block instanceof UniversalCableBlock) {
                    if (level.getBlockEntity(neighborPos) instanceof UniversalCableBlockEntity peerUni
                            && peerUni.isItemChannelEnabled(dir.getOpposite())
                            && peerUni.getSideMode(dir.getOpposite()) != CableSideMode.DISABLED) {
                        visited.add(neighborPos);
                        queue.add(neighborPos);
                    }
                } else if (block instanceof ItemPipeBlock || block instanceof IItemConduitBlock) {
                    visited.add(neighborPos);
                    queue.add(neighborPos);
                }
            }
        }
        return null;
    }

    /**
     * Native NeoForge 26.1.2 Capabilities.Item.BLOCK lookup with vanilla Container fallback.
     */
    @Nullable
    public static ResourceHandler<ItemResource> getItemResourceHandlerAt(Level level, BlockPos pos, Direction side) {
        if (level == null || pos == null || !level.isLoaded(pos)) return null;
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        if (block instanceof ItemPipeBlock || block instanceof UniversalCableBlock || block instanceof IItemConduitBlock) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof IItemConduit || be instanceof DriveBayBlockEntity) {
            return null;
        }
        ResourceHandler<ItemResource> resHandler = level.getCapability(Capabilities.Item.BLOCK, pos, side);
        if (resHandler == null && side != null) {
            resHandler = level.getCapability(Capabilities.Item.BLOCK, pos, null);
        }
        if (resHandler != null) {
            return resHandler;
        }
        if (be instanceof WorldlyContainer worldly) {
            return new WorldlyContainerWrapper(worldly, side);
        }
        if (be instanceof Container container) {
            return VanillaContainerWrapper.of(container);
        }
        return null;
    }

    private NetworkSnapshot discoverNetwork(Level level, BlockPos startPos) {
        Set<BlockPos> visitedPipes = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        List<ItemEndpoint> discoveredEndpoints = new ArrayList<>();
        Set<Long> recordedEndpoints = new HashSet<>();
        Set<BlockPos> activeExtractSources = new HashSet<>();
        TerminalBlockEntity foundTerminal = null;

        queue.add(startPos);
        visitedPipes.add(startPos);

        int maxNodes = Math.max(256, ServerConfig.getMaxCableNetworkSize());
        while (!queue.isEmpty() && visitedPipes.size() < maxNodes) {
            BlockPos currentPipePos = queue.poll();
            BlockEntity currentBe = level.getBlockEntity(currentPipePos);
            ItemPipeBlockEntity currentItemPipe = (currentBe instanceof ItemPipeBlockEntity ip) ? ip : null;
            UniversalCableBlockEntity currentUni = (currentBe instanceof UniversalCableBlockEntity uc) ? uc : null;

            for (Direction dir : Direction.values()) {
                BlockPos neighborPos = currentPipePos.relative(dir);
                if (!level.isLoaded(neighborPos)) continue;

                BlockState neighborState = level.getBlockState(neighborPos);
                Block neighborBlock = neighborState.getBlock();

                if (neighborBlock instanceof ItemPipeBlock) {
                    if (visitedPipes.add(neighborPos)) {
                        queue.add(neighborPos);
                    }
                    continue;
                } else if (neighborBlock instanceof UniversalCableBlock) {
                    BlockEntity neighborBe = level.getBlockEntity(neighborPos);
                    if (neighborBe instanceof UniversalCableBlockEntity uce
                            && uce.isItemChannelEnabled()
                            && uce.getSideMode(dir.getOpposite()) != CableSideMode.DISABLED) {
                        if (visitedPipes.add(neighborPos)) {
                            queue.add(neighborPos);
                        }
                    }
                    continue;
                } else if (neighborBlock instanceof TerminalBlock) {
                    if (foundTerminal == null && level.getBlockEntity(neighborPos) instanceof TerminalBlockEntity tbe) {
                        foundTerminal = tbe;
                    }
                    continue;
                }

                Direction handlerSide = dir.getOpposite();
                ResourceHandler<ItemResource> handler = getItemResourceHandlerAt(level, neighborPos, handlerSide);
                if (handler == null) continue;

                FaceConfig faceCfg = currentItemPipe != null ? currentItemPipe.getFaceConfig(dir) : null;
                PipeMode faceMode;
                if (faceCfg != null) {
                    faceMode = faceCfg.getMode();
                } else if (currentUni != null) {
                    CableSideMode sm = currentUni.getSideMode(dir);
                    faceMode = switch (sm) {
                        case EXTRACT -> PipeMode.EXTRACT;
                        case INSERT -> PipeMode.REQUEST;
                        default -> PipeMode.PASSIVE;
                    };
                } else {
                    faceMode = PipeMode.PASSIVE;
                }

                if (faceMode == PipeMode.EXTRACT) {
                    activeExtractSources.add(neighborPos);
                }

                long endpointKey = neighborPos.asLong() ^ ((long) handlerSide.get3DDataValue() << 32);
                if (recordedEndpoints.add(endpointKey)) {
                    discoveredEndpoints.add(new ItemEndpoint(currentPipePos, dir, faceMode, faceCfg, neighborPos, handlerSide));
                }
            }
        }

        return new NetworkSnapshot(visitedPipes, discoveredEndpoints, activeExtractSources, foundTerminal);
    }

    private boolean canAutomateEndpoint(Level level, BlockPos targetPos, @Nullable TerminalBlockEntity terminal) {
        UUID ownerUuid = terminal != null ? terminal.getOwnerUuid() : null;
        UUID teamId = terminal != null ? terminal.getLockedTeamId() : null;
        return FtbSecurityCompat.canAutomateAcrossPositions(level, this.worldPosition, targetPos, ownerUuid, teamId);
    }

    private void flushInternalBuffer(Level level, NetworkSnapshot snapshot) {
        ItemResource res = this.buffer.getResource(0);
        int amount = (int) Math.min(this.buffer.getAmountAsLong(0), Integer.MAX_VALUE);
        if (res.isEmpty() || amount <= 0) return;

        TerminalBlockEntity terminal = snapshot.connectedTerminal();
        if (terminal != null && terminal.isExternalAutomationAllowed() && canAutomateEndpoint(level, terminal.getBlockPos(), terminal)) {
            ItemStack toInsert = res.toStack(amount);
            int accepted = terminal.insertItemToDrives(toInsert, true);
            if (accepted > 0) {
                int extracted;
                try (Transaction tx = Transaction.open(null)) {
                    extracted = this.buffer.extract(0, res, accepted, tx);
                    if (extracted > 0) {
                        tx.commit();
                    }
                }
                if (extracted > 0) {
                    ItemStack rem = terminal.insertItemToDrivesAndReturnRemainder(res.toStack(extracted));
                    if (!rem.isEmpty()) {
                        try (Transaction refTx = Transaction.open(null)) {
                            int refunded = this.buffer.insert(0, ItemResource.of(rem), rem.getCount(), refTx);
                            if (refunded > 0) {
                                refTx.commit();
                            }
                        }
                    }
                    terminal.consumeOperationEnergy();
                    setChanged();
                    return;
                }
            }
        }

        for (ItemEndpoint ep : snapshot.endpoints()) {
            if (ep.pipeFaceMode() == PipeMode.EXTRACT) continue;
            if (snapshot.activeExtractSourcePositions().contains(ep.handlerPos())) continue;
            if (!canAutomateEndpoint(level, ep.handlerPos(), terminal)) continue;
            if (ep.pipeFaceMode() == PipeMode.REQUEST && ep.pipeFaceConfig() != null && !ep.pipeFaceConfig().shouldTransfer(res.toStack(1))) {
                continue;
            }

            ResourceHandler<ItemResource> dest = ep.getHandler(level);
            if (dest == null) continue;

            int accepted;
            try (Transaction insTx = Transaction.open(null)) {
                accepted = dest.insert(res, amount, insTx);
                if (accepted > 0) {
                    try (Transaction extTx = Transaction.open(insTx)) {
                        int taken = this.buffer.extract(0, res, accepted, extTx);
                        if (taken == accepted) {
                            extTx.commit();
                            insTx.commit();
                            setChanged();
                            return;
                        }
                    }
                }
            }
        }
    }

    public void serverTick(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide()) return;

        int baseInterval = Math.max(1, ServerConfig.getCableTickInterval());
        long gameTime = level.getGameTime();
        NetworkSnapshot sharedSnapshot = null;

        if (this.buffer.getAmountAsLong(0) > 0 && (gameTime % baseInterval == 0)) {
            sharedSnapshot = discoverNetwork(level, this.worldPosition);
            flushInternalBuffer(level, sharedSnapshot);
        }

        // Strict per-face independent execution
        for (Direction face : Direction.values()) {
            FaceConfig cfg = getFaceConfig(face);
            PipeMode faceMode = cfg.getMode();
            if (faceMode == PipeMode.PASSIVE) {
                continue; // Normal / Passive = storage bus & pass-through only
            }

            int speedUpgrades = cfg.getSpeedUpgradeCount();
            int interval = Math.max(1, baseInterval / (1 + speedUpgrades * 2));
            if (gameTime % interval != 0) {
                continue;
            }

            if (sharedSnapshot == null) {
                sharedSnapshot = discoverNetwork(level, this.worldPosition);
            }

            int effectiveTransfer = cfg.getEffectiveTransferAmount();
            if (faceMode == PipeMode.EXTRACT) {
                tickExtractFace(level, face, cfg, effectiveTransfer, sharedSnapshot);
            } else if (faceMode == PipeMode.REQUEST) {
                tickRequestFace(level, face, cfg, effectiveTransfer, sharedSnapshot);
            }
        }
    }

    /**
     * Strict per-face EXTRACT: pulls ONLY from `srcFace` and pushes into Terminal or connected destinations.
     */
    private void tickExtractFace(Level level, Direction srcFace, FaceConfig cfg, int effectiveTransfer, NetworkSnapshot snapshot) {
        BlockPos srcPos = this.worldPosition.relative(srcFace);
        Direction srcHandlerSide = srcFace.getOpposite();
        TerminalBlockEntity terminal = snapshot.connectedTerminal();

        if (terminal != null && !terminal.isExternalAutomationAllowed()) return;
        if (!canAutomateEndpoint(level, srcPos, terminal)) return;

        ResourceHandler<ItemResource> srcHandler = getItemResourceHandlerAt(level, srcPos, srcHandlerSide);
        if (srcHandler == null) return;

        for (int slot = 0; slot < srcHandler.size(); slot++) {
            ItemResource res = srcHandler.getResource(slot);
            if (res.isEmpty()) continue;

            long availableInSlot = srcHandler.getAmountAsLong(slot);
            if (availableInSlot <= 0L) continue;

            ItemStack preview = res.toStack(1);
            if (!cfg.shouldTransfer(preview)) continue;

            int toPull = (int) Math.min(Math.min((long) effectiveTransfer, availableInSlot), preview.getMaxStackSize());
            if (toPull <= 0) continue;

            int simExtracted;
            try (Transaction simTx = Transaction.open(null)) {
                simExtracted = srcHandler.extract(slot, res, toPull, simTx);
            }
            if (simExtracted <= 0) continue;

            // Priority 1: Connected Terminal storage drives & bays
            if (terminal != null && canAutomateEndpoint(level, terminal.getBlockPos(), terminal)) {
                ItemStack simStack = res.toStack(simExtracted);
                int accepted = terminal.insertItemToDrives(simStack, true);
                if (accepted > 0) {
                    int extracted;
                    try (Transaction extTx = Transaction.open(null)) {
                        extracted = srcHandler.extract(slot, res, accepted, extTx);
                        if (extracted > 0) extTx.commit();
                    }
                    if (extracted > 0) {
                        ItemStack rem = terminal.insertItemToDrivesAndReturnRemainder(res.toStack(extracted));
                        if (!rem.isEmpty()) {
                            try (Transaction refTx = Transaction.open(null)) {
                                int refunded = srcHandler.insert(ItemResource.of(rem), rem.getCount(), refTx);
                                if (refunded > 0) refTx.commit();
                            }
                        }
                        terminal.consumeOperationEnergy();
                        setChanged();
                        return;
                    }
                }
            }

            // Priority 2: Connected destination inventories across the network (excluding source & EXTRACT faces)
            List<ItemEndpoint> destinations = new ArrayList<>();
            for (ItemEndpoint ep : snapshot.endpoints()) {
                if (ep.handlerPos().equals(srcPos)) continue;
                if (ep.pipeFaceMode() == PipeMode.EXTRACT) continue;
                if (snapshot.activeExtractSourcePositions().contains(ep.handlerPos())) continue;
                if (ep.pipeFaceMode() == PipeMode.REQUEST && ep.pipeFaceConfig() != null && !ep.pipeFaceConfig().shouldTransfer(preview)) {
                    continue;
                }
                if (!canAutomateEndpoint(level, ep.handlerPos(), terminal)) continue;
                destinations.add(ep);
            }

            if (!destinations.isEmpty()) {
                int numDests = destinations.size();
                int startOffset = cfg.isRoundRobin() ? Math.floorMod(cfg.getRoundRobinIndex(), numDests) : 0;
                for (int step = 0; step < numDests; step++) {
                    int destIndex = (startOffset + step) % numDests;
                    ItemEndpoint destEp = destinations.get(destIndex);
                    ResourceHandler<ItemResource> destHandler = destEp.getHandler(level);
                    if (destHandler == null) continue;

                    int canAccept;
                    try (Transaction simTx = Transaction.open(null)) {
                        canAccept = destHandler.insert(res, simExtracted, simTx);
                    }
                    if (canAccept <= 0) continue;

                    int extracted;
                    try (Transaction extTx = Transaction.open(null)) {
                        extracted = srcHandler.extract(slot, res, canAccept, extTx);
                        if (extracted > 0) extTx.commit();
                    }
                    if (extracted <= 0) continue;

                    int inserted;
                    try (Transaction insTx = Transaction.open(null)) {
                        inserted = destHandler.insert(res, extracted, insTx);
                        if (inserted > 0) insTx.commit();
                    }
                    if (inserted < extracted) {
                        int leftover = extracted - inserted;
                        try (Transaction refTx = Transaction.open(null)) {
                            int refunded = srcHandler.insert(res, leftover, refTx);
                            if (refunded > 0) refTx.commit();
                        }
                    }

                    if (inserted > 0) {
                        if (cfg.isRoundRobin()) {
                            cfg.setRoundRobinIndex((destIndex + 1) % numDests);
                        }
                        setChanged();
                        return;
                    }
                }
            }
        }
    }

    /**
     * Strict per-face REQUEST: inserts ONLY into `destFace`, strictly excluding `destPos` and other REQUEST faces
     * from extraction sources, and checking free space before pulling so full inventories never loop.
     */
    private void tickRequestFace(Level level, Direction destFace, FaceConfig cfg, int effectiveTransfer, NetworkSnapshot snapshot) {
        BlockPos destPos = this.worldPosition.relative(destFace);
        Direction destHandlerSide = destFace.getOpposite();
        TerminalBlockEntity terminal = snapshot.connectedTerminal();

        if (terminal != null && !terminal.isExternalAutomationAllowed()) return;
        if (!canAutomateEndpoint(level, destPos, terminal)) return;

        ResourceHandler<ItemResource> destHandler = getItemResourceHandlerAt(level, destPos, destHandlerSide);
        if (destHandler == null) return;

        // Collect candidate prototypes to request for this face
        List<ItemStack> candidates = new ArrayList<>();
        if (cfg.hasFilter() && !cfg.isBlacklist()) {
            SimpleContainer filters = cfg.getFilterContainer();
            for (int f = 0; f < filters.getContainerSize(); f++) {
                ItemStack fp = filters.getItem(f);
                if (!fp.isEmpty() && cfg.shouldTransfer(fp)) {
                    candidates.add(fp);
                }
            }
        } else {
            boolean hasEmptySlot = false;
            for (int ds = 0; ds < destHandler.size(); ds++) {
                ItemResource existing = destHandler.getResource(ds);
                long amt = destHandler.getAmountAsLong(ds);
                if (existing.isEmpty() || amt <= 0L) {
                    hasEmptySlot = true;
                } else {
                    ItemStack inDest = existing.toStack(1);
                    long cap = Math.min(destHandler.getCapacityAsLong(ds, existing), inDest.getMaxStackSize());
                    if (amt < cap && cfg.shouldTransfer(inDest)) {
                        addUniqueCandidate(candidates, inDest, cfg.isMatchNbt());
                    }
                }
            }
            if (hasEmptySlot && terminal != null) {
                for (ItemStack proto : terminal.getDistinctStoredItemPrototypes()) {
                    if (cfg.shouldTransfer(proto)) {
                        addUniqueCandidate(candidates, proto, cfg.isMatchNbt());
                    }
                }
            }
        }

        // Priority 1: Request from connected Terminal drives & bays
        if (terminal != null && canAutomateEndpoint(level, terminal.getBlockPos(), terminal)) {
            for (ItemStack proto : candidates) {
                ItemResource res = ItemResource.of(proto);
                int maxToRequest = Math.min(effectiveTransfer, proto.getMaxStackSize());
                int canAccept;
                try (Transaction simTx = Transaction.open(null)) {
                    canAccept = destHandler.insert(res, maxToRequest, simTx);
                }
                if (canAccept <= 0) continue;

                int stored = terminal.getStoredItemCount(proto, cfg.isMatchNbt());
                if (stored <= 0) continue;

                int toExtract = Math.min(canAccept, stored);
                if (toExtract <= 0) continue;

                ItemStack extracted = terminal.extractItemFromDrives(proto, toExtract, cfg.isMatchNbt());
                if (extracted.isEmpty()) continue;

                int inserted;
                try (Transaction insTx = Transaction.open(null)) {
                    inserted = destHandler.insert(ItemResource.of(extracted), extracted.getCount(), insTx);
                    if (inserted > 0) insTx.commit();
                }
                if (inserted < extracted.getCount()) {
                    terminal.insertItemToDrives(extracted.copyWithCount(extracted.getCount() - inserted), false);
                }
                if (inserted > 0) {
                    terminal.consumeOperationEnergy();
                    setChanged();
                    return;
                }
            }
        }

        // Priority 2: Request from connected network inventories (strictly excluding destPos & other REQUEST faces)
        List<ItemEndpoint> networkSources = new ArrayList<>();
        for (ItemEndpoint ep : snapshot.endpoints()) {
            if (ep.handlerPos().equals(destPos)) continue;
            if (ep.pipeFaceMode() == PipeMode.REQUEST) continue;
            if (!canAutomateEndpoint(level, ep.handlerPos(), terminal)) continue;
            networkSources.add(ep);
        }
        if (networkSources.isEmpty()) return;

        int numSources = networkSources.size();
        int startOffset = cfg.isRoundRobin() ? Math.floorMod(cfg.getRoundRobinIndex(), numSources) : 0;

        for (int step = 0; step < numSources; step++) {
            int srcIndex = (startOffset + step) % numSources;
            ItemEndpoint srcEp = networkSources.get(srcIndex);
            ResourceHandler<ItemResource> srcHandler = srcEp.getHandler(level);
            if (srcHandler == null) continue;

            for (int ss = 0; ss < srcHandler.size(); ss++) {
                ItemResource res = srcHandler.getResource(ss);
                if (res.isEmpty()) continue;

                long available = srcHandler.getAmountAsLong(ss);
                if (available <= 0L) continue;

                ItemStack inSrc = res.toStack(1);
                if (!cfg.shouldTransfer(inSrc)) continue;

                int toPull = (int) Math.min(Math.min((long) effectiveTransfer, available), inSrc.getMaxStackSize());
                if (toPull <= 0) continue;

                int canAccept;
                try (Transaction simTx = Transaction.open(null)) {
                    canAccept = destHandler.insert(res, toPull, simTx);
                }
                if (canAccept <= 0) continue;

                int extracted;
                try (Transaction extTx = Transaction.open(null)) {
                    extracted = srcHandler.extract(ss, res, canAccept, extTx);
                    if (extracted > 0) extTx.commit();
                }
                if (extracted <= 0) continue;

                int inserted;
                try (Transaction insTx = Transaction.open(null)) {
                    inserted = destHandler.insert(res, extracted, insTx);
                    if (inserted > 0) insTx.commit();
                }
                if (inserted < extracted) {
                    int leftover = extracted - inserted;
                    try (Transaction refTx = Transaction.open(null)) {
                        int refunded = srcHandler.insert(res, leftover, refTx);
                        if (refunded > 0) refTx.commit();
                    }
                }

                if (inserted > 0) {
                    if (cfg.isRoundRobin()) {
                        cfg.setRoundRobinIndex((srcIndex + 1) % numSources);
                    }
                    setChanged();
                    return;
                }
            }
        }
    }

    private static void addUniqueCandidate(List<ItemStack> candidates, ItemStack stack, boolean matchNbt) {
        for (ItemStack c : candidates) {
            if (matchNbt ? ItemStack.isSameItemSameComponents(c, stack) : ItemStack.isSameItem(c, stack)) {
                return;
            }
        }
        candidates.add(stack);
    }

    @Override
    public Component getDisplayName() {
        return Component.literal("Item Pipe Configuration");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ItemPipeMenu(containerId, playerInventory, this, Direction.NORTH);
    }
}
