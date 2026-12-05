package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.block.SolarPanelBlock;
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
 * Passive daytime photovoltaic generator with weather attenuation and bottom/side FE auto-push.
 */
public class SolarPanelBlockEntity extends BlockEntity {
    private static final Direction[] OUTPUT_SIDES = new Direction[]{
            Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST
    };

    private final MachineTier tier;
    private int storedEnergy = 0;
    private int currentGeneration = 0;
    private boolean skyVisible = false;
    private boolean daytime = false;

    private final EnergyHandler energyHandler = new EnergyHandler() {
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
            return 0; // Solar panels only output FE
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            if (amount <= 0 || storedEnergy <= 0) return 0;
            int toExtract = Math.min(amount, Math.min(storedEnergy, getMaxExtract()));
            if (toExtract <= 0) return 0;
            new RootCommitJournal(() -> {
                storedEnergy -= toExtract;
                setChanged();
            }).updateSnapshots(transaction);
            return toExtract;
        }
    };

    public SolarPanelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SOLAR_PANEL_BLOCK_ENTITY.get(), pos, state);
        this.tier = (state.getBlock() instanceof SolarPanelBlock sp) ? sp.getTier() : MachineTier.BASIC;
    }

    public MachineTier getTier() { return tier; }
    public int getStoredEnergy() { return storedEnergy; }
    public int getCurrentGeneration() { return currentGeneration; }
    public boolean isSkyVisible() { return skyVisible; }
    public boolean isDaytime() { return daytime; }

    public int getPeakGeneration() {
        return getPeakGeneration(tier);
    }

    public static int getPeakGeneration(MachineTier tier) {
        return switch (tier) {
            case BASIC -> 200_000;
            case ADVANCED -> 400_000;
            case ELITE -> 800_000;
            case ULTIMATE -> 1_600_000;
        };
    }

    public int getMaxEnergy() {
        return getMaxEnergy(tier);
    }

    public static int getMaxEnergy(MachineTier tier) {
        return switch (tier) {
            case BASIC -> 10_000_000;
            case ADVANCED -> 25_000_000;
            case ELITE -> 50_000_000;
            case ULTIMATE -> 100_000_000;
        };
    }

    public int getMaxExtract() {
        return getPeakGeneration() * 4;
    }

    @Nullable
    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        if (side == Direction.UP) return null;
        return this.energyHandler;
    }

    public void tick(Level level, BlockPos pos, BlockState state) {
        boolean changed = false;

        boolean hasSky = level.dimensionType().hasSkyLight() && level.canSeeSky(pos.above());
        boolean isDay = level.isBrightOutside();
        this.skyVisible = hasSky;
        this.daytime = isDay;

        int gen = 0;
        if (hasSky && isDay) {
            int peak = getPeakGeneration();
            if (level.isThundering()) {
                gen = Math.max(1, (int) Math.round(peak * 0.15));
            } else if (level.isRaining()) {
                gen = Math.max(1, (int) Math.round(peak * 0.40));
            } else {
                gen = peak;
            }
        }
        this.currentGeneration = gen;

        int maxE = getMaxEnergy();
        if (gen > 0 && this.storedEnergy < maxE) {
            this.storedEnergy = (int) Math.min((long) maxE, (long) this.storedEnergy + gen);
            changed = true;
        }

        if (this.storedEnergy > 0) {
            int budget = Math.min(getMaxExtract(), this.storedEnergy);
            for (Direction dir : OUTPUT_SIDES) {
                if (budget <= 0 || this.storedEnergy <= 0) break;
                BlockPos targetPos = pos.relative(dir);
                if (!FtbSecurityCompat.canAutomateAt(level, pos, targetPos)) continue;
                EnergyHandler neighbor = level.getCapability(Capabilities.Energy.BLOCK, targetPos, dir.getOpposite());
                if (neighbor != null) {
                    try (Transaction tx = Transaction.open(null)) {
                        int accepted = neighbor.insert(budget, tx);
                        if (accepted > 0) {
                            tx.commit();
                            this.storedEnergy -= accepted;
                            budget -= accepted;
                            changed = true;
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
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", this.storedEnergy);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedEnergy = Math.max(0, Math.min(getMaxEnergy(), input.getIntOr("StoredEnergy", 0)));
    }
}
