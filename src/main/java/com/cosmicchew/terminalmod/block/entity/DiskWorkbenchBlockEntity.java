package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.item.DriveTier;
import com.cosmicchew.terminalmod.item.FluidDiskDriveItem;
import com.cosmicchew.terminalmod.item.ItemDiskDriveItem;
import com.cosmicchew.terminalmod.menu.DiskWorkbenchMenu;
import com.cosmicchew.terminalmod.storage.StoredFluidStack;
import com.cosmicchew.terminalmod.storage.StoredItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class DiskWorkbenchBlockEntity extends BlockEntity implements MenuProvider, Container {
    public static final int SLOT_ACTIVE = 0; // Source / Active Disk
    public static final int SLOT_TARGET = 1; // Target Disk
    public static final int TOTAL_SLOTS = 2;

    private final NonNullList<ItemStack> items = NonNullList.withSize(TOTAL_SLOTS, ItemStack.EMPTY);
    private int activeTab = 0; // 0 = Transfer, 1 = Partition & Tag Block, 2 = Purge Tool

    public DiskWorkbenchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DISK_WORKBENCH_BLOCK_ENTITY.get(), pos, state);
    }

    public int getActiveTab() {
        return activeTab;
    }

    public void setActiveTab(int tab) {
        this.activeTab = Math.max(0, Math.min(2, tab));
        setChanged();
    }

    public void openMenu(Player player) {
        if (player instanceof net.neoforged.neoforge.common.extensions.IPlayerExtension neoforgePlayer) {
            CompoundTag syncTag = new CompoundTag();
            syncTag.putLong("BlockPos", getBlockPos().asLong());
            syncTag.putInt("ActiveTab", activeTab);
            neoforgePlayer.openMenu(this, buffer -> buffer.writeNbt(syncTag));
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.aioterminalmod.disk_workbench");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new DiskWorkbenchMenu(containerId, playerInventory, this);
    }

    // --- Actions ---

    public void transferAll(ServerPlayer player) {
        ItemStack source = getItem(SLOT_ACTIVE);
        ItemStack target = getItem(SLOT_TARGET);

        if (source.isEmpty() || target.isEmpty()) return;

        // Item Drive to Item Drive
        if (source.getItem() instanceof ItemDiskDriveItem && target.getItem() instanceof ItemDiskDriveItem targetDrive) {
            var registries = level != null ? level.registryAccess() : null;
            if (registries == null) return;

            List<StoredItemStack> srcItems = new ArrayList<>(ItemDiskDriveItem.loadItems(registries, source));
            List<StoredItemStack> tgtItems = new ArrayList<>(ItemDiskDriveItem.loadItems(registries, target));

            int maxSlots = targetDrive.getMaxStorageSlots();
            long maxBytes = targetDrive.getTotalBytes();
            DriveTier targetTier = targetDrive.getTier();

            boolean changedAny = false;

            for (StoredItemStack srcEntry : srcItems) {
                if (srcEntry.isEmpty()) continue;
                ItemStack proto = srcEntry.getPrototype();

                // Respect Target Disk's partition & tag block filter rules
                if (!ItemDiskDriveItem.canAcceptItem(target, proto)) {
                    continue;
                }

                // Check if target already has this item
                StoredItemStack targetMatch = null;
                for (StoredItemStack tgtEntry : tgtItems) {
                    if (ItemStack.isSameItemSameComponents(tgtEntry.getPrototype(), proto)) {
                        targetMatch = tgtEntry;
                        break;
                    }
                }

                if (targetMatch != null) {
                    long toMove = srcEntry.getCount();
                    if (!targetTier.isCreative() && maxBytes > 0) {
                        long currentUsed = targetTier.calculateUsedBytes(tgtItems.size(), getTotalItemCount(tgtItems));
                        long spaceBytes = Math.max(0, maxBytes - currentUsed);
                        long maxAddable = spaceBytes * 8L;
                        toMove = Math.min(toMove, maxAddable);
                    }
                    if (toMove > 0) {
                        targetMatch.setCount(targetMatch.getCount() + toMove);
                        srcEntry.setCount(srcEntry.getCount() - toMove);
                        changedAny = true;
                    }
                } else if (targetItemsCanAcceptNewType(tgtItems, maxSlots)) {
                    long toMove = srcEntry.getCount();
                    if (!targetTier.isCreative() && maxBytes > 0) {
                        long currentUsed = targetTier.calculateUsedBytes(tgtItems.size() + 1, getTotalItemCount(tgtItems));
                        long spaceBytes = Math.max(0, maxBytes - currentUsed);
                        long maxAddable = spaceBytes * 8L;
                        toMove = Math.min(toMove, maxAddable);
                    }
                    if (toMove > 0) {
                        tgtItems.add(new StoredItemStack(tgtItems.size(), proto.copyWithCount(1), toMove));
                        srcEntry.setCount(srcEntry.getCount() - toMove);
                        changedAny = true;
                    }
                }
            }

            if (changedAny) {
                srcItems.removeIf(StoredItemStack::isEmpty);
                ItemDiskDriveItem.saveItems(registries, source, srcItems);
                ItemDiskDriveItem.saveItems(registries, target, tgtItems);
                setChanged();
                if (level != null) {
                    level.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.6F, 1.6F);
                }
            }
        }
        // Fluid Drive to Fluid Drive
        else if (source.getItem() instanceof FluidDiskDriveItem && target.getItem() instanceof FluidDiskDriveItem targetDrive) {
            List<StoredFluidStack> srcFluids = new ArrayList<>(FluidDiskDriveItem.loadFluids(source));
            List<StoredFluidStack> tgtFluids = new ArrayList<>(FluidDiskDriveItem.loadFluids(target));

            int maxSlots = targetDrive.getMaxStorageSlots();
            long maxBytes = targetDrive.getTotalBytes();
            DriveTier targetTier = targetDrive.getTier();

            boolean changedAny = false;

            for (StoredFluidStack srcEntry : srcFluids) {
                if (srcEntry.isEmpty()) continue;
                net.minecraft.world.level.material.Fluid fluid = srcEntry.getFluid();

                StoredFluidStack targetMatch = null;
                for (StoredFluidStack tgtEntry : tgtFluids) {
                    if (tgtEntry.getFluid() == fluid) {
                        targetMatch = tgtEntry;
                        break;
                    }
                }

                if (targetMatch != null) {
                    long toMove = srcEntry.getAmount();
                    if (!targetTier.isCreative() && maxBytes > 0) {
                        long currentUsed = targetTier.calculateUsedBytes(tgtFluids.size(), getTotalFluidMillibuckets(tgtFluids) / 1000L);
                        long spaceBytes = Math.max(0, maxBytes - currentUsed);
                        long maxAddable = spaceBytes * 8000L;
                        toMove = Math.min(toMove, maxAddable);
                    }
                    if (toMove > 0) {
                        targetMatch.setAmount(targetMatch.getAmount() + toMove);
                        srcEntry.setAmount(srcEntry.getAmount() - toMove);
                        changedAny = true;
                    }
                } else if (tgtFluids.size() < maxSlots) {
                    long toMove = srcEntry.getAmount();
                    if (!targetTier.isCreative() && maxBytes > 0) {
                        long currentUsed = targetTier.calculateUsedBytes(tgtFluids.size() + 1, getTotalFluidMillibuckets(tgtFluids) / 1000L);
                        long spaceBytes = Math.max(0, maxBytes - currentUsed);
                        long maxAddable = spaceBytes * 8000L;
                        toMove = Math.min(toMove, maxAddable);
                    }
                    if (toMove > 0) {
                        tgtFluids.add(new StoredFluidStack(tgtFluids.size(), fluid, toMove));
                        srcEntry.setAmount(srcEntry.getAmount() - toMove);
                        changedAny = true;
                    }
                }
            }

                if (changedAny) {
                    srcFluids.removeIf(StoredFluidStack::isEmpty);
                    FluidDiskDriveItem.saveFluids(source, srcFluids);
                    FluidDiskDriveItem.saveFluids(target, tgtFluids);
                    setChanged();
                    if (level != null) {
                        level.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.6F, 1.6F);
                    }
                }
            }
            // Power Bank Drive to Power Bank Drive
            else if (source.getItem() instanceof com.cosmicchew.terminalmod.item.PowerBankDriveItem srcPower
                    && target.getItem() instanceof com.cosmicchew.terminalmod.item.PowerBankDriveItem tgtPower) {
                if (!tgtPower.getTier().isCreative()) {
                    long srcEnergy = com.cosmicchew.terminalmod.item.PowerBankDriveItem.getStoredEnergy(source);
                    long tgtEnergy = com.cosmicchew.terminalmod.item.PowerBankDriveItem.getStoredEnergy(target);
                    long space = Math.max(0L, tgtPower.getCapacity() - tgtEnergy);
                    long toMove = Math.min(srcEnergy, space);
                    if (toMove > 0) {
                        com.cosmicchew.terminalmod.item.PowerBankDriveItem.setStoredEnergy(target, tgtEnergy + toMove);
                        if (!srcPower.getTier().isCreative()) {
                            com.cosmicchew.terminalmod.item.PowerBankDriveItem.setStoredEnergy(source, srcEnergy - toMove);
                        }
                        setChanged();
                        if (level != null) {
                            level.playSound(null, worldPosition, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.6F, 1.6F);
                        }
                    }
                }
            }
        }

    private boolean targetItemsCanAcceptNewType(List<StoredItemStack> items, int maxSlots) {
        return items.size() < maxSlots;
    }

    private long getTotalItemCount(List<StoredItemStack> items) {
        long count = 0;
        for (StoredItemStack item : items) count += item.getCount();
        return count;
    }

    private long getTotalFluidMillibuckets(List<StoredFluidStack> fluids) {
        long count = 0;
        for (StoredFluidStack fluid : fluids) count += fluid.getAmount();
        return count;
    }

    public void setFilterMode(ItemDiskDriveItem.FilterMode mode) {
        ItemStack active = getItem(SLOT_ACTIVE);
        if (active.getItem() instanceof ItemDiskDriveItem) {
            ItemDiskDriveItem.setFilterMode(active, mode);
            setChanged();
        }
    }

    public void addRule(String rule) {
        if (rule == null || rule.isBlank()) return;
        var registries = level != null ? level.registryAccess() : null;
        if (!ItemDiskDriveItem.isValidRule(rule, registries)) return;

        ItemStack active = getItem(SLOT_ACTIVE);
        if (active.getItem() instanceof ItemDiskDriveItem) {
            String clean = rule.trim();
            if (clean.startsWith("@")) {
                List<String> mods = new ArrayList<>(ItemDiskDriveItem.getModFilters(active));
                String mod = clean.substring(1).trim().toLowerCase();
                if (!mods.contains(mod)) {
                    mods.add(mod);
                    ItemDiskDriveItem.setModFilters(active, mods);
                }
            } else {
                List<String> tags = new ArrayList<>(ItemDiskDriveItem.getTagFilters(active));
                String withHash = clean.startsWith("#") ? clean : "#" + clean;
                String withoutHash = clean.startsWith("#") ? clean.substring(1) : clean;
                if (!tags.contains(clean) && !tags.contains(withHash) && !tags.contains(withoutHash)) {
                    tags.add(clean);
                    ItemDiskDriveItem.setTagFilters(active, tags);
                }
            }
            // Auto switch mode to WHITELIST if NONE
            if (ItemDiskDriveItem.getFilterMode(active) == ItemDiskDriveItem.FilterMode.NONE) {
                ItemDiskDriveItem.setFilterMode(active, ItemDiskDriveItem.FilterMode.WHITELIST);
            }
            setChanged();
        }
    }

    public void removeRule(String rule) {
        if (rule == null || rule.isBlank()) return;
        ItemStack active = getItem(SLOT_ACTIVE);
        if (active.getItem() instanceof ItemDiskDriveItem) {
            String clean = rule.trim();
            if (clean.startsWith("@")) {
                String mod = clean.substring(1).trim().toLowerCase();
                List<String> mods = new ArrayList<>(ItemDiskDriveItem.getModFilters(active));
                mods.remove(mod);
                mods.remove("@" + mod);
                ItemDiskDriveItem.setModFilters(active, mods);
            } else {
                List<String> tags = new ArrayList<>(ItemDiskDriveItem.getTagFilters(active));
                String withHash = clean.startsWith("#") ? clean : "#" + clean;
                String withoutHash = clean.startsWith("#") ? clean.substring(1) : clean;
                tags.remove(clean);
                tags.remove(withHash);
                tags.remove(withoutHash);
                ItemDiskDriveItem.setTagFilters(active, tags);
            }
            setChanged();
        }
    }

    public void toggleBlockUnstackableNbt() {
        ItemStack active = getItem(SLOT_ACTIVE);
        if (active.getItem() instanceof ItemDiskDriveItem) {
            boolean current = ItemDiskDriveItem.isBlockUnstackableNbt(active);
            ItemDiskDriveItem.setBlockUnstackableNbt(active, !current);
            setChanged();
        }
    }

    public void copyFromDiskContents() {
        ItemStack active = getItem(SLOT_ACTIVE);
        if (active.getItem() instanceof ItemDiskDriveItem && level != null) {
            List<StoredItemStack> stored = ItemDiskDriveItem.loadItems(level.registryAccess(), active);
            if (stored.isEmpty()) return;

            List<String> tags = new ArrayList<>(ItemDiskDriveItem.getTagFilters(active));

            for (StoredItemStack entry : stored) {
                ItemStack proto = entry.getPrototype();
                // Check common tag categories
                String[] candidateTags = new String[]{
                        "#c:ores", "#c:ingots", "#c:gems", "#c:raw_materials",
                        "#c:crops", "#c:foods", "#c:seeds", "#c:dusts", "#c:storage_blocks",
                        "#minecraft:logs", "#minecraft:planks", "#c:tools", "#c:armor"
                };
                boolean matchedAny = false;
                for (String cand : candidateTags) {
                    if (ItemDiskDriveItem.matchesTag(proto, cand)) {
                        String withHash = cand.startsWith("#") ? cand : "#" + cand;
                        String withoutHash = cand.startsWith("#") ? cand.substring(1) : cand;
                        if (!tags.contains(cand) && !tags.contains(withHash) && !tags.contains(withoutHash)) {
                            tags.add(cand);
                        }
                        matchedAny = true;
                    }
                }
                if (!matchedAny) {
                    Identifier id = BuiltInRegistries.ITEM.getKey(proto.getItem());
                    if (id != null) {
                        String mod = id.getNamespace();
                        List<String> mods = new ArrayList<>(ItemDiskDriveItem.getModFilters(active));
                        if (!mods.contains(mod)) {
                            mods.add(mod);
                            ItemDiskDriveItem.setModFilters(active, mods);
                        }
                    }
                }
            }

            ItemDiskDriveItem.setTagFilters(active, tags);
            if (ItemDiskDriveItem.getFilterMode(active) == ItemDiskDriveItem.FilterMode.NONE) {
                ItemDiskDriveItem.setFilterMode(active, ItemDiskDriveItem.FilterMode.WHITELIST);
            }
            setChanged();
        }
    }

    public void purgeSelected(ItemStack prototype) {
        if (prototype.isEmpty() || level == null) return;
        ItemStack active = getItem(SLOT_ACTIVE);
        if (active.getItem() instanceof ItemDiskDriveItem) {
            var registries = level.registryAccess();
            List<StoredItemStack> stored = new ArrayList<>(ItemDiskDriveItem.loadItems(registries, active));
            stored.removeIf(s -> ItemStack.isSameItemSameComponents(s.getPrototype(), prototype));
            ItemDiskDriveItem.saveItems(registries, active, stored);
            setChanged();
            level.playSound(null, worldPosition, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 1.2F);
        }
    }

    public void ejectSelected(ServerPlayer player, ItemStack prototype) {
        if (prototype.isEmpty() || level == null) return;
        ItemStack active = getItem(SLOT_ACTIVE);
        if (active.getItem() instanceof ItemDiskDriveItem) {
            var registries = level.registryAccess();
            List<StoredItemStack> stored = new ArrayList<>(ItemDiskDriveItem.loadItems(registries, active));

            StoredItemStack match = null;
            for (StoredItemStack s : stored) {
                if (ItemStack.isSameItemSameComponents(s.getPrototype(), prototype)) {
                    match = s;
                    break;
                }
            }

            if (match != null && match.getCount() > 0) {
                int ejectAmount = (int) Math.min(match.getCount(), prototype.getMaxStackSize());
                ItemStack toEject = prototype.copyWithCount(ejectAmount);

                // 1. Try adjacent inventories
                ItemStack remainder = divertToAdjacent(toEject);
                // 2. Try player inventory
                if (!remainder.isEmpty() && player != null) {
                    if (player.getInventory().add(remainder)) {
                        remainder = ItemStack.EMPTY;
                    }
                }
                // 3. Drop in world
                if (!remainder.isEmpty() && player != null) {
                    player.drop(remainder, false);
                }

                int actualEjected = ejectAmount - remainder.getCount();
                if (actualEjected > 0) {
                    match.setCount(match.getCount() - actualEjected);
                    stored.removeIf(StoredItemStack::isEmpty);
                    ItemDiskDriveItem.saveItems(registries, active, stored);
                    setChanged();
                    level.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.5F, 1.2F);
                }
            }
        }
    }

    public void purgeNonMatching(ServerPlayer player) {
        if (level == null) return;
        ItemStack active = getItem(SLOT_ACTIVE);
        if (active.getItem() instanceof ItemDiskDriveItem) {
            var registries = level.registryAccess();
            List<StoredItemStack> stored = new ArrayList<>(ItemDiskDriveItem.loadItems(registries, active));
            List<StoredItemStack> kept = new ArrayList<>();
            boolean purgedAny = false;

            for (StoredItemStack s : stored) {
                if (ItemDiskDriveItem.canAcceptItem(active, s.getPrototype())) {
                    kept.add(s);
                } else {
                    // Violates rules: eject to adjacent/player or void!
                    int ejectCount = (int) Math.min(s.getCount(), s.getPrototype().getMaxStackSize());
                    ItemStack toEject = s.getPrototype().copyWithCount(ejectCount);
                    ItemStack rem = divertToAdjacent(toEject);
                    if (!rem.isEmpty() && player != null) {
                        if (!player.getInventory().add(rem)) {
                            // Void if no space
                        }
                    }
                    purgedAny = true;
                }
            }

            if (purgedAny) {
                ItemDiskDriveItem.saveItems(registries, active, kept);
                setChanged();
                level.playSound(null, worldPosition, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 1.0F);
            }
        }
    }

    @SuppressWarnings("deprecation")
    private ItemStack divertToAdjacent(ItemStack stack) {
        if (stack.isEmpty() || level == null) return stack;
        ItemStack rem = stack.copy();
        net.neoforged.neoforge.transfer.transaction.TransactionContext parent =
                net.neoforged.neoforge.transfer.transaction.Transaction.getLifecycle() == net.neoforged.neoforge.transfer.transaction.Transaction.Lifecycle.OPEN
                        ? net.neoforged.neoforge.transfer.transaction.Transaction.getCurrentOpenedTransaction()
                        : null;
        try (net.neoforged.neoforge.transfer.transaction.Transaction tx = net.neoforged.neoforge.transfer.transaction.Transaction.open(parent)) {
            for (Direction dir : Direction.values()) {
                BlockPos neighbor = worldPosition.relative(dir);
                var resHandler = level.getCapability(Capabilities.Item.BLOCK, neighbor, dir.getOpposite());
                if (resHandler == null) {
                    BlockEntity neighborBe = level.getBlockEntity(neighbor);
                    if (neighborBe instanceof net.minecraft.world.WorldlyContainer worldly) {
                        resHandler = new net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper(worldly, dir.getOpposite());
                    } else if (neighborBe instanceof Container c) {
                        resHandler = net.neoforged.neoforge.transfer.item.VanillaContainerWrapper.of(c);
                    }
                }
                if (resHandler != null) {
                    int inserted = resHandler.insert(net.neoforged.neoforge.transfer.item.ItemResource.of(rem), rem.getCount(), tx);
                    if (inserted > 0) {
                        rem.shrink(inserted);
                    }
                    if (rem.isEmpty()) break;
                }
            }
            if (rem.getCount() != stack.getCount()) {
                tx.commit();
            }
        }
        return rem.isEmpty() ? ItemStack.EMPTY : rem;
    }

    // --- Container Implementation ---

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
        return com.cosmicchew.terminalmod.menu.slot.DriveSlot.isDriveItem(stack);
    }

    // --- Persistence ---

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.items.clear();
        ContainerHelper.loadAllItems(input.childOrEmpty("Items"), this.items);
        this.activeTab = input.getIntOr("ActiveTab", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output.child("Items"), this.items);
        output.putInt("ActiveTab", activeTab);
    }
}
