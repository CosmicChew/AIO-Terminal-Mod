package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.CableSideMode;
import com.cosmicchew.terminalmod.block.ItemPipeBlock;
import com.cosmicchew.terminalmod.block.UniversalCableBlock;
import com.cosmicchew.terminalmod.block.PowerCableBlock;
import com.cosmicchew.terminalmod.block.TerminalBlock;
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

import java.util.*;

public class UniversalCableBlockEntity extends BlockEntity implements MenuProvider, IItemConduit {
    public static final int MAX_ENERGY = 20_000;
    public static final int MAX_ENERGY_TRANSFER = 4_000;
    public static final int MAX_FLUID = 8_000;
    public static final int MAX_FLUID_TRANSFER = 2_000;
    public static final int MAX_ITEM_TRANSFER = 16;

    public static int getMaxEnergyTransfer() {
        return com.cosmicchew.terminalmod.config.ServerConfig.getPowerCableTransferRate();
    }

    public static int getMaxFluidTransfer() {
        return com.cosmicchew.terminalmod.config.ServerConfig.getFluidPipeTransferRate();
    }

    public static int getMaxItemTransfer() {
        return com.cosmicchew.terminalmod.config.ServerConfig.getItemPipeTransferRate();
    }

    private int storedEnergy = 0;
    private Fluid storedFluid = Fluids.EMPTY;
    private int storedFluidAmount = 0;

    private boolean itemChannelEnabled = true;
    private boolean fluidChannelEnabled = true;
    private boolean energyChannelEnabled = true;
    private boolean blacklist = false;
    private boolean matchNbt = false;
    private boolean matchTag = false;
    private boolean roundRobin = false;
    private int roundRobinIndex = 0;

    private final CableSideMode[] sideModes = new CableSideMode[6];
    private final SimpleContainer filterContainer = new SimpleContainer(9);
    private final SimpleContainer upgradeContainer = new SimpleContainer(2) {
        @Override
        public void setChanged() {
            super.setChanged();
            UniversalCableBlockEntity.this.setChanged();
        }
    };

