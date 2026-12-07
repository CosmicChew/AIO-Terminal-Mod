package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.CableSideMode;
import com.cosmicchew.terminalmod.block.FluidPipeBlock;
import com.cosmicchew.terminalmod.block.FluidPipeTier;
import com.cosmicchew.terminalmod.block.TerminalBlock;
import com.cosmicchew.terminalmod.block.UniversalCableBlock;
import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModFluids;
import com.cosmicchew.terminalmod.init.ModTags;
import com.cosmicchew.terminalmod.material.FluidType;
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
import net.minecraft.world.Containers;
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
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;

public class FluidPipeBlockEntity extends BlockEntity implements MenuProvider {
    public static final int BUFFER_CAPACITY = 20_000;

    /**
     * Independent configuration stored per pipe face (Direction).
     * Default mode is PASSIVE ("Normal"), acting as a passive pass-through connection.
     */
    public static final class FaceConfig {
        private PipeMode mode = PipeMode.PASSIVE;
        private int transferAmount = 1000; // in mB (default 1000 mB = 1 bucket)
        private Fluid filterFluid = Fluids.EMPTY;
        private boolean roundRobin = false;
        private int roundRobinIndex = 0;
        private final SimpleContainer upgradeContainer;

        FaceConfig(Runnable onDirty) {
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

        public int getTransferAmount() {
            return transferAmount;
        }

        public void setTransferAmount(int amount) {
            int max = ServerConfig.getFluidPipeTransferRate();
            this.transferAmount = Math.max(100, Math.min(max, amount));
        }

        public Fluid getFilterFluid() {
            return filterFluid;
        }

        public void setFilterFluid(Fluid filterFluid) {
            this.filterFluid = filterFluid != null ? filterFluid : Fluids.EMPTY;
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
            int bonusPerCard = ServerConfig.getFluidPipeStackUpgradeBonus();
            long total = (long) this.transferAmount + (long) stackUpgrades * (long) bonusPerCard;
            return (int) Math.min(Integer.MAX_VALUE / 2, Math.max(100L, total));
        }

        public boolean matchesFilter(FluidResource res) {
            if (res.isEmpty()) return false;
            return this.filterFluid == Fluids.EMPTY || res.getFluid().isSame(this.filterFluid);
        }

        public void save(ValueOutput out, boolean includeUpgrades) {
            out.putInt("Mode", mode.ordinal());
            out.putInt("TransferAmount", transferAmount);
            out.putBoolean("RoundRobin", roundRobin);
            out.putInt("RoundRobinIndex", roundRobinIndex);
            if (filterFluid != Fluids.EMPTY) {
                out.putString("FilterFluid", BuiltInRegistries.FLUID.getKey(filterFluid).toString());
            } else {
                out.putString("FilterFluid", "");
            }
            if (includeUpgrades) {
                NonNullList<ItemStack> upgList = NonNullList.withSize(2, ItemStack.EMPTY);
                for (int i = 0; i < 2; i++) {
                    upgList.set(i, upgradeContainer.getItem(i));
                }
                net.minecraft.world.ContainerHelper.saveAllItems(out.child("Upgrades"), upgList);
            }
        }

        public void load(ValueInput in) {
            this.mode = PipeMode.fromOrdinal(in.getIntOr("Mode", PipeMode.PASSIVE.ordinal()));
            int max = ServerConfig.getFluidPipeTransferRate();
            this.transferAmount = Math.max(100, Math.min(max, in.getIntOr("TransferAmount", 1000)));
            this.roundRobin = in.getBooleanOr("RoundRobin", false);
            this.roundRobinIndex = in.getIntOr("RoundRobinIndex", 0);

            String fluidId = in.getStringOr("FilterFluid", "");
            if (!fluidId.isEmpty()) {
                Identifier parsed = Identifier.tryParse(fluidId);
                this.filterFluid = parsed != null
                        ? BuiltInRegistries.FLUID.get(parsed).map(net.minecraft.core.Holder::value).orElse(Fluids.EMPTY)
                        : Fluids.EMPTY;
            } else {
                this.filterFluid = Fluids.EMPTY;
            }

            NonNullList<ItemStack> upgList = NonNullList.withSize(2, ItemStack.EMPTY);
            net.minecraft.world.ContainerHelper.loadAllItems(in.childOrEmpty("Upgrades"), upgList);
            for (int i = 0; i < 2; i++) {
                upgradeContainer.setItem(i, upgList.get(i));
            }
        }

        public CompoundTag toSyncTag(BlockPos pipePos, Direction face) {
            CompoundTag tag = new CompoundTag();
            tag.putLong("PipePos", pipePos.asLong());
            tag.putInt("Face", face.get3DDataValue());
            tag.putInt("Mode", mode.ordinal());
            tag.putInt("TransferAmount", transferAmount);
            tag.putBoolean("RoundRobin", roundRobin);
            if (filterFluid != Fluids.EMPTY) {
                tag.putString("FilterFluid", BuiltInRegistries.FLUID.getKey(filterFluid).toString());
            } else {
                tag.putString("FilterFluid", "");
            }
            return tag;
        }
    }

