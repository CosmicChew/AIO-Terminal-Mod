package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.DirectionalCoreDrillBlock;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.menu.DirectionalCoreDrillMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Directional Core Drill Rig:
 * - Links to a nearby Seismic Thumper's selected target vein (or manual X/Y/Z coordinates).
 * - Consumes FE + Water/lubricant to extract ONLY targeted #c:ores blocks into its output inventory
 *   or adjacent ItemHandler without destroying surrounding stone/terrain.
 */
public class DirectionalCoreDrillBlockEntity extends BlockEntity implements MenuProvider, WorldlyContainer {
    public static final int MAX_ENERGY = 200_000;
    public static final int ENERGY_PER_TICK = 150;
    public static final int MAX_FLUID = 8_000;
    public static final int FLUID_PER_ORE = 10;
    public static final int OUTPUT_SLOTS = 9;
    private static final int[] OUTPUT_SLOT_INDICES = {0, 1, 2, 3, 4, 5, 6, 7, 8};
    private static final TagKey<Block> C_ORES = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", "ores"));

    private final NonNullList<ItemStack> items = NonNullList.withSize(OUTPUT_SLOTS, ItemStack.EMPTY);
    private int storedEnergy = 0;
    private int storedFluid = 0;
    private boolean active = false;
    private int drillCooldown = 0;
    private BlockPos targetPos;

