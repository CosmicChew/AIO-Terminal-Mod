package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.autocraft.AutocraftEngine;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.item.*;
import com.cosmicchew.terminalmod.security.AccessRole;
import com.cosmicchew.terminalmod.security.SecurityMode;
import com.cosmicchew.terminalmod.security.AccessEntry;
import com.cosmicchew.terminalmod.compat.ftb.FtbSecurityCompat;
import org.jetbrains.annotations.Nullable;
import com.cosmicchew.terminalmod.menu.slot.DriveSlot;
import com.cosmicchew.terminalmod.menu.slot.UpgradeSlot;
import com.cosmicchew.terminalmod.network.TerminalSyncPayload;
import com.cosmicchew.terminalmod.storage.StoredFluidStack;
import com.cosmicchew.terminalmod.storage.StoredItemStack;
import com.cosmicchew.terminalmod.storage.network.ItemStackKey;
import com.cosmicchew.terminalmod.storage.network.StorageNetwork;
import com.cosmicchew.terminalmod.sync.TerminalSyncTask;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.MapPostProcessing;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

public class TerminalMenu extends AbstractContainerMenu {
    private static net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid> cTag(String n) { return net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.FLUID, Identifier.fromNamespaceAndPath("c", n)); }
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid> FLUID_TAG_LAVA = cTag("lava");
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid> FLUID_TAG_MILK = cTag("milk");
    private static final net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid> FLUID_TAG_XP = cTag("experience");

    public static final int COLUMNS = 11;
    public static final int LEFT_PANEL_REL_X = -242;
    public static final int RIGHT_PANEL_REL_X = 238;
    public static final int UPGRADE_SLOTS_COUNT = 12;
    public static final int CRAFTING_GRID_SLOT_START = 45;
    public static final int CRAFTING_GRID_SLOT_COUNT = 9;
    public static final int CRAFTING_RESULT_SLOT = 54;
    public static final int PLAYER_INVENTORY_SLOT_START = 55;
    public static final int PLAYER_INVENTORY_SLOT_COUNT = 36;

    private TerminalHeight terminalHeight = TerminalHeight.SMALL;
    private int blockMagnetMode = 0; // 0 = Enabled, 1 = Disabled
    private int handheldMagnetMode = 0; // 0 = Handheld Storage, 1 = Player Inventory, 2 = Disabled
    private int suitMagnetMode = 0; // 0 = Mek Suit Storage, 1 = Player Inventory, 2 = Disabled
    private boolean magnetPickupToTerminal = true;

    private boolean globalTagBlockEnabled = false;
    private boolean globalBlockUnstackableNbt = false;
    private final Set<String> globalBlockedTags = new java.util.LinkedHashSet<>();

    public boolean isGlobalTagBlockEnabled() {
        if (this.isBlock && this.blockEntity != null) {
            return this.blockEntity.isGlobalTagBlockEnabled();
        }
        return globalTagBlockEnabled;
    }

    public boolean isGlobalBlockUnstackableNbt() {
        if (this.isBlock && this.blockEntity != null) {
            return this.blockEntity.isGlobalBlockUnstackableNbt();
        }
        return globalBlockUnstackableNbt;
    }

    public Set<String> getGlobalBlockedTags() {
        if (this.isBlock && this.blockEntity != null) {
            return this.blockEntity.getGlobalBlockedTags();
        }
        return Collections.unmodifiableSet(globalBlockedTags);
    }

    private int clientEnergy = 0;
    private int clientMaxEnergy = 100_000;
    private long clientEnergyLong = 0L;
    private long clientMaxEnergyLong = 100_000L;

    private final ContainerData energyData = new ContainerData() {
        @Override
        public int get(int index) {
            long energy = getEnergyLong();
            long max = getMaxEnergyLong();
            return switch (index) {
                case 0 -> (int) (energy & 0xFFFFL);
                case 1 -> (int) ((energy >>> 16) & 0xFFFFL);
                case 2 -> (int) ((energy >>> 32) & 0xFFFFL);
                case 3 -> (int) ((energy >>> 48) & 0xFFFFL);
                case 4 -> (int) (max & 0xFFFFL);
                case 5 -> (int) ((max >>> 16) & 0xFFFFL);
                case 6 -> (int) ((max >>> 32) & 0xFFFFL);
                case 7 -> (int) ((max >>> 48) & 0xFFFFL);
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            long unsignedVal = value & 0xFFFFL;
            switch (index) {
                case 0 -> clientEnergyLong = (clientEnergyLong & ~0xFFFFL) | unsignedVal;
                case 1 -> clientEnergyLong = (clientEnergyLong & ~(0xFFFFL << 16)) | (unsignedVal << 16);
                case 2 -> clientEnergyLong = (clientEnergyLong & ~(0xFFFFL << 32)) | (unsignedVal << 32);
                case 3 -> clientEnergyLong = (clientEnergyLong & ~(0xFFFFL << 48)) | (unsignedVal << 48);
                case 4 -> clientMaxEnergyLong = (clientMaxEnergyLong & ~0xFFFFL) | unsignedVal;
                case 5 -> clientMaxEnergyLong = (clientMaxEnergyLong & ~(0xFFFFL << 16)) | (unsignedVal << 16);
                case 6 -> clientMaxEnergyLong = (clientMaxEnergyLong & ~(0xFFFFL << 32)) | (unsignedVal << 32);
                case 7 -> clientMaxEnergyLong = (clientMaxEnergyLong & ~(0xFFFFL << 48)) | (unsignedVal << 48);
            }
            clientEnergy = (int) Math.min(Integer.MAX_VALUE, Math.max(0L, clientEnergyLong));
            clientMaxEnergy = (int) Math.min(Integer.MAX_VALUE, Math.max(0L, clientMaxEnergyLong));
        }

        @Override
        public int getCount() {
            return 8;
        }
    };

    private final Object syncLock = new Object();
    private final Player player;
    private final boolean isServer;
    private final ItemStack terminalStack;
    private final com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity blockEntity;
    protected final TerminalKind terminalKind;
    private boolean isBlock;
    private boolean isMekSuitTerminal;
    private volatile boolean menuOpen = true;
    private boolean updatingContainers = false;
    private boolean isLoading = false;

    // Left Expandable Panel State
    private LeftPanel activeLeftPanel = LeftPanel.NONE;

    // Left Rail: 9 Upgrade Slots
    private final SimpleContainer upgradeContainer;

    // Dedicated Modular Card Socket (1 slot)
    private final SimpleContainer modularCardContainer;
    private int modularCardSlotIndex = -1;

    // Dedicated Trading Hall Chip Socket (1 slot)
    private final SimpleContainer tradingHallContainer;
    private int tradingHallSlotIndex = -1;

    // Trading Hall Pods (14 Stalls x 2 slots: 13 Villager professions + 1 Piglin barter)
    public static final int STALL_COUNT = 14;
    public static final int VILLAGER_POD_SLOTS = STALL_COUNT * 2;
    private int activeTradingStallIndex = -1;
    private final SimpleContainer villagerPodContainer;
    private int villagerPodsStartIndex = -1;

    // Modular Farm & Forest System
    private final SimpleContainer farmChipContainer;
    private int farmChipSlotIndex = -1;
    private final SimpleContainer agricultureContainer;
    private int agricultureStartIndex = -1;
    private final SimpleContainer farmBoneMealContainer;
    private int farmBoneMealSlotIndex = -1;

    // Modular Husbandry & Ranching System
    private final SimpleContainer ranchCardContainer;
    private int ranchCardSlotIndex = -1;
    private final SimpleContainer ranchCapsuleContainer;
    private int ranchCapsulesStartIndex = -1;
    private int ranchProgress = 0;
    private final int[] beeHoneyLevels = new int[TerminalBlockEntity.RANCH_SOCKETS_COUNT];
    private final int[] beeTickProgress = new int[TerminalBlockEntity.RANCH_SOCKETS_COUNT];

    // Mob Grinding System
    private final SimpleContainer mobGrindModuleContainer;
    private int mobGrindModuleSlotIndex = -1;
    private final SimpleContainer mobCanisterContainer;
    private int mobCanisterSlotIndex = -1;
    private int mobGrinderProgress = 0;

    private final Map<FarmType, SimpleContainer> clientFarmGridContainers = new EnumMap<>(FarmType.class);
    private final Map<FarmType, int[]> clientFarmGrowthStagesMap = new EnumMap<>(FarmType.class);
    {
        for (FarmType ft : FarmType.values()) {
            clientFarmGridContainers.put(ft, new SimpleContainer(TerminalBlockEntity.FARM_GRID_SIZE));
            clientFarmGrowthStagesMap.put(ft, new int[TerminalBlockEntity.FARM_GRID_SIZE]);
        }
    }

    private final SimpleContainer farmGridContainer = new SimpleContainer(TerminalBlockEntity.FARM_GRID_SIZE) {
        private Container getDelegate() {
            return getFarmGridContainer(getActiveFarmType());
        }
        @Override
        public int getContainerSize() { return TerminalBlockEntity.FARM_GRID_SIZE; }
        @Override
        public boolean isEmpty() { return getDelegate().isEmpty(); }
        @Override
        public ItemStack getItem(int slot) { return getDelegate().getItem(slot); }
        @Override
        public ItemStack removeItem(int slot, int amount) { return getDelegate().removeItem(slot, amount); }
        @Override
        public ItemStack removeItemNoUpdate(int slot) { return getDelegate().removeItemNoUpdate(slot); }
        @Override
        public void setItem(int slot, ItemStack stack) { getDelegate().setItem(slot, stack); }
        @Override
        public void setChanged() {
            getDelegate().setChanged();
            slotsChanged(this);
        }
        @Override
        public boolean stillValid(Player player) { return true; }
        @Override
        public void clearContent() { getDelegate().clearContent(); }
    };
    private int farmGridStartIndex = -1;
    private final int[] syncedGrowthStages = new int[TerminalBlockEntity.FARM_GRID_SIZE];
    private FarmType activeRightFarmType = null;

    // Synced Villager State
    public record SyncedTradeOffer(ItemStack costA, ItemStack costB, ItemStack result, int uses, int maxUses, int xp, boolean outOfStock) {}
    private String syncedVillagerProfession = "";
    private int syncedVillagerLevel = 0;
    private int syncedVillagerXp = 0;
    private int syncedVillagerMaxXp = 0;
    private boolean syncedVillagerStationLinked = false;
    private final List<SyncedTradeOffer> syncedTradeOffers = new ArrayList<>();
    private Villager activeVillagerEntity = null;

    public static final Map<Item, ResourceKey<VillagerProfession>> WORKSTATION_PROFESSIONS = Map.ofEntries(
            Map.entry(Items.LECTERN, VillagerProfession.LIBRARIAN),
            Map.entry(Items.BLAST_FURNACE, VillagerProfession.ARMORER),
            Map.entry(Items.SMOKER, VillagerProfession.BUTCHER),
            Map.entry(Items.CARTOGRAPHY_TABLE, VillagerProfession.CARTOGRAPHER),
            Map.entry(Items.BREWING_STAND, VillagerProfession.CLERIC),
            Map.entry(Items.COMPOSTER, VillagerProfession.FARMER),
            Map.entry(Items.BARREL, VillagerProfession.FISHERMAN),
            Map.entry(Items.FLETCHING_TABLE, VillagerProfession.FLETCHER),
            Map.entry(Items.CAULDRON, VillagerProfession.LEATHERWORKER),
            Map.entry(Items.STONECUTTER, VillagerProfession.MASON),
            Map.entry(Items.LOOM, VillagerProfession.SHEPHERD),
            Map.entry(Items.SMITHING_TABLE, VillagerProfession.TOOLSMITH),
            Map.entry(Items.GRINDSTONE, VillagerProfession.WEAPONSMITH)
    );

    public record StallRequirement(String profession, Item defaultStationItem, boolean isPiglin, Set<Item> allowedWorkstations) {}

    public static final StallRequirement[] STALL_REQUIREMENTS = new StallRequirement[] {
            new StallRequirement("armorer", Items.BLAST_FURNACE, false, Set.of(Items.BLAST_FURNACE)),
            new StallRequirement("butcher", Items.SMOKER, false, Set.of(Items.SMOKER)),
            new StallRequirement("cartographer", Items.CARTOGRAPHY_TABLE, false, Set.of(Items.CARTOGRAPHY_TABLE)),
            new StallRequirement("cleric", Items.BREWING_STAND, false, Set.of(Items.BREWING_STAND)),
            new StallRequirement("farmer", Items.COMPOSTER, false, Set.of(Items.COMPOSTER)),
            new StallRequirement("fisherman", Items.BARREL, false, Set.of(Items.BARREL)),
            new StallRequirement("fletcher", Items.FLETCHING_TABLE, false, Set.of(Items.FLETCHING_TABLE)),
            new StallRequirement("leatherworker", Items.CAULDRON, false, Set.of(Items.CAULDRON)),
            new StallRequirement("librarian", Items.LECTERN, false, Set.of(Items.LECTERN)),
            new StallRequirement("mason", Items.STONECUTTER, false, Set.of(Items.STONECUTTER)),
            new StallRequirement("shepherd", Items.LOOM, false, Set.of(Items.LOOM)),
            new StallRequirement("toolsmith", Items.SMITHING_TABLE, false, Set.of(Items.SMITHING_TABLE)),
            new StallRequirement("weaponsmith", Items.GRINDSTONE, false, Set.of(Items.GRINDSTONE)),
            new StallRequirement("piglin", Items.GOLD_BLOCK, true, Set.of(Items.GOLD_BLOCK, Items.RAW_GOLD_BLOCK, Items.GILDED_BLACKSTONE, Items.CRYING_OBSIDIAN, Items.GOLD_INGOT))
    };

    public static boolean isCapsuleAllowedInStall(ItemStack stack, int stallIndex) {
        if (stack.isEmpty() || !(stack.getItem() instanceof VillagerCapsuleItem)) return false;
        if (!VillagerCapsuleItem.hasVillager(stack)) return false;
        if (stallIndex < 0 || stallIndex >= STALL_REQUIREMENTS.length) return false;
        StallRequirement req = STALL_REQUIREMENTS[stallIndex];
        if (req.isPiglin()) {
            return VillagerCapsuleItem.isPiglin(stack);
        } else {
            if (VillagerCapsuleItem.isPiglin(stack)) return false;
            return VillagerCapsuleItem.matchesProfession(stack, req.profession())
                    || VillagerCapsuleItem.getProfession(stack).equalsIgnoreCase("unemployed")
                    || VillagerCapsuleItem.getProfession(stack).equalsIgnoreCase("none");
        }
    }

    public static boolean isWorkstationAllowedInStall(ItemStack stack, int stallIndex) {
        if (stack.isEmpty()) return false;
        if (stallIndex < 0 || stallIndex >= STALL_REQUIREMENTS.length) return false;
        return STALL_REQUIREMENTS[stallIndex].allowedWorkstations().contains(stack.getItem());
    }

    // Dual Drive Bays Container (2 slots)
    private final SimpleContainer driveContainer;

    // Dedicated Wireless Linking/Receiver Container (1 slot)
    private final SimpleContainer wirelessContainer;
    private int wirelessSlotIndex = -1;
    private boolean wirelessLinked = false;
    private com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity remoteBlockEntity = null;

    // Integrated 3x3 Crafting Grid & Result Container
    private final TransientCraftingContainer craftSlots = new TransientCraftingContainer(this, 3, 3);
    private final ResultContainer resultSlots = new ResultContainer();

    // Workstation Module Containers
    private final SimpleContainer smelterContainer = new SimpleContainer(3) { // 0: Input, 1: Fuel, 2: Output
        @Override
        public void setChanged() {
            super.setChanged();
            slotsChanged(this);
        }
    };
    private final SimpleContainer brewingContainer = new SimpleContainer(5) { // 0: Fuel, 1: Ingredient, 2,3,4: Potions
        @Override
        public void setChanged() {
            super.setChanged();
            slotsChanged(this);
        }
    };
    private final SimpleContainer anvilContainer = new SimpleContainer(3) {  // 0: Left, 1: Right, 2: Result
        @Override
        public void setChanged() {
            super.setChanged();
            slotsChanged(this);
        }
    };
    private final SimpleContainer stonecutterContainer = new SimpleContainer(2) { // 0: Input, 1: Result
        @Override
        public void setChanged() {
            super.setChanged();
            slotsChanged(this);
        }
    };
    private final SimpleContainer enchantingContainer = new SimpleContainer(2) { // 0: Item, 1: Lapis
        @Override
        public void setChanged() {
            super.setChanged();
            slotsChanged(this);
        }
    };
    private final SimpleContainer cartographyContainer = new SimpleContainer(3) { // 0: Map, 1: Additional, 2: Result
        @Override
        public void setChanged() {
            super.setChanged();
            slotsChanged(this);
        }
    };
    private final SimpleContainer grindstoneContainer = new SimpleContainer(2) { // 0: Input, 1: Additional
        @Override
        public void setChanged() {
            super.setChanged();
            slotsChanged(this);
        }
    };
    private final ResultContainer grindstoneResultContainer = new ResultContainer();
    private final SimpleContainer smithingContainer = new SimpleContainer(4) { // 0: Template, 1: Base, 2: Addition, 3: Result
        @Override
        public void setChanged() {
            super.setChanged();
            slotsChanged(this);
        }
    };

    // Workstation Active State
    private ModuleType activeModule = ModuleType.NONE;
    private ModuleType lastActiveModule = ModuleType.NONE;
    private boolean workstationPanelOpen = false;

    // Smelter State
    private int smelterCookTime = 0;
    private int smelterCookDuration = 200;
    private int smelterBurnTime = 0;
    private int smelterMaxBurnTime = 0;

    // Brewing State
    private int brewingTime = 0;
    private int brewingFuel = 0;

    // Stonecutter State
    private final List<ItemStack> stonecutterRecipeResults = new ArrayList<>();
    private int selectedStonecutterRecipeIndex = -1;

    // Enchanting State
    private final int[] costs = new int[3];
    private final int[] enchantClue = new int[]{-1, -1, -1};
    private final int[] levelClue = new int[]{-1, -1, -1};

    // Anvil State
    private String anvilCustomName = "";
    private int anvilCost = 0;

    // Crafting Multiplier State (1x, 16x, 32x, 64x, 96x)
    private int craftMultiplier = 64;

    public int getCraftMultiplier() {
        return craftMultiplier;
    }

    public void setCraftMultiplier(int multiplier) {
        this.craftMultiplier = (multiplier <= 0) ? 1 : multiplier;
        if (isServer) {
            saveTerminalData();
            broadcastFullSync();
            this.broadcastChanges();
        }
    }

    public int getNextCraftMultiplier() {
        return switch (craftMultiplier) {
            case 1 -> 16;
            case 16 -> 32;
            case 32 -> 64;
            case 64 -> 96;
            default -> 1;
        };
    }

    // Client Security State
    private UUID clientOwnerUuid = null;
    private String clientOwnerName = "";
    private SecurityMode clientSecurityMode = SecurityMode.PUBLIC;
    private UUID clientLockedTeamId = null;
    private String clientLockedTeamName = "";
    private AccessRole clientTeamMemberRole = AccessRole.FULL_ACCESS;
    private AccessRole clientAllyRole = AccessRole.READ_ONLY;
    private boolean clientRespectFtbClaims = true;
    private boolean clientAllowExternalAutomation = false;
    private boolean clientFtbTeamsLoaded = false;
    private boolean clientFtbChunksLoaded = false;
    private AccessRole clientViewerAccessRole = AccessRole.OWNER;
    private final Map<UUID, AccessEntry> clientWhitelist = new java.util.LinkedHashMap<>();

    public UUID getClientOwnerUuid() { return clientOwnerUuid; }
    public String getClientOwnerName() { return clientOwnerName; }
    public SecurityMode getClientSecurityMode() { return clientSecurityMode; }
    public UUID getClientLockedTeamId() { return clientLockedTeamId; }
    public String getClientLockedTeamName() { return clientLockedTeamName; }
    public AccessRole getClientTeamMemberRole() { return clientTeamMemberRole; }
    public AccessRole getClientAllyRole() { return clientAllyRole; }
    public boolean isClientRespectFtbClaims() { return clientRespectFtbClaims; }
    public boolean isClientAllowExternalAutomation() { return clientAllowExternalAutomation; }
    public boolean isClientFtbTeamsLoaded() { return clientFtbTeamsLoaded; }
    public boolean isClientFtbChunksLoaded() { return clientFtbChunksLoaded; }
    public AccessRole getClientViewerAccessRole() { return clientViewerAccessRole; }
    public Map<UUID, AccessEntry> getClientWhitelist() { return java.util.Collections.unmodifiableMap(clientWhitelist); }

    public void updateClientWhitelistEntry(UUID uuid, AccessRole newRole) {
        if (uuid != null && clientWhitelist.containsKey(uuid)) {
            AccessEntry old = clientWhitelist.get(uuid);
            clientWhitelist.put(uuid, new AccessEntry(uuid, old.playerName(), newRole));
        }
    }

    public void removeClientWhitelistEntry(UUID uuid) {
        if (uuid != null) {
            clientWhitelist.remove(uuid);
        }
    }

    public AccessRole getEffectiveAccessRole() {
        TerminalBlockEntity be = getBlockEntity();
        if (be != null && player != null) {
            return be.getAccessRole(player);
        }
        if (this.isServer) {
            ItemStack liveStack = findLiveTerminalStack();
            if (!liveStack.isEmpty() && player != null) {
                return TerminalItem.getStandaloneAccessRole(liveStack, player);
            }
        }
        return clientViewerAccessRole != null ? clientViewerAccessRole : AccessRole.OWNER;
    }

    public boolean isModuleContainer(Container container) {
        return container == this.driveContainer
                || container == this.upgradeContainer
                || container == this.modularCardContainer
                || container == this.wirelessContainer
                || container == this.tradingHallContainer
                || container == this.farmChipContainer
                || container == this.ranchCardContainer
                || container == this.agricultureContainer
                || container == this.ranchCapsuleContainer
                || container == this.mobGrindModuleContainer
                || container == this.mobCanisterContainer;
    }

    // Autocrafting Target State & Queue State
    public record IngredientRequirement(ItemStack item, int count) {}
    private ItemStack selectedAutocraftTarget = ItemStack.EMPTY;
    private int autocraftOutputPerCraft = 1;
    private final List<IngredientRequirement> selectedAutocraftIngredients = new ArrayList<>();
    private final List<AutocraftEngine.SubCraftRule> availableSubCrafts = new ArrayList<>();

    // Autocrafting Plan Sync
    private int autocraftCount = 1;
    private boolean syncedCanCraft = false;
    private boolean syncedHasSubCrafts = false;
    private boolean syncedRequiresSmelter = false;
    private boolean syncedMissingFuel = false;
    private final Map<Item, Integer> syncedNeeded = new LinkedHashMap<>();
    private final Map<Item, Integer> syncedAvailable = new LinkedHashMap<>();
    private final Map<Item, Integer> syncedCraftable = new LinkedHashMap<>();

    // Autocrafting Queue & Active Job
    private final Queue<AutocraftEngine.AutocraftJob> autocraftQueue = new ArrayDeque<>();
    private AutocraftEngine.AutocraftJob activeAutocraftJob = null;
    private String autocraftClientStatus = "";

    // Consolidated Storage
    public static class StoredEntry {
        public final boolean isFluid;
        public final ItemStack itemPrototype;
        public final String fluidId;
        public final net.minecraft.core.component.DataComponentPatch fluidComponents;
        public long count;
        public UUID driveUUID;
        public long driveCount = 0;
        public long externalCount = 0;

        public StoredEntry(ItemStack itemPrototype, long count) {
            this(itemPrototype, count, null);
        }

        public StoredEntry(ItemStack itemPrototype, long count, UUID driveUUID) {
            this.isFluid = false;
            this.itemPrototype = itemPrototype.isEmpty() ? ItemStack.EMPTY : itemPrototype.copyWithCount(1);
            this.fluidId = "";
            this.fluidComponents = net.minecraft.core.component.DataComponentPatch.EMPTY;
            this.count = Math.max(0, count);
            this.driveUUID = driveUUID;
        }

        public StoredEntry(String fluidId, long amount) {
            this(fluidId, amount, null, net.minecraft.core.component.DataComponentPatch.EMPTY);
        }

        public StoredEntry(String fluidId, long amount, UUID driveUUID) {
            this(fluidId, amount, driveUUID, net.minecraft.core.component.DataComponentPatch.EMPTY);
        }

        public StoredEntry(String fluidId, long amount, UUID driveUUID, net.minecraft.core.component.DataComponentPatch fluidComponents) {
            this.isFluid = true;
            this.itemPrototype = ItemStack.EMPTY;
            this.fluidId = (fluidId == null) ? "minecraft:water" : fluidId;
            this.fluidComponents = (fluidComponents == null) ? net.minecraft.core.component.DataComponentPatch.EMPTY : fluidComponents;
            this.count = Math.max(0, amount);
            this.driveUUID = driveUUID;
        }

        public net.neoforged.neoforge.transfer.fluid.FluidResource toFluidResource() {
            if (!isFluid) return net.neoforged.neoforge.transfer.fluid.FluidResource.EMPTY;
            net.minecraft.world.level.material.Fluid fl = BuiltInRegistries.FLUID.get(Identifier.parse(fluidId))
                    .map(net.minecraft.core.Holder::value)
                    .orElse(Fluids.EMPTY);
            if (fl == Fluids.EMPTY && ("minecraft:milk".equals(fluidId) || "neoforge:milk".equals(fluidId))) {
                if (net.neoforged.neoforge.common.NeoForgeMod.MILK.isBound()) {
                    fl = net.neoforged.neoforge.common.NeoForgeMod.MILK.get();
                }
            }
            if (fl == Fluids.EMPTY) return net.neoforged.neoforge.transfer.fluid.FluidResource.EMPTY;
            return net.neoforged.neoforge.transfer.fluid.FluidResource.of(fl, fluidComponents);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof StoredEntry other)) return false;
            if (this.isFluid != other.isFluid) return false;
            if (this.isFluid) {
                return Objects.equals(this.fluidId, other.fluidId)
                        && Objects.equals(this.fluidComponents, other.fluidComponents);
            } else {
                return ItemStack.isSameItemSameComponents(this.itemPrototype, other.itemPrototype);
            }
        }

        @Override
        public int hashCode() {
            if (isFluid) {
                return Objects.hash(fluidId, fluidComponents);
            } else {
                return ItemStack.hashItemAndComponents(itemPrototype);
            }
        }

        public ItemStack getDisplayStack() {
            if (isFluid) {
                var fl = BuiltInRegistries.FLUID.get(Identifier.parse(fluidId)).map(net.minecraft.core.Holder::value).orElse(Fluids.EMPTY);
                var fs = fl.defaultFluidState();
                if (fs.is(FLUID_TAG_LAVA)) return new ItemStack(ModItems.LAVA_SOURCE.get());
                if (fs.is(FLUID_TAG_MILK)) return new ItemStack(ModItems.MILK_SOURCE.get());
                if (fs.is(FLUID_TAG_XP)) return new ItemStack(ModItems.XP_SOURCE.get());
                return new ItemStack(ModItems.WATER_SOURCE.get());
            }
            return itemPrototype.copy();
        }

        public String getMetadataHash(int slot) {
            if (count <= 0) return "";
            if (isFluid) {
                return slot + ":fluid:" + fluidId + ":" + fluidComponents.hashCode() + ":" + count;
            } else {
                return slot + ":item:" + ItemStack.hashItemAndComponents(itemPrototype) + ":" + count;
            }
        }
    }

    private final List<StoredEntry> activeEntries = new ArrayList<>();
    private final Map<Integer, CompoundTag> slotMetadataMap = new HashMap<>();

    private int totalStorageCapacity = 0;
    private int scrollRow = 0;
    private int revision = 0;

    // Slot Indices
    private int driveSlot0Index;
    private int driveSlot1Index;
    private int craftingResultSlotIndex;
    private int craftingGridStartIndex;
    private int playerInvStartIndex;
    private int hotbarStartIndex;
    private int upgradeStartIndex;

    // Module Slot Indices for quickMove
    private int smelterInputSlotIndex;
    private int smelterFuelSlotIndex;
    private int smelterOutputSlotIndex;

    private int brewingFuelSlotIndex;
    private int brewingIngredientSlotIndex;
    private int brewingPotionStartIndex;

    private int anvilSlot0Index;
    private int anvilSlot1Index;
    private int anvilResultSlotIndex;

    private int stonecutterInputSlotIndex;
    private int stonecutterResultSlotIndex;

    private int enchantingItemSlotIndex;
    private int enchantingLapisSlotIndex;

    private int cartographySlot0Index;
    private int cartographySlot1Index;
    private int cartographyResultSlotIndex;

    private int grindstoneSlot0Index;
    private int grindstoneSlot1Index;
    private int grindstoneResultSlotIndex;

    private int smithingTemplateSlotIndex;
    private int smithingBaseSlotIndex;
    private int smithingAdditionSlotIndex;
    private int smithingResultSlotIndex;

    // Client-side Constructor
    public TerminalMenu(int containerId, Inventory playerInventory, CompoundTag initialData) {
        this(ModMenuTypes.TERMINAL_MENU.get(), containerId, playerInventory, initialData, TerminalKind.BLOCK);
    }

    protected TerminalMenu(MenuType<?> menuType, int containerId, Inventory playerInventory, CompoundTag initialData, TerminalKind kind) {
        super(menuType, containerId);
        this.player = playerInventory.player;
        this.isServer = false;
        this.terminalStack = ItemStack.EMPTY;
        this.blockEntity = null;
        this.terminalKind = kind;
        this.isBlock = (kind == TerminalKind.BLOCK);
        this.isMekSuitTerminal = (kind == TerminalKind.MEK_SUIT);

        this.upgradeContainer = new SimpleContainer(UPGRADE_SLOTS_COUNT);
        this.modularCardContainer = new SimpleContainer(1);
        this.driveContainer = new SimpleContainer(2);
        this.wirelessContainer = new SimpleContainer(1);
        this.tradingHallContainer = new SimpleContainer(1);
        this.villagerPodContainer = new SimpleContainer(VILLAGER_POD_SLOTS);
        this.farmChipContainer = new SimpleContainer(1);
        this.agricultureContainer = new SimpleContainer(com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT) {
            @Override
            public void setChanged() {
                super.setChanged();
                slotsChanged(this);
            }
        };
        this.farmBoneMealContainer = new SimpleContainer(1);
        this.ranchCardContainer = new SimpleContainer(1) {
            @Override
            public void setChanged() {
                super.setChanged();
                slotsChanged(this);
            }
        };
        this.ranchCapsuleContainer = new SimpleContainer(TerminalBlockEntity.RANCH_SOCKETS_COUNT) {
            @Override
            public void setChanged() {
                super.setChanged();
                slotsChanged(this);
            }
        };
        this.mobGrindModuleContainer = new SimpleContainer(1) {
            @Override
            public void setChanged() {
                super.setChanged();
                slotsChanged(this);
            }
        };
        this.mobCanisterContainer = new SimpleContainer(1) {
            @Override
            public void setChanged() {
                super.setChanged();
                slotsChanged(this);
            }
        };

        if (initialData != null && !initialData.isEmpty()) {
            this.terminalHeight = TerminalHeight.fromOrdinal(initialData.getIntOr("TerminalHeight", 0));
            this.blockMagnetMode = initialData.getIntOr("BlockMagnetMode", 0);
            this.handheldMagnetMode = initialData.getIntOr("HandheldMagnetMode", initialData.getBooleanOr("MagnetPickupToTerminal", true) ? 0 : 1);
            this.suitMagnetMode = initialData.getIntOr("SuitMagnetMode", initialData.getBooleanOr("MagnetPickupToTerminal", true) ? 0 : 1);
            this.magnetPickupToTerminal = isBlock ? (blockMagnetMode == 0) : (isMekSuitTerminal ? (suitMagnetMode == 0) : (handheldMagnetMode == 0));
            this.craftMultiplier = initialData.getIntOr("CraftMultiplier", 64);
        }

        buildMenuSlots(playerInventory);
        this.addDataSlots(this.energyData);

        if (initialData != null && !initialData.isEmpty()) {
            applySyncData(initialData, initialData.getIntOr("TotalCapacity", 0));
        }

        TerminalSyncTask.register(this);
    }

    // Server-side Constructor (Handheld Item)
    public TerminalMenu(int containerId, Inventory playerInventory, ItemStack terminalStack) {
        this(ModMenuTypes.TERMINAL_MENU.get(), containerId, playerInventory, terminalStack,
                (terminalStack.getItem() instanceof AioMekArmorItem) ? TerminalKind.MEK_SUIT : TerminalKind.HANDHELD);
    }

    protected TerminalMenu(MenuType<?> menuType, int containerId, Inventory playerInventory, ItemStack terminalStack, TerminalKind kind) {
        super(menuType, containerId);
        this.player = playerInventory.player;
        this.isServer = true;
        this.terminalStack = terminalStack;
        this.blockEntity = null;
        this.terminalKind = kind;
        this.isBlock = false;
        this.isMekSuitTerminal = (kind == TerminalKind.MEK_SUIT);

        this.upgradeContainer = new SimpleContainer(UPGRADE_SLOTS_COUNT) {
            @Override
            public void setChanged() {
                super.setChanged();
                slotsChanged(this);
            }
        };
        this.modularCardContainer = new SimpleContainer(1) {
            @Override
            public void setChanged() {
                super.setChanged();
                slotsChanged(this);
            }
        };
        this.driveContainer = new SimpleContainer(2) {
            @Override
            public void setChanged() {
                super.setChanged();
                slotsChanged(this);
            }
        };
        this.wirelessContainer = new SimpleContainer(1) {
            @Override
            public void setChanged() {
                super.setChanged();
                slotsChanged(this);
            }
        };
        this.tradingHallContainer = new SimpleContainer(1) {
            @Override
            public void setChanged() {
                super.setChanged();
                slotsChanged(this);
            }
        };
        this.villagerPodContainer = new SimpleContainer(VILLAGER_POD_SLOTS) {
            @Override
            public void setChanged() {
                super.setChanged();
                slotsChanged(this);
            }
        };
        this.farmChipContainer = new SimpleContainer(1);
        this.agricultureContainer = new SimpleContainer(com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT) {
            @Override
            public void setChanged() {
                super.setChanged();
                slotsChanged(this);
            }
        };
        this.farmBoneMealContainer = new SimpleContainer(1);
        this.ranchCardContainer = new SimpleContainer(1) {
            @Override
            public void setChanged() {
                super.setChanged();
                slotsChanged(this);
            }
        };
        this.ranchCapsuleContainer = new SimpleContainer(TerminalBlockEntity.RANCH_SOCKETS_COUNT) {
            @Override
            public void setChanged() {
                super.setChanged();
                slotsChanged(this);
            }
        };
        this.mobGrindModuleContainer = new SimpleContainer(1) {
            @Override
            public void setChanged() {
                super.setChanged();
                slotsChanged(this);
            }
        };
        this.mobCanisterContainer = new SimpleContainer(1) {
            @Override
            public void setChanged() {
                super.setChanged();
                slotsChanged(this);
            }
        };

        loadTerminalData();
        checkWirelessConnection();
        buildMenuSlots(playerInventory);
        this.addDataSlots(this.energyData);
        refreshDrivesAndPopulate();

        TerminalSyncTask.register(this);
        broadcastFullSync();
    }

    // Server-side Constructor (World Block Terminal)
    public TerminalMenu(int containerId, Inventory playerInventory, com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity blockEntity) {
        super(ModMenuTypes.TERMINAL_MENU.get(), containerId);
        this.player = playerInventory.player;
        this.isServer = true;
        this.terminalStack = ItemStack.EMPTY;
        this.blockEntity = blockEntity;
        this.terminalKind = TerminalKind.BLOCK;
        this.isBlock = true;
        this.isMekSuitTerminal = false;

        // Direct container binding: slots point directly to the persistent BlockEntity containers in memory
        this.driveContainer = (blockEntity != null) ? blockEntity.getDriveContainer() : new SimpleContainer(2);
        this.upgradeContainer = (blockEntity != null) ? blockEntity.getUpgradeContainer() : new SimpleContainer(UPGRADE_SLOTS_COUNT);
        this.modularCardContainer = (blockEntity != null) ? blockEntity.getModularCardContainer() : new SimpleContainer(1);
        this.wirelessContainer = (blockEntity != null) ? blockEntity.getWirelessSlot() : new SimpleContainer(1);
        this.tradingHallContainer = (blockEntity != null) ? blockEntity.getTradingHallContainer() : new SimpleContainer(1);
        this.villagerPodContainer = (blockEntity != null) ? blockEntity.getVillagerPodContainer() : new SimpleContainer(VILLAGER_POD_SLOTS);
        this.farmChipContainer = (blockEntity != null) ? blockEntity.getFarmChipContainer() : new SimpleContainer(1);
        this.agricultureContainer = (blockEntity != null) ? blockEntity.getAgricultureContainer() : new SimpleContainer(com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT);
        this.farmBoneMealContainer = (blockEntity != null) ? blockEntity.getFarmBoneMealContainer() : new SimpleContainer(1);
        this.ranchCardContainer = (blockEntity != null) ? blockEntity.getRanchCardContainer() : new SimpleContainer(1);
        this.ranchCapsuleContainer = (blockEntity != null) ? blockEntity.getRanchCapsuleContainer() : new SimpleContainer(TerminalBlockEntity.RANCH_SOCKETS_COUNT);
        this.mobGrindModuleContainer = (blockEntity != null) ? blockEntity.getMobGrindModuleContainer() : new SimpleContainer(1);
        this.mobCanisterContainer = (blockEntity != null) ? blockEntity.getMobCanisterContainer() : new SimpleContainer(1);

        if (this.blockEntity != null) {
            this.activeLeftPanel = blockEntity.getActiveLeftPanel();
            this.blockEntity.registerOpenMenu(this);
        }

        loadTerminalData();
        buildMenuSlots(playerInventory);
        this.addDataSlots(this.energyData);
        refreshDrivesAndPopulate();

        TerminalSyncTask.register(this);
        broadcastFullSync();
    }

    private void checkWirelessConnection() {
        if (!isServer) return;
        ItemStack card = wirelessContainer.getItem(0);
        if (!card.isEmpty() && WirelessCardItem.isLinked(card)) {
            BlockPos pos = WirelessCardItem.getLinkedPos(card);
            ResourceKey<Level> dim = WirelessCardItem.getLinkedDimension(card);
            if (pos != null && dim != null && player.level().getServer() != null) {
                ServerLevel targetLevel = player.level().getServer().getLevel(dim);
                if (targetLevel != null) {
                    targetLevel.getChunkSource().getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, true);
                    if (targetLevel.getBlockEntity(pos) instanceof com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity be) {
                        this.remoteBlockEntity = be;
                        this.remoteBlockEntity.registerOpenMenu(this);
                    }
                }
            }
        }
    }

    public TerminalKind getTerminalKind() {
        return terminalKind;
    }

    public boolean isBlock() {
        return terminalKind == TerminalKind.BLOCK || isBlock;
    }

    public boolean isHandheldTerminal() {
        return terminalKind == TerminalKind.HANDHELD;
    }

    public boolean isMekSuitTerminal() {
        return terminalKind == TerminalKind.MEK_SUIT || isMekSuitTerminal;
    }

    public TerminalBlockEntity getBlockEntity() {
        return this.remoteBlockEntity != null ? this.remoteBlockEntity : this.blockEntity;
    }

    public ItemStack getTerminalStack() {
        return this.terminalStack;
    }

    public ItemStack findLiveTerminalStack() {
        if (this.terminalStack != null && !this.terminalStack.isEmpty()
                && (this.terminalStack.getItem() instanceof TerminalItem
                || this.terminalStack.getItem() instanceof com.cosmicchew.terminalmod.item.AioMekArmorItem)) {
            return this.terminalStack;
        }
        if (player != null) {
            ItemStack helmet = player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
            if (helmet.getItem() instanceof com.cosmicchew.terminalmod.item.AioMekArmorItem && this.terminalStack != null && this.terminalStack.getItem() instanceof com.cosmicchew.terminalmod.item.AioMekArmorItem) {
                return helmet;
            }
            ItemStack main = player.getMainHandItem();
            if (main.getItem() instanceof TerminalItem) return main;
            ItemStack off = player.getOffhandItem();
            if (off.getItem() instanceof TerminalItem) return off;
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                ItemStack invStack = player.getInventory().getItem(i);
                if (invStack.getItem() instanceof TerminalItem) return invStack;
            }
            if (net.neoforged.fml.ModList.get().isLoaded("curios")) {
                var curioOpt = com.cosmicchew.terminalmod.compat.CuriosCompat.findEquippedTerminal(player);
                if (curioOpt.isPresent()) return curioOpt.get();
            }
        }
        return ItemStack.EMPTY;
    }

    public Object getSyncLock() {
        return syncLock;
    }

    public boolean isMenuOpen() {
        return menuOpen;
    }

    public int getTotalStorageCapacity() {
        return totalStorageCapacity;
    }

    public int getScrollRow() {
        return scrollRow;
    }

    public int getRevision() {
        return revision;
    }

    public void incrementRevision() {
        this.revision++;
    }

    public static final int VISIBLE_ROWS = 4;
    public static final int VIEWPORT_SLOTS = COLUMNS * VISIBLE_ROWS;

    public int getVisibleRows() {
        return terminalHeight.getRows();
    }

    public int getViewportSlots() {
        return COLUMNS * getVisibleRows();
    }

    public TerminalHeight getTerminalHeight() {
        return terminalHeight;
    }

    public long getEnergyLong() {
        if (!isServer) {
            return clientEnergyLong;
        }
        if (isBlock) {
            return blockEntity != null ? blockEntity.getTotalEnergyStored() : 0L;
        } else {
            if (terminalStack.getItem() instanceof CreativeTerminalItem) {
                return 50_000L;
            }
            if (remoteBlockEntity != null) {
                return remoteBlockEntity.getTotalEnergyStored();
            }
            if (terminalStack.getItem() instanceof com.cosmicchew.terminalmod.item.AioMekArmorItem) {
                return (long) com.cosmicchew.terminalmod.item.AioMekArmorItem.getStoredEnergy(terminalStack);
            }
            return (long) TerminalItem.getEnergy(terminalStack);
        }
    }

    public long getMaxEnergyLong() {
        if (!isServer) {
            return clientMaxEnergyLong;
        }
        if (isBlock) {
            return blockEntity != null ? blockEntity.getTotalEnergyCapacity() : (long) com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.MAX_ENERGY;
        } else {
            if (remoteBlockEntity != null) {
                return remoteBlockEntity.getTotalEnergyCapacity();
            }
            if (terminalStack.getItem() instanceof com.cosmicchew.terminalmod.item.AioMekArmorItem) {
                return (long) com.cosmicchew.terminalmod.item.AioMekArmorItem.MAX_ENERGY;
            }
            return (long) TerminalItem.MAX_ENERGY;
        }
    }

    public int getEnergy() {
        return (int) Math.min(Integer.MAX_VALUE, getEnergyLong());
    }

    public int getMaxEnergy() {
        return (int) Math.min(Integer.MAX_VALUE, getMaxEnergyLong());
    }

    public boolean hasPower() {
        if (!isServer) {
            return getEnergyLong() > 0;
        }
        if (terminalStack.getItem() instanceof CreativeTerminalItem) {
            return true;
        }
        return getEnergyLong() > 0;
    }

    public void consumeActionEnergy(int amount) {
        if (!isServer || amount <= 0) return;
        if (terminalStack.getItem() instanceof CreativeTerminalItem) return;

        if (isBlock) {
            if (blockEntity != null) {
                blockEntity.consumeEnergy(amount);
            }
        } else {
            if (remoteBlockEntity != null) {
                remoteBlockEntity.consumeEnergy(amount);
            } else if (terminalStack.getItem() instanceof com.cosmicchew.terminalmod.item.AioMekArmorItem) {
                com.cosmicchew.terminalmod.item.AioMekArmorItem.consumeEnergy(terminalStack, amount);
            } else {
                TerminalItem.consumeEnergy(terminalStack, amount);
            }
        }
    }

    public int getBlockMagnetMode() {
        return blockMagnetMode;
    }

    public void setBlockMagnetMode(int mode) {
        this.blockMagnetMode = (mode == 1) ? 1 : 0;
        this.magnetPickupToTerminal = (this.blockMagnetMode == 0);
        if (this.blockEntity != null) {
            this.blockEntity.setBlockMagnetMode(this.blockMagnetMode);
        }
        if (isServer) {
            saveTerminalData();
            broadcastFullSync();
            this.broadcastChanges();
        }
    }

    public int getHandheldMagnetMode() {
        return handheldMagnetMode;
    }

    public void setHandheldMagnetMode(int mode) {
        this.handheldMagnetMode = (mode >= 0 && mode <= 2) ? mode : 0;
        this.magnetPickupToTerminal = (this.handheldMagnetMode == 0);
        if (isServer) {
            saveTerminalData();
            broadcastFullSync();
            this.broadcastChanges();
        }
    }

    public int getSuitMagnetMode() {
        return suitMagnetMode;
    }

    public void setSuitMagnetMode(int mode) {
        this.suitMagnetMode = (mode >= 0 && mode <= 2) ? mode : 0;
        this.magnetPickupToTerminal = (this.suitMagnetMode == 0);
        if (isServer) {
            saveTerminalData();
            broadcastFullSync();
            this.broadcastChanges();
        }
    }

    public int getMagnetMode() {
        if (isBlock()) return blockMagnetMode;
        if (isMekSuitTerminal()) return suitMagnetMode;
        return handheldMagnetMode;
    }

    public void setMagnetMode(int mode) {
        if (isBlock()) {
            setBlockMagnetMode(mode);
        } else if (isMekSuitTerminal()) {
            setSuitMagnetMode(mode);
        } else {
            setHandheldMagnetMode(mode);
        }
    }

    public boolean isMagnetPickupToTerminal() {
        if (isBlock()) return blockMagnetMode == 0;
        if (isMekSuitTerminal()) return suitMagnetMode == 0;
        return handheldMagnetMode == 0;
    }

    public void setMagnetPickupToTerminal(boolean enabled) {
        if (isBlock()) {
            setBlockMagnetMode(enabled ? 0 : 1);
        } else if (isMekSuitTerminal()) {
            setSuitMagnetMode(enabled ? 0 : 1);
        } else {
            setHandheldMagnetMode(enabled ? 0 : 1);
        }
    }

    public void setTerminalHeight(TerminalHeight height) {
        this.terminalHeight = height;
        updateSlotPositions();
        if (isServer) {
            saveTerminalData();
            broadcastFullSync();
            this.broadcastChanges();
        }
    }

    public static void setSlotCoordinates(Slot slot, int x, int y) {
        slot.x = x;
        slot.y = y;
    }

    public void updateSlotPositions() {
        int offsetY = (this.terminalHeight.getRows() - 4) * 18;

        // Upgrade slots (12 slots in 2 rows of 6 centered in 220px left panel)
        if (this.upgradeStartIndex >= 0 && this.upgradeStartIndex + UPGRADE_SLOTS_COUNT <= this.slots.size()) {
            boolean upgradesOpen = (this.activeLeftPanel == LeftPanel.UPGRADES && hasModularCard());
            for (int i = 0; i < UPGRADE_SLOTS_COUNT; i++) {
                Slot slot = this.slots.get(this.upgradeStartIndex + i);
                if (upgradesOpen) {
                    setSlotCoordinates(slot, LEFT_PANEL_REL_X + 56 + (i % 6) * 18, 54 + (i / 6) * 20);
                } else {
                    setSlotCoordinates(slot, -9999, -9999);
                }
            }
        }

        // Modular Card slot (external left rail at x: -19, y: 22)
        if (this.modularCardSlotIndex >= 0 && this.modularCardSlotIndex < this.slots.size()) {
            Slot slot = this.slots.get(this.modularCardSlotIndex);
            setSlotCoordinates(slot, -19, 22);
        }

        // Trading Hall chip slot (external left rail at x: -19, y: 44)
        if (this.tradingHallSlotIndex >= 0 && this.tradingHallSlotIndex < this.slots.size()) {
            Slot slot = this.slots.get(this.tradingHallSlotIndex);
            setSlotCoordinates(slot, -19, 44);
        }

        // Modular Farm & Forest chip slot (external left rail at x: -19, y: 66)
        if (this.farmChipSlotIndex >= 0 && this.farmChipSlotIndex < this.slots.size()) {
            Slot slot = this.slots.get(this.farmChipSlotIndex);
            setSlotCoordinates(slot, -19, 66);
        }

        // Modular Ranching Card slot (external left rail at x: -19, y: 88)
        if (this.ranchCardSlotIndex >= 0 && this.ranchCardSlotIndex < this.slots.size()) {
            Slot slot = this.slots.get(this.ranchCardSlotIndex);
            setSlotCoordinates(slot, -19, 88);
        }

        // Mob Grind Module slot (external left rail at x: -19, y: 110)
        if (this.mobGrindModuleSlotIndex >= 0 && this.mobGrindModuleSlotIndex < this.slots.size()) {
            Slot slot = this.slots.get(this.mobGrindModuleSlotIndex);
            setSlotCoordinates(slot, -19, 110);
        }

        // Mob Canister slot (inside Mob Grinder Left-Rail UI at LEFT_PANEL_REL_X + 101, 68)
        if (this.mobCanisterSlotIndex >= 0 && this.mobCanisterSlotIndex < this.slots.size()) {
            Slot slot = this.slots.get(this.mobCanisterSlotIndex);
            boolean grinderOpen = (this.activeLeftPanel == LeftPanel.MOB_GRINDER && hasMobGrindModule());
            if (grinderOpen) {
                setSlotCoordinates(slot, LEFT_PANEL_REL_X + 101, 68);
            } else {
                setSlotCoordinates(slot, -9999, -9999);
            }
        }

        // Modular Husbandry Animal Capsule slots (4 bays on right rail when LeftPanel.RANCHING is active)
        boolean ranchOpen = (this.activeLeftPanel == LeftPanel.RANCHING && hasModularRanchingCard());
        if (this.ranchCapsulesStartIndex >= 0 && this.ranchCapsulesStartIndex + TerminalBlockEntity.RANCH_SOCKETS_COUNT <= this.slots.size()) {
            for (int i = 0; i < TerminalBlockEntity.RANCH_SOCKETS_COUNT; i++) {
                Slot slot = this.slots.get(this.ranchCapsulesStartIndex + i);
                if (ranchOpen) {
                    setSlotCoordinates(slot, RIGHT_PANEL_REL_X + 16, 46 + i * 46);
                } else {
                    setSlotCoordinates(slot, -10000, -10000);
                }
            }
        }

        // Header slots: Wireless (x: 154, y: 3), Drive 0 (x: 174, y: 3), Drive 1 (x: 194, y: 3)
        if (this.wirelessSlotIndex >= 0 && this.wirelessSlotIndex < this.slots.size()) {
            setSlotCoordinates(this.slots.get(this.wirelessSlotIndex), 154, 3);
        }
        if (this.driveSlot0Index >= 0 && this.driveSlot0Index < this.slots.size()) {
            setSlotCoordinates(this.slots.get(this.driveSlot0Index), 174, 3);
        }
        if (this.driveSlot1Index >= 0 && this.driveSlot1Index < this.slots.size()) {
            setSlotCoordinates(this.slots.get(this.driveSlot1Index), 194, 3);
        }

        // Villager Pod slots (8 stalls x 2 slots: capsule and workstation)
        // Only active stall's 2 slots are positioned on screen when stall is open; otherwise all parked at (-9999, -9999)
        if (this.villagerPodsStartIndex >= 0 && this.villagerPodsStartIndex + VILLAGER_POD_SLOTS <= this.slots.size()) {
            boolean tradingStallOpen = (this.activeLeftPanel == LeftPanel.TRADING_HALL && this.activeTradingStallIndex >= 0 && this.activeTradingStallIndex < STALL_COUNT);
            for (int s = 0; s < STALL_COUNT; s++) {
                Slot capSlot = this.slots.get(this.villagerPodsStartIndex + s * 2);
                Slot wsSlot = this.slots.get(this.villagerPodsStartIndex + s * 2 + 1);
                if (tradingStallOpen && s == this.activeTradingStallIndex) {
                    setSlotCoordinates(capSlot, LEFT_PANEL_REL_X + 44, 28);
                    setSlotCoordinates(wsSlot, LEFT_PANEL_REL_X + 158, 28);
                } else {
                    setSlotCoordinates(capSlot, -9999, -9999);
                    setSlotCoordinates(wsSlot, -9999, -9999);
                }
            }
        }

        // Modular Farm & Forest slots (Bone meal slot and 81 grid slots)
        boolean rightFarmOpen = isWorkstationPanelOpen() && this.activeRightFarmType != null;
        boolean leftFarmOpen = (this.activeLeftPanel == LeftPanel.FARM && hasFarmChip() && !hasModularHarvestCard());

        int bmX = -10000;
        int bmY = -10000;
        if (rightFarmOpen) {
            bmX = RIGHT_PANEL_REL_X + 166;
            bmY = 22;
        } else if (leftFarmOpen) {
            bmX = LEFT_PANEL_REL_X + 166;
            bmY = 22;
        }

        if (this.farmBoneMealSlotIndex >= 0 && this.farmBoneMealSlotIndex < this.slots.size()) {
            Slot slot = this.slots.get(this.farmBoneMealSlotIndex);
            setSlotCoordinates(slot, bmX, bmY);
        }
        if (this.farmGridStartIndex >= 0 && this.farmGridStartIndex + TerminalBlockEntity.FARM_GRID_SIZE <= this.slots.size()) {
            for (int r = 0; r < 9; r++) {
                for (int c = 0; c < 9; c++) {
                    int idx = c + r * 9;
                    Slot slot = this.slots.get(this.farmGridStartIndex + idx);
                    if (rightFarmOpen) {
                        setSlotCoordinates(slot, RIGHT_PANEL_REL_X + 29 + c * 18, 46 + r * 18);
                    } else if (leftFarmOpen) {
                        setSlotCoordinates(slot, LEFT_PANEL_REL_X + 29 + c * 18, 46 + r * 18);
                    } else {
                        setSlotCoordinates(slot, -10000, -10000);
                    }
                }
            }
        }

        // Modular Agriculture Sockets (29 Slots: 4 rows of 8 at LEFT_PANEL_REL_X + 38 + (i % 8)*18, 52 + (i / 8)*18)
        boolean agOpen = (this.activeLeftPanel == LeftPanel.FARM && hasModularHarvestCard());
        if (this.agricultureStartIndex >= 0 && this.agricultureStartIndex + com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT <= this.slots.size()) {
            for (int i = 0; i < com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT; i++) {
                Slot slot = this.slots.get(this.agricultureStartIndex + i);
                if (agOpen) {
                    setSlotCoordinates(slot, LEFT_PANEL_REL_X + 38 + (i % 8) * 18, 52 + (i / 8) * 18);
                } else {
                    setSlotCoordinates(slot, -10000, -10000);
                }
            }
        }

        // 3. Integrated 3x3 Crafting Grid (centered in 216px chassis: x = 90..142)
        if (this.craftingGridStartIndex >= 0 && this.craftingGridStartIndex + 9 <= this.slots.size()) {
            for (int r = 0; r < 3; ++r) {
                for (int c = 0; c < 3; ++c) {
                    Slot slot = this.slots.get(this.craftingGridStartIndex + c + r * 3);
                    setSlotCoordinates(slot, 90 + c * 18, 108 + offsetY + r * 18);
                }
            }
        }

        // Crafting Result Slot (x: 167, y: 122 + offsetY)
        if (this.craftingResultSlotIndex >= 0 && this.craftingResultSlotIndex < this.slots.size()) {
            Slot resSlot = this.slots.get(this.craftingResultSlotIndex);
            setSlotCoordinates(resSlot, 167, 122 + offsetY);
        }

        // 4. Player Inventory (3 rows x 9 cols, centered in 216px chassis: x = 28..188)
        if (this.playerInvStartIndex >= 0 && this.playerInvStartIndex + 27 <= this.slots.size()) {
            for (int r = 0; r < 3; ++r) {
                for (int c = 0; c < 9; ++c) {
                    Slot slot = this.slots.get(this.playerInvStartIndex + c + r * 9);
                    setSlotCoordinates(slot, 28 + c * 18, 176 + offsetY + r * 18);
                }
            }
        }

        // 5. Hotbar (1 row x 9 cols, centered in 216px chassis: x = 28..188)
        if (this.hotbarStartIndex >= 0 && this.hotbarStartIndex + 9 <= this.slots.size()) {
            for (int c = 0; c < 9; ++c) {
                Slot slot = this.slots.get(this.hotbarStartIndex + c);
                setSlotCoordinates(slot, 28 + c * 18, 234 + offsetY);
            }
        }

        // 6. Workstation Module Slots (only interactive when their specific module is active)
        boolean smelterActive = (this.activeModule == ModuleType.SMELTER);
        if (smelterInputSlotIndex >= 0 && smelterInputSlotIndex < this.slots.size()) {
            setSlotCoordinates(this.slots.get(smelterInputSlotIndex), smelterActive ? RIGHT_PANEL_REL_X + 58 : -9999, smelterActive ? 39 : -9999);
        }
        if (smelterFuelSlotIndex >= 0 && smelterFuelSlotIndex < this.slots.size()) {
            setSlotCoordinates(this.slots.get(smelterFuelSlotIndex), smelterActive ? RIGHT_PANEL_REL_X + 58 : -9999, smelterActive ? 75 : -9999);
        }
        if (smelterOutputSlotIndex >= 0 && smelterOutputSlotIndex < this.slots.size()) {
            setSlotCoordinates(this.slots.get(smelterOutputSlotIndex), smelterActive ? RIGHT_PANEL_REL_X + 118 : -9999, smelterActive ? 57 : -9999);
        }

        boolean brewingActive = (this.activeModule == ModuleType.BREWING);
        if (brewingFuelSlotIndex >= 0 && brewingFuelSlotIndex < this.slots.size()) {
            setSlotCoordinates(this.slots.get(brewingFuelSlotIndex), brewingActive ? RIGHT_PANEL_REL_X + 19 : -9999, brewingActive ? 39 : -9999);
        }
        if (brewingIngredientSlotIndex >= 0 && brewingIngredientSlotIndex < this.slots.size()) {
            setSlotCoordinates(this.slots.get(brewingIngredientSlotIndex), brewingActive ? RIGHT_PANEL_REL_X + 81 : -9999, brewingActive ? 39 : -9999);
        }
        if (brewingPotionStartIndex >= 0 && brewingPotionStartIndex + 3 <= this.slots.size()) {
            setSlotCoordinates(this.slots.get(brewingPotionStartIndex), brewingActive ? RIGHT_PANEL_REL_X + 58 : -9999, brewingActive ? 73 : -9999);
            setSlotCoordinates(this.slots.get(brewingPotionStartIndex + 1), brewingActive ? RIGHT_PANEL_REL_X + 81 : -9999, brewingActive ? 80 : -9999);
            setSlotCoordinates(this.slots.get(brewingPotionStartIndex + 2), brewingActive ? RIGHT_PANEL_REL_X + 104 : -9999, brewingActive ? 73 : -9999);
        }

        boolean anvilActive = (this.activeModule == ModuleType.ANVIL);
        if (anvilSlot0Index >= 0 && anvilSlot0Index < this.slots.size()) {
            setSlotCoordinates(this.slots.get(anvilSlot0Index), anvilActive ? RIGHT_PANEL_REL_X + 29 : -9999, anvilActive ? 69 : -9999);
        }
        if (anvilSlot1Index >= 0 && anvilSlot1Index < this.slots.size()) {
            setSlotCoordinates(this.slots.get(anvilSlot1Index), anvilActive ? RIGHT_PANEL_REL_X + 78 : -9999, anvilActive ? 69 : -9999);
        }
        if (anvilResultSlotIndex >= 0 && anvilResultSlotIndex < this.slots.size()) {
            setSlotCoordinates(this.slots.get(anvilResultSlotIndex), anvilActive ? RIGHT_PANEL_REL_X + 136 : -9999, anvilActive ? 69 : -9999);
        }

        boolean stonecutterActive = (this.activeModule == ModuleType.STONECUTTER);
        if (stonecutterInputSlotIndex >= 0 && stonecutterInputSlotIndex < this.slots.size()) {
            setSlotCoordinates(this.slots.get(stonecutterInputSlotIndex), stonecutterActive ? RIGHT_PANEL_REL_X + 14 : -9999, stonecutterActive ? 55 : -9999);
        }
        if (stonecutterResultSlotIndex >= 0 && stonecutterResultSlotIndex < this.slots.size()) {
            setSlotCoordinates(this.slots.get(stonecutterResultSlotIndex), stonecutterActive ? RIGHT_PANEL_REL_X + 144 : -9999, stonecutterActive ? 55 : -9999);
        }

        boolean enchantingActive = (this.activeModule == ModuleType.ENCHANTING);
        if (enchantingItemSlotIndex >= 0 && enchantingItemSlotIndex < this.slots.size()) {
            setSlotCoordinates(this.slots.get(enchantingItemSlotIndex), enchantingActive ? RIGHT_PANEL_REL_X + 17 : -9999, enchantingActive ? 69 : -9999);
        }
        if (enchantingLapisSlotIndex >= 0 && enchantingLapisSlotIndex < this.slots.size()) {
            setSlotCoordinates(this.slots.get(enchantingLapisSlotIndex), enchantingActive ? RIGHT_PANEL_REL_X + 37 : -9999, enchantingActive ? 69 : -9999);
        }

        boolean cartographyActive = (this.activeModule == ModuleType.CARTOGRAPHY);
        if (cartographySlot0Index >= 0 && cartographySlot0Index < this.slots.size()) {
            setSlotCoordinates(this.slots.get(cartographySlot0Index), cartographyActive ? RIGHT_PANEL_REL_X + 28 : -9999, cartographyActive ? 55 : -9999);
        }
        if (cartographySlot1Index >= 0 && cartographySlot1Index < this.slots.size()) {
            setSlotCoordinates(this.slots.get(cartographySlot1Index), cartographyActive ? RIGHT_PANEL_REL_X + 68 : -9999, cartographyActive ? 55 : -9999);
        }
        if (cartographyResultSlotIndex >= 0 && cartographyResultSlotIndex < this.slots.size()) {
            setSlotCoordinates(this.slots.get(cartographyResultSlotIndex), cartographyActive ? RIGHT_PANEL_REL_X + 128 : -9999, cartographyActive ? 55 : -9999);
        }

        boolean grindstoneActive = (this.activeModule == ModuleType.GRINDSTONE);
        if (grindstoneSlot0Index >= 0 && grindstoneSlot0Index < this.slots.size()) {
            setSlotCoordinates(this.slots.get(grindstoneSlot0Index), grindstoneActive ? RIGHT_PANEL_REL_X + 44 : -9999, grindstoneActive ? 44 : -9999);
        }
        if (grindstoneSlot1Index >= 0 && grindstoneSlot1Index < this.slots.size()) {
            setSlotCoordinates(this.slots.get(grindstoneSlot1Index), grindstoneActive ? RIGHT_PANEL_REL_X + 44 : -9999, grindstoneActive ? 68 : -9999);
        }
        if (grindstoneResultSlotIndex >= 0 && grindstoneResultSlotIndex < this.slots.size()) {
            setSlotCoordinates(this.slots.get(grindstoneResultSlotIndex), grindstoneActive ? RIGHT_PANEL_REL_X + 110 : -9999, grindstoneActive ? 54 : -9999);
        }

        boolean smithingActive = (this.activeModule == ModuleType.SMITHING);
        if (smithingTemplateSlotIndex >= 0 && smithingTemplateSlotIndex < this.slots.size()) {
            setSlotCoordinates(this.slots.get(smithingTemplateSlotIndex), smithingActive ? RIGHT_PANEL_REL_X + 20 : -9999, smithingActive ? 55 : -9999);
        }
        if (smithingBaseSlotIndex >= 0 && smithingBaseSlotIndex < this.slots.size()) {
            setSlotCoordinates(this.slots.get(smithingBaseSlotIndex), smithingActive ? RIGHT_PANEL_REL_X + 48 : -9999, smithingActive ? 55 : -9999);
        }
        if (smithingAdditionSlotIndex >= 0 && smithingAdditionSlotIndex < this.slots.size()) {
            setSlotCoordinates(this.slots.get(smithingAdditionSlotIndex), smithingActive ? RIGHT_PANEL_REL_X + 76 : -9999, smithingActive ? 55 : -9999);
        }
        if (smithingResultSlotIndex >= 0 && smithingResultSlotIndex < this.slots.size()) {
            setSlotCoordinates(this.slots.get(smithingResultSlotIndex), smithingActive ? RIGHT_PANEL_REL_X + 132 : -9999, smithingActive ? 55 : -9999);
        }
    }

    public SimpleContainer getWirelessSlot() {
        return wirelessContainer;
    }

    public boolean isWirelessLinked() {
        if (this.blockEntity != null) {
            return this.blockEntity.isWirelessLinked();
        }
        if (this.remoteBlockEntity != null) {
            return true;
        }
        ItemStack card = wirelessContainer.getItem(0);
        if (!card.isEmpty() && WirelessCardItem.isLinked(card)) {
            return true;
        }
        return this.wirelessLinked;
    }

    public void setScrollRow(int row) {
        this.scrollRow = Mth.clamp(row, 0, getMaxScrollRows());
    }

    public int getMaxScrollRows() {
        int totalRows = (totalStorageCapacity + COLUMNS - 1) / COLUMNS;
        return Math.max(0, totalRows - getVisibleRows());
    }

    public SimpleContainer getDriveContainer() {
        return driveContainer;
    }

    public SimpleContainer getUpgradeContainer() {
        return upgradeContainer;
    }

    public SimpleContainer getCartographyContainer() {
        return cartographyContainer;
    }

    public SimpleContainer getSmithingContainer() {
        return smithingContainer;
    }

    public SimpleContainer getAnvilContainer() {
        return anvilContainer;
    }

    public SimpleContainer getEnchantingContainer() {
        return enchantingContainer;
    }

    public SimpleContainer getStonecutterContainer() {
        return stonecutterContainer;
    }

    public SimpleContainer getSmelterContainer() {
        return smelterContainer;
    }

    public SimpleContainer getBrewingContainer() {
        return brewingContainer;
    }

    public List<StoredEntry> getActiveEntries() {
        return activeEntries;
    }

    public Map<Integer, CompoundTag> getSlotMetadataMap() {
        return slotMetadataMap;
    }

    private boolean hasItemDriveSynced = false;
    private boolean hasFluidDriveSynced = false;

    public boolean hasNetworkItemDrive() {
        TerminalBlockEntity targetBe = this.remoteBlockEntity != null ? this.remoteBlockEntity : this.blockEntity;
        if (targetBe != null) {
            return targetBe.hasNetworkItemDrive();
        }
        for (int i = 0; i < 2; i++) {
            if (!this.driveContainer.getItem(i).isEmpty() && this.driveContainer.getItem(i).getItem() instanceof ItemDiskDriveItem) {
                return true;
            }
        }
        return this.hasItemDriveSynced;
    }

    public boolean hasNetworkFluidDrive() {
        TerminalBlockEntity targetBe = this.remoteBlockEntity != null ? this.remoteBlockEntity : this.blockEntity;
        if (targetBe != null) {
            return targetBe.hasNetworkFluidDrive();
        }
        for (int i = 0; i < 2; i++) {
            if (!this.driveContainer.getItem(i).isEmpty() && this.driveContainer.getItem(i).getItem() instanceof FluidDiskDriveItem) {
                return true;
            }
        }
        return this.hasFluidDriveSynced;
    }

    public boolean hasNetworkPowerDrive() {
        TerminalBlockEntity targetBe = this.remoteBlockEntity != null ? this.remoteBlockEntity : this.blockEntity;
        if (targetBe != null) {
            return targetBe.hasNetworkPowerDrive();
        }
        for (int i = 0; i < 2; i++) {
            if (!this.driveContainer.getItem(i).isEmpty() && this.driveContainer.getItem(i).getItem() instanceof com.cosmicchew.terminalmod.item.PowerBankDriveItem) {
                return true;
            }
        }
        return false;
    }

    public boolean hasAnyStorageDrive() {
        return hasNetworkItemDrive() || hasNetworkFluidDrive() || hasNetworkPowerDrive();
    }

    public boolean hasInsertedDrive() {
        if (isWirelessLinked()) {
            return true;
        }
        TerminalBlockEntity targetBe = this.remoteBlockEntity != null ? this.remoteBlockEntity : this.blockEntity;
        if (targetBe != null) {
            return targetBe.hasAnyStorageDrive() || targetBe.hasStorageAvailable();
        }
        if (hasAnyStorageDrive()) {
            return true;
        }
        if (!driveContainer.getItem(0).isEmpty() || !driveContainer.getItem(1).isEmpty()) {
            return true;
        }
        return this.hasItemDriveSynced || this.hasFluidDriveSynced;
    }

    public boolean hasInstalledItemDrive() {
        return hasNetworkItemDrive();
    }

    public boolean hasInstalledFluidDrive() {
        return hasNetworkFluidDrive();
    }

    public boolean hasItemDrive() {
        return hasNetworkItemDrive();
    }

    public boolean hasFluidDrive() {
        return hasNetworkFluidDrive();
    }

    public ModuleType getActiveModule() {
        return activeModule;
    }

    public AutocraftEngine.AutocraftJob getActiveAutocraftJob() {
        return activeAutocraftJob;
    }

    public String getAutocraftStatusText() {
        if (activeAutocraftJob != null) {
            return activeAutocraftJob.getStatusText();
        }
        return autocraftClientStatus;
    }

    public List<AutocraftEngine.SubCraftRule> getAvailableSubCrafts() {
        return availableSubCrafts;
    }

    public void setAutocraftCount(int count) {
        this.autocraftCount = Math.clamp(count, 1, 10000);
        if (isServer) {
            broadcastFullSync();
            this.broadcastChanges();
        }
    }

    public int getAutocraftCount() {
        return autocraftCount;
    }

    public boolean isAutocraftRequiresSmelter() {
        return syncedRequiresSmelter;
    }

    public boolean isAutocraftMissingFuel() {
        return syncedMissingFuel;
    }

    public boolean hasSmelterFuelAvailable() {
        if (this.smelterBurnTime > 0) return true;
        ItemStack fuelInSmelter = this.smelterContainer.getItem(1);
        if (!fuelInSmelter.isEmpty()) {
            if (player.level() instanceof ServerLevel serverLevel) {
                if (serverLevel.fuelValues().isFuel(fuelInSmelter)) return true;
            } else {
                return true;
            }
        }
        if (player.level() instanceof ServerLevel serverLevel) {
            synchronized (syncLock) {
                for (StoredEntry entry : activeEntries) {
                    if (!entry.isFluid && !entry.itemPrototype.isEmpty()) {
                        if (serverLevel.fuelValues().isFuel(entry.itemPrototype)) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    public ItemStack extractFuelItemFromStorage() {
        if (!(player.level() instanceof ServerLevel serverLevel)) return ItemStack.EMPTY;
        synchronized (syncLock) {
            for (int i = activeEntries.size() - 1; i >= 0; i--) {
                StoredEntry entry = activeEntries.get(i);
                if (!entry.isFluid && !entry.itemPrototype.isEmpty()) {
                    if (serverLevel.fuelValues().isFuel(entry.itemPrototype)) {
                        ItemStack fuel = entry.itemPrototype.copyWithCount(1);
                        entry.count--;
                        if (entry.count <= 0) {
                            activeEntries.remove(i);
                        }
                        return fuel;
                    }
                }
            }
        }
        return ItemStack.EMPTY;
    }

    public void engageSmelterForAutocraft(int itemCount) {
        if (!isServer) return;
        int burnTicksNeeded = 200 * itemCount;
        while (this.smelterBurnTime < burnTicksNeeded) {
            ItemStack fuelInSmelter = this.smelterContainer.getItem(1);
            if (!fuelInSmelter.isEmpty() && player.level() instanceof ServerLevel sl && sl.fuelValues().isFuel(fuelInSmelter)) {
                int duration = sl.fuelValues().burnDuration(fuelInSmelter);
                this.smelterBurnTime += duration;
                this.smelterMaxBurnTime = Math.max(this.smelterMaxBurnTime, this.smelterBurnTime);
                if (fuelInSmelter.is(Items.LAVA_BUCKET)) {
                    this.smelterContainer.setItem(1, new ItemStack(Items.BUCKET));
                } else {
                    fuelInSmelter.shrink(1);
                }
            } else {
                ItemStack fuelFromStorage = extractFuelItemFromStorage();
                if (!fuelFromStorage.isEmpty() && player.level() instanceof ServerLevel sl) {
                    int duration = sl.fuelValues().burnDuration(fuelFromStorage);
                    this.smelterBurnTime += duration;
                    this.smelterMaxBurnTime = Math.max(this.smelterMaxBurnTime, this.smelterBurnTime);
                    if (fuelFromStorage.is(Items.LAVA_BUCKET)) {
                        depositItemFromExternal(new ItemStack(Items.BUCKET));
                    }
                } else {
                    break;
                }
            }
        }
        this.smelterBurnTime = Math.max(0, this.smelterBurnTime - burnTicksNeeded);
    }

    public int getSmelterCookTime() {
        return smelterCookTime;
    }

    public int getSmelterCookDuration() {
        return smelterCookDuration;
    }

    public int getSmelterBurnTime() {
        return smelterBurnTime;
    }

    public int getSmelterMaxBurnTime() {
        return smelterMaxBurnTime;
    }

    public int getBrewingTime() {
        return brewingTime;
    }

    public int getBrewingFuel() {
        return brewingFuel;
    }

    public List<ItemStack> getStonecutterRecipeResults() {
        return stonecutterRecipeResults;
    }

    public int getSelectedStonecutterRecipeIndex() {
        return selectedStonecutterRecipeIndex;
    }

    public int getEnchantCost(int row) {
        return (row >= 0 && row < 3) ? costs[row] : 0;
    }

    public int getEnchantClue(int row) {
        return (row >= 0 && row < 3) ? enchantClue[row] : -1;
    }

    public int getLevelClue(int row) {
        return (row >= 0 && row < 3) ? levelClue[row] : -1;
    }

    public int getAnvilCost() {
        return anvilCost;
    }

    public String getAnvilCustomName() {
        return anvilCustomName;
    }

    public ItemStack getSelectedAutocraftTarget() {
        return selectedAutocraftTarget;
    }

    public ItemStack getCraftingResult() {
        return resultSlots.getItem(0);
    }

    public int getAutocraftOutputPerCraft() {
        return autocraftOutputPerCraft;
    }

    public List<IngredientRequirement> getSelectedAutocraftIngredients() {
        return selectedAutocraftIngredients;
    }

    public boolean hasUpgrade(UpgradeType type) {
        if (type == null) return true;
        for (int i = 0; i < UPGRADE_SLOTS_COUNT; i++) {
            ItemStack stack = upgradeContainer.getItem(i);
            if (stack.getItem() instanceof UpgradeCardItem card && card.getUpgradeType() == type) {
                return true;
            }
        }
        return false;
    }

    public boolean isModuleActive(ModuleType mod) {
        if (mod == ModuleType.AUTOCRAFTING) {
            return hasInsertedDrive() && activeModule == mod && hasUpgrade(mod.getRequiredUpgrade());
        }
        return activeModule == mod && hasUpgrade(mod.getRequiredUpgrade());
    }

    public boolean isWorkstationPanelOpen() {
        return this.workstationPanelOpen || this.activeModule != ModuleType.NONE || this.activeRightFarmType != null;
    }

    public void toggleWorkstationPanel() {
        if (isWorkstationPanelOpen()) {
            this.workstationPanelOpen = false;
            this.activeModule = ModuleType.NONE;
            this.activeRightFarmType = null;
        } else {
            this.workstationPanelOpen = true;
            this.activeRightFarmType = null;
            this.activeModule = ModuleType.NONE;
        }
        updateSlotPositions();
        if (isServer) {
            broadcastFullSync();
            this.broadcastChanges();
        }
    }

    public void selectModule(ModuleType mod) {
        this.activeRightFarmType = null;
        if (mod == null || mod == ModuleType.NONE) {
            this.activeModule = ModuleType.NONE;
            this.workstationPanelOpen = true;
        } else if (hasUpgrade(mod.getRequiredUpgrade())) {
            this.activeModule = mod;
            this.lastActiveModule = mod;
            this.workstationPanelOpen = true;
        }
        updateSlotPositions();
        if (isServer) {
            broadcastFullSync();
            this.broadcastChanges();
        }
    }

    public void toggleModule(ModuleType mod) {
        this.activeRightFarmType = null;
        if (activeModule == mod) {
            activeModule = ModuleType.NONE;
            workstationPanelOpen = true;
        } else if (mod == ModuleType.NONE) {
            activeModule = ModuleType.NONE;
            workstationPanelOpen = true;
        } else if (hasUpgrade(mod.getRequiredUpgrade())) {
            activeModule = mod;
            lastActiveModule = mod;
            workstationPanelOpen = true;
        }
        updateSlotPositions();
        if (isServer) {
            broadcastFullSync();
            this.broadcastChanges();
        }
    }

    private void buildMenuSlots(Inventory playerInventory) {
        int offsetY = (this.terminalHeight.getRows() - 4) * 18;

        // 0. Dedicated Modular Card Socket (Always at x: 3, y: 22 on left rail)
        this.modularCardSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.modularCardContainer, 0, -19, 22) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !stack.isEmpty() && stack.is(ModItems.MODULAR_CARD.get());
            }
            @Override
            public int getMaxStackSize() { return 1; }
            @Override
            public void setChanged() {
                super.setChanged();
                onModularCardSlotChanged();
            }
            @Override
            public void onTake(Player p, ItemStack stack) {
                super.onTake(p, stack);
                onModularCardSlotChanged();
            }
        });

        // 1. Dedicated Trading Hall Chip Slot (Always at x: 3, y: 44 on left rail)
        this.tradingHallSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.tradingHallContainer, 0, -19, 44) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !stack.isEmpty() && stack.getItem() instanceof TradingHallCardItem;
            }
            @Override
            public int getMaxStackSize() { return 1; }
            @Override
            public void setChanged() {
                super.setChanged();
                onTradingHallSlotChanged();
            }
            @Override
            public void onTake(Player p, ItemStack stack) {
                super.onTake(p, stack);
                onTradingHallSlotChanged();
            }
        });

        // 2. Upgrades (12 Slots in 2 rows of 6 in Expandable Left Panel: x: LEFT_PANEL_REL_X + 56 + (i % 6)*18, y: 54 + (i / 6)*20)
        this.upgradeStartIndex = this.slots.size();
        boolean upgradesOpen = (this.activeLeftPanel == LeftPanel.UPGRADES && hasModularCard());
        for (int i = 0; i < UPGRADE_SLOTS_COUNT; i++) {
            int sx = upgradesOpen ? (LEFT_PANEL_REL_X + 56 + (i % 6) * 18) : -9999;
            int sy = upgradesOpen ? (54 + (i / 6) * 20) : -9999;
            this.addSlot(new UpgradeSlot(this.upgradeContainer, i, sx, sy, this::onUpgradeSlotChanged, this.isBlock));
        }

        // 3. Trading Hall Pod Slots (14 Stalls x 2 slots: Capsule at LEFT_PANEL_REL_X + 44, Workstation at LEFT_PANEL_REL_X + 158)
        this.villagerPodsStartIndex = this.slots.size();
        boolean tradingStallOpen = (this.activeLeftPanel == LeftPanel.TRADING_HALL && this.activeTradingStallIndex >= 0 && this.activeTradingStallIndex < STALL_COUNT);
        for (int s = 0; s < STALL_COUNT; s++) {
            final int stallIdx = s;
            int capX = (tradingStallOpen && s == this.activeTradingStallIndex) ? (LEFT_PANEL_REL_X + 44) : -9999;
            int capY = (tradingStallOpen && s == this.activeTradingStallIndex) ? 28 : -9999;
            this.addSlot(new Slot(this.villagerPodContainer, s * 2, capX, capY) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return isCapsuleAllowedInStall(stack, stallIdx);
                }
                @Override
                public int getMaxStackSize() { return 1; }
                @Override
                public void setChanged() {
                    super.setChanged();
                    if (stallIdx == activeTradingStallIndex) onVillagerPodChanged();
                }
                @Override
                public void onTake(Player p, ItemStack stack) {
                    super.onTake(p, stack);
                    if (stallIdx == activeTradingStallIndex) onVillagerPodChanged();
                }
            });

            int wsX = (tradingStallOpen && s == this.activeTradingStallIndex) ? (LEFT_PANEL_REL_X + 158) : -9999;
            int wsY = (tradingStallOpen && s == this.activeTradingStallIndex) ? 28 : -9999;
            this.addSlot(new Slot(this.villagerPodContainer, s * 2 + 1, wsX, wsY) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return isWorkstationAllowedInStall(stack, stallIdx);
                }
                @Override
                public int getMaxStackSize() { return 1; }
                @Override
                public void setChanged() {
                    super.setChanged();
                    if (stallIdx == activeTradingStallIndex) onVillagerPodChanged();
                }
                @Override
                public void onTake(Player p, ItemStack stack) {
                    super.onTake(p, stack);
                    if (stallIdx == activeTradingStallIndex) onVillagerPodChanged();
                }
            });
        }

        // 2. Dedicated Wireless Slot (x: 154, y: 3)
        this.wirelessSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.wirelessContainer, 0, 154, 3) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !stack.isEmpty() && stack.getItem() instanceof WirelessCardItem;
            }
            @Override
            public int getMaxStackSize() { return 1; }
            @Override
            public void setChanged() {
                super.setChanged();
                onWirelessSlotChanged();
            }
            @Override
            public void onTake(Player p, ItemStack stack) {
                super.onTake(p, stack);
                onWirelessSlotChanged();
            }
        });

        // Dual Drive Bays in Top Header (x: 174, 194, y: 3)
        // Block placing local drives into handheld terminal while connected wirelessly to a remote block
        java.util.function.BooleanSupplier localDriveBlocked = () -> !this.isBlock && this.isWirelessLinked();
        this.driveSlot0Index = this.slots.size();
        this.addSlot(new DriveSlot(this.driveContainer, 0, 174, 3, this::onDriveSlotChanged, localDriveBlocked));

        this.driveSlot1Index = this.slots.size();
        this.addSlot(new DriveSlot(this.driveContainer, 1, 194, 3, this::onDriveSlotChanged, localDriveBlocked));

        // 3. Integrated 3x3 Crafting Grid (Always usable regardless of drives)
        this.craftingGridStartIndex = this.slots.size();
        for (int r = 0; r < 3; ++r) {
            for (int c = 0; c < 3; ++c) {
                this.addSlot(new Slot(this.craftSlots, c + r * 3, 90 + c * 18, 108 + offsetY + r * 18));
            }
        }

        // Crafting Result Slot (Always usable regardless of drives)
        this.craftingResultSlotIndex = this.slots.size();
        this.addSlot(new ResultSlot(this.player, this.craftSlots, this.resultSlots, 0, 167, 122 + offsetY) {
            @Override
            public void onTake(Player p, ItemStack stack) {
                this.checkTakeAchievements(stack);

                ItemStack[] prev = new ItemStack[craftSlots.getContainerSize()];
                for (int i = 0; i < craftSlots.getContainerSize(); i++) {
                    prev[i] = craftSlots.getItem(i).copy();
                }

                CraftingInput.Positioned positioned = craftSlots.asPositionedCraftInput();
                CraftingInput craftinginput = positioned.input();
                int left = positioned.left();
                int top = positioned.top();

                NonNullList<ItemStack> remainingItems = null;
                RecipeHolder<?> used = resultSlots.getRecipeUsed();
                if (used != null && used.value() instanceof CraftingRecipe cr) {
                    try {
                        if (cr.matches(craftinginput, p.level())) {
                            remainingItems = cr.getRemainingItems(craftinginput);
                        } else {
                            CraftingInput full = CraftingInput.of(3, 3, craftSlots.getItems());
                            if (cr.matches(full, p.level())) {
                                remainingItems = cr.getRemainingItems(full);
                                left = 0;
                                top = 0;
                                craftinginput = full;
                            }
                        }
                    } catch (Throwable ignored) {}
                }

                if (remainingItems == null) {
                    if (p.level() instanceof ServerLevel sl) {
                        try {
                            Optional<RecipeHolder<CraftingRecipe>> opt = sl.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, craftinginput, sl);
                            if (opt.isPresent()) {
                                remainingItems = opt.get().value().getRemainingItems(craftinginput);
                            }
                        } catch (Throwable ignored) {}
                    }
                }
                if (remainingItems == null) {
                    remainingItems = NonNullList.withSize(craftinginput.size(), ItemStack.EMPTY);
                }

                for (int r = 0; r < craftinginput.height(); r++) {
                    for (int c = 0; c < craftinginput.width(); c++) {
                        int slotIndex = c + left + (r + top) * craftSlots.getWidth();
                        ItemStack inSlot = craftSlots.getItem(slotIndex);
                        ItemStack rem = (c + r * craftinginput.width() < remainingItems.size()) ?
                                remainingItems.get(c + r * craftinginput.width()) : ItemStack.EMPTY;

                        if (!inSlot.isEmpty()) {
                            craftSlots.removeItem(slotIndex, 1);
                            inSlot = craftSlots.getItem(slotIndex);
                        }

                        if (!rem.isEmpty()) {
                            if (inSlot.isEmpty()) {
                                craftSlots.setItem(slotIndex, rem);
                            } else if (ItemStack.isSameItemSameComponents(inSlot, rem)) {
                                rem.grow(inSlot.getCount());
                                craftSlots.setItem(slotIndex, rem);
                            } else if (!p.getInventory().add(rem)) {
                                p.drop(rem, false);
                            }
                        }
                    }
                }

                replenishCraftingGridFromStorage(prev);
            }
        });

        // 4. Player Inventory (3 rows x 9 cols at x: 28, y: 176 + offsetY)
        this.playerInvStartIndex = this.slots.size();
        for (int r = 0; r < 3; ++r) {
            for (int c = 0; c < 9; ++c) {
                this.addSlot(new Slot(playerInventory, c + r * 9 + 9, 28 + c * 18, 176 + offsetY + r * 18) {
                    @Override
                    public boolean mayPickup(Player p) {
                        return getItem() != terminalStack;
                    }
                });
            }
        }

        // 5. Hotbar (1 row x 9 cols at x: 28, y: 234 + offsetY)
        this.hotbarStartIndex = this.slots.size();
        for (int c = 0; c < 9; ++c) {
            this.addSlot(new Slot(playerInventory, c, 28 + c * 18, 234 + offsetY) {
                @Override
                public boolean mayPickup(Player p) {
                    return getItem() != terminalStack;
                }
            });
        }

        // 6. Smelter Module Slots (Input +58, Fuel +58, Output +118)
        this.smelterInputSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.smelterContainer, 0, RIGHT_PANEL_REL_X + 58, 39) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.SMELTER);
            }
        });
        this.smelterFuelSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.smelterContainer, 1, RIGHT_PANEL_REL_X + 58, 75) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.SMELTER);
            }
            @Override
            public boolean mayPlace(ItemStack stack) {
                return player.level().fuelValues().isFuel(stack);
            }
        });
        this.smelterOutputSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.smelterContainer, 2, RIGHT_PANEL_REL_X + 118, 57) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.SMELTER);
            }
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
            @Override
            public void onTake(Player p, ItemStack stack) {
                super.onTake(p, stack);
                saveTerminalData();
                broadcastFullSync();
                broadcastChanges();
            }
        });

        // 7. Brewing Stand Module Slots (Fuel +19, Ingredient +81, Potions +58/+81/+104)
        this.brewingFuelSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.brewingContainer, 0, RIGHT_PANEL_REL_X + 19, 39) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.BREWING);
            }
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Items.BLAZE_POWDER);
            }
        });
        this.brewingIngredientSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.brewingContainer, 1, RIGHT_PANEL_REL_X + 81, 39) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.BREWING);
            }
            @Override
            public boolean mayPlace(ItemStack stack) {
                return player.level().potionBrewing().isIngredient(stack);
            }
        });
        this.brewingPotionStartIndex = this.slots.size();
        this.addSlot(new Slot(this.brewingContainer, 2, RIGHT_PANEL_REL_X + 58, 73) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.BREWING);
            }
        });
        this.addSlot(new Slot(this.brewingContainer, 3, RIGHT_PANEL_REL_X + 81, 80) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.BREWING);
            }
        });
        this.addSlot(new Slot(this.brewingContainer, 4, RIGHT_PANEL_REL_X + 104, 73) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.BREWING);
            }
        });

        // 8. Anvil Module Slots (Input 1 +29, Input 2 +78, Result +136, y: 69)
        this.anvilSlot0Index = this.slots.size();
        this.addSlot(new Slot(this.anvilContainer, 0, RIGHT_PANEL_REL_X + 29, 69) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.ANVIL);
            }
        });
        this.anvilSlot1Index = this.slots.size();
        this.addSlot(new Slot(this.anvilContainer, 1, RIGHT_PANEL_REL_X + 78, 69) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.ANVIL);
            }
        });
        this.anvilResultSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.anvilContainer, 2, RIGHT_PANEL_REL_X + 136, 69) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.ANVIL);
            }
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
            @Override
            public boolean mayPickup(Player p) {
                return p.isCreative() || (anvilCost > 0 && p.experienceLevel >= anvilCost);
            }
            @Override
            public void onTake(Player p, ItemStack stack) {
                super.onTake(p, stack);
                if (!p.isCreative() && anvilCost > 0) {
                    p.giveExperienceLevels(-anvilCost);
                }
                anvilContainer.getItem(0).shrink(1);
                if (!anvilContainer.getItem(1).isEmpty()) {
                    anvilContainer.getItem(1).shrink(1);
                }
                p.level().playSound(null, p.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
                updateAnvilResult();
                saveTerminalData();
                broadcastFullSync();
                broadcastChanges();
            }
        });

        // 9. Stonecutter Module Slots (Input +14, Result +144, y: 55)
        this.stonecutterInputSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.stonecutterContainer, 0, RIGHT_PANEL_REL_X + 14, 55) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.STONECUTTER);
            }
        });
        this.stonecutterResultSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.stonecutterContainer, 1, RIGHT_PANEL_REL_X + 144, 55) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.STONECUTTER);
            }
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
            @Override
            public void onTake(Player p, ItemStack stack) {
                super.onTake(p, stack);
                stonecutterContainer.getItem(0).shrink(1);
                updateStonecutterResult();
                saveTerminalData();
                broadcastFullSync();
                broadcastChanges();
            }
        });

        // 10. Enchanting Module Slots (Item +17, Lapis +37, y: 69)
        this.enchantingItemSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.enchantingContainer, 0, RIGHT_PANEL_REL_X + 17, 69) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.ENCHANTING);
            }
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.isEnchantable() || stack.is(Items.BOOK);
            }
        });
        this.enchantingLapisSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.enchantingContainer, 1, RIGHT_PANEL_REL_X + 37, 69) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.ENCHANTING);
            }
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(Items.LAPIS_LAZULI);
            }
        });

        // 11. Cartography Module Slots (Map +28, Add +68, Result +128, y: 55)
        this.cartographySlot0Index = this.slots.size();
        this.addSlot(new Slot(this.cartographyContainer, 0, RIGHT_PANEL_REL_X + 28, 55) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.CARTOGRAPHY);
            }
        });
        this.cartographySlot1Index = this.slots.size();
        this.addSlot(new Slot(this.cartographyContainer, 1, RIGHT_PANEL_REL_X + 68, 55) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.CARTOGRAPHY);
            }
        });
        this.cartographyResultSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.cartographyContainer, 2, RIGHT_PANEL_REL_X + 128, 55) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.CARTOGRAPHY);
            }
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
            @Override
            public void onTake(Player p, ItemStack stack) {
                super.onTake(p, stack);
                cartographyContainer.getItem(0).shrink(1);
                cartographyContainer.getItem(1).shrink(1);
                updateCartographyResult();
                saveTerminalData();
                broadcastFullSync();
                broadcastChanges();
            }
        });

        // 12. Grindstone Module Slots (Slot 0 +44, Slot 1 +44, Result +110, y: 54)
        this.grindstoneSlot0Index = this.slots.size();
        this.addSlot(new Slot(this.grindstoneContainer, 0, RIGHT_PANEL_REL_X + 44, 44) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.GRINDSTONE);
            }
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.isDamageableItem() || EnchantmentHelper.hasAnyEnchantments(stack) || stack.canGrindstoneRepair();
            }
        });
        this.grindstoneSlot1Index = this.slots.size();
        this.addSlot(new Slot(this.grindstoneContainer, 1, RIGHT_PANEL_REL_X + 44, 68) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.GRINDSTONE);
            }
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.isDamageableItem() || EnchantmentHelper.hasAnyEnchantments(stack) || stack.canGrindstoneRepair();
            }
        });
        this.grindstoneResultSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.grindstoneResultContainer, 0, RIGHT_PANEL_REL_X + 110, 54) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.GRINDSTONE);
            }
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
            @Override
            public void onTake(Player p, ItemStack stack) {
                super.onTake(p, stack);
                int xpAmount = computeGrindstoneExperience();
                if (xpAmount > 0) {
                    p.giveExperiencePoints(xpAmount);
                }
                p.level().playSound(null, p.blockPosition(), SoundEvents.GRINDSTONE_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
                grindstoneContainer.setItem(0, ItemStack.EMPTY);
                grindstoneContainer.setItem(1, ItemStack.EMPTY);
                updateGrindstoneResult();
                saveTerminalData();
                broadcastFullSync();
                broadcastChanges();
            }
        });

        // 13. Smithing Table Module Slots (Template +20, Base +48, Addition +76, Result +132, y: 55)
        this.smithingTemplateSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.smithingContainer, 0, RIGHT_PANEL_REL_X + 20, 55) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.SMITHING);
            }
        });
        this.smithingBaseSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.smithingContainer, 1, RIGHT_PANEL_REL_X + 48, 55) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.SMITHING);
            }
        });
        this.smithingAdditionSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.smithingContainer, 2, RIGHT_PANEL_REL_X + 76, 55) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.SMITHING);
            }
        });
        this.smithingResultSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.smithingContainer, 3, RIGHT_PANEL_REL_X + 132, 55) {
            @Override
            public boolean isActive() {
                return isModuleActive(ModuleType.SMITHING);
            }
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
            @Override
            public void onTake(Player p, ItemStack stack) {
                super.onTake(p, stack);
                smithingContainer.getItem(0).shrink(1);
                smithingContainer.getItem(1).shrink(1);
                smithingContainer.getItem(2).shrink(1);
                p.level().playSound(null, p.blockPosition(), SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
                updateSmithingResult();
                saveTerminalData();
                broadcastFullSync();
                broadcastChanges();
            }
        });

        // 14. Modular Farm & Forest System Slots
        // Dedicated Farm Chip Socket on left rail (Always at x: -19, y: 66)
        this.farmChipSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.farmChipContainer, 0, -19, 66) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !stack.isEmpty() && stack.is(com.cosmicchew.terminalmod.init.ModItems.MODULAR_HARVEST_CARD.get());
            }
            @Override
            public int getMaxStackSize() { return 1; }
            @Override
            public void setChanged() {
                super.setChanged();
                onFarmChipChanged();
            }
            @Override
            public void onTake(Player p, ItemStack stack) {
                super.onTake(p, stack);
                onFarmChipChanged();
            }
        });

        // Bone Meal slot (in right panel header at x: RIGHT_PANEL_REL_X + 166, y: 22, or left panel at LEFT_PANEL_REL_X + 166, y: 22)
        this.farmBoneMealSlotIndex = this.slots.size();
        boolean rightFarmOpen = isWorkstationPanelOpen() && this.activeRightFarmType != null;
        boolean farmPanelOpen = (this.activeLeftPanel == LeftPanel.FARM && hasFarmChip() && !hasModularHarvestCard());
        int bmX = rightFarmOpen ? (RIGHT_PANEL_REL_X + 166) : (farmPanelOpen ? (LEFT_PANEL_REL_X + 166) : -10000);
        int bmY = (rightFarmOpen || farmPanelOpen) ? 22 : -10000;
        this.addSlot(new Slot(this.farmBoneMealContainer, 0, bmX, bmY) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !stack.isEmpty() && stack.is(Items.BONE_MEAL);
            }
            @Override
            public int getMaxStackSize() { return 64; }
            @Override
            public void setChanged() {
                super.setChanged();
                if (isServer) {
                    saveTerminalData();
                    broadcastFullSync();
                    broadcastChanges();
                }
            }
            @Override
            public void onTake(Player p, ItemStack stack) {
                super.onTake(p, stack);
                if (isServer) {
                    saveTerminalData();
                    broadcastFullSync();
                    broadcastChanges();
                }
            }
        });

        // 9x9 Virtual Grid Slots (81 slots)
        // Center slot index 40 is dedicated water slot (accepts WATER_BUCKET)
        this.farmGridStartIndex = this.slots.size();
        for (int r = 0; r < 9; r++) {
            for (int c = 0; c < 9; c++) {
                final int gridIndex = c + r * 9;
                int gx = rightFarmOpen ? (RIGHT_PANEL_REL_X + 29 + c * 18) : (farmPanelOpen ? (LEFT_PANEL_REL_X + 29 + c * 18) : -10000);
                int gy = (rightFarmOpen || farmPanelOpen) ? (46 + r * 18) : -10000;
                this.addSlot(new Slot(this.farmGridContainer, gridIndex, gx, gy) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        if (stack.isEmpty()) return false;
                        if (stack.getItem() instanceof FarmChipItem || stack.getItem() instanceof ModularHarvestCardItem) {
                            return false;
                        }
                        if (gridIndex == TerminalBlockEntity.WATER_SLOT_INDEX) {
                            return stack.is(Items.WATER_BUCKET);
                        }
                        FarmType activeType = (activeRightFarmType != null) ? activeRightFarmType : getActiveFarmType();
                        if (activeType != null) {
                            return activeType.isValidPlant(stack);
                        }
                        return false;
                    }
                    @Override
                    public int getMaxStackSize() {
                        return (gridIndex == TerminalBlockEntity.WATER_SLOT_INDEX) ? 1 : 64;
                    }
                    @Override
                    public void setChanged() {
                        super.setChanged();
                        if (isServer) {
                            saveTerminalData();
                            broadcastFullSync();
                            broadcastChanges();
                        }
                    }
                    @Override
                    public void onTake(Player p, ItemStack stack) {
                        super.onTake(p, stack);
                        if (isServer) {
                            saveTerminalData();
                            broadcastFullSync();
                            broadcastChanges();
                        }
                    }
                });
            }
        }

        // 15. Modular Agriculture Sockets (28 Slots in 4 rows of 8)
        this.agricultureStartIndex = this.slots.size();
        boolean agOpen = (this.activeLeftPanel == LeftPanel.FARM && hasModularHarvestCard());
        for (int i = 0; i < com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT; i++) {
            int col = i % 8;
            int row = i / 8;
            int sx = agOpen ? (LEFT_PANEL_REL_X + 38 + col * 18) : -10000;
            int sy = agOpen ? (52 + row * 18) : -10000;
            this.addSlot(new Slot(this.agricultureContainer, i, sx, sy) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return !stack.isEmpty() && stack.getItem() instanceof FarmChipItem;
                }
                @Override
                public int getMaxStackSize() {
                    return 1;
                }
                @Override
                public void setChanged() {
                    super.setChanged();
                    onAgricultureSlotChanged();
                }
                @Override
                public void onTake(Player p, ItemStack stack) {
                    super.onTake(p, stack);
                    onAgricultureSlotChanged();
                }
            });
        }

        // 16. Modular Ranching Card Socket (Always at x: -19, y: 88 on left rail)
        this.ranchCardSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.ranchCardContainer, 0, -19, 88) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !stack.isEmpty() && stack.is(com.cosmicchew.terminalmod.init.ModItems.MODULAR_RANCHING_CARD.get());
            }
            @Override
            public int getMaxStackSize() { return 1; }
            @Override
            public void setChanged() {
                super.setChanged();
                onRanchCardChanged();
            }
            @Override
            public void onTake(Player p, ItemStack stack) {
                super.onTake(p, stack);
                onRanchCardChanged();
            }
        });

        // 17. Modular Husbandry Animal Capsule Sockets (4 bays on right rail)
        this.ranchCapsulesStartIndex = this.slots.size();
        boolean ranchOpenInitial = (this.activeLeftPanel == LeftPanel.RANCHING && hasModularRanchingCard());
        for (int i = 0; i < TerminalBlockEntity.RANCH_SOCKETS_COUNT; i++) {
            int rx = ranchOpenInitial ? (RIGHT_PANEL_REL_X + 16) : -10000;
            int ry = ranchOpenInitial ? (46 + i * 46) : -10000;
            this.addSlot(new Slot(this.ranchCapsuleContainer, i, rx, ry) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return !stack.isEmpty() && stack.getItem() instanceof AnimalCaptureCapsuleItem && AnimalCaptureCapsuleItem.hasAnimal(stack);
                }
                @Override
                public int getMaxStackSize() { return 1; }
                @Override
                public void setChanged() {
                    super.setChanged();
                    onRanchCapsuleChanged();
                }
                @Override
                public void onTake(Player p, ItemStack stack) {
                    super.onTake(p, stack);
                    onRanchCapsuleChanged();
                }
            });
        }

        // 18. Mob Grind Module Socket (Always at x: -19, y: 110 on left rail)
        this.mobGrindModuleSlotIndex = this.slots.size();
        this.addSlot(new Slot(this.mobGrindModuleContainer, 0, -19, 110) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !stack.isEmpty() && stack.getItem() instanceof com.cosmicchew.terminalmod.item.MobGrindModuleItem;
            }
            @Override
            public int getMaxStackSize() { return 1; }
            @Override
            public void setChanged() {
                super.setChanged();
                onMobGrindModuleChanged();
            }
            @Override
            public void onTake(Player p, ItemStack stack) {
                super.onTake(p, stack);
                onMobGrindModuleChanged();
            }
        });

        // 19. Mob Canister Socket (Inside Mob Grinder Left-Rail UI at LEFT_PANEL_REL_X + 101, 68)
        this.mobCanisterSlotIndex = this.slots.size();
        boolean grinderOpenInitial = (this.activeLeftPanel == LeftPanel.MOB_GRINDER && hasMobGrindModule());
        int canX = grinderOpenInitial ? (LEFT_PANEL_REL_X + 101) : -9999;
        int canY = grinderOpenInitial ? 68 : -9999;
        this.addSlot(new Slot(this.mobCanisterContainer, 0, canX, canY) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !stack.isEmpty() && stack.getItem() instanceof com.cosmicchew.terminalmod.item.MobCanisterItem;
            }
            @Override
            public int getMaxStackSize() { return 1; }
            @Override
            public void setChanged() {
                super.setChanged();
                saveTerminalData();
                updateSlotPositions();
            }
            @Override
            public void onTake(Player p, ItemStack stack) {
                super.onTake(p, stack);
                saveTerminalData();
                updateSlotPositions();
            }
        });

        // Data Slots for lightweight vanilla integer synchronization
        this.addDataSlot(new DataSlot() {
            @Override
            public int get() { return getRanchProgress(); }
            @Override
            public void set(int value) { ranchProgress = value; }
        });
        this.addDataSlot(new DataSlot() {
            @Override
            public int get() { return getMobGrinderProgress(); }
            @Override
            public void set(int value) { mobGrinderProgress = value; }
        });
        for (int i = 0; i < TerminalBlockEntity.RANCH_SOCKETS_COUNT; i++) {
            final int bayIdx = i;
            this.addDataSlot(new DataSlot() {
                @Override
                public int get() { return getBeeHoneyLevel(bayIdx); }
                @Override
                public void set(int value) { setBeeHoneyLevel(bayIdx, value); }
            });
            this.addDataSlot(new DataSlot() {
                @Override
                public int get() { return getBeeTickProgress(bayIdx); }
                @Override
                public void set(int value) { setBeeTickProgress(bayIdx, value); }
            });
        }
        this.addDataSlot(new DataSlot() {
            @Override
            public int get() { return smelterCookTime; }
            @Override
            public void set(int value) { smelterCookTime = value; }
        });
        this.addDataSlot(new DataSlot() {
            @Override
            public int get() { return smelterCookDuration; }
            @Override
            public void set(int value) { smelterCookDuration = value; }
        });
        this.addDataSlot(new DataSlot() {
            @Override
            public int get() { return smelterBurnTime; }
            @Override
            public void set(int value) { smelterBurnTime = value; }
        });
        this.addDataSlot(new DataSlot() {
            @Override
            public int get() { return smelterMaxBurnTime; }
            @Override
            public void set(int value) { smelterMaxBurnTime = value; }
        });
        this.addDataSlot(new DataSlot() {
            @Override
            public int get() { return brewingTime; }
            @Override
            public void set(int value) { brewingTime = value; }
        });
        this.addDataSlot(new DataSlot() {
            @Override
            public int get() { return brewingFuel; }
            @Override
            public void set(int value) { brewingFuel = value; }
        });
        this.addDataSlot(new DataSlot() {
            @Override
            public int get() { return anvilCost; }
            @Override
            public void set(int value) { anvilCost = value; }
        });
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            this.addDataSlot(new DataSlot() {
                @Override
                public int get() { return costs[idx]; }
                @Override
                public void set(int value) { costs[idx] = value; }
            });
            this.addDataSlot(new DataSlot() {
                @Override
                public int get() { return enchantClue[idx]; }
                @Override
                public void set(int value) { enchantClue[idx] = value; }
            });
            this.addDataSlot(new DataSlot() {
                @Override
                public int get() { return levelClue[idx]; }
                @Override
                public void set(int value) { levelClue[idx] = value; }
            });
        }
        updateSlotPositions();
    }

    public void onDriveSlotChanged() {
        if (!isServer || this.isLoading) return;
        if (this.blockEntity != null) {
            this.blockEntity.setChanged();
            if (this.blockEntity.getLevel() != null && !this.blockEntity.getLevel().isClientSide()) {
                this.blockEntity.getLevel().invalidateCapabilities(this.blockEntity.getBlockPos());
            }
        }
        if (!this.isBlock && this.isWirelessLinked()) {
            saveTerminalData();
            broadcastFullSync();
            this.broadcastChanges();
            return;
        }
        refreshDrivesAndPopulate();
        saveAllDrives();
        saveTerminalData();
        broadcastFullSync();
        this.broadcastChanges();
    }

    public void onWirelessSlotChanged() {
        if (!isServer || this.isLoading) return;
        ItemStack card = this.wirelessContainer.getItem(0);
        if (this.blockEntity != null) {
            if (!card.isEmpty() && card.getItem() instanceof WirelessCardItem) {
                WirelessCardItem.link(card, this.blockEntity.getBlockPos(), player.level().dimension());
            }
            this.blockEntity.getWirelessSlot().setItem(0, card);
            this.blockEntity.setChanged();
        } else {
            if (this.remoteBlockEntity != null) {
                this.remoteBlockEntity.unregisterOpenMenu(this);
                this.remoteBlockEntity = null;
            }
            checkWirelessConnection();
            refreshDrivesAndPopulate();
        }
        saveTerminalData();
        broadcastFullSync();
        this.broadcastChanges();
    }

    public boolean depositItemFromExternal(ItemStack stack) {
        return depositItemToStorage(stack, true, null);
    }

    public boolean depositItemFromExternal(ItemStack stack, boolean allowExternalRouting) {
        return depositItemToStorage(stack, allowExternalRouting, null);
    }

    public boolean depositItemFromExternal(ItemStack stack, boolean allowExternalRouting, @Nullable net.neoforged.neoforge.transfer.transaction.TransactionContext tx) {
        return depositItemToStorage(stack, allowExternalRouting, tx);
    }

    public boolean canAcceptItem(ItemStack stack) {
        return canAcceptItem(stack, true, null);
    }

    public boolean canAcceptItem(ItemStack stack, boolean allowExternalRouting) {
        return canAcceptItem(stack, allowExternalRouting, null);
    }

    public boolean canAcceptItem(ItemStack stack, boolean allowExternalRouting, @Nullable net.neoforged.neoforge.transfer.transaction.TransactionContext tx) {
        if (stack.isEmpty()) return true;
        TerminalBlockEntity targetBe = this.remoteBlockEntity != null ? this.remoteBlockEntity : this.blockEntity;

        List<TerminalBlockEntity.AvailableDrive> itemDrives = targetBe != null ? targetBe.getAllItemDrives() : getStandaloneItemDrives();
        boolean anyDriveAccepts = false;
        for (TerminalBlockEntity.AvailableDrive d : itemDrives) {
            if (ItemDiskDriveItem.canAcceptItem(d.drive(), stack)) {
                anyDriveAccepts = true;
                break;
            }
        }
        boolean globalBlocked = targetBe != null && targetBe.isGlobalTagBlocked(stack);

        if (globalBlocked || (!itemDrives.isEmpty() && !anyDriveAccepts)) {
            if (!allowExternalRouting) return false;
            if (targetBe != null) {
                ItemStack simDivert = targetBe.divertToAdjacentInventories(stack, true, tx);
                return simDivert.getCount() < stack.getCount();
            }
            return false;
        }

        ItemStack toTest = stack;
        if (allowExternalRouting && targetBe != null && targetBe.getLevel() != null) {
            targetBe.getStorageNetwork().updateTopology(targetBe.getLevel(), targetBe.getBlockPos());
            toTest = targetBe.getStorageNetwork().insertItemToAttached(targetBe.getLevel(), stack.copy(), true, tx);
            if (toTest.isEmpty()) return true;
        }
        if (hasInstalledItemDrive()) {
            synchronized (syncLock) {
                int maxDrivePrototypes = 0;
                for (TerminalBlockEntity.AvailableDrive d : itemDrives) {
                    if (d.drive().getItem() instanceof ItemDiskDriveItem driveItem) {
                        maxDrivePrototypes += driveItem.getMaxStorageSlots();
                    }
                }
                long usedDrivePrototypes = 0;
                boolean foundOnDrive = false;
                for (StoredEntry entry : activeEntries) {
                    if (!entry.isFluid && entry.driveCount > 0) {
                        usedDrivePrototypes++;
                        if (ItemStack.isSameItemSameComponents(entry.itemPrototype, toTest)) {
                            foundOnDrive = true;
                        }
                    }
                }
                if (foundOnDrive) return true;
                return usedDrivePrototypes < maxDrivePrototypes;
            }
        }
        return false;
    }

    public int getStoredItemCount(ItemStack stack) {
        return getStoredItemCount(stack, true);
    }

    public int getStoredItemCount(ItemStack stack, boolean matchComponents) {
        if (stack.isEmpty()) return 0;
        synchronized (syncLock) {
            for (StoredEntry entry : activeEntries) {
                if (!entry.isFluid) {
                    boolean match = matchComponents
                            ? ItemStack.isSameItemSameComponents(entry.itemPrototype, stack)
                            : ItemStack.isSameItem(entry.itemPrototype, stack);
                    if (match) {
                        return (int) Math.min(Integer.MAX_VALUE, entry.count);
                    }
                }
            }
        }
        return 0;
    }

    public ItemStack extractItemFromExternal(ItemStack prototype, int count) {
        return extractItemFromExternal(prototype, count, true);
    }

    public ItemStack extractItemFromExternal(ItemStack prototype, int count, boolean matchComponents) {
        if (prototype.isEmpty() || count <= 0) return ItemStack.EMPTY;
        synchronized (syncLock) {
            for (int i = 0; i < activeEntries.size(); i++) {
                StoredEntry entry = activeEntries.get(i);
                if (!entry.isFluid) {
                    boolean match = matchComponents
                            ? ItemStack.isSameItemSameComponents(entry.itemPrototype, prototype)
                            : ItemStack.isSameItem(entry.itemPrototype, prototype);
                    if (match) {
                        ItemStack result = extractItemFromUnifiedStorage(entry, count);
                        rebuildMetadata();
                        saveAllDrives();
                        broadcastFullSync();
                        this.broadcastChanges();
                        return result;
                    }
                }
            }
        }
        return ItemStack.EMPTY;
    }

    public List<ItemStack> getDistinctItemPrototypes() {
        List<ItemStack> list = new ArrayList<>();
        synchronized (syncLock) {
            Set<net.minecraft.world.item.Item> seen = new HashSet<>();
            for (StoredEntry entry : activeEntries) {
                if (!entry.isFluid && entry.count > 0 && !entry.itemPrototype.isEmpty()) {
                    if (seen.add(entry.itemPrototype.getItem())) {
                        list.add(entry.itemPrototype.copy());
                    }
                }
            }
        }
        return list;
    }

    public void onUpgradeSlotChanged() {
        if (!isServer || this.isLoading) return;
        if (this.blockEntity != null) {
            this.blockEntity.setChanged();
        }
        if (activeModule != ModuleType.NONE && !hasUpgrade(activeModule.getRequiredUpgrade())) {
            activeModule = ModuleType.NONE;
        }
        saveTerminalData();
        broadcastFullSync();
        this.broadcastChanges();
    }

    private ItemStack extractItemFromUnifiedStorage(StoredEntry entry, int amountToExtract) {
        if (entry == null || entry.isFluid || amountToExtract <= 0) return ItemStack.EMPTY;
        TerminalBlockEntity targetBe = this.remoteBlockEntity != null ? this.remoteBlockEntity : this.blockEntity;
        int needed = (int) Math.min(amountToExtract, entry.count);
        if (needed <= 0) return ItemStack.EMPTY;

        ItemStack result = ItemStack.EMPTY;

        // 1. Try attached leaf inventories first (AE2 storage bus)
        if (targetBe != null && targetBe.getLevel() != null && entry.externalCount > 0) {
            int toPull = (int) Math.min(needed, entry.externalCount);
            ItemStack pulled = targetBe.getStorageNetwork().extractItemFromAttached(targetBe.getLevel(), entry.itemPrototype, toPull, false);
            if (!pulled.isEmpty()) {
                result = pulled.copy();
                needed -= pulled.getCount();
                entry.externalCount -= pulled.getCount();
                entry.count -= pulled.getCount();
            }
        }

        // 2. If remainder, extract from drive
        if (needed > 0 && entry.driveCount > 0) {
            int toPull = (int) Math.min(needed, entry.driveCount);
            if (result.isEmpty()) {
                result = entry.itemPrototype.copyWithCount(toPull);
            } else {
                result.grow(toPull);
            }
            entry.driveCount -= toPull;
            entry.count -= toPull;
            needed -= toPull;
        }

        if (entry.count <= 0) {
            activeEntries.remove(entry);
        }

        return result;
    }

    private void extractFromUnifiedStorageBacking(StoredEntry entry, int amountToExtract) {
        if (entry == null || entry.isFluid || amountToExtract <= 0) return;
        TerminalBlockEntity targetBe = this.remoteBlockEntity != null ? this.remoteBlockEntity : this.blockEntity;
        int needed = amountToExtract;

        // 1. Try attached leaf inventories first
        if (targetBe != null && targetBe.getLevel() != null && entry.externalCount > 0) {
            int toPull = (int) Math.min(needed, entry.externalCount);
            ItemStack pulled = targetBe.getStorageNetwork().extractItemFromAttached(targetBe.getLevel(), entry.itemPrototype, toPull, false);
            if (!pulled.isEmpty()) {
                needed -= pulled.getCount();
                entry.externalCount -= pulled.getCount();
                entry.count -= pulled.getCount();
            }
        }

        // 2. If remainder, extract from drive
        if (needed > 0 && entry.driveCount > 0) {
            int toPull = (int) Math.min(needed, entry.driveCount);
            entry.driveCount -= toPull;
            entry.count -= toPull;
            needed -= toPull;
        }

        if (entry.count <= 0) {
            activeEntries.remove(entry);
        }
    }

    // Refresh drives and read all items/fluids directly from the drives & attached storage buses
    public void refreshDrivesAndPopulate() {
        synchronized (syncLock) {
            activeEntries.clear();
            slotMetadataMap.clear();
            totalStorageCapacity = 0;

            TerminalBlockEntity targetBe = this.remoteBlockEntity != null ? this.remoteBlockEntity : this.blockEntity;

            // 1. Populate from all available item & fluid drives across the network (internal bay 0/1 + connected drive bays)
            List<TerminalBlockEntity.AvailableDrive> drives = targetBe != null ? targetBe.getAllStorageDrives() : getStandaloneDrives();
            for (TerminalBlockEntity.AvailableDrive d : drives) {
                if (!d.drive().isEmpty()) {
                    loadEntriesFromDrive(d.drive());
                }
            }

            // 2. Populate from attached storage buses (AE2 storage-bus behavior: live unified view, no copying)
            if (targetBe != null && targetBe.getLevel() != null && !targetBe.getLevel().isClientSide()) {
                StorageNetwork net = targetBe.getStorageNetwork();
                net.updateTopology(targetBe.getLevel(), targetBe.getBlockPos());
                var attachedMap = net.getAllAttachedItems(targetBe.getLevel());

                for (var mapEntry : attachedMap.entrySet()) {
                    ItemStack proto = mapEntry.getKey().stack();
                    long count = mapEntry.getValue();
                    if (count <= 0 || proto.isEmpty()) continue;

                    boolean merged = false;
                    for (StoredEntry existing : activeEntries) {
                        if (!existing.isFluid && ItemStack.isSameItemSameComponents(existing.itemPrototype, proto)) {
                            existing.externalCount += count;
                            existing.count += count;
                            merged = true;
                            break;
                        }
                    }
                    if (!merged) {
                        StoredEntry newEntry = new StoredEntry(proto, count);
                        newEntry.externalCount = count;
                        newEntry.driveCount = 0;
                        activeEntries.add(newEntry);
                    }
                }
                totalStorageCapacity = Math.max(totalStorageCapacity + attachedMap.size(), activeEntries.size());
            }

            rebuildMetadata();
        }
    }

    private void loadEntriesFromDrive(ItemStack drive) {
        if (drive.getItem() instanceof ItemDiskDriveItem itemDrive) {
            UUID driveUuid = ItemDiskDriveItem.getOrCreateUUID(drive);
            totalStorageCapacity += itemDrive.getMaxStorageSlots();
            List<StoredItemStack> items = ItemDiskDriveItem.loadItems(player.level().registryAccess(), drive);
            for (StoredItemStack stored : items) {
                if (stored == null || stored.isEmpty()) continue;
                boolean merged = false;
                for (StoredEntry existing : activeEntries) {
                    if (!existing.isFluid && ItemStack.isSameItemSameComponents(existing.itemPrototype, stored.getPrototype())) {
                        existing.driveCount += stored.getCount();
                        existing.count += stored.getCount();
                        if (existing.driveUUID == null) existing.driveUUID = driveUuid;
                        merged = true;
                        break;
                    }
                }
                if (!merged) {
                    StoredEntry newEntry = new StoredEntry(stored.getPrototype(), stored.getCount(), driveUuid);
                    newEntry.driveCount = stored.getCount();
                    newEntry.externalCount = 0;
                    activeEntries.add(newEntry);
                }
            }
        } else if (drive.getItem() instanceof FluidDiskDriveItem fluidDrive) {
            UUID driveUuid = FluidDiskDriveItem.getOrCreateUUID(drive);
            totalStorageCapacity += fluidDrive.getMaxStorageSlots();
            List<StoredFluidStack> fluids = FluidDiskDriveItem.loadFluids(drive);
            for (StoredFluidStack stored : fluids) {
                if (stored == null || stored.isEmpty()) continue;
                String fId = BuiltInRegistries.FLUID.getKey(stored.getFluid()).toString();
                if ("minecraft:milk".equals(fId)) {
                    fId = BuiltInRegistries.FLUID.getKey(net.neoforged.neoforge.common.NeoForgeMod.MILK.get()).toString();
                }
                net.minecraft.core.component.DataComponentPatch patch = stored.getComponents();
                boolean merged = false;
                for (StoredEntry existing : activeEntries) {
                    if (existing.isFluid && existing.fluidId.equals(fId) && existing.fluidComponents.equals(patch)) {
                        existing.count += stored.getAmount();
                        if (existing.driveUUID == null) existing.driveUUID = driveUuid;
                        merged = true;
                        break;
                    }
                }
                if (!merged) {
                    activeEntries.add(new StoredEntry(fId, stored.getAmount(), driveUuid, patch));
                }
            }
        }
    }

    private void rebuildMetadata() {
        activeEntries.removeIf(e -> e == null || e.count <= 0 || (!e.isFluid && (e.itemPrototype == null || e.itemPrototype.isEmpty())));
        slotMetadataMap.clear();
        for (int i = 0; i < activeEntries.size(); i++) {
            StoredEntry entry = activeEntries.get(i);
            CompoundTag meta = new CompoundTag();
            meta.putInt("Slot", i);
            meta.putBoolean("IsFluid", entry.isFluid);
            meta.putString("Hash", entry.getMetadataHash(i));
            meta.putLong("Count", entry.count);
            if (entry.isFluid) {
                meta.putString("Fluid", entry.fluidId);
            }
            slotMetadataMap.put(i, meta);
        }
        incrementRevision();
    }

    // Save all active items and fluids directly into the drive metadata (AE2: only drive-stored items saved to drive)
    public void saveAllDrives() {
        if (!isServer) return;

        synchronized (syncLock) {
            List<StoredItemStack> itemsToSave = new ArrayList<>();
            List<StoredFluidStack> fluidsToSave = new ArrayList<>();

            for (StoredEntry entry : activeEntries) {
                if (entry.count <= 0) continue;
                if (entry.isFluid) {
                    net.minecraft.world.level.material.Fluid fluid = BuiltInRegistries.FLUID.get(Identifier.parse(entry.fluidId))
                            .map(net.minecraft.core.Holder::value)
                            .orElse(Fluids.EMPTY);
                    if (fluid == Fluids.EMPTY && ("minecraft:milk".equals(entry.fluidId) || "neoforge:milk".equals(entry.fluidId))) {
                        fluid = net.neoforged.neoforge.common.NeoForgeMod.MILK.get();
                    }
                    if (fluid != Fluids.EMPTY) {
                        fluidsToSave.add(new StoredFluidStack(fluidsToSave.size(), fluid, entry.count, entry.fluidComponents));
                    }
                } else {
                    if (entry.driveCount > 0) {
                        itemsToSave.add(new StoredItemStack(itemsToSave.size(), entry.itemPrototype, entry.driveCount));
                    }
                }
            }

            TerminalBlockEntity targetBe = this.remoteBlockEntity != null ? this.remoteBlockEntity : this.blockEntity;
            saveEntriesToAllDrives(targetBe, itemsToSave, fluidsToSave);
            if (this.remoteBlockEntity != null) {
                this.remoteBlockEntity.setChanged();
                this.remoteBlockEntity.syncAllOpenMenus(this);
            }
            if (this.blockEntity != null) {
                this.blockEntity.syncAllOpenMenus(this);
            }

            saveTerminalData();
        }
    }

    private void saveEntriesToAllDrives(TerminalBlockEntity targetBe, List<StoredItemStack> itemsToSave, List<StoredFluidStack> fluidsToSave) {
        List<TerminalBlockEntity.AvailableDrive> itemDrives = targetBe != null ? targetBe.getAllItemDrives() : getStandaloneItemDrives();
        List<TerminalBlockEntity.AvailableDrive> fluidDrives = targetBe != null ? targetBe.getAllFluidDrives() : getStandaloneFluidDrives();

        // 1. Distribute items across item drives following the 3-step insertion order
        Map<TerminalBlockEntity.AvailableDrive, List<StoredItemStack>> assignedItems = new LinkedHashMap<>();
        for (TerminalBlockEntity.AvailableDrive d : itemDrives) {
            assignedItems.put(d, new ArrayList<>());
        }

        for (StoredItemStack src : itemsToSave) {
            ItemStack proto = src.getPrototype();
            long count = src.getCount();
            if (count <= 0 || proto.isEmpty()) continue;

            boolean placed = false;

            // Pass 1: Whitelist (Partition) drives matching this item, sorted by priority descending
            for (TerminalBlockEntity.AvailableDrive d : itemDrives) {
                if (!(d.drive().getItem() instanceof ItemDiskDriveItem driveItem)) continue;
                if (ItemDiskDriveItem.getFilterMode(d.drive()) == ItemDiskDriveItem.FilterMode.WHITELIST
                        && ItemDiskDriveItem.canAcceptItem(d.drive(), proto)) {
                    List<StoredItemStack> list = assignedItems.get(d);
                    if (list.size() < driveItem.getMaxStorageSlots()) {
                        list.add(new StoredItemStack(list.size(), proto, count));
                        placed = true;
                        break;
                    }
                }
            }

            // Pass 2: Drives that already contain this item (if not blocked), sorted by priority descending
            if (!placed) {
                for (TerminalBlockEntity.AvailableDrive d : itemDrives) {
                    if (!(d.drive().getItem() instanceof ItemDiskDriveItem driveItem)) continue;
                    if (ItemDiskDriveItem.canAcceptItem(d.drive(), proto)) {
                        List<StoredItemStack> original = ItemDiskDriveItem.loadItems(player.level().registryAccess(), d.drive());
                        boolean had = false;
                        for (StoredItemStack o : original) {
                            if (ItemStack.isSameItemSameComponents(o.getPrototype(), proto)) {
                                had = true;
                                break;
                            }
                        }
                        if (had) {
                            List<StoredItemStack> list = assignedItems.get(d);
                            if (list.size() < driveItem.getMaxStorageSlots()) {
                                list.add(new StoredItemStack(list.size(), proto, count));
                                placed = true;
                                break;
                            }
                        }
                    }
                }
            }

            // Pass 3: Any remaining non-full, non-blocked drives, sorted by priority descending
            if (!placed) {
                for (TerminalBlockEntity.AvailableDrive d : itemDrives) {
                    if (!(d.drive().getItem() instanceof ItemDiskDriveItem driveItem)) continue;
                    if (ItemDiskDriveItem.canAcceptItem(d.drive(), proto)) {
                        List<StoredItemStack> list = assignedItems.get(d);
                        if (list.size() < driveItem.getMaxStorageSlots()) {
                            list.add(new StoredItemStack(list.size(), proto, count));
                            placed = true;
                            break;
                        }
                    }
                }
            }
        }

        for (Map.Entry<TerminalBlockEntity.AvailableDrive, List<StoredItemStack>> entry : assignedItems.entrySet()) {
            TerminalBlockEntity.AvailableDrive d = entry.getKey();
            ItemDiskDriveItem.saveItems(player.level().registryAccess(), d.drive(), entry.getValue());
            if (d.drive().getItem() instanceof ItemDiskDriveItem driveItem && driveItem.getTier().isCreative()) {
                ItemDiskDriveItem.ensureStockedCreativeDrive(player.level().registryAccess(), d.drive(), true);
            }
            d.saver().accept(d.drive());
            d.markDirty().run();
        }

        // 2. Distribute fluids across fluid drives
        Map<TerminalBlockEntity.AvailableDrive, List<StoredFluidStack>> assignedFluids = new LinkedHashMap<>();
        for (TerminalBlockEntity.AvailableDrive d : fluidDrives) {
            assignedFluids.put(d, new ArrayList<>());
        }

        for (StoredFluidStack src : fluidsToSave) {
            if (src.getAmount() <= 0) continue;
            boolean placed = false;

            for (TerminalBlockEntity.AvailableDrive d : fluidDrives) {
                if (!(d.drive().getItem() instanceof FluidDiskDriveItem driveItem)) continue;
                List<StoredFluidStack> original = FluidDiskDriveItem.loadFluids(d.drive());
                boolean had = false;
                for (StoredFluidStack o : original) {
                    if (o.matches(src)) {
                        had = true;
                        break;
                    }
                }
                if (had) {
                    List<StoredFluidStack> list = assignedFluids.get(d);
                    if (list.size() < driveItem.getMaxStorageSlots()) {
                        list.add(new StoredFluidStack(list.size(), src.getFluid(), src.getAmount(), src.getComponents()));
                        placed = true;
                        break;
                    }
                }
            }

            if (!placed) {
                for (TerminalBlockEntity.AvailableDrive d : fluidDrives) {
                    if (!(d.drive().getItem() instanceof FluidDiskDriveItem driveItem)) continue;
                    List<StoredFluidStack> list = assignedFluids.get(d);
                    if (list.size() < driveItem.getMaxStorageSlots()) {
                        list.add(new StoredFluidStack(list.size(), src.getFluid(), src.getAmount(), src.getComponents()));
                        placed = true;
                        break;
                    }
                }
            }
        }

        for (Map.Entry<TerminalBlockEntity.AvailableDrive, List<StoredFluidStack>> entry : assignedFluids.entrySet()) {
            TerminalBlockEntity.AvailableDrive d = entry.getKey();
            FluidDiskDriveItem.saveFluids(d.drive(), entry.getValue());
            if (d.drive().getItem() instanceof FluidDiskDriveItem fDrive && fDrive.getTier().isCreative()) {
                FluidDiskDriveItem.ensureStockedCreativeFluidDrive(d.drive(), true);
            }
            d.saver().accept(d.drive());
            d.markDirty().run();
        }
    }

    private List<TerminalBlockEntity.AvailableDrive> getStandaloneDrives() {
        List<TerminalBlockEntity.AvailableDrive> list = new ArrayList<>();
        if (!driveContainer.getItem(0).isEmpty()) {
            list.add(new TerminalBlockEntity.AvailableDrive(driveContainer.getItem(0), 0, st -> driveContainer.setItem(0, st), () -> {}, false, null));
        }
        if (!driveContainer.getItem(1).isEmpty()) {
            list.add(new TerminalBlockEntity.AvailableDrive(driveContainer.getItem(1), 0, st -> driveContainer.setItem(1, st), () -> {}, false, null));
        }
        return list;
    }

    private List<TerminalBlockEntity.AvailableDrive> getStandaloneItemDrives() {
        List<TerminalBlockEntity.AvailableDrive> list = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            final int slotIdx = i;
            if (!driveContainer.getItem(slotIdx).isEmpty() && driveContainer.getItem(slotIdx).getItem() instanceof ItemDiskDriveItem) {
                list.add(new TerminalBlockEntity.AvailableDrive(driveContainer.getItem(slotIdx), 0, st -> driveContainer.setItem(slotIdx, st), () -> {}, false, null));
            }
        }
        return list;
    }

    private List<TerminalBlockEntity.AvailableDrive> getStandaloneFluidDrives() {
        List<TerminalBlockEntity.AvailableDrive> list = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            final int slotIdx = i;
            if (!driveContainer.getItem(slotIdx).isEmpty() && driveContainer.getItem(slotIdx).getItem() instanceof FluidDiskDriveItem) {
                list.add(new TerminalBlockEntity.AvailableDrive(driveContainer.getItem(slotIdx), 0, st -> driveContainer.setItem(slotIdx, st), () -> {}, false, null));
            }
        }
        return list;
    }

    private void loadTerminalData() {
        this.isLoading = true;
        try {
            if (this.blockEntity != null) {
                this.terminalHeight = blockEntity.getTerminalHeight();
                this.blockMagnetMode = blockEntity.getBlockMagnetMode();
                this.magnetPickupToTerminal = (this.blockMagnetMode == 0);
                this.craftMultiplier = blockEntity.getCraftMultiplier();
                for (int i = 0; i < 9; i++) {
                    this.craftSlots.setItem(i, blockEntity.getCraftingContainer().getItem(i));
                }
                for (int i = 0; i < 3; i++) {
                    this.smelterContainer.setItem(i, blockEntity.getSmelterContainer().getItem(i));
                }
                for (int i = 0; i < 5; i++) {
                    this.brewingContainer.setItem(i, blockEntity.getBrewingContainer().getItem(i));
                }
                for (int i = 0; i < 2; i++) {
                    this.anvilContainer.setItem(i, blockEntity.getAnvilContainer().getItem(i));
                    this.enchantingContainer.setItem(i, blockEntity.getEnchantingContainer().getItem(i));
                    this.cartographyContainer.setItem(i, blockEntity.getCartographyContainer().getItem(i));
                    this.grindstoneContainer.setItem(i, blockEntity.getGrindstoneContainer().getItem(i));
                }
                for (int i = 0; i < 3; i++) {
                    this.smithingContainer.setItem(i, blockEntity.getSmithingContainer().getItem(i));
                }
                this.stonecutterContainer.setItem(0, blockEntity.getStonecutterContainer().getItem(0));
                this.activeLeftPanel = blockEntity.getActiveLeftPanel();
                this.tradingHallContainer.setItem(0, blockEntity.getTradingHallContainer().getItem(0));
                this.modularCardContainer.setItem(0, blockEntity.getModularCardContainer().getItem(0));
                for (int i = 0; i < VILLAGER_POD_SLOTS; i++) {
                    this.villagerPodContainer.setItem(i, blockEntity.getVillagerPodContainer().getItem(i));
                }
                this.farmChipContainer.setItem(0, blockEntity.getFarmChipContainer().getItem(0));
                for (int i = 0; i < com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT; i++) {
                    this.agricultureContainer.setItem(i, blockEntity.getAgricultureContainer().getItem(i));
                }
                this.farmBoneMealContainer.setItem(0, blockEntity.getFarmBoneMealContainer().getItem(0));
                this.ranchCardContainer.setItem(0, blockEntity.getRanchCardContainer().getItem(0));
                for (int i = 0; i < TerminalBlockEntity.RANCH_SOCKETS_COUNT; i++) {
                    this.ranchCapsuleContainer.setItem(i, blockEntity.getRanchCapsuleContainer().getItem(i));
                }
                this.ranchProgress = blockEntity.getRanchProgress();
                for (int i = 0; i < TerminalBlockEntity.RANCH_SOCKETS_COUNT; i++) {
                    this.beeHoneyLevels[i] = blockEntity.getBeeHoneyLevel(i);
                    this.beeTickProgress[i] = blockEntity.getBeeTickProgress(i);
                }
                this.mobGrindModuleContainer.setItem(0, blockEntity.getMobGrindModuleContainer().getItem(0));
                this.mobCanisterContainer.setItem(0, blockEntity.getMobCanisterContainer().getItem(0));
                this.mobGrinderProgress = blockEntity.getMobGrinderProgress();
                refreshActiveVillager();
                updateCraftingResult();
                updateCartographyResult();
                updateGrindstoneResult();
                updateSmithingResult();
                return;
            }

            if (this.terminalStack.isEmpty()) return;
            CustomData customData = this.terminalStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
            CompoundTag tag = customData.copyTag();

            // Load Drives
            tag.getList("Drives").ifPresent(list -> {
                for (int i = 0; i < list.size(); i++) {
                    list.getCompound(i).ifPresent(driveTag -> {
                        int slot = driveTag.getIntOr("Bay", -1);
                        if (slot >= 0 && slot < 2) {
                            ItemStack stack = TerminalItem.loadItem(driveTag, "Item", player.level().registryAccess());
                            if (!stack.isEmpty()) {
                                this.driveContainer.setItem(slot, stack);
                            }
                        }
                    });
                }
            });

            // Load Upgrades
            tag.getList("Upgrades").ifPresent(list -> {
                for (int i = 0; i < list.size(); i++) {
                    list.getCompound(i).ifPresent(upgTag -> {
                        int slot = upgTag.getIntOr("Slot", -1);
                        if (slot >= 0 && slot < UPGRADE_SLOTS_COUNT) {
                            ItemStack stack = TerminalItem.loadItem(upgTag, "Item", player.level().registryAccess());
                            if (!stack.isEmpty()) {
                                this.upgradeContainer.setItem(slot, stack);
                            }
                        }
                    });
                }
            });

            // Load Wireless Card
            this.wirelessContainer.setItem(0, ItemStack.EMPTY);
            tag.getCompound("WirelessCard").ifPresent(wTag -> {
                ItemStack wCard = TerminalItem.loadItem(wTag, "Item", player.level().registryAccess());
                this.wirelessContainer.setItem(0, wCard);
            });

            // Load Active Module
            if (tag.contains("ActiveModule")) {
                int modOrd = tag.getIntOr("ActiveModule", 0);
                if (modOrd >= 0 && modOrd < ModuleType.values().length) {
                    this.activeModule = ModuleType.values()[modOrd];
                }
            }
            if (tag.contains("ActiveRightFarm")) {
                int farmOrd = tag.getIntOr("ActiveRightFarm", -1);
                FarmType[] vals = FarmType.values();
                if (farmOrd >= 0 && farmOrd < vals.length) {
                    this.activeRightFarmType = vals[farmOrd];
                } else {
                    this.activeRightFarmType = null;
                }
            } else {
                this.activeRightFarmType = null;
            }
            this.workstationPanelOpen = tag.getBooleanOr("WorkstationPanelOpen", false);
            if (!this.workstationPanelOpen) {
                this.activeModule = ModuleType.NONE;
                this.activeRightFarmType = null;
            }

            // Load Smelter Workstation Memory
            tag.getCompound("Smelter").ifPresent(smelterTag -> {
                smelterContainer.setItem(0, TerminalItem.loadItem(smelterTag, "Input", player.level().registryAccess()));
                smelterContainer.setItem(1, TerminalItem.loadItem(smelterTag, "Fuel", player.level().registryAccess()));
                smelterContainer.setItem(2, TerminalItem.loadItem(smelterTag, "Output", player.level().registryAccess()));
                smelterCookTime = smelterTag.getIntOr("CookTime", 0);
                smelterCookDuration = smelterTag.getIntOr("CookDuration", 200);
                smelterBurnTime = smelterTag.getIntOr("BurnTime", 0);
                smelterMaxBurnTime = smelterTag.getIntOr("MaxBurnTime", 0);
            });

            // Load Brewing Stand Workstation Memory
            tag.getCompound("Brewing").ifPresent(brewTag -> {
                brewingContainer.setItem(0, TerminalItem.loadItem(brewTag, "FuelStack", player.level().registryAccess()));
                brewingContainer.setItem(1, TerminalItem.loadItem(brewTag, "Ingredient", player.level().registryAccess()));
                brewingContainer.setItem(2, TerminalItem.loadItem(brewTag, "Potion0", player.level().registryAccess()));
                brewingContainer.setItem(3, TerminalItem.loadItem(brewTag, "Potion1", player.level().registryAccess()));
                brewingContainer.setItem(4, TerminalItem.loadItem(brewTag, "Potion2", player.level().registryAccess()));
                brewingTime = brewTag.getIntOr("BrewTime", 0);
                brewingFuel = brewTag.getIntOr("BrewFuel", 0);
            });

            // Load Anvil Workstation Memory
            tag.getCompound("Anvil").ifPresent(anvilTag -> {
                anvilContainer.setItem(0, TerminalItem.loadItem(anvilTag, "Slot0", player.level().registryAccess()));
                anvilContainer.setItem(1, TerminalItem.loadItem(anvilTag, "Slot1", player.level().registryAccess()));
                updateAnvilResult();
            });

            // Load Stonecutter Workstation Memory
            tag.getCompound("Stonecutter").ifPresent(scTag -> {
                stonecutterContainer.setItem(0, TerminalItem.loadItem(scTag, "Slot0", player.level().registryAccess()));
                updateStonecutterResult();
            });

            // Load Enchanting Table Workstation Memory
            tag.getCompound("Enchanting").ifPresent(enchTag -> {
                enchantingContainer.setItem(0, TerminalItem.loadItem(enchTag, "Slot0", player.level().registryAccess()));
                enchantingContainer.setItem(1, TerminalItem.loadItem(enchTag, "Slot1", player.level().registryAccess()));
                updateEnchantmentOffers();
            });

            // Load 3x3 Crafting Grid Memory
            tag.getCompound("CraftingGrid").ifPresent(craftTag -> {
                for (int i = 0; i < 9; i++) {
                    craftSlots.setItem(i, TerminalItem.loadItem(craftTag, "Slot" + i, player.level().registryAccess()));
                }
                updateCraftingResult();
            });

            // Load Cartography Workstation Memory
            tag.getCompound("Cartography").ifPresent(cartTag -> {
                cartographyContainer.setItem(0, TerminalItem.loadItem(cartTag, "Slot0", player.level().registryAccess()));
                cartographyContainer.setItem(1, TerminalItem.loadItem(cartTag, "Slot1", player.level().registryAccess()));
                updateCartographyResult();
            });

            // Load Grindstone Workstation Memory
            tag.getCompound("Grindstone").ifPresent(grindTag -> {
                grindstoneContainer.setItem(0, TerminalItem.loadItem(grindTag, "Slot0", player.level().registryAccess()));
                grindstoneContainer.setItem(1, TerminalItem.loadItem(grindTag, "Slot1", player.level().registryAccess()));
                updateGrindstoneResult();
            });

            // Load Smithing Workstation Memory
            tag.getCompound("Smithing").ifPresent(smithTag -> {
                smithingContainer.setItem(0, TerminalItem.loadItem(smithTag, "Template", player.level().registryAccess()));
                smithingContainer.setItem(1, TerminalItem.loadItem(smithTag, "Base", player.level().registryAccess()));
                smithingContainer.setItem(2, TerminalItem.loadItem(smithTag, "Addition", player.level().registryAccess()));
                updateSmithingResult();
            });

            // Load Left Panel, Trading Hall, and Villager Pods
            this.activeLeftPanel = LeftPanel.fromOrdinal(tag.getIntOr("ActiveLeftPanel", 0));
            this.activeTradingStallIndex = tag.getIntOr("ActiveTradingStallIndex", -1);
            this.tradingHallContainer.setItem(0, ItemStack.EMPTY);
            tag.getCompound("TradingHallCard").ifPresent(cTag -> {
                tradingHallContainer.setItem(0, TerminalItem.loadItem(cTag, "Card", player.level().registryAccess()));
            });
            this.modularCardContainer.setItem(0, ItemStack.EMPTY);
            tag.getCompound("ModularCard").ifPresent(cTag -> {
                modularCardContainer.setItem(0, TerminalItem.loadItem(cTag, "Card", player.level().registryAccess()));
            });
            if (!hasModularCard() && this.activeLeftPanel == LeftPanel.UPGRADES) {
                this.activeLeftPanel = LeftPanel.NONE;
            }
            if (!hasTradingHallChip() && this.activeLeftPanel == LeftPanel.TRADING_HALL) {
                this.activeLeftPanel = LeftPanel.NONE;
            }
            if (tag.contains("VillagerPods")) {
                tag.getList("VillagerPods").ifPresent(vpList -> {
                    for (int i = 0; i < vpList.size(); i++) {
                        vpList.getCompound(i).ifPresent(itemTag -> {
                            int slot = itemTag.getIntOr("Slot", -1);
                            if (slot >= 0 && slot < VILLAGER_POD_SLOTS) {
                                villagerPodContainer.setItem(slot, TerminalItem.loadItem(itemTag, "Item", player.level().registryAccess()));
                            }
                        });
                    }
                });
            } else {
                tag.getCompound("VillagerPod").ifPresent(pTag -> {
                    villagerPodContainer.setItem(0, TerminalItem.loadItem(pTag, "Villager", player.level().registryAccess()));
                    villagerPodContainer.setItem(1, TerminalItem.loadItem(pTag, "Workstation", player.level().registryAccess()));
                });
            }
            refreshActiveVillager();

            // Load Modular Farm & Agriculture
            this.farmChipContainer.setItem(0, ItemStack.EMPTY);
            tag.getCompound("FarmChip").ifPresent(cTag -> {
                this.farmChipContainer.setItem(0, TerminalItem.loadItem(cTag, "Chip", player.level().registryAccess()));
            });
            for (int i = 0; i < com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT; i++) {
                this.agricultureContainer.setItem(i, ItemStack.EMPTY);
            }
            tag.getList("AgricultureChips").ifPresent(list -> {
                for (int i = 0; i < list.size(); i++) {
                    list.getCompound(i).ifPresent(agTag -> {
                        int slot = agTag.getIntOr("Slot", -1);
                        if (slot >= 0 && slot < com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT) {
                            ItemStack stack = TerminalItem.loadItem(agTag, "Item", player.level().registryAccess());
                            if (!stack.isEmpty()) {
                                this.agricultureContainer.setItem(slot, stack);
                            }
                        }
                    });
                }
            });
            this.farmBoneMealContainer.setItem(0, ItemStack.EMPTY);
            tag.getCompound("FarmBoneMeal").ifPresent(fTag -> {
                this.farmBoneMealContainer.setItem(0, TerminalItem.loadItem(fTag, "Item", player.level().registryAccess()));
            });

            tag.getCompound("FarmsData").ifPresent(farmsData -> {
                for (FarmType ft : FarmType.values()) {
                    SimpleContainer grid = clientFarmGridContainers.get(ft);
                    int[] destStages = clientFarmGrowthStagesMap.get(ft);
                    if (grid != null && destStages != null) {
                        for (int i = 0; i < TerminalBlockEntity.FARM_GRID_SIZE; i++) {
                            grid.setItem(i, ItemStack.EMPTY);
                        }
                        farmsData.getCompound(ft.name()).ifPresent(ftTag -> {
                            ftTag.getList("Grid").ifPresent(list -> {
                                for (int i = 0; i < list.size(); i++) {
                                    list.getCompound(i).ifPresent(itemTag -> {
                                        int slot = itemTag.getIntOr("Slot", -1);
                                        if (slot >= 0 && slot < TerminalBlockEntity.FARM_GRID_SIZE) {
                                            grid.setItem(slot, TerminalItem.loadItem(itemTag, "Item", player.level().registryAccess()));
                                        }
                                    });
                                }
                            });
                            int[] st = ftTag.getIntArray("GrowthStages").orElse(new int[0]);
                            if (st.length == TerminalBlockEntity.FARM_GRID_SIZE) {
                                System.arraycopy(st, 0, destStages, 0, TerminalBlockEntity.FARM_GRID_SIZE);
                            } else {
                                Arrays.fill(destStages, 0);
                            }
                        });
                    }
                }
            });

            if (!hasFarmChip() && this.activeLeftPanel == LeftPanel.FARM) {
                this.activeLeftPanel = LeftPanel.NONE;
            }

            // Load Modular Husbandry & Ranching
            this.ranchCardContainer.setItem(0, ItemStack.EMPTY);
            tag.getCompound("RanchCard").ifPresent(cTag -> {
                this.ranchCardContainer.setItem(0, TerminalItem.loadItem(cTag, "Card", player.level().registryAccess()));
            });
            for (int i = 0; i < TerminalBlockEntity.RANCH_SOCKETS_COUNT; i++) {
                this.ranchCapsuleContainer.setItem(i, ItemStack.EMPTY);
            }
            tag.getList("RanchCapsules").ifPresent(list -> {
                for (int i = 0; i < list.size(); i++) {
                    list.getCompound(i).ifPresent(itemTag -> {
                        int slot = itemTag.getIntOr("Slot", -1);
                        if (slot >= 0 && slot < TerminalBlockEntity.RANCH_SOCKETS_COUNT) {
                            this.ranchCapsuleContainer.setItem(slot, TerminalItem.loadItem(itemTag, "Item", player.level().registryAccess()));
                        }
                    });
                }
            });
            this.ranchProgress = tag.getIntOr("RanchProgress", 0);
            int[] loadedLevels = tag.getIntArray("BeeHoneyLevels").orElse(new int[TerminalBlockEntity.RANCH_SOCKETS_COUNT]);
            System.arraycopy(loadedLevels, 0, this.beeHoneyLevels, 0, Math.min(loadedLevels.length, TerminalBlockEntity.RANCH_SOCKETS_COUNT));
            int[] loadedProgress = tag.getIntArray("BeeTickProgress").orElse(new int[TerminalBlockEntity.RANCH_SOCKETS_COUNT]);
            System.arraycopy(loadedProgress, 0, this.beeTickProgress, 0, Math.min(loadedProgress.length, TerminalBlockEntity.RANCH_SOCKETS_COUNT));

            if (!hasModularRanchingCard() && this.activeLeftPanel == LeftPanel.RANCHING) {
                this.activeLeftPanel = LeftPanel.NONE;
            }

            // Load Mob Grinding System
            this.mobGrindModuleContainer.setItem(0, ItemStack.EMPTY);
            tag.getCompound("MobGrindModule").ifPresent(cTag -> {
                this.mobGrindModuleContainer.setItem(0, TerminalItem.loadItem(cTag, "Module", player.level().registryAccess()));
            });
            this.mobCanisterContainer.setItem(0, ItemStack.EMPTY);
            tag.getCompound("MobCanister").ifPresent(cTag -> {
                this.mobCanisterContainer.setItem(0, TerminalItem.loadItem(cTag, "Canister", player.level().registryAccess()));
            });
            this.mobGrinderProgress = tag.getIntOr("MobGrinderProgress", 0);
            if (!hasMobGrindModule() && this.activeLeftPanel == LeftPanel.MOB_GRINDER) {
                this.activeLeftPanel = LeftPanel.NONE;
            }

            // Load Terminal Height & Magnet Option
            this.terminalHeight = TerminalHeight.fromOrdinal(tag.getIntOr("TerminalHeight", 0));
            this.blockMagnetMode = tag.getIntOr("BlockMagnetMode", 0);
            this.handheldMagnetMode = tag.getIntOr("HandheldMagnetMode", tag.getBooleanOr("MagnetPickupToTerminal", true) ? 0 : 1);
            this.suitMagnetMode = tag.getIntOr("SuitMagnetMode", tag.getBooleanOr("MagnetPickupToTerminal", true) ? 0 : 1);
            this.magnetPickupToTerminal = isMagnetPickupToTerminal();

            // Load Craft Multiplier
            this.craftMultiplier = tag.getIntOr("CraftMultiplier", 64);
        } finally {
            this.isLoading = false;
        }
    }

    private void saveTerminalData() {
        if (!isServer || this.isLoading) return;
        if (this.blockEntity != null) {
            blockEntity.setTerminalHeight(this.terminalHeight);
            blockEntity.setBlockMagnetMode(this.blockMagnetMode);
            blockEntity.setCraftMultiplier(this.craftMultiplier);
            for (int i = 0; i < 2; i++) {
                blockEntity.getDriveContainer().setItem(i, this.driveContainer.getItem(i));
            }
            for (int i = 0; i < UPGRADE_SLOTS_COUNT; i++) {
                blockEntity.getUpgradeContainer().setItem(i, this.upgradeContainer.getItem(i));
            }
            blockEntity.getWirelessSlot().setItem(0, this.wirelessContainer.getItem(0));
            for (int i = 0; i < 9; i++) {
                blockEntity.getCraftingContainer().setItem(i, this.craftSlots.getItem(i));
            }
            for (int i = 0; i < 3; i++) {
                blockEntity.getSmelterContainer().setItem(i, this.smelterContainer.getItem(i));
            }
            for (int i = 0; i < 5; i++) {
                blockEntity.getBrewingContainer().setItem(i, this.brewingContainer.getItem(i));
            }
            for (int i = 0; i < 2; i++) {
                blockEntity.getAnvilContainer().setItem(i, this.anvilContainer.getItem(i));
                blockEntity.getEnchantingContainer().setItem(i, this.enchantingContainer.getItem(i));
                blockEntity.getCartographyContainer().setItem(i, this.cartographyContainer.getItem(i));
                blockEntity.getGrindstoneContainer().setItem(i, this.grindstoneContainer.getItem(i));
            }
            for (int i = 0; i < 3; i++) {
                blockEntity.getSmithingContainer().setItem(i, this.smithingContainer.getItem(i));
            }
            blockEntity.getStonecutterContainer().setItem(0, this.stonecutterContainer.getItem(0));
            blockEntity.setActiveLeftPanel(this.activeLeftPanel);
            blockEntity.getTradingHallContainer().setItem(0, this.tradingHallContainer.getItem(0));
            blockEntity.getModularCardContainer().setItem(0, this.modularCardContainer.getItem(0));
            for (int i = 0; i < VILLAGER_POD_SLOTS; i++) {
                blockEntity.getVillagerPodContainer().setItem(i, this.villagerPodContainer.getItem(i));
            }
            blockEntity.getFarmChipContainer().setItem(0, this.farmChipContainer.getItem(0));
            for (int i = 0; i < com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT; i++) {
                blockEntity.getAgricultureContainer().setItem(i, this.agricultureContainer.getItem(i));
            }
            blockEntity.getFarmBoneMealContainer().setItem(0, this.farmBoneMealContainer.getItem(0));
            blockEntity.getRanchCardContainer().setItem(0, this.ranchCardContainer.getItem(0));
            for (int i = 0; i < TerminalBlockEntity.RANCH_SOCKETS_COUNT; i++) {
                blockEntity.getRanchCapsuleContainer().setItem(i, this.ranchCapsuleContainer.getItem(i));
            }
            blockEntity.setRanchProgress(this.ranchProgress);
            blockEntity.getMobGrindModuleContainer().setItem(0, this.mobGrindModuleContainer.getItem(0));
            blockEntity.getMobCanisterContainer().setItem(0, this.mobCanisterContainer.getItem(0));
            blockEntity.setMobGrinderProgress(this.mobGrinderProgress);
            blockEntity.setChanged();
            return;
        }

        if (this.terminalStack.isEmpty()) return;
        CustomData customData = this.terminalStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();

        // Save Drives
        ListTag drivesList = new ListTag();
        for (int bay = 0; bay < 2; bay++) {
            ItemStack stack = driveContainer.getItem(bay);
            if (!stack.isEmpty()) {
                CompoundTag driveTag = new CompoundTag();
                driveTag.putInt("Bay", bay);
                ItemStack.CODEC.encodeStart(player.level().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), stack)
                        .resultOrPartial()
                        .ifPresent(itemTag -> driveTag.put("Item", itemTag));
                drivesList.add(driveTag);
            }
        }
        tag.put("Drives", drivesList);

        // Save Upgrades
        ListTag upgList = new ListTag();
        for (int i = 0; i < UPGRADE_SLOTS_COUNT; i++) {
            ItemStack stack = upgradeContainer.getItem(i);
            if (!stack.isEmpty()) {
                CompoundTag upgTag = new CompoundTag();
                upgTag.putInt("Slot", i);
                ItemStack.CODEC.encodeStart(player.level().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), stack)
                        .resultOrPartial()
                        .ifPresent(itemTag -> upgTag.put("Item", itemTag));
                upgList.add(upgTag);
            }
        }
        tag.put("Upgrades", upgList);

        // Save Wireless Card
        ItemStack wCard = this.wirelessContainer.getItem(0);
        if (!wCard.isEmpty()) {
            CompoundTag wt = new CompoundTag();
            TerminalItem.saveItem(wt, "Item", wCard, player.level().registryAccess());
            tag.put("WirelessCard", wt);
        } else {
            tag.remove("WirelessCard");
        }

        // Save Active Module
        tag.putInt("ActiveModule", activeModule.ordinal());
        if (activeRightFarmType != null) {
            tag.putInt("ActiveRightFarm", activeRightFarmType.ordinal());
        } else {
            tag.remove("ActiveRightFarm");
        }
        tag.putBoolean("WorkstationPanelOpen", isWorkstationPanelOpen());

        // Save Smelter Workstation Memory
        CompoundTag smelterTag = new CompoundTag();
        TerminalItem.saveItem(smelterTag, "Input", smelterContainer.getItem(0), player.level().registryAccess());
        TerminalItem.saveItem(smelterTag, "Fuel", smelterContainer.getItem(1), player.level().registryAccess());
        TerminalItem.saveItem(smelterTag, "Output", smelterContainer.getItem(2), player.level().registryAccess());
        smelterTag.putInt("CookTime", smelterCookTime);
        smelterTag.putInt("CookDuration", smelterCookDuration);
        smelterTag.putInt("BurnTime", smelterBurnTime);
        smelterTag.putInt("MaxBurnTime", smelterMaxBurnTime);
        tag.put("Smelter", smelterTag);

        // Save Brewing Stand Workstation Memory
        CompoundTag brewTag = new CompoundTag();
        TerminalItem.saveItem(brewTag, "FuelStack", brewingContainer.getItem(0), player.level().registryAccess());
        TerminalItem.saveItem(brewTag, "Ingredient", brewingContainer.getItem(1), player.level().registryAccess());
        TerminalItem.saveItem(brewTag, "Potion0", brewingContainer.getItem(2), player.level().registryAccess());
        TerminalItem.saveItem(brewTag, "Potion1", brewingContainer.getItem(3), player.level().registryAccess());
        TerminalItem.saveItem(brewTag, "Potion2", brewingContainer.getItem(4), player.level().registryAccess());
        brewTag.putInt("BrewTime", brewingTime);
        brewTag.putInt("BrewFuel", brewingFuel);
        tag.put("Brewing", brewTag);

        // Save Anvil Workstation Memory
        CompoundTag anvilTag = new CompoundTag();
        TerminalItem.saveItem(anvilTag, "Slot0", anvilContainer.getItem(0), player.level().registryAccess());
        TerminalItem.saveItem(anvilTag, "Slot1", anvilContainer.getItem(1), player.level().registryAccess());
        tag.put("Anvil", anvilTag);

        // Save Stonecutter Workstation Memory
        CompoundTag scTag = new CompoundTag();
        TerminalItem.saveItem(scTag, "Slot0", stonecutterContainer.getItem(0), player.level().registryAccess());
        tag.put("Stonecutter", scTag);

        // Save Enchanting Table Workstation Memory
        CompoundTag enchTag = new CompoundTag();
        TerminalItem.saveItem(enchTag, "Slot0", enchantingContainer.getItem(0), player.level().registryAccess());
        TerminalItem.saveItem(enchTag, "Slot1", enchantingContainer.getItem(1), player.level().registryAccess());
        tag.put("Enchanting", enchTag);
        tag.putInt("EnchCost0", costs[0]);
        tag.putInt("EnchCost1", costs[1]);
        tag.putInt("EnchCost2", costs[2]);
        tag.putInt("EnchClue0", enchantClue[0]);
        tag.putInt("EnchClue1", enchantClue[1]);
        tag.putInt("EnchClue2", enchantClue[2]);
        tag.putInt("LevelClue0", levelClue[0]);
        tag.putInt("LevelClue1", levelClue[1]);
        tag.putInt("LevelClue2", levelClue[2]);

        // Save 3x3 Crafting Grid Memory
        CompoundTag craftTag = new CompoundTag();
        for (int i = 0; i < 9; i++) {
            TerminalItem.saveItem(craftTag, "Slot" + i, craftSlots.getItem(i), player.level().registryAccess());
        }
        tag.put("CraftingGrid", craftTag);

        // Save Cartography Workstation Memory
        CompoundTag cartTag = new CompoundTag();
        TerminalItem.saveItem(cartTag, "Slot0", cartographyContainer.getItem(0), player.level().registryAccess());
        TerminalItem.saveItem(cartTag, "Slot1", cartographyContainer.getItem(1), player.level().registryAccess());
        tag.put("Cartography", cartTag);

        // Save Grindstone Workstation Memory
        CompoundTag grindTag = new CompoundTag();
        TerminalItem.saveItem(grindTag, "Slot0", grindstoneContainer.getItem(0), player.level().registryAccess());
        TerminalItem.saveItem(grindTag, "Slot1", grindstoneContainer.getItem(1), player.level().registryAccess());
        tag.put("Grindstone", grindTag);

        // Save Smithing Workstation Memory
        CompoundTag smithTag = new CompoundTag();
        TerminalItem.saveItem(smithTag, "Template", smithingContainer.getItem(0), player.level().registryAccess());
        TerminalItem.saveItem(smithTag, "Base", smithingContainer.getItem(1), player.level().registryAccess());
        TerminalItem.saveItem(smithTag, "Addition", smithingContainer.getItem(2), player.level().registryAccess());
        tag.put("Smithing", smithTag);

        // Save Left Panel, Trading Hall, and Villager Pods
        if (!hasModularCard() && this.activeLeftPanel == LeftPanel.UPGRADES) {
            this.activeLeftPanel = LeftPanel.NONE;
        }
        if (!hasTradingHallChip() && this.activeLeftPanel == LeftPanel.TRADING_HALL) {
            this.activeLeftPanel = LeftPanel.NONE;
        }
        tag.putInt("ActiveLeftPanel", this.activeLeftPanel.ordinal());
        tag.putInt("ActiveTradingStallIndex", this.activeTradingStallIndex);

        ItemStack thCard = tradingHallContainer.getItem(0);
        if (!thCard.isEmpty()) {
            CompoundTag thTag = new CompoundTag();
            TerminalItem.saveItem(thTag, "Card", thCard, player.level().registryAccess());
            tag.put("TradingHallCard", thTag);
        } else {
            tag.remove("TradingHallCard");
        }

        ItemStack modCard = modularCardContainer.getItem(0);
        if (!modCard.isEmpty()) {
            CompoundTag modTag = new CompoundTag();
            TerminalItem.saveItem(modTag, "Card", modCard, player.level().registryAccess());
            tag.put("ModularCard", modTag);
        } else {
            tag.remove("ModularCard");
        }

        ListTag vpList = new ListTag();
        for (int i = 0; i < VILLAGER_POD_SLOTS; i++) {
            ItemStack s = villagerPodContainer.getItem(i);
            if (!s.isEmpty()) {
                CompoundTag itemTag = new CompoundTag();
                itemTag.putInt("Slot", i);
                TerminalItem.saveItem(itemTag, "Item", s, player.level().registryAccess());
                vpList.add(itemTag);
            }
        }
        tag.put("VillagerPods", vpList);

        // Save Modular Farm & Agriculture
        ItemStack farmChip = farmChipContainer.getItem(0);
        if (!farmChip.isEmpty()) {
            CompoundTag fcTag = new CompoundTag();
            TerminalItem.saveItem(fcTag, "Chip", farmChip, player.level().registryAccess());
            tag.put("FarmChip", fcTag);
        } else {
            tag.remove("FarmChip");
        }

        ListTag agChipsList = new ListTag();
        for (int i = 0; i < com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT; i++) {
            ItemStack stack = agricultureContainer.getItem(i);
            if (!stack.isEmpty()) {
                CompoundTag agTag = new CompoundTag();
                agTag.putInt("Slot", i);
                TerminalItem.saveItem(agTag, "Item", stack, player.level().registryAccess());
                agChipsList.add(agTag);
            }
        }
        tag.put("AgricultureChips", agChipsList);

        ItemStack fbm = farmBoneMealContainer.getItem(0);
        if (!fbm.isEmpty()) {
            CompoundTag fbmTag = new CompoundTag();
            TerminalItem.saveItem(fbmTag, "Item", fbm, player.level().registryAccess());
            tag.put("FarmBoneMeal", fbmTag);
        } else {
            tag.remove("FarmBoneMeal");
        }

        // Save isolated grids & stages for all 28 FarmTypes
        CompoundTag farmsDataTag = new CompoundTag();
        for (FarmType ft : FarmType.values()) {
            CompoundTag ftTag = new CompoundTag();
            SimpleContainer grid = getFarmGridContainer(ft);
            ListTag gList = new ListTag();
            for (int i = 0; i < TerminalBlockEntity.FARM_GRID_SIZE; i++) {
                ItemStack s = grid.getItem(i);
                if (!s.isEmpty()) {
                    CompoundTag itemTag = new CompoundTag();
                    itemTag.putInt("Slot", i);
                    TerminalItem.saveItem(itemTag, "Item", s, player.level().registryAccess());
                    gList.add(itemTag);
                }
            }
            ftTag.put("Grid", gList);
            ftTag.putIntArray("GrowthStages", getFarmGrowthStages(ft));
            farmsDataTag.put(ft.name(), ftTag);
        }
        tag.put("FarmsData", farmsDataTag);

        // Active farm grid fallback
        SimpleContainer activeGrid = getFarmGridContainer();
        ListTag fgList = new ListTag();
        for (int i = 0; i < TerminalBlockEntity.FARM_GRID_SIZE; i++) {
            ItemStack s = activeGrid.getItem(i);
            if (!s.isEmpty()) {
                CompoundTag itemTag = new CompoundTag();
                itemTag.putInt("Slot", i);
                TerminalItem.saveItem(itemTag, "Item", s, player.level().registryAccess());
                fgList.add(itemTag);
            }
        }
        tag.put("FarmGrid", fgList);
        tag.putIntArray("FarmGrowthStages", getFarmGrowthStages());

        // Save Modular Husbandry & Ranching
        ItemStack ranchCard = ranchCardContainer.getItem(0);
        if (!ranchCard.isEmpty()) {
            CompoundTag rcTag = new CompoundTag();
            TerminalItem.saveItem(rcTag, "Card", ranchCard, player.level().registryAccess());
            tag.put("RanchCard", rcTag);
        } else {
            tag.remove("RanchCard");
        }

        ListTag rcList = new ListTag();
        for (int i = 0; i < TerminalBlockEntity.RANCH_SOCKETS_COUNT; i++) {
            ItemStack s = ranchCapsuleContainer.getItem(i);
            if (!s.isEmpty()) {
                CompoundTag itemTag = new CompoundTag();
                itemTag.putInt("Slot", i);
                TerminalItem.saveItem(itemTag, "Item", s, player.level().registryAccess());
                rcList.add(itemTag);
            }
        }
        tag.put("RanchCapsules", rcList);
        tag.putInt("RanchProgress", getRanchProgress());
        int[] curLevels = new int[TerminalBlockEntity.RANCH_SOCKETS_COUNT];
        int[] curProgress = new int[TerminalBlockEntity.RANCH_SOCKETS_COUNT];
        for (int i = 0; i < TerminalBlockEntity.RANCH_SOCKETS_COUNT; i++) {
            curLevels[i] = getBeeHoneyLevel(i);
            curProgress[i] = getBeeTickProgress(i);
        }
        tag.putIntArray("BeeHoneyLevels", curLevels);
        tag.putIntArray("BeeTickProgress", curProgress);

        // Save Mob Grinding System
        ItemStack mobModule = mobGrindModuleContainer.getItem(0);
        if (!mobModule.isEmpty()) {
            CompoundTag mmTag = new CompoundTag();
            TerminalItem.saveItem(mmTag, "Module", mobModule, player.level().registryAccess());
            tag.put("MobGrindModule", mmTag);
        } else {
            tag.remove("MobGrindModule");
        }
        ItemStack mobCan = mobCanisterContainer.getItem(0);
        if (!mobCan.isEmpty()) {
            CompoundTag mcTag = new CompoundTag();
            TerminalItem.saveItem(mcTag, "Canister", mobCan, player.level().registryAccess());
            tag.put("MobCanister", mcTag);
        } else {
            tag.remove("MobCanister");
        }
        tag.putInt("MobGrinderProgress", getMobGrinderProgress());

        tag.putInt("CraftMultiplier", craftMultiplier);
        tag.putInt("TerminalHeight", terminalHeight.ordinal());
        if (!hasModularCard() && activeLeftPanel == LeftPanel.UPGRADES) {
            activeLeftPanel = LeftPanel.NONE;
        }
        if (!hasTradingHallChip() && activeLeftPanel == LeftPanel.TRADING_HALL) {
            activeLeftPanel = LeftPanel.NONE;
        }
        if (!hasFarmChip() && activeLeftPanel == LeftPanel.FARM) {
            activeLeftPanel = LeftPanel.NONE;
        }
        if (!hasModularRanchingCard() && activeLeftPanel == LeftPanel.RANCHING) {
            activeLeftPanel = LeftPanel.NONE;
        }
        if (!hasMobGrindModule() && activeLeftPanel == LeftPanel.MOB_GRINDER) {
            activeLeftPanel = LeftPanel.NONE;
        }
        tag.putInt("ActiveLeftPanel", activeLeftPanel.ordinal());
        tag.putInt("BlockMagnetMode", blockMagnetMode);
        tag.putInt("HandheldMagnetMode", handheldMagnetMode);
        tag.putInt("SuitMagnetMode", suitMagnetMode);
        tag.putBoolean("MagnetPickupToTerminal", isMagnetPickupToTerminal());
        tag.putBoolean("WirelessLinked", isWirelessLinked());

        TerminalBlockEntity targetBe = this.remoteBlockEntity != null ? this.remoteBlockEntity : this.blockEntity;
        boolean hasItem = targetBe != null ? targetBe.hasNetworkItemDrive() : !getStandaloneItemDrives().isEmpty();
        boolean hasFluid = targetBe != null ? targetBe.hasNetworkFluidDrive() : !getStandaloneFluidDrives().isEmpty();
        tag.putBoolean("HasItemDrive", hasItem);
        tag.putBoolean("HasFluidDrive", hasFluid);

        this.terminalStack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static CompoundTag createFullSyncTag(HolderLookup.Provider registries, ItemStack terminalStack) {
        return createFullSyncTag(null, registries, terminalStack, null);
    }

    public static CompoundTag createFullSyncTag(Level level, ItemStack terminalStack) {
        return createFullSyncTag(level, level != null ? level.registryAccess() : null, terminalStack, null);
    }

    public static CompoundTag createFullSyncTag(Level level, ItemStack terminalStack, @Nullable Player viewer) {
        return createFullSyncTag(level, level != null ? level.registryAccess() : null, terminalStack, viewer);
    }

    public static CompoundTag createFullSyncTag(Level level, HolderLookup.Provider registries, ItemStack terminalStack) {
        return createFullSyncTag(level, registries, terminalStack, null);
    }

    public static CompoundTag createFullSyncTag(Level level, HolderLookup.Provider registries, ItemStack terminalStack, @Nullable Player viewer) {
        CompoundTag tag = new CompoundTag();
        if (terminalStack.isEmpty()) return tag;
        tag.putBoolean("IsMekSuitTerminal", terminalStack.getItem() instanceof AioMekArmorItem);

        CustomData customData = terminalStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag termTag = customData.copyTag();

        termTag.getList("Drives").ifPresent(drives -> tag.put("Drives", drives.copy()));
        termTag.getList("Upgrades").ifPresent(upgrades -> tag.put("Upgrades", upgrades.copy()));
        termTag.getCompound("Smelter").ifPresent(smelter -> tag.put("Smelter", smelter.copy()));
        termTag.getCompound("Brewing").ifPresent(brew -> tag.put("Brewing", brew.copy()));
        termTag.getCompound("Anvil").ifPresent(anvil -> tag.put("Anvil", anvil.copy()));
        termTag.getCompound("Stonecutter").ifPresent(sc -> tag.put("Stonecutter", sc.copy()));
        termTag.getCompound("Enchanting").ifPresent(ench -> tag.put("Enchanting", ench.copy()));
        tag.putInt("EnchCost0", termTag.getIntOr("EnchCost0", 0));
        tag.putInt("EnchCost1", termTag.getIntOr("EnchCost1", 0));
        tag.putInt("EnchCost2", termTag.getIntOr("EnchCost2", 0));
        tag.putInt("EnchClue0", termTag.getIntOr("EnchClue0", -1));
        tag.putInt("EnchClue1", termTag.getIntOr("EnchClue1", -1));
        tag.putInt("EnchClue2", termTag.getIntOr("EnchClue2", -1));
        tag.putInt("LevelClue0", termTag.getIntOr("LevelClue0", -1));
        tag.putInt("LevelClue1", termTag.getIntOr("LevelClue1", -1));
        tag.putInt("LevelClue2", termTag.getIntOr("LevelClue2", -1));
        termTag.getCompound("Cartography").ifPresent(cart -> tag.put("Cartography", cart.copy()));
        termTag.getCompound("Grindstone").ifPresent(grind -> tag.put("Grindstone", grind.copy()));
        if (termTag.contains("ActiveModule")) {
            tag.putInt("ActiveModule", termTag.getIntOr("ActiveModule", 0));
        }
        if (termTag.contains("ActiveRightFarm")) {
            tag.putInt("ActiveRightFarm", termTag.getIntOr("ActiveRightFarm", -1));
        }
        tag.putBoolean("WorkstationPanelOpen", termTag.getBooleanOr("WorkstationPanelOpen", false));
        tag.putInt("CraftMultiplier", termTag.getIntOr("CraftMultiplier", 64));
        tag.putInt("TerminalHeight", termTag.getIntOr("TerminalHeight", 0));
        tag.putInt("BlockMagnetMode", termTag.getIntOr("BlockMagnetMode", 0));
        tag.putInt("HandheldMagnetMode", termTag.getIntOr("HandheldMagnetMode", termTag.getBooleanOr("MagnetPickupToTerminal", true) ? 0 : 1));
        tag.putInt("SuitMagnetMode", termTag.getIntOr("SuitMagnetMode", termTag.getBooleanOr("MagnetPickupToTerminal", true) ? 0 : 1));
        tag.putBoolean("MagnetPickupToTerminal", termTag.getBooleanOr("MagnetPickupToTerminal", true));
        termTag.getCompound("WirelessCard").ifPresent(w -> tag.put("WirelessCard", w.copy()));
        termTag.getCompound("ModularCard").ifPresent(m -> tag.put("ModularCard", m.copy()));
        termTag.getCompound("TradingHallCard").ifPresent(th -> tag.put("TradingHallCard", th.copy()));
        int activeLeft = termTag.getIntOr("ActiveLeftPanel", 0);
        if (activeLeft == LeftPanel.UPGRADES.ordinal() && !termTag.contains("ModularCard")) {
            activeLeft = LeftPanel.NONE.ordinal();
        }
        if (activeLeft == LeftPanel.TRADING_HALL.ordinal() && !termTag.contains("TradingHallCard")) {
            activeLeft = LeftPanel.NONE.ordinal();
        }
        tag.putInt("ActiveLeftPanel", activeLeft);
        tag.putInt("ActiveTradingStallIndex", termTag.getIntOr("ActiveTradingStallIndex", -1));
        termTag.getList("VillagerPods").ifPresent(vp -> tag.put("VillagerPods", vp.copy()));
        termTag.getCompound("FarmChip").ifPresent(fc -> tag.put("FarmChip", fc.copy()));
        termTag.getList("AgricultureChips").ifPresent(ag -> tag.put("AgricultureChips", ag.copy()));
        termTag.getCompound("FarmBoneMeal").ifPresent(bm -> tag.put("FarmBoneMeal", bm.copy()));
        termTag.getCompound("FarmsData").ifPresent(fd -> tag.put("FarmsData", fd.copy()));
        termTag.getList("FarmGrid").ifPresent(fg -> tag.put("FarmGrid", fg.copy()));
        termTag.getIntArray("FarmGrowthStages").ifPresent(st -> tag.putIntArray("FarmGrowthStages", st));

        boolean isLinked = termTag.getBooleanOr("WirelessLinked", false);
        com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity remoteBlock = null;

        if (level instanceof ServerLevel serverLevel && termTag.contains("WirelessCard")) {
            CompoundTag wTag = termTag.getCompound("WirelessCard").orElse(new CompoundTag());
            ItemStack wCard = TerminalItem.loadItem(wTag, "Item", registries);
            if (!wCard.isEmpty() && WirelessCardItem.isLinked(wCard)) {
                BlockPos pos = WirelessCardItem.getLinkedPos(wCard);
                ResourceKey<Level> dim = WirelessCardItem.getLinkedDimension(wCard);
                if (pos != null && dim != null && serverLevel.getServer() != null) {
                    ServerLevel targetLevel = serverLevel.getServer().getLevel(dim);
                    if (targetLevel != null) {
                        targetLevel.getChunkSource().getChunk(pos.getX() >> 4, pos.getZ() >> 4, ChunkStatus.FULL, true);
                        if (targetLevel.getBlockEntity(pos) instanceof com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity be) {
                            remoteBlock = be;
                            isLinked = true;
                        }
                    }
                }
            }
        }

        tag.putBoolean("WirelessLinked", isLinked);

        List<StoredItemStack> allItems = new ArrayList<>();
        List<StoredFluidStack> allFluids = new ArrayList<>();
        int totalCap = 0;

        if (remoteBlock != null) {
            tag.putBoolean("HasItemDrive", remoteBlock.hasNetworkItemDrive());
            tag.putBoolean("HasFluidDrive", remoteBlock.hasNetworkFluidDrive());

            // Remote Security State
            if (remoteBlock.getOwnerUuid() != null) {
                tag.putString("OwnerUUID", remoteBlock.getOwnerUuid().toString());
            }
            tag.putString("OwnerName", remoteBlock.getOwnerName());
            tag.putInt("SecurityMode", remoteBlock.getSecurityMode().ordinal());
            if (remoteBlock.getLockedTeamId() != null) {
                tag.putString("LockedTeamId", remoteBlock.getLockedTeamId().toString());
            }
            tag.putString("LockedTeamName", remoteBlock.getLockedTeamName());
            tag.putInt("TeamMemberRole", remoteBlock.getTeamMemberRole().getId());
            tag.putInt("AllyRole", remoteBlock.getAllyRole().getId());
            tag.putBoolean("RespectFtbClaims", remoteBlock.isRespectFtbClaims());
            tag.putBoolean("AllowExternalAutomation", remoteBlock.isAllowExternalAutomation());
            tag.putBoolean("FtbTeamsLoaded", FtbSecurityCompat.isFtbTeamsLoaded());
            tag.putBoolean("FtbChunksLoaded", FtbSecurityCompat.isFtbChunksLoaded());

            ListTag wlTag = new ListTag();
            for (AccessEntry e : remoteBlock.getWhitelist().values()) {
                CompoundTag et = new CompoundTag();
                et.putString("UUID", e.playerUuid().toString());
                et.putString("Name", e.playerName());
                et.putInt("Role", e.role().getId());
                wlTag.add(et);
            }
            tag.put("Whitelist", wlTag);
            tag.putInt("ViewerAccessRole", viewer != null ? remoteBlock.getAccessRole(viewer).getId() : AccessRole.OWNER.getId());

            for (TerminalBlockEntity.AvailableDrive d : remoteBlock.getAllItemDrives()) {
                if (d.drive().getItem() instanceof ItemDiskDriveItem itemDrive) {
                    totalCap += itemDrive.getMaxStorageSlots();
                    allItems.addAll(ItemDiskDriveItem.loadItems(registries, d.drive()));
                }
            }
            for (TerminalBlockEntity.AvailableDrive d : remoteBlock.getAllFluidDrives()) {
                if (d.drive().getItem() instanceof FluidDiskDriveItem fluidDrive) {
                    totalCap += fluidDrive.getMaxStorageSlots();
                    allFluids.addAll(FluidDiskDriveItem.loadFluids(d.drive()));
                }
            }
        } else {
            boolean hasItem = false;
            boolean hasFluid = false;
            if (termTag.contains("Drives")) {
                ListTag drivesList = termTag.getList("Drives").orElse(new ListTag());
                for (int i = 0; i < drivesList.size(); i++) {
                    CompoundTag driveTag = drivesList.getCompound(i).orElse(new CompoundTag());
                    ItemStack driveStack = TerminalItem.loadItem(driveTag, "Item", registries);
                    if (!driveStack.isEmpty()) {
                        if (driveStack.getItem() instanceof ItemDiskDriveItem itemDrive) {
                            hasItem = true;
                            totalCap += itemDrive.getMaxStorageSlots();
                            allItems.addAll(ItemDiskDriveItem.loadItems(registries, driveStack));
                        } else if (driveStack.getItem() instanceof FluidDiskDriveItem fluidDrive) {
                            hasFluid = true;
                            totalCap += fluidDrive.getMaxStorageSlots();
                            allFluids.addAll(FluidDiskDriveItem.loadFluids(driveStack));
                        }
                    }
                }
            }
            tag.putBoolean("HasItemDrive", hasItem);
            tag.putBoolean("HasFluidDrive", hasFluid);

            // Standalone Security State
            UUID sOwnerUuid = TerminalItem.getStandaloneOwnerUuid(terminalStack);
            if (sOwnerUuid != null) {
                tag.putString("OwnerUUID", sOwnerUuid.toString());
            }
            tag.putString("OwnerName", TerminalItem.getStandaloneOwnerName(terminalStack));
            tag.putInt("SecurityMode", TerminalItem.getStandaloneSecurityMode(terminalStack).ordinal());
            UUID sTeamId = TerminalItem.getStandaloneLockedTeamId(terminalStack);
            if (sTeamId != null) {
                tag.putString("LockedTeamId", sTeamId.toString());
            }
            tag.putString("LockedTeamName", TerminalItem.getStandaloneLockedTeamName(terminalStack));
            tag.putInt("TeamMemberRole", TerminalItem.getStandaloneTeamMemberRole(terminalStack).getId());
            tag.putInt("AllyRole", TerminalItem.getStandaloneAllyRole(terminalStack).getId());
            tag.putBoolean("RespectFtbClaims", TerminalItem.isStandaloneRespectFtbClaims(terminalStack));
            tag.putBoolean("AllowExternalAutomation", false);
            tag.putBoolean("FtbTeamsLoaded", FtbSecurityCompat.isFtbTeamsLoaded());
            tag.putBoolean("FtbChunksLoaded", FtbSecurityCompat.isFtbChunksLoaded());
            tag.putInt("ViewerAccessRole", viewer != null ? TerminalItem.getStandaloneAccessRole(terminalStack, viewer).getId() : AccessRole.OWNER.getId());

            ListTag wlTag = new ListTag();
            for (AccessEntry e : TerminalItem.getStandaloneWhitelist(terminalStack).values()) {
                CompoundTag et = new CompoundTag();
                et.putString("UUID", e.playerUuid().toString());
                et.putString("Name", e.playerName());
                et.putInt("Role", e.role().getId());
                wlTag.add(et);
            }
            tag.put("Whitelist", wlTag);
        }

        tag.putInt("TotalCapacity", totalCap);

        ListTag entriesList = new ListTag();
        List<StoredEntry> tempEntries = new ArrayList<>();
        for (StoredItemStack stored : allItems) {
            if (stored == null || stored.isEmpty()) continue;
            boolean merged = false;
            for (StoredEntry existing : tempEntries) {
                if (!existing.isFluid && ItemStack.isSameItemSameComponents(existing.itemPrototype, stored.getPrototype())) {
                    existing.count += stored.getCount();
                    merged = true;
                    break;
                }
            }
            if (!merged) {
                tempEntries.add(new StoredEntry(stored.getPrototype(), stored.getCount()));
            }
        }
        for (StoredFluidStack stored : allFluids) {
            if (stored == null || stored.isEmpty()) continue;
            String fId = BuiltInRegistries.FLUID.getKey(stored.getFluid()).toString();
            net.minecraft.core.component.DataComponentPatch patch = stored.getComponents();
            boolean merged = false;
            for (StoredEntry existing : tempEntries) {
                if (existing.isFluid && existing.fluidId.equals(fId) && existing.fluidComponents.equals(patch)) {
                    existing.count += stored.getAmount();
                    merged = true;
                    break;
                }
            }
            if (!merged) {
                tempEntries.add(new StoredEntry(fId, stored.getAmount(), null, patch));
            }
        }

        for (StoredEntry entry : tempEntries) {
            if (entry.count <= 0) continue;
            CompoundTag entryTag = new CompoundTag();
            entryTag.putBoolean("IsFluid", entry.isFluid);
            entryTag.putLong("Count", entry.count);
            if (entry.isFluid) {
                entryTag.putString("Fluid", entry.fluidId);
                if (!entry.fluidComponents.isEmpty()) {
                    net.minecraft.core.component.DataComponentPatch.CODEC
                            .encodeStart(registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), entry.fluidComponents)
                            .resultOrPartial()
                            .ifPresent(compTag -> entryTag.put("FluidComponents", compTag));
                }
            } else {
                ItemStack.CODEC.encodeStart(registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), entry.itemPrototype)
                        .resultOrPartial()
                        .ifPresent(itemTag -> entryTag.put("Item", itemTag));
            }
            entriesList.add(entryTag);
        }
        tag.put("Entries", entriesList);

        return tag;
    }

    public boolean verifySlotSanity(int slotId) {
        synchronized (syncLock) {
            if (!hasInsertedDrive()) return false;
            if (slotId < 0 || slotId >= totalStorageCapacity) return false;
            if (slotId >= activeEntries.size()) return false;

            StoredEntry entry = activeEntries.get(slotId);
            if (entry == null || entry.count <= 0) return false;

            CompoundTag meta = slotMetadataMap.get(slotId);
            if (meta == null) return false;

            return meta.getStringOr("Hash", "").equals(entry.getMetadataHash(slotId));
        }
    }

    public void handleVirtualSlotClick(int absoluteSlotId, int button, int clickType) {
        if (!isServer) return;
        if (getEffectiveAccessRole() == com.cosmicchew.terminalmod.security.AccessRole.NONE) return;
        if (!hasPower()) return;
        if (!hasInsertedDrive()) return;

        consumeActionEnergy(10);

        synchronized (syncLock) {
            ItemStack carried = this.getCarried();

            // 1. CARRIED ITEM ON CURSOR: Click anywhere in viewport deposits into storage or interacts with fluid containers!
            if (!carried.isEmpty()) {
                boolean targetIsFluid = absoluteSlotId >= 0
                        && absoluteSlotId < activeEntries.size()
                        && activeEntries.get(absoluteSlotId).isFluid;
                boolean hasFluidCap = hasFluidCapability(carried);

                // MODDED & VANILLA FLUID CONTAINER ON STORED FLUID SLOT (Capabilities.Fluid.ITEM):
                // - Right-click with a container holding fluid drains it into Terminal Fluid Drives (Item -> Terminal)
                // - Left-click (or Right-click with an empty/fillable container) fills it from the clicked fluid (Terminal -> Item)
                if (targetIsFluid && hasFluidCap) {
                    if (button == 1 && hasExtractableFluid(carried)) {
                        if (!getEffectiveAccessRole().canDeposit()) return;
                        tryDrainCarriedFluidContainer(clickType);
                        return;
                    } else {
                        if (!getEffectiveAccessRole().canExtract()) return;
                        tryFillCarriedFluidContainer(absoluteSlotId, activeEntries.get(absoluteSlotId), clickType);
                        return;
                    }
                }

                // RIGHT-CLICK ANYWHERE IN VIEWPORT WITH A FILLED FLUID CONTAINER: Drain into Fluid Drives (Item -> Terminal)
                if (button == 1 && hasFluidCap && hasExtractableFluid(carried)) {
                    if (!getEffectiveAccessRole().canDeposit()) return;
                    tryDrainCarriedFluidContainer(clickType);
                    return;
                }

                // GLASS BOTTLE ON WATER: Fill water bottle
                if (carried.is(Items.GLASS_BOTTLE) && targetIsFluid) {
                    if (!getEffectiveAccessRole().canExtract()) return;
                    StoredEntry fluidEntry = activeEntries.get(absoluteSlotId);
                    if ("minecraft:water".equals(fluidEntry.fluidId) && fluidEntry.fluidComponents.isEmpty() && fluidEntry.count >= 250) {
                        fluidEntry.count -= 250;
                        ItemStack waterBottle = PotionContents.createItemStack(Items.POTION, Potions.WATER);

                        if (carried.getCount() == 1) {
                            this.setCarried(waterBottle);
                        } else {
                            carried.shrink(1);
                            if (!player.getInventory().add(waterBottle)) {
                                player.drop(waterBottle, false);
                            }
                        }

                        player.level().playSound(null, player.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1.0F, 1.0F);

                        if (fluidEntry.count <= 0) {
                            activeEntries.remove(absoluteSlotId);
                        }

                        rebuildMetadata();
                        saveAllDrives();
                        broadcastFullSync();
                        this.broadcastChanges();
                        return;
                    }
                }

                if (!getEffectiveAccessRole().canDeposit()) return;

                // WATER BOTTLE ON FLUID/STORAGE: Right-click with a water bottle deposits 250 mB of water into storage
                if (button == 1 && carried.is(Items.POTION)) {
                    PotionContents contents = carried.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
                    if (contents.is(Potions.WATER) && hasNetworkFluidDrive()) {
                        boolean merged = false;
                        for (StoredEntry existing : activeEntries) {
                            if (existing.isFluid && "minecraft:water".equals(existing.fluidId) && existing.fluidComponents.isEmpty()) {
                                existing.count += 250;
                                merged = true;
                                break;
                            }
                        }
                        if (!merged && activeEntries.size() < totalStorageCapacity) {
                            activeEntries.add(new StoredEntry("minecraft:water", 250));
                            merged = true;
                        }
                        if (merged) {
                            ItemStack emptyBottle = new ItemStack(Items.GLASS_BOTTLE);
                            if (carried.getCount() == 1) {
                                this.setCarried(emptyBottle);
                            } else {
                                carried.shrink(1);
                                if (!player.getInventory().add(emptyBottle)) {
                                    player.drop(emptyBottle, false);
                                }
                            }
                            player.level().playSound(null, player.blockPosition(), SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 1.0F, 1.0F);
                            rebuildMetadata();
                            saveAllDrives();
                            broadcastFullSync();
                            this.broadcastChanges();
                            return;
                        }
                    }
                }

                // Normal item deposit (or left-click fluid container on non-fluid/empty slot as an item):
                // Left click (button 0) deposits entire stack; Right click (button 1) deposits 1 item
                int toDeposit = (button == 1) ? 1 : carried.getCount();
                ItemStack stackToDeposit = carried.split(toDeposit);
                depositItemToStorage(stackToDeposit);
                if (!stackToDeposit.isEmpty()) {
                    carried.grow(stackToDeposit.getCount());
                }
                if (carried.isEmpty()) {
                    this.setCarried(ItemStack.EMPTY);
                }
                return;
            }

            // 2. EMPTY CURSOR: Pickup item or fluid from specific slot
            if (!getEffectiveAccessRole().canExtract()) return;
            if (absoluteSlotId < 0 || absoluteSlotId >= totalStorageCapacity) return;
            if (absoluteSlotId >= activeEntries.size()) return;

            StoredEntry entry = activeEntries.get(absoluteSlotId);

            if (entry.isFluid) {
                // Fluid extraction with EMPTY cursor:
                // 1. Shift-click (clickType == 1): fill as many empty buckets in inventory as possible!
                // 2. Left-click (button == 0): extract 1 bucket onto cursor (held like an item)!
                // 3. Right-click (button == 1): extract 1 bucket into player inventory!
                if (entry.count >= 1000) {
                    if (clickType == 1) {
                        // Shift-click: Fill all empty buckets in player inventory
                        int filledCount = 0;
                        for (int i = 0; i < player.getInventory().getContainerSize() && entry.count >= 1000; i++) {
                            ItemStack invStack = player.getInventory().getItem(i);
                            if (invStack.is(Items.BUCKET)) {
                                invStack.shrink(1);
                                entry.count -= 1000;
                                filledCount++;
                                ItemStack filledBucket = getFilledBucketFor(entry.fluidId);
                                if (!player.getInventory().add(filledBucket)) {
                                    player.drop(filledBucket, false);
                                }
                            }
                        }
                        if (filledCount > 0) {
                            var sound = "minecraft:lava".equals(entry.fluidId) ? SoundEvents.BUCKET_FILL_LAVA : SoundEvents.BUCKET_FILL;
                            player.level().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 1.0F, 1.0F);

                            if (entry.count <= 0) {
                                activeEntries.remove(absoluteSlotId);
                            }
                            rebuildMetadata();
                            saveAllDrives();
                            broadcastFullSync();
                            this.broadcastChanges();
                            return;
                        }
                    }

                    // For Left-Click (button == 0) and Right-Click (button == 1):
                    int playerBucketSlot = -1;
                    for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                        if (player.getInventory().getItem(i).is(Items.BUCKET)) {
                            playerBucketSlot = i;
                            break;
                        }
                    }

                    int terminalBucketIndex = -1;
                    if (playerBucketSlot == -1) {
                        for (int i = 0; i < activeEntries.size(); i++) {
                            StoredEntry se = activeEntries.get(i);
                            if (!se.isFluid && !se.itemPrototype.isEmpty() && se.itemPrototype.is(Items.BUCKET) && se.count > 0) {
                                terminalBucketIndex = i;
                                break;
                            }
                        }
                    }

                    boolean isCreative = player.getAbilities().instabuild;
                    if (playerBucketSlot != -1 || terminalBucketIndex != -1 || isCreative) {
                        if (!isCreative) {
                            if (playerBucketSlot != -1) {
                                player.getInventory().removeItem(playerBucketSlot, 1);
                            } else {
                                StoredEntry bucketEntry = activeEntries.get(terminalBucketIndex);
                                bucketEntry.count--;
                                if (bucketEntry.count <= 0) {
                                    activeEntries.remove(terminalBucketIndex);
                                    if (terminalBucketIndex < absoluteSlotId) {
                                        absoluteSlotId--;
                                    }
                                }
                            }
                        }

                        entry.count -= 1000;
                        ItemStack filledBucket = getFilledBucketFor(entry.fluidId);

                        if (button == 0) {
                            // Left-click: place on cursor
                            this.setCarried(filledBucket);
                        } else {
                            // Right-click: put in player inventory
                            if (!player.getInventory().add(filledBucket)) {
                                player.drop(filledBucket, false);
                            }
                        }

                        var sound = "minecraft:lava".equals(entry.fluidId) ? SoundEvents.BUCKET_FILL_LAVA : SoundEvents.BUCKET_FILL;
                        player.level().playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, 1.0F, 1.0F);

                        if (entry.count <= 0) {
                            activeEntries.remove(absoluteSlotId);
                        }

                        rebuildMetadata();
                        saveAllDrives();
                        broadcastFullSync();
                        this.broadcastChanges();
                        return;
                    }
                }

                // Glass bottle on water fallback
                if ("minecraft:water".equals(entry.fluidId) && entry.count >= 250) {
                    if (clickType == 1) {
                        int filledBottles = 0;
                        for (int i = 0; i < player.getInventory().getContainerSize() && entry.count >= 250; i++) {
                            ItemStack invStack = player.getInventory().getItem(i);
                            if (invStack.is(Items.GLASS_BOTTLE)) {
                                invStack.shrink(1);
                                entry.count -= 250;
                                filledBottles++;
                                ItemStack waterBottle = PotionContents.createItemStack(Items.POTION, Potions.WATER);
                                if (!player.getInventory().add(waterBottle)) {
                                    player.drop(waterBottle, false);
                                }
                            }
                        }
                        if (filledBottles > 0) {
                            player.level().playSound(null, player.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1.0F, 1.0F);
                            if (entry.count <= 0) {
                                activeEntries.remove(absoluteSlotId);
                            }
                            rebuildMetadata();
                            saveAllDrives();
                            broadcastFullSync();
                            this.broadcastChanges();
                            return;
                        }
                    }

                    int playerBottleSlot = -1;
                    for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                        if (player.getInventory().getItem(i).is(Items.GLASS_BOTTLE)) {
                            playerBottleSlot = i;
                            break;
                        }
                    }

                    int terminalBottleIndex = -1;
                    if (playerBottleSlot == -1) {
                        for (int i = 0; i < activeEntries.size(); i++) {
                            StoredEntry se = activeEntries.get(i);
                            if (!se.isFluid && !se.itemPrototype.isEmpty() && se.itemPrototype.is(Items.GLASS_BOTTLE) && se.count > 0) {
                                terminalBottleIndex = i;
                                break;
                            }
                        }
                    }

                    boolean isCreative = player.getAbilities().instabuild;
                    if (playerBottleSlot != -1 || terminalBottleIndex != -1 || isCreative) {
                        if (!isCreative) {
                            if (playerBottleSlot != -1) {
                                player.getInventory().removeItem(playerBottleSlot, 1);
                            } else {
                                StoredEntry bottleEntry = activeEntries.get(terminalBottleIndex);
                                bottleEntry.count--;
                                if (bottleEntry.count <= 0) {
                                    activeEntries.remove(terminalBottleIndex);
                                    if (terminalBottleIndex < absoluteSlotId) {
                                        absoluteSlotId--;
                                    }
                                }
                            }
                        }

                        entry.count -= 250;
                        ItemStack filledBottle = PotionContents.createItemStack(Items.POTION, Potions.WATER);
                        if (button == 0) {
                            this.setCarried(filledBottle);
                        } else {
                            if (!player.getInventory().add(filledBottle)) {
                                player.drop(filledBottle, false);
                            }
                        }

                        player.level().playSound(null, player.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1.0F, 1.0F);

                        if (entry.count <= 0) {
                            activeEntries.remove(absoluteSlotId);
                        }

                        rebuildMetadata();
                        saveAllDrives();
                        broadcastFullSync();
                        this.broadcastChanges();
                        return;
                    }
                }
            } else {
                if (clickType == 1) {
                    // Shift-click: move up to max stack to player inventory (never workstation slots!)
                    int toTake = (int) Math.min(entry.itemPrototype.getMaxStackSize(), entry.count);
                    ItemStack toMove = entry.itemPrototype.copyWithCount(toTake);
                    if (this.moveItemStackTo(toMove, playerInvStartIndex, hotbarStartIndex + 9, true)) {
                        int taken = toTake - toMove.getCount();
                        if (taken > 0) {
                            extractFromUnifiedStorageBacking(entry, taken);
                        }
                    }
                } else if (button == 0) {
                    // Left-click: pick up up to a full stack into cursor
                    int toTake = (int) Math.min(entry.itemPrototype.getMaxStackSize(), entry.count);
                    ItemStack pulled = extractItemFromUnifiedStorage(entry, toTake);
                    this.setCarried(pulled);
                } else if (button == 1) {
                    // Right-click: pick up half stack into cursor
                    int half = (int) Math.min(Math.max(1, entry.itemPrototype.getMaxStackSize() / 2), entry.count);
                    ItemStack pulled = extractItemFromUnifiedStorage(entry, half);
                    this.setCarried(pulled);
                }
            }

            rebuildMetadata();
            saveAllDrives();
            broadcastFullSync();
            this.broadcastChanges();
        }
    }

    private static String normalizeFluidId(net.minecraft.world.level.material.Fluid fluid) {
        String fId = BuiltInRegistries.FLUID.getKey(fluid).toString();
        if ("minecraft:milk".equals(fId) && net.neoforged.neoforge.common.NeoForgeMod.MILK.isBound()) {
            fId = BuiltInRegistries.FLUID.getKey(net.neoforged.neoforge.common.NeoForgeMod.MILK.get()).toString();
        }
        return fId;
    }

    private boolean hasFluidCapability(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return net.neoforged.neoforge.transfer.access.ItemAccess.forStack(stack)
                .oneByOne()
                .getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.ITEM) != null;
    }

    private boolean hasExtractableFluid(ItemStack stack) {
        if (stack.isEmpty()) return false;
        var cap = net.neoforged.neoforge.transfer.access.ItemAccess.forStack(stack)
                .oneByOne()
                .getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.ITEM);
        if (cap == null) return false;
        for (int i = 0; i < cap.size(); i++) {
            if (!cap.getResource(i).isEmpty() && cap.getAmountAsLong(i) > 0) {
                return true;
            }
        }
        return false;
    }

    private long getAvailableFluidCapacityFor(net.neoforged.neoforge.transfer.fluid.FluidResource resource) {
        if (resource == null || resource.isEmpty() || !hasNetworkFluidDrive()) return 0L;
        if (!com.cosmicchew.terminalmod.storage.StoredFluidStack.isStorable(resource.toStack(1))) return 0L;

        TerminalBlockEntity targetBe = this.remoteBlockEntity != null ? this.remoteBlockEntity : this.blockEntity;
        List<TerminalBlockEntity.AvailableDrive> fluidDrives = targetBe != null ? targetBe.getAllFluidDrives() : getStandaloneFluidDrives();
        if (fluidDrives.isEmpty()) return 0L;

        boolean hasCreative = false;
        long totalCapacity = 0L;
        long totalFluidSlots = 0L;
        for (TerminalBlockEntity.AvailableDrive d : fluidDrives) {
            if (d.drive().getItem() instanceof FluidDiskDriveItem fluidDrive) {
                totalFluidSlots += fluidDrive.getMaxStorageSlots();
                if (fluidDrive.getTier().isCreative()) {
                    hasCreative = true;
                } else {
                    long driveCap = fluidDrive.getTotalBytes() * 1000L;
                    totalCapacity = (totalCapacity > Long.MAX_VALUE - driveCap) ? Long.MAX_VALUE : totalCapacity + driveCap;
                }
            }
        }

        String fId = normalizeFluidId(resource.getFluid());
        net.minecraft.core.component.DataComponentPatch patch = resource.getComponentsPatch();
        long usedAmount = 0L;
        long usedFluidTypes = 0L;
        boolean alreadyStored = false;
        for (StoredEntry e : activeEntries) {
            if (e != null && e.isFluid && e.count > 0) {
                usedAmount = (usedAmount > Long.MAX_VALUE - e.count) ? Long.MAX_VALUE : usedAmount + e.count;
                usedFluidTypes++;
                if (e.fluidId.equals(fId) && e.fluidComponents.equals(patch)) {
                    alreadyStored = true;
                }
            }
        }

        if (!alreadyStored && usedFluidTypes >= totalFluidSlots) {
            return 0L;
        }
        if (hasCreative) {
            return Long.MAX_VALUE;
        }
        return Math.max(0L, totalCapacity - usedAmount);
    }

    private boolean tryFillCarriedFluidContainer(int absoluteSlotId, StoredEntry fluidEntry, int clickType) {
        if (fluidEntry == null || !fluidEntry.isFluid || fluidEntry.count <= 0) return false;
        net.neoforged.neoforge.transfer.fluid.FluidResource fluidRes = fluidEntry.toFluidResource();
        if (fluidRes.isEmpty()) return false;

        ItemStack initialCarried = this.getCarried();
        if (initialCarried.isEmpty()) return false;

        int maxOps = (clickType == 1) ? Math.max(1, initialCarried.getCount()) : 1;
        long totalFilled = 0L;

        for (int op = 0; op < maxOps && fluidEntry.count > 0; op++) {
            ItemStack beforeCarried = this.getCarried().copy();
            if (beforeCarried.isEmpty()) break;

            var cursorAccess = net.neoforged.neoforge.transfer.access.ItemAccess.forPlayerCursor(player, this).oneByOne();
            var itemHandler = cursorAccess.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.ITEM);
            if (itemHandler == null) break;

            int maxToTransfer = (int) Math.min(fluidEntry.count, Integer.MAX_VALUE);
            int inserted = 0;
            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                inserted = itemHandler.insert(fluidRes, maxToTransfer, tx);
                if (inserted > 0) {
                    tx.commit();
                }
            }

            if (inserted <= 0) break;

            fluidEntry.count -= inserted;
            totalFilled += inserted;

            ItemStack afterCarried = this.getCarried();
            if (afterCarried.isEmpty()
                    || (afterCarried.getCount() == beforeCarried.getCount()
                    && ItemStack.isSameItemSameComponents(afterCarried, beforeCarried))) {
                break;
            }
        }

        if (totalFilled > 0) {
            var fillSound = fluidRes.getFluidType().getSound(fluidRes.toStack(1), net.neoforged.neoforge.common.SoundActions.BUCKET_FILL);
            if (fillSound == null) {
                fillSound = "minecraft:lava".equals(fluidEntry.fluidId) ? SoundEvents.BUCKET_FILL_LAVA : SoundEvents.BUCKET_FILL;
            }
            player.level().playSound(null, player.blockPosition(), fillSound, SoundSource.PLAYERS, 1.0F, 1.0F);

            if (fluidEntry.count <= 0) {
                activeEntries.remove(absoluteSlotId);
            }

            rebuildMetadata();
            saveAllDrives();
            broadcastFullSync();
            this.broadcastChanges();
            return true;
        }

        return false;
    }

    private boolean tryDrainCarriedFluidContainer(int clickType) {
        if (!hasNetworkFluidDrive()) return false;

        ItemStack initialCarried = this.getCarried();
        if (initialCarried.isEmpty()) return false;

        int maxOps = (clickType == 1) ? Math.max(1, initialCarried.getCount()) : 1;
        long totalDrained = 0L;
        net.neoforged.neoforge.transfer.fluid.FluidResource lastFluid = net.neoforged.neoforge.transfer.fluid.FluidResource.EMPTY;

        for (int op = 0; op < maxOps; op++) {
            ItemStack beforeCarried = this.getCarried().copy();
            if (beforeCarried.isEmpty()) break;

            var cursorAccess = net.neoforged.neoforge.transfer.access.ItemAccess.forPlayerCursor(player, this).oneByOne();
            var itemHandler = cursorAccess.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.ITEM);
            if (itemHandler == null) break;

            int drainedThisOp = 0;
            net.neoforged.neoforge.transfer.fluid.FluidResource drainedRes = net.neoforged.neoforge.transfer.fluid.FluidResource.EMPTY;

            for (int i = 0; i < itemHandler.size(); i++) {
                var res = itemHandler.getResource(i);
                long slotAmt = itemHandler.getAmountAsLong(i);
                if (res.isEmpty() || slotAmt <= 0) continue;

                long availableCap = getAvailableFluidCapacityFor(res);
                if (availableCap <= 0) continue;

                int maxToDrain = (int) Math.min(Math.min(availableCap, slotAmt), Integer.MAX_VALUE);
                if (maxToDrain <= 0) continue;

                try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                    int drained = itemHandler.extract(i, res, maxToDrain, tx);
                    if (drained > 0) {
                        tx.commit();
                        drainedThisOp = drained;
                        drainedRes = res;
                        break;
                    }
                }
            }

            if (drainedThisOp <= 0 || drainedRes.isEmpty()) break;

            String fId = normalizeFluidId(drainedRes.getFluid());
            net.minecraft.core.component.DataComponentPatch patch = drainedRes.getComponentsPatch();
            boolean merged = false;
            for (StoredEntry existing : activeEntries) {
                if (existing.isFluid && existing.fluidId.equals(fId) && existing.fluidComponents.equals(patch)) {
                    existing.count += drainedThisOp;
                    merged = true;
                    break;
                }
            }
            if (!merged) {
                activeEntries.add(new StoredEntry(fId, drainedThisOp, null, patch));
            }

            totalDrained += drainedThisOp;
            lastFluid = drainedRes;

            ItemStack afterCarried = this.getCarried();
            if (afterCarried.isEmpty()
                    || (afterCarried.getCount() == beforeCarried.getCount()
                    && ItemStack.isSameItemSameComponents(afterCarried, beforeCarried))) {
                break;
            }
        }

        if (totalDrained > 0) {
            var emptySound = lastFluid.getFluidType().getSound(lastFluid.toStack(1), net.neoforged.neoforge.common.SoundActions.BUCKET_EMPTY);
            if (emptySound == null) {
                emptySound = SoundEvents.BUCKET_EMPTY;
            }
            player.level().playSound(null, player.blockPosition(), emptySound, SoundSource.PLAYERS, 1.0F, 1.0F);

            rebuildMetadata();
            saveAllDrives();
            broadcastFullSync();
            this.broadcastChanges();
            return true;
        }

        return false;
    }

    private ItemStack getFilledBucketFor(String fluidId) {
        return BuiltInRegistries.FLUID.get(Identifier.parse(fluidId))
                .map(net.minecraft.core.Holder::value)
                .map(f -> {
                    var b = f.getBucket();
                    return (b != null && b != Items.AIR) ? new ItemStack(b) : ItemStack.EMPTY;
                })
                .orElse(ItemStack.EMPTY);
    }
    // Autocrafting Material Validation & Execution
    public record AutocraftCheckResult(
            boolean canCraft,
            Map<Item, Integer> needed,
            Map<Item, Integer> available,
            Map<Item, Integer> craftable,
            boolean hasSubCrafts
    ) {
        public AutocraftCheckResult(boolean canCraft, Map<Item, Integer> needed, Map<Item, Integer> available) {
            this(canCraft, needed, available, Collections.emptyMap(), false);
        }
    }

    public AutocraftCheckResult checkAutocraftMaterials(ItemStack target, int count) {
        if (target.isEmpty() || count <= 0) {
            return new AutocraftCheckResult(false, Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap(), false);
        }

        // On server: full deep tree plan calculation via AutocraftEngine
        if (player.level() instanceof ServerLevel serverLevel) {
            boolean hasSmelter = hasUpgrade(UpgradeType.SMELTER);
            boolean hasFuel = hasSmelterFuelAvailable();
            AutocraftEngine.PlanResult plan = AutocraftEngine.calculatePlan(
                    target, count, activeEntries, serverLevel.getServer().getRecipeManager(),
                    selectedAutocraftIngredients, autocraftOutputPerCraft,
                    hasSmelter, hasFuel
            );
            return new AutocraftCheckResult(plan.canCraft, plan.needed, plan.available, plan.craftable, plan.hasSubCrafts());
        }

        // On client: if authoritative plan is synced, return it!
        if (!this.syncedNeeded.isEmpty()) {
            return new AutocraftCheckResult(this.syncedCanCraft, this.syncedNeeded, this.syncedAvailable, this.syncedCraftable, this.syncedHasSubCrafts);
        }

        // On client: evaluate using synced selectedAutocraftIngredients + availableSubCrafts + activeEntries
        int outputPerCraft = Math.max(1, this.autocraftOutputPerCraft);
        int craftOperations = (count + outputPerCraft - 1) / outputPerCraft;
        Map<Item, Integer> needed = new LinkedHashMap<>();
        Map<Item, Integer> available = new LinkedHashMap<>();
        Map<Item, Integer> craftable = new LinkedHashMap<>();

        if (!selectedAutocraftIngredients.isEmpty()) {
            for (IngredientRequirement req : selectedAutocraftIngredients) {
                Item item = req.item.getItem();
                needed.put(item, needed.getOrDefault(item, 0) + req.count * craftOperations);
            }
        }

        synchronized (syncLock) {
            for (StoredEntry entry : activeEntries) {
                if (!entry.isFluid && !entry.itemPrototype.isEmpty()) {
                    Item it = entry.itemPrototype.getItem();
                    available.put(it, available.getOrDefault(it, 0) + (int) Math.min(Integer.MAX_VALUE, entry.count));
                }
            }
        }

        if (needed.isEmpty()) {
            return new AutocraftCheckResult(false, needed, available, craftable, false);
        }

        boolean canCraft = true;
        boolean hasSubCrafts = false;
        for (Map.Entry<Item, Integer> req : needed.entrySet()) {
            Item it = req.getKey();
            int need = req.getValue();
            int have = available.getOrDefault(it, 0);
            int craftableAmount = 0;
            if (have < need) {
                for (AutocraftEngine.SubCraftRule rule : availableSubCrafts) {
                    if (rule.targetItem().equals(it)) {
                        int srcHave = available.getOrDefault(rule.sourceItem(), 0);
                        if (srcHave >= rule.sourceCount()) {
                            craftableAmount += (srcHave / rule.sourceCount()) * rule.targetYield();
                        }
                    }
                }
            }
            if (craftableAmount > 0) {
                craftable.put(it, craftableAmount);
                hasSubCrafts = true;
            }
            if (have + craftableAmount < need) {
                canCraft = false;
            }
        }

        return new AutocraftCheckResult(canCraft, needed, available, craftable, hasSubCrafts);
    }

    public void requestAutocraft(ItemStack target, int count) {
        if (!isServer) return;
        if (getEffectiveAccessRole() == com.cosmicchew.terminalmod.security.AccessRole.NONE || !getEffectiveAccessRole().canExtract()) return;
        if (!hasPower()) return;
        if (!hasUpgrade(UpgradeType.AUTOCRAFTING)) return;
        if (target.isEmpty() || count <= 0) return;
        if (!(player.level() instanceof ServerLevel serverLevel)) return;

        boolean hasSmelter = hasUpgrade(UpgradeType.SMELTER);
        boolean hasFuel = hasSmelterFuelAvailable();
        AutocraftEngine.PlanResult plan = AutocraftEngine.calculatePlan(
                target, count, activeEntries, serverLevel.getServer().getRecipeManager(),
                selectedAutocraftIngredients, autocraftOutputPerCraft,
                hasSmelter, hasFuel
        );

        if (!plan.canCraft) {
            if (plan.missingFuel) {
                player.sendSystemMessage(Component.literal("Autocrafting halted: Smelter requires fuel (Coal, Charcoal, Lava)!").withStyle(net.minecraft.ChatFormatting.RED));
            } else if (plan.requiresSmelter && !hasSmelter) {
                player.sendSystemMessage(Component.literal("Autocrafting halted: Smelter upgrade required!").withStyle(net.minecraft.ChatFormatting.RED));
            } else {
                player.sendSystemMessage(Component.literal("Autocrafting halted: Missing required ingredients!").withStyle(net.minecraft.ChatFormatting.RED));
            }
            return;
        }

        AutocraftEngine.AutocraftJob job = new AutocraftEngine.AutocraftJob(target, count, plan.steps);
        this.autocraftQueue.add(job);
        if (this.activeAutocraftJob == null) {
            this.activeAutocraftJob = this.autocraftQueue.poll();
        }

        player.sendSystemMessage(Component.literal("Autocrafting queued: " + count + "x " + target.getHoverName().getString() + " (" + plan.steps.size() + " steps)").withStyle(net.minecraft.ChatFormatting.GREEN));
        player.level().playSound(null, player.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.5F, 1.0F);

        broadcastFullSync();
        this.broadcastChanges();
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();

        if (!isServer) return;

        if (!isBlock) {
            consumeActionEnergy(5);
        }

        if (!hasPower()) {
            return;
        }

        boolean itemsChanged = false;

        // Smelter Ticking
        if (hasUpgrade(UpgradeType.SMELTER)) {
            ItemStack input = smelterContainer.getItem(0);
            ItemStack fuel = smelterContainer.getItem(1);
            ItemStack output = smelterContainer.getItem(2);

            if (smelterBurnTime > 0) {
                smelterBurnTime--;
            }

            if (player.level() instanceof ServerLevel serverLevel) {
                Optional<RecipeHolder<SmeltingRecipe>> recipeOpt = input.isEmpty() ? Optional.empty() :
                        serverLevel.getServer().getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(input), serverLevel);

                if (recipeOpt.isPresent()) {
                    SmeltingRecipe recipe = recipeOpt.get().value();
                    smelterCookDuration = recipe.cookingTime();
                    ItemStack res = recipe.assemble(new SingleRecipeInput(input));
                    boolean canOutput = output.isEmpty() || (ItemStack.isSameItemSameComponents(output, res) && output.getCount() + res.getCount() <= output.getMaxStackSize());

                    if (canOutput) {
                        if (smelterBurnTime <= 0 && !fuel.isEmpty() && serverLevel.fuelValues().isFuel(fuel)) {
                            smelterBurnTime = serverLevel.fuelValues().burnDuration(fuel);
                            smelterMaxBurnTime = smelterBurnTime;
                            fuel.shrink(1);
                            itemsChanged = true;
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
                                itemsChanged = true;
                            }
                        }
                    } else {
                        if (smelterCookTime > 0) {
                            smelterCookTime = Math.max(0, smelterCookTime - 2);
                        }
                    }
                } else if (smelterCookTime > 0) {
                    smelterCookTime = Math.max(0, smelterCookTime - 2);
                }
            }
        }

        // Brewing Stand Ticking
        if (hasUpgrade(UpgradeType.BREWING)) {
            ItemStack fuelStack = brewingContainer.getItem(0);
            ItemStack ingredient = brewingContainer.getItem(1);

            if (brewingFuel <= 0 && fuelStack.is(Items.BLAZE_POWDER)) {
                fuelStack.shrink(1);
                brewingFuel = 20;
                itemsChanged = true;
            }

            if (brewingFuel > 0 && !ingredient.isEmpty()) {
                var potionBrewing = player.level().potionBrewing();
                boolean canBrewAny = false;
                for (int p = 2; p <= 4; p++) {
                    ItemStack pot = brewingContainer.getItem(p);
                    if (!pot.isEmpty() && potionBrewing.hasMix(pot, ingredient)) {
                        canBrewAny = true;
                        break;
                    }
                }

                if (canBrewAny) {
                    brewingTime++;
                    if (brewingTime >= 400) {
                        brewingTime = 0;
                        brewingFuel--;
                        for (int p = 2; p <= 4; p++) {
                            ItemStack pot = brewingContainer.getItem(p);
                            if (!pot.isEmpty() && potionBrewing.hasMix(pot, ingredient)) {
                                brewingContainer.setItem(p, potionBrewing.mix(ingredient, pot));
                            }
                        }
                        ingredient.shrink(1);
                        itemsChanged = true;
                    }
                } else {
                    brewingTime = 0;
                }
            } else {
                brewingTime = 0;
            }
        }

        // Autocrafting Job & Queue Ticking
        if (activeAutocraftJob != null) {
            boolean done = activeAutocraftJob.tick(this, player);
            itemsChanged = true;
            if (done) {
                activeAutocraftJob = autocraftQueue.poll();
            }
        } else if (!autocraftQueue.isEmpty()) {
            activeAutocraftJob = autocraftQueue.poll();
            itemsChanged = true;
        }

        if (itemsChanged) {
            saveTerminalData();
            broadcastFullSync();
        }
    }

    public void applySyncData(CompoundTag tag, int totalCap) {
        synchronized (syncLock) {
            this.isLoading = true;
            try {
                this.totalStorageCapacity = totalCap;
                if (tag.contains("EnergyLong")) {
                    this.clientEnergyLong = tag.getLongOr("EnergyLong", 0L);
                }
                if (tag.contains("MaxEnergyLong")) {
                    this.clientMaxEnergyLong = tag.getLongOr("MaxEnergyLong", 100_000L);
                }
                if (tag.contains("Energy")) {
                    this.clientEnergy = tag.getIntOr("Energy", 0);
                    if (this.clientEnergyLong == 0L) this.clientEnergyLong = this.clientEnergy;
                }
                if (tag.contains("MaxEnergy")) {
                    this.clientMaxEnergy = tag.getIntOr("MaxEnergy", 100_000);
                    if (this.clientMaxEnergyLong == 0L) this.clientMaxEnergyLong = this.clientMaxEnergy;
                }
            activeEntries.clear();
            slotMetadataMap.clear();

            // 1. Sync Drives
            for (int bay = 0; bay < 2; bay++) {
                this.driveContainer.setItem(bay, ItemStack.EMPTY);
            }
            tag.getList("Drives").ifPresent(list -> {
                for (int i = 0; i < list.size(); i++) {
                    list.getCompound(i).ifPresent(driveTag -> {
                        int slot = driveTag.getIntOr("Bay", -1);
                        if (slot >= 0 && slot < 2) {
                            ItemStack stack = TerminalItem.loadItem(driveTag, "Item", player.level().registryAccess());
                            this.driveContainer.setItem(slot, stack);
                        }
                    });
                }
            });

            // 2. Sync Upgrades
            for (int slot = 0; slot < UPGRADE_SLOTS_COUNT; slot++) {
                this.upgradeContainer.setItem(slot, ItemStack.EMPTY);
            }
            tag.getList("Upgrades").ifPresent(list -> {
                for (int i = 0; i < list.size(); i++) {
                    list.getCompound(i).ifPresent(upgTag -> {
                        int slot = upgTag.getIntOr("Slot", -1);
                        if (slot >= 0 && slot < UPGRADE_SLOTS_COUNT) {
                            ItemStack stack = TerminalItem.loadItem(upgTag, "Item", player.level().registryAccess());
                            this.upgradeContainer.setItem(slot, stack);
                        }
                    });
                }
            });

            // 3. Sync Active Entries
            tag.getList("Entries").ifPresent(list -> {
                for (int i = 0; i < list.size(); i++) {
                    list.getCompound(i).ifPresent(entryTag -> {
                        boolean isFluid = entryTag.getBooleanOr("IsFluid", false);
                        long count = entryTag.getLongOr("Count", 0L);
                        if (count <= 0) return;
                        if (isFluid) {
                            String fId = entryTag.getStringOr("Fluid", "minecraft:water");
                            net.minecraft.core.component.DataComponentPatch fluidPatch = net.minecraft.core.component.DataComponentPatch.EMPTY;
                            var compTag = entryTag.get("FluidComponents");
                            if (compTag != null) {
                                fluidPatch = net.minecraft.core.component.DataComponentPatch.CODEC
                                        .parse(player.level().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), compTag)
                                        .resultOrPartial()
                                        .orElse(net.minecraft.core.component.DataComponentPatch.EMPTY);
                            }
                            activeEntries.add(new StoredEntry(fId, count, null, fluidPatch));
                        } else {
                            ItemStack item = TerminalItem.loadItem(entryTag, "Item", player.level().registryAccess());
                            if (!item.isEmpty()) {
                                activeEntries.add(new StoredEntry(item, count));
                            }
                        }
                    });
                }
            });

            // 4. Sync Module State
            int modOrd = tag.getIntOr("ActiveModule", 0);
            if (modOrd >= 0 && modOrd < ModuleType.values().length) {
                this.activeModule = ModuleType.values()[modOrd];
            }
            if (tag.contains("ActiveRightFarm")) {
                int farmOrd = tag.getIntOr("ActiveRightFarm", -1);
                FarmType[] vals = FarmType.values();
                if (farmOrd >= 0 && farmOrd < vals.length) {
                    this.activeRightFarmType = vals[farmOrd];
                } else {
                    this.activeRightFarmType = null;
                }
            } else {
                this.activeRightFarmType = null;
            }

            // 5. Sync Smelter & Brewing & Autocraft Data
            this.smelterCookTime = tag.getIntOr("SmelterCook", 0);
            this.smelterCookDuration = tag.getIntOr("SmelterDuration", 200);
            this.smelterBurnTime = tag.getIntOr("SmelterBurn", 0);
            this.smelterMaxBurnTime = tag.getIntOr("SmelterMaxBurn", 0);

            this.brewingTime = tag.getIntOr("BrewingTime", 0);
            this.brewingFuel = tag.getIntOr("BrewingFuel", 0);

            // 6. Sync Stonecutter
            this.selectedStonecutterRecipeIndex = tag.getIntOr("StonecutterSel", -1);
            this.stonecutterRecipeResults.clear();
            tag.getList("StonecutterRecipes").ifPresent(list -> {
                for (int i = 0; i < list.size(); i++) {
                    list.getCompound(i).ifPresent(resTag -> {
                        ItemStack resItem = TerminalItem.loadItem(resTag, "Item", player.level().registryAccess());
                        if (!resItem.isEmpty()) {
                            this.stonecutterRecipeResults.add(resItem);
                        }
                    });
                }
            });

            // 7. Sync Enchanting
            costs[0] = tag.getIntOr("EnchCost0", 0);
            costs[1] = tag.getIntOr("EnchCost1", 0);
            costs[2] = tag.getIntOr("EnchCost2", 0);
            enchantClue[0] = tag.getIntOr("EnchClue0", -1);
            enchantClue[1] = tag.getIntOr("EnchClue1", -1);
            enchantClue[2] = tag.getIntOr("EnchClue2", -1);
            levelClue[0] = tag.getIntOr("LevelClue0", -1);
            levelClue[1] = tag.getIntOr("LevelClue1", -1);
            levelClue[2] = tag.getIntOr("LevelClue2", -1);

            // 8. Sync Anvil
            this.anvilCost = tag.getIntOr("AnvilCost", 0);
            this.anvilCustomName = tag.getStringOr("AnvilName", "");

            // 9. Sync Autocrafting selection & ingredients
            this.selectedAutocraftTarget = TerminalItem.loadItem(tag, "SelectedAutocraftTarget", player.level().registryAccess());
            this.autocraftOutputPerCraft = tag.getIntOr("AutocraftOutputPerCraft", 1);
            this.selectedAutocraftIngredients.clear();
            tag.getList("AutocraftIngredients").ifPresent(list -> {
                for (int i = 0; i < list.size(); i++) {
                    list.getCompound(i).ifPresent(reqTag -> {
                        int c = reqTag.getIntOr("Count", 1);
                        ItemStack it = TerminalItem.loadItem(reqTag, "Item", player.level().registryAccess());
                        if (!it.isEmpty()) {
                            this.selectedAutocraftIngredients.add(new IngredientRequirement(it, c));
                        }
                    });
                }
            });

            if (tag.contains("AutocraftCanCraft")) {
                this.syncedCanCraft = tag.getBooleanOr("AutocraftCanCraft", false);
                this.syncedHasSubCrafts = tag.getBooleanOr("AutocraftHasSubCrafts", false);
                this.syncedRequiresSmelter = tag.getBooleanOr("AutocraftRequiresSmelter", false);
                this.syncedMissingFuel = tag.getBooleanOr("AutocraftMissingFuel", false);
                this.autocraftCount = tag.getIntOr("AutocraftCount", 1);

                this.syncedNeeded.clear();
                tag.getList("AutocraftNeeded").ifPresent(list -> {
                    for (int i = 0; i < list.size(); i++) {
                        list.getCompound(i).ifPresent(nTag -> {
                            Item item = BuiltInRegistries.ITEM.get(Identifier.parse(nTag.getStringOr("Item", ""))).map(Holder::value).orElse(null);
                            if (item != null) {
                                this.syncedNeeded.put(item, nTag.getIntOr("Count", 1));
                            }
                        });
                    }
                });

                this.syncedAvailable.clear();
                tag.getList("AutocraftAvailable").ifPresent(list -> {
                    for (int i = 0; i < list.size(); i++) {
                        list.getCompound(i).ifPresent(aTag -> {
                            Item item = BuiltInRegistries.ITEM.get(Identifier.parse(aTag.getStringOr("Item", ""))).map(Holder::value).orElse(null);
                            if (item != null) {
                                this.syncedAvailable.put(item, aTag.getIntOr("Count", 0));
                            }
                        });
                    }
                });

                this.syncedCraftable.clear();
                tag.getList("AutocraftCraftable").ifPresent(list -> {
                    for (int i = 0; i < list.size(); i++) {
                        list.getCompound(i).ifPresent(cTag -> {
                            Item item = BuiltInRegistries.ITEM.get(Identifier.parse(cTag.getStringOr("Item", ""))).map(Holder::value).orElse(null);
                            if (item != null) {
                                this.syncedCraftable.put(item, cTag.getIntOr("Count", 0));
                            }
                        });
                    }
                });
            } else {
                this.syncedCanCraft = false;
                this.syncedHasSubCrafts = false;
                this.syncedRequiresSmelter = false;
                this.syncedMissingFuel = false;
                this.syncedNeeded.clear();
                this.syncedAvailable.clear();
                this.syncedCraftable.clear();
            }

            if (tag.getBooleanOr("HasAutocraft", false)) {
                this.autocraftClientStatus = tag.getStringOr("AutocraftStatus", "");
            } else {
                this.autocraftClientStatus = "";
                this.activeAutocraftJob = null;
            }

            this.availableSubCrafts.clear();
            tag.getList("AutocraftSubRules").ifPresent(list -> {
                for (int i = 0; i < list.size(); i++) {
                    list.getCompound(i).ifPresent(ruleTag -> {
                        Item targetIt = BuiltInRegistries.ITEM.get(Identifier.parse(ruleTag.getStringOr("Target", ""))).map(Holder::value).orElse(null);
                        Item sourceIt = BuiltInRegistries.ITEM.get(Identifier.parse(ruleTag.getStringOr("Source", ""))).map(Holder::value).orElse(null);
                        int srcCount = ruleTag.getIntOr("SrcCount", 1);
                        int yield = ruleTag.getIntOr("Yield", 1);
                        if (targetIt != null && sourceIt != null) {
                            this.availableSubCrafts.add(new AutocraftEngine.SubCraftRule(targetIt, sourceIt, srcCount, yield));
                        }
                    });
                }
            });

            tag.getCompound("Grindstone").ifPresent(grindTag -> {
                grindstoneContainer.setItem(0, TerminalItem.loadItem(grindTag, "Slot0", player.level().registryAccess()));
                grindstoneContainer.setItem(1, TerminalItem.loadItem(grindTag, "Slot1", player.level().registryAccess()));
                updateGrindstoneResult();
            });

            // Load Smithing Workstation Memory
            tag.getCompound("Smithing").ifPresent(smithTag -> {
                smithingContainer.setItem(0, TerminalItem.loadItem(smithTag, "Template", player.level().registryAccess()));
                smithingContainer.setItem(1, TerminalItem.loadItem(smithTag, "Base", player.level().registryAccess()));
                smithingContainer.setItem(2, TerminalItem.loadItem(smithTag, "Addition", player.level().registryAccess()));
                updateSmithingResult();
            });

            this.craftMultiplier = tag.getIntOr("CraftMultiplier", 64);
            this.terminalHeight = TerminalHeight.fromOrdinal(tag.getIntOr("TerminalHeight", 0));
            this.workstationPanelOpen = tag.getBooleanOr("WorkstationPanelOpen", false);
            if (!this.workstationPanelOpen) {
                this.activeModule = ModuleType.NONE;
                this.activeRightFarmType = null;
            }
            if (tag.contains("IsBlock")) {
                this.isBlock = tag.getBooleanOr("IsBlock", this.isBlock);
            }
            if (tag.contains("IsMekSuitTerminal")) {
                this.isMekSuitTerminal = tag.getBooleanOr("IsMekSuitTerminal", this.isMekSuitTerminal);
            }
            this.blockMagnetMode = tag.getIntOr("BlockMagnetMode", 0);
            this.handheldMagnetMode = tag.getIntOr("HandheldMagnetMode", tag.getBooleanOr("MagnetPickupToTerminal", true) ? 0 : 1);
            this.suitMagnetMode = tag.getIntOr("SuitMagnetMode", tag.getBooleanOr("MagnetPickupToTerminal", true) ? 0 : 1);
            this.magnetPickupToTerminal = isMagnetPickupToTerminal();
            this.wirelessLinked = tag.getBooleanOr("WirelessLinked", false);
            this.hasItemDriveSynced = tag.getBooleanOr("HasItemDrive", false);
            this.hasFluidDriveSynced = tag.getBooleanOr("HasFluidDrive", false);

            this.globalTagBlockEnabled = tag.getBooleanOr("GlobalTagBlockEnabled", false);
            this.globalBlockUnstackableNbt = tag.getBooleanOr("GlobalBlockUnstackableNbt", false);
            this.globalBlockedTags.clear();
            tag.getList("GlobalBlockedTags").ifPresent(list -> {
                for (int i = 0; i < list.size(); i++) {
                    list.getString(i).ifPresent(globalBlockedTags::add);
                }
            });

            this.wirelessContainer.setItem(0, ItemStack.EMPTY);
            tag.getCompound("WirelessCard").ifPresent(wTag -> {
                ItemStack wCard = TerminalItem.loadItem(wTag, "Item", player.level().registryAccess());
                this.wirelessContainer.setItem(0, wCard);
            });

            // Sync Left Panel, Trading Hall, and Villager Pods
            this.activeLeftPanel = LeftPanel.fromOrdinal(tag.getIntOr("ActiveLeftPanel", 0));
            this.activeTradingStallIndex = tag.getIntOr("ActiveTradingStallIndex", -1);
            this.tradingHallContainer.setItem(0, ItemStack.EMPTY);
            tag.getCompound("TradingHallCard").ifPresent(cTag -> {
                this.tradingHallContainer.setItem(0, TerminalItem.loadItem(cTag, "Card", player.level().registryAccess()));
            });
            this.modularCardContainer.setItem(0, ItemStack.EMPTY);
            tag.getCompound("ModularCard").ifPresent(cTag -> {
                this.modularCardContainer.setItem(0, TerminalItem.loadItem(cTag, "Card", player.level().registryAccess()));
            });
            if (!hasModularCard() && this.activeLeftPanel == LeftPanel.UPGRADES) {
                this.activeLeftPanel = LeftPanel.NONE;
            }
            if (!hasTradingHallChip() && this.activeLeftPanel == LeftPanel.TRADING_HALL) {
                this.activeLeftPanel = LeftPanel.NONE;
            }
            for (int i = 0; i < VILLAGER_POD_SLOTS; i++) {
                this.villagerPodContainer.setItem(i, ItemStack.EMPTY);
            }
            if (tag.contains("VillagerPods")) {
                tag.getList("VillagerPods").ifPresent(list -> {
                    for (int i = 0; i < list.size(); i++) {
                        list.getCompound(i).ifPresent(itemTag -> {
                            int slot = itemTag.getIntOr("Slot", -1);
                            if (slot >= 0 && slot < VILLAGER_POD_SLOTS) {
                                this.villagerPodContainer.setItem(slot, TerminalItem.loadItem(itemTag, "Item", player.level().registryAccess()));
                            }
                        });
                    }
                });
            } else {
                tag.getCompound("VillagerPod").ifPresent(pTag -> {
                    this.villagerPodContainer.setItem(0, TerminalItem.loadItem(pTag, "Villager", player.level().registryAccess()));
                    this.villagerPodContainer.setItem(1, TerminalItem.loadItem(pTag, "Workstation", player.level().registryAccess()));
                });
            }

            this.syncedVillagerProfession = tag.getStringOr("VillagerProfession", "");
            this.syncedVillagerLevel = tag.getIntOr("VillagerLevel", 0);
            this.syncedVillagerXp = tag.getIntOr("VillagerXp", 0);
            this.syncedVillagerMaxXp = tag.getIntOr("VillagerMaxXp", 0);
            this.syncedVillagerStationLinked = tag.getBooleanOr("VillagerStationLinked", false);

            this.syncedTradeOffers.clear();
            tag.getList("VillagerTrades").ifPresent(list -> {
                for (int i = 0; i < list.size(); i++) {
                    list.getCompound(i).ifPresent(oTag -> {
                        ItemStack costA = TerminalItem.loadItem(oTag, "CostA", player.level().registryAccess());
                        ItemStack costB = TerminalItem.loadItem(oTag, "CostB", player.level().registryAccess());
                        ItemStack result = TerminalItem.loadItem(oTag, "Result", player.level().registryAccess());
                        int uses = oTag.getIntOr("Uses", 0);
                        int maxUses = oTag.getIntOr("MaxUses", 0);
                        int xp = oTag.getIntOr("Xp", 0);
                        boolean outOfStock = oTag.getBooleanOr("OutOfStock", false);
                        this.syncedTradeOffers.add(new SyncedTradeOffer(costA, costB, result, uses, maxUses, xp, outOfStock));
                    });
                }
            });

            // Sync Farm & Forest System
            this.farmChipContainer.setItem(0, ItemStack.EMPTY);
            tag.getCompound("FarmChip").ifPresent(cTag -> {
                this.farmChipContainer.setItem(0, TerminalItem.loadItem(cTag, "Chip", player.level().registryAccess()));
            });
            this.farmBoneMealContainer.setItem(0, ItemStack.EMPTY);
            tag.getCompound("FarmBoneMeal").ifPresent(fTag -> {
                this.farmBoneMealContainer.setItem(0, TerminalItem.loadItem(fTag, "Item", player.level().registryAccess()));
            });

            tag.getCompound("FarmsData").ifPresent(farmsData -> {
                for (FarmType ft : FarmType.values()) {
                    SimpleContainer grid = clientFarmGridContainers.get(ft);
                    int[] destStages = clientFarmGrowthStagesMap.get(ft);
                    if (grid != null && destStages != null) {
                        for (int i = 0; i < TerminalBlockEntity.FARM_GRID_SIZE; i++) {
                            grid.setItem(i, ItemStack.EMPTY);
                        }
                        farmsData.getCompound(ft.name()).ifPresent(ftTag -> {
                            ftTag.getList("Grid").ifPresent(list -> {
                                for (int i = 0; i < list.size(); i++) {
                                    list.getCompound(i).ifPresent(itemTag -> {
                                        int slot = itemTag.getIntOr("Slot", -1);
                                        if (slot >= 0 && slot < TerminalBlockEntity.FARM_GRID_SIZE) {
                                            grid.setItem(slot, TerminalItem.loadItem(itemTag, "Item", player.level().registryAccess()));
                                        }
                                    });
                                }
                            });
                            int[] st = ftTag.getIntArray("GrowthStages").orElse(new int[0]);
                            if (st.length == TerminalBlockEntity.FARM_GRID_SIZE) {
                                System.arraycopy(st, 0, destStages, 0, TerminalBlockEntity.FARM_GRID_SIZE);
                            } else {
                                Arrays.fill(destStages, 0);
                            }
                        });
                    }
                }
            });

            if (!hasFarmChip() && this.activeLeftPanel == LeftPanel.FARM) {
                this.activeLeftPanel = LeftPanel.NONE;
            }

            // Load Modular Husbandry & Ranching
            this.ranchCardContainer.setItem(0, ItemStack.EMPTY);
            tag.getCompound("RanchCard").ifPresent(cTag -> {
                this.ranchCardContainer.setItem(0, TerminalItem.loadItem(cTag, "Card", player.level().registryAccess()));
            });
            for (int i = 0; i < TerminalBlockEntity.RANCH_SOCKETS_COUNT; i++) {
                this.ranchCapsuleContainer.setItem(i, ItemStack.EMPTY);
            }
            tag.getList("RanchCapsules").ifPresent(list -> {
                for (int i = 0; i < list.size(); i++) {
                    list.getCompound(i).ifPresent(itemTag -> {
                        int slot = itemTag.getIntOr("Slot", -1);
                        if (slot >= 0 && slot < TerminalBlockEntity.RANCH_SOCKETS_COUNT) {
                            this.ranchCapsuleContainer.setItem(slot, TerminalItem.loadItem(itemTag, "Item", player.level().registryAccess()));
                        }
                    });
                }
            });
            this.ranchProgress = tag.getIntOr("RanchProgress", 0);
            int[] loadedLevels = tag.getIntArray("BeeHoneyLevels").orElse(new int[TerminalBlockEntity.RANCH_SOCKETS_COUNT]);
            System.arraycopy(loadedLevels, 0, this.beeHoneyLevels, 0, Math.min(loadedLevels.length, TerminalBlockEntity.RANCH_SOCKETS_COUNT));
            int[] loadedProgress = tag.getIntArray("BeeTickProgress").orElse(new int[TerminalBlockEntity.RANCH_SOCKETS_COUNT]);
            System.arraycopy(loadedProgress, 0, this.beeTickProgress, 0, Math.min(loadedProgress.length, TerminalBlockEntity.RANCH_SOCKETS_COUNT));

            if (!hasModularRanchingCard() && this.activeLeftPanel == LeftPanel.RANCHING) {
                this.activeLeftPanel = LeftPanel.NONE;
            }

            // Load Mob Grinding System
            this.mobGrindModuleContainer.setItem(0, ItemStack.EMPTY);
            tag.getCompound("MobGrindModule").ifPresent(cTag -> {
                this.mobGrindModuleContainer.setItem(0, TerminalItem.loadItem(cTag, "Module", player.level().registryAccess()));
            });
            this.mobCanisterContainer.setItem(0, ItemStack.EMPTY);
            tag.getCompound("MobCanister").ifPresent(cTag -> {
                this.mobCanisterContainer.setItem(0, TerminalItem.loadItem(cTag, "Canister", player.level().registryAccess()));
            });
            this.mobGrinderProgress = tag.getIntOr("MobGrinderProgress", 0);
            if (!hasMobGrindModule() && this.activeLeftPanel == LeftPanel.MOB_GRINDER) {
                this.activeLeftPanel = LeftPanel.NONE;
            }

            for (int i = 0; i < com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT; i++) {
                this.agricultureContainer.setItem(i, ItemStack.EMPTY);
            }
            tag.getList("AgricultureChips").ifPresent(list -> {
                for (int i = 0; i < list.size(); i++) {
                    list.getCompound(i).ifPresent(itemTag -> {
                        int slot = itemTag.getIntOr("Slot", -1);
                        if (slot >= 0 && slot < com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT) {
                            this.agricultureContainer.setItem(slot, TerminalItem.loadItem(itemTag, "Item", player.level().registryAccess()));
                        }
                    });
                }
            });

            this.farmBoneMealContainer.setItem(0, ItemStack.EMPTY);
            tag.getCompound("FarmBoneMeal").ifPresent(fTag -> {
                this.farmBoneMealContainer.setItem(0, TerminalItem.loadItem(fTag, "Item", player.level().registryAccess()));
            });

            if (!tag.contains("FarmsData")) {
                for (int i = 0; i < TerminalBlockEntity.FARM_GRID_SIZE; i++) {
                    this.farmGridContainer.setItem(i, ItemStack.EMPTY);
                }
                tag.getList("FarmGrid").ifPresent(list -> {
                    for (int i = 0; i < list.size(); i++) {
                        list.getCompound(i).ifPresent(itemTag -> {
                            int slot = itemTag.getIntOr("Slot", -1);
                            if (slot >= 0 && slot < TerminalBlockEntity.FARM_GRID_SIZE) {
                                this.farmGridContainer.setItem(slot, TerminalItem.loadItem(itemTag, "Item", player.level().registryAccess()));
                            }
                        });
                    }
                });

                int[] stages = tag.getIntArray("FarmGrowthStages").orElse(new int[0]);
                if (stages.length == TerminalBlockEntity.FARM_GRID_SIZE) {
                    System.arraycopy(stages, 0, this.syncedGrowthStages, 0, TerminalBlockEntity.FARM_GRID_SIZE);
                } else {
                    Arrays.fill(this.syncedGrowthStages, 0);
                }
            }

            // Sync Security State
            if (tag.contains("OwnerUUID")) {
                try {
                    this.clientOwnerUuid = UUID.fromString(tag.getStringOr("OwnerUUID", ""));
                } catch (Exception ignored) {
                    this.clientOwnerUuid = null;
                }
            } else {
                this.clientOwnerUuid = null;
            }
            this.clientOwnerName = tag.getStringOr("OwnerName", "");
            this.clientSecurityMode = SecurityMode.byId(tag.getIntOr("SecurityMode", 0));
            if (tag.contains("LockedTeamId")) {
                try {
                    this.clientLockedTeamId = UUID.fromString(tag.getStringOr("LockedTeamId", ""));
                } catch (Exception ignored) {
                    this.clientLockedTeamId = null;
                }
            } else {
                this.clientLockedTeamId = null;
            }
            this.clientLockedTeamName = tag.getStringOr("LockedTeamName", "");
            this.clientTeamMemberRole = AccessRole.byId(tag.getIntOr("TeamMemberRole", AccessRole.FULL_ACCESS.getId()));
            this.clientAllyRole = AccessRole.byId(tag.getIntOr("AllyRole", AccessRole.READ_ONLY.getId()));
            this.clientRespectFtbClaims = tag.getBooleanOr("RespectFtbClaims", true);
            this.clientAllowExternalAutomation = tag.getBooleanOr("AllowExternalAutomation", false);
            this.clientFtbTeamsLoaded = tag.getBooleanOr("FtbTeamsLoaded", false);
            this.clientFtbChunksLoaded = tag.getBooleanOr("FtbChunksLoaded", false);
            this.clientViewerAccessRole = AccessRole.byId(tag.getIntOr("ViewerAccessRole", AccessRole.OWNER.getId()));

            this.clientWhitelist.clear();
            tag.getList("Whitelist").ifPresent(list -> {
                for (int i = 0; i < list.size(); i++) {
                    list.getCompound(i).ifPresent(wlTag -> {
                        String uStr = wlTag.getStringOr("UUID", "");
                        String pName = wlTag.getStringOr("Name", "");
                        int rId = wlTag.getIntOr("Role", AccessRole.FULL_ACCESS.getId());
                        if (!uStr.isEmpty()) {
                            try {
                                UUID u = UUID.fromString(uStr);
                                this.clientWhitelist.put(u, new AccessEntry(u, pName, AccessRole.byId(rId)));
                            } catch (Exception ignored) {}
                        }
                    });
                }
            });

            updateSlotPositions();
            rebuildMetadata();
        } finally {
            this.isLoading = false;
        }
        }
    }

    public void broadcastFullSync() {
        if (!isServer || !(player instanceof ServerPlayer serverPlayer)) return;

        CompoundTag tag = new CompoundTag();
        tag.putInt("TotalCapacity", totalStorageCapacity);
        tag.putBoolean("IsBlock", this.isBlock);
        tag.putBoolean("IsMekSuitTerminal", this.isMekSuitTerminal);
        tag.putInt("Energy", getEnergy());
        tag.putInt("MaxEnergy", getMaxEnergy());
        tag.putLong("EnergyLong", getEnergyLong());
        tag.putLong("MaxEnergyLong", getMaxEnergyLong());
        tag.putInt("ActiveModule", activeModule.ordinal());
        if (activeRightFarmType != null) {
            tag.putInt("ActiveRightFarm", activeRightFarmType.ordinal());
        } else {
            tag.remove("ActiveRightFarm");
        }
        tag.putBoolean("WorkstationPanelOpen", isWorkstationPanelOpen());

        // Security State
        TerminalBlockEntity be = getBlockEntity();
        if (be != null) {
            if (be.getOwnerUuid() != null) {
                tag.putString("OwnerUUID", be.getOwnerUuid().toString());
            }
            tag.putString("OwnerName", be.getOwnerName() != null ? be.getOwnerName() : "");
            tag.putInt("SecurityMode", be.getSecurityMode().ordinal());
            if (be.getLockedTeamId() != null) {
                tag.putString("LockedTeamId", be.getLockedTeamId().toString());
            }
            tag.putString("LockedTeamName", be.getLockedTeamName() != null ? be.getLockedTeamName() : "");
            tag.putInt("TeamMemberRole", be.getTeamMemberRole().getId());
            tag.putInt("AllyRole", be.getAllyRole().getId());
            tag.putBoolean("RespectFtbClaims", be.isRespectFtbClaims());
            tag.putBoolean("AllowExternalAutomation", be.isAllowExternalAutomation());
            tag.putBoolean("FtbTeamsLoaded", FtbSecurityCompat.isFtbTeamsLoaded());
            tag.putBoolean("FtbChunksLoaded", FtbSecurityCompat.isFtbChunksLoaded());
            tag.putInt("ViewerAccessRole", be.getAccessRole(serverPlayer).getId());

            ListTag wlTag = new ListTag();
            for (AccessEntry e : be.getWhitelist().values()) {
                CompoundTag et = new CompoundTag();
                et.putString("UUID", e.playerUuid().toString());
                et.putString("Name", e.playerName());
                et.putInt("Role", e.role().getId());
                wlTag.add(et);
            }
            tag.put("Whitelist", wlTag);
        } else {
            ItemStack stack = findLiveTerminalStack();
            if (!stack.isEmpty()) {
                UUID sOwnerUuid = TerminalItem.getStandaloneOwnerUuid(stack);
                if (sOwnerUuid != null) {
                    tag.putString("OwnerUUID", sOwnerUuid.toString());
                }
                tag.putString("OwnerName", TerminalItem.getStandaloneOwnerName(stack));
                tag.putInt("SecurityMode", TerminalItem.getStandaloneSecurityMode(stack).ordinal());
                UUID sTeamId = TerminalItem.getStandaloneLockedTeamId(stack);
                if (sTeamId != null) {
                    tag.putString("LockedTeamId", sTeamId.toString());
                }
                tag.putString("LockedTeamName", TerminalItem.getStandaloneLockedTeamName(stack));
                tag.putInt("TeamMemberRole", TerminalItem.getStandaloneTeamMemberRole(stack).getId());
                tag.putInt("AllyRole", TerminalItem.getStandaloneAllyRole(stack).getId());
                tag.putBoolean("RespectFtbClaims", TerminalItem.isStandaloneRespectFtbClaims(stack));
                tag.putBoolean("AllowExternalAutomation", false);
                tag.putBoolean("FtbTeamsLoaded", FtbSecurityCompat.isFtbTeamsLoaded());
                tag.putBoolean("FtbChunksLoaded", FtbSecurityCompat.isFtbChunksLoaded());
                tag.putInt("ViewerAccessRole", TerminalItem.getStandaloneAccessRole(stack, serverPlayer).getId());

                ListTag wlTag = new ListTag();
                for (AccessEntry e : TerminalItem.getStandaloneWhitelist(stack).values()) {
                    CompoundTag et = new CompoundTag();
                    et.putString("UUID", e.playerUuid().toString());
                    et.putString("Name", e.playerName());
                    et.putInt("Role", e.role().getId());
                    wlTag.add(et);
                }
                tag.put("Whitelist", wlTag);
            } else {
                tag.putInt("ViewerAccessRole", AccessRole.OWNER.getId());
            }
        }

        // Save Modular Husbandry & Ranching
        ItemStack ranchCard = ranchCardContainer.getItem(0);
        if (!ranchCard.isEmpty()) {
            CompoundTag rcTag = new CompoundTag();
            TerminalItem.saveItem(rcTag, "Card", ranchCard, player.level().registryAccess());
            tag.put("RanchCard", rcTag);
        } else {
            tag.remove("RanchCard");
        }

        ListTag rcList = new ListTag();
        for (int i = 0; i < TerminalBlockEntity.RANCH_SOCKETS_COUNT; i++) {
            ItemStack s = ranchCapsuleContainer.getItem(i);
            if (!s.isEmpty()) {
                CompoundTag itemTag = new CompoundTag();
                itemTag.putInt("Slot", i);
                TerminalItem.saveItem(itemTag, "Item", s, player.level().registryAccess());
                rcList.add(itemTag);
            }
        }
        tag.put("RanchCapsules", rcList);
        tag.putInt("RanchProgress", getRanchProgress());
        int[] curLevels = new int[TerminalBlockEntity.RANCH_SOCKETS_COUNT];
        int[] curProgress = new int[TerminalBlockEntity.RANCH_SOCKETS_COUNT];
        for (int i = 0; i < TerminalBlockEntity.RANCH_SOCKETS_COUNT; i++) {
            curLevels[i] = getBeeHoneyLevel(i);
            curProgress[i] = getBeeTickProgress(i);
        }
        tag.putIntArray("BeeHoneyLevels", curLevels);
        tag.putIntArray("BeeTickProgress", curProgress);

        // Save Mob Grinding System
        ItemStack mobModule = mobGrindModuleContainer.getItem(0);
        if (!mobModule.isEmpty()) {
            CompoundTag mmTag = new CompoundTag();
            TerminalItem.saveItem(mmTag, "Module", mobModule, player.level().registryAccess());
            tag.put("MobGrindModule", mmTag);
        } else {
            tag.remove("MobGrindModule");
        }
        ItemStack mobCan = mobCanisterContainer.getItem(0);
        if (!mobCan.isEmpty()) {
            CompoundTag mcTag = new CompoundTag();
            TerminalItem.saveItem(mcTag, "Canister", mobCan, player.level().registryAccess());
            tag.put("MobCanister", mcTag);
        } else {
            tag.remove("MobCanister");
        }
        tag.putInt("MobGrinderProgress", getMobGrinderProgress());

        tag.putInt("CraftMultiplier", craftMultiplier);
        tag.putInt("TerminalHeight", terminalHeight.ordinal());
        if (!hasModularCard() && activeLeftPanel == LeftPanel.UPGRADES) {
            activeLeftPanel = LeftPanel.NONE;
        }
        if (!hasTradingHallChip() && activeLeftPanel == LeftPanel.TRADING_HALL) {
            activeLeftPanel = LeftPanel.NONE;
        }
        if (!hasFarmChip() && activeLeftPanel == LeftPanel.FARM) {
            activeLeftPanel = LeftPanel.NONE;
        }
        if (!hasModularRanchingCard() && activeLeftPanel == LeftPanel.RANCHING) {
            activeLeftPanel = LeftPanel.NONE;
        }
        if (!hasMobGrindModule() && activeLeftPanel == LeftPanel.MOB_GRINDER) {
            activeLeftPanel = LeftPanel.NONE;
        }
        tag.putInt("ActiveLeftPanel", activeLeftPanel.ordinal());
        tag.putInt("BlockMagnetMode", blockMagnetMode);
        tag.putInt("HandheldMagnetMode", handheldMagnetMode);
        tag.putInt("SuitMagnetMode", suitMagnetMode);
        tag.putBoolean("MagnetPickupToTerminal", isMagnetPickupToTerminal());
        tag.putBoolean("WirelessLinked", isWirelessLinked());

        TerminalBlockEntity targetBe = this.remoteBlockEntity != null ? this.remoteBlockEntity : this.blockEntity;
        boolean hasItem = targetBe != null ? targetBe.hasNetworkItemDrive() : !getStandaloneItemDrives().isEmpty();
        boolean hasFluid = targetBe != null ? targetBe.hasNetworkFluidDrive() : !getStandaloneFluidDrives().isEmpty();
        tag.putBoolean("HasItemDrive", hasItem);
        tag.putBoolean("HasFluidDrive", hasFluid);

        // Drives
        ListTag drivesList = new ListTag();
        for (int bay = 0; bay < 2; bay++) {
            ItemStack stack = this.driveContainer.getItem(bay);
            if (!stack.isEmpty()) {
                CompoundTag driveTag = new CompoundTag();
                driveTag.putInt("Bay", bay);
                ItemStack.CODEC.encodeStart(player.level().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), stack)
                        .resultOrPartial()
                        .ifPresent(itemTag -> driveTag.put("Item", itemTag));
                drivesList.add(driveTag);
            }
        }
        tag.put("Drives", drivesList);

        // Upgrades
        ListTag upgList = new ListTag();
        for (int i = 0; i < UPGRADE_SLOTS_COUNT; i++) {
            ItemStack stack = upgradeContainer.getItem(i);
            if (!stack.isEmpty()) {
                CompoundTag upgTag = new CompoundTag();
                upgTag.putInt("Slot", i);
                ItemStack.CODEC.encodeStart(player.level().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), stack)
                        .resultOrPartial()
                        .ifPresent(itemTag -> upgTag.put("Item", itemTag));
                upgList.add(upgTag);
            }
        }
        tag.put("Upgrades", upgList);

        // Save Wireless Card
        ItemStack wCard = this.wirelessContainer.getItem(0);
        if (!wCard.isEmpty()) {
            CompoundTag wt = new CompoundTag();
            TerminalItem.saveItem(wt, "Item", wCard, player.level().registryAccess());
            tag.put("WirelessCard", wt);
        } else {
            tag.remove("WirelessCard");
        }

        // Active Entries
        ListTag entriesList = new ListTag();
        for (StoredEntry entry : activeEntries) {
            if (entry.count <= 0) continue;
            CompoundTag entryTag = new CompoundTag();
            entryTag.putBoolean("IsFluid", entry.isFluid);
            entryTag.putLong("Count", entry.count);
            if (entry.isFluid) {
                entryTag.putString("Fluid", entry.fluidId);
                if (!entry.fluidComponents.isEmpty()) {
                    net.minecraft.core.component.DataComponentPatch.CODEC
                            .encodeStart(player.level().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), entry.fluidComponents)
                            .resultOrPartial()
                            .ifPresent(compTag -> entryTag.put("FluidComponents", compTag));
                }
            } else {
                ItemStack.CODEC.encodeStart(player.level().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), entry.itemPrototype)
                        .resultOrPartial()
                        .ifPresent(itemTag -> entryTag.put("Item", itemTag));
            }
            entriesList.add(entryTag);
        }
        tag.put("Entries", entriesList);

        // Smelter & Brewing state
        tag.putInt("SmelterCook", smelterCookTime);
        tag.putInt("SmelterDuration", smelterCookDuration);
        tag.putInt("SmelterBurn", smelterBurnTime);
        tag.putInt("SmelterMaxBurn", smelterMaxBurnTime);

        tag.putInt("BrewingTime", brewingTime);
        tag.putInt("BrewingFuel", brewingFuel);

        // Stonecutter
        tag.putInt("StonecutterSel", selectedStonecutterRecipeIndex);
        ListTag scList = new ListTag();
        for (ItemStack res : stonecutterRecipeResults) {
            CompoundTag resTag = new CompoundTag();
            ItemStack.CODEC.encodeStart(player.level().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), res)
                    .resultOrPartial().ifPresent(itemTag -> resTag.put("Item", itemTag));
            scList.add(resTag);
        }
        tag.put("StonecutterRecipes", scList);

        // Enchanting
        tag.putInt("EnchCost0", costs[0]);
        tag.putInt("EnchCost1", costs[1]);
        tag.putInt("EnchCost2", costs[2]);
        tag.putInt("EnchClue0", enchantClue[0]);
        tag.putInt("EnchClue1", enchantClue[1]);
        tag.putInt("EnchClue2", enchantClue[2]);
        tag.putInt("LevelClue0", levelClue[0]);
        tag.putInt("LevelClue1", levelClue[1]);
        tag.putInt("LevelClue2", levelClue[2]);

        // Anvil
        tag.putInt("AnvilCost", anvilCost);
        tag.putString("AnvilName", anvilCustomName);

        // Autocrafting selection & ingredients
        if (!selectedAutocraftTarget.isEmpty()) {
            ItemStack.CODEC.encodeStart(player.level().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), selectedAutocraftTarget)
                    .resultOrPartial().ifPresent(itemTag -> tag.put("SelectedAutocraftTarget", itemTag));
            tag.putInt("AutocraftOutputPerCraft", autocraftOutputPerCraft);
            ListTag ingList = new ListTag();
            for (IngredientRequirement req : selectedAutocraftIngredients) {
                CompoundTag reqTag = new CompoundTag();
                reqTag.putInt("Count", req.count);
                ItemStack.CODEC.encodeStart(player.level().registryAccess().createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), req.item)
                        .resultOrPartial().ifPresent(itemTag -> reqTag.put("Item", itemTag));
                ingList.add(reqTag);
            }
            tag.put("AutocraftIngredients", ingList);

            if (player.level() instanceof ServerLevel serverLevel) {
                boolean hasSmelter = hasUpgrade(UpgradeType.SMELTER);
                boolean hasFuel = hasSmelterFuelAvailable();
                AutocraftEngine.PlanResult plan = AutocraftEngine.calculatePlan(
                        selectedAutocraftTarget, autocraftCount, activeEntries, serverLevel.getServer().getRecipeManager(),
                        selectedAutocraftIngredients, autocraftOutputPerCraft,
                        hasSmelter, hasFuel
                );
                tag.putBoolean("AutocraftCanCraft", plan.canCraft);
                tag.putBoolean("AutocraftHasSubCrafts", plan.hasSubCrafts());
                tag.putBoolean("AutocraftRequiresSmelter", plan.hasSmelting());
                tag.putBoolean("AutocraftMissingFuel", plan.missingFuel);
                tag.putInt("AutocraftCount", autocraftCount);

                ListTag neededList = new ListTag();
                for (Map.Entry<Item, Integer> entry : plan.needed.entrySet()) {
                    CompoundTag nTag = new CompoundTag();
                    nTag.putString("Item", BuiltInRegistries.ITEM.getKey(entry.getKey()).toString());
                    nTag.putInt("Count", entry.getValue());
                    neededList.add(nTag);
                }
                tag.put("AutocraftNeeded", neededList);

                ListTag availList = new ListTag();
                for (Map.Entry<Item, Integer> entry : plan.available.entrySet()) {
                    CompoundTag aTag = new CompoundTag();
                    aTag.putString("Item", BuiltInRegistries.ITEM.getKey(entry.getKey()).toString());
                    aTag.putInt("Count", entry.getValue());
                    availList.add(aTag);
                }
                tag.put("AutocraftAvailable", availList);

                ListTag craftList = new ListTag();
                for (Map.Entry<Item, Integer> entry : plan.craftable.entrySet()) {
                    CompoundTag cTag = new CompoundTag();
                    cTag.putString("Item", BuiltInRegistries.ITEM.getKey(entry.getKey()).toString());
                    cTag.putInt("Count", entry.getValue());
                    craftList.add(cTag);
                }
                tag.put("AutocraftCraftable", craftList);
            }
        }

        if (activeAutocraftJob != null) {
            tag.putBoolean("HasAutocraft", true);
            tag.putString("AutocraftStatus", activeAutocraftJob.getStatusText());
            tag.putInt("AutocraftProg", activeAutocraftJob.progressTicks);
        } else {
            tag.putBoolean("HasAutocraft", false);
        }

        if (!availableSubCrafts.isEmpty()) {
            ListTag subRulesList = new ListTag();
            for (AutocraftEngine.SubCraftRule rule : availableSubCrafts) {
                CompoundTag ruleTag = new CompoundTag();
                ruleTag.putString("Target", BuiltInRegistries.ITEM.getKey(rule.targetItem()).toString());
                ruleTag.putString("Source", BuiltInRegistries.ITEM.getKey(rule.sourceItem()).toString());
                ruleTag.putInt("SrcCount", rule.sourceCount());
                ruleTag.putInt("Yield", rule.targetYield());
                subRulesList.add(ruleTag);
            }
            tag.put("AutocraftSubRules", subRulesList);
        }

        // Grindstone
        CompoundTag grindTag = new CompoundTag();
        TerminalItem.saveItem(grindTag, "Slot0", grindstoneContainer.getItem(0), player.level().registryAccess());
        TerminalItem.saveItem(grindTag, "Slot1", grindstoneContainer.getItem(1), player.level().registryAccess());
        tag.put("Grindstone", grindTag);

        // Save Smithing Workstation Memory
        CompoundTag smithTag = new CompoundTag();
        TerminalItem.saveItem(smithTag, "Template", smithingContainer.getItem(0), player.level().registryAccess());
        TerminalItem.saveItem(smithTag, "Base", smithingContainer.getItem(1), player.level().registryAccess());
        TerminalItem.saveItem(smithTag, "Addition", smithingContainer.getItem(2), player.level().registryAccess());
        tag.put("Smithing", smithTag);

        // Trading Hall & Villager Pods
        ItemStack thCard = this.tradingHallContainer.getItem(0);
        if (!thCard.isEmpty()) {
            CompoundTag thTag = new CompoundTag();
            TerminalItem.saveItem(thTag, "Card", thCard, player.level().registryAccess());
            tag.put("TradingHallCard", thTag);
        }

        ItemStack modCard = this.modularCardContainer.getItem(0);
        if (!modCard.isEmpty()) {
            CompoundTag modTag = new CompoundTag();
            TerminalItem.saveItem(modTag, "Card", modCard, player.level().registryAccess());
            tag.put("ModularCard", modTag);
        }

        tag.putInt("ActiveTradingStallIndex", this.activeTradingStallIndex);
        ListTag vpList = new ListTag();
        for (int i = 0; i < VILLAGER_POD_SLOTS; i++) {
            ItemStack s = this.villagerPodContainer.getItem(i);
            if (!s.isEmpty()) {
                CompoundTag itemTag = new CompoundTag();
                itemTag.putInt("Slot", i);
                TerminalItem.saveItem(itemTag, "Item", s, player.level().registryAccess());
                vpList.add(itemTag);
            }
        }
        tag.put("VillagerPods", vpList);

        if (activeTradingStallIndex == 13) {
            int capIdx = 13 * 2;
            ItemStack capStack = (capIdx < VILLAGER_POD_SLOTS) ? villagerPodContainer.getItem(capIdx) : ItemStack.EMPTY;
            if (isCapsuleAllowedInStall(capStack, 13)) {
                int wsIdx = 13 * 2 + 1;
                ItemStack wsStack = (wsIdx < VILLAGER_POD_SLOTS) ? villagerPodContainer.getItem(wsIdx) : ItemStack.EMPTY;
                boolean linked = isWorkstationAllowedInStall(wsStack, 13);
                tag.putString("VillagerProfession", "Piglin Barterer");
                tag.putInt("VillagerLevel", 1);
                tag.putInt("VillagerXp", 0);
                tag.putInt("VillagerMaxXp", 0);
                tag.putBoolean("VillagerStationLinked", linked);
            }
        } else if (activeTradingStallIndex >= 0 && activeVillagerEntity != null) {
            VillagerData vd = activeVillagerEntity.getVillagerData();
            String profName = vd.profession().unwrapKey().map(k -> k.identifier().getPath()).orElse("unemployed");
            tag.putString("VillagerProfession", profName);
            tag.putInt("VillagerLevel", vd.level());
            tag.putInt("VillagerXp", activeVillagerEntity.getVillagerXp());
            tag.putInt("VillagerMaxXp", VillagerData.getMaxXpPerLevel(vd.level()));

            int wsIdx = activeTradingStallIndex * 2 + 1;
            ItemStack wsStack = (wsIdx < VILLAGER_POD_SLOTS) ? villagerPodContainer.getItem(wsIdx) : ItemStack.EMPTY;
            boolean linked = isWorkstationAllowedInStall(wsStack, activeTradingStallIndex);
            tag.putBoolean("VillagerStationLinked", linked);

            ListTag tradeList = new ListTag();
            MerchantOffers offers = activeVillagerEntity.getOffers();
            for (int i = 0; i < offers.size(); i++) {
                MerchantOffer offer = offers.get(i);
                CompoundTag oTag = new CompoundTag();
                TerminalItem.saveItem(oTag, "CostA", offer.getCostA(), player.level().registryAccess());
                TerminalItem.saveItem(oTag, "CostB", offer.getCostB(), player.level().registryAccess());
                TerminalItem.saveItem(oTag, "Result", offer.getResult(), player.level().registryAccess());
                oTag.putInt("Uses", offer.getUses());
                oTag.putInt("MaxUses", offer.getMaxUses());
                oTag.putInt("Xp", offer.getXp());
                oTag.putBoolean("OutOfStock", offer.isOutOfStock());
                tradeList.add(oTag);
            }
            tag.put("VillagerTrades", tradeList);
        } else {
            tag.putString("VillagerProfession", "");
            tag.putInt("VillagerLevel", 0);
            tag.putInt("VillagerXp", 0);
            tag.putInt("VillagerMaxXp", 0);
            tag.putBoolean("VillagerStationLinked", false);
        }

        // Farm & Forest System
        ItemStack fChip = this.farmChipContainer.getItem(0);
        if (!fChip.isEmpty()) {
            CompoundTag fcTag = new CompoundTag();
            TerminalItem.saveItem(fcTag, "Chip", fChip, player.level().registryAccess());
            tag.put("FarmChip", fcTag);
        }

        ListTag agTagList = new ListTag();
        for (int i = 0; i < com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT; i++) {
            ItemStack s = this.agricultureContainer.getItem(i);
            if (!s.isEmpty()) {
                CompoundTag itemTag = new CompoundTag();
                itemTag.putInt("Slot", i);
                TerminalItem.saveItem(itemTag, "Item", s, player.level().registryAccess());
                agTagList.add(itemTag);
            }
        }
        tag.put("AgricultureChips", agTagList);

        ItemStack fbm = this.farmBoneMealContainer.getItem(0);
        if (!fbm.isEmpty()) {
            CompoundTag fbmTag = new CompoundTag();
            TerminalItem.saveItem(fbmTag, "Item", fbm, player.level().registryAccess());
            tag.put("FarmBoneMeal", fbmTag);
        }

        // FarmsData sync for all 28 isolated farm grids and growth stages
        CompoundTag farmsDataTag = new CompoundTag();
        for (FarmType ft : FarmType.values()) {
            CompoundTag ftTag = new CompoundTag();
            SimpleContainer grid = getFarmGridContainer(ft);
            ListTag gList = new ListTag();
            for (int i = 0; i < TerminalBlockEntity.FARM_GRID_SIZE; i++) {
                ItemStack s = grid.getItem(i);
                if (!s.isEmpty()) {
                    CompoundTag itemTag = new CompoundTag();
                    itemTag.putInt("Slot", i);
                    TerminalItem.saveItem(itemTag, "Item", s, player.level().registryAccess());
                    gList.add(itemTag);
                }
            }
            ftTag.put("Grid", gList);
            ftTag.putIntArray("GrowthStages", getFarmGrowthStages(ft));
            farmsDataTag.put(ft.name(), ftTag);
        }
        tag.put("FarmsData", farmsDataTag);

        // Active farm grid fallback
        SimpleContainer activeGrid = getFarmGridContainer();
        ListTag fgList = new ListTag();
        for (int i = 0; i < TerminalBlockEntity.FARM_GRID_SIZE; i++) {
            ItemStack s = activeGrid.getItem(i);
            if (!s.isEmpty()) {
                CompoundTag itemTag = new CompoundTag();
                itemTag.putInt("Slot", i);
                TerminalItem.saveItem(itemTag, "Item", s, player.level().registryAccess());
                fgList.add(itemTag);
            }
        }
        tag.put("FarmGrid", fgList);
        tag.putIntArray("FarmGrowthStages", getFarmGrowthStages());

        ItemStack rCardSync = this.ranchCardContainer.getItem(0);
        if (!rCardSync.isEmpty()) {
            CompoundTag rcTag = new CompoundTag();
            TerminalItem.saveItem(rcTag, "Card", rCardSync, player.level().registryAccess());
            tag.put("RanchCard", rcTag);
        }

        ListTag rcListSync = new ListTag();
        for (int i = 0; i < TerminalBlockEntity.RANCH_SOCKETS_COUNT; i++) {
            ItemStack s = this.ranchCapsuleContainer.getItem(i);
            if (!s.isEmpty()) {
                CompoundTag itemTag = new CompoundTag();
                itemTag.putInt("Slot", i);
                TerminalItem.saveItem(itemTag, "Item", s, player.level().registryAccess());
                rcListSync.add(itemTag);
            }
        }
        tag.put("RanchCapsules", rcListSync);
        tag.putInt("RanchProgress", getRanchProgress());

        PacketDistributor.sendToPlayer(serverPlayer, new TerminalSyncPayload(this.containerId, totalStorageCapacity, tag));
    }

    @Override
    public void slotsChanged(Container container) {
        if (this.isLoading) return;
        if (updatingContainers) return;
        updatingContainers = true;
        try {
            super.slotsChanged(container);
            if (container == this.craftSlots) {
                updateCraftingResult();
                saveTerminalData();
            } else if (container == this.driveContainer) {
                onDriveSlotChanged();
            } else if (container == this.wirelessContainer) {
                onWirelessSlotChanged();
            } else if (container == this.upgradeContainer) {
                onUpgradeSlotChanged();
            } else if (container == this.smelterContainer) {
                saveTerminalData();
                this.broadcastChanges();
            } else if (container == this.brewingContainer) {
                saveTerminalData();
                this.broadcastChanges();
            } else if (container == this.anvilContainer) {
                updateAnvilResult();
            } else if (container == this.stonecutterContainer) {
                updateStonecutterResult();
            } else if (container == this.enchantingContainer) {
                updateEnchantmentOffers();
            } else if (container == this.cartographyContainer) {
                updateCartographyResult();
            } else if (container == this.grindstoneContainer) {
                updateGrindstoneResult();
            } else if (container == this.smithingContainer) {
                updateSmithingResult();
            } else if (container == this.tradingHallContainer) {
                onTradingHallSlotChanged();
            } else if (container == this.villagerPodContainer) {
                onVillagerPodChanged();
            } else if (container == this.farmChipContainer) {
                onFarmChipChanged();
            } else if (container == this.agricultureContainer) {
                onAgricultureSlotChanged();
            } else if (container == this.ranchCardContainer) {
                onRanchCardChanged();
            } else if (container == this.ranchCapsuleContainer) {
                onRanchCapsuleChanged();
            } else if (container == this.mobGrindModuleContainer) {
                onMobGrindModuleChanged();
            } else if (container == this.mobCanisterContainer) {
                if (isServer) {
                    saveTerminalData();
                    broadcastFullSync();
                    broadcastChanges();
                }
            } else if (container == this.farmBoneMealContainer || container == this.farmGridContainer) {
                if (isServer) {
                    saveTerminalData();
                    broadcastFullSync();
                    broadcastChanges();
                }
            }
        } finally {
            updatingContainers = false;
        }
    }

    public void setAnvilCustomName(String name) {
        this.anvilCustomName = (name == null) ? "" : name;
        updateAnvilResult();
        broadcastFullSync();
        this.broadcastChanges();
    }

    private void updateAnvilResult() {
        if (!isServer) return;
        ItemStack left = anvilContainer.getItem(0);
        ItemStack right = anvilContainer.getItem(1);
        ItemStack currentRes = anvilContainer.getItem(2);

        if (left.isEmpty()) {
            anvilCost = 0;
            if (!currentRes.isEmpty()) {
                anvilContainer.setItem(2, ItemStack.EMPTY);
                this.broadcastChanges();
            }
            return;
        }

        ItemStack result = left.copy();
        int cost = 0;

        boolean hasCustomName = (anvilCustomName != null && !anvilCustomName.trim().isEmpty());
        if (hasCustomName) {
            if (!anvilCustomName.equals(left.getHoverName().getString())) {
                result.set(DataComponents.CUSTOM_NAME, Component.literal(anvilCustomName));
                cost += 1;
            }
        } else if (left.has(DataComponents.CUSTOM_NAME)) {
            result.remove(DataComponents.CUSTOM_NAME);
            cost += 1;
        }

        if (!right.isEmpty()) {
            boolean isBook = right.is(Items.ENCHANTED_BOOK);
            if (left.isDamageableItem() && left.isValidRepairItem(right)) {
                int damage = left.getDamageValue();
                if (damage > 0) {
                    int repairPerItem = Math.max(1, left.getMaxDamage() / 4);
                    int repairCount = 0;
                    while (damage > 0 && repairCount < right.getCount()) {
                        damage -= repairPerItem;
                        cost++;
                        repairCount++;
                    }
                    result.setDamageValue(Math.max(0, damage));
                }
            } else if (left.isDamageableItem() && left.is(right.getItem())) {
                int maxDamage = left.getMaxDamage();
                int leftDur = maxDamage - left.getDamageValue();
                int rightDur = maxDamage - right.getDamageValue();
                int bonus = maxDamage * 12 / 100;
                int newDur = leftDur + rightDur + bonus;
                result.setDamageValue(Math.max(0, maxDamage - newDur));
                cost += 2;

                // Merge enchantments from secondary item
                ItemEnchantments rightEnchants = right.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
                if (!rightEnchants.isEmpty()) {
                    ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(result.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
                    for (var entry : rightEnchants.entrySet()) {
                        mutable.upgrade(entry.getKey(), entry.getIntValue());
                        cost += Math.max(1, entry.getIntValue());
                    }
                    result.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());
                }
            } else if (isBook) {
                ItemEnchantments bookEnchants = right.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
                ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(result.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
                boolean appliedAny = false;
                for (var entry : bookEnchants.entrySet()) {
                    mutable.upgrade(entry.getKey(), entry.getIntValue());
                    cost += Math.max(1, entry.getIntValue());
                    appliedAny = true;
                }
                if (appliedAny) {
                    result.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());
                }
            }
        }

        if (cost <= 0 && right.isEmpty() && !hasCustomName) {
            anvilCost = 0;
            if (!currentRes.isEmpty()) {
                anvilContainer.setItem(2, ItemStack.EMPTY);
            }
        } else {
            anvilCost = Math.max(1, cost);
            anvilContainer.setItem(2, result);
        }
        saveTerminalData();
        broadcastFullSync();
        this.broadcastChanges();
    }

    public void selectStonecutterRecipe(int index) {
        if (!isServer) return;
        this.selectedStonecutterRecipeIndex = index;
        if (index >= 0 && index < stonecutterRecipeResults.size()) {
            stonecutterContainer.setItem(1, stonecutterRecipeResults.get(index).copy());
        } else {
            stonecutterContainer.setItem(1, ItemStack.EMPTY);
        }
        broadcastFullSync();
        this.broadcastChanges();
    }

    private void updateStonecutterResult() {
        if (!isServer) return;
        ItemStack input = stonecutterContainer.getItem(0);
        stonecutterRecipeResults.clear();

        if (input.isEmpty()) {
            selectedStonecutterRecipeIndex = -1;
            stonecutterContainer.setItem(1, ItemStack.EMPTY);
            broadcastFullSync();
            this.broadcastChanges();
            return;
        }

        // 1. Stonecutter Recipes from Level RecipeAccess
        SelectableRecipe.SingleInputSet<StonecutterRecipe> set = player.level().recipeAccess().stonecutterRecipes().selectByInput(input);
        for (var entry : set.entries()) {
            entry.recipe().recipe().ifPresent(holder -> {
                ItemStack output = holder.value().assemble(new SingleRecipeInput(input));
                if (!output.isEmpty() && stonecutterRecipeResults.stream().noneMatch(existing -> ItemStack.isSameItemSameComponents(existing, output))) {
                    stonecutterRecipeResults.add(output);
                }
            });
        }

        // 2. Query StonecutterRecipe directly from RecipeManager
        if (player.level() instanceof ServerLevel serverLevel) {
            for (RecipeHolder<?> holder : serverLevel.getServer().getRecipeManager().getRecipes()) {
                if (holder.value() instanceof StonecutterRecipe scRecipe) {
                    if (scRecipe.placementInfo().ingredients().stream().anyMatch(ing -> ing.test(input))) {
                        ItemStack output = scRecipe.assemble(new SingleRecipeInput(input));
                        if (!output.isEmpty() && stonecutterRecipeResults.stream().noneMatch(existing -> ItemStack.isSameItemSameComponents(existing, output))) {
                            stonecutterRecipeResults.add(output);
                        }
                    }
                }
            }

            // 3. Wood / Generic Shaping Support:
            // If the player puts wood planks (like Oak Planks) or other shapable blocks into the shaping station,
            // query crafting recipes that take this block and produce related items (slabs, stairs, buttons, pressure plates, etc.)!
            if (stonecutterRecipeResults.isEmpty()) {
                for (RecipeHolder<?> holder : serverLevel.getServer().getRecipeManager().getRecipes()) {
                    if (holder == null || holder.value() == null) continue;
                    try {
                        if (holder.value() instanceof CraftingRecipe craftingRecipe) {
                            PlacementInfo pInfo = null;
                            try {
                                pInfo = craftingRecipe.placementInfo();
                            } catch (Throwable ignored) {}

                            if (pInfo != null) {
                                var ingredients = pInfo.ingredients();
                                if (ingredients != null && !ingredients.isEmpty() && ingredients.stream().allMatch(ing -> ing.isEmpty() || ing.test(input))) {
                                    List<ItemStack> testItems = new ArrayList<>(Collections.nCopies(9, ItemStack.EMPTY));
                                    testItems.set(0, input.copyWithCount(1));
                                    ItemStack dummyRes = ItemStack.EMPTY;
                                    try {
                                        dummyRes = craftingRecipe.assemble(CraftingInput.of(3, 3, testItems));
                                        if (dummyRes.isEmpty()) {
                                            dummyRes = craftingRecipe.assemble(CraftingInput.of(1, 1, List.of(input.copyWithCount(1))));
                                        }
                                    } catch (Throwable ignored) {}

                                    if (!dummyRes.isEmpty() && !ItemStack.isSameItem(dummyRes, input)) {
                                        ItemStack rep = dummyRes.copyWithCount(1);
                                        if (stonecutterRecipeResults.stream().noneMatch(existing -> ItemStack.isSameItem(existing, rep))) {
                                            stonecutterRecipeResults.add(rep);
                                        }
                                    }
                                }
                            }
                        }
                    } catch (Throwable ignored) {}
                }
            }
        }

        if (selectedStonecutterRecipeIndex >= 0 && selectedStonecutterRecipeIndex < stonecutterRecipeResults.size()) {
            stonecutterContainer.setItem(1, stonecutterRecipeResults.get(selectedStonecutterRecipeIndex).copy());
        } else if (!stonecutterRecipeResults.isEmpty()) {
            selectedStonecutterRecipeIndex = 0;
            stonecutterContainer.setItem(1, stonecutterRecipeResults.get(0).copy());
        } else {
            selectedStonecutterRecipeIndex = -1;
            stonecutterContainer.setItem(1, ItemStack.EMPTY);
        }

        broadcastFullSync();
        this.broadcastChanges();
    }

    private void updateCartographyResult() {
        if (!isServer) return;
        ItemStack mapStack = this.cartographyContainer.getItem(0);
        ItemStack additionalStack = this.cartographyContainer.getItem(1);
        if (mapStack.isEmpty() || additionalStack.isEmpty()) {
            this.cartographyContainer.setItem(2, ItemStack.EMPTY);
            broadcastFullSync();
            this.broadcastChanges();
            return;
        }

        MapItemSavedData mapData = MapItem.getSavedData(mapStack, player.level());
        if (mapData != null) {
            ItemStack result = ItemStack.EMPTY;
            if (additionalStack.is(Items.PAPER) && !mapData.locked && mapData.scale < 4) {
                result = mapStack.copyWithCount(1);
                result.set(DataComponents.MAP_POST_PROCESSING, MapPostProcessing.SCALE);
            } else if (additionalStack.is(Items.GLASS_PANE) && !mapData.locked) {
                result = mapStack.copyWithCount(1);
                result.set(DataComponents.MAP_POST_PROCESSING, MapPostProcessing.LOCK);
            } else if (additionalStack.is(Items.MAP)) {
                result = mapStack.copyWithCount(2);
            }
            this.cartographyContainer.setItem(2, result);
        } else {
            this.cartographyContainer.setItem(2, ItemStack.EMPTY);
        }
        broadcastFullSync();
        this.broadcastChanges();
    }

    public void updateGrindstoneResult() {
        if (!isServer) return;
        ItemStack input = this.grindstoneContainer.getItem(0);
        ItemStack additional = this.grindstoneContainer.getItem(1);
        ItemStack result = computeGrindstoneResult(input, additional);
        this.grindstoneResultContainer.setItem(0, result);
        broadcastFullSync();
        this.broadcastChanges();
    }

    public void updateSmithingResult() {
        if (!isServer) return;
        ItemStack template = this.smithingContainer.getItem(0);
        ItemStack base = this.smithingContainer.getItem(1);
        ItemStack addition = this.smithingContainer.getItem(2);
        if (template.isEmpty() || base.isEmpty() || addition.isEmpty()) {
            this.smithingContainer.setItem(3, ItemStack.EMPTY);
            broadcastFullSync();
            this.broadcastChanges();
            return;
        }

        if (this.player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            net.minecraft.world.item.crafting.SmithingRecipeInput input = new net.minecraft.world.item.crafting.SmithingRecipeInput(template, base, addition);
            var optRecipe = serverLevel.getServer().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.SMITHING, input, serverLevel);
            if (optRecipe.isPresent()) {
                ItemStack result = optRecipe.get().value().assemble(input);
                this.smithingContainer.setItem(3, result);
            } else {
                this.smithingContainer.setItem(3, ItemStack.EMPTY);
            }
        }
        broadcastFullSync();
        this.broadcastChanges();
    }

    private ItemStack computeGrindstoneResult(ItemStack input, ItemStack additional) {
        boolean hasAnItem = !input.isEmpty() || !additional.isEmpty();
        if (!hasAnItem) {
            return ItemStack.EMPTY;
        } else if (input.getCount() <= 1 && additional.getCount() <= 1) {
            boolean hasBothItems = !input.isEmpty() && !additional.isEmpty();
            if (!hasBothItems) {
                ItemStack item = !input.isEmpty() ? input : additional;
                return !EnchantmentHelper.hasAnyEnchantments(item) ? ItemStack.EMPTY : removeNonCursesFrom(item.copy());
            } else {
                return mergeGrindstoneItems(input, additional);
            }
        } else {
            return ItemStack.EMPTY;
        }
    }

    private ItemStack mergeGrindstoneItems(ItemStack input, ItemStack additional) {
        if (!input.is(additional.getItem())) {
            return ItemStack.EMPTY;
        } else {
            int durability = Math.max(input.getMaxDamage(), additional.getMaxDamage());
            int remaining1 = input.getMaxDamage() - input.getDamageValue();
            int remaining2 = additional.getMaxDamage() - additional.getDamageValue();
            int remaining = remaining1 + remaining2 + durability * 5 / 100;
            int count = 1;
            if (!input.isDamageableItem() || !input.isCombineRepairable()) {
                if (input.getMaxStackSize() < 2 || !ItemStack.matches(input, additional)) {
                    return ItemStack.EMPTY;
                }
                count = 2;
            }

            ItemStack newItem = input.copyWithCount(count);
            if (newItem.isDamageableItem()) {
                newItem.set(DataComponents.MAX_DAMAGE, durability);
                newItem.setDamageValue(Math.max(durability - remaining, 0));
                if (!additional.isCombineRepairable()) newItem.setDamageValue(input.getDamageValue());
            }

            mergeGrindstoneEnchantsFrom(newItem, additional);
            return removeNonCursesFrom(newItem);
        }
    }

    private void mergeGrindstoneEnchantsFrom(ItemStack target, ItemStack source) {
        EnchantmentHelper.updateEnchantments(target, newEnchantments -> {
            ItemEnchantments enchantments = EnchantmentHelper.getEnchantmentsForCrafting(source);
            for (it.unimi.dsi.fastutil.objects.Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
                Holder<Enchantment> enchant = entry.getKey();
                if (!enchant.is(EnchantmentTags.CURSE) || newEnchantments.getLevel(enchant) == 0) {
                    newEnchantments.upgrade(enchant, entry.getIntValue());
                }
            }
        });
    }

    private ItemStack removeNonCursesFrom(ItemStack item) {
        ItemEnchantments newEnchantments = EnchantmentHelper.updateEnchantments(
                item, enchantments -> enchantments.removeIf(enchantment -> !enchantment.is(EnchantmentTags.CURSE))
        );
        if (item.is(Items.ENCHANTED_BOOK) && newEnchantments.isEmpty()) {
            item = item.transmuteCopy(Items.BOOK);
        }

        int repairCost = 0;
        for (int i = 0; i < newEnchantments.size(); i++) {
            repairCost = AnvilMenu.calculateIncreasedRepairCost(repairCost);
        }

        item.set(DataComponents.REPAIR_COST, repairCost);
        return item;
    }

    public int computeGrindstoneExperience() {
        int amount = 0;
        amount += getExperienceFromItem(this.grindstoneContainer.getItem(0));
        amount += getExperienceFromItem(this.grindstoneContainer.getItem(1));
        if (amount > 0) {
            int halfAmount = (int) Math.ceil(amount / 2.0);
            return halfAmount + player.getRandom().nextInt(halfAmount + 1);
        }
        return 0;
    }

    private int getExperienceFromItem(ItemStack item) {
        if (item.isEmpty()) return 0;
        int amount = 0;
        ItemEnchantments enchantments = EnchantmentHelper.getEnchantmentsForCrafting(item);
        for (it.unimi.dsi.fastutil.objects.Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
            Holder<Enchantment> enchant = entry.getKey();
            int lvl = entry.getIntValue();
            if (!enchant.is(EnchantmentTags.CURSE)) {
                amount += enchant.value().getMinCost(lvl);
            }
        }
        return amount;
    }

    private List<EnchantmentInstance> getEnchantmentList(net.minecraft.core.RegistryAccess registries, ItemStack item, int offerIndex, int cost) {
        RandomSource rand = RandomSource.create((long) (player.getEnchantmentSeed() + offerIndex));
        Registry<Enchantment> registry = registries.lookupOrThrow(Registries.ENCHANTMENT);
        var tableTags = registry.get(EnchantmentTags.IN_ENCHANTING_TABLE);
        List<EnchantmentInstance> list = List.of();
        if (tableTags.isPresent()) {
            list = EnchantmentHelper.selectEnchantment(rand, item, Math.max(1, cost), tableTags.get().stream());
        }
        if (list.isEmpty()) {
            list = EnchantmentHelper.selectEnchantment(rand, item, Math.max(1, cost), registry.listElements().map(h -> (Holder<Enchantment>) h));
        }
        List<EnchantmentInstance> resultList = new ArrayList<>(list);
        if (item.is(Items.BOOK) && resultList.size() > 1) {
            resultList.remove(rand.nextInt(resultList.size()));
        }
        return resultList;
    }

    public void updateEnchantmentOffers() {
        if (!isServer) return;
        ItemStack item = enchantingContainer.getItem(0);
        if (item.isEmpty() || (!item.isEnchantable() && !item.is(Items.BOOK))) {
            for (int i = 0; i < 3; i++) {
                costs[i] = 0;
                enchantClue[i] = -1;
                levelClue[i] = -1;
            }
            saveTerminalData();
            broadcastFullSync();
            this.broadcastChanges();
            return;
        }

        RandomSource rand = RandomSource.create(player.getEnchantmentSeed());
        for (int i = 0; i < 3; i++) {
            costs[i] = EnchantmentHelper.getEnchantmentCost(rand, i, 15, item);
            if (costs[i] < i + 1) costs[i] = 0;
        }

        Registry<Enchantment> registry = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        for (int i = 0; i < 3; i++) {
            if (costs[i] > 0) {
                List<EnchantmentInstance> list = getEnchantmentList(player.level().registryAccess(), item, i, costs[i]);
                if (!list.isEmpty()) {
                    EnchantmentInstance inst = list.get(rand.nextInt(list.size()));
                    enchantClue[i] = registry.asHolderIdMap().getId(inst.enchantment());
                    levelClue[i] = inst.level();
                } else {
                    enchantClue[i] = -1;
                    levelClue[i] = -1;
                }
            } else {
                enchantClue[i] = -1;
                levelClue[i] = -1;
            }
        }

        saveTerminalData();
        broadcastFullSync();
        this.broadcastChanges();
    }

    public void performEnchantment(int offerIndex) {
        if (!isServer || offerIndex < 0 || offerIndex >= 3) return;
        int cost = costs[offerIndex];
        int lapisCost = offerIndex + 1;
        ItemStack item = enchantingContainer.getItem(0);
        ItemStack lapis = enchantingContainer.getItem(1);

        if (item.isEmpty() || (!item.isEnchantable() && !item.is(Items.BOOK)) || cost <= 0) return;
        if (!player.isCreative()) {
            if (player.experienceLevel < cost || player.experienceLevel < lapisCost) return;
            if (lapis.isEmpty() || !lapis.is(Items.LAPIS_LAZULI) || lapis.getCount() < lapisCost) return;
        }

        List<EnchantmentInstance> list = getEnchantmentList(player.level().registryAccess(), item, offerIndex, cost);
        if (!list.isEmpty()) {
            // Player enchantment performed handles XP deduction and advances player's enchantment seed
            player.onEnchantmentPerformed(item, lapisCost);

            ItemStack toEnchant;
            if (item.is(Items.BOOK)) {
                toEnchant = item.transmuteCopy(Items.ENCHANTED_BOOK, 1);
                if (item.getCount() > 1) {
                    item.shrink(1);
                    if (!player.getInventory().add(toEnchant)) {
                        player.drop(toEnchant, false);
                    }
                } else {
                    enchantingContainer.setItem(0, toEnchant);
                }
            } else {
                toEnchant = item;
            }

            for (EnchantmentInstance inst : list) {
                toEnchant.enchant(inst.enchantment(), inst.level());
            }

            if (!player.isCreative()) {
                lapis.consume(lapisCost, player);
                if (lapis.isEmpty()) {
                    enchantingContainer.setItem(1, ItemStack.EMPTY);
                }
            }

            player.awardStat(Stats.ENCHANT_ITEM);
            if (player instanceof ServerPlayer serverPlayer) {
                CriteriaTriggers.ENCHANTED_ITEM.trigger(serverPlayer, toEnchant, lapisCost);
            }

            enchantingContainer.setChanged();
            player.level().playSound(null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1.0F, player.getRandom().nextFloat() * 0.1F + 0.9F);
            updateEnchantmentOffers();
            saveTerminalData();
            broadcastFullSync();
            this.broadcastChanges();
        }
    }

    public void selectAutocraftTarget(ItemStack target) {
        if (!isServer || !(player.level() instanceof ServerLevel serverLevel)) return;
        this.selectedAutocraftTarget = target.copy();
        this.selectedAutocraftIngredients.clear();
        this.availableSubCrafts.clear();
        this.autocraftOutputPerCraft = 1;
        this.autocraftCount = 1;

        if (!target.isEmpty()) {
            boolean hasSmelter = hasUpgrade(UpgradeType.SMELTER);
            boolean hasFuel = hasSmelterFuelAvailable();
            AutocraftEngine.PlanResult plan = AutocraftEngine.calculatePlan(
                    target, 1, this.activeEntries, serverLevel.getServer().getRecipeManager(), null, 1,
                    hasSmelter, hasFuel
            );
            for (Map.Entry<Item, Integer> entry : plan.needed.entrySet()) {
                this.selectedAutocraftIngredients.add(new IngredientRequirement(new ItemStack(entry.getKey()), entry.getValue()));
            }
            this.availableSubCrafts.addAll(plan.subRules);
            if (!plan.steps.isEmpty()) {
                var lastStep = plan.steps.get(plan.steps.size() - 1);
                this.autocraftOutputPerCraft = Math.max(1, lastStep.outputCount() / Math.max(1, lastStep.craftCount()));
            }
        }
        broadcastFullSync();
        this.broadcastChanges();
    }

    private void updateCraftingResult() {
        if (!hasPower()) {
            this.resultSlots.setRecipeUsed((RecipeHolder<?>) null);
            this.resultSlots.setItem(0, ItemStack.EMPTY);
            this.broadcastChanges();
            return;
        }

        if (player.level() instanceof ServerLevel serverLevel) {
            CraftingInput craftingInput = this.craftSlots.asCraftInput();
            if (craftingInput.isEmpty()) {
                this.resultSlots.setRecipeUsed((RecipeHolder<?>) null);
                this.resultSlots.setItem(0, ItemStack.EMPTY);
                this.broadcastChanges();
                return;
            }

            Optional<RecipeHolder<CraftingRecipe>> optional = serverLevel.getServer().getRecipeManager()
                    .getRecipeFor(RecipeType.CRAFTING, craftingInput, serverLevel);

            CraftingInput effectiveInput = craftingInput;
            if (optional.isEmpty()) {
                // Some modded / custom recipes expect full 3x3 input rather than trimmed positioned input
                CraftingInput fullInput = CraftingInput.of(3, 3, this.craftSlots.getItems());
                optional = serverLevel.getServer().getRecipeManager()
                        .getRecipeFor(RecipeType.CRAFTING, fullInput, serverLevel);
                if (optional.isPresent()) {
                    effectiveInput = fullInput;
                }
            }

            if (optional.isPresent()) {
                RecipeHolder<CraftingRecipe> recipeHolder = optional.get();
                this.resultSlots.setRecipeUsed(recipeHolder);
                try {
                    ItemStack result = recipeHolder.value().assemble(effectiveInput);
                    this.resultSlots.setItem(0, result);
                } catch (Throwable t) {
                    com.cosmicchew.terminalmod.TerminalMod.LOGGER.error("[TerminalMod] Error assembling recipe: " + recipeHolder.id(), t);
                    this.resultSlots.setItem(0, ItemStack.EMPTY);
                }
            } else {
                this.resultSlots.setRecipeUsed((RecipeHolder<?>) null);
                this.resultSlots.setItem(0, ItemStack.EMPTY);
            }
            this.broadcastChanges();
        }
    }

    private void replenishCraftingGridFromStorage(ItemStack[] prev) {
        if (!isServer || prev == null) return;
        boolean changed = false;

        synchronized (syncLock) {
            for (int i = 0; i < Math.min(9, prev.length); i++) {
                ItemStack template = prev[i];
                if (template == null || template.isEmpty()) continue;

                if (craftSlots.getItem(i).isEmpty()) {
                    for (StoredEntry entry : activeEntries) {
                        if (!entry.isFluid && entry.count > 0 && ItemStack.isSameItemSameComponents(entry.itemPrototype, template)) {
                            entry.count--;
                            craftSlots.setItem(i, template.copyWithCount(1));
                            changed = true;
                            break;
                        }
                    }
                }
            }

            if (changed) {
                rebuildMetadata();
                saveAllDrives();
                saveTerminalData();
                updateCraftingResult();
                broadcastFullSync();
                this.broadcastChanges();
            }
        }
    }

    @Override
    public void clicked(int slotId, int button, ContainerInput clickType, Player player) {
        if (getEffectiveAccessRole() == com.cosmicchew.terminalmod.security.AccessRole.NONE) {
            return;
        }
        int invStart = playerInvStartIndex >= 0 ? playerInvStartIndex : this.slots.size();
        if (!hasPower() && slotId >= 0 && slotId < invStart) {
            return;
        }

        if (slotId >= this.slots.size()) {
            return;
        }

        if (slotId >= 0 && slotId < this.slots.size()) {
            Slot slot = this.slots.get(slotId);
            if (slot != null) {
                if (isModuleContainer(slot.container)) {
                    if (!getEffectiveAccessRole().canModifyModules()) {
                        return;
                    }
                } else if (slot.container != player.getInventory()) {
                    if (slotId == craftingResultSlotIndex) {
                        if (!getEffectiveAccessRole().canExtract()) {
                            return;
                        }
                    } else {
                        if (slot.hasItem() && !getEffectiveAccessRole().canExtract()) {
                            return;
                        }
                        if (!this.getCarried().isEmpty() && !getEffectiveAccessRole().canDeposit()) {
                            return;
                        }
                    }
                }
            }
        }

        if (slotId == craftingResultSlotIndex) {
            consumeActionEnergy(10);
            if (clickType == ContainerInput.QUICK_MOVE) {
                quickMoveStack(player, slotId);
                return;
            }

            if (clickType == ContainerInput.PICKUP && (button == 0 || button == 1)) {
                ItemStack proto = resultSlots.getItem(0);
                if (proto.isEmpty()) return;

                ItemStack carried = this.getCarried();
                if (!carried.isEmpty() && !ItemStack.isSameItemSameComponents(carried, proto)) {
                    return;
                }

                int maxStack = proto.getMaxStackSize();
                int currentCarriedCount = carried.isEmpty() ? 0 : carried.getCount();
                int roomInCarried = maxStack - currentCarriedCount;
                if (roomInCarried <= 0) return;

                int targetToCraft;
                if (button == 1) {
                    // Right-Click: half stack
                    int halfStack = Math.max(1, maxStack / 2);
                    if (craftMultiplier > 1) {
                        int targetHalf = Math.max(1, craftMultiplier / 2);
                        targetToCraft = Math.min(roomInCarried, Math.min(halfStack, targetHalf));
                    } else {
                        targetToCraft = Math.min(roomInCarried, Math.max(1, proto.getCount() / 2));
                    }
                } else {
                    // Left-Click: up to full stack (respecting MC normal limitations)
                    if (craftMultiplier > 1) {
                        targetToCraft = Math.min(roomInCarried, Math.min(craftMultiplier, maxStack));
                    } else {
                        targetToCraft = Math.min(roomInCarried, proto.getCount());
                    }
                }

                int craftedTotal = 0;
                ItemStack resultPrototype = proto.copy();
                Slot resultSlot = this.slots.get(craftingResultSlotIndex);

                while (craftedTotal < targetToCraft && resultSlot.hasItem()) {
                    ItemStack currentOutput = resultSlot.getItem();
                    if (currentOutput.isEmpty() || !ItemStack.isSameItemSameComponents(currentOutput, resultPrototype)) {
                        break;
                    }

                    ItemStack stackToTake = currentOutput.copy();
                    resultSlot.onTake(player, stackToTake);
                    craftedTotal += stackToTake.getCount();

                    updateCraftingResult();
                }

                if (craftedTotal > 0) {
                    if (carried.isEmpty()) {
                        this.setCarried(resultPrototype.copyWithCount(craftedTotal));
                    } else {
                        carried.grow(craftedTotal);
                        this.setCarried(carried);
                    }
                    saveAllDrives();
                    saveTerminalData();
                    broadcastFullSync();
                    this.broadcastChanges();
                }
                return;
            }
        }

        super.clicked(slotId, button, clickType, player);
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        ItemStack itemstack = ItemStack.EMPTY;
        if (index < 0 || index >= this.slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = this.slots.get(index);

        if (slot != null && slot.hasItem()) {
            ItemStack slotStack = slot.getItem();
            if (slotStack.isEmpty()) {
                return ItemStack.EMPTY;
            }

            if (slot.container == p.getInventory()) {
                if (!getEffectiveAccessRole().canDeposit()) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (isModuleContainer(slot.container)) {
                    if (!getEffectiveAccessRole().canModifyModules()) {
                        return ItemStack.EMPTY;
                    }
                } else {
                    if (!getEffectiveAccessRole().canExtract()) {
                        return ItemStack.EMPTY;
                    }
                }
            }

            itemstack = slotStack.copy();

            int invEnd = Math.min(this.slots.size(), hotbarStartIndex + 9);
            int invHotbarSplit = Math.min(this.slots.size(), hotbarStartIndex);

            if (index == craftingResultSlotIndex) {
                int targetCount = (craftMultiplier == 1) ? slotStack.getCount() : craftMultiplier;
                int craftedTotal = 0;
                ItemStack lastCrafted = ItemStack.EMPTY;

                while (slot.hasItem() && craftedTotal < targetCount) {
                    ItemStack toCraft = slot.getItem();
                    if (toCraft.isEmpty()) break;
                    if (!lastCrafted.isEmpty() && !ItemStack.isSameItemSameComponents(toCraft, lastCrafted)) break;

                    lastCrafted = toCraft.copy();
                    ItemStack copyToMove = toCraft.copy();

                    // 1. First try to deposit into the storage drive slots
                    boolean deposited = depositItemToStorage(copyToMove);
                    if (!deposited) {
                        // 2. If storage cannot accept, move to player inventory (NEVER workstation slots!)
                        if (!this.moveItemStackTo(copyToMove, playerInvStartIndex, invEnd, true)) {
                            break;
                        }
                    }

                    int craftedAmount = toCraft.getCount() - copyToMove.getCount();
                    if (craftedAmount <= 0) break;

                    craftedTotal += craftedAmount;
                    slot.onTake(p, toCraft);
                    updateCraftingResult();

                    if (!copyToMove.isEmpty()) break;
                }

                if (craftedTotal > 0) {
                    slot.onQuickCraft(lastCrafted.copyWithCount(craftedTotal), lastCrafted);
                    saveAllDrives();
                    saveTerminalData();
                    broadcastFullSync();
                    this.broadcastChanges();
                    return lastCrafted;
                }
                return ItemStack.EMPTY;
            } else if (index == driveSlot0Index || index == driveSlot1Index) {
                if (!this.moveItemStackTo(slotStack, playerInvStartIndex, invEnd, true)) {
                    return ItemStack.EMPTY;
                }
                onDriveSlotChanged();
            } else if (index == wirelessSlotIndex) {
                if (!this.moveItemStackTo(slotStack, playerInvStartIndex, invEnd, true)) {
                    return ItemStack.EMPTY;
                }
                onWirelessSlotChanged();
            } else if (index == modularCardSlotIndex) {
                if (!this.moveItemStackTo(slotStack, playerInvStartIndex, invEnd, true)) {
                    return ItemStack.EMPTY;
                }
                onModularCardSlotChanged();
            } else if (index == tradingHallSlotIndex) {
                if (!this.moveItemStackTo(slotStack, playerInvStartIndex, invEnd, true)) {
                    return ItemStack.EMPTY;
                }
                onTradingHallSlotChanged();
            } else if (index == farmChipSlotIndex) {
                if (!this.moveItemStackTo(slotStack, playerInvStartIndex, invEnd, true)) {
                    return ItemStack.EMPTY;
                }
                onFarmChipChanged();
            } else if (index == ranchCardSlotIndex) {
                if (!this.moveItemStackTo(slotStack, playerInvStartIndex, invEnd, true)) {
                    return ItemStack.EMPTY;
                }
                onRanchCardChanged();
            } else if (index == mobGrindModuleSlotIndex) {
                if (!this.moveItemStackTo(slotStack, playerInvStartIndex, invEnd, true)) {
                    return ItemStack.EMPTY;
                }
                onMobGrindModuleChanged();
            } else if (index == mobCanisterSlotIndex) {
                if (!this.moveItemStackTo(slotStack, playerInvStartIndex, invEnd, true)) {
                    return ItemStack.EMPTY;
                }
                if (isServer) {
                    saveTerminalData();
                    broadcastFullSync();
                    broadcastChanges();
                }
            } else if (farmBoneMealSlotIndex >= 0 && index == farmBoneMealSlotIndex) {
                if (!this.moveItemStackTo(slotStack, playerInvStartIndex, invEnd, true)) {
                    return ItemStack.EMPTY;
                }
                if (isServer) {
                    saveTerminalData();
                    broadcastFullSync();
                    broadcastChanges();
                }
            } else if (farmGridStartIndex >= 0 && index >= farmGridStartIndex && index < farmGridStartIndex + TerminalBlockEntity.FARM_GRID_SIZE && farmGridStartIndex + TerminalBlockEntity.FARM_GRID_SIZE <= this.slots.size()) {
                if (!this.moveItemStackTo(slotStack, playerInvStartIndex, invEnd, true)) {
                    return ItemStack.EMPTY;
                }
                if (isServer) {
                    saveTerminalData();
                    broadcastFullSync();
                    broadcastChanges();
                }
            } else if (villagerPodsStartIndex >= 0 && index >= villagerPodsStartIndex && index < villagerPodsStartIndex + VILLAGER_POD_SLOTS * 2 && villagerPodsStartIndex + VILLAGER_POD_SLOTS * 2 <= this.slots.size()) {
                if (!this.moveItemStackTo(slotStack, playerInvStartIndex, invEnd, true)) {
                    return ItemStack.EMPTY;
                }
                onVillagerPodChanged();
            } else if (agricultureStartIndex >= 0 && index >= agricultureStartIndex && index < agricultureStartIndex + com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT && agricultureStartIndex + com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT <= this.slots.size()) {
                if (!this.moveItemStackTo(slotStack, playerInvStartIndex, invEnd, true)) {
                    return ItemStack.EMPTY;
                }
                onAgricultureSlotChanged();
            } else if (ranchCapsulesStartIndex >= 0 && index >= ranchCapsulesStartIndex && index < ranchCapsulesStartIndex + TerminalBlockEntity.RANCH_SOCKETS_COUNT && ranchCapsulesStartIndex + TerminalBlockEntity.RANCH_SOCKETS_COUNT <= this.slots.size()) {
                if (!this.moveItemStackTo(slotStack, playerInvStartIndex, invEnd, true)) {
                    return ItemStack.EMPTY;
                }
                onRanchCapsuleChanged();
            } else if (index >= upgradeStartIndex && index < upgradeStartIndex + UPGRADE_SLOTS_COUNT && upgradeStartIndex + UPGRADE_SLOTS_COUNT <= this.slots.size()) {
                if (!this.moveItemStackTo(slotStack, playerInvStartIndex, invEnd, true)) {
                    return ItemStack.EMPTY;
                }
                onUpgradeSlotChanged();
            } else if (index >= craftingGridStartIndex && index < craftingGridStartIndex + 9 && craftingGridStartIndex + 9 <= this.slots.size()) {
                if (!this.moveItemStackTo(slotStack, playerInvStartIndex, invEnd, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (index >= hotbarStartIndex + 9 && index < this.slots.size()) {
                // Shift-clicking OUT of any module slot into player inventory
                if (!this.moveItemStackTo(slotStack, playerInvStartIndex, invEnd, true)) {
                    return ItemStack.EMPTY;
                }
                slot.onTake(p, slotStack);
            } else if (index >= playerInvStartIndex && index < hotbarStartIndex + 9) {
                if (DriveSlot.isDriveItem(slotStack)) {
                    if (!this.isBlock && this.isWirelessLinked()) {
                        return ItemStack.EMPTY;
                    } else if (driveSlot0Index >= 0 && driveSlot0Index < this.slots.size() && this.moveItemStackTo(slotStack, driveSlot0Index, driveSlot0Index + 1, false)) {
                        onDriveSlotChanged();
                    } else if (driveSlot1Index >= 0 && driveSlot1Index < this.slots.size() && this.moveItemStackTo(slotStack, driveSlot1Index, driveSlot1Index + 1, false)) {
                        onDriveSlotChanged();
                    } else {
                        return ItemStack.EMPTY;
                    }
                } else if (slotStack.is(ModItems.MODULAR_CARD.get())) {
                    if (modularCardContainer.getItem(0).isEmpty() && modularCardSlotIndex >= 0 && modularCardSlotIndex < this.slots.size() && this.moveItemStackTo(slotStack, modularCardSlotIndex, modularCardSlotIndex + 1, false)) {
                        onModularCardSlotChanged();
                    } else {
                        return ItemStack.EMPTY;
                    }
                } else if (slotStack.getItem() instanceof TradingHallCardItem) {
                    if (tradingHallSlotIndex >= 0 && tradingHallSlotIndex < this.slots.size() && this.moveItemStackTo(slotStack, tradingHallSlotIndex, tradingHallSlotIndex + 1, false)) {
                        onTradingHallSlotChanged();
                    } else {
                        return ItemStack.EMPTY;
                    }
                } else if (slotStack.is(com.cosmicchew.terminalmod.init.ModItems.MODULAR_HARVEST_CARD.get())) {
                    if (farmChipContainer.getItem(0).isEmpty() && farmChipSlotIndex >= 0 && farmChipSlotIndex < this.slots.size() && this.moveItemStackTo(slotStack, farmChipSlotIndex, farmChipSlotIndex + 1, false)) {
                        onFarmChipChanged();
                    } else {
                        return ItemStack.EMPTY;
                    }
                } else if (slotStack.is(com.cosmicchew.terminalmod.init.ModItems.MODULAR_RANCHING_CARD.get())) {
                    if (ranchCardContainer.getItem(0).isEmpty() && ranchCardSlotIndex >= 0 && ranchCardSlotIndex < this.slots.size() && this.moveItemStackTo(slotStack, ranchCardSlotIndex, ranchCardSlotIndex + 1, false)) {
                        onRanchCardChanged();
                    } else {
                        return ItemStack.EMPTY;
                    }
                } else if (slotStack.getItem() instanceof com.cosmicchew.terminalmod.item.MobGrindModuleItem) {
                    if (mobGrindModuleContainer.getItem(0).isEmpty() && mobGrindModuleSlotIndex >= 0 && mobGrindModuleSlotIndex < this.slots.size() && this.moveItemStackTo(slotStack, mobGrindModuleSlotIndex, mobGrindModuleSlotIndex + 1, false)) {
                        onMobGrindModuleChanged();
                    } else {
                        return ItemStack.EMPTY;
                    }
                } else if (slotStack.getItem() instanceof com.cosmicchew.terminalmod.item.MobCanisterItem) {
                    if (hasMobGrindModule() && mobCanisterContainer.getItem(0).isEmpty() && mobCanisterSlotIndex >= 0 && mobCanisterSlotIndex < this.slots.size() && this.moveItemStackTo(slotStack, mobCanisterSlotIndex, mobCanisterSlotIndex + 1, false)) {
                        if (isServer) {
                            saveTerminalData();
                            broadcastFullSync();
                            broadcastChanges();
                        }
                    } else {
                        return ItemStack.EMPTY;
                    }
                } else if (slotStack.getItem() instanceof AnimalCaptureCapsuleItem && AnimalCaptureCapsuleItem.hasAnimal(slotStack)) {
                    if (ranchCapsulesStartIndex >= 0 && ranchCapsulesStartIndex + TerminalBlockEntity.RANCH_SOCKETS_COUNT <= this.slots.size() && hasModularRanchingCard()) {
                        if (this.moveItemStackTo(slotStack, ranchCapsulesStartIndex, ranchCapsulesStartIndex + TerminalBlockEntity.RANCH_SOCKETS_COUNT, false)) {
                            onRanchCapsuleChanged();
                        } else {
                            return ItemStack.EMPTY;
                        }
                    } else {
                        return ItemStack.EMPTY;
                    }
                } else if (slotStack.getItem() instanceof FarmChipItem) {
                    if (agricultureStartIndex >= 0 && agricultureStartIndex + com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT <= this.slots.size() && hasModularHarvestCard()) {
                        if (this.moveItemStackTo(slotStack, agricultureStartIndex, agricultureStartIndex + com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT, false)) {
                            onAgricultureSlotChanged();
                        } else {
                            return ItemStack.EMPTY;
                        }
                    } else {
                        return ItemStack.EMPTY;
                    }
                } else if (((activeLeftPanel == LeftPanel.FARM && !hasModularHarvestCard() && hasFarmChip()) || (isWorkstationPanelOpen() && activeRightFarmType != null)) && slotStack.is(Items.BONE_MEAL) && farmBoneMealSlotIndex >= 0 && farmBoneMealSlotIndex < this.slots.size()) {
                    if (this.moveItemStackTo(slotStack, farmBoneMealSlotIndex, farmBoneMealSlotIndex + 1, false)) {
                        if (isServer) {
                            saveTerminalData();
                            broadcastFullSync();
                            broadcastChanges();
                        }
                    } else {
                        return ItemStack.EMPTY;
                    }
                } else if (((activeLeftPanel == LeftPanel.FARM && !hasModularHarvestCard() && hasFarmChip()) || (isWorkstationPanelOpen() && activeRightFarmType != null)) && slotStack.is(Items.WATER_BUCKET) && farmGridStartIndex >= 0 && farmGridStartIndex + TerminalBlockEntity.FARM_GRID_SIZE <= this.slots.size()) {
                    int waterSlot = farmGridStartIndex + TerminalBlockEntity.WATER_SLOT_INDEX;
                    if (waterSlot < this.slots.size() && this.moveItemStackTo(slotStack, waterSlot, waterSlot + 1, false)) {
                        if (isServer) {
                            saveTerminalData();
                            broadcastFullSync();
                            broadcastChanges();
                        }
                    } else {
                        return ItemStack.EMPTY;
                    }
                } else if (((activeLeftPanel == LeftPanel.FARM && !hasModularHarvestCard() && hasFarmChip()) || (isWorkstationPanelOpen() && activeRightFarmType != null)) && farmGridStartIndex >= 0 && farmGridStartIndex + TerminalBlockEntity.FARM_GRID_SIZE <= this.slots.size() && (activeRightFarmType != null ? activeRightFarmType : getActiveFarmType()) != null && (activeRightFarmType != null ? activeRightFarmType : getActiveFarmType()).isValidPlant(slotStack)) {
                    FarmType ft = (activeRightFarmType != null) ? activeRightFarmType : getActiveFarmType();
                    boolean moved = false;
                    for (int gi = 0; gi < TerminalBlockEntity.FARM_GRID_SIZE; gi++) {
                        if (gi == TerminalBlockEntity.WATER_SLOT_INDEX) continue;
                        int slotI = farmGridStartIndex + gi;
                        if (slotI < this.slots.size() && this.moveItemStackTo(slotStack, slotI, slotI + 1, false)) {
                            moved = true;
                            if (slotStack.isEmpty()) break;
                        }
                    }
                    if (moved) {
                        if (isServer) {
                            saveTerminalData();
                            broadcastFullSync();
                            broadcastChanges();
                        }
                    } else if (!depositItemToStorage(slotStack)) {
                        return ItemStack.EMPTY;
                    }
                } else if (slotStack.getItem() instanceof VillagerCapsuleItem || slotStack.getItem() instanceof net.minecraft.world.item.SpawnEggItem) {
                    if (activeLeftPanel == LeftPanel.TRADING_HALL && activeTradingStallIndex >= 0 && villagerPodsStartIndex >= 0 && isCapsuleAllowedInStall(slotStack, activeTradingStallIndex)) {
                        int capSlot = villagerPodsStartIndex + activeTradingStallIndex * 2;
                        if (capSlot < this.slots.size() && this.moveItemStackTo(slotStack, capSlot, capSlot + 1, false)) {
                            onVillagerPodChanged();
                        } else {
                            return ItemStack.EMPTY;
                        }
                    } else {
                        return ItemStack.EMPTY;
                    }
                } else if (activeLeftPanel == LeftPanel.TRADING_HALL && activeTradingStallIndex >= 0 && villagerPodsStartIndex >= 0 && isWorkstationAllowedInStall(slotStack, activeTradingStallIndex)) {
                    int wsSlot = villagerPodsStartIndex + activeTradingStallIndex * 2 + 1;
                    if (wsSlot < this.slots.size() && this.moveItemStackTo(slotStack, wsSlot, wsSlot + 1, false)) {
                        onVillagerPodChanged();
                    } else {
                        return ItemStack.EMPTY;
                    }
                } else if (slotStack.getItem() instanceof UpgradeCardItem uCard) {
                    UpgradeType ut = uCard.getUpgradeType();
                    boolean canInsert = this.isBlock ? (ut != UpgradeType.MAGNET) : (ut != UpgradeType.BLOCK_MAGNET);
                    if (!canInsert) {
                        return ItemStack.EMPTY;
                    }
                    if (upgradeStartIndex >= 0 && upgradeStartIndex + UPGRADE_SLOTS_COUNT <= this.slots.size() && this.moveItemStackTo(slotStack, upgradeStartIndex, upgradeStartIndex + UPGRADE_SLOTS_COUNT, false)) {
                        onUpgradeSlotChanged();
                    } else {
                        return ItemStack.EMPTY;
                    }
                } else if (slotStack.getItem() instanceof WirelessCardItem) {
                    if (wirelessSlotIndex >= 0 && wirelessSlotIndex < this.slots.size() && this.moveItemStackTo(slotStack, wirelessSlotIndex, wirelessSlotIndex + 1, false)) {
                        onWirelessSlotChanged();
                    } else {
                        return ItemStack.EMPTY;
                    }
                } else if (isModuleActive(ModuleType.SMELTER)) {
                    if (p.level().fuelValues().isFuel(slotStack) && smelterFuelSlotIndex >= 0 && smelterFuelSlotIndex < this.slots.size() && this.moveItemStackTo(slotStack, smelterFuelSlotIndex, smelterFuelSlotIndex + 1, false)) {
                        // Moved to fuel slot
                    } else if (smelterInputSlotIndex >= 0 && smelterInputSlotIndex < this.slots.size() && this.moveItemStackTo(slotStack, smelterInputSlotIndex, smelterInputSlotIndex + 1, false)) {
                        // Moved to input slot
                    } else if (!depositItemToStorage(slotStack)) {
                        return ItemStack.EMPTY;
                    }
                } else if (isModuleActive(ModuleType.BREWING)) {
                    if (slotStack.is(Items.BLAZE_POWDER) && brewingFuelSlotIndex >= 0 && brewingFuelSlotIndex < this.slots.size() && this.moveItemStackTo(slotStack, brewingFuelSlotIndex, brewingFuelSlotIndex + 1, false)) {
                        // Moved to brewing fuel
                    } else if (p.level().potionBrewing().isIngredient(slotStack) && brewingIngredientSlotIndex >= 0 && brewingIngredientSlotIndex < this.slots.size() && this.moveItemStackTo(slotStack, brewingIngredientSlotIndex, brewingIngredientSlotIndex + 1, false)) {
                        // Moved to ingredient
                    } else if (brewingPotionStartIndex >= 0 && brewingPotionStartIndex + 3 <= this.slots.size() && this.moveItemStackTo(slotStack, brewingPotionStartIndex, brewingPotionStartIndex + 3, false)) {
                        // Moved to potion slots
                    } else if (!depositItemToStorage(slotStack)) {
                        return ItemStack.EMPTY;
                    }
                } else if (isModuleActive(ModuleType.ANVIL)) {
                    if (anvilSlot0Index >= 0 && anvilSlot1Index + 1 <= this.slots.size() && this.moveItemStackTo(slotStack, anvilSlot0Index, anvilSlot1Index + 1, false)) {
                        // Moved to anvil input 0 or 1
                    } else if (!depositItemToStorage(slotStack)) {
                        return ItemStack.EMPTY;
                    }
                } else if (isModuleActive(ModuleType.STONECUTTER)) {
                    if (stonecutterInputSlotIndex >= 0 && stonecutterInputSlotIndex < this.slots.size() && this.moveItemStackTo(slotStack, stonecutterInputSlotIndex, stonecutterInputSlotIndex + 1, false)) {
                        // Moved to stonecutter input
                    } else if (!depositItemToStorage(slotStack)) {
                        return ItemStack.EMPTY;
                    }
                } else if (isModuleActive(ModuleType.ENCHANTING)) {
                    if (slotStack.is(Items.LAPIS_LAZULI) && enchantingLapisSlotIndex >= 0 && enchantingLapisSlotIndex < this.slots.size() && this.moveItemStackTo(slotStack, enchantingLapisSlotIndex, enchantingLapisSlotIndex + 1, false)) {
                        // Moved to lapis slot
                    } else if ((slotStack.isEnchantable() || slotStack.is(Items.BOOK)) && enchantingItemSlotIndex >= 0 && enchantingItemSlotIndex < this.slots.size() && this.moveItemStackTo(slotStack, enchantingItemSlotIndex, enchantingItemSlotIndex + 1, false)) {
                        // Moved to enchantable item slot
                    } else if (!depositItemToStorage(slotStack)) {
                        return ItemStack.EMPTY;
                    }
                } else if (isModuleActive(ModuleType.CARTOGRAPHY)) {
                    if (cartographySlot0Index >= 0 && cartographySlot1Index + 1 <= this.slots.size() && this.moveItemStackTo(slotStack, cartographySlot0Index, cartographySlot1Index + 1, false)) {
                        // Moved to cartography slot 0 or 1
                    } else if (!depositItemToStorage(slotStack)) {
                        return ItemStack.EMPTY;
                    }
                } else if (isModuleActive(ModuleType.GRINDSTONE)) {
                    if (grindstoneSlot0Index >= 0 && grindstoneSlot1Index + 1 <= this.slots.size() && this.moveItemStackTo(slotStack, grindstoneSlot0Index, grindstoneSlot1Index + 1, false)) {
                        // Moved to grindstone slot 0 or 1
                    } else if (!depositItemToStorage(slotStack)) {
                        return ItemStack.EMPTY;
                    }
                } else if (isModuleActive(ModuleType.SMITHING)) {
                    if (smithingTemplateSlotIndex >= 0 && smithingAdditionSlotIndex + 1 <= this.slots.size() && this.moveItemStackTo(slotStack, smithingTemplateSlotIndex, smithingAdditionSlotIndex + 1, false)) {
                        // Moved to smithing inputs
                    } else if (!depositItemToStorage(slotStack)) {
                        return ItemStack.EMPTY;
                    }
                } else {
                    boolean deposited = depositItemToStorage(slotStack);
                    if (!deposited) {
                        return ItemStack.EMPTY;
                    }
                }
            }

            if (slotStack.isEmpty()) {
                slot.set(ItemStack.EMPTY);
            }
            slot.setChanged();

            if (slotStack.getCount() == itemstack.getCount()) {
                return ItemStack.EMPTY;
            }

            if (index < playerInvStartIndex || index >= hotbarStartIndex + 9) {
                slot.onTake(p, slotStack);
            }
            this.broadcastChanges();
            return ItemStack.EMPTY;
        }

        return ItemStack.EMPTY;
    }

    public void clearCraftingGrid() {
        if (!isServer) return;
        synchronized (syncLock) {
            for (int i = 0; i < 9; i++) {
                ItemStack stack = craftSlots.getItem(i);
                if (!stack.isEmpty()) {
                    depositItemToStorage(stack);
                    if (!stack.isEmpty()) {
                        if (!this.moveItemStackTo(stack, playerInvStartIndex, hotbarStartIndex + 9, false)) {
                            player.drop(stack, false);
                        }
                    }
                    craftSlots.setItem(i, ItemStack.EMPTY);
                }
            }
            saveAllDrives();
            saveTerminalData();
            updateCraftingResult();
            broadcastFullSync();
            this.broadcastChanges();
        }
    }

    public boolean depositItemFromMagnet(ItemStack stack) {
        return depositItemToStorage(stack);
    }

    public boolean depositItemToStorage(ItemStack source) {
        return depositItemToStorage(source, true, null);
    }

    private boolean depositItemToStorage(ItemStack source, boolean allowExternalRouting) {
        return depositItemToStorage(source, allowExternalRouting, null);
    }

    private boolean depositItemToStorage(ItemStack source, boolean allowExternalRouting, @Nullable net.neoforged.neoforge.transfer.transaction.TransactionContext tx) {
        if (source.isEmpty()) return false;
        if (!isServer) {
            if (canAcceptItem(source, allowExternalRouting, tx) || hasItemDrive()) {
                source.setCount(0);
                return true;
            }
            return false;
        }
        TerminalBlockEntity targetBe = this.remoteBlockEntity != null ? this.remoteBlockEntity : this.blockEntity;

        List<TerminalBlockEntity.AvailableDrive> itemDrives = targetBe != null ? targetBe.getAllItemDrives() : getStandaloneItemDrives();
        boolean anyDriveAccepts = false;
        for (TerminalBlockEntity.AvailableDrive d : itemDrives) {
            if (ItemDiskDriveItem.canAcceptItem(d.drive(), source)) {
                anyDriveAccepts = true;
                break;
            }
        }
        boolean globalBlocked = targetBe != null && targetBe.isGlobalTagBlocked(source);

        if (globalBlocked || (!itemDrives.isEmpty() && !anyDriveAccepts)) {
            if (!allowExternalRouting) return false;
            if (targetBe != null) {
                int original = source.getCount();
                ItemStack remaining = targetBe.divertToAdjacentInventories(source, false, tx);
                int diverted = original - remaining.getCount();
                source.setCount(remaining.getCount());
                if (diverted > 0) {
                    rebuildMetadata();
                    saveAllDrives();
                    broadcastFullSync();
                    this.broadcastChanges();
                    return true;
                }
            }
            return false;
        }

        synchronized (syncLock) {
            int originalCount = source.getCount();

            // 1. Try to route insertion to attached leaf inventories first (AE2 storage bus behavior)
            if (allowExternalRouting && targetBe != null && targetBe.getLevel() != null) {
                ItemStack remainder = targetBe.getStorageNetwork().insertItemToAttached(targetBe.getLevel(), source.copy(), false, tx);
                int insertedToAttached = originalCount - remainder.getCount();
                if (insertedToAttached > 0) {
                    ItemStack insertedProto = source.copyWithCount(1);
                    source.shrink(insertedToAttached);
                    boolean found = false;
                    for (StoredEntry entry : activeEntries) {
                        if (!entry.isFluid && ItemStack.isSameItemSameComponents(entry.itemPrototype, insertedProto)) {
                            entry.externalCount += insertedToAttached;
                            entry.count += insertedToAttached;
                            found = true;
                            break;
                        }
                    }
                    if (!found) {
                        StoredEntry newEntry = new StoredEntry(insertedProto, insertedToAttached);
                        newEntry.externalCount = insertedToAttached;
                        newEntry.driveCount = 0;
                        activeEntries.add(newEntry);
                    }
                }
            }

            if (source.isEmpty()) {
                rebuildMetadata();
                saveAllDrives();
                broadcastFullSync();
                this.broadcastChanges();
                return true;
            }

            // 2. Deposit remainder into installed disk drive
            if (hasInstalledItemDrive()) {
                for (StoredEntry entry : activeEntries) {
                    if (!entry.isFluid && ItemStack.isSameItemSameComponents(entry.itemPrototype, source)) {
                        if (entry.driveCount > 0) {
                            int toAdd = source.getCount();
                            entry.driveCount += toAdd;
                            entry.count += toAdd;
                            source.shrink(toAdd);
                            rebuildMetadata();
                            saveAllDrives();
                            broadcastFullSync();
                            this.broadcastChanges();
                            return true;
                        } else {
                            // Prototype exists in external storage, needs prototype slot on drive
                            int maxDrivePrototypes = 0;
                            for (TerminalBlockEntity.AvailableDrive d : itemDrives) {
                                if (d.drive().getItem() instanceof ItemDiskDriveItem driveItem) {
                                    maxDrivePrototypes += driveItem.getMaxStorageSlots();
                                }
                            }
                            long usedDrivePrototypes = 0;
                            for (StoredEntry e : activeEntries) {
                                if (!e.isFluid && e.driveCount > 0) {
                                    usedDrivePrototypes++;
                                }
                            }
                            if (usedDrivePrototypes < maxDrivePrototypes) {
                                int toAdd = source.getCount();
                                entry.driveCount += toAdd;
                                entry.count += toAdd;
                                source.shrink(toAdd);
                                rebuildMetadata();
                                saveAllDrives();
                                broadcastFullSync();
                                this.broadcastChanges();
                                return true;
                            }
                            return false;
                        }
                    }
                }

                int maxDrivePrototypes = 0;
                for (TerminalBlockEntity.AvailableDrive d : itemDrives) {
                    if (d.drive().getItem() instanceof ItemDiskDriveItem driveItem) {
                        maxDrivePrototypes += driveItem.getMaxStorageSlots();
                    }
                }
                long usedDrivePrototypes = 0;
                for (StoredEntry entry : activeEntries) {
                    if (!entry.isFluid && entry.driveCount > 0) {
                        usedDrivePrototypes++;
                    }
                }

                if (usedDrivePrototypes < maxDrivePrototypes) {
                    int toAdd = source.getCount();
                    StoredEntry newEntry = new StoredEntry(source.copyWithCount(1), toAdd);
                    newEntry.driveCount = toAdd;
                    newEntry.externalCount = 0;
                    activeEntries.add(newEntry);
                    source.shrink(toAdd);
                    rebuildMetadata();
                    saveAllDrives();
                    broadcastFullSync();
                    this.broadcastChanges();
                    return true;
                }
            }

            if (source.getCount() < originalCount) {
                rebuildMetadata();
                saveAllDrives();
                broadcastFullSync();
                this.broadcastChanges();
                return true;
            }

            return false;
        }
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        this.menuOpen = false;
        TerminalSyncTask.unregister(this);

        if (this.blockEntity != null) {
            this.blockEntity.unregisterOpenMenu(this);
        }
        if (this.remoteBlockEntity != null) {
            this.remoteBlockEntity.unregisterOpenMenu(this);
        }

        this.activeRightFarmType = null;
        this.workstationPanelOpen = false;

        if (isServer) {
            // Flush any pending autocraft buffer items safely back to storage
            if (activeAutocraftJob != null && !activeAutocraftJob.jobBuffer.isEmpty()) {
                synchronized (syncLock) {
                    for (Map.Entry<Item, Integer> leftover : activeAutocraftJob.jobBuffer.entrySet()) {
                        if (leftover.getValue() > 0) {
                            ItemStack leftoverStack = new ItemStack(leftover.getKey(), leftover.getValue());
                            if (!depositItemFromExternal(leftoverStack)) {
                                if (!p.getInventory().add(leftoverStack)) {
                                    p.drop(leftoverStack, false);
                                }
                            }
                        }
                    }
                    activeAutocraftJob.jobBuffer.clear();
                }
            }
            saveAllDrives();
            saveTerminalData();
            // Crafting grid and workstation slots maintain persistent memory in terminal
        }
    }

    public LeftPanel getActiveLeftPanel() {
        return activeLeftPanel;
    }

    public void setActiveLeftPanel(LeftPanel panel) {
        if (panel == LeftPanel.UPGRADES && !hasModularCard()) {
            panel = LeftPanel.NONE;
        }
        if (panel == LeftPanel.TRADING_HALL && !hasTradingHallChip()) {
            panel = LeftPanel.NONE;
        }
        if (panel == LeftPanel.FARM && !hasFarmChip()) {
            panel = LeftPanel.NONE;
        }
        if (panel == LeftPanel.RANCHING && !hasModularRanchingCard()) {
            panel = LeftPanel.NONE;
        }
        this.activeLeftPanel = (panel != null) ? panel : LeftPanel.NONE;
        updateSlotPositions();
        if (isServer) {
            if (this.blockEntity != null) {
                this.blockEntity.setActiveLeftPanel(this.activeLeftPanel);
            }
            saveTerminalData();
            broadcastFullSync();
            broadcastChanges();
        }
    }

    public void toggleLeftPanel(LeftPanel panel) {
        if (panel == LeftPanel.UPGRADES && !hasModularCard()) {
            panel = LeftPanel.NONE;
        }
        if (panel == LeftPanel.TRADING_HALL && !hasTradingHallChip()) {
            panel = LeftPanel.NONE;
        }
        if (panel == LeftPanel.FARM && !hasFarmChip()) {
            panel = LeftPanel.NONE;
        }
        if (panel == LeftPanel.RANCHING && !hasModularRanchingCard()) {
            panel = LeftPanel.NONE;
        }
        if (this.activeLeftPanel == panel) {
            this.activeLeftPanel = LeftPanel.NONE;
        } else {
            this.activeLeftPanel = panel;
        }
        updateSlotPositions();
        if (isServer) {
            if (this.blockEntity != null) {
                this.blockEntity.setActiveLeftPanel(this.activeLeftPanel);
            }
            saveTerminalData();
            broadcastFullSync();
            broadcastChanges();
        }
    }

    public boolean hasModularCard() {
        return !modularCardContainer.getItem(0).isEmpty();
    }

    public SimpleContainer getModularCardContainer() {
        return modularCardContainer;
    }

    public void onModularCardSlotChanged() {
        if (!hasModularCard() && activeLeftPanel == LeftPanel.UPGRADES) {
            activeLeftPanel = LeftPanel.NONE;
            updateSlotPositions();
        }
        if (isServer) {
            saveTerminalData();
            broadcastFullSync();
            broadcastChanges();
        }
    }

    public void extractModularCard() {
        if (!isServer) return;
        ItemStack card = modularCardContainer.getItem(0);
        if (!card.isEmpty()) {
            ItemStack toExtract = card.copy();
            modularCardContainer.setItem(0, ItemStack.EMPTY);
            if (!player.getInventory().add(toExtract)) {
                player.drop(toExtract, false);
            }
            // Also eject any installed upgrade cards so they are returned to player safely
            for (int i = 0; i < UPGRADE_SLOTS_COUNT; i++) {
                ItemStack upg = upgradeContainer.getItem(i);
                if (!upg.isEmpty()) {
                    ItemStack upgCopy = upg.copy();
                    upgradeContainer.setItem(i, ItemStack.EMPTY);
                    if (!player.getInventory().add(upgCopy)) {
                        player.drop(upgCopy, false);
                    }
                }
            }
            player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0F, 1.0F);
            if (activeLeftPanel == LeftPanel.UPGRADES) {
                setActiveLeftPanel(LeftPanel.NONE);
            }
            onUpgradeSlotChanged();
            saveTerminalData();
            broadcastFullSync();
            broadcastChanges();
        }
    }

    public void extractTradingHallCard() {
        if (!isServer) return;
        ItemStack card = tradingHallContainer.getItem(0);
        if (!card.isEmpty()) {
            ItemStack toExtract = card.copy();
            tradingHallContainer.setItem(0, ItemStack.EMPTY);
            if (!player.getInventory().add(toExtract)) {
                player.drop(toExtract, false);
            }
            player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0F, 1.0F);
            if (activeLeftPanel == LeftPanel.TRADING_HALL) {
                setActiveLeftPanel(LeftPanel.NONE);
            }
            saveTerminalData();
            broadcastFullSync();
            broadcastChanges();
        }
    }

    public boolean hasTradingHallChip() {
        return !tradingHallContainer.getItem(0).isEmpty() && tradingHallContainer.getItem(0).getItem() instanceof TradingHallCardItem;
    }

    public void extractFarmChip() {
        if (!isServer) return;
        ItemStack chip = farmChipContainer.getItem(0);
        if (!chip.isEmpty()) {
            boolean wasHarvestCard = hasModularHarvestCard();
            ItemStack toExtract = chip.copy();
            farmChipContainer.setItem(0, ItemStack.EMPTY);
            if (!player.getInventory().add(toExtract)) {
                player.drop(toExtract, false);
            }
            if (wasHarvestCard) {
                for (int i = 0; i < com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT; i++) {
                    ItemStack agChip = agricultureContainer.getItem(i);
                    if (!agChip.isEmpty()) {
                        ItemStack agCopy = agChip.copy();
                        agricultureContainer.setItem(i, ItemStack.EMPTY);
                        if (!player.getInventory().add(agCopy)) {
                            player.drop(agCopy, false);
                        }
                    }
                }
            }
            player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0F, 1.0F);
            if (activeLeftPanel == LeftPanel.FARM) {
                setActiveLeftPanel(LeftPanel.NONE);
            }
            onFarmChipChanged();
            saveTerminalData();
            broadcastFullSync();
            broadcastChanges();
        }
    }

    public void extractRanchingCard() {
        if (!isServer) return;
        ItemStack card = ranchCardContainer.getItem(0);
        if (!card.isEmpty()) {
            ItemStack toExtract = card.copy();
            ranchCardContainer.setItem(0, ItemStack.EMPTY);
            if (!player.getInventory().add(toExtract)) {
                player.drop(toExtract, false);
            }
            for (int i = 0; i < TerminalBlockEntity.RANCH_SOCKETS_COUNT; i++) {
                ItemStack cap = ranchCapsuleContainer.getItem(i);
                if (!cap.isEmpty()) {
                    ItemStack capCopy = cap.copy();
                    ranchCapsuleContainer.setItem(i, ItemStack.EMPTY);
                    setBeeHoneyLevel(i, 0);
                    setBeeTickProgress(i, 0);
                    if (!player.getInventory().add(capCopy)) {
                        player.drop(capCopy, false);
                    }
                }
            }
            player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0F, 1.0F);
            if (activeLeftPanel == LeftPanel.RANCHING) {
                setActiveLeftPanel(LeftPanel.NONE);
            }
            onRanchCardChanged();
            saveTerminalData();
            broadcastFullSync();
            broadcastChanges();
        }
    }

    public boolean hasModularRanchingCard() {
        ItemStack card = ranchCardContainer.getItem(0);
        return !card.isEmpty() && card.is(com.cosmicchew.terminalmod.init.ModItems.MODULAR_RANCHING_CARD.get());
    }

    public SimpleContainer getRanchCardContainer() {
        return ranchCardContainer;
    }

    public SimpleContainer getRanchCapsuleContainer() {
        return ranchCapsuleContainer;
    }

    public int getRanchProgress() {
        if (this.blockEntity != null) {
            return this.blockEntity.getRanchProgress();
        }
        return this.ranchProgress;
    }

    public int getBeeHoneyLevel(int bay) {
        if (this.blockEntity != null) {
            return this.blockEntity.getBeeHoneyLevel(bay);
        }
        if (bay >= 0 && bay < TerminalBlockEntity.RANCH_SOCKETS_COUNT) return beeHoneyLevels[bay];
        return 0;
    }

    public void setBeeHoneyLevel(int bay, int level) {
        if (this.blockEntity != null) {
            this.blockEntity.setBeeHoneyLevel(bay, level);
        } else if (bay >= 0 && bay < TerminalBlockEntity.RANCH_SOCKETS_COUNT) {
            beeHoneyLevels[bay] = Math.clamp(level, 0, 5);
        }
    }

    public int getBeeTickProgress(int bay) {
        if (this.blockEntity != null) {
            return this.blockEntity.getBeeTickProgress(bay);
        }
        if (bay >= 0 && bay < TerminalBlockEntity.RANCH_SOCKETS_COUNT) return beeTickProgress[bay];
        return 0;
    }

    public void setBeeTickProgress(int bay, int progress) {
        if (this.blockEntity != null) {
            this.blockEntity.setBeeTickProgress(bay, progress);
        } else if (bay >= 0 && bay < TerminalBlockEntity.RANCH_SOCKETS_COUNT) {
            beeTickProgress[bay] = Math.max(0, progress);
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
    public ItemStack getMobCanister() {
        return mobCanisterContainer.getItem(0);
    }
    public int getMobGrinderProgress() {
        return (blockEntity != null) ? blockEntity.getMobGrinderProgress() : mobGrinderProgress;
    }
    public void setMobGrinderProgress(int progress) {
        this.mobGrinderProgress = progress;
        if (blockEntity != null) blockEntity.setMobGrinderProgress(progress);
    }
    public void onMobGrindModuleChanged() {
        if (!hasMobGrindModule() && activeLeftPanel == LeftPanel.MOB_GRINDER) {
            setActiveLeftPanel(LeftPanel.NONE);
        }
        updateSlotPositions();
        if (isServer) {
            saveTerminalData();
            broadcastFullSync();
            broadcastChanges();
        }
    }
    public void extractMobGrindModule() {
        if (!isServer) return;
        ItemStack mod = mobGrindModuleContainer.getItem(0);
        if (!mod.isEmpty()) {
            ItemStack toExtract = mod.copy();
            mobGrindModuleContainer.setItem(0, ItemStack.EMPTY);
            if (!player.getInventory().add(toExtract)) {
                player.drop(toExtract, false);
            }
            ItemStack can = mobCanisterContainer.getItem(0);
            if (!can.isEmpty()) {
                ItemStack canCopy = can.copy();
                mobCanisterContainer.setItem(0, ItemStack.EMPTY);
                if (!player.getInventory().add(canCopy)) {
                    player.drop(canCopy, false);
                }
            }
            this.mobGrinderProgress = 0;
            if (blockEntity != null) blockEntity.setMobGrinderProgress(0);
            player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0F, 1.0F);
            if (activeLeftPanel == LeftPanel.MOB_GRINDER) {
                setActiveLeftPanel(LeftPanel.NONE);
            }
            onMobGrindModuleChanged();
            saveTerminalData();
            broadcastFullSync();
            broadcastChanges();
        }
    }
    public void extractMobCanister() {
        if (!isServer) return;
        ItemStack can = mobCanisterContainer.getItem(0);
        if (!can.isEmpty()) {
            ItemStack canCopy = can.copy();
            mobCanisterContainer.setItem(0, ItemStack.EMPTY);
            this.mobGrinderProgress = 0;
            if (blockEntity != null) blockEntity.setMobGrinderProgress(0);
            if (!player.getInventory().add(canCopy)) {
                player.drop(canCopy, false);
            }
            player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0F, 1.0F);
            saveTerminalData();
            broadcastFullSync();
            broadcastChanges();
        }
    }

    public void onRanchCardChanged() {
        if (!hasModularRanchingCard()) {
            if (isServer) {
                for (int i = 0; i < TerminalBlockEntity.RANCH_SOCKETS_COUNT; i++) {
                    ItemStack cap = ranchCapsuleContainer.getItem(i);
                    if (!cap.isEmpty()) {
                        ItemStack capCopy = cap.copy();
                        ranchCapsuleContainer.setItem(i, ItemStack.EMPTY);
                        if (!player.getInventory().add(capCopy)) {
                            player.drop(capCopy, false);
                        }
                    }
                }
            }
            if (activeLeftPanel == LeftPanel.RANCHING) {
                activeLeftPanel = LeftPanel.NONE;
            }
            updateSlotPositions();
        }
        if (isServer) {
            saveTerminalData();
            broadcastFullSync();
            broadcastChanges();
        }
    }

    public void onRanchCapsuleChanged() {
        if (isServer) {
            saveTerminalData();
            broadcastFullSync();
            broadcastChanges();
        }
    }

    public boolean hasModularHarvestCard() {
        ItemStack chip = farmChipContainer.getItem(0);
        return !chip.isEmpty() && chip.is(com.cosmicchew.terminalmod.init.ModItems.MODULAR_HARVEST_CARD.get());
    }

    public boolean hasFarmChip() {
        return hasModularHarvestCard();
    }

    public FarmType getActiveRightFarmType() {
        return this.activeRightFarmType;
    }

    public void setActiveRightFarmType(FarmType type) {
        this.activeRightFarmType = type;
        updateSlotPositions();
    }

    public void selectRightFarmType(FarmType ft) {
        openRightFarmStation(ft);
    }

    public void openRightFarmStation(FarmType ft) {
        if (ft != null) {
            // Auto-insert ModularHarvestCardItem from player inventory if not yet socketed
            if (!hasModularHarvestCard() && farmChipContainer.getItem(0).isEmpty()) {
                var inv = player.getInventory();
                for (int i = 0; i < inv.getContainerSize(); i++) {
                    ItemStack invStack = inv.getItem(i);
                    if (!invStack.isEmpty() && invStack.is(com.cosmicchew.terminalmod.init.ModItems.MODULAR_HARVEST_CARD.get())) {
                        ItemStack inserted = invStack.split(1);
                        farmChipContainer.setItem(0, inserted);
                        onFarmChipChanged();
                        break;
                    }
                }
            }

            // Auto-socket farm chip into first open agriculture socket if needed and card is present
            if (!hasActiveFarmType(ft) && hasModularHarvestCard()) {
                int emptySlot = -1;
                for (int i = 0; i < com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT; i++) {
                    if (agricultureContainer.getItem(i).isEmpty()) {
                        emptySlot = i;
                        break;
                    }
                }
                if (emptySlot != -1) {
                    var inv = player.getInventory();
                    for (int i = 0; i < inv.getContainerSize(); i++) {
                        ItemStack invStack = inv.getItem(i);
                        if (!invStack.isEmpty() && invStack.getItem() instanceof FarmChipItem fci && fci.getFarmType() == ft) {
                            ItemStack inserted = invStack.split(1);
                            agricultureContainer.setItem(emptySlot, inserted);
                            onAgricultureSlotChanged();
                            if (isServer) {
                                saveTerminalData();
                                broadcastFullSync();
                                broadcastChanges();
                            }
                            break;
                        }
                    }
                }
            }
            this.activeRightFarmType = ft;
            this.activeModule = ModuleType.NONE;
            this.workstationPanelOpen = true;
        } else {
            this.activeRightFarmType = null;
        }
        updateSlotPositions();
        if (isServer) {
            sendAllDataToRemote();
            broadcastChanges();
            broadcastFullSync();
        }
    }

    public FarmType getActiveFarmType() {
        if (this.activeRightFarmType != null) {
            return this.activeRightFarmType;
        }
        if (hasModularHarvestCard()) {
            for (int i = 0; i < com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT; i++) {
                ItemStack stack = agricultureContainer.getItem(i);
                if (!stack.isEmpty() && stack.getItem() instanceof FarmChipItem fc) {
                    return fc.getFarmType();
                }
            }
        }
        return null;
    }

    public java.util.Set<FarmType> getActiveFarmTypes() {
        java.util.Set<FarmType> set = new java.util.HashSet<>();
        if (hasModularHarvestCard()) {
            for (int i = 0; i < com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT; i++) {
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

    public SimpleContainer getAgricultureContainer() {
        return agricultureContainer;
    }

    public void onAgricultureSlotChanged() {
        if (this.isLoading) return;
        if (isServer) {
            if (this.blockEntity != null) {
                this.blockEntity.setChanged();
            }
            saveTerminalData();
            broadcastFullSync();
            broadcastChanges();
        }
    }

    public SimpleContainer getFarmGridContainer(FarmType ft) {
        if (ft == null) ft = getActiveFarmType();
        if (ft == null) ft = FarmType.WHEAT;
        if (this.blockEntity != null) {
            return this.blockEntity.getFarmGridContainer(ft);
        }
        return clientFarmGridContainers.get(ft);
    }

    public int[] getFarmGrowthStages(FarmType ft) {
        if (ft == null) ft = getActiveFarmType();
        if (ft == null) ft = FarmType.WHEAT;
        if (isServer && this.blockEntity != null) {
            return this.blockEntity.getFarmGrowthStages(ft);
        }
        return clientFarmGrowthStagesMap.get(ft);
    }

    public int getFarmGrowthStage(FarmType ft, int slot) {
        if (slot < 0 || slot >= TerminalBlockEntity.FARM_GRID_SIZE) return 0;
        return getFarmGrowthStages(ft)[slot];
    }

    public int getFarmGrowthStage(int slot) {
        FarmType ft = (activeRightFarmType != null) ? activeRightFarmType : getActiveFarmType();
        return getFarmGrowthStage(ft, slot);
    }

    public int[] getFarmGrowthStages() {
        FarmType ft = (activeRightFarmType != null) ? activeRightFarmType : getActiveFarmType();
        return getFarmGrowthStages(ft);
    }

    public boolean isFarmHydrated(FarmType ft) {
        ItemStack water = getFarmGridContainer(ft).getItem(TerminalBlockEntity.WATER_SLOT_INDEX);
        return !water.isEmpty() && water.is(Items.WATER_BUCKET);
    }

    public boolean isFarmHydrated() {
        FarmType ft = (activeRightFarmType != null) ? activeRightFarmType : getActiveFarmType();
        return isFarmHydrated(ft);
    }

    public SimpleContainer getFarmChipContainer() {
        return farmChipContainer;
    }

    public SimpleContainer getFarmBoneMealContainer() {
        return farmBoneMealContainer;
    }

    public SimpleContainer getFarmGridContainer() {
        return farmGridContainer;
    }

    public void onFarmChipChanged() {
        if (!hasModularHarvestCard()) {
            if (isServer) {
                for (int i = 0; i < com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT; i++) {
                    ItemStack agChip = agricultureContainer.getItem(i);
                    if (!agChip.isEmpty()) {
                        ItemStack agCopy = agChip.copy();
                        agricultureContainer.setItem(i, ItemStack.EMPTY);
                        if (!player.getInventory().add(agCopy)) {
                            player.drop(agCopy, false);
                        }
                    }
                }
            }
            if (activeLeftPanel == LeftPanel.FARM) {
                activeLeftPanel = LeftPanel.NONE;
            }
            if (activeRightFarmType != null) {
                activeRightFarmType = null;
            }
            updateSlotPositions();
        }
        if (isServer) {
            saveTerminalData();
            broadcastFullSync();
            broadcastChanges();
        }
    }

    public SimpleContainer getTradingHallContainer() {
        return tradingHallContainer;
    }

    public SimpleContainer getVillagerPodContainer() {
        return villagerPodContainer;
    }

    public String getSyncedVillagerProfession() {
        return syncedVillagerProfession;
    }

    public int getSyncedVillagerLevel() {
        return syncedVillagerLevel;
    }

    public int getSyncedVillagerXp() {
        return syncedVillagerXp;
    }

    public int getSyncedVillagerMaxXp() {
        return syncedVillagerMaxXp;
    }

    public boolean isSyncedVillagerStationLinked() {
        return syncedVillagerStationLinked;
    }

    public List<SyncedTradeOffer> getSyncedTradeOffers() {
        return syncedTradeOffers;
    }

    private void onTradingHallSlotChanged() {
        if (!hasTradingHallChip() && activeLeftPanel == LeftPanel.TRADING_HALL) {
            activeLeftPanel = LeftPanel.NONE;
            updateSlotPositions();
        }
        if (isServer) {
            saveTerminalData();
            broadcastFullSync();
            broadcastChanges();
        }
    }

    private void onVillagerPodChanged() {
        if (isServer) {
            refreshActiveVillager();
            saveTerminalData();
            broadcastFullSync();
            broadcastChanges();
        }
    }

    public int getActiveTradingStallIndex() {
        return activeTradingStallIndex;
    }

    public void setActiveTradingStallIndex(int stallIndex) {
        if (this.activeTradingStallIndex != stallIndex) {
            if (isServer) {
                saveActiveVillagerToCapsule();
            }
            this.activeTradingStallIndex = (stallIndex >= -1 && stallIndex < STALL_COUNT) ? stallIndex : -1;
            updateSlotPositions();
            if (isServer) {
                refreshActiveVillager();
                saveTerminalData();
                broadcastFullSync();
                broadcastChanges();
            }
        }
    }

    private void refreshActiveVillager() {
        if (!isServer || !(player.level() instanceof ServerLevel sl)) return;

        if (activeTradingStallIndex < 0 || activeTradingStallIndex >= STALL_COUNT) {
            activeVillagerEntity = null;
            return;
        }

        int capSlot = activeTradingStallIndex * 2;
        int wsSlot = capSlot + 1;

        if (activeTradingStallIndex == 13) {
            // Piglin Barter Stall
            activeVillagerEntity = null;
            ItemStack capStack = villagerPodContainer.getItem(capSlot);
            ItemStack wsStack = villagerPodContainer.getItem(wsSlot);
            if (!isCapsuleAllowedInStall(capStack, 13)) {
                syncedVillagerProfession = "";
                syncedVillagerStationLinked = false;
                syncedTradeOffers.clear();
                return;
            }
            syncedVillagerProfession = "Piglin Barterer";
            syncedVillagerLevel = 1;
            syncedVillagerXp = 0;
            syncedVillagerMaxXp = 0;
            syncedVillagerStationLinked = isWorkstationAllowedInStall(wsStack, 13);
            syncedTradeOffers.clear();
            return;
        }

        ItemStack villagerStack = villagerPodContainer.getItem(capSlot);
        if (villagerStack.isEmpty() || !isCapsuleAllowedInStall(villagerStack, activeTradingStallIndex)) {
            activeVillagerEntity = null;
            syncedVillagerProfession = "";
            syncedVillagerStationLinked = false;
            syncedTradeOffers.clear();
            return;
        }

        if (activeVillagerEntity == null) {
            activeVillagerEntity = EntityType.VILLAGER.create(sl, EntitySpawnReason.TRIGGERED);
        }
        if (activeVillagerEntity == null) return;

        CompoundTag vTag = VillagerCapsuleItem.getVillagerTag(villagerStack);
        if (!vTag.isEmpty()) {
            ValueInput in = TagValueInput.create(ProblemReporter.DISCARDING, sl.registryAccess(), vTag);
            activeVillagerEntity.load(in);
        }

        // Check workstation
        ItemStack wsStack = villagerPodContainer.getItem(wsSlot);
        if (!wsStack.isEmpty() && isWorkstationAllowedInStall(wsStack, activeTradingStallIndex)) {
            ResourceKey<VillagerProfession> targetProf = WORKSTATION_PROFESSIONS.get(wsStack.getItem());
            if (targetProf != null) {
                VillagerData curData = activeVillagerEntity.getVillagerData();
                boolean isNone = curData.profession().is(VillagerProfession.NONE);
                if (isNone || (curData.level() == 1 && activeVillagerEntity.getVillagerXp() == 0 && activeVillagerEntity.getOffers().isEmpty())) {
                    Optional<Holder.Reference<VillagerProfession>> profHolder = sl.registryAccess().lookupOrThrow(Registries.VILLAGER_PROFESSION).get(targetProf);
                    if (profHolder.isPresent()) {
                        activeVillagerEntity.setVillagerData(curData.withProfession(profHolder.get()));
                        try {
                            java.lang.reflect.Method m = Villager.class.getDeclaredMethod("updateTrades", ServerLevel.class);
                            m.setAccessible(true);
                            m.invoke(activeVillagerEntity, sl);
                        } catch (Throwable t) {
                            com.cosmicchew.terminalmod.TerminalMod.LOGGER.error("Failed to update trades", t);
                        }
                    }
                } else if (curData.profession().is(targetProf)) {
                    // Matching workstation present! If out of stock, restock!
                    boolean needsRestock = false;
                    for (MerchantOffer o : activeVillagerEntity.getOffers()) {
                        if (o.isOutOfStock()) {
                            needsRestock = true;
                            break;
                        }
                    }
                    if (needsRestock) {
                        activeVillagerEntity.restock();
                    }
                }
            }
        }
        saveActiveVillagerToCapsule();
    }

    private void saveActiveVillagerToCapsule() {
        if (!isServer || activeVillagerEntity == null || !(player.level() instanceof ServerLevel sl)) return;
        if (activeTradingStallIndex < 0 || activeTradingStallIndex >= STALL_COUNT || activeTradingStallIndex == 13) return;

        int capSlot = activeTradingStallIndex * 2;
        ItemStack vStack = villagerPodContainer.getItem(capSlot);
        if (vStack.isEmpty() || !(vStack.getItem() instanceof VillagerCapsuleItem)) return;

        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, sl.registryAccess());
        activeVillagerEntity.saveWithoutId(out);
        CompoundTag tag = out.buildResult();

        VillagerData vd = activeVillagerEntity.getVillagerData();
        String prof = vd.profession().unwrapKey().map(k -> k.identifier().getPath()).orElse("unemployed");
        VillagerCapsuleItem.setVillagerTag(vStack, tag, prof, vd.level(), activeVillagerEntity.getVillagerXp());
    }

    public static boolean matchesTradeCost(ItemStack stack, ItemStack target) {
        if (stack.isEmpty() || target.isEmpty()) return false;
        if (target.is(Items.GOLD_INGOT) && stack.is(Items.GOLD_INGOT)) return true;
        return ItemStack.isSameItemSameComponents(stack, target);
    }

    public long countStoredItems(ItemStack target) {
        if (target.isEmpty()) return 0;
        long total = 0;
        synchronized (syncLock) {
            for (StoredEntry entry : activeEntries) {
                if (!entry.isFluid && entry.count > 0 && matchesTradeCost(entry.itemPrototype, target)) {
                    total += entry.count;
                }
            }
        }
        return total;
    }

    public int countPlayerInvItems(ItemStack target) {
        if (target.isEmpty()) return 0;
        int count = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && matchesTradeCost(stack, target)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    public long extractItemFromStorage(ItemStack target, long amountToExtract) {
        if (!isServer || target.isEmpty() || amountToExtract <= 0) return 0;
        long totalExtracted = 0;
        synchronized (syncLock) {
            for (int i = activeEntries.size() - 1; i >= 0 && totalExtracted < amountToExtract; i--) {
                StoredEntry entry = activeEntries.get(i);
                if (!entry.isFluid && entry.count > 0 && matchesTradeCost(entry.itemPrototype, target)) {
                    int toTake = (int) Math.min(amountToExtract - totalExtracted, entry.count);
                    ItemStack pulled = extractItemFromUnifiedStorage(entry, toTake);
                    totalExtracted += pulled.getCount();
                }
            }
            if (totalExtracted > 0) {
                rebuildMetadata();
                saveAllDrives();
                broadcastFullSync();
            }
        }
        return totalExtracted;
    }

    public void executeTrade(int offerIndex) {
        if (!isServer || activeVillagerEntity == null || !(player.level() instanceof ServerLevel sl)) return;
        MerchantOffers offers = activeVillagerEntity.getOffers();
        if (offerIndex < 0 || offerIndex >= offers.size()) return;

        MerchantOffer offer = offers.get(offerIndex);
        if (offer.isOutOfStock()) return;

        ItemStack costA = offer.getCostA();
        ItemStack costB = offer.getCostB();

        int countA = costA.getCount();
        long availAStorage = countStoredItems(costA);
        int availAInv = countPlayerInvItems(costA);
        if (availAStorage + availAInv < countA) {
            return;
        }

        int countB = costB.isEmpty() ? 0 : costB.getCount();
        if (countB > 0) {
            long availBStorage = countStoredItems(costB);
            int availBInv = countPlayerInvItems(costB);
            if (availBStorage + availBInv < countB) {
                return;
            }
        }

        consumeTradeCost(costA, countA);
        if (countB > 0) {
            consumeTradeCost(costB, countB);
        }

        ItemStack result = offer.assemble();
        boolean deposited = depositItemToStorage(result);
        if (!deposited) {
            if (!player.getInventory().add(result)) {
                player.drop(result, false);
            }
        }

        offer.increaseUses();
        int xpReward = offer.getXp();
        activeVillagerEntity.setVillagerXp(activeVillagerEntity.getVillagerXp() + xpReward);

        VillagerData vd = activeVillagerEntity.getVillagerData();
        int curLvl = vd.level();
        if (curLvl < 5 && activeVillagerEntity.getVillagerXp() >= VillagerData.getMaxXpPerLevel(curLvl)) {
            activeVillagerEntity.setVillagerData(vd.withLevel(curLvl + 1));
            try {
                java.lang.reflect.Method m = Villager.class.getDeclaredMethod("updateTrades", ServerLevel.class);
                m.setAccessible(true);
                m.invoke(activeVillagerEntity, sl);
            } catch (Throwable ignored) {}
            sl.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.75F, 1.2F);
        }

        sl.playSound(null, player.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F, 1.0F);

        saveActiveVillagerToCapsule();
        saveTerminalData();
        broadcastFullSync();
        broadcastChanges();
    }

    private void consumeTradeCost(ItemStack target, int requiredCount) {
        int needed = requiredCount;
        long fromStorage = extractItemFromStorage(target, needed);
        needed -= fromStorage;
        if (needed > 0) {
            for (int i = 0; i < player.getInventory().getContainerSize() && needed > 0; i++) {
                ItemStack s = player.getInventory().getItem(i);
                if (!s.isEmpty() && matchesTradeCost(s, target)) {
                    int take = Math.min(needed, s.getCount());
                    s.shrink(take);
                    needed -= take;
                    if (s.isEmpty()) {
                        player.getInventory().setItem(i, ItemStack.EMPTY);
                    }
                }
            }
        }
    }

    public void extractVillager() {
        if (!isServer) return;
        if (activeTradingStallIndex < 0 || activeTradingStallIndex >= STALL_COUNT) return;

        int capSlot = activeTradingStallIndex * 2;
        ItemStack vStack = villagerPodContainer.getItem(capSlot);
        if (!vStack.isEmpty()) {
            saveActiveVillagerToCapsule();
            ItemStack toExtract = villagerPodContainer.getItem(capSlot).copy();
            villagerPodContainer.setItem(capSlot, ItemStack.EMPTY);
            activeVillagerEntity = null;
            if (!player.getInventory().add(toExtract)) {
                player.drop(toExtract, false);
            }
            player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1.0F, 1.0F);
            saveTerminalData();
            broadcastFullSync();
            broadcastChanges();
        }
    }

    public void executePiglinBarter(int count) {
        if (!isServer || !(player.level() instanceof ServerLevel sl)) return;
        if (activeLeftPanel != LeftPanel.TRADING_HALL || activeTradingStallIndex != 13) return;

        int capSlot = 13 * 2;
        int wsSlot = capSlot + 1;
        ItemStack capStack = villagerPodContainer.getItem(capSlot);
        if (capStack.isEmpty()) return;

        ItemStack wsStack = villagerPodContainer.getItem(wsSlot);
        boolean hasAnchor = !wsStack.isEmpty() && (wsStack.is(Items.GOLD_BLOCK) || wsStack.is(Items.RAW_GOLD_BLOCK) || wsStack.is(Items.GILDED_BLACKSTONE) || wsStack.is(Items.CRYING_OBSIDIAN) || wsStack.is(Items.GOLD_INGOT));
        if (!hasAnchor) return;

        ItemStack gold = new ItemStack(Items.GOLD_INGOT);
        long availableStorage = countStoredItems(gold);
        int availableInv = countPlayerInvItems(gold);
        long totalGold = availableStorage + availableInv;
        if (totalGold <= 0) return;

        int requested = Math.max(1, Math.min(count, 64));
        int toTrade = (int) Math.min(requested, totalGold);
        if (toTrade <= 0) return;

        LootTable lootTable = sl.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.PIGLIN_BARTERING);

        for (int i = 0; i < toTrade; i++) {
            consumeTradeCost(gold, 1);

            List<ItemStack> drops = lootTable.getRandomItems(new LootParams.Builder(sl).create(LootContextParamSets.EMPTY));
            for (ItemStack drop : drops) {
                if (drop.isEmpty()) continue;
                ItemStack toDeposit = drop.copy();
                depositItemToStorage(toDeposit);
                if (!toDeposit.isEmpty()) {
                    if (!player.getInventory().add(toDeposit)) {
                        player.drop(toDeposit, false);
                    }
                }
            }
        }

        sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PIGLIN_ADMIRING_ITEM, SoundSource.PLAYERS, 1.0F, 1.0F);
        sl.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.3F, 1.2F);
        saveTerminalData();
        broadcastFullSync();
        this.broadcastChanges();
    }

    public boolean canAffordTrade(SyncedTradeOffer offer) {
        if (offer == null || offer.outOfStock()) return false;
        if (!offer.costA().isEmpty()) {
            int needA = offer.costA().getCount();
            long hasA = countStoredItems(offer.costA()) + countPlayerInvItems(offer.costA());
            if (hasA < needA) return false;
        }
        if (!offer.costB().isEmpty()) {
            int needB = offer.costB().getCount();
            long hasB = countStoredItems(offer.costB()) + countPlayerInvItems(offer.costB());
            if (hasB < needB) return false;
        }
        return true;
    }

    @Override
    public boolean stillValid(Player p) {
        if (!this.menuOpen) return false;
        if (this.isServer && getEffectiveAccessRole() == com.cosmicchew.terminalmod.security.AccessRole.NONE) return false;
        if (this.blockEntity != null) {
            return this.blockEntity.stillValid(p);
        }
        return true;
    }
}