    public record FluidEndpoint(
            BlockPos pipePos,
            Direction pipeFace,
            PipeMode pipeFaceMode,
            @Nullable FaceConfig pipeFaceConfig,
            BlockPos handlerPos,
            Direction handlerSide,
            boolean isConsumerOnly,
            boolean isTerminal
    ) {
        @Nullable
        public ResourceHandler<FluidResource> getHandler(Level level) {
            return FluidPipeBlockEntity.getFluidResourceHandlerAt(level, handlerPos, handlerSide);
        }
    }

    private record NetworkSnapshot(
            Set<BlockPos> visitedPipes,
            List<FluidEndpoint> endpoints,
            Set<BlockPos> activeExtractSourcePositions,
            @Nullable TerminalBlockEntity terminal
    ) {}

    private final EnumMap<Direction, FaceConfig> faceConfigs = new EnumMap<>(Direction.class);

    // Internal transit buffer (used when external pipes/pumps/Universal Cables push into this Fluid Pipe)
    private FluidResource bufferedFluid = FluidResource.EMPTY;
    private int bufferedAmount = 0;

    private final ResourceHandler<FluidResource> pipeResourceHandler = new ResourceHandler<>() {
        @Override
        public int size() {
            return 1;
        }

        @Override
        public FluidResource getResource(int index) {
            return (index == 0 && bufferedAmount > 0) ? bufferedFluid : FluidResource.EMPTY;
        }

        @Override
        public long getAmountAsLong(int index) {
            return index == 0 ? bufferedAmount : 0L;
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            return index == 0 ? getEffectiveBufferCapacity() : 0L;
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            if (index != 0 || resource.isEmpty()) return false;
            if (!canTransportFluid(resource)) return false;
            return bufferedFluid.isEmpty() || bufferedAmount <= 0 || bufferedFluid.equals(resource);
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (index != 0 || resource.isEmpty() || amount <= 0) return 0;
            if (!canTransportFluid(resource)) return 0;
            if (!bufferedFluid.isEmpty() && bufferedAmount > 0 && !bufferedFluid.equals(resource)) return 0;

            int cap = getEffectiveBufferCapacity();
            int space = Math.max(0, cap - bufferedAmount);
            int toInsert = Math.min(amount, Math.min(space, cap));
            if (toInsert <= 0) return 0;

            new RootCommitJournal(() -> {
                bufferedFluid = resource;
                bufferedAmount += toInsert;
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int insert(FluidResource resource, int amount, TransactionContext transaction) {
            return insert(0, resource, amount, transaction);
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (index != 0 || resource.isEmpty() || bufferedFluid.isEmpty() || bufferedAmount <= 0 || amount <= 0) return 0;
            if (!bufferedFluid.equals(resource)) return 0;

            int toExtract = Math.min(amount, bufferedAmount);
            if (toExtract <= 0) return 0;

            new RootCommitJournal(() -> {
                bufferedAmount -= toExtract;
                if (bufferedAmount <= 0) {
                    bufferedAmount = 0;
                    bufferedFluid = FluidResource.EMPTY;
                }
                setChanged();
            }).updateSnapshots(transaction);
            return toExtract;
        }

        @Override
        public int extract(FluidResource resource, int amount, TransactionContext transaction) {
            return extract(0, resource, amount, transaction);
        }
    };

    public FluidPipeBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.FLUID_PIPE_BLOCK_ENTITY.get(), pos, blockState);
        for (Direction dir : Direction.values()) {
            faceConfigs.put(dir, new FaceConfig(this::setChanged));
        }
    }

    public FaceConfig getFaceConfig(Direction face) {
        Direction safe = face != null ? face : Direction.NORTH;
        return faceConfigs.computeIfAbsent(safe, d -> new FaceConfig(this::setChanged));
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

    public FluidPipeTier getTier() {
        return (getBlockState().getBlock() instanceof FluidPipeBlock fpb) ? fpb.getTier() : FluidPipeTier.BASIC;
    }

    public static boolean isSteamFluid(FluidResource res) {
        if (res == null || res.isEmpty()) return false;
        Fluid f = res.getFluid();
        return f == ModFluids.SOURCES.get(FluidType.STEAM).get()
                || f.defaultFluidState().is(ModTags.Fluids.commonFluidTag("steam"));
    }

    public boolean canTransportFluid(FluidResource res) {
        if (res == null || res.isEmpty()) return false;
        return getTier().isSteamPipe() ? isSteamFluid(res) : !isSteamFluid(res);
    }

    public int getEffectiveTransferAmount(Direction face) {
        return Math.max(getTier().getTransferRate(), getFaceConfig(face).getEffectiveTransferAmount());
    }

    public int getEffectiveBufferCapacity() {
        int max = Math.max(BUFFER_CAPACITY, Math.max(getTier().getBufferCapacity(), ServerConfig.getFluidPipeTransferRate()));
        for (Direction dir : Direction.values()) {
            max = Math.max(max, getEffectiveTransferAmount(dir));
        }
        return max;
    }

    public PipeMode getMode(Direction face) {
        return getFaceConfig(face).getMode();
    }

    public void setMode(Direction face, PipeMode mode) {
        getFaceConfig(face).setMode(mode);
        setChanged();
    }

    public int getTransferAmount(Direction face) {
        return getFaceConfig(face).getTransferAmount();
    }

    public void setTransferAmount(Direction face, int amount) {
        getFaceConfig(face).setTransferAmount(amount);
        setChanged();
    }

    public Fluid getFilterFluid(Direction face) {
        return getFaceConfig(face).getFilterFluid();
    }

    public void setFilterFluid(Direction face, Fluid fluid) {
        getFaceConfig(face).setFilterFluid(fluid);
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
            SimpleContainer container = getFaceConfig(dir).getUpgradeContainer();
            Containers.dropContents(level, pos, container);
        }
    }

    public void invalidateTopology() {
        // Live BFS discovery is used on each transfer tick so topology is never stale.
    }

    public ResourceHandler<FluidResource> getFluidResourceHandler(@Nullable Direction side) {
        return this.pipeResourceHandler;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("gui.aioterminalmod.fluid_pipe");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new FluidPipeMenu(containerId, playerInventory, this, Direction.NORTH);
    }

    public void openMenu(Player player, Direction face) {
        Direction targetFace = face != null ? face : Direction.NORTH;
        if (player instanceof IPlayerExtension neoforgePlayer && !player.level().isClientSide()) {
            CompoundTag syncTag = getFaceConfig(targetFace).toSyncTag(getBlockPos(), targetFace);
            MenuProvider faceProvider = new MenuProvider() {
                @Override
                public Component getDisplayName() {
                    return FluidPipeBlockEntity.this.getDisplayName();
                }

                @Override
                public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player p) {
                    return new FluidPipeMenu(containerId, playerInventory, FluidPipeBlockEntity.this, targetFace);
                }
            };
            neoforgePlayer.openMenu(faceProvider, buffer -> buffer.writeNbt(syncTag));
        }
    }

