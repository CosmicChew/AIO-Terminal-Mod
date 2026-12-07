package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.InductionCrusherBlock;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModRecipeTypes;
import com.cosmicchew.terminalmod.item.TerminalItem;
import com.cosmicchew.terminalmod.menu.InductionCrusherMenu;
import com.cosmicchew.terminalmod.recipe.CrushingRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public class InductionCrusherBlockEntity extends BlockEntity implements MenuProvider, WorldlyContainer {
    private static final TagKey<Fluid> WATER_TAG = TagKey.create(Registries.FLUID, Identifier.fromNamespaceAndPath("c", "water"));

    public static final int SLOT_INPUT = 0;
    public static final int SLOT_OUTPUT = 1;
    public static final int SLOT_BUCKET = 2;
    public static final int SLOT_CHARGE = 3;
    public static final int TOTAL_SLOTS = 4;

    public static final int TANK_CAPACITY = 4000;
    public static final int MAX_PRESSURE = 1000;
    public static final int OPERATING_PRESSURE_THRESHOLD = 100;
    public static final int MAX_ENERGY = 100_000;
    public static final int MAX_RECEIVE = 1_000;
    public static final int FE_PER_BOIL_TICK = 40;

    private final NonNullList<ItemStack> items = NonNullList.withSize(TOTAL_SLOTS, ItemStack.EMPTY);

    private int storedEnergy = 0;
    private int storedWater = 0;
    private int storedPressure = 0;
    private int crushProgress = 0;
    private int maxCrushProgress = 100;
    private int boilTimer = 0;
    private boolean isBoiling = false;

    protected final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> storedEnergy & 0xFFFF;
                case 1 -> (storedEnergy >> 16) & 0xFFFF;
                case 2 -> MAX_ENERGY & 0xFFFF;
                case 3 -> (MAX_ENERGY >> 16) & 0xFFFF;
                case 4 -> storedPressure;
                case 5 -> MAX_PRESSURE;
                case 6 -> storedWater;
                case 7 -> TANK_CAPACITY;
                case 8 -> crushProgress;
                case 9 -> maxCrushProgress;
                case 10 -> isBoiling ? 1 : 0;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            int unsignedVal = value & 0xFFFF;
            switch (index) {
                case 0 -> storedEnergy = (storedEnergy & ~0xFFFF) | unsignedVal;
                case 1 -> storedEnergy = (storedEnergy & 0xFFFF) | (unsignedVal << 16);
                case 4 -> storedPressure = value;
                case 6 -> storedWater = value;
                case 8 -> crushProgress = value;
                case 9 -> maxCrushProgress = value;
                case 10 -> isBoiling = (value != 0);
            }
        }

        @Override
        public int getCount() {
            return 11;
        }
    };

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
            int toInsert = Math.min(amount, Math.min(space, MAX_RECEIVE));
            if (toInsert <= 0) return 0;

            new RootCommitJournal(() -> {
                storedEnergy += toInsert;
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            return 0; // Induction Crusher consumes energy
        }
    };

    private final IEnergyStorage energyStorage = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            if (maxReceive <= 0 || storedEnergy >= MAX_ENERGY) return 0;
            int space = MAX_ENERGY - storedEnergy;
            int toInsert = Math.min(maxReceive, Math.min(space, MAX_RECEIVE));
            if (!simulate && toInsert > 0) {
                storedEnergy += toInsert;
                setChanged();
            }
            return toInsert;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return storedEnergy;
        }

        @Override
        public int getMaxEnergyStored() {
            return MAX_ENERGY;
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    };

    private final ResourceHandler<FluidResource> fluidHandler = new ResourceHandler<>() {
        @Override
        public int size() {
            return 1;
        }

        @Override
        public FluidResource getResource(int index) {
            return storedWater > 0 ? FluidResource.of(Fluids.WATER) : FluidResource.EMPTY;
        }

        @Override
        public long getAmountAsLong(int index) {
            return storedWater;
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            return TANK_CAPACITY;
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return resource.getFluid().defaultFluidState().is(WATER_TAG);
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (resource.isEmpty() || amount <= 0 || !resource.getFluid().defaultFluidState().is(WATER_TAG)) return 0;
            long space = TANK_CAPACITY - storedWater;
            int toInsert = (int) Math.min(amount, space);
            if (toInsert <= 0) return 0;

            new RootCommitJournal(() -> {
                storedWater += toInsert;
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return 0; // Water is consumed for steam/pressure
        }
    };

    public InductionCrusherBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.INDUCTION_CRUSHER_BLOCK_ENTITY.get(), pos, state);
    }

    public void openMenu(Player player) {
        if (player instanceof ServerPlayer sp) {
            sp.openMenu(this, buffer -> {
                CompoundTag tag = new CompoundTag();
                tag.putLong("BlockPos", getBlockPos().asLong());
                buffer.writeNbt(tag);
            });
        }
    }

    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        return this.energyHandler;
    }

    public IEnergyStorage getEnergyStorage(@Nullable Direction side) {
        return this.energyStorage;
    }

    public ResourceHandler<FluidResource> getFluidResourceHandler(@Nullable Direction side) {
        return this.fluidHandler;
    }

    public ResourceHandler<ItemResource> getItemResourceHandler(@Nullable Direction side) {
        return new WorldlyContainerWrapper(this, side != null ? side : Direction.UP);
    }

    public void tick(Level level, BlockPos pos, BlockState state) {
        boolean changed = false;
        boolean wasLit = state.getValue(InductionCrusherBlock.LIT);

        // 1. Water Bucket Slot Processing
        ItemStack bucketStack = this.items.get(SLOT_BUCKET);
        if (!bucketStack.isEmpty() && bucketStack.is(Items.WATER_BUCKET)) {
            if (this.storedWater <= TANK_CAPACITY - 1000) {
                this.storedWater += 1000;
                this.items.set(SLOT_BUCKET, new ItemStack(Items.BUCKET));
                changed = true;
            }
        }

        // 2. Battery / Energy Item Discharge from SLOT_CHARGE
        if (this.storedEnergy < MAX_ENERGY) {
            ItemStack chargeStack = this.items.get(SLOT_CHARGE);
            if (!chargeStack.isEmpty()) {
                int space = Math.min(MAX_RECEIVE, MAX_ENERGY - this.storedEnergy);
                int extracted = 0;
                if (chargeStack.getItem() instanceof TerminalItem) {
                    int current = TerminalItem.getEnergy(chargeStack);
                    extracted = Math.min(space, current);
                    if (extracted > 0) {
                        TerminalItem.setEnergy(chargeStack, current - extracted);
                    }
                } else {
                    ItemAccess itemAccess = ItemAccess.forStack(chargeStack);
                    EnergyHandler itemEnergy = itemAccess.getCapability(Capabilities.Energy.ITEM);
                    if (itemEnergy != null) {
                        try (Transaction tx = Transaction.open(null)) {
                            extracted = itemEnergy.extract(space, tx);
                            if (extracted > 0) {
                                tx.commit();
                            }
                        }
                    }
                }
                if (extracted > 0) {
                    this.storedEnergy += extracted;
                    changed = true;
                }
            }
        }

        // 3. Electric Boiling & Pressure Generation (40 FE/t, 1 mB water per 4 ticks -> +2 PSI)
        if (this.storedWater > 0 && this.storedPressure < MAX_PRESSURE && this.storedEnergy >= FE_PER_BOIL_TICK) {
            this.storedEnergy -= FE_PER_BOIL_TICK;
            this.boilTimer++;
            this.isBoiling = true;
            if (this.boilTimer >= 4) {
                this.boilTimer = 0;
                this.storedWater--;
                this.storedPressure = Math.min(MAX_PRESSURE, this.storedPressure + 2);
            }
            changed = true;
        } else {
            this.boilTimer = 0;
            this.isBoiling = false;
        }

        // 4. Crushing Processing (2x speed progression)
        ItemStack inputStack = this.items.get(SLOT_INPUT);
        if (!inputStack.isEmpty() && level instanceof ServerLevel serverLevel) {
            Optional<RecipeHolder<CrushingRecipe>> recipeOpt = serverLevel.recipeAccess()
                    .getRecipeFor(ModRecipeTypes.CRUSHING.get(), new SingleRecipeInput(inputStack), serverLevel);

            if (recipeOpt.isPresent()) {
                CrushingRecipe recipe = recipeOpt.get().value();
                ItemStack result = recipe.assemble(new SingleRecipeInput(inputStack));

                if (canInsertOutput(result)) {
                    this.maxCrushProgress = recipe.getProcessingTime();

                    if (this.storedPressure >= OPERATING_PRESSURE_THRESHOLD) {
                        // 2x crushing speed
                        this.crushProgress = Math.min(this.maxCrushProgress, this.crushProgress + 2);

                        if (this.crushProgress >= this.maxCrushProgress) {
                            this.crushProgress = 0;
                            this.storedPressure = Math.max(0, this.storedPressure - recipe.getPressureCost());
                            inputStack.shrink(1);
                            insertOutput(result);
                        }
                        changed = true;
                    }
                } else {
                    this.crushProgress = 0;
                }
            } else {
                this.crushProgress = 0;
            }
        } else {
            this.crushProgress = 0;
        }

        // 5. Update LIT State
        boolean isNowLit = this.isBoiling || (this.crushProgress > 0 && this.storedPressure >= OPERATING_PRESSURE_THRESHOLD);
        if (wasLit != isNowLit) {
            level.setBlock(pos, state.setValue(InductionCrusherBlock.LIT, isNowLit), 3);
            changed = true;
        }

        if (changed) {
            setChanged();
        }
    }

    private boolean canInsertOutput(ItemStack result) {
        if (result.isEmpty()) return false;
        int limit = Math.min(result.getMaxStackSize(), getMaxStackSize());
        ItemStack currentOut = this.items.get(SLOT_OUTPUT);
        if (currentOut.isEmpty()) return result.getCount() <= limit;
        if (!ItemStack.isSameItemSameComponents(currentOut, result)) return false;
        return currentOut.getCount() + result.getCount() <= Math.min(currentOut.getMaxStackSize(), limit);
    }

    private void insertOutput(ItemStack result) {
        ItemStack currentOut = this.items.get(SLOT_OUTPUT);
        if (currentOut.isEmpty()) {
            this.items.set(SLOT_OUTPUT, result.copy());
        } else {
            currentOut.grow(result.getCount());
        }
    }

    public static boolean isEnergyItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (stack.getItem() instanceof TerminalItem) return true;
        ItemAccess itemAccess = ItemAccess.forStack(stack);
        return itemAccess.getCapability(Capabilities.Energy.ITEM) != null;
    }

    // WorldlyContainer Implementation
    private static final int[] ALL_AUTOMATION_SLOTS = new int[]{SLOT_INPUT, SLOT_OUTPUT, SLOT_CHARGE, SLOT_BUCKET};

    @Override
    public int[] getSlotsForFace(Direction side) {
        return ALL_AUTOMATION_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        if (stack.isEmpty()) return false;
        if (slot == SLOT_INPUT) {
            if (isEnergyItem(stack) || stack.is(Items.WATER_BUCKET)) return false;
            if (this.level instanceof ServerLevel serverLevel) {
                return serverLevel.recipeAccess()
                        .getRecipeFor(ModRecipeTypes.CRUSHING.get(), new SingleRecipeInput(stack), serverLevel)
                        .isPresent();
            }
            return true;
        } else if (slot == SLOT_OUTPUT) {
            return false;
        } else if (slot == SLOT_CHARGE) {
            return isEnergyItem(stack);
        } else if (slot == SLOT_BUCKET) {
            return stack.is(Items.WATER_BUCKET);
        }
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == SLOT_OUTPUT;
    }

    @Override
    public int getContainerSize() {
        return TOTAL_SLOTS;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : this.items) {
            if (!stack.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return this.items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack result = ContainerHelper.removeItem(this.items, slot, amount);
        if (!result.isEmpty()) setChanged();
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(this.items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        this.items.set(slot, stack);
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
        this.items.clear();
        setChanged();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.aioterminalmod.induction_crusher");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new InductionCrusherMenu(containerId, playerInventory, this, this.dataAccess);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", this.storedEnergy);
        output.putInt("StoredWater", this.storedWater);
        output.putInt("StoredPressure", this.storedPressure);
        output.putInt("CrushProgress", this.crushProgress);
        output.putInt("MaxCrushProgress", this.maxCrushProgress);
        output.putInt("BoilTimer", this.boilTimer);
        ContainerHelper.saveAllItems(output.child("Items"), this.items);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedEnergy = Math.max(0, Math.min(MAX_ENERGY, input.getIntOr("StoredEnergy", 0)));
        this.storedWater = Math.max(0, Math.min(TANK_CAPACITY, input.getIntOr("StoredWater", 0)));
        this.storedPressure = Math.max(0, Math.min(MAX_PRESSURE, input.getIntOr("StoredPressure", 0)));
        this.crushProgress = Math.max(0, input.getIntOr("CrushProgress", 0));
        this.maxCrushProgress = Math.max(1, input.getIntOr("MaxCrushProgress", 100));
        this.boilTimer = Math.max(0, input.getIntOr("BoilTimer", 0));
        ContainerHelper.loadAllItems(input.childOrEmpty("Items"), this.items);
    }
}
