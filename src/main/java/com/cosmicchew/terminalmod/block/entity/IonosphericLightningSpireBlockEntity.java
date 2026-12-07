package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModFluids;
import com.cosmicchew.terminalmod.material.FluidType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

/**
 * Ionospheric Lightning Spire:
 * - Clear weather: 25 FE/t passive trickle.
 * - Rain: 250 FE/t + 15 mB/t Heavy Water condensation.
 * - Thunderstorm: 800 FE/t + 30 mB/t Heavy Water + intercepts natural lightning within 48 blocks
 *   (no fire/block damage), granting +250,000 FE and +2,000 mB Heavy Water per strike.
 * - Auto-exports FE and Heavy Water to adjacent cables/pipes.
 */
@EventBusSubscriber(modid = TerminalMod.MODID)
public class IonosphericLightningSpireBlockEntity extends BlockEntity {
    public static final int MAX_ENERGY = 2_000_000;
    public static final int MAX_FLUID = 32_000;
    public static final int LIGHTNING_RADIUS = 48;
    public static final int STRIKE_ENERGY_BURST = 250_000;
    public static final int STRIKE_FLUID_BURST = 2_000;

    private int storedEnergy = 0;
    private int heavyWaterAmount = 0;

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

    private final ResourceHandler<FluidResource> fluidHandler = new ResourceHandler<>() {
        @Override public int size() { return 1; }
        @Override public FluidResource getResource(int index) {
            return heavyWaterAmount > 0 ? FluidResource.of(getHeavyWaterFluid()) : FluidResource.EMPTY;
        }
        @Override public long getAmountAsLong(int index) { return heavyWaterAmount; }
        @Override public long getCapacityAsLong(int index, FluidResource resource) { return MAX_FLUID; }
        @Override public boolean isValid(int index, FluidResource resource) { return false; }
        @Override public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) { return 0; }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (resource.isEmpty() || heavyWaterAmount <= 0 || !resource.is(getHeavyWaterFluid())) return 0;
            int toExtract = Math.min(amount, heavyWaterAmount);
            new RootCommitJournal(() -> {
                heavyWaterAmount -= toExtract;
                setChanged();
            }).updateSnapshots(transaction);
            return toExtract;
        }
    };

    public IonosphericLightningSpireBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.IONOSPHERIC_LIGHTNING_SPIRE_BLOCK_ENTITY.get(), pos, state);
    }

    private static Fluid getHeavyWaterFluid() {
        return ModFluids.SOURCES.get(FluidType.HEAVY_WATER).get();
    }

    public EnergyHandler getEnergyHandler(@Nullable Direction side) { return energyHandler; }
    public ResourceHandler<FluidResource> getFluidResourceHandler(@Nullable Direction side) { return fluidHandler; }
    public int getStoredEnergy() { return storedEnergy; }
    public int getHeavyWaterAmount() { return heavyWaterAmount; }

    public void absorbLightningStrike() {
        this.storedEnergy = Math.min(MAX_ENERGY, this.storedEnergy + STRIKE_ENERGY_BURST);
        this.heavyWaterAmount = Math.min(MAX_FLUID, this.heavyWaterAmount + STRIKE_FLUID_BURST);
        setChanged();
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 0.7F, 1.3F);
        }
    }

    @SubscribeEvent
    public static void onLightningSpawn(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof LightningBolt bolt)) return;
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) return;

        BlockPos boltPos = bolt.blockPosition();
        int minCx = (boltPos.getX() - LIGHTNING_RADIUS) >> 4;
        int maxCx = (boltPos.getX() + LIGHTNING_RADIUS) >> 4;
        int minCz = (boltPos.getZ() - LIGHTNING_RADIUS) >> 4;
        int maxCz = (boltPos.getZ() + LIGHTNING_RADIUS) >> 4;
        double maxDistSq = LIGHTNING_RADIUS * LIGHTNING_RADIUS;

        IonosphericLightningSpireBlockEntity nearest = null;
        double bestDist = Double.MAX_VALUE;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                if (!serverLevel.hasChunk(cx, cz)) continue;
                LevelChunk chunk = serverLevel.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof IonosphericLightningSpireBlockEntity spire) {
                        double d = spire.getBlockPos().distSqr(boltPos);
                        if (d <= maxDistSq && d < bestDist) {
                            bestDist = d;
                            nearest = spire;
                        }
                    }
                }
            }
        }

        if (nearest != null) {
            bolt.setVisualOnly(true);
            BlockPos sp = nearest.getBlockPos();
            bolt.setPos(sp.getX() + 0.5, sp.getY() + 2.8, sp.getZ() + 0.5);
            nearest.absorbLightningStrike();
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, IonosphericLightningSpireBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        int feGen = 25;
        int hwGen = 0;
        if (serverLevel.isThundering()) {
            feGen = 800;
            hwGen = 30;
        } else if (serverLevel.isRaining()) {
            feGen = 250;
            hwGen = 15;
        }

        be.storedEnergy = Math.min(MAX_ENERGY, be.storedEnergy + feGen);
        if (hwGen > 0) {
            be.heavyWaterAmount = Math.min(MAX_FLUID, be.heavyWaterAmount + hwGen);
        }

        // Auto-export FE and Heavy Water to adjacent cables/pipes
        for (Direction dir : Direction.values()) {
            BlockPos adj = pos.relative(dir);
            if (be.storedEnergy > 0) {
                EnergyHandler eTarget = serverLevel.getCapability(Capabilities.Energy.BLOCK, adj, dir.getOpposite());
                if (eTarget != null) {
                    try (Transaction tx = Transaction.openRoot()) {
                        int sent = eTarget.insert(Math.min(50_000, be.storedEnergy), tx);
                        if (sent > 0) {
                            tx.commit();
                            be.storedEnergy -= sent;
                        }
                    }
                }
            }
            if (be.heavyWaterAmount > 0) {
                ResourceHandler<FluidResource> fTarget = serverLevel.getCapability(Capabilities.Fluid.BLOCK, adj, dir.getOpposite());
                if (fTarget != null) {
                    try (Transaction tx = Transaction.openRoot()) {
                        int sent = fTarget.insert(FluidResource.of(getHeavyWaterFluid()), Math.min(1_000, be.heavyWaterAmount), tx);
                        if (sent > 0) {
                            tx.commit();
                            be.heavyWaterAmount -= sent;
                        }
                    }
                }
            }
        }
        be.setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", storedEnergy);
        output.putInt("HeavyWater", heavyWaterAmount);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedEnergy = input.getIntOr("StoredEnergy", 0);
        this.heavyWaterAmount = input.getIntOr("HeavyWater", 0);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return super.getUpdateTag(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
