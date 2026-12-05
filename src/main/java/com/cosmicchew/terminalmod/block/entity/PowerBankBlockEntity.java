package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.PowerBankBlock;
import com.cosmicchew.terminalmod.block.PowerBankTier;
import com.cosmicchew.terminalmod.block.multiblock.PowerBankMultiblock;
import com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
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

/**
 * Multi-tier Multiblock Capacitor & Transformer Bank BlockEntity.
 * Stores trillions of FE using long precision while safely clamping single-tick NeoForge EnergyHandler transfers to int.
 */
public class PowerBankBlockEntity extends BlockEntity {
    private final PowerBankTier tier;
    private long storedEnergy = 0L;
    private PowerBankMultiblock.ValidationResult multiblock =
            PowerBankMultiblock.ValidationResult.invalid("Standalone 1x1x1");
    private int scanTicks = 0;

    private final EnergyHandler energyHandler = new EnergyHandler() {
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
            long cap = getEffectiveCapacity();
            long space = Math.max(0L, cap - storedEnergy);
            if (space <= 0L) return 0;
            int toInsert = (int) Math.min((long) amount, Math.min(space, (long) getEffectiveTransferRate()));
            if (toInsert <= 0) return 0;

            new RootCommitJournal(() -> {
                storedEnergy = Math.min(cap, storedEnergy + toInsert);
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            if (amount <= 0 || storedEnergy <= 0L) return 0;
            int toExtract = (int) Math.min((long) amount, Math.min(storedEnergy, (long) getEffectiveTransferRate()));
            if (toExtract <= 0) return 0;

            new RootCommitJournal(() -> {
                storedEnergy = Math.max(0L, storedEnergy - toExtract);
                setChanged();
            }).updateSnapshots(transaction);
            return toExtract;
        }
    };

    public PowerBankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.POWER_BANK_BLOCK_ENTITY.get(), pos, state);
        this.tier = (state.getBlock() instanceof PowerBankBlock pb) ? pb.getTier() : PowerBankTier.LEAD_ACID;
    }

    public PowerBankTier getTier() { return tier; }
    public long getStoredEnergyLong() { return storedEnergy; }
    public long getEffectiveCapacity() { return multiblock.computeCapacity(tier.getBaseCapacity()); }
    public int getEffectiveTransferRate() { return multiblock.computeTransferRate(tier.getTransferRate()); }
    public PowerBankMultiblock.ValidationResult getMultiblock() { return multiblock; }

    public PowerBankMultiblock.ValidationResult revalidateMultiblock() {
        if (level == null) return multiblock;
        var res = PowerBankMultiblock.validate(level, worldPosition);
        this.multiblock = res;
        if (res.valid()) {
            for (BlockPos pPos : res.portPositions()) {
                if (level.getBlockEntity(pPos) instanceof PowerBankPortBlockEntity portBe) {
                    portBe.setControllerPos(worldPosition);
                }
            }
        }
        return res;
    }

    @Nullable
    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        return this.energyHandler;
    }

    public void serverTick(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide()) return;
        if (++this.scanTicks >= 40) {
            this.scanTicks = 0;
            revalidateMultiblock();
        }

        boolean changed = false;
        long cap = getEffectiveCapacity();
        if (this.storedEnergy > cap) {
            this.storedEnergy = cap;
            changed = true;
        }

        // Auto-push FE from controller and any linked Power Bank Ports
        if (this.storedEnergy > 0L) {
            int maxPush = getEffectiveTransferRate();
            changed |= pushFromPos(level, pos, maxPush);
            if (multiblock.valid()) {
                for (BlockPos pPos : multiblock.portPositions()) {
                    if (this.storedEnergy <= 0L) break;
                    changed |= pushFromPos(level, pPos, maxPush);
                }
            }
        }

        if (changed) {
            setChanged();
        }
    }

    private boolean pushFromPos(Level level, BlockPos originPos, int rate) {
        boolean moved = false;
        for (Direction dir : Direction.values()) {
            if (this.storedEnergy <= 0L) break;
            BlockPos targetPos = originPos.relative(dir);
            if (!FtbSecurityCompat.canAutomateAt(level, originPos, targetPos)) continue;
            EnergyHandler neighbor = level.getCapability(Capabilities.Energy.BLOCK, targetPos, dir.getOpposite());
            if (neighbor != null) {
                int budget = (int) Math.min(this.storedEnergy, (long) rate);
                if (budget <= 0) break;
                try (Transaction tx = Transaction.open(null)) {
                    int accepted = neighbor.insert(budget, tx);
                    if (accepted > 0) {
                        tx.commit();
                        this.storedEnergy -= accepted;
                        moved = true;
                    }
                }
            }
        }
        return moved;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("StoredEnergyLong", storedEnergy);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        long loaded = input.getLongOr("StoredEnergyLong", -1L);
        if (loaded < 0L) {
            loaded = Math.max(0L, input.getIntOr("StoredEnergy", 0));
        }
        this.storedEnergy = Math.max(0L, Math.min(getEffectiveCapacity(), loaded));
    }
}