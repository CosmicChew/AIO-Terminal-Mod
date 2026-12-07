package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.item.TerminalItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

public class CreativeEnergyCellBlockEntity extends EnergyCellBlockEntity {

    private final EnergyHandler creativeEnergyHandler = new EnergyHandler() {
        @Override
        public int insert(int amount, TransactionContext transaction) {
            return amount; // Infinite creative power sink/source
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            return amount; // Unlimited extraction without depleting buffer
        }

        @Override
        public long getAmountAsLong() {
            return Long.MAX_VALUE;
        }

        @Override
        public long getCapacityAsLong() {
            return Long.MAX_VALUE;
        }
    };

    private final IEnergyStorage creativeEnergyStorage = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            return maxReceive;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return maxExtract;
        }

        @Override
        public int getEnergyStored() {
            return Integer.MAX_VALUE;
        }

        @Override
        public int getMaxEnergyStored() {
            return Integer.MAX_VALUE;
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

    public CreativeEnergyCellBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.CREATIVE_ENERGY_CELL_BLOCK_ENTITY.get(), pos, blockState);
    }

    @Override
    public int getStoredEnergy() {
        return Integer.MAX_VALUE;
    }

    @Override
    public int getMaxEnergy() {
        return Integer.MAX_VALUE;
    }

    @Override
    public int getMaxTransfer() {
        return Integer.MAX_VALUE;
    }

    @Override
    public int computeChargeLevel() {
        return 4; // Always visually full
    }

    @Override
    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        return this.creativeEnergyHandler;
    }

    @Override
    public IEnergyStorage getEnergyStorage(@Nullable Direction side) {
        return this.creativeEnergyStorage;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.aioterminalmod.creative_energy_cell");
    }

    @Override
    public void tick(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide()) return;

        // 1. Instantly charge any item in SLOT_CHARGE to full capacity
        ItemStack chargeStack = this.getItem(SLOT_CHARGE);
        if (!chargeStack.isEmpty()) {
            if (chargeStack.getItem() instanceof TerminalItem) {
                TerminalItem.receiveEnergy(chargeStack, Integer.MAX_VALUE, false);
                setChanged();
            } else if (chargeStack.getItem() instanceof com.cosmicchew.terminalmod.item.PowerBankDriveItem drive) {
                if (!drive.getTier().isCreative()) {
                    com.cosmicchew.terminalmod.item.PowerBankDriveItem.setStoredEnergy(chargeStack, drive.getCapacity());
                    setChanged();
                }
            } else {
                var itemAccess = net.neoforged.neoforge.transfer.access.ItemAccess.forStack(chargeStack);
                EnergyHandler itemEnergy = itemAccess.getCapability(Capabilities.Energy.ITEM);
                if (itemEnergy != null) {
                    int accepted;
                    try (Transaction tx = Transaction.open(null)) {
                        accepted = itemEnergy.insert(Integer.MAX_VALUE, tx);
                        if (accepted > 0) {
                            tx.commit();
                        }
                    }
                    if (accepted > 0) {
                        var updatedRes = itemAccess.getResource();
                        int updatedAmt = itemAccess.getAmount();
                        this.setItem(SLOT_CHARGE, updatedRes.isEmpty() || updatedAmt <= 0 ? ItemStack.EMPTY : updatedRes.toStack(updatedAmt));
                    }
                }
            }
        }

        // 2. Actively push unlimited energy to all adjacent energy receivers and conduits every tick
        long pushedThisTick = 0L;
        for (Direction dir : Direction.values()) {
            BlockPos targetPos = pos.relative(dir);
            Direction targetSide = dir.getOpposite();

            EnergyHandler neighbor = level.getCapability(
                    Capabilities.Energy.BLOCK,
                    targetPos,
                    targetSide
            );
            if (neighbor != null) {
                try (Transaction tx = Transaction.open(null)) {
                    int accepted = neighbor.insert(Integer.MAX_VALUE, tx);
                    if (accepted > 0) {
                        tx.commit();
                        pushedThisTick += accepted;
                    }
                }
            }
        }
        this.lastOutputRate = (int) Math.min(Integer.MAX_VALUE, pushedThisTick);

        // 3. Ensure CHARGE_LEVEL blockstate remains at 4 (full)
        if (state.hasProperty(com.cosmicchew.terminalmod.block.EnergyCellBlock.CHARGE_LEVEL)
                && state.getValue(com.cosmicchew.terminalmod.block.EnergyCellBlock.CHARGE_LEVEL) != 4) {
            level.setBlock(pos, state.setValue(com.cosmicchew.terminalmod.block.EnergyCellBlock.CHARGE_LEVEL, 4), 3);
        }
    }
}
