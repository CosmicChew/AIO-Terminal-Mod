package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.block.NuclearReactorBlock;
import com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModFluids;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.init.ModTags;
import com.cosmicchew.terminalmod.material.FluidType;
import com.cosmicchew.terminalmod.menu.NuclearReactorMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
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

/**
 * Tiered Nuclear Reactor BlockEntity:
 * - 1 Fuel Input Slot (Uranium Fuel Rod), 1 Depleted Rod Output Slot
 * - 16,000 mB Heavy Water Coolant Tank
 * - Safe Overheat Throttling when coolant runs dry (never explodes/griefs)
 * - Redstone Control toggle (IGNORED / HIGH / LOW)
 * - Auto-pushes FE to all 6 sides
 */
public class NuclearReactorBlockEntity extends BlockEntity implements MenuProvider, WorldlyContainer {
    public static final int SLOT_FUEL = 0;
    public static final int SLOT_DEPLETED = 1;
    public static final int TOTAL_SLOTS = 2;
    public static final int COOLANT_CAPACITY = 16_000;
    public static final int DATA_COUNT = 13;

    public static final int STATUS_IDLE = 0;
    public static final int STATUS_ACTIVE = 1;
    public static final int STATUS_OVERHEAT_THROTTLED = 2;
    public static final int STATUS_REDSTONE_OFF = 3;
    public static final int STATUS_OUTPUT_FULL = 4;

    public static final int REDSTONE_IGNORED = 0;
    public static final int REDSTONE_HIGH = 1;
    public static final int REDSTONE_LOW = 2;

    private static final TagKey<Fluid> HEAVY_WATER_TAG = ModTags.Fluids.commonFluidTag("heavy_water");
    private static final int[] ALL_SLOTS = new int[]{SLOT_FUEL, SLOT_DEPLETED};

    private final MachineTier tier;
    private final NonNullList<ItemStack> items = NonNullList.withSize(TOTAL_SLOTS, ItemStack.EMPTY);

    private int storedEnergy = 0;
    private int coolantAmount = 0;
    private int fuelBurnRemaining = 0;
    private int fuelBurnMax = 4000;
    private int temperature = 200; // 200 = ambient 20C, 650 = optimal 65C, 950 = throttled 95C
    private int activeGeneration = 0;
    private int status = STATUS_IDLE;
    private int redstoneMode = REDSTONE_IGNORED;
    private com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock.ValidationResult multiblock =
            com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock.ValidationResult.invalid("Standalone 1x1x1");
    private int multiblockScanTicks = 0;

