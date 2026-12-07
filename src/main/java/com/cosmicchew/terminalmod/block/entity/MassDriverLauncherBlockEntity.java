package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.entity.CargoPodEntity;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModEntities;
import com.cosmicchew.terminalmod.item.CargoPodData;
import com.cosmicchew.terminalmod.item.TitaniumCargoPodItem;
import com.cosmicchew.terminalmod.menu.MassDriverLauncherMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Electromagnetic Mass Driver Launcher Dish:
 * - Slot 0: Titanium Cargo Pod
 * - Slots 1..27: 27-stack staging buffer packed into the pod on launch
 * - Internal 16,000 mB fluid buffer packed into the pod on launch
 * - Internal 1,000,000 FE capacitor buffer
 * - Auto-Launch modes: 0 = Manual, 1 = When Full, 2 = Redstone Pulse
 */
public class MassDriverLauncherBlockEntity extends BlockEntity implements MenuProvider, WorldlyContainer {
    public static final int MAX_ENERGY = 1_000_000;
    public static final int MAX_FLUID = CargoPodData.MAX_FLUID_AMOUNT;
    public static final int TOTAL_SLOTS = 28; // 0 = Pod, 1..27 = Staging Cargo
    public static final int MODE_MANUAL = 0;
    public static final int MODE_AUTO_FULL = 1;
    public static final int MODE_REDSTONE = 2;

    private static final int[] ALL_SLOTS;
    static {
        ALL_SLOTS = new int[TOTAL_SLOTS];
        for (int i = 0; i < TOTAL_SLOTS; i++) ALL_SLOTS[i] = i;
    }

    private final NonNullList<ItemStack> items = NonNullList.withSize(TOTAL_SLOTS, ItemStack.EMPTY);
    private int storedEnergy = 0;
    private Fluid fluidType = Fluids.EMPTY;
    private int fluidAmount = 0;
    private int autoLaunchMode = MODE_MANUAL;
    private boolean lastRedstone = false;
    @Nullable
    private BlockPos linkedCatcherPos = null;

    private final EnergyHandler energyHandler = new EnergyHandler() {
        @Override public long getAmountAsLong() { return storedEnergy; }
        @Override public long getCapacityAsLong() { return MAX_ENERGY; }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            if (amount <= 0 || storedEnergy >= MAX_ENERGY) return 0;
            int toInsert = Math.min(amount, Math.min(25_000, MAX_ENERGY - storedEnergy));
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
            return (fluidType == Fluids.EMPTY || fluidAmount <= 0) ? FluidResource.EMPTY : FluidResource.of(fluidType);
        }
        @Override public long getAmountAsLong(int index) { return fluidAmount; }
        @Override public long getCapacityAsLong(int index, FluidResource resource) { return MAX_FLUID; }
        @Override public boolean isValid(int index, FluidResource resource) { return !resource.isEmpty(); }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (resource.isEmpty() || amount <= 0) return 0;
            if (fluidType != Fluids.EMPTY && fluidAmount > 0 && !resource.is(fluidType)) return 0;
            int toInsert = Math.min(amount, MAX_FLUID - fluidAmount);
            if (toInsert <= 0) return 0;
            new RootCommitJournal(() -> {
                fluidType = resource.getFluid();
                fluidAmount += toInsert;
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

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
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> storedEnergy;
                case 1 -> fluidAmount;
                case 2 -> autoLaunchMode;
                case 3 -> linkedCatcherPos != null ? 1 : 0;
                case 4 -> linkedCatcherPos != null ? linkedCatcherPos.getX() : 0;
                case 5 -> linkedCatcherPos != null ? linkedCatcherPos.getY() : 0;
                case 6 -> linkedCatcherPos != null ? linkedCatcherPos.getZ() : 0;
                case 7 -> getLaunchEnergyCost();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> storedEnergy = value;
                case 1 -> fluidAmount = value;
                case 2 -> autoLaunchMode = value;
            }
        }

