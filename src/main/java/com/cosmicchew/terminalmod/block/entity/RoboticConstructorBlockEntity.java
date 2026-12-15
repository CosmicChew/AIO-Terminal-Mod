package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.block.RoboticConstructorBlock;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModRecipeTypes;
import com.cosmicchew.terminalmod.menu.RoboticConstructorMenu;
import com.cosmicchew.terminalmod.recipe.MachineRecipeInput;
import com.cosmicchew.terminalmod.recipe.RoboticAssemblyRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.transaction.RootCommitJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

public class RoboticConstructorBlockEntity extends BlockEntity implements MenuProvider, WorldlyContainer {
    public static final int INPUT_SLOTS = 6;
    public static final int SLOT_OUTPUT = 6;
    public static final int TOTAL_SLOTS = 7;
    public static final int MAX_ENERGY = 100_000;
    public static final int DATA_COUNT = 6;

    private static final int[] INPUT_INDICES = {0, 1, 2, 3, 4, 5};
    private static final int[] OUTPUT_INDICES = {SLOT_OUTPUT};

    private final NonNullList<ItemStack> items = NonNullList.withSize(TOTAL_SLOTS, ItemStack.EMPTY);
    private int storedEnergy = 0;
    private int progress = 0;
    private int maxProgress = 240;
    private boolean crafting = false;

