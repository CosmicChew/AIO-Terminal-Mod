package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.BasicCrusherBlock;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModRecipeTypes;
import com.cosmicchew.terminalmod.menu.BasicCrusherMenu;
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
import net.minecraft.tags.ItemTags;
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
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.FuelValues;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

public class BasicCrusherBlockEntity extends BlockEntity implements MenuProvider, WorldlyContainer {
    private static final TagKey<Fluid> WATER_TAG = TagKey.create(Registries.FLUID, Identifier.fromNamespaceAndPath("c", "water"));

    public static final int SLOT_INPUT = 0;
    public static final int SLOT_OUTPUT = 1;
    public static final int SLOT_FUEL = 2;
    public static final int SLOT_BUCKET = 3;
    public static final int TOTAL_SLOTS = 4;

    public static final int TANK_CAPACITY = 4000;
    public static final int MAX_PRESSURE = 1000;
    public static final int OPERATING_PRESSURE_THRESHOLD = 650;

    private final NonNullList<ItemStack> items = NonNullList.withSize(TOTAL_SLOTS, ItemStack.EMPTY);

    private int storedWater = 0;
    private int storedPressure = 0;
    private int burnTime = 0;
    private int maxBurnTime = 0;
    private int crushProgress = 0;
    private int maxCrushProgress = 100;

    private int boilTimer = 0;
    private int decompressTimer = 0;

