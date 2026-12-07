package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.radiation.ChunkRadiationSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

public class DecontaminationScrubberBlockEntity extends BlockEntity {
    public static final int MAX_ENERGY = 100_000;
    public static final int WATER_CAPACITY = 16_000;
    public static final int FE_PER_TICK = 200;
    public static final int WATER_PER_SECOND = 50;

    private int storedEnergy = 0;
    private int waterAmount = 0;

    private final EnergyHandler energyHandler = new EnergyHandler() {
        @Override public long getAmountAsLong() { return storedEnergy; }
        @Override public long getCapacityAsLong() { return MAX_ENERGY; }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            if (amount <= 0) return 0;
            int toInsert = Math.min(amount, MAX_ENERGY - storedEnergy);
            if (toInsert <= 0) return 0;
            new RootCommitJournal(() -> {
                storedEnergy += toInsert;
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override public int extract(int amount, TransactionContext transaction) { return 0; }
    };

    private final ResourceHandler<FluidResource> fluidHandler = new ResourceHandler<>() {
        @Override public int size() { return 1; }
        @Override public FluidResource getResource(int index) {
            return (index == 0 && waterAmount > 0) ? FluidResource.of(Fluids.WATER) : FluidResource.EMPTY;
        }
        @Override public long getAmountAsLong(int index) { return index == 0 ? waterAmount : 0L; }
        @Override public long getCapacityAsLong(int index, FluidResource resource) { return index == 0 ? WATER_CAPACITY : 0L; }
        @Override public boolean isValid(int index, FluidResource resource) {
            return index == 0 && !resource.isEmpty() && resource.getFluid().defaultFluidState().is(FluidTags.WATER);
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (!isValid(index, resource) || amount <= 0) return 0;
            int toInsert = Math.min(amount, WATER_CAPACITY - waterAmount);
            if (toInsert <= 0) return 0;
            new RootCommitJournal(() -> {
                waterAmount += toInsert;
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) { return 0; }
    };

    public DecontaminationScrubberBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DECONTAMINATION_SCRUBBER_BLOCK_ENTITY.get(), pos, state);
    }

    public int getStoredEnergy() { return storedEnergy; }
    public int getWaterAmount() { return waterAmount; }
    @Nullable public EnergyHandler getEnergyHandler(@Nullable Direction side) { return energyHandler; }
    @Nullable public ResourceHandler<FluidResource> getFluidResourceHandler(@Nullable Direction side) { return fluidHandler; }

    public boolean tryFillWaterBucket(Player player, InteractionHand hand, ItemStack stack) {
        if (!stack.is(Items.WATER_BUCKET) || this.waterAmount > WATER_CAPACITY - 1000) return false;
        this.waterAmount += 1000;
        if (!player.getAbilities().instabuild) {
            player.setItemInHand(hand, new ItemStack(Items.BUCKET));
        }
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        setChanged();
        return true;
    }

    public void serverTick(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (this.storedEnergy >= FE_PER_TICK && this.waterAmount >= WATER_PER_SECOND) {
            this.storedEnergy -= FE_PER_TICK;
            if (serverLevel.getGameTime() % 20L == 0L) {
                this.waterAmount -= WATER_PER_SECOND;
                ChunkRadiationSavedData.get(serverLevel).accelerateDecay(serverLevel, pos, 1, 15.0F);
            }
            setChanged();
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", storedEnergy);
        output.putInt("WaterAmount", waterAmount);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedEnergy = Math.max(0, Math.min(MAX_ENERGY, input.getIntOr("StoredEnergy", 0)));
        this.waterAmount = Math.max(0, Math.min(WATER_CAPACITY, input.getIntOr("WaterAmount", 0)));
    }
}
