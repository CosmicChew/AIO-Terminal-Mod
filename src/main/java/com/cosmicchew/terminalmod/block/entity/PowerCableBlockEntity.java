package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.CableSideMode;
import com.cosmicchew.terminalmod.block.PowerCableBlock;
import com.cosmicchew.terminalmod.block.PowerCableTier;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

public class PowerCableBlockEntity extends BlockEntity {
    private int storedEnergy = 0;
    private final CableSideMode[] sideModes = new CableSideMode[6];
    private final long[] lastReceivedTick = new long[]{-100L, -100L, -100L, -100L, -100L, -100L};
    private final long[] lastPushedToTick = new long[]{-100L, -100L, -100L, -100L, -100L, -100L};

    public PowerCableTier getTier() {
        if (getBlockState().getBlock() instanceof PowerCableBlock b) {
            return b.getTier();
        }
        return PowerCableTier.BASIC;
    }

    public int getTierMaxTransfer() {
        return getTier().getTransferRate();
    }

    public int getEffectiveCapacity() {
        return getTier().getCapacity();
    }

    public PowerCableBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.POWER_CABLE_BLOCK_ENTITY.get(), pos, blockState);
        for (int i = 0; i < 6; i++) {
            sideModes[i] = CableSideMode.NORMAL;
        }
    }

    public int getStoredEnergy() {
        return storedEnergy;
    }

    public void setStoredEnergy(int energy) {
        this.storedEnergy = Math.max(0, Math.min(getEffectiveCapacity(), energy));
        setChanged();
    }

    public CableSideMode getSideMode(Direction direction) {
        return sideModes[direction.get3DDataValue()];
    }

    public void setSideMode(Direction direction, CableSideMode mode) {
        sideModes[direction.get3DDataValue()] = mode;
        setChanged();
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            boolean shouldConnect = (mode != CableSideMode.DISABLED) && PowerCableBlock.canConnectTo(level, worldPosition, direction);
            BlockState newState = state.setValue(PowerCableBlock.getPropertyForDirection(direction), shouldConnect);
            if (newState != state) {
                level.setBlock(worldPosition, newState, 3);
            }
            level.invalidateCapabilities(worldPosition);
            BlockPos neighborPos = worldPosition.relative(direction);
            level.updateNeighborsAt(worldPosition, state.getBlock());
            level.updateNeighborsAt(neighborPos, level.getBlockState(neighborPos).getBlock());
        }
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
            boolean shouldConnect = (next != CableSideMode.DISABLED) && PowerCableBlock.canConnectTo(level, worldPosition, side);
            BlockState newState = state.setValue(PowerCableBlock.getPropertyForDirection(side), shouldConnect);
            level.setBlock(worldPosition, newState, 3);
            level.sendBlockUpdated(worldPosition, state, newState, 3);

            // Notify adjacent neighbor so it updates its visual connection
            level.invalidateCapabilities(worldPosition);
            BlockPos neighborPos = worldPosition.relative(side);
            level.updateNeighborsAt(worldPosition, state.getBlock());
            level.updateNeighborsAt(neighborPos, level.getBlockState(neighborPos).getBlock());
        }

        if (player != null && !player.level().isClientSide()) {
            player.sendSystemMessage(
                    Component.literal("Power Cable [")
                            .withStyle(ChatFormatting.DARK_AQUA)
                            .append(Component.literal(side.getName().toUpperCase()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                            .append(Component.literal("]: "))
                            .append(Component.literal(next.getDisplayName()).withStyle(next.getColor(), ChatFormatting.BOLD))
            );
        }
        return next;
    }

    public @Nullable EnergyHandler getEnergyHandler(@Nullable Direction side) {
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
                return getEffectiveCapacity();
            }

            @Override
            public int insert(int amount, TransactionContext transaction) {
                if (amount <= 0) return 0;
                if (side != null && getSideMode(side) == CableSideMode.INSERT) {
                    return 0; // INSERT mode only pushes out to neighbor, rejects external insert
                }

                int cap = getEffectiveCapacity();
                int space = Math.max(0, cap - storedEnergy);
                int maxIn = getTierMaxTransfer();
                int toInsert = Math.min(amount, Math.min(space, maxIn));
                if (toInsert <= 0) return 0;

                new RootCommitJournal(() -> {
                    storedEnergy = Math.min(getEffectiveCapacity(), storedEnergy + toInsert);
                    if (side != null && level != null) {
                        lastReceivedTick[side.ordinal()] = level.getGameTime();
                    }
                    setChanged();
                }).updateSnapshots(transaction);
                return toInsert;
            }

            @Override
            public int extract(int amount, TransactionContext transaction) {
                if (amount <= 0 || storedEnergy <= 0) return 0;
                if (side != null && getSideMode(side) == CableSideMode.EXTRACT) {
                    return 0; // EXTRACT mode only pulls in from neighbor, rejects external extract
                }

                int maxOut = getTierMaxTransfer();
                int toExtract = Math.min(amount, Math.min(storedEnergy, maxOut));
                if (toExtract <= 0) return 0;

                new RootCommitJournal(() -> {
                    storedEnergy = Math.max(0, storedEnergy - toExtract);
                    setChanged();
                }).updateSnapshots(transaction);
                return toExtract;
            }
        };
    }

    public void recordEnergyReceivedFrom(@Nullable Direction side, long gameTime) {
        if (side != null) {
            lastReceivedTick[side.ordinal()] = gameTime;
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

    public void serverTick(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide()) return;

        boolean changed = false;
        long now = level.getGameTime();
        int cap = getEffectiveCapacity();
        int maxTransfer = getTierMaxTransfer();
        EnumSet<Direction> pulledFromThisTick = EnumSet.noneOf(Direction.class);

        // 1. EXTRACT PHASE:
        // Pull FE from EXTRACT sides and smoothly pull/equalize from generators, batteries, and modded cables in NORMAL mode
        for (Direction dir : Direction.values()) {
            CableSideMode sideMode = getSideMode(dir);
            if (sideMode == CableSideMode.DISABLED || sideMode == CableSideMode.INSERT) {
                continue;
            }

            BlockPos neighborPos = pos.relative(dir);
            BlockEntity neighborBe = level.getBlockEntity(neighborPos);

            // Skip peer conduits in pull phase (handled in distribution/equalization phase)
            if (neighborBe instanceof PowerCableBlockEntity || neighborBe instanceof UniversalCableBlockEntity) {
                continue;
            }

            EnergyHandler source = getEnergyHandlerAt(level, neighborPos, dir.getOpposite());
            if (source != null) {
                int space = Math.max(0, cap - storedEnergy);
                if (space <= 0) break; // Buffer full

                int desiredPull = 0;
                if (sideMode == CableSideMode.EXTRACT) {
                    desiredPull = Math.min(space, maxTransfer);
                } else if (sideMode == CableSideMode.NORMAL && (now - lastPushedToTick[dir.ordinal()] > 2L)) {
                    int canExt;
                    int canRec;
                    try (Transaction testTx = Transaction.open(null)) {
                        canExt = source.extract(1, testTx);
                        canRec = source.insert(1, testTx);
                    }
                    if (canExt > 0 && canRec == 0) {
                        // Pure energy producer (Steam Turbine, generators, solar panels, creative cells, etc.)
                        desiredPull = Math.min(space, maxTransfer);
                    } else if (canExt > 0 && !(neighborBe instanceof PowerBankPortBlockEntity)
                            && !(neighborBe instanceof PowerBankBlockEntity)
                            && !(neighborBe instanceof EnergyCellBlockEntity)
                            && !(neighborBe instanceof TerminalBlockEntity)) {
                        // Third-party bidirectional conduit/battery: only equalize if not an AIO storage sink
                        long neighborEnergy = source.getAmountAsLong();
                        if (neighborEnergy > this.storedEnergy) {
                            long halfDiff = Math.max(1L, (neighborEnergy - this.storedEnergy) / 2L);
                            desiredPull = (int) Math.min((long) Math.min(space, maxTransfer), halfDiff);
                        }
                    }
                }

                if (desiredPull > 0) {
                    try (Transaction tx = Transaction.open(null)) {
                        int extracted = source.extract(desiredPull, tx);
                        if (extracted > 0) {
                            tx.commit();
                            this.storedEnergy += extracted;
                            pulledFromThisTick.add(dir);
                            lastReceivedTick[dir.ordinal()] = now;
                            changed = true;
                        }
                    }
                }
            }
        }

        // 2. DISTRIBUTION PHASE:
        // Push FE evenly/proportionally into connected consumers, never pushing back into a face that supplied FE.
        if (this.storedEnergy > 0) {
            record TargetConsumer(Direction dir, EnergyHandler handler, int maxAcceptable) {}
            List<TargetConsumer> consumers = new ArrayList<>();
            List<Direction> peerCableDirs = new ArrayList<>();

            for (Direction dir : Direction.values()) {
                if (pulledFromThisTick.contains(dir)) continue;
                if (now - lastReceivedTick[dir.ordinal()] <= 2L) continue;

                CableSideMode mode = getSideMode(dir);
                if (mode != CableSideMode.INSERT && mode != CableSideMode.NORMAL) continue;

                BlockPos neighborPos = pos.relative(dir);
                BlockEntity neighborBe = level.getBlockEntity(neighborPos);

                if (neighborBe instanceof PowerCableBlockEntity peerCable) {
                    if (peerCable.getSideMode(dir.getOpposite()) != CableSideMode.DISABLED) {
                        peerCableDirs.add(dir);
                    }
                    continue;
                }
                if (neighborBe instanceof UniversalCableBlockEntity peerUni) {
                    if (peerUni.getSideMode(dir.getOpposite()) != CableSideMode.DISABLED && peerUni.isEnergyChannelEnabled(dir.getOpposite())) {
                        peerCableDirs.add(dir);
                    }
                    continue;
                }

                // External energy consumer (Power Bank, Terminal, Drive Bay, Energy Cell, modded machines/cables, etc.)
                EnergyHandler target = getEnergyHandlerAt(level, neighborPos, dir.getOpposite());
                if (target != null) {
                    int queryAmount = Math.min(this.storedEnergy, maxTransfer);
                    boolean isStorageSink = (neighborBe instanceof PowerBankPortBlockEntity)
                            || (neighborBe instanceof PowerBankBlockEntity)
                            || (neighborBe instanceof EnergyCellBlockEntity)
                            || (neighborBe instanceof TerminalBlockEntity);
                    if (mode == CableSideMode.NORMAL && !isStorageSink) {
                        int canExt;
                        try (Transaction testTx = Transaction.open(null)) {
                            canExt = target.extract(1, testTx);
                        }
                        if (canExt > 0) {
                            // Third-party bidirectional cable/buffer in NORMAL mode: only push excess energy to prevent ping-pong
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

            // Push evenly/proportionally to connected consumers
            if (!consumers.isEmpty()) {
                int totalDesired = 0;
                for (TargetConsumer c : consumers) {
                    totalDesired += c.maxAcceptable();
                }

                int availableToPush = Math.min(this.storedEnergy, totalDesired);
                int remainingToPush = availableToPush;

                for (int i = 0; i < consumers.size(); i++) {
                    if (remainingToPush <= 0 || this.storedEnergy <= 0) break;
                    TargetConsumer c = consumers.get(i);
                    int share;
                    if (i == consumers.size() - 1) {
                        share = Math.min(remainingToPush, c.maxAcceptable());
                    } else {
                        share = (int) Math.min(c.maxAcceptable(), Math.round((double) c.maxAcceptable() * availableToPush / totalDesired));
                        share = Math.min(share, remainingToPush);
                    }

                    if (share > 0) {
                        try (Transaction tx = Transaction.open(null)) {
                            int inserted = c.handler().insert(share, tx);
                            if (inserted > 0) {
                                tx.commit();
                                this.storedEnergy -= inserted;
                                remainingToPush -= inserted;
                                lastPushedToTick[c.dir().ordinal()] = now;
                                changed = true;
                            }
                        }
                    }
                }
            }

            // 3. Balance / flow across connected power cables
            if (this.storedEnergy > 0 && !peerCableDirs.isEmpty()) {
                for (Direction dir : peerCableDirs) {
                    if (this.storedEnergy <= 0) break;
                    BlockPos neighborPos = pos.relative(dir);
                    BlockEntity nBe = level.getBlockEntity(neighborPos);
                    if (nBe instanceof PowerCableBlockEntity peerCable) {
                        if (this.storedEnergy > peerCable.storedEnergy) {
                            int diff = (this.storedEnergy - peerCable.storedEnergy + 1) / 2;
                            int toSend = Math.min(diff, Math.min(this.storedEnergy, maxTransfer));
                            int peerSpace = Math.max(0, peerCable.getEffectiveCapacity() - peerCable.storedEnergy);
                            toSend = Math.min(toSend, peerSpace);
                            if (toSend > 0) {
                                this.storedEnergy -= toSend;
                                peerCable.storedEnergy += toSend;
                                peerCable.recordEnergyReceivedFrom(dir.getOpposite(), now);
                                peerCable.setChanged();
                                changed = true;
                            }
                        }
                    } else if (nBe instanceof UniversalCableBlockEntity peerUni && peerUni.isEnergyChannelEnabled(dir.getOpposite())) {
                        if (this.storedEnergy > peerUni.getStoredEnergy()) {
                            int diff = (this.storedEnergy - peerUni.getStoredEnergy()) / 2;
                            int toSend = Math.min(diff, Math.min(this.storedEnergy, maxTransfer));
                            int peerSpace = UniversalCableBlockEntity.MAX_ENERGY - peerUni.getStoredEnergy();
                            toSend = Math.min(toSend, peerSpace);
                            if (toSend > 0) {
                                this.storedEnergy -= toSend;
                                peerUni.setStoredEnergy(peerUni.getStoredEnergy() + toSend);
                                peerUni.recordEnergyReceivedFrom(dir.getOpposite(), now);
                                peerUni.setChanged();
                                changed = true;
                            }
                        }
                    }
                }
            }
        }

        if (changed) {
            setChanged();
        }
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("StoredEnergy", this.storedEnergy);
        for (Direction dir : Direction.values()) {
            tag.putInt("Mode_" + dir.getName(), sideModes[dir.get3DDataValue()].ordinal());
        }
        return tag;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", this.storedEnergy);
        for (Direction dir : Direction.values()) {
            output.putInt("Mode_" + dir.getName(), sideModes[dir.get3DDataValue()].ordinal());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedEnergy = Math.max(0, Math.min(getEffectiveCapacity(), input.getIntOr("StoredEnergy", 0)));
        for (Direction dir : Direction.values()) {
            sideModes[dir.get3DDataValue()] = CableSideMode.fromOrdinal(input.getIntOr("Mode_" + dir.getName(), CableSideMode.NORMAL.ordinal()));
        }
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
            setChanged();
        }
    }
}
