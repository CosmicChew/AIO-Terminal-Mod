package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.item.EmptyCanisterItem;
import com.cosmicchew.terminalmod.item.MobCanisterItem;
import com.cosmicchew.terminalmod.item.MobCoreItem;
import com.cosmicchew.terminalmod.item.MobEssenceItem;
import com.cosmicchew.terminalmod.menu.CompressionMachineMenu;
import com.cosmicchew.terminalmod.mobgrind.MobGrindType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

public class CompressionMachineBlockEntity extends BlockEntity implements MenuProvider, Container {
    public static final int SLOT_CORE = 0;
    public static final int SLOT_CANISTER = 1;
    public static final int SLOT_OUTPUT = 2;
    public static final int TOTAL_SLOTS = 3;

    public static final int MODE_IDLE = 0;
    public static final int MODE_COMPRESS = 1;
    public static final int MODE_RECHARGE = 2;

    private final NonNullList<ItemStack> items = NonNullList.withSize(TOTAL_SLOTS, ItemStack.EMPTY);
    private int progress = 0;
    private int maxProgress = 60; // 3 seconds / 60 ticks default
    private int activeMode = MODE_IDLE;

    private final ContainerData dataAccess = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> progress;
                case 1 -> maxProgress;
                case 2 -> activeMode;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> progress = value;
                case 1 -> maxProgress = value;
                case 2 -> activeMode = value;
            }
        }

        @Override
        public int getCount() {
            return 3;
        }
    };

    public CompressionMachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.COMPRESSION_MACHINE_BLOCK_ENTITY.get(), pos, state);
        this.maxProgress = ServerConfig.getCompressionMachineTicks();
    }

    public ContainerData getDataAccess() {
        return dataAccess;
    }

    public int getProgress() {
        return progress;
    }

    public int getMaxProgress() {
        return maxProgress;
    }

    public void openMenu(Player player) {
        if (player instanceof net.neoforged.neoforge.common.extensions.IPlayerExtension neoforgePlayer) {
            CompoundTag syncTag = new CompoundTag();
            syncTag.putLong("BlockPos", getBlockPos().asLong());
            neoforgePlayer.openMenu(this, buffer -> buffer.writeNbt(syncTag));
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.aioterminalmod.compression_machine");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new CompressionMachineMenu(containerId, playerInventory, this, this.dataAccess);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CompressionMachineBlockEntity be) {
        ItemStack coreStack = be.getItem(SLOT_CORE);
        ItemStack canisterStack = be.getItem(SLOT_CANISTER);
        ItemStack outputStack = be.getItem(SLOT_OUTPUT);

        be.maxProgress = ServerConfig.getCompressionMachineTicks();

        if (coreStack.isEmpty() || canisterStack.isEmpty()) {
            if (be.progress > 0 || be.activeMode != MODE_IDLE) {
                be.progress = 0;
                be.activeMode = MODE_IDLE;
                be.setChanged();
            }
            return;
        }

        // Mode 1: Compress [Mob] Core + Empty Canister -> Sealed [Mob] Canister
        if (coreStack.getItem() instanceof MobCoreItem coreItem && canisterStack.getItem() instanceof EmptyCanisterItem) {
            net.minecraft.resources.Identifier entityId = MobCoreItem.getBoundEntityId(coreStack);
            if (entityId == null) return;
            ItemStack targetCanister = (coreItem.getMobType() != null && coreItem.getMobType().getCanisterItem() != null)
                    ? new ItemStack(coreItem.getMobType().getCanisterItem())
                    : com.cosmicchew.terminalmod.mobgrind.DynamicMobCatalog.createCanisterStack(entityId);

            if (!outputStack.isEmpty()) {
                if (!ItemStack.isSameItemSameComponents(outputStack, targetCanister) || outputStack.getCount() >= outputStack.getMaxStackSize()) {
                    be.activeMode = MODE_IDLE;
                    return;
                }
            }

            be.activeMode = MODE_COMPRESS;
            be.progress++;
            if (be.progress >= be.maxProgress) {
                be.progress = 0;

                // Consume inputs
                be.removeItem(SLOT_CORE, 1);
                be.removeItem(SLOT_CANISTER, 1);

                // Output filled canister
                if (outputStack.isEmpty()) {
                    be.setItem(SLOT_OUTPUT, targetCanister);
                } else {
                    outputStack.grow(1);
                }

                level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.8F, 0.9F);
                level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.5F, 1.3F);
            }
            be.setChanged();
            return;
        }

        // Mode 2: Recharge damaged/depleted [Mob] Canister with matching [Mob] Essence
        if (coreStack.getItem() instanceof MobEssenceItem && canisterStack.getItem() instanceof MobCanisterItem) {
            net.minecraft.resources.Identifier essenceEntityId = MobEssenceItem.getBoundEntityId(coreStack);
            net.minecraft.resources.Identifier canisterEntityId = MobCanisterItem.getBoundEntityId(canisterStack);
            if (essenceEntityId == null || !essenceEntityId.equals(canisterEntityId)
                    || !MobCanisterItem.isDamagedCanister(canisterStack) || !outputStack.isEmpty()) {
                if (be.progress > 0 || be.activeMode != MODE_IDLE) {
                    be.progress = 0;
                    be.activeMode = MODE_IDLE;
                    be.setChanged();
                }
                return;
            }

            be.activeMode = MODE_RECHARGE;
            be.progress++;
            if (be.progress >= be.maxProgress) {
                be.progress = 0;

                int maxDur = MobCanisterItem.getMaxDurability(canisterStack);
                int damageUsed = MobCanisterItem.getDamageUsed(canisterStack);
                int fullEssenceCost = Math.max(1, ServerConfig.getMobCanisterRechargeEssenceCost());
                double durPerEssence = (double) maxDur / (double) fullEssenceCost;
                int neededForFull = Math.max(1, (int) Math.ceil((double) damageUsed / durPerEssence));
                int essenceToConsume = Math.min(coreStack.getCount(), neededForFull);
                int durabilityToRestore = (essenceToConsume >= neededForFull)
                        ? damageUsed
                        : Math.max(1, (int) Math.ceil(essenceToConsume * durPerEssence));

                ItemStack recharged = canisterStack.copyWithCount(1);
                MobCanisterItem.restoreDurability(recharged, durabilityToRestore);

                be.removeItem(SLOT_CORE, essenceToConsume);
                be.removeItem(SLOT_CANISTER, 1);
                be.setItem(SLOT_OUTPUT, recharged);

                level.playSound(null, pos, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.7F, 1.15F);
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.9F, 1.25F);
            }
            be.setChanged();
            return;
        }

        if (be.progress > 0 || be.activeMode != MODE_IDLE) {
            be.progress = 0;
            be.activeMode = MODE_IDLE;
            be.setChanged();
        }
    }

    // --- Container ---

    @Override
    public int getContainerSize() {
        return TOTAL_SLOTS;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack s : items) {
            if (!s.isEmpty()) return false;
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return (slot >= 0 && slot < TOTAL_SLOTS) ? items.get(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        ItemStack result = ContainerHelper.removeItem(this.items, slot, count);
        if (!result.isEmpty()) setChanged();
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(this.items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot >= 0 && slot < TOTAL_SLOTS) {
            this.items.set(slot, stack);
            setChanged();
        }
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
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == SLOT_CORE) {
            return stack.getItem() instanceof MobCoreItem || stack.getItem() instanceof MobEssenceItem;
        }
        if (slot == SLOT_CANISTER) {
            return stack.getItem() instanceof EmptyCanisterItem
                    || (stack.getItem() instanceof MobCanisterItem && MobCanisterItem.isDamagedCanister(stack));
        }
        return false;
    }

    // --- Persistence ---

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items.clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("Items"), this.items);
        this.progress = input.getIntOr("Progress", 0);
        this.maxProgress = input.getIntOr("MaxProgress", 60);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output.child("Items"), this.items);
        output.putInt("Progress", progress);
        output.putInt("MaxProgress", maxProgress);
    }
}