        @Override public int getCount() { return 8; }
    };

    public MassDriverLauncherBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MASS_DRIVER_LAUNCHER_BLOCK_ENTITY.get(), pos, state);
    }

    public EnergyHandler getEnergyHandler(@Nullable Direction side) { return energyHandler; }
    public ResourceHandler<FluidResource> getFluidResourceHandler(@Nullable Direction side) { return fluidHandler; }
    public ResourceHandler<ItemResource> getItemResourceHandler(@Nullable Direction side) {
        return new WorldlyContainerWrapper(this, side != null ? side : Direction.UP);
    }
    public ContainerData getContainerData() { return data; }
    @Nullable public BlockPos getLinkedCatcherPos() { return linkedCatcherPos; }

    public void setLinkedCatcherPos(@Nullable BlockPos pos) {
        this.linkedCatcherPos = pos != null ? pos.immutable() : null;
        syncState();
    }

    public void cycleAutoLaunchMode() {
        this.autoLaunchMode = (this.autoLaunchMode + 1) % 3;
        syncState();
    }

    public int getLaunchEnergyCost() {
        if (linkedCatcherPos == null) return 0;
        double dist = Math.sqrt(worldPosition.distSqr(linkedCatcherPos));
        return Math.max(5_000, Math.min(MAX_ENERGY, (int) Math.round(dist * 250.0)));
    }

    public void onRedstoneSignal(boolean powered) {
        if (powered && !lastRedstone && autoLaunchMode == MODE_REDSTONE) {
            launchPod();
        }
        lastRedstone = powered;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MassDriverLauncherBlockEntity be) {
        if (level.isClientSide() || be.autoLaunchMode != MODE_AUTO_FULL) return;
        if (level.getGameTime() % 10 != 0) return;

        ItemStack pod = be.items.get(0);
        if (!(pod.getItem() instanceof TitaniumCargoPodItem)) return;
        boolean stagingFull = true;
        for (int i = 1; i < TOTAL_SLOTS; i++) {
            if (be.items.get(i).isEmpty()) {
                stagingFull = false;
                break;
            }
        }
        if (stagingFull || be.fluidAmount >= MAX_FLUID || TitaniumCargoPodItem.getPodData(pod).isFull()) {
            be.launchPod();
        }
    }

    public boolean launchPod() {
        if (!(level instanceof ServerLevel serverLevel) || linkedCatcherPos == null) return false;
        ItemStack pod = items.get(0);
        if (!(pod.getItem() instanceof TitaniumCargoPodItem)) return false;

        int cost = getLaunchEnergyCost();
        if (storedEnergy < cost) return false;

        // Pack staging items + fluid into the Cargo Pod
        CargoPodData existing = TitaniumCargoPodItem.getPodData(pod);
        List<ItemStack> packedItems = new ArrayList<>(existing.items());
        for (int i = 1; i < TOTAL_SLOTS; i++) {
            ItemStack s = items.get(i);
            if (!s.isEmpty() && packedItems.size() < CargoPodData.MAX_ITEM_SLOTS) {
                packedItems.add(s.copy());
                items.set(i, ItemStack.EMPTY);
            }
        }
        FluidStack packedFluid = existing.fluid();
        if (packedFluid.isEmpty() && fluidType != Fluids.EMPTY && fluidAmount > 0) {
            packedFluid = new FluidStack(fluidType, Math.min(CargoPodData.MAX_FLUID_AMOUNT, fluidAmount));
            fluidAmount -= packedFluid.getAmount();
            if (fluidAmount <= 0) {
                fluidAmount = 0;
                fluidType = Fluids.EMPTY;
            }
        }

        ItemStack launchedPod = pod.copy();
        TitaniumCargoPodItem.setPodData(launchedPod, new CargoPodData(packedItems, packedFluid));
        items.set(0, ItemStack.EMPTY);
        storedEnergy -= cost;

        CargoPodEntity entity = new CargoPodEntity(ModEntities.CARGO_POD.get(), serverLevel);
        entity.configureBallistics(worldPosition, linkedCatcherPos, launchedPod);
        serverLevel.addFreshEntity(entity);

        serverLevel.sendParticles(ParticleTypes.SONIC_BOOM, worldPosition.getX() + 0.5, worldPosition.getY() + 1.5, worldPosition.getZ() + 0.5, 1, 0, 0, 0, 0);
        serverLevel.sendParticles(ParticleTypes.EXPLOSION, worldPosition.getX() + 0.5, worldPosition.getY() + 1.4, worldPosition.getZ() + 0.5, 3, 0.25, 0.25, 0.25, 0.05);
        serverLevel.playSound(null, worldPosition, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.BLOCKS, 1.0F, 1.35F);

        syncState();
        return true;
    }

    private void syncState() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override public int[] getSlotsForFace(Direction side) { return ALL_SLOTS; }
    @Override public boolean canPlaceItemThroughFace(int index, ItemStack stack, @Nullable Direction dir) {
        if (index == 0) return stack.getItem() instanceof TitaniumCargoPodItem;
        return !(stack.getItem() instanceof TitaniumCargoPodItem);
    }
    @Override public boolean canTakeItemThroughFace(int index, ItemStack stack, Direction dir) { return false; }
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

    @Override public Component getDisplayName() { return Component.translatable("block.aioterminalmod.mass_driver_launcher"); }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new MassDriverLauncherMenu(containerId, playerInventory, this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", storedEnergy);
        output.putInt("FluidAmount", fluidAmount);
        output.putInt("AutoMode", autoLaunchMode);
        if (linkedCatcherPos != null) output.putLong("CatcherPos", linkedCatcherPos.asLong());
        if (fluidType != Fluids.EMPTY && fluidAmount > 0) {
            output.store("Fluid", FluidStack.OPTIONAL_CODEC, new FluidStack(fluidType, fluidAmount));
        }
        ContainerHelper.saveAllItems(output, items);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedEnergy = input.getIntOr("StoredEnergy", 0);
        this.autoLaunchMode = input.getIntOr("AutoMode", MODE_MANUAL);
        long cp = input.getLongOr("CatcherPos", Long.MIN_VALUE);
        this.linkedCatcherPos = cp != Long.MIN_VALUE ? BlockPos.of(cp) : null;
        input.read("Fluid", FluidStack.OPTIONAL_CODEC).ifPresent(fs -> {
            this.fluidType = fs.getFluid();
            this.fluidAmount = fs.getAmount();
        });
        ContainerHelper.loadAllItems(input, items);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        if (linkedCatcherPos != null) tag.putLong("CatcherPos", linkedCatcherPos.asLong());
        return tag;
    }

    @Override
    public void handleUpdateTag(ValueInput input) {
        super.handleUpdateTag(input);
        long cp = input.getLongOr("CatcherPos", Long.MIN_VALUE);
        this.linkedCatcherPos = cp != Long.MIN_VALUE ? BlockPos.of(cp) : null;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