    public CompoundTag createFullSyncTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("PipePos", getBlockPos().asLong());
        for (Direction dir : Direction.values()) {
            FaceConfig cfg = getFaceConfig(dir);
            CompoundTag faceTag = new CompoundTag();
            faceTag.putInt("Mode", cfg.getMode().ordinal());
            faceTag.putInt("TransferAmount", cfg.getTransferAmount());
            faceTag.putBoolean("RoundRobin", cfg.isRoundRobin());
            faceTag.putString("FilterFluid", cfg.getFilterFluid() != Fluids.EMPTY
                    ? BuiltInRegistries.FLUID.getKey(cfg.getFilterFluid()).toString()
                    : "");
            tag.put("Face_" + dir.getName(), faceTag);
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

        for (Direction dir : Direction.values()) {
            FaceConfig cfg = getFaceConfig(dir);
            String key = "Face_" + dir.getName();
            var childOpt = input.child(key);
            if (childOpt.isPresent()) {
                cfg.load(childOpt.get());
            } else {
                // Default to Normal (PASSIVE) if no per-face data is present
                cfg.setMode(PipeMode.PASSIVE);
                cfg.setTransferAmount(1000);
                cfg.setRoundRobin(false);
                cfg.setRoundRobinIndex(0);
                cfg.setFilterFluid(Fluids.EMPTY);
                for (int i = 0; i < 2; i++) {
                    cfg.getUpgradeContainer().setItem(i, ItemStack.EMPTY);
                }
            }
        }

        String bufId = input.getStringOr("BufferedFluid", "");
        int bufAmt = input.getIntOr("BufferedAmount", 0);
        if (!bufId.isEmpty() && bufAmt > 0) {
            Identifier parsed = Identifier.tryParse(bufId);
            Fluid f = parsed != null
                    ? BuiltInRegistries.FLUID.get(parsed).map(net.minecraft.core.Holder::value).orElse(Fluids.EMPTY)
                    : Fluids.EMPTY;
            if (f != Fluids.EMPTY) {
                this.bufferedFluid = FluidResource.of(f);
                this.bufferedAmount = Math.min(bufAmt, getEffectiveBufferCapacity());
            } else {
                this.bufferedFluid = FluidResource.EMPTY;
                this.bufferedAmount = 0;
            }
        } else {
            this.bufferedFluid = FluidResource.EMPTY;
            this.bufferedAmount = 0;
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        saveAllFaces(output, true);
        if (!bufferedFluid.isEmpty() && bufferedAmount > 0) {
            output.putString("BufferedFluid", BuiltInRegistries.FLUID.getKey(bufferedFluid.getFluid()).toString());
            output.putInt("BufferedAmount", bufferedAmount);
        }
    }

    private void saveAllFaces(ValueOutput output, boolean includeUpgrades) {
        for (Direction dir : Direction.values()) {
            FaceConfig cfg = getFaceConfig(dir);
            cfg.save(output.child("Face_" + dir.getName()), includeUpgrades);
        }
    }

    public ItemStack createItemWithData(Block block) {
        ItemStack stack = new ItemStack(block);
        if (level != null) {
            net.minecraft.util.ProblemReporter reporter = net.minecraft.util.ProblemReporter.DISCARDING;
            net.minecraft.world.level.storage.TagValueOutput out =
                    net.minecraft.world.level.storage.TagValueOutput.createWithContext(reporter, level.registryAccess());
            // Upgrades are dropped separately by WrenchItem/block removal; persist all 6 per-face settings cleanly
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
            net.minecraft.util.ProblemReporter reporter = net.minecraft.util.ProblemReporter.DISCARDING;
            net.minecraft.world.level.storage.ValueInput in =
                    net.minecraft.world.level.storage.TagValueInput.create(reporter, level.registryAccess(), tag);
            this.loadAdditional(in);
            setChanged();
        }
    }

    /**
     * Network BFS traversal: finds any Terminal Block connected through contiguous fluid pipes / universal cables.
     */
    public static TerminalBlockEntity findConnectedTerminal(Level level, BlockPos startPos) {
        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        queue.add(startPos);
        visited.add(startPos);

        int maxSearch = Math.max(128, ServerConfig.getMaxCableNetworkSize());
        while (!queue.isEmpty() && maxSearch-- > 0) {
            BlockPos current = queue.poll();
            for (Direction dir : Direction.values()) {
                BlockPos neighbor = current.relative(dir);
                if (visited.contains(neighbor) || !level.isLoaded(neighbor)) continue;

                BlockState neighborState = level.getBlockState(neighbor);
                Block block = neighborState.getBlock();

                if (block instanceof TerminalBlock) {
                    BlockEntity be = level.getBlockEntity(neighbor);
                    if (be instanceof TerminalBlockEntity terminalBe) {
                        return terminalBe;
                    }
                } else if (block instanceof FluidPipeBlock || block instanceof UniversalCableBlock) {
                    visited.add(neighbor);
                    queue.add(neighbor);
                }
            }
        }
        return null;
    }

    /**
     * Universal Pipe style native NeoForge capability lookup (Capabilities.Fluid.BLOCK).
     */
    @Nullable
    public static ResourceHandler<FluidResource> getFluidResourceHandlerAt(Level level, BlockPos pos, @Nullable Direction side) {
        if (level == null || pos == null || !level.isLoaded(pos)) return null;
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        if (block instanceof FluidPipeBlock || block instanceof UniversalCableBlock) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof DriveBayBlockEntity) {
            return null;
        }
        ResourceHandler<FluidResource> handler = level.getCapability(Capabilities.Fluid.BLOCK, pos, side);
        if (handler == null && side != null) {
            handler = level.getCapability(Capabilities.Fluid.BLOCK, pos, null);
        }
        return handler;
    }

