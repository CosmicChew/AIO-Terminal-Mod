package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.multiblock.FluidTankMultiblock;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

public class FluidTankBlockEntity extends BlockEntity {
    public static final long BASE_CAPACITY_MB = FluidTankMultiblock.BASE_CAPACITY_MB; // 20,000 mB

    // Multiblock structure
    private BlockPos controllerPos = null;
    private BlockPos minPos = null;
    private BlockPos maxPos = null;
    private int multiblockWidth = 1;
    private int multiblockHeight = 1;
    private int multiblockDepth = 1;
    private long multiblockCapacity = BASE_CAPACITY_MB;

    // Stored fluid state (only actively managed on controller)
    private Fluid lockedFluid = Fluids.EMPTY;
    private long storedAmount = 0L;

    public FluidTankBlockEntity(BlockPos pos, BlockState blockState) {
        this(ModBlockEntities.FLUID_TANK_BLOCK_ENTITY.get(), pos, blockState);
    }

    public FluidTankBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
        this.controllerPos = pos;
        this.minPos = pos;
        this.maxPos = pos;
    }

    public boolean isController() {
        return controllerPos == null || controllerPos.equals(worldPosition);
    }

    public BlockPos getControllerPos() {
        return controllerPos != null ? controllerPos : worldPosition;
    }

    public BlockPos getMinPos() {
        FluidTankBlockEntity ctrl = getController();
        if (ctrl != null && ctrl != this) {
            return ctrl.getMinPos();
        }
        return minPos != null ? minPos : worldPosition;
    }

    public BlockPos getMaxPos() {
        FluidTankBlockEntity ctrl = getController();
        if (ctrl != null && ctrl != this) {
            return ctrl.getMaxPos();
        }
        return maxPos != null ? maxPos : worldPosition;
    }

    @Nullable
    public FluidTankBlockEntity getController() {
        if (isController()) return this;
        if (level != null && controllerPos != null) {
            BlockEntity be = level.getBlockEntity(controllerPos);
            if (be instanceof FluidTankBlockEntity ctrl) {
                return ctrl;
            }
        }
        return this;
    }

    public int getMultiblockWidth() {
        FluidTankBlockEntity ctrl = getController();
        return ctrl == this ? multiblockWidth : ctrl.getMultiblockWidth();
    }

    public int getMultiblockHeight() {
        FluidTankBlockEntity ctrl = getController();
        return ctrl == this ? multiblockHeight : ctrl.getMultiblockHeight();
    }

    public int getMultiblockDepth() {
        FluidTankBlockEntity ctrl = getController();
        return ctrl == this ? multiblockDepth : ctrl.getMultiblockDepth();
    }

    public Fluid getLockedFluid() {
        FluidTankBlockEntity ctrl = getController();
        return ctrl == this ? lockedFluid : ctrl.getLockedFluid();
    }

    public long getStoredAmount() {
        FluidTankBlockEntity ctrl = getController();
        return ctrl == this ? storedAmount : ctrl.getStoredAmount();
    }

    public long getCapacity() {
        FluidTankBlockEntity ctrl = getController();
        return ctrl == this ? multiblockCapacity : ctrl.getCapacity();
    }

    // Direct access to local raw storage (used during multiblock rebuilds)
    public Fluid getRawLockedFluid() {
        return lockedFluid;
    }

    public long getRawStoredAmount() {
        return storedAmount;
    }

    public Fluid getEffectiveFluid() {
        FluidTankBlockEntity ctrl = getController();
        return ctrl != null ? ctrl.lockedFluid : lockedFluid;
    }

    public long getEffectiveAmount() {
        FluidTankBlockEntity ctrl = getController();
        return ctrl != null ? ctrl.storedAmount : storedAmount;
    }

    public void setupAsController(BlockPos minPos, BlockPos maxPos, Fluid fluid, long amount, long capacity) {
        this.controllerPos = minPos;
        this.minPos = minPos;
        this.maxPos = maxPos;
        this.multiblockWidth = maxPos.getX() - minPos.getX() + 1;
        this.multiblockHeight = maxPos.getY() - minPos.getY() + 1;
        this.multiblockDepth = maxPos.getZ() - minPos.getZ() + 1;
        this.lockedFluid = fluid;
        this.storedAmount = amount;
        this.multiblockCapacity = capacity;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public void setupAsController(BlockPos pos, int w, int h, int d, Fluid fluid, long amount, long capacity) {
        setupAsController(pos, pos.offset(w - 1, h - 1, d - 1), fluid, amount, capacity);
    }

    public void setupAsMember(BlockPos ctrlPos, BlockPos minPos, BlockPos maxPos) {
        this.controllerPos = ctrlPos;
        this.minPos = minPos;
        this.maxPos = maxPos;
        this.multiblockWidth = maxPos.getX() - minPos.getX() + 1;
        this.multiblockHeight = maxPos.getY() - minPos.getY() + 1;
        this.multiblockDepth = maxPos.getZ() - minPos.getZ() + 1;
        this.lockedFluid = Fluids.EMPTY;
        this.storedAmount = 0L;
        this.multiblockCapacity = BASE_CAPACITY_MB;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public void setupAsMember(BlockPos ctrlPos, int w, int h, int d) {
        setupAsMember(ctrlPos, ctrlPos, ctrlPos.offset(w - 1, h - 1, d - 1));
    }

    public void setStandaloneStorage(Fluid fluid, long amount) {
        this.controllerPos = worldPosition;
        this.minPos = worldPosition;
        this.maxPos = worldPosition;
        this.multiblockWidth = 1;
        this.multiblockHeight = 1;
        this.multiblockDepth = 1;
        this.multiblockCapacity = BASE_CAPACITY_MB;
        this.lockedFluid = fluid;
        this.storedAmount = amount;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public AABB getMultiblockBounds() {
        BlockPos min = getMinPos();
        BlockPos max = getMaxPos();
        return new AABB(
                min.getX(), min.getY(), min.getZ(),
                max.getX() + 1, max.getY() + 1, max.getZ() + 1
        );
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("LockedFluid", BuiltInRegistries.FLUID.getKey(lockedFluid).toString());
        output.putLong("StoredAmount", storedAmount);
        output.putLong("MultiblockCapacity", multiblockCapacity);
        output.putInt("MbWidth", multiblockWidth);
        output.putInt("MbHeight", multiblockHeight);
        output.putInt("MbDepth", multiblockDepth);
        if (controllerPos != null) {
            output.putInt("CtrlX", controllerPos.getX());
            output.putInt("CtrlY", controllerPos.getY());
            output.putInt("CtrlZ", controllerPos.getZ());
        }
        if (minPos != null) {
            output.putInt("MinX", minPos.getX());
            output.putInt("MinY", minPos.getY());
            output.putInt("MinZ", minPos.getZ());
        }
        if (maxPos != null) {
            output.putInt("MaxX", maxPos.getX());
            output.putInt("MaxY", maxPos.getY());
            output.putInt("MaxZ", maxPos.getZ());
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        String fluidId = input.getStringOr("LockedFluid", "");
        if (!fluidId.isEmpty()) {
            this.lockedFluid = BuiltInRegistries.FLUID.get(Identifier.parse(fluidId))
                    .map(net.minecraft.core.Holder::value)
                    .orElse(Fluids.EMPTY);
        } else {
            this.lockedFluid = Fluids.EMPTY;
        }
        this.storedAmount = Math.max(0L, input.getLongOr("StoredAmount", 0L));
        if (this.storedAmount == 0L) {
            this.lockedFluid = Fluids.EMPTY;
        }
        this.multiblockCapacity = input.getLongOr("MultiblockCapacity", BASE_CAPACITY_MB);
        this.multiblockWidth = Math.max(1, input.getIntOr("MbWidth", 1));
        this.multiblockHeight = Math.max(1, input.getIntOr("MbHeight", 1));
        this.multiblockDepth = Math.max(1, input.getIntOr("MbDepth", 1));

        if (input.getIntOr("CtrlX", Integer.MIN_VALUE) != Integer.MIN_VALUE) {
            this.controllerPos = new BlockPos(
                    input.getIntOr("CtrlX", worldPosition.getX()),
                    input.getIntOr("CtrlY", worldPosition.getY()),
                    input.getIntOr("CtrlZ", worldPosition.getZ())
            );
        } else {
            this.controllerPos = worldPosition;
        }

        if (input.getIntOr("MinX", Integer.MIN_VALUE) != Integer.MIN_VALUE) {
            this.minPos = new BlockPos(
                    input.getIntOr("MinX", worldPosition.getX()),
                    input.getIntOr("MinY", worldPosition.getY()),
                    input.getIntOr("MinZ", worldPosition.getZ())
            );
        } else if (this.controllerPos != null) {
            this.minPos = this.controllerPos;
        } else {
            this.minPos = worldPosition;
        }

        if (input.getIntOr("MaxX", Integer.MIN_VALUE) != Integer.MIN_VALUE) {
            this.maxPos = new BlockPos(
                    input.getIntOr("MaxX", worldPosition.getX()),
                    input.getIntOr("MaxY", worldPosition.getY()),
                    input.getIntOr("MaxZ", worldPosition.getZ())
            );
        } else if (this.minPos != null) {
            this.maxPos = this.minPos.offset(this.multiblockWidth - 1, this.multiblockHeight - 1, this.multiblockDepth - 1);
        } else {
            this.maxPos = worldPosition;
        }
    }

    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putString("LockedFluid", BuiltInRegistries.FLUID.getKey(lockedFluid).toString());
        tag.putLong("StoredAmount", storedAmount);
        tag.putLong("MultiblockCapacity", multiblockCapacity);
        tag.putInt("MbWidth", multiblockWidth);
        tag.putInt("MbHeight", multiblockHeight);
        tag.putInt("MbDepth", multiblockDepth);
        if (controllerPos != null) {
            tag.putInt("CtrlX", controllerPos.getX());
            tag.putInt("CtrlY", controllerPos.getY());
            tag.putInt("CtrlZ", controllerPos.getZ());
        }
        if (minPos != null) {
            tag.putInt("MinX", minPos.getX());
            tag.putInt("MinY", minPos.getY());
            tag.putInt("MinZ", minPos.getZ());
        }
        if (maxPos != null) {
            tag.putInt("MaxX", maxPos.getX());
            tag.putInt("MaxY", maxPos.getY());
            tag.putInt("MaxZ", maxPos.getZ());
        }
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

    public ItemStack createItemWithData(Block block) {
        ItemStack stack = new ItemStack(block);
        FluidTankBlockEntity ctrl = getController();
        Fluid f = (ctrl != null) ? ctrl.getLockedFluid() : this.lockedFluid;
        long a = (ctrl != null) ? ctrl.getStoredAmount() : this.storedAmount;

        if (f != Fluids.EMPTY && a > 0) {
            stack.set(com.cosmicchew.terminalmod.init.ModDataComponents.STORED_FLUID.get(),
                    new FluidStack(f, (int) Math.min(a, Integer.MAX_VALUE)));
            CompoundTag tag = new CompoundTag();
            tag.putString("LockedFluid", BuiltInRegistries.FLUID.getKey(f).toString());
            tag.putLong("StoredAmount", a);
            stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                    net.minecraft.world.item.component.CustomData.of(tag));
        }
        return stack;
    }

    public ItemStack createItemWithSpecificFluid(Block block, Fluid fluid, long amount) {
        ItemStack stack = new ItemStack(block);
        if (fluid != Fluids.EMPTY && amount > 0) {
            stack.set(com.cosmicchew.terminalmod.init.ModDataComponents.STORED_FLUID.get(),
                    new FluidStack(fluid, (int) Math.min(amount, Integer.MAX_VALUE)));
            CompoundTag tag = new CompoundTag();
            tag.putString("LockedFluid", BuiltInRegistries.FLUID.getKey(fluid).toString());
            tag.putLong("StoredAmount", amount);
            stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                    net.minecraft.world.item.component.CustomData.of(tag));
        }
        return stack;
    }

    @Override
    protected void collectImplicitComponents(net.minecraft.core.component.DataComponentMap.Builder builder) {
        super.collectImplicitComponents(builder);
        FluidTankBlockEntity ctrl = getController();
        Fluid f = (ctrl != null) ? ctrl.getLockedFluid() : this.lockedFluid;
        long a = (ctrl != null) ? ctrl.getStoredAmount() : this.storedAmount;
        if (f != Fluids.EMPTY && a > 0) {
            builder.set(com.cosmicchew.terminalmod.init.ModDataComponents.STORED_FLUID.get(),
                    new FluidStack(f, (int) Math.min(a, Integer.MAX_VALUE)));
            CompoundTag tag = new CompoundTag();
            tag.putString("LockedFluid", BuiltInRegistries.FLUID.getKey(f).toString());
            tag.putLong("StoredAmount", a);
            builder.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                    net.minecraft.world.item.component.CustomData.of(tag));
        }
    }

    @Override
    protected void applyImplicitComponents(net.minecraft.core.component.DataComponentGetter input) {
        super.applyImplicitComponents(input);
        FluidStack fs = input.get(com.cosmicchew.terminalmod.init.ModDataComponents.STORED_FLUID.get());
        if (fs != null && !fs.isEmpty()) {
            this.lockedFluid = fs.getFluid();
            this.storedAmount = fs.getAmount();
            setChanged();
            return;
        }
        net.minecraft.world.item.component.CustomData customData = input.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            String fluidId = tag.getStringOr("LockedFluid", "");
            if (!fluidId.isEmpty()) {
                Fluid f = BuiltInRegistries.FLUID.get(Identifier.parse(fluidId))
                        .map(net.minecraft.core.Holder::value)
                        .orElse(Fluids.EMPTY);
                long amt = tag.getLongOr("StoredAmount", 0L);
                if (f != Fluids.EMPTY && amt > 0) {
                    this.lockedFluid = f;
                    this.storedAmount = amt;
                    setChanged();
                }
            }
        }
    }

    public void loadFromItem(ItemStack stack) {
        if (stack.isEmpty() || level == null) return;
        if (stack.has(com.cosmicchew.terminalmod.init.ModDataComponents.STORED_FLUID.get())) {
            FluidStack fs = stack.get(com.cosmicchew.terminalmod.init.ModDataComponents.STORED_FLUID.get());
            if (fs != null && !fs.isEmpty()) {
                this.lockedFluid = fs.getFluid();
                this.storedAmount = fs.getAmount();
                setChanged();
                return;
            }
        }
        net.minecraft.world.item.component.CustomData customData =
                stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        if (!tag.isEmpty()) {
            net.minecraft.util.ProblemReporter reporter = net.minecraft.util.ProblemReporter.DISCARDING;
            net.minecraft.world.level.storage.ValueInput in =
                    net.minecraft.world.level.storage.TagValueInput.create(reporter, level.registryAccess(), tag);
            this.loadAdditional(in);
            setChanged();
        }
    }

    // Direct Controller FluidHandler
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
            int amount = (int) Math.min(storedAmount, Integer.MAX_VALUE);
            return new FluidStack(lockedFluid, amount);
        }

        @Override
        public int getTankCapacity(int tank) {
            return (int) Math.min(getCapacity(), Integer.MAX_VALUE);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return lockedFluid == Fluids.EMPTY || lockedFluid == stack.getFluid();
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) return 0;
            if (lockedFluid != Fluids.EMPTY && lockedFluid != resource.getFluid()) {
                return 0; // Locked to this fluid type until completely empty
            }

            long space = getCapacity() - storedAmount;
            int toInsert = (int) Math.min(resource.getAmount(), space);
            if (toInsert <= 0) return 0;

            if (action.execute()) {
                lockedFluid = resource.getFluid();
                storedAmount += toInsert;
                setChanged();
                if (level != null && !level.isClientSide()) {
                    level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                }
            }
            return toInsert;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || lockedFluid == Fluids.EMPTY || lockedFluid != resource.getFluid()) {
                return FluidStack.EMPTY;
            }
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (maxDrain <= 0 || lockedFluid == Fluids.EMPTY || storedAmount <= 0) {
                return FluidStack.EMPTY;
            }

            int toDrain = (int) Math.min(maxDrain, storedAmount);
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

    /**
     * Capability / interaction forwarding:
     * Member blocks forward directly to the controller so pipes, terminals, and buckets
     * can interact with any block face of the multiblock.
     */
    public IFluidHandler getFluidHandler(@Nullable Direction side) {
        FluidTankBlockEntity ctrl = getController();
        if (ctrl != null && ctrl != this) {
            return ctrl.getFluidHandler(side);
        }
        return this.fluidHandler;
    }

    private final net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.fluid.FluidResource> resourceHandler = new net.neoforged.neoforge.transfer.ResourceHandler<>() {
        @Override
        public int size() {
            return 1;
        }

        @Override
        public net.neoforged.neoforge.transfer.fluid.FluidResource getResource(int index) {
            return (lockedFluid == Fluids.EMPTY || storedAmount <= 0) ? net.neoforged.neoforge.transfer.fluid.FluidResource.EMPTY : net.neoforged.neoforge.transfer.fluid.FluidResource.of(lockedFluid);
        }

        @Override
        public long getAmountAsLong(int index) {
            return storedAmount;
        }

        @Override
        public long getCapacityAsLong(int index, net.neoforged.neoforge.transfer.fluid.FluidResource resource) {
            return getCapacity();
        }

        @Override
        public boolean isValid(int index, net.neoforged.neoforge.transfer.fluid.FluidResource resource) {
            return lockedFluid == Fluids.EMPTY || resource.is(lockedFluid);
        }

        @Override
        public int insert(int index, net.neoforged.neoforge.transfer.fluid.FluidResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            if (resource.isEmpty() || amount <= 0) return 0;
            if (lockedFluid != Fluids.EMPTY && !resource.is(lockedFluid)) return 0;

            long space = getCapacity() - storedAmount;
            int toInsert = (int) Math.min(amount, space);
            if (toInsert <= 0) return 0;

            new net.neoforged.neoforge.transfer.transaction.RootCommitJournal(() -> {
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
        public int extract(int index, net.neoforged.neoforge.transfer.fluid.FluidResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            if (resource.isEmpty() || amount <= 0 || lockedFluid == Fluids.EMPTY || !resource.is(lockedFluid) || storedAmount <= 0) {
                return 0;
            }

            int toDrain = (int) Math.min(amount, storedAmount);
            if (toDrain <= 0) return 0;

            new net.neoforged.neoforge.transfer.transaction.RootCommitJournal(() -> {
                storedAmount -= toDrain;
                if (storedAmount <= 0) {
                    storedAmount = 0;
                    lockedFluid = Fluids.EMPTY;
                }
                setChanged();
                if (level != null && !level.isClientSide()) {
                    level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                }
            }).updateSnapshots(transaction);
            return toDrain;
        }
    };

    public net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.fluid.FluidResource> getFluidResourceHandler(@Nullable Direction side) {
        FluidTankBlockEntity ctrl = getController();
        if (ctrl != null && ctrl != this) {
            return ctrl.getFluidResourceHandler(side);
        }
        return this.resourceHandler;
    }
}
