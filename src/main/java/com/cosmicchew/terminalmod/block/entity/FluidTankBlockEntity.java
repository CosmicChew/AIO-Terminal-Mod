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
    private net.minecraft.core.component.DataComponentPatch lockedComponents = net.minecraft.core.component.DataComponentPatch.EMPTY;
    private long storedAmount = 0L;

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            level.invalidateCapabilities(worldPosition);
        }
    }

    public FluidTankBlockEntity(BlockPos pos, BlockState blockState) {
        this(ModBlockEntities.FLUID_TANK_BLOCK_ENTITY.get(), pos, blockState);
    }

    public FluidTankBlockEntity(net.minecraft.world.level.block.entity.BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
        this.controllerPos = pos;
        this.minPos = pos;
        this.maxPos = pos;
        this.multiblockCapacity = getPerBlockCapacity();
    }

    @Nullable
    public com.cosmicchew.terminalmod.block.TankTier getTankTier() {
        if (getBlockState().getBlock() instanceof com.cosmicchew.terminalmod.block.FluidTankBlock tankBlock) {
            return tankBlock.getTier();
        }
        return null;
    }

    public long getPerBlockCapacity() {
        com.cosmicchew.terminalmod.block.TankTier tier = getTankTier();
        if (tier != null) {
            return tier.getCapacityPerBlock();
        }
        return FluidTankMultiblock.getBaseCapacity();
    }

    public boolean isCreative() {
        var tier = getTankTier();
        return tier != null && tier.isCreative();
    }

    public void clearCreativeTank() {
        if (!isCreative()) return;
        this.lockedFluid = Fluids.EMPTY;
        this.lockedComponents = net.minecraft.core.component.DataComponentPatch.EMPTY;
        this.storedAmount = 0L;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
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
        if (fluid == Fluids.EMPTY || amount <= 0L) {
            this.lockedComponents = net.minecraft.core.component.DataComponentPatch.EMPTY;
        }
        this.storedAmount = amount;
        this.multiblockCapacity = capacity;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.invalidateCapabilities(worldPosition);
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            com.cosmicchew.terminalmod.block.FluidPipeBlock.notifyConnectedPipes(level, worldPosition);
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
        this.lockedComponents = net.minecraft.core.component.DataComponentPatch.EMPTY;
        this.storedAmount = 0L;
        this.multiblockCapacity = getPerBlockCapacity();
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.invalidateCapabilities(worldPosition);
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            com.cosmicchew.terminalmod.block.FluidPipeBlock.notifyConnectedPipes(level, worldPosition);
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
        this.multiblockCapacity = getPerBlockCapacity();
        this.lockedFluid = fluid;
        if (fluid == Fluids.EMPTY || amount <= 0L) {
            this.lockedComponents = net.minecraft.core.component.DataComponentPatch.EMPTY;
        }
        this.storedAmount = amount;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.invalidateCapabilities(worldPosition);
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            com.cosmicchew.terminalmod.block.FluidPipeBlock.notifyConnectedPipes(level, worldPosition);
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
        if (!lockedComponents.isEmpty()) {
            output.store("LockedComponents", net.minecraft.core.component.DataComponentPatch.CODEC, lockedComponents);
        }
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
        this.lockedComponents = input.read("LockedComponents", net.minecraft.core.component.DataComponentPatch.CODEC)
                .orElse(net.minecraft.core.component.DataComponentPatch.EMPTY);
        this.storedAmount = Math.max(0L, input.getLongOr("StoredAmount", 0L));
        if (this.storedAmount == 0L) {
            this.lockedFluid = Fluids.EMPTY;
            this.lockedComponents = net.minecraft.core.component.DataComponentPatch.EMPTY;
        }
        this.multiblockCapacity = input.getLongOr("MultiblockCapacity", getPerBlockCapacity());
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
        net.minecraft.core.component.DataComponentPatch comps = (ctrl != null) ? ctrl.lockedComponents : this.lockedComponents;

        if (f != Fluids.EMPTY && a > 0) {
            FluidStack fs = new FluidStack(f, (int) Math.min(a, Integer.MAX_VALUE));
            if (!comps.isEmpty()) fs.applyComponents(comps);
            stack.set(com.cosmicchew.terminalmod.init.ModDataComponents.STORED_FLUID.get(), fs);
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
            FluidTankBlockEntity ctrl = getController();
            net.minecraft.core.component.DataComponentPatch comps = (ctrl != null) ? ctrl.lockedComponents : this.lockedComponents;
            FluidStack fs = new FluidStack(fluid, (int) Math.min(amount, Integer.MAX_VALUE));
            if (!comps.isEmpty()) fs.applyComponents(comps);
            stack.set(com.cosmicchew.terminalmod.init.ModDataComponents.STORED_FLUID.get(), fs);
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
        net.minecraft.core.component.DataComponentPatch comps = (ctrl != null) ? ctrl.lockedComponents : this.lockedComponents;
        if (f != Fluids.EMPTY && a > 0) {
            FluidStack fs = new FluidStack(f, (int) Math.min(a, Integer.MAX_VALUE));
            if (!comps.isEmpty()) fs.applyComponents(comps);
            builder.set(com.cosmicchew.terminalmod.init.ModDataComponents.STORED_FLUID.get(), fs);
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
            this.lockedComponents = fs.getComponentsPatch();
            this.storedAmount = fs.getAmount();
            setChanged();
            return;
        }
        net.minecraft.world.item.component.CustomData customData = input.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            String fluidId = tag.getStringOr("LockedFluid", "");
            if (!fluidId.isEmpty()) {
                Identifier parsed = Identifier.tryParse(fluidId);
                Fluid f = parsed != null
                        ? BuiltInRegistries.FLUID.get(parsed).map(net.minecraft.core.Holder::value).orElse(Fluids.EMPTY)
                        : Fluids.EMPTY;
                long amt = tag.getLongOr("StoredAmount", 0L);
                if (f != Fluids.EMPTY && amt > 0) {
                    this.lockedFluid = f;
                    this.lockedComponents = net.minecraft.core.component.DataComponentPatch.EMPTY;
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
                this.lockedComponents = fs.getComponentsPatch();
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

    // Dynamic Controller-Delegating FluidHandler (safe even when cached on multiblock member blocks)
    private final IFluidHandler fluidHandler = new IFluidHandler() {
        private FluidTankBlockEntity target() {
            FluidTankBlockEntity ctrl = getController();
            return ctrl != null ? ctrl : FluidTankBlockEntity.this;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            FluidTankBlockEntity ctrl = target();
            if (ctrl.lockedFluid == Fluids.EMPTY || ctrl.storedAmount <= 0) {
                return FluidStack.EMPTY;
            }
            int amount = (int) Math.min(ctrl.storedAmount, Integer.MAX_VALUE);
            FluidStack stack = new FluidStack(ctrl.lockedFluid, amount);
            if (!ctrl.lockedComponents.isEmpty()) {
                stack.applyComponents(ctrl.lockedComponents);
            }
            return stack;
        }

        @Override
        public int getTankCapacity(int tank) {
            return (int) Math.min(target().getCapacity(), Integer.MAX_VALUE);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            if (stack.isEmpty()) return false;
            FluidTankBlockEntity ctrl = target();
            return ctrl.lockedFluid == Fluids.EMPTY
                    || (ctrl.lockedFluid.isSame(stack.getFluid()) && ctrl.lockedComponents.equals(stack.getComponentsPatch()));
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) return 0;
            FluidTankBlockEntity ctrl = target();
            if (ctrl.lockedFluid != Fluids.EMPTY
                    && (!ctrl.lockedFluid.isSame(resource.getFluid()) || !ctrl.lockedComponents.equals(resource.getComponentsPatch()))) {
                return 0; // Locked to this fluid type until completely empty
            }

            if (ctrl.isCreative()) {
                if (action.execute()) {
                    ctrl.lockedFluid = resource.getFluid();
                    ctrl.lockedComponents = resource.getComponentsPatch();
                    ctrl.storedAmount = Integer.MAX_VALUE;
                    ctrl.setChanged();
                    if (ctrl.level != null && !ctrl.level.isClientSide()) {
                        ctrl.level.sendBlockUpdated(ctrl.worldPosition, ctrl.getBlockState(), ctrl.getBlockState(), 3);
                    }
                }
                return resource.getAmount();
            }

            long space = ctrl.getCapacity() - ctrl.storedAmount;
            int toInsert = (int) Math.min(resource.getAmount(), Math.max(0L, space));
            if (toInsert <= 0) return 0;

            if (action.execute()) {
                ctrl.lockedFluid = resource.getFluid();
                ctrl.lockedComponents = resource.getComponentsPatch();
                ctrl.storedAmount += toInsert;
                ctrl.setChanged();
                if (ctrl.level != null && !ctrl.level.isClientSide()) {
                    ctrl.level.sendBlockUpdated(ctrl.worldPosition, ctrl.getBlockState(), ctrl.getBlockState(), 3);
                }
            }
            return toInsert;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            FluidTankBlockEntity ctrl = target();
            if (resource.isEmpty() || ctrl.lockedFluid == Fluids.EMPTY
                    || !ctrl.lockedFluid.isSame(resource.getFluid())
                    || (!ctrl.lockedComponents.isEmpty() && !ctrl.lockedComponents.equals(resource.getComponentsPatch()))) {
                return FluidStack.EMPTY;
            }
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            FluidTankBlockEntity ctrl = target();
            if (maxDrain <= 0 || ctrl.lockedFluid == Fluids.EMPTY || ctrl.storedAmount <= 0) {
                return FluidStack.EMPTY;
            }

            int toDrain = (int) Math.min(maxDrain, ctrl.storedAmount);
            FluidStack drained = new FluidStack(ctrl.lockedFluid, toDrain);
            if (!ctrl.lockedComponents.isEmpty()) {
                drained.applyComponents(ctrl.lockedComponents);
            }

            if (action.execute() && !ctrl.isCreative()) {
                ctrl.storedAmount -= toDrain;
                if (ctrl.storedAmount <= 0) {
                    ctrl.storedAmount = 0;
                    ctrl.lockedFluid = Fluids.EMPTY;
                    ctrl.lockedComponents = net.minecraft.core.component.DataComponentPatch.EMPTY;
                }
                ctrl.setChanged();
                if (ctrl.level != null && !ctrl.level.isClientSide()) {
                    ctrl.level.sendBlockUpdated(ctrl.worldPosition, ctrl.getBlockState(), ctrl.getBlockState(), 3);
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
        return this.fluidHandler;
    }

    // Dynamic Controller-Delegating ResourceHandler (exposes multiblock storage directly on every FluidTankBlock)
    private final net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.fluid.FluidResource> resourceHandler = new net.neoforged.neoforge.transfer.ResourceHandler<>() {
        private FluidTankBlockEntity target() {
            FluidTankBlockEntity ctrl = getController();
            return ctrl != null ? ctrl : FluidTankBlockEntity.this;
        }

        @Override
        public int size() {
            return 1;
        }

        @Override
        public net.neoforged.neoforge.transfer.fluid.FluidResource getResource(int index) {
            if (index != 0) return net.neoforged.neoforge.transfer.fluid.FluidResource.EMPTY;
            FluidTankBlockEntity ctrl = target();
            return (ctrl.lockedFluid == Fluids.EMPTY || ctrl.storedAmount <= 0)
                    ? net.neoforged.neoforge.transfer.fluid.FluidResource.EMPTY
                    : net.neoforged.neoforge.transfer.fluid.FluidResource.of(ctrl.lockedFluid, ctrl.lockedComponents);
        }

        @Override
        public long getAmountAsLong(int index) {
            if (index != 0) return 0L;
            return target().storedAmount;
        }

        @Override
        public long getCapacityAsLong(int index, net.neoforged.neoforge.transfer.fluid.FluidResource resource) {
            if (index != 0) return 0L;
            return target().getCapacity();
        }

        @Override
        public boolean isValid(int index, net.neoforged.neoforge.transfer.fluid.FluidResource resource) {
            if (index != 0 || resource.isEmpty()) return false;
            FluidTankBlockEntity ctrl = target();
            return ctrl.lockedFluid == Fluids.EMPTY
                    || (ctrl.lockedFluid.isSame(resource.getFluid()) && ctrl.lockedComponents.equals(resource.getComponentsPatch()));
        }

        @Override
        public int insert(int index, net.neoforged.neoforge.transfer.fluid.FluidResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            if (index != 0 || resource.isEmpty() || amount <= 0) return 0;
            FluidTankBlockEntity ctrl = target();
            if (ctrl.lockedFluid != Fluids.EMPTY
                    && (!ctrl.lockedFluid.isSame(resource.getFluid()) || !ctrl.lockedComponents.equals(resource.getComponentsPatch()))) {
                return 0;
            }

            if (ctrl.isCreative()) {
                new net.neoforged.neoforge.transfer.transaction.RootCommitJournal(() -> {
                    ctrl.lockedFluid = resource.getFluid();
                    ctrl.lockedComponents = resource.getComponentsPatch();
                    ctrl.storedAmount = Integer.MAX_VALUE;
                    ctrl.setChanged();
                    if (ctrl.level != null && !ctrl.level.isClientSide()) {
                        ctrl.level.sendBlockUpdated(ctrl.worldPosition, ctrl.getBlockState(), ctrl.getBlockState(), 3);
                    }
                }).updateSnapshots(transaction);
                return amount;
            }

            long space = ctrl.getCapacity() - ctrl.storedAmount;
            int toInsert = (int) Math.min(amount, Math.max(0L, space));
            if (toInsert <= 0) return 0;

            new net.neoforged.neoforge.transfer.transaction.RootCommitJournal(() -> {
                ctrl.lockedFluid = resource.getFluid();
                ctrl.lockedComponents = resource.getComponentsPatch();
                ctrl.storedAmount += toInsert;
                ctrl.setChanged();
                if (ctrl.level != null && !ctrl.level.isClientSide()) {
                    ctrl.level.sendBlockUpdated(ctrl.worldPosition, ctrl.getBlockState(), ctrl.getBlockState(), 3);
                }
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int insert(net.neoforged.neoforge.transfer.fluid.FluidResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            return insert(0, resource, amount, transaction);
        }

        @Override
        public int extract(int index, net.neoforged.neoforge.transfer.fluid.FluidResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            if (index != 0 || resource.isEmpty() || amount <= 0) return 0;
            FluidTankBlockEntity ctrl = target();
            if (ctrl.lockedFluid == Fluids.EMPTY || ctrl.storedAmount <= 0
                    || !ctrl.lockedFluid.isSame(resource.getFluid())
                    || !ctrl.lockedComponents.equals(resource.getComponentsPatch())) {
                return 0;
            }

            int toDrain = (int) Math.min(amount, ctrl.storedAmount);
            if (toDrain <= 0) return 0;

            new net.neoforged.neoforge.transfer.transaction.RootCommitJournal(() -> {
                if (!ctrl.isCreative()) {
                    ctrl.storedAmount -= toDrain;
                    if (ctrl.storedAmount <= 0) {
                        ctrl.storedAmount = 0;
                        ctrl.lockedFluid = Fluids.EMPTY;
                        ctrl.lockedComponents = net.minecraft.core.component.DataComponentPatch.EMPTY;
                    }
                    ctrl.setChanged();
                    if (ctrl.level != null && !ctrl.level.isClientSide()) {
                        ctrl.level.sendBlockUpdated(ctrl.worldPosition, ctrl.getBlockState(), ctrl.getBlockState(), 3);
                    }
                }
            }).updateSnapshots(transaction);
            return toDrain;
        }

        @Override
        public int extract(net.neoforged.neoforge.transfer.fluid.FluidResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            return extract(0, resource, amount, transaction);
        }
    };

    public net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.fluid.FluidResource> getFluidResourceHandler(@Nullable Direction side) {
        return this.resourceHandler;
    }
}