    private static boolean isConsumerOnlyBlock(@Nullable BlockEntity be) {
        return be instanceof FluidGeneratorBlockEntity
                || be instanceof BasicCrusherBlockEntity
                || be instanceof InductionCrusherBlockEntity;
    }

    private static boolean isSameMultiblockTank(Level level, BlockPos a, BlockPos b) {
        if (a.equals(b)) return true;
        if (level.getBlockEntity(a) instanceof FluidTankBlockEntity tankA
                && level.getBlockEntity(b) instanceof FluidTankBlockEntity tankB) {
            return tankA.getControllerPos().equals(tankB.getControllerPos());
        }
        return false;
    }

    /**
     * Live BFS across connected Fluid Pipes and Universal Cables (ordered nearest-first).
     * Captures the per-face PipeMode of each Fluid Pipe face that touches an external fluid handler.
     */
    private NetworkSnapshot discoverNetwork(Level level, BlockPos startPos) {
        Set<BlockPos> visitedPipes = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        List<FluidEndpoint> discoveredEndpoints = new ArrayList<>();
        Set<Long> recordedEndpoints = new HashSet<>();
        Set<BlockPos> activeExtractSources = new HashSet<>();
        TerminalBlockEntity foundTerminal = null;

        queue.add(startPos);
        visitedPipes.add(startPos);

        int maxNodes = Math.max(256, ServerConfig.getMaxCableNetworkSize());
        while (!queue.isEmpty() && visitedPipes.size() < maxNodes) {
            BlockPos currentPipePos = queue.poll();
            BlockEntity currentBe = level.getBlockEntity(currentPipePos);
            FluidPipeBlockEntity currentFluidPipe = (currentBe instanceof FluidPipeBlockEntity fp) ? fp : null;
            UniversalCableBlockEntity currentUni = (currentBe instanceof UniversalCableBlockEntity uc) ? uc : null;

            for (Direction dir : Direction.values()) {
                if (currentUni != null && (!currentUni.isFluidChannelEnabled(dir) || currentUni.getSideMode(dir) == CableSideMode.DISABLED)) {
                    continue;
                }
                BlockPos neighborPos = currentPipePos.relative(dir);
                if (!level.isLoaded(neighborPos)) continue;

                BlockState neighborState = level.getBlockState(neighborPos);
                Block neighborBlock = neighborState.getBlock();

                // 1. Traverse across contiguous Fluid Pipes (matching steam vs liquid network) and fluid-enabled Universal Cables
                if (neighborBlock instanceof FluidPipeBlock neighborPipe) {
                    if (neighborPipe.getTier().isSteamPipe() == this.getTier().isSteamPipe()
                            && visitedPipes.add(neighborPos)) {
                        queue.add(neighborPos);
                    }
                    continue;
                } else if (neighborBlock instanceof UniversalCableBlock) {
                    if (this.getTier().isSteamPipe()) {
                        continue;
                    }
                    BlockEntity neighborBe = level.getBlockEntity(neighborPos);
                    if (neighborBe instanceof UniversalCableBlockEntity uce
                            && uce.isFluidChannelEnabled(dir.getOpposite())
                            && uce.getSideMode(dir.getOpposite()) != CableSideMode.DISABLED) {
                        if (visitedPipes.add(neighborPos)) {
                            queue.add(neighborPos);
                        }
                    }
                    continue;
                }

                // 2. Non-conduit neighbor: check native Capabilities.Fluid.BLOCK
                Direction handlerSide = dir.getOpposite();
                ResourceHandler<FluidResource> handler = getFluidResourceHandlerAt(level, neighborPos, handlerSide);
                if (handler == null) continue;

                BlockEntity be = level.getBlockEntity(neighborPos);
                boolean isConsumerOnly = isConsumerOnlyBlock(be);
                boolean isTerminal = (be instanceof TerminalBlockEntity);
                if (isTerminal && foundTerminal == null) {
                    foundTerminal = (TerminalBlockEntity) be;
                }

                FaceConfig faceCfg = currentFluidPipe != null ? currentFluidPipe.getFaceConfig(dir) : null;
                PipeMode faceMode;
                if (faceCfg != null) {
                    faceMode = faceCfg.getMode();
                } else if (currentUni != null) {
                    faceMode = switch (currentUni.getSideMode(dir)) {
                        case EXTRACT -> PipeMode.EXTRACT;
                        case INSERT -> PipeMode.REQUEST;
                        default -> PipeMode.PASSIVE;
                    };
                } else {
                    faceMode = PipeMode.PASSIVE;
                }

                // Any block whose touching pipe face is explicitly set to EXTRACT is an active source
                if (faceMode == PipeMode.EXTRACT) {
                    activeExtractSources.add(neighborPos);
                    if (be instanceof FluidTankBlockEntity tankBe) {
                        activeExtractSources.add(tankBe.getControllerPos());
                    }
                }

                long endpointKey = neighborPos.asLong() ^ ((long) handlerSide.get3DDataValue() << 32);
                if (recordedEndpoints.add(endpointKey)) {
                    discoveredEndpoints.add(new FluidEndpoint(
                            currentPipePos,
                            dir,
                            faceMode,
                            faceCfg,
                            neighborPos,
                            handlerSide,
                            isConsumerOnly,
                            isTerminal
                    ));
                }
            }
        }

        return new NetworkSnapshot(visitedPipes, discoveredEndpoints, activeExtractSources, foundTerminal);
    }