    protected final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> storedEnergy & 0xFFFF;
                case 1 -> (storedEnergy >>> 16) & 0xFFFF;
                case 2 -> MAX_ENERGY & 0xFFFF;
                case 3 -> (MAX_ENERGY >>> 16) & 0xFFFF;
                case 4 -> progress;
                case 5 -> maxProgress;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            int u = value & 0xFFFF;
            switch (index) {
                case 0 -> storedEnergy = (storedEnergy & ~0xFFFF) | u;
                case 1 -> storedEnergy = (storedEnergy & 0xFFFF) | (u << 16);
                case 4 -> progress = value;
                case 5 -> maxProgress = Math.max(1, value);
                default -> {}
            }
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    private final EnergyHandler energyHandler = new EnergyHandler() {
        @Override public long getAmountAsLong() { return storedEnergy; }
        @Override public long getCapacityAsLong() { return MAX_ENERGY; }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            if (amount <= 0) return 0;
            int space = MAX_ENERGY - storedEnergy;
            int toInsert = Math.min(amount, Math.min(space, 2000));
            if (toInsert <= 0) return 0;
            new RootCommitJournal(() -> {
                boolean wasEmpty = storedEnergy <= 0;
                boolean wasFull = storedEnergy >= MAX_ENERGY;
                storedEnergy += toInsert;
                setChanged();
                if (level != null && !level.isClientSide()
                        && (wasEmpty != (storedEnergy <= 0) || wasFull != (storedEnergy >= MAX_ENERGY))) {
                    BlockState st = getBlockState();
                    level.sendBlockUpdated(worldPosition, st, st, 2);
                }
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            return 0;
        }
    };

    public RoboticConstructorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ROBOTIC_CONSTRUCTOR_BLOCK_ENTITY.get(), pos, state);
    }

    public boolean isCrafting() { return crafting; }
    public int getProgress() { return progress; }
    public int getMaxProgress() { return maxProgress; }
    public EnergyHandler getEnergyHandler(@Nullable Direction side) { return energyHandler; }
    public ResourceHandler<ItemResource> getItemResourceHandler(@Nullable Direction side) {
        return new WorldlyContainerWrapper(this, side != null ? side : Direction.UP);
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
        if (!(level instanceof ServerLevel serverLevel)) return;
        boolean changed = false;
        boolean wasCrafting = this.crafting;

        MachineRecipeInput input = new MachineRecipeInput(List.of(
                items.get(0), items.get(1), items.get(2), items.get(3), items.get(4), items.get(5)
        ), List.of(), 0);

        Optional<RecipeHolder<RoboticAssemblyRecipe>> match =
                serverLevel.recipeAccess().getRecipeFor(ModRecipeTypes.ROBOTIC_ASSEMBLY.get(), input, serverLevel);

        if (match.isPresent()) {
            RoboticAssemblyRecipe recipe = match.get().value();
            ItemStack outPreview = recipe.createResult();
            if (outPreview.getItem() instanceof com.cosmicchew.terminalmod.item.AioConstructorRobotItem) {
                com.cosmicchew.terminalmod.item.AioConstructorRobotItem.setRobotData(
                        outPreview,
                        com.cosmicchew.terminalmod.item.ConstructorRobotData.createWithDefaultCell()
                );
            } else if (outPreview.getItem() instanceof com.cosmicchew.terminalmod.item.AioSecurityDroneItem) {
                com.cosmicchew.terminalmod.item.AioSecurityDroneItem.setDroneData(
                        outPreview,
                        com.cosmicchew.terminalmod.item.SecurityDroneData.createWithDefaultCell()
                );
            }
            if (canAcceptOutput(outPreview)) {
                this.maxProgress = Math.max(1, recipe.getProcessingTime());
                int fePerTick = Math.max(1, recipe.getEnergy() / this.maxProgress);
                if (this.storedEnergy >= fePerTick) {
                    boolean wasFull = this.storedEnergy >= MAX_ENERGY;
                    this.storedEnergy -= fePerTick;
                    this.progress++;
                    this.crafting = true;
                    changed = true;
                    if (wasFull || this.storedEnergy <= 0) {
                        level.sendBlockUpdated(pos, state, state, 2);
                    }
                    if (this.progress >= this.maxProgress) {
                        consumeRecipeInputs(recipe);
                        insertOutput(outPreview);
                        this.progress = 0;
                    }
                } else {
                    this.crafting = false;
                }
            } else {
                this.progress = 0;
                this.crafting = false;
            }
        } else {
            if (this.progress > 0) {
                this.progress = 0;
                changed = true;
            }
            this.crafting = false;
        }

        boolean wasLit = state.getValue(RoboticConstructorBlock.LIT);
        if (wasLit != this.crafting || wasCrafting != this.crafting) {
            level.setBlock(pos, state.setValue(RoboticConstructorBlock.LIT, this.crafting), 3);
            level.sendBlockUpdated(pos, state, state.setValue(RoboticConstructorBlock.LIT, this.crafting), 3);
            changed = true;
        }

        if (changed) {
            setChanged();
        }
    }

    private boolean canAcceptOutput(ItemStack result) {
        ItemStack cur = items.get(SLOT_OUTPUT);
        if (cur.isEmpty()) return true;
        return ItemStack.isSameItemSameComponents(cur, result)
                && cur.getCount() + result.getCount() <= cur.getMaxStackSize();
    }

    private void insertOutput(ItemStack result) {
        ItemStack cur = items.get(SLOT_OUTPUT);
        if (cur.isEmpty()) {
            items.set(SLOT_OUTPUT, result.copy());
        } else {
            cur.grow(result.getCount());
        }
    }

    private void consumeRecipeInputs(RoboticAssemblyRecipe recipe) {
        List<ItemStack> inv = items.subList(0, INPUT_SLOTS);
        int[] counts = MachineRecipeInput.matchItemsOrderIndependent(inv, recipe.getIngredients());
        if (counts == null) return;
        for (int i = 0; i < INPUT_SLOTS; i++) {
            if (counts[i] > 0) {
                items.get(i).shrink(counts[i]);
            }
        }
    }

    @Override public int[] getSlotsForFace(Direction side) { return side == Direction.DOWN ? OUTPUT_INDICES : INPUT_INDICES; }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) { return slot < INPUT_SLOTS; }
    @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) { return slot == SLOT_OUTPUT; }
    @Override public int getContainerSize() { return TOTAL_SLOTS; }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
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
    @Override public void clearContent() { items.clear(); setChanged(); }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.aioterminalmod.robotic_constructor_workstation");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new RoboticConstructorMenu(containerId, playerInventory, this, this.dataAccess);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("StoredEnergy", storedEnergy);
        output.putInt("Progress", progress);
        output.putInt("MaxProgress", maxProgress);
        output.putBoolean("Crafting", crafting);
        ContainerHelper.saveAllItems(output.child("Items"), items);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.storedEnergy = Math.max(0, Math.min(MAX_ENERGY, input.getIntOr("StoredEnergy", 0)));
        this.progress = Math.max(0, input.getIntOr("Progress", 0));
        this.maxProgress = Math.max(1, input.getIntOr("MaxProgress", 240));
        this.crafting = input.getBooleanOr("Crafting", false);
        ContainerHelper.loadAllItems(input.childOrEmpty("Items"), items);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("StoredEnergy", storedEnergy);
        tag.putBoolean("Crafting", crafting);
        tag.putInt("Progress", progress);
        tag.putInt("MaxProgress", maxProgress);
        return tag;
    }
}
