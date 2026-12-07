package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.item.CargoPodData;
import com.cosmicchew.terminalmod.item.TitaniumCargoPodItem;
import com.cosmicchew.terminalmod.menu.MassDriverCatcherMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Electromagnetic Mass Driver Catcher Dish:
 * - Receives ballistic {@link com.cosmicchew.terminalmod.entity.CargoPodEntity} deliveries.
 * - Unpacks items & fluids into its 27-slot output buffer + 16,000 mB fluid tank (plus returned empty Pod in slot 0).
 * - Auto-ejects items and fluids to adjacent inventories/pipes.
 */
public class MassDriverCatcherBlockEntity extends BlockEntity implements MenuProvider, WorldlyContainer {
    public static final int TOTAL_SLOTS = 28; // 0 = Empty/Landed Pod, 1..27 = Unpacked Cargo
    public static final int MAX_FLUID = CargoPodData.MAX_FLUID_AMOUNT;

    private static final int[] ALL_SLOTS;
    static {
        ALL_SLOTS = new int[TOTAL_SLOTS];
        for (int i = 0; i < TOTAL_SLOTS; i++) ALL_SLOTS[i] = i;
    }

    private final NonNullList<ItemStack> items = NonNullList.withSize(TOTAL_SLOTS, ItemStack.EMPTY);
    private Fluid fluidType = Fluids.EMPTY;
    private int fluidAmount = 0;
    private long lastCatchGameTime = 0L;

