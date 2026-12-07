package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.init.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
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
 * Phase 3 Orbital Unlock: beams 50,000 FE/t from orbit into adjacent Power Banks and cables.
 */
public class AioOrbitalSolarReceiverBlockEntity extends BlockEntity {
    public static final int MAX_ENERGY = 10_000_000;
    public static final int FE_PER_TICK = 50_000;

    private int storedEnergy = 0;

    private final EnergyHandler energyHandler = new EnergyHandler() {
        @Override public long getAmountAsLong() { return storedEnergy; }
        @Override public long getCapacityAsLong() { return MAX_ENERGY; }
        @Override public int insert(int amount, TransactionContext transaction) { return 0; }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            if (amount <= 0 || storedEnergy <= 0) return 0;
            int toExtract = Math.min(amount, storedEnergy);
            new RootCommitJournal(() -> {
                storedEnergy -= toExtract;
                setChanged();
            }).updateSnapshots(transaction);
            return toExtract;
        }
    };

    public AioOrbitalSolarReceiverBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AIO_ORBITAL_SOLAR_RECEIVER_BE.get(), pos, state);
    }

    public EnergyHandler getEnergyHandler(@Nullable Direction side) { return energyHandler; }
    public int getStoredEnergy() { return storedEnergy; }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AioOrbitalSolarReceiverBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (serverLevel.canSeeSky(pos.above())) {
            be.storedEnergy = Math.min(MAX_ENERGY, be.storedEnergy + FE_PER_TICK);
        }
        for (Direction dir : Direction.values()) {
            if (be.storedEnergy <= 0) break;
            EnergyHandler target = serverLevel.getCapability(Capabilities.Energy.BLOCK, pos.relative(dir), dir.getOpposite());
            if (target != null) {
                try (Transaction tx = Transaction.openRoot()) {
                    int sent = target.insert(Math.min(200_000, be.storedEnergy), tx);
                    if (sent > 0) {
                        tx.commit();
                        be.storedEnergy -= sent;
                    }
                }
            }
        }
        be.setChanged();
    }

    @Override protected void saveAdditional(ValueOutput output) { super.saveAdditional(output); output.putInt("StoredEnergy", storedEnergy); }
    @Override protected void loadAdditional(ValueInput input) { super.loadAdditional(input); storedEnergy = input.getIntOr("StoredEnergy", 0); }
}
