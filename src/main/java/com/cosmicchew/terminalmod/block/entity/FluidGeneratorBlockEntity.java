package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.FluidGeneratorBlock;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.item.TerminalItem;
import com.cosmicchew.terminalmod.menu.FluidGeneratorMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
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
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

public class FluidGeneratorBlockEntity extends BlockEntity implements MenuProvider, WorldlyContainer {
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid> XP_TAG = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.FLUID, net.minecraft.resources.Identifier.fromNamespaceAndPath("c", "experience"));
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid> MILK_TAG = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.FLUID, net.minecraft.resources.Identifier.fromNamespaceAndPath("c", "milk"));


    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid> LAVA_TAG = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.FLUID, net.minecraft.resources.Identifier.fromNamespaceAndPath("c", "lava"));

    public static final int MAX_ENERGY = 250_000;
    public static final int MAX_EXTRACT = 2_000;
    public static final int TANK_CAPACITY = 20_000; // 20,000 mB

    public static final int SLOT_CHARGE = 0;
    public static final int SLOT_UPGRADE_1 = 1;
    public static final int SLOT_UPGRADE_2 = 2;
    public static final int TOTAL_SLOTS = 3;
    private static final int[] SLOTS = new int[]{SLOT_CHARGE};

    private final NonNullList<ItemStack> items = NonNullList.withSize(TOTAL_SLOTS, ItemStack.EMPTY);

    private int storedEnergy = 0;
    private Fluid lockedFluid = Fluids.EMPTY;
    private int storedAmount = 0;
    private int burnTime = 0;
    private int maxBurnTime = 0;
    private int activeRate = 0;

    public com.cosmicchew.terminalmod.block.GeneratorTier getTier() {
        if (getBlockState().getBlock() instanceof FluidGeneratorBlock block) {
            return block.getTier();
        }
        return com.cosmicchew.terminalmod.block.GeneratorTier.BASIC_FLUID;
    }

    public int getMaxExtract() {
        return getTier().getMaxExtract();
    }

    public int getSpeedUpgradeCount() {
        int count = 0;
        for (int slot = SLOT_UPGRADE_1; slot <= SLOT_UPGRADE_2; slot++) {
            ItemStack stack = this.items.get(slot);
            if (stack.getItem() instanceof com.cosmicchew.terminalmod.item.GeneratorUpgradeItem up && up.getType() == com.cosmicchew.terminalmod.item.GeneratorUpgradeItem.Type.SPEED) {
                count += stack.getCount();
            }
        }
        return count;
    }

    public int getEfficiencyUpgradeCount() {
        int count = 0;
        for (int slot = SLOT_UPGRADE_1; slot <= SLOT_UPGRADE_2; slot++) {
            ItemStack stack = this.items.get(slot);
            if (stack.getItem() instanceof com.cosmicchew.terminalmod.item.GeneratorUpgradeItem up && up.getType() == com.cosmicchew.terminalmod.item.GeneratorUpgradeItem.Type.EFFICIENCY) {
                count += stack.getCount();
            }
        }
        return count;
    }

    public int getStoredEnergy() {
        return storedEnergy;
    }

    public Fluid getLockedFluid() {
        return lockedFluid;
    }

    public int getStoredAmount() {
        return storedAmount;
    }

    public int getBurnTime() {
        return burnTime;
    }

    public int getMaxBurnTime() {
        return maxBurnTime;
    }

    public void setStoredEnergy(int energy) {
        this.storedEnergy = Math.max(0, Math.min(getMaxEnergy(), energy));
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    protected final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            int maxE = getMaxEnergy();
            int tankCap = getTankCapacity();
            return switch (index) {
                case 0 -> storedEnergy & 0xFFFF;
                case 1 -> (storedEnergy >> 16) & 0xFFFF;
                case 2 -> maxE & 0xFFFF;
                case 3 -> (maxE >> 16) & 0xFFFF;
                case 4 -> storedAmount & 0xFFFF;
                case 5 -> (storedAmount >> 16) & 0xFFFF;
                case 6 -> tankCap & 0xFFFF;
                case 7 -> (tankCap >> 16) & 0xFFFF;
                case 8 -> getFluidTypeOrdinal(lockedFluid);
                case 9 -> activeRate & 0xFFFF;
                case 10 -> (activeRate >> 16) & 0xFFFF;
                case 11 -> getSpeedUpgradeCount();
                case 12 -> getEfficiencyUpgradeCount();
                case 13 -> getTier().ordinal();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            int unsignedVal = value & 0xFFFF;
            switch (index) {
                case 0 -> storedEnergy = (storedEnergy & ~0xFFFF) | unsignedVal;
                case 1 -> storedEnergy = (storedEnergy & 0xFFFF) | (unsignedVal << 16);
                case 4 -> storedAmount = (storedAmount & ~0xFFFF) | unsignedVal;
                case 5 -> storedAmount = (storedAmount & 0xFFFF) | (unsignedVal << 16);
                case 9 -> activeRate = (activeRate & ~0xFFFF) | unsignedVal;
                case 10 -> activeRate = (activeRate & 0xFFFF) | (unsignedVal << 16);
            }
        }

        @Override
        public int getCount() {
            return 14;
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
            return 0; // Generators do not accept external energy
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

    private final IEnergyStorage energyStorage = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            return 0;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            if (maxExtract <= 0 || storedEnergy <= 0) return 0;
            int toExtract = Math.min(maxExtract, Math.min(storedEnergy, getMaxExtract()));
            if (!simulate && toExtract > 0) {
                storedEnergy -= toExtract;
                setChanged();
            }
            return toExtract;
        }

        @Override
        public int getEnergyStored() {
            return storedEnergy;
        }

        @Override
        public int getMaxEnergyStored() {
            return getMaxEnergy();
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return false;
        }
    };

    private final IFluidHandler fluidHandler = new IFluidHandler() {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            if (lockedFluid == Fluids.EMPTY || storedAmount <= 0) {
                return FluidStack.EMPTY;
            }
            return new FluidStack(lockedFluid, storedAmount);
        }

        @Override
        public int getTankCapacity(int tank) {
            return FluidGeneratorBlockEntity.this.getTankCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return getFluidFuelRateForTier(stack.getFluid()) > 0;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || getFluidFuelRateForTier(resource.getFluid()) <= 0) {
                return 0;
            }
            if (lockedFluid != Fluids.EMPTY && storedAmount > 0 && !lockedFluid.isSame(resource.getFluid())) {
                return 0;
            }

            int space = FluidGeneratorBlockEntity.this.getTankCapacity() - storedAmount;
            int toFill = Math.min(resource.getAmount(), space);
            if (toFill <= 0) return 0;

            if (action.execute()) {
                lockedFluid = resource.getFluid();
                storedAmount += toFill;
                setChanged();
                if (level != null && !level.isClientSide()) {
                    level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                }
            }
            return toFill;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || lockedFluid == Fluids.EMPTY || storedAmount <= 0) {
                return FluidStack.EMPTY;
            }
            if (!lockedFluid.isSame(resource.getFluid())) {
                return FluidStack.EMPTY;
            }
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (lockedFluid == Fluids.EMPTY || storedAmount <= 0 || maxDrain <= 0) {
                return FluidStack.EMPTY;
            }
            int toDrain = Math.min(maxDrain, storedAmount);
            FluidStack drained = new FluidStack(lockedFluid, toDrain);

            if (action.execute()) {
                storedAmount -= toDrain;
                if (storedAmount <= 0) {
                    storedAmount = 0;
                    lockedFluid = Fluids.EMPTY;
                }
                setChanged();
                if (level != null && !level.isClientSide()) {
                    level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                }
            }
            return drained;
        }
    };

    private final ResourceHandler<FluidResource> fluidResourceHandler = new ResourceHandler<>() {
        @Override
        public int size() {
            return 1;
        }

        @Override
        public FluidResource getResource(int index) {
            return (lockedFluid == Fluids.EMPTY || storedAmount <= 0)
                    ? FluidResource.EMPTY
                    : FluidResource.of(lockedFluid);
        }

        @Override
        public long getAmountAsLong(int index) {
            return storedAmount;
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            return FluidGeneratorBlockEntity.this.getTankCapacity();
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            return !resource.isEmpty() && getFluidFuelRateForTier(resource.getFluid()) > 0;
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (resource.isEmpty() || amount <= 0 || getFluidFuelRateForTier(resource.getFluid()) <= 0) {
                return 0;
            }
            if (lockedFluid != Fluids.EMPTY && storedAmount > 0 && !resource.is(lockedFluid)) {
                return 0;
            }
            int space = FluidGeneratorBlockEntity.this.getTankCapacity() - storedAmount;
            int toInsert = Math.min(amount, space);
            if (toInsert <= 0) return 0;

            new RootCommitJournal(() -> {
                lockedFluid = resource.getFluid();
                storedAmount += toInsert;
                setChanged();
                if (level != null && !level.isClientSide()) {
                    level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                }
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            if (resource.isEmpty() || lockedFluid == Fluids.EMPTY || storedAmount <= 0 || amount <= 0) {
                return 0;
            }
            if (!resource.is(lockedFluid)) {
                return 0;
            }
            int toExtract = Math.min(amount, storedAmount);
            if (toExtract <= 0) return 0;

            new RootCommitJournal(() -> {
                storedAmount -= toExtract;
                if (storedAmount <= 0) {
                    storedAmount = 0;
                    lockedFluid = Fluids.EMPTY;
                }
                setChanged();
                if (level != null && !level.isClientSide()) {
                    level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                }
            }).updateSnapshots(transaction);
            return toExtract;
        }
    };

    public FluidGeneratorBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.FLUID_GENERATOR_BLOCK_ENTITY.get(), pos, blockState);
    }

    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        return this.energyHandler;
    }

    public IEnergyStorage getEnergyStorage(@Nullable Direction side) {
        return this.energyStorage;
    }

    public IFluidHandler getFluidHandler(@Nullable Direction side) {
        return this.fluidHandler;
    }

    public ResourceHandler<FluidResource> getFluidResourceHandler(@Nullable Direction side) {
        return this.fluidResourceHandler;
    }

    public int getMaxEnergy() {
        return getTier().getEnergyBuffer();
    }

    public int getTankCapacity() {
        return getTier().getTankCapacity();
    }

    public boolean isBurning() {
        return burnTime > 0;
    }

    public int getActiveRate() {
        return activeRate;
    }

    public static boolean isLavaFluid(Fluid fluid) {
        if (fluid == Fluids.EMPTY) return false;
        return fluid.isSame(Fluids.LAVA) || fluid.defaultFluidState().is(LAVA_TAG);
    }

    public int getFluidFuelRateForTier(Fluid fluid) {
        if (fluid == Fluids.EMPTY) return 0;
        com.cosmicchew.terminalmod.block.GeneratorTier tier = getTier();
        if (tier.isLavaOnly()) {
            return isLavaFluid(fluid) ? tier.getBaseFePerTick() : 0;
        }
        return getFluidFuelRate(fluid);
    }

    public static int getFluidFuelRate(Fluid fluid) {
        if (fluid == Fluids.EMPTY) return 0;
        if (isLavaFluid(fluid)) {
            return com.cosmicchew.terminalmod.config.ServerConfig.getFluidGeneratorLavaFePerTick();
        }
        var state = fluid.defaultFluidState();
        if (state.is(XP_TAG)) return com.cosmicchew.terminalmod.config.ServerConfig.getFluidGeneratorXpFePerTick();
        if (state.is(MILK_TAG)) return com.cosmicchew.terminalmod.config.ServerConfig.getFluidGeneratorMilkFePerTick();
        return 0;
    }

    public static int getFluidTypeOrdinal(Fluid fluid) {
        if (fluid == Fluids.EMPTY) return 0;
        if (isLavaFluid(fluid)) return 1;
        if (fluid.defaultFluidState().is(XP_TAG)) return 2;
        if (fluid.defaultFluidState().is(MILK_TAG)) return 3;
        return 4;
    }

    public void tick(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide()) return;

        boolean wasBurning = isBurning();
        boolean changed = false;
        int maxEnergy = getMaxEnergy();

        // 1. Generation from active burning
        if (this.burnTime > 0) {
            this.burnTime--;
            if (this.storedEnergy < maxEnergy) {
                this.storedEnergy = Math.min(maxEnergy, this.storedEnergy + this.activeRate);
                changed = true;
            }
            if (this.burnTime == 0) {
                this.activeRate = 0;
                changed = true;
            }
        }

        // 2. Consume fluid if idle and room in buffer
        if (this.burnTime <= 0 && this.storedEnergy < maxEnergy && this.storedAmount > 0 && this.lockedFluid != Fluids.EMPTY) {
            int baseRate = getFluidFuelRateForTier(this.lockedFluid);
            if (baseRate > 0) {
                int speed = getSpeedUpgradeCount();
                int eff = getEfficiencyUpgradeCount();
                int effectiveRate = (int) Math.round(baseRate * (1.0 + speed * com.cosmicchew.terminalmod.config.ServerConfig.getGeneratorSpeedMultiplier()));
                int toDrain = Math.min(100, this.storedAmount);
                this.storedAmount -= toDrain;
                if (this.storedAmount <= 0) {
                    this.storedAmount = 0;
                    this.lockedFluid = Fluids.EMPTY;
                }
                double effMult = 1.0 + eff * com.cosmicchew.terminalmod.config.ServerConfig.getGeneratorEfficiencyMultiplier();
                double speedDiv = 1.0 + speed * com.cosmicchew.terminalmod.config.ServerConfig.getGeneratorSpeedMultiplier();
                int duration = Math.max(1, (int) Math.round((toDrain * effMult) / speedDiv));
                this.burnTime = duration;
                this.maxBurnTime = duration;
                this.activeRate = effectiveRate;
                changed = true;
            }
        }

        // 3. Update LIT state
        boolean isBurningNow = isBurning();
        if (wasBurning != isBurningNow) {
            level.setBlock(pos, state.setValue(FluidGeneratorBlock.LIT, isBurningNow), 3);
            changed = true;
        }

        // 4. Charge item in charging slot
        if (this.storedEnergy > 0) {
            ItemStack chargeStack = this.items.get(SLOT_CHARGE);
            if (!chargeStack.isEmpty()) {
                int chargeRate = getTier().getChargeSlotRate();
                int toCharge = Math.min(chargeRate, this.storedEnergy);
                int accepted = 0;

                if (chargeStack.getItem() instanceof TerminalItem) {
                    accepted = TerminalItem.receiveEnergy(chargeStack, toCharge, false);
                } else {
                    var itemAccess = net.neoforged.neoforge.transfer.access.ItemAccess.forStack(chargeStack);
                    EnergyHandler itemEnergy = itemAccess.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM);
                    if (itemEnergy != null) {
                        try (net.neoforged.neoforge.transfer.transaction.Transaction tx = net.neoforged.neoforge.transfer.transaction.Transaction.open(null)) {
                            accepted = itemEnergy.insert(toCharge, tx);
                            if (accepted > 0) {
                                tx.commit();
                            }
                        }
                    }
                }

                if (accepted > 0) {
                    this.storedEnergy -= accepted;
                    changed = true;
                }
            }
        }

        // 5. Auto-push FE to adjacent blocks on all 6 sides
        if (this.storedEnergy > 0) {
            int pushed = pushEnergyToNeighbors(level, pos, getMaxExtract());
            if (pushed > 0) {
                changed = true;
            }
        }

        if (changed) {
            setChanged();
            if (level != null && !level.isClientSide()) {
                level.sendBlockUpdated(pos, getBlockState(), getBlockState(), 3);
            }
        }
    }

    private int pushEnergyToNeighbors(Level level, BlockPos pos, int maxPushRate) {
        int pushBudget = Math.min(maxPushRate, this.storedEnergy);
        int totalPushed = 0;

        for (Direction dir : Direction.values()) {
            if (pushBudget <= 0 || this.storedEnergy <= 0) break;
            BlockPos targetPos = pos.relative(dir);
            if (!com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat.canAutomateAt(level, pos, targetPos)) {
                continue;
            }
            Direction targetSide = dir.getOpposite();

            EnergyHandler neighbor = level.getCapability(
                    net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                    targetPos,
                    targetSide
            );
            if (neighbor != null) {
                try (net.neoforged.neoforge.transfer.transaction.Transaction tx = net.neoforged.neoforge.transfer.transaction.Transaction.open(null)) {
                    int accepted = neighbor.insert(pushBudget, tx);
                    if (accepted > 0) {
                        tx.commit();
                        this.storedEnergy -= accepted;
                        pushBudget -= accepted;
                        totalPushed += accepted;
                    }
                }
            }
        }
        return totalPushed;
    }

    public void openMenu(Player player) {
        if (player instanceof net.neoforged.neoforge.common.extensions.IPlayerExtension neoforgePlayer) {
            CompoundTag syncTag = new CompoundTag();
            syncTag.putLong("BlockPos", getBlockPos().asLong());
            syncTag.putInt("Tier", getTier().ordinal());
            if (lockedFluid != Fluids.EMPTY) {
                syncTag.putString("FluidId", BuiltInRegistries.FLUID.getKey(lockedFluid).toString());
            }
            neoforgePlayer.openMenu(this, buffer -> buffer.writeNbt(syncTag));
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.terminalmod." + getTier().getId());
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new FluidGeneratorMenu(containerId, playerInventory, this, this.dataAccess);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        if (slot == SLOT_CHARGE) {
            if (stack.getItem() instanceof TerminalItem) return true;
            if (!stack.isEmpty()) {
                var itemAccess = net.neoforged.neoforge.transfer.access.ItemAccess.forStack(stack);
                return itemAccess.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM) != null;
            }
        }
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == SLOT_CHARGE;
    }

    @Override
    public int getContainerSize() {
        return TOTAL_SLOTS;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack s : this.items) {
            if (!s.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return this.items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack res = ContainerHelper.removeItem(this.items, slot, amount);
        if (!res.isEmpty()) setChanged();
        return res;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(this.items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        this.items.set(slot, stack);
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
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("StoredEnergy", this.storedEnergy);
        tag.putString("LockedFluid", BuiltInRegistries.FLUID.getKey(this.lockedFluid).toString());
        tag.putInt("StoredAmount", this.storedAmount);
        tag.putInt("TankCapacity", getTankCapacity());
        tag.putInt("ActiveRate", this.activeRate);
        tag.putInt("BurnTime", this.burnTime);
        return tag;
    }

    @Override
    public void onDataPacket(net.minecraft.network.Connection net, net.minecraft.world.level.storage.ValueInput valueInput) {
        super.onDataPacket(net, valueInput);
        requestModelDataUpdate();
    }

    @Override
    public void handleUpdateTag(net.minecraft.world.level.storage.ValueInput input) {
        super.handleUpdateTag(input);
        requestModelDataUpdate();
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", this.storedEnergy);
        output.putString("LockedFluid", BuiltInRegistries.FLUID.getKey(this.lockedFluid).toString());
        output.putInt("StoredAmount", this.storedAmount);
        output.putInt("BurnTime", this.burnTime);
        output.putInt("MaxBurnTime", this.maxBurnTime);
        output.putInt("ActiveRate", this.activeRate);
        ContainerHelper.saveAllItems(output.child("Items"), this.items);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedEnergy = Math.max(0, Math.min(getMaxEnergy(), input.getIntOr("StoredEnergy", 0)));
        String fluidId = input.getStringOr("LockedFluid", "");
        if (!fluidId.isEmpty()) {
            this.lockedFluid = BuiltInRegistries.FLUID.get(Identifier.parse(fluidId))
                    .map(net.minecraft.core.Holder::value)
                    .orElse(Fluids.EMPTY);
        } else {
            this.lockedFluid = Fluids.EMPTY;
        }
        this.storedAmount = Math.max(0, Math.min(getTankCapacity(), input.getIntOr("StoredAmount", 0)));
        if (this.storedAmount == 0) {
            this.lockedFluid = Fluids.EMPTY;
        }
        this.burnTime = Math.max(0, input.getIntOr("BurnTime", 0));
        this.maxBurnTime = Math.max(0, input.getIntOr("MaxBurnTime", 0));
        this.activeRate = Math.max(0, input.getIntOr("ActiveRate", 0));
        var itemsChild = input.child("Items");
        if (itemsChild.isPresent()) {
            ContainerHelper.loadAllItems(itemsChild.get(), this.items);
        }
    }
}
