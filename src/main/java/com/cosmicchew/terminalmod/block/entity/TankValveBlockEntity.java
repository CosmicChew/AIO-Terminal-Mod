package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.TankValveBlock;
import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

public class TankValveBlockEntity extends FluidTankBlockEntity {

    public static final int MAX_ENERGY = 10000;
    public static final int MAX_ENERGY_RECEIVE = 1000;

    private int storedEnergy = 0;

    private final EnergyHandler energyHandler = new EnergyHandler() {
        @Override
        public long getAmountAsLong() {
            return storedEnergy;
        }

        @Override
        public long getCapacityAsLong() {
            return MAX_ENERGY;
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            if (amount <= 0 || storedEnergy >= MAX_ENERGY) return 0;
            int space = MAX_ENERGY - storedEnergy;
            int toInsert = Math.min(amount, Math.min(space, MAX_ENERGY_RECEIVE));
            if (toInsert <= 0) return 0;

            new RootCommitJournal(() -> {
                storedEnergy += toInsert;
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            return 0; // External devices cannot drain power from pump
        }
    };

    public TankValveBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.TANK_VALVE_BLOCK_ENTITY.get(), pos, blockState);
    }

    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        return this.energyHandler;
    }

    public int getEnergyStored() {
        return storedEnergy;
    }

    public int getMaxEnergyStored() {
        return MAX_ENERGY;
    }

    @Override
    public ItemStack createItemWithSpecificFluid(Block block, Fluid fluid, long amount) {
        ItemStack stack = super.createItemWithSpecificFluid(block, fluid, amount);
        if (this.storedEnergy > 0) {
            net.minecraft.world.item.component.CustomData customData =
                    stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY);
            net.minecraft.nbt.CompoundTag tag = customData.copyTag();
            tag.putInt("StoredEnergy", this.storedEnergy);
            stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
        }
        return stack;
    }

    @Override
    public ItemStack createItemWithData(Block block) {
        ItemStack stack = super.createItemWithData(block);
        if (this.storedEnergy > 0) {
            net.minecraft.world.item.component.CustomData customData =
                    stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY);
            net.minecraft.nbt.CompoundTag tag = customData.copyTag();
            tag.putInt("StoredEnergy", this.storedEnergy);
            stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
        }
        return stack;
    }

    @Override
    public void loadFromItem(ItemStack stack) {
        super.loadFromItem(stack);
        if (stack.isEmpty() || level == null) return;
        net.minecraft.world.item.component.CustomData customData =
                stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY);
        net.minecraft.nbt.CompoundTag tag = customData.copyTag();
        if (tag.contains("StoredEnergy")) {
            this.storedEnergy = Math.max(0, Math.min(MAX_ENERGY, tag.getIntOr("StoredEnergy", 0)));
            setChanged();
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", storedEnergy);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedEnergy = input.getIntOr("StoredEnergy", 0);
    }

    public int computeFillLevel() {
        FluidTankBlockEntity ctrl = getController();
        if (ctrl == null) ctrl = this;
        long stored = ctrl.getStoredAmount();
        long cap = ctrl.getCapacity();
        if (stored <= 0 || cap <= 0) return 0;
        if (stored >= cap) return 4;
        return Math.clamp((int) Math.ceil(((double) stored / (double) cap) * 4.0), 1, 4);
    }

    public void tick(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide()) return;

        // 1. Maintain visual fill level on blockstate
        int fillLevel = computeFillLevel();
        if (state.hasProperty(TankValveBlock.FILL_LEVEL) && state.getValue(TankValveBlock.FILL_LEVEL) != fillLevel) {
            level.setBlock(pos, state.setValue(TankValveBlock.FILL_LEVEL, fillLevel), 3);
            level.updateNeighborsAt(pos, state.getBlock());
            setChanged();
        }

        // 2. Automatically push stored fluid outwards to adjacent pipes and tanks
        pushStoredFluid(level, pos);

        // 3. Throttle pumping interval
        int interval = ServerConfig.getPumpTickInterval();
        if (interval <= 0) interval = 20;
        if ((level.getGameTime() + Math.abs(pos.hashCode())) % interval != 0) {
            return;
        }

        // 4. Run pumping cycle for adjacent & nearby Water / Lava source blocks
        pumpNearbySources(level, pos);
    }

    private void pumpNearbySources(Level level, BlockPos pos) {
        int radius = Math.max(1, ServerConfig.getPumpScanRadius());

        // First check direct adjacent blocks (downwards first, then sides, then up)
        Direction[] dirs = new Direction[]{Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP};
        for (Direction dir : dirs) {
            BlockPos targetPos = pos.relative(dir);
            if (tryPumpSourceAt(level, pos, targetPos)) {
                return;
            }
        }

        // If radius > 1, scan nearby blocks (downwards first, then sides, then above)
        if (radius > 1) {
            for (int dy = 0; dy >= -radius; dy--) {
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) <= 1) continue;
                        if (dx * dx + dy * dy + dz * dz > radius * radius) continue;
                        BlockPos targetPos = pos.offset(dx, dy, dz);
                        if (tryPumpSourceAt(level, pos, targetPos)) {
                            return;
                        }
                    }
                }
            }
            for (int dy = 1; dy <= radius; dy++) {
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) <= 1) continue;
                        if (dx * dx + dy * dy + dz * dz > radius * radius) continue;
                        BlockPos targetPos = pos.offset(dx, dy, dz);
                        if (tryPumpSourceAt(level, pos, targetPos)) {
                            return;
                        }
                    }
                }
            }
        }
    }

    private boolean tryPumpSourceAt(Level level, BlockPos pos, BlockPos targetPos) {
        if (!level.isLoaded(targetPos)) return false;
        if (!com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat.canAutomateAt(level, pos, targetPos)) {
            return false;
        }

        FluidState fluidState = level.getFluidState(targetPos);
        if (!fluidState.isSource()) return false;

        Fluid sourceFluid = fluidState.getType();
        if (sourceFluid == Fluids.EMPTY) return false;
        FluidStack pumpStack = new FluidStack(sourceFluid, 1000);
        if (!com.cosmicchew.terminalmod.storage.StoredFluidStack.isStorable(pumpStack)) return false;

        IFluidHandler myHandler = getFluidHandler(null);
        if (myHandler == null) return false;

        int mySimulated = myHandler.fill(pumpStack, IFluidHandler.FluidAction.SIMULATE);
        int neededFromNeighbors = 1000 - mySimulated;

        if (neededFromNeighbors > 0) {
            int neighborSimulated = simulateNeighborFill(level, pos, new FluidStack(sourceFluid, neededFromNeighbors));
            if (mySimulated + neighborSimulated < 1000) {
                return false;
            }
        }

        // Energy consumption if configured
        int feCost = ServerConfig.getPumpFeCostPerBlock();
        if (feCost > 0) {
            if (storedEnergy < feCost) {
                return false; // Insufficient power
            }
            storedEnergy -= feCost;
            setChanged();
        }

        // Consume the source block cleanly
        level.setBlock(targetPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.playSound(null, targetPos,
                sourceFluid == Fluids.LAVA ? SoundEvents.BUCKET_FILL_LAVA : SoundEvents.BUCKET_FILL,
                SoundSource.BLOCKS, 1.0F, 1.0F);

        // Fill fluid: first into local/multiblock buffer, any overflow directly into neighbors
        int acceptedLocal = myHandler.fill(new FluidStack(sourceFluid, 1000), IFluidHandler.FluidAction.EXECUTE);
        int overflow = 1000 - acceptedLocal;
        if (overflow > 0) {
            pushFluidToNeighborsWithStack(level, pos, new FluidStack(sourceFluid, overflow));
        }

        // Push stored fluid forward into adjacent pipes/tanks
        pushStoredFluid(level, pos);
        setChanged();
        return true;
    }

    private int simulateNeighborFill(Level level, BlockPos pos, FluidStack stack) {
        if (stack.isEmpty()) return 0;
        int totalSimulated = 0;
        int remaining = stack.getAmount();
        var res = net.neoforged.neoforge.transfer.fluid.FluidResource.of(stack);

        for (Direction dir : Direction.values()) {
            BlockPos neighborPos = pos.relative(dir);
            if (!level.isLoaded(neighborPos)) continue;
            if (level.getBlockEntity(neighborPos) instanceof FluidTankBlockEntity neighborTank) {
                if (neighborTank.getController() == this.getController()) {
                    continue;
                }
            }

            var neighbor = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK, neighborPos, dir.getOpposite());
            if (neighbor != null && neighbor != getFluidResourceHandler(null)) {
                try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.open(null)) {
                    int accepted = neighbor.insert(res, remaining, tx);
                    totalSimulated += accepted;
                    remaining -= accepted;
                    if (remaining <= 0) break;
                }
            }
        }
        return totalSimulated;
    }

    private int pushFluidToNeighborsWithStack(Level level, BlockPos pos, FluidStack stack) {
        if (stack.isEmpty()) return 0;
        int totalPushed = 0;
        int remaining = stack.getAmount();
        var res = net.neoforged.neoforge.transfer.fluid.FluidResource.of(stack);

        for (Direction dir : Direction.values()) {
            BlockPos neighborPos = pos.relative(dir);
            if (!level.isLoaded(neighborPos)) continue;
            if (level.getBlockEntity(neighborPos) instanceof FluidTankBlockEntity neighborTank) {
                if (neighborTank.getController() == this.getController()) {
                    continue;
                }
            }

            var neighbor = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK, neighborPos, dir.getOpposite());
            if (neighbor != null && neighbor != getFluidResourceHandler(null)) {
                try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.open(null)) {
                    int accepted = neighbor.insert(res, remaining, tx);
                    if (accepted > 0) {
                        tx.commit();
                        totalPushed += accepted;
                        remaining -= accepted;
                        if (remaining <= 0) break;
                    }
                }
            }
        }
        return totalPushed;
    }

    private void pushStoredFluid(Level level, BlockPos pos) {
        IFluidHandler myHandler = getFluidHandler(null);
        if (myHandler == null) return;
        FluidStack inTank = myHandler.getFluidInTank(0);
        if (inTank.isEmpty()) return;

        for (Direction dir : Direction.values()) {
            BlockPos neighborPos = pos.relative(dir);
            if (!level.isLoaded(neighborPos)) continue;
            if (level.getBlockEntity(neighborPos) instanceof FluidTankBlockEntity neighborTank) {
                if (neighborTank.getController() == this.getController()) {
                    continue; // Skip own multiblock
                }
            }

            var neighbor = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK, neighborPos, dir.getOpposite());
            if (neighbor != null && neighbor != getFluidResourceHandler(null)) {
                int toPush = Math.min(1000, inTank.getAmount());
                var res = net.neoforged.neoforge.transfer.fluid.FluidResource.of(inTank);
                int filled = 0;
                try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.open(null)) {
                    filled = neighbor.insert(res, toPush, tx);
                    if (filled > 0) {
                        tx.commit();
                    }
                }
                if (filled > 0) {
                    myHandler.drain(inTank.copyWithAmount(filled), IFluidHandler.FluidAction.EXECUTE);
                    inTank = myHandler.getFluidInTank(0);
                    if (inTank.isEmpty()) break;
                }
            }
        }
    }
}
