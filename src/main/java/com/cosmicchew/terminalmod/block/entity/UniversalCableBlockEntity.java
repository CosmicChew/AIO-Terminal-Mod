package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.CableSideMode;
import com.cosmicchew.terminalmod.block.FluidPipeBlock;
import com.cosmicchew.terminalmod.block.ItemPipeBlock;
import com.cosmicchew.terminalmod.block.TerminalBlock;
import com.cosmicchew.terminalmod.block.UniversalCableBlock;
import com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat;
import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.menu.UniversalCableMenu;
import com.cosmicchew.terminalmod.storage.network.IItemConduit;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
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
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.VanillaContainerWrapper;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;

public class UniversalCableBlockEntity extends BlockEntity implements MenuProvider, IItemConduit {
    public static final int MAX_ENERGY = 20_000;
    public static final int MAX_ENERGY_TRANSFER = 4_000;
    public static final int MAX_FLUID = 20_000;
    public static final int MAX_FLUID_TRANSFER = 2_000;
    public static final int MAX_ITEM_TRANSFER = 16;

    public static int getMaxEnergyTransfer() {
        return Math.max(ServerConfig.getPowerCableTransferRate(), ServerConfig.getEnergyCellTransferRate());
    }

    public static int getMaxFluidTransfer() {
        return ServerConfig.getFluidPipeTransferRate();
    }

    public static int getMaxItemTransfer() {
        return ServerConfig.getItemPipeTransferRate();
    }

    /**
     * Independent configuration stored per face (Direction) on the Universal Cable.
     */
    public static final class FaceConfig {
        private CableSideMode sideMode = CableSideMode.NORMAL;
        private boolean itemChannelEnabled = true;
        private boolean fluidChannelEnabled = true;
        private boolean energyChannelEnabled = true;
        private boolean blacklist = false;
        private boolean matchNbt = false;
        private boolean matchTag = false;
        private boolean roundRobin = false;
        private int roundRobinIndex = 0;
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

        public CableSideMode getSideMode() { return sideMode; }
        public void setSideMode(CableSideMode mode) { this.sideMode = mode != null ? mode : CableSideMode.NORMAL; }

        public boolean isItemChannelEnabled() { return itemChannelEnabled; }
        public void setItemChannelEnabled(boolean enabled) { this.itemChannelEnabled = enabled; }

        public boolean isFluidChannelEnabled() { return fluidChannelEnabled; }
        public void setFluidChannelEnabled(boolean enabled) { this.fluidChannelEnabled = enabled; }

        public boolean isEnergyChannelEnabled() { return energyChannelEnabled; }
        public void setEnergyChannelEnabled(boolean enabled) { this.energyChannelEnabled = enabled; }

        public boolean isBlacklist() { return blacklist; }
        public void setBlacklist(boolean blacklist) { this.blacklist = blacklist; }

        public boolean isMatchNbt() { return matchNbt; }
        public void setMatchNbt(boolean matchNbt) { this.matchNbt = matchNbt; }

        public boolean isMatchTag() { return matchTag; }
        public void setMatchTag(boolean matchTag) { this.matchTag = matchTag; }

        public boolean isRoundRobin() { return roundRobin; }
        public void setRoundRobin(boolean roundRobin) { this.roundRobin = roundRobin; }

        public int getRoundRobinIndex() { return roundRobinIndex; }
        public void setRoundRobinIndex(int idx) { this.roundRobinIndex = Math.max(0, idx); }

        public SimpleContainer getFilterContainer() { return filterContainer; }
        public SimpleContainer getUpgradeContainer() { return upgradeContainer; }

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

        public int getEffectiveItemTransfer() {
            int stackUpgrades = getStackUpgradeCount();
            int bonus = ServerConfig.getItemPipeStackUpgradeBonus();
            return Math.min(64, Math.max(1, getMaxItemTransfer() + stackUpgrades * bonus));
        }

        public int getEffectiveFluidTransfer() {
            int stackUpgrades = getStackUpgradeCount();
            int bonus = ServerConfig.getFluidPipeStackUpgradeBonus();
            long total = (long) getMaxFluidTransfer() + (long) stackUpgrades * (long) bonus;
            return (int) Math.min(Integer.MAX_VALUE / 2, Math.max(100L, total));
        }

        public boolean hasFilter() {
            for (int i = 0; i < filterContainer.getContainerSize(); i++) {
                if (!filterContainer.getItem(i).isEmpty()) return true;
            }
            return false;
        }

        public boolean shouldTransferItem(ItemStack stack) {
            if (stack.isEmpty()) return false;
            boolean hasFilter = false;
            for (int i = 0; i < filterContainer.getContainerSize(); i++) {
                ItemStack f = filterContainer.getItem(i);
                if (!f.isEmpty()) {
                    hasFilter = true;
                    if (this.matchTag && f.typeHolder().tags().anyMatch(stack::is)) {
                        return !blacklist;
                    }
                    if (this.matchNbt) {
                        if (ItemStack.isSameItemSameComponents(f, stack)) {
                            return !blacklist;
                        }
                    } else {
                        if (ItemStack.isSameItem(f, stack)) {
                            return !blacklist;
                        }
                    }
                }
            }
            if (hasFilter) {
                return blacklist;
            }
            return true;
        }

        public void save(ValueOutput out, boolean includeUpgrades) {
            out.putInt("SideMode", sideMode.ordinal());
            out.putBoolean("ItemChannel", itemChannelEnabled);
            out.putBoolean("FluidChannel", fluidChannelEnabled);
            out.putBoolean("EnergyChannel", energyChannelEnabled);
            out.putBoolean("Blacklist", blacklist);
            out.putBoolean("MatchNbt", matchNbt);
            out.putBoolean("MatchTag", matchTag);
            out.putBoolean("RoundRobin", roundRobin);
            out.putInt("RoundRobinIndex", roundRobinIndex);

            NonNullList<ItemStack> filterList = NonNullList.withSize(9, ItemStack.EMPTY);
            for (int i = 0; i < 9; i++) filterList.set(i, filterContainer.getItem(i));
            ContainerHelper.saveAllItems(out.child("Filters"), filterList);

            if (includeUpgrades) {
                NonNullList<ItemStack> upgList = NonNullList.withSize(2, ItemStack.EMPTY);
                for (int i = 0; i < 2; i++) upgList.set(i, upgradeContainer.getItem(i));
                ContainerHelper.saveAllItems(out.child("Upgrades"), upgList);
            }
        }

        public void load(ValueInput in) {
            int ord = in.getIntOr("SideMode", CableSideMode.NORMAL.ordinal());
            this.sideMode = (ord >= 0 && ord < CableSideMode.values().length) ? CableSideMode.values()[ord] : CableSideMode.NORMAL;
            this.itemChannelEnabled = in.getBooleanOr("ItemChannel", true);
            this.fluidChannelEnabled = in.getBooleanOr("FluidChannel", true);
            this.energyChannelEnabled = in.getBooleanOr("EnergyChannel", true);
            this.blacklist = in.getBooleanOr("Blacklist", false);
            this.matchNbt = in.getBooleanOr("MatchNbt", false);
            this.matchTag = in.getBooleanOr("MatchTag", false);
            this.roundRobin = in.getBooleanOr("RoundRobin", false);
            this.roundRobinIndex = in.getIntOr("RoundRobinIndex", 0);

            NonNullList<ItemStack> filterList = NonNullList.withSize(9, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(in.childOrEmpty("Filters"), filterList);
            for (int i = 0; i < 9; i++) filterContainer.setItem(i, filterList.get(i));

            NonNullList<ItemStack> upgList = NonNullList.withSize(2, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(in.childOrEmpty("Upgrades"), upgList);
            for (int i = 0; i < 2; i++) upgradeContainer.setItem(i, upgList.get(i));
        }
    }

    private record FluidEndpoint(
            BlockPos pipePos,
            Direction pipeFace,
            PipeMode pipeFaceMode,
            @Nullable FluidPipeBlockEntity.FaceConfig fluidPipeCfg,
            BlockPos handlerPos,
            Direction handlerSide,
            boolean isConsumerOnly,
            boolean isTerminal
    ) {}

    private record FluidNetworkSnapshot(
            List<FluidEndpoint> endpoints,
            Set<BlockPos> activeExtractSources,
            @Nullable TerminalBlockEntity terminal
    ) {}

    private int storedEnergy = 0;
    private FluidResource storedFluid = FluidResource.EMPTY;
    private int storedFluidAmount = 0;
    private final long[] lastEnergyReceivedTick = new long[]{-100L, -100L, -100L, -100L, -100L, -100L};
    private final long[] lastEnergyPushedToTick = new long[]{-100L, -100L, -100L, -100L, -100L, -100L};
    private static final ThreadLocal<Set<BlockPos>> ACTIVE_ITEM_CAP_QUERIES = ThreadLocal.withInitial(HashSet::new);

    private final EnumMap<Direction, FaceConfig> faceConfigs = new EnumMap<>(Direction.class);

    public void recordEnergyReceivedFrom(@Nullable Direction side, long gameTime) {
        if (side != null) {
            lastEnergyReceivedTick[side.ordinal()] = gameTime;
        }
    }

    @Nullable
    public static EnergyHandler getEnergyHandlerAt(Level level, BlockPos pos, @Nullable Direction side) {
        if (level == null || pos == null || !level.isLoaded(pos)) return null;
        EnergyHandler handler = level.getCapability(Capabilities.Energy.BLOCK, pos, side);
        if (handler == null && side != null) {
            handler = level.getCapability(Capabilities.Energy.BLOCK, pos, null);
        }
        return handler;
    }

    public UniversalCableBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.UNIVERSAL_CABLE_BLOCK_ENTITY.get(), pos, blockState);
        for (Direction dir : Direction.values()) {
            faceConfigs.put(dir, new FaceConfig(this::setChanged));
        }
    }

    public FaceConfig getFaceConfig(Direction face) {
        Direction safe = face != null ? face : Direction.NORTH;
        return faceConfigs.computeIfAbsent(safe, d -> new FaceConfig(this::setChanged));
    }