    private final EnergyHandler energyHandler = new EnergyHandler() {
        @Override
        public long getAmountAsLong() { return storedEnergy; }

        @Override
        public long getCapacityAsLong() { return MAX_ENERGY; }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            if (amount <= 0 || storedEnergy >= MAX_ENERGY) return 0;
            int toInsert = Math.min(amount, Math.min(4_000, MAX_ENERGY - storedEnergy));
            if (toInsert <= 0) return 0;
            new RootCommitJournal(() -> {
                storedEnergy += toInsert;
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) { return 0; }
    };

    private final ResourceHandler<FluidResource> fluidHandler = new ResourceHandler<>() {
        @Override
        public int size() { return 1; }

        @Override
        public FluidResource getResource(int index) {
            return storedFluid > 0 ? FluidResource.of(Fluids.WATER) : FluidResource.EMPTY;
        }

        @Override
        public long getAmountAsLong(int index) { return storedFluid; }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) { return MAX_FLUID; }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return !resource.isEmpty() && resource.is(Fluids.WATER);
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (resource.isEmpty() || !resource.is(Fluids.WATER) || amount <= 0) return 0;
            int toInsert = Math.min(amount, MAX_FLUID - storedFluid);
            if (toInsert <= 0) return 0;
            new RootCommitJournal(() -> {
                storedFluid += toInsert;
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return 0;
        }
    };

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> storedEnergy;
                case 1 -> storedFluid;
                case 2 -> active ? 1 : 0;
                case 3 -> targetPos.getX();
                case 4 -> targetPos.getY();
                case 5 -> targetPos.getZ();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> storedEnergy = value;
                case 1 -> storedFluid = value;
                case 2 -> active = value != 0;
                case 3 -> targetPos = new BlockPos(value, targetPos.getY(), targetPos.getZ());
                case 4 -> targetPos = new BlockPos(targetPos.getX(), value, targetPos.getZ());
                case 5 -> targetPos = new BlockPos(targetPos.getX(), targetPos.getY(), value);
            }
        }

        @Override
        public int getCount() { return 6; }
    };

    public DirectionalCoreDrillBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DIRECTIONAL_CORE_DRILL_BLOCK_ENTITY.get(), pos, state);
        this.targetPos = pos.below(16);
    }

    public EnergyHandler getEnergyHandler(@Nullable Direction side) { return energyHandler; }
    public ResourceHandler<FluidResource> getFluidResourceHandler(@Nullable Direction side) { return fluidHandler; }
    public ResourceHandler<ItemResource> getItemResourceHandler(@Nullable Direction side) {
        return new WorldlyContainerWrapper(this, side != null ? side : Direction.UP);
    }
    public ContainerData getContainerData() { return data; }
    public boolean isActive() { return active; }
    public BlockPos getTargetPos() { return targetPos; }

    public void setActive(boolean active) {
        this.active = active;
        syncState();
    }

    public void adjustTargetOffset(int dx, int dy, int dz) {
        this.targetPos = this.targetPos.offset(dx, dy, dz);
        syncState();
    }

    public boolean tryInsertBucketWater() {
        if (storedFluid + 1000 > MAX_FLUID) return false;
        storedFluid += 1000;
        syncState();
        return true;
    }

    public void linkNearestThumperIfUnset() {
        linkNearestThumper();
    }

    public boolean linkNearestThumper() {
        if (level == null) return false;
        BlockPos origin = this.worldPosition;
        SeismicThumperBlockEntity best = null;
        double bestDist = 16.0 * 16.0;
        int minCx = (origin.getX() - 16) >> 4, maxCx = (origin.getX() + 16) >> 4;
        int minCz = (origin.getZ() - 16) >> 4, maxCz = (origin.getZ() + 16) >> 4;
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                LevelChunk chunk = level.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof SeismicThumperBlockEntity thumper && thumper.getSelectedVein() != null) {
                        double d = thumper.getBlockPos().distSqr(origin);
                        if (d <= bestDist) {
                            bestDist = d;
                            best = thumper;
                        }
                    }
                }
            }
        }
        if (best != null && best.getSelectedVein() != null) {
            this.targetPos = best.getSelectedVein().pos();
            syncState();
            return true;
        }
        return false;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, DirectionalCoreDrillBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel)) return;

        boolean running = be.active && be.storedEnergy >= ENERGY_PER_TICK && be.storedFluid >= FLUID_PER_ORE;
        if (state.getValue(DirectionalCoreDrillBlock.ACTIVE) != running) {
            serverLevel.setBlock(pos, state.setValue(DirectionalCoreDrillBlock.ACTIVE, running), 3);
        }

        if (!running) return;

        be.storedEnergy -= ENERGY_PER_TICK;
        if (++be.drillCooldown < 20) {
            be.setChanged();
            return;
        }
        be.drillCooldown = 0;

        be.pushOutputsToAdjacent(serverLevel);

        BlockPos orePos = be.findNextOreNearTarget(serverLevel);
        if (orePos == null) {
            // Try refreshing from nearest Thumper or stop
            if (!be.linkNearestThumper()) {
                be.active = false;
                be.syncState();
            }
            return;
        }

        BlockState oreState = serverLevel.getBlockState(orePos);
        List<ItemStack> drops = Block.getDrops(oreState, serverLevel, orePos, null);
        if (drops.isEmpty() || !be.canFitAll(drops)) {
            return;
        }

        for (ItemStack drop : drops) {
            be.insertItem(drop.copy());
        }
        be.storedFluid = Math.max(0, be.storedFluid - FLUID_PER_ORE);
        BlockState replacement = orePos.getY() < 0 ? Blocks.DEEPSLATE.defaultBlockState() : Blocks.STONE.defaultBlockState();
        serverLevel.setBlock(orePos, replacement, 3);
        serverLevel.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 0.55F, 0.85F);
        be.setChanged();
    }

    @Nullable
    private BlockPos findNextOreNearTarget(ServerLevel level) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dy = -3; dy <= 3; dy++) {
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    cursor.set(targetPos.getX() + dx, targetPos.getY() + dy, targetPos.getZ() + dz);
                    if (!level.isLoaded(cursor)) continue;
                    if (level.getBlockState(cursor).is(C_ORES)) {
                        return cursor.immutable();
                    }
                }
            }
        }
        return null;
    }

    private void pushOutputsToAdjacent(ServerLevel level) {
        for (Direction dir : Direction.values()) {
            BlockPos adj = worldPosition.relative(dir);
            ResourceHandler<ItemResource> target = level.getCapability(Capabilities.Item.BLOCK, adj, dir.getOpposite());
            if (target == null) continue;
            for (int slot = 0; slot < OUTPUT_SLOTS; slot++) {
                ItemStack stack = items.get(slot);
                if (stack.isEmpty()) continue;
                try (Transaction tx = Transaction.openRoot()) {
                    int inserted = target.insert(ItemResource.of(stack), stack.getCount(), tx);
                    if (inserted > 0) {
                        tx.commit();
                        stack.shrink(inserted);
                        if (stack.isEmpty()) items.set(slot, ItemStack.EMPTY);
                        setChanged();
                    }
                }
            }
        }
    }

    private boolean canFitAll(List<ItemStack> drops) {
        int emptySlots = 0;
        for (ItemStack s : items) if (s.isEmpty()) emptySlots++;
        return emptySlots >= drops.size() || drops.stream().allMatch(this::hasPartialSpace);
    }

    private boolean hasPartialSpace(ItemStack stack) {
        for (ItemStack s : items) {
            if (s.isEmpty() || (ItemStack.isSameItemSameComponents(s, stack) && s.getCount() + stack.getCount() <= s.getMaxStackSize())) {
                return true;
            }
        }
        return false;
    }

    private void insertItem(ItemStack stack) {
        for (int i = 0; i < OUTPUT_SLOTS && !stack.isEmpty(); i++) {
            ItemStack cur = items.get(i);
            if (!cur.isEmpty() && ItemStack.isSameItemSameComponents(cur, stack)) {
                int add = Math.min(stack.getCount(), cur.getMaxStackSize() - cur.getCount());
                if (add > 0) {
                    cur.grow(add);
                    stack.shrink(add);
                }
            }
        }
        for (int i = 0; i < OUTPUT_SLOTS && !stack.isEmpty(); i++) {
            if (items.get(i).isEmpty()) {
                items.set(i, stack.copy());
                stack.setCount(0);
            }
        }
    }

    private void syncState() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override public int[] getSlotsForFace(Direction side) { return OUTPUT_SLOT_INDICES; }
    @Override public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction dir) { return false; }
    @Override public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction dir) { return true; }
    @Override public int getContainerSize() { return OUTPUT_SLOTS; }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int index) { return items.get(index); }
    @Override public ItemStack removeItem(int index, int count) {
        ItemStack res = ContainerHelper.removeItem(items, index, count);
        if (!res.isEmpty()) setChanged();
        return res;
    }
    @Override public ItemStack removeItemNoUpdate(int index) { return ContainerHelper.takeItem(items, index); }
    @Override public void setItem(int index, ItemStack stack) { items.set(index, stack); setChanged(); }
    @Override public boolean stillValid(Player player) {
        return !isRemoved() && player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) <= 64.0;
    }
    @Override public void clearContent() { items.clear(); setChanged(); }

    @Override public Component getDisplayName() { return Component.translatable("block.aioterminalmod.directional_core_drill"); }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new DirectionalCoreDrillMenu(containerId, playerInventory, this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", storedEnergy);
        output.putInt("StoredFluid", storedFluid);
        output.putBoolean("Active", active);
        output.putLong("TargetPos", targetPos.asLong());
        ContainerHelper.saveAllItems(output, items);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedEnergy = input.getIntOr("StoredEnergy", 0);
        this.storedFluid = input.getIntOr("StoredFluid", 0);
        this.active = input.getBooleanOr("Active", false);
        this.targetPos = BlockPos.of(input.getLongOr("TargetPos", this.worldPosition.below(16).asLong()));
        ContainerHelper.loadAllItems(input, items);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putBoolean("Active", active);
        tag.putLong("TargetPos", targetPos.asLong());
        return tag;
    }

    @Override
    public void handleUpdateTag(ValueInput input) {
        super.handleUpdateTag(input);
        this.active = input.getBooleanOr("Active", false);
        this.targetPos = BlockPos.of(input.getLongOr("TargetPos", this.worldPosition.below(16).asLong()));
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
