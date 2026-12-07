package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.block.MachineType;
import com.cosmicchew.terminalmod.block.TieredMachineBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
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
 * Shared base BlockEntity for all 7 Phase 2 tiered processing machine families.
 * Handles tiered FE storage, multi-tank fluid I/O, sided item I/O, bucket clicks,
 * ContainerData sync (energy, progress, and live fluid tanks), and persistence.
 */
public abstract class AbstractTieredMachineBlockEntity extends BlockEntity implements MenuProvider, WorldlyContainer {
    public static final int DEFAULT_TANK_CAPACITY = 8_000;
    public static final int BASE_DATA_COUNT = 8;

    protected final MachineType machineType;
    protected final MachineTier tier;
    protected final int inputSlotCount;
    protected final int totalSlotCount;
    protected final int inputTankCount;
    protected final int totalTankCount;
    protected final int tankCapacity;

    protected final NonNullList<ItemStack> items;
    protected final FluidStack[] fluidTanks;
    private final int[] allSlots;

    protected int storedEnergy = 0;
    protected int progress = 0;
    protected int maxProgress = 100;
    protected int activeFePerTick = 0;
    protected boolean isProcessing = false;

    protected final ContainerData dataAccess;

    private final EnergyHandler energyHandler = new EnergyHandler() {
        @Override
        public long getAmountAsLong() {
            return storedEnergy;
        }

        @Override
        public long getCapacityAsLong() {
            return tier.getMaxEnergy();
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            int max = tier.getMaxEnergy();
            if (amount <= 0 || storedEnergy >= max) return 0;
            int space = max - storedEnergy;
            int toInsert = Math.min(amount, Math.min(space, tier.getMaxReceive()));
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

    private final ResourceHandler<FluidResource> fluidHandler = new ResourceHandler<>() {
        @Override
        public int size() {
            return totalTankCount;
        }

        @Override
        public FluidResource getResource(int index) {
            if (index < 0 || index >= totalTankCount) return FluidResource.EMPTY;
            FluidStack tank = fluidTanks[index];
            return tank.isEmpty() ? FluidResource.EMPTY : FluidResource.of(tank);
        }

        @Override
        public long getAmountAsLong(int index) {
            if (index < 0 || index >= totalTankCount) return 0;
            return fluidTanks[index].getAmount();
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            if (index < 0 || index >= totalTankCount) return 0;
            return getTankCapacity(index);
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            if (index < 0 || index >= inputTankCount || resource.isEmpty()) return false;
            FluidStack current = fluidTanks[index];
            if (!current.isEmpty()) {
                return FluidStack.isSameFluidSameComponents(current, resource.toStack(1));
            }
            // Prevent duplicate fluids across separate input tanks so pipes split fluids cleanly
            for (int i = 0; i < inputTankCount; i++) {
                if (i != index && !fluidTanks[i].isEmpty()
                        && FluidStack.isSameFluidSameComponents(fluidTanks[i], resource.toStack(1))) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (index < 0 || index >= inputTankCount || resource.isEmpty() || amount <= 0) return 0;
            if (!isValid(index, resource)) return 0;
            FluidStack current = fluidTanks[index];
            int space = getTankCapacity(index) - current.getAmount();
            int toInsert = Math.min(amount, space);
            if (toInsert <= 0) return 0;
            FluidStack toAdd = resource.toStack(toInsert);
            new RootCommitJournal(() -> {
                if (fluidTanks[index].isEmpty()) {
                    fluidTanks[index] = toAdd.copy();
                } else {
                    fluidTanks[index].grow(toInsert);
                }
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (index < inputTankCount || index >= totalTankCount || resource.isEmpty() || amount <= 0) return 0;
            FluidStack current = fluidTanks[index];
            if (current.isEmpty() || !FluidStack.isSameFluidSameComponents(current, resource.toStack(1))) return 0;
            int toExtract = Math.min(amount, current.getAmount());
            if (toExtract <= 0) return 0;
            new RootCommitJournal(() -> {
                fluidTanks[index].shrink(toExtract);
                if (fluidTanks[index].isEmpty()) {
                    fluidTanks[index] = FluidStack.EMPTY;
                }
                setChanged();
            }).updateSnapshots(transaction);
            return toExtract;
        }
    };

    protected AbstractTieredMachineBlockEntity(
            BlockEntityType<?> type,
            BlockPos pos,
            BlockState state,
            MachineType machineType,
            int inputSlotCount,
            int totalSlotCount,
            int inputTankCount,
            int totalTankCount
    ) {
        super(type, pos, state);
        this.machineType = machineType;
        this.tier = (state.getBlock() instanceof TieredMachineBlock tmb) ? tmb.getTier() : MachineTier.BASIC;
        this.inputSlotCount = inputSlotCount;
        this.totalSlotCount = totalSlotCount;
        this.inputTankCount = inputTankCount;
        this.totalTankCount = totalTankCount;
        this.tankCapacity = DEFAULT_TANK_CAPACITY;

        this.items = NonNullList.withSize(totalSlotCount, ItemStack.EMPTY);
        this.fluidTanks = new FluidStack[totalTankCount];
        for (int i = 0; i < totalTankCount; i++) {
            this.fluidTanks[i] = FluidStack.EMPTY;
        }
        this.allSlots = new int[totalSlotCount];
        for (int i = 0; i < totalSlotCount; i++) {
            this.allSlots[i] = i;
        }

        this.dataAccess = createContainerData();
    }

    private ContainerData createContainerData() {
        final int totalFields = BASE_DATA_COUNT + totalTankCount * 2;
        return new ContainerData() {
            @Override
            public int get(int index) {
                int maxE = tier.getMaxEnergy();
                if (index < BASE_DATA_COUNT) {
                    return switch (index) {
                        case 0 -> storedEnergy & 0xFFFF;
                        case 1 -> (storedEnergy >>> 16) & 0xFFFF;
                        case 2 -> maxE & 0xFFFF;
                        case 3 -> (maxE >>> 16) & 0xFFFF;
                        case 4 -> progress;
                        case 5 -> maxProgress;
                        case 6 -> activeFePerTick;
                        case 7 -> tier.getTierIndex();
                        default -> 0;
                    };
                }
                int tankOffset = index - BASE_DATA_COUNT;
                int tankIdx = tankOffset / 2;
                if (tankIdx >= 0 && tankIdx < totalTankCount) {
                    FluidStack fs = fluidTanks[tankIdx];
                    if (tankOffset % 2 == 0) {
                        return fs.isEmpty() ? 0 : BuiltInRegistries.FLUID.getId(fs.getFluid());
                    } else {
                        return fs.isEmpty() ? 0 : fs.getAmount();
                    }
                }
                return 0;
            }

            @Override
            public void set(int index, int value) {
                int unsigned = value & 0xFFFF;
                switch (index) {
                    case 0 -> storedEnergy = (storedEnergy & ~0xFFFF) | unsigned;
                    case 1 -> storedEnergy = (storedEnergy & 0xFFFF) | (unsigned << 16);
                    case 4 -> progress = value;
                    case 5 -> maxProgress = value;
                    case 6 -> activeFePerTick = value;
                    default -> {
                    }
                }
            }

            @Override
            public int getCount() {
                return totalFields;
            }
        };
    }

    public MachineType getMachineType() { return machineType; }
    public MachineTier getTier() { return tier; }
    public int getStoredEnergy() { return storedEnergy; }
    public int getMaxEnergy() { return tier.getMaxEnergy(); }
    public int getProgress() { return progress; }
    public int getMaxProgress() { return maxProgress; }
    public int getActiveFePerTick() { return activeFePerTick; }
    public boolean isProcessing() { return isProcessing; }
    public int getTankCount() { return totalTankCount; }
    public int getInputTankCount() { return inputTankCount; }
    public int getTankCapacity() { return tankCapacity; }
    public int getTankCapacity(int index) { return tankCapacity; }

    public FluidStack getFluidTank(int index) {
        return (index >= 0 && index < totalTankCount) ? fluidTanks[index] : FluidStack.EMPTY;
    }

    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        return this.energyHandler;
    }

    public ResourceHandler<FluidResource> getFluidResourceHandler(@Nullable Direction side) {
        return totalTankCount > 0 ? this.fluidHandler : null;
    }

    public ResourceHandler<ItemResource> getItemResourceHandler(@Nullable Direction side) {
        return new WorldlyContainerWrapper(this, side != null ? side : Direction.UP);
    }

    public static boolean isBucketCandidate(ItemStack stack) {
        return !stack.isEmpty() && (stack.getItem() instanceof BucketItem);
    }

    /**
     * Allows players to fill input tanks or drain output tanks by right-clicking the machine with buckets.
     */
    public boolean tryHandleBucketInteraction(Player player, InteractionHand hand, ItemStack stack) {
        if (totalTankCount == 0 || !(stack.getItem() instanceof BucketItem bucket)) {
            return false;
        }
        Fluid bucketFluid = bucket.content;
        if (bucketFluid != Fluids.EMPTY) {
            // Fill input tank with 1,000 mB
            FluidStack toInsert = new FluidStack(bucketFluid, 1000);
            int targetTank = findInputTankFor(toInsert);
            if (targetTank >= 0) {
                if (fluidTanks[targetTank].isEmpty()) {
                    fluidTanks[targetTank] = toInsert;
                } else {
                    fluidTanks[targetTank].grow(1000);
                }
                if (!player.getAbilities().instabuild) {
                    player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                }
                if (level != null) {
                    level.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
                }
                setChanged();
                return true;
            }
            return false;
        } else {
            // Empty bucket: drain 1,000 mB from output tanks first (or input tank if sneaking)
            int start = player.isShiftKeyDown() ? 0 : inputTankCount;
            for (int i = start; i < totalTankCount; i++) {
                FluidStack tank = fluidTanks[i];
                if (!tank.isEmpty() && tank.getAmount() >= 1000) {
                    Item filledBucket = tank.getFluid().getBucket();
                    if (filledBucket != Items.AIR) {
                        tank.shrink(1000);
                        if (tank.isEmpty()) fluidTanks[i] = FluidStack.EMPTY;
                        if (!player.getAbilities().instabuild) {
                            stack.shrink(1);
                            ItemStack filledStack = new ItemStack(filledBucket);
                            if (stack.isEmpty()) {
                                player.setItemInHand(hand, filledStack);
                            } else if (!player.getInventory().add(filledStack)) {
                                player.drop(filledStack, false);
                            }
                        }
                        if (level != null) {
                            level.playSound(null, worldPosition, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
                        }
                        setChanged();
                        return true;
                    }
                }
            }
            return false;
        }
    }

    private int findInputTankFor(FluidStack stack) {
        // First try a tank already containing the same fluid
        for (int i = 0; i < inputTankCount; i++) {
            if (!fluidTanks[i].isEmpty()
                    && FluidStack.isSameFluidSameComponents(fluidTanks[i], stack)
                    && fluidTanks[i].getAmount() + stack.getAmount() <= getTankCapacity(i)) {
                return i;
            }
        }
        // If same fluid exists in another input tank (full), don't duplicate
        for (int i = 0; i < inputTankCount; i++) {
            if (!fluidTanks[i].isEmpty() && FluidStack.isSameFluidSameComponents(fluidTanks[i], stack)) {
                return -1;
            }
        }
        // Otherwise pick first empty input tank
        for (int i = 0; i < inputTankCount; i++) {
            if (fluidTanks[i].isEmpty() && stack.getAmount() <= getTankCapacity(i)) {
                return i;
            }
        }
        return -1;
    }

    public void openMenu(Player player) {
        if (player instanceof ServerPlayer sp) {
            sp.openMenu(this, buffer -> {
                CompoundTag tag = new CompoundTag();
                tag.putLong("BlockPos", getBlockPos().asLong());
                tag.putInt("TierIndex", this.tier.getTierIndex());
                buffer.writeNbt(tag);
            });
        }
    }

    public final void tick(Level level, BlockPos pos, BlockState state) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        boolean wasLit = state.getValue(TieredMachineBlock.LIT);
        boolean changed = tickMachine(serverLevel, pos, state);
        if (wasLit != this.isProcessing) {
            level.setBlock(pos, state.setValue(TieredMachineBlock.LIT, this.isProcessing), 3);
            changed = true;
        }
        if (changed) {
            setChanged();
        }
    }

    /**
     * Subclasses run recipe lookup, energy consumption, progress advancement, and output crafting here.
     * Must update {@link #isProcessing}, {@link #progress}, {@link #maxProgress}, and {@link #activeFePerTick}.
     */
    protected abstract boolean tickMachine(ServerLevel level, BlockPos pos, BlockState state);

    protected List<ItemStack> getInputItemView() {
        List<ItemStack> list = new ArrayList<>(inputSlotCount);
        for (int i = 0; i < inputSlotCount; i++) {
            list.add(items.get(i));
        }
        return list;
    }

    protected List<FluidStack> getInputFluidView() {
        List<FluidStack> list = new ArrayList<>(inputTankCount);
        for (int i = 0; i < inputTankCount; i++) {
            list.add(fluidTanks[i]);
        }
        return list;
    }

    protected boolean canInsertSingleItem(int slot, ItemStack toInsert) {
        if (toInsert.isEmpty()) return true;
        ItemStack existing = items.get(slot);
        int maxStack = Math.min(toInsert.getMaxStackSize(), getMaxStackSize());
        if (existing.isEmpty()) return toInsert.getCount() <= maxStack;
        if (!ItemStack.isSameItemSameComponents(existing, toInsert)) return false;
        return existing.getCount() + toInsert.getCount() <= maxStack;
    }

    protected void insertSingleItem(int slot, ItemStack toInsert) {
        if (toInsert.isEmpty()) return;
        ItemStack existing = items.get(slot);
        if (existing.isEmpty()) {
            items.set(slot, toInsert.copy());
        } else {
            existing.grow(toInsert.getCount());
        }
    }

    protected boolean canInsertItemsIntoOutputSlots(List<ItemStack> toInsert, int startSlot, int endSlotExclusive) {
        int slotCount = endSlotExclusive - startSlot;
        ItemStack[] sim = new ItemStack[slotCount];
        for (int i = 0; i < slotCount; i++) {
            sim[i] = items.get(startSlot + i).copy();
        }
        for (ItemStack stack : toInsert) {
            if (stack.isEmpty()) continue;
            int remaining = stack.getCount();
            int maxStack = Math.min(stack.getMaxStackSize(), getMaxStackSize());
            for (int i = 0; i < slotCount && remaining > 0; i++) {
                if (!sim[i].isEmpty() && ItemStack.isSameItemSameComponents(sim[i], stack)) {
                    int add = Math.min(remaining, maxStack - sim[i].getCount());
                    if (add > 0) {
                        sim[i].grow(add);
                        remaining -= add;
                    }
                }
            }
            for (int i = 0; i < slotCount && remaining > 0; i++) {
                if (sim[i].isEmpty()) {
                    int add = Math.min(remaining, maxStack);
                    sim[i] = stack.copyWithCount(add);
                    remaining -= add;
                }
            }
            if (remaining > 0) return false;
        }
        return true;
    }

    protected void insertItemsIntoOutputSlots(List<ItemStack> toInsert, int startSlot, int endSlotExclusive) {
        for (ItemStack stack : toInsert) {
            if (stack.isEmpty()) continue;
            int remaining = stack.getCount();
            int maxStack = Math.min(stack.getMaxStackSize(), getMaxStackSize());
            for (int s = startSlot; s < endSlotExclusive && remaining > 0; s++) {
                ItemStack existing = items.get(s);
                if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, stack)) {
                    int add = Math.min(remaining, maxStack - existing.getCount());
                    if (add > 0) {
                        existing.grow(add);
                        remaining -= add;
                    }
                }
            }
            for (int s = startSlot; s < endSlotExclusive && remaining > 0; s++) {
                if (items.get(s).isEmpty()) {
                    int add = Math.min(remaining, maxStack);
                    items.set(s, stack.copyWithCount(add));
                    remaining -= add;
                }
            }
        }
    }

    protected boolean canInsertOutputFluids(List<FluidStack> toInsert) {
        int outCount = totalTankCount - inputTankCount;
        if (toInsert.isEmpty()) return true;
        if (outCount <= 0) return false;
        FluidStack[] sim = new FluidStack[outCount];
        for (int i = 0; i < outCount; i++) {
            sim[i] = fluidTanks[inputTankCount + i].copy();
        }
        for (FluidStack fs : toInsert) {
            if (fs.isEmpty()) continue;
            boolean placed = false;
            for (int i = 0; i < outCount; i++) {
                if (!sim[i].isEmpty()
                        && FluidStack.isSameFluidSameComponents(sim[i], fs)
                        && sim[i].getAmount() + fs.getAmount() <= getTankCapacity(inputTankCount + i)) {
                    sim[i].grow(fs.getAmount());
                    placed = true;
                    break;
                }
            }
            if (!placed) {
                for (int i = 0; i < outCount; i++) {
                    if (sim[i].isEmpty() && fs.getAmount() <= getTankCapacity(inputTankCount + i)) {
                        sim[i] = fs.copy();
                        placed = true;
                        break;
                    }
                }
            }
            if (!placed) return false;
        }
        return true;
    }

    protected void insertOutputFluids(List<FluidStack> toInsert) {
        for (FluidStack fs : toInsert) {
            if (fs.isEmpty()) continue;
            boolean placed = false;
            for (int i = inputTankCount; i < totalTankCount; i++) {
                if (!fluidTanks[i].isEmpty()
                        && FluidStack.isSameFluidSameComponents(fluidTanks[i], fs)
                        && fluidTanks[i].getAmount() + fs.getAmount() <= getTankCapacity(i)) {
                    fluidTanks[i].grow(fs.getAmount());
                    placed = true;
                    break;
                }
            }
            if (!placed) {
                for (int i = inputTankCount; i < totalTankCount; i++) {
                    if (fluidTanks[i].isEmpty() && fs.getAmount() <= getTankCapacity(i)) {
                        fluidTanks[i] = fs.copy();
                        break;
                    }
                }
            }
        }
    }

    protected void resetProcessingState() {
        this.progress = 0;
        this.activeFePerTick = 0;
        this.isProcessing = false;
    }

    // ==================== WorldlyContainer ====================
    @Override
    public int[] getSlotsForFace(Direction side) {
        return allSlots;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return slot >= 0 && slot < inputSlotCount && !stack.isEmpty();
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot >= inputSlotCount && slot < totalSlotCount;
    }

    @Override
    public int getContainerSize() {
        return totalSlotCount;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack res = ContainerHelper.removeItem(items, slot, amount);
        if (!res.isEmpty()) setChanged();
        return res;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize(stack)) {
            stack.setCount(getMaxStackSize(stack));
        }
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        items.clear();
        setChanged();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.aioterminalmod." + machineType.getBlockId(tier));
    }

    // ==================== Persistence ====================
    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", storedEnergy);
        output.putInt("Progress", progress);
        output.putInt("MaxProgress", maxProgress);
        ContainerHelper.saveAllItems(output.child("Items"), items);
        if (totalTankCount > 0) {
            ValueOutput tanksOut = output.child("FluidTanks");
            for (int i = 0; i < totalTankCount; i++) {
                FluidStack fs = fluidTanks[i];
                if (!fs.isEmpty()) {
                    Identifier fluidKey = BuiltInRegistries.FLUID.getKey(fs.getFluid());
                    tanksOut.putString("Fluid" + i, fluidKey.toString());
                    tanksOut.putInt("Amount" + i, fs.getAmount());
                } else {
                    tanksOut.putString("Fluid" + i, "");
                    tanksOut.putInt("Amount" + i, 0);
                }
            }
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedEnergy = Math.max(0, Math.min(tier.getMaxEnergy(), input.getIntOr("StoredEnergy", 0)));
        this.progress = Math.max(0, input.getIntOr("Progress", 0));
        this.maxProgress = Math.max(1, input.getIntOr("MaxProgress", 100));
        ContainerHelper.loadAllItems(input.childOrEmpty("Items"), items);
        if (totalTankCount > 0) {
            ValueInput tanksIn = input.childOrEmpty("FluidTanks");
            for (int i = 0; i < totalTankCount; i++) {
                String fluidStr = tanksIn.getStringOr("Fluid" + i, "");
                int amount = Math.max(0, Math.min(getTankCapacity(i), tanksIn.getIntOr("Amount" + i, 0)));
                if (!fluidStr.isEmpty() && amount > 0) {
                    Identifier key = Identifier.tryParse(fluidStr);
                    Fluid f = key != null ? BuiltInRegistries.FLUID.getValue(key) : Fluids.EMPTY;
                    this.fluidTanks[i] = (f != null && f != Fluids.EMPTY) ? new FluidStack(f, amount) : FluidStack.EMPTY;
                } else {
                    this.fluidTanks[i] = FluidStack.EMPTY;
                }
            }
        }
    }
}