    private boolean canAutomateEndpoint(Level level, BlockPos targetPos, @Nullable TerminalBlockEntity terminal) {
        java.util.UUID ownerUuid = terminal != null ? terminal.getOwnerUuid() : null;
        java.util.UUID teamId = terminal != null ? terminal.getLockedTeamId() : null;
        return com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat.canAutomateAcrossPositions(
                level, this.worldPosition, targetPos, ownerUuid, teamId);
    }

    private static boolean isBlockedActiveSource(Level level, BlockPos destPos, Set<BlockPos> activeExtractSources) {
        if (activeExtractSources.contains(destPos)) return true;
        if (level.getBlockEntity(destPos) instanceof FluidTankBlockEntity tankBe) {
            return activeExtractSources.contains(tankBe.getControllerPos());
        }
        return false;
    }

    private List<FluidEndpoint> orderDestinations(List<FluidEndpoint> endpoints) {
        List<FluidEndpoint> ordered = new ArrayList<>(endpoints.size());
        // Tier 1: Faces explicitly in REQUEST mode or pure consumers (Fluid Generators, Crushers)
        for (FluidEndpoint ep : endpoints) {
            if (ep.pipeFaceMode() == PipeMode.REQUEST || ep.isConsumerOnly()) {
                ordered.add(ep);
            }
        }
        // Tier 2: Central storage (Terminal Blocks)
        for (FluidEndpoint ep : endpoints) {
            if (ep.pipeFaceMode() != PipeMode.REQUEST && !ep.isConsumerOnly() && ep.isTerminal()) {
                ordered.add(ep);
            }
        }
        // Tier 3: Other passive fluid tanks / modded containers
        for (FluidEndpoint ep : endpoints) {
            if (ep.pipeFaceMode() != PipeMode.REQUEST && !ep.isConsumerOnly() && !ep.isTerminal()) {
                ordered.add(ep);
            }
        }
        return ordered;
    }

    /**
     * Fast pre-check before any extraction for a REQUEST face:
     * returns false immediately if the adjacent destination has 0 remaining free space.
     */
    private static boolean hasAnyFreeSpace(Level level, BlockPos destPos, ResourceHandler<FluidResource> destHandler) {
        BlockEntity destBe = level.getBlockEntity(destPos);
        if (destBe instanceof FluidTankBlockEntity destTank) {
            FluidTankBlockEntity ctrl = destTank.getController();
            if (ctrl == null) ctrl = destTank;
            return (ctrl.getCapacity() - ctrl.getStoredAmount()) > 0L;
        }
        if (destBe instanceof TerminalBlockEntity) {
            return true; // Terminal capacity is aggregated across drives; checked per candidate fluid below
        }
        int slots = destHandler.size();
        for (int i = 0; i < slots; i++) {
            FluidResource existing = destHandler.getResource(i);
            long cap = destHandler.getCapacityAsLong(i, existing);
            long amt = destHandler.getAmountAsLong(i);
            if (existing.isEmpty() || cap <= 0L || (cap - amt) > 0L) {
                return true;
            }
        }
        return false;
    }