    public ContainerData createFaceDataAccess(Direction face) {
        final Direction targetFace = face != null ? face : Direction.NORTH;
        return new ContainerData() {
            @Override
            public int get(int index) {
                FaceConfig cfg = getFaceConfig(targetFace);
                return switch (index) {
                    case 0, 1, 2, 3, 4, 5 -> getSideMode(Direction.from3DDataValue(index)).ordinal();
                    case 6 -> cfg.isItemChannelEnabled() ? 1 : 0;
                    case 7 -> cfg.isFluidChannelEnabled() ? 1 : 0;
                    case 8 -> cfg.isEnergyChannelEnabled() ? 1 : 0;
                    case 9 -> cfg.isBlacklist() ? 1 : 0;
                    case 10 -> storedEnergy & 0xFFFF;
                    case 11 -> (storedEnergy >> 16) & 0xFFFF;
                    case 12 -> cfg.isMatchNbt() ? 1 : 0;
                    case 13 -> cfg.isMatchTag() ? 1 : 0;
                    case 14 -> cfg.isRoundRobin() ? 1 : 0;
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                FaceConfig cfg = getFaceConfig(targetFace);
                switch (index) {
                    case 0, 1, 2, 3, 4, 5 -> {
                        if (value >= 0 && value < CableSideMode.values().length) {
                            setSideMode(Direction.from3DDataValue(index), CableSideMode.values()[value]);
                        }
                    }
                    case 6 -> cfg.setItemChannelEnabled(value != 0);
                    case 7 -> cfg.setFluidChannelEnabled(value != 0);
                    case 8 -> cfg.setEnergyChannelEnabled(value != 0);
                    case 9 -> cfg.setBlacklist(value != 0);
                    case 12 -> cfg.setMatchNbt(value != 0);
                    case 13 -> cfg.setMatchTag(value != 0);
                    case 14 -> cfg.setRoundRobin(value != 0);
                }
            }

            @Override
            public int getCount() {
                return 15;
            }
        };
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (level != null && !level.isClientSide()) {
            ItemPipeBlock.notifyConnectedTerminals(level, worldPosition);
        }
    }

    public int getStoredEnergy() {
        return storedEnergy;
    }

    public void setStoredEnergy(int energy) {
        this.storedEnergy = Math.max(0, Math.min(MAX_ENERGY, energy));
        setChanged();
    }

    public Fluid getStoredFluid() {
        return storedFluid.isEmpty() ? Fluids.EMPTY : storedFluid.getFluid();
    }

    public FluidResource getStoredFluidResource() {
        return storedFluidAmount > 0 ? storedFluid : FluidResource.EMPTY;
    }

    public int getStoredFluidAmount() {
        return storedFluidAmount;
    }

    public void setStoredFluid(Fluid fluid, int amount) {
        setStoredFluidResource(fluid != null && fluid != Fluids.EMPTY ? FluidResource.of(fluid) : FluidResource.EMPTY, amount);
    }

    public void setStoredFluidResource(FluidResource res, int amount) {
        int cap = Math.max(MAX_FLUID, getMaxFluidTransfer());
        this.storedFluidAmount = Math.max(0, Math.min(cap, amount));
        this.storedFluid = (this.storedFluidAmount > 0 && res != null && !res.isEmpty()) ? res : FluidResource.EMPTY;
        setChanged();
    }

    @Override
    public boolean canConductItems() {
        return isItemChannelEnabled();
    }

    @Override
    public boolean canConnectItemSide(Direction side) {
        FaceConfig cfg = getFaceConfig(side);
        return cfg.isItemChannelEnabled() && cfg.getSideMode() != CableSideMode.DISABLED;
    }

    @Override
    public boolean canIndexSideAsStorage(Direction side) {
        FaceConfig cfg = getFaceConfig(side);
        return cfg.isItemChannelEnabled() && cfg.getSideMode() == CableSideMode.NORMAL;
    }

    @Override
    public boolean shouldTransferItem(ItemStack stack) {
        return !stack.isEmpty();
    }

    @Override
    public boolean shouldTransferItem(Direction side, ItemStack stack) {
        return getFaceConfig(side).shouldTransferItem(stack);
    }

    // Aggregate channel checks (true if any face enables that channel so cables keep conducting)
    public boolean isItemChannelEnabled() {
        for (Direction dir : Direction.values()) {
            if (getFaceConfig(dir).isItemChannelEnabled()) return true;
        }
        return false;
    }

    public boolean isFluidChannelEnabled() {
        for (Direction dir : Direction.values()) {
            if (getFaceConfig(dir).isFluidChannelEnabled()) return true;
        }
        return false;
    }

    public boolean isEnergyChannelEnabled() {
        for (Direction dir : Direction.values()) {
            if (getFaceConfig(dir).isEnergyChannelEnabled()) return true;
        }
        return false;
    }

    // Per-face getters & setters
    public boolean isItemChannelEnabled(Direction face) { return getFaceConfig(face).isItemChannelEnabled(); }
    public void setItemChannelEnabled(Direction face, boolean enabled) {
        getFaceConfig(face).setItemChannelEnabled(enabled);
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.invalidateCapabilities(worldPosition);
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
            ItemPipeBlock.notifyConnectedTerminals(level, worldPosition);
        }
    }

    public boolean isFluidChannelEnabled(Direction face) { return getFaceConfig(face).isFluidChannelEnabled(); }
    public void setFluidChannelEnabled(Direction face, boolean enabled) {
        getFaceConfig(face).setFluidChannelEnabled(enabled);
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.invalidateCapabilities(worldPosition);
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    public boolean isEnergyChannelEnabled(Direction face) { return getFaceConfig(face).isEnergyChannelEnabled(); }
    public void setEnergyChannelEnabled(Direction face, boolean enabled) {
        getFaceConfig(face).setEnergyChannelEnabled(enabled);
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.invalidateCapabilities(worldPosition);
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
    }

    public boolean isBlacklist(Direction face) { return getFaceConfig(face).isBlacklist(); }
    public void setBlacklist(Direction face, boolean blacklist) {
        getFaceConfig(face).setBlacklist(blacklist);
        setChanged();
    }

    public boolean isMatchNbt(Direction face) { return getFaceConfig(face).isMatchNbt(); }
    public void setMatchNbt(Direction face, boolean matchNbt) {
        getFaceConfig(face).setMatchNbt(matchNbt);
        setChanged();
    }

    public boolean isMatchTag(Direction face) { return getFaceConfig(face).isMatchTag(); }
    public void setMatchTag(Direction face, boolean matchTag) {
        getFaceConfig(face).setMatchTag(matchTag);
        setChanged();
    }

    public boolean isRoundRobin(Direction face) { return getFaceConfig(face).isRoundRobin(); }
    public void setRoundRobin(Direction face, boolean roundRobin) {
        getFaceConfig(face).setRoundRobin(roundRobin);
        setChanged();
    }

    public SimpleContainer getFilterContainer(Direction face) { return getFaceConfig(face).getFilterContainer(); }
    public SimpleContainer getUpgradeContainer(Direction face) { return getFaceConfig(face).getUpgradeContainer(); }

    public int getSpeedUpgradeCount(Direction face) { return getFaceConfig(face).getSpeedUpgradeCount(); }
    public int getStackUpgradeCount(Direction face) { return getFaceConfig(face).getStackUpgradeCount(); }

    public void dropAllUpgrades(Level level, BlockPos pos) {
        for (Direction dir : Direction.values()) {
            Containers.dropContents(level, pos, getFaceConfig(dir).getUpgradeContainer());
        }
    }

    public CableSideMode getSideMode(Direction direction) {
        return getFaceConfig(direction).getSideMode();
    }

    public void setSideMode(Direction direction, CableSideMode mode) {
        getFaceConfig(direction).setSideMode(mode);
        setChanged();
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            boolean shouldConnect = (mode != CableSideMode.DISABLED) && UniversalCableBlock.canConnectTo(level, worldPosition, direction);
            BlockState newState = state.setValue(UniversalCableBlock.getPropertyForDirection(direction), shouldConnect);
            if (newState != state) {
                level.setBlock(worldPosition, newState, 3);
            }
            level.invalidateCapabilities(worldPosition);
            BlockPos neighborPos = worldPosition.relative(direction);
            level.updateNeighborsAt(worldPosition, state.getBlock());
            level.updateNeighborsAt(neighborPos, level.getBlockState(neighborPos).getBlock());
            ItemPipeBlock.notifyConnectedTerminals(level, worldPosition);
        }
    }

    public CableSideMode cycleSideMode(Direction side, @Nullable Player player) {
        CableSideMode current = getSideMode(side);
        CableSideMode next = switch (current) {
            case NORMAL -> CableSideMode.EXTRACT;
            case EXTRACT -> CableSideMode.INSERT;
            case INSERT -> CableSideMode.DISABLED;
            case DISABLED -> CableSideMode.NORMAL;
        };
        getFaceConfig(side).setSideMode(next);
        setChanged();

        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            boolean shouldConnect = (next != CableSideMode.DISABLED) && UniversalCableBlock.canConnectTo(level, worldPosition, side);
            BlockState newState = state.setValue(UniversalCableBlock.getPropertyForDirection(side), shouldConnect);
            level.setBlock(worldPosition, newState, 3);
            level.sendBlockUpdated(worldPosition, state, newState, 3);
            level.invalidateCapabilities(worldPosition);

            BlockPos neighborPos = worldPosition.relative(side);
            level.updateNeighborsAt(worldPosition, state.getBlock());
            level.updateNeighborsAt(neighborPos, level.getBlockState(neighborPos).getBlock());
            ItemPipeBlock.notifyConnectedTerminals(level, worldPosition);
        }

