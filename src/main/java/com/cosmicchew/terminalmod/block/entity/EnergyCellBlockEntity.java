package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.EnergyCellBlock;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.item.TerminalItem;
import com.cosmicchew.terminalmod.menu.EnergyCellMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

public class EnergyCellBlockEntity extends BlockEntity implements MenuProvider, WorldlyContainer {
    public static final int MAX_ENERGY = 1_000_000;
    public static final int MAX_TRANSFER = 5_000;

    public static final int SLOT_CHARGE = 0;
    public static final int SLOT_DISCHARGE = 1;
    public static final int TOTAL_SLOTS = 2;

    private static final int[] SLOTS_UP = new int[]{SLOT_DISCHARGE};
    private static final int[] SLOTS_DOWN = new int[]{SLOT_CHARGE};
    private static final int[] SLOTS_SIDES = new int[]{SLOT_DISCHARGE, SLOT_CHARGE};

    private final NonNullList<ItemStack> items = NonNullList.withSize(TOTAL_SLOTS, ItemStack.EMPTY);

    private int storedEnergy = 0;
    private int currentInput = 0;
    private int currentOutput = 0;
    private int lastInputRate = 0;
    private int lastOutputRate = 0;
    private final long[] lastReceivedTick = new long[]{-100L, -100L, -100L, -100L, -100L, -100L};
    private final EnergyHandler[] sidedEnergyHandlers = new EnergyHandler[7];

    public EnergyCellBlockEntity(BlockPos pos, BlockState blockState) {
        this(ModBlockEntities.ENERGY_CELL_BLOCK_ENTITY.get(), pos, blockState);
    }

