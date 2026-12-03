package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.SolidGeneratorBlock;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.item.TerminalItem;
import com.cosmicchew.terminalmod.menu.SolidGeneratorMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.FuelValues;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

public class SolidGeneratorBlockEntity extends BlockEntity implements MenuProvider, WorldlyContainer {
    public static final int MAX_ENERGY = 100_000;
    public static final int MAX_EXTRACT = 2_000;
    public static final int GENERATION_RATE = 60;

    public static final int SLOT_FUEL = 0;
    public static final int SLOT_CHARGE = 1;
    public static final int SLOT_UPGRADE_1 = 2;
    public static final int SLOT_UPGRADE_2 = 3;
    public static final int TOTAL_SLOTS = 4;

    private static final int[] ALL_SLOTS = new int[]{SLOT_FUEL, SLOT_CHARGE};

    private final NonNullList<ItemStack> items = NonNullList.withSize(TOTAL_SLOTS, ItemStack.EMPTY);

    public static final int NETHER_STAR_BURN_TICKS = 2_400; // 2 minutes per Nether Star (240M FE base)

    private int storedEnergy = 0;
    private int burnTime = 0;
    private int maxBurnTime = 0;

    public com.cosmicchew.terminalmod.block.GeneratorTier getTier() {
        if (getBlockState().getBlock() instanceof SolidGeneratorBlock block) {
            return block.getTier();
        }
        return com.cosmicchew.terminalmod.block.GeneratorTier.BASIC_SOLID;
    }

    public int getMaxEnergy() {
        return getTier().getEnergyBuffer();
    }

