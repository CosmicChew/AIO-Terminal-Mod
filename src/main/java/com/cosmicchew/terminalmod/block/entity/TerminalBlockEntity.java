package com.cosmicchew.terminalmod.block.entity;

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

    public int getStoredEnergy() {
        return storedEnergy;
    }

    public void setStoredEnergy(int energy) {
        this.storedEnergy = Math.max(0, Math.min(getMaxEnergy(), energy));
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public int getMaxEnergy() {
        return com.cosmicchew.terminalmod.config.ServerConfig.getTerminalMaxEnergy();
    }

    public boolean hasPower() {
        if (!com.cosmicchew.terminalmod.config.ServerConfig.isRequirePower()) return true;
        return storedEnergy > 0;
    }

    public void consumeEnergy(int amount) {
        if (!com.cosmicchew.terminalmod.config.ServerConfig.isRequirePower() || amount <= 0) return;
        this.storedEnergy = Math.max(0, this.storedEnergy - amount);
        setChanged();
        if (level != null && !level.isClientSide()) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public void consumeOperationEnergy() {
        consumeEnergy(com.cosmicchew.terminalmod.config.ServerConfig.getTerminalOperationCost());
    }

    public void receiveEnergy(int amount) {
        if (amount <= 0) return;
        this.storedEnergy = Math.min(getMaxEnergy(), this.storedEnergy + amount);
        setChanged();
    }

    private final net.neoforged.neoforge.transfer.energy.EnergyHandler energyHandler = new net.neoforged.neoforge.transfer.energy.EnergyHandler() {
        @Override
        public long getAmountAsLong() {
            return storedEnergy;
        }

        @Override
        public long getCapacityAsLong() {
            return getMaxEnergy();
        }

        @Override
        public int insert(int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            if (amount <= 0) return 0;
            int space = getMaxEnergy() - storedEnergy;
            int toInsert = Math.min(amount, space);
            if (toInsert <= 0) return 0;

            new net.neoforged.neoforge.transfer.transaction.RootCommitJournal(() -> {
                storedEnergy += toInsert;
                setChanged();
                if (level != null && !level.isClientSide()) {
                    level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                }
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int extract(int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            if (amount <= 0 || storedEnergy <= 0) return 0;
            int toExtract = Math.min(amount, Math.min(storedEnergy, MAX_EXTRACT));
            if (toExtract <= 0) return 0;

            new net.neoforged.neoforge.transfer.transaction.RootCommitJournal(() -> {
                storedEnergy -= toExtract;
                setChanged();
                if (level != null && !level.isClientSide()) {
                    level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                }
            }).updateSnapshots(transaction);
            return toExtract;
        }
    };

    public net.neoforged.neoforge.transfer.energy.EnergyHandler getEnergyHandler(@Nullable Direction side) {
        return this.energyHandler;
    }

    private final net.neoforged.neoforge.energy.IEnergyStorage energyStorage = new net.neoforged.neoforge.energy.IEnergyStorage() {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate) {
            if (maxReceive <= 0) return 0;
            int space = MAX_ENERGY - storedEnergy;
            int toReceive = Math.min(maxReceive, space);
            if (!simulate && toReceive > 0) {
                storedEnergy += toReceive;
                setChanged();
                if (level != null && !level.isClientSide()) {
                    level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                }
            }
            return toReceive;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate) {
            if (maxExtract <= 0 || storedEnergy <= 0) return 0;
            int toExtract = Math.min(maxExtract, Math.min(storedEnergy, MAX_EXTRACT));
            if (!simulate && toExtract > 0) {
                storedEnergy -= toExtract;
                setChanged();
                if (level != null && !level.isClientSide()) {
                    level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                }
            }
            return toExtract;
        }

        @Override
        public int getEnergyStored() {
            return storedEnergy;
        }

        @Override
        public int getMaxEnergyStored() {
            return MAX_ENERGY;
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    };

    public net.neoforged.neoforge.energy.IEnergyStorage getEnergyStorage(@Nullable Direction side) {
        return this.energyStorage;
    }

    // Drive Container: Bay 0 = Item Storage Drive, Bay 1 = Fluid Storage Drive
    private final SimpleContainer driveContainer = new SimpleContainer(2) {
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

    public boolean hasStorageAvailable() {
        for (int i = 0; i < 2; i++) {
            if (!driveContainer.getItem(i).isEmpty()) return true;
        }
        return storageNetwork.hasAttachedInventories();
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
    public static final int AGRICULTURE_SLOTS_COUNT = 28;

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

    private LeftPanel activeLeftPanel = LeftPanel.NONE;
    private TerminalHeight terminalHeight = TerminalHeight.SMALL;
    private int blockMagnetMode = 0; // 0 = Enabled (Vaccum to Terminal Storage), 1 = Disabled
    private int craftMultiplier = 64;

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
            CompoundTag syncTag = createFullSyncTag(player.level().registryAccess());
            neoforgePlayer.openMenu(
                    this,
                    buffer -> buffer.writeNbt(syncTag)
            );
        }
    }

    public CompoundTag createFullSyncTag(HolderLookup.Provider registries) {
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
        if (com.cosmicchew.terminalmod.config.ServerConfig.isRequirePower() && com.cosmicchew.terminalmod.config.ServerConfig.getTerminalBaseIdleDrain() > 0) {
            consumeEnergy(com.cosmicchew.terminalmod.config.ServerConfig.getTerminalBaseIdleDrain());
        }

        // 2. Optional AE2 Grid power absorption
        if (storedEnergy < getMaxEnergy()) {
            int receivedFromAE2 = com.cosmicchew.terminalmod.compat.ae2.AE2Compat.pullPowerFromAdjacentAE2(level, pos, MAX_RECEIVE);
            if (receivedFromAE2 > 0) {
                receiveEnergy(receivedFromAE2);
            }
        }

        // 3. Strict Zero-Power Lockout: All active operations halted if energy <= 0
        if (!hasPower()) {
            return;
        }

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

        // Background Attached Inventory & Topology Sync (near-zero idle overhead)
        synchronized (openMenus) {
            if (!openMenus.isEmpty()) {
                if (storageNetwork.checkAndSyncIfChanged(serverLevel)) {
                    syncAllOpenMenus(null);
                }
            }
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
        storageNetwork.updateTopology(level, worldPosition);
        ItemStack simRemaining = storageNetwork.insertItemToAttached(level, stack.copy(), true);
        if (simRemaining.isEmpty()) return true;

        ItemStack drive = driveContainer.getItem(0);
        if (drive.isEmpty() || !(drive.getItem() instanceof ItemDiskDriveItem itemDrive)) {
            return false;
        }
        List<StoredItemStack> storedItems = ItemDiskDriveItem.loadItems(level.registryAccess(), drive);
        for (StoredItemStack entry : storedItems) {
            if (ItemStack.isSameItemSameComponents(entry.getPrototype(), simRemaining)) {
                return true;
            }
        }
        return storedItems.size() < itemDrive.getMaxStorageSlots();
    }

    /**
     * Deposits item directly into the installed Item Disk Drive (Bay 0).
     * Used by hoppers and magnet vacuum.
     * When players are viewing the block, delegates to the open menu for instant live synchronization!
     */
    public boolean depositItemToDrives(ItemStack stack) {
        if (stack.isEmpty() || level == null) return false;

        // If a player has the terminal block UI open, deposit through the open menu
        // so in-memory activeEntries and client screen update in real time!
        synchronized (openMenus) {
            if (!openMenus.isEmpty()) {
                for (TerminalMenu menu : openMenus) {
                    if (menu.isMenuOpen()) {
                        boolean result = menu.depositItemFromExternal(stack);
                        if (result) return true;
                    }
                }
            }
        }

        // Fallback when no menu is open:
        // 1. Try attached leaf inventories first (AE2 Storage-bus behavior)
        storageNetwork.updateTopology(level, worldPosition);
        int originalCount = stack.getCount();
        stack = storageNetwork.insertItemToAttached(level, stack, false);
        if (stack.isEmpty()) {
            setChanged();
            syncAllOpenMenus(null);
            return true;
        }

        // 2. Try Item Disk Drive in Bay 0
        ItemStack drive = driveContainer.getItem(0);
        if (drive.isEmpty() || !(drive.getItem() instanceof ItemDiskDriveItem itemDrive)) {
            if (stack.getCount() < originalCount) {
                setChanged();
                syncAllOpenMenus(null);
                return true;
            }
            return false;
        }

        List<StoredItemStack> storedItems = new ArrayList<>(ItemDiskDriveItem.loadItems(level.registryAccess(), drive));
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
            ItemDiskDriveItem.saveItems(level.registryAccess(), drive, storedItems);
            setChanged();
            syncAllOpenMenus(null);
            return true;
        }

        return stack.getCount() < originalCount;
    }

    public ItemStack extractItemFromDrives(ItemStack prototype, int count) {
        if (prototype.isEmpty() || count <= 0 || level == null) return ItemStack.EMPTY;

        synchronized (openMenus) {
            for (TerminalMenu menu : openMenus) {
                if (menu.isMenuOpen()) {
                    return menu.extractItemFromExternal(prototype, count);
                }
            }
        }

        // Fallback when no menu is open:
        storageNetwork.updateTopology(level, worldPosition);
        int needed = count;
        ItemStack totalExtracted = ItemStack.EMPTY;

        // 1. Try extracting from attached leaf inventories first
        ItemStack fromAttached = storageNetwork.extractItemFromAttached(level, prototype, needed, false);
        if (!fromAttached.isEmpty()) {
            totalExtracted = fromAttached.copy();
            needed -= fromAttached.getCount();
        }

        if (needed <= 0) {
            setChanged();
            syncAllOpenMenus(null);
            return totalExtracted;
        }

        // 2. Try Item Disk Drive in Bay 0
        ItemStack drive = driveContainer.getItem(0);
        if (!drive.isEmpty() && drive.getItem() instanceof ItemDiskDriveItem) {
            List<StoredItemStack> items = new ArrayList<>(ItemDiskDriveItem.loadItems(level.registryAccess(), drive));
            for (int i = 0; i < items.size(); i++) {
                StoredItemStack entry = items.get(i);
                if (ItemStack.isSameItemSameComponents(entry.getPrototype(), prototype)) {
                    int extracted = (int) Math.min((long) needed, entry.getCount());
                    entry.setCount(entry.getCount() - extracted);
                    if (totalExtracted.isEmpty()) {
                        totalExtracted = entry.getPrototype().copyWithCount(extracted);
                    } else {
                        totalExtracted.grow(extracted);
                    }
                    if (entry.getCount() <= 0) {
                        items.remove(i);
                    }
                    ItemDiskDriveItem.saveItems(level.registryAccess(), drive, items);
                    setChanged();
                    break;
                }
            }
        }

        syncAllOpenMenus(null);
        return totalExtracted;
    }

    public int getStoredItemCount(ItemStack prototype) {
        if (prototype.isEmpty() || level == null) return 0;

        synchronized (openMenus) {
            for (TerminalMenu menu : openMenus) {
                if (menu.isMenuOpen()) {
                    return menu.getStoredItemCount(prototype);
                }
            }
        }

        storageNetwork.updateTopology(level, worldPosition);
        int total = storageNetwork.getAttachedItemCount(level, prototype);

        ItemStack drive = driveContainer.getItem(0);
        if (!drive.isEmpty() && drive.getItem() instanceof ItemDiskDriveItem) {
            List<StoredItemStack> items = ItemDiskDriveItem.loadItems(level.registryAccess(), drive);
            for (StoredItemStack entry : items) {
                if (ItemStack.isSameItemSameComponents(entry.getPrototype(), prototype)) {
                    total += (int) Math.min((long) Integer.MAX_VALUE - total, entry.getCount());
                    break;
                }
            }
        }
        return total;
    }

    public boolean canAcceptItem(ItemStack stack) {
        if (stack.isEmpty() || level == null) return false;

        storageNetwork.updateTopology(level, worldPosition);
        ItemStack simRemainder = storageNetwork.insertItemToAttached(level, stack, true);
        if (simRemainder.getCount() < stack.getCount()) {
            return true;
        }

        ItemStack drive = driveContainer.getItem(0);
        if (drive.isEmpty() || !(drive.getItem() instanceof ItemDiskDriveItem itemDrive)) return false;
        List<StoredItemStack> items = ItemDiskDriveItem.loadItems(level.registryAccess(), drive);
        for (StoredItemStack entry : items) {
            if (ItemStack.isSameItemSameComponents(entry.getPrototype(), stack)) {
                return true;
            }
        }
        return items.size() < itemDrive.getMaxStorageSlots();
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
            ItemStack drive = driveContainer.getItem(1);
            if (!drive.isEmpty() && drive.getItem() instanceof FluidDiskDriveItem) {
                List<com.cosmicchew.terminalmod.storage.StoredFluidStack> fluids = FluidDiskDriveItem.loadFluids(drive);
                return Math.max(1, fluids.size());
            }
            return 1;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack getFluidInTank(int tank) {
            ItemStack drive = driveContainer.getItem(1);
            if (!drive.isEmpty() && drive.getItem() instanceof FluidDiskDriveItem) {
                List<com.cosmicchew.terminalmod.storage.StoredFluidStack> fluids = FluidDiskDriveItem.loadFluids(drive);
                if (tank >= 0 && tank < fluids.size()) {
                    com.cosmicchew.terminalmod.storage.StoredFluidStack entry = fluids.get(tank);
                    if (!entry.isEmpty() && entry.getAmount() > 0) {
                        int amount = (int) Math.min(entry.getAmount(), Integer.MAX_VALUE);
                        return new net.neoforged.neoforge.fluids.FluidStack(entry.getFluid(), amount);
                    }
                }
            }
            return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            ItemStack drive = driveContainer.getItem(1);
            if (!drive.isEmpty() && drive.getItem() instanceof FluidDiskDriveItem fluidDrive) {
                return (int) Math.min(fluidDrive.getTotalBytes() * 1000L, Integer.MAX_VALUE);
            }
            return 0;
        }

        @Override
        public boolean isFluidValid(int tank, net.neoforged.neoforge.fluids.FluidStack stack) {
            ItemStack drive = driveContainer.getItem(1);
            return !drive.isEmpty() && drive.getItem() instanceof FluidDiskDriveItem;
        }

        @Override
        public int fill(net.neoforged.neoforge.fluids.FluidStack resource, FluidAction action) {
            if (!hasPower() || resource == null || resource.isEmpty() || resource.getAmount() <= 0) return 0;
            ItemStack drive = driveContainer.getItem(1);
            if (drive.isEmpty() || !(drive.getItem() instanceof FluidDiskDriveItem fluidDrive)) return 0;

            long totalCap = fluidDrive.getTotalBytes() * 1000L;
            List<com.cosmicchew.terminalmod.storage.StoredFluidStack> fluids = FluidDiskDriveItem.loadFluids(drive);
            long used = 0;
            com.cosmicchew.terminalmod.storage.StoredFluidStack matching = null;
            for (com.cosmicchew.terminalmod.storage.StoredFluidStack f : fluids) {
                used += f.getAmount();
                if (matching == null && f.getFluid() == resource.getFluid()) {
                    matching = f;
                }
            }
            long space = Math.max(0, totalCap - used);
            if (matching == null && fluids.size() >= fluidDrive.getMaxStorageSlots()) {
                return 0; // Drive bay slots full
            }
            int toInsert = (int) Math.min((long) resource.getAmount(), space);
            if (toInsert <= 0) return 0;

            if (action.execute()) {
                consumeOperationEnergy();
                if (matching != null) {
                    matching.grow(toInsert);
                } else {
                    int nextSlot = fluids.size();
                    fluids.add(new com.cosmicchew.terminalmod.storage.StoredFluidStack(nextSlot, resource.getFluid(), toInsert));
                }
                FluidDiskDriveItem.saveFluids(drive, fluids);
                setChanged();
                syncAllOpenMenus(null);
                if (level != null && !level.isClientSide()) {
                    level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                }
            }
            return toInsert;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack drain(net.neoforged.neoforge.fluids.FluidStack resource, FluidAction action) {
            if (!hasPower() || resource == null || resource.isEmpty() || resource.getAmount() <= 0) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }
            ItemStack drive = driveContainer.getItem(1);
            if (drive.isEmpty() || !(drive.getItem() instanceof FluidDiskDriveItem)) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }

            List<com.cosmicchew.terminalmod.storage.StoredFluidStack> fluids = FluidDiskDriveItem.loadFluids(drive);
            if (fluids.isEmpty()) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }

            com.cosmicchew.terminalmod.storage.StoredFluidStack match = null;
            int matchIndex = -1;
            for (int i = 0; i < fluids.size(); i++) {
                com.cosmicchew.terminalmod.storage.StoredFluidStack f = fluids.get(i);
                if (f.isEmpty() || f.getAmount() <= 0) continue;
                net.neoforged.neoforge.fluids.FluidStack storedStack =
                        new net.neoforged.neoforge.fluids.FluidStack(f.getFluid(), (int) Math.min(f.getAmount(), Integer.MAX_VALUE));
                if (net.neoforged.neoforge.fluids.FluidStack.isSameFluidSameComponents(storedStack, resource)) {
                    match = f;
                    matchIndex = i;
                    break;
                }
            }

            if (match == null || match.getAmount() <= 0) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }

            int toDrain = (int) Math.min((long) resource.getAmount(), match.getAmount());
            if (toDrain <= 0) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }

            net.neoforged.neoforge.fluids.FluidStack drained = new net.neoforged.neoforge.fluids.FluidStack(match.getFluid(), toDrain);
            if (action.execute()) {
                consumeOperationEnergy();
                match.shrink(toDrain);
                if (match.isEmpty() || match.getAmount() <= 0) {
                    fluids.remove(matchIndex);
                }
                FluidDiskDriveItem.saveFluids(drive, fluids);
                setChanged();
                syncAllOpenMenus(null);
                if (level != null && !level.isClientSide()) {
                    level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                }
            }
            return drained;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack drain(int maxDrain, FluidAction action) {
            if (!hasPower() || maxDrain <= 0) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }
            ItemStack drive = driveContainer.getItem(1);
            if (drive.isEmpty() || !(drive.getItem() instanceof FluidDiskDriveItem)) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }

            List<com.cosmicchew.terminalmod.storage.StoredFluidStack> fluids = FluidDiskDriveItem.loadFluids(drive);
            if (fluids.isEmpty()) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }

            com.cosmicchew.terminalmod.storage.StoredFluidStack first = null;
            int firstIndex = -1;
            for (int i = 0; i < fluids.size(); i++) {
                com.cosmicchew.terminalmod.storage.StoredFluidStack f = fluids.get(i);
                if (!f.isEmpty() && f.getAmount() > 0) {
                    first = f;
                    firstIndex = i;
                    break;
                }
            }

            if (first == null || first.getAmount() <= 0) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }

            int toDrain = (int) Math.min((long) maxDrain, first.getAmount());
            if (toDrain <= 0) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }

            net.neoforged.neoforge.fluids.FluidStack drained = new net.neoforged.neoforge.fluids.FluidStack(first.getFluid(), toDrain);
            if (action.execute()) {
                consumeOperationEnergy();
                first.shrink(toDrain);
                if (first.isEmpty() || first.getAmount() <= 0) {
                    fluids.remove(firstIndex);
                }
                FluidDiskDriveItem.saveFluids(drive, fluids);
                setChanged();
                syncAllOpenMenus(null);
                if (level != null && !level.isClientSide()) {
                    level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                }
            }
            return drained;
        }
    };

    public net.neoforged.neoforge.fluids.capability.IFluidHandler getFluidHandler(@Nullable Direction side) {
        return this.fluidHandler;
    }

    private final net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.fluid.FluidResource> fluidResourceHandler = new net.neoforged.neoforge.transfer.ResourceHandler<>() {
        @Override
        public int size() {
            ItemStack drive = driveContainer.getItem(1);
            if (!drive.isEmpty() && drive.getItem() instanceof FluidDiskDriveItem) {
                List<com.cosmicchew.terminalmod.storage.StoredFluidStack> fluids = FluidDiskDriveItem.loadFluids(drive);
                return Math.max(1, fluids.size() + 1);
            }
            return 1;
        }

        @Override
        public net.neoforged.neoforge.transfer.fluid.FluidResource getResource(int index) {
            ItemStack drive = driveContainer.getItem(1);
            if (!drive.isEmpty() && drive.getItem() instanceof FluidDiskDriveItem) {
                List<com.cosmicchew.terminalmod.storage.StoredFluidStack> fluids = FluidDiskDriveItem.loadFluids(drive);
                if (index >= 0 && index < fluids.size()) {
                    return net.neoforged.neoforge.transfer.fluid.FluidResource.of(fluids.get(index).getFluid());
                }
            }
            return net.neoforged.neoforge.transfer.fluid.FluidResource.EMPTY;
        }

        @Override
        public long getAmountAsLong(int index) {
            ItemStack drive = driveContainer.getItem(1);
            if (!drive.isEmpty() && drive.getItem() instanceof FluidDiskDriveItem) {
                List<com.cosmicchew.terminalmod.storage.StoredFluidStack> fluids = FluidDiskDriveItem.loadFluids(drive);
                if (index >= 0 && index < fluids.size()) {
                    return fluids.get(index).getAmount();
                }
            }
            return 0L;
        }

        @Override
        public long getCapacityAsLong(int index, net.neoforged.neoforge.transfer.fluid.FluidResource resource) {
            ItemStack drive = driveContainer.getItem(1);
            if (!drive.isEmpty() && drive.getItem() instanceof FluidDiskDriveItem fluidDrive) {
                return fluidDrive.getTotalBytes() * 1000L;
            }
            return 0L;
        }

        @Override
        public boolean isValid(int index, net.neoforged.neoforge.transfer.fluid.FluidResource resource) {
            ItemStack drive = driveContainer.getItem(1);
            return !drive.isEmpty() && drive.getItem() instanceof FluidDiskDriveItem;
        }

        @Override
        public int insert(int index, net.neoforged.neoforge.transfer.fluid.FluidResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            if (!hasPower() || resource.isEmpty() || amount <= 0) return 0;
            ItemStack drive = driveContainer.getItem(1);
            if (drive.isEmpty() || !(drive.getItem() instanceof FluidDiskDriveItem fluidDrive)) return 0;

            long totalCap = fluidDrive.getTotalBytes() * 1000L;
            List<com.cosmicchew.terminalmod.storage.StoredFluidStack> fluids = FluidDiskDriveItem.loadFluids(drive);
            long used = 0;
            for (com.cosmicchew.terminalmod.storage.StoredFluidStack f : fluids) used += f.getAmount();
            long space = Math.max(0, totalCap - used);
            int toInsert = (int) Math.min(amount, space);
            if (toInsert <= 0) return 0;

            new net.neoforged.neoforge.transfer.transaction.RootCommitJournal(() -> {
                if (level != null && !level.isClientSide()) {
                    consumeOperationEnergy();
                    List<com.cosmicchew.terminalmod.storage.StoredFluidStack> currentFluids = FluidDiskDriveItem.loadFluids(drive);
                    com.cosmicchew.terminalmod.storage.StoredFluidStack match = null;
                    for (com.cosmicchew.terminalmod.storage.StoredFluidStack f : currentFluids) {
                        if (f.getFluid() == resource.getFluid()) {
                            match = f;
                            break;
                        }
                    }
                    if (match != null) {
                        match.grow(toInsert);
                    } else {
                        currentFluids.add(new com.cosmicchew.terminalmod.storage.StoredFluidStack(currentFluids.size(), resource.getFluid(), toInsert));
                    }
                    FluidDiskDriveItem.saveFluids(drive, currentFluids);
                    setChanged();
                    syncAllOpenMenus(null);
                    level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                }
            }).updateSnapshots(transaction);
            return toInsert;
        }

        @Override
        public int extract(int index, net.neoforged.neoforge.transfer.fluid.FluidResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            if (!hasPower() || resource.isEmpty() || amount <= 0) return 0;
            ItemStack drive = driveContainer.getItem(1);
            if (drive.isEmpty() || !(drive.getItem() instanceof FluidDiskDriveItem)) return 0;

            List<com.cosmicchew.terminalmod.storage.StoredFluidStack> fluids = FluidDiskDriveItem.loadFluids(drive);
            com.cosmicchew.terminalmod.storage.StoredFluidStack match = null;
            for (com.cosmicchew.terminalmod.storage.StoredFluidStack f : fluids) {
                if (f.getFluid() == resource.getFluid()) {
                    match = f;
                    break;
                }
            }
            if (match == null) return 0;
            int toExtract = (int) Math.min(amount, match.getAmount());
            if (toExtract <= 0) return 0;

            new net.neoforged.neoforge.transfer.transaction.RootCommitJournal(() -> {
                if (level != null && !level.isClientSide()) {
                    consumeOperationEnergy();
                    List<com.cosmicchew.terminalmod.storage.StoredFluidStack> currentFluids = FluidDiskDriveItem.loadFluids(drive);
                    for (int i = 0; i < currentFluids.size(); i++) {
                        com.cosmicchew.terminalmod.storage.StoredFluidStack s = currentFluids.get(i);
                        if (s.getFluid() == resource.getFluid()) {
                            s.shrink(toExtract);
                            if (s.isEmpty()) {
                                currentFluids.remove(i);
                            }
                            break;
                        }
                    }
                    FluidDiskDriveItem.saveFluids(drive, currentFluids);
                    setChanged();
                    syncAllOpenMenus(null);
                    level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                }
            }).updateSnapshots(transaction);
            return toExtract;
        }

        @Override
        public int extract(net.neoforged.neoforge.transfer.fluid.FluidResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            return extract(0, resource, amount, transaction);
        }

        @Override
        public int insert(net.neoforged.neoforge.transfer.fluid.FluidResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            return insert(0, resource, amount, transaction);
        }
    };

    public net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.fluid.FluidResource> getFluidResourceHandler(@Nullable Direction side) {
        return this.fluidResourceHandler;
    }

    private final net.neoforged.neoforge.transfer.ResourceHandler<net.neoforged.neoforge.transfer.item.ItemResource> itemResourceHandler = new net.neoforged.neoforge.transfer.ResourceHandler<>() {
        @Override
        public int size() {
            ItemStack drive = driveContainer.getItem(0);
            if (!drive.isEmpty() && drive.getItem() instanceof ItemDiskDriveItem) {
                var registries = level != null ? level.registryAccess() : null;
                List<StoredItemStack> items = ItemDiskDriveItem.loadItems(registries, drive);
                return Math.max(1, items.size() + 1);
            }
            return 1;
        }

        @Override
        public net.neoforged.neoforge.transfer.item.ItemResource getResource(int index) {
            ItemStack drive = driveContainer.getItem(0);
            if (!drive.isEmpty() && drive.getItem() instanceof ItemDiskDriveItem) {
                var registries = level != null ? level.registryAccess() : null;
                List<StoredItemStack> items = ItemDiskDriveItem.loadItems(registries, drive);
                if (index >= 0 && index < items.size()) {
                    return net.neoforged.neoforge.transfer.item.ItemResource.of(items.get(index).getPrototype());
                }
            }
            return net.neoforged.neoforge.transfer.item.ItemResource.EMPTY;
        }

        @Override
        public long getAmountAsLong(int index) {
            ItemStack drive = driveContainer.getItem(0);
            if (!drive.isEmpty() && drive.getItem() instanceof ItemDiskDriveItem) {
                var registries = level != null ? level.registryAccess() : null;
                List<StoredItemStack> items = ItemDiskDriveItem.loadItems(registries, drive);
                if (index >= 0 && index < items.size()) {
                    return items.get(index).getCount();
                }
            }
            return 0L;
        }

        @Override
        public long getCapacityAsLong(int index, net.neoforged.neoforge.transfer.item.ItemResource resource) {
            ItemStack drive = driveContainer.getItem(0);
            if (!drive.isEmpty() && drive.getItem() instanceof ItemDiskDriveItem diskDrive) {
                return (long) diskDrive.getMaxStorageSlots() * 64L;
            }
            return 0L;
        }

        @Override
        public boolean isValid(int index, net.neoforged.neoforge.transfer.item.ItemResource resource) {
            return hasStorageAvailable();
        }

        @Override
        public int insert(int index, net.neoforged.neoforge.transfer.item.ItemResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            if (!hasPower() || resource.isEmpty() || amount <= 0 || !hasStorageAvailable()) return 0;

            ItemStack toDeposit = resource.toStack(amount);
            int beforeCount = toDeposit.getCount();

            new net.neoforged.neoforge.transfer.transaction.RootCommitJournal(() -> {
                if (level != null && !level.isClientSide()) {
                    consumeOperationEnergy();
                    depositItemToDrives(toDeposit);
                    syncAllOpenMenus(null);
                }
            }).updateSnapshots(transaction);

            return beforeCount - toDeposit.getCount();
        }

        @Override
        public int extract(int index, net.neoforged.neoforge.transfer.item.ItemResource resource, int amount, net.neoforged.neoforge.transfer.transaction.TransactionContext transaction) {
            if (!hasPower() || resource.isEmpty() || amount <= 0 || !hasStorageAvailable()) return 0;

            int stored = getStoredItemCount(resource.toStack(1));
            int toExtract = Math.min(amount, stored);
            if (toExtract <= 0) return 0;

            new net.neoforged.neoforge.transfer.transaction.RootCommitJournal(() -> {
                if (level != null && !level.isClientSide()) {
                    consumeOperationEnergy();
                    extractItemFromDrives(resource.toStack(1), toExtract);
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
        return Component.translatable("gui.terminalmod.terminal_block");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new TerminalMenu(containerId, playerInventory, this);
    }
}
