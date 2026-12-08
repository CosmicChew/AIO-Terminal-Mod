package com.cosmicchew.terminalmod.block.entity;

import com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat;
import java.util.LinkedHashMap;
import java.util.UUID;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.item.FarmChipItem;
import com.cosmicchew.terminalmod.item.FarmType;
import com.cosmicchew.terminalmod.item.FluidDiskDriveItem;
import com.cosmicchew.terminalmod.item.ItemDiskDriveItem;
import com.cosmicchew.terminalmod.item.TerminalItem;
import com.cosmicchew.terminalmod.item.UpgradeCardItem;
import com.cosmicchew.terminalmod.item.UpgradeType;
import com.cosmicchew.terminalmod.item.WirelessCardItem;
import com.cosmicchew.terminalmod.menu.LeftPanel;
import com.cosmicchew.terminalmod.menu.TerminalHeight;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import com.cosmicchew.terminalmod.security.AccessEntry;
import com.cosmicchew.terminalmod.security.AccessRole;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import com.cosmicchew.terminalmod.security.SecurityMode;
import com.cosmicchew.terminalmod.storage.StoredItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public class TerminalBlockEntity extends BlockEntity implements MenuProvider, WorldlyContainer {
    public static final int MAX_ENERGY = 100_000;
    public static final int MAX_RECEIVE = 2_000;
    public static final int MAX_EXTRACT = 2_000;

    private int storedEnergy = 0;
    private boolean wirelessChargingActive = false;
    private int lastWirelessChargeRate = 0;
    private long lastWirelessChargeTick = 0;

    public void recordWirelessCharging(int rate, long tick) {
        this.wirelessChargingActive = true;
        this.lastWirelessChargeRate = rate;
        this.lastWirelessChargeTick = tick;
    }

    public boolean isWirelessChargingActive(long currentTick) {
        if (wirelessChargingActive && (currentTick - lastWirelessChargeTick <= 40)) {
            return true;
        }
        wirelessChargingActive = false;
        return false;
    }

    public int getLastWirelessChargeRate() {
        return lastWirelessChargeRate;
    }

    public boolean isCreative() {
        if (this.level == null) return false;
        Block block = getBlockState().getBlock();
        return block instanceof com.cosmicchew.terminalmod.block.CreativeTerminalBlock
                || (com.cosmicchew.terminalmod.init.ModBlocks.CREATIVE_TERMINAL != null && getBlockState().is(com.cosmicchew.terminalmod.init.ModBlocks.CREATIVE_TERMINAL.get()));
    }

    public void ensureCreativeDefaults() {
        if (!isCreative()) return;

        // 1. Storage Drives
        if (driveContainer.getItem(0).isEmpty()) {
            ItemStack creativeDrive = (this.level != null)
                    ? ItemDiskDriveItem.createStockedCreativeDriveStack(this.level.registryAccess())
                    : new ItemStack(com.cosmicchew.terminalmod.init.ModItems.CREATIVE_ITEM_DRIVE.get());
            driveContainer.setItem(0, creativeDrive);
        }
        if (driveContainer.getItem(1).isEmpty()) {
            driveContainer.setItem(1, com.cosmicchew.terminalmod.item.FluidDiskDriveItem.createStockedCreativeFluidDriveStack());
        }

        // 2. Core Module & Expansion Cards
        if (modularCardContainer.getItem(0).isEmpty()) {
            modularCardContainer.setItem(0, new ItemStack(com.cosmicchew.terminalmod.init.ModItems.MODULAR_CARD.get()));
        }
        if (tradingHallContainer.getItem(0).isEmpty()) {
            tradingHallContainer.setItem(0, new ItemStack(com.cosmicchew.terminalmod.init.ModItems.TRADING_HALL_CARD.get()));
        }
        if (farmChipContainer.getItem(0).isEmpty()) {
            farmChipContainer.setItem(0, new ItemStack(com.cosmicchew.terminalmod.init.ModItems.MODULAR_HARVEST_CARD.get()));
        }
        if (ranchCardContainer.getItem(0).isEmpty()) {
            ranchCardContainer.setItem(0, new ItemStack(com.cosmicchew.terminalmod.init.ModItems.MODULAR_RANCHING_CARD.get()));
        }
        if (wirelessSlot.getItem(0).isEmpty()) {
            wirelessSlot.setItem(0, new ItemStack(com.cosmicchew.terminalmod.init.ModItems.WIRELESS_UPGRADE_CARD.get()));
        }
        if (mobGrindModuleContainer.getItem(0).isEmpty()) {
            mobGrindModuleContainer.setItem(0, new ItemStack(com.cosmicchew.terminalmod.init.ModItems.MOB_GRIND_MODULE.get()));
        }

        // 3. Workstation & System Upgrades (12 slots)
        net.minecraft.world.item.Item[] upgradeCards = new net.minecraft.world.item.Item[] {
                com.cosmicchew.terminalmod.init.ModItems.SMELTER_UPGRADE_CARD.get(),
                com.cosmicchew.terminalmod.init.ModItems.BREWING_UPGRADE_CARD.get(),
                com.cosmicchew.terminalmod.init.ModItems.ANVIL_UPGRADE_CARD.get(),
                com.cosmicchew.terminalmod.init.ModItems.STONECUTTER_UPGRADE_CARD.get(),
                com.cosmicchew.terminalmod.init.ModItems.ENCHANTING_UPGRADE_CARD.get(),
                com.cosmicchew.terminalmod.init.ModItems.AUTOCRAFTING_UPGRADE_CARD.get(),
                com.cosmicchew.terminalmod.init.ModItems.CARTOGRAPHY_UPGRADE_CARD.get(),
                com.cosmicchew.terminalmod.init.ModItems.MAGNET_UPGRADE_CARD.get(),
                com.cosmicchew.terminalmod.init.ModItems.BLOCK_MAGNET_UPGRADE_CARD.get(),
                com.cosmicchew.terminalmod.init.ModItems.GRINDSTONE_UPGRADE_CARD.get(),
                com.cosmicchew.terminalmod.init.ModItems.SMITHING_UPGRADE_CARD.get(),
                com.cosmicchew.terminalmod.init.ModItems.WIRELESS_UPGRADE_CARD.get()
        };
        for (int i = 0; i < Math.min(12, upgradeCards.length); i++) {
            if (upgradeContainer.getItem(i).isEmpty()) {
                upgradeContainer.setItem(i, new ItemStack(upgradeCards[i]));
            }
        }

        // 4. All 28 Agriculture Farm & Forest Chips
        net.minecraft.world.item.Item[] farmChips = new net.minecraft.world.item.Item[] {
                com.cosmicchew.terminalmod.init.ModItems.WHEAT_FARM_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.CARROT_FARM_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.POTATO_FARM_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.PUMPKIN_FARM_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.WATERMELON_FARM_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.BEETROOT_FARM_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.SUGAR_CANE_FARM_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.CACTUS_FARM_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.BAMBOO_FARM_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.SWEET_BERRY_FARM_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.COCOA_FARM_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.KELP_FARM_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.GLOW_BERRY_FARM_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.TORCHFLOWER_FARM_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.NETHER_WART_FARM_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.RED_MUSHROOM_FARM_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.BROWN_MUSHROOM_FARM_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.CRIMSON_FUNGUS_FARM_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.WARPED_FUNGUS_FARM_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.OAK_FOREST_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.BIRCH_FOREST_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.SPRUCE_FOREST_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.JUNGLE_FOREST_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.ACACIA_FOREST_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.DARK_OAK_FOREST_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.CHERRY_FOREST_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.MANGROVE_FOREST_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.PALE_OAK_FOREST_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.INDUSTRIAL_HEMP_FARM_CHIP.get(),
                com.cosmicchew.terminalmod.init.ModItems.MULBERRY_FARM_CHIP.get()
        };
        for (int i = 0; i < Math.min(AGRICULTURE_SLOTS_COUNT, farmChips.length); i++) {
            if (agricultureContainer.getItem(i).isEmpty()) {
                agricultureContainer.setItem(i, new ItemStack(farmChips[i]));
            }
        }

        this.storedEnergy = getMaxEnergy();
        setChanged();
    }

    public int getStoredEnergy() {
        if (isCreative()) return getMaxEnergy();
        return storedEnergy;
    }

    public void setStoredEnergy(int energy) {
        if (isCreative()) return;
        this.storedEnergy = Math.max(0, Math.min(getMaxEnergy(), energy));
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public int getMaxEnergy() {
        if (isCreative()) return 100_000_000;
        return com.cosmicchew.terminalmod.config.ServerConfig.getTerminalMaxEnergy();
    }

    // AE2-Style Global Tag Blocking & External Diversion
    private boolean globalTagBlockEnabled = false;
    private boolean globalBlockUnstackableNbt = false;
    private final Set<String> globalBlockedTags = new java.util.LinkedHashSet<>();

    public boolean isGlobalTagBlockEnabled() {
        return globalTagBlockEnabled;
    }

    public void setGlobalTagBlockEnabled(boolean enabled) {
        this.globalTagBlockEnabled = enabled;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public boolean isGlobalBlockUnstackableNbt() {
        return globalBlockUnstackableNbt;
    }

    public void setGlobalBlockUnstackableNbt(boolean block) {
        this.globalBlockUnstackableNbt = block;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public Set<String> getGlobalBlockedTags() {
        return Collections.unmodifiableSet(globalBlockedTags);
    }

    public boolean toggleGlobalTag(String tag) {
        if (tag == null || tag.isBlank()) return false;
        String clean = tag.trim();
        boolean active;
        if (globalBlockedTags.contains(clean)) {
            globalBlockedTags.remove(clean);
            active = false;
        } else {
            globalBlockedTags.add(clean);
            active = true;
        }
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        return active;
    }

    public void setGlobalTag(String tag, boolean active) {
        if (tag == null || tag.isBlank()) return;
        String clean = tag.trim();
        if (active) {
            globalBlockedTags.add(clean);
        } else {
            globalBlockedTags.remove(clean);
        }
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public boolean isGlobalTagBlocked(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (!globalTagBlockEnabled) return false;

        if (globalBlockUnstackableNbt && ItemDiskDriveItem.isUnstackableOrNbtHeavy(stack)) {
            return true;
        }
        for (String tag : globalBlockedTags) {
            if (ItemDiskDriveItem.matchesTag(stack, tag)) {
                return true;
            }
        }
        return false;
    }

    public ItemStack divertToAdjacentInventories(ItemStack stack, boolean simulate) {
        return divertToAdjacentInventories(stack, simulate, null);
    }

    @SuppressWarnings("deprecation")
    public ItemStack divertToAdjacentInventories(ItemStack stack, boolean simulate, @Nullable net.neoforged.neoforge.transfer.transaction.TransactionContext tx) {
        if (stack.isEmpty() || level == null) return stack;
        ItemStack remaining = stack.copy();

        net.neoforged.neoforge.transfer.transaction.TransactionContext parent = tx;
        if (parent == null && net.neoforged.neoforge.transfer.transaction.Transaction.getLifecycle() == net.neoforged.neoforge.transfer.transaction.Transaction.Lifecycle.OPEN) {
            parent = net.neoforged.neoforge.transfer.transaction.Transaction.getCurrentOpenedTransaction();
        }

        try (net.neoforged.neoforge.transfer.transaction.Transaction nested = net.neoforged.neoforge.transfer.transaction.Transaction.open(parent)) {
            for (Direction dir : Direction.values()) {
                BlockPos neighborPos = worldPosition.relative(dir);
                var resHandler = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, neighborPos, dir.getOpposite());
                if (resHandler == null) {
                    BlockEntity neighborBe = level.getBlockEntity(neighborPos);
                    if (neighborBe instanceof WorldlyContainer worldly) {
                        resHandler = new net.neoforged.neoforge.transfer.item.WorldlyContainerWrapper(worldly, dir.getOpposite());
                    } else if (neighborBe instanceof Container c) {
                        resHandler = net.neoforged.neoforge.transfer.item.VanillaContainerWrapper.of(c);
                    }
                }
                if (resHandler != null) {
                    net.neoforged.neoforge.transfer.item.ItemResource resource = net.neoforged.neoforge.transfer.item.ItemResource.of(remaining);
                    int inserted = resHandler.insert(resource, remaining.getCount(), nested);
                    if (inserted > 0) {
                        remaining.shrink(inserted);
                    }
                    if (remaining.isEmpty()) {
                        break;
                    }
                }
            }
            if (!simulate && remaining.getCount() != stack.getCount()) {
                nested.commit();
            }
        }
        return remaining.isEmpty() ? ItemStack.EMPTY : remaining;
    }

    public boolean hasPower() {
        if (isCreative()) return true;
        if (!com.cosmicchew.terminalmod.config.ServerConfig.isRequirePower()) return true;
        return getTotalEnergyStored() > 0;
    }

    public void consumeEnergy(int amount) {
        if (isCreative()) return;
        if (!com.cosmicchew.terminalmod.config.ServerConfig.isRequirePower() || amount <= 0) return;
        if (this.storedEnergy >= amount) {
            this.storedEnergy -= amount;
        } else {
            int needed = amount - this.storedEnergy;
            this.storedEnergy = 0;
            extractEnergyFromNetwork(needed, false);
        }
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public void consumeOperationEnergy() {
        if (isCreative()) return;
        consumeEnergy(com.cosmicchew.terminalmod.config.ServerConfig.getTerminalOperationCost());
    }

    public void receiveEnergy(int amount) {
        if (amount <= 0 || isCreative()) return;
        insertEnergyToNetwork(amount, false);
    }

    public long getTotalEnergyStored() {
        if (isCreative()) return 100_000_000L;
        long total = (long) this.storedEnergy;
        for (AvailableDrive d : getAllPowerBankDrives()) {
            if (d.drive().getItem() instanceof com.cosmicchew.terminalmod.item.PowerBankDriveItem driveItem) {
                if (driveItem.getTier().isCreative()) return Long.MAX_VALUE;
                total += com.cosmicchew.terminalmod.item.PowerBankDriveItem.getStoredEnergy(d.drive());
            }
        }
        return total;
    }

    public long getTotalEnergyCapacity() {
        if (isCreative()) return 100_000_000L;
        long total = (long) getMaxEnergy();
        for (AvailableDrive d : getAllPowerBankDrives()) {
            if (d.drive().getItem() instanceof com.cosmicchew.terminalmod.item.PowerBankDriveItem driveItem) {
                if (driveItem.getTier().isCreative()) return Long.MAX_VALUE;
                total += driveItem.getCapacity();
            }
        }
        return total;
    }

    public int insertEnergyToNetwork(int amount, boolean simulate) {
        if (amount <= 0) return 0;
        if (isCreative()) return amount;

        int remaining = amount;
        int inserted = 0;

        // 1. Fill internal buffer first
        int space = getMaxEnergy() - this.storedEnergy;
        int toBuffer = Math.min(remaining, Math.max(0, space));
        if (toBuffer > 0) {
            if (!simulate) {
                this.storedEnergy += toBuffer;
            }
            inserted += toBuffer;
            remaining -= toBuffer;
        }

        // 2. Fill installed Power Bank Drives in priority order
        if (remaining > 0) {
            for (AvailableDrive d : getAllPowerBankDrives()) {
                if (remaining <= 0) break;
                if (d.drive().getItem() instanceof com.cosmicchew.terminalmod.item.PowerBankDriveItem driveItem) {
                    if (driveItem.getTier().isCreative()) {
                        inserted = amount;
                        remaining = 0;
                        break;
                    }
                    long cap = driveItem.getCapacity();
                    long current = com.cosmicchew.terminalmod.item.PowerBankDriveItem.getStoredEnergy(d.drive());
                    long driveSpace = Math.max(0L, cap - current);
                    int maxRate = driveItem.getTransferRate();
                    int toAdd = (int) Math.min((long) remaining, Math.min(driveSpace, (long) maxRate));
                    if (toAdd > 0) {
                        if (!simulate) {
                            com.cosmicchew.terminalmod.item.PowerBankDriveItem.setStoredEnergy(d.drive(), current + toAdd);
                            d.saver().accept(d.drive());
                            d.markDirty().run();
                        }
                        inserted += toAdd;
                        remaining -= toAdd;
                    }
                }
            }
        }

        if (!simulate && inserted > 0) {
            setChanged();
            if (level != null && !level.isClientSide()) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }

        return inserted;
    }

    public int extractEnergyFromPowerBanks(int amount, boolean simulate) {
        if (amount <= 0) return 0;
        if (isCreative()) return amount;

        int remaining = amount;
        int extracted = 0;

        for (AvailableDrive d : getAllPowerBankDrives()) {
            if (remaining <= 0) break;
            if (d.drive().getItem() instanceof com.cosmicchew.terminalmod.item.PowerBankDriveItem driveItem) {
                if (driveItem.getTier().isCreative()) {
                    extracted = amount;
                    remaining = 0;
                    break;
                }
                long current = com.cosmicchew.terminalmod.item.PowerBankDriveItem.getStoredEnergy(d.drive());
                int maxRate = driveItem.getTransferRate();
                int toTake = (int) Math.min((long) remaining, Math.min(current, (long) maxRate));
                if (toTake > 0) {
                    if (!simulate) {
                        com.cosmicchew.terminalmod.item.PowerBankDriveItem.setStoredEnergy(d.drive(), current - toTake);
                        d.saver().accept(d.drive());
                        d.markDirty().run();
                    }
                    extracted += toTake;
                    remaining -= toTake;
                }
            }
        }

        if (!simulate && extracted > 0) {
            setChanged();
            if (level != null && !level.isClientSide()) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }

        return extracted;
    }

    public int extractEnergyFromNetwork(int amount, boolean simulate) {
        if (amount <= 0) return 0;
        if (isCreative()) return amount;

        int remaining = amount;
        int extracted = 0;

        // 1. Draw from Power Bank Drives first (keeping internal buffer for base operations)
        int fromDrives = extractEnergyFromPowerBanks(remaining, simulate);
        extracted += fromDrives;
        remaining -= fromDrives;

        // 2. Draw from internal buffer if needed
        if (remaining > 0 && this.storedEnergy > 0) {
            int toBuffer = Math.min(remaining, this.storedEnergy);
            if (!simulate) {
                this.storedEnergy -= toBuffer;
                setChanged();
                if (level != null && !level.isClientSide()) {
                    level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                }
            }
            extracted += toBuffer;
            remaining -= toBuffer;
        }

        return extracted;
    }

    // Track last tick FE was received per face (plus re-entrancy guard) to prevent push/pull feedback loops
    private final long[] lastEnergyReceivedTick = new long[]{-100L, -100L, -100L, -100L, -100L, -100L};
    private boolean pushingEnergy = false;
    private final net.neoforged.neoforge.transfer.energy.EnergyHandler[] sidedEnergyHandlers =
            new net.neoforged.neoforge.transfer.energy.EnergyHandler[7];

    private net.neoforged.neoforge.transfer.energy.EnergyHandler createSidedEnergyHandler(@Nullable Direction side) {
        return new net.neoforged.neoforge.transfer.energy.EnergyHandler() {
            @Override
            public long getAmountAsLong() {
                return getTotalEnergyStored();
            }

            @Override
            public long getCapacityAsLong() {
                return getTotalEnergyCapacity();
            }

            @Override
            public int insert(int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
                if (amount <= 0 || pushingEnergy) return 0;
                if (isCreative()) return amount;
                int accepted = insertEnergyToNetwork(amount, true);
                if (accepted <= 0) return 0;

                new net.neoforged.neoforge.transfer.transaction.RootCommitJournal(() -> {
                    int actual = insertEnergyToNetwork(accepted, false);
                    if (actual > 0 && side != null && level != null) {
                        lastEnergyReceivedTick[side.ordinal()] = level.getGameTime();
                    }
                }).updateSnapshots(transaction);
                return accepted;
            }

            @Override
            public int extract(int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
                if (amount <= 0) return 0;
                if (isCreative()) return amount;
                int extracted = extractEnergyFromNetwork(amount, true);
                if (extracted <= 0) return 0;

                new net.neoforged.neoforge.transfer.transaction.RootCommitJournal(() -> {
                    extractEnergyFromNetwork(extracted, false);
                }).updateSnapshots(transaction);
                return extracted;
            }
        };
    }

    public net.neoforged.neoforge.transfer.energy.EnergyHandler getEnergyHandler(@Nullable Direction side) {
        int idx = (side != null) ? side.ordinal() : 6;
        if (sidedEnergyHandlers[idx] == null) {
            sidedEnergyHandlers[idx] = createSidedEnergyHandler(side);
        }
        return sidedEnergyHandlers[idx];
    }

    private final net.neoforged.neoforge.energy.IEnergyStorage energyStorage = new net.neoforged.neoforge.energy.IEnergyStorage() {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            return insertEnergyToNetwork(maxReceive, simulate);
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            return extractEnergyFromNetwork(maxExtract, simulate);
        }

        @Override
        public int getEnergyStored() {
            long total = getTotalEnergyStored();
            return (int) Math.min(Integer.MAX_VALUE, total);
        }

        @Override
        public int getMaxEnergyStored() {
            long cap = getTotalEnergyCapacity();
            return (int) Math.min(Integer.MAX_VALUE, cap);
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return !isCreative();
        }
    };

    public net.neoforged.neoforge.energy.IEnergyStorage getEnergyStorage(@Nullable Direction side) {
        return this.energyStorage;
    }

    // Drive Container: 2 drive bays (Item, Fluid, or Power Bank drives)
    private final SimpleContainer driveContainer = new SimpleContainer(2) {
        @Override
        public void setItem(int slot, ItemStack stack) {
            if (level != null && !level.isClientSide() && !stack.isEmpty()) {
                if (stack.getItem() instanceof ItemDiskDriveItem drive && drive.getTier().isCreative()) {
                    ItemDiskDriveItem.ensureStockedCreativeDrive(level.registryAccess(), stack);
                } else if (stack.getItem() instanceof com.cosmicchew.terminalmod.item.FluidDiskDriveItem fDrive && fDrive.getTier().isCreative()) {
                    com.cosmicchew.terminalmod.item.FluidDiskDriveItem.ensureStockedCreativeFluidDrive(stack);
                }
            }
            ItemStack prev = getItem(slot);
            boolean structureChanged = (prev.isEmpty() != stack.isEmpty()) || (prev.getItem() != stack.getItem());
            super.setItem(slot, stack);
            if (structureChanged && level != null && !level.isClientSide()) {
                level.invalidateCapabilities(worldPosition);
            }
        }

        @Override
        public ItemStack removeItem(int slot, int count) {
            ItemStack removed = super.removeItem(slot, count);
            if (!removed.isEmpty() && level != null && !level.isClientSide()) {
                level.invalidateCapabilities(worldPosition);
            }
            return removed;
        }

        @Override
        public void setChanged() {
            super.setChanged();
            TerminalBlockEntity.this.setChanged();
        }
    };

    private final com.cosmicchew.terminalmod.storage.network.StorageNetwork storageNetwork =
            new com.cosmicchew.terminalmod.storage.network.StorageNetwork(this);

    public com.cosmicchew.terminalmod.storage.network.StorageNetwork getStorageNetwork() {
        return storageNetwork;
    }

    public void invalidateNetworkTopology() {
        storageNetwork.invalidateTopology();
    }

    public record AvailableDrive(
            ItemStack drive,
            int priority,
            java.util.function.Consumer<ItemStack> saver,
            Runnable markDirty,
            boolean isBay,
            @Nullable DriveBayBlockEntity ownerBay
    ) {}

    public List<AvailableDrive> getAllStorageDrives() {
        List<AvailableDrive> list = new ArrayList<>();
        // 1. Internal drives (Priority 0)
        ItemStack bay0 = driveContainer.getItem(0);
        if (!bay0.isEmpty()) {
            list.add(new AvailableDrive(bay0, 0, st -> driveContainer.setItem(0, st), this::setChanged, false, null));
        }
        ItemStack bay1 = driveContainer.getItem(1);
        if (!bay1.isEmpty()) {
            list.add(new AvailableDrive(bay1, 0, st -> driveContainer.setItem(1, st), this::setChanged, false, null));
        }

        // 2. Connected Drive Bays
        if (level != null && !level.isClientSide()) {
            storageNetwork.updateTopology(level, worldPosition);
            for (DriveBayBlockEntity bay : storageNetwork.getConnectedDriveBays(level)) {
                for (int s = 0; s < DriveBayBlockEntity.TOTAL_SLOTS; s++) {
                    ItemStack stack = bay.getItem(s);
                    if (!stack.isEmpty()) {
                        final int slotIdx = s;
                        list.add(new AvailableDrive(
                                stack,
                                bay.getPriority(),
                                st -> bay.setItem(slotIdx, st),
                                bay::setChanged,
                                true,
                                bay
                        ));
                    }
                }
            }
        }
        return list;
    }

    public List<AvailableDrive> getAllItemDrives() {
        List<AvailableDrive> all = getAllStorageDrives();
        List<AvailableDrive> items = new ArrayList<>();
        for (AvailableDrive d : all) {
            if (d.drive().getItem() instanceof ItemDiskDriveItem) {
                items.add(d);
            }
        }
        items.sort((a, b) -> Integer.compare(b.priority(), a.priority()));
        return items;
    }

    public List<AvailableDrive> getAllFluidDrives() {
        List<AvailableDrive> all = getAllStorageDrives();
        List<AvailableDrive> fluids = new ArrayList<>();
        for (AvailableDrive d : all) {
            if (d.drive().getItem() instanceof FluidDiskDriveItem) {
                fluids.add(d);
            }
        }
        fluids.sort((a, b) -> Integer.compare(b.priority(), a.priority()));
        return fluids;
    }

    public List<AvailableDrive> getAllPowerBankDrives() {
        List<AvailableDrive> all = getAllStorageDrives();
        List<AvailableDrive> powerDrives = new ArrayList<>();
        for (AvailableDrive d : all) {
            if (d.drive().getItem() instanceof com.cosmicchew.terminalmod.item.PowerBankDriveItem) {
                powerDrives.add(d);
            }
        }
        powerDrives.sort((a, b) -> Integer.compare(b.priority(), a.priority()));
        return powerDrives;
    }

    public boolean hasNetworkItemDrive() {
        return !getAllItemDrives().isEmpty();
    }

    public boolean hasNetworkFluidDrive() {
        return !getAllFluidDrives().isEmpty();
    }

    public boolean hasNetworkPowerDrive() {
        return !getAllPowerBankDrives().isEmpty();
    }

    public boolean hasAnyStorageDrive() {
        return hasNetworkItemDrive() || hasNetworkFluidDrive() || hasNetworkPowerDrive();
    }

    public boolean hasConnectedItemDrive() {
        return hasNetworkItemDrive();
    }

    public boolean hasConnectedFluidDrive() {
        return hasNetworkFluidDrive();
    }

    public boolean hasStorageAvailable() {
        for (int i = 0; i < 2; i++) {
            if (!driveContainer.getItem(i).isEmpty()) return true;
        }
        if (storageNetwork.hasAttachedInventories()) return true;
        if (storageNetwork.hasConnectedDrives(level)) return true;
        return false;
    }
    // 12 Upgrade card sockets
    private final SimpleContainer upgradeContainer = new SimpleContainer(12) {
        @Override
        public void setChanged() {
            super.setChanged();
            TerminalBlockEntity.this.setChanged();
        }
    };
    // Dedicated Wireless Linking/Sender Slot
    private final SimpleContainer wirelessSlot = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            ItemStack card = getItem(0);
            if (!card.isEmpty() && card.getItem() instanceof WirelessCardItem && level != null && !level.isClientSide()) {
                WirelessCardItem.link(card, getBlockPos(), level.dimension());
            }
            TerminalBlockEntity.this.setChanged();
        }
    };

    // Integrated Crafting & Workstation Containers (Persistent memory)
    private final SimpleContainer craftingContainer = new SimpleContainer(9);
    private final SimpleContainer smelterContainer = new SimpleContainer(3);
    private final SimpleContainer brewingContainer = new SimpleContainer(5);
    private final SimpleContainer anvilContainer = new SimpleContainer(2);
    private final SimpleContainer enchantingContainer = new SimpleContainer(2);
    private final SimpleContainer stonecutterContainer = new SimpleContainer(1);
    private final SimpleContainer cartographyContainer = new SimpleContainer(2);
    private final SimpleContainer grindstoneContainer = new SimpleContainer(2);
    private final SimpleContainer smithingContainer = new SimpleContainer(3);

    // Dedicated Trading Hall Chip Socket (1 slot)
    private final SimpleContainer tradingHallContainer = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            TerminalBlockEntity.this.setChanged();
        }
    };

    // Dedicated Modular Upgrade Card Socket (1 slot)
    private final SimpleContainer modularCardContainer = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            TerminalBlockEntity.this.setChanged();
        }
    };

    // Trading Hall Pods (14 Stalls x 2 slots: 13 Villager professions + 1 Piglin barter)
    public static final int STALL_COUNT = 14;
    public static final int VILLAGER_POD_SLOTS = STALL_COUNT * 2;
    private final SimpleContainer villagerPodContainer = new SimpleContainer(VILLAGER_POD_SLOTS) {
        @Override
        public void setChanged() {
            super.setChanged();
            TerminalBlockEntity.this.setChanged();
        }
    };

    // Modular Farm & Forest System (1 chip slot, 1 bone meal slot, 9x9 grid = 81 slots per FarmType)
    public static final int FARM_GRID_SIZE = 81;
    public static final int WATER_SLOT_INDEX = 40; // Center slot (row 4, col 4)
    public static final int AGRICULTURE_SLOTS_COUNT = 30;

    private final SimpleContainer farmChipContainer = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            TerminalBlockEntity.this.setChanged();
        }
    };

    private final SimpleContainer agricultureContainer = new SimpleContainer(AGRICULTURE_SLOTS_COUNT) {
        @Override
        public void setChanged() {
            super.setChanged();
            TerminalBlockEntity.this.setChanged();
        }
    };

    private final SimpleContainer farmBoneMealContainer = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            TerminalBlockEntity.this.setChanged();
        }
    };

    private final Map<FarmType, SimpleContainer> farmGridContainers = new EnumMap<>(FarmType.class);
    private final Map<FarmType, int[]> farmGrowthStagesMap = new EnumMap<>(FarmType.class);

    {
        for (FarmType type : FarmType.values()) {
            farmGridContainers.put(type, new SimpleContainer(FARM_GRID_SIZE) {
                @Override
                public void setChanged() {
                    super.setChanged();
                    TerminalBlockEntity.this.setChanged();
                }
            });
            farmGrowthStagesMap.put(type, new int[FARM_GRID_SIZE]);
        }
    }

    // Modular Ranching & Husbandry System (1 card slot, 4 capsule sockets)
    public static final int RANCH_SOCKETS_COUNT = 4;
    private final SimpleContainer ranchCardContainer = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            TerminalBlockEntity.this.setChanged();
        }
    };
    private final SimpleContainer ranchCapsuleContainer = new SimpleContainer(RANCH_SOCKETS_COUNT) {
        @Override
        public void setChanged() {
            super.setChanged();
            TerminalBlockEntity.this.setChanged();
        }
    };
    private int ranchProgress = 0;
    private final int[] beeHoneyLevels = new int[RANCH_SOCKETS_COUNT];
    private final int[] beeTickProgress = new int[RANCH_SOCKETS_COUNT];

    // Mob Grinding System (1 module slot, 1 canister socket)
    private final SimpleContainer mobGrindModuleContainer = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            TerminalBlockEntity.this.setChanged();
        }
    };
    private final SimpleContainer mobCanisterContainer = new SimpleContainer(1) {
        @Override
        public void setChanged() {
            super.setChanged();
            TerminalBlockEntity.this.setChanged();
        }
    };
    private int mobGrinderProgress = 0;

    private LeftPanel activeLeftPanel = LeftPanel.NONE;
    private TerminalHeight terminalHeight = TerminalHeight.SMALL;
    private int blockMagnetMode = 0; // 0 = Enabled (Vaccum to Terminal Storage), 1 = Disabled
    private int craftMultiplier = 64;

    // Security & Granular Access Control
    private UUID ownerUuid = null;
    private String ownerName = "";
    private SecurityMode securityMode = SecurityMode.PUBLIC;
    private UUID lockedTeamId = null;
    private String lockedTeamName = "";
    private AccessRole teamMemberRole = AccessRole.FULL_ACCESS;
    private AccessRole allyRole = AccessRole.READ_ONLY;
    private boolean respectFtbClaims = true;
    private boolean allowExternalAutomation = false;
    private final Map<UUID, AccessEntry> whitelist = new LinkedHashMap<>();

    public UUID getOwnerUuid() { return ownerUuid; }
    public String getOwnerName() { return ownerName; }
    public void setOwner(UUID uuid, String name) {
        this.ownerUuid = uuid;
        this.ownerName = name != null ? name : "";
        setChanged();
    }

    public SecurityMode getSecurityMode() { return securityMode; }
    public void setSecurityMode(SecurityMode mode) {
        this.securityMode = mode != null ? mode : SecurityMode.PUBLIC;
        setChanged();
    }

    public UUID getLockedTeamId() { return lockedTeamId; }
    public String getLockedTeamName() { return lockedTeamName; }
    public void setLockedTeam(UUID id, String name) {
        this.lockedTeamId = id;
        this.lockedTeamName = name != null ? name : "";
        setChanged();
    }

    public AccessRole getTeamMemberRole() { return teamMemberRole; }
    public void setTeamMemberRole(AccessRole role) {
        this.teamMemberRole = role != null ? role : AccessRole.FULL_ACCESS;
        setChanged();
    }

    public AccessRole getAllyRole() { return allyRole; }
    public void setAllyRole(AccessRole role) {
        this.allyRole = role != null ? role : AccessRole.READ_ONLY;
        setChanged();
    }

    public boolean isRespectFtbClaims() { return respectFtbClaims; }
    public void setRespectFtbClaims(boolean respect) {
        this.respectFtbClaims = respect;
        setChanged();
    }

    public boolean isAllowExternalAutomation() {
        return allowExternalAutomation;
    }

    public void setAllowExternalAutomation(boolean allow) {
        this.allowExternalAutomation = allow;
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public boolean isExternalAutomationAllowed() {
        if (securityMode == SecurityMode.PUBLIC) {
            return true;
        }
        return allowExternalAutomation;
    }

    public Map<UUID, AccessEntry> getWhitelist() { return Collections.unmodifiableMap(whitelist); }
    public void addWhitelistEntry(AccessEntry entry) {
        if (entry != null && entry.playerUuid() != null) {
            this.whitelist.put(entry.playerUuid(), entry);
            setChanged();
        }
    }
    public void removeWhitelistEntry(UUID uuid) {
        if (uuid != null) {
            this.whitelist.remove(uuid);
            setChanged();
        }
    }

    public boolean canAutomatedRobotExtract(@Nullable UUID robotOwner) {
        if (ownerUuid == null || securityMode == SecurityMode.PUBLIC) {
            return true;
        }
        if (robotOwner != null && ownerUuid.equals(robotOwner)) {
            return true;
        }
        if (securityMode == SecurityMode.WHITELIST && robotOwner != null) {
            AccessEntry entry = whitelist.get(robotOwner);
            return entry != null && entry.role() == AccessRole.FULL_ACCESS;
        }
        return false;
    }

    public AccessRole getAccessRole(@Nullable Player player) {
        if (player == null) return AccessRole.NONE;
        if (ownerUuid != null && ownerUuid.equals(player.getUUID())) {
            return AccessRole.OWNER;
        }
        if (NetworkSecurityHelper.isOp(player)) {
            return AccessRole.OWNER;
        }
        if (ownerUuid == null) {
            return AccessRole.OWNER;
        }
        if (securityMode == SecurityMode.PUBLIC) {
            return AccessRole.FULL_ACCESS;
        }
        if (securityMode == SecurityMode.PRIVATE) {
            return AccessRole.NONE;
        }
        if (securityMode == SecurityMode.WHITELIST) {
            AccessEntry entry = whitelist.get(player.getUUID());
            return entry != null ? entry.role() : AccessRole.NONE;
        }
        if (securityMode == SecurityMode.FTB_TEAM) {
            if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer && lockedTeamId != null) {
                if (FtbSecurityCompat.isTeamMember(lockedTeamId, serverPlayer)) {
                    return teamMemberRole;
                }
                if (FtbSecurityCompat.isTeamAlly(lockedTeamId, serverPlayer)) {
                    if (respectFtbClaims && FtbSecurityCompat.isFtbChunksLoaded()) {
                        if (FtbSecurityCompat.canInteractInClaim(serverPlayer, getBlockPos())) {
                            return allyRole;
                        } else {
                            return AccessRole.NONE;
                        }
                    }
                    return allyRole;
                }
            }
            AccessEntry entry = whitelist.get(player.getUUID());
            return entry != null ? entry.role() : AccessRole.NONE;
        }
        return AccessRole.NONE;
    }

    // Background Processing Timers
    private int smelterCookTime = 0;
    private int smelterCookDuration = 200;
    private int smelterBurnTime = 0;
    private int smelterMaxBurnTime = 0;
    private int brewingTime = 0;
    private int brewingFuel = 0;

    // Open active menus tracking for real-time live sync on hopper deposit
    private final Set<TerminalMenu> openMenus = Collections.newSetFromMap(new WeakHashMap<>());

    // Slot 14 is the virtual hopper insertion slot (0..1 drives, 2..13 upgrades, 14 hopper, 15 wireless)
    private static final int[] HOPPER_SLOTS = new int[]{ 14 };

    public TerminalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TERMINAL_BLOCK_ENTITY.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) {
            level.invalidateCapabilities(worldPosition);
        }
    }

    public void registerOpenMenu(TerminalMenu menu) {
        synchronized (openMenus) {
            openMenus.add(menu);
        }
    }

    public void unregisterOpenMenu(TerminalMenu menu) {
        synchronized (openMenus) {
            openMenus.remove(menu);
        }
    }

    public void syncAllOpenMenus(@Nullable TerminalMenu sourceMenu) {
        synchronized (openMenus) {
            for (TerminalMenu menu : openMenus) {
                if (menu != sourceMenu && menu.isMenuOpen()) {
                    menu.refreshDrivesAndPopulate();
                    menu.broadcastFullSync();
                    menu.broadcastChanges();
                }
            }
        }
    }

    public SimpleContainer getDriveContainer() { return driveContainer; }
    public SimpleContainer getUpgradeContainer() { return upgradeContainer; }
    public SimpleContainer getWirelessSlot() { return wirelessSlot; }
    public SimpleContainer getCraftingContainer() { return craftingContainer; }
    public SimpleContainer getSmelterContainer() { return smelterContainer; }
    public SimpleContainer getBrewingContainer() { return brewingContainer; }
    public SimpleContainer getAnvilContainer() { return anvilContainer; }
    public SimpleContainer getEnchantingContainer() { return enchantingContainer; }
    public SimpleContainer getStonecutterContainer() { return stonecutterContainer; }
    public SimpleContainer getCartographyContainer() { return cartographyContainer; }
    public SimpleContainer getGrindstoneContainer() { return grindstoneContainer; }
    public SimpleContainer getSmithingContainer() { return smithingContainer; }
    public SimpleContainer getTradingHallContainer() { return tradingHallContainer; }
    public SimpleContainer getModularCardContainer() { return modularCardContainer; }
    public SimpleContainer getVillagerPodContainer() { return villagerPodContainer; }
    public SimpleContainer getFarmChipContainer() { return farmChipContainer; }
    public SimpleContainer getAgricultureContainer() { return agricultureContainer; }
    public SimpleContainer getFarmBoneMealContainer() { return farmBoneMealContainer; }
    public SimpleContainer getFarmGridContainer(FarmType ft) {
        if (ft == null) ft = getActiveFarmType();
        if (ft == null) ft = FarmType.WHEAT;
        return farmGridContainers.get(ft);
    }
    public SimpleContainer getFarmGridContainer() { return getFarmGridContainer(getActiveFarmType()); }
    public int[] getFarmGrowthStages(FarmType ft) {
        if (ft == null) ft = getActiveFarmType();
        if (ft == null) ft = FarmType.WHEAT;
        return farmGrowthStagesMap.get(ft);
    }
    public int[] getFarmGrowthStages() { return getFarmGrowthStages(getActiveFarmType()); }
    public int getFarmGrowthStage(FarmType ft, int slot) {
        if (slot >= 0 && slot < FARM_GRID_SIZE) return getFarmGrowthStages(ft)[slot];
        return 0;
    }
    public int getFarmGrowthStage(int slot) {
        return getFarmGrowthStage(getActiveFarmType(), slot);
    }
    public void setFarmGrowthStage(FarmType ft, int slot, int stage) {
        if (slot >= 0 && slot < FARM_GRID_SIZE) {
            getFarmGrowthStages(ft)[slot] = stage;
            setChanged();
        }
    }
    public void setFarmGrowthStage(int slot, int stage) {
        setFarmGrowthStage(getActiveFarmType(), slot, stage);
    }
    public boolean hasModularHarvestCard() {
        ItemStack chip = farmChipContainer.getItem(0);
        return !chip.isEmpty() && chip.is(com.cosmicchew.terminalmod.init.ModItems.MODULAR_HARVEST_CARD.get());
    }
    public boolean hasFarmChip() {
        return hasModularHarvestCard();
    }
    public SimpleContainer getRanchCardContainer() { return ranchCardContainer; }
    public SimpleContainer getRanchCapsuleContainer() { return ranchCapsuleContainer; }
    public boolean hasModularRanchingCard() {
        ItemStack card = ranchCardContainer.getItem(0);
        return !card.isEmpty() && card.is(com.cosmicchew.terminalmod.init.ModItems.MODULAR_RANCHING_CARD.get());
    }
    public boolean hasAnyRanchAnimal() {
        for (int i = 0; i < RANCH_SOCKETS_COUNT; i++) {
            ItemStack cap = ranchCapsuleContainer.getItem(i);
            if (!cap.isEmpty() && com.cosmicchew.terminalmod.item.AnimalCaptureCapsuleItem.hasAnimal(cap)) {
                return true;
            }
        }
        return false;
    }
    public int getRanchProgress() { return ranchProgress; }
    public void setRanchProgress(int progress) {
        this.ranchProgress = progress;
        setChanged();
    }
    public int getBeeHoneyLevel(int bay) {
        if (bay >= 0 && bay < RANCH_SOCKETS_COUNT) return beeHoneyLevels[bay];
        return 0;
    }
    public void setBeeHoneyLevel(int bay, int level) {
        if (bay >= 0 && bay < RANCH_SOCKETS_COUNT) {
            beeHoneyLevels[bay] = Math.clamp(level, 0, 5);
            setChanged();
        }
    }
    public int getBeeTickProgress(int bay) {
        if (bay >= 0 && bay < RANCH_SOCKETS_COUNT) return beeTickProgress[bay];
        return 0;
    }
    public void setBeeTickProgress(int bay, int progress) {
        if (bay >= 0 && bay < RANCH_SOCKETS_COUNT) {
            beeTickProgress[bay] = Math.max(0, progress);
            setChanged();
        }
    }

    public SimpleContainer getMobGrindModuleContainer() { return mobGrindModuleContainer; }
    public SimpleContainer getMobCanisterContainer() { return mobCanisterContainer; }
    public boolean hasMobGrindModule() {
        ItemStack mod = mobGrindModuleContainer.getItem(0);
        return !mod.isEmpty() && mod.getItem() instanceof com.cosmicchew.terminalmod.item.MobGrindModuleItem;
    }
    public boolean hasMobCanister() {
        ItemStack can = mobCanisterContainer.getItem(0);
        return !can.isEmpty() && can.getItem() instanceof com.cosmicchew.terminalmod.item.MobCanisterItem;
    }
    @Nullable
    public net.minecraft.resources.Identifier getActiveMobEntityId() {
        ItemStack can = mobCanisterContainer.getItem(0);
        return com.cosmicchew.terminalmod.item.MobCanisterItem.getBoundEntityId(can);
    }
    public int getMobGrinderProgress() { return mobGrinderProgress; }
    public void setMobGrinderProgress(int progress) {
        this.mobGrinderProgress = progress;
        setChanged();
    }
    public @Nullable FarmType getActiveFarmType() {
        if (hasModularHarvestCard()) {
            for (int i = 0; i < AGRICULTURE_SLOTS_COUNT; i++) {
                ItemStack stack = agricultureContainer.getItem(i);
                if (!stack.isEmpty() && stack.getItem() instanceof FarmChipItem fci) {
                    return fci.getFarmType();
                }
            }
        }
        return null;
    }
    public java.util.Set<FarmType> getActiveFarmTypes() {
        java.util.Set<FarmType> set = new java.util.HashSet<>();
        if (hasModularHarvestCard()) {
            for (int i = 0; i < AGRICULTURE_SLOTS_COUNT; i++) {
                ItemStack stack = agricultureContainer.getItem(i);
                if (!stack.isEmpty() && stack.getItem() instanceof FarmChipItem fci) {
                    set.add(fci.getFarmType());
                }
            }
        }
        return set;
    }
    public boolean hasActiveFarmType(FarmType type) {
        if (type == null) return false;
        return getActiveFarmTypes().contains(type);
    }
    public @Nullable FarmType getMatchingActiveFarmType(Item plantItem) {
        if (plantItem == null) return null;
        for (FarmType ft : getActiveFarmTypes()) {
            if (ft.isAcceptedPlant(plantItem)) {
                return ft;
            }
        }
        return null;
    }
    public boolean isFarmHydrated(FarmType ft) {
        ItemStack waterStack = getFarmGridContainer(ft).getItem(WATER_SLOT_INDEX);
        return !waterStack.isEmpty() && waterStack.is(Items.WATER_BUCKET);
    }
    public boolean isFarmHydrated() {
        return isFarmHydrated(getActiveFarmType());
    }
    public LeftPanel getActiveLeftPanel() { return activeLeftPanel; }
    public void setActiveLeftPanel(LeftPanel panel) {
        this.activeLeftPanel = panel != null ? panel : LeftPanel.NONE;
        setChanged();
    }

    public boolean isWirelessLinked() {
        ItemStack card = wirelessSlot.getItem(0);
        return !card.isEmpty() && WirelessCardItem.isLinked(card);
    }

    public boolean hasWirelessChip() {
        ItemStack card = wirelessSlot.getItem(0);
        return !card.isEmpty() && card.getItem() instanceof WirelessCardItem;
    }

    public TerminalHeight getTerminalHeight() { return terminalHeight; }
    public void setTerminalHeight(TerminalHeight height) {
        this.terminalHeight = height;
        setChanged();
    }

    public int getBlockMagnetMode() { return blockMagnetMode; }
    public void setBlockMagnetMode(int mode) {
        this.blockMagnetMode = (mode == 1) ? 1 : 0;
        setChanged();
    }
    public boolean isMagnetPickupToTerminal() { return blockMagnetMode == 0; }
    public void setMagnetPickupToTerminal(boolean enabled) {
        this.blockMagnetMode = enabled ? 0 : 1;
        setChanged();
    }

    public int getCraftMultiplier() { return craftMultiplier; }
    public void setCraftMultiplier(int mult) {
        this.craftMultiplier = mult;
        setChanged();
    }

    public int getDriveCount() {
        int count = 0;
        for (int i = 0; i < driveContainer.getContainerSize(); i++) {
            if (!driveContainer.getItem(i).isEmpty()) count++;
        }
        return count;
    }

    public long getTotalItemStorageCapacity() {
        long total = 0;
        for (int i = 0; i < driveContainer.getContainerSize(); i++) {
            ItemStack stack = driveContainer.getItem(i);
            if (stack.getItem() instanceof com.cosmicchew.terminalmod.item.ItemDiskDriveItem drive) {
                total += drive.getTotalBytes();
            }
        }
        return total;
    }

    public long getUsedItemStorageBytes() {
        long used = 0;
        for (int i = 0; i < driveContainer.getContainerSize(); i++) {
            ItemStack stack = driveContainer.getItem(i);
            if (stack.getItem() instanceof com.cosmicchew.terminalmod.item.ItemDiskDriveItem drive) {
                var customData = stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY);
                CompoundTag tag = customData.copyTag();
                java.util.concurrent.atomic.AtomicLong totalItems = new java.util.concurrent.atomic.AtomicLong(0);
                java.util.concurrent.atomic.AtomicLong usedSlots = new java.util.concurrent.atomic.AtomicLong(0);
                tag.getList("DriveItems").ifPresent(list -> {
                    usedSlots.set(list.size());
                    for (int j = 0; j < list.size(); j++) {
                        list.getCompound(j).ifPresent(itemTag -> {
                            totalItems.addAndGet(itemTag.getLongOr("Count", 0L));
                        });
                    }
                });
                used += drive.getTier().calculateUsedBytes((int) usedSlots.get(), totalItems.get());
            }
        }
        return used;
    }

    public long getTotalFluidStorageCapacity() {
        long total = 0;
        for (int i = 0; i < driveContainer.getContainerSize(); i++) {
            ItemStack stack = driveContainer.getItem(i);
            if (stack.getItem() instanceof com.cosmicchew.terminalmod.item.FluidDiskDriveItem drive) {
                total += drive.getTotalBytes();
            }
        }
        return total;
    }

    public long getUsedFluidStorageBytes() {
        long used = 0;
        for (int i = 0; i < driveContainer.getContainerSize(); i++) {
            ItemStack stack = driveContainer.getItem(i);
            if (stack.getItem() instanceof com.cosmicchew.terminalmod.item.FluidDiskDriveItem drive) {
                var customData = stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY);
                CompoundTag tag = customData.copyTag();
                java.util.concurrent.atomic.AtomicLong totalAmount = new java.util.concurrent.atomic.AtomicLong(0);
                java.util.concurrent.atomic.AtomicLong usedSlots = new java.util.concurrent.atomic.AtomicLong(0);
                tag.getList("DriveFluids").ifPresent(list -> {
                    usedSlots.set(list.size());
                    for (int j = 0; j < list.size(); j++) {
                        list.getCompound(j).ifPresent(fluidTag -> {
                            totalAmount.addAndGet(fluidTag.getLongOr("Amount", 0L));
                        });
                    }
                });
                used += drive.getTier().calculateUsedBytes((int) usedSlots.get(), totalAmount.get());
            }
        }
        return used;
    }

    public int getLinkedInventoriesCount() {
        return storageNetwork != null ? storageNetwork.getBuses().size() : 0;
    }

    public void openMenu(Player player) {
        if (player instanceof net.neoforged.neoforge.common.extensions.IPlayerExtension neoforgePlayer) {
            CompoundTag syncTag = createFullSyncTag(player.level().registryAccess(), player);
            neoforgePlayer.openMenu(
                    this,
                    buffer -> buffer.writeNbt(syncTag)
            );
        }
    }

    public CompoundTag createFullSyncTag(HolderLookup.Provider registries) {
        return createFullSyncTag(registries, null);
    }

    public CompoundTag createFullSyncTag(HolderLookup.Provider registries, @Nullable Player viewer) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("IsBlock", true);
        tag.putLong("BlockPos", getBlockPos().asLong());
        tag.putInt("TerminalHeight", terminalHeight.ordinal());
        tag.putInt("BlockMagnetMode", blockMagnetMode);
        tag.putBoolean("MagnetPickupToTerminal", blockMagnetMode == 0);
        tag.putInt("CraftMultiplier", craftMultiplier);
        tag.putBoolean("WirelessLinked", isWirelessLinked());
        tag.putInt("Energy", storedEnergy);
        tag.putInt("MaxEnergy", MAX_ENERGY);

        // Security State
        if (ownerUuid != null) {
            tag.putString("OwnerUUID", ownerUuid.toString());
        }
        tag.putString("OwnerName", ownerName != null ? ownerName : "");
        tag.putInt("SecurityMode", securityMode.ordinal());
        if (lockedTeamId != null) {
            tag.putString("LockedTeamId", lockedTeamId.toString());
        }
        tag.putString("LockedTeamName", lockedTeamName != null ? lockedTeamName : "");
        tag.putInt("TeamMemberRole", teamMemberRole.ordinal());
        tag.putInt("AllyRole", allyRole.ordinal());
        tag.putBoolean("RespectFtbClaims", respectFtbClaims);
        tag.putBoolean("AllowExternalAutomation", allowExternalAutomation);
        tag.putBoolean("FtbTeamsLoaded", FtbSecurityCompat.isFtbTeamsLoaded());
        tag.putBoolean("FtbChunksLoaded", FtbSecurityCompat.isFtbChunksLoaded());
        if (viewer != null) {
            tag.putInt("ViewerAccessRole", getAccessRole(viewer).getId());
        } else {
            tag.putInt("ViewerAccessRole", AccessRole.FULL_ACCESS.getId());
        }

        ListTag wlTag = new ListTag();
        for (AccessEntry e : whitelist.values()) {
            CompoundTag et = new CompoundTag();
            et.putString("UUID", e.playerUuid().toString());
            et.putString("Name", e.playerName());
            et.putInt("Role", e.role().ordinal());
            wlTag.add(et);
        }
        tag.put("Whitelist", wlTag);

        // Global Tag Blocking & Diversion
        tag.putBoolean("GlobalTagBlockEnabled", globalTagBlockEnabled);
        tag.putBoolean("GlobalBlockUnstackableNbt", globalBlockUnstackableNbt);
        ListTag gTags = new ListTag();
        for (String t : globalBlockedTags) {
            gTags.add(net.minecraft.nbt.StringTag.valueOf(t));
        }
        tag.put("GlobalBlockedTags", gTags);

        // Drives
        ListTag drivesList = new ListTag();
        for (int i = 0; i < 2; i++) {
            ItemStack d = driveContainer.getItem(i);
            if (!d.isEmpty()) {
                CompoundTag dt = new CompoundTag();
                dt.putInt("Bay", i);
                TerminalItem.saveItem(dt, "Item", d, registries);
                drivesList.add(dt);
            }
        }
        tag.put("Drives", drivesList);

        // Upgrades (12 sockets)
        ListTag upgList = new ListTag();
        for (int i = 0; i < 12; i++) {
            ItemStack u = upgradeContainer.getItem(i);
            if (!u.isEmpty()) {
                CompoundTag ut = new CompoundTag();
                ut.putInt("Slot", i);
                TerminalItem.saveItem(ut, "Item", u, registries);
                upgList.add(ut);
            }
        }
        tag.put("Upgrades", upgList);

        // Wireless Card
        ItemStack wCard = wirelessSlot.getItem(0);
        if (!wCard.isEmpty()) {
            CompoundTag wt = new CompoundTag();
            TerminalItem.saveItem(wt, "Item", wCard, registries);
            tag.put("WirelessCard", wt);
        }

        // Dedicated Modular Card & Trading Hall Card
        ItemStack modCard = this.modularCardContainer.getItem(0);
        if (!modCard.isEmpty()) {
            CompoundTag modTag = new CompoundTag();
            TerminalItem.saveItem(modTag, "Card", modCard, registries);
            tag.put("ModularCard", modTag);
        } else {
            tag.remove("ModularCard");
        }

        ItemStack thCard = this.tradingHallContainer.getItem(0);
        if (!thCard.isEmpty()) {
            CompoundTag thTag = new CompoundTag();
            TerminalItem.saveItem(thTag, "Card", thCard, registries);
            tag.put("TradingHallCard", thTag);
        } else {
            tag.remove("TradingHallCard");
        }

        if (modCard.isEmpty() && this.activeLeftPanel == LeftPanel.UPGRADES) {
            this.activeLeftPanel = LeftPanel.NONE;
        }

        // Active Left Panel, Trading Stall, and Villager Pods
        tag.putInt("ActiveLeftPanel", this.activeLeftPanel.ordinal());
        tag.putInt("ActiveTradingStallIndex", -1);

        ListTag vpList = new ListTag();
        for (int i = 0; i < VILLAGER_POD_SLOTS; i++) {
            ItemStack s = this.villagerPodContainer.getItem(i);
            if (!s.isEmpty()) {
                CompoundTag itemTag = new CompoundTag();
                itemTag.putInt("Slot", i);
                TerminalItem.saveItem(itemTag, "Item", s, registries);
                vpList.add(itemTag);
            }
        }
        tag.put("VillagerPods", vpList);

        // Modular Farm & Forest
        ItemStack farmChip = this.farmChipContainer.getItem(0);
        if (!farmChip.isEmpty()) {
            CompoundTag fcTag = new CompoundTag();
            TerminalItem.saveItem(fcTag, "Chip", farmChip, registries);
            tag.put("FarmChip", fcTag);
        }
        ItemStack farmBm = this.farmBoneMealContainer.getItem(0);
        if (!farmBm.isEmpty()) {
            CompoundTag bmTag = new CompoundTag();
            TerminalItem.saveItem(bmTag, "Item", farmBm, registries);
            tag.put("FarmBoneMeal", bmTag);
        }
        ListTag agTagList = new ListTag();
        for (int i = 0; i < AGRICULTURE_SLOTS_COUNT; i++) {
            ItemStack s = this.agricultureContainer.getItem(i);
            if (!s.isEmpty()) {
                CompoundTag itemTag = new CompoundTag();
                itemTag.putInt("Slot", i);
                TerminalItem.saveItem(itemTag, "Item", s, registries);
                agTagList.add(itemTag);
            }
        }
        tag.put("AgricultureChips", agTagList);

        // FarmsData sync for all 28 isolated farm grids and growth stages
        CompoundTag farmsDataTag = new CompoundTag();
        for (FarmType ft : FarmType.values()) {
            CompoundTag ftTag = new CompoundTag();
            SimpleContainer grid = getFarmGridContainer(ft);
            ListTag gList = new ListTag();
            for (int i = 0; i < FARM_GRID_SIZE; i++) {
                ItemStack s = grid.getItem(i);
                if (!s.isEmpty()) {
                    CompoundTag itemTag = new CompoundTag();
                    itemTag.putInt("Slot", i);
                    TerminalItem.saveItem(itemTag, "Item", s, registries);
                    gList.add(itemTag);
                }
            }
            ftTag.put("Grid", gList);
            ftTag.putIntArray("GrowthStages", getFarmGrowthStages(ft));
            farmsDataTag.put(ft.name(), ftTag);
        }
        tag.put("FarmsData", farmsDataTag);

        // Active farm grid fallback for legacy or single-view readers
        SimpleContainer activeGrid = getFarmGridContainer();
        ListTag fgList = new ListTag();
        for (int i = 0; i < FARM_GRID_SIZE; i++) {
            ItemStack s = activeGrid.getItem(i);
            if (!s.isEmpty()) {
                CompoundTag itemTag = new CompoundTag();
                itemTag.putInt("Slot", i);
                TerminalItem.saveItem(itemTag, "Item", s, registries);
                fgList.add(itemTag);
            }
        }
        tag.put("FarmGrid", fgList);
        tag.putIntArray("FarmGrowthStages", getFarmGrowthStages());

        // Modular Ranching & Husbandry
        ItemStack ranchCard = this.ranchCardContainer.getItem(0);
        if (!ranchCard.isEmpty()) {
            CompoundTag rcTag = new CompoundTag();
            TerminalItem.saveItem(rcTag, "Card", ranchCard, registries);
            tag.put("RanchCard", rcTag);
        }
        ListTag rCapsList = new ListTag();
        for (int i = 0; i < RANCH_SOCKETS_COUNT; i++) {
            ItemStack cap = this.ranchCapsuleContainer.getItem(i);
            if (!cap.isEmpty()) {
                CompoundTag itemTag = new CompoundTag();
                itemTag.putInt("Slot", i);
                TerminalItem.saveItem(itemTag, "Item", cap, registries);
                rCapsList.add(itemTag);
            }
        }
        tag.put("RanchCapsules", rCapsList);
        tag.putInt("RanchProgress", ranchProgress);
        tag.putIntArray("BeeHoneyLevels", beeHoneyLevels);
        tag.putIntArray("BeeTickProgress", beeTickProgress);

        // Mob Grinding System
        ItemStack mobModule = this.mobGrindModuleContainer.getItem(0);
        if (!mobModule.isEmpty()) {
            CompoundTag mmTag = new CompoundTag();
            TerminalItem.saveItem(mmTag, "Module", mobModule, registries);
            tag.put("MobGrindModule", mmTag);
        } else {
            tag.remove("MobGrindModule");
        }
        ItemStack mobCan = this.mobCanisterContainer.getItem(0);
        if (!mobCan.isEmpty()) {
            CompoundTag mcTag = new CompoundTag();
            TerminalItem.saveItem(mcTag, "Canister", mobCan, registries);
            tag.put("MobCanister", mcTag);
        } else {
            tag.remove("MobCanister");
        }
        tag.putInt("MobGrinderProgress", mobGrinderProgress);
        if (mobModule.isEmpty() && this.activeLeftPanel == LeftPanel.MOB_GRINDER) {
            this.activeLeftPanel = LeftPanel.NONE;
        }

        // Active entries capacity calculation
        int totalCap = 0;
        for (int i = 0; i < 2; i++) {
            ItemStack d = driveContainer.getItem(i);
            if (d.getItem() instanceof ItemDiskDriveItem itemDrive) {
                totalCap += itemDrive.getMaxStorageSlots();
            } else if (d.getItem() instanceof FluidDiskDriveItem fluidDrive) {
                totalCap += fluidDrive.getMaxStorageSlots();
            }
        }
        tag.putInt("TotalCapacity", totalCap);

        return tag;
    }

    public boolean hasUpgrade(UpgradeType type) {
        if (type == null) return true;
        for (int i = 0; i < upgradeContainer.getContainerSize(); i++) {
            ItemStack u = upgradeContainer.getItem(i);
            if (u.getItem() instanceof UpgradeCardItem card && card.getUpgradeType() == type) {
                return true;
            }
        }
        return false;
    }

    public void serverTick(Level level, BlockPos pos, BlockState state) {
        if (level.isClientSide() || !(level instanceof ServerLevel serverLevel)) return;

        // 1. Continuous passive idle drain
        if (!isCreative() && com.cosmicchew.terminalmod.config.ServerConfig.isRequirePower() && com.cosmicchew.terminalmod.config.ServerConfig.getTerminalBaseIdleDrain() > 0) {
            consumeEnergy(com.cosmicchew.terminalmod.config.ServerConfig.getTerminalBaseIdleDrain());
        }

        // 2. Optional AE2 Grid power absorption
        if (getTotalEnergyStored() < getTotalEnergyCapacity()) {
            int receivedFromAE2 = com.cosmicchew.terminalmod.compat.ae2.AE2Compat.pullPowerFromAdjacentAE2(level, pos, MAX_RECEIVE);
            if (receivedFromAE2 > 0) {
                receiveEnergy(receivedFromAE2);
            }
        }

        // 3. Strict Zero-Power Lockout: All active operations halted if energy <= 0
        if (!hasPower()) {
            return;
        }

        // Active Power Push: push stored FE to adjacent energy-accepting blocks
        tickPushEnergy(serverLevel, pos);

        // Background Magnet Vacuum (Terminal Block Magnet Card only)
        if (hasUpgrade(UpgradeType.BLOCK_MAGNET)) {
            tickMagnet(serverLevel, pos);
        }

        // Background Smelting
        if (hasUpgrade(UpgradeType.SMELTER)) {
            tickSmelter(serverLevel);
        }

        // Background Brewing
        if (hasUpgrade(UpgradeType.BREWING)) {
            tickBrewing(serverLevel);
        }

        // Background Modular Farm & Forest
        if (hasFarmChip()) {
            tickFarm(serverLevel);
        }

        // Background Modular Husbandry & Ranching
        if (hasModularRanchingCard()) {
            tickRanching(serverLevel);
        }

        // Background Mob Grinding System
        if (hasMobGrindModule()) {
            tickMobGrinder(serverLevel);
        }

        // Background Attached Inventory & Topology Sync (near-zero idle overhead)
        synchronized (openMenus) {
            if (!openMenus.isEmpty()) {
                if (storageNetwork.checkAndSyncIfChanged(serverLevel)) {
                    syncAllOpenMenus(null);
                }
            }
        }
    }

    private void tickPushEnergy(ServerLevel level, BlockPos pos) {
        if (pushingEnergy || !hasPower()) return;

        List<AvailableDrive> powerDrives = getAllPowerBankDrives();
        if (!isCreative() && powerDrives.isEmpty()) return;

        int pushBudget = 0;
        if (isCreative()) {
            pushBudget = Integer.MAX_VALUE;
        } else {
            for (AvailableDrive d : powerDrives) {
                if (d.drive().getItem() instanceof com.cosmicchew.terminalmod.item.PowerBankDriveItem driveItem) {
                    if (driveItem.getTier().isCreative()) {
                        pushBudget = Integer.MAX_VALUE;
                        break;
                    }
                    pushBudget = (int) Math.min((long) Integer.MAX_VALUE, (long) pushBudget + (long) driveItem.getTransferRate());
                }
            }
        }
        if (pushBudget <= 0) return;

        long now = level.getGameTime();
        long receiveCooldown = Math.max(20L, com.cosmicchew.terminalmod.config.ServerConfig.getCableTickInterval() * 4L);
        pushingEnergy = true;
        try {
            for (Direction dir : Direction.values()) {
                if (pushBudget <= 0) break;

                // Do not push back into a face that recently supplied FE (prevents cable/cell ping-pong loops)
                if (now - lastEnergyReceivedTick[dir.ordinal()] <= receiveCooldown) continue;

                BlockPos neighborPos = pos.relative(dir);
                BlockEntity neighborBe = level.getBlockEntity(neighborPos);

                // Never actively push into peer terminals, drive bays, energy cells, or conduits (cables pull via EXTRACT)
                if (neighborBe instanceof TerminalBlockEntity
                        || neighborBe instanceof DriveBayBlockEntity
                        || neighborBe instanceof EnergyCellBlockEntity
                        || neighborBe instanceof PowerCableBlockEntity
                        || neighborBe instanceof UniversalCableBlockEntity) {
                    continue;
                }

                net.neoforged.neoforge.transfer.energy.EnergyHandler target =
                        level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK, neighborPos, dir.getOpposite());
                if (target == null) continue;

                // Skip bidirectional external cables / batteries (e.g. Mekanism Universal Cables) to prevent sloshing/0 FE/t stalls
                try (net.neoforged.neoforge.transfer.transaction.Transaction probeTx = net.neoforged.neoforge.transfer.transaction.Transaction.open(null)) {
                    if (target.extract(1, probeTx) > 0) {
                        continue;
                    }
                }

                int available = extractEnergyFromPowerBanks(pushBudget, true);
                if (available <= 0) break;

                try (net.neoforged.neoforge.transfer.transaction.Transaction tx = net.neoforged.neoforge.transfer.transaction.Transaction.open(null)) {
                    int accepted = target.insert(available, tx);
                    if (accepted > 0) {
                        int actualExtracted = extractEnergyFromPowerBanks(accepted, false);
                        if (actualExtracted == accepted) {
                            tx.commit();
                            if (!isCreative()) {
                                pushBudget -= accepted;
                            }
                        } else if (actualExtracted > 0) {
                            // Refund if anything unexpectedly changed mid-transaction
                            insertEnergyToNetwork(actualExtracted, false);
                        }
                    }
                }
            }
        } finally {
            pushingEnergy = false;
        }
    }

    private void tickMagnet(ServerLevel level, BlockPos pos) {
        if (blockMagnetMode != 0) return; // Mode 1 = Vaccum to Terminal Storage: [Disabled]

        double radius = com.cosmicchew.terminalmod.config.ServerConfig.getBlockMagnetRadius();
        AABB searchBox = new AABB(pos).inflate(radius);
        List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, searchBox,
                item -> item.isAlive() && !item.hasPickUpDelay());

        Vec3 center = Vec3.atCenterOf(pos);
        for (ItemEntity itemEntity : items) {
            Vec3 itemPos = itemEntity.position();
            Vec3 delta = center.subtract(itemPos);
            double dist = delta.length();

            if (dist > 0.1) {
                Vec3 pull = delta.normalize().scale(Math.min(1.2, 0.5 + (radius - dist) * 0.1));
                itemEntity.setDeltaMovement(pull);
            }

            if (dist <= 2.5) {
                ItemStack groundStack = itemEntity.getItem();
                if (!groundStack.isEmpty()) {
                    int before = groundStack.getCount();
                    depositItemToDrives(groundStack);
                    if (groundStack.getCount() < before) {
                        consumeOperationEnergy();
                        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.ITEM_PICKUP,
                                net.minecraft.sounds.SoundSource.BLOCKS, 0.2F,
                                ((level.getRandom().nextFloat() - level.getRandom().nextFloat()) * 0.7F + 1.0F) * 2.0F);
                    }
                    if (groundStack.isEmpty()) {
                        itemEntity.discard();
                    }
                }
            }
        }
    }

    private void tickSmelter(ServerLevel level) {
        ItemStack input = smelterContainer.getItem(0);
        ItemStack fuel = smelterContainer.getItem(1);
        ItemStack output = smelterContainer.getItem(2);

        if (smelterBurnTime > 0) {
            smelterBurnTime--;
            setChanged();
        }

        if (!input.isEmpty()) {
            SingleRecipeInput recipeInput = new SingleRecipeInput(input);
            var recipeOpt = level.getServer().getRecipeManager().getRecipeFor(RecipeType.SMELTING, recipeInput, level);
            if (recipeOpt.isPresent()) {
                ItemStack res = recipeOpt.get().value().assemble(recipeInput);
                boolean canOutput = output.isEmpty() || (ItemStack.isSameItemSameComponents(output, res) && output.getCount() + res.getCount() <= output.getMaxStackSize());
                if (canOutput) {
                    if (smelterBurnTime <= 0 && !fuel.isEmpty() && level.fuelValues().isFuel(fuel)) {
                        smelterBurnTime = level.fuelValues().burnDuration(fuel);
                        smelterMaxBurnTime = smelterBurnTime;
                        fuel.shrink(1);
                        setChanged();
                    }

                    if (smelterBurnTime > 0) {
                        smelterCookTime++;
                        if (smelterCookTime >= smelterCookDuration) {
                            smelterCookTime = 0;
                            input.shrink(1);
                            if (output.isEmpty()) {
                                smelterContainer.setItem(2, res.copy());
                            } else {
                                output.grow(res.getCount());
                            }
                        }
                        setChanged();
                    }
                } else {
                    smelterCookTime = 0;
                }
            } else {
                smelterCookTime = 0;
            }
        } else {
            smelterCookTime = 0;
        }
    }

    private void tickBrewing(ServerLevel level) {
        ItemStack fuel = brewingContainer.getItem(0);
        ItemStack ingredient = brewingContainer.getItem(1);
        ItemStack p0 = brewingContainer.getItem(2);
        ItemStack p1 = brewingContainer.getItem(3);
        ItemStack p2 = brewingContainer.getItem(4);

        if (brewingFuel <= 0 && !fuel.isEmpty() && fuel.is(Items.BLAZE_POWDER)) {
            fuel.shrink(1);
            brewingFuel = 20;
            setChanged();
        }

        if (brewingFuel > 0 && !ingredient.isEmpty()) {
            var potionBrewing = level.potionBrewing();
            boolean canBrewAny = (!p0.isEmpty() && potionBrewing.hasMix(p0, ingredient))
                    || (!p1.isEmpty() && potionBrewing.hasMix(p1, ingredient))
                    || (!p2.isEmpty() && potionBrewing.hasMix(p2, ingredient));

            if (canBrewAny) {
                brewingTime++;
                if (brewingTime >= 400) {
                    brewingTime = 0;
                    brewingFuel--;
                    if (!p0.isEmpty() && potionBrewing.hasMix(p0, ingredient)) {
                        brewingContainer.setItem(2, potionBrewing.mix(ingredient, p0));
                    }
                    if (!p1.isEmpty() && potionBrewing.hasMix(p1, ingredient)) {
                        brewingContainer.setItem(3, potionBrewing.mix(ingredient, p1));
                    }
                    if (!p2.isEmpty() && potionBrewing.hasMix(p2, ingredient)) {
                        brewingContainer.setItem(4, potionBrewing.mix(ingredient, p2));
                    }
                    ingredient.shrink(1);
                }
                setChanged();
            } else if (brewingTime > 0) {
                brewingTime = 0;
                setChanged();
            }
        } else if (brewingTime > 0) {
            brewingTime = 0;
            setChanged();
        }
    }

    private void tickRanching(ServerLevel sl) {
        if (!hasModularRanchingCard() || !hasAnyRanchAnimal()) {
            if (ranchProgress > 0) {
                ranchProgress = 0;
                setChanged();
            }
            return;
        }

        int standardAnimalsCount = 0;
        int activeBeesCount = 0;
        for (int i = 0; i < RANCH_SOCKETS_COUNT; i++) {
            ItemStack cap = ranchCapsuleContainer.getItem(i);
            if (!cap.isEmpty() && com.cosmicchew.terminalmod.item.AnimalCaptureCapsuleItem.hasAnimal(cap)) {
                com.cosmicchew.terminalmod.item.RanchAnimalType type = com.cosmicchew.terminalmod.item.AnimalCaptureCapsuleItem.getAnimalType(cap);
                if (type == com.cosmicchew.terminalmod.item.RanchAnimalType.BEE) {
                    activeBeesCount++;
                } else if (type != null) {
                    standardAnimalsCount++;
                }
            } else {
                if (beeHoneyLevels[i] != 0 || beeTickProgress[i] != 0) {
                    beeHoneyLevels[i] = 0;
                    beeTickProgress[i] = 0;
                    setChanged();
                }
            }
        }

        if (standardAnimalsCount == 0 && activeBeesCount == 0) {
            if (ranchProgress > 0) {
                ranchProgress = 0;
                setChanged();
            }
            return;
        }

        int energyPerCycle = com.cosmicchew.terminalmod.config.ServerConfig.getRanchingEnergyPerCycle();
        int cycleTicks = Math.max(1, com.cosmicchew.terminalmod.config.ServerConfig.getRanchingCycleTicks());
        int beeStageTicks = Math.max(1, com.cosmicchew.terminalmod.config.ServerConfig.getBeeStageTicks());

        int standardFePerTick = (standardAnimalsCount > 0) ? Math.max(1, (energyPerCycle + cycleTicks - 1) / cycleTicks) : 0;
        int beeFePerTick = (activeBeesCount > 0) ? Math.max(1, (energyPerCycle + beeStageTicks - 1) / beeStageTicks) : 0;
        int totalFePerTick = standardFePerTick + (activeBeesCount * beeFePerTick);

        if (!hasPower() || (!isCreative() && com.cosmicchew.terminalmod.config.ServerConfig.isRequirePower() && storedEnergy < totalFePerTick)) {
            // Gracefully pause without resetting progress
            return;
        }

        if (com.cosmicchew.terminalmod.config.ServerConfig.isRequirePower() && totalFePerTick > 0) {
            consumeEnergy(totalFePerTick);
        }

        boolean anyHarvested = false;

        // 1. Standard Animal Progression (30-second / 600-tick cycle)
        if (standardAnimalsCount > 0) {
            ranchProgress++;
            if (ranchProgress >= cycleTicks) {
                ranchProgress = 0;

                for (int i = 0; i < RANCH_SOCKETS_COUNT; i++) {
                    ItemStack cap = ranchCapsuleContainer.getItem(i);
                    if (cap.isEmpty() || !com.cosmicchew.terminalmod.item.AnimalCaptureCapsuleItem.hasAnimal(cap)) {
                        continue;
                    }

                    try {
                        com.cosmicchew.terminalmod.item.RanchAnimalType type = com.cosmicchew.terminalmod.item.AnimalCaptureCapsuleItem.getAnimalType(cap);
                        if (type == null || type == com.cosmicchew.terminalmod.item.RanchAnimalType.BEE) continue;

                        var customData = cap.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY);
                        CompoundTag tag = customData.copyTag();
                        List<ItemStack> drops = type.getDrops(tag);

                        boolean canFitAll = true;
                        for (ItemStack drop : drops) {
                            if (!canDepositItem(drop)) {
                                canFitAll = false;
                                break;
                            }
                        }
                        if (!canFitAll) {
                            continue;
                        }

                        for (ItemStack drop : drops) {
                            depositItemToDrives(drop.copy());
                            anyHarvested = true;
                        }

                        if (type == com.cosmicchew.terminalmod.item.RanchAnimalType.COW) {
                            if (hasNetworkFluidDrive()) {
                                if (fluidHandler != null && net.neoforged.neoforge.common.NeoForgeMod.MILK.isBound()) {
                                    fluidHandler.fill(new net.neoforged.neoforge.fluids.FluidStack(net.neoforged.neoforge.common.NeoForgeMod.MILK.get(), 1000), net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                                    anyHarvested = true;
                                }
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            }
        } else {
            ranchProgress = 0;
        }

        // 2. Vanilla-Accurate Bee Progression (2400 ticks / 2 min per honeyLevel stage up to 5/5)
        if (activeBeesCount > 0) {
            for (int i = 0; i < RANCH_SOCKETS_COUNT; i++) {
                ItemStack cap = ranchCapsuleContainer.getItem(i);
                if (cap.isEmpty() || !com.cosmicchew.terminalmod.item.AnimalCaptureCapsuleItem.hasAnimal(cap)) continue;
                com.cosmicchew.terminalmod.item.RanchAnimalType type = com.cosmicchew.terminalmod.item.AnimalCaptureCapsuleItem.getAnimalType(cap);
                if (type != com.cosmicchew.terminalmod.item.RanchAnimalType.BEE) continue;

                // If already at 5/5, attempt harvest
                if (beeHoneyLevels[i] >= 5) {
                    ItemStack honeycomb = new ItemStack(Items.HONEYCOMB, 3);
                    ItemStack honeyBottle = new ItemStack(Items.HONEY_BOTTLE, 1);
                    if (canDepositItem(honeycomb) && canDepositItem(honeyBottle)) {
                        depositItemToDrives(honeycomb);
                        depositItemToDrives(honeyBottle);
                        beeHoneyLevels[i] = 0;
                        beeTickProgress[i] = 0;
                        anyHarvested = true;
                        setChanged();
                    }
                    continue;
                }

                beeTickProgress[i]++;
                if (beeTickProgress[i] >= beeStageTicks) {
                    beeTickProgress[i] = 0;
                    beeHoneyLevels[i]++;
                    setChanged();

                    // If reached 5/5, harvest
                    if (beeHoneyLevels[i] >= 5) {
                        ItemStack honeycomb = new ItemStack(Items.HONEYCOMB, 3);
                        ItemStack honeyBottle = new ItemStack(Items.HONEY_BOTTLE, 1);
                        if (canDepositItem(honeycomb) && canDepositItem(honeyBottle)) {
                            depositItemToDrives(honeycomb);
                            depositItemToDrives(honeyBottle);
                            beeHoneyLevels[i] = 0;
                            anyHarvested = true;
                        }
                    }
                }
            }
        }

        if (anyHarvested) {
            setChanged();
            syncAllOpenMenus(null);
        }
    }

    private void tickMobGrinder(ServerLevel sl) {
        if (!hasMobGrindModule() || !hasMobCanister()) {
            if (mobGrinderProgress > 0) {
                mobGrinderProgress = 0;
                setChanged();
            }
            return;
        }

        ItemStack canisterStack = mobCanisterContainer.getItem(0);
        if (com.cosmicchew.terminalmod.item.MobCanisterItem.isDepleted(canisterStack)) {
            if (mobGrinderProgress > 0) {
                mobGrinderProgress = 0;
                setChanged();
            }
            return;
        }

        net.minecraft.resources.Identifier entityId = getActiveMobEntityId();
        net.minecraft.world.entity.EntityType<?> targetEntityType = entityId != null
                ? net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(entityId).orElse(null)
                : null;
        if (targetEntityType == null) {
            if (mobGrinderProgress > 0) {
                mobGrinderProgress = 0;
                setChanged();
            }
            return;
        }

        int energyPerCycle = com.cosmicchew.terminalmod.config.ServerConfig.getMobGrinderEnergyPerCycle();
        int cycleTicks = Math.max(1, com.cosmicchew.terminalmod.config.ServerConfig.getMobGrinderCycleTicks());
        int fePerTick = Math.max(1, (energyPerCycle + cycleTicks - 1) / cycleTicks);

        if (!hasPower() || (!isCreative() && com.cosmicchew.terminalmod.config.ServerConfig.isRequirePower() && storedEnergy < fePerTick)) {
            // Gracefully pause without resetting progress
            return;
        }

        if (com.cosmicchew.terminalmod.config.ServerConfig.isRequirePower() && fePerTick > 0) {
            consumeEnergy(fePerTick);
        }

        mobGrinderProgress++;
        if (mobGrinderProgress >= cycleTicks) {
            mobGrinderProgress = 0;

            try {
                // Generate drops via simulated player kill loot table
                List<ItemStack> drops = new ArrayList<>();
                java.util.Optional<ResourceKey<LootTable>> optLootKey = targetEntityType.getDefaultLootTable();
                LootTable lootTable = optLootKey.map(k -> sl.getServer().reloadableRegistries().getLootTable(k)).orElse(null);

                net.neoforged.neoforge.common.util.FakePlayer fakePlayer =
                        net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(sl);
                DamageSource playerDamage = sl.damageSources().playerAttack(fakePlayer);

                Entity dummy = null;
                try {
                    dummy = targetEntityType.create(sl, net.minecraft.world.entity.EntitySpawnReason.NATURAL);
                } catch (Throwable ignored) {}

                LootParams.Builder builder = new LootParams.Builder(sl)
                        .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(worldPosition))
                        .withParameter(LootContextParams.DAMAGE_SOURCE, playerDamage)
                        .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, fakePlayer)
                        .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, fakePlayer)
                        .withOptionalParameter(LootContextParams.LAST_DAMAGE_PLAYER, fakePlayer);

                if (dummy != null) {
                    builder.withParameter(LootContextParams.THIS_ENTITY, dummy);
                }

                if (lootTable != null) {
                    try {
                        drops = new ArrayList<>(lootTable.getRandomItems(builder.create(LootContextParamSets.ENTITY)));
                    } catch (Throwable t) {
                        try {
                            drops = new ArrayList<>(lootTable.getRandomItems(builder.create(LootContextParamSets.EMPTY)));
                        } catch (Throwable ignored) {}
                    }
                }

                // Strip any MobEssenceItem stacks rolled by MobEssenceLootModifier from simulated kills
                drops.removeIf(stack -> stack.isEmpty() || stack.getItem() instanceof com.cosmicchew.terminalmod.item.MobEssenceItem);

                // If drops came back empty, provide signature mob drop
                if (drops.isEmpty()) {
                    Item signatureDrop = com.cosmicchew.terminalmod.mobgrind.DynamicMobCatalog.getSignatureDrop(targetEntityType);
                    if (signatureDrop != null && signatureDrop != Items.AIR) {
                        drops.add(new ItemStack(signatureDrop, 1 + sl.getRandom().nextInt(2)));
                    }
                }

                // Dedicated flat partial-refund roll for 1x matching Mob Essence (no boss multiplier or Looting bonuses)
                double refundChance = com.cosmicchew.terminalmod.config.ServerConfig.getMobGrinderEssenceRefundChance();
                if (refundChance > 0.0 && sl.getRandom().nextDouble() < refundChance) {
                    com.cosmicchew.terminalmod.mobgrind.MobGrindType legacy =
                            com.cosmicchew.terminalmod.mobgrind.MobGrindType.fromEntityType(targetEntityType);
                    if (canisterStack.getItem() instanceof com.cosmicchew.terminalmod.item.MobCanisterItem mci
                            && mci.getMobType() != null && legacy != null && legacy.getEssenceItem() != null) {
                        drops.add(new ItemStack(legacy.getEssenceItem(), 1));
                    } else {
                        drops.add(com.cosmicchew.terminalmod.mobgrind.DynamicMobCatalog.createEssenceStack(entityId, 1));
                    }
                }

                // Check if all drops can fit in Terminal storage
                boolean canFitAll = true;
                for (ItemStack drop : drops) {
                    if (!drop.isEmpty() && !canDepositItem(drop)) {
                        canFitAll = false;
                        break;
                    }
                }

                if (canFitAll) {
                    for (ItemStack drop : drops) {
                        if (!drop.isEmpty()) {
                            depositItemToDrives(drop.copy());
                        }
                    }
                    // Consume 1 durability from the socketed Mob Canister without destroying it at 0
                    com.cosmicchew.terminalmod.item.MobCanisterItem.consumeDurability(canisterStack, 1);
                    mobCanisterContainer.setChanged();
                    syncAllOpenMenus(null);
                }
            } catch (Throwable ignored) {}

            setChanged();
        }
    }

    private void tickFarm(ServerLevel sl) {
        java.util.Set<FarmType> activeTypes = getActiveFarmTypes();
        if (activeTypes.isEmpty()) return;

        int randomTickSpeed = sl.getGameRules().get(GameRules.RANDOM_TICK_SPEED);
        boolean changed = false;

        // 1. Exact Vanilla Random-Tick Growth Simulation across 80 outer plots for EVERY active FarmType
        if (randomTickSpeed > 0) {
            for (FarmType farmType : activeTypes) {
                SimpleContainer grid = getFarmGridContainer(farmType);
                int[] stages = getFarmGrowthStages(farmType);
                boolean hydrated = isFarmHydrated(farmType);

                for (int i = 0; i < FARM_GRID_SIZE; i++) {
                    if (i == WATER_SLOT_INDEX) continue;

                    ItemStack planted = grid.getItem(i);
                    if (planted.isEmpty()) continue;
                    if (!farmType.isAcceptedPlant(planted.getItem())) continue;

                    // Simulated Light Level 15: permanent light >= 9 condition satisfied!
                    // Vanilla random tick probability: randomTickSpeed / 4096.0 per game tick
                    if (sl.getRandom().nextInt(4096) < randomTickSpeed) {
                        if (farmType.isCrop()) {
                            // Moisture 7 (hydrated) -> points = 4.0F, chance 1 / (floor(25.0 / points) + 1) = 1/7
                            // Moisture 0 (dry) -> points = 1.0F, chance 1 / 26
                            float points = (hydrated || !farmType.requiresHydration()) ? 4.0F : 1.0F;
                            int prob = (int)(25.0F / points) + 1;
                            if (sl.getRandom().nextInt(prob) == 0) {
                                if (stages[i] < farmType.getMaxAge()) {
                                    stages[i] = Math.min(farmType.getMaxAge(), stages[i] + 1);
                                    if (stages[i] >= farmType.getMaxAge()) {
                                        if (harvestPlot(sl, farmType, i)) {
                                            // Harvested & reset to 0
                                        }
                                    }
                                    changed = true;
                                } else {
                                    if (harvestPlot(sl, farmType, i)) {
                                        changed = true;
                                    }
                                }
                            }
                        } else {
                            // Saplings: 1/7 chance per random tick to advance stage / mature tree
                            if (sl.getRandom().nextInt(7) == 0) {
                                if (stages[i] < farmType.getMaxAge()) {
                                    stages[i] = Math.min(farmType.getMaxAge(), stages[i] + 1);
                                    if (stages[i] >= farmType.getMaxAge()) {
                                        if (harvestPlot(sl, farmType, i)) {
                                            // Harvested & reset to 0
                                        }
                                    }
                                    changed = true;
                                } else {
                                    if (harvestPlot(sl, farmType, i)) {
                                        changed = true;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Bone Meal Acceleration:
        // Consumes 1 bone meal every 20 ticks (1s) to advance a growing plot across any active FarmType
        if (sl.getGameTime() % 20 == 0) {
            ItemStack bm = farmBoneMealContainer.getItem(0);
            if (!bm.isEmpty() && bm.is(Items.BONE_MEAL) && bm.getCount() > 0) {
                record GrowingTarget(FarmType farmType, int slot) {}
                List<GrowingTarget> growingPlots = new ArrayList<>();
                for (FarmType ft : activeTypes) {
                    SimpleContainer grid = getFarmGridContainer(ft);
                    int[] stages = getFarmGrowthStages(ft);
                    for (int i = 0; i < FARM_GRID_SIZE; i++) {
                        if (i == WATER_SLOT_INDEX) continue;
                        ItemStack planted = grid.getItem(i);
                        if (!planted.isEmpty() && ft.isAcceptedPlant(planted.getItem())) {
                            if (stages[i] < ft.getMaxAge()) {
                                growingPlots.add(new GrowingTarget(ft, i));
                            }
                        }
                    }
                }

                if (!growingPlots.isEmpty()) {
                    GrowingTarget target = growingPlots.get(sl.getRandom().nextInt(growingPlots.size()));
                    FarmType ft = target.farmType();
                    int slot = target.slot();
                    int[] stages = getFarmGrowthStages(ft);

                    bm.shrink(1);
                    if (ft.isCrop()) {
                        // Vanilla CropBlock bone meal: advances 2 to 5 stages
                        int adv = 2 + sl.getRandom().nextInt(4);
                        stages[slot] = Math.min(ft.getMaxAge(), stages[slot] + adv);
                        if (stages[slot] >= ft.getMaxAge()) {
                            harvestPlot(sl, ft, slot);
                        }
                    } else {
                        // Vanilla SaplingBlock bone meal: 45% chance to advance stage
                        if (sl.getRandom().nextFloat() < 0.45F) {
                            stages[slot] = Math.min(ft.getMaxAge(), stages[slot] + 1);
                            if (stages[slot] >= ft.getMaxAge()) {
                                harvestPlot(sl, ft, slot);
                            }
                        }
                    }
                    changed = true;
                }
            }
        }

        // 3. Continuous Auto-Harvest Collector (runs every 20 ticks / 1s):
        // Automatically checks for any mature plots across all active FarmTypes
        // and routes their harvested drops into connected storage drives,
        // resetting stages back to 0 so plots never stall at full growth!
        if (sl.getGameTime() % 20 == 0) {
            for (FarmType ft : activeTypes) {
                SimpleContainer grid = getFarmGridContainer(ft);
                int[] stages = getFarmGrowthStages(ft);
                for (int i = 0; i < FARM_GRID_SIZE; i++) {
                    if (i == WATER_SLOT_INDEX) continue;
                    ItemStack planted = grid.getItem(i);
                    if (!planted.isEmpty() && ft.isAcceptedPlant(planted.getItem())) {
                        if (stages[i] >= ft.getMaxAge()) {
                            if (harvestPlot(sl, ft, i)) {
                                changed = true;
                            }
                        }
                    }
                }
            }
        }

        if (changed) {
            setChanged();
            syncAllOpenMenus(null);
        }
    }

    private List<ItemStack> getLootForBlock(ServerLevel sl, Block block, BlockState state, LootParams params) {
        if (params == null || state == null) return List.of();
        try {
            var optKey = block.getLootTable();
            if (optKey.isPresent()) {
                return sl.getServer().reloadableRegistries().getLootTable(optKey.get()).getRandomItems(params);
            }
        } catch (Throwable t) {
            // Safe fallback if loot table generation fails
        }
        return List.of();
    }

    private boolean harvestPlot(ServerLevel sl, FarmType farmType, int slot) {
        SimpleContainer grid = getFarmGridContainer(farmType);
        int[] stages = getFarmGrowthStages(farmType);

        ItemStack planted = grid.getItem(slot);
        if (planted.isEmpty() || !farmType.isAcceptedPlant(planted.getItem())) {
            return false;
        }

        // 1. Gather drops for farmType with full vanilla drop fidelity
        List<ItemStack> drops = new ArrayList<>();
        BlockState matureState = farmType.getMatureBlockState();
        LootParams params = null;
        try {
            params = new LootParams.Builder(sl)
                    .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(worldPosition))
                    .withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                    .withParameter(LootContextParams.BLOCK_STATE, matureState)
                    .create(LootContextParamSets.BLOCK);
        } catch (Throwable t) {
            // Safe fallback if LootParams creation fails
        }

        if (farmType.isCrop()) {
            switch (farmType) {
                case WHEAT -> {
                    // Wheat: 1 Wheat + 1-3 Wheat Seeds
                    List<ItemStack> loot = (params != null) ? getLootForBlock(sl, Blocks.WHEAT, matureState, params) : List.of();
                    if (!loot.isEmpty()) {
                        drops.addAll(loot);
                    } else {
                        drops.add(new ItemStack(Items.WHEAT, 1));
                        drops.add(new ItemStack(Items.WHEAT_SEEDS, 1 + sl.getRandom().nextInt(3)));
                    }
                    boolean hasWheat = drops.stream().anyMatch(s -> s.is(Items.WHEAT) && s.getCount() > 0);
                    if (!hasWheat) drops.add(new ItemStack(Items.WHEAT, 1));
                }
                case CARROT -> {
                    // Carrot: 2-4 Carrots
                    List<ItemStack> loot = (params != null) ? getLootForBlock(sl, Blocks.CARROTS, matureState, params) : List.of();
                    if (!loot.isEmpty()) {
                        drops.addAll(loot);
                    } else {
                        drops.add(new ItemStack(Items.CARROT, 2 + sl.getRandom().nextInt(3)));
                    }
                    boolean hasCarrot = drops.stream().anyMatch(s -> s.is(Items.CARROT) && s.getCount() > 0);
                    if (!hasCarrot) drops.add(new ItemStack(Items.CARROT, 2 + sl.getRandom().nextInt(3)));
                }
                case POTATO -> {
                    // Potato: 2-4 Potatoes (+ rare Poisonous Potato)
                    List<ItemStack> loot = (params != null) ? getLootForBlock(sl, Blocks.POTATOES, matureState, params) : List.of();
                    if (!loot.isEmpty()) {
                        drops.addAll(loot);
                    } else {
                        drops.add(new ItemStack(Items.POTATO, 2 + sl.getRandom().nextInt(3)));
                        if (sl.getRandom().nextFloat() < 0.02F) {
                            drops.add(new ItemStack(Items.POISONOUS_POTATO, 1));
                        }
                    }
                    boolean hasPotato = drops.stream().anyMatch(s -> s.is(Items.POTATO) && s.getCount() > 0);
                    if (!hasPotato) drops.add(new ItemStack(Items.POTATO, 2 + sl.getRandom().nextInt(3)));
                }
                case PUMPKIN -> {
                    drops.add(new ItemStack(Items.PUMPKIN, 1));
                }
                case WATERMELON -> {
                    // Watermelon: 3-7 Melon Slices (+ 20% chance melon seeds)
                    drops.add(new ItemStack(Items.MELON_SLICE, 3 + sl.getRandom().nextInt(5)));
                    if (sl.getRandom().nextFloat() < 0.20F) {
                        drops.add(new ItemStack(Items.MELON_SEEDS, 1 + sl.getRandom().nextInt(2)));
                    }
                }
                case BEETROOT -> {
                    // Beetroot: 1 Beetroot + 1-3 Beetroot Seeds
                    List<ItemStack> loot = (params != null) ? getLootForBlock(sl, Blocks.BEETROOTS, matureState, params) : List.of();
                    if (!loot.isEmpty()) {
                        drops.addAll(loot);
                    } else {
                        drops.add(new ItemStack(Items.BEETROOT, 1));
                        drops.add(new ItemStack(Items.BEETROOT_SEEDS, 1 + sl.getRandom().nextInt(3)));
                    }
                    boolean hasBeetroot = drops.stream().anyMatch(s -> s.is(Items.BEETROOT) && s.getCount() > 0);
                    if (!hasBeetroot) drops.add(new ItemStack(Items.BEETROOT, 1));
                }
                case SUGAR_CANE -> drops.add(new ItemStack(Items.SUGAR_CANE, 2 + sl.getRandom().nextInt(2)));
                case CACTUS -> drops.add(new ItemStack(Items.CACTUS, 2 + sl.getRandom().nextInt(2)));
                case BAMBOO -> drops.add(new ItemStack(Items.BAMBOO, 2 + sl.getRandom().nextInt(3)));
                case SWEET_BERRY -> drops.add(new ItemStack(Items.SWEET_BERRIES, 2 + sl.getRandom().nextInt(3)));
                case COCOA -> drops.add(new ItemStack(Items.COCOA_BEANS, 2 + sl.getRandom().nextInt(2)));
                case KELP -> drops.add(new ItemStack(Items.KELP, 2 + sl.getRandom().nextInt(3)));
                case GLOW_BERRY -> drops.add(new ItemStack(Items.GLOW_BERRIES, 2 + sl.getRandom().nextInt(2)));
                case TORCHFLOWER -> {
                    drops.add(new ItemStack(Items.TORCHFLOWER, 1));
                    drops.add(new ItemStack(Items.TORCHFLOWER_SEEDS, 1 + sl.getRandom().nextInt(2)));
                }
                case NETHER_WART -> drops.add(new ItemStack(Items.NETHER_WART, 2 + sl.getRandom().nextInt(3)));
                case RED_MUSHROOM -> drops.add(new ItemStack(Items.RED_MUSHROOM, 1 + sl.getRandom().nextInt(3)));
                case BROWN_MUSHROOM -> drops.add(new ItemStack(Items.BROWN_MUSHROOM, 1 + sl.getRandom().nextInt(3)));
                case CRIMSON_FUNGUS -> drops.add(new ItemStack(Items.CRIMSON_FUNGUS, 1 + sl.getRandom().nextInt(3)));
                case WARPED_FUNGUS -> drops.add(new ItemStack(Items.WARPED_FUNGUS, 1 + sl.getRandom().nextInt(3)));
                case INDUSTRIAL_HEMP -> {
                    drops.add(new ItemStack(com.cosmicchew.terminalmod.init.ModItems.HEMP_FIBER.get(), 2 + sl.getRandom().nextInt(2)));
                    drops.add(new ItemStack(com.cosmicchew.terminalmod.init.ModItems.INDUSTRIAL_HEMP_SEEDS.get(), 1 + sl.getRandom().nextInt(2)));
                }
                case MULBERRY -> {
                    drops.add(new ItemStack(com.cosmicchew.terminalmod.init.ModItems.MULBERRY_LEAF.get(), 2 + sl.getRandom().nextInt(2)));
                    drops.add(new ItemStack(com.cosmicchew.terminalmod.init.ModItems.MULBERRY_SEEDS.get(), 1 + sl.getRandom().nextInt(2)));
                }
                default -> {
                    drops.add(new ItemStack(farmType.getPrimaryDrop(), 2));
                    drops.add(new ItemStack(farmType.getSeedItem(), 1));
                }
            }
        } else {
            // Forest tree: 4-6 logs + 1-2 saplings guaranteed + 1-3 sticks (+ 25% apple for oak / dark oak)
            int logCount = 4 + sl.getRandom().nextInt(3);
            drops.add(new ItemStack(farmType.getPrimaryDrop(), logCount));

            int saplingCount = 1 + sl.getRandom().nextInt(2);
            drops.add(new ItemStack(farmType.getSeedItem(), saplingCount));

            int stickCount = 1 + sl.getRandom().nextInt(3);
            drops.add(new ItemStack(Items.STICK, stickCount));

            if (farmType == FarmType.OAK || farmType == FarmType.DARK_OAK) {
                if (sl.getRandom().nextFloat() < 0.25F) {
                    drops.add(new ItemStack(Items.APPLE, 1));
                }
            }

            // Leaves loot (extra saplings/sticks/apples)
            Block leavesBlock = farmType.getLeavesBlock();
            if (leavesBlock != null) {
                try {
                    LootParams leafParams = new LootParams.Builder(sl)
                            .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(worldPosition))
                            .withParameter(LootContextParams.TOOL, ItemStack.EMPTY)
                            .withParameter(LootContextParams.BLOCK_STATE, leavesBlock.defaultBlockState())
                            .create(LootContextParamSets.BLOCK);
                    int leafCount = 8 + sl.getRandom().nextInt(5);
                    for (int lf = 0; lf < leafCount; lf++) {
                        drops.addAll(getLootForBlock(sl, leavesBlock, leavesBlock.defaultBlockState(), leafParams));
                    }
                } catch (Throwable t) {
                    // Safe fallback
                }
            }
        }

        if (drops.isEmpty()) {
            drops.add(new ItemStack(farmType.getPrimaryDrop(), farmType.isCrop() ? 2 : 4));
            drops.add(new ItemStack(farmType.getSeedItem(), 1));
        }

        // 2. Storage capacity verification across all drops
        for (ItemStack drop : drops) {
            if (drop.isEmpty()) continue;
            if (!canDepositItem(drop)) {
                // Storage full! Pause this plot until space is available
                return false;
            }
        }

        // 3. Deposit all drops into Terminal storage network / disk drive
        for (ItemStack drop : drops) {
            if (!drop.isEmpty()) {
                depositItemToDrives(drop);
            }
        }

        // 4. Reset mature plot back to stage 0 for continuous looping growth cycles
        stages[slot] = 0;
        return true;
    }

    public boolean canDepositItem(ItemStack stack) {
        if (stack.isEmpty() || level == null) return true;
        synchronized (openMenus) {
            if (!openMenus.isEmpty()) {
                for (TerminalMenu menu : openMenus) {
                    if (menu.isMenuOpen()) {
                        return menu.canAcceptItem(stack);
                    }
                }
            }
        }

        List<AvailableDrive> itemDrives = getAllItemDrives();
        boolean anyDriveAccepts = false;
        for (AvailableDrive d : itemDrives) {
            if (ItemDiskDriveItem.canAcceptItem(d.drive(), stack)) {
                anyDriveAccepts = true;
                break;
            }
        }
        boolean globalBlocked = isGlobalTagBlocked(stack);

        if (globalBlocked || (!itemDrives.isEmpty() && !anyDriveAccepts)) {
            ItemStack simDivert = divertToAdjacentInventories(stack, true);
            return simDivert.getCount() < stack.getCount();
        }

        storageNetwork.updateTopology(level, worldPosition);
        ItemStack simRemaining = storageNetwork.insertItemToAttached(level, stack.copy(), true);
        if (simRemaining.isEmpty()) return true;

        if (itemDrives.isEmpty()) return false;
        for (AvailableDrive d : itemDrives) {
            if (!(d.drive().getItem() instanceof ItemDiskDriveItem itemDrive)) continue;
            if (!ItemDiskDriveItem.canAcceptItem(d.drive(), simRemaining)) continue;
            List<StoredItemStack> storedItems = ItemDiskDriveItem.loadItems(level.registryAccess(), d.drive());
            for (StoredItemStack entry : storedItems) {
                if (ItemStack.isSameItemSameComponents(entry.getPrototype(), simRemaining)) {
                    return true;
                }
            }
            if (storedItems.size() < itemDrive.getMaxStorageSlots()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Deposits item directly into the installed Item Disk Drive (Bay 0) or connected Drive Bays.
     * Used by hoppers, pipes, and magnet vacuum.
     * When players are viewing the block, delegates to the open menu for instant live synchronization!
     */
    public boolean depositItemToDrives(ItemStack stack) {
        if (stack.isEmpty() || level == null) return false;
        int accepted = insertItemInternal(stack, false, false);
        return accepted > 0;
    }

    public int insertItemToDrives(ItemStack stack, boolean simulate) {
        return insertItemInternal(stack, simulate, false);
    }

    public ItemStack insertItemToDrivesAndReturnRemainder(ItemStack stack) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack working = stack.copy();
        insertItemInternal(working, false, false);
        return working;
    }

    public int insertItemInternal(ItemStack stack, boolean simulate) {
        return insertItemInternal(stack, simulate, true, null);
    }

    public int insertItemInternal(ItemStack stack, boolean simulate, boolean allowExternalRouting) {
        return insertItemInternal(stack, simulate, allowExternalRouting, null);
    }

    public int insertItemInternal(ItemStack stack, boolean simulate, boolean allowExternalRouting,
                                  @Nullable net.neoforged.neoforge.transfer.transaction.TransactionContext tx) {
        if (stack.isEmpty() || level == null) return 0;
        int originalCount = stack.getCount();

        if (!simulate) {
            synchronized (openMenus) {
                if (!openMenus.isEmpty()) {
                    for (TerminalMenu menu : openMenus) {
                        if (menu.isMenuOpen()) {
                            ItemStack toDeposit = stack.copy();
                            boolean result = menu.depositItemFromExternal(toDeposit, allowExternalRouting, tx);
                            if (result) {
                                int accepted = originalCount - toDeposit.getCount();
                                stack.setCount(toDeposit.getCount());
                                return accepted;
                            }
                        }
                    }
                }
            }
        } else {
            synchronized (openMenus) {
                if (!openMenus.isEmpty()) {
                    for (TerminalMenu menu : openMenus) {
                        if (menu.isMenuOpen() && menu.canAcceptItem(stack, allowExternalRouting, tx)) {
                            return originalCount;
                        }
                    }
                }
            }
        }

        // 1. Check Global Tag Block or Item Drive partition / blacklist rejection across all available drives
        boolean globalBlocked = isGlobalTagBlocked(stack);
        List<AvailableDrive> itemDrives = getAllItemDrives();

        boolean anyDriveAccepts = false;
        for (AvailableDrive d : itemDrives) {
            if (ItemDiskDriveItem.canAcceptItem(d.drive(), stack)) {
                anyDriveAccepts = true;
                break;
            }
        }

        if (globalBlocked || (!itemDrives.isEmpty() && !anyDriveAccepts)) {
            if (!allowExternalRouting) return 0;
            ItemStack simDivert = divertToAdjacentInventories(stack, simulate, tx);
            int diverted = originalCount - simDivert.getCount();
            if (!simulate) {
                stack.setCount(simDivert.getCount());
                if (diverted > 0) {
                    setChanged();
                    syncAllOpenMenus(null);
                }
            }
            return diverted;
        }

        // Fallback when no menu is open:
        // 1. Try attached leaf inventories first (AE2 Storage-bus behavior)
        ItemStack working = stack;
        if (allowExternalRouting) {
            storageNetwork.updateTopology(level, worldPosition);
            working = storageNetwork.insertItemToAttached(level, stack, simulate, tx);
            if (working.isEmpty()) {
                if (!simulate) {
                    stack.setCount(0);
                    setChanged();
                    syncAllOpenMenus(null);
                }
                return originalCount;
            }
        }

        if (itemDrives.isEmpty()) {
            int accepted = originalCount - working.getCount();
            if (!simulate) {
                stack.setCount(working.getCount());
                if (accepted > 0) {
                    setChanged();
                    syncAllOpenMenus(null);
                }
            }
            return accepted;
        }

        // 2. Try Item Disk Drives across the network with 3-pass insertion order:
        // Pass 1: Whitelist (Partition) drives matching this item, sorted by priority descending
        for (AvailableDrive d : itemDrives) {
            if (ItemDiskDriveItem.getFilterMode(d.drive()) == ItemDiskDriveItem.FilterMode.WHITELIST
                    && ItemDiskDriveItem.canAcceptItem(d.drive(), working)) {
                if (canDriveAcceptStack(d, working)) {
                    if (!simulate) {
                        insertStackIntoItemDrive(d, working);
                        stack.setCount(working.getCount());
                        setChanged();
                        syncAllOpenMenus(null);
                    }
                    return originalCount;
                }
            }
        }

        // Pass 2: Drives that already contain this item (if not blocked), sorted by priority descending
        for (AvailableDrive d : itemDrives) {
            if (ItemDiskDriveItem.canAcceptItem(d.drive(), working)) {
                List<StoredItemStack> stored = ItemDiskDriveItem.loadItems(level.registryAccess(), d.drive());
                boolean hasItem = false;
                for (StoredItemStack s : stored) {
                    if (ItemStack.isSameItemSameComponents(s.getPrototype(), working)) {
                        hasItem = true;
                        break;
                    }
                }
                if (hasItem && canDriveAcceptStack(d, working)) {
                    if (!simulate) {
                        insertStackIntoItemDrive(d, working);
                        stack.setCount(working.getCount());
                        setChanged();
                        syncAllOpenMenus(null);
                    }
                    return originalCount;
                }
            }
        }

        // Pass 3: Any remaining non-full, non-blocked drives, sorted by priority descending
        for (AvailableDrive d : itemDrives) {
            if (ItemDiskDriveItem.canAcceptItem(d.drive(), working)) {
                if (canDriveAcceptStack(d, working)) {
                    if (!simulate) {
                        insertStackIntoItemDrive(d, working);
                        stack.setCount(working.getCount());
                        setChanged();
                        syncAllOpenMenus(null);
                    }
                    return originalCount;
                }
            }
        }

        int accepted = originalCount - working.getCount();
        if (!simulate) {
            stack.setCount(working.getCount());
            if (accepted > 0) {
                setChanged();
                syncAllOpenMenus(null);
            }
        }
        return accepted;
    }

    private boolean canDriveAcceptStack(AvailableDrive d, ItemStack stack) {
        if (stack.isEmpty() || level == null || !(d.drive().getItem() instanceof ItemDiskDriveItem itemDrive)) return false;
        List<StoredItemStack> storedItems = ItemDiskDriveItem.loadItems(level.registryAccess(), d.drive());
        for (StoredItemStack entry : storedItems) {
            if (ItemStack.isSameItemSameComponents(entry.getPrototype(), stack)) {
                return true;
            }
        }
        return storedItems.size() < itemDrive.getMaxStorageSlots();
    }

    public ItemStack insertItemAndReturnRemainder(ItemStack stack) {
        if (stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack working = stack.copy();
        insertItemInternal(working, false);
        return working;
    }

    private boolean insertStackIntoItemDrive(AvailableDrive d, ItemStack stack) {
        if (stack.isEmpty() || !(d.drive().getItem() instanceof ItemDiskDriveItem itemDrive)) return false;
        List<StoredItemStack> storedItems = new ArrayList<>(ItemDiskDriveItem.loadItems(level.registryAccess(), d.drive()));
        boolean merged = false;

        for (StoredItemStack entry : storedItems) {
            if (ItemStack.isSameItemSameComponents(entry.getPrototype(), stack)) {
                entry.setCount(entry.getCount() + stack.getCount());
                stack.setCount(0);
                merged = true;
                break;
            }
        }

        if (!merged && storedItems.size() < itemDrive.getMaxStorageSlots()) {
            storedItems.add(new StoredItemStack(storedItems.size(), stack.copyWithCount(1), stack.getCount()));
            stack.setCount(0);
            merged = true;
        }

        if (merged) {
            ItemDiskDriveItem.saveItems(level.registryAccess(), d.drive(), storedItems);
            d.saver().accept(d.drive());
            d.markDirty().run();
            return true;
        }
        return false;
    }

    public ItemStack extractItemFromDrives(ItemStack prototype, int count) {
        return extractItemFromDrives(prototype, count, true);
    }

    public ItemStack extractItemFromDrives(ItemStack prototype, int count, boolean matchComponents) {
        if (prototype.isEmpty() || count <= 0 || level == null) return ItemStack.EMPTY;

        synchronized (openMenus) {
            for (TerminalMenu menu : openMenus) {
                if (menu.isMenuOpen()) {
                    return menu.extractItemFromExternal(prototype, count, matchComponents);
                }
            }
        }

        // Fallback when no menu is open:
        storageNetwork.updateTopology(level, worldPosition);
        int needed = count;
        ItemStack totalExtracted = ItemStack.EMPTY;

        // 1. Try extracting from attached leaf inventories first
        ItemStack fromAttached = storageNetwork.extractItemFromAttached(level, prototype, needed, false, matchComponents);
        if (!fromAttached.isEmpty()) {
            totalExtracted = fromAttached.copy();
            needed -= fromAttached.getCount();
        }

        if (needed <= 0) {
            setChanged();
            syncAllOpenMenus(null);
            return totalExtracted;
        }

        // 2. Try Item Disk Drives across the network
        List<AvailableDrive> itemDrives = getAllItemDrives();
        for (AvailableDrive d : itemDrives) {
            if (needed <= 0) break;
            boolean isCreativeDrive = d.drive().getItem() instanceof ItemDiskDriveItem driveItem && driveItem.getTier().isCreative();
            List<StoredItemStack> items = new ArrayList<>(ItemDiskDriveItem.loadItems(level.registryAccess(), d.drive()));
            boolean modified = false;
            for (int i = 0; i < items.size(); i++) {
                StoredItemStack entry = items.get(i);
                boolean match = matchComponents
                        ? ItemStack.isSameItemSameComponents(entry.getPrototype(), prototype)
                        : ItemStack.isSameItem(entry.getPrototype(), prototype);
                if (match) {
                    int extracted = (int) Math.min((long) needed, entry.getCount());
                    if (totalExtracted.isEmpty()) {
                        totalExtracted = entry.getPrototype().copyWithCount(extracted);
                    } else {
                        totalExtracted.grow(extracted);
                    }
                    needed -= extracted;
                    if (!isCreativeDrive) {
                        entry.setCount(entry.getCount() - extracted);
                        if (entry.getCount() <= 0) {
                            items.remove(i);
                        }
                        modified = true;
                    }
                    break;
                }
            }
            if (modified) {
                ItemDiskDriveItem.saveItems(level.registryAccess(), d.drive(), items);
                d.saver().accept(d.drive());
                d.markDirty().run();
            }
        }

        syncAllOpenMenus(null);
        return totalExtracted;
    }

    public int getStoredItemCount(ItemStack prototype) {
        return getStoredItemCount(prototype, true);
    }

    public int getStoredItemCount(ItemStack prototype, boolean matchComponents) {
        if (prototype.isEmpty() || level == null) return 0;

        synchronized (openMenus) {
            for (TerminalMenu menu : openMenus) {
                if (menu.isMenuOpen()) {
                    return menu.getStoredItemCount(prototype, matchComponents);
                }
            }
        }

        storageNetwork.updateTopology(level, worldPosition);
        int total = storageNetwork.getAttachedItemCount(level, prototype, matchComponents);

        for (AvailableDrive d : getAllItemDrives()) {
            List<StoredItemStack> items = ItemDiskDriveItem.loadItems(level.registryAccess(), d.drive());
            for (StoredItemStack entry : items) {
                boolean match = matchComponents
                        ? ItemStack.isSameItemSameComponents(entry.getPrototype(), prototype)
                        : ItemStack.isSameItem(entry.getPrototype(), prototype);
                if (match) {
                    total += (int) Math.min((long) Integer.MAX_VALUE - total, entry.getCount());
                    break;
                }
            }
        }
        return total;
    }

    public List<ItemStack> getDistinctStoredItemPrototypes() {
        if (level == null) return Collections.emptyList();
        synchronized (openMenus) {
            for (TerminalMenu menu : openMenus) {
                if (menu.isMenuOpen()) {
                    return menu.getDistinctItemPrototypes();
                }
            }
        }
        List<ItemStack> list = new ArrayList<>();
        Set<net.minecraft.world.item.Item> seen = new HashSet<>();
        var registries = level.registryAccess();
        for (AvailableDrive d : getAllItemDrives()) {
            List<StoredItemStack> items = ItemDiskDriveItem.loadItems(registries, d.drive());
            for (StoredItemStack s : items) {
                if (s.getCount() > 0 && !s.getPrototype().isEmpty()) {
                    if (seen.add(s.getPrototype().getItem())) {
                        list.add(s.getPrototype().copy());
                    }
                }
            }
        }
        return list;
    }

    public boolean canAcceptItem(ItemStack stack) {
        if (stack.isEmpty() || level == null) return false;

        storageNetwork.updateTopology(level, worldPosition);
        ItemStack simRemainder = storageNetwork.insertItemToAttached(level, stack, true);
        if (simRemainder.getCount() < stack.getCount()) {
            return true;
        }

        for (AvailableDrive d : getAllItemDrives()) {
            if (!(d.drive().getItem() instanceof ItemDiskDriveItem itemDrive)) continue;
            if (!ItemDiskDriveItem.canAcceptItem(d.drive(), stack)) continue;
            List<StoredItemStack> items = ItemDiskDriveItem.loadItems(level.registryAccess(), d.drive());
            for (StoredItemStack entry : items) {
                if (ItemStack.isSameItemSameComponents(entry.getPrototype(), stack)) {
                    return true;
                }
            }
            if (items.size() < itemDrive.getMaxStorageSlots()) {
                return true;
            }
        }
        return false;
    }

    public void dropContents(Level level, BlockPos pos) {
        // Prevent spilling contents onto ground: all items and drives are preserved inside the item block!
    }

    public ItemStack createItemWithData(Block block) {
        ItemStack stack = new ItemStack(block);
        if (level != null) {
            net.minecraft.util.ProblemReporter reporter = net.minecraft.util.ProblemReporter.DISCARDING;
            net.minecraft.world.level.storage.TagValueOutput out =
                    net.minecraft.world.level.storage.TagValueOutput.createWithContext(reporter, level.registryAccess());
            this.saveAdditional(out);
            CompoundTag tag = out.buildResult();
            stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                    net.minecraft.world.item.component.CustomData.of(tag));
        }
        return stack;
    }

    public void loadFromItem(ItemStack stack) {
        if (stack.isEmpty() || level == null) return;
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

    private final net.neoforged.neoforge.fluids.capability.IFluidHandler fluidHandler = new net.neoforged.neoforge.fluids.capability.IFluidHandler() {
        @Override
        public int getTanks() {
            List<AvailableDrive> fluidDrives = getAllFluidDrives();
            int total = 0;
            for (AvailableDrive d : fluidDrives) {
                total += FluidDiskDriveItem.loadFluids(d.drive()).size();
            }
            return Math.max(1, total);
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack getFluidInTank(int tank) {
            List<AvailableDrive> fluidDrives = getAllFluidDrives();
            int current = 0;
            for (AvailableDrive d : fluidDrives) {
                List<com.cosmicchew.terminalmod.storage.StoredFluidStack> fluids = FluidDiskDriveItem.loadFluids(d.drive());
                if (tank < current + fluids.size()) {
                    var entry = fluids.get(tank - current);
                    if (!entry.isEmpty() && entry.getAmount() > 0) {
                        int amount = (int) Math.min(entry.getAmount(), Integer.MAX_VALUE);
                        return entry.toFluidStack(amount);
                    }
                    return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
                }
                current += fluids.size();
            }
            return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            List<AvailableDrive> fluidDrives = getAllFluidDrives();
            int current = 0;
            for (AvailableDrive d : fluidDrives) {
                if (d.drive().getItem() instanceof FluidDiskDriveItem fluidDrive) {
                    List<com.cosmicchew.terminalmod.storage.StoredFluidStack> fluids = FluidDiskDriveItem.loadFluids(d.drive());
                    if (tank < current + fluids.size()) {
                        if (fluidDrive.getTier().isCreative()) return Integer.MAX_VALUE;
                        return (int) Math.min(fluidDrive.getTotalBytes() * 1000L, Integer.MAX_VALUE);
                    }
                    current += fluids.size();
                }
            }
            return 0;
        }

        @Override
        public boolean isFluidValid(int tank, net.neoforged.neoforge.fluids.FluidStack stack) {
            return !getAllFluidDrives().isEmpty() && com.cosmicchew.terminalmod.storage.StoredFluidStack.isStorable(stack);
        }

        @Override
        public int fill(net.neoforged.neoforge.fluids.FluidStack resource, FluidAction action) {
            if (!hasPower() || !com.cosmicchew.terminalmod.storage.StoredFluidStack.isStorable(resource) || resource.getAmount() <= 0) return 0;
            List<AvailableDrive> fluidDrives = getAllFluidDrives();
            if (fluidDrives.isEmpty()) return 0;

            int remaining = resource.getAmount();
            int totalInserted = 0;

            // Pass 1: Try drives that already hold this fluid (sorted by priority descending)
            for (AvailableDrive d : fluidDrives) {
                if (remaining <= 0) break;
                if (!(d.drive().getItem() instanceof FluidDiskDriveItem fluidDrive)) continue;
                List<com.cosmicchew.terminalmod.storage.StoredFluidStack> fluids = FluidDiskDriveItem.loadFluids(d.drive());
                long totalCap = getDriveFluidCapacityMb(fluidDrive);
                long used = 0L;
                com.cosmicchew.terminalmod.storage.StoredFluidStack matching = null;
                for (var f : fluids) {
                    used = saturatingAdd(used, f.getAmount());
                    if (matching == null && f.matches(resource)) {
                        matching = f;
                    }
                }
                if (matching != null) {
                    long space = (totalCap == Long.MAX_VALUE) ? Long.MAX_VALUE : Math.max(0L, totalCap - used);
                    int toInsert = (int) Math.min((long) remaining, space);
                    if (toInsert > 0) {
                        if (action.execute()) {
                            matching.grow(toInsert);
                            FluidDiskDriveItem.saveFluids(d.drive(), fluids);
                            d.saver().accept(d.drive());
                            d.markDirty().run();
                        }
                        remaining -= toInsert;
                        totalInserted += toInsert;
                    }
                }
            }

            // Pass 2: Try empty / available drives with slot space (sorted by priority descending)
            for (AvailableDrive d : fluidDrives) {
                if (remaining <= 0) break;
                if (!(d.drive().getItem() instanceof FluidDiskDriveItem fluidDrive)) continue;
                List<com.cosmicchew.terminalmod.storage.StoredFluidStack> fluids = FluidDiskDriveItem.loadFluids(d.drive());
                long totalCap = getDriveFluidCapacityMb(fluidDrive);
                long used = 0L;
                boolean alreadyHas = false;
                for (var f : fluids) {
                    used = saturatingAdd(used, f.getAmount());
                    if (f.matches(resource)) alreadyHas = true;
                }
                if (!alreadyHas && fluids.size() < fluidDrive.getMaxStorageSlots()) {
                    long space = (totalCap == Long.MAX_VALUE) ? Long.MAX_VALUE : Math.max(0L, totalCap - used);
                    int toInsert = (int) Math.min((long) remaining, space);
                    if (toInsert > 0) {
                        if (action.execute()) {
                            int nextSlot = fluids.size();
                            fluids.add(new com.cosmicchew.terminalmod.storage.StoredFluidStack(nextSlot, resource, toInsert));
                            FluidDiskDriveItem.saveFluids(d.drive(), fluids);
                            d.saver().accept(d.drive());
                            d.markDirty().run();
                        }
                        remaining -= toInsert;
                        totalInserted += toInsert;
                    }
                }
            }

            if (totalInserted > 0 && action.execute()) {
                consumeOperationEnergy();
                setChanged();
                syncAllOpenMenus(null);
                if (level != null && !level.isClientSide()) {
                    level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                }
            }
            return totalInserted;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack drain(net.neoforged.neoforge.fluids.FluidStack resource, FluidAction action) {
            if (!isExternalAutomationAllowed()) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }
            if (!hasPower() || resource == null || resource.isEmpty() || resource.getAmount() <= 0) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }
            List<AvailableDrive> fluidDrives = getAllFluidDrives();
            int remaining = resource.getAmount();
            int totalDrained = 0;
            com.cosmicchew.terminalmod.storage.StoredFluidStack template = null;

            for (AvailableDrive d : fluidDrives) {
                if (remaining <= 0) break;
                boolean isCreativeDrive = d.drive().getItem() instanceof FluidDiskDriveItem fDrive && fDrive.getTier().isCreative();
                List<com.cosmicchew.terminalmod.storage.StoredFluidStack> fluids = FluidDiskDriveItem.loadFluids(d.drive());
                boolean driveModified = false;
                for (int i = 0; i < fluids.size() && remaining > 0; i++) {
                    var f = fluids.get(i);
                    if (f.matches(resource) && f.getAmount() > 0) {
                        int toDrain = (int) Math.min((long) remaining, f.getAmount());
                        if (toDrain > 0) {
                            if (template == null) template = f;
                            if (action.execute() && !isCreativeDrive) {
                                f.shrink(toDrain);
                                if (f.getAmount() <= 0) {
                                    fluids.remove(i);
                                    i--;
                                }
                                driveModified = true;
                            }
                            remaining -= toDrain;
                            totalDrained += toDrain;
                        }
                    }
                }
                if (driveModified && action.execute()) {
                    FluidDiskDriveItem.saveFluids(d.drive(), fluids);
                    d.saver().accept(d.drive());
                    d.markDirty().run();
                }
            }

            if (totalDrained > 0 && template != null) {
                if (action.execute()) {
                    consumeOperationEnergy();
                    setChanged();
                    syncAllOpenMenus(null);
                    if (level != null && !level.isClientSide()) {
                        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                    }
                }
                return template.toFluidStack(totalDrained);
            }
            return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack drain(int maxDrain, FluidAction action) {
            if (!isExternalAutomationAllowed()) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }
            if (!hasPower() || maxDrain <= 0) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }
            List<AvailableDrive> fluidDrives = getAllFluidDrives();
            for (AvailableDrive d : fluidDrives) {
                List<com.cosmicchew.terminalmod.storage.StoredFluidStack> fluids = FluidDiskDriveItem.loadFluids(d.drive());
                for (var f : fluids) {
                    if (!f.isEmpty() && f.getAmount() > 0) {
                        return drain(f.toFluidStack(maxDrain), action);
                    }
                }
            }
            return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
        }
    };

    public net.neoforged.neoforge.fluids.capability.IFluidHandler getFluidHandler(@Nullable Direction side) {
        return this.fluidHandler;
    }

    private static long getDriveFluidCapacityMb(FluidDiskDriveItem fluidDrive) {
        if (fluidDrive.getTier().isCreative()) return Long.MAX_VALUE;
        long bytes = fluidDrive.getTotalBytes();
        if (bytes <= 0L) return 0L;
        return (bytes > Long.MAX_VALUE / 1000L) ? Long.MAX_VALUE : bytes * 1000L;
    }

    private static long saturatingAdd(long a, long b) {
        if (b <= 0L) return a;
        return (a > Long.MAX_VALUE - b) ? Long.MAX_VALUE : a + b;
    }

    private static final class DriveFluidTxState {
        final AvailableDrive drive;
        final FluidDiskDriveItem driveItem;
        final List<com.cosmicchew.terminalmod.storage.StoredFluidStack> fluids;
        boolean dirty;

        DriveFluidTxState(AvailableDrive drive, FluidDiskDriveItem driveItem,
                          List<com.cosmicchew.terminalmod.storage.StoredFluidStack> fluids, boolean dirty) {
            this.drive = drive;
            this.driveItem = driveItem;
            this.fluids = fluids;
            this.dirty = dirty;
        }

        DriveFluidTxState deepCopy() {
            List<com.cosmicchew.terminalmod.storage.StoredFluidStack> copied = new ArrayList<>(this.fluids.size());
            for (var s : this.fluids) {
                copied.add(new com.cosmicchew.terminalmod.storage.StoredFluidStack(
                        s.getSlotIndex(), s.getFluid(), s.getAmount(), s.getComponents()));
            }
            return new DriveFluidTxState(this.drive, this.driveItem, copied, this.dirty);
        }

        long getCapacityMb() {
            return getDriveFluidCapacityMb(this.driveItem);
        }

        long getUsedMb() {
            long used = 0L;
            for (var s : this.fluids) {
                if (s != null && s.getAmount() > 0L) {
                    used = saturatingAdd(used, s.getAmount());
                }
            }
            return used;
        }

        int getActiveTypeCount() {
            int count = 0;
            for (var s : this.fluids) {
                if (s != null && !s.isEmpty() && s.getAmount() > 0L) {
                    count++;
                }
            }
            return count;
        }
    }

    @Nullable
    private List<DriveFluidTxState> activeFluidTransactionState = null;

    private List<DriveFluidTxState> loadLiveFluidState() {
        List<AvailableDrive> drives = getAllFluidDrives();
        List<DriveFluidTxState> list = new ArrayList<>(drives.size());
        for (AvailableDrive d : drives) {
            if (d.drive().getItem() instanceof FluidDiskDriveItem fluidDrive) {
                list.add(new DriveFluidTxState(d, fluidDrive, FluidDiskDriveItem.loadFluids(d.drive()), false));
            }
        }
        return list;
    }

    private static List<DriveFluidTxState> deepCopyFluidState(List<DriveFluidTxState> src) {
        List<DriveFluidTxState> copy = new ArrayList<>(src.size());
        for (DriveFluidTxState st : src) {
            copy.add(st.deepCopy());
        }
        return copy;
    }

    private final net.neoforged.neoforge.transfer.transaction.SnapshotJournal<List<DriveFluidTxState>> fluidTransactionJournal =
            new net.neoforged.neoforge.transfer.transaction.SnapshotJournal<>() {
                @Override
                protected List<DriveFluidTxState> createSnapshot() {
                    if (activeFluidTransactionState == null) {
                        activeFluidTransactionState = loadLiveFluidState();
                    }
                    return deepCopyFluidState(activeFluidTransactionState);
                }

                @Override
                protected void revertToSnapshot(List<DriveFluidTxState> snapshot) {
                    activeFluidTransactionState = deepCopyFluidState(snapshot);
                }

                @Override
                protected void onRootCommit(List<DriveFluidTxState> originalState) {
                    List<DriveFluidTxState> finalState = activeFluidTransactionState;
                    activeFluidTransactionState = null;
                    if (finalState == null || level == null || level.isClientSide()) {
                        return;
                    }
                    boolean anyDirty = false;
                    for (DriveFluidTxState st : finalState) {
                        if (!st.dirty) continue;
                        anyDirty = true;
                        List<com.cosmicchew.terminalmod.storage.StoredFluidStack> cleaned = new ArrayList<>(st.fluids.size());
                        for (var f : st.fluids) {
                            if (f != null && !f.isEmpty() && f.getAmount() > 0L) {
                                cleaned.add(new com.cosmicchew.terminalmod.storage.StoredFluidStack(
                                        cleaned.size(), f.getFluid(), f.getAmount(), f.getComponents()));
                            }
                        }
                        FluidDiskDriveItem.saveFluids(st.drive.drive(), cleaned);
                        st.drive.saver().accept(st.drive.drive());
                        st.drive.markDirty().run();
                    }
                    if (anyDirty) {
                        consumeOperationEnergy();
                        setChanged();
                        syncAllOpenMenus(null);
                        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                    }
                }
            };

    private List<DriveFluidTxState> getCurrentFluidState() {
        if (fluidTransactionJournal.isInTransaction() && activeFluidTransactionState != null) {
            return activeFluidTransactionState;
        }
        return loadLiveFluidState();
    }

    private List<DriveFluidTxState> beginFluidMutation(net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
        if (!fluidTransactionJournal.isInTransaction()) {
            activeFluidTransactionState = loadLiveFluidState();
        }
        fluidTransactionJournal.updateSnapshots(transaction);
        return activeFluidTransactionState;
    }

    private int insertFluidIntoDriveState(DriveFluidTxState st, net.neoforged.neoforge.transfer.fluid.FluidResource resource, int maxAmount, boolean allowNewSlot) {
        if (maxAmount <= 0) return 0;
        long totalCap = st.getCapacityMb();
        long used = st.getUsedMb();
        long space = (totalCap == Long.MAX_VALUE) ? Long.MAX_VALUE : Math.max(0L, totalCap - used);
        if (space <= 0L) return 0;

        com.cosmicchew.terminalmod.storage.StoredFluidStack matching = null;
        for (var f : st.fluids) {
            if (f != null && f.matches(resource)) {
                matching = f;
                break;
            }
        }

        if (matching != null) {
            // If this slot was drained to 0 earlier in the same transaction, re-filling it consumes a type slot again
            if (matching.getAmount() <= 0L && st.getActiveTypeCount() >= st.driveItem.getMaxStorageSlots()) {
                return 0;
            }
            int toInsert = (int) Math.min((long) maxAmount, space);
            if (toInsert > 0) {
                matching.grow(toInsert);
                st.dirty = true;
            }
            return toInsert;
        }

        if (allowNewSlot && st.getActiveTypeCount() < st.driveItem.getMaxStorageSlots()) {
            int toInsert = (int) Math.min((long) maxAmount, space);
            if (toInsert > 0) {
                st.fluids.add(new com.cosmicchew.terminalmod.storage.StoredFluidStack(
                        st.fluids.size(), resource.getFluid(), toInsert, resource.getComponentsPatch()));
                st.dirty = true;
            }
            return toInsert;
        }
        return 0;
    }

    private int insertFluidAcrossState(List<DriveFluidTxState> state, net.neoforged.neoforge.transfer.fluid.FluidResource resource, int amount) {
        int remaining = amount;
        int totalInserted = 0;

        // Pass 1: Drives already storing this exact fluid + components
        for (DriveFluidTxState st : state) {
            if (remaining <= 0) break;
            int added = insertFluidIntoDriveState(st, resource, remaining, false);
            remaining -= added;
            totalInserted += added;
        }

        // Pass 2: Drives with free fluid type slots
        for (DriveFluidTxState st : state) {
            if (remaining <= 0) break;
            int added = insertFluidIntoDriveState(st, resource, remaining, true);
            remaining -= added;
            totalInserted += added;
        }

        return totalInserted;
    }

    private final net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.fluid.FluidResource> fluidResourceHandler = new net.neoforged.neoforge.transfer.ResourceHandler<>() {
        @Override
        public int size() {
            int total = 0;
            for (DriveFluidTxState st : getCurrentFluidState()) {
                total += st.fluids.size();
            }
            return Math.max(1, total + 1);
        }

        @Override
        public net.neoforged.neoforge.transfer.fluid.FluidResource getResource(int index) {
            if (index < 0) return net.neoforged.neoforge.transfer.fluid.FluidResource.EMPTY;
            int cur = 0;
            for (DriveFluidTxState st : getCurrentFluidState()) {
                if (index < cur + st.fluids.size()) {
                    var f = st.fluids.get(index - cur);
                    if (f == null || f.isEmpty() || f.getAmount() <= 0L) {
                        return net.neoforged.neoforge.transfer.fluid.FluidResource.EMPTY;
                    }
                    return net.neoforged.neoforge.transfer.fluid.FluidResource.of(f.getFluid(), f.getComponents());
                }
                cur += st.fluids.size();
            }
            return net.neoforged.neoforge.transfer.fluid.FluidResource.EMPTY;
        }

        @Override
        public long getAmountAsLong(int index) {
            if (index < 0) return 0L;
            int cur = 0;
            for (DriveFluidTxState st : getCurrentFluidState()) {
                if (index < cur + st.fluids.size()) {
                    var f = st.fluids.get(index - cur);
                    return (f == null || f.isEmpty() || f.getAmount() <= 0L) ? 0L : f.getAmount();
                }
                cur += st.fluids.size();
            }
            return 0L;
        }

        @Override
        public long getCapacityAsLong(int index, net.neoforged.neoforge.transfer.fluid.FluidResource resource) {
            long total = 0L;
            for (DriveFluidTxState st : getCurrentFluidState()) {
                long cap = st.getCapacityMb();
                if (cap == Long.MAX_VALUE) return Long.MAX_VALUE;
                total = saturatingAdd(total, cap);
            }
            return total;
        }

        @Override
        public boolean isValid(int index, net.neoforged.neoforge.transfer.fluid.FluidResource resource) {
            return hasNetworkFluidDrive() && !resource.isEmpty()
                    && com.cosmicchew.terminalmod.storage.StoredFluidStack.isStorable(resource.toStack(1));
        }

        @Override
        public int insert(int index, net.neoforged.neoforge.transfer.fluid.FluidResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            net.neoforged.neoforge.transfer.TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            if (amount == 0 || index < 0 || !hasPower() || !hasNetworkFluidDrive()) return 0;
            if (!com.cosmicchew.terminalmod.storage.StoredFluidStack.isStorable(resource.toStack(1))) return 0;

            List<DriveFluidTxState> peek = getCurrentFluidState();
            int cur = 0;
            int targetDriveIdx = -1;
            int targetFluidIdx = -1;
            for (int d = 0; d < peek.size(); d++) {
                var fluids = peek.get(d).fluids;
                if (index < cur + fluids.size()) {
                    var existing = fluids.get(index - cur);
                    if (existing != null && !existing.isEmpty() && existing.getAmount() > 0L && !existing.matches(resource)) {
                        return 0;
                    }
                    targetDriveIdx = d;
                    targetFluidIdx = index - cur;
                    break;
                }
                cur += fluids.size();
            }

            List<DriveFluidTxState> state = beginFluidMutation(transaction);
            if (targetDriveIdx >= 0 && targetDriveIdx < state.size()) {
                DriveFluidTxState st = state.get(targetDriveIdx);
                if (targetFluidIdx >= 0 && targetFluidIdx < st.fluids.size()) {
                    var existing = st.fluids.get(targetFluidIdx);
                    if (existing != null && existing.matches(resource)) {
                        return insertFluidIntoDriveState(st, resource, amount, false);
                    }
                }
                return insertFluidIntoDriveState(st, resource, amount, true);
            }

            // Trailing empty slot (or dynamic index): distribute across drives
            return insertFluidAcrossState(state, resource, amount);
        }

        @Override
        public int insert(net.neoforged.neoforge.transfer.fluid.FluidResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            net.neoforged.neoforge.transfer.TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            if (amount == 0 || !hasPower() || !hasNetworkFluidDrive()) return 0;
            if (!com.cosmicchew.terminalmod.storage.StoredFluidStack.isStorable(resource.toStack(1))) return 0;

            List<DriveFluidTxState> state = beginFluidMutation(transaction);
            return insertFluidAcrossState(state, resource, amount);
        }

        @Override
        public int extract(int index, net.neoforged.neoforge.transfer.fluid.FluidResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            net.neoforged.neoforge.transfer.TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            if (amount == 0 || index < 0 || !isExternalAutomationAllowed() || !hasPower() || !hasNetworkFluidDrive()) return 0;

            List<DriveFluidTxState> peek = getCurrentFluidState();
            int cur = 0;
            int targetDriveIdx = -1;
            int targetFluidIdx = -1;
            for (int d = 0; d < peek.size(); d++) {
                var fluids = peek.get(d).fluids;
                if (index < cur + fluids.size()) {
                    var existing = fluids.get(index - cur);
                    if (existing == null || existing.isEmpty() || existing.getAmount() <= 0L || !existing.matches(resource)) {
                        return 0;
                    }
                    targetDriveIdx = d;
                    targetFluidIdx = index - cur;
                    break;
                }
                cur += fluids.size();
            }
            if (targetDriveIdx < 0) return 0;

            List<DriveFluidTxState> state = beginFluidMutation(transaction);
            if (targetDriveIdx >= state.size()) return 0;
            DriveFluidTxState st = state.get(targetDriveIdx);
            if (targetFluidIdx < 0 || targetFluidIdx >= st.fluids.size()) return 0;
            var entry = st.fluids.get(targetFluidIdx);
            if (entry == null || entry.isEmpty() || entry.getAmount() <= 0L || !entry.matches(resource)) {
                return 0;
            }

            int toDrain = (int) Math.min((long) amount, entry.getAmount());
            if (toDrain <= 0) return 0;
            entry.shrink(toDrain);
            st.dirty = true;
            return toDrain;
        }

        @Override
        public int extract(net.neoforged.neoforge.transfer.fluid.FluidResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            net.neoforged.neoforge.transfer.TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            if (amount == 0 || !isExternalAutomationAllowed() || !hasPower() || !hasNetworkFluidDrive()) return 0;

            boolean hasMatch = false;
            for (DriveFluidTxState st : getCurrentFluidState()) {
                for (var entry : st.fluids) {
                    if (entry != null && !entry.isEmpty() && entry.getAmount() > 0L && entry.matches(resource)) {
                        hasMatch = true;
                        break;
                    }
                }
                if (hasMatch) break;
            }
            if (!hasMatch) return 0;

            List<DriveFluidTxState> state = beginFluidMutation(transaction);
            int totalExtracted = 0;
            for (DriveFluidTxState st : state) {
                if (totalExtracted >= amount) break;
                for (var entry : st.fluids) {
                    if (totalExtracted >= amount) break;
                    if (entry != null && !entry.isEmpty() && entry.getAmount() > 0L && entry.matches(resource)) {
                        int remaining = amount - totalExtracted;
                        int toDrain = (int) Math.min((long) remaining, entry.getAmount());
                        if (toDrain > 0) {
                            entry.shrink(toDrain);
                            st.dirty = true;
                            totalExtracted += toDrain;
                        }
                    }
                }
            }
            return totalExtracted;
        }
    };

    public net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.fluid.FluidResource> getFluidResourceHandler(@Nullable Direction side) {
        return this.fluidResourceHandler;
    }

    private final net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.item.ItemResource> itemResourceHandler = new net.neoforged.neoforge.transfer.ResourceHandler<>() {
        @Override
        public int size() {
            int total = 0;
            var registries = level != null ? level.registryAccess() : null;
            for (AvailableDrive d : getAllItemDrives()) {
                total += ItemDiskDriveItem.loadItems(registries, d.drive()).size();
            }
            return Math.max(1, total + 1);
        }

        @Override
        public net.neoforged.neoforge.transfer.item.ItemResource getResource(int index) {
            var registries = level != null ? level.registryAccess() : null;
            int cur = 0;
            for (AvailableDrive d : getAllItemDrives()) {
                List<StoredItemStack> items = ItemDiskDriveItem.loadItems(registries, d.drive());
                if (index < cur + items.size()) {
                    return net.neoforged.neoforge.transfer.item.ItemResource.of(items.get(index - cur).getPrototype());
                }
                cur += items.size();
            }
            return net.neoforged.neoforge.transfer.item.ItemResource.EMPTY;
        }

        @Override
        public long getAmountAsLong(int index) {
            var registries = level != null ? level.registryAccess() : null;
            int cur = 0;
            for (AvailableDrive d : getAllItemDrives()) {
                List<StoredItemStack> items = ItemDiskDriveItem.loadItems(registries, d.drive());
                if (index < cur + items.size()) {
                    return items.get(index - cur).getCount();
                }
                cur += items.size();
            }
            return 0L;
        }

        @Override
        public long getCapacityAsLong(int index, net.neoforged.neoforge.transfer.item.ItemResource resource) {
            long total = 0L;
            for (AvailableDrive d : getAllItemDrives()) {
                if (d.drive().getItem() instanceof ItemDiskDriveItem diskDrive) {
                    total += (long) diskDrive.getMaxStorageSlots() * 64L;
                }
            }
            return total;
        }

        @Override
        public boolean isValid(int index, net.neoforged.neoforge.transfer.item.ItemResource resource) {
            return hasStorageAvailable() && !resource.isEmpty()
                    && !resource.toStack(1).is(ItemDiskDriveItem.STORAGE_BLACKLIST);
        }

        @Override
        public int insert(int index, net.neoforged.neoforge.transfer.item.ItemResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            if (!isExternalAutomationAllowed()) return 0;
            if (!hasPower() || resource.isEmpty() || amount <= 0 || !hasStorageAvailable()) return 0;

            ItemStack query = resource.toStack(amount);
            if (query.is(ItemDiskDriveItem.STORAGE_BLACKLIST)) return 0;
            int accepted = insertItemInternal(query, true, true, transaction);
            if (accepted <= 0) return 0;

            new net.neoforged.neoforge.transfer.transaction.RootCommitJournal(() -> {
                if (level != null && !level.isClientSide()) {
                    consumeOperationEnergy();
                    ItemStack real = resource.toStack(accepted);
                    insertItemInternal(real, false, true, null);
                    syncAllOpenMenus(null);
                }
            }).updateSnapshots(transaction);

            return accepted;
        }

        @Override
        public int extract(int index, net.neoforged.neoforge.transfer.item.ItemResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            if (!isExternalAutomationAllowed()) return 0;
            if (!hasPower() || resource.isEmpty() || amount <= 0 || !hasStorageAvailable()) return 0;

            ItemStack proto = resource.toStack(1);
            int stored = getStoredItemCount(proto, true);
            int toExtract = Math.min(amount, stored);
            if (toExtract <= 0) return 0;

            new net.neoforged.neoforge.transfer.transaction.RootCommitJournal(() -> {
                if (level != null && !level.isClientSide()) {
                    consumeOperationEnergy();
                    extractItemFromDrives(proto, toExtract, true);
                    syncAllOpenMenus(null);
                }
            }).updateSnapshots(transaction);

            return toExtract;
        }

        @Override
        public int extract(net.neoforged.neoforge.transfer.item.ItemResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            return extract(0, resource, amount, transaction);
        }

        @Override
        public int insert(net.neoforged.neoforge.transfer.item.ItemResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            return insert(0, resource, amount, transaction);
        }
    };

    public net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.item.ItemResource> getItemResourceHandler(@Nullable Direction side) {
        return this.itemResourceHandler;
    }

    // WorldlyContainer / Hopper Implementation
    @Override
    public int[] getSlotsForFace(Direction side) {
        return HOPPER_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        if (!hasPower()) return false;
        if (slot == 14 && !stack.isEmpty()) {
            return canAcceptItem(stack);
        }
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    @Override
    public int getContainerSize() {
        return 16; // 0..1 drives, 2..13 upgrades, 14 hopper virtual, 15 wireless
    }

    @Override
    public boolean isEmpty() {
        return driveContainer.isEmpty() && upgradeContainer.isEmpty() && wirelessSlot.isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        if (slot == 0) return driveContainer.getItem(0);
        if (slot == 1) return driveContainer.getItem(1);
        if (slot >= 2 && slot <= 13) return upgradeContainer.getItem(slot - 2);
        if (slot == 15) return wirelessSlot.getItem(0);
        return ItemStack.EMPTY; // Hopper insertion slot 14 is always empty ready for new items
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (slot == 0) return driveContainer.removeItem(0, amount);
        if (slot == 1) return driveContainer.removeItem(1, amount);
        if (slot >= 2 && slot <= 13) return upgradeContainer.removeItem(slot - 2, amount);
        if (slot == 15) return wirelessSlot.removeItem(0, amount);
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (slot == 0) return driveContainer.removeItemNoUpdate(0);
        if (slot == 1) return driveContainer.removeItemNoUpdate(1);
        if (slot >= 2 && slot <= 13) return upgradeContainer.removeItemNoUpdate(slot - 2);
        if (slot == 15) return wirelessSlot.removeItemNoUpdate(0);
        return ItemStack.EMPTY;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot == 14) {
            if (!hasPower()) return;
            depositItemToDrives(stack);
            consumeOperationEnergy();
            return;
        }
        if (slot == 0) { driveContainer.setItem(0, stack); setChanged(); return; }
        if (slot == 1) { driveContainer.setItem(1, stack); setChanged(); return; }
        if (slot >= 2 && slot <= 13) { upgradeContainer.setItem(slot - 2, stack); setChanged(); return; }
        if (slot == 15) { wirelessSlot.setItem(0, stack); setChanged(); }
    }

    @Override
    public boolean stillValid(Player player) {
        if (getAccessRole(player) == AccessRole.NONE) {
            return false;
        }
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        driveContainer.clearContent();
        upgradeContainer.clearContent();
        wirelessSlot.clearContent();
        agricultureContainer.clearContent();
        for (SimpleContainer grid : farmGridContainers.values()) {
            grid.clearContent();
        }
    }

    @Override
    public net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putInt("Energy", storedEnergy);
        tag.putInt("MaxEnergy", MAX_ENERGY);
        return tag;
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);

        this.storedEnergy = input.getIntOr("Energy", 0);
        this.terminalHeight = TerminalHeight.fromOrdinal(input.getIntOr("TerminalHeight", 0));
        this.blockMagnetMode = input.getIntOr("BlockMagnetMode", input.getBooleanOr("MagnetPickupToTerminal", true) ? 0 : 1);
        this.craftMultiplier = input.getIntOr("CraftMultiplier", 64);
        this.smelterCookTime = input.getIntOr("SmelterCookTime", 0);
        this.smelterBurnTime = input.getIntOr("SmelterBurnTime", 0);
        this.brewingTime = input.getIntOr("BrewingTime", 0);
        this.brewingFuel = input.getIntOr("BrewingFuel", 0);

        // Load Drives
        NonNullList<ItemStack> driveList = NonNullList.withSize(2, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("Drives"), driveList);
        for (int i = 0; i < 2; i++) {
            driveContainer.setItem(i, driveList.get(i));
        }

        // Load Upgrades (12 sockets)
        NonNullList<ItemStack> upgList = NonNullList.withSize(12, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("Upgrades"), upgList);
        for (int i = 0; i < 12; i++) {
            upgradeContainer.setItem(i, upgList.get(i));
        }

        // Load Wireless Slot
        NonNullList<ItemStack> wList = NonNullList.withSize(1, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("WirelessSlot"), wList);
        wirelessSlot.setItem(0, wList.get(0));

        // Load Workstations
        NonNullList<ItemStack> craftList = NonNullList.withSize(9, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("CraftingGrid"), craftList);
        for (int i = 0; i < 9; i++) craftingContainer.setItem(i, craftList.get(i));

        NonNullList<ItemStack> smelterList = NonNullList.withSize(3, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("Smelter"), smelterList);
        for (int i = 0; i < 3; i++) smelterContainer.setItem(i, smelterList.get(i));

        NonNullList<ItemStack> brewingList = NonNullList.withSize(5, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("Brewing"), brewingList);
        for (int i = 0; i < 5; i++) brewingContainer.setItem(i, brewingList.get(i));

        NonNullList<ItemStack> anvilList = NonNullList.withSize(2, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("Anvil"), anvilList);
        for (int i = 0; i < 2; i++) anvilContainer.setItem(i, anvilList.get(i));

        NonNullList<ItemStack> enchantList = NonNullList.withSize(2, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("Enchanting"), enchantList);
        for (int i = 0; i < 2; i++) enchantingContainer.setItem(i, enchantList.get(i));

        NonNullList<ItemStack> scList = NonNullList.withSize(1, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("Stonecutter"), scList);
        stonecutterContainer.setItem(0, scList.get(0));

        NonNullList<ItemStack> cartList = NonNullList.withSize(2, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("Cartography"), cartList);
        for (int i = 0; i < 2; i++) cartographyContainer.setItem(i, cartList.get(i));

        NonNullList<ItemStack> grindList = NonNullList.withSize(2, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("Grindstone"), grindList);
        for (int i = 0; i < 2; i++) grindstoneContainer.setItem(i, grindList.get(i));

        NonNullList<ItemStack> smithList = NonNullList.withSize(3, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("Smithing"), smithList);
        for (int i = 0; i < 3; i++) smithingContainer.setItem(i, smithList.get(i));

        // Load Trading Hall & Left Panel State
        this.activeLeftPanel = LeftPanel.fromOrdinal(input.getIntOr("ActiveLeftPanel", 0));
        NonNullList<ItemStack> thList = NonNullList.withSize(1, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("TradingHallCard"), thList);
        tradingHallContainer.setItem(0, thList.get(0));

        NonNullList<ItemStack> modCardList = NonNullList.withSize(1, ItemStack.EMPTY);
        modularCardContainer.setItem(0, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("ModularCard"), modCardList);
        modularCardContainer.setItem(0, modCardList.get(0));
        if (modularCardContainer.getItem(0).isEmpty() && this.activeLeftPanel == LeftPanel.UPGRADES) {
            this.activeLeftPanel = LeftPanel.NONE;
        }

        NonNullList<ItemStack> vpList = NonNullList.withSize(VILLAGER_POD_SLOTS, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("VillagerPods"), vpList);
        boolean hasPods = false;
        for (ItemStack s : vpList) {
            if (!s.isEmpty()) { hasPods = true; break; }
        }
        if (!hasPods) {
            ContainerHelper.loadAllItems(input.childOrEmpty("VillagerPod"), vpList);
        }
        for (int i = 0; i < VILLAGER_POD_SLOTS; i++) villagerPodContainer.setItem(i, vpList.get(i));

        // Load Modular Farm & Forest
        NonNullList<ItemStack> fcList = NonNullList.withSize(1, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("FarmChip"), fcList);
        farmChipContainer.setItem(0, fcList.get(0));
        if (farmChipContainer.getItem(0).isEmpty() && this.activeLeftPanel == LeftPanel.FARM) {
            this.activeLeftPanel = LeftPanel.NONE;
        }

        // Load Agriculture Chips (28 sockets)
        NonNullList<ItemStack> agList = NonNullList.withSize(AGRICULTURE_SLOTS_COUNT, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("AgricultureChips"), agList);
        for (int i = 0; i < AGRICULTURE_SLOTS_COUNT; i++) {
            agricultureContainer.setItem(i, agList.get(i));
        }

        NonNullList<ItemStack> fbmList = NonNullList.withSize(1, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("FarmBoneMeal"), fbmList);
        farmBoneMealContainer.setItem(0, fbmList.get(0));

        // Load isolated grids for all 28 FarmTypes
        ValueInput farmsDataIn = input.childOrEmpty("FarmsData");
        boolean hasFarmsData = false;
        for (FarmType ft : FarmType.values()) {
            ValueInput ftIn = farmsDataIn.childOrEmpty(ft.name());
            NonNullList<ItemStack> gList = NonNullList.withSize(FARM_GRID_SIZE, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(ftIn.childOrEmpty("Grid"), gList);
            SimpleContainer grid = getFarmGridContainer(ft);
            boolean hadItems = false;
            for (int i = 0; i < FARM_GRID_SIZE; i++) {
                grid.setItem(i, gList.get(i));
                if (!gList.get(i).isEmpty()) hadItems = true;
            }
            int[] st = ftIn.getIntArray("GrowthStages").orElse(new int[0]);
            int[] destStages = getFarmGrowthStages(ft);
            if (st.length == FARM_GRID_SIZE) {
                System.arraycopy(st, 0, destStages, 0, FARM_GRID_SIZE);
                hasFarmsData = true;
            } else {
                java.util.Arrays.fill(destStages, 0);
            }
            if (hadItems) hasFarmsData = true;
        }

        // Fallback for legacy single-grid saves
        if (!hasFarmsData) {
            NonNullList<ItemStack> fgList = NonNullList.withSize(FARM_GRID_SIZE, ItemStack.EMPTY);
            ContainerHelper.loadAllItems(input.childOrEmpty("FarmGrid"), fgList);
            SimpleContainer wheatGrid = getFarmGridContainer(FarmType.WHEAT);
            for (int i = 0; i < FARM_GRID_SIZE; i++) wheatGrid.setItem(i, fgList.get(i));

            int[] stages = input.getIntArray("FarmGrowthStages").orElse(new int[0]);
            int[] wheatStages = getFarmGrowthStages(FarmType.WHEAT);
            if (stages.length == FARM_GRID_SIZE) {
                System.arraycopy(stages, 0, wheatStages, 0, FARM_GRID_SIZE);
            } else {
                java.util.Arrays.fill(wheatStages, 0);
            }
        }

        // Load Modular Ranching
        NonNullList<ItemStack> rcList = NonNullList.withSize(1, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("RanchCard"), rcList);
        ranchCardContainer.setItem(0, rcList.get(0));
        if (ranchCardContainer.getItem(0).isEmpty() && this.activeLeftPanel == LeftPanel.RANCHING) {
            this.activeLeftPanel = LeftPanel.NONE;
        }

        NonNullList<ItemStack> rCapsList = NonNullList.withSize(RANCH_SOCKETS_COUNT, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("RanchCapsules"), rCapsList);
        for (int i = 0; i < RANCH_SOCKETS_COUNT; i++) {
            ranchCapsuleContainer.setItem(i, rCapsList.get(i));
        }
        this.ranchProgress = input.getIntOr("RanchProgress", 0);
        int[] savedLevels = input.getIntArray("BeeHoneyLevels").orElse(new int[RANCH_SOCKETS_COUNT]);
        System.arraycopy(savedLevels, 0, this.beeHoneyLevels, 0, Math.min(savedLevels.length, RANCH_SOCKETS_COUNT));
        int[] savedProgress = input.getIntArray("BeeTickProgress").orElse(new int[RANCH_SOCKETS_COUNT]);
        System.arraycopy(savedProgress, 0, this.beeTickProgress, 0, Math.min(savedProgress.length, RANCH_SOCKETS_COUNT));

        // Load Mob Grinding System
        NonNullList<ItemStack> mmList = NonNullList.withSize(1, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("MobGrindModule"), mmList);
        mobGrindModuleContainer.setItem(0, mmList.get(0));
        if (mobGrindModuleContainer.getItem(0).isEmpty() && this.activeLeftPanel == LeftPanel.MOB_GRINDER) {
            this.activeLeftPanel = LeftPanel.NONE;
        }
        NonNullList<ItemStack> mcList = NonNullList.withSize(1, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input.childOrEmpty("MobCanister"), mcList);
        mobCanisterContainer.setItem(0, mcList.get(0));
        this.mobGrinderProgress = input.getIntOr("MobGrinderProgress", 0);

        // Load Global Tag Block & Diversion
        this.globalTagBlockEnabled = input.getBooleanOr("GlobalTagBlockEnabled", false);
        this.globalBlockUnstackableNbt = input.getBooleanOr("GlobalBlockUnstackableNbt", false);
        this.globalBlockedTags.clear();
        int gTagCount = input.getIntOr("GlobalBlockedTagsCount", 0);
        for (int i = 0; i < gTagCount; i++) {
            input.getString("GlobalBlockedTag_" + i).ifPresent(globalBlockedTags::add);
        }

        // Load Security
        input.getString("OwnerUUID").ifPresent(s -> {
            try { this.ownerUuid = UUID.fromString(s); } catch (Exception ignored) {}
        });
        this.ownerName = input.getStringOr("OwnerName", "");
        this.securityMode = SecurityMode.byId(input.getIntOr("SecurityMode", 0));
        input.getString("LockedTeamId").ifPresent(s -> {
            try { this.lockedTeamId = UUID.fromString(s); } catch (Exception ignored) {}
        });
        this.lockedTeamName = input.getStringOr("LockedTeamName", "");
        this.teamMemberRole = AccessRole.byId(input.getIntOr("TeamMemberRole", AccessRole.FULL_ACCESS.getId()));
        this.allyRole = AccessRole.byId(input.getIntOr("AllyRole", AccessRole.READ_ONLY.getId()));
        this.respectFtbClaims = input.getBooleanOr("RespectFtbClaims", true);
        this.allowExternalAutomation = input.getBooleanOr("AllowExternalAutomation", false);

        this.whitelist.clear();
        int wlCount = input.getIntOr("WhitelistCount", 0);
        for (int i = 0; i < wlCount; i++) {
            String uStr = input.getStringOr("WL_UUID_" + i, "");
            String pName = input.getStringOr("WL_Name_" + i, "");
            int rId = input.getIntOr("WL_Role_" + i, AccessRole.FULL_ACCESS.getId());
            if (!uStr.isEmpty()) {
                try {
                    UUID u = UUID.fromString(uStr);
                    AccessRole role = AccessRole.byId(rId);
                    this.whitelist.put(u, new AccessEntry(u, pName, role));
                } catch (Exception ignored) {}
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);

        output.putInt("Energy", storedEnergy);
        output.putInt("ActiveLeftPanel", activeLeftPanel.ordinal());
        output.putInt("TerminalHeight", terminalHeight.ordinal());
        output.putInt("BlockMagnetMode", blockMagnetMode);
        output.putBoolean("MagnetPickupToTerminal", blockMagnetMode == 0);
        output.putInt("CraftMultiplier", craftMultiplier);
        output.putInt("SmelterCookTime", smelterCookTime);
        output.putInt("SmelterBurnTime", smelterBurnTime);
        output.putInt("BrewingTime", brewingTime);
        output.putInt("BrewingFuel", brewingFuel);

        // Save Global Tag Block & Diversion
        output.putBoolean("GlobalTagBlockEnabled", globalTagBlockEnabled);
        output.putBoolean("GlobalBlockUnstackableNbt", globalBlockUnstackableNbt);
        output.putInt("GlobalBlockedTagsCount", globalBlockedTags.size());
        int gIdx = 0;
        for (String t : globalBlockedTags) {
            output.putString("GlobalBlockedTag_" + gIdx, t);
            gIdx++;
        }

        // Save Drives
        NonNullList<ItemStack> driveList = NonNullList.withSize(2, ItemStack.EMPTY);
        for (int i = 0; i < 2; i++) driveList.set(i, driveContainer.getItem(i));
        ContainerHelper.saveAllItems(output.child("Drives"), driveList);

        // Save Upgrades (12 sockets)
        NonNullList<ItemStack> upgList = NonNullList.withSize(12, ItemStack.EMPTY);
        for (int i = 0; i < 12; i++) upgList.set(i, upgradeContainer.getItem(i));
        ContainerHelper.saveAllItems(output.child("Upgrades"), upgList);

        // Save Wireless Slot
        NonNullList<ItemStack> wList = NonNullList.withSize(1, ItemStack.EMPTY);
        wList.set(0, wirelessSlot.getItem(0));
        ContainerHelper.saveAllItems(output.child("WirelessSlot"), wList);

        // Save Workstations
        NonNullList<ItemStack> craftList = NonNullList.withSize(9, ItemStack.EMPTY);
        for (int i = 0; i < 9; i++) craftList.set(i, craftingContainer.getItem(i));
        ContainerHelper.saveAllItems(output.child("CraftingGrid"), craftList);

        NonNullList<ItemStack> smelterList = NonNullList.withSize(3, ItemStack.EMPTY);
        for (int i = 0; i < 3; i++) smelterList.set(i, smelterContainer.getItem(i));
        ContainerHelper.saveAllItems(output.child("Smelter"), smelterList);

        NonNullList<ItemStack> brewingList = NonNullList.withSize(5, ItemStack.EMPTY);
        for (int i = 0; i < 5; i++) brewingList.set(i, brewingContainer.getItem(i));
        ContainerHelper.saveAllItems(output.child("Brewing"), brewingList);

        NonNullList<ItemStack> anvilList = NonNullList.withSize(2, ItemStack.EMPTY);
        for (int i = 0; i < 2; i++) anvilList.set(i, anvilContainer.getItem(i));
        ContainerHelper.saveAllItems(output.child("Anvil"), anvilList);

        NonNullList<ItemStack> enchantList = NonNullList.withSize(2, ItemStack.EMPTY);
        for (int i = 0; i < 2; i++) enchantList.set(i, enchantingContainer.getItem(i));
        ContainerHelper.saveAllItems(output.child("Enchanting"), enchantList);

        NonNullList<ItemStack> scList = NonNullList.withSize(1, ItemStack.EMPTY);
        scList.set(0, stonecutterContainer.getItem(0));
        ContainerHelper.saveAllItems(output.child("Stonecutter"), scList);

        NonNullList<ItemStack> cartList = NonNullList.withSize(2, ItemStack.EMPTY);
        for (int i = 0; i < 2; i++) cartList.set(i, cartographyContainer.getItem(i));
        ContainerHelper.saveAllItems(output.child("Cartography"), cartList);

        NonNullList<ItemStack> grindList = NonNullList.withSize(2, ItemStack.EMPTY);
        for (int i = 0; i < 2; i++) grindList.set(i, grindstoneContainer.getItem(i));
        ContainerHelper.saveAllItems(output.child("Grindstone"), grindList);

        NonNullList<ItemStack> smithList = NonNullList.withSize(3, ItemStack.EMPTY);
        for (int i = 0; i < 3; i++) smithList.set(i, smithingContainer.getItem(i));
        ContainerHelper.saveAllItems(output.child("Smithing"), smithList);

        // Save Trading Hall & Villager Pod
        NonNullList<ItemStack> thList = NonNullList.withSize(1, ItemStack.EMPTY);
        thList.set(0, tradingHallContainer.getItem(0));
        ContainerHelper.saveAllItems(output.child("TradingHallCard"), thList);

        NonNullList<ItemStack> modCardList = NonNullList.withSize(1, ItemStack.EMPTY);
        modCardList.set(0, modularCardContainer.getItem(0));
        ContainerHelper.saveAllItems(output.child("ModularCard"), modCardList);

        NonNullList<ItemStack> vpList = NonNullList.withSize(VILLAGER_POD_SLOTS, ItemStack.EMPTY);
        for (int i = 0; i < VILLAGER_POD_SLOTS; i++) vpList.set(i, villagerPodContainer.getItem(i));
        ContainerHelper.saveAllItems(output.child("VillagerPods"), vpList);
        ContainerHelper.saveAllItems(output.child("VillagerPod"), vpList);

        // Save Modular Farm & Forest
        NonNullList<ItemStack> fcList = NonNullList.withSize(1, ItemStack.EMPTY);
        fcList.set(0, farmChipContainer.getItem(0));
        ContainerHelper.saveAllItems(output.child("FarmChip"), fcList);

        // Save Agriculture Chips (28 sockets)
        NonNullList<ItemStack> agList = NonNullList.withSize(AGRICULTURE_SLOTS_COUNT, ItemStack.EMPTY);
        for (int i = 0; i < AGRICULTURE_SLOTS_COUNT; i++) agList.set(i, agricultureContainer.getItem(i));
        ContainerHelper.saveAllItems(output.child("AgricultureChips"), agList);

        NonNullList<ItemStack> fbmList = NonNullList.withSize(1, ItemStack.EMPTY);
        fbmList.set(0, farmBoneMealContainer.getItem(0));
        ContainerHelper.saveAllItems(output.child("FarmBoneMeal"), fbmList);

        // Save isolated grids for all FarmTypes under FarmsData
        ValueOutput farmsDataOut = output.child("FarmsData");
        for (FarmType ft : FarmType.values()) {
            ValueOutput ftOut = farmsDataOut.child(ft.name());
            SimpleContainer grid = getFarmGridContainer(ft);
            NonNullList<ItemStack> gList = NonNullList.withSize(FARM_GRID_SIZE, ItemStack.EMPTY);
            for (int i = 0; i < FARM_GRID_SIZE; i++) gList.set(i, grid.getItem(i));
            ContainerHelper.saveAllItems(ftOut.child("Grid"), gList);
            ftOut.putIntArray("GrowthStages", getFarmGrowthStages(ft));
        }

        // Active farm grid fallback for legacy readers
        SimpleContainer activeGrid = getFarmGridContainer();
        NonNullList<ItemStack> fgList = NonNullList.withSize(FARM_GRID_SIZE, ItemStack.EMPTY);
        for (int i = 0; i < FARM_GRID_SIZE; i++) fgList.set(i, activeGrid.getItem(i));
        ContainerHelper.saveAllItems(output.child("FarmGrid"), fgList);

        output.putIntArray("FarmGrowthStages", getFarmGrowthStages());

        // Save Modular Ranching
        NonNullList<ItemStack> rcList = NonNullList.withSize(1, ItemStack.EMPTY);
        rcList.set(0, ranchCardContainer.getItem(0));
        ContainerHelper.saveAllItems(output.child("RanchCard"), rcList);

        NonNullList<ItemStack> rCapsList = NonNullList.withSize(RANCH_SOCKETS_COUNT, ItemStack.EMPTY);
        for (int i = 0; i < RANCH_SOCKETS_COUNT; i++) {
            rCapsList.set(i, ranchCapsuleContainer.getItem(i));
        }
        ContainerHelper.saveAllItems(output.child("RanchCapsules"), rCapsList);
        output.putInt("RanchProgress", ranchProgress);
        output.putIntArray("BeeHoneyLevels", beeHoneyLevels);
        output.putIntArray("BeeTickProgress", beeTickProgress);

        // Save Mob Grinding System
        NonNullList<ItemStack> mmList = NonNullList.withSize(1, ItemStack.EMPTY);
        mmList.set(0, mobGrindModuleContainer.getItem(0));
        ContainerHelper.saveAllItems(output.child("MobGrindModule"), mmList);

        NonNullList<ItemStack> mcList = NonNullList.withSize(1, ItemStack.EMPTY);
        mcList.set(0, mobCanisterContainer.getItem(0));
        ContainerHelper.saveAllItems(output.child("MobCanister"), mcList);
        output.putInt("MobGrinderProgress", mobGrinderProgress);

        // Save Security
        if (ownerUuid != null) {
            output.putString("OwnerUUID", ownerUuid.toString());
        }
        output.putString("OwnerName", ownerName != null ? ownerName : "");
        output.putInt("SecurityMode", securityMode.ordinal());
        if (lockedTeamId != null) {
            output.putString("LockedTeamId", lockedTeamId.toString());
        }
        output.putString("LockedTeamName", lockedTeamName != null ? lockedTeamName : "");
        output.putInt("TeamMemberRole", teamMemberRole.getId());
        output.putInt("AllyRole", allyRole.getId());
        output.putBoolean("RespectFtbClaims", respectFtbClaims);
        output.putBoolean("AllowExternalAutomation", allowExternalAutomation);

        output.putInt("WhitelistCount", whitelist.size());
        int wlIdx = 0;
        for (AccessEntry entry : whitelist.values()) {
            output.putString("WL_UUID_" + wlIdx, entry.playerUuid().toString());
            output.putString("WL_Name_" + wlIdx, entry.playerName() != null ? entry.playerName() : "");
            output.putInt("WL_Role_" + wlIdx, entry.role().getId());
            wlIdx++;
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        // Intentionally do NOT call super.preRemoveSideEffects(pos, state).
        // By default, BlockEntity.preRemoveSideEffects checks `if (this instanceof Container)`
        // and executes Containers.dropContents(level, pos, this).
        // Suppressing this ensures chips and drives are not duplicated onto the ground when dismantled,
        // because all items and modules are already safely saved inside the dropped Terminal Block item's NBT.
    }

    @Override
    public Component getDisplayName() {
        if (isCreative()) {
            return Component.translatable("block.aioterminalmod.creative_terminal");
        }
        return Component.translatable("gui.aioterminalmod.terminal_block");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        if (isCreative()) {
            ensureCreativeDefaults();
        }
        return new TerminalMenu(containerId, playerInventory, this);
    }
}