        if (player != null && !player.level().isClientSide()) {
            player.sendSystemMessage(
                    Component.literal("Universal Cable [")
                            .withStyle(ChatFormatting.DARK_PURPLE)
                            .append(Component.literal(side.getName().toUpperCase()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                            .append(Component.literal("]: "))
                            .append(Component.literal(next.getDisplayName()).withStyle(next.getColor(), ChatFormatting.BOLD))
            );
        }
        return next;
    }

    // ----------------------------------------------------
    // CAPABILITIES IMPLEMENTATION (Per-Face Isolated)
    // ----------------------------------------------------

    public @Nullable EnergyHandler getEnergyHandler(@Nullable Direction side) {
        if (side != null) {
            FaceConfig cfg = getFaceConfig(side);
            if (!cfg.isEnergyChannelEnabled() || cfg.getSideMode() == CableSideMode.DISABLED) {
                return null;
            }
        } else if (!isEnergyChannelEnabled()) {
            return null;
        }

        return new EnergyHandler() {
            @Override
            public long getAmountAsLong() {
                return storedEnergy;
            }

            @Override
            public long getCapacityAsLong() {
                return MAX_ENERGY;
            }

            @Override
            public int insert(int amount, TransactionContext transaction) {
                if (amount <= 0) return 0;
                if (side != null) {
                    FaceConfig cfg = getFaceConfig(side);
                    if (!cfg.isEnergyChannelEnabled() || cfg.getSideMode() == CableSideMode.INSERT || cfg.getSideMode() == CableSideMode.DISABLED) {
                        return 0;
                    }
                } else if (!isEnergyChannelEnabled()) {
                    return 0;
                }

                int space = MAX_ENERGY - storedEnergy;
                int toInsert = Math.min(amount, Math.min(space, getMaxEnergyTransfer()));
                if (toInsert <= 0) return 0;

                new RootCommitJournal(() -> {
                    storedEnergy = Math.min(MAX_ENERGY, storedEnergy + toInsert);
                    if (side != null && level != null) {
                        lastEnergyReceivedTick[side.ordinal()] = level.getGameTime();
                    }
                    setChanged();
                }).updateSnapshots(transaction);
                return toInsert;
            }

            @Override
            public int extract(int amount, TransactionContext transaction) {
                if (amount <= 0 || storedEnergy <= 0) return 0;
                if (side != null) {
                    FaceConfig cfg = getFaceConfig(side);
                    if (!cfg.isEnergyChannelEnabled() || cfg.getSideMode() == CableSideMode.EXTRACT || cfg.getSideMode() == CableSideMode.DISABLED) {
                        return 0;
                    }
                } else if (!isEnergyChannelEnabled()) {
                    return 0;
                }

                int toExtract = Math.min(amount, Math.min(storedEnergy, getMaxEnergyTransfer()));
                if (toExtract <= 0) return 0;

                new RootCommitJournal(() -> {
                    storedEnergy -= toExtract;
                    setChanged();
                }).updateSnapshots(transaction);
                return toExtract;
            }
        };
    }

    public @Nullable ResourceHandler<FluidResource> getFluidResourceHandler(@Nullable Direction side) {
        if (side != null) {
            FaceConfig cfg = getFaceConfig(side);
            if (!cfg.isFluidChannelEnabled() || cfg.getSideMode() == CableSideMode.DISABLED) {
                return null;
            }
        } else if (!isFluidChannelEnabled()) {
            return null;
        }

        return new ResourceHandler<>() {
            @Override
            public int size() {
                return 1;
            }

            @Override
            public FluidResource getResource(int index) {
                return (index == 0 && storedFluidAmount > 0) ? storedFluid : FluidResource.EMPTY;
            }

            @Override
            public long getAmountAsLong(int index) {
                return index == 0 ? storedFluidAmount : 0L;
            }

            @Override
            public long getCapacityAsLong(int index, FluidResource resource) {
                return index == 0 ? Math.max(MAX_FLUID, getMaxFluidTransfer()) : 0L;
            }

            @Override
            public boolean isValid(int index, FluidResource resource) {
                if (index != 0 || resource.isEmpty()) return false;
                return storedFluid.isEmpty() || storedFluidAmount <= 0 || storedFluid.equals(resource);
            }

            @Override
            public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
                if (index != 0 || resource.isEmpty() || amount <= 0) return 0;
                if (side != null) {
                    FaceConfig cfg = getFaceConfig(side);
                    if (!cfg.isFluidChannelEnabled() || cfg.getSideMode() == CableSideMode.INSERT || cfg.getSideMode() == CableSideMode.DISABLED) {
                        return 0;
                    }
                } else if (!isFluidChannelEnabled()) {
                    return 0;
                }
                if (!storedFluid.isEmpty() && storedFluidAmount > 0 && !storedFluid.equals(resource)) return 0;

                int cap = Math.max(MAX_FLUID, getMaxFluidTransfer());
                int space = Math.max(0, cap - storedFluidAmount);
                int toInsert = Math.min(amount, Math.min(space, getMaxFluidTransfer()));
                if (toInsert <= 0) return 0;

                new RootCommitJournal(() -> {
                    storedFluid = resource;
                    storedFluidAmount += toInsert;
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
                if (index != 0 || resource.isEmpty() || storedFluid.isEmpty() || storedFluidAmount <= 0 || amount <= 0) return 0;
                if (side != null) {
                    FaceConfig cfg = getFaceConfig(side);
                    if (!cfg.isFluidChannelEnabled() || cfg.getSideMode() == CableSideMode.EXTRACT || cfg.getSideMode() == CableSideMode.DISABLED) {
                        return 0;
                    }
                } else if (!isFluidChannelEnabled()) {
                    return 0;
                }
                if (!storedFluid.equals(resource)) return 0;

                int toExtract = Math.min(amount, Math.min(storedFluidAmount, getMaxFluidTransfer()));
                if (toExtract <= 0) return 0;

                new RootCommitJournal(() -> {
                    storedFluidAmount -= toExtract;
                    if (storedFluidAmount <= 0) {
                        storedFluidAmount = 0;
                        storedFluid = FluidResource.EMPTY;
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
    }

    private List<ResourceHandler<ItemResource>> collectPullableItemHandlers(Level level, BlockPos startPos, @Nullable Direction fromDir) {
        List<ResourceHandler<ItemResource>> handlers = new ArrayList<>();
        if (level == null || level.isClientSide()) return handlers;

        BlockPos callerPos = fromDir != null ? startPos.relative(fromDir) : null;
        TerminalBlockEntity terminal = ItemPipeBlockEntity.findConnectedTerminal(level, startPos);

        // Priority 1: Connected Terminal storage drives (when external automation & FTB security allow)
        if (terminal != null
                && (callerPos == null || !terminal.getBlockPos().equals(callerPos))
                && terminal.isExternalAutomationAllowed()
                && canAutomateFluid(level, terminal.getBlockPos(), terminal)) {
            ResourceHandler<ItemResource> termHandler = terminal.getItemResourceHandler(null);
            if (termHandler != null) {
                handlers.add(termHandler);
            }
        }

        // Priority 2: Connected passive/extract inventories across the conduit network
        Set<BlockPos> visitedCables = new HashSet<>();
        Set<BlockPos> seenEndpoints = new HashSet<>();
        if (terminal != null) seenEndpoints.add(terminal.getBlockPos());
        if (callerPos != null) seenEndpoints.add(callerPos);

        Queue<BlockPos> queue = new ArrayDeque<>();
        queue.add(startPos);
        visitedCables.add(startPos);

        int maxHops = Math.max(256, ServerConfig.getMaxCableNetworkSize());
        int checked = 0;

        while (!queue.isEmpty() && checked < maxHops) {
            BlockPos curCable = queue.poll();
            checked++;
            BlockEntity curBe = level.getBlockEntity(curCable);
            UniversalCableBlockEntity curUni = (curBe instanceof UniversalCableBlockEntity uc) ? uc : null;
            ItemPipeBlockEntity curIp = (curBe instanceof ItemPipeBlockEntity ip) ? ip : null;

            for (Direction dir : Direction.values()) {
                if (curCable.equals(startPos) && fromDir != null && dir == fromDir) continue;
                if (curUni != null && (!curUni.isItemChannelEnabled(dir) || curUni.getSideMode(dir) == CableSideMode.DISABLED)) {
                    continue;
                }
                BlockPos nPos = curCable.relative(dir);
                if (!level.isLoaded(nPos)) continue;

                Block nBlock = level.getBlockState(nPos).getBlock();
                if (nBlock instanceof UniversalCableBlock) {
                    if (level.getBlockEntity(nPos) instanceof UniversalCableBlockEntity peer
                            && peer.isItemChannelEnabled(dir.getOpposite())
                            && peer.getSideMode(dir.getOpposite()) != CableSideMode.DISABLED) {
                        if (visitedCables.add(nPos)) queue.add(nPos);
                    }
                    continue;
                } else if (nBlock instanceof ItemPipeBlock) {
                    if (visitedCables.add(nPos)) queue.add(nPos);
                    continue;
                }

                if (seenEndpoints.contains(nPos)) continue;
                if (nBlock instanceof TerminalBlock) continue; // Already handled in Priority 1

                if (curUni != null) {
                    if (!curUni.isItemChannelEnabled(dir)) continue;
                    CableSideMode mode = curUni.getSideMode(dir);
                    if (mode != CableSideMode.NORMAL && mode != CableSideMode.EXTRACT) continue;
                } else if (curIp != null) {
                    PipeMode pm = curIp.getMode(dir);
                    if (pm == PipeMode.REQUEST) continue;
                }

                if (!canAutomateFluid(level, nPos, terminal)) continue;

                ResourceHandler<ItemResource> h = getItemHandlerAt(level, nPos, dir.getOpposite());
                if (h != null) {
                    seenEndpoints.add(nPos);
                    handlers.add(h);
                }
            }
        }

        return handlers;
    }

    public @Nullable ResourceHandler<ItemResource> getItemResourceHandler(@Nullable Direction side) {
        if (side != null) {
            FaceConfig cfg = getFaceConfig(side);
            if (!cfg.isItemChannelEnabled() || cfg.getSideMode() == CableSideMode.DISABLED) {
                return null;
            }
        } else if (!isItemChannelEnabled()) {
            return null;
        }

        return new ResourceHandler<>() {
            private boolean canExternalPull() {
                if (side == null) return isItemChannelEnabled();
                FaceConfig cfg = getFaceConfig(side);
                CableSideMode mode = cfg.getSideMode();
                return cfg.isItemChannelEnabled() && (mode == CableSideMode.NORMAL || mode == CableSideMode.INSERT);
            }

            private boolean canExternalPush() {
                if (side == null) return isItemChannelEnabled();
                FaceConfig cfg = getFaceConfig(side);
                CableSideMode mode = cfg.getSideMode();
                return cfg.isItemChannelEnabled() && (mode == CableSideMode.NORMAL || mode == CableSideMode.EXTRACT);
            }

            private boolean passesSideFilter(ItemResource resource) {
                if (resource.isEmpty()) return false;
                if (side != null) {
                    return getFaceConfig(side).shouldTransferItem(resource.toStack(1));
                }
                return true;
            }

            @Override
            public int size() {
                if (level == null || level.isClientSide() || !canExternalPull()) {
                    return 1;
                }
                Set<BlockPos> active = ACTIVE_ITEM_CAP_QUERIES.get();
                if (!active.add(worldPosition)) return 1;
                try {
                    int total = 0;
                    for (ResourceHandler<ItemResource> h : collectPullableItemHandlers(level, worldPosition, side)) {
                        total += h.size();
                    }
                    return Math.max(1, total + (canExternalPush() ? 1 : 0));
                } finally {
                    active.remove(worldPosition);
                }
            }

            @Override
            public ItemResource getResource(int index) {
                if (index < 0 || level == null || level.isClientSide() || !canExternalPull()) {
                    return ItemResource.EMPTY;
                }
                Set<BlockPos> active = ACTIVE_ITEM_CAP_QUERIES.get();
                if (!active.add(worldPosition)) return ItemResource.EMPTY;
                try {
                    int cur = 0;
                    for (ResourceHandler<ItemResource> h : collectPullableItemHandlers(level, worldPosition, side)) {
                        int sz = h.size();
                        if (index < cur + sz) {
                            ItemResource res = h.getResource(index - cur);
                            return (!res.isEmpty() && passesSideFilter(res)) ? res : ItemResource.EMPTY;
                        }
                        cur += sz;
                    }
                    return ItemResource.EMPTY;
                } finally {
                    active.remove(worldPosition);
                }
            }

            @Override
            public long getAmountAsLong(int index) {
                if (index < 0 || level == null || level.isClientSide() || !canExternalPull()) {
                    return 0L;
                }
                Set<BlockPos> active = ACTIVE_ITEM_CAP_QUERIES.get();
                if (!active.add(worldPosition)) return 0L;
                try {
                    int cur = 0;
                    for (ResourceHandler<ItemResource> h : collectPullableItemHandlers(level, worldPosition, side)) {
                        int sz = h.size();
                        if (index < cur + sz) {
                            ItemResource res = h.getResource(index - cur);
                            if (res.isEmpty() || !passesSideFilter(res)) return 0L;
                            return h.getAmountAsLong(index - cur);
                        }
                        cur += sz;
                    }
                    return 0L;
                } finally {
                    active.remove(worldPosition);
                }
            }

            @Override
            public long getCapacityAsLong(int index, ItemResource resource) {
                return 64L;
            }

            @Override
            public boolean isValid(int index, ItemResource resource) {
                return !resource.isEmpty() && canExternalPush() && passesSideFilter(resource);
            }

            @Override
            public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
                if (resource.isEmpty() || amount <= 0 || !canExternalPush()) return 0;
                FaceConfig cfg = side != null ? getFaceConfig(side) : getFaceConfig(Direction.NORTH);
                if (!passesSideFilter(resource)) return 0;

                if (level != null && !level.isClientSide()) {
                    Set<BlockPos> active = ACTIVE_ITEM_CAP_QUERIES.get();
                    if (!active.add(worldPosition)) return 0;
                    try {
                        // External push: simulate first with active transaction context, then commit via RootCommitJournal
                        int sim = routeItemToConsumers(level, worldPosition, side, cfg, resource, amount, true, false, transaction);
                        if (sim <= 0) return 0;
                        new RootCommitJournal(() -> {
                            if (level != null && !level.isClientSide()) {
                                routeItemToConsumers(level, worldPosition, side, cfg, resource, sim, false, false, null);
                            }
                        }).updateSnapshots(transaction);
                        return sim;
                    } finally {
                        active.remove(worldPosition);
                    }
                }
                return 0;
            }

            @Override
            public int insert(ItemResource resource, int amount, TransactionContext transaction) {
                return insert(0, resource, amount, transaction);
            }

            @Override
            public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
                if (index < 0 || resource.isEmpty() || amount <= 0 || level == null || level.isClientSide()) return 0;
                if (!canExternalPull() || !passesSideFilter(resource)) return 0;

                Set<BlockPos> active = ACTIVE_ITEM_CAP_QUERIES.get();
                if (!active.add(worldPosition)) return 0;
                try {
                    int cur = 0;
                    for (ResourceHandler<ItemResource> h : collectPullableItemHandlers(level, worldPosition, side)) {
                        int sz = h.size();
                        if (index < cur + sz) {
                            return h.extract(index - cur, resource, amount, transaction);
                        }
                        cur += sz;
                    }
                    return 0;
                } finally {
                    active.remove(worldPosition);
                }
            }

            @Override
            public int extract(ItemResource resource, int amount, TransactionContext transaction) {
                if (resource.isEmpty() || amount <= 0 || level == null || level.isClientSide()) return 0;
                if (!canExternalPull() || !passesSideFilter(resource)) return 0;

                Set<BlockPos> active = ACTIVE_ITEM_CAP_QUERIES.get();
                if (!active.add(worldPosition)) return 0;
                try {
                    int totalExtracted = 0;
                    for (ResourceHandler<ItemResource> h : collectPullableItemHandlers(level, worldPosition, side)) {
                        if (totalExtracted >= amount) break;
                        int taken = h.extract(resource, amount - totalExtracted, transaction);
                        if (taken > 0) {
                            totalExtracted += taken;
                        }
                    }
                    return totalExtracted;
                } finally {
                    active.remove(worldPosition);
                }
            }
        };
    }

    // ----------------------------------------------------
    // CONCURRENT MULTI-CHANNEL PER-FACE SERVER TICK
    // ----------------------------------------------------

    public void serverTick(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide()) return;

        int baseInterval = Math.max(1, ServerConfig.getCableTickInterval());
        long gameTime = level.getGameTime();
        boolean changed = false;

        // ==========================================
        // 1. ENERGY CHANNEL (runs at base interval / speed)
        // ==========================================
        if (isEnergyChannelEnabled() && (gameTime % baseInterval == 0)) {
            changed |= tickEnergyChannel(level, pos);
        }

        // ==========================================
        // 2. FLUID CHANNEL (per-face independent Extract / Request + passive buffer flush)
        // ==========================================
        if (isFluidChannelEnabled()) {
            FluidNetworkSnapshot fluidSnapshot = null;

            // Flush/equalize any externally pushed buffer fluid on base interval
            if (!this.storedFluid.isEmpty() && this.storedFluidAmount > 0 && (gameTime % baseInterval == 0)) {
                fluidSnapshot = discoverFluidNetwork(level, pos);
                changed |= flushBufferedFluid(level, pos, fluidSnapshot);
            }

            for (Direction dir : Direction.values()) {
                FaceConfig cfg = getFaceConfig(dir);
                if (!cfg.isFluidChannelEnabled()) continue;
                CableSideMode mode = cfg.getSideMode();
                if (mode != CableSideMode.EXTRACT && mode != CableSideMode.INSERT) continue;

                int interval = Math.max(1, baseInterval / (1 + cfg.getSpeedUpgradeCount() * 2));
                if (gameTime % interval != 0) continue;

                if (fluidSnapshot == null) {
                    fluidSnapshot = discoverFluidNetwork(level, pos);
                }
                int effectiveFluidRate = cfg.getEffectiveFluidTransfer();
                if (mode == CableSideMode.EXTRACT) {
                    changed |= tickFluidExtractFace(level, pos, dir, cfg, effectiveFluidRate, fluidSnapshot);
                } else {
                    changed |= tickFluidRequestFace(level, pos, dir, cfg, effectiveFluidRate, fluidSnapshot);
                }
            }
        }

        // ==========================================
        // 3. ITEM CHANNEL (per-face independent Extract / Request)
        // ==========================================
        if (isItemChannelEnabled()) {
            for (Direction dir : Direction.values()) {
                FaceConfig cfg = getFaceConfig(dir);
                if (!cfg.isItemChannelEnabled()) continue;
                CableSideMode mode = cfg.getSideMode();
                if (mode != CableSideMode.EXTRACT && mode != CableSideMode.INSERT) continue;

                int interval = Math.max(1, baseInterval / (1 + cfg.getSpeedUpgradeCount() * 2));
                if (gameTime % interval != 0) continue;

                int effectiveItemRate = cfg.getEffectiveItemTransfer();
                if (mode == CableSideMode.EXTRACT) {
                    changed |= tickItemExtractFace(level, pos, dir, cfg, effectiveItemRate);
                } else {
                    changed |= tickItemRequestFace(level, pos, dir, cfg, effectiveItemRate);
                }
            }
        }

        if (changed) {
            setChanged();
        }
    }

    private boolean tickEnergyChannel(Level level, BlockPos pos) {
        boolean changed = false;
        long now = level.getGameTime();
        long cooldown = Math.max(2L, (long) ServerConfig.getCableTickInterval() + 1L);
        EnumSet<Direction> pulledEnergyThisTick = EnumSet.noneOf(Direction.class);

        // A. Pull FE from EXTRACT sides and smoothly pull/equalize from generators, batteries, and modded cables in NORMAL mode
        for (Direction dir : Direction.values()) {
            FaceConfig cfg = getFaceConfig(dir);
            if (!cfg.isEnergyChannelEnabled()) continue;
            CableSideMode sideMode = cfg.getSideMode();
            if (sideMode == CableSideMode.DISABLED || sideMode == CableSideMode.INSERT) continue;

            BlockPos neighborPos = pos.relative(dir);
            BlockEntity neighborBe = level.getBlockEntity(neighborPos);
            if (neighborBe instanceof UniversalCableBlockEntity || neighborBe instanceof PowerCableBlockEntity) {
                continue;
            }

            EnergyHandler source = getEnergyHandlerAt(level, neighborPos, dir.getOpposite());
            if (source != null) {
                int space = MAX_ENERGY - storedEnergy;
                if (space <= 0) break;

                int desiredPull = 0;
                if (sideMode == CableSideMode.EXTRACT) {
                    desiredPull = Math.min(space, getMaxEnergyTransfer());
                } else if (sideMode == CableSideMode.NORMAL && (now - lastEnergyPushedToTick[dir.ordinal()] > cooldown)) {
                    int canExt;
                    int canRec;
                    try (Transaction testTx = Transaction.open(null)) {
                        canExt = source.extract(1, testTx);
                        canRec = source.insert(1, testTx);
                    }
                    if (canExt > 0 && canRec == 0) {
                        // Pure energy producer (generators, creative cells, etc.)
                        desiredPull = Math.min(space, getMaxEnergyTransfer());
                    } else if (canExt > 0) {
                        // Bidirectional energy buffer / battery / third-party cable: pull smoothly only when neighbor > local
                        long neighborEnergy = source.getAmountAsLong();
                        if (neighborEnergy > this.storedEnergy) {
                            long halfDiff = Math.max(1L, (neighborEnergy - this.storedEnergy) / 2L);
                            desiredPull = (int) Math.min((long) Math.min(space, getMaxEnergyTransfer()), halfDiff);
                        }
                    }
                }

                if (desiredPull > 0) {
                    try (Transaction tx = Transaction.open(null)) {
                        int extracted = source.extract(desiredPull, tx);
                        if (extracted > 0) {
                            tx.commit();
                            this.storedEnergy += extracted;
                            pulledEnergyThisTick.add(dir);
                            lastEnergyReceivedTick[dir.ordinal()] = now;
                            changed = true;
                        }
                    }
                }
            }
        }

        // B. Push FE to INSERT and NORMAL consumers (with anti-ping-pong protection)
        if (this.storedEnergy > 0) {
            record TargetConsumer(Direction dir, EnergyHandler handler, int maxAcceptable) {}
            List<TargetConsumer> consumers = new ArrayList<>();
            record PeerUniversal(Direction dir, UniversalCableBlockEntity peer) {}
            record PeerPower(Direction dir, PowerCableBlockEntity peer) {}
            List<PeerUniversal> peerUniversalCables = new ArrayList<>();
            List<PeerPower> peerPowerCables = new ArrayList<>();

            for (Direction dir : Direction.values()) {
                if (pulledEnergyThisTick.contains(dir)) continue;
                if (now - lastEnergyReceivedTick[dir.ordinal()] <= cooldown) continue;
                FaceConfig cfg = getFaceConfig(dir);
                if (!cfg.isEnergyChannelEnabled()) continue;
                CableSideMode mode = cfg.getSideMode();
                if (mode != CableSideMode.INSERT && mode != CableSideMode.NORMAL) continue;

                BlockPos neighborPos = pos.relative(dir);
                BlockEntity neighborBe = level.getBlockEntity(neighborPos);

                if (neighborBe instanceof UniversalCableBlockEntity peer) {
                    if (peer.getSideMode(dir.getOpposite()) != CableSideMode.DISABLED && peer.isEnergyChannelEnabled(dir.getOpposite())) {
                        peerUniversalCables.add(new PeerUniversal(dir, peer));
                    }
                    continue;
                }
                if (neighborBe instanceof PowerCableBlockEntity peerPower) {
                    if (peerPower.getSideMode(dir.getOpposite()) != CableSideMode.DISABLED) {
                        peerPowerCables.add(new PeerPower(dir, peerPower));
                    }
                    continue;
                }

                EnergyHandler target = getEnergyHandlerAt(level, neighborPos, dir.getOpposite());
                if (target != null) {
                    int queryAmount = Math.min(this.storedEnergy, getMaxEnergyTransfer());
                    if (mode == CableSideMode.NORMAL) {
                        int canExt;
                        try (Transaction testTx = Transaction.open(null)) {
                            canExt = target.extract(1, testTx);
                        }
                        if (canExt > 0) {
                            long targetEnergy = target.getAmountAsLong();
                            if (this.storedEnergy <= targetEnergy) {
                                continue;
                            }
                            long halfDiff = Math.max(1L, (this.storedEnergy - targetEnergy) / 2L);
                            queryAmount = (int) Math.min((long) queryAmount, halfDiff);
                        }
                    }
                    try (Transaction tx = Transaction.open(null)) {
                        int canAccept = target.insert(queryAmount, tx);
                        if (canAccept > 0) {
                            consumers.add(new TargetConsumer(dir, target, canAccept));
                        }
                    }
                }
            }

            if (!consumers.isEmpty()) {
                int totalDesired = 0;
                for (TargetConsumer c : consumers) totalDesired += c.maxAcceptable();
                int availableToPush = Math.min(this.storedEnergy, totalDesired);
                int remainingToPush = availableToPush;

                for (int i = 0; i < consumers.size(); i++) {
                    if (remainingToPush <= 0 || this.storedEnergy <= 0) break;
                    TargetConsumer c = consumers.get(i);
                    int share = (i == consumers.size() - 1)
                            ? Math.min(remainingToPush, c.maxAcceptable())
                            : (int) Math.min(remainingToPush, Math.min(c.maxAcceptable(), Math.round((double) c.maxAcceptable() * availableToPush / totalDesired)));
                    if (share > 0) {
                        try (Transaction tx = Transaction.open(null)) {
                            int inserted = c.handler().insert(share, tx);
                            if (inserted > 0) {
                                tx.commit();
                                this.storedEnergy -= inserted;
                                remainingToPush -= inserted;
                                lastEnergyPushedToTick[c.dir().ordinal()] = now;
                                changed = true;
                            }
                        }
                    }
                }
            }

            if (this.storedEnergy > 0) {
                for (PeerUniversal pu : peerUniversalCables) {
                    if (this.storedEnergy <= 0) break;
                    UniversalCableBlockEntity peer = pu.peer();
                    int diff = this.storedEnergy - peer.getStoredEnergy();
                    if (diff > 1) {
                        int toShare = Math.min(diff / 2, getMaxEnergyTransfer());
                        peer.setStoredEnergy(peer.getStoredEnergy() + toShare);
                        peer.recordEnergyReceivedFrom(pu.dir().getOpposite(), now);
                        this.storedEnergy -= toShare;
                        changed = true;
                    }
                }
                for (PeerPower pp : peerPowerCables) {
                    if (this.storedEnergy <= 0) break;
                    PowerCableBlockEntity peer = pp.peer();
                    int diff = this.storedEnergy - peer.getStoredEnergy();
                    if (diff > 1) {
                        int toShare = Math.min(diff / 2, getMaxEnergyTransfer());
                        peer.setStoredEnergy(peer.getStoredEnergy() + toShare);
                        peer.recordEnergyReceivedFrom(pp.dir().getOpposite(), now);
                        this.storedEnergy -= toShare;
                        changed = true;
                    }
                }
            }
        }
        return changed;
    }

    // ----------------------------------------------------
    // PER-FACE FLUID LOGIC (Capabilities.Fluid.BLOCK + Anti-Slosh)
    // ----------------------------------------------------

    private static boolean isSameMultiblockTank(Level level, BlockPos a, BlockPos b) {
        if (a.equals(b)) return true;
        if (level.getBlockEntity(a) instanceof FluidTankBlockEntity tankA
                && level.getBlockEntity(b) instanceof FluidTankBlockEntity tankB) {
            return tankA.getControllerPos().equals(tankB.getControllerPos());
        }
        return false;
    }

    private static boolean isConsumerOnlyFluidBlock(@Nullable BlockEntity be) {
        return be instanceof FluidGeneratorBlockEntity
                || be instanceof BasicCrusherBlockEntity
                || be instanceof InductionCrusherBlockEntity;
    }

    private static boolean hasAnyFreeFluidSpace(Level level, BlockPos destPos, ResourceHandler<FluidResource> destHandler) {
        BlockEntity destBe = level.getBlockEntity(destPos);
        if (destBe instanceof FluidTankBlockEntity destTank) {
            FluidTankBlockEntity ctrl = destTank.getController();
            if (ctrl == null) ctrl = destTank;
            return (ctrl.getCapacity() - ctrl.getStoredAmount()) > 0L;
        }
        if (destBe instanceof TerminalBlockEntity) return true;
        for (int i = 0; i < destHandler.size(); i++) {
            FluidResource existing = destHandler.getResource(i);
            long cap = destHandler.getCapacityAsLong(i, existing);
            long amt = destHandler.getAmountAsLong(i);
            if (existing.isEmpty() || cap <= 0L || (cap - amt) > 0L) {
                return true;
            }
        }
        return false;
    }

    private static long computeExactFreeFluidSpace(Level level, BlockPos destPos, ResourceHandler<FluidResource> destHandler, FluidResource candidateRes) {
        if (candidateRes.isEmpty()) return 0L;
        BlockEntity destBe = level.getBlockEntity(destPos);
        if (destBe instanceof FluidTankBlockEntity destTank) {
            FluidTankBlockEntity ctrl = destTank.getController();
            if (ctrl == null) ctrl = destTank;
            if (!destHandler.isValid(0, candidateRes)) return 0L;
            return Math.max(0L, ctrl.getCapacity() - ctrl.getStoredAmount());
        }
        if (destBe instanceof TerminalBlockEntity) {
            try (Transaction simTx = Transaction.open(null)) {
                return Math.max(0L, destHandler.insert(candidateRes, Integer.MAX_VALUE / 2, simTx));
            }
        }
        long totalFree = 0L;
        for (int i = 0; i < destHandler.size(); i++) {
            if (!destHandler.isValid(i, candidateRes)) continue;
            FluidResource existing = destHandler.getResource(i);
            long amt = destHandler.getAmountAsLong(i);
            if (!existing.isEmpty() && amt > 0L && !existing.equals(candidateRes)) continue;
            long cap = destHandler.getCapacityAsLong(i, candidateRes);
            if (cap > amt) totalFree += (cap - amt);
        }
        return totalFree;
    }

    private FluidNetworkSnapshot discoverFluidNetwork(Level level, BlockPos startPos) {
        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        List<FluidEndpoint> endpoints = new ArrayList<>();
        Set<Long> recorded = new HashSet<>();
        Set<BlockPos> activeExtractSources = new HashSet<>();
        TerminalBlockEntity foundTerminal = null;

        queue.add(startPos);
        visited.add(startPos);

        int maxNodes = Math.max(256, ServerConfig.getMaxCableNetworkSize());
        while (!queue.isEmpty() && visited.size() < maxNodes) {
            BlockPos curPos = queue.poll();
            BlockEntity curBe = level.getBlockEntity(curPos);
            UniversalCableBlockEntity curUni = (curBe instanceof UniversalCableBlockEntity uc) ? uc : null;
            FluidPipeBlockEntity curFp = (curBe instanceof FluidPipeBlockEntity fp) ? fp : null;

            for (Direction dir : Direction.values()) {
                if (curUni != null && (!curUni.isFluidChannelEnabled(dir) || curUni.getSideMode(dir) == CableSideMode.DISABLED)) {
                    continue;
                }
                BlockPos nPos = curPos.relative(dir);
                if (!level.isLoaded(nPos)) continue;

                Block nBlock = level.getBlockState(nPos).getBlock();
                if (nBlock instanceof UniversalCableBlock) {
                    if (level.getBlockEntity(nPos) instanceof UniversalCableBlockEntity peer
                            && peer.isFluidChannelEnabled(dir.getOpposite())
                            && peer.getSideMode(dir.getOpposite()) != CableSideMode.DISABLED) {
                        if (visited.add(nPos)) queue.add(nPos);
                    }
                    continue;
                } else if (nBlock instanceof FluidPipeBlock) {
                    if (visited.add(nPos)) queue.add(nPos);
                    continue;
                }

                Direction handlerSide = dir.getOpposite();
                ResourceHandler<FluidResource> handler = FluidPipeBlockEntity.getFluidResourceHandlerAt(level, nPos, handlerSide);
                if (handler == null) continue;

                BlockEntity be = level.getBlockEntity(nPos);
                boolean isConsumerOnly = isConsumerOnlyFluidBlock(be);
                boolean isTerminal = (be instanceof TerminalBlockEntity);
                if (isTerminal && foundTerminal == null) {
                    foundTerminal = (TerminalBlockEntity) be;
                }

                FluidPipeBlockEntity.FaceConfig fpCfg = curFp != null ? curFp.getFaceConfig(dir) : null;
                PipeMode faceMode;
                if (fpCfg != null) {
                    faceMode = fpCfg.getMode();
                } else if (curUni != null) {
                    CableSideMode sm = curUni.getSideMode(dir);
                    faceMode = switch (sm) {
                        case EXTRACT -> PipeMode.EXTRACT;
                        case INSERT -> PipeMode.REQUEST;
                        default -> PipeMode.PASSIVE;
                    };
                } else {
                    faceMode = PipeMode.PASSIVE;
                }

                if (faceMode == PipeMode.EXTRACT) {
                    activeExtractSources.add(nPos);
                    if (be instanceof FluidTankBlockEntity tankBe) {
                        activeExtractSources.add(tankBe.getControllerPos());
                    }
                }

                long key = nPos.asLong() ^ ((long) handlerSide.get3DDataValue() << 32);
                if (recorded.add(key)) {
                    endpoints.add(new FluidEndpoint(curPos, dir, faceMode, fpCfg, nPos, handlerSide, isConsumerOnly, isTerminal));
                }
            }
        }

        return new FluidNetworkSnapshot(endpoints, activeExtractSources, foundTerminal);
    }

    private boolean canAutomateFluid(Level level, BlockPos targetPos, @Nullable TerminalBlockEntity terminal) {
        UUID ownerUuid = terminal != null ? terminal.getOwnerUuid() : null;
        UUID teamId = terminal != null ? terminal.getLockedTeamId() : null;
        return FtbSecurityCompat.canAutomateAcrossPositions(level, this.worldPosition, targetPos, ownerUuid, teamId);
    }

    private static boolean isBlockedActiveFluidSource(Level level, BlockPos destPos, Set<BlockPos> activeExtractSources) {
        if (activeExtractSources.contains(destPos)) return true;
        if (level.getBlockEntity(destPos) instanceof FluidTankBlockEntity tankBe) {
            return activeExtractSources.contains(tankBe.getControllerPos());
        }
        return false;
    }

    private boolean flushBufferedFluid(Level level, BlockPos pos, FluidNetworkSnapshot snapshot) {
        if (this.storedFluid.isEmpty() || this.storedFluidAmount <= 0) return false;
        boolean changed = false;
        int budget = Math.min(this.storedFluidAmount, getMaxFluidTransfer());

        for (FluidEndpoint ep : snapshot.endpoints()) {
            if (budget <= 0 || this.storedFluidAmount <= 0) break;
            if (ep.pipeFaceMode() == PipeMode.EXTRACT) continue;
            if (isBlockedActiveFluidSource(level, ep.handlerPos(), snapshot.activeExtractSources())) continue;
            if (!canAutomateFluid(level, ep.handlerPos(), snapshot.terminal())) continue;
            if (ep.pipeFaceMode() == PipeMode.REQUEST && ep.fluidPipeCfg() != null && !ep.fluidPipeCfg().matchesFilter(this.storedFluid)) {
                continue;
            }

            ResourceHandler<FluidResource> target = FluidPipeBlockEntity.getFluidResourceHandlerAt(level, ep.handlerPos(), ep.handlerSide());
            if (target == null) continue;

            long free = computeExactFreeFluidSpace(level, ep.handlerPos(), target, this.storedFluid);
            if (free <= 0L) continue;

            int toSend = (int) Math.min((long) budget, free);
            try (Transaction tx = Transaction.open(null)) {
                int inserted = target.insert(this.storedFluid, toSend, tx);
                if (inserted > 0) {
                    tx.commit();
                    this.storedFluidAmount -= inserted;
                    budget -= inserted;
                    if (this.storedFluidAmount <= 0) {
                        this.storedFluidAmount = 0;
                        this.storedFluid = FluidResource.EMPTY;
                    }
                    changed = true;
                }
            }
        }
        return changed;
    }

    private boolean tickFluidExtractFace(Level level, BlockPos pos, Direction srcFace, FaceConfig cfg, int effectiveRate, FluidNetworkSnapshot snapshot) {
        BlockPos srcPos = pos.relative(srcFace);
        if (!canAutomateFluid(level, srcPos, snapshot.terminal())) return false;

        ResourceHandler<FluidResource> srcHandler = FluidPipeBlockEntity.getFluidResourceHandlerAt(level, srcPos, srcFace.getOpposite());
        if (srcHandler == null) return false;

        List<FluidEndpoint> destinations = new ArrayList<>();
        for (FluidEndpoint ep : snapshot.endpoints()) {
            if (ep.pipeFaceMode() == PipeMode.REQUEST || ep.isConsumerOnly()) destinations.add(ep);
        }
        for (FluidEndpoint ep : snapshot.endpoints()) {
            if (ep.pipeFaceMode() != PipeMode.REQUEST && !ep.isConsumerOnly() && ep.isTerminal()) destinations.add(ep);
        }
        for (FluidEndpoint ep : snapshot.endpoints()) {
            if (ep.pipeFaceMode() != PipeMode.REQUEST && !ep.isConsumerOnly() && !ep.isTerminal()) destinations.add(ep);
        }
        if (destinations.isEmpty()) return false;

        int numDests = destinations.size();
        int remainingRate = effectiveRate;
        boolean movedAny = false;

        for (int slot = 0; slot < srcHandler.size() && remainingRate > 0; slot++) {
            FluidResource res = srcHandler.getResource(slot);
            if (res.isEmpty()) continue;
            long available = srcHandler.getAmountAsLong(slot);
            if (available <= 0L) continue;

            int maxPull = (int) Math.min(available, remainingRate);
            if (maxPull <= 0) continue;

            int simExtracted;
            try (Transaction simTx = Transaction.open(null)) {
                simExtracted = srcHandler.extract(slot, res, maxPull, simTx);
            }
            if (simExtracted <= 0) continue;

            int slotBudget = simExtracted;
            int startOffset = cfg.isRoundRobin() ? Math.floorMod(cfg.getRoundRobinIndex(), numDests) : 0;

            for (int step = 0; step < numDests && slotBudget > 0; step++) {
                int destIndex = (startOffset + step) % numDests;
                FluidEndpoint destEp = destinations.get(destIndex);

                if (isSameMultiblockTank(level, srcPos, destEp.handlerPos())) continue;
                if (destEp.pipeFaceMode() == PipeMode.EXTRACT) continue;
                if (isBlockedActiveFluidSource(level, destEp.handlerPos(), snapshot.activeExtractSources())) continue;
                if (!canAutomateFluid(level, destEp.handlerPos(), snapshot.terminal())) continue;
                if (destEp.pipeFaceMode() == PipeMode.REQUEST && destEp.fluidPipeCfg() != null && !destEp.fluidPipeCfg().matchesFilter(res)) {
                    continue;
                }

                ResourceHandler<FluidResource> destHandler = FluidPipeBlockEntity.getFluidResourceHandlerAt(level, destEp.handlerPos(), destEp.handlerSide());
                if (destHandler == null) continue;

                long free = computeExactFreeFluidSpace(level, destEp.handlerPos(), destHandler, res);
                if (free <= 0L) continue;

                int clamped = (int) Math.min((long) slotBudget, free);
                if (clamped <= 0) continue;

                int canAccept;
                try (Transaction simTx = Transaction.open(null)) {
                    canAccept = destHandler.insert(res, clamped, simTx);
                }
                if (canAccept <= 0) continue;

                int extracted;
                try (Transaction extTx = Transaction.open(null)) {
                    extracted = srcHandler.extract(slot, res, Math.min(clamped, canAccept), extTx);
                    if (extracted > 0) extTx.commit();
                }
                if (extracted <= 0) break;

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
                    movedAny = true;
                    slotBudget -= inserted;
                    remainingRate -= inserted;
                    if (cfg.isRoundRobin()) {
                        cfg.setRoundRobinIndex((destIndex + 1) % numDests);
                        return true;
                    }
                }
            }
        }
        return movedAny;
    }

    private boolean tickFluidRequestFace(Level level, BlockPos pos, Direction destFace, FaceConfig cfg, int effectiveRate, FluidNetworkSnapshot snapshot) {
        BlockPos destPos = pos.relative(destFace);
        if (!canAutomateFluid(level, destPos, snapshot.terminal())) return false;

        ResourceHandler<FluidResource> destHandler = FluidPipeBlockEntity.getFluidResourceHandlerAt(level, destPos, destFace.getOpposite());
        if (destHandler == null) return false;

        // Zero-space guard: if destination tank is full, do nothing
        if (!hasAnyFreeFluidSpace(level, destPos, destHandler)) {
            return false;
        }

        List<FluidEndpoint> sources = new ArrayList<>();
        for (FluidEndpoint ep : snapshot.endpoints()) {
            if (ep.isConsumerOnly()) continue;
            if (isSameMultiblockTank(level, ep.handlerPos(), destPos)) continue;
            if (ep.pipeFaceMode() == PipeMode.REQUEST) continue;
            if (!canAutomateFluid(level, ep.handlerPos(), snapshot.terminal())) continue;
            sources.add(ep);
        }
        if (sources.isEmpty()) return false;

        int numSources = sources.size();
        int remainingRate = effectiveRate;
        boolean movedAny = false;
        int startOffset = cfg.isRoundRobin() ? Math.floorMod(cfg.getRoundRobinIndex(), numSources) : 0;

        for (int step = 0; step < numSources && remainingRate > 0; step++) {
            int srcIndex = (startOffset + step) % numSources;
            FluidEndpoint srcEp = sources.get(srcIndex);
            ResourceHandler<FluidResource> srcHandler = FluidPipeBlockEntity.getFluidResourceHandlerAt(level, srcEp.handlerPos(), srcEp.handlerSide());
            if (srcHandler == null) continue;

            for (int slot = 0; slot < srcHandler.size() && remainingRate > 0; slot++) {
                FluidResource res = srcHandler.getResource(slot);
                if (res.isEmpty()) continue;
                long available = srcHandler.getAmountAsLong(slot);
                if (available <= 0L) continue;

                long free = computeExactFreeFluidSpace(level, destPos, destHandler, res);
                if (free <= 0L) continue;

                int maxPull = (int) Math.min(Math.min((long) remainingRate, free), available);
                if (maxPull <= 0) continue;

                int canAccept;
                try (Transaction simTx = Transaction.open(null)) {
                    canAccept = destHandler.insert(res, maxPull, simTx);
                }
                if (canAccept <= 0) continue;

                int extracted;
                try (Transaction extTx = Transaction.open(null)) {
                    extracted = srcHandler.extract(slot, res, Math.min(maxPull, canAccept), extTx);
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
                    movedAny = true;
                    remainingRate -= inserted;
                    if (cfg.isRoundRobin()) {
                        cfg.setRoundRobinIndex((srcIndex + 1) % numSources);
                        return true;
                    }
                }
            }
        }
        return movedAny;
    }

    // ----------------------------------------------------
    // PER-FACE ITEM LOGIC (Capabilities.Item.BLOCK + Anti-Loop)
    // ----------------------------------------------------

    private boolean tickItemExtractFace(Level level, BlockPos pos, Direction dir, FaceConfig cfg, int effectiveMaxTransfer) {
        BlockPos neighborPos = pos.relative(dir);
        TerminalBlockEntity terminal = ItemPipeBlockEntity.findConnectedTerminal(level, pos);
        if (terminal != null && !terminal.isExternalAutomationAllowed()) return false;
        if (!canAutomateFluid(level, neighborPos, terminal)) return false;

        ResourceHandler<ItemResource> source = getItemHandlerAt(level, neighborPos, dir.getOpposite());
        if (source == null) return false;

        for (int slot = 0; slot < source.size(); slot++) {
            ItemResource res = source.getResource(slot);
            if (res.isEmpty()) continue;
            ItemStack stack = res.toStack(1);
            if (!cfg.shouldTransferItem(stack)) continue;

            int toPull = Math.min(effectiveMaxTransfer, (int) Math.min(source.getAmountAsLong(slot), stack.getMaxStackSize()));
            if (toPull <= 0) continue;

            // Priority 1: Connected Terminal storage drives
            if (terminal != null && canAutomateFluid(level, terminal.getBlockPos(), terminal)) {
                int accepted = terminal.insertItemToDrives(res.toStack(toPull), true);
                if (accepted > 0) {
                    int extracted;
                    try (Transaction extTx = Transaction.open(null)) {
                        extracted = source.extract(slot, res, accepted, extTx);
                        if (extracted > 0) extTx.commit();
                    }
                    if (extracted > 0) {
                        ItemStack rem = terminal.insertItemToDrivesAndReturnRemainder(res.toStack(extracted));
                        if (!rem.isEmpty()) {
                            try (Transaction refTx = Transaction.open(null)) {
                                int refunded = source.insert(ItemResource.of(rem), rem.getCount(), refTx);
                                if (refunded > 0) refTx.commit();
                            }
                        }
                        terminal.consumeOperationEnergy();
                        return true;
                    }
                }
            }

            // Priority 2: Other connected destination inventories
            int moved = routeItemToConsumers(level, pos, dir, cfg, res, toPull, false);
            if (moved > 0) {
                return true;
            }
        }
        return false;
    }

    private boolean tickItemRequestFace(Level level, BlockPos pos, Direction dir, FaceConfig cfg, int effectiveMaxTransfer) {
        BlockPos destPos = pos.relative(dir);
        TerminalBlockEntity terminal = ItemPipeBlockEntity.findConnectedTerminal(level, pos);
        if (terminal != null && !terminal.isExternalAutomationAllowed()) return false;
        if (!canAutomateFluid(level, destPos, terminal)) return false;

        ResourceHandler<ItemResource> dest = getItemHandlerAt(level, destPos, dir.getOpposite());
        if (dest == null) return false;

        return fulfillInsertDestination(level, pos, dir, cfg, dest, effectiveMaxTransfer, terminal);
    }

    private int routeItemToConsumers(Level level, BlockPos startPos, @Nullable Direction fromDir, FaceConfig cfg, ItemResource resource, int amount, boolean simulateOnly) {
        return routeItemToConsumers(level, startPos, fromDir, cfg, resource, amount, simulateOnly, true, null);
    }

    private int routeItemToConsumers(Level level, BlockPos startPos, @Nullable Direction fromDir, FaceConfig cfg, ItemResource resource, int amount, boolean simulateOnly, boolean pullFromSource, @Nullable TransactionContext tx) {
        if (amount <= 0 || resource.isEmpty() || level == null) return 0;

        BlockPos sourcePos = fromDir != null ? startPos.relative(fromDir) : null;
        TerminalBlockEntity terminal = ItemPipeBlockEntity.findConnectedTerminal(level, startPos);

        // Priority 1 (External Push into cable): Route directly into connected AIO Terminal drives when allowed
        if (!pullFromSource
                && terminal != null
                && (sourcePos == null || !terminal.getBlockPos().equals(sourcePos))
                && terminal.isExternalAutomationAllowed()
                && canAutomateFluid(level, terminal.getBlockPos(), terminal)) {
            int accepted = terminal.insertItemToDrives(resource.toStack(amount), true);
            if (accepted > 0) {
                if (simulateOnly) return accepted;
                ItemStack rem = terminal.insertItemToDrivesAndReturnRemainder(resource.toStack(accepted));
                int inserted = accepted - rem.getCount();
                if (inserted > 0) {
                    terminal.consumeOperationEnergy();
                    return inserted;
                }
            }
        }

        Set<BlockPos> visitedCables = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        queue.add(startPos);
        visitedCables.add(startPos);

        int maxHops = Math.max(256, ServerConfig.getMaxCableNetworkSize());
        int checked = 0;

        record Candidate(ResourceHandler<ItemResource> target, BlockPos pos, Direction side) {}
        List<Candidate> candidates = new ArrayList<>();

        while (!queue.isEmpty() && checked < maxHops) {
            BlockPos curCable = queue.poll();
            checked++;
            BlockEntity curBe = level.getBlockEntity(curCable);
            UniversalCableBlockEntity curUni = (curBe instanceof UniversalCableBlockEntity uc) ? uc : null;
            ItemPipeBlockEntity curIp = (curBe instanceof ItemPipeBlockEntity ip) ? ip : null;

            for (Direction dir : Direction.values()) {
                if (curCable.equals(startPos) && fromDir != null && dir == fromDir) {
                    continue;
                }
                if (curUni != null && (!curUni.isItemChannelEnabled(dir) || curUni.getSideMode(dir) == CableSideMode.DISABLED)) {
                    continue;
                }

                BlockPos neighborPos = curCable.relative(dir);
                if (!level.isLoaded(neighborPos)) continue;

                Block neighborBlock = level.getBlockState(neighborPos).getBlock();

                if (neighborBlock instanceof UniversalCableBlock) {
                    if (level.getBlockEntity(neighborPos) instanceof UniversalCableBlockEntity peer
                            && peer.isItemChannelEnabled(dir.getOpposite())
                            && peer.getSideMode(dir.getOpposite()) != CableSideMode.DISABLED) {
                        if (visitedCables.add(neighborPos)) queue.add(neighborPos);
                    }
                    continue;
                } else if (neighborBlock instanceof ItemPipeBlock) {
                    if (visitedCables.add(neighborPos)) queue.add(neighborPos);
                    continue;
                }

                if (curUni != null) {
                    if (!curUni.isItemChannelEnabled(dir)) continue;
                    CableSideMode mode = curUni.getSideMode(dir);
                    if (mode != CableSideMode.INSERT && mode != CableSideMode.NORMAL) continue;
                    if (mode == CableSideMode.INSERT && !curUni.getFaceConfig(dir).shouldTransferItem(resource.toStack(1))) {
                        continue;
                    }
                } else if (curIp != null) {
                    PipeMode pm = curIp.getMode(dir);
                    if (pm == PipeMode.EXTRACT) continue;
                    if (pm == PipeMode.REQUEST && !curIp.getFaceConfig(dir).shouldTransfer(resource.toStack(1))) {
                        continue;
                    }
                }

                if (sourcePos != null && neighborPos.equals(sourcePos)) continue;
                if (terminal != null && neighborPos.equals(terminal.getBlockPos())) continue; // Already checked as Priority 1
                if (!canAutomateFluid(level, neighborPos, terminal)) continue;

                ResourceHandler<ItemResource> target = getItemHandlerAt(level, neighborPos, dir.getOpposite());
                if (target != null) {
                    candidates.add(new Candidate(target, neighborPos, dir.getOpposite()));
                }
            }
        }

        if (candidates.isEmpty()) return 0;

        int num = candidates.size();
        int start = cfg.isRoundRobin() ? Math.floorMod(cfg.getRoundRobinIndex(), num) : 0;
        for (int i = 0; i < num; i++) {
            int idx = (start + i) % num;
            Candidate cand = candidates.get(idx);

            int canAccept;
            try (Transaction simTx = Transaction.open(tx)) {
                canAccept = cand.target().insert(resource, amount, simTx);
            }
            if (canAccept <= 0) continue;
            if (simulateOnly) return canAccept;

            if (pullFromSource && fromDir != null && sourcePos != null) {
                ResourceHandler<ItemResource> source = getItemHandlerAt(level, sourcePos, fromDir.getOpposite());
                if (source == null) return 0;

                int extracted;
                try (Transaction extTx = Transaction.open(tx)) {
                    extracted = source.extract(resource, canAccept, extTx);
                    if (extracted > 0) extTx.commit();
                }
                if (extracted <= 0) continue;

                int inserted;
                try (Transaction insTx = Transaction.open(tx)) {
                    inserted = cand.target().insert(resource, extracted, insTx);
                    if (inserted > 0) insTx.commit();
                }
                if (inserted < extracted) {
                    int leftover = extracted - inserted;
                    try (Transaction refTx = Transaction.open(tx)) {
                        int refunded = source.insert(resource, leftover, refTx);
                        if (refunded > 0) refTx.commit();
                    }
                }
                if (inserted > 0) {
                    if (cfg.isRoundRobin()) cfg.setRoundRobinIndex((idx + 1) % num);
                    return inserted;
                }
            } else {
                try (Transaction insTx = Transaction.open(tx)) {
                    int inserted = cand.target().insert(resource, canAccept, insTx);
                    if (inserted > 0) {
                        insTx.commit();
                        if (cfg.isRoundRobin()) cfg.setRoundRobinIndex((idx + 1) % num);
                        return inserted;
                    }
                }
            }
        }

        return 0;
    }

    private boolean fulfillInsertDestination(
            Level level,
            BlockPos startPos,
            Direction insertDir,
            FaceConfig cfg,
            ResourceHandler<ItemResource> dest,
            int maxTransfer,
            @Nullable TerminalBlockEntity terminal
    ) {
        if (level == null || dest == null || maxTransfer <= 0) return false;
        BlockPos destPos = startPos.relative(insertDir);

        // Priority 1: Pull matching items from connected Terminal drives
        if (terminal != null && canAutomateFluid(level, terminal.getBlockPos(), terminal)) {
            List<ItemStack> prototypes = new ArrayList<>();
            if (cfg.hasFilter() && !cfg.isBlacklist()) {
                SimpleContainer filters = cfg.getFilterContainer();
                for (int i = 0; i < filters.getContainerSize(); i++) {
                    ItemStack f = filters.getItem(i);
                    if (!f.isEmpty() && cfg.shouldTransferItem(f)) prototypes.add(f);
                }
            } else {
                for (ItemStack proto : terminal.getDistinctStoredItemPrototypes()) {
                    if (cfg.shouldTransferItem(proto)) prototypes.add(proto);
                }
            }
            for (ItemStack proto : prototypes) {
                ItemResource res = ItemResource.of(proto);
                int toTry = Math.min(maxTransfer, proto.getMaxStackSize());
                int canAccept;
                try (Transaction simTx = Transaction.open(null)) {
                    canAccept = dest.insert(res, toTry, simTx);
                }
                if (canAccept <= 0) continue;

                int stored = terminal.getStoredItemCount(proto, cfg.isMatchNbt());
                int toExtract = Math.min(canAccept, stored);
                if (toExtract <= 0) continue;

                ItemStack extracted = terminal.extractItemFromDrives(proto, toExtract, cfg.isMatchNbt());
                if (extracted.isEmpty()) continue;

                int inserted;
                try (Transaction insTx = Transaction.open(null)) {
                    inserted = dest.insert(ItemResource.of(extracted), extracted.getCount(), insTx);
                    if (inserted > 0) insTx.commit();
                }
                if (inserted < extracted.getCount()) {
                    terminal.insertItemToDrives(extracted.copyWithCount(extracted.getCount() - inserted), false);
                }
                if (inserted > 0) {
                    terminal.consumeOperationEnergy();
                    return true;
                }
            }
        }

        // Priority 2: Pull from other connected inventories (strictly excluding destPos & other INSERT/REQUEST faces)
        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        queue.add(startPos);
        visited.add(startPos);

        record SourceEndpoint(ResourceHandler<ItemResource> handler, BlockPos pos, Direction side) {}
        List<SourceEndpoint> sources = new ArrayList<>();

        while (!queue.isEmpty() && visited.size() < 256) {
            BlockPos curCable = queue.poll();
            BlockEntity curBe = level.getBlockEntity(curCable);
            UniversalCableBlockEntity curUni = (curBe instanceof UniversalCableBlockEntity uc) ? uc : null;
            ItemPipeBlockEntity curIp = (curBe instanceof ItemPipeBlockEntity ip) ? ip : null;

            for (Direction d : Direction.values()) {
                if (curUni != null && (!curUni.isItemChannelEnabled(d) || curUni.getSideMode(d) == CableSideMode.DISABLED)) {
                    continue;
                }
                BlockPos nPos = curCable.relative(d);
                if (!level.isLoaded(nPos)) continue;

                Block nBlock = level.getBlockState(nPos).getBlock();
                if (nBlock instanceof UniversalCableBlock) {
                    if (level.getBlockEntity(nPos) instanceof UniversalCableBlockEntity peer
                            && peer.isItemChannelEnabled(d.getOpposite())
                            && peer.getSideMode(d.getOpposite()) != CableSideMode.DISABLED) {
                        if (visited.add(nPos)) queue.add(nPos);
                    }
                    continue;
                } else if (nBlock instanceof ItemPipeBlock) {
                    if (visited.add(nPos)) queue.add(nPos);
                    continue;
                }

                if (nPos.equals(destPos)) continue; // Strict self-exclusion
                if (nBlock instanceof TerminalBlock) continue;
                if (!canAutomateFluid(level, nPos, terminal)) continue;

                if (curUni != null) {
                    if (!curUni.isItemChannelEnabled(d)) continue;
                    CableSideMode mode = curUni.getSideMode(d);
                    if (mode != CableSideMode.EXTRACT && mode != CableSideMode.NORMAL) continue;
                } else if (curIp != null) {
                    if (curIp.getMode(d) == PipeMode.REQUEST) continue;
                }

                ResourceHandler<ItemResource> src = getItemHandlerAt(level, nPos, d.getOpposite());
                if (src != null) {
                    sources.add(new SourceEndpoint(src, nPos, d.getOpposite()));
                }
            }
        }

        if (sources.isEmpty()) return false;

        int numSources = sources.size();
        int start = cfg.isRoundRobin() ? Math.floorMod(cfg.getRoundRobinIndex(), numSources) : 0;
        for (int s = 0; s < numSources; s++) {
            int idx = (start + s) % numSources;
            SourceEndpoint srcEp = sources.get(idx);
            ResourceHandler<ItemResource> src = srcEp.handler();
            for (int slot = 0; slot < src.size(); slot++) {
                ItemResource res = src.getResource(slot);
                if (res.isEmpty()) continue;
                ItemStack stack = res.toStack(1);
                if (!cfg.shouldTransferItem(stack)) continue;

                int available = (int) Math.min(src.getAmountAsLong(slot), stack.getMaxStackSize());
                int toTry = Math.min(maxTransfer, available);
                if (toTry <= 0) continue;

                int canAccept;
                try (Transaction simTx = Transaction.open(null)) {
                    canAccept = dest.insert(res, toTry, simTx);
                }
                if (canAccept <= 0) continue;

                int extracted;
                try (Transaction extTx = Transaction.open(null)) {
                    extracted = src.extract(slot, res, canAccept, extTx);
                    if (extracted > 0) extTx.commit();
                }
                if (extracted <= 0) continue;

                int inserted;
                try (Transaction insTx = Transaction.open(null)) {
                    inserted = dest.insert(res, extracted, insTx);
                    if (inserted > 0) insTx.commit();
                }
                if (inserted < extracted) {
                    int leftover = extracted - inserted;
                    try (Transaction refTx = Transaction.open(null)) {
                        int refunded = src.insert(res, leftover, refTx);
                        if (refunded > 0) refTx.commit();
                    }
                }
                if (inserted > 0) {
                    if (cfg.isRoundRobin()) cfg.setRoundRobinIndex((idx + 1) % numSources);
                    return true;
                }
            }
        }
        return false;
    }

    public static @Nullable ResourceHandler<ItemResource> getItemHandlerAt(Level level, BlockPos pos, Direction side) {
        if (level == null || !level.isLoaded(pos)) return null;
        Block block = level.getBlockState(pos).getBlock();
        if (block instanceof ItemPipeBlock || block instanceof UniversalCableBlock) return null;
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof DriveBayBlockEntity) return null;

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

    // ----------------------------------------------------
    // MENU, SYNC & PERSISTENCE (Per-Face Isolated)
    // ----------------------------------------------------

    public void openMenu(Player player) {
        openMenu(player, Direction.NORTH);
    }

    public void openMenu(Player player, Direction face) {
        Direction targetFace = face != null ? face : Direction.NORTH;
        if (player instanceof ServerPlayer serverPlayer) {
            CompoundTag syncTag = createFaceSyncTag(serverPlayer.level().registryAccess(), targetFace);
            MenuProvider faceProvider = new MenuProvider() {
                @Override
                public Component getDisplayName() {
                    return UniversalCableBlockEntity.this.getDisplayName();
                }

                @Override
                public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player p) {
                    return new UniversalCableMenu(containerId, playerInventory, UniversalCableBlockEntity.this, targetFace);
                }
            };
            serverPlayer.openMenu(faceProvider, buffer -> buffer.writeNbt(syncTag));
        }
    }

    public CompoundTag createFaceSyncTag(HolderLookup.Provider registries, Direction face) {
        FaceConfig cfg = getFaceConfig(face);
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        cfg.save(out, true);
        CompoundTag tag = out.buildResult();
        tag.putLong("CablePos", getBlockPos().asLong());
        tag.putInt("Face", face.get3DDataValue());
        tag.putInt("StoredEnergy", this.storedEnergy);
        if (!this.storedFluid.isEmpty() && this.storedFluidAmount > 0) {
            tag.putString("StoredFluid", BuiltInRegistries.FLUID.getKey(this.storedFluid.getFluid()).toString());
        }
        for (int i = 0; i < 6; i++) {
            tag.putInt("SideMode_" + i, getSideMode(Direction.from3DDataValue(i)).ordinal());
        }
        return tag;
    }

    public CompoundTag createFullSyncTag(HolderLookup.Provider registries) {
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        saveAllFaces(out, false);
        CompoundTag tag = out.buildResult();
        tag.putLong("CablePos", getBlockPos().asLong());
        tag.putInt("StoredEnergy", this.storedEnergy);
        return tag;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.aioterminalmod.universal_cable");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new UniversalCableMenu(containerId, playerInventory, this, Direction.NORTH);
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
    public void onDataPacket(net.minecraft.network.Connection net, ValueInput valueInput) {
        super.onDataPacket(net, valueInput);
        requestModelDataUpdate();
    }

    @Override
    public void handleUpdateTag(ValueInput input) {
        super.handleUpdateTag(input);
        requestModelDataUpdate();
    }

    private void saveAllFaces(ValueOutput output, boolean includeUpgrades) {
        for (Direction dir : Direction.values()) {
            getFaceConfig(dir).save(output.child("Face_" + dir.getName()), includeUpgrades);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", this.storedEnergy);
        output.putInt("StoredFluidAmount", this.storedFluidAmount);
        if (!this.storedFluid.isEmpty() && this.storedFluidAmount > 0) {
            output.putString("StoredFluid", BuiltInRegistries.FLUID.getKey(this.storedFluid.getFluid()).toString());
            if (!this.storedFluid.getComponentsPatch().isEmpty()) {
                output.store("StoredFluidComponents", net.minecraft.core.component.DataComponentPatch.CODEC, this.storedFluid.getComponentsPatch());
            }
        }
        saveAllFaces(output, true);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedEnergy = Math.max(0, Math.min(MAX_ENERGY, input.getIntOr("StoredEnergy", 0)));
        int fluidCap = Math.max(MAX_FLUID, getMaxFluidTransfer());
        this.storedFluidAmount = Math.max(0, Math.min(fluidCap, input.getIntOr("StoredFluidAmount", 0)));
        String fluidId = input.getStringOr("StoredFluid", "");
        if (!fluidId.isEmpty() && this.storedFluidAmount > 0) {
            Identifier parsed = Identifier.tryParse(fluidId);
            Fluid f = parsed != null
                    ? BuiltInRegistries.FLUID.get(parsed).map(net.minecraft.core.Holder::value).orElse(Fluids.EMPTY)
                    : Fluids.EMPTY;
            if (f != Fluids.EMPTY) {
                var patch = input.read("StoredFluidComponents", net.minecraft.core.component.DataComponentPatch.CODEC)
                        .orElse(net.minecraft.core.component.DataComponentPatch.EMPTY);
                this.storedFluid = FluidResource.of(f, patch);
            } else {
                this.storedFluid = FluidResource.EMPTY;
                this.storedFluidAmount = 0;
            }
        } else {
            this.storedFluid = FluidResource.EMPTY;
            this.storedFluidAmount = 0;
        }

        boolean hasPerFaceData = false;
        for (Direction dir : Direction.values()) {
            var childOpt = input.child("Face_" + dir.getName());
            if (childOpt.isPresent()) {
                getFaceConfig(dir).load(childOpt.get());
                hasPerFaceData = true;
            }
        }

        if (!hasPerFaceData) {
            // Migrate legacy single-config saves cleanly to per-face configs
            boolean legItem = input.getBooleanOr("ItemChannel", true);
            boolean legFluid = input.getBooleanOr("FluidChannel", true);
            boolean legEnergy = input.getBooleanOr("EnergyChannel", true);
            boolean legBlack = input.getBooleanOr("Blacklist", false);
            boolean legNbt = input.getBooleanOr("MatchNbt", false);
            boolean legTag = input.getBooleanOr("MatchTag", false);
            boolean legRr = input.getBooleanOr("RoundRobin", false);

            NonNullList<ItemStack> legFilters = NonNullList.withSize(9, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(input.childOrEmpty("Filters"), legFilters);
            NonNullList<ItemStack> legUpgrades = NonNullList.withSize(2, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(input.childOrEmpty("Upgrades"), legUpgrades);

            for (Direction dir : Direction.values()) {
                FaceConfig cfg = getFaceConfig(dir);
                int ord = input.getIntOr("SideMode_" + dir.get3DDataValue(), CableSideMode.NORMAL.ordinal());
                cfg.setSideMode((ord >= 0 && ord < CableSideMode.values().length) ? CableSideMode.values()[ord] : CableSideMode.NORMAL);
                cfg.setItemChannelEnabled(legItem);
                cfg.setFluidChannelEnabled(legFluid);
                cfg.setEnergyChannelEnabled(legEnergy);
                cfg.setBlacklist(legBlack);
                cfg.setMatchNbt(legNbt);
                cfg.setMatchTag(legTag);
                cfg.setRoundRobin(legRr);
                for (int i = 0; i < 9; i++) cfg.getFilterContainer().setItem(i, legFilters.get(i).copy());
                // Only migrate upgrades to NORTH once so items are never duplicated
                if (dir == Direction.NORTH) {
                    for (int i = 0; i < 2; i++) cfg.getUpgradeContainer().setItem(i, legUpgrades.get(i).copy());
                } else {
                    for (int i = 0; i < 2; i++) cfg.getUpgradeContainer().setItem(i, ItemStack.EMPTY);
                }
            }
        }
    }

    public void loadFromItem(ItemStack stack) {
        if (stack.isEmpty() || level == null) return;
        var customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            if (!tag.isEmpty()) {
                ValueInput in = net.minecraft.world.level.storage.TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag);
                this.loadAdditional(in);
                setChanged();
            }
        }
    }

    public ItemStack createItemWithData(Block block) {
        ItemStack stack = new ItemStack(block);
        if (level != null) {
            TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            out.putInt("StoredEnergy", this.storedEnergy);
            out.putInt("StoredFluidAmount", this.storedFluidAmount);
            if (!this.storedFluid.isEmpty() && this.storedFluidAmount > 0) {
                out.putString("StoredFluid", BuiltInRegistries.FLUID.getKey(this.storedFluid.getFluid()).toString());
                if (!this.storedFluid.getComponentsPatch().isEmpty()) {
                    out.store("StoredFluidComponents", net.minecraft.core.component.DataComponentPatch.CODEC, this.storedFluid.getComponentsPatch());
                }
            }
            saveAllFaces(out, false);
            stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                    net.minecraft.world.item.component.CustomData.of(out.buildResult()));
        }
        return stack;
    }
}
