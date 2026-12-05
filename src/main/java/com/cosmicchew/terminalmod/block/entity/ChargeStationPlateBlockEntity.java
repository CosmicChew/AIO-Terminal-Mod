package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.ChargeStationPlateBlock;
import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.item.EnergyChargeHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Tiered Charge Station Plate BlockEntity:
 * Accepts FE on bottom and horizontal sides, and charges all armor, hand, and inventory FE items
 * of players standing on the pad with visual spark feedback.
 */
public class ChargeStationPlateBlockEntity extends BlockEntity {
    private final MachineTier tier;
    private int storedEnergy = 0;
    private int lastTransferRate = 0;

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
            int maxE = getMaxEnergy();
            if (amount <= 0 || storedEnergy >= maxE) return 0;
            int space = maxE - storedEnergy;
            int toInsert = Math.min(amount, Math.min(space, getTransferRate() * 2));
            if (toInsert <= 0) return 0;
            new RootCommitJournal(() -> {
                storedEnergy += toInsert;
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            return 0;
        }
    };

    public ChargeStationPlateBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CHARGE_STATION_PLATE_BLOCK_ENTITY.get(), pos, state);
        this.tier = (state.getBlock() instanceof ChargeStationPlateBlock plate) ? plate.getTier() : MachineTier.BASIC;
    }

    public MachineTier getTier() { return tier; }
    public int getStoredEnergy() { return storedEnergy; }
    public int getLastTransferRate() { return lastTransferRate; }

    public static int getTransferRate(MachineTier tier) {
        return switch (tier) {
            case BASIC -> 2_000;
            case ADVANCED -> 10_000;
            case ELITE -> 50_000;
            case ULTIMATE -> 250_000;
        };
    }

    public static int getMaxEnergy(MachineTier tier) {
        return switch (tier) {
            case BASIC -> 200_000;
            case ADVANCED -> 1_000_000;
            case ELITE -> 5_000_000;
            case ULTIMATE -> 25_000_000;
        };
    }

    public int getTransferRate() { return getTransferRate(tier); }
    public int getMaxEnergy() { return getMaxEnergy(tier); }

    @Nullable
    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        if (side == Direction.UP) return null;
        return this.energyHandler;
    }

    public void tick(Level level, BlockPos pos, BlockState state) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        boolean wasCharging = state.getValue(ChargeStationPlateBlock.CHARGING);
        int transferredThisTick = 0;

        if (this.storedEnergy > 0) {
            AABB padBox = new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1.0, pos.getY() + 1.25, pos.getZ() + 1.0);
            List<ServerPlayer> players = serverLevel.getEntitiesOfClass(ServerPlayer.class, padBox);

            int budget = Math.min(getTransferRate(), this.storedEnergy);
            for (ServerPlayer player : players) {
                if (budget <= 0 || this.storedEnergy <= 0) break;
                if (player.isCreative()) continue;

                // Read live stacks (main, hotbar, armor, offhand) and mutate them IN PLACE.
                // Never replace the slot contents: that re-triggers equip logic and races with cursor pickups.
                int invSize = player.getInventory().getContainerSize();
                for (int slot = 0; slot < invSize && budget > 0 && this.storedEnergy > 0; slot++) {
                    ItemStack stack = player.getInventory().getItem(slot);
                    if (stack.isEmpty()) continue;

                    int accepted = EnergyChargeHelper.chargeInPlace(stack, Math.min(budget, this.storedEnergy));
                    if (accepted > 0) {
                        this.storedEnergy -= accepted;
                        budget -= accepted;
                        transferredThisTick += accepted;
                    }
                }
            }
        }

        this.lastTransferRate = transferredThisTick;
        boolean nowCharging = transferredThisTick > 0;

        if (nowCharging) {
            if (serverLevel.getGameTime() % 4 == 0) {
                serverLevel.sendParticles(
                        ParticleTypes.ELECTRIC_SPARK,
                        pos.getX() + 0.5 + (serverLevel.getRandom().nextDouble() - 0.5) * 0.6,
                        pos.getY() + 0.25,
                        pos.getZ() + 0.5 + (serverLevel.getRandom().nextDouble() - 0.5) * 0.6,
                        2, 0.1, 0.2, 0.1, 0.02
                );
            }
            if (!wasCharging) {
                serverLevel.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.35F, 1.6F);
            }
            setChanged();
        }

        if (wasCharging != nowCharging) {
            serverLevel.setBlock(pos, state.setValue(ChargeStationPlateBlock.CHARGING, nowCharging), 3);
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