    protected final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            int maxE = getMaxEnergy();
            return switch (index) {
                case 0 -> storedEnergy & 0xFFFF;
                case 1 -> (storedEnergy >>> 16) & 0xFFFF;
                case 2 -> maxE & 0xFFFF;
                case 3 -> (maxE >>> 16) & 0xFFFF;
                case 4 -> coolantAmount;
                case 5 -> fuelBurnRemaining;
                case 6 -> fuelBurnMax;
                case 7 -> temperature;
                case 8 -> activeGeneration & 0xFFFF;
                case 9 -> (activeGeneration >>> 16) & 0xFFFF;
                case 10 -> status;
                case 11 -> redstoneMode;
                case 12 -> tier.getTierIndex();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            int u = value & 0xFFFF;
            switch (index) {
                case 0 -> storedEnergy = (storedEnergy & ~0xFFFF) | u;
                case 1 -> storedEnergy = (storedEnergy & 0xFFFF) | (u << 16);
                case 4 -> coolantAmount = value;
                case 5 -> fuelBurnRemaining = value;
                case 6 -> fuelBurnMax = value;
                case 7 -> temperature = value;
                case 8 -> activeGeneration = (activeGeneration & ~0xFFFF) | u;
                case 9 -> activeGeneration = (activeGeneration & 0xFFFF) | (u << 16);
                case 10 -> status = value;
                case 11 -> redstoneMode = value;
                default -> {}
            }
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    private final EnergyHandler energyHandler = new EnergyHandler() {
        @Override
        public long getAmountAsLong() {
            return storedEnergy;
        }

        @Override
        public long getCapacityAsLong() {
            return getMaxEnergy();
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            if (amount <= 0 || storedEnergy <= 0) return 0;
            int toExtract = Math.min(amount, Math.min(storedEnergy, getMaxExtract()));
            if (toExtract <= 0) return 0;
            new RootCommitJournal(() -> {
                storedEnergy -= toExtract;
                setChanged();
            }).updateSnapshots(transaction);
            return toExtract;
        }
    };

    private final ResourceHandler<FluidResource> coolantHandler = new ResourceHandler<>() {
        @Override
        public int size() {
            return 1;
        }

        @Override
        public FluidResource getResource(int index) {
            if (index != 0 || coolantAmount <= 0) return FluidResource.EMPTY;
            return FluidResource.of(ModFluids.SOURCES.get(FluidType.HEAVY_WATER).get());
        }

        @Override
        public long getAmountAsLong(int index) {
            return index == 0 ? coolantAmount : 0;
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            return index == 0 ? COOLANT_CAPACITY : 0;
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return index == 0 && !resource.isEmpty() && resource.getFluid().defaultFluidState().is(HEAVY_WATER_TAG);
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (!isValid(index, resource) || amount <= 0) return 0;
            int space = COOLANT_CAPACITY - coolantAmount;
            int toInsert = Math.min(amount, space);
            if (toInsert <= 0) return 0;
            new RootCommitJournal(() -> {
                coolantAmount += toInsert;
                setChanged();
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            return 0; // Coolant is consumed inside the reactor core
        }
    };

    public NuclearReactorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.NUCLEAR_REACTOR_BLOCK_ENTITY.get(), pos, state);
        this.tier = (state.getBlock() instanceof NuclearReactorBlock nr) ? nr.getTier() : MachineTier.BASIC;
        this.fuelBurnMax = getRodBurnTicks(tier);
    }

    public MachineTier getTier() { return tier; }
    public int getStoredEnergy() { return storedEnergy; }
    public int getCoolantAmount() { return coolantAmount; }
    public int getFuelBurnRemaining() { return fuelBurnRemaining; }
    public int getFuelBurnMax() { return fuelBurnMax; }
    public int getTemperature() { return temperature; }
    public int getActiveGeneration() { return activeGeneration; }
    public int getStatus() { return status; }
    public int getRedstoneMode() { return redstoneMode; }

    public void cycleRedstoneMode() {
        this.redstoneMode = (this.redstoneMode + 1) % 3;
        setChanged();
    }

    public static int getPeakGeneration(MachineTier tier) {
        return switch (tier) {
            case BASIC -> 4_800_000;
            case ADVANCED -> 12_000_000;
            case ELITE -> 25_000_000;
            case ULTIMATE -> 50_000_000;
        };
    }

    public static int getMaxEnergy(MachineTier tier) {
        return switch (tier) {
            case BASIC -> 250_000_000;
            case ADVANCED -> 500_000_000;
            case ELITE -> 1_000_000_000;
            case ULTIMATE -> 2_000_000_000;
        };
    }

    public static int getCoolantPerTick(MachineTier tier) {
        return switch (tier) {
            case BASIC -> 2;
            case ADVANCED -> 4;
            case ELITE -> 8;
            case ULTIMATE -> 16;
        };
    }

    public static int getRodBurnTicks(MachineTier tier) {
        return switch (tier) {
            case BASIC -> 4_000;
            case ADVANCED -> 3_600;
            case ELITE -> 3_200;
            case ULTIMATE -> 2_800;
        };
    }

    public com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock.ValidationResult revalidateMultiblock() {
        if (level == null) return multiblock;
        var res = com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock.validate(level, worldPosition);
        this.multiblock = res;
        if (res.valid()) {
            for (BlockPos pPos : res.portPositions()) {
                if (level.getBlockEntity(pPos) instanceof ReactorPortBlockEntity portBe) {
                    portBe.setControllerPos(worldPosition);
                }
            }
        }
        return res;
    }

    public com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock.ValidationResult getMultiblock() {
        return multiblock;
    }

    public int getPeakGeneration() {
        long scaled = Math.round((double) getPeakGeneration(tier) * multiblock.computeOutputMultiplier());
        return (int) Math.min(200_000_000L, Math.max(getPeakGeneration(tier), scaled));
    }
    public int getMaxEnergy() { return getMaxEnergy(tier); }
    public int getMaxExtract() { return getPeakGeneration() * 4; }

    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        return this.energyHandler;
    }