    /**
     * Exact remaining free space (maxCapacity - currentAmount) in the destination for a specific fluid.
     * Returns 0 if the destination is full or incompatible with candidateRes.
     */
    private static long computeExactFreeSpace(Level level, BlockPos destPos, ResourceHandler<FluidResource> destHandler, FluidResource candidateRes) {
        if (candidateRes.isEmpty()) return 0L;

        BlockEntity destBe = level.getBlockEntity(destPos);
        if (destBe instanceof FluidTankBlockEntity destTank) {
            FluidTankBlockEntity ctrl = destTank.getController();
            if (ctrl == null) ctrl = destTank;
            if (!destHandler.isValid(0, candidateRes)) {
                return 0L;
            }
            return Math.max(0L, ctrl.getCapacity() - ctrl.getStoredAmount());
        }

        if (destBe instanceof TerminalBlockEntity) {
            try (Transaction simTx = Transaction.open(null)) {
                return Math.max(0L, destHandler.insert(candidateRes, Integer.MAX_VALUE / 2, simTx));
            }
        }

        long totalFree = 0L;
        int slots = destHandler.size();
        for (int i = 0; i < slots; i++) {
            if (!destHandler.isValid(i, candidateRes)) continue;
            FluidResource existing = destHandler.getResource(i);
            long amt = destHandler.getAmountAsLong(i);
            if (!existing.isEmpty() && amt > 0L && !existing.equals(candidateRes)) continue;
            long cap = destHandler.getCapacityAsLong(i, candidateRes);
            if (cap > amt) {
                totalFree += (cap - amt);
            }
        }
        return totalFree;
    }

    private void flushInternalBuffer(Level level) {
        if (this.bufferedFluid.isEmpty() || this.bufferedAmount <= 0) return;

        NetworkSnapshot snapshot = discoverNetwork(level, this.worldPosition);
        if (snapshot.endpoints().isEmpty()) return;

        List<FluidEndpoint> orderedDests = orderDestinations(snapshot.endpoints());
        int budget = Math.min(this.bufferedAmount, getEffectiveBufferCapacity());

        for (FluidEndpoint ep : orderedDests) {
            if (budget <= 0 || this.bufferedAmount <= 0) break;
            if (ep.pipeFaceMode() == PipeMode.EXTRACT) continue;
            if (isBlockedActiveSource(level, ep.handlerPos(), snapshot.activeExtractSourcePositions())) continue;
            if (!canAutomateEndpoint(level, ep.handlerPos(), snapshot.terminal())) continue;
            if (ep.pipeFaceMode() == PipeMode.REQUEST && ep.pipeFaceConfig() != null && !ep.pipeFaceConfig().matchesFilter(this.bufferedFluid)) {
                continue;
            }

            ResourceHandler<FluidResource> target = ep.getHandler(level);
            if (target == null) continue;

            long freeSpace = computeExactFreeSpace(level, ep.handlerPos(), target, this.bufferedFluid);
            if (freeSpace <= 0L) continue;

            int toInsert = (int) Math.min((long) budget, freeSpace);
            try (Transaction tx = Transaction.open(null)) {
                int inserted = target.insert(this.bufferedFluid, toInsert, tx);
                if (inserted > 0) {
                    tx.commit();
                    this.bufferedAmount -= inserted;
                    budget -= inserted;
                    if (this.bufferedAmount <= 0) {
                        this.bufferedAmount = 0;
                        this.bufferedFluid = FluidResource.EMPTY;
                    }
                    setChanged();
                }
            }
        }
    }

    public void serverTick(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide()) return;

        int baseInterval = Math.max(1, ServerConfig.getCableTickInterval());
        long gameTime = level.getGameTime();

        if (!this.bufferedFluid.isEmpty() && this.bufferedAmount > 0 && (gameTime % baseInterval == 0)) {
            flushInternalBuffer(level);
        }

        // Execute each face strictly independently using its own Mode, Filter, Routing, Rate, and Upgrades
        NetworkSnapshot sharedSnapshot = null;
        boolean steamPipe = getTier().isSteamPipe();
        for (Direction face : Direction.values()) {
            FaceConfig cfg = getFaceConfig(face);
            PipeMode faceMode = cfg.getMode();
            boolean autoExtractSteam = false;
            if (faceMode == PipeMode.PASSIVE) {
                if (steamPipe) {
                    BlockEntity adjBe = level.getBlockEntity(this.worldPosition.relative(face));
                    if (adjBe instanceof ReactorSteamPortBlockEntity
                            || adjBe instanceof ReactorPortBlockEntity
                            || adjBe instanceof NuclearReactorBlockEntity) {
                        autoExtractSteam = true;
                    }
                }
                if (!autoExtractSteam) {
                    continue; // Normal = passive pass-through only
                }
            }

            int speedUpgrades = cfg.getSpeedUpgradeCount();
            int interval = Math.max(1, baseInterval / (1 + speedUpgrades * 2));
            if (gameTime % interval != 0) {
                continue;
            }

            int effectiveRate = getEffectiveTransferAmount(face);
            if (faceMode == PipeMode.EXTRACT || autoExtractSteam) {
                if (sharedSnapshot == null) {
                    sharedSnapshot = discoverNetwork(level, this.worldPosition);
                }
                tickExtractFace(level, face, cfg, effectiveRate, sharedSnapshot);
            } else if (faceMode == PipeMode.REQUEST) {
                if (sharedSnapshot == null) {
                    sharedSnapshot = discoverNetwork(level, this.worldPosition);
                }
                tickRequestFace(level, face, cfg, effectiveRate, sharedSnapshot);
            }
        }
    }