    private final ResourceHandler<FluidResource> fluidHandler = new ResourceHandler<>() {
        @Override public int size() { return 1; }
        @Override public FluidResource getResource(int index) {
            return (fluidType == Fluids.EMPTY || fluidAmount <= 0) ? FluidResource.EMPTY : FluidResource.of(fluidType);
        }
        @Override public long getAmountAsLong(int index) { return fluidAmount; }
        @Override public long getCapacityAsLong(int index, FluidResource resource) { return MAX_FLUID; }
        @Override public boolean isValid(int index, FluidResource resource) { return false; }
        @Override public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) { return 0; }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (resource.isEmpty() || fluidType == Fluids.EMPTY || fluidAmount <= 0 || !resource.is(fluidType)) return 0;
            int toExtract = Math.min(amount, fluidAmount);
            new RootCommitJournal(() -> {
                fluidAmount -= toExtract;
                if (fluidAmount <= 0) {
                    fluidAmount = 0;
                    fluidType = Fluids.EMPTY;
                }
                setChanged();
            }).updateSnapshots(transaction);
            return toExtract;
        }
    };

    private final ContainerData data = new ContainerData() {
        @Override public int get(int index) { return index == 0 ? fluidAmount : 0; }
        @Override public void set(int index, int value) { if (index == 0) fluidAmount = value; }
        @Override public int getCount() { return 1; }
    };

    public MassDriverCatcherBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MASS_DRIVER_CATCHER_BLOCK_ENTITY.get(), pos, state);
    }

    public ResourceHandler<FluidResource> getFluidResourceHandler(@Nullable Direction side) { return fluidHandler; }
    public ResourceHandler<ItemResource> getItemResourceHandler(@Nullable Direction side) {
        return new WorldlyContainerWrapper(this, side != null ? side : Direction.UP);
    }
    public ContainerData getContainerData() { return data; }
    public long getLastCatchGameTime() { return lastCatchGameTime; }

    public void receiveBallisticPod(ItemStack podStack) {
        if (level != null) {
            this.lastCatchGameTime = level.getGameTime();
        }
        if (podStack.getItem() instanceof TitaniumCargoPodItem) {
            CargoPodData data = TitaniumCargoPodItem.getPodData(podStack);
            for (ItemStack s : data.items()) {
                if (!s.isEmpty()) insertItemIntoBuffer(s.copy());
            }
            if (!data.fluid().isEmpty() && (fluidType == Fluids.EMPTY || fluidType == data.fluid().getFluid())) {
                fluidType = data.fluid().getFluid();
                fluidAmount = Math.min(MAX_FLUID, fluidAmount + data.fluid().getAmount());
            }
            ItemStack emptyPod = podStack.copy();
            TitaniumCargoPodItem.setPodData(emptyPod, CargoPodData.EMPTY);
            if (items.get(0).isEmpty()) {
                items.set(0, emptyPod);
            } else {
                insertItemIntoBuffer(emptyPod);
            }
        } else if (!podStack.isEmpty()) {
            insertItemIntoBuffer(podStack.copy());
        }
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private void insertItemIntoBuffer(ItemStack stack) {
        for (int i = 1; i < TOTAL_SLOTS && !stack.isEmpty(); i++) {
            ItemStack cur = items.get(i);
            if (!cur.isEmpty() && ItemStack.isSameItemSameComponents(cur, stack)) {
                int add = Math.min(stack.getCount(), cur.getMaxStackSize() - cur.getCount());
                if (add > 0) {
                    cur.grow(add);
                    stack.shrink(add);
                }
            }
        }
        for (int i = 1; i < TOTAL_SLOTS && !stack.isEmpty(); i++) {
            if (items.get(i).isEmpty()) {
                items.set(i, stack.copy());
                stack.setCount(0);
            }
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MassDriverCatcherBlockEntity be) {
        if (!(level instanceof ServerLevel serverLevel) || serverLevel.getGameTime() % 10 != 0) return;

        // Auto-eject items and fluids to adjacent blocks
        for (Direction dir : Direction.values()) {
            BlockPos adj = pos.relative(dir);
            ResourceHandler<ItemResource> itemTarget = serverLevel.getCapability(Capabilities.Item.BLOCK, adj, dir.getOpposite());
            if (itemTarget != null) {
                for (int i = 1; i < TOTAL_SLOTS; i++) {
                    ItemStack s = be.items.get(i);
                    if (s.isEmpty()) continue;
                    try (Transaction tx = Transaction.openRoot()) {
                        int moved = itemTarget.insert(ItemResource.of(s), s.getCount(), tx);
                        if (moved > 0) {
                            tx.commit();
                            s.shrink(moved);
                            if (s.isEmpty()) be.items.set(i, ItemStack.EMPTY);
                            be.setChanged();
                        }
                    }
                }
            }
            if (be.fluidType != Fluids.EMPTY && be.fluidAmount > 0) {
                ResourceHandler<FluidResource> fluidTarget = serverLevel.getCapability(Capabilities.Fluid.BLOCK, adj, dir.getOpposite());
                if (fluidTarget != null) {
                    try (Transaction tx = Transaction.openRoot()) {
                        int moved = fluidTarget.insert(FluidResource.of(be.fluidType), Math.min(2000, be.fluidAmount), tx);
                        if (moved > 0) {
                            tx.commit();
                            be.fluidAmount -= moved;
                            if (be.fluidAmount <= 0) {
                                be.fluidAmount = 0;
                                be.fluidType = Fluids.EMPTY;
                            }
                            be.setChanged();
                        }
                    }
                }
            }
        }
    }

    @Override public int[] getSlotsForFace(Direction side) { return ALL_SLOTS; }
    @Override public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction dir) { return false; }
    @Override public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction dir) { return true; }
    @Override public int getContainerSize() { return TOTAL_SLOTS; }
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

    @Override public Component getDisplayName() { return Component.translatable("block.aioterminalmod.mass_driver_catcher"); }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new MassDriverCatcherMenu(containerId, playerInventory, this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putLong("LastCatch", lastCatchGameTime);
        if (fluidType != Fluids.EMPTY && fluidAmount > 0) {
            output.store("Fluid", FluidStack.OPTIONAL_CODEC, new FluidStack(fluidType, fluidAmount));
        }
        ContainerHelper.saveAllItems(output, items);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.lastCatchGameTime = input.getLongOr("LastCatch", 0L);
        input.read("Fluid", FluidStack.OPTIONAL_CODEC).ifPresent(fs -> {
            this.fluidType = fs.getFluid();
            this.fluidAmount = fs.getAmount();
        });
        ContainerHelper.loadAllItems(input, items);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putLong("LastCatch", lastCatchGameTime);
        return tag;
    }

    @Override
    public void handleUpdateTag(ValueInput input) {
        super.handleUpdateTag(input);
        this.lastCatchGameTime = input.getLongOr("LastCatch", 0L);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