    public ResourceHandler<FluidResource> getFluidResourceHandler(@Nullable Direction side) {
        return this.coolantHandler;
    }

    public ResourceHandler<ItemResource> getItemResourceHandler(@Nullable Direction side) {
        return new WorldlyContainerWrapper(this, side != null ? side : Direction.UP);
    }

    public static boolean isHeavyWaterBucket(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof BucketItem bucket)) return false;
        return bucket.content.defaultFluidState().is(HEAVY_WATER_TAG);
    }

    public boolean tryFillCoolantBucket(Player player, InteractionHand hand, ItemStack stack) {
        if (!isHeavyWaterBucket(stack)) return false;
        if (this.coolantAmount > COOLANT_CAPACITY - 1000) return false;
        this.coolantAmount += 1000;
        if (!player.getAbilities().instabuild) {
            player.setItemInHand(hand, new ItemStack(Items.BUCKET));
        }
        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        setChanged();
        return true;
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

    public void tick(Level level, BlockPos pos, BlockState state) {
        boolean changed = false;
        boolean wasLit = state.getValue(NuclearReactorBlock.LIT);
        if (++this.multiblockScanTicks >= 40) {
            this.multiblockScanTicks = 0;
            revalidateMultiblock();
        }
        int maxE = getMaxEnergy();

        boolean powered = level.hasNeighborSignal(pos);
        boolean redstoneAllowed = switch (redstoneMode) {
            case REDSTONE_HIGH -> powered;
            case REDSTONE_LOW -> !powered;
            default -> true;
        };

        if (!redstoneAllowed) {
            this.status = STATUS_REDSTONE_OFF;
            this.activeGeneration = 0;
            if (this.temperature > 200) {
                this.temperature = Math.max(200, this.temperature - 5);
                changed = true;
            }
        } else {
            // Try loading a new fuel rod if empty and depleted slot has room
            if (this.fuelBurnRemaining <= 0 && this.storedEnergy < maxE) {
                ItemStack fuel = this.items.get(SLOT_FUEL);
                if (!fuel.isEmpty() && fuel.is(ModItems.URANIUM_FUEL_ROD.get())) {
                    if (canAcceptDepletedRod()) {
                        fuel.shrink(1);
                        this.fuelBurnMax = getRodBurnTicks(tier);
                        this.fuelBurnRemaining = this.fuelBurnMax;
                        changed = true;
                    } else {
                        this.status = STATUS_OUTPUT_FULL;
                        this.activeGeneration = 0;
                    }
                }
            }

            if (this.fuelBurnRemaining > 0) {
                int coolantNeed = getCoolantPerTick(tier);
                if (this.coolantAmount >= coolantNeed) {
                    // Normal cooled fission
                    this.status = STATUS_ACTIVE;
                    this.coolantAmount -= coolantNeed;
                    this.fuelBurnRemaining--;
                    int gen = getPeakGeneration();
                    this.activeGeneration = gen;
                    this.storedEnergy = (int) Math.min((long) maxE, (long) this.storedEnergy + gen);
                    // Stabilize temperature near optimal 650 (65C)
                    if (this.temperature < 650) this.temperature = Math.min(650, this.temperature + 4);
                    else if (this.temperature > 650) this.temperature = Math.max(650, this.temperature - 6);

                    if (this.fuelBurnRemaining == 0) {
                        insertDepletedRod();
                    }
                    changed = true;
                } else {
                    // Safe Overheat Throttled Mode: pauses rod burn, outputs 10% trickle, never explodes
                    this.status = STATUS_OVERHEAT_THROTTLED;
                    int trickle = Math.max(10, getPeakGeneration() / 10);
                    this.activeGeneration = trickle;
                    this.storedEnergy = (int) Math.min((long) maxE, (long) this.storedEnergy + trickle);
                    if (this.temperature < 950) {
                        this.temperature = Math.min(950, this.temperature + 5);
                    }
                    changed = true;
                }
            } else {
                if (this.status != STATUS_OUTPUT_FULL) {
                    this.status = STATUS_IDLE;
                }
                this.activeGeneration = 0;
                if (this.temperature > 200) {
                    this.temperature = Math.max(200, this.temperature - 4);
                    changed = true;
                }
            }
        }

        // Auto-push FE to all 6 neighbors
        if (this.storedEnergy > 0) {
            int budget = Math.min(getMaxExtract(), this.storedEnergy);
            for (Direction dir : Direction.values()) {
                if (budget <= 0 || this.storedEnergy <= 0) break;
                BlockPos targetPos = pos.relative(dir);
                if (!FtbSecurityCompat.canAutomateAt(level, pos, targetPos)) continue;
                EnergyHandler neighbor = level.getCapability(Capabilities.Energy.BLOCK, targetPos, dir.getOpposite());
                if (neighbor != null) {
                    try (Transaction tx = Transaction.open(null)) {
                        int accepted = neighbor.insert(budget, tx);
                        if (accepted > 0) {
                            tx.commit();
                            this.storedEnergy -= accepted;
                            budget -= accepted;
                            changed = true;
                        }
                    }
                }
            }
        }

        boolean isNowLit = (this.status == STATUS_ACTIVE || this.status == STATUS_OVERHEAT_THROTTLED);
        if (wasLit != isNowLit) {
            level.setBlock(pos, state.setValue(NuclearReactorBlock.LIT, isNowLit), 3);
            changed = true;
        }

        if (changed) {
            setChanged();
        }
    }

    private boolean canAcceptDepletedRod() {
        ItemStack out = this.items.get(SLOT_DEPLETED);
        if (out.isEmpty()) return true;
        return out.is(ModItems.DEPLETED_URANIUM_ROD.get()) && out.getCount() < out.getMaxStackSize();
    }

    private void insertDepletedRod() {
        ItemStack out = this.items.get(SLOT_DEPLETED);
        if (out.isEmpty()) {
            this.items.set(SLOT_DEPLETED, new ItemStack(ModItems.DEPLETED_URANIUM_ROD.get(), 1));
        } else if (out.is(ModItems.DEPLETED_URANIUM_ROD.get()) && out.getCount() < out.getMaxStackSize()) {
            out.grow(1);
        }
    }

    // ==================== WorldlyContainer ====================
    @Override public int[] getSlotsForFace(Direction side) { return ALL_SLOTS; }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return slot == SLOT_FUEL && stack.is(ModItems.URANIUM_FUEL_ROD.get());
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == SLOT_DEPLETED;
    }

    @Override public int getContainerSize() { return TOTAL_SLOTS; }

    @Override
    public boolean isEmpty() {
        return items.get(0).isEmpty() && items.get(1).isEmpty();
    }

    @Override public ItemStack getItem(int slot) { return items.get(slot); }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack res = ContainerHelper.removeItem(items, slot, amount);
        if (!res.isEmpty()) setChanged();
        return res;
    }

    @Override public ItemStack removeItemNoUpdate(int slot) { return ContainerHelper.takeItem(items, slot); }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize(stack)) stack.setCount(getMaxStackSize(stack));
        setChanged();
    }

    @Override public boolean stillValid(Player player) { return Container.stillValidBlockEntity(this, player); }

    @Override
    public void clearContent() {
        items.clear();
        setChanged();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.terminalmod." + tier.getId() + "_nuclear_reactor");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new NuclearReactorMenu(containerId, playerInventory, this, this.dataAccess);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", storedEnergy);
        output.putInt("Coolant", coolantAmount);
        output.putInt("FuelBurnRemaining", fuelBurnRemaining);
        output.putInt("FuelBurnMax", fuelBurnMax);
        output.putInt("Temperature", temperature);
        output.putInt("RedstoneMode", redstoneMode);
        ContainerHelper.saveAllItems(output.child("Items"), items);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedEnergy = Math.max(0, Math.min(getMaxEnergy(), input.getIntOr("StoredEnergy", 0)));
        this.coolantAmount = Math.max(0, Math.min(COOLANT_CAPACITY, input.getIntOr("Coolant", 0)));
        this.fuelBurnRemaining = Math.max(0, input.getIntOr("FuelBurnRemaining", 0));
        this.fuelBurnMax = Math.max(1, input.getIntOr("FuelBurnMax", getRodBurnTicks(tier)));
        this.temperature = Math.max(200, Math.min(1000, input.getIntOr("Temperature", 200)));
        this.redstoneMode = Math.max(0, Math.min(2, input.getIntOr("RedstoneMode", REDSTONE_IGNORED)));
        ContainerHelper.loadAllItems(input.childOrEmpty("Items"), items);
    }
}