    protected final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> sideModes[0].ordinal();
                case 1 -> sideModes[1].ordinal();
                case 2 -> sideModes[2].ordinal();
                case 3 -> sideModes[3].ordinal();
                case 4 -> sideModes[4].ordinal();
                case 5 -> sideModes[5].ordinal();
                case 6 -> itemChannelEnabled ? 1 : 0;
                case 7 -> fluidChannelEnabled ? 1 : 0;
                case 8 -> energyChannelEnabled ? 1 : 0;
                case 9 -> blacklist ? 1 : 0;
                case 10 -> storedEnergy & 0xFFFF;
                case 11 -> (storedEnergy >> 16) & 0xFFFF;
                case 12 -> matchNbt ? 1 : 0;
                case 13 -> matchTag ? 1 : 0;
                case 14 -> roundRobin ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0, 1, 2, 3, 4, 5 -> {
                    if (value >= 0 && value < CableSideMode.values().length) {
                        sideModes[index] = CableSideMode.values()[value];
                    }
                }
                case 6 -> itemChannelEnabled = value != 0;
                case 7 -> fluidChannelEnabled = value != 0;
                case 8 -> energyChannelEnabled = value != 0;
                case 9 -> blacklist = value != 0;
                case 12 -> matchNbt = value != 0;
                case 13 -> matchTag = value != 0;
                case 14 -> roundRobin = value != 0;
            }
        }

        @Override
        public int getCount() {
            return 15;
        }
    };

    public UniversalCableBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.UNIVERSAL_CABLE_BLOCK_ENTITY.get(), pos, blockState);
        for (int i = 0; i < 6; i++) {
            sideModes[i] = CableSideMode.NORMAL;
        }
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
        return storedFluid;
    }

    public int getStoredFluidAmount() {
        return storedFluidAmount;
    }

    public void setStoredFluid(Fluid fluid, int amount) {
        this.storedFluid = fluid;
        this.storedFluidAmount = Math.max(0, Math.min(MAX_FLUID, amount));
        if (this.storedFluidAmount <= 0) {
            this.storedFluid = Fluids.EMPTY;
        }
        setChanged();
    }

    @Override
    public boolean canConductItems() {
        return this.itemChannelEnabled;
    }

    @Override
    public boolean canConnectItemSide(Direction side) {
        return this.itemChannelEnabled && getSideMode(side) != CableSideMode.DISABLED;
    }

    @Override
    public boolean canIndexSideAsStorage(Direction side) {
        return this.itemChannelEnabled && getSideMode(side) == CableSideMode.NORMAL;
    }

    public boolean isItemChannelEnabled() {
        return itemChannelEnabled;
    }

    public void setItemChannelEnabled(boolean enabled) {
        this.itemChannelEnabled = enabled;
        setChanged();
        if (level != null && !level.isClientSide()) {
            ItemPipeBlock.notifyConnectedTerminals(level, worldPosition);
        }
    }

    public boolean isFluidChannelEnabled() {
        return fluidChannelEnabled;
    }

    public void setFluidChannelEnabled(boolean enabled) {
        this.fluidChannelEnabled = enabled;
        setChanged();
    }

    public boolean isEnergyChannelEnabled() {
        return energyChannelEnabled;
    }

    public void setEnergyChannelEnabled(boolean enabled) {
        this.energyChannelEnabled = enabled;
        setChanged();
    }

    public boolean isBlacklist() {
        return blacklist;
    }

    public void setBlacklist(boolean blacklist) {
        this.blacklist = blacklist;
        setChanged();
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

    public CableSideMode getSideMode(Direction direction) {
        return sideModes[direction.get3DDataValue()];
    }

    public void setSideMode(Direction direction, CableSideMode mode) {
        sideModes[direction.get3DDataValue()] = mode;
        setChanged();
        if (level != null && !level.isClientSide()) {
            ItemPipeBlock.notifyConnectedTerminals(level, worldPosition);
        }
    }

    public SimpleContainer getFilterContainer() {
        return filterContainer;
    }

    public CableSideMode cycleSideMode(Direction side, @Nullable Player player) {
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
            boolean shouldConnect = (next != CableSideMode.DISABLED) && UniversalCableBlock.canConnectTo(level, worldPosition, side);
            BlockState newState = state.setValue(UniversalCableBlock.getPropertyForDirection(side), shouldConnect);
            level.setBlock(worldPosition, newState, 3);
            level.sendBlockUpdated(worldPosition, state, newState, 3);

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
    // CAPABILITIES IMPLEMENTATION
    // ----------------------------------------------------

    public @Nullable EnergyHandler getEnergyHandler(@Nullable Direction side) {
        if (!energyChannelEnabled) return null;
        if (side != null && getSideMode(side) == CableSideMode.DISABLED) {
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
                if (amount <= 0 || !energyChannelEnabled) return 0;
                if (side != null && getSideMode(side) == CableSideMode.INSERT) {
                    return 0; // INSERT mode only pushes out
                }

                int space = MAX_ENERGY - storedEnergy;
                int toInsert = Math.min(amount, Math.min(space, getMaxEnergyTransfer()));
                if (toInsert <= 0) return 0;

                new RootCommitJournal(() -> {
                    storedEnergy += toInsert;
                    setChanged();
                }).updateSnapshots(transaction);
                return toInsert;
            }

            @Override
            public int extract(int amount, TransactionContext transaction) {
                if (amount <= 0 || storedEnergy <= 0 || !energyChannelEnabled) return 0;
                if (side != null && getSideMode(side) == CableSideMode.EXTRACT) {
                    return 0; // EXTRACT mode only pulls in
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
        if (!fluidChannelEnabled) return null;
        if (side != null && getSideMode(side) == CableSideMode.DISABLED) {
            return null;
        }

        return new ResourceHandler<>() {
            @Override
            public int size() {
                return 1;
            }

            @Override
            public FluidResource getResource(int index) {
                return (storedFluid == Fluids.EMPTY || storedFluidAmount <= 0)
                        ? FluidResource.EMPTY
                        : FluidResource.of(storedFluid);
            }

            @Override
            public long getAmountAsLong(int index) {
                return storedFluidAmount;
            }

            @Override
            public long getCapacityAsLong(int index, FluidResource resource) {
                return MAX_FLUID;
            }

            @Override
            public boolean isValid(int index, FluidResource resource) {
                return !resource.isEmpty() && (storedFluid == Fluids.EMPTY || resource.is(storedFluid));
            }

            @Override
            public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
                if (!fluidChannelEnabled || resource.isEmpty() || amount <= 0) return 0;
                if (side != null && getSideMode(side) == CableSideMode.INSERT) return 0;
                if (storedFluid != Fluids.EMPTY && storedFluidAmount > 0 && !resource.is(storedFluid)) return 0;

                int space = MAX_FLUID - storedFluidAmount;
                int toInsert = Math.min(amount, Math.min(space, getMaxFluidTransfer()));
                if (toInsert <= 0) return 0;

                new RootCommitJournal(() -> {
                    storedFluid = resource.getFluid();
                    storedFluidAmount += toInsert;
                    setChanged();
                }).updateSnapshots(transaction);
                return toInsert;
            }

            @Override
            public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
                if (!fluidChannelEnabled || resource.isEmpty() || storedFluid == Fluids.EMPTY || storedFluidAmount <= 0 || amount <= 0) return 0;
                if (side != null && getSideMode(side) == CableSideMode.EXTRACT) return 0;
                if (!resource.is(storedFluid)) return 0;

                int toExtract = Math.min(amount, Math.min(storedFluidAmount, getMaxFluidTransfer()));
                if (toExtract <= 0) return 0;

                new RootCommitJournal(() -> {
                    storedFluidAmount -= toExtract;
                    if (storedFluidAmount <= 0) {
                        storedFluidAmount = 0;
                        storedFluid = Fluids.EMPTY;
                    }
                    setChanged();
                }).updateSnapshots(transaction);
                return toExtract;
            }
        };
    }

    public @Nullable ResourceHandler<ItemResource> getItemResourceHandler(@Nullable Direction side) {
        if (!itemChannelEnabled) return null;
        if (side != null && getSideMode(side) == CableSideMode.DISABLED) {
            return null;
        }

        return new ResourceHandler<>() {
            @Override
            public int size() {
                return 1;
            }

            @Override
            public ItemResource getResource(int index) {
                return ItemResource.EMPTY;
            }

            @Override
            public long getAmountAsLong(int index) {
                return 0L;
            }

            @Override
            public long getCapacityAsLong(int index, ItemResource resource) {
                return 64L;
            }

            @Override
            public boolean isValid(int index, ItemResource resource) {
                return !resource.isEmpty() && shouldTransferItem(resource.toStack(1));
            }

            @Override
            public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
                if (!itemChannelEnabled || resource.isEmpty() || amount <= 0) return 0;
                if (side != null && getSideMode(side) == CableSideMode.INSERT) return 0;
                if (!shouldTransferItem(resource.toStack(1))) return 0;

                // Directly route item forward into connected consumers across the cable network
                if (level != null && !level.isClientSide()) {
                    return routeItemToConsumers(level, worldPosition, side, resource, amount);
                }
                return 0;
            }

            @Override
            public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
                return 0;
            }
        };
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

    // ----------------------------------------------------
    // CONCURRENT MULTI-CHANNEL SERVER TICK
    // ----------------------------------------------------

    public void serverTick(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide()) return;
        int baseInterval = Math.max(1, com.cosmicchew.terminalmod.config.ServerConfig.getCableTickInterval());
        int speedUpgrades = getSpeedUpgradeCount();
        int interval = Math.max(1, baseInterval / (1 + speedUpgrades * 2));
        if (level.getGameTime() % interval != 0) return;

        boolean changed = false;

        // ==========================================
        // 1. ENERGY CHANNEL
        // ==========================================
        if (energyChannelEnabled) {
            EnumSet<Direction> pulledEnergyThisTick = EnumSet.noneOf(Direction.class);

            // A. Pull FE from EXTRACT sides AND auto-pull from generators/producers in NORMAL mode
            for (Direction dir : Direction.values()) {
                CableSideMode sideMode = getSideMode(dir);
                if (sideMode == CableSideMode.DISABLED || sideMode == CableSideMode.INSERT) {
                    continue;
                }

                BlockPos neighborPos = pos.relative(dir);
                BlockEntity neighborBe = level.getBlockEntity(neighborPos);

                // Skip peer conduits in pull phase (handled in distribution/equalization phase)
                if (neighborBe instanceof UniversalCableBlockEntity || neighborBe instanceof PowerCableBlockEntity) {
                    continue;
                }

                EnergyHandler source = level.getCapability(Capabilities.Energy.BLOCK, neighborPos, dir.getOpposite());
                if (source != null) {
                    boolean shouldPull = (sideMode == CableSideMode.EXTRACT);
                    if (!shouldPull && sideMode == CableSideMode.NORMAL) {
                        // In NORMAL mode, auto-pull from generators and energy producers
                        if (neighborBe instanceof SolidGeneratorBlockEntity || neighborBe instanceof FluidGeneratorBlockEntity) {
                            shouldPull = true;
                        } else {
                            try (Transaction testTx = Transaction.open(null)) {
                                int canExt = source.extract(1, testTx);
                                int canRec = source.insert(1, testTx);
                                if (canExt > 0 && canRec == 0) {
                                    shouldPull = true;
                                }
                            }
                        }
                    }

                    if (shouldPull) {
                        int space = MAX_ENERGY - storedEnergy;
                        if (space <= 0) break;
                        int maxPull = Math.min(space, getMaxEnergyTransfer());
                        try (Transaction tx = Transaction.open(null)) {
                            int extracted = source.extract(maxPull, tx);
                            if (extracted > 0) {
                                tx.commit();
                                this.storedEnergy += extracted;
                                pulledEnergyThisTick.add(dir);
                                changed = true;
                            }
                        }
                    }
                }
            }

            // B. Push FE to INSERT and NORMAL consumers
            if (this.storedEnergy > 0) {
                record TargetConsumer(Direction dir, EnergyHandler handler, int maxAcceptable) {}
                List<TargetConsumer> consumers = new ArrayList<>();
                List<UniversalCableBlockEntity> peerUniversalCables = new ArrayList<>();
                List<PowerCableBlockEntity> peerPowerCables = new ArrayList<>();

                for (Direction dir : Direction.values()) {
                    if (pulledEnergyThisTick.contains(dir)) continue;
                    CableSideMode mode = getSideMode(dir);
                    if (mode != CableSideMode.INSERT && mode != CableSideMode.NORMAL) continue;

                    BlockPos neighborPos = pos.relative(dir);
                    BlockEntity neighborBe = level.getBlockEntity(neighborPos);

                    if (neighborBe instanceof UniversalCableBlockEntity peer) {
                        if (peer.getSideMode(dir.getOpposite()) != CableSideMode.DISABLED && peer.isEnergyChannelEnabled()) {
                            peerUniversalCables.add(peer);
                        }
                        continue;
                    }
                    if (neighborBe instanceof PowerCableBlockEntity peerPower) {
                        if (peerPower.getSideMode(dir.getOpposite()) != CableSideMode.DISABLED) {
                            peerPowerCables.add(peerPower);
                        }
                        continue;
                    }

                    // External energy consumer (including TerminalBlockEntity)
                    EnergyHandler target = level.getCapability(Capabilities.Energy.BLOCK, neighborPos, dir.getOpposite());
                    if (target != null) {
                        int queryAmount = Math.min(this.storedEnergy, getMaxEnergyTransfer());
                        try (Transaction tx = Transaction.open(null)) {
                            int canAccept = target.insert(queryAmount, tx);
                            if (canAccept > 0) {
                                consumers.add(new TargetConsumer(dir, target, canAccept));
                            }
                        }
                    }
                }

                // Distribute FE evenly among consumers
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
                                    changed = true;
                                }
                            }
                        }
                    }
                }

                // Equalize with adjacent cables
                if (this.storedEnergy > 0) {
                    for (UniversalCableBlockEntity peer : peerUniversalCables) {
                        if (this.storedEnergy <= 0) break;
                        int diff = this.storedEnergy - peer.getStoredEnergy();
                        if (diff > 1) {
                            int toShare = Math.min(diff / 2, getMaxEnergyTransfer());
                            peer.setStoredEnergy(peer.getStoredEnergy() + toShare);
                            this.storedEnergy -= toShare;
                            changed = true;
                        }
                    }
                    for (PowerCableBlockEntity peer : peerPowerCables) {
                        if (this.storedEnergy <= 0) break;
                        int diff = this.storedEnergy - peer.getStoredEnergy();
                        if (diff > 1) {
                            int toShare = Math.min(diff / 2, getMaxEnergyTransfer());
                            peer.setStoredEnergy(peer.getStoredEnergy() + toShare);
                            this.storedEnergy -= toShare;
                            changed = true;
                        }
                    }
                }
            }
        }

        // ==========================================
        // 2. FLUID CHANNEL
        // ==========================================
        if (fluidChannelEnabled) {
            EnumSet<Direction> pulledFluidThisTick = EnumSet.noneOf(Direction.class);

            // A. Pull Fluid from EXTRACT sides
            for (Direction dir : Direction.values()) {
                if (getSideMode(dir) == CableSideMode.EXTRACT) {
                    int space = MAX_FLUID - storedFluidAmount;
                    if (space <= 0) break;

                    BlockPos neighborPos = pos.relative(dir);
                    ResourceHandler<FluidResource> source = level.getCapability(Capabilities.Fluid.BLOCK, neighborPos, dir.getOpposite());
                    if (source != null) {
                        for (int i = 0; i < source.size(); i++) {
                            FluidResource res = source.getResource(i);
                            if (res.isEmpty()) continue;
                            if (this.storedFluid != Fluids.EMPTY && this.storedFluidAmount > 0 && !res.is(this.storedFluid)) {
                                continue;
                            }
                            int toPull = Math.min(space, getMaxFluidTransfer());
                            try (Transaction tx = Transaction.open(null)) {
                                int extracted = source.extract(i, res, toPull, tx);
                                if (extracted > 0) {
                                    tx.commit();
                                    this.storedFluid = res.getFluid();
                                    this.storedFluidAmount += extracted;
                                    pulledFluidThisTick.add(dir);
                                    changed = true;
                                    break;
                                }
                            }
                        }
                    }
                }
            }

            // B. Push Fluid to INSERT and NORMAL consumers
            if (this.storedFluid != Fluids.EMPTY && this.storedFluidAmount > 0) {
                FluidResource toPushRes = FluidResource.of(this.storedFluid);
                List<UniversalCableBlockEntity> peerUniversalCables = new ArrayList<>();

                for (Direction dir : Direction.values()) {
                    if (this.storedFluidAmount <= 0) break;
                    if (pulledFluidThisTick.contains(dir)) continue;
                    CableSideMode mode = getSideMode(dir);
                    if (mode != CableSideMode.INSERT && mode != CableSideMode.NORMAL) continue;

                    BlockPos neighborPos = pos.relative(dir);
                    BlockEntity neighborBe = level.getBlockEntity(neighborPos);

                    if (neighborBe instanceof UniversalCableBlockEntity peer) {
                        if (peer.getSideMode(dir.getOpposite()) != CableSideMode.DISABLED && peer.isFluidChannelEnabled()) {
                            peerUniversalCables.add(peer);
                        }
                        continue;
                    }

                    // External fluid consumer (including TerminalBlockEntity, FluidTankBlockEntity)
                    ResourceHandler<FluidResource> target = level.getCapability(Capabilities.Fluid.BLOCK, neighborPos, dir.getOpposite());
                    if (target != null) {
                        int toSend = Math.min(this.storedFluidAmount, getMaxFluidTransfer());
                        try (Transaction tx = Transaction.open(null)) {
                            int inserted = target.insert(toPushRes, toSend, tx);
                            if (inserted > 0) {
                                tx.commit();
                                this.storedFluidAmount -= inserted;
                                if (this.storedFluidAmount <= 0) {
                                    this.storedFluidAmount = 0;
                                    this.storedFluid = Fluids.EMPTY;
                                }
                                changed = true;
                            }
                        }
                    }
                }

                // Equalize fluid with adjacent cables
                if (this.storedFluid != Fluids.EMPTY && this.storedFluidAmount > 0) {
                    for (UniversalCableBlockEntity peer : peerUniversalCables) {
                        if (this.storedFluidAmount <= 0) break;
                        if (peer.getStoredFluid() == Fluids.EMPTY || peer.getStoredFluid() == this.storedFluid) {
                            int diff = this.storedFluidAmount - peer.getStoredFluidAmount();
                            if (diff > 1) {
                                int toShare = Math.min(diff / 2, getMaxFluidTransfer());
                                peer.setStoredFluid(this.storedFluid, peer.getStoredFluidAmount() + toShare);
                                this.storedFluidAmount -= toShare;
                                if (this.storedFluidAmount <= 0) {
                                    this.storedFluidAmount = 0;
                                    this.storedFluid = Fluids.EMPTY;
                                }
                                changed = true;
                            }
                        }
                    }
                }
            }
        }

        // ==========================================
        // 3. ITEM CHANNEL
        // ==========================================
        if (itemChannelEnabled && (level.getGameTime() % 2 == 0)) {
            int stackUpgrades = getStackUpgradeCount();
            int bonusPerCard = com.cosmicchew.terminalmod.config.ServerConfig.getItemPipeStackUpgradeBonus();
            int effectiveMaxTransfer = Math.min(64, getMaxItemTransfer() + stackUpgrades * bonusPerCard);

            // A. From EXTRACT sides: pull items and distribute
            for (Direction dir : Direction.values()) {
                if (getSideMode(dir) == CableSideMode.EXTRACT) {
                    BlockPos neighborPos = pos.relative(dir);
                    ResourceHandler<ItemResource> source = getItemHandlerAt(level, neighborPos, dir.getOpposite());
                    if (source != null) {
                        for (int slot = 0; slot < source.size(); slot++) {
                            ItemResource res = source.getResource(slot);
                            if (res.isEmpty()) continue;
                            ItemStack stack = res.toStack(1);
                            if (!shouldTransferItem(stack)) continue;

                            int toPull = Math.min(effectiveMaxTransfer, (int) Math.min(source.getAmountAsLong(slot), stack.getMaxStackSize()));
                            if (toPull <= 0) continue;

                            int moved = routeItemToConsumers(level, pos, dir, res, toPull);
                            if (moved > 0) {
                                changed = true;
                                break;
                            }
                        }
                    }
                }
            }

            // B. From INSERT sides: pull from connected network to fulfill destination requests
            for (Direction dir : Direction.values()) {
                if (getSideMode(dir) == CableSideMode.INSERT) {
                    BlockPos destPos = pos.relative(dir);
                    ResourceHandler<ItemResource> dest = getItemHandlerAt(level, destPos, dir.getOpposite());
                    if (dest != null) {
                        if (fulfillInsertDestination(level, pos, dir, dest, effectiveMaxTransfer)) {
                            changed = true;
                            break;
                        }
                    }
                }
            }
        }

        if (changed) {
            setChanged();
        }
    }

    private int routeItemToConsumers(Level level, BlockPos startPos, @Nullable Direction fromDir, ItemResource resource, int amount) {
        if (amount <= 0 || resource.isEmpty() || level == null) return 0;

        Set<BlockPos> visitedCables = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        queue.add(startPos);
        visitedCables.add(startPos);

        BlockPos sourcePos = fromDir != null ? startPos.relative(fromDir) : null;
        int maxHops = 512;
        int checked = 0;

        record Candidate(ResourceHandler<ItemResource> target, BlockPos pos, Direction side) {}
        List<Candidate> candidates = new ArrayList<>();

        while (!queue.isEmpty() && checked < maxHops) {
            BlockPos curCable = queue.poll();
            checked++;

            for (Direction dir : Direction.values()) {
                if (curCable.equals(startPos) && fromDir != null && dir == fromDir) {
                    continue; // Skip the face we extracted from
                }

                BlockPos neighborPos = curCable.relative(dir);
                if (!level.isLoaded(neighborPos)) continue;

                BlockState neighborState = level.getBlockState(neighborPos);
                Block neighborBlock = neighborState.getBlock();

                // 1. Traverse across connected conduits
                if (neighborBlock instanceof UniversalCableBlock) {
                    BlockEntity neighborBe = level.getBlockEntity(neighborPos);
                    if (neighborBe instanceof UniversalCableBlockEntity peer && peer.isItemChannelEnabled()) {
                        if (visitedCables.add(neighborPos)) {
                            queue.add(neighborPos);
                        }
                    }
                    continue;
                } else if (neighborBlock instanceof ItemPipeBlock) {
                    if (visitedCables.add(neighborPos)) {
                        queue.add(neighborPos);
                    }
                    continue;
                }

                // 2. Neighbor is not a conduit - check if current conduit allows pushing on this face
                BlockEntity curBe = level.getBlockEntity(curCable);
                if (curBe instanceof UniversalCableBlockEntity curUni) {
                    CableSideMode mode = curUni.getSideMode(dir);
                    if (mode != CableSideMode.INSERT && mode != CableSideMode.NORMAL) {
                        continue;
                    }
                }

                if (sourcePos != null && neighborPos.equals(sourcePos)) {
                    continue; // Never push back into the exact source block
                }

                // Never route into unattached terminals
                if (neighborBlock instanceof TerminalBlock) {
                    continue;
                }

                ResourceHandler<ItemResource> target = getItemHandlerAt(level, neighborPos, dir.getOpposite());
                if (target != null) {
                    if (!this.roundRobin) {
                        // Nearest-first: try immediately
                        try (Transaction tx = Transaction.open(null)) {
                            int accepted = target.insert(resource, amount, tx);
                            if (accepted > 0) {
                                if (fromDir != null && sourcePos != null) {
                                    ResourceHandler<ItemResource> source = getItemHandlerAt(level, sourcePos, fromDir.getOpposite());
                                    if (source != null) {
                                        int extracted = source.extract(resource, accepted, tx);
                                        if (extracted >= accepted) {
                                            tx.commit();
                                            return accepted;
                                        }
                                    }
                                } else {
                                    tx.commit();
                                    return accepted;
                                }
                            }
                        }
                    } else {
                        candidates.add(new Candidate(target, neighborPos, dir.getOpposite()));
                    }
                }
            }
        }

        if (this.roundRobin && !candidates.isEmpty()) {
            int num = candidates.size();
            int start = Math.floorMod(this.roundRobinIndex, num);
            for (int i = 0; i < num; i++) {
                int idx = (start + i) % num;
                Candidate cand = candidates.get(idx);
                try (Transaction tx = Transaction.open(null)) {
                    int accepted = cand.target().insert(resource, amount, tx);
                    if (accepted > 0) {
                        if (fromDir != null && sourcePos != null) {
                            ResourceHandler<ItemResource> source = getItemHandlerAt(level, sourcePos, fromDir.getOpposite());
                            if (source != null) {
                                int extracted = source.extract(resource, accepted, tx);
                                if (extracted >= accepted) {
                                    tx.commit();
                                    this.roundRobinIndex = (idx + 1) % num;
                                    return accepted;
                                }
                            }
                        } else {
                            tx.commit();
                            this.roundRobinIndex = (idx + 1) % num;
                            return accepted;
                        }
                    }
                }
            }
        }

        return 0;
    }

    public boolean hasFilter() {
        for (int i = 0; i < filterContainer.getContainerSize(); i++) {
            if (!filterContainer.getItem(i).isEmpty()) return true;
        }
        return false;
    }

    private boolean fulfillInsertDestination(Level level, BlockPos startPos, Direction insertDir, ResourceHandler<ItemResource> dest, int maxTransfer) {
        if (level == null || dest == null || maxTransfer <= 0) return false;

        BlockPos destPos = startPos.relative(insertDir);

        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        queue.add(startPos);
        visited.add(startPos);

        record SourceEndpoint(ResourceHandler<ItemResource> handler, BlockPos pos, Direction side) {}
        List<SourceEndpoint> sources = new ArrayList<>();

        while (!queue.isEmpty() && visited.size() < 256) {
            BlockPos curCable = queue.poll();

            for (Direction d : Direction.values()) {
                BlockPos nPos = curCable.relative(d);
                if (!level.isLoaded(nPos)) continue;

                BlockState nState = level.getBlockState(nPos);
                Block nBlock = nState.getBlock();

                if (nBlock instanceof UniversalCableBlock || nBlock instanceof ItemPipeBlock) {
                    if (visited.add(nPos)) {
                        queue.add(nPos);
                    }
                    continue;
                }

                if (nPos.equals(destPos)) continue;
                if (nBlock instanceof TerminalBlock) continue;

                BlockEntity curBe = level.getBlockEntity(curCable);
                if (curBe instanceof UniversalCableBlockEntity curUni) {
                    CableSideMode mode = curUni.getSideMode(d);
                    if (mode != CableSideMode.EXTRACT && mode != CableSideMode.NORMAL) continue;
                }

                ResourceHandler<ItemResource> src = getItemHandlerAt(level, nPos, d.getOpposite());
                if (src != null) {
                    sources.add(new SourceEndpoint(src, nPos, d.getOpposite()));
                }
            }
        }

        if (sources.isEmpty()) return false;

        for (SourceEndpoint srcEp : sources) {
            ResourceHandler<ItemResource> src = srcEp.handler();
            for (int slot = 0; slot < src.size(); slot++) {
                ItemResource res = src.getResource(slot);
                if (res.isEmpty()) continue;
                ItemStack stack = res.toStack(1);
                if (!shouldTransferItem(stack)) continue;

                int available = (int) Math.min(src.getAmountAsLong(slot), stack.getMaxStackSize());
                int toTry = Math.min(maxTransfer, available);
                if (toTry <= 0) continue;

                try (Transaction tx = Transaction.open(null)) {
                    int accepted = dest.insert(res, toTry, tx);
                    if (accepted > 0) {
                        int extracted = src.extract(res, accepted, tx);
                        if (extracted >= accepted) {
                            tx.commit();
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    public static @Nullable ResourceHandler<ItemResource> getItemHandlerAt(Level level, BlockPos pos, Direction side) {
        if (level == null || !level.isLoaded(pos)) return null;
        ResourceHandler<ItemResource> resHandler = level.getCapability(Capabilities.Item.BLOCK, pos, side);
        if (resHandler != null) {
            return resHandler;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof SolidGeneratorBlockEntity solidGen) {
            return solidGen.getItemResourceHandler(side);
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
    // MENU & SYNC
    // ----------------------------------------------------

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
        tag.putLong("CablePos", getBlockPos().asLong());
        return tag;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.terminalmod.universal_cable");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new UniversalCableMenu(containerId, playerInventory, this, this.dataAccess);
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

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", this.storedEnergy);
        output.putInt("StoredFluidAmount", this.storedFluidAmount);
        if (this.storedFluid != Fluids.EMPTY) {
            output.putString("StoredFluid", BuiltInRegistries.FLUID.getKey(this.storedFluid).toString());
        }
        for (int i = 0; i < 6; i++) {
            output.putInt("SideMode_" + i, this.sideModes[i].ordinal());
        }
        output.putBoolean("ItemChannel", this.itemChannelEnabled);
        output.putBoolean("FluidChannel", this.fluidChannelEnabled);
        output.putBoolean("EnergyChannel", this.energyChannelEnabled);
        output.putBoolean("Blacklist", this.blacklist);
        output.putBoolean("MatchNbt", this.matchNbt);
        output.putBoolean("MatchTag", this.matchTag);
        output.putBoolean("RoundRobin", this.roundRobin);
        output.putInt("RoundRobinIndex", this.roundRobinIndex);
        NonNullList<ItemStack> list = NonNullList.withSize(9, ItemStack.EMPTY);
        for (int i = 0; i < 9; i++) list.set(i, this.filterContainer.getItem(i));
        ContainerHelper.saveAllItems(output.child("Filters"), list);

        NonNullList<ItemStack> upgList = NonNullList.withSize(2, ItemStack.EMPTY);
        for (int i = 0; i < 2; i++) upgList.set(i, this.upgradeContainer.getItem(i));
        ContainerHelper.saveAllItems(output.child("Upgrades"), upgList);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedEnergy = Math.max(0, Math.min(MAX_ENERGY, input.getIntOr("StoredEnergy", 0)));
        this.storedFluidAmount = Math.max(0, Math.min(MAX_FLUID, input.getIntOr("StoredFluidAmount", 0)));
        String fluidId = input.getStringOr("StoredFluid", "");
        if (!fluidId.isEmpty()) {
            this.storedFluid = BuiltInRegistries.FLUID.get(Identifier.parse(fluidId))
                    .map(net.minecraft.core.Holder::value)
                    .orElse(Fluids.EMPTY);
        } else {
            this.storedFluid = Fluids.EMPTY;
        }
        for (int i = 0; i < 6; i++) {
            int ord = input.getIntOr("SideMode_" + i, CableSideMode.NORMAL.ordinal());
            if (ord >= 0 && ord < CableSideMode.values().length) {
                this.sideModes[i] = CableSideMode.values()[ord];
            }
        }
        this.itemChannelEnabled = input.getBooleanOr("ItemChannel", true);
        this.fluidChannelEnabled = input.getBooleanOr("FluidChannel", true);
        this.energyChannelEnabled = input.getBooleanOr("EnergyChannel", true);
        this.blacklist = input.getBooleanOr("Blacklist", false);
        this.matchNbt = input.getBooleanOr("MatchNbt", false);
        this.matchTag = input.getBooleanOr("MatchTag", false);
        this.roundRobin = input.getBooleanOr("RoundRobin", false);
        this.roundRobinIndex = input.getIntOr("RoundRobinIndex", 0);

        NonNullList<ItemStack> list = NonNullList.withSize(9, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("Filters"), list);
        for (int i = 0; i < 9; i++) {
            this.filterContainer.setItem(i, list.get(i));
        }

        NonNullList<ItemStack> upgList = NonNullList.withSize(2, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("Upgrades"), upgList);
        for (int i = 0; i < 2; i++) {
            this.upgradeContainer.setItem(i, upgList.get(i));
        }
    }

    public void loadFromItem(ItemStack stack) {
        var customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            this.storedEnergy = Math.max(0, Math.min(MAX_ENERGY, tag.getIntOr("StoredEnergy", 0)));
            if (tag.contains("StoredFluid") && tag.contains("StoredFluidAmount")) {
                this.storedFluidAmount = Math.max(0, Math.min(MAX_FLUID, tag.getIntOr("StoredFluidAmount", 0)));
                String fluidId = tag.getStringOr("StoredFluid", "");
                if (!fluidId.isEmpty()) {
                    Identifier fid = Identifier.tryParse(fluidId);
                    this.storedFluid = fid != null
                            ? BuiltInRegistries.FLUID.get(fid).map(net.minecraft.core.Holder::value).orElse(Fluids.EMPTY)
                            : Fluids.EMPTY;
                } else {
                    this.storedFluid = Fluids.EMPTY;
                }
            }
            for (int i = 0; i < 6; i++) {
                int ord = tag.getIntOr("SideMode_" + i, CableSideMode.NORMAL.ordinal());
                if (ord >= 0 && ord < CableSideMode.values().length) {
                    this.sideModes[i] = CableSideMode.values()[ord];
                }
            }
            this.itemChannelEnabled = tag.getBooleanOr("ItemChannel", true);
            this.fluidChannelEnabled = tag.getBooleanOr("FluidChannel", true);
            this.energyChannelEnabled = tag.getBooleanOr("EnergyChannel", true);
            this.blacklist = tag.getBooleanOr("Blacklist", false);
            this.matchNbt = tag.getBooleanOr("MatchNbt", false);
            this.matchTag = tag.getBooleanOr("MatchTag", false);
            this.roundRobin = tag.getBooleanOr("RoundRobin", false);
            setChanged();
        }
    }

    public ItemStack createItemWithData(Block block) {
        ItemStack stack = new ItemStack(block);
        CompoundTag tag = new CompoundTag();
        if (this.storedEnergy > 0) {
            tag.putInt("StoredEnergy", this.storedEnergy);
        }
        if (this.storedFluid != Fluids.EMPTY && this.storedFluidAmount > 0) {
            tag.putString("StoredFluid", BuiltInRegistries.FLUID.getKey(this.storedFluid).toString());
            tag.putInt("StoredFluidAmount", this.storedFluidAmount);
        }
        for (int i = 0; i < 6; i++) {
            if (this.sideModes[i] != CableSideMode.NORMAL) {
                tag.putInt("SideMode_" + i, this.sideModes[i].ordinal());
            }
        }
        tag.putBoolean("ItemChannel", this.itemChannelEnabled);
        tag.putBoolean("FluidChannel", this.fluidChannelEnabled);
        tag.putBoolean("EnergyChannel", this.energyChannelEnabled);
        tag.putBoolean("Blacklist", this.blacklist);
        tag.putBoolean("MatchNbt", this.matchNbt);
        tag.putBoolean("MatchTag", this.matchTag);
        tag.putBoolean("RoundRobin", this.roundRobin);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.of(tag));
        return stack;
    }
}