    public int getGenerationRate() {
        return getTier().getBaseFePerTick();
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

    public int getEffectiveGenerationRate() {
        int baseRate = getGenerationRate();
        int speed = getSpeedUpgradeCount();
        return (int) Math.round(baseRate * (1.0 + speed * com.cosmicchew.terminalmod.config.ServerConfig.getGeneratorSpeedMultiplier()));
    }

    public int getStoredEnergy() {
        return storedEnergy;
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
            int activeRate = burnTime > 0 ? getEffectiveGenerationRate() : 0;
            return switch (index) {
                case 0 -> storedEnergy & 0xFFFF;
                case 1 -> (storedEnergy >> 16) & 0xFFFF;
                case 2 -> getMaxEnergy() & 0xFFFF;
                case 3 -> (getMaxEnergy() >> 16) & 0xFFFF;
                case 4 -> burnTime & 0xFFFF;
                case 5 -> (burnTime >> 16) & 0xFFFF;
                case 6 -> maxBurnTime & 0xFFFF;
                case 7 -> (maxBurnTime >> 16) & 0xFFFF;
                case 8 -> activeRate & 0xFFFF;
                case 9 -> (activeRate >> 16) & 0xFFFF;
                case 10 -> getSpeedUpgradeCount();
                case 11 -> getEfficiencyUpgradeCount();
                case 12 -> getTier().ordinal();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            int unsignedVal = value & 0xFFFF;
            switch (index) {
                case 0 -> storedEnergy = (storedEnergy & ~0xFFFF) | unsignedVal;
                case 1 -> storedEnergy = (storedEnergy & 0xFFFF) | (unsignedVal << 16);
                case 4 -> burnTime = (burnTime & ~0xFFFF) | unsignedVal;
                case 5 -> burnTime = (burnTime & 0xFFFF) | (unsignedVal << 16);
                case 6 -> maxBurnTime = (maxBurnTime & ~0xFFFF) | unsignedVal;
                case 7 -> maxBurnTime = (maxBurnTime & 0xFFFF) | (unsignedVal << 16);
            }
        }

        @Override
        public int getCount() {
            return 13;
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
            return 0; // Generators do not accept energy from external sources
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

    public SolidGeneratorBlockEntity(BlockPos pos, BlockState blockState) {
        super(ModBlockEntities.SOLID_GENERATOR_BLOCK_ENTITY.get(), pos, blockState);
    }

    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        return this.energyHandler;
    }

    public IEnergyStorage getEnergyStorage(@Nullable Direction side) {
        return this.energyStorage;
    }

    public static boolean isFuelStatic(ItemStack stack, @Nullable Level level) {
        if (stack.isEmpty()) return false;
        if (stack.is(Items.COAL) || stack.is(Items.CHARCOAL) || stack.is(Items.COAL_BLOCK) || stack.is(Items.LAVA_BUCKET) || stack.is(Items.BLAZE_ROD)) {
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

    public static boolean isFuelStatic(ItemStack stack, @Nullable Level level, com.cosmicchew.terminalmod.block.GeneratorTier tier) {
        if (stack.isEmpty()) return false;
        if (tier.isNetherStar()) {
            return stack.is(Items.NETHER_STAR);
        }
        return isFuelStatic(stack, level);
    }

    public boolean isFuel(ItemStack stack) {
        return isFuelStatic(stack, this.level, getTier());
    }

    public int getBurnDuration(ItemStack fuelStack) {
        if (fuelStack.isEmpty()) return 0;
        if (getTier().isNetherStar()) {
            return fuelStack.is(Items.NETHER_STAR) ? NETHER_STAR_BURN_TICKS : 0;
        }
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

    public boolean isBurning() {
        return burnTime > 0;
    }

    public void tick(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide()) return;

        boolean wasBurning = isBurning();
        boolean changed = false;

        // 1. Generation from active burning
        if (this.burnTime > 0) {
            this.burnTime--;
            if (this.storedEnergy < getMaxEnergy()) {
                this.storedEnergy = Math.min(getMaxEnergy(), this.storedEnergy + getEffectiveGenerationRate());
                changed = true;
            }
        }

        // 2. Consume fuel if idle and buffer has room
        if (this.burnTime <= 0 && this.storedEnergy < getMaxEnergy()) {
            ItemStack fuelStack = this.items.get(SLOT_FUEL);
            if (!fuelStack.isEmpty() && isFuel(fuelStack)) {
                int baseDuration = getBurnDuration(fuelStack);
                if (baseDuration > 0) {
                    double effMult = 1.0 + getEfficiencyUpgradeCount() * com.cosmicchew.terminalmod.config.ServerConfig.getGeneratorEfficiencyMultiplier();
                    double speedDiv = 1.0 + getSpeedUpgradeCount() * com.cosmicchew.terminalmod.config.ServerConfig.getGeneratorSpeedMultiplier();
                    int duration = Math.max(1, (int) Math.round((baseDuration * effMult) / speedDiv));
                    this.burnTime = duration;
                    this.maxBurnTime = duration;
                    if (fuelStack.is(Items.LAVA_BUCKET)) {
                        this.items.set(SLOT_FUEL, new ItemStack(Items.BUCKET));
                    } else {
                        fuelStack.shrink(1);
                    }
                    changed = true;
                }
            }
        }

        // 3. Update LIT state
        boolean isBurningNow = isBurning();
        if (wasBurning != isBurningNow) {
            level.setBlock(pos, state.setValue(SolidGeneratorBlock.LIT, isBurningNow), 3);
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
            if (level.getGameTime() % 10 == 0 || wasBurning != isBurningNow) {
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
        return new SolidGeneratorMenu(containerId, playerInventory, this, this.dataAccess);
    }

    public ResourceHandler<ItemResource> getItemResourceHandler(@Nullable Direction side) {
        return new WorldlyContainerWrapper(this, side != null ? side : Direction.UP);
    }

    public IItemHandler getItemHandler(@Nullable Direction side) {
        return new SidedInvWrapper(this, side != null ? side : Direction.UP);
    }

    // WorldlyContainer implementation for automation & hoppers
    @Override
    public int[] getSlotsForFace(Direction side) {
        return ALL_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        if (slot == SLOT_FUEL) {
            return isFuel(stack);
        } else if (slot == SLOT_CHARGE) {
            if (stack.getItem() instanceof TerminalItem) return true;
            if (!stack.isEmpty()) {
                var itemAccess = net.neoforged.neoforge.transfer.access.ItemAccess.forStack(stack);
                return itemAccess.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM) != null;
            }
            return false;
        }
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        if (slot == SLOT_FUEL) {
            return stack.is(Items.BUCKET);
        }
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
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return net.minecraft.world.Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        this.items.clear();
        setChanged();
    }

    public void loadFromItem(ItemStack stack) {
        if (stack.has(DataComponents.CUSTOM_DATA)) {
            CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
            if (customData != null) {
                CompoundTag tag = customData.copyTag();
                this.storedEnergy = Math.max(0, Math.min(getMaxEnergy(), tag.getIntOr("StoredEnergy", 0)));
                setChanged();
            }
        }
    }

    public ItemStack createItemWithData(net.minecraft.world.level.block.Block block) {
        ItemStack stack = new ItemStack(block);
        CompoundTag tag = new CompoundTag();
        if (this.storedEnergy > 0) {
            tag.putInt("StoredEnergy", this.storedEnergy);
        }
        if (!tag.isEmpty()) {
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
        return stack;
    }

    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("StoredEnergy", this.storedEnergy);
        tag.putInt("BurnTime", this.burnTime);
        tag.putInt("MaxBurnTime", this.maxBurnTime);
        return tag;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", this.storedEnergy);
        output.putInt("BurnTime", this.burnTime);
        output.putInt("MaxBurnTime", this.maxBurnTime);
        ContainerHelper.saveAllItems(output.child("Items"), this.items);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedEnergy = Math.max(0, Math.min(getMaxEnergy(), input.getIntOr("StoredEnergy", 0)));
        this.burnTime = Math.max(0, input.getIntOr("BurnTime", 0));
        this.maxBurnTime = Math.max(0, input.getIntOr("MaxBurnTime", 0));
        var itemsChild = input.child("Items");
        if (itemsChild.isPresent()) {
            ContainerHelper.loadAllItems(itemsChild.get(), this.items);
        }
    }
}