    /**
     * Strict per-face EXTRACT execution:
     * Pulls ONLY from the adjacent block on `srcFace` and pushes into other connected pipes/destinations.
     */
    private void tickExtractFace(Level level, Direction srcFace, FaceConfig cfg, int effectiveRate, NetworkSnapshot snapshot) {
        BlockPos srcPos = this.worldPosition.relative(srcFace);
        if (!canAutomateEndpoint(level, srcPos, snapshot.terminal())) return;
        Direction srcHandlerSide = srcFace.getOpposite();
        ResourceHandler<FluidResource> srcHandler = getFluidResourceHandlerAt(level, srcPos, srcHandlerSide);
        if (srcHandler == null) return;

        List<FluidEndpoint> destinations = orderDestinations(snapshot.endpoints());
        if (destinations.isEmpty()) return;

        int numDests = destinations.size();
        int remainingRateBudget = effectiveRate;

        for (int slot = 0; slot < srcHandler.size() && remainingRateBudget > 0; slot++) {
            FluidResource res = srcHandler.getResource(slot);
            if (res.isEmpty()) continue;

            long availableInSlot = srcHandler.getAmountAsLong(slot);
            if (availableInSlot <= 0L) continue;

            if (!canTransportFluid(res)) continue;
            if (!cfg.matchesFilter(res)) continue;

            int maxPull = (int) Math.min(availableInSlot, remainingRateBudget);
            if (maxPull <= 0) continue;

            int simExtracted;
            try (Transaction simTx = Transaction.open(null)) {
                simExtracted = srcHandler.extract(slot, res, maxPull, simTx);
            }
            if (simExtracted <= 0) continue;

            int slotBudget = simExtracted;
            int totalMovedFromSlot = 0;
            int startOffset = cfg.isRoundRobin() ? Math.floorMod(cfg.getRoundRobinIndex(), numDests) : 0;

            for (int step = 0; step < numDests && slotBudget > 0; step++) {
                int destIndex = (startOffset + step) % numDests;
                FluidEndpoint destEp = destinations.get(destIndex);

                // Never push back into the source block or any block of the same multiblock tank
                if (isSameMultiblockTank(level, srcPos, destEp.handlerPos())) {
                    continue;
                }
                // Never push into a face configured as EXTRACT or into an active EXTRACT source
                if (destEp.pipeFaceMode() == PipeMode.EXTRACT) {
                    continue;
                }
                if (isBlockedActiveSource(level, destEp.handlerPos(), snapshot.activeExtractSourcePositions())) {
                    continue;
                }
                if (!canAutomateEndpoint(level, destEp.handlerPos(), snapshot.terminal())) {
                    continue;
                }
                // If destination face is configured as REQUEST with a filter, respect its filter
                if (destEp.pipeFaceMode() == PipeMode.REQUEST && destEp.pipeFaceConfig() != null && !destEp.pipeFaceConfig().matchesFilter(res)) {
                    continue;
                }

                ResourceHandler<FluidResource> destHandler = destEp.getHandler(level);
                if (destHandler == null) continue;

                long freeSpace = computeExactFreeSpace(level, destEp.handlerPos(), destHandler, res);
                if (freeSpace <= 0L) continue;

                int clampedDesired = (int) Math.min((long) slotBudget, freeSpace);
                if (clampedDesired <= 0) continue;

                int canAccept;
                try (Transaction simTx = Transaction.open(null)) {
                    canAccept = destHandler.insert(res, clampedDesired, simTx);
                }
                if (canAccept <= 0) continue;

                int toMove = Math.min(clampedDesired, canAccept);
                int extracted;
                try (Transaction extTx = Transaction.open(null)) {
                    extracted = srcHandler.extract(slot, res, toMove, extTx);
                    if (extracted > 0) {
                        extTx.commit();
                    }
                }
                if (extracted <= 0) break;

                int inserted;
                try (Transaction insTx = Transaction.open(null)) {
                    inserted = destHandler.insert(res, extracted, insTx);
                    if (inserted > 0) {
                        insTx.commit();
                    }
                }

                if (inserted < extracted) {
                    int leftover = extracted - inserted;
                    try (Transaction refTx = Transaction.open(null)) {
                        int refunded = srcHandler.insert(res, leftover, refTx);
                        if (refunded > 0) {
                            refTx.commit();
                        }
                    }
                }

                if (inserted > 0) {
                    totalMovedFromSlot += inserted;
                    slotBudget -= inserted;
                    remainingRateBudget -= inserted;
                    if (cfg.isRoundRobin()) {
                        cfg.setRoundRobinIndex((destIndex + 1) % numDests);
                        break;
                    }
                }
            }

            if (totalMovedFromSlot > 0) {
                setChanged();
                if (cfg.isRoundRobin()) {
                    return;
                }
            }
        }
    }