    public EnergyCellBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
    }

    public int getStoredEnergy() {
        return storedEnergy;
    }

    public int getMaxEnergy() {
        return com.cosmicchew.terminalmod.config.ServerConfig.getEnergyCellCapacity();
    }

    public int getMaxTransfer() {
        return com.cosmicchew.terminalmod.config.ServerConfig.getEnergyCellTransferRate();
    }

    public int getLastInputRate() {
        return lastInputRate;
    }

    public int getLastOutputRate() {
        return lastOutputRate;
    }

    public void setStoredEnergy(int energy) {
        this.storedEnergy = Math.max(0, Math.min(getMaxEnergy(), energy));
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public int computeChargeLevel() {
        if (storedEnergy <= 0) return 0;
        int max = getMaxEnergy();
        if (storedEnergy >= max) return 4;
        return Math.clamp((int) Math.ceil(((double) storedEnergy / (double) max) * 4.0), 1, 4);
    }

    protected final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            int max = getMaxEnergy();
            return switch (index) {
                case 0 -> storedEnergy & 0xFFFF;
                case 1 -> (storedEnergy >> 16) & 0xFFFF;
                case 2 -> max & 0xFFFF;
                case 3 -> (max >> 16) & 0xFFFF;
                case 4 -> lastInputRate & 0xFFFF;
                case 5 -> (lastInputRate >> 16) & 0xFFFF;
                case 6 -> lastOutputRate & 0xFFFF;
                case 7 -> (lastOutputRate >> 16) & 0xFFFF;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            int unsignedVal = value & 0xFFFF;
            switch (index) {
                case 0 -> storedEnergy = (storedEnergy & ~0xFFFF) | unsignedVal;
                case 1 -> storedEnergy = (storedEnergy & 0xFFFF) | (unsignedVal << 16);
                case 4 -> lastInputRate = (lastInputRate & ~0xFFFF) | unsignedVal;
                case 5 -> lastInputRate = (lastInputRate & 0xFFFF) | (unsignedVal << 16);
                case 6 -> lastOutputRate = (lastOutputRate & ~0xFFFF) | unsignedVal;
                case 7 -> lastOutputRate = (lastOutputRate & 0xFFFF) | (unsignedVal << 16);
            }
        }

        @Override
        public int getCount() {
            return 8;
        }
    };

    private EnergyHandler createSidedEnergyHandler(@Nullable Direction side) {
        return new EnergyHandler() {
            @Override
            public long getAmountAsLong() {
                return storedEnergy;
            }

            @Override
            public long getCapacityAsLong() {
                return getMaxEnergy();
            }

            @Override
            public int insert(int amount, TransactionContext transaction) {
                int max = getMaxEnergy();
                int maxTransfer = getMaxTransfer();
                if (amount <= 0 || storedEnergy >= max) return 0;
                int space = max - storedEnergy;
                int toInsert = Math.min(amount, Math.min(space, maxTransfer));
                if (toInsert <= 0) return 0;

                new RootCommitJournal(() -> {
                    storedEnergy = Math.min(getMaxEnergy(), storedEnergy + toInsert);
                    currentInput += toInsert;
                    if (side != null && level != null) {
                        lastReceivedTick[side.ordinal()] = level.getGameTime();
                    }
                    setChanged();
                }).updateSnapshots(transaction);
                return toInsert;
            }

            @Override
            public int extract(int amount, TransactionContext transaction) {
                int maxTransfer = getMaxTransfer();
                if (amount <= 0 || storedEnergy <= 0) return 0;
                int toExtract = Math.min(amount, Math.min(storedEnergy, maxTransfer));
                if (toExtract <= 0) return 0;

                new RootCommitJournal(() -> {
                    storedEnergy = Math.max(0, storedEnergy - toExtract);
                    currentOutput += toExtract;
                    setChanged();
                }).updateSnapshots(transaction);
                return toExtract;
            }
        };
    }

    private final IEnergyStorage energyStorage = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            int max = getMaxEnergy();
            int maxTransfer = getMaxTransfer();
            if (maxReceive <= 0 || storedEnergy >= max) return 0;
            int space = max - storedEnergy;
            int toInsert = Math.min(maxReceive, Math.min(space, maxTransfer));
            if (!simulate && toInsert > 0) {
                storedEnergy += toInsert;
                currentInput += toInsert;
                setChanged();
            }
            return toInsert;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            int maxTransfer = getMaxTransfer();
            if (maxExtract <= 0 || storedEnergy <= 0) return 0;
            int toExtract = Math.min(maxExtract, Math.min(storedEnergy, maxTransfer));
            if (!simulate && toExtract > 0) {
                storedEnergy -= toExtract;
                currentOutput += toExtract;
                setChanged();
            }
            return toExtract;
        }

        @Override
        public int getEnergyStored() {
            return storedEnergy;
        }

        @Override
        public int getMaxEnergyStored() {
            return getMaxEnergy();
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    };

    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        int idx = (side != null) ? side.ordinal() : 6;
        if (sidedEnergyHandlers[idx] == null) {
            sidedEnergyHandlers[idx] = createSidedEnergyHandler(side);
        }
        return sidedEnergyHandlers[idx];
    }

    public IEnergyStorage getEnergyStorage(@Nullable Direction side) {
        return this.energyStorage;
    }

    public void tick(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide()) return;

        boolean changed = false;
        int max = getMaxEnergy();
        int maxTransfer = getMaxTransfer();

        // 1. Charge item in SLOT_CHARGE from cell
        if (this.storedEnergy > 0) {
            ItemStack chargeStack = this.items.get(SLOT_CHARGE);
            if (!chargeStack.isEmpty()) {
                int toCharge = Math.min(maxTransfer, this.storedEnergy);
                int accepted = 0;
                if (chargeStack.getItem() instanceof TerminalItem) {
                    accepted = TerminalItem.receiveEnergy(chargeStack, toCharge, false);
                } else if (chargeStack.getItem() instanceof com.cosmicchew.terminalmod.item.PowerBankDriveItem) {
                    accepted = com.cosmicchew.terminalmod.item.PowerBankDriveItem.receiveEnergy(chargeStack, toCharge, false);
                } else {
                    var itemAccess = net.neoforged.neoforge.transfer.access.ItemAccess.forStack(chargeStack);
                    EnergyHandler itemEnergy = itemAccess.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM);
                    if (itemEnergy != null) {
                        try (net.neoforged.neoforge.transfer.transaction.Transaction tx = net.neoforged.neoforge.transfer.transaction.Transaction.open(null)) {
                            accepted = itemEnergy.insert(toCharge, tx);
                            if (accepted > 0) {
                                tx.commit();
                            }
                        }
                        if (accepted > 0) {
                            var updatedRes = itemAccess.getResource();
                            int updatedAmt = itemAccess.getAmount();
                            this.items.set(SLOT_CHARGE, updatedRes.isEmpty() || updatedAmt <= 0 ? ItemStack.EMPTY : updatedRes.toStack(updatedAmt));
                        }
                    }
                }
                if (accepted > 0) {
                    this.storedEnergy -= accepted;
                    this.currentOutput += accepted;
                    changed = true;
                }
            }
        }

        // 2. Discharge item in SLOT_DISCHARGE into cell
        if (this.storedEnergy < max) {
            ItemStack dischargeStack = this.items.get(SLOT_DISCHARGE);
            if (!dischargeStack.isEmpty()) {
                int space = Math.min(maxTransfer, max - this.storedEnergy);
                int extracted = 0;
                if (dischargeStack.getItem() instanceof TerminalItem) {
                    int current = TerminalItem.getEnergy(dischargeStack);
                    extracted = Math.min(space, current);
                    if (extracted > 0) {
                        TerminalItem.setEnergy(dischargeStack, current - extracted);
                    }
                } else if (dischargeStack.getItem() instanceof com.cosmicchew.terminalmod.item.PowerBankDriveItem) {
                    extracted = com.cosmicchew.terminalmod.item.PowerBankDriveItem.extractEnergy(dischargeStack, space, false);
                } else {
                    var itemAccess = net.neoforged.neoforge.transfer.access.ItemAccess.forStack(dischargeStack);
                    EnergyHandler itemEnergy = itemAccess.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM);
                    if (itemEnergy != null) {
                        try (net.neoforged.neoforge.transfer.transaction.Transaction tx = net.neoforged.neoforge.transfer.transaction.Transaction.open(null)) {
                            extracted = itemEnergy.extract(space, tx);
                            if (extracted > 0) {
                                tx.commit();
                            }
                        }
                        if (extracted > 0) {
                            var updatedRes = itemAccess.getResource();
                            int updatedAmt = itemAccess.getAmount();
                            this.items.set(SLOT_DISCHARGE, updatedRes.isEmpty() || updatedAmt <= 0 ? ItemStack.EMPTY : updatedRes.toStack(updatedAmt));
                        }
                    }
                }
                if (extracted > 0) {
                    this.storedEnergy += extracted;
                    this.currentInput += extracted;
                    changed = true;
                }
            }
        }

        // 3. Auto-push stored energy to adjacent receivers on all 6 sides
        if (this.storedEnergy > 0) {
            int pushed = pushEnergyToNeighbors(level, pos, maxTransfer);
            if (pushed > 0) {
                this.currentOutput += pushed;
                changed = true;
            }
        }

        // 4. Update rate statistics
        this.lastInputRate = this.currentInput;
        this.lastOutputRate = this.currentOutput;
        this.currentInput = 0;
        this.currentOutput = 0;

        // 5. Update CHARGE_LEVEL blockstate
        int currentLvl = computeChargeLevel();
        if (state.hasProperty(EnergyCellBlock.CHARGE_LEVEL) && state.getValue(EnergyCellBlock.CHARGE_LEVEL) != currentLvl) {
            level.setBlock(pos, state.setValue(EnergyCellBlock.CHARGE_LEVEL, currentLvl), 3);
            changed = true;
        }

        if (changed) {
            setChanged();
        }
    }

    private int pushEnergyToNeighbors(Level level, BlockPos pos, int maxPushRate) {
        int pushBudget = Math.min(maxPushRate, this.storedEnergy);
        int totalPushed = 0;
        long now = level.getGameTime();

        for (Direction dir : Direction.values()) {
            if (pushBudget <= 0 || this.storedEnergy <= 0) break;

            // Never push energy back into a face that just supplied FE to this Energy Cell
            if (now - lastReceivedTick[dir.ordinal()] <= 2L) continue;

            BlockPos targetPos = pos.relative(dir);
            Direction targetSide = dir.getOpposite();
            BlockEntity neighborBe = level.getBlockEntity(targetPos);

            // Prevent ping-pong between adjacent Energy Cells
            if (neighborBe instanceof CreativeEnergyCellBlockEntity) continue;
            if (neighborBe instanceof EnergyCellBlockEntity otherCell && otherCell.getStoredEnergy() >= this.storedEnergy) {
                continue;
            }

            EnergyHandler neighbor = level.getCapability(
                    net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                    targetPos,
                    targetSide
            );
            if (neighbor != null) {
                try (net.neoforged.neoforge.transfer.transaction.Transaction tx = net.neoforged.neoforge.transfer.transaction.Transaction.open(null)) {
                    int accepted = neighbor.insert(pushBudget, tx);
                    if (accepted > 0) {
                        tx.commit();
                        this.storedEnergy -= accepted;
                        pushBudget -= accepted;
                        totalPushed += accepted;
                    }
                }
            }
        }
        return totalPushed;
    }

    public void openMenu(Player player) {
        if (player instanceof net.neoforged.neoforge.common.extensions.IPlayerExtension neoforgePlayer) {
            CompoundTag syncTag = new CompoundTag();
            syncTag.putLong("BlockPos", getBlockPos().asLong());
            neoforgePlayer.openMenu(this, buffer -> buffer.writeNbt(syncTag));
        }
    }

    public void loadFromItem(ItemStack stack) {
        Integer compEnergy = stack.get(com.cosmicchew.terminalmod.init.ModDataComponents.STORED_ENERGY.get());
        if (compEnergy != null) {
            this.storedEnergy = Math.max(0, Math.min(getMaxEnergy(), compEnergy));
            setChanged();
            return;
        }
        if (stack.has(DataComponents.CUSTOM_DATA)) {
            CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
            if (customData != null) {
                CompoundTag tag = customData.copyTag();
                this.storedEnergy = Math.max(0, Math.min(getMaxEnergy(), tag.getIntOr("StoredEnergy", 0)));
                setChanged();
            }
        }
    }

    public ItemStack createItemWithData(Block block) {
        ItemStack stack = new ItemStack(block);
        if (this.storedEnergy > 0) {
            stack.set(com.cosmicchew.terminalmod.init.ModDataComponents.STORED_ENERGY.get(), this.storedEnergy);
            CompoundTag tag = new CompoundTag();
            tag.putInt("StoredEnergy", this.storedEnergy);
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
        return stack;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.terminalmod.energy_cell");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new EnergyCellMenu(containerId, playerInventory, this, this.dataAccess);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        if (side == Direction.UP) {
            return SLOTS_UP;
        } else if (side == Direction.DOWN) {
            return SLOTS_DOWN;
        }
        return SLOTS_SIDES;
    }

    @SuppressWarnings("deprecation")
    public static boolean isValidChargeItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.getItem() instanceof TerminalItem) return true;
        if (stack.getItem() instanceof com.cosmicchew.terminalmod.item.PowerBankDriveItem pb) {
            return !pb.getTier().isCreative();
        }
        var itemAccess = net.neoforged.neoforge.transfer.access.ItemAccess.forStack(stack);
        EnergyHandler itemEnergy = itemAccess.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM);
        if (itemEnergy == null || itemEnergy.getCapacityAsLong() <= 0) return false;
        if (itemEnergy.getAmountAsLong() < itemEnergy.getCapacityAsLong()) {
            TransactionContext parent = net.neoforged.neoforge.transfer.transaction.Transaction.getLifecycle() == net.neoforged.neoforge.transfer.transaction.Transaction.Lifecycle.OPEN
                    ? net.neoforged.neoforge.transfer.transaction.Transaction.getCurrentOpenedTransaction()
                    : null;
            try (net.neoforged.neoforge.transfer.transaction.Transaction tx = net.neoforged.neoforge.transfer.transaction.Transaction.open(parent)) {
                return itemEnergy.insert(1, tx) > 0;
            } catch (Throwable ignored) {
                return false;
            }
        }
        return true;
    }

    @SuppressWarnings("deprecation")
    public static boolean isValidDrainItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.getItem() instanceof TerminalItem) return true;
        if (stack.getItem() instanceof com.cosmicchew.terminalmod.item.PowerBankDriveItem) return true;
        var itemAccess = net.neoforged.neoforge.transfer.access.ItemAccess.forStack(stack);
        EnergyHandler itemEnergy = itemAccess.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM);
        if (itemEnergy == null || itemEnergy.getCapacityAsLong() <= 0) return false;
        if (itemEnergy.getAmountAsLong() > 0) {
            TransactionContext parent = net.neoforged.neoforge.transfer.transaction.Transaction.getLifecycle() == net.neoforged.neoforge.transfer.transaction.Transaction.Lifecycle.OPEN
                    ? net.neoforged.neoforge.transfer.transaction.Transaction.getCurrentOpenedTransaction()
                    : null;
            try (net.neoforged.neoforge.transfer.transaction.Transaction tx = net.neoforged.neoforge.transfer.transaction.Transaction.open(parent)) {
                return itemEnergy.extract(1, tx) > 0;
            } catch (Throwable ignored) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == SLOT_CHARGE) return isValidChargeItem(stack);
        if (slot == SLOT_DISCHARGE) return isValidDrainItem(stack);
        return false;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        if (slot == SLOT_CHARGE) return isValidChargeItem(stack);
        if (slot == SLOT_DISCHARGE) return isValidDrainItem(stack);
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return true;
    }

    @Override
    public int getContainerSize() {
        return TOTAL_SLOTS;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack s : this.items) {
            if (!s.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return this.items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack result = ContainerHelper.removeItem(this.items, slot, amount);
        if (!result.isEmpty()) setChanged();
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(this.items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        this.items.set(slot, stack);
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return net.minecraft.world.Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        this.items.clear();
        setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", this.storedEnergy);
        ContainerHelper.saveAllItems(output.child("Items"), this.items);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedEnergy = Math.max(0, Math.min(getMaxEnergy(), input.getIntOr("StoredEnergy", 0)));
        ContainerHelper.loadAllItems(input.childOrEmpty("Items"), this.items);
    }
}
