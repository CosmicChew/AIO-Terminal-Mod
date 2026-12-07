package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.init.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

/**
 * Phase 5 Orbital Unlock: synthesizes rare ores & ingots from surplus FE.
 */
public class AioOrbitalMatterFabricatorBlockEntity extends BlockEntity implements WorldlyContainer {
    public static final int MAX_ENERGY = 10_000_000;
    public static final int FE_PER_SYNTHESIS = 50_000;
    public static final int SLOTS = 9;
    private static final int[] ALL_SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8};

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private int storedEnergy = 0;
    private int cycleIdx = 0;

    private final EnergyHandler energyHandler = new EnergyHandler() {
        @Override public long getAmountAsLong() { return storedEnergy; }
        @Override public long getCapacityAsLong() { return MAX_ENERGY; }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            if (amount <= 0 || storedEnergy >= MAX_ENERGY) return 0;
            int toInsert = Math.min(amount, Math.min(250_000, MAX_ENERGY - storedEnergy));
            if (toInsert <= 0) return 0;
            new RootCommitJournal(() -> {
                storedEnergy += toInsert;
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override public int extract(int amount, TransactionContext transaction) { return 0; }
    };

    public AioOrbitalMatterFabricatorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AIO_ORBITAL_MATTER_FABRICATOR_BE.get(), pos, state);
    }

    public EnergyHandler getEnergyHandler(@Nullable Direction side) { return energyHandler; }
    public ResourceHandler<ItemResource> getItemResourceHandler(@Nullable Direction side) {
        return new WorldlyContainerWrapper(this, side != null ? side : Direction.UP);
    }
    public int getStoredEnergy() { return storedEnergy; }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AioOrbitalMatterFabricatorBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel) || serverLevel.getGameTime() % 20 != 0) return;

        if (be.storedEnergy >= FE_PER_SYNTHESIS) {
            ItemStack produced = switch (be.cycleIdx++ % 6) {
                case 0 -> new ItemStack(Items.RAW_IRON, 2);
                case 1 -> new ItemStack(Items.RAW_GOLD, 2);
                case 2 -> new ItemStack(Items.DIAMOND, 1);
                case 3 -> new ItemStack(Items.EMERALD, 1);
                case 4 -> new ItemStack(Items.RAW_COPPER, 4);
                default -> new ItemStack(Items.ANCIENT_DEBRIS, 1);
            };
            if (be.insertItem(produced)) {
                be.storedEnergy -= FE_PER_SYNTHESIS;
                be.setChanged();
            }
        }

        for (Direction dir : Direction.values()) {
            ResourceHandler<ItemResource> target = serverLevel.getCapability(Capabilities.Item.BLOCK, pos.relative(dir), dir.getOpposite());
            if (target == null) continue;
            for (int i = 0; i < SLOTS; i++) {
                ItemStack s = be.items.get(i);
                if (s.isEmpty()) continue;
                try (Transaction tx = Transaction.openRoot()) {
                    int moved = target.insert(ItemResource.of(s), s.getCount(), tx);
                    if (moved > 0) {
                        tx.commit();
                        s.shrink(moved);
                        if (s.isEmpty()) be.items.set(i, ItemStack.EMPTY);
                        be.setChanged();
                    }
                }
            }
        }
    }

    private boolean insertItem(ItemStack stack) {
        for (int i = 0; i < SLOTS; i++) {
            ItemStack cur = items.get(i);
            if (!cur.isEmpty() && ItemStack.isSameItemSameComponents(cur, stack) && cur.getCount() + stack.getCount() <= cur.getMaxStackSize()) {
                cur.grow(stack.getCount());
                return true;
            }
        }
        for (int i = 0; i < SLOTS; i++) {
            if (items.get(i).isEmpty()) {
                items.set(i, stack);
                return true;
            }
        }
        return false;
    }

    @Override public int[] getSlotsForFace(Direction side) { return ALL_SLOTS; }
    @Override public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction dir) { return false; }
    @Override public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction dir) { return true; }
    @Override public int getContainerSize() { return SLOTS; }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int index) { return items.get(index); }
    @Override public ItemStack removeItem(int index, int count) { return ContainerHelper.removeItem(items, index, count); }
    @Override public ItemStack removeItemNoUpdate(int index) { return ContainerHelper.takeItem(items, index); }
    @Override public void setItem(int index, ItemStack stack) { items.set(index, stack); setChanged(); }
    @Override public boolean stillValid(Player player) { return true; }
    @Override public void clearContent() { items.clear(); }

    @Override protected void saveAdditional(ValueOutput output) { super.saveAdditional(output); output.putInt("StoredEnergy", storedEnergy); ContainerHelper.saveAllItems(output, items); }
    @Override protected void loadAdditional(ValueInput input) { super.loadAdditional(input); storedEnergy = input.getIntOr("StoredEnergy", 0); ContainerHelper.loadAllItems(input, items); }
}