    protected final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> burnTime;
                case 1 -> maxBurnTime;
                case 2 -> storedPressure;
                case 3 -> MAX_PRESSURE;
                case 4 -> storedWater;
                case 5 -> TANK_CAPACITY;
                case 6 -> crushProgress;
                case 7 -> maxCrushProgress;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> burnTime = value;
                case 1 -> maxBurnTime = value;
                case 2 -> storedPressure = value;
                case 4 -> storedWater = value;
                case 6 -> crushProgress = value;
                case 7 -> maxCrushProgress = value;
            }
        }

        @Override
        public int getCount() {
            return 8;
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

    public BasicCrusherBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BASIC_CRUSHER_BLOCK_ENTITY.get(), pos, state);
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

    public ResourceHandler<FluidResource> getFluidResourceHandler(@Nullable Direction side) {
        return this.fluidHandler;
    }

    public ResourceHandler<ItemResource> getItemResourceHandler(@Nullable Direction side) {
        return new WorldlyContainerWrapper(this, side != null ? side : Direction.UP);
    }

    public void tick(Level level, BlockPos pos, BlockState state) {
        boolean changed = false;
        boolean wasLit = state.getValue(BasicCrusherBlock.LIT);

        // 1. Water Bucket Slot Processing
        ItemStack bucketStack = this.items.get(SLOT_BUCKET);
        if (!bucketStack.isEmpty() && bucketStack.is(Items.WATER_BUCKET)) {
            if (this.storedWater <= TANK_CAPACITY - 1000) {
                this.storedWater += 1000;
                this.items.set(SLOT_BUCKET, new ItemStack(Items.BUCKET));
                changed = true;
            }
        }

        // 2. Solid Fuel Combustion & Pressure Generation
        if (this.burnTime > 0) {
            this.burnTime--;
            this.boilTimer++;
            // Generate pressure when water is present
            if (this.storedWater > 0 && this.storedPressure < MAX_PRESSURE) {
                if (this.boilTimer >= 4) { // Every 4 ticks, consume 1 mB water and add 2 pressure
                    this.boilTimer = 0;
                    this.storedWater--;
                    this.storedPressure = Math.min(MAX_PRESSURE, this.storedPressure + 2);
                }
            }
            this.decompressTimer = 0;
            changed = true;
        } else {
            this.boilTimer = 0;
            // Ignite next fuel item if water is present and pressure needs building
            if (this.storedWater > 0 && this.storedPressure < MAX_PRESSURE) {
                ItemStack fuelStack = this.items.get(SLOT_FUEL);
                if (!fuelStack.isEmpty() && isFuel(fuelStack)) {
                    int duration = getBurnDuration(fuelStack);
                    if (duration > 0) {
                        this.burnTime = this.maxBurnTime = duration;
                        if (fuelStack.is(Items.LAVA_BUCKET)) {
                            this.items.set(SLOT_FUEL, new ItemStack(Items.BUCKET));
                        } else {
                            fuelStack.shrink(1);
                        }
                        this.decompressTimer = 0;
                        changed = true;
                    }
                }
            }

            // Decompression (PSI Decay):
            // When not actively burning solid fuel (burnTime <= 0), decrease stored PSI gradually over tick time down to 0
            if (this.burnTime <= 0) {
                if (this.storedPressure > 0) {
                    this.decompressTimer++;
                    if (this.decompressTimer >= 4) {
                        this.decompressTimer = 0;
                        this.storedPressure = Math.max(0, this.storedPressure - 1);
                        changed = true;
                    }
                } else {
                    this.decompressTimer = 0;
                }
            }
        }

        // 3. Crushing Processing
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
                        this.crushProgress++;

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

        // 4. Update LIT State
        boolean isNowLit = this.burnTime > 0;
        if (wasLit != isNowLit) {
            level.setBlock(pos, state.setValue(BasicCrusherBlock.LIT, isNowLit), 3);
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

    public static boolean isFuelStatic(ItemStack stack, @Nullable Level level) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.COAL) || stack.is(Items.CHARCOAL) || stack.is(Items.COAL_BLOCK) ||
                stack.is(Items.LAVA_BUCKET) || stack.is(Items.BLAZE_ROD)) {
            return true;
        }
        if (level != null) {
            FuelValues fv = level.fuelValues();
            if (fv != null) {
                if (fv.isFuel(stack)) return true;
                try {
                    if (stack.getBurnTime(RecipeType.SMELTING, fv) > 0) return true;
                } catch (Throwable ignored) {}
            }
            return false;
        }
        // Safe fallback when level is null: check standard vanilla fuel tags without calling getBurnTime(..., null)
        return stack.is(ItemTags.LOGS) || stack.is(ItemTags.PLANKS) ||
                stack.is(ItemTags.WOODEN_SLABS) || stack.is(ItemTags.WOODEN_STAIRS) ||
                stack.is(ItemTags.WOODEN_FENCES) || stack.is(ItemTags.WOODEN_DOORS) ||
                stack.is(ItemTags.WOODEN_TRAPDOORS) || stack.is(ItemTags.WOODEN_PRESSURE_PLATES) ||
                stack.is(ItemTags.WOODEN_BUTTONS) || stack.is(ItemTags.BOATS) ||
                stack.is(ItemTags.CHEST_BOATS) || stack.is(ItemTags.SIGNS) ||
                stack.is(ItemTags.HANGING_SIGNS) || stack.is(Items.STICK) ||
                stack.is(Items.BAMBOO) || stack.is(Items.BAMBOO_BLOCK) ||
                stack.is(Items.DRIED_KELP_BLOCK);
    }

    public boolean isFuel(ItemStack stack) {
        return isFuelStatic(stack, this.level);
    }

    public int getBurnDuration(ItemStack fuelStack) {
        if (fuelStack.isEmpty()) return 0;
        if (level != null) {
            FuelValues fv = level.fuelValues();
            if (fv != null) {
                int duration = fv.burnDuration(fuelStack);
                if (duration > 0) return duration;
                try {
                    int neoBurn = fuelStack.getBurnTime(RecipeType.SMELTING, fv);
                    if (neoBurn > 0) return neoBurn;
                } catch (Throwable ignored) {}
            }
        }
        if (fuelStack.is(Items.LAVA_BUCKET)) return 20000;
        if (fuelStack.is(Items.COAL_BLOCK)) return 16000;
        if (fuelStack.is(Items.BLAZE_ROD)) return 2400;
        if (fuelStack.is(Items.COAL) || fuelStack.is(Items.CHARCOAL)) return 1600;
        if (fuelStack.is(Items.DRIED_KELP_BLOCK)) return 4000;
        if (fuelStack.is(ItemTags.LOGS) || fuelStack.is(ItemTags.PLANKS)) return 300;
        return 0;
    }

    // WorldlyContainer Implementation
    private static final int[] ALL_AUTOMATION_SLOTS = new int[]{SLOT_INPUT, SLOT_FUEL, SLOT_OUTPUT, SLOT_BUCKET};

    @Override
    public int[] getSlotsForFace(Direction side) {
        return ALL_AUTOMATION_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        if (stack.isEmpty()) return false;
        if (slot == SLOT_INPUT) {
            if (isFuelStatic(stack, this.level) || stack.is(Items.WATER_BUCKET)) return false;
            if (this.level instanceof ServerLevel serverLevel) {
                return serverLevel.recipeAccess()
                        .getRecipeFor(ModRecipeTypes.CRUSHING.get(), new SingleRecipeInput(stack), serverLevel)
                        .isPresent();
            }
            return true;
        } else if (slot == SLOT_FUEL) {
            return isFuelStatic(stack, this.level);
        } else if (slot == SLOT_BUCKET) {
            return stack.is(Items.WATER_BUCKET);
        } else if (slot == SLOT_OUTPUT) {
            return false;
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
        return Component.translatable("block.aioterminalmod.basic_crusher");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new BasicCrusherMenu(containerId, playerInventory, this, this.dataAccess);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredWater", this.storedWater);
        output.putInt("StoredPressure", this.storedPressure);
        output.putInt("BurnTime", this.burnTime);
        output.putInt("MaxBurnTime", this.maxBurnTime);
        output.putInt("CrushProgress", this.crushProgress);
        output.putInt("MaxCrushProgress", this.maxCrushProgress);
        output.putInt("DecompressTimer", this.decompressTimer);
        ContainerHelper.saveAllItems(output.child("Items"), this.items);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedWater = Math.max(0, Math.min(TANK_CAPACITY, input.getIntOr("StoredWater", 0)));
        this.storedPressure = Math.max(0, Math.min(MAX_PRESSURE, input.getIntOr("StoredPressure", 0)));
        this.burnTime = Math.max(0, input.getIntOr("BurnTime", 0));
        this.maxBurnTime = Math.max(0, input.getIntOr("MaxBurnTime", 0));
        this.crushProgress = Math.max(0, input.getIntOr("CrushProgress", 0));
        this.maxCrushProgress = Math.max(1, input.getIntOr("MaxCrushProgress", 100));
        this.decompressTimer = Math.max(0, input.getIntOr("DecompressTimer", 0));
        ContainerHelper.loadAllItems(input.childOrEmpty("Items"), this.items);
    }
}