    /**
     * Strict per-face REQUEST execution:
     * 1. Targets ONLY the adjacent block on `destFace`.
     * 2. Checks remaining free space FIRST — if full (remainingSpace == 0), returns immediately with zero extraction.
     * 3. Strictly excludes `destPos` and its entire Multiblock Fluid Tank structure from source candidates.
     * 4. Continuously pulls up to Math.min(effectiveRate, remainingSpace) every transfer tick until full.
     */
    private void tickRequestFace(Level level, Direction destFace, FaceConfig cfg, int effectiveRate, NetworkSnapshot snapshot) {
        BlockPos destPos = this.worldPosition.relative(destFace);
        if (!canAutomateEndpoint(level, destPos, snapshot.terminal())) return;
        Direction destHandlerSide = destFace.getOpposite();
        ResourceHandler<FluidResource> destHandler = getFluidResourceHandlerAt(level, destPos, destHandlerSide);
        if (destHandler == null) return;

        // Fast zero-space guard: if the adjacent tank is already full, do nothing
        if (!hasAnyFreeSpace(level, destPos, destHandler)) {
            return;
        }

        // Collect valid sources across the network, strictly excluding destination & its multiblock tank
        List<FluidEndpoint> networkSources = new ArrayList<>();
        for (FluidEndpoint ep : snapshot.endpoints()) {
            if (ep.isConsumerOnly()) continue;
            // Strict self / multiblock exclusion: never pull from the destination tank itself
            if (isSameMultiblockTank(level, ep.handlerPos(), destPos)) continue;
            // Never pull out of another face explicitly configured as REQUEST
            if (ep.pipeFaceMode() == PipeMode.REQUEST) continue;
            if (!canAutomateEndpoint(level, ep.handlerPos(), snapshot.terminal())) continue;
            networkSources.add(ep);
        }
        if (networkSources.isEmpty()) return;

        int numSources = networkSources.size();
        int remainingRateBudget = effectiveRate;
        boolean movedAny = false;
        int startOffset = cfg.isRoundRobin() ? Math.floorMod(cfg.getRoundRobinIndex(), numSources) : 0;

        for (int step = 0; step < numSources && remainingRateBudget > 0; step++) {
            int srcIndex = (startOffset + step) % numSources;
            FluidEndpoint srcEp = networkSources.get(srcIndex);
            ResourceHandler<FluidResource> srcHandler = srcEp.getHandler(level);
            if (srcHandler == null) continue;

            for (int slot = 0; slot < srcHandler.size() && remainingRateBudget > 0; slot++) {
                FluidResource res = srcHandler.getResource(slot);
                if (res.isEmpty()) continue;

                long availableInSlot = srcHandler.getAmountAsLong(slot);
                if (availableInSlot <= 0L) continue;

                if (!canTransportFluid(res)) continue;
            if (!cfg.matchesFilter(res)) continue;

                // Exact remaining free space for this specific fluid (maxCapacity - currentAmount)
                long remainingSpace = computeExactFreeSpace(level, destPos, destHandler, res);
                if (remainingSpace <= 0L) continue;

                // Strictly clamp requested pull to Math.min(remainingRateBudget, remainingSpace)
                int maxPull = (int) Math.min(Math.min((long) remainingRateBudget, remainingSpace), availableInSlot);
                if (maxPull <= 0) continue;

                int canAccept;
                try (Transaction simTx = Transaction.open(null)) {
                    canAccept = destHandler.insert(res, maxPull, simTx);
                }
                if (canAccept <= 0) continue;

                int targetAmount = Math.min(maxPull, canAccept);
                int simExtract;
                try (Transaction simTx = Transaction.open(null)) {
                    simExtract = srcHandler.extract(slot, res, targetAmount, simTx);
                }
                if (simExtract <= 0) continue;

                int extracted;
                try (Transaction extTx = Transaction.open(null)) {
                    extracted = srcHandler.extract(slot, res, simExtract, extTx);
                    if (extracted > 0) {
                        extTx.commit();
                    }
                }
                if (extracted <= 0) continue;

                int inserted;
                try (Transaction insTx = Transaction.open(null)) {
                    inserted = destHandler.insert(res, extracted, insTx);
                    if (inserted > 0) {
                        insTx.commit();
                    }
                }

                if (inserted < extracted) {
                    int leftover = extracted - inserted;
                    try (Transaction refTx = Transaction.open(null)) {
                        int refunded = srcHandler.insert(res, leftover, refTx);
                        if (refunded > 0) {
                            refTx.commit();
                        }
                    }
                }

                if (inserted > 0) {
                    movedAny = true;
                    remainingRateBudget -= inserted;
                    if (cfg.isRoundRobin()) {
                        cfg.setRoundRobinIndex((srcIndex + 1) % numSources);
                        setChanged();
                        return;
                    }
                }
            }
        }

        if (movedAny) {
            setChanged();
        }
    }
}
