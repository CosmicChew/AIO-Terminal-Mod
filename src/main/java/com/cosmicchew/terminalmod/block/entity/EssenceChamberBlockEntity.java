package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.item.MobCoreItem;
import com.cosmicchew.terminalmod.item.MobEssenceItem;
import com.cosmicchew.terminalmod.menu.EssenceChamberMenu;
import com.cosmicchew.terminalmod.mobgrind.MobGrindType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jetbrains.annotations.Nullable;

public class EssenceChamberBlockEntity extends BlockEntity implements MenuProvider, Container {
    public static final int SLOT_ESSENCE = 0;
    public static final int SLOT_DROP = 1;
    public static final int SLOT_OUTPUT = 2;
    public static final int TOTAL_SLOTS = 3;

    public static final int ESSENCE_COST = 64;
    public static final int DROP_COST = 10;

    private final NonNullList<ItemStack> items = NonNullList.withSize(TOTAL_SLOTS, ItemStack.EMPTY);

    public EssenceChamberBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ESSENCE_CHAMBER_BLOCK_ENTITY.get(), pos, state);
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
        return Component.translatable("block.aioterminalmod.essence_chamber");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new EssenceChamberMenu(containerId, playerInventory, this);
    }

    public boolean canCraft(Player player) {
        ItemStack essenceStack = getItem(SLOT_ESSENCE);
        ItemStack dropStack = getItem(SLOT_DROP);
        ItemStack outStack = getItem(SLOT_OUTPUT);

        if (essenceStack.isEmpty() || dropStack.isEmpty()) return false;
        if (essenceStack.getCount() < ESSENCE_COST) return false;
        if (dropStack.getCount() < DROP_COST) return false;
        if (!(essenceStack.getItem() instanceof MobEssenceItem essenceItem)) return false;

        net.minecraft.resources.Identifier entityId = MobEssenceItem.getBoundEntityId(essenceStack);
        if (entityId == null) return false;
        net.minecraft.server.level.ServerLevel sl = level instanceof net.minecraft.server.level.ServerLevel s ? s : null;
        if (!com.cosmicchew.terminalmod.mobgrind.DynamicMobCatalog.matchesSignatureDrop(entityId, dropStack, sl)) {
            return false;
        }

        ItemStack targetCore = (essenceItem.getMobType() != null && essenceItem.getMobType().getCoreItem() != null)
                ? new ItemStack(essenceItem.getMobType().getCoreItem())
                : com.cosmicchew.terminalmod.mobgrind.DynamicMobCatalog.createCoreStack(entityId, 1);

        if (!outStack.isEmpty()) {
            if (!ItemStack.isSameItemSameComponents(outStack, targetCore)) return false;
            if (outStack.getCount() >= outStack.getMaxStackSize()) return false;
        }

        int xpCost = ServerConfig.getEssenceChamberXpCost();
        if (!player.isCreative() && player.experienceLevel < xpCost) {
            return false;
        }

        return true;
    }

    public boolean craft(Player player) {
        if (!canCraft(player)) return false;

        ItemStack essenceStack = getItem(SLOT_ESSENCE);
        ItemStack outStack = getItem(SLOT_OUTPUT);

        MobEssenceItem essenceItem = (MobEssenceItem) essenceStack.getItem();
        net.minecraft.resources.Identifier entityId = MobEssenceItem.getBoundEntityId(essenceStack);
        ItemStack targetCore = (essenceItem.getMobType() != null && essenceItem.getMobType().getCoreItem() != null)
                ? new ItemStack(essenceItem.getMobType().getCoreItem())
                : com.cosmicchew.terminalmod.mobgrind.DynamicMobCatalog.createCoreStack(entityId, 1);

        // Deduct XP
        int xpCost = ServerConfig.getEssenceChamberXpCost();
        if (!player.isCreative() && xpCost > 0) {
            player.giveExperienceLevels(-xpCost);
        }

        // Deduct inputs
        removeItem(SLOT_ESSENCE, ESSENCE_COST);
        removeItem(SLOT_DROP, DROP_COST);

        // Produce core
        if (outStack.isEmpty()) {
            setItem(SLOT_OUTPUT, targetCore);
        } else {
            outStack.grow(1);
        }

        if (level != null) {
            level.playSound(null, worldPosition, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, 1.2F);
            level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.6F, 1.5F);
        }
        setChanged();
        return true;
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
        if (slot == SLOT_ESSENCE) {
            return stack.getItem() instanceof MobEssenceItem;
        } else if (slot == SLOT_DROP) {
            return !(stack.getItem() instanceof MobEssenceItem) && !(stack.getItem() instanceof MobCoreItem);
        }
        return false;
    }

    // --- Persistence ---

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items.clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("Items"), this.items);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output.child("Items"), this.items);
    }
}
