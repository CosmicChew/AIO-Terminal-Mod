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
            AABB padBox = new AABB(pos.getX() - 0.25, pos.getY(), pos.getZ() - 0.25, pos.getX() + 1.25, pos.getY() + 1.5, pos.getZ() + 1.25);
            List<ServerPlayer> players = serverLevel.getEntitiesOfClass(ServerPlayer.class, padBox);
            List<com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity> robots =
                    serverLevel.getEntitiesOfClass(com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity.class, padBox);
            List<com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity> drones =
                    serverLevel.getEntitiesOfClass(com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity.class, padBox);
            List<com.cosmicchew.terminalmod.entity.MekFollowerEntity> followers =
                    serverLevel.getEntitiesOfClass(com.cosmicchew.terminalmod.entity.MekFollowerEntity.class, padBox);

            int budget = Math.min(getTransferRate(), this.storedEnergy);
            for (var follower : followers) {
                if (budget <= 0 || this.storedEnergy <= 0) break;
                int intakeCap = Math.max(0, follower.getMaxChargeIntake());
                if (intakeCap <= 0) continue;
                int accepted = follower.receiveEnergy(Math.min(intakeCap, Math.min(budget, this.storedEnergy)));
                if (accepted > 0) {
                    this.storedEnergy -= accepted;
                    budget -= accepted;
                    transferredThisTick += accepted;
                }
            }
            for (var drone : drones) {
                if (budget <= 0 || this.storedEnergy <= 0) break;
                int intakeCap = Math.max(0, drone.getMaxChargeIntake());
                if (intakeCap <= 0) continue;
                int accepted = drone.receiveEnergy(Math.min(intakeCap, Math.min(budget, this.storedEnergy)));
                if (accepted > 0) {
                    this.storedEnergy -= accepted;
                    budget -= accepted;
                    transferredThisTick += accepted;
                }
            }
            for (var robot : robots) {
                if (budget <= 0 || this.storedEnergy <= 0) break;
                int intakeCap = Math.max(0, robot.getMaxChargeIntake());
                if (intakeCap <= 0) continue;
                int accepted = robot.receiveEnergy(Math.min(intakeCap, Math.min(budget, this.storedEnergy)));
                if (accepted > 0) {
                    this.storedEnergy -= accepted;
                    budget -= accepted;
                    transferredThisTick += accepted;
                    if (serverLevel.getGameTime() % 4 == 0) {
                        serverLevel.sendParticles(
                                new net.minecraft.core.particles.DustParticleOptions(0xFF00E5FF, 0.9F),
                                pos.getX() + 0.5 + (serverLevel.getRandom().nextDouble() - 0.5) * 0.7,
                                pos.getY() + 0.28,
                                pos.getZ() + 0.5 + (serverLevel.getRandom().nextDouble() - 0.5) * 0.7,
                                2, 0.05, 0.05, 0.05, 0.01
                        );
                    }
                }
            }
            // Batch player armor/inventory charging every 10 ticks so equipped armor DataComponents
            // never churn every tick or race with Creative/cursor slot updates.
            if (serverLevel.getGameTime() % 10 == 0 && !players.isEmpty()) {
                int playerBudget = Math.min(getTransferRate() * 10, this.storedEnergy);
                for (ServerPlayer player : players) {
                    if (playerBudget <= 0 || this.storedEnergy <= 0) break;
                    if (player.isCreative() || !player.containerMenu.getCarried().isEmpty()) continue;

                    // Read live stacks (main, hotbar, armor, offhand) and mutate them IN PLACE.
                    // Never replace the slot contents: that re-triggers equip logic and races with cursor pickups.
                    int invSize = player.getInventory().getContainerSize();
                    for (int slot = 0; slot < invSize && playerBudget > 0 && this.storedEnergy > 0; slot++) {
                        ItemStack stack = player.getInventory().getItem(slot);
                        if (stack == null || stack.isEmpty()) continue;

                        int accepted = EnergyChargeHelper.chargeInPlace(stack, Math.min(playerBudget, this.storedEnergy));
                        if (accepted > 0) {
                            this.storedEnergy -= accepted;
                            playerBudget -= accepted;
                            transferredThisTick += accepted;
                        }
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
