package com.cosmicchew.terminalmod.client;

import java.util.UUID;
import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.client.gui.GuidebookScreen;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.item.FarmType;
import com.cosmicchew.terminalmod.item.UpgradeType;
import com.cosmicchew.terminalmod.item.VillagerCapsuleItem;
import com.cosmicchew.terminalmod.item.AnimalCaptureCapsuleItem;
import com.cosmicchew.terminalmod.item.RanchAnimalType;
import com.cosmicchew.terminalmod.item.AccessCardItem;
import com.cosmicchew.terminalmod.security.AccessRole;
import com.cosmicchew.terminalmod.security.SecurityMode;
import com.cosmicchew.terminalmod.security.AccessEntry;
import com.cosmicchew.terminalmod.menu.LeftPanel;
import com.cosmicchew.terminalmod.menu.ModuleType;
import com.cosmicchew.terminalmod.menu.TerminalHeight;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import com.cosmicchew.terminalmod.network.*;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.EnchantmentNames;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.item.Item;

public class TerminalScreen<T extends TerminalMenu> extends AbstractContainerScreen<T> {
    @org.jetbrains.annotations.Nullable
    private static com.cosmicchew.terminalmod.network.TerminalLinkedRobotsSyncPayload latestRobotsSync = null;
    private int selectedRobotIndex = 0;
    private int robotRefreshTicks = 0;

    @org.jetbrains.annotations.Nullable
    private static com.cosmicchew.terminalmod.network.TerminalSquadSyncPayload latestSquadSync = null;
    private int squadScrollOffset = 0;
    private int squadDrawerMode = 0; // 0 = Roster, 1 = Tactical Log, 2 = Sortie Stats
    private int squadLogFilter = 0;  // 0 = ALL, 1 = COMBAT, 2 = MINING, 3 = SUPPORT, 4 = WARNINGS
    private int squadLogScroll = 0;

    public static void onLinkedRobotsSync(com.cosmicchew.terminalmod.network.TerminalLinkedRobotsSyncPayload payload) {
        latestRobotsSync = payload;
    }

    public static void onSquadSync(com.cosmicchew.terminalmod.network.TerminalSquadSyncPayload payload) {
        latestSquadSync = payload;
        if (payload.showPreview() && !payload.previewSlots().isEmpty()) {
            com.cosmicchew.terminalmod.client.render.SquadFormationPreviewRenderer.showPreview(payload.previewSlots());
        }
    }
    private static final Identifier CONTAINER_TEXTURE =
            Identifier.fromNamespaceAndPath("aioterminalmod", "textures/gui/container/terminal_gui.png");

    private static final Identifier FURNACE_TEXTURE =
            Identifier.withDefaultNamespace("textures/gui/container/furnace.png");
    private static final Identifier BREWING_TEXTURE =
            Identifier.withDefaultNamespace("textures/gui/container/brewing_stand.png");
    private static final Identifier ANVIL_TEXTURE =
            Identifier.withDefaultNamespace("textures/gui/container/anvil.png");
    private static final Identifier STONECUTTER_TEXTURE =
            Identifier.withDefaultNamespace("textures/gui/container/stonecutter.png");
    private static final Identifier ENCHANTING_TEXTURE =
            Identifier.withDefaultNamespace("textures/gui/container/enchanting_table.png");

    private static final Identifier LIT_PROGRESS_SPRITE =
            Identifier.withDefaultNamespace("container/furnace/lit_progress");
    private static final Identifier BURN_PROGRESS_SPRITE =
            Identifier.withDefaultNamespace("container/furnace/burn_progress");
    private static final Identifier BUBBLES_SPRITE =
            Identifier.withDefaultNamespace("container/brewing_stand/bubbles");
    private static final Identifier BREW_PROGRESS_SPRITE =
            Identifier.withDefaultNamespace("container/brewing_stand/brew_progress");
    private static final Identifier FUEL_LENGTH_SPRITE =
            Identifier.withDefaultNamespace("container/brewing_stand/fuel_length");

    private static final Identifier SCROLLER_SPRITE =
            Identifier.withDefaultNamespace("container/creative_inventory/scroller");
    private static final Identifier SCROLLER_DISABLED_SPRITE =
            Identifier.withDefaultNamespace("container/creative_inventory/scroller_disabled");

    private static final Identifier TEXT_FIELD_SPRITE =
            Identifier.withDefaultNamespace("container/anvil/text_field");
    private static final Identifier TEXT_FIELD_DISABLED_SPRITE =
            Identifier.withDefaultNamespace("container/anvil/text_field_disabled");

    private static final Identifier ENCHANTMENT_SLOT_SPRITE =
            Identifier.withDefaultNamespace("container/enchanting_table/enchantment_slot");
    private static final Identifier ENCHANTMENT_SLOT_HIGHLIGHTED_SPRITE =
            Identifier.withDefaultNamespace("container/enchanting_table/enchantment_slot_highlighted");
    private static final Identifier ENCHANTMENT_SLOT_DISABLED_SPRITE =
            Identifier.withDefaultNamespace("container/enchanting_table/enchantment_slot_disabled");

    private static final Identifier LEVEL_1_SPRITE = Identifier.withDefaultNamespace("container/enchanting_table/level_1");
    private static final Identifier LEVEL_2_SPRITE = Identifier.withDefaultNamespace("container/enchanting_table/level_2");
    private static final Identifier LEVEL_3_SPRITE = Identifier.withDefaultNamespace("container/enchanting_table/level_3");
    private static final Identifier LEVEL_1_DISABLED_SPRITE = Identifier.withDefaultNamespace("container/enchanting_table/level_1_disabled");
    private static final Identifier LEVEL_2_DISABLED_SPRITE = Identifier.withDefaultNamespace("container/enchanting_table/level_2_disabled");
    private static final Identifier LEVEL_3_DISABLED_SPRITE = Identifier.withDefaultNamespace("container/enchanting_table/level_3_disabled");

    private static final Identifier STONECUTTER_RECIPE_SPRITE =
            Identifier.withDefaultNamespace("container/stonecutter/recipe");
    private static final Identifier STONECUTTER_RECIPE_HIGHLIGHTED_SPRITE =
            Identifier.withDefaultNamespace("container/stonecutter/recipe_highlighted");
    private static final Identifier STONECUTTER_RECIPE_SELECTED_SPRITE =
            Identifier.withDefaultNamespace("container/stonecutter/recipe_selected");
    private static final Identifier STONECUTTER_SCROLLER_SPRITE =
            Identifier.withDefaultNamespace("container/stonecutter/scroller");
    private static final Identifier STONECUTTER_SCROLLER_DISABLED_SPRITE =
            Identifier.withDefaultNamespace("container/stonecutter/scroller_disabled");

    private static final ItemStack[] MODULE_ICONS = new ItemStack[]{
            new ItemStack(Items.FURNACE),
            new ItemStack(Items.BREWING_STAND),
            new ItemStack(Items.ANVIL),
            new ItemStack(Items.STONECUTTER),
            new ItemStack(Items.ENCHANTING_TABLE),
            new ItemStack(Items.CRAFTER),
            new ItemStack(Items.CARTOGRAPHY_TABLE),
            new ItemStack(Items.GRINDSTONE)
    };
    private static final int[] BUBBLE_LENGTHS = new int[]{29, 24, 20, 16, 11, 6, 0};

    public enum SortMode {
        NAME_ASC("A-Z", "Sort: Name (A-Z)"),
        NAME_DESC("Z-A", "Sort: Name (Z-A)"),
        AMOUNT_DESC("9-1", "Sort: Amount (Highest first)"),
        AMOUNT_ASC("1-9", "Sort: Amount (Lowest first)");

        private final String label;
        private final String tooltip;

        SortMode(String label, String tooltip) {
            this.label = label;
            this.tooltip = tooltip;
        }

        public String getLabel() { return label; }
        public String getTooltip() { return tooltip; }

        public SortMode next() {
            SortMode[] all = values();
            return all[(ordinal() + 1) % all.length];
        }
    }
    public enum PowerDisplayUnit {
        FE("FE", 1.0),
        RF("RF", 1.0),
        J("J", 2.5),
        AE("AE", 0.5);

        private final String label;
        private final double multiplier;

        PowerDisplayUnit(String label, double multiplier) {
            this.label = label;
            this.multiplier = multiplier;
        }

        public String format(long energy) {
            if (energy == Long.MAX_VALUE) return "\u221E " + label;
            double val = energy * multiplier;
            if (val >= 1_000_000_000_000.0) return String.format(java.util.Locale.US, "%.2fT %s", val / 1_000_000_000_000.0, label);
            if (val >= 1_000_000_000.0) return String.format(java.util.Locale.US, "%.2fG %s", val / 1_000_000_000.0, label);
            if (val >= 1_000_000.0) return String.format(java.util.Locale.US, "%.1fM %s", val / 1_000_000.0, label);
            if (val >= 1_000.0) return String.format(java.util.Locale.US, "%.1fk %s", val / 1_000.0, label);
            return String.format(java.util.Locale.US, "%,.0f %s", val, label);
        }

        public String getLabel() { return label; }
        public PowerDisplayUnit next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    private static PowerDisplayUnit powerUnit = PowerDisplayUnit.FE;

    public enum ViewFilter {
        ALL("All Items & Fluids", "*"),
        ITEMS("Items Only", "⛏"),
        FLUIDS("Fluids Only", "💧");

        private final String tooltip;
        private final String icon;

        ViewFilter(String tooltip, String icon) {
            this.tooltip = tooltip;
            this.icon = icon;
        }

        public String getTooltip() { return tooltip; }
        public String getIcon() { return icon; }

        public ViewFilter next() {
            ViewFilter[] all = values();
            return all[(ordinal() + 1) % all.length];
        }
    }

    public enum JeiSyncMode {
        OFF("OFF", 0xFF7F8C8D),
        ONE_WAY("1-W", 0xFF00E5FF),
        BI_DIRECTIONAL("2-W", 0xFF2ECC71);

        private final String label;
        private final int color;

        JeiSyncMode(String label, int color) {
            this.label = label;
            this.color = color;
        }

        public String getLabel() { return label; }
        public int getColor() { return color; }

        public JeiSyncMode next() {
            JeiSyncMode[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }
    }

    private static JeiSyncMode jeiSyncMode = JeiSyncMode.OFF;

    private EditBox searchBox;
    private EditBox anvilNameBox;
    private SortMode currentSort = SortMode.AMOUNT_DESC;
    private ViewFilter currentFilter = ViewFilter.ALL;
    private final List<TerminalMenu.StoredEntry> filteredEntries = new ArrayList<>();
    private int lastRevision = -1;

    private float scrollOffs = 0.0F;
    private boolean scrolling = false;

    // Stonecutter state
    private float stonecutterScrollOffs = 0.0F;
    private boolean stonecutterScrolling = false;
    private int stonecutterStartIndex = 0;

    // Autocrafting selection state
    private ItemStack selectedAutocraftTarget = ItemStack.EMPTY;
    private int autocraftCount = 1;
    private int autocraftScrollRow = 0;
    private int autocraftTotalIngredients = 0;

    // Trading Hall scroll state
    private int tradingHallScrollRow = 0;
    private int tradingHallDashboardScrollRow = 0;

    // Security Whitelist scroll state
    private int securityWhitelistScrollOffset = 0;
    private UUID pendingTransferUuid = null;

    // Right panel dashboard tab & farm modules selector state
    public enum RightDashboardTab {
        WORKSTATIONS("Workstations"),
        FARM_MODULES("Farm Modules");

        private final String title;
        RightDashboardTab(String title) { this.title = title; }
        public String getTitle() { return title; }
    }
    private RightDashboardTab rightDashboardTab = RightDashboardTab.WORKSTATIONS;
    private int farmModulesScrollRow = 0;
    private int agricultureListScrollRow = 0;
    private boolean isDraggingFarmScrollbar = false;
    private int mekSuitRailScrollOffset = 0;
    private boolean mekSuitRailScrolling = false;

    public record DefaultStallInfo(String professionName, Item defaultStationItem, boolean isPiglin) {}

    public static final DefaultStallInfo[] DEFAULT_STALL_INFOS = new DefaultStallInfo[] {
            new DefaultStallInfo("Armorer", Items.BLAST_FURNACE, false),
            new DefaultStallInfo("Butcher", Items.SMOKER, false),
            new DefaultStallInfo("Cartographer", Items.CARTOGRAPHY_TABLE, false),
            new DefaultStallInfo("Cleric", Items.BREWING_STAND, false),
            new DefaultStallInfo("Farmer", Items.COMPOSTER, false),
            new DefaultStallInfo("Fisherman", Items.BARREL, false),
            new DefaultStallInfo("Fletcher", Items.FLETCHING_TABLE, false),
            new DefaultStallInfo("Leatherworker", Items.CAULDRON, false),
            new DefaultStallInfo("Librarian", Items.LECTERN, false),
            new DefaultStallInfo("Mason", Items.STONECUTTER, false),
            new DefaultStallInfo("Shepherd", Items.LOOM, false),
            new DefaultStallInfo("Toolsmith", Items.SMITHING_TABLE, false),
            new DefaultStallInfo("Weaponsmith", Items.GRINDSTONE, false),
            new DefaultStallInfo("Piglin Barter", Items.GOLD_BLOCK, true)
    };

    public static final int STORAGE_EXTRA_WIDTH = (TerminalMenu.COLUMNS - 9) * 18;
    public static final int MIDDLE_SECTION_OFFSET_X = STORAGE_EXTRA_WIDTH / 2;
    public static final int CHASSIS_WIDTH = 180 + STORAGE_EXTRA_WIDTH;
    public static final int SIDE_TAB_WIDTH = 22;
    public static final int SIDE_PANEL_WIDTH = 220;
    public static final int MEK_RAIL_WIDTH = 108;

    public boolean isMekSuitRailVisible() {
        return this.menu.isMekSuitTerminal()
                && this.menu.getActiveLeftPanel() == LeftPanel.NONE
                && this.minecraft != null
                && this.minecraft.player != null;
    }

    private int getMekSuitRailContentHeight(com.cosmicchew.terminalmod.item.MekSuitUpgradeData data) {
        if (data == null || data.isEmpty()) {
            return 38;
        }
        int count = data.installedCount();
        return count * 20
                + (data.isInstalled(com.cosmicchew.terminalmod.item.MekSuitUpgrade.SPEED) ? 15 : 0)
                + (data.isInstalled(com.cosmicchew.terminalmod.item.MekSuitUpgrade.CREATIVE_FLIGHT) ? 15 : 0)
                + (data.isInstalled(com.cosmicchew.terminalmod.item.MekSuitUpgrade.TELEMETRY_VISOR) ? 15 : 0)
                + 4;
    }

    public Rect2i getMekSuitRailBounds() {
        int railX = this.leftPos - SIDE_TAB_WIDTH - MEK_RAIL_WIDTH - 2;
        int railY = this.topPos + 2;
        int maxPanelH = Math.max(60, Math.min(getCurrentScreenHeight() - 4, this.height - railY - 4));
        if (this.minecraft == null || this.minecraft.player == null) {
            return new Rect2i(railX, railY, MEK_RAIL_WIDTH, Math.min(60, maxPanelH));
        }
        com.cosmicchew.terminalmod.item.MekSuitUpgradeData data =
                com.cosmicchew.terminalmod.item.AioMekArmorItem.getAggregatedSuitUpgrades(this.minecraft.player);
        int desiredH = data.isEmpty() ? 56 : (18 + getMekSuitRailContentHeight(data));
        return new Rect2i(railX, railY, MEK_RAIL_WIDTH, Math.min(desiredH, maxPanelH));
    }

    private int getMekSuitRailMaxScroll(Rect2i bounds, com.cosmicchew.terminalmod.item.MekSuitUpgradeData data) {
        int viewportH = Math.max(1, bounds.getHeight() - 20);
        return Math.max(0, getMekSuitRailContentHeight(data) - viewportH);
    }

    private void updateMekSuitRailScrollFromDrag(double mouseY, Rect2i bounds, com.cosmicchew.terminalmod.item.MekSuitUpgradeData data) {
        int totalContentH = getMekSuitRailContentHeight(data);
        int viewportTop = bounds.getY() + 17;
        int viewportH = Math.max(1, bounds.getHeight() - 20);
        int maxScroll = Math.max(0, totalContentH - viewportH);
        if (maxScroll <= 0) {
            this.mekSuitRailScrollOffset = 0;
            return;
        }
        int thumbH = Math.max(14, (int) ((viewportH * (float) viewportH) / totalContentH));
        int scrollableTrackH = Math.max(1, viewportH - thumbH);
        float pct = Mth.clamp(((float) mouseY - viewportTop - (thumbH / 2.0F)) / (float) scrollableTrackH, 0.0F, 1.0F);
        this.mekSuitRailScrollOffset = Math.round(pct * maxScroll);
    }

    public int getLeftPanelX() {
        return this.leftPos - SIDE_TAB_WIDTH - SIDE_PANEL_WIDTH;
    }

    public int getRightPanelX() {
        return this.leftPos + CHASSIS_WIDTH + SIDE_TAB_WIDTH;
    }

    public TerminalScreen(T menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, CHASSIS_WIDTH, menu.getTerminalHeight().getScreenHeight());
        this.titleLabelX = 1000;
        this.inventoryLabelX = 1000;
    }

    private int getOffsetY() {
        return (this.menu.getTerminalHeight().getRows() - 4) * 18;
    }

    private int getCurrentScreenHeight() {
        return this.menu.getTerminalHeight().getScreenHeight();
    }

    @Override
    protected void init() {
        super.init();
        this.topPos = (this.height - getCurrentScreenHeight()) / 2;
        this.leftPos = (this.width - this.imageWidth) / 2;
        if (this.menu.getActiveRightFarmType() != null) {
            this.rightDashboardTab = RightDashboardTab.FARM_MODULES;
        } else {
            this.rightDashboardTab = RightDashboardTab.WORKSTATIONS;
        }
        this.menu.updateSlotPositions();

        // Search Bar (x: 10, y: 7, w: 103 + STORAGE_EXTRA_WIDTH, h: 11) styled with crisp white text matching the dark tech theme
        this.searchBox = new EditBox(this.font, this.leftPos + 10, this.topPos + 7, 103 + STORAGE_EXTRA_WIDTH, 11, Component.empty());
        this.searchBox.setBordered(false);
        this.searchBox.setTextColor(0xFFFFFFFF);
        this.searchBox.setTextColorUneditable(0xFF7F8C8D);
        this.searchBox.setTextShadow(false);
        this.searchBox.setResponder(text -> {
            updateSearchBoxBounds();
            updateScrollRow(0);
            updateFilteredEntries();
            if (jeiSyncMode != JeiSyncMode.OFF && net.neoforged.fml.ModList.get().isLoaded("jei")) {
                com.cosmicchew.terminalmod.compat.jei.TerminalJeiPlugin.setJeiFilterText(text);
            }
        });
        this.searchBox.setFocused(true);
        this.addRenderableWidget(this.searchBox);

        // Anvil Name Bar inside Anvil module
        this.anvilNameBox = new EditBox(this.font, getRightPanelX() + 63, this.topPos + 44, 103, 12, Component.translatable("container.repair"));
        this.anvilNameBox.setCanLoseFocus(true);
        this.anvilNameBox.setTextColor(0xFFFFFFFF);
        this.anvilNameBox.setTextColorUneditable(0xFF777777);
        this.anvilNameBox.setBordered(false);
        this.anvilNameBox.setTextShadow(false);
        this.anvilNameBox.setMaxLength(50);
        this.anvilNameBox.setResponder(this::onAnvilNameChanged);
        this.anvilNameBox.setValue(this.menu.getAnvilCustomName());
        this.anvilNameBox.setVisible(this.menu.getActiveModule() == ModuleType.ANVIL);
        this.addRenderableWidget(this.anvilNameBox);

        updateFilteredEntries();
        this.lastRevision = this.menu.getRevision();
    }

    private void onAnvilNameChanged(String name) {
        ClientPacketDistributor.sendToServer(new TerminalAnvilNamePayload(this.menu.containerId, name));
    }

    public void onSyncReceived() {
        this.topPos = (this.height - getCurrentScreenHeight()) / 2;
        this.leftPos = (this.width - this.imageWidth) / 2;
        if (this.menu.getActiveRightFarmType() != null) {
            this.rightDashboardTab = RightDashboardTab.FARM_MODULES;
        }
        this.menu.updateSlotPositions();
        if (this.searchBox != null) {
            this.searchBox.setX(this.leftPos + 10);
            this.searchBox.setY(this.topPos + 7);
            updateSearchBoxBounds();
        }
        if (this.anvilNameBox != null) {
            this.anvilNameBox.setX(getRightPanelX() + 63);
            this.anvilNameBox.setY(this.topPos + 44);
        }
        updateFilteredEntries();
        this.lastRevision = this.menu.getRevision();
        this.selectedAutocraftTarget = this.menu.getSelectedAutocraftTarget();
    }

    @Override
    public void containerTick() {
        super.containerTick();

        if (jeiSyncMode == JeiSyncMode.BI_DIRECTIONAL && this.searchBox != null && !this.searchBox.isFocused()
                && net.neoforged.fml.ModList.get().isLoaded("jei")) {
            String jeiText = com.cosmicchew.terminalmod.compat.jei.TerminalJeiPlugin.getJeiFilterText();
            if (!jeiText.equals(this.searchBox.getValue())) {
                this.searchBox.setValue(jeiText);
            }
        }

        if (this.menu.getActiveLeftPanel() == LeftPanel.ROBOTS && !this.menu.isMekSuitTerminal()) {
            if (++this.robotRefreshTicks >= 20) {
                this.robotRefreshTicks = 0;
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalRobotActionPayload(
                        this.menu.containerId, -1, com.cosmicchew.terminalmod.network.TerminalRobotActionPayload.ACTION_REFRESH));
            }
        } else if (this.menu.getActiveLeftPanel() == LeftPanel.SQUAD) {
            if (++this.robotRefreshTicks >= 20) {
                this.robotRefreshTicks = 0;
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalSquadActionPayload(
                        com.cosmicchew.terminalmod.network.TerminalSquadActionPayload.ACTION_REQUEST_SYNC, 0, 0));
            }
        }

        if (this.menu.getRevision() != this.lastRevision) {
            updateFilteredEntries();
            this.lastRevision = this.menu.getRevision();
            this.selectedAutocraftTarget = this.menu.getSelectedAutocraftTarget();
        }

        boolean isAnvil = (this.menu.getActiveModule() == ModuleType.ANVIL);
        if (this.anvilNameBox != null) {
            this.anvilNameBox.setVisible(isAnvil);
            this.anvilNameBox.setEditable(isAnvil);
            ItemStack left = this.menu.getAnvilContainer().getItem(0);
            if (left.isEmpty()) {
                if (!this.anvilNameBox.getValue().isEmpty()) {
                    this.anvilNameBox.setValue("");
                }
            } else if (this.anvilNameBox.getValue().isEmpty() && !this.anvilNameBox.isFocused()) {
                String custom = this.menu.getAnvilCustomName();
                this.anvilNameBox.setValue(!custom.isEmpty() ? custom : left.getHoverName().getString());
            }
        }
    }

    private void updateFilteredEntries() {
        filteredEntries.clear();
        if (!this.menu.hasPower()) {
            return;
        }
        String query = (searchBox != null ? searchBox.getValue() : "").trim().toLowerCase();

        for (TerminalMenu.StoredEntry entry : this.menu.getActiveEntries()) {
            if (entry == null || entry.count <= 0 || (!entry.isFluid && (entry.itemPrototype == null || entry.itemPrototype.isEmpty()))) continue;

            if (currentFilter == ViewFilter.ITEMS && entry.isFluid) continue;
            if (currentFilter == ViewFilter.FLUIDS && !entry.isFluid) continue;

            if (query.isEmpty()) {
                filteredEntries.add(entry);
                continue;
            }

            // Tag search
            if (query.startsWith("#")) {
                String tagQuery = query.substring(1);
                if (!entry.isFluid && !entry.itemPrototype.isEmpty()) {
                    boolean tagMatch = entry.itemPrototype.typeHolder().tags()
                            .anyMatch(t -> t.location().toString().toLowerCase().contains(tagQuery)
                                    || t.location().getPath().toLowerCase().contains(tagQuery));
                    if (tagMatch) {
                        filteredEntries.add(entry);
                        continue;
                    }
                }
            }

            // Mod search (@modid)
            if (query.startsWith("@")) {
                String modQuery = query.substring(1);
                String ns = entry.isFluid
                        ? net.minecraft.resources.Identifier.parse(entry.fluidId).getNamespace()
                        : BuiltInRegistries.ITEM.getKey(entry.itemPrototype.getItem()).getNamespace();
                if (ns.toLowerCase().contains(modQuery)) filteredEntries.add(entry);
                continue;
            }

            // ID search
            if (entry.isFluid) {
                if (entry.fluidId.toLowerCase().contains(query)) {
                    filteredEntries.add(entry);
                    continue;
                }
            } else {
                String id = BuiltInRegistries.ITEM.getKey(entry.itemPrototype.getItem()).toString().toLowerCase();
                if (id.contains(query)) {
                    filteredEntries.add(entry);
                    continue;
                }
            }

            // Display Name search
            String name = entry.isFluid ? fluidDisplayName(entry.fluidId) : entry.itemPrototype.getHoverName().getString();
            if (name.toLowerCase().contains(query)) {
                filteredEntries.add(entry);
            }
        }

        // Apply Sorting
        switch (currentSort) {
            case NAME_ASC -> filteredEntries.sort(Comparator.comparing(e -> e.isFluid ? fluidDisplayName(e.fluidId) : e.itemPrototype.getHoverName().getString(), String.CASE_INSENSITIVE_ORDER));
            case NAME_DESC -> filteredEntries.sort((a, b) -> {
                String nameA = a.isFluid ? fluidDisplayName(a.fluidId) : a.itemPrototype.getHoverName().getString();
                String nameB = b.isFluid ? fluidDisplayName(b.fluidId) : b.itemPrototype.getHoverName().getString();
                return String.CASE_INSENSITIVE_ORDER.compare(nameB, nameA);
            });
            case AMOUNT_DESC -> filteredEntries.sort((a, b) -> Long.compare(b.count, a.count));
            case AMOUNT_ASC -> filteredEntries.sort(Comparator.comparingLong(a -> a.count));
        }

        int maxScroll = getMaxFilteredScrollRows();
        if (this.menu.getScrollRow() > maxScroll) {
            this.menu.setScrollRow(maxScroll);
        }
    }

    private int getMaxFilteredScrollRows() {
        int total = Math.max(filteredEntries.size(), this.menu.getTotalStorageCapacity());
        int totalRows = (total + TerminalMenu.COLUMNS - 1) / TerminalMenu.COLUMNS;
        return Math.max(0, totalRows - this.menu.getVisibleRows());
    }

    private boolean canScroll() {
        return getMaxFilteredScrollRows() > 0;
    }

    private void updateSearchBoxBounds() {
        if (this.searchBox == null) return;
        boolean hasQuery = !this.searchBox.getValue().isEmpty();
        this.searchBox.setWidth((hasQuery ? 90 : 103) + STORAGE_EXTRA_WIDTH);
    }

    private void clearSearch() {
        if (this.searchBox != null) {
            this.searchBox.setValue("");
            this.searchBox.setFocused(true);
            updateSearchBoxBounds();
        }
        updateScrollRow(0);
        updateFilteredEntries();
        if (jeiSyncMode != JeiSyncMode.OFF && net.neoforged.fml.ModList.get().isLoaded("jei")) {
            com.cosmicchew.terminalmod.compat.jei.TerminalJeiPlugin.setJeiFilterText("");
        }
    }

    private boolean isInsideSearchClearButton(double mouseX, double mouseY) {
        return this.searchBox != null
                && !this.searchBox.getValue().isEmpty()
                && insideRect(mouseX, mouseY, this.leftPos + 102 + STORAGE_EXTRA_WIDTH, this.topPos + 4, 13, 14);
    }

    private void updateScrollRow(int targetRow) {
        if (targetRow != this.menu.getScrollRow()) {
            this.menu.setScrollRow(targetRow);
            ClientPacketDistributor.sendToServer(new TerminalScrollPayload(this.menu.containerId, targetRow));
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        // Priority: SUIT MODS left rail hover-to-scroll
        if (isMekSuitRailVisible() && this.minecraft != null && this.minecraft.player != null) {
            Rect2i railBounds = getMekSuitRailBounds();
            if (insideRect(mouseX, mouseY, railBounds.getX(), railBounds.getY(), railBounds.getWidth(), railBounds.getHeight())) {
                com.cosmicchew.terminalmod.item.MekSuitUpgradeData data =
                        com.cosmicchew.terminalmod.item.AioMekArmorItem.getAggregatedSuitUpgrades(this.minecraft.player);
                int maxScroll = getMekSuitRailMaxScroll(railBounds, data);
                if (maxScroll > 0) {
                    this.mekSuitRailScrollOffset = Mth.clamp(
                            this.mekSuitRailScrollOffset - (int) Math.round(scrollY * 20.0),
                            0,
                            maxScroll
                    );
                }
                return true;
            }
        }

        // Trading Hall scroll
        if (this.menu.getActiveLeftPanel() == LeftPanel.TRADING_HALL) {
            int panelX = getLeftPanelX();
            if (mouseX >= panelX && mouseX < panelX + SIDE_PANEL_WIDTH) {
                if (this.menu.getActiveTradingStallIndex() == -1) {
                    this.tradingHallDashboardScrollRow = Mth.clamp(this.tradingHallDashboardScrollRow - (int) Math.signum(scrollY), 0, 3);
                    return true;
                } else if (this.menu.getActiveTradingStallIndex() < 13) {
                    int totalOffers = this.menu.getSyncedTradeOffers().size();
                    int scrollableRows = Math.max(0, totalOffers - 4);
                    if (scrollableRows > 0) {
                        this.tradingHallScrollRow = Mth.clamp(this.tradingHallScrollRow - (int) Math.signum(scrollY), 0, scrollableRows);
                        return true;
                    }
                }
            }
        }
        // Stonecutter scroll
        if (this.menu.getActiveModule() == ModuleType.STONECUTTER) {
            int panelX = getRightPanelX();
            if (mouseX >= panelX && mouseX < panelX + SIDE_PANEL_WIDTH) {
                int total = this.menu.getStonecutterRecipeResults().size();
                int scrollableRows = Math.max(0, (total + 4 - 1) / 4 - 3);
                if (scrollableRows > 0) {
                    this.stonecutterScrollOffs = Mth.clamp(this.stonecutterScrollOffs - (float) (scrollY / scrollableRows), 0.0F, 1.0F);
                    this.stonecutterStartIndex = Math.round(this.stonecutterScrollOffs * scrollableRows) * 4;
                    return true;
                }
            }
        }

        // Autocrafting scroll
        if (this.menu.getActiveModule() == ModuleType.AUTOCRAFTING) {
            int panelX = getRightPanelX();
            int panelY = this.topPos;
            if (mouseX >= panelX + 10 && mouseX < panelX + 210 && mouseY >= panelY + 92 && mouseY < panelY + 206) {
                int scrollableRows = Math.max(0, this.autocraftTotalIngredients - 4);
                if (scrollableRows > 0) {
                    this.autocraftScrollRow = Mth.clamp(this.autocraftScrollRow - (int) Math.signum(scrollY), 0, scrollableRows);
                    return true;
                }
            }
        }

        // Agriculture sockets list scroll (Modular Agriculture panel)
        if (this.menu.getActiveLeftPanel() == LeftPanel.FARM && this.menu.hasModularHarvestCard()) {
            int panelX = getLeftPanelX();
            if (mouseX >= panelX && mouseX < panelX + SIDE_PANEL_WIDTH) {
                int half = (FarmType.values().length + 1) / 2;
                int infoY = this.topPos + 130;
                int infoH = Math.max(82, getCurrentScreenHeight() - 136);
                int maxVisibleRows = Math.max(1, (infoH - 18) / 9);
                int scrollableRows = Math.max(0, half - maxVisibleRows);
                if (scrollableRows > 0) {
                    this.agricultureListScrollRow = Mth.clamp(this.agricultureListScrollRow - (int) Math.signum(scrollY), 0, scrollableRows);
                    return true;
                }
            }
        }

        // Security Whitelist scroll
        if (this.menu.getActiveLeftPanel() == LeftPanel.SECURITY) {
            int panelX = getLeftPanelX();
            if (mouseX >= panelX && mouseX < panelX + SIDE_PANEL_WIDTH) {
                int count = this.menu.getClientWhitelist().size();
                int maxScroll = Math.max(0, count - 4);
                if (maxScroll > 0) {
                    this.securityWhitelistScrollOffset = Mth.clamp(this.securityWhitelistScrollOffset - (int) Math.signum(scrollY), 0, maxScroll);
                    return true;
                }
            }
        }

        // Farm Modules scroll
        if (this.menu.isWorkstationPanelOpen() && this.menu.getActiveModule() == ModuleType.NONE && this.menu.getActiveRightFarmType() == null && this.rightDashboardTab == RightDashboardTab.FARM_MODULES) {
            int panelX = getRightPanelX();
            if (mouseX >= panelX && mouseX < panelX + SIDE_PANEL_WIDTH) {
                int totalStations = FarmType.values().length;
                int totalRows = (totalStations + 1) / 2;
                int scrollableRows = Math.max(0, totalRows - 4);
                if (scrollableRows > 0) {
                    this.farmModulesScrollRow = Mth.clamp(this.farmModulesScrollRow - (int) Math.signum(scrollY), 0, scrollableRows);
                    return true;
                }
            }
        }

        if (this.canScroll()) {
            int maxScroll = getMaxFilteredScrollRows();
            this.scrollOffs = Mth.clamp(this.scrollOffs - (float) (scrollY / maxScroll), 0.0F, 1.0F);
            int targetRow = Math.round(this.scrollOffs * maxScroll);
            updateScrollRow(targetRow);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        // Power Unit Toggle Click (power gauge or compact header)
        int pbx_clk = this.leftPos + CHASSIS_WIDTH + 2;
        int pby_clk = this.topPos + 66;
        int offsetY_clk = getOffsetY();
        boolean clickGauge = (event.x() >= pbx_clk && event.x() < pbx_clk + 18 && event.y() >= pby_clk && event.y() < pby_clk + 54);
        boolean clickHeader = (event.x() >= this.leftPos + 115 + STORAGE_EXTRA_WIDTH && event.x() < this.leftPos + 175 + STORAGE_EXTRA_WIDTH && event.y() >= this.topPos + 96 + offsetY_clk && event.y() < this.topPos + 108 + offsetY_clk);
        if (event.button() == 0 && (clickGauge || clickHeader)) {
            powerUnit = powerUnit.next();
            net.minecraft.client.Minecraft.getInstance().getSoundManager().play(
                    net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F));
            return true;
        }

        // 0. JEI Sync Mode Button Click (external left rail: -20, 86, w: 18, h: 14)
        if (event.button() == 0 && insideJeiSyncButton(event.x(), event.y())) {
            if (!net.neoforged.fml.ModList.get().isLoaded("jei")) {
                jeiSyncMode = JeiSyncMode.OFF;
                return true;
            }
            jeiSyncMode = jeiSyncMode.next();
            if (jeiSyncMode != JeiSyncMode.OFF && this.searchBox != null) {
                com.cosmicchew.terminalmod.compat.jei.TerminalJeiPlugin.setJeiFilterText(this.searchBox.getValue());
            }
            return true;
        }

        // 0b. AIO Mek Suit Terminal Left-Side Modular Adjustment Rail Clicks (strictly Mek Suit Terminal only)
        if (this.menu.isMekSuitTerminal()) {
            if (event.button() == 0 && insideMekSuitRailTab(event.x(), event.y())) {
                if (this.menu.getActiveLeftPanel() != LeftPanel.NONE) {
                    this.menu.setActiveLeftPanel(LeftPanel.NONE);
                    ClientPacketDistributor.sendToServer(new TerminalToggleLeftPanelPayload(this.menu.containerId, LeftPanel.NONE.ordinal()));
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                }
                return true;
            }
            if (isMekSuitRailVisible() && handleMekSuitRailClick(event.x(), event.y(), event.button())) {
                return true;
            }
        }

        // Search Bar Click Handling: Focus on Left-Click, Clear on Right-Click or Inline '×' Button
        if (insideRect(event.x(), event.y(), this.leftPos + 8, this.topPos + 4, 107 + STORAGE_EXTRA_WIDTH, 14)) {
            if (event.button() == 1 || (event.button() == 0 && isInsideSearchClearButton(event.x(), event.y()))) {
                clearSearch();
                return true;
            } else if (event.button() == 0) {
                if (this.searchBox != null) {
                    this.searchBox.setFocused(true);
                }
            }
        }

        // Left Panel Radio Button & Trading Hall Socket Clicks
        if (insideUpgradesRadioButton(event.x(), event.y())) {
            if (hasShiftDown() || event.button() == 1) {
                if (this.menu.hasModularCard()) {
                    ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalExtractChipPayload(this.menu.containerId, 0));
                    return true;
                }
            } else if (event.button() == 0) {
                if (this.menu.hasModularCard() && this.menu.getCarried().isEmpty()) {
                    LeftPanel next = (this.menu.getActiveLeftPanel() == LeftPanel.UPGRADES) ? LeftPanel.NONE : LeftPanel.UPGRADES;
                    this.menu.setActiveLeftPanel(next);
                    ClientPacketDistributor.sendToServer(new TerminalToggleLeftPanelPayload(this.menu.containerId, next.ordinal()));
                    return true;
                }
            }
        }

        if (insideTradingHallSocket(event.x(), event.y())) {
            if (hasShiftDown() || event.button() == 1) {
                if (this.menu.hasTradingHallChip()) {
                    ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalExtractChipPayload(this.menu.containerId, 1));
                    return true;
                }
            } else if (event.button() == 0) {
                if (this.menu.hasTradingHallChip() && this.menu.getCarried().isEmpty()) {
                    LeftPanel next = (this.menu.getActiveLeftPanel() == LeftPanel.TRADING_HALL) ? LeftPanel.NONE : LeftPanel.TRADING_HALL;
                    this.menu.setActiveLeftPanel(next);
                    ClientPacketDistributor.sendToServer(new TerminalToggleLeftPanelPayload(this.menu.containerId, next.ordinal()));
                    return true;
                }
            }
        }

        if (insideFarmSocket(event.x(), event.y())) {
            if (hasShiftDown() || event.button() == 1) {
                if (this.menu.hasFarmChip()) {
                    ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalExtractChipPayload(this.menu.containerId, 2));
                    return true;
                }
            } else if (event.button() == 0) {
                if (this.menu.hasFarmChip() && this.menu.getCarried().isEmpty()) {
                    LeftPanel next = (this.menu.getActiveLeftPanel() == LeftPanel.FARM) ? LeftPanel.NONE : LeftPanel.FARM;
                    this.menu.setActiveLeftPanel(next);
                    ClientPacketDistributor.sendToServer(new TerminalToggleLeftPanelPayload(this.menu.containerId, next.ordinal()));
                    if (next == LeftPanel.FARM) {
                        this.rightDashboardTab = RightDashboardTab.FARM_MODULES;
                        if (!this.menu.isWorkstationPanelOpen()) {
                            this.menu.toggleWorkstationPanel();
                            ClientPacketDistributor.sendToServer(new TerminalModulePayload(this.menu.containerId, -1));
                        }
                    }
                    return true;
                } else if (!this.menu.hasFarmChip() && this.menu.getCarried().isEmpty()) {
                    this.rightDashboardTab = RightDashboardTab.FARM_MODULES;
                    if (!this.menu.isWorkstationPanelOpen()) {
                        this.menu.toggleWorkstationPanel();
                        ClientPacketDistributor.sendToServer(new TerminalModulePayload(this.menu.containerId, -1));
                    }
                    return true;
                }
            }
        }

        if (insideRanchSocket(event.x(), event.y())) {
            if (hasShiftDown() || event.button() == 1) {
                if (this.menu.hasModularRanchingCard()) {
                    ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalExtractChipPayload(this.menu.containerId, 3));
                    return true;
                }
            } else if (event.button() == 0) {
                if (this.menu.hasModularRanchingCard() && this.menu.getCarried().isEmpty()) {
                    LeftPanel next = (this.menu.getActiveLeftPanel() == LeftPanel.RANCHING) ? LeftPanel.NONE : LeftPanel.RANCHING;
                    this.menu.setActiveLeftPanel(next);
                    ClientPacketDistributor.sendToServer(new TerminalToggleLeftPanelPayload(this.menu.containerId, next.ordinal()));
                    return true;
                }
            }
        }

        if (insideMobGrindSocket(event.x(), event.y())) {
            if (hasShiftDown() || event.button() == 1) {
                if (this.menu.hasMobGrindModule()) {
                    ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalExtractChipPayload(this.menu.containerId, 4));
                    return true;
                }
            } else if (event.button() == 0) {
                if (this.menu.hasMobGrindModule() && this.menu.getCarried().isEmpty()) {
                    LeftPanel next = (this.menu.getActiveLeftPanel() == LeftPanel.MOB_GRINDER) ? LeftPanel.NONE : LeftPanel.MOB_GRINDER;
                    this.menu.setActiveLeftPanel(next);
                    ClientPacketDistributor.sendToServer(new TerminalToggleLeftPanelPayload(this.menu.containerId, next.ordinal()));
                    return true;
                }
            }
        }

        // Left Panel Interactive Elements (Buttons inside expanded Left Panel)
        if (this.menu.getActiveLeftPanel() == LeftPanel.UPGRADES && event.button() == 0) {
            int panelX = getLeftPanelX();
            int panelY = this.topPos;
            if (insideRect(event.x(), event.y(), panelX + 73, panelY + 22, 74, 14)) {
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalExtractChipPayload(this.menu.containerId, 0));
                return true;
            }
            boolean isBlock = this.menu.isBlock();
            boolean hasMagnet = isBlock ? this.menu.hasUpgrade(UpgradeType.BLOCK_MAGNET) : this.menu.hasUpgrade(UpgradeType.MAGNET);
            if (hasMagnet && insideRect(event.x(), event.y(), panelX + 10, panelY + 104, 200, 18)) {
                int nextMode = isBlock
                        ? (this.menu.getBlockMagnetMode() + 1) % 2
                        : (this.menu.getMagnetMode() + 1) % 3;
                this.menu.setMagnetMode(nextMode);
                ClientPacketDistributor.sendToServer(new TerminalMagnetTogglePayload(this.menu.containerId, nextMode));
                return true;
            }

            // Global Tag Block Clicks in Modular Upgrades Panel
            if (isBlock) {
                int tbY = hasMagnet ? panelY + 128 : panelY + 104;
                if (insideRect(event.x(), event.y(), panelX + 10, tbY, 200, 16)) {
                    ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalGlobalTagBlockPayload(this.menu.containerId, 0, ""));
                    return true;
                }
                if (this.menu.isGlobalTagBlockEnabled()) {
                    String[] pTags = new String[]{"c:enchantables", "c:tools", "c:armor", "c:food", "unstackable"};
                    int pX = panelX + 10;
                    int pY = tbY + 18;
                    int pW = 38;
                    int pH = 12;
                    for (int i = 0; i < pTags.length; i++) {
                        if (insideRect(event.x(), event.y(), pX, pY, pW, pH)) {
                            if (i == 4) {
                                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalGlobalTagBlockPayload(this.menu.containerId, 1, ""));
                            } else {
                                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalGlobalTagBlockPayload(this.menu.containerId, 2, pTags[i]));
                            }
                            return true;
                        }
                        pX += pW + 2;
                    }
                }
            }
        }

        // Eject Chip button in Modular Upgrades Panel
        if (this.menu.getActiveLeftPanel() == LeftPanel.UPGRADES && this.menu.hasModularCard() && event.button() == 0) {
            int panelX = getLeftPanelX();
            int panelY = this.topPos;
            int ejX = panelX + 73;
            int ejY = panelY + 22;
            if (insideRect(event.x(), event.y(), ejX, ejY, 74, 14)) {
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalExtractChipPayload(this.menu.containerId, 0));
                return true;
            }
        }

        // Eject Chip button in Trading Hall Dashboard
        if (this.menu.getActiveLeftPanel() == LeftPanel.TRADING_HALL && this.menu.getActiveTradingStallIndex() < 0 && event.button() == 0) {
            int panelX = getLeftPanelX();
            int panelY = this.topPos;
            if (insideRect(event.x(), event.y(), panelX + 154, panelY + 6, 56, 14)) {
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalExtractChipPayload(this.menu.containerId, 1));
                return true;
            }
        }

        // Eject Chip button in Modular Agriculture Panel
        if (this.menu.getActiveLeftPanel() == LeftPanel.FARM && this.menu.hasModularHarvestCard() && event.button() == 0) {
            int panelX = getLeftPanelX();
            int panelY = this.topPos;
            int ejX = panelX + 73;
            int ejY = panelY + 22;
            if (insideRect(event.x(), event.y(), ejX, ejY, 74, 14)) {
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalExtractChipPayload(this.menu.containerId, 2));
                return true;
            }

            int infoY = panelY + 130;
            int infoH = Math.max(82, getCurrentScreenHeight() - (infoY - panelY) - 6);
            int maxVisibleRows = Math.max(1, (infoH - 18) / 9);
            FarmType[] stations = FarmType.values();
            int half = (stations.length + 1) / 2;

            // Scrollbar click
            if (insideRect(event.x(), event.y(), panelX + 200, infoY + 16, 6, maxVisibleRows * 9)) {
                int maxScroll = Math.max(0, half - maxVisibleRows);
                if (maxScroll > 0) {
                    float pct = Mth.clamp(((float) event.y() - (infoY + 16)) / (float) (maxVisibleRows * 9), 0.0f, 1.0f);
                    this.agricultureListScrollRow = Math.round(pct * maxScroll);
                    return true;
                }
            }

            // Station row click in Active Farm Modules list
            if (event.y() >= infoY + 16 && event.y() < infoY + 16 + maxVisibleRows * 9) {
                int clickedRow = ((int) event.y() - (infoY + 16)) / 9;
                int rowIdx = this.agricultureListScrollRow + clickedRow;
                if (rowIdx < half) {
                    // Left column
                    if (event.x() >= panelX + 18 && event.x() < panelX + 110) {
                        FarmType st = stations[rowIdx];
                        tryInsertFarmChip(st);
                        return true;
                    }
                    // Right column
                    int rightIdx = half + rowIdx;
                    if (rightIdx < stations.length && event.x() >= panelX + 110 && event.x() < panelX + 202) {
                        FarmType st = stations[rightIdx];
                        tryInsertFarmChip(st);
                        return true;
                    }
                }
            }
        }

        if (this.menu.getActiveLeftPanel() == LeftPanel.RANCHING && this.menu.hasModularRanchingCard() && event.button() == 0) {
            int panelX = getLeftPanelX();
            int panelY = this.topPos;
            int ejX = panelX + 73;
            int ejY = panelY + 22;
            if (insideRect(event.x(), event.y(), ejX, ejY, 74, 14)) {
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalExtractChipPayload(this.menu.containerId, 3));
                return true;
            }
        }

        if (this.menu.getActiveLeftPanel() == LeftPanel.MOB_GRINDER && this.menu.hasMobGrindModule() && event.button() == 0) {
            int panelX = getLeftPanelX();
            int panelY = this.topPos;
            // Eject module button
            int ejX = panelX + 73;
            int ejY = panelY + 22;
            if (insideRect(event.x(), event.y(), ejX, ejY, 74, 14)) {
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalExtractChipPayload(this.menu.containerId, 4));
                return true;
            }
            // Eject canister button
            if (this.menu.hasMobCanister()) {
                int cEjX = panelX + 78;
                int cEjY = panelY + 88;
                if (insideRect(event.x(), event.y(), cEjX, cEjY, 64, 12)) {
                    ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalExtractChipPayload(this.menu.containerId, 5));
                    return true;
                }
            }
        }

        // Squad Command Panel Click Handling
        if (this.menu.getActiveLeftPanel() == LeftPanel.SQUAD && event.button() == 0) {
            int panelX = getLeftPanelX();
            int panelY = this.topPos;
            double mx = event.x(), my = event.y();

            // Header mode toggle: [LOG] / [STAT] / [ROST]
            if (insideRect(mx, my, panelX + 108, panelY + 4, 34, 11)) {
                playButtonSound();
                squadDrawerMode = (squadDrawerMode + 1) % 3;
                return true;
            }

            if (squadDrawerMode == 1) {
                for (int i = 0; i < 5; i++) {
                    int fx = panelX + 8 + i * 41;
                    if (insideRect(mx, my, fx, panelY + 18, 39, 13)) {
                        playButtonSound();
                        squadLogFilter = i;
                        squadLogScroll = 0;
                        return true;
                    }
                }
                List<com.cosmicchew.terminalmod.network.MekCalloutPayload> filtered = getFilteredSquadLogs();
                for (int row = 0; row < 4; row++) {
                    int idx = squadLogScroll + row;
                    if (idx >= filtered.size()) break;
                    int ey = panelY + 36 + row * 28;
                    if (insideRect(mx, my, panelX + 8, ey, 204, 25)) {
                        playButtonSound();
                        var entry = filtered.get(idx);
                        ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalSquadActionPayload(
                                com.cosmicchew.terminalmod.network.TerminalSquadActionPayload.ACTION_FOLLOWER_PING,
                                entry.followerEntityId(), 0));
                        return true;
                    }
                }
                if (insideRect(mx, my, panelX + 8, panelY + 150, 48, 13) && squadLogScroll > 0) {
                    playButtonSound();
                    squadLogScroll--;
                    return true;
                }
                if (insideRect(mx, my, panelX + 60, panelY + 150, 48, 13) && squadLogScroll + 4 < filtered.size()) {
                    playButtonSound();
                    squadLogScroll++;
                    return true;
                }
                return true;
            }

            if (squadDrawerMode == 2) {
                if (insideRect(mx, my, panelX + 124, panelY + 150, 88, 13)) {
                    playButtonSound();
                    ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalSquadActionPayload(
                            com.cosmicchew.terminalmod.network.TerminalSquadActionPayload.ACTION_RESET_STATS, 0, 0));
                    return true;
                }
                return true;
            }

            float curSp = latestSquadSync != null ? latestSquadSync.spacing() : 5.0F;
            float maxSp = latestSquadSync != null ? latestSquadSync.maxSpacing() : 10.0F;
            if (insideRect(mx, my, panelX + 178, panelY + 4, 14, 11)) {
                playButtonSound();
                int nextVal = Math.round(Math.max(3.0F, curSp - 0.5F) * 10.0F);
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalSquadActionPayload(
                        com.cosmicchew.terminalmod.network.TerminalSquadActionPayload.ACTION_SET_SPACING, 0, nextVal));
                return true;
            }
            if (insideRect(mx, my, panelX + 196, panelY + 4, 14, 11)) {
                playButtonSound();
                int nextVal = Math.round(Math.min(maxSp, curSp + 0.5F) * 10.0F);
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalSquadActionPayload(
                        com.cosmicchew.terminalmod.network.TerminalSquadActionPayload.ACTION_SET_SPACING, 0, nextVal));
                return true;
            }

            for (int i = 0; i < 4; i++) {
                int bx = panelX + 8 + i * 52;
                if (insideRect(mx, my, bx, panelY + 18, 48, 13)) {
                    playButtonSound();
                    ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalSquadActionPayload(
                            com.cosmicchew.terminalmod.network.TerminalSquadActionPayload.ACTION_SET_FORMATION, 0, i));
                    return true;
                }
            }

            for (int i = 0; i < 5; i++) {
                int bx = panelX + 8 + i * 41;
                if (insideRect(mx, my, bx, panelY + 34, 39, 13)) {
                    playButtonSound();
                    ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalSquadActionPayload(
                            com.cosmicchew.terminalmod.network.TerminalSquadActionPayload.ACTION_SQUAD_ORDER, 0, i));
                    return true;
                }
            }

            List<com.cosmicchew.terminalmod.network.TerminalSquadSyncPayload.FollowerEntry> followers =
                    latestSquadSync != null ? latestSquadSync.followers() : List.of();
            for (int row = 0; row < 3; row++) {
                int idx = squadScrollOffset + row;
                if (idx >= followers.size()) break;
                var f = followers.get(idx);
                int cy = panelY + 52 + row * 38;
                if (insideRect(mx, my, panelX + 126, cy + 20, 26, 12)) {
                    playButtonSound();
                    ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalSquadActionPayload(
                            com.cosmicchew.terminalmod.network.TerminalSquadActionPayload.ACTION_FOLLOWER_CYCLE_POSTURE, f.entityId(), 0));
                    return true;
                }
                if (insideRect(mx, my, panelX + 154, cy + 20, 26, 12)) {
                    playButtonSound();
                    ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalSquadActionPayload(
                            com.cosmicchew.terminalmod.network.TerminalSquadActionPayload.ACTION_FOLLOWER_OPEN_GUI, f.entityId(), 0));
                    return true;
                }
                if (insideRect(mx, my, panelX + 182, cy + 20, 26, 12)) {
                    playButtonSound();
                    ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalSquadActionPayload(
                            com.cosmicchew.terminalmod.network.TerminalSquadActionPayload.ACTION_FOLLOWER_PACKAGE, f.entityId(), 0));
                    return true;
                }
            }
        }

        // Linked Constructor Robots Panel Click Handling
        if (this.menu.getActiveLeftPanel() == LeftPanel.ROBOTS && !this.menu.isMekSuitTerminal() && event.button() == 0) {
            int panelX = getLeftPanelX();
            int panelY = this.topPos;
            List<com.cosmicchew.terminalmod.network.TerminalLinkedRobotsSyncPayload.RobotEntry> robots =
                    (latestRobotsSync != null && latestRobotsSync.containerId() == this.menu.containerId)
                            ? latestRobotsSync.robots() : List.of();
            for (int i = 0; i < Math.min(3, robots.size()); i++) {
                int ry = panelY + 24 + i * 16;
                if (insideRect(event.x(), event.y(), panelX + 8, ry, 204, 14)) {
                    playButtonSound();
                    this.selectedRobotIndex = i;
                    return true;
                }
            }
            if (!robots.isEmpty()) {
                int idx = Mth.clamp(this.selectedRobotIndex, 0, robots.size() - 1);
                var sel = robots.get(idx);
                if (insideRect(event.x(), event.y(), panelX + 8, panelY + 148, 98, 15)) {
                    playButtonSound();
                    ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalRobotActionPayload(
                            this.menu.containerId, sel.entityId(), com.cosmicchew.terminalmod.network.TerminalRobotActionPayload.ACTION_RETURN_TO_CHARGE_PAD));
                    return true;
                }
                if (insideRect(event.x(), event.y(), panelX + 114, panelY + 148, 98, 15)) {
                    playButtonSound();
                    ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalRobotActionPayload(
                            this.menu.containerId, sel.entityId(), com.cosmicchew.terminalmod.network.TerminalRobotActionPayload.ACTION_RECALL_TO_TERMINAL));
                    return true;
                }
            }
        }

        // Security Panel Click Handling
        if (this.menu.getActiveLeftPanel() == LeftPanel.SECURITY && event.button() == 0) {
            int panelX = getLeftPanelX();
            int panelY = this.topPos;
            int btnX = panelX + 8;
            int btnW = 204;
            SecurityMode mode = this.menu.getClientSecurityMode();

            String ownerName = this.menu.getClientOwnerName();
            UUID ownerUuid = this.menu.getClientOwnerUuid();
            boolean hasOwner = (ownerUuid != null) || (!ownerName.isEmpty() && !"Unclaimed".equalsIgnoreCase(ownerName));
            int claimBtnX = panelX + 115;
            int claimBtnY = panelY + 20;
            int claimBtnW = 97;
            int claimBtnH = 14;

            // Legacy Claim Ownership Button
            if (!hasOwner && insideRect(event.x(), event.y(), claimBtnX, claimBtnY, claimBtnW, claimBtnH)) {
                playButtonSound();
                ClientPacketDistributor.sendToServer(new TerminalSecurityActionPayload(this.menu.containerId, 8, 0, "", ""));
                return true;
            }

            // Mode Toggle Button
            if (insideRect(event.x(), event.y(), btnX, panelY + 50, btnW, 20)) {
                playButtonSound();
                SecurityMode nextMode = mode.next(this.menu.isClientFtbTeamsLoaded());
                ClientPacketDistributor.sendToServer(new TerminalSecurityActionPayload(this.menu.containerId, 0, nextMode.getId(), "", ""));
                return true;
            }

            if (mode == SecurityMode.WHITELIST) {
                // Insert Card Drop Zone
                if (insideRect(event.x(), event.y(), btnX, panelY + 88, btnW, 20)) {
                    playButtonSound();
                    ClientPacketDistributor.sendToServer(new TerminalSecurityActionPayload(this.menu.containerId, 7, 0, "", ""));
                    return true;
                }

                // Whitelist Entries
                var entries = new ArrayList<>(this.menu.getClientWhitelist().values());
                int total = entries.size();
                int listY = panelY + 124;
                int maxRows = 4;
                int offset = Math.min(this.securityWhitelistScrollOffset, Math.max(0, total - maxRows));
                boolean isOwnerOrOp = (this.menu.getEffectiveAccessRole() == AccessRole.OWNER);

                for (int i = 0; i < maxRows && (i + offset) < total; i++) {
                    AccessEntry entry = entries.get(i + offset);
                    int rowY = listY + i * 22;

                    // Role Cycle Button (x: btnX + 60, w: 78, h: 16)
                    if (insideRect(event.x(), event.y(), btnX + 60, rowY + 2, 78, 16)) {
                        playButtonSound();
                        AccessRole nextRole = entry.role().nextCardRole();
                        this.menu.updateClientWhitelistEntry(entry.playerUuid(), nextRole);
                        ClientPacketDistributor.sendToServer(new TerminalSecurityActionPayload(this.menu.containerId, 5, nextRole.getId(), entry.playerName(), entry.playerUuid().toString()));
                        return true;
                    }

                    // Transfer Owner Button (x: btnX + 140, w: 40, h: 16)
                    if (isOwnerOrOp && insideRect(event.x(), event.y(), btnX + 140, rowY + 2, 40, 16)) {
                        playButtonSound();
                        if (pendingTransferUuid != null && pendingTransferUuid.equals(entry.playerUuid())) {
                            // Two-click confirm guard: Confirmed!
                            ClientPacketDistributor.sendToServer(new TerminalSecurityActionPayload(this.menu.containerId, 9, 0, entry.playerName(), entry.playerUuid().toString()));
                            pendingTransferUuid = null;
                        } else {
                            // First click: prompt for confirmation
                            pendingTransferUuid = entry.playerUuid();
                        }
                        return true;
                    }

                    // Remove Button (x: btnX + 184, w: 16, h: 16)
                    if (insideRect(event.x(), event.y(), btnX + 184, rowY + 2, 16, 16)) {
                        playButtonSound();
                        this.menu.removeClientWhitelistEntry(entry.playerUuid());
                        ClientPacketDistributor.sendToServer(new TerminalSecurityActionPayload(this.menu.containerId, 6, 0, "", entry.playerUuid().toString()));
                        return true;
                    }
                }

                // If clicked inside panel but not on transfer button, clear confirmation
                if (pendingTransferUuid != null) {
                    pendingTransferUuid = null;
                }
            } else if (mode == SecurityMode.FTB_TEAM && this.menu.isClientFtbTeamsLoaded()) {
                int curY = panelY + 88;
                int bindY = curY + 14;
                // Bind to My FTB Team
                if (insideRect(event.x(), event.y(), btnX, bindY, btnW, 18)) {
                    playButtonSound();
                    ClientPacketDistributor.sendToServer(new TerminalSecurityActionPayload(this.menu.containerId, 1, 0, "", ""));
                    return true;
                }

                // Member Role
                int memY = bindY + 24;
                if (insideRect(event.x(), event.y(), panelX + 80, memY, 132, 16)) {
                    playButtonSound();
                    AccessRole nextRole = this.menu.getClientTeamMemberRole().nextCardRole();
                    ClientPacketDistributor.sendToServer(new TerminalSecurityActionPayload(this.menu.containerId, 2, nextRole.getId(), "", ""));
                    return true;
                }

                // Ally Role
                int allyY = memY + 20;
                if (insideRect(event.x(), event.y(), panelX + 80, allyY, 132, 16)) {
                    playButtonSound();
                    AccessRole nextRole = this.menu.getClientAllyRole().nextCardRole();
                    ClientPacketDistributor.sendToServer(new TerminalSecurityActionPayload(this.menu.containerId, 3, nextRole.getId(), "", ""));
                    return true;
                }

                // Respect Claims Toggle
                int claimY = allyY + 22;
                if (insideRect(event.x(), event.y(), btnX, claimY, btnW, 16)) {
                    playButtonSound();
                    ClientPacketDistributor.sendToServer(new TerminalSecurityActionPayload(this.menu.containerId, 4, 0, "", ""));
                    return true;
                }
            }

            // External Automation Toggle Button (Owner / OP Only)
            int autoBtnX = panelX + 8;
            int autoBtnY = panelY + 220;
            int autoBtnW = 204;
            int autoBtnH = 18;
            if (insideRect(event.x(), event.y(), autoBtnX, autoBtnY, autoBtnW, autoBtnH)) {
                if (this.menu.getEffectiveAccessRole() == AccessRole.OWNER) {
                    playButtonSound();
                    ClientPacketDistributor.sendToServer(new TerminalSecurityActionPayload(this.menu.containerId, 10, 0, "", ""));
                    return true;
                }
            }
        }

        if (this.menu.getActiveLeftPanel() == LeftPanel.TRADING_HALL && event.button() == 0) {
            int panelX = getLeftPanelX();
            int panelY = this.topPos;
            int activeStall = this.menu.getActiveTradingStallIndex();

            if (activeStall == -1) {
                // Dashboard View: Click stall card to open that stall (14 Stalls: 4 rows visible)
                for (int r = 0; r < 4; r++) {
                    int curRow = this.tradingHallDashboardScrollRow + r;
                    for (int c = 0; c < 2; c++) {
                        int stallIdx = curRow * 2 + c;
                        if (stallIdx < 14) {
                            int cardX = panelX + 10 + c * 98;
                            int cardY = panelY + 38 + r * 46;
                            if (insideRect(event.x(), event.y(), cardX, cardY, 94, 42)) {
                                this.menu.setActiveTradingStallIndex(stallIdx);
                                this.tradingHallScrollRow = 0;
                                ClientPacketDistributor.sendToServer(new TerminalSelectStallPayload(this.menu.containerId, stallIdx));
                                return true;
                            }
                        }
                    }
                }
                // Scrollbar click on Dashboard (panelX + 208, panelY + 38, 8, 180)
                if (insideRect(event.x(), event.y(), panelX + 208, panelY + 38, 8, 180)) {
                    float relY = (float) (event.y() - (panelY + 38)) / 180.0F;
                    this.tradingHallDashboardScrollRow = Mth.clamp(Math.round(relY * 3.0F), 0, 3);
                    return true;
                }
            } else if (activeStall == 13) {
                // Piglin Barter Stall (#14) View
                // Back button [ ◀ Stalls ]
                if (insideRect(event.x(), event.y(), panelX + 8, panelY + 6, 64, 14)) {
                    this.menu.setActiveTradingStallIndex(-1);
                    this.tradingHallScrollRow = 0;
                    ClientPacketDistributor.sendToServer(new TerminalSelectStallPayload(this.menu.containerId, -1));
                    return true;
                }

                // Eject button (panelX + 82, panelY + 44, 56, 14)
                if (insideRect(event.x(), event.y(), panelX + 82, panelY + 44, 56, 14)) {
                    if (!this.menu.getVillagerPodContainer().getItem(13 * 2).isEmpty()) {
                        ClientPacketDistributor.sendToServer(new TerminalExtractVillagerPayload(this.menu.containerId));
                        return true;
                    }
                }

                // Barter 1x Button: panelX + 10, panelY + 126, 200, 22
                if (insideRect(event.x(), event.y(), panelX + 10, panelY + 126, 200, 22)) {
                    ItemStack gold = new ItemStack(Items.GOLD_INGOT);
                    long totalGold = this.menu.countStoredItems(gold) + this.menu.countPlayerInvItems(gold);
                    boolean hasPiglin = TerminalMenu.isCapsuleAllowedInStall(this.menu.getVillagerPodContainer().getItem(13 * 2), 13) || "Piglin Barterer".equals(this.menu.getSyncedVillagerProfession());
                    boolean linked = this.menu.isSyncedVillagerStationLinked() || TerminalMenu.isWorkstationAllowedInStall(this.menu.getVillagerPodContainer().getItem(13 * 2 + 1), 13);
                    if (hasPiglin && linked && totalGold >= 1) {
                        ClientPacketDistributor.sendToServer(new TerminalPiglinBarterPayload(this.menu.containerId, 1));
                    }
                    return true;
                }

                // Barter 10x Button: panelX + 10, panelY + 154, 200, 22
                if (insideRect(event.x(), event.y(), panelX + 10, panelY + 154, 200, 22)) {
                    ItemStack gold = new ItemStack(Items.GOLD_INGOT);
                    long totalGold = this.menu.countStoredItems(gold) + this.menu.countPlayerInvItems(gold);
                    boolean hasPiglin = TerminalMenu.isCapsuleAllowedInStall(this.menu.getVillagerPodContainer().getItem(13 * 2), 13) || "Piglin Barterer".equals(this.menu.getSyncedVillagerProfession());
                    boolean linked = this.menu.isSyncedVillagerStationLinked() || TerminalMenu.isWorkstationAllowedInStall(this.menu.getVillagerPodContainer().getItem(13 * 2 + 1), 13);
                    if (hasPiglin && linked && totalGold >= 1) {
                        int tradeAmount = (int) Math.min(10, totalGold);
                        ClientPacketDistributor.sendToServer(new TerminalPiglinBarterPayload(this.menu.containerId, tradeAmount));
                    }
                    return true;
                }
            } else {
                // Villager Stall View (Stalls 0..12)
                // Modular Back Button [ ◀ Stalls ]
                if (insideRect(event.x(), event.y(), panelX + 8, panelY + 6, 64, 14)) {
                    this.menu.setActiveTradingStallIndex(-1);
                    this.tradingHallScrollRow = 0;
                    ClientPacketDistributor.sendToServer(new TerminalSelectStallPayload(this.menu.containerId, -1));
                    return true;
                }

                // Eject button (panelX + 82, panelY + 44, 56, 14)
                if (insideRect(event.x(), event.y(), panelX + 82, panelY + 44, 56, 14)) {
                    if (!this.menu.getVillagerPodContainer().getItem(activeStall * 2).isEmpty()) {
                        ClientPacketDistributor.sendToServer(new TerminalExtractVillagerPayload(this.menu.containerId));
                        return true;
                    }
                }

                // Scrollbar click: panelX + 208, panelY + 94, 8, 124
                if (insideRect(event.x(), event.y(), panelX + 208, panelY + 94, 8, 124)) {
                    int totalOffers = this.menu.getSyncedTradeOffers().size();
                    int scrollable = Math.max(0, totalOffers - 4);
                    if (scrollable > 0) {
                        float relY = (float) (event.y() - (panelY + 94)) / 124.0F;
                        this.tradingHallScrollRow = Mth.clamp(Math.round(relY * scrollable), 0, scrollable);
                        return true;
                    }
                }

                // Trade buttons in offers list
                var offers = this.menu.getSyncedTradeOffers();
                int totalOffers = offers.size();
                int start = this.tradingHallScrollRow;
                int count = Math.min(4, totalOffers - start);
                for (int i = 0; i < count; i++) {
                    int offerIndex = start + i;
                    int cardY = panelY + 94 + i * 31;
                    int tradeBtnX = panelX + 148;
                    int tradeBtnY = cardY + 5;
                    if (insideRect(event.x(), event.y(), tradeBtnX, tradeBtnY, 52, 20)) {
                        var offer = offers.get(offerIndex);
                        if (!offer.outOfStock() && this.menu.canAffordTrade(offer)) {
                            ClientPacketDistributor.sendToServer(new TerminalTradePayload(this.menu.containerId, offerIndex));
                        }
                        return true;
                    }
                }
            }
        }

        // 1. Sort Button Click (x: 196, y: 3, w: 28, h: 16)
        if (event.button() == 0 && insideSortButton(event.x(), event.y())) {
            this.currentSort = this.currentSort.next();
            updateFilteredEntries();
            return true;
        }

        // 1.2 Clear Crafting Grid Button Click
        if (event.button() == 0 && insideClearGridButton(event.x(), event.y())) {
            ClientPacketDistributor.sendToServer(new TerminalClearGridPayload(this.menu.containerId));
            return true;
        }

        // 1.3 View Filter Button Click
        if (event.button() == 0 && insideFilterButton(event.x(), event.y())) {
            this.currentFilter = this.currentFilter.next();
            updateFilteredEntries();
            return true;
        }

        // 1.4 Magnet Pickup Toggle Button Click
        boolean hasMag = this.menu.isBlock() ? this.menu.hasUpgrade(UpgradeType.BLOCK_MAGNET) : this.menu.hasUpgrade(UpgradeType.MAGNET);
        if (event.button() == 0 && hasMag && insideMagnetButton(event.x(), event.y())) {
            int nextMode = this.menu.isBlock()
                    ? (this.menu.getBlockMagnetMode() + 1) % 2
                    : (this.menu.getMagnetMode() + 1) % 3;
            this.menu.setMagnetMode(nextMode);
            ClientPacketDistributor.sendToServer(new TerminalMagnetTogglePayload(this.menu.containerId, nextMode));
            return true;
        }

        // 1.5 Craft Multiplier Rolling Button Click
        if (event.button() == 0 && insideCraftMultiplierButton(event.x(), event.y())) {
            int nextMult = this.menu.getNextCraftMultiplier();
            this.menu.setCraftMultiplier(nextMult);
            ClientPacketDistributor.sendToServer(new TerminalCraftMultiplierPayload(this.menu.containerId, nextMult));
            return true;
        }

        // 2. Right Rail: Manual / Help Button, Workstations Radio Button & Height Toggle Button
        if (event.button() == 0 && insideManualHelpButton(event.x(), event.y())) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            GuidebookScreen.open(this);
            return true;
        }

        if (event.button() == 0 && insideWorkstationsRadioButton(event.x(), event.y())) {
            if (this.menu.isWorkstationPanelOpen() && (this.menu.getActiveRightFarmType() != null || this.rightDashboardTab == RightDashboardTab.FARM_MODULES)) {
                this.rightDashboardTab = RightDashboardTab.WORKSTATIONS;
                this.menu.selectModule(ModuleType.NONE);
                ClientPacketDistributor.sendToServer(new TerminalModulePayload(this.menu.containerId, 0));
            } else {
                this.rightDashboardTab = RightDashboardTab.WORKSTATIONS;
                this.menu.toggleWorkstationPanel();
                ClientPacketDistributor.sendToServer(new TerminalModulePayload(this.menu.containerId, -1));
            }
            return true;
        }

        if (event.button() == 0 && insideHeightButton(event.x(), event.y())) {
            TerminalHeight next = this.menu.getTerminalHeight().next();
            ClientPacketDistributor.sendToServer(new TerminalHeightPayload(this.menu.containerId, next.ordinal()));
            return true;
        }

        if (event.button() == 0 && !this.menu.isMekSuitTerminal() && insideRobotsButton(event.x(), event.y())) {
            playButtonSound();
            LeftPanel next = (this.menu.getActiveLeftPanel() == LeftPanel.ROBOTS) ? LeftPanel.NONE : LeftPanel.ROBOTS;
            this.menu.setActiveLeftPanel(next);
            ClientPacketDistributor.sendToServer(new TerminalToggleLeftPanelPayload(this.menu.containerId, next.ordinal()));
            return true;
        }

        if (event.button() == 0 && insideSquadButton(event.x(), event.y())) {
            playButtonSound();
            LeftPanel next = (this.menu.getActiveLeftPanel() == LeftPanel.SQUAD) ? LeftPanel.NONE : LeftPanel.SQUAD;
            this.menu.setActiveLeftPanel(next);
            ClientPacketDistributor.sendToServer(new TerminalToggleLeftPanelPayload(this.menu.containerId, next.ordinal()));
            return true;
        }

        if (event.button() == 0 && insideSecurityButton(event.x(), event.y())) {
            playButtonSound();
            LeftPanel next = (this.menu.getActiveLeftPanel() == LeftPanel.SECURITY) ? LeftPanel.NONE : LeftPanel.SECURITY;
            this.menu.setActiveLeftPanel(next);
            ClientPacketDistributor.sendToServer(new TerminalToggleLeftPanelPayload(this.menu.containerId, next.ordinal()));
            return true;
        }

        // 2.0 Return to Farm Modules Dashboard Button [ ◀ Farm Modules ] (when inside active right-panel farm module)
        if (this.menu.isWorkstationPanelOpen() && this.menu.getActiveRightFarmType() != null && event.button() == 0) {
            int panelX = getRightPanelX();
            int panelY = this.topPos;
            if (insideRect(event.x(), event.y(), panelX + 8, panelY + 22, 84, 13)) {
                this.menu.openRightFarmStation(null);
                this.rightDashboardTab = RightDashboardTab.FARM_MODULES;
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalSelectFarmPayload(this.menu.containerId, -1));
                return true;
            }
        }

        // 2.1 Return to Dashboard Button [ ◀ Modules ] (when workstation panel is open and inside an active module)
        if (this.menu.isWorkstationPanelOpen() && this.menu.getActiveModule() != ModuleType.NONE && event.button() == 0) {
            int panelX = getRightPanelX();
            int panelY = this.topPos;
            if (insideRect(event.x(), event.y(), panelX + 8, panelY + 22, 60, 13)) {
                this.menu.selectModule(ModuleType.NONE);
                this.rightDashboardTab = RightDashboardTab.WORKSTATIONS;
                ClientPacketDistributor.sendToServer(new TerminalModulePayload(this.menu.containerId, 0));
                return true;
            }
        }

        // 2.2 Workstations / Farm Modules Dashboard Selection (when workstation panel is open on dashboard)
        if (this.menu.isWorkstationPanelOpen() && this.menu.getActiveModule() == ModuleType.NONE && this.menu.getActiveRightFarmType() == null && event.button() == 0) {
            int panelX = getRightPanelX();
            int panelY = this.topPos;

            // Header Tab Switching: [ Workstations ] vs [ Farm Modules ]
            if (insideRect(event.x(), event.y(), panelX + 10, panelY + 6, 98, 16)) {
                this.rightDashboardTab = RightDashboardTab.WORKSTATIONS;
                return true;
            }
            if (insideRect(event.x(), event.y(), panelX + 112, panelY + 6, 98, 16)) {
                this.rightDashboardTab = RightDashboardTab.FARM_MODULES;
                return true;
            }

            if (this.rightDashboardTab == RightDashboardTab.WORKSTATIONS) {
                ModuleType[] modules = {
                        ModuleType.SMELTER, ModuleType.BREWING,
                        ModuleType.ANVIL, ModuleType.STONECUTTER,
                        ModuleType.ENCHANTING, ModuleType.AUTOCRAFTING,
                        ModuleType.CARTOGRAPHY, ModuleType.GRINDSTONE,
                        ModuleType.SMITHING
                };
                for (int i = 0; i < modules.length; i++) {
                    int col = i % 2;
                    int row = i / 2;
                    int cardX = panelX + 10 + col * 102;
                    int cardY = panelY + 40 + row * 40;
                    if (insideRect(event.x(), event.y(), cardX, cardY, 98, 37)) {
                        ModuleType mod = modules[i];
                        if (this.menu.hasUpgrade(mod.getRequiredUpgrade())) {
                            this.menu.selectModule(mod);
                            ClientPacketDistributor.sendToServer(new TerminalModulePayload(this.menu.containerId, mod.ordinal()));
                            return true;
                        }
                    }
                }
            } else if (this.rightDashboardTab == RightDashboardTab.FARM_MODULES) {
                // Scrollbar click
                if (insideRect(event.x(), event.y(), panelX + 209, panelY + 40, 5, 168)) {
                    this.isDraggingFarmScrollbar = true;
                    int totalStations = FarmType.values().length;
                    int maxScroll = Math.max(1, (totalStations + 1) / 2 - 4);
                    int thumbH = Math.max(20, (int) (168 * (4.0f / ((totalStations + 1) / 2.0f))));
                    float pct = Mth.clamp(((float) event.y() - (panelY + 40) - (thumbH / 2.0F)) / (168 - thumbH), 0.0F, 1.0F);
                    this.farmModulesScrollRow = Math.round(pct * maxScroll);
                    return true;
                }

                // Farm Module Cards click
                int startRow = this.farmModulesScrollRow;
                FarmType[] allStations = FarmType.values();
                for (int r = 0; r < 4; r++) {
                    int rowIdx = startRow + r;
                    for (int c = 0; c < 2; c++) {
                        int stationIdx = rowIdx * 2 + c;
                        if (stationIdx >= allStations.length) break;

                        int cardX = panelX + 10 + c * 98;
                        int cardY = panelY + 40 + r * 42;
                        if (insideRect(event.x(), event.y(), cardX, cardY, 95, 38)) {
                            FarmType ft = allStations[stationIdx];
                            tryInsertFarmChip(ft);
                            return true;
                        }
                    }
                }
            }
        }

        // 3. Anvil Name Box Direct Click
        if (this.menu.getActiveModule() == ModuleType.ANVIL && this.anvilNameBox != null && this.anvilNameBox.isVisible()) {
            if (event.x() >= this.anvilNameBox.getX() && event.x() < this.anvilNameBox.getX() + this.anvilNameBox.getWidth()
                    && event.y() >= this.anvilNameBox.getY() && event.y() < this.anvilNameBox.getY() + this.anvilNameBox.getHeight()) {
                this.anvilNameBox.setFocused(true);
                this.setFocused(this.anvilNameBox);
                return this.anvilNameBox.mouseClicked(event, doubleClick);
            }
        }

        // 4. Stonecutter Recipe Click & Scroll
        if (this.menu.getActiveModule() == ModuleType.STONECUTTER && event.button() == 0) {
            int recipeIdx = getHoveredStonecutterRecipe(event.x(), event.y());
            if (recipeIdx >= 0) {
                ClientPacketDistributor.sendToServer(new TerminalStonecutterSelectPayload(this.menu.containerId, recipeIdx));
                return true;
            }
            if (insideStonecutterScrollbar(event.x(), event.y())) {
                int total = this.menu.getStonecutterRecipeResults().size();
                int scrollableRows = Math.max(0, (total + 4 - 1) / 4 - 3);
                this.stonecutterScrolling = scrollableRows > 0;
                if (this.stonecutterScrolling) {
                    int trackY = this.topPos + 37;
                    int trackH = 54 - 15;
                    this.stonecutterScrollOffs = Mth.clamp(((float) event.y() - trackY - 7.5F) / (float) trackH, 0.0F, 1.0F);
                    this.stonecutterStartIndex = Math.round(this.stonecutterScrollOffs * scrollableRows) * 4;
                }
                return true;
            }
        }

        // 4. Enchanting Offer Click
        if (this.menu.getActiveModule() == ModuleType.ENCHANTING && event.button() == 0) {
            int offerIdx = getHoveredEnchantmentOffer(event.x(), event.y());
            if (offerIdx >= 0) {
                ClientPacketDistributor.sendToServer(new TerminalEnchantPayload(this.menu.containerId, offerIdx));
                return true;
            }
        }

        // 5. Autocrafting Side Panel Actions
        if (this.menu.getActiveModule() == ModuleType.AUTOCRAFTING && event.button() == 0) {
            int panelX = getRightPanelX();
            if (event.x() >= panelX && event.x() < panelX + 220) {
                // Target slot click (centered at panelX + 110: outer 20x20 at panelX + 100, topPos + 26)
                if (insideRect(event.x(), event.y(), panelX + 100, this.topPos + 26, 20, 20)) {
                    ItemStack carried = this.menu.getCarried();
                    ItemStack currentTarget = this.menu.getSelectedAutocraftTarget();
                    if (currentTarget.isEmpty()) currentTarget = this.selectedAutocraftTarget;

                    if (!carried.isEmpty()) {
                        this.selectedAutocraftTarget = carried.copyWithCount(1);
                        this.autocraftCount = 1;
                        this.autocraftScrollRow = 0;
                        ClientPacketDistributor.sendToServer(new TerminalAutocraftSelectPayload(this.menu.containerId, this.selectedAutocraftTarget));
                        return true;
                    } else if (!currentTarget.isEmpty()) {
                        this.selectedAutocraftTarget = ItemStack.EMPTY;
                        this.autocraftCount = 1;
                        this.autocraftScrollRow = 0;
                        ClientPacketDistributor.sendToServer(new TerminalAutocraftSelectPayload(this.menu.containerId, ItemStack.EMPTY));
                        return true;
                    } else {
                        ItemStack gridRes = this.menu.getCraftingResult();
                        if (!gridRes.isEmpty()) {
                            this.selectedAutocraftTarget = gridRes.copyWithCount(1);
                            this.autocraftCount = 1;
                            this.autocraftScrollRow = 0;
                            ClientPacketDistributor.sendToServer(new TerminalAutocraftSelectPayload(this.menu.containerId, this.selectedAutocraftTarget));
                            return true;
                        }
                    }
                }

                // "Set From 3x3 Grid" Button Click (panelX + 20, topPos + 54, 180, 14)
                if (insideRect(event.x(), event.y(), panelX + 20, this.topPos + 54, 180, 14)) {
                    ItemStack gridRes = this.menu.getCraftingResult();
                    if (!gridRes.isEmpty()) {
                        this.selectedAutocraftTarget = gridRes.copyWithCount(1);
                        this.autocraftCount = 1;
                        this.autocraftScrollRow = 0;
                        ClientPacketDistributor.sendToServer(new TerminalAutocraftSelectPayload(this.menu.containerId, this.selectedAutocraftTarget));
                        return true;
                    }
                }

                // Scrollbar click/drag on Required Ingredients (panelX + 196 to panelX + 206, topPos + 110 to topPos + 178)
                if (event.x() >= panelX + 194 && event.x() <= panelX + 208 && event.y() >= this.topPos + 110 && event.y() <= this.topPos + 178) {
                    int scrollableRows = Math.max(0, this.autocraftTotalIngredients - 4);
                    if (scrollableRows > 0) {
                        float relY = (float) (event.y() - (this.topPos + 110)) / 68.0F;
                        this.autocraftScrollRow = Mth.clamp(Math.round(relY * scrollableRows), 0, scrollableRows);
                        return true;
                    }
                }

                int btnY = this.topPos + 72;
                // Count +/- buttons
                if (insideRect(event.x(), event.y(), panelX + 14, btnY, 20, 14)) {
                    autocraftCount = Math.max(1, autocraftCount - 64);
                    this.menu.setAutocraftCount(autocraftCount);
                    ClientPacketDistributor.sendToServer(new TerminalAutocraftCountPayload(this.menu.containerId, autocraftCount));
                    return true;
                } else if (insideRect(event.x(), event.y(), panelX + 38, btnY, 18, 14)) {
                    autocraftCount = Math.max(1, autocraftCount - 10);
                    this.menu.setAutocraftCount(autocraftCount);
                    ClientPacketDistributor.sendToServer(new TerminalAutocraftCountPayload(this.menu.containerId, autocraftCount));
                    return true;
                } else if (insideRect(event.x(), event.y(), panelX + 60, btnY, 16, 14)) {
                    autocraftCount = Math.max(1, autocraftCount - 1);
                    this.menu.setAutocraftCount(autocraftCount);
                    ClientPacketDistributor.sendToServer(new TerminalAutocraftCountPayload(this.menu.containerId, autocraftCount));
                    return true;
                } else if (insideRect(event.x(), event.y(), panelX + 144, btnY, 16, 14)) {
                    autocraftCount = Math.min(10000, autocraftCount + 1);
                    this.menu.setAutocraftCount(autocraftCount);
                    ClientPacketDistributor.sendToServer(new TerminalAutocraftCountPayload(this.menu.containerId, autocraftCount));
                    return true;
                } else if (insideRect(event.x(), event.y(), panelX + 164, btnY, 18, 14)) {
                    autocraftCount = Math.min(10000, autocraftCount + 10);
                    this.menu.setAutocraftCount(autocraftCount);
                    ClientPacketDistributor.sendToServer(new TerminalAutocraftCountPayload(this.menu.containerId, autocraftCount));
                    return true;
                } else if (insideRect(event.x(), event.y(), panelX + 186, btnY, 20, 14)) {
                    autocraftCount = Math.min(10000, autocraftCount + 64);
                    this.menu.setAutocraftCount(autocraftCount);
                    ClientPacketDistributor.sendToServer(new TerminalAutocraftCountPayload(this.menu.containerId, autocraftCount));
                    return true;
                }

                // Dedicated Craft Button (panelX + 10, topPos + 214, 200x24)
                if (insideRect(event.x(), event.y(), panelX + 10, this.topPos + 214, 200, 24)) {
                    ItemStack target = this.menu.getSelectedAutocraftTarget();
                    if (target.isEmpty()) target = this.selectedAutocraftTarget;
                    if (!target.isEmpty()) {
                        var check = this.menu.checkAutocraftMaterials(target, autocraftCount);
                        if (check.canCraft()) {
                            ClientPacketDistributor.sendToServer(new TerminalAutocraftPayload(this.menu.containerId, target, autocraftCount));
                            this.autocraftCount = 1;
                            this.menu.setAutocraftCount(1);
                            ClientPacketDistributor.sendToServer(new TerminalAutocraftCountPayload(this.menu.containerId, 1));
                            return true;
                        }
                    }
                }
            }
        }

        // 6. Scrollbar Click
        if (event.button() == 0 && insideScrollbar(event.x(), event.y())) {
            this.scrolling = this.canScroll();
            if (this.scrolling) {
                int trackY = this.topPos + 22;
                int trackH = (this.menu.getVisibleRows() * 18) - 15;
                this.scrollOffs = Mth.clamp(((float) event.y() - trackY - 7.5F) / (float) trackH, 0.0F, 1.0F);
                int maxScroll = getMaxFilteredScrollRows();
                int targetRow = Math.round(this.scrollOffs * maxScroll);
                updateScrollRow(targetRow);
            }
            return true;
        }

        // 7. Storage Grid Viewport Slot Click (x: 24, y: 22, w: 162, h: 90)
        if (insideViewport(event.x(), event.y())) {
            if ((!this.menu.hasInsertedDrive() && !this.menu.hasAnyStorageDrive()) || !this.menu.hasPower()) {
                return true;
            }

            int clickType = hasShiftDown() ? 1 : 0;
            ItemStack carried = this.menu.getCarried();

            int col = (int) (event.x() - (this.leftPos + 5)) / 18;
            int row = (int) (event.y() - (this.topPos + 22)) / 18;

            int targetServerIndex = -1;
            if (col >= 0 && col < TerminalMenu.COLUMNS && row >= 0 && row < this.menu.getVisibleRows()) {
                int displayIndex = this.menu.getScrollRow() * TerminalMenu.COLUMNS + (row * TerminalMenu.COLUMNS + col);
                if (displayIndex < filteredEntries.size()) {
                    TerminalMenu.StoredEntry entry = filteredEntries.get(displayIndex);
                    targetServerIndex = this.menu.getActiveEntries().indexOf(entry);
                } else if (displayIndex < this.menu.getTotalStorageCapacity()) {
                    targetServerIndex = this.menu.getActiveEntries().size();
                }
            }

            // Quick deposit or interact anywhere in viewport if cursor is holding items
            if (!carried.isEmpty()) {
                ClientPacketDistributor.sendToServer(
                        new TerminalSlotClickPayload(this.menu.containerId, targetServerIndex, event.button(), clickType)
                );
                return true;
            }

            if (col >= 0 && col < TerminalMenu.COLUMNS && row >= 0 && row < this.menu.getVisibleRows()) {
                int displayIndex = this.menu.getScrollRow() * TerminalMenu.COLUMNS + (row * TerminalMenu.COLUMNS + col);

                if (displayIndex < filteredEntries.size()) {
                    TerminalMenu.StoredEntry entry = filteredEntries.get(displayIndex);

                    // If module is autocrafting, select item for autocrafting and sync with server
                    if (this.menu.getActiveModule() == ModuleType.AUTOCRAFTING && !entry.isFluid) {
                        this.selectedAutocraftTarget = entry.itemPrototype.copy();
                        this.autocraftCount = 1;
                        this.autocraftScrollRow = 0;
                        ClientPacketDistributor.sendToServer(new TerminalAutocraftSelectPayload(this.menu.containerId, this.selectedAutocraftTarget));
                        return true;
                    }

                    int serverIndex = this.menu.getActiveEntries().indexOf(entry);
                    if (serverIndex >= 0) {
                        ClientPacketDistributor.sendToServer(
                                new TerminalSlotClickPayload(this.menu.containerId, serverIndex, event.button(), clickType)
                        );
                        return true;
                    }
                } else if (displayIndex < this.menu.getTotalStorageCapacity()) {
                    int serverIndex = this.menu.getActiveEntries().size();
                    ClientPacketDistributor.sendToServer(
                            new TerminalSlotClickPayload(this.menu.containerId, serverIndex, event.button(), clickType)
                    );
                    return true;
                }
            }
            return true;
        }

        return super.mouseClicked(event, doubleClick);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop) {
        boolean inLeftTabs = mouseX >= guiLeft - SIDE_TAB_WIDTH && mouseX < guiLeft
                && mouseY >= guiTop + 18 && mouseY < guiTop + (this.menu.isMekSuitTerminal() ? 188 : 168);
        boolean inMekRail = false;
        if (isMekSuitRailVisible()) {
            Rect2i rail = getMekSuitRailBounds();
            inMekRail = mouseX >= rail.getX() && mouseX < rail.getX() + rail.getWidth()
                    && mouseY >= rail.getY() && mouseY < rail.getY() + rail.getHeight();
        }
        boolean inRightTabs = mouseX >= guiLeft + CHASSIS_WIDTH && mouseX < guiLeft + CHASSIS_WIDTH + SIDE_TAB_WIDTH
                && mouseY >= guiTop + 1 && mouseY < guiTop + 146;
        boolean inLeftPanel = this.menu.getActiveLeftPanel() != LeftPanel.NONE
                && mouseX >= getLeftPanelX() && mouseX < getLeftPanelX() + SIDE_PANEL_WIDTH
                && mouseY >= guiTop && mouseY < guiTop + getCurrentScreenHeight();
        boolean inRightPanel = this.menu.isWorkstationPanelOpen()
                && mouseX >= getRightPanelX() && mouseX < getRightPanelX() + SIDE_PANEL_WIDTH
                && mouseY >= guiTop && mouseY < guiTop + getCurrentScreenHeight();
        if (inLeftTabs || inMekRail || inRightTabs || inLeftPanel || inRightPanel) {
            return false;
        }
        return super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0) {
            this.scrolling = false;
            this.stonecutterScrolling = false;
            this.isDraggingFarmScrollbar = false;
            this.mekSuitRailScrolling = false;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.mekSuitRailScrolling && isMekSuitRailVisible() && this.minecraft != null && this.minecraft.player != null) {
            Rect2i railBounds = getMekSuitRailBounds();
            com.cosmicchew.terminalmod.item.MekSuitUpgradeData data =
                    com.cosmicchew.terminalmod.item.AioMekArmorItem.getAggregatedSuitUpgrades(this.minecraft.player);
            updateMekSuitRailScrollFromDrag(event.y(), railBounds, data);
            return true;
        }
        if (this.isDraggingFarmScrollbar) {
            int trackY = this.topPos + 40;
            int totalStations = FarmType.values().length;
            int maxScroll = Math.max(1, (totalStations + 1) / 2 - 4);
            int thumbH = Math.max(20, (int) (168 * (4.0f / ((totalStations + 1) / 2.0f))));
            int trackH = 168 - thumbH;
            float pct = Mth.clamp(((float) event.y() - trackY - (thumbH / 2.0F)) / (float) trackH, 0.0F, 1.0F);
            this.farmModulesScrollRow = Math.round(pct * maxScroll);
            return true;
        }
        if (this.stonecutterScrolling) {
            int total = this.menu.getStonecutterRecipeResults().size();
            int scrollableRows = Math.max(0, (total + 4 - 1) / 4 - 3);
            if (scrollableRows > 0) {
                int trackY = this.topPos + 37;
                int trackH = 54 - 15;
                this.stonecutterScrollOffs = Mth.clamp(((float) event.y() - trackY - 7.5F) / (float) trackH, 0.0F, 1.0F);
                this.stonecutterStartIndex = Math.round(this.stonecutterScrollOffs * scrollableRows) * 4;
                return true;
            }
        }

        if (this.scrolling && this.canScroll()) {
            int trackY = this.topPos + 22;
            int trackH = (this.menu.getVisibleRows() * 18) - 15;
            this.scrollOffs = Mth.clamp(((float) event.y() - trackY - 7.5F) / (float) trackH, 0.0F, 1.0F);
            int maxScroll = getMaxFilteredScrollRows();
            int targetRow = Math.round(this.scrollOffs * maxScroll);
            updateScrollRow(targetRow);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    private boolean insideRanchSocket(double mouseX, double mouseY) {
        int rsx = this.leftPos - 20;
        int rsy = this.topPos + 87;
        return mouseX >= rsx && mouseX < rsx + 18 && mouseY >= rsy && mouseY < rsy + 18;
    }

    private boolean insideMobGrindSocket(double mouseX, double mouseY) {
        int msx = this.leftPos - 20;
        int msy = this.topPos + 109;
        return mouseX >= msx && mouseX < msx + 18 && mouseY >= msy && mouseY < msy + 18;
    }

    private boolean insideJeiSyncButton(double mouseX, double mouseY) {
        return insideRect(mouseX, mouseY, this.leftPos - 20, this.topPos + 151, 18, 14);
    }

    private boolean insideScrollbar(double mouseX, double mouseY) {
        int x = this.leftPos + 168 + STORAGE_EXTRA_WIDTH;
        int y = this.topPos + 22;
        int h = this.menu.getVisibleRows() * 18;
        return mouseX >= x && mouseX < x + 8 && mouseY >= y && mouseY < y + h;
    }

    private boolean insideViewport(double mouseX, double mouseY) {
        int x = this.leftPos + 5;
        int y = this.topPos + 22;
        int h = this.menu.getVisibleRows() * 18;
        return mouseX >= x && mouseX < x + (TerminalMenu.COLUMNS * 18) && mouseY >= y && mouseY < y + h;
    }

    private boolean insideSortButton(double mouseX, double mouseY) {
        int x = this.leftPos - 20;
        int y = this.topPos + 132;
        return mouseX >= x && mouseX < x + 18 && mouseY >= y && mouseY < y + 16;
    }

    private boolean insideClearGridButton(double mouseX, double mouseY) {
        int x = this.leftPos + 57 + MIDDLE_SECTION_OFFSET_X;
        int y = this.topPos + 109 + getOffsetY();
        return mouseX >= x && mouseX < x + 12 && mouseY >= y && mouseY < y + 11;
    }

    private boolean insideFilterButton(double mouseX, double mouseY) {
        int x = this.leftPos + 57 + MIDDLE_SECTION_OFFSET_X;
        int y = this.topPos + 122 + getOffsetY();
        return mouseX >= x && mouseX < x + 12 && mouseY >= y && mouseY < y + 11;
    }

    private boolean insideHelpButton(double mouseX, double mouseY) {
        int x = this.leftPos + 57 + MIDDLE_SECTION_OFFSET_X;
        int y = this.topPos + 135 + getOffsetY();
        return mouseX >= x && mouseX < x + 12 && mouseY >= y && mouseY < y + 11;
    }

    private boolean insideMagnetButton(double mouseX, double mouseY) {
        int x = this.leftPos + 57 + MIDDLE_SECTION_OFFSET_X;
        int y = this.topPos + 148 + getOffsetY();
        return mouseX >= x && mouseX < x + 12 && mouseY >= y && mouseY < y + 11;
    }

    private boolean insideCraftMultiplierButton(double mouseX, double mouseY) {
        int x = this.leftPos + 143 + MIDDLE_SECTION_OFFSET_X;
        int y = this.topPos + 144 + getOffsetY();
        return mouseX >= x && mouseX < x + 28 && mouseY >= y && mouseY < y + 13;
    }

    private boolean insideRect(double mouseX, double mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    private int getHoveredStonecutterRecipe(double mouseX, double mouseY) {
        int panelX = getRightPanelX();
        int panelY = this.topPos;
        List<ItemStack> recipes = this.menu.getStonecutterRecipeResults();
        for (int i = 0; i < 12; i++) {
            int col = i % 4;
            int row = i / 4;
            int slotX = panelX + 46 + col * 16;
            int slotY = panelY + 39 + row * 18;
            int actualIdx = stonecutterStartIndex + i;
            if (actualIdx < recipes.size()) {
                if (mouseX >= slotX && mouseX < slotX + 16 && mouseY >= slotY && mouseY < slotY + 18) {
                    return actualIdx;
                }
            }
        }
        return -1;
    }

    private boolean insideStonecutterScrollbar(double mouseX, double mouseY) {
        int panelX = getRightPanelX();
        int panelY = this.topPos;
        return mouseX >= panelX + 112 && mouseX < panelX + 124 && mouseY >= panelY + 37 && mouseY < panelY + 91;
    }

    private int getHoveredEnchantmentOffer(double mouseX, double mouseY) {
        int panelX = getRightPanelX();
        int panelY = this.topPos;
        for (int i = 0; i < 3; i++) {
            int slotX = panelX + 58;
            int slotY = panelY + 42 + i * 19;
            if (mouseX >= slotX && mouseX < slotX + 108 && mouseY >= slotY && mouseY < slotY + 19) {
                return i;
            }
        }
        return -1;
    }

    private boolean hasShiftDown() {
        var window = Minecraft.getInstance().getWindow();
        return com.mojang.blaze3d.platform.InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_SHIFT)
                || com.mojang.blaze3d.platform.InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_SHIFT);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (this.searchBox != null && this.searchBox.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                this.searchBox.setFocused(false);
                return true;
            }
            if (this.searchBox.keyPressed(event)) {
                return true;
            }
            // Give search bar exclusive priority so typing 'e' or other inventory keys never closes the GUI!
            return true;
        }

        if (this.anvilNameBox != null && this.anvilNameBox.isVisible() && this.anvilNameBox.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                this.anvilNameBox.setFocused(false);
                return true;
            }
            if (this.anvilNameBox.keyPressed(event)) {
                return true;
            }
            return true;
        }

        if (KeyBindings.OPEN_TERMINAL_KEY.matches(event)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    protected boolean checkHotbarKeyPressed(KeyEvent event) {
        if (this.searchBox != null && this.searchBox.isFocused()) {
            return false;
        }
        if (this.anvilNameBox != null && this.anvilNameBox.isFocused()) {
            return false;
        }
        return super.checkHotbarKeyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (this.searchBox != null && this.searchBox.isFocused() && this.searchBox.charTyped(event)) {
            return true;
        }
        if (this.anvilNameBox != null && this.anvilNameBox.isVisible() && this.anvilNameBox.isFocused() && this.anvilNameBox.charTyped(event)) {
            return true;
        }
        return super.charTyped(event);
    }

    private void drawBoxOutline(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + 1, color);
        graphics.fill(x, y + h - 1, x + w, y + h, color);
        graphics.fill(x, y + 1, x + 1, y + h - 1, color);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    private void drawGroove(GuiGraphicsExtractor graphics, int x, int y, int w) {
        graphics.fill(x, y, x + w, y + 1, 0xFF3A4450);
        graphics.fill(x, y + 1, x + w, y + 2, 0xFF5A6674);
    }

    private void drawMicrochipIcon(GuiGraphicsExtractor graphics, int x, int y, boolean selected) {
        int bodyColor = selected ? 0xFF0D1217 : 0xFF141C24;
        int pinColor = selected ? 0xFF00E5FF : 0xFFD4AC0D;
        int dieColor = selected ? 0xFF00B4D8 : 0xFF5D6D7E;
        // Pins (top & bottom)
        graphics.fill(x + 2, y, x + 4, y + 2, pinColor);
        graphics.fill(x + 5, y, x + 7, y + 2, pinColor);
        graphics.fill(x + 8, y, x + 10, y + 2, pinColor);
        graphics.fill(x + 2, y + 10, x + 4, y + 12, pinColor);
        graphics.fill(x + 5, y + 10, x + 7, y + 12, pinColor);
        graphics.fill(x + 8, y + 10, x + 10, y + 12, pinColor);
        // Body
        graphics.fill(x + 1, y + 2, x + 11, y + 10, bodyColor);
        // Silicon Die Center
        graphics.fill(x + 3, y + 4, x + 9, y + 8, dieColor);
        // Chip notch
        graphics.fill(x + 2, y + 3, x + 3, y + 4, 0xFFFFFFFF);
    }

    private boolean insideUpgradesRadioButton(double mouseX, double mouseY) {
        int ubx = this.leftPos - 20;
        int uby = this.topPos + 21;
        return mouseX >= ubx && mouseX < ubx + 18 && mouseY >= uby && mouseY < uby + 18;
    }

    private boolean insideTradingHallSocket(double mouseX, double mouseY) {
        int tsx = this.leftPos - 20;
        int tsy = this.topPos + 43;
        return mouseX >= tsx && mouseX < tsx + 18 && mouseY >= tsy && mouseY < tsy + 18;
    }

    private boolean insideFarmSocket(double mouseX, double mouseY) {
        int fsx = this.leftPos - 20;
        int fsy = this.topPos + 65;
        return mouseX >= fsx && mouseX < fsx + 18 && mouseY >= fsy && mouseY < fsy + 18;
    }

    private void playButtonSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    public boolean insideManualHelpButton(double mouseX, double mouseY) {
        int hpx = this.leftPos + CHASSIS_WIDTH + 2;
        int hpy = this.topPos + 2;
        return mouseX >= hpx && mouseX < hpx + 18 && mouseY >= hpy && mouseY < hpy + 18;
    }

    public boolean insideWorkstationsRadioButton(double mouseX, double mouseY) {
        int wbx = this.leftPos + CHASSIS_WIDTH + 2;
        int wby = this.topPos + 22;
        return mouseX >= wbx && mouseX < wbx + 18 && mouseY >= wby && mouseY < wby + 18;
    }

    public boolean insideHeightButton(double mouseX, double mouseY) {
        int hbx = this.leftPos + CHASSIS_WIDTH + 2;
        int hby = this.topPos + 44;
        return mouseX >= hbx && mouseX < hbx + 18 && mouseY >= hby && mouseY < hby + 18;
    }

    public boolean insideSecurityButton(double mouseX, double mouseY) {
        int sbx = this.leftPos + CHASSIS_WIDTH + 2;
        int sby = this.topPos + 124;
        return mouseX >= sbx && mouseX < sbx + 18 && mouseY >= sby && mouseY < sby + 18;
    }

    public boolean insideRobotsButton(double mouseX, double mouseY) {
        int rbx = this.leftPos - 20;
        int rby = this.topPos + 168;
        return mouseX >= rbx && mouseX < rbx + 18 && mouseY >= rby && mouseY < rby + 18;
    }

    public boolean insideSquadButton(double mouseX, double mouseY) {
        int sbx = this.leftPos - 20;
        int sby = this.topPos + 188;
        return mouseX >= sbx && mouseX < sbx + 18 && mouseY >= sby && mouseY < sby + 18;
    }

    private static String capitalize(String str) {
        if (str == null || str.isEmpty()) return "";
        return str.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + str.substring(1).toLowerCase(java.util.Locale.ROOT);
    }

    // Clean Tech Slot Styling (Dark Recessed Tech Slots for Maximum Legibility)
    private void drawTechSlot(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFF252C34);
        graphics.fill(x, y, x + 16, y + 16, 0xFF1E242C);
        graphics.fill(x, y, x + 16, y + 1, 0xFF14181E);
        graphics.fill(x, y, x + 1, y + 16, 0xFF14181E);
        graphics.fill(x + 1, y + 15, x + 16, y + 16, 0xFF2C3540);
        graphics.fill(x + 15, y + 1, x + 16, y + 16, 0xFF2C3540);
    }

    private void drawResultSlot(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x - 2, y - 2, x + 18, y + 18, 0xFF14181E);
        graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFFD4AC0D);
        graphics.fill(x, y, x + 16, y + 16, 0xFF1E242C);
        graphics.fill(x, y, x + 16, y + 1, 0xFF9A7D0A);
        graphics.fill(x, y, x + 1, y + 16, 0xFF9A7D0A);
        graphics.fill(x + 1, y + 15, x + 16, y + 16, 0xFFFDFEFE);
        graphics.fill(x + 15, y + 1, x + 16, y + 16, 0xFFFDFEFE);
    }

    // Main Terminal Metallic Chassis Frame (Cohesive Gunmetal Tech Grey Theme)
    private void drawMainChassis(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
        int offsetY = getOffsetY();

        // Outer dark tech bezel
        graphics.fill(x + 2, y, x + w - 2, y + h, 0xFF161B22);
        graphics.fill(x, y + 2, x + w, y + h - 2, 0xFF161B22);

        // Metallic outer border
        graphics.fill(x + 3, y + 1, x + w - 3, y + h - 1, 0xFF3A4450);
        graphics.fill(x + 1, y + 3, x + w - 1, y + h - 3, 0xFF3A4450);

        // Highlight bevel (top & left)
        graphics.fill(x + 2, y + 2, x + w - 2, y + 3, 0xFF687482);
        graphics.fill(x + 2, y + 2, x + 3, y + h - 2, 0xFF687482);

        // Shadow bevel (bottom & right)
        graphics.fill(x + 2, y + h - 3, x + w - 2, y + h - 2, 0xFF252C34);
        graphics.fill(x + w - 3, y + 2, x + w - 2, y + h - 2, 0xFF252C34);

        // Main metallic grey body fill
        graphics.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFF4A5562);

        // AIO Mek Suit Workbench-inspired corner cyan tech pins
        graphics.fill(x + 3, y + 3, x + 5, y + 5, 0xFF00E5FF);
        graphics.fill(x + w - 5, y + 3, x + w - 3, y + 5, 0xFF00E5FF);
        graphics.fill(x + 3, y + h - 5, x + 5, y + h - 3, 0xFF00E5FF);
        graphics.fill(x + w - 5, y + h - 5, x + w - 3, y + h - 3, 0xFF00E5FF);

        // Section groove separators
        graphics.fill(x + 5, y + 19, x + w - 5, y + 20, 0xFF3A4450);
        graphics.fill(x + 5, y + 20, x + w - 5, y + 21, 0xFF5A6674);

        graphics.fill(x + 5, y + 96 + offsetY, x + w - 5, y + 97 + offsetY, 0xFF3A4450);
        graphics.fill(x + 5, y + 97 + offsetY, x + w - 5, y + 98 + offsetY, 0xFF5A6674);

        graphics.fill(x + 5, y + 164 + offsetY, x + w - 5, y + 165 + offsetY, 0xFF3A4450);
        graphics.fill(x + 5, y + 165 + offsetY, x + w - 5, y + 166 + offsetY, 0xFF5A6674);

        // External Left Tab Strip casing (Upgrades, Trading Hall, Farm, Sort, JEI Sync: y + 20 to y + 126)
        graphics.fill(x - SIDE_TAB_WIDTH, y + 20, x + 1, y + 126, 0xFF161B22);
        graphics.fill(x - SIDE_TAB_WIDTH + 1, y + 21, x + 1, y + 125, 0xFF3A4450);
        graphics.fill(x - SIDE_TAB_WIDTH + 2, y + 22, x + 1, y + 124, 0xFF4A5562);

        // External Right Tab Strip casing (Help button, Workstations button & Height button: y + 1 to y + 66)
        graphics.fill(x + w - 1, y + 1, x + w + SIDE_TAB_WIDTH, y + 66, 0xFF161B22);
        graphics.fill(x + w - 1, y + 2, x + w + SIDE_TAB_WIDTH - 1, y + 65, 0xFF3A4450);
        graphics.fill(x + w - 1, y + 3, x + w + SIDE_TAB_WIDTH - 2, y + 64, 0xFF4A5562);
    }

    // Clean Side Panel Chassis (192px wide, matches terminal height dynamically)
    private void drawSidePanelChassis(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
        h = getCurrentScreenHeight();

        // Outer dark tech bezel
        graphics.fill(x + 2, y, x + w - 2, y + h, 0xFF161B22);
        graphics.fill(x, y + 2, x + w, y + h - 2, 0xFF161B22);

        // Metallic outer border
        graphics.fill(x + 3, y + 1, x + w - 3, y + h - 1, 0xFF3A4450);
        graphics.fill(x + 1, y + 3, x + w - 1, y + h - 3, 0xFF3A4450);

        // Highlight bevel (top & left)
        graphics.fill(x + 2, y + 2, x + w - 2, y + 3, 0xFF687482);
        graphics.fill(x + 2, y + 2, x + 3, y + h - 2, 0xFF687482);

        // Shadow bevel (bottom & right)
        graphics.fill(x + 2, y + h - 3, x + w - 2, y + h - 2, 0xFF252C34);
        graphics.fill(x + w - 3, y + 2, x + w - 2, y + h - 2, 0xFF252C34);

        // Main metallic grey body fill
        graphics.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFF4A5562);

        // AIO Mek Suit Workbench-inspired corner cyan tech pins
        graphics.fill(x + 3, y + 3, x + 5, y + 5, 0xFF00E5FF);
        graphics.fill(x + w - 5, y + 3, x + w - 3, y + 5, 0xFF00E5FF);
        graphics.fill(x + 3, y + h - 5, x + 5, y + h - 3, 0xFF00E5FF);
        graphics.fill(x + w - 5, y + h - 5, x + w - 3, y + h - 3, 0xFF00E5FF);

        // Clean Header Plate within the side panel bounds
        graphics.fill(x + 8, y + 5, x + w - 8, y + 22, 0xFF353E4A);
        graphics.fill(x + 8, y + 21, x + w - 8, y + 22, 0xFF222830);
        graphics.fill(x + 8, y + 5, x + 9, y + 22, 0xFF5A6674);
    }

    // Flat text rendering helpers (standard crisp font without blurry drop-shadows)
    private void drawFlatText(GuiGraphicsExtractor graphics, String text, int x, int y, int color) {
        graphics.text(this.font, text, x, y, color, false);
    }

    private void drawFlatText(GuiGraphicsExtractor graphics, Component text, int x, int y, int color) {
        graphics.text(this.font, text, x, y, color, false);
    }

    private void drawFlatCenteredText(GuiGraphicsExtractor graphics, String text, int x, int y, int color) {
        int w = this.font.width(text);
        graphics.text(this.font, text, x - w / 2, y, color, false);
    }

    private void drawFlatCenteredText(GuiGraphicsExtractor graphics, Component text, int x, int y, int color) {
        int w = this.font.width(text);
        graphics.text(this.font, text, x - w / 2, y, color, false);
    }

    /**
     * Draws centered text inside a bounded box, wrapping cleanly within horizontalPadding so text never overflows borders.
     */
    private void drawContainedCenteredText(GuiGraphicsExtractor graphics, Component text, int boxLeft, int boxWidth, int centerY, int color, int horizontalPadding) {
        int maxTextWidth = Math.max(20, boxWidth - horizontalPadding * 2);
        int centerX = boxLeft + boxWidth / 2;
        if (this.font.width(text) <= maxTextWidth) {
            drawFlatCenteredText(graphics, text, centerX, centerY - 4, color);
            return;
        }
        List<FormattedCharSequence> lines = this.font.split(text, maxTextWidth);
        int lineHeight = 10;
        int totalH = lines.size() * lineHeight;
        int startY = centerY - totalH / 2;
        for (int i = 0; i < lines.size(); i++) {
            FormattedCharSequence line = lines.get(i);
            int lw = this.font.width(line);
            graphics.text(this.font, line, centerX - lw / 2, startY + i * lineHeight, color, false);
        }
    }

    private int drawWrappedText(GuiGraphicsExtractor graphics, Component comp, int x, int y, int maxWidth, int color, int lineGap) {
        List<FormattedCharSequence> lines = this.font.split(comp, maxWidth);
        for (FormattedCharSequence line : lines) {
            graphics.text(this.font, line, x, y, color, false);
            y += this.font.lineHeight + lineGap;
        }
        return y;
    }

    private void drawFlatWordWrap(GuiGraphicsExtractor graphics, FormattedText text, int x, int y, int width, int color) {
        graphics.textWithWordWrap(this.font, text, x, y, width, color, false);
    }

    private void drawBlockTerminalDisplay(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF0D1217);

        for (int row = y + 3; row < y + h - 2; row += 4) {
            graphics.fill(x + 2, row, x + w - 2, row + 1, 0xFF141C24);
        }

        drawFlatCenteredText(graphics, "SERVER", x + w / 2, y + 4, 0xFF5D6D7E);
        drawFlatCenteredText(graphics, "ONLINE", x + w / 2, y + 13, 0xFF2ECC71);

        boolean isLinked = this.menu.isWirelessLinked();
        boolean blink = (System.currentTimeMillis() / 500) % 2 == 0;
        int ledColor = isLinked ? 0xFF00FF00 : (blink ? 0xFF00FF00 : 0xFF004400);
        graphics.fill(x + 4, y + 25, x + 8, y + 29, ledColor);
        drawFlatText(graphics, "LINK", x + 11, y + 24, isLinked ? 0xFF00FF00 : (blink ? 0xFF00FF00 : 0xFF007700));

        boolean hasItemDrive = this.menu.hasNetworkItemDrive();
        boolean hasFluidDrive = this.menu.hasNetworkFluidDrive();
        graphics.fill(x + 4, y + 34, x + 8, y + 38, hasItemDrive ? 0xFF00E5FF : 0xFF333333);
        drawFlatText(graphics, "ITEM", x + 11, y + 33, hasItemDrive ? 0xFFFFFFFF : 0xFF555555);

        graphics.fill(x + 4, y + 43, x + 8, y + 47, hasFluidDrive ? 0xFF3498DB : 0xFF333333);
        drawFlatText(graphics, "FLUID", x + 11, y + 42, hasFluidDrive ? 0xFFFFFFFF : 0xFF555555);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);

        // Update entries live if menu revision has advanced
        if (this.menu.getActiveLeftPanel() == LeftPanel.ROBOTS && !this.menu.isMekSuitTerminal()) {
            if (++this.robotRefreshTicks >= 20) {
                this.robotRefreshTicks = 0;
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalRobotActionPayload(
                        this.menu.containerId, -1, com.cosmicchew.terminalmod.network.TerminalRobotActionPayload.ACTION_REFRESH));
            }
        } else if (this.menu.getActiveLeftPanel() == LeftPanel.SQUAD) {
            if (++this.robotRefreshTicks >= 20) {
                this.robotRefreshTicks = 0;
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalSquadActionPayload(
                        com.cosmicchew.terminalmod.network.TerminalSquadActionPayload.ACTION_REQUEST_SYNC, 0, 0));
            }
        }

        if (this.menu.getRevision() != this.lastRevision) {
            onSyncReceived();
            updateFilteredEntries();
            this.lastRevision = this.menu.getRevision();
        }

        // Draw Main Chassis Frame
        drawMainChassis(graphics, this.leftPos, this.topPos, this.imageWidth, getCurrentScreenHeight());

        int offsetY = getOffsetY();

        // Distinct Terminal Header Pill (above topPos when space permits) + compact chassis label
        String fullHeaderKey = this.menu.isBlock()
                ? "gui.aioterminalmod.terminal_block"
                : (this.menu.isMekSuitTerminal() ? "gui.aioterminalmod.mek_terminal" : "gui.aioterminalmod.terminal");
        Component fullHeader = Component.translatable(fullHeaderKey);
        if (this.topPos >= 16) {
            int pillW = Math.min(this.imageWidth - 12, this.font.width(fullHeader) + 14);
            int pillX = this.leftPos + 4;
            int pillY = this.topPos - 13;
            int accent = this.menu.isMekSuitTerminal() ? 0xFF00E5FF : (this.menu.isBlock() ? 0xFF5A6674 : 0xFF22D3EE);
            graphics.fill(pillX, pillY, pillX + pillW, this.topPos, 0xFF161B22);
            graphics.fill(pillX, pillY, pillX + pillW, pillY + 1, accent);
            graphics.fill(pillX, pillY, pillX + 1, this.topPos, accent);
            graphics.fill(pillX + pillW - 1, pillY, pillX + pillW, this.topPos, accent);
            drawFlatText(graphics, fullHeader, pillX + 7, pillY + 3, this.menu.isMekSuitTerminal() ? 0xFF00E5FF : 0xFFFFFFFF);
        }
        drawFlatText(graphics, "Crafting Terminal", this.leftPos + 10 + MIDDLE_SECTION_OFFSET_X, this.topPos + 98 + offsetY, 0xFFFFFFFF);
        // Horizontal compact power header text (⚡ X FE)
        long headerEnergy = this.menu.getEnergyLong();
        String headerEnergyText = powerUnit.format(headerEnergy);
        int headerEnergyColor = headerEnergy > 0 ? 0xFF00E5FF : 0xFFFF5555;
        drawFlatText(graphics, "⚡ " + headerEnergyText, this.leftPos + 115 + STORAGE_EXTRA_WIDTH, this.topPos + 98 + offsetY, headerEnergyColor);
        drawFlatText(graphics, "Inventory", this.leftPos + 10 + MIDDLE_SECTION_OFFSET_X, this.topPos + 167 + offsetY, 0xFFFFFFFF);

        // Search Box Inset Background (Dark Recessed Tech Bar)
        int searchRight = this.leftPos + 115 + STORAGE_EXTRA_WIDTH;
        graphics.fill(this.leftPos + 8, this.topPos + 4, searchRight, this.topPos + 18, 0xFF1E242C);
        graphics.fill(this.leftPos + 8, this.topPos + 4, searchRight, this.topPos + 5, 0xFF14181E);
        graphics.fill(this.leftPos + 8, this.topPos + 4, this.leftPos + 9, this.topPos + 18, 0xFF14181E);
        graphics.fill(this.leftPos + 9, this.topPos + 17, searchRight, this.topPos + 18, 0xFF3A4450);
        graphics.fill(searchRight - 1, this.topPos + 5, searchRight, this.topPos + 18, 0xFF3A4450);

        // Flat search placeholder matching standard UI text exactly (crisp, no drop-shadow)
        if (this.searchBox != null && this.searchBox.getValue().isEmpty()) {
            int hintColor = this.searchBox.isFocused() ? 0xFF8899A6 : 0xFF5D6D7E;
            drawFlatText(graphics, "Search...", this.leftPos + 11, this.topPos + 7, hintColor);
        } else if (this.searchBox != null) {
            int clearX = searchRight - 13;
            int clearY = this.topPos + 5;
            boolean clearHovered = isInsideSearchClearButton(mouseX, mouseY);
            if (clearHovered) {
                graphics.fill(clearX, clearY, clearX + 12, clearY + 12, 0xFF28323E);
            }
            drawFlatCenteredText(graphics, "\u00D7", clearX + 6, this.topPos + 7, clearHovered ? 0xFF00E5FF : 0xFF7F8C8D);
        }

        // Dedicated Wireless Linking Slot in Top Header (x: 118 + STORAGE_EXTRA_WIDTH, y: 3)
        drawTechSlot(graphics, this.leftPos + 118 + STORAGE_EXTRA_WIDTH, this.topPos + 3);
        boolean isLinked = this.menu.isWirelessLinked();
        boolean blink = (System.currentTimeMillis() / 500) % 2 == 0;
        int wirelessIndicator = isLinked ? 0xFF00FF00 : (blink ? 0xFF00FF00 : 0xFF004400);
        graphics.fill(this.leftPos + 120 + STORAGE_EXTRA_WIDTH, this.topPos + 1, this.leftPos + 132 + STORAGE_EXTRA_WIDTH, this.topPos + 3, wirelessIndicator);

        // Dual Drive Bay Housing in Top Header (x: 138 + STORAGE_EXTRA_WIDTH, 158 + STORAGE_EXTRA_WIDTH, y: 3)
        drawTechSlot(graphics, this.leftPos + 138 + STORAGE_EXTRA_WIDTH, this.topPos + 3);
        drawTechSlot(graphics, this.leftPos + 158 + STORAGE_EXTRA_WIDTH, this.topPos + 3);

        boolean hasItemDrive = this.menu.hasNetworkItemDrive();
        boolean hasFluidDrive = this.menu.hasNetworkFluidDrive();
        graphics.fill(this.leftPos + 140 + STORAGE_EXTRA_WIDTH, this.topPos + 1, this.leftPos + 152 + STORAGE_EXTRA_WIDTH, this.topPos + 3,
                hasItemDrive ? 0xFF00E5FF : 0xFF555555);
        graphics.fill(this.leftPos + 160 + STORAGE_EXTRA_WIDTH, this.topPos + 1, this.leftPos + 172 + STORAGE_EXTRA_WIDTH, this.topPos + 3,
                hasFluidDrive ? 0xFF3498DB : 0xFF555555);

        // Wireless linked indicator over local drive slots if handheld and linked
        if (!this.menu.isBlock() && this.menu.isWirelessLinked()) {
            if (this.menu.getDriveContainer().getItem(0).isEmpty()) {
                drawFlatCenteredText(graphics, "📶", this.leftPos + 147 + STORAGE_EXTRA_WIDTH, this.topPos + 7, 0xAA00D2D3);
            }
            if (this.menu.getDriveContainer().getItem(1).isEmpty()) {
                drawFlatCenteredText(graphics, "📶", this.leftPos + 167 + STORAGE_EXTRA_WIDTH, this.topPos + 7, 0xAA3498DB);
            }
        }

        // External Left Rail: 1. Upgrades Radio Button / Socket (slot at -19, 22)
        int ubx = this.leftPos - 19;
        int uby = this.topPos + 22;
        boolean uHovered = insideUpgradesRadioButton(mouseX, mouseY);
        boolean hasModularCard = this.menu.hasModularCard();
        boolean uSelected = (this.menu.getActiveLeftPanel() == LeftPanel.UPGRADES && hasModularCard);

        drawTechSlot(graphics, ubx, uby);
        graphics.fill(ubx - 3, uby + 4, ubx - 1, uby + 12, uSelected ? 0xFF00E5FF : (hasModularCard ? 0xFF00E5FF : 0xFF555555));

        if (uSelected || hasModularCard || uHovered) {
            drawBoxOutline(graphics, ubx - 1, uby - 1, 18, 18, (uSelected || hasModularCard) ? 0xFF00E5FF : 0xFF5A6E82);
        }

        // Draw Modular Card icon inside Socket
        if (hasModularCard) {
            graphics.item(this.menu.getModularCardContainer().getItem(0), ubx, uby);
        } else {
            // Faint ghost cyan silhouette in empty modular socket
            graphics.fill(ubx + 5, uby + 5, ubx + 11, uby + 11, 0x3300E5FF);
        }

        // External Left Rail: 2. Dedicated Trading Hall Chip Socket (slot at -19, 44)
        int tsx = this.leftPos - 19;
        int tsy = this.topPos + 44;
        boolean tHovered = insideTradingHallSocket(mouseX, mouseY);
        boolean hasTradingChip = this.menu.hasTradingHallChip();
        boolean tSelected = (this.menu.getActiveLeftPanel() == LeftPanel.TRADING_HALL);

        drawTechSlot(graphics, tsx, tsy);
        graphics.fill(tsx - 3, tsy + 4, tsx - 1, tsy + 12, tSelected ? 0xFF2ECC71 : (hasTradingChip ? 0xFFFFD700 : 0xFF555555));

        if (tSelected) {
            drawBoxOutline(graphics, tsx - 1, tsy - 1, 18, 18, 0xFF2ECC71);
        } else if (hasTradingChip) {
            drawBoxOutline(graphics, tsx - 1, tsy - 1, 18, 18, 0xFFFFD700);
        } else {
            if (tHovered) {
                drawBoxOutline(graphics, tsx - 1, tsy - 1, 18, 18, 0xFF5A6E82);
            }
            // Draw faint ghost emerald silhouette in empty socket
            graphics.fill(tsx + 5, tsy + 5, tsx + 11, tsy + 11, 0x442ECC71);
        }

        // External Left Rail: 3. Dedicated Farm & Forest Chip Socket (slot at -19, 66)
        int fsx = this.leftPos - 19;
        int fsy = this.topPos + 66;
        boolean fHovered = insideFarmSocket(mouseX, mouseY);
        boolean hasFarmChip = this.menu.hasFarmChip();
        boolean fSelected = (this.menu.getActiveLeftPanel() == LeftPanel.FARM);

        drawTechSlot(graphics, fsx, fsy);
        graphics.fill(fsx - 3, fsy + 4, fsx - 1, fsy + 12, fSelected ? 0xFF2ECC71 : (hasFarmChip ? 0xFFFFD700 : 0xFF555555));

        if (fSelected) {
            drawBoxOutline(graphics, fsx - 1, fsy - 1, 18, 18, 0xFF2ECC71);
        } else if (hasFarmChip) {
            drawBoxOutline(graphics, fsx - 1, fsy - 1, 18, 18, 0xFFFFD700);
        } else {
            if (fHovered) {
                drawBoxOutline(graphics, fsx - 1, fsy - 1, 18, 18, 0xFF5A6E82);
            }
            // Draw faint ghost crop/sapling silhouette in empty socket
            graphics.fill(fsx + 5, fsy + 5, fsx + 11, fsy + 11, 0x442ECC71);
        }

        // External Left Rail: 4. Dedicated Modular Ranching Card Socket (slot at -19, 88)
        int rsx = this.leftPos - 19;
        int rsy = this.topPos + 88;
        boolean rHovered = insideRanchSocket(mouseX, mouseY);
        boolean hasRanchCard = this.menu.hasModularRanchingCard();
        boolean rSelected = (this.menu.getActiveLeftPanel() == LeftPanel.RANCHING);

        drawTechSlot(graphics, rsx, rsy);
        graphics.fill(rsx - 3, rsy + 4, rsx - 1, rsy + 12, rSelected ? 0xFF2ECC71 : (hasRanchCard ? 0xFFFFD700 : 0xFF555555));

        if (rSelected) {
            drawBoxOutline(graphics, rsx - 1, rsy - 1, 18, 18, 0xFF2ECC71);
        } else if (hasRanchCard) {
            drawBoxOutline(graphics, rsx - 1, rsy - 1, 18, 18, 0xFFFFD700);
        } else {
            if (rHovered) {
                drawBoxOutline(graphics, rsx - 1, rsy - 1, 18, 18, 0xFF5A6E82);
            }
            // Draw faint ghost amber silhouette in empty socket
            graphics.fill(rsx + 5, rsy + 5, rsx + 11, rsy + 11, 0x44F59E0B);
        }

        // External Left Rail: 5. Dedicated Mob Grind Module Socket (slot at -19, 110)
        int msx = this.leftPos - 19;
        int msy = this.topPos + 110;
        boolean mHovered = insideMobGrindSocket(mouseX, mouseY);
        boolean hasMobModule = this.menu.hasMobGrindModule();
        boolean mSelected = (this.menu.getActiveLeftPanel() == LeftPanel.MOB_GRINDER);

        drawTechSlot(graphics, msx, msy);
        graphics.fill(msx - 3, msy + 4, msx - 1, msy + 12, mSelected ? 0xFF2ECC71 : (hasMobModule ? 0xFFFFD700 : 0xFF555555));

        if (mSelected) {
            drawBoxOutline(graphics, msx - 1, msy - 1, 18, 18, 0xFF2ECC71);
        } else if (hasMobModule) {
            drawBoxOutline(graphics, msx - 1, msy - 1, 18, 18, 0xFFFFD700);
        } else {
            if (mHovered) {
                drawBoxOutline(graphics, msx - 1, msy - 1, 18, 18, 0xFF5A6E82);
            }
            // Draw faint ghost skull/red silhouette in empty socket
            graphics.fill(msx + 5, msy + 5, msx + 11, msy + 11, 0x44E74C3C);
        }

        // External Left Rail: 6. Sort Mode Button (x: -20, y: 132, w: 18, h: 16)
        boolean sortHovered = insideSortButton(mouseX, mouseY);
        int sortX = this.leftPos - 20;
        int sortY = this.topPos + 132;
        graphics.fill(sortX, sortY, sortX + 18, sortY + 16, sortHovered ? 0xFF5D6D7E : 0xFF34495E);
        graphics.fill(sortX + 1, sortY + 1, sortX + 17, sortY + 15, sortHovered ? 0xFF4A5A6A : 0xFF2C3E50);
        drawFlatCenteredText(graphics, currentSort.getLabel(), sortX + 9, sortY + 4, 0xFFFFFFFF);

        // External Left Rail: 7. JEI Sync Mode Button (x: -20, y: 151, w: 18, h: 14)
        int jbx = this.leftPos - 20;
        int jby = this.topPos + 151;
        boolean jHovered = insideJeiSyncButton(mouseX, mouseY);
        graphics.fill(jbx, jby, jbx + 18, jby + 14, jHovered ? 0xFF2A3644 : 0xFF1C2228);
        drawBoxOutline(graphics, jbx, jby, 18, 14, jeiSyncMode.getColor());
        drawFlatCenteredText(graphics, jeiSyncMode.getLabel(), jbx + 9, jby + 3, jeiSyncMode.getColor());

        // External Left Rail: 7.5 Linked Constructor Robots Button (x: -20, y: 168, w: 18, h: 18)
        if (!this.menu.isMekSuitTerminal()) {
            int rbx = this.leftPos - 20;
            int rby = this.topPos + 168;
            boolean rbHovered = insideRobotsButton(mouseX, mouseY);
            boolean rbSelected = this.menu.getActiveLeftPanel() == LeftPanel.ROBOTS;
            graphics.fill(rbx, rby, rbx + 18, rby + 18, (rbHovered || rbSelected) ? 0xFF2A3644 : 0xFF1C2228);
            drawBoxOutline(graphics, rbx, rby, 18, 18, rbSelected ? 0xFF00E5FF : (rbHovered ? 0xFF5A6E82 : 0xFF3A4450));
            graphics.item(new ItemStack(com.cosmicchew.terminalmod.init.ModItems.AIO_CONSTRUCTOR_ROBOT.get()), rbx + 1, rby + 1);
        }

        // External Left Rail: 7.6 Squad Command Button (x: -20, y: 188, w: 18, h: 18)
        {
            int sqx = this.leftPos - 20;
            int sqy = this.topPos + 188;
            boolean sqHovered = insideSquadButton(mouseX, mouseY);
            boolean sqSelected = this.menu.getActiveLeftPanel() == LeftPanel.SQUAD;
            graphics.fill(sqx, sqy, sqx + 18, sqy + 18, (sqHovered || sqSelected) ? 0xFF2A3644 : 0xFF1C2228);
            drawBoxOutline(graphics, sqx, sqy, 18, 18, sqSelected ? 0xFF00E5FF : (sqHovered ? 0xFF5A6E82 : 0xFF3A4450));
            graphics.item(new ItemStack(com.cosmicchew.terminalmod.init.ModItems.MEK_FOLLOWER_CHASSIS.get()), sqx + 1, sqy + 1);
        }

        // External Left Rail: 8. AIO Mek Suit Modular Adjustment Rail (exclusively for AIO Mek Suit Terminal)
        if (this.menu.isMekSuitTerminal()) {
            renderMekSuitRailTab(graphics, mouseX, mouseY);
            if (isMekSuitRailVisible()) {
                renderMekSuitModularRail(graphics, mouseX, mouseY);
            }
        }

        // Storage Viewport Slot Backgrounds (dynamic rows x 9 columns, x: 5..167)
        for (int r = 0; r < this.menu.getVisibleRows(); r++) {
            for (int c = 0; c < TerminalMenu.COLUMNS; c++) {
                drawTechSlot(graphics, this.leftPos + 6 + c * 18, this.topPos + 22 + r * 18);
            }
        }

        // Scrollbar Track & Thumb (between 11-col storage grid and right bevel)
        int trackH = this.menu.getVisibleRows() * 18;
        int scrollbarX = this.leftPos + 168 + STORAGE_EXTRA_WIDTH;
        graphics.fill(scrollbarX, this.topPos + 22, scrollbarX + 8, this.topPos + 22 + trackH, 0xFF1C242D);
        graphics.fill(scrollbarX + 1, this.topPos + 23, scrollbarX + 7, this.topPos + 21 + trackH, 0xFF2C3E50);

        int thumbScrollable = trackH - 15;
        int thumbY = this.canScroll() ? (int) (this.scrollOffs * thumbScrollable) : 0;
        boolean thumbHovered = insideScrollbar(mouseX, mouseY);
        int thumbColor = thumbHovered ? 0xFFD5DBDB : 0xFFBDC3C7;
        graphics.fill(scrollbarX + 1, this.topPos + 23 + thumbY, scrollbarX + 7, this.topPos + 38 + thumbY, 0xFF1C242D);
        graphics.fill(scrollbarX + 1, this.topPos + 24 + thumbY, scrollbarX + 7, this.topPos + 37 + thumbY, thumbColor);

        // Render virtual storage slots
        renderVirtualSlots(graphics, mouseX, mouseY);

        // Middle Section: 3D Live Player Preview Booth / Status Display (centered in wider chassis)
        int playerBoxX = this.leftPos + 9 + MIDDLE_SECTION_OFFSET_X;
        int playerBoxY = this.topPos + 108 + offsetY;
        int playerBoxW = 46;
        int playerBoxH = 54;
        graphics.fill(playerBoxX, playerBoxY, playerBoxX + playerBoxW, playerBoxY + playerBoxH, 0xFF0A0E14);
        graphics.fill(playerBoxX, playerBoxY, playerBoxX + playerBoxW, playerBoxY + 1, 0xFF3B4856);
        graphics.fill(playerBoxX, playerBoxY, playerBoxX + 1, playerBoxY + playerBoxH, 0xFF3B4856);
        graphics.fill(playerBoxX, playerBoxY + playerBoxH - 1, playerBoxX + playerBoxW, playerBoxY + playerBoxH, 0xFF1C242D);
        graphics.fill(playerBoxX + playerBoxW - 1, playerBoxY, playerBoxX + playerBoxW, playerBoxY + playerBoxH, 0xFF1C242D);

        if (this.menu.isBlock()) {
            drawBlockTerminalDisplay(graphics, playerBoxX, playerBoxY, playerBoxW, playerBoxH);
        } else if (this.minecraft.player != null) {
            InventoryScreen.extractEntityInInventoryFollowsMouse(
                    graphics,
                    playerBoxX,
                    playerBoxY,
                    playerBoxX + playerBoxW,
                    playerBoxY + playerBoxH,
                    26,
                    0.06F,
                    mouseX,
                    mouseY,
                    this.minecraft.player
            );
        }

        // Mini Utility Buttons (Clear Grid, View Filter, Help, Magnet)
        int utilBtnX = this.leftPos + 57 + MIDDLE_SECTION_OFFSET_X;
        drawSmallButton(graphics, utilBtnX, this.topPos + 109 + offsetY, 12, 11, "▲", mouseX, mouseY);
        drawSmallButton(graphics, utilBtnX, this.topPos + 122 + offsetY, 12, 11, currentFilter.getIcon(), mouseX, mouseY);
        drawSmallButton(graphics, utilBtnX, this.topPos + 135 + offsetY, 12, 11, "?", mouseX, mouseY);

        boolean hasMag = this.menu.isBlock() ? this.menu.hasUpgrade(UpgradeType.BLOCK_MAGNET) : this.menu.hasUpgrade(UpgradeType.MAGNET);
        if (hasMag) {
            int magBg;
            if (this.menu.isBlock()) {
                magBg = (this.menu.getBlockMagnetMode() == 0) ? 0xFF27AE60 : 0xFFC0392B;
            } else {
                int mode = this.menu.getMagnetMode();
                magBg = (mode == 0) ? 0xFF27AE60 : (mode == 1 ? 0xFF2980B9 : 0xFFC0392B);
            }
            drawSmallCustomButton(graphics, utilBtnX, this.topPos + 148 + offsetY, 12, 11, "🧲", magBg, mouseX, mouseY);
        }

        // 3x3 Crafting Grid Slot Backgrounds
        for (int r = 0; r < 3; ++r) {
            for (int c = 0; c < 3; ++c) {
                drawTechSlot(graphics, this.leftPos + 72 + MIDDLE_SECTION_OFFSET_X + c * 18, this.topPos + 108 + offsetY + r * 18);
            }
        }

        // Crafting Arrow (➜)
        drawFlatText(graphics, "➜", this.leftPos + 131 + MIDDLE_SECTION_OFFSET_X, this.topPos + 126 + offsetY, 0xFF5D6D7E);

        // Crafting Result Slot
        drawResultSlot(graphics, this.leftPos + 149 + MIDDLE_SECTION_OFFSET_X, this.topPos + 122 + offsetY);

        // Craft Multiplier Rolling Button
        drawSmallButton(graphics, this.leftPos + 143 + MIDDLE_SECTION_OFFSET_X, this.topPos + 144 + offsetY, 28, 13, this.menu.getCraftMultiplier() + "x", mouseX, mouseY);

        // Bottom Section: Player Inventory (3 rows x 9 cols)
        for (int r = 0; r < 3; ++r) {
            for (int c = 0; c < 9; ++c) {
                drawTechSlot(graphics, this.leftPos + 10 + MIDDLE_SECTION_OFFSET_X + c * 18, this.topPos + 176 + offsetY + r * 18);
            }
        }

        // Hotbar (1 row x 9 cols)
        for (int c = 0; c < 9; ++c) {
            drawTechSlot(graphics, this.leftPos + 10 + MIDDLE_SECTION_OFFSET_X + c * 18, this.topPos + 234 + offsetY);
        }

        // External Right Rail: 0. Manual / Guidebook Help Button (x: CHASSIS_WIDTH + 2, y: topPos + 2, w: 18, h: 18)
        int hpx = this.leftPos + CHASSIS_WIDTH + 2;
        int hpy = this.topPos + 2;
        boolean hpHovered = insideManualHelpButton(mouseX, mouseY);
        graphics.fill(hpx, hpy, hpx + 18, hpy + 18, hpHovered ? 0xFF2A3644 : 0xFF1E2833);
        graphics.fill(hpx + 1, hpy + 1, hpx + 17, hpy + 17, hpHovered ? 0xFF3A4858 : 0xFF242F3D);
        drawBoxOutline(graphics, hpx, hpy, 18, 18, hpHovered ? 0xFF00E5FF : 0xFF3A4450);
        drawFlatCenteredText(graphics, Component.literal("?").withStyle(ChatFormatting.BOLD), hpx + 9, hpy + 5, hpHovered ? 0xFF00E5FF : 0xFF4FC3F7);

        // External Right Rail: 1. Workstations Radio Button (x: CHASSIS_WIDTH + 2, y: 22, w: 18, h: 18)
        int wbx = this.leftPos + CHASSIS_WIDTH + 2;
        int wby = this.topPos + 22;
        boolean wbHovered = insideWorkstationsRadioButton(mouseX, mouseY);
        boolean wbSelected = this.menu.isWorkstationPanelOpen();

        graphics.fill(wbx, wby, wbx + 18, wby + 18, wbSelected ? 0xFF1C242D : (wbHovered ? 0xFF2A3644 : 0xFF1E2833));
        drawBoxOutline(graphics, wbx, wby, 18, 18, wbSelected ? 0xFF00E5FF : (wbHovered ? 0xFF5A6E82 : 0xFF3A4450));
        // Status LED on right edge
        graphics.fill(wbx + 18, wby + 5, wbx + 20, wby + 13, wbSelected ? 0xFF00E5FF : 0xFF555555);

        // Workstation Icon: Crafting Table 3D icon
        graphics.item(new ItemStack(Items.CRAFTING_TABLE), wbx + 1, wby + 1);

        // External Right Rail: 2. Terminal Height Toggle Button (x: CHASSIS_WIDTH + 2, y: 44, w: 18, h: 18)
        int hbx = this.leftPos + CHASSIS_WIDTH + 2;
        int hby = this.topPos + 44;
        boolean hbHovered = insideHeightButton(mouseX, mouseY);
        graphics.fill(hbx, hby, hbx + 18, hby + 18, hbHovered ? 0xFF4A5568 : 0xFF2D3748);
        graphics.fill(hbx + 1, hby + 1, hbx + 17, hby + 17, hbHovered ? 0xFF5A6678 : 0xFF3D4758);
        drawBoxOutline(graphics, hbx, hby, 18, 18, hbHovered ? 0xFF00D2D3 : 0xFF3A4450);
        drawFlatCenteredText(graphics, "↕", hbx + 9, hby + 4, 0xFF00D2D3);

        // External Right Rail: 3. Power Gauge Widget (x: CHASSIS_WIDTH + 2, y: topPos + 66, w: 18, h: 54)
        int pbx = this.leftPos + CHASSIS_WIDTH + 2;
        int pby = this.topPos + 66;
        boolean pbHovered = (mouseX >= pbx && mouseX < pbx + 18 && mouseY >= pby && mouseY < pby + 54);

        long energy = this.menu.getEnergyLong();
        long maxEnergy = this.menu.getMaxEnergyLong();
        float energyPct = maxEnergy > 0 ? Math.clamp((float) ((double) energy / (double) maxEnergy), 0f, 1f) : 0f;

        // Dark tech slate container
        graphics.fill(pbx, pby, pbx + 18, pby + 54, 0xFF141A22);
        drawBoxOutline(graphics, pbx, pby, 18, 54, pbHovered ? 0xFF00E5FF : 0xFF2A3644);

        // Vertical Meter Bar (fills upwards from y: pby + 51)
        int meterInnerH = 48;
        int barH = Math.round(energyPct * meterInnerH);
        int barColor = (energy <= 0) ? 0xFF444444 : (energyPct < 0.2f ? 0xFFFF3333 : 0xFF00E5FF);
        int barBgColor = 0xFF1E242C;

        graphics.fill(pbx + 2, pby + 3, pbx + 16, pby + 51, barBgColor);
        if (barH > 0) {
            graphics.fill(pbx + 3, pby + 51 - barH, pbx + 15, pby + 51, barColor);
        }

        // Lightning bolt icon centered
        drawFlatCenteredText(graphics, "⚡", pbx + 9, pby + 23, (energy > 0) ? 0xFF00E5FF : 0xFFFF3333);

        // External Right Rail: 4. Security Settings Button (x: CHASSIS_WIDTH + 2, y: topPos + 124, w: 18, h: 18)
        int sbx = this.leftPos + CHASSIS_WIDTH + 2;
        int sby = this.topPos + 124;
        boolean sbHovered = insideSecurityButton(mouseX, mouseY);
        boolean secOpen = this.menu.getActiveLeftPanel() == LeftPanel.SECURITY;
        graphics.fill(sbx, sby, sbx + 18, sby + 18, (sbHovered || secOpen) ? 0xFF4A5568 : 0xFF2D3748);
        graphics.fill(sbx + 1, sby + 1, sbx + 17, sby + 17, (sbHovered || secOpen) ? 0xFF5A6678 : 0xFF3D4758);
        drawBoxOutline(graphics, sbx, sby, 18, 18, secOpen ? 0xFFFFD700 : (sbHovered ? 0xFF00D2D3 : 0xFF3A4450));
        drawFlatCenteredText(graphics, "🔒", sbx + 9, sby + 4, secOpen ? 0xFFFFD700 : 0xFFE2E8F0);
        int ledColor = switch (this.menu.getClientSecurityMode()) {
            case PUBLIC -> 0xFF00E676;
            case PRIVATE -> 0xFFFF1744;
            case WHITELIST -> 0xFF00E5FF;
            case FTB_TEAM -> 0xFFE040FB;
        };
        graphics.fill(sbx + 14, sby + 2, sbx + 16, sby + 4, ledColor);

        // Render Expandable Left Panel if active
        LeftPanel activeLeft = this.menu.getActiveLeftPanel();
        if (activeLeft == LeftPanel.UPGRADES && !this.menu.hasModularCard()) {
            activeLeft = LeftPanel.NONE;
        }
        if (activeLeft == LeftPanel.TRADING_HALL && !this.menu.hasTradingHallChip()) {
            activeLeft = LeftPanel.NONE;
        }
        if (activeLeft == LeftPanel.FARM && !this.menu.hasFarmChip()) {
            activeLeft = LeftPanel.NONE;
        }
        if (activeLeft == LeftPanel.RANCHING && !this.menu.hasModularRanchingCard()) {
            activeLeft = LeftPanel.NONE;
        }
        if (activeLeft == LeftPanel.MOB_GRINDER && !this.menu.hasMobGrindModule()) {
            activeLeft = LeftPanel.NONE;
        }
        if (activeLeft != LeftPanel.NONE) {
            renderLeftPanel(graphics, activeLeft, mouseX, mouseY);
        }

        // Render Expandable Workstation Side Panel if open, Animal Farm Panel if Ranching active, or Mob Grinder Panel if Mob Grinder active
        if (this.menu.getActiveLeftPanel() == LeftPanel.RANCHING) {
            renderAnimalFarmPanel(graphics, getRightPanelX(), this.topPos, mouseX, mouseY);
        } else if (this.menu.getActiveLeftPanel() == LeftPanel.MOB_GRINDER) {
            renderMobGrinderRightPanel(graphics, getRightPanelX(), this.topPos, mouseX, mouseY);
        } else if (this.menu.isWorkstationPanelOpen()) {
            if (this.menu.getActiveRightFarmType() != null) {
                renderRightFarmPanel(graphics, getRightPanelX(), this.topPos, mouseX, mouseY);
            } else if (this.menu.getActiveModule() == ModuleType.NONE) {
                renderWorkstationsDashboard(graphics, getRightPanelX(), this.topPos, mouseX, mouseY);
            } else {
                renderSideModulePanel(graphics, this.menu.getActiveModule(), mouseX, mouseY);
            }
        }

        // Empty Drive State Overlay ONLY over storage viewport
        if (!this.menu.hasInsertedDrive() && !this.menu.hasAnyStorageDrive()) {
            int gridLeft = this.leftPos + 5;
            int gridWidth = TerminalMenu.COLUMNS * 18;
            int gridRight = gridLeft + gridWidth;
            graphics.fill(gridLeft, this.topPos + 22, gridRight, this.topPos + 22 + trackH, 0xEE1A2234);
            drawContainedCenteredText(
                    graphics,
                    Component.translatable("gui.aioterminalmod.no_drives"),
                    gridLeft,
                    gridWidth,
                    this.topPos + 22 + trackH / 2,
                    0xFFFF5555,
                    6
            );
        }
    }

    private void renderVirtualSlots(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (!this.menu.hasPower()) {
            int gridLeft = this.leftPos + 5;
            int gridWidth = TerminalMenu.COLUMNS * 18;
            int gridRight = gridLeft + gridWidth;
            int viewportH = this.menu.getVisibleRows() * 18;
            graphics.fill(gridLeft, this.topPos + 22, gridRight, this.topPos + 22 + viewportH, 0xEE121820);
            drawBoxOutline(graphics, gridLeft, this.topPos + 22, gridWidth, viewportH, 0xFFFF3333);
            drawContainedCenteredText(graphics, Component.literal("⚡ NO POWER"), gridLeft, gridWidth, this.topPos + 22 + viewportH / 2 - 4, 0xFFFF3333, 6);
            drawContainedCenteredText(graphics, Component.literal("TERMINAL OFFLINE"), gridLeft, gridWidth, this.topPos + 22 + viewportH / 2 + 8, 0xFFAAAAAA, 6);
            return;
        }

        int startRow = this.menu.getScrollRow();

        for (int r = 0; r < this.menu.getVisibleRows(); r++) {
            for (int c = 0; c < TerminalMenu.COLUMNS; c++) {
                int localIndex = r * TerminalMenu.COLUMNS + c;
                int actualIndex = startRow * TerminalMenu.COLUMNS + localIndex;

                int slotX = this.leftPos + 6 + c * 18;
                int slotY = this.topPos + 22 + r * 18;

                if (actualIndex < filteredEntries.size()) {
                    TerminalMenu.StoredEntry entry = filteredEntries.get(actualIndex);
                    if (entry != null && entry.count > 0) {
                        if (entry.isFluid) {
                            renderFluidSlotIcon(graphics, entry.fluidId, slotX, slotY);
                        } else {
                            ItemStack displayStack = entry.getDisplayStack();
                            graphics.item(displayStack, slotX, slotY);
                            // Render durability/cooldown overlay without default drop-shadow text
                            graphics.itemDecorations(this.font, displayStack, slotX, slotY, "");
                        }

                        // Render crisp flat stack count (scaled to 0.5f so numbers never overlap neighboring slots)
                        String countText = entry.isFluid ? formatFluidAmount(entry.count) : formatItemCount(entry.count);
                        drawSlotCountText(graphics, countText, slotX, slotY);
                    }
                }

                // Hover highlight (bright cyan glow)
                if (mouseX >= slotX && mouseX < slotX + 16 && mouseY >= slotY && mouseY < slotY + 16) {
                    graphics.fill(slotX, slotY, slotX + 16, slotY + 16, 0x6000D2D3);
                }
            }
        }

        // Active Autocrafting Banner if running
        String autocraftStatus = this.menu.getAutocraftStatusText();
        if (autocraftStatus != null && !autocraftStatus.isEmpty()) {
            int gridLeft = this.leftPos + 5;
            int gridRight = gridLeft + (TerminalMenu.COLUMNS * 18);
            graphics.fill(gridLeft, this.topPos + 22, gridRight, this.topPos + 34, 0xEE1A2234);
            graphics.enableScissor(gridLeft + 2, this.topPos + 22, gridRight - 2, this.topPos + 34);
            drawFlatText(graphics, "⚙ Crafting: " + autocraftStatus, gridLeft + 4, this.topPos + 24, 0xFF00D2D3);
            graphics.disableScissor();
            graphics.fill(gridLeft + 2, this.topPos + 32, gridRight - 2, this.topPos + 34, 0xFF00D2D3);
        }
    }

    private static String fluidDisplayName(String fluidId) {
        var f = net.minecraft.core.registries.BuiltInRegistries.FLUID.get(net.minecraft.resources.Identifier.parse(fluidId)).map(net.minecraft.core.Holder::value).orElse(net.minecraft.world.level.material.Fluids.EMPTY);
        return f == net.minecraft.world.level.material.Fluids.EMPTY ? fluidId : new net.neoforged.neoforge.fluids.FluidStack(f, 1).getHoverName().getString();
    }

    private void renderFluidSlotIcon(GuiGraphicsExtractor graphics, String fluidId, int slotX, int slotY) {
        net.minecraft.world.level.material.Fluid fluid = net.minecraft.core.registries.BuiltInRegistries.FLUID
                .get(net.minecraft.resources.Identifier.parse(fluidId))
                .map(net.minecraft.core.Holder::value)
                .orElse(net.minecraft.world.level.material.Fluids.EMPTY);

        net.minecraft.client.renderer.texture.TextureAtlasSprite sprite = null;
        int tintColor = 0xFFFFFFFF;
        if (fluid != net.minecraft.world.level.material.Fluids.EMPTY) {
            sprite = FluidClientHelper.sprite(fluid);
            tintColor = FluidClientHelper.tint(fluid);
        }

        if (sprite != null) {
            graphics.blitSprite(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, sprite, slotX, slotY, 16, 16, tintColor);
        } else {
            graphics.item(new ItemStack(com.cosmicchew.terminalmod.init.ModItems.XP_SOURCE.get()), slotX, slotY);
        }
    }

    private void drawSlotCountText(GuiGraphicsExtractor graphics, String countText, int slotX, int slotY) {
        if (countText == null || countText.isEmpty()) return;

        graphics.pose().pushMatrix();
        // Scale to 0.5f so multi-digit numbers stay neatly inside their slot without horizontal collision
        graphics.pose().translate((float) (slotX + 16), (float) (slotY + 11.5f));
        graphics.pose().scale(0.5f, 0.5f);

        int textWidth = this.font.width(countText);
        // Dark contrast pill behind numbers for 100% legibility against ANY item/background
        graphics.fill(-textWidth - 2, -1, 1, 9, 0xD010151C);
        // Draw flat, crisp, standard white text without blurry drop-shadow
        graphics.text(this.font, countText, -textWidth, 0, 0xFFFFFFFF, false);

        graphics.pose().popMatrix();
    }

    private void renderSideModulePanel(GuiGraphicsExtractor graphics, ModuleType mod, int mouseX, int mouseY) {
        int panelX = getRightPanelX();
        int panelY = this.topPos;
        int h = getCurrentScreenHeight();

        // Draw side panel background (220 x height)
        drawSidePanelChassis(graphics, panelX, panelY, 220, h);

        // Header Title
        drawFlatCenteredText(graphics, Component.literal(mod.getTitle()), panelX + 110, panelY + 8, 0xFFFFFFFF);

        // [ ◀ Modules ] Back Button (positioned below header title so it never obscures long station names)
        boolean backHovered = insideRect(mouseX, mouseY, panelX + 8, panelY + 22, 60, 13);
        graphics.fill(panelX + 8, panelY + 22, panelX + 68, panelY + 35, backHovered ? 0xFF2A3A4C : 0xFF1C242D);
        drawBoxOutline(graphics, panelX + 8, panelY + 22, 60, 13, backHovered ? 0xFF00E5FF : 0xFF3A4B5C);
        drawFlatCenteredText(graphics, "\u25C0 Modules", panelX + 38, panelY + 25, backHovered ? 0xFF00E5FF : 0xFFBDC3C7);

        switch (mod) {
            case SMELTER -> renderSmelterUI(graphics, panelX, panelY, mouseX, mouseY);
            case BREWING -> renderBrewingUI(graphics, panelX, panelY, mouseX, mouseY);
            case ANVIL -> renderAnvilUI(graphics, panelX, panelY, mouseX, mouseY);
            case STONECUTTER -> renderStonecutterUI(graphics, panelX, panelY, mouseX, mouseY);
            case ENCHANTING -> renderEnchantingUI(graphics, panelX, panelY, mouseX, mouseY);
            case AUTOCRAFTING -> renderAutocraftingUI(graphics, panelX, panelY, mouseX, mouseY);
            case CARTOGRAPHY -> renderCartographyUI(graphics, panelX, panelY, mouseX, mouseY);
            case GRINDSTONE -> renderGrindstoneUI(graphics, panelX, panelY, mouseX, mouseY);
            case SMITHING -> renderSmithingUI(graphics, panelX, panelY, mouseX, mouseY);
            default -> {}
        }
    }

    private void renderWorkstationsDashboard(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        int h = getCurrentScreenHeight();
        drawSidePanelChassis(graphics, panelX, panelY, 220, h);

        // Header Tabs: [ Workstations ] and [ Farm Modules ]
        boolean isWorkstationsTab = (this.rightDashboardTab == RightDashboardTab.WORKSTATIONS);
        boolean wTabHovered = insideRect(mouseX, mouseY, panelX + 10, panelY + 6, 98, 16);
        boolean fTabHovered = insideRect(mouseX, mouseY, panelX + 112, panelY + 6, 98, 16);

        // Tab 1: Workstations
        int wBg = isWorkstationsTab ? (wTabHovered ? 0xFF2A3644 : 0xFF1E2833) : (wTabHovered ? 0xFF1C222A : 0xFF14181F);
        int wBorder = isWorkstationsTab ? 0xFF00E5FF : (wTabHovered ? 0xFF4A5A6C : 0xFF2A3440);
        int wTextCol = isWorkstationsTab ? 0xFFFFFFFF : 0xFF8899A6;
        graphics.fill(panelX + 10, panelY + 6, panelX + 108, panelY + 22, wBg);
        drawBoxOutline(graphics, panelX + 10, panelY + 6, 98, 16, wBorder);
        drawFlatCenteredText(graphics, "Workstations", panelX + 59, panelY + 10, wTextCol);

        // Tab 2: Farm Modules
        int fBg = !isWorkstationsTab ? (fTabHovered ? 0xFF1C422F : 0xFF143022) : (fTabHovered ? 0xFF1C222A : 0xFF14181F);
        int fBorder = !isWorkstationsTab ? 0xFF2ECC71 : (fTabHovered ? 0xFF4A5A6C : 0xFF2A3440);
        int fTextCol = !isWorkstationsTab ? 0xFFFFFFFF : 0xFF8899A6;
        graphics.fill(panelX + 112, panelY + 6, panelX + 210, panelY + 22, fBg);
        drawBoxOutline(graphics, panelX + 112, panelY + 6, 98, 16, fBorder);
        drawFlatCenteredText(graphics, "Farm Modules", panelX + 161, panelY + 10, fTextCol);

        if (isWorkstationsTab) {
            drawFlatCenteredText(graphics, "Select an integrated station", panelX + 110, panelY + 26, 0xFF00E5FF);
            graphics.fill(panelX + 10, panelY + 36, panelX + 210, panelY + 37, 0xFF2A3644);

            ModuleType[] modules = {
                    ModuleType.SMELTER, ModuleType.BREWING,
                    ModuleType.ANVIL, ModuleType.STONECUTTER,
                    ModuleType.ENCHANTING, ModuleType.AUTOCRAFTING,
                    ModuleType.CARTOGRAPHY, ModuleType.GRINDSTONE,
                    ModuleType.SMITHING
            };

            Item[] icons = {
                    Items.FURNACE, Items.BREWING_STAND,
                    Items.ANVIL, Items.STONECUTTER,
                    Items.ENCHANTING_TABLE, Items.CRAFTER,
                    Items.CARTOGRAPHY_TABLE, Items.GRINDSTONE,
                    Items.SMITHING_TABLE
            };

            for (int i = 0; i < modules.length; i++) {
                ModuleType mod = modules[i];
                boolean unlocked = this.menu.hasUpgrade(mod.getRequiredUpgrade());
                int col = i % 2;
                int row = i / 2;
                int cardX = panelX + 10 + col * 102;
                int cardY = panelY + 40 + row * 40;
                int cardW = 98;
                int cardH = 37;

                boolean hovered = insideRect(mouseX, mouseY, cardX, cardY, cardW, cardH);

                int bgCol = unlocked ? (hovered ? 0xFF243242 : 0xFF19222D) : (hovered ? 0xFF1E1E24 : 0xFF14161A);
                int borderCol = unlocked ? (hovered ? 0xFF00E5FF : 0xFF35485E) : (hovered ? 0xFF4A3B3B : 0xFF26262D);

                graphics.fill(cardX, cardY, cardX + cardW, cardY + cardH, bgCol);
                drawBoxOutline(graphics, cardX, cardY, cardW, cardH, borderCol);

                // Icon
                graphics.item(new ItemStack(icons[i]), cardX + 6, cardY + 10);

                // Text
                int titleCol = unlocked ? 0xFFFFFFFF : 0xFF6C7A89;
                String cardTitle;
                if (mod == ModuleType.ENCHANTING) {
                    cardTitle = "Enchanting";
                } else if (mod == ModuleType.SMITHING) {
                    cardTitle = "Smithing";
                } else {
                    cardTitle = mod.getTitle().replace(" Module", "").replace(" Station", "");
                }
                drawFlatText(graphics, cardTitle, cardX + 26, cardY + 7, titleCol);

                if (unlocked) {
                    drawFlatText(graphics, "\u2022 READY", cardX + 26, cardY + 20, 0xFF2ECC71);
                } else {
                    drawFlatText(graphics, "\u2022 LOCKED", cardX + 26, cardY + 20, 0xFFE74C3C);
                }
            }

            // Footer hint
            drawFlatCenteredText(graphics, "Install cards in Left Rail to unlock", panelX + 110, panelY + 242, 0xFF5D6D7E);
        } else {
            renderFarmModulesDashboard(graphics, panelX, panelY, mouseX, mouseY);
        }
    }

    private void renderFarmModulesDashboard(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        drawFlatCenteredText(graphics, FarmType.values().length + " Farm & Forest Stations", panelX + 104, panelY + 26, 0xFF2ECC71);
        graphics.fill(panelX + 10, panelY + 36, panelX + 204, panelY + 37, 0xFF2A3644);

        int startRow = this.farmModulesScrollRow;
        int cardW = 95;
        int cardH = 38;
        FarmType[] allStations = FarmType.values();

        for (int r = 0; r < 4; r++) {
            int rowIdx = startRow + r;
            for (int c = 0; c < 2; c++) {
                int stationIdx = rowIdx * 2 + c;
                if (stationIdx >= allStations.length) break;

                FarmType ft = allStations[stationIdx];
                int cardX = panelX + 10 + c * 98;
                int cardY = panelY + 40 + r * 42;

                boolean hovered = insideRect(mouseX, mouseY, cardX, cardY, cardW, cardH);
                boolean isActive = this.menu.hasActiveFarmType(ft);
                boolean inInv = hasFarmChipInInventory(ft);

                int bgCol = isActive ? (hovered ? 0xFF1C422F : 0xFF143022)
                        : (inInv ? (hovered ? 0xFF243242 : 0xFF19222D)
                        : (hovered ? 0xFF1E1E24 : 0xFF14161A));
                int borderCol = isActive ? (hovered ? 0xFF4ADE80 : 0xFF2ECC71)
                        : (inInv ? (hovered ? 0xFF00E5FF : 0xFF35485E)
                        : (hovered ? 0xFF5A4A3B : 0xFF26262D));

                graphics.fill(cardX, cardY, cardX + cardW, cardY + cardH, bgCol);
                drawBoxOutline(graphics, cardX, cardY, cardW, cardH, borderCol);

                // Icon
                graphics.item(new ItemStack(ft.getPrimaryDrop()), cardX + 4, cardY + 11);

                // Title (short name)
                String shortName = ft.getDisplayName().replace(" Farm Chip", "").replace(" Forest Chip", "");
                int titleCol = isActive ? 0xFF4ADE80 : (inInv ? 0xFFFFFFFF : 0xFF94A3B8);

                // Available text width: card width minus icon (20px), left margin (4px), and right padding (3px) = 68px
                int textStartX = cardX + 24;
                int maxTextWidth = cardW - 27;

                // Ensure card content never renders outside card bounds
                graphics.enableScissor(cardX, cardY, cardX + cardW, cardY + cardH);

                // Render title cleanly truncated if it ever exceeds card width
                if (this.font.width(shortName) > maxTextWidth) {
                    shortName = this.font.plainSubstrByWidth(shortName, maxTextWidth - this.font.width("...")) + "...";
                }
                drawFlatText(graphics, shortName, textStartX, cardY + 5, titleCol);

                // Substrate badge: scale down slightly (0.82f) and truncate with ellipsis if still overflowing
                String fullSubstrate = ft.getSubstrate().getDisplayName();
                float subScale = 0.82f;
                int rawSubWidth = this.font.width(fullSubstrate);
                int scaledSubWidth = (int) (rawSubWidth * subScale);

                String displaySubstrate = fullSubstrate;
                if (scaledSubWidth > maxTextWidth) {
                    int targetUnscaledWidth = (int) (maxTextWidth / subScale);
                    int ellipsisWidth = this.font.width("...");
                    String trimmed = this.font.plainSubstrByWidth(fullSubstrate, targetUnscaledWidth - ellipsisWidth);
                    displaySubstrate = trimmed + "...";
                }

                graphics.pose().pushMatrix();
                graphics.pose().translate((float) textStartX, (float) (cardY + 16));
                graphics.pose().scale(subScale, subScale);
                graphics.text(this.font, displaySubstrate, 0, 0, ft.getSubstrate().getColor(), false);
                graphics.pose().popMatrix();

                // Status
                if (isActive) {
                    drawFlatText(graphics, "\u2022 ACTIVE", textStartX, cardY + 27, 0xFF2ECC71);
                } else if (inInv) {
                    drawFlatText(graphics, "\u2022 READY", textStartX, cardY + 27, 0xFF00E5FF);
                } else {
                    drawFlatText(graphics, "\u2022 STANDBY", textStartX, cardY + 27, 0xFF64748B);
                }

                graphics.disableScissor();
            }
        }

        // Scrollbar Track & Thumb
        graphics.fill(panelX + 209, panelY + 40, panelX + 214, panelY + 208, 0xFF14181E);
        drawBoxOutline(graphics, panelX + 209, panelY + 40, 5, 168, 0xFF2A3440);
        int totalStations = FarmType.values().length;
        int maxScroll = Math.max(1, (totalStations + 1) / 2 - 4);
        int thumbH = Math.max(20, (int) (168 * (4.0f / ((totalStations + 1) / 2.0f))));
        int thumbY = panelY + 40 + (int) ((168 - thumbH) * (this.farmModulesScrollRow / (float) maxScroll));
        graphics.fill(panelX + 210, thumbY, panelX + 213, thumbY + thumbH, this.isDraggingFarmScrollbar ? 0xFF00E5FF : 0xFF475569);

        // Footer hint
        drawFlatCenteredText(graphics, "Scroll \u2022 Click to view or install", panelX + 110, panelY + 212, 0xFF5D6D7E);
    }

    private void renderRightFarmPanel(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        int h = getCurrentScreenHeight();
        drawSidePanelChassis(graphics, panelX, panelY, 220, h);

        FarmType ft = this.menu.getActiveRightFarmType();
        if (ft == null) return;

        // Header Title: station display name centered at panelX + 110, panelY + 8
        String title = ft.getDisplayName().replace(" Chip", "");
        drawFlatCenteredText(graphics, title, panelX + 110, panelY + 8, 0xFFFFFFFF);

        // [ ◀ Farm Modules ] Back Button at panelX + 8, panelY + 22, 84, 13
        boolean backHovered = insideRect(mouseX, mouseY, panelX + 8, panelY + 22, 84, 13);
        graphics.fill(panelX + 8, panelY + 22, panelX + 92, panelY + 35, backHovered ? 0xFF2A3A4C : 0xFF1C242D);
        drawBoxOutline(graphics, panelX + 8, panelY + 22, 84, 13, backHovered ? 0xFF00E5FF : 0xFF3A4B5C);
        drawFlatCenteredText(graphics, "\u25C0 Farm Modules", panelX + 50, panelY + 25, backHovered ? 0xFF00E5FF : 0xFFBDC3C7);

        // Hydration status at panelX + 96, panelY + 25
        if (ft.requiresHydration()) {
            boolean hydrated = this.menu.isFarmHydrated();
            String hydText = hydrated ? "[Hydrated]" : "[Needs Water]";
            int hydColor = hydrated ? 0xFF3498DB : 0xFFE74C3C;
            drawFlatText(graphics, hydText, panelX + 96, panelY + 25, hydColor);
        } else {
            drawFlatText(graphics, "[Self-Sustaining]", panelX + 96, panelY + 25, 0xFF95A5A6);
        }

        // Bone Meal slot frame (slot at RIGHT_PANEL_REL_X + 166, 22)
        int bmx = panelX + 166;
        int bmy = panelY + 22;
        drawTechSlot(graphics, bmx, bmy);
        drawFlatCenteredText(graphics, "Bone Meal", bmx + 9, bmy - 9, 0xFF8899A6);
        if (this.menu.getFarmBoneMealContainer().getItem(0).isEmpty()) {
            graphics.fill(bmx + 5, bmy + 5, bmx + 11, bmy + 11, 0x33FFFFFF);
        }

        // Recessed 9x9 Grid Chassis (width: 166, height: 166 from panelX + 27 to panelX + 193, panelY + 44 to panelY + 210)
        graphics.fill(panelX + 27, panelY + 44, panelX + 193, panelY + 210, 0xFF14181E);
        drawBoxOutline(graphics, panelX + 27, panelY + 44, 166, 166, 0xFF2A3440);

        int maxAge = ft.getMaxAge();
        int activeCount = 0;
        int matureCount = 0;

        // 81 Slots in 9x9 Grid
        for (int r = 0; r < 9; r++) {
            for (int c = 0; c < 9; c++) {
                int idx = c + r * 9;
                int sx = panelX + 29 + c * 18;
                int sy = panelY + 46 + r * 18;

                drawTechSlot(graphics, sx, sy);

                if (idx == TerminalBlockEntity.WATER_SLOT_INDEX) {
                    // Center Water Reservoir Slot
                    boolean hydrated = this.menu.isFarmHydrated();
                    if (hydrated) {
                        graphics.fill(sx, sy, sx + 16, sy + 16, 0x551E88E5);
                        drawBoxOutline(graphics, sx - 1, sy - 1, 18, 18, 0xFF29B6F6);
                    } else {
                        // Faint blue droplet hint
                        graphics.fill(sx + 6, sy + 6, sx + 10, sy + 10, 0x4429B6F6);
                    }
                } else {
                    // Outer Plot Slots
                    ItemStack plotStack = this.menu.getFarmGridContainer().getItem(idx);
                    int stage = this.menu.getFarmGrowthStage(idx);
                    if (!plotStack.isEmpty()) {
                        activeCount++;
                        if (stage >= maxAge) {
                            matureCount++;
                            drawBoxOutline(graphics, sx - 1, sy - 1, 18, 18, 0xFFFFD700);
                        } else {
                            // Progress bar at bottom of slot
                            float pct = (maxAge > 0) ? Math.clamp((float) stage / (float) maxAge, 0f, 1f) : 0f;
                            int barW = (int) (14 * pct);
                            graphics.fill(sx + 1, sy + 13, sx + 15, sy + 15, 0xFF181C22);
                            graphics.fill(sx + 1, sy + 13, sx + 1 + barW, sy + 15, 0xFF2ECC71);
                        }
                    }
                }
            }
        }

        // Stats Footer
        drawFlatCenteredText(graphics, "Active: " + activeCount + "/80 | Ready: " + matureCount, panelX + 110, panelY + 214, 0xFF99AAB5);
        drawFlatCenteredText(graphics, "☀ Light Level: 15 (Simulated)", panelX + 110, panelY + 226, 0xFFF1C40F);
    }

    private void renderLeftPanel(GuiGraphicsExtractor graphics, LeftPanel panel, int mouseX, int mouseY) {
        int panelX = getLeftPanelX();
        int panelY = this.topPos;
        int h = getCurrentScreenHeight();
        drawSidePanelChassis(graphics, panelX, panelY, 220, h);

        if (panel == LeftPanel.UPGRADES) {
            renderUpgradesPanel(graphics, panelX, panelY, mouseX, mouseY);
        } else if (panel == LeftPanel.TRADING_HALL) {
            renderTradingHallPanel(graphics, panelX, panelY, mouseX, mouseY);
        } else if (panel == LeftPanel.FARM) {
            if (this.menu.hasModularHarvestCard()) {
                renderAgricultureSocketsPanel(graphics, panelX, panelY, mouseX, mouseY);
            } else {
                renderFarmPanel(graphics, panelX, panelY, mouseX, mouseY);
            }
        } else if (panel == LeftPanel.RANCHING) {
            renderRanchingLeftPanel(graphics, panelX, panelY, mouseX, mouseY);
        } else if (panel == LeftPanel.MOB_GRINDER) {
            renderMobGrinderLeftPanel(graphics, panelX, panelY, mouseX, mouseY);
        } else if (panel == LeftPanel.SECURITY) {
            renderSecurityLeftPanel(graphics, panelX, panelY, mouseX, mouseY);
        } else if (panel == LeftPanel.ROBOTS) {
            renderRobotsLeftPanel(graphics, panelX, panelY, mouseX, mouseY);
        } else if (panel == LeftPanel.SQUAD) {
            renderSquadLeftPanel(graphics, panelX, panelY, mouseX, mouseY);
        }
    }

    private List<com.cosmicchew.terminalmod.network.MekCalloutPayload> getFilteredSquadLogs() {
        List<com.cosmicchew.terminalmod.network.MekCalloutPayload> all = MekCalloutClientStore.getLogEntries();
        if (squadLogFilter == 0) return all;
        return all.stream().filter(p -> switch (squadLogFilter) {
            case 1 -> "COMBAT".equals(p.category().getFilterGroup());
            case 2 -> "MINING".equals(p.category().getFilterGroup());
            case 3 -> "SUPPORT".equals(p.category().getFilterGroup());
            case 4 -> p.severity() != com.cosmicchew.terminalmod.network.MekCalloutPayload.Severity.ROUTINE;
            default -> true;
        }).toList();
    }

    private void renderSquadLeftPanel(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        int fIdx = latestSquadSync != null ? latestSquadSync.formationIndex() : 0;
        float spacing = latestSquadSync != null ? latestSquadSync.spacing() : 5.0F;
        drawFlatText(graphics, Component.translatable("gui.aioterminalmod.terminal.squad_command").getString(), panelX + 8, panelY + 6, 0xFF00E5FF);
        String drawerLabel = squadDrawerMode == 0 ? "LOG" : (squadDrawerMode == 1 ? "STAT" : "ROST");
        drawSmallButton(graphics, panelX + 108, panelY + 4, 34, 11, drawerLabel, mouseX, mouseY);
        drawFlatText(graphics, String.format(java.util.Locale.US, "%.1fm", spacing), panelX + 146, panelY + 6, 0xFF93C5FD);

        drawSmallButton(graphics, panelX + 178, panelY + 4, 14, 11, "-", mouseX, mouseY);
        drawSmallButton(graphics, panelX + 196, panelY + 4, 14, 11, "+", mouseX, mouseY);

        if (squadDrawerMode == 1) {
            String[] tabs = {"ALL", "CMB", "MIN", "SUP", "WRN"};
            for (int i = 0; i < 5; i++) {
                int bx = panelX + 8 + i * 41;
                boolean sel = (i == squadLogFilter);
                boolean hov = insideRect(mouseX, mouseY, bx, panelY + 18, 39, 13);
                graphics.fill(bx, panelY + 18, bx + 39, panelY + 31, sel ? 0xFF16324A : (hov ? 0xFF1E293B : 0xFF111827));
                drawBoxOutline(graphics, bx, panelY + 18, 39, 13, sel ? 0xFF00E5FF : 0xFF2A3644);
                drawFlatCenteredText(graphics, tabs[i], bx + 19, panelY + 21, sel ? 0xFF00E5FF : 0xFFE2E8F0);
            }
            List<com.cosmicchew.terminalmod.network.MekCalloutPayload> logs = getFilteredSquadLogs();
            if (logs.isEmpty()) {
                drawFlatCenteredText(graphics, Component.translatable("gui.aioterminalmod.terminal.no_callouts").getString(),
                        panelX + 110, panelY + 86, 0xFF94A3B8);
            } else {
                for (int row = 0; row < 4; row++) {
                    int idx = squadLogScroll + row;
                    if (idx >= logs.size()) break;
                    var e = logs.get(idx);
                    int ey = panelY + 36 + row * 28;
                    graphics.fill(panelX + 8, ey, panelX + 212, ey + 25, 0xFF101722);
                    drawBoxOutline(graphics, panelX + 8, ey, 204, 25, e.category().getColor());
                    String logHeader = e.followerName() + " [" + e.pos().getX() + "," + e.pos().getY() + "," + e.pos().getZ() + "]";
                    if (this.font.width(logHeader) > 194) {
                        logHeader = this.font.plainSubstrByWidth(logHeader, 186) + "...";
                    }
                    drawFlatText(graphics, logHeader, panelX + 12, ey + 3, e.category().getColor());
                    String msg = e.message();
                    if (this.font.width(msg) > 194) {
                        msg = this.font.plainSubstrByWidth(msg, 186) + "...";
                    }
                    drawFlatText(graphics, msg, panelX + 12, ey + 13, 0xFFE2E8F0);
                }
            }
            drawSmallButton(graphics, panelX + 8, panelY + 150, 48, 13, "Prev", mouseX, mouseY);
            drawSmallButton(graphics, panelX + 60, panelY + 150, 48, 13, "Next", mouseX, mouseY);
            drawFlatText(graphics, logs.size() + " evt", panelX + 120, panelY + 153, 0xFF94A3B8);
            return;
        }

        if (squadDrawerMode == 2) {
            List<com.cosmicchew.terminalmod.network.TerminalSquadSyncPayload.FollowerEntry> followers =
                    latestSquadSync != null ? latestSquadSync.followers() : List.of();
            int kills = 0, dmgOut = 0, dmgIn = 0, mined = 0, restock = 0, stims = 0;
            long feSpent = 0L;
            for (var f : followers) {
                kills += f.kills();
                dmgOut += f.dmgDealt();
                dmgIn += f.dmgTaken();
                mined += f.blocksMined();
                restock += f.itemsRestocked();
                stims += f.stimsApplied();
                feSpent += f.feConsumed();
            }
            drawFlatText(graphics, Component.translatable("gui.aioterminalmod.terminal.sortie_summary").getString(),
                    panelX + 10, panelY + 24, 0xFF7DD3FC);
            drawFlatText(graphics, "Hostiles Defeated: " + kills, panelX + 12, panelY + 40, 0xFFFF552D);
            drawFlatText(graphics, "Damage Dealt / Taken: " + dmgOut + " / " + dmgIn, panelX + 12, panelY + 54, 0xFFE2E8F0);
            drawFlatText(graphics, "Ores & Blocks Mined: " + mined, panelX + 12, panelY + 68, 0xFFF59E0B);
            drawFlatText(graphics, "Items Restocked: " + restock, panelX + 12, panelY + 82, 0xFF00E5FF);
            drawFlatText(graphics, "Healing Stims Applied: " + stims, panelX + 12, panelY + 96, 0xFF10B981);
            drawFlatText(graphics, String.format(java.util.Locale.US, "Total FE Consumed: %,d FE", feSpent),
                    panelX + 12, panelY + 110, 0xFF93C5FD);
            drawSmallButton(graphics, panelX + 124, panelY + 150, 88, 13, "RESET STATS", mouseX, mouseY);
            return;
        }

        String[] formLabels = {"FREE", "WEDGE", "RING", "LINE"};
        for (int i = 0; i < 4; i++) {
            int bx = panelX + 8 + i * 52;
            boolean sel = (i == fIdx);
            boolean hov = insideRect(mouseX, mouseY, bx, panelY + 18, 48, 13);
            graphics.fill(bx, panelY + 18, bx + 48, panelY + 31, sel ? 0xFF16324A : (hov ? 0xFF1E293B : 0xFF111827));
            drawBoxOutline(graphics, bx, panelY + 18, 48, 13, sel ? 0xFF00E5FF : (hov ? 0xFF5A6E82 : 0xFF2A3644));
            drawFlatCenteredText(graphics, formLabels[i], bx + 24, panelY + 21, sel ? 0xFF00E5FF : 0xFFE2E8F0);
        }

        String[] orderLabels = {"FLW", "HLD", "GRD", "CHG", "RLY"};
        for (int i = 0; i < 5; i++) {
            int bx = panelX + 8 + i * 41;
            boolean hov = insideRect(mouseX, mouseY, bx, panelY + 34, 39, 13);
            graphics.fill(bx, panelY + 34, bx + 39, panelY + 47, hov ? 0xFF1E3A5F : 0xFF122132);
            drawBoxOutline(graphics, bx, panelY + 34, 39, 13, hov ? 0xFF38BDF8 : 0xFF2A4A68);
            drawFlatCenteredText(graphics, orderLabels[i], bx + 19, panelY + 37, 0xFFE2E8F0);
        }

        List<com.cosmicchew.terminalmod.network.TerminalSquadSyncPayload.FollowerEntry> followers =
                latestSquadSync != null ? latestSquadSync.followers() : List.of();
        if (followers.isEmpty()) {
            drawFlatCenteredText(graphics, Component.translatable("gui.aioterminalmod.terminal.no_followers").getString(),
                    panelX + 110, panelY + 95, 0xFF94A3B8);
            return;
        }

        this.squadScrollOffset = Mth.clamp(this.squadScrollOffset, 0, Math.max(0, followers.size() - 3));
        for (int row = 0; row < 3; row++) {
            int idx = squadScrollOffset + row;
            if (idx >= followers.size()) break;
            var f = followers.get(idx);
            int cy = panelY + 52 + row * 38;
            graphics.fill(panelX + 8, cy, panelX + 212, cy + 35, 0xFF101722);
            var chipType = com.cosmicchew.terminalmod.item.MindChipType.byIndex(f.chipOrdinal());
            int accent = chipType != null ? chipType.getGuiColor() : 0xFF475569;
            drawBoxOutline(graphics, panelX + 8, cy, 204, 35, accent);

            String tierStr = f.chipTier() == 3 ? "III" : (f.chipTier() == 2 ? "II" : "I");
            String chipShort = chipType != null ? chipType.getId().toUpperCase(java.util.Locale.ROOT) + " " + tierStr : "NO CHIP";
            String cardTitle = f.name() + " [" + chipShort + "]";
            if (this.font.width(cardTitle) > 194) {
                cardTitle = this.font.plainSubstrByWidth(cardTitle, 186) + "...";
            }
            drawFlatText(graphics, cardTitle, panelX + 12, cy + 3, 0xFFE2E8F0);

            int fePct = f.maxEnergy() > 0 ? Math.round((f.energy() * 100.0F) / f.maxEnergy()) : 0;
            int hpPct = f.maxHp() > 0 ? Math.round((f.hp() * 100.0F) / f.maxHp()) : 0;
            String statsLine = String.format("HP:%d%% FE:%d%% (%d,%d,%d)",
                    hpPct, fePct, f.pos().getX(), f.pos().getY(), f.pos().getZ());
            if (this.font.width(statsLine) > 194) {
                statsLine = this.font.plainSubstrByWidth(statsLine, 186) + "...";
            }
            drawFlatText(graphics, statsLine, panelX + 12, cy + 12, 0xFF94A3B8);

            boolean isHold = (f.commandMode() == com.cosmicchew.terminalmod.item.MekFollowerCommandMode.HOLD.getIndex());
            String postStr = isHold ? "HOL" : "FLW";
            int postBg = isHold ? 0xFF2D2514 : 0xFF123542;
            drawSmallCustomButton(graphics, panelX + 126, cy + 20, 26, 12, postStr, postBg, mouseX, mouseY);
            drawSmallButton(graphics, panelX + 154, cy + 20, 26, 12, "GUI", mouseX, mouseY);
            drawSmallButton(graphics, panelX + 182, cy + 20, 26, 12, "PKG", mouseX, mouseY);
        }
    }

    private void renderRobotsLeftPanel(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        drawFlatCenteredText(graphics, Component.translatable("gui.aioterminalmod.terminal.linked_robots").getString(), panelX + 110, panelY + 8, 0xFF00E5FF);

        List<com.cosmicchew.terminalmod.network.TerminalLinkedRobotsSyncPayload.RobotEntry> robots =
                (latestRobotsSync != null && latestRobotsSync.containerId() == this.menu.containerId)
                        ? latestRobotsSync.robots() : List.of();

        if (robots.isEmpty()) {
            drawFlatCenteredText(graphics, Component.translatable("gui.aioterminalmod.terminal.no_linked_robots").getString(), panelX + 110, panelY + 76, 0xFF94A3B8);
            return;
        }

        this.selectedRobotIndex = Mth.clamp(this.selectedRobotIndex, 0, robots.size() - 1);
        for (int i = 0; i < Math.min(3, robots.size()); i++) {
            var r = robots.get(i);
            int ry = panelY + 24 + i * 16;
            boolean sel = (i == this.selectedRobotIndex);
            boolean hov = insideRect(mouseX, mouseY, panelX + 8, ry, 204, 14);
            graphics.fill(panelX + 8, ry, panelX + 212, ry + 14, sel ? 0xFF16324A : (hov ? 0xFF1E293B : 0xFF111827));
            drawBoxOutline(graphics, panelX + 8, ry, 204, 14, sel ? 0xFF00E5FF : 0xFF2A3644);
            int pct = r.maxEnergy() > 0 ? Math.round((r.energy() * 100.0F) / r.maxEnergy()) : 0;
            String label = String.format("#%d %s (%d%%)", i + 1, robotStatusShort(r.status()), pct);
            drawFlatText(graphics, label, panelX + 12, ry + 3, sel ? 0xFF00E5FF : 0xFFE2E8F0);
        }

        var sel = robots.get(this.selectedRobotIndex);
        int pct = sel.maxEnergy() > 0 ? Math.round((sel.energy() * 100.0F) / sel.maxEnergy()) : 0;
        drawFlatText(graphics, String.format("Pos: %d, %d, %d | FE: %d%%",
                sel.pos().getX(), sel.pos().getY(), sel.pos().getZ(), pct), panelX + 10, panelY + 76, 0xFF94A3B8);
        drawFlatText(graphics, "Cargo Inventory:", panelX + 10, panelY + 88, 0xFF7DD3FC);

        int gridX = panelX + 29;
        int gridY = panelY + 99;
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 9; col++) {
                int slotIdx = row * 9 + col;
                int sx = gridX + col * 18;
                int sy = gridY + row * 18;
                drawTechSlot(graphics, sx, sy);
                if (slotIdx < sel.cargo().size()) {
                    ItemStack st = sel.cargo().get(slotIdx);
                    if (!st.isEmpty()) {
                        graphics.item(st, sx, sy);
                        graphics.itemDecorations(this.font, st, sx, sy);
                    }
                }
            }
        }

        boolean padHov = insideRect(mouseX, mouseY, panelX + 8, panelY + 148, 98, 15);
        graphics.fill(panelX + 8, panelY + 148, panelX + 106, panelY + 163, padHov ? 0xFF1D4ED8 : 0xFF1E3A8A);
        drawBoxOutline(graphics, panelX + 8, panelY + 148, 98, 15, padHov ? 0xFF60A5FA : 0xFF3B82F6);
        drawFlatCenteredText(graphics, Component.translatable("gui.aioterminalmod.terminal.return_pad").getString(), panelX + 57, panelY + 152, 0xFFFFFFFF);

        boolean recHov = insideRect(mouseX, mouseY, panelX + 114, panelY + 148, 98, 15);
        graphics.fill(panelX + 114, panelY + 148, panelX + 212, panelY + 163, recHov ? 0xFF0E7490 : 0xFF155E75);
        drawBoxOutline(graphics, panelX + 114, panelY + 148, 98, 15, recHov ? 0xFF22D3EE : 0xFF06B6D4);
        drawFlatCenteredText(graphics, Component.translatable("gui.aioterminalmod.terminal.recall_bot").getString(), panelX + 163, panelY + 152, 0xFFFFFFFF);
    }

    private static String robotStatusShort(int status) {
        return switch (status) {
            case com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity.STATUS_BUILDING -> "Building";
            case com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity.STATUS_RESTOCKING -> "Restock";
            case com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity.STATUS_MISSING_ITEMS -> "Missing";
            case com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity.STATUS_LOW_BATTERY -> "To Pad";
            case com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity.STATUS_CHARGING -> "Charging";
            case com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity.STATUS_RETURNING -> "To Term";
            case com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity.STATUS_DEPLETED -> "Depleted";
            case com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity.STATUS_NO_POWER_CELL -> "No Cell";
            case com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity.STATUS_NO_TERMINAL -> "Unbound";
            case com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity.STATUS_AT_TERMINAL -> "At Term";
            case com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity.STATUS_BUILD_COMPLETE_UNLINKED -> "Done";
            default -> "Idle";
        };
    }

    private void renderMobGrinderLeftPanel(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        // Header Title
        drawFlatCenteredText(graphics, "Mob Grinder Module", panelX + 110, panelY + 8, 0xFFFFFFFF);

        // Eject Module button
        if (this.menu.hasMobGrindModule()) {
            int ejX = panelX + 73;
            int ejY = panelY + 22;
            boolean ejHover = insideRect(mouseX, mouseY, ejX, ejY, 74, 14);
            graphics.fill(ejX, ejY, ejX + 74, ejY + 14, ejHover ? 0xFFC0392B : 0xFF8B2500);
            drawBoxOutline(graphics, ejX, ejY, 74, 14, ejHover ? 0xFFFF5555 : 0xFFE74C3C);
            drawFlatCenteredText(graphics, "EJECT MODULE", ejX + 37, ejY + 3, 0xFFFFFFFF);
        }

        // Subtitle
        drawFlatCenteredText(graphics, "Canister Containment", panelX + 110, panelY + 40, 0xFFE74C3C);

        // Canister Slot Frame at panelX + 101, panelY + 68
        int slotX = panelX + 101;
        int slotY = panelY + 68;
        drawTechSlot(graphics, slotX, slotY);

        ItemStack canister = this.menu.getMobCanister();
        boolean hasCanister = !canister.isEmpty() && canister.getItem() instanceof com.cosmicchew.terminalmod.item.MobCanisterItem;
        boolean canisterDepleted = hasCanister && com.cosmicchew.terminalmod.item.MobCanisterItem.isDepleted(canister);

        if (!hasCanister) {
            // Draw ghost red canister silhouette
            graphics.fill(slotX + 5, slotY + 4, slotX + 11, slotY + 12, 0x44E74C3C);
            drawFlatCenteredText(graphics, "Insert [Mob] Canister", panelX + 110, panelY + 56, 0xFF8899A6);
        } else {
            String mobName = com.cosmicchew.terminalmod.item.MobCanisterItem.resolveMobDisplayName(canister);
            drawFlatCenteredText(graphics, mobName + " Canister", panelX + 110, panelY + 56, canisterDepleted ? 0xFFFF5555 : 0xFFFFD700);

            // Eject Canister Button
            int cEjX = panelX + 78;
            int cEjY = panelY + 88;
            boolean cEjHover = insideRect(mouseX, mouseY, cEjX, cEjY, 64, 12);
            graphics.fill(cEjX, cEjY, cEjX + 64, cEjY + 12, cEjHover ? 0xFFC0392B : 0xFF6C2B2B);
            drawBoxOutline(graphics, cEjX, cEjY, 64, 12, cEjHover ? 0xFFFF5555 : 0xFF9E3D3D);
            drawFlatCenteredText(graphics, "EJECT CANISTER", cEjX + 32, cEjY + 2, 0xFFFFFFFF);
        }

        // Status Card
        int infoY = panelY + 104;
        int infoH = Math.max(132, getCurrentScreenHeight() - (infoY - panelY) - 10);
        graphics.fill(panelX + 12, infoY, panelX + 208, infoY + infoH, 0xFF141A22);
        drawBoxOutline(graphics, panelX + 12, infoY, 196, infoH, canisterDepleted ? 0xFFE74C3C : 0xFF2A3440);

        int boxX = panelX + 12;
        int boxW = 196;
        int pad = 6;
        int innerX = boxX + pad;
        int maxInnerWidth = boxW - (pad * 2);

        int textY = infoY + 6;
        textY = drawWrappedText(graphics, Component.literal("Containment: Single-Chamber Core"), innerX, textY, maxInnerWidth, 0xFFE74C3C, 1);
        String grinderState = !hasCanister ? "Awaiting Canister" : (canisterDepleted ? "DEPLETED — Recharge!" : "Active");
        int grinderStateCol = !hasCanister ? 0xFFFFA000 : (canisterDepleted ? 0xFFFF4444 : 0xFF2ECC71);
        textY = drawWrappedText(graphics, Component.literal("Grinder: " + grinderState), innerX, textY, maxInnerWidth, grinderStateCol, 1);
        if (hasCanister) {
            int remDur = com.cosmicchew.terminalmod.item.MobCanisterItem.getRemainingDurability(canister);
            int maxDur = com.cosmicchew.terminalmod.item.MobCanisterItem.getMaxDurability(canister);
            int durCol = canisterDepleted ? 0xFFFF4444 : (remDur * 5 <= maxDur ? 0xFFFFAA00 : 0xFF2ECC71);
            textY = drawWrappedText(graphics, Component.literal(String.format(java.util.Locale.US, "Durability: %,d / %,d cycles", remDur, maxDur)), innerX, textY, maxInnerWidth, durCol, 1);
        }
        textY = drawWrappedText(graphics, Component.literal("Energy / Cycle: " + com.cosmicchew.terminalmod.config.ServerConfig.getMobGrinderEnergyPerCycle() + " FE"), innerX, textY, maxInnerWidth, 0xFF00E5FF, 1);

        int cycleTicks = com.cosmicchew.terminalmod.config.ServerConfig.getMobGrinderCycleTicks();
        textY = drawWrappedText(graphics, Component.literal("Cycle Duration: " + (cycleTicks / 20) + "s (" + cycleTicks + "t)"), innerX, textY, maxInnerWidth, 0xFFAAAAAA, 1);
        textY += 2;

        textY = drawWrappedText(graphics, Component.literal("Progression & Recharge:"), innerX, textY, maxInnerWidth, 0xFFFFFFFF, 1);
        textY = drawWrappedText(graphics, Component.literal("1. Hunt mobs for Mob Essence"), innerX + 4, textY, maxInnerWidth - 4, 0xFF94A3B8, 0);
        textY = drawWrappedText(graphics, Component.literal("2. Craft Core in Essence Chamber"), innerX + 4, textY, maxInnerWidth - 4, 0xFF94A3B8, 0);
        textY = drawWrappedText(graphics, Component.literal("3. Compress Core + Empty Canister"), innerX + 4, textY, maxInnerWidth - 4, 0xFF94A3B8, 0);
        textY = drawWrappedText(graphics, Component.literal("4. Recharge in Compression Machine with Essence"), innerX + 4, textY, maxInnerWidth - 4, 0xFF7FDBFF, 0);
    }

    private void renderMobGrinderRightPanel(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        int h = getCurrentScreenHeight();
        drawSidePanelChassis(graphics, panelX, panelY, 220, h);

        // Header Title
        drawFlatCenteredText(graphics, "Terminal Mob Grinder", panelX + 110, panelY + 8, 0xFFFFFFFF);

        ItemStack canister = this.menu.getMobCanister();
        boolean hasCanister = !canister.isEmpty() && canister.getItem() instanceof com.cosmicchew.terminalmod.item.MobCanisterItem;
        boolean canisterDepleted = hasCanister && com.cosmicchew.terminalmod.item.MobCanisterItem.isDepleted(canister);

        boolean hasPower = this.menu.hasPower();
        int fePerCycle = com.cosmicchew.terminalmod.config.ServerConfig.getMobGrinderEnergyPerCycle();
        int cycleTicks = Math.max(1, com.cosmicchew.terminalmod.config.ServerConfig.getMobGrinderCycleTicks());
        int fePerTick = Math.max(1, (fePerCycle + cycleTicks - 1) / cycleTicks);

        String upkeepText;
        int upkeepColor;
        if (!hasPower) {
            upkeepText = "⚡ NO POWER";
            upkeepColor = 0xFFFF3333;
        } else if (canisterDepleted) {
            upkeepText = "⚡ Upkeep: 0 FE/t (DEPLETED)";
            upkeepColor = 0xFFFF5555;
        } else if (hasCanister) {
            upkeepText = "⚡ Active Upkeep: [" + fePerTick + " FE/t]";
            upkeepColor = 0xFF00E5FF;
        } else {
            upkeepText = "⚡ Upkeep: 0 FE/t (Idle)";
            upkeepColor = 0xFF8899A6;
        }
        drawFlatCenteredText(graphics, upkeepText, panelX + 110, panelY + 22, upkeepColor);

        // Divider
        drawGroove(graphics, panelX + 10, panelY + 34, 200);

        if (!hasCanister) {
            // Empty Canister Prompt
            int emptyY = panelY + 70;
            graphics.fill(panelX + 20, emptyY, panelX + 200, emptyY + 80, 0xFF141A22);
            drawBoxOutline(graphics, panelX + 20, emptyY, 180, 80, 0xFF2A3440);
            drawFlatCenteredText(graphics, "NO MOB CANISTER LOADED", panelX + 110, emptyY + 16, 0xFFFFA000);
            drawFlatCenteredText(graphics, "Insert a [Mob] Canister", panelX + 110, emptyY + 34, 0xFFCBD5E1);
            drawFlatCenteredText(graphics, "into Left Rail containment slot", panelX + 110, emptyY + 48, 0xFF8899A6);
            return;
        }

        com.cosmicchew.terminalmod.item.MobCanisterItem mci = (com.cosmicchew.terminalmod.item.MobCanisterItem) canister.getItem();
        com.cosmicchew.terminalmod.mobgrind.MobGrindType mobType = mci.getMobType();
        String mobName = com.cosmicchew.terminalmod.item.MobCanisterItem.resolveMobDisplayName(canister);
        String tierLabel = com.cosmicchew.terminalmod.item.MobCanisterItem.getTierLabel(canister);
        int remDur = com.cosmicchew.terminalmod.item.MobCanisterItem.getRemainingDurability(canister);
        int maxDur = com.cosmicchew.terminalmod.item.MobCanisterItem.getMaxDurability(canister);
        float durRatio = maxDur > 0 ? Math.clamp((float) remDur / (float) maxDur, 0f, 1f) : 0f;

        // Active Mob Information Plate (panelX + 12, panelY + 40, w: 196, h: 46)
        graphics.fill(panelX + 12, panelY + 40, panelX + 208, panelY + 86, canisterDepleted ? 0xFF241418 : 0xFF141A22);
        int borderCol = canisterDepleted ? 0xFFFF3333 : (mobType != null ? (0xFF000000 | mobType.getPrimaryColor()) : 0xFFE74C3C);
        drawBoxOutline(graphics, panelX + 12, panelY + 40, 196, 46, borderCol);

        // Mob Name
        drawFlatCenteredText(graphics, mobName.toUpperCase(), panelX + 110, panelY + 46, canisterDepleted ? 0xFFFF5555 : 0xFFFFD700);

        if (canisterDepleted) {
            drawFlatCenteredText(graphics, "● DEPLETED — Grinding Paused", panelX + 110, panelY + 58, 0xFFFF4444);
            drawFlatCenteredText(graphics, "Recharge with " + mobName + " Essence", panelX + 110, panelY + 70, 0xFFFFA000);
        } else {
            drawFlatCenteredText(graphics, "● Automated Simulated Grinding", panelX + 110, panelY + 58, 0xFF2ECC71);
            drawFlatCenteredText(graphics, tierLabel + " Tier • Dynamic Loot Table", panelX + 110, panelY + 70, 0xFF8899A6);
        }

        // Canister Durability Bar (panelX + 16, panelY + 92, w: 188, h: 14)
        int durBarX = panelX + 16;
        int durBarY = panelY + 92;
        int durBarW = 188;
        int durBarH = 14;
        graphics.fill(durBarX, durBarY, durBarX + durBarW, durBarY + durBarH, 0xFF10141A);
        drawBoxOutline(graphics, durBarX, durBarY, durBarW, durBarH, canisterDepleted ? 0xFFFF3333 : 0xFF2A3440);
        int durFillW = (int) (durRatio * (durBarW - 2));
        if (durFillW > 0) {
            int durBarCol = durRatio > 0.5f ? 0xFF2ECC71 : (durRatio > 0.2f ? 0xFFF39C12 : 0xFFE74C3C);
            graphics.fill(durBarX + 1, durBarY + 1, durBarX + 1 + durFillW, durBarY + durBarH - 1, durBarCol);
        }
        String durStr = canisterDepleted
                ? "DEPLETED (0 / " + maxDur + ")"
                : String.format(java.util.Locale.US, "Durability: %,d / %,d", remDur, maxDur);
        drawFlatCenteredText(graphics, durStr, durBarX + durBarW / 2, durBarY + 3, canisterDepleted ? 0xFFFF7675 : 0xFFFFFFFF);

        // Simulation Progress Bar (panelX + 16, panelY + 110, w: 188, h: 16)
        int barX = panelX + 16;
        int barY = panelY + 110;
        int barW = 188;
        int barH = 16;

        int progress = canisterDepleted ? 0 : this.menu.getMobGrinderProgress();
        float ratio = Math.clamp((float) progress / (float) cycleTicks, 0f, 1f);

        graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF10141A);
        drawBoxOutline(graphics, barX, barY, barW, barH, 0xFF2A3440);

        int fillW = (int) (ratio * (barW - 2));
        if (fillW > 0) {
            graphics.fill(barX + 1, barY + 1, barX + 1 + fillW, barY + barH - 1, 0xFFE74C3C);
            graphics.fill(barX + fillW, barY + 1, barX + 1 + fillW, barY + barH - 1, 0xFFFF7675);
        }

        int pct = (int) (ratio * 100);
        String progStr = canisterDepleted
                ? "PAUSED — Recharge Canister"
                : pct + "% (" + (progress / 20) + "s / " + (cycleTicks / 20) + "s)";
        drawFlatCenteredText(graphics, progStr, barX + barW / 2, barY + 4, canisterDepleted ? 0xFFFF9999 : 0xFFFFFFFF);

        // Information / Signature Drop Showcase
        int dropsY = panelY + 132;
        int dropsH = Math.max(92, h - (dropsY - panelY) - 10);
        graphics.fill(panelX + 12, dropsY, panelX + 208, dropsY + dropsH, 0xFF141A22);
        drawBoxOutline(graphics, panelX + 12, dropsY, 196, dropsH, 0xFF2A3440);

        int boxX = panelX + 12;
        int boxW = 196;
        int pad = 6;
        int innerX = boxX + pad;
        int maxInnerWidth = boxW - (pad * 2);

        int textY = dropsY + 6;
        textY = drawWrappedText(graphics, Component.literal("Loot & Durability Details:"), innerX, textY, maxInnerWidth, 0xFFFFFFFF, 1);
        textY = drawWrappedText(graphics, Component.literal("• Consumes 1 durability per completed cycle"), innerX + 4, textY, maxInnerWidth - 4, 0xFFCBD5E1, 0);
        textY = drawWrappedText(graphics, Component.literal("• Never destroyed at 0 — pauses safely"), innerX + 4, textY, maxInnerWidth - 4, 0xFFCBD5E1, 0);

        if (mobType != null && mobType.getSignatureDrop() != null && mobType.getSignatureDrop() != net.minecraft.world.item.Items.AIR) {
            String dropName = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(mobType.getSignatureDrop()).getPath().replace('_', ' ');
            textY = drawWrappedText(graphics, Component.literal("• Primary Drop: " + dropName), innerX + 4, textY, maxInnerWidth - 4, 0xFFF1C40F, 0);
        }

        int rechargeCost = com.cosmicchew.terminalmod.config.ServerConfig.getMobCanisterRechargeEssenceCost();
        textY = drawWrappedText(graphics, Component.literal("• Recharge: " + mobName + " Essence (" + rechargeCost + "x = 100%) in Compression Machine"), innerX + 4, textY, maxInnerWidth - 4, 0xFF00E5FF, 0);
        textY = drawWrappedText(graphics, Component.literal("• Auto-deposits into Terminal storage"), innerX + 4, textY, maxInnerWidth - 4, 0xFF2ECC71, 0);
    }

    private void renderRanchingLeftPanel(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        // Header Title
        drawFlatCenteredText(graphics, "Modular Husbandry", panelX + 110, panelY + 8, 0xFFFFFFFF);

        // Eject Card button (centered below header to prevent text collision)
        if (this.menu.hasModularRanchingCard()) {
            int ejX = panelX + 73;
            int ejY = panelY + 22;
            boolean ejHover = insideRect(mouseX, mouseY, ejX, ejY, 74, 14);
            graphics.fill(ejX, ejY, ejX + 74, ejY + 14, ejHover ? 0xFFC0392B : 0xFF8B2500);
            drawBoxOutline(graphics, ejX, ejY, 74, 14, ejHover ? 0xFFFF5555 : 0xFFE74C3C);
            drawFlatCenteredText(graphics, "EJECT CARD", ejX + 37, ejY + 3, 0xFFFFFFFF);
        }

        // Subtitle
        drawFlatCenteredText(graphics, "Automated Ranching Sockets", panelX + 110, panelY + 40, 0xFF00E5FF);

        // Status Card
        int infoY = panelY + 54;
        int infoH = Math.max(178, getCurrentScreenHeight() - (infoY - panelY) - 10);
        graphics.fill(panelX + 12, infoY, panelX + 208, infoY + infoH, 0xFF141A22);
        drawBoxOutline(graphics, panelX + 12, infoY, 196, infoH, 0xFF2A3440);

        int boxX = panelX + 12;
        int boxW = 196;
        int pad = 6;
        int innerX = boxX + pad; // panelX + 18 (guarantees at least 6px padding on left)
        int maxInnerWidth = boxW - (pad * 2); // 184 (guarantees at least 6px padding on right)

        int textY = infoY + 6;
        textY = drawWrappedText(graphics, Component.literal("Husbandry Bays: 4 Automated Sockets"), innerX, textY, maxInnerWidth, 0xFFF59E0B, 1);
        textY = drawWrappedText(graphics, Component.literal("Status: Right-Rail Panel Active"), innerX, textY, maxInnerWidth, 0xFF2ECC71, 1);
        textY = drawWrappedText(graphics, Component.literal("Energy / Cycle: " + com.cosmicchew.terminalmod.config.ServerConfig.getRanchingEnergyPerCycle() + " FE"), innerX, textY, maxInnerWidth, 0xFF00E5FF, 1);

        int cycleTicks = com.cosmicchew.terminalmod.config.ServerConfig.getRanchingCycleTicks();
        textY = drawWrappedText(graphics, Component.literal("Cycle Duration: " + (cycleTicks / 20) + "s (" + cycleTicks + "t)"), innerX, textY, maxInnerWidth, 0xFFAAAAAA, 1);
        textY += 3;

        textY = drawWrappedText(graphics, Component.literal("Supported Animals:"), innerX, textY, maxInnerWidth, 0xFFFFFFFF, 1);
        textY = drawWrappedText(graphics, Component.literal("• Cow: Leather, Beef, Milk"), innerX + 4, textY, maxInnerWidth - 4, 0xFFCBD5E1, 0);
        textY = drawWrappedText(graphics, Component.literal("• Sheep: Wool, Mutton"), innerX + 4, textY, maxInnerWidth - 4, 0xFFCBD5E1, 0);
        textY = drawWrappedText(graphics, Component.literal("• Chicken: Egg, Feather, Meat"), innerX + 4, textY, maxInnerWidth - 4, 0xFFCBD5E1, 0);
        textY = drawWrappedText(graphics, Component.literal("• Bee: Honeycomb, Honey (Hive)"), innerX + 4, textY, maxInnerWidth - 4, 0xFFCBD5E1, 0);
        textY = drawWrappedText(graphics, Component.literal("• Squid: Ink Sac / Glow Ink"), innerX + 4, textY, maxInnerWidth - 4, 0xFFCBD5E1, 0);
        textY = drawWrappedText(graphics, Component.literal("• Frog: Froglight, Slimeball"), innerX + 4, textY, maxInnerWidth - 4, 0xFFCBD5E1, 0);
        textY = drawWrappedText(graphics, Component.literal("• Sniffer: Seeds, Pods, Moss"), innerX + 4, textY, maxInnerWidth - 4, 0xFFCBD5E1, 0);
        textY += 3;

        textY = drawWrappedText(graphics, Component.literal("Instructions:"), innerX, textY, maxInnerWidth, 0xFF00E5FF, 1);
        textY = drawWrappedText(graphics, Component.literal("1. Right-click adult animal with Capsule"), innerX + 4, textY, maxInnerWidth - 4, 0xFF94A3B8, 0);
        textY = drawWrappedText(graphics, Component.literal("2. Insert capsule in Right-Rail bay"), innerX + 4, textY, maxInnerWidth - 4, 0xFF94A3B8, 0);
        textY = drawWrappedText(graphics, Component.literal("3. System auto-deposits mob drops"), innerX + 4, textY, maxInnerWidth - 4, 0xFF94A3B8, 0);
    }

    private void renderSecurityLeftPanel(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        SecurityMode mode = this.menu.getClientSecurityMode();

        // 1. Header Title
        drawFlatCenteredText(graphics, "Security & Permissions", panelX + 110, panelY + 8, 0xFFFFD700);

        // 2. Owner & Role Subtitles
        String ownerName = this.menu.getClientOwnerName();
        UUID ownerUuid = this.menu.getClientOwnerUuid();
        boolean hasOwner = (ownerUuid != null) || (!ownerName.isEmpty() && !"Unclaimed".equalsIgnoreCase(ownerName));
        String ownerDisplay = hasOwner ? ownerName : "Unclaimed";
        drawFlatText(graphics, Component.literal("Owner: ").withStyle(ChatFormatting.GRAY).append(Component.literal(ownerDisplay).withStyle(ChatFormatting.YELLOW)), panelX + 10, panelY + 22, 0xFFFFFFFF);

        // Legacy Claim Ownership Button (Strictly only when unclaimed)
        if (!hasOwner) {
            int claimBtnX = panelX + 115;
            int claimBtnY = panelY + 20;
            int claimBtnW = 97;
            int claimBtnH = 14;
            boolean claimHover = insideRect(mouseX, mouseY, claimBtnX, claimBtnY, claimBtnW, claimBtnH);
            graphics.fill(claimBtnX, claimBtnY, claimBtnX + claimBtnW, claimBtnY + claimBtnH, claimHover ? 0xFF065F46 : 0xFF064E3B);
            drawBoxOutline(graphics, claimBtnX, claimBtnY, claimBtnW, claimBtnH, claimHover ? 0xFF34D399 : 0xFF059669);
            drawFlatCenteredText(graphics, "Claim Ownership", claimBtnX + claimBtnW / 2, claimBtnY + 3, 0xFF34D399);
        }

        AccessRole myRole = this.menu.getEffectiveAccessRole();
        drawFlatText(graphics, Component.literal("Your Access: ").withStyle(ChatFormatting.GRAY).append(myRole.getFormattedComponent()), panelX + 10, panelY + 34, 0xFFFFFFFF);

        // Divider
        graphics.fill(panelX + 8, panelY + 46, panelX + 212, panelY + 47, 0xFF2A3644);

        // 3. Security Mode Cycle Button
        int btnX = panelX + 8;
        int btnY = panelY + 50;
        int btnW = 204;
        int btnH = 20;
        boolean btnHovered = insideRect(mouseX, mouseY, btnX, btnY, btnW, btnH);
        graphics.fill(btnX, btnY, btnX + btnW, btnY + btnH, btnHovered ? 0xFF2D3748 : 0xFF1A202C);
        drawBoxOutline(graphics, btnX, btnY, btnW, btnH, btnHovered ? 0xFF00D2D3 : 0xFF3A4450);

        String modeLabel = "Mode: " + mode.name().replace('_', ' ');
        drawFlatCenteredText(graphics, modeLabel, btnX + btnW / 2, btnY + 6, mode.getArgbColor());

        // Mode Description
        String modeDesc = mode.getDescription();
        if (this.font.width(modeDesc) > btnW - 4) {
            modeDesc = this.font.plainSubstrByWidth(modeDesc, btnW - 12) + "...";
        }
        drawFlatText(graphics, Component.literal(modeDesc).withStyle(ChatFormatting.ITALIC), btnX + 2, btnY + 23, 0xFFB8C0CC);

        // Divider
        graphics.fill(panelX + 8, panelY + 84, panelX + 212, panelY + 85, 0xFF2A3644);

        // 4. Panel Content depending on Mode
        if (mode == SecurityMode.PUBLIC) {
            int textY = panelY + 92;
            drawFlatText(graphics, "• All players have Full Access.", panelX + 10, textY, 0xFF00E676);
            drawFlatText(graphics, "• Anyone can view, deposit, and extract", panelX + 10, textY + 12, 0xFFA0AEC0);
            drawFlatText(graphics, "  items and fluids from storage.", panelX + 10, textY + 22, 0xFFA0AEC0);
            drawFlatText(graphics, "• Module slots & security settings", panelX + 10, textY + 36, 0xFFA0AEC0);
            drawFlatText(graphics, "  remain protected by the Owner.", panelX + 10, textY + 46, 0xFFA0AEC0);
        } else if (mode == SecurityMode.PRIVATE) {
            int textY = panelY + 92;
            drawFlatText(graphics, "• Terminal is completely Private.", panelX + 10, textY, 0xFFFF1744);
            drawFlatText(graphics, "• Only the owner can open or link", panelX + 10, textY + 12, 0xFFA0AEC0);
            drawFlatText(graphics, "  to this Terminal.", panelX + 10, textY + 22, 0xFFA0AEC0);
            drawFlatText(graphics, "• Breaking this block is restricted", panelX + 10, textY + 36, 0xFFA0AEC0);
            drawFlatText(graphics, "  exclusively to the Owner.", panelX + 10, textY + 46, 0xFFA0AEC0);
        } else if (mode == SecurityMode.WHITELIST) {
            // Whitelist Mode: Access Card Drop Zone & List
            int cardDropY = panelY + 88;
            boolean dropHover = insideRect(mouseX, mouseY, btnX, cardDropY, btnW, 20);
            ItemStack carried = this.menu.getCarried();
            boolean hasBoundCard = !carried.isEmpty() && carried.getItem() instanceof AccessCardItem && AccessCardItem.isBound(carried);

            graphics.fill(btnX, cardDropY, btnX + btnW, cardDropY + 20, dropHover ? 0xFF1E293B : 0xFF0F172A);
            drawBoxOutline(graphics, btnX, cardDropY, btnW, 20, hasBoundCard ? 0xFF00E5FF : (dropHover ? 0xFF38BDF8 : 0xFF334155));
            String dropText = hasBoundCard ? "✚ Click to Add Carried Card" : "✚ Insert Bound Access Card";
            drawFlatCenteredText(graphics, dropText, btnX + btnW / 2, cardDropY + 6, hasBoundCard ? 0xFF00E5FF : 0xFF94A3B8);

            // Whitelist Entries
            var entries = new ArrayList<>(this.menu.getClientWhitelist().values());
            int total = entries.size();
            drawFlatText(graphics, Component.literal("Whitelisted Players (" + total + "):").withStyle(ChatFormatting.GRAY), panelX + 10, panelY + 112, 0xFFCBD5E0);

            int listY = panelY + 124;
            int maxRows = 4;
            int offset = Math.min(this.securityWhitelistScrollOffset, Math.max(0, total - maxRows));
            boolean isOwnerOrOp = (this.menu.getEffectiveAccessRole() == AccessRole.OWNER);

            if (entries.isEmpty()) {
                drawFlatText(graphics, "No players whitelisted.", panelX + 10, listY + 8, 0xFF64748B);
                drawFlatText(graphics, "Bind an Access Card to a player", panelX + 10, listY + 20, 0xFF475569);
                drawFlatText(graphics, "and insert it above.", panelX + 10, listY + 30, 0xFF475569);
            } else {
                for (int i = 0; i < maxRows && (i + offset) < total; i++) {
                    AccessEntry entry = entries.get(i + offset);
                    int rowY = listY + i * 22;

                    // Row background
                    graphics.fill(btnX, rowY, btnX + btnW, rowY + 20, 0xFF1E242C);
                    drawBoxOutline(graphics, btnX, rowY, btnW, 20, 0xFF2A3644);

                    // Name
                    String name = entry.playerName() != null ? entry.playerName() : "Unknown";
                    if (name.length() > 8) name = name.substring(0, 7) + "…";
                    drawFlatText(graphics, name, btnX + 4, rowY + 6, 0xFFFFFFFF);

                    // Role Cycle Button (x: btnX + 60, w: 78, h: 16)
                    int rBtnX = btnX + 60;
                    int rBtnY = rowY + 2;
                    int rBtnW = 78;
                    int rBtnH = 16;
                    boolean rHover = insideRect(mouseX, mouseY, rBtnX, rBtnY, rBtnW, rBtnH);
                    graphics.fill(rBtnX, rBtnY, rBtnX + rBtnW, rBtnY + rBtnH, rHover ? 0xFF374151 : 0xFF1F2937);
                    drawBoxOutline(graphics, rBtnX, rBtnY, rBtnW, rBtnH, rHover ? 0xFF00E5FF : 0xFF4B5563);
                    drawFlatCenteredText(graphics, entry.role().getLabel(), rBtnX + rBtnW / 2, rBtnY + 4, entry.role().getArgbColor());

                    // Transfer Owner Button (x: btnX + 140, w: 40, h: 16, visible only to Owner / OP)
                    int tBtnX = btnX + 140;
                    int tBtnY = rowY + 2;
                    int tBtnW = 40;
                    int tBtnH = 16;
                    if (isOwnerOrOp) {
                        boolean isPending = (pendingTransferUuid != null && pendingTransferUuid.equals(entry.playerUuid()));
                        boolean tHover = insideRect(mouseX, mouseY, tBtnX, tBtnY, tBtnW, tBtnH);
                        graphics.fill(tBtnX, tBtnY, tBtnX + tBtnW, tBtnY + tBtnH, isPending ? (tHover ? 0xFF7F1D1D : 0xFF450A0A) : (tHover ? 0xFF4A3B18 : 0xFF2D230E));
                        drawBoxOutline(graphics, tBtnX, tBtnY, tBtnW, tBtnH, isPending ? (tHover ? 0xFFEF4444 : 0xFFDC2626) : (tHover ? 0xFFFFD700 : 0xFFD97706));
                        String tText = isPending ? "Confirm?" : "👑";
                        int tColor = isPending ? 0xFFEF4444 : 0xFFFFD700;
                        drawFlatCenteredText(graphics, tText, tBtnX + tBtnW / 2, tBtnY + 4, tColor);
                    }

                    // Remove Button [✕] (x: btnX + 184, w: 16, h: 16)
                    int xBtnX = btnX + 184;
                    int xBtnY = rowY + 2;
                    boolean xHover = insideRect(mouseX, mouseY, xBtnX, xBtnY, 16, 16);
                    graphics.fill(xBtnX, xBtnY, xBtnX + 16, xBtnY + 16, xHover ? 0xFF7F1D1D : 0xFF450A0A);
                    drawBoxOutline(graphics, xBtnX, xBtnY, 16, 16, xHover ? 0xFFEF4444 : 0xFF991B1B);
                    drawFlatCenteredText(graphics, "✕", xBtnX + 8, xBtnY + 4, 0xFFEF4444);
                }
            }
        } else if (mode == SecurityMode.FTB_TEAM) {
            boolean ftbLoaded = this.menu.isClientFtbTeamsLoaded();
            if (!ftbLoaded) {
                int textY = panelY + 92;
                drawFlatText(graphics, "• FTB Teams mod is not loaded.", panelX + 10, textY, 0xFFEF4444);
                drawFlatText(graphics, "  Install FTB Teams to bind", panelX + 10, textY + 12, 0xFFA0AEC0);
                drawFlatText(graphics, "  terminals to team permissions.", panelX + 10, textY + 22, 0xFFA0AEC0);
            } else {
                int curY = panelY + 88;
                String teamName = this.menu.getClientLockedTeamName();
                String displayTeam = teamName.isEmpty() ? "None (Unbound)" : teamName;
                drawFlatText(graphics, Component.literal("Team: ").withStyle(ChatFormatting.GRAY).append(Component.literal(displayTeam).withStyle(ChatFormatting.LIGHT_PURPLE)), panelX + 10, curY, 0xFFFFFFFF);

                // Bind to My Team button
                int bindY = curY + 14;
                boolean bindHover = insideRect(mouseX, mouseY, btnX, bindY, btnW, 18);
                graphics.fill(btnX, bindY, btnX + btnW, bindY + 18, bindHover ? 0xFF4C1D95 : 0xFF2E1065);
                drawBoxOutline(graphics, btnX, bindY, btnW, 18, bindHover ? 0xFFC084FC : 0xFF7E22CE);
                drawFlatCenteredText(graphics, "✦ Bind to My FTB Team", btnX + btnW / 2, bindY + 5, 0xFFE9D5FF);

                // Member Role Row
                int memY = bindY + 24;
                drawFlatText(graphics, "Members:", panelX + 10, memY + 4, 0xFFCBD5E0);
                int memBtnX = panelX + 80;
                int memBtnW = 124;
                boolean memHover = insideRect(mouseX, mouseY, memBtnX, memY, memBtnW, 16);
                graphics.fill(memBtnX, memY, memBtnX + memBtnW, memY + 16, memHover ? 0xFF374151 : 0xFF1F2937);
                drawBoxOutline(graphics, memBtnX, memY, memBtnW, 16, memHover ? 0xFF00E5FF : 0xFF4B5563);
                AccessRole memRole = this.menu.getClientTeamMemberRole();
                drawFlatCenteredText(graphics, memRole.getLabel(), memBtnX + memBtnW / 2, memY + 4, memRole.getArgbColor());

                // Ally Role Row
                int allyY = memY + 20;
                drawFlatText(graphics, "Allies:", panelX + 10, allyY + 4, 0xFFCBD5E0);
                int allyBtnX = panelX + 80;
                int allyBtnW = 124;
                boolean allyHover = insideRect(mouseX, mouseY, allyBtnX, allyY, allyBtnW, 16);
                graphics.fill(allyBtnX, allyY, allyBtnX + allyBtnW, allyY + 16, allyHover ? 0xFF374151 : 0xFF1F2937);
                drawBoxOutline(graphics, allyBtnX, allyY, allyBtnW, 16, allyHover ? 0xFF00E5FF : 0xFF4B5563);
                AccessRole alRole = this.menu.getClientAllyRole();
                drawFlatCenteredText(graphics, alRole.getLabel(), allyBtnX + allyBtnW / 2, allyY + 4, alRole.getArgbColor());

                // Respect Claims Checkbox Row
                int claimY = allyY + 22;
                boolean claimChecked = this.menu.isClientRespectFtbClaims();
                boolean claimHover = insideRect(mouseX, mouseY, btnX, claimY, btnW, 16);
                graphics.fill(btnX, claimY, btnX + 14, claimY + 14, claimChecked ? 0xFF0284C7 : 0xFF1E293B);
                drawBoxOutline(graphics, btnX, claimY, 14, 14, claimHover ? 0xFF38BDF8 : 0xFF475569);
                if (claimChecked) {
                    drawFlatCenteredText(graphics, "✔", btnX + 7, claimY + 3, 0xFFFFFFFF);
                }
                drawFlatText(graphics, "Respect FTB Chunks Claims", btnX + 18, claimY + 3, 0xFFE2E8F0);
            }
        }

        // 5. External Automation Security Toggle
        graphics.fill(panelX + 8, panelY + 216, panelX + 212, panelY + 217, 0xFF2A3644);

        int autoBtnX = panelX + 8;
        int autoBtnY = panelY + 220;
        int autoBtnW = 204;
        int autoBtnH = 18;
        boolean autoHover = insideRect(mouseX, mouseY, autoBtnX, autoBtnY, autoBtnW, autoBtnH);
        boolean autoAllowed = this.menu.isClientAllowExternalAutomation();
        boolean isOwnerOrOp = (this.menu.getEffectiveAccessRole() == AccessRole.OWNER);

        int autoBg = autoAllowed ? (autoHover ? 0xFF065F46 : 0xFF064E3B) : (autoHover ? 0xFF7F1D1D : 0xFF450A0A);
        int autoBorder = autoAllowed ? (autoHover ? 0xFF34D399 : 0xFF059669) : (autoHover ? 0xFFEF4444 : 0xFF991B1B);
        int autoTextColor = autoAllowed ? 0xFF00E676 : 0xFFFF1744;
        String autoLabel = autoAllowed ? "External Pipes/Hoppers: ALLOWED" : "External Pipes/Hoppers: BLOCKED";

        graphics.fill(autoBtnX, autoBtnY, autoBtnX + autoBtnW, autoBtnY + autoBtnH, autoBg);
        drawBoxOutline(graphics, autoBtnX, autoBtnY, autoBtnW, autoBtnH, autoBorder);
        drawFlatCenteredText(graphics, autoLabel, autoBtnX + autoBtnW / 2, autoBtnY + 5, autoTextColor);

        if (autoHover) {
            List<Component> autoTooltip = new ArrayList<>();
            autoTooltip.add(Component.literal("External Automation Security").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
            autoTooltip.add(Component.literal("Controls whether hoppers and external pipes can extract from this Terminal and its linked Drive Bays.").withStyle(ChatFormatting.GRAY));
            if (!isOwnerOrOp) {
                autoTooltip.add(Component.literal("(Owner / OP Only)").withStyle(ChatFormatting.RED).withStyle(ChatFormatting.ITALIC));
            }
            graphics.setComponentTooltipForNextFrame(this.font, autoTooltip, mouseX, mouseY);
        }
    }

    private void renderAnimalFarmPanel(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        int h = getCurrentScreenHeight();
        drawSidePanelChassis(graphics, panelX, panelY, 220, h);

        // Header Title
        drawFlatCenteredText(graphics, "Animal Ranching", panelX + 110, panelY + 8, 0xFFFFFFFF);

        // Count socketed animals
        int socketedCount = 0;
        int standardCount = 0;
        int beeCount = 0;
        for (int i = 0; i < TerminalBlockEntity.RANCH_SOCKETS_COUNT; i++) {
            ItemStack cap = this.menu.getRanchCapsuleContainer().getItem(i);
            if (!cap.isEmpty() && AnimalCaptureCapsuleItem.hasAnimal(cap)) {
                socketedCount++;
                RanchAnimalType type = AnimalCaptureCapsuleItem.getAnimalType(cap);
                if (type == RanchAnimalType.BEE) {
                    beeCount++;
                } else if (type != null) {
                    standardCount++;
                }
            }
        }

        // Active FE upkeep
        boolean hasPower = this.menu.hasPower();
        int fePerCycle = com.cosmicchew.terminalmod.config.ServerConfig.getRanchingEnergyPerCycle();
        int cycleTicks = com.cosmicchew.terminalmod.config.ServerConfig.getRanchingCycleTicks();
        int beeStageTicks = com.cosmicchew.terminalmod.config.ServerConfig.getBeeStageTicks();

        int standardFePerTick = (standardCount > 0 && hasPower) ? Math.max(1, (fePerCycle + cycleTicks - 1) / cycleTicks) : 0;
        int beeFePerTick = (beeCount > 0 && hasPower) ? Math.max(1, (fePerCycle + beeStageTicks - 1) / beeStageTicks) : 0;
        int totalFePerTick = standardFePerTick + (beeCount * beeFePerTick);

        String upkeepText = (socketedCount > 0 && hasPower) ? "⚡ Active Upkeep: [" + totalFePerTick + " FE/t]" : (hasPower ? "⚡ Upkeep: 0 FE/t (Idle)" : "⚡ NO POWER");
        int upkeepColor = (!hasPower) ? 0xFFFF5555 : ((socketedCount > 0) ? 0xFF2ECC71 : 0xFF888888);
        drawFlatCenteredText(graphics, upkeepText, panelX + 110, panelY + 22, upkeepColor);

        // Standard animal progress calculation
        int progress = this.menu.getRanchProgress();
        float progressPct = Mth.clamp((float) progress / (float) Math.max(1, cycleTicks), 0.0f, 1.0f);

        // 4 Animal Bays
        for (int i = 0; i < TerminalBlockEntity.RANCH_SOCKETS_COUNT; i++) {
            int bayY = panelY + 38 + i * 46;
            ItemStack capsuleStack = this.menu.getRanchCapsuleContainer().getItem(i);
            boolean filled = !capsuleStack.isEmpty() && AnimalCaptureCapsuleItem.hasAnimal(capsuleStack);

            // Bay Box background
            graphics.fill(panelX + 10, bayY, panelX + 210, bayY + 42, 0xFF141A22);
            drawBoxOutline(graphics, panelX + 10, bayY, 200, 42, filled ? 0xFF2A3440 : 0xFF1E2630);

            // Tech slot background at panelX + 16, panelY + 46 + i * 46 (which is bayY + 8)
            drawTechSlot(graphics, panelX + 16, bayY + 8);

            if (filled) {
                RanchAnimalType type = AnimalCaptureCapsuleItem.getAnimalType(capsuleStack);
                String displayName = AnimalCaptureCapsuleItem.getAnimalDisplayName(capsuleStack);

                if (type == RanchAnimalType.BEE) {
                    int honeyLevel = this.menu.getBeeHoneyLevel(i);
                    int beeProgress = this.menu.getBeeTickProgress(i);

                    // Animal Name & Hive Level in Amber/Gold
                    drawFlatText(graphics, "Bay " + (i + 1) + ": " + displayName + " §e[Hive: " + honeyLevel + "/5]", panelX + 38, bayY + 6, 0xFFF59E0B);
                    drawFlatText(graphics, "Drops: 3x Honeycomb, Honey Bottle", panelX + 38, bayY + 17, 0xFF94A3B8);

                    // Bee Progress Bar: overall progress toward 5/5
                    float beePct = Mth.clamp((honeyLevel * beeStageTicks + beeProgress) / (5.0f * (float) Math.max(1, beeStageTicks)), 0.0f, 1.0f);
                    graphics.fill(panelX + 38, bayY + 28, panelX + 200, bayY + 34, 0xFF0D1217);
                    drawBoxOutline(graphics, panelX + 38, bayY + 28, 162, 6, 0xFF2A3440);
                    if (beePct > 0) {
                        int barW = Math.max(1, (int) (160 * beePct));
                        graphics.fill(panelX + 39, bayY + 29, panelX + 39 + barW, bayY + 33, (hasPower ? 0xFFF59E0B : 0xFF777777));
                    }
                } else {
                    // Standard Animal
                    drawFlatText(graphics, "Bay " + (i + 1) + ": " + displayName, panelX + 38, bayY + 6, 0xFFF59E0B);

                    String dropsDesc = "";
                    if (type == RanchAnimalType.COW) {
                        dropsDesc = "Leather, Beef, Milk";
                    } else if (type == RanchAnimalType.SHEEP) {
                        dropsDesc = "Wool, Mutton";
                    } else if (type == RanchAnimalType.CHICKEN) {
                        dropsDesc = "Egg, Feather, Chicken";
                    } else if (type == RanchAnimalType.SQUID) {
                        dropsDesc = AnimalCaptureCapsuleItem.isGlowSquid(capsuleStack) ? "Glow Ink Sac" : "Ink Sac";
                    } else if (type == RanchAnimalType.FROG) {
                        dropsDesc = "Froglight, Slimeball";
                    } else if (type == RanchAnimalType.SNIFFER) {
                        dropsDesc = "Seeds, Pitcher Pod, Moss";
                    }
                    drawFlatText(graphics, "Drops: " + dropsDesc, panelX + 38, bayY + 17, 0xFF94A3B8);

                    // Progress Bar at panelX + 38, bayY + 28, w: 162, h: 6
                    graphics.fill(panelX + 38, bayY + 28, panelX + 200, bayY + 34, 0xFF0D1217);
                    drawBoxOutline(graphics, panelX + 38, bayY + 28, 162, 6, 0xFF2A3440);
                    if (progressPct > 0) {
                        int barW = Math.max(1, (int) (160 * progressPct));
                        graphics.fill(panelX + 39, bayY + 29, panelX + 39 + barW, bayY + 33, (hasPower ? 0xFFF59E0B : 0xFF777777));
                    }
                }
            } else {
                drawFlatText(graphics, "Bay " + (i + 1) + ": Empty Socket", panelX + 38, bayY + 10, 0xFF64748B);
                drawFlatText(graphics, "Insert filled Animal Capsule", panelX + 38, bayY + 22, 0xFF475569);
            }
        }

        // Bottom info / instructions box
        int guideY = panelY + 226;
        int guideH = Math.max(30, h - 232);
        graphics.fill(panelX + 10, guideY, panelX + 210, guideY + guideH, 0xFF141A22);
        drawBoxOutline(graphics, panelX + 10, guideY, 200, guideH, 0xFF2A3440);
        drawFlatCenteredText(graphics, "Passive drops auto-deposit to drives", panelX + 110, guideY + 6, 0xFF00E5FF);
        drawFlatCenteredText(graphics, "Shift-click to retrieve capsule anytime", panelX + 110, guideY + 17, 0xFF94A3B8);
    }

    private void renderFarmPanel(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        // Header Title
        drawFlatCenteredText(graphics, "Modular Farm & Forest", panelX + 110, panelY + 8, 0xFFFFFFFF);

        FarmType ft = this.menu.getActiveFarmType();
        boolean hasChip = this.menu.hasFarmChip() && ft != null;

        // Subheader at y: 22..40
        if (hasChip) {
            String title = ft.getDisplayName() + (ft.isTree() ? " Grove" : " Farm");
            drawFlatText(graphics, title, panelX + 12, panelY + 23, 0xFF2ECC71);

            if (ft.requiresHydration()) {
                boolean hydrated = this.menu.isFarmHydrated();
                String hydText = hydrated ? "[Hydrated]" : "[Needs Water]";
                int hydColor = hydrated ? 0xFF3498DB : 0xFFE74C3C;
                drawFlatText(graphics, hydText, panelX + 12, panelY + 33, hydColor);
            } else {
                drawFlatText(graphics, "[Self-Sustaining]", panelX + 12, panelY + 33, 0xFF95A5A6);
            }
        } else {
            drawFlatText(graphics, "No Chip Inserted", panelX + 12, panelY + 28, 0xFF888888);
        }

        // Bone Meal slot frame (slot at LEFT_PANEL_REL_X + 166, 22)
        int bmx = panelX + 166;
        int bmy = panelY + 22;
        drawTechSlot(graphics, bmx, bmy);
        drawFlatCenteredText(graphics, "Bone Meal", bmx + 9, bmy - 9, 0xFF8899A6);
        if (this.menu.getFarmBoneMealContainer().getItem(0).isEmpty()) {
            graphics.fill(bmx + 5, bmy + 5, bmx + 11, bmy + 11, 0x33FFFFFF);
        }

        // Recessed 9x9 Grid Chassis (width: 166, height: 166 from panelX + 27 to panelX + 193, panelY + 44 to panelY + 210)
        graphics.fill(panelX + 27, panelY + 44, panelX + 193, panelY + 210, 0xFF14181E);
        drawBoxOutline(graphics, panelX + 27, panelY + 44, 166, 166, 0xFF2A3440);

        int maxAge = (ft != null) ? ft.getMaxAge() : 7;
        int activeCount = 0;
        int matureCount = 0;

        // 81 Slots in 9x9 Grid
        for (int r = 0; r < 9; r++) {
            for (int c = 0; c < 9; c++) {
                int idx = c + r * 9;
                int sx = panelX + 29 + c * 18;
                int sy = panelY + 46 + r * 18;

                drawTechSlot(graphics, sx, sy);

                if (idx == TerminalBlockEntity.WATER_SLOT_INDEX) {
                    // Center Water Reservoir Slot
                    boolean hydrated = this.menu.isFarmHydrated();
                    if (hydrated) {
                        graphics.fill(sx, sy, sx + 16, sy + 16, 0x551E88E5);
                        drawBoxOutline(graphics, sx - 1, sy - 1, 18, 18, 0xFF29B6F6);
                    } else {
                        // Faint blue droplet hint
                        graphics.fill(sx + 6, sy + 6, sx + 10, sy + 10, 0x4429B6F6);
                    }
                } else {
                    // Outer Plot Slots
                    ItemStack plotStack = this.menu.getFarmGridContainer().getItem(idx);
                    int stage = this.menu.getFarmGrowthStage(idx);
                    if (!plotStack.isEmpty()) {
                        activeCount++;
                        if (stage >= maxAge) {
                            matureCount++;
                            drawBoxOutline(graphics, sx - 1, sy - 1, 18, 18, 0xFFFFD700);
                        } else {
                            // Progress bar at bottom of slot
                            float pct = (maxAge > 0) ? Math.clamp((float) stage / (float) maxAge, 0f, 1f) : 0f;
                            int barW = (int) (14 * pct);
                            graphics.fill(sx + 1, sy + 13, sx + 15, sy + 15, 0xFF181C22);
                            graphics.fill(sx + 1, sy + 13, sx + 1 + barW, sy + 15, 0xFF2ECC71);
                        }
                    }
                }
            }
        }

        // Stats Footer
        drawFlatCenteredText(graphics, "Active: " + activeCount + "/80 | Ready: " + matureCount, panelX + 110, panelY + 214, 0xFF99AAB5);
        drawFlatCenteredText(graphics, "☀ Light Level: 15 (Simulated)", panelX + 110, panelY + 226, 0xFFF1C40F);
    }

    private void renderAgricultureSocketsPanel(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        // Header Title
        drawFlatCenteredText(graphics, "Modular Agriculture", panelX + 110, panelY + 8, 0xFFFFFFFF);

        // Eject Chip button (centered below header to match Modular Upgrades)
        int ejX = panelX + 73;
        int ejY = panelY + 22;
        boolean ejHover = insideRect(mouseX, mouseY, ejX, ejY, 74, 14);
        graphics.fill(ejX, ejY, ejX + 74, ejY + 14, ejHover ? 0xFFC0392B : 0xFF8B2500);
        drawBoxOutline(graphics, ejX, ejY, 74, 14, ejHover ? 0xFFFF5555 : 0xFFE74C3C);
        drawFlatCenteredText(graphics, "EJECT CHIP", ejX + 37, ejY + 3, 0xFFFFFFFF);

        // Subtitle
        drawFlatCenteredText(graphics, "Agriculture / Harvest Sockets", panelX + 110, panelY + 40, 0xFF00E5FF);

        // Draw 28 tech slots in 4 clean rows (8 + 8 + 8 + 4) centered in 220px panel
        for (int i = 0; i < com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT; i++) {
            int col = i % 8;
            int row = i / 8;
            drawTechSlot(graphics, panelX + 38 + col * 18, panelY + 52 + row * 18);
        }
        drawBoxOutline(graphics, panelX + 36, panelY + 50, 148, 76, 0xFF3A4450);

        // Active Farm Modules List Box (infoY = panelY + 130)
        int infoY = panelY + 130;
        int infoH = Math.max(82, getCurrentScreenHeight() - (infoY - panelY) - 6);
        graphics.fill(panelX + 14, infoY, panelX + 206, infoY + infoH, 0xFF161C22);
        drawBoxOutline(graphics, panelX + 14, infoY, 192, infoH, 0xFF2A3440);

        int activeCount = 0;
        for (int i = 0; i < com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT; i++) {
            if (!this.menu.getAgricultureContainer().getItem(i).isEmpty()) {
                activeCount++;
            }
        }
        drawFlatText(graphics, "Active Farm Modules: (" + activeCount + "/" + com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT + ")", panelX + 20, infoY + 4, 0xFF8899A6);

        // 2-column scrollable status list of all 28 crop & forest stations
        FarmType[] stations = FarmType.values();
        int half = (stations.length + 1) / 2;
        int maxVisibleRows = Math.max(1, (infoH - 18) / 9);
        int maxScroll = Math.max(0, half - maxVisibleRows);
        this.agricultureListScrollRow = Mth.clamp(this.agricultureListScrollRow, 0, maxScroll);

        for (int r = 0; r < maxVisibleRows; r++) {
            int rowIdx = this.agricultureListScrollRow + r;
            if (rowIdx >= half) break;
            int lineY = infoY + 16 + r * 9;

            // Left column (index: rowIdx)
            if (rowIdx < stations.length) {
                FarmType leftSt = stations[rowIdx];
                boolean leftActive = this.menu.hasActiveFarmType(leftSt);
                graphics.fill(panelX + 20, lineY + 2, panelX + 25, lineY + 7, leftActive ? 0xFF2ECC71 : 0xFF334155);
                String leftLabel = leftSt.getDisplayName().replace(" Farm Chip", "").replace(" Forest Chip", "");
                drawFlatText(graphics, leftLabel, panelX + 28, lineY, leftActive ? 0xFFFFFFFF : 0xFF64748B);
            }

            // Right column (index: half + rowIdx)
            int rightIdx = half + rowIdx;
            if (rightIdx < stations.length) {
                FarmType rightSt = stations[rightIdx];
                boolean rightActive = this.menu.hasActiveFarmType(rightSt);
                graphics.fill(panelX + 112, lineY + 2, panelX + 117, lineY + 7, rightActive ? 0xFF2ECC71 : 0xFF334155);
                String rightLabel = rightSt.getDisplayName().replace(" Farm Chip", "").replace(" Forest Chip", "");
                drawFlatText(graphics, rightLabel, panelX + 120, lineY, rightActive ? 0xFFFFFFFF : 0xFF64748B);
            }
        }

        // Scrollbar if rows exceed visible area
        if (maxScroll > 0) {
            int trackY = infoY + 16;
            int trackH = maxVisibleRows * 9;
            float scrollPct = (float) this.agricultureListScrollRow / (float) maxScroll;
            int thumbH = Math.max(6, (int) ((float) trackH * maxVisibleRows / half));
            int thumbY = trackY + (int) ((trackH - thumbH) * scrollPct);
            graphics.fill(panelX + 202, trackY, panelX + 204, trackY + trackH, 0xFF1C242D);
            graphics.fill(panelX + 202, thumbY, panelX + 204, thumbY + thumbH, 0xFF00E5FF);
        }
    }

    private void renderUpgradesPanel(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        // Header Title
        drawFlatCenteredText(graphics, "Modular Upgrades", panelX + 110, panelY + 8, 0xFFFFFFFF);

        // Eject Chip button (centered below header to prevent text collision)
        if (this.menu.hasModularCard()) {
            int ejX = panelX + 73;
            int ejY = panelY + 22;
            boolean ejHover = insideRect(mouseX, mouseY, ejX, ejY, 74, 14);
            graphics.fill(ejX, ejY, ejX + 74, ejY + 14, ejHover ? 0xFFC0392B : 0xFF8B2500);
            drawBoxOutline(graphics, ejX, ejY, 74, 14, ejHover ? 0xFFFF5555 : 0xFFE74C3C);
            drawFlatCenteredText(graphics, "EJECT CHIP", ejX + 37, ejY + 3, 0xFFFFFFFF);
        }

        // Subtitle
        drawFlatCenteredText(graphics, "Modular Upgrade Sockets", panelX + 110, panelY + 40, 0xFF00E5FF);

        // Draw 2x6 tech slots centered in 220px panel (12 Upgrade slots)
        for (int r = 0; r < 2; r++) {
            for (int c = 0; c < 6; c++) {
                drawTechSlot(graphics, panelX + 56 + c * 18, panelY + 54 + r * 20);
            }
        }
        drawBoxOutline(graphics, panelX + 54, panelY + 52, 112, 42, 0xFF3A4450);

        // Magnet toggle if installed
        boolean isBlock = this.menu.isBlock();
        boolean hasMagnet = isBlock ? this.menu.hasUpgrade(UpgradeType.BLOCK_MAGNET) : this.menu.hasUpgrade(UpgradeType.MAGNET);
        int infoY = panelY + 104;
        if (hasMagnet) {
            int mbY = panelY + 104;
            boolean mHovered = insideRect(mouseX, mouseY, panelX + 10, mbY, 200, 18);
            String mText;
            int mColor;
            int bgFill;
            int outlineColor;
            if (isBlock) {
                int mode = this.menu.getBlockMagnetMode();
                if (mode == 0) {
                    mText = "Vacuum to Terminal Storage: [Enabled]";
                    mColor = 0xFF2ECC71;
                    bgFill = 0xFF143022;
                    outlineColor = 0xFF2ECC71;
                } else {
                    mText = "Vacuum to Terminal Storage: [Disabled]";
                    mColor = 0xFFE74C3C;
                    bgFill = 0xFF2A1616;
                    outlineColor = 0xFFE74C3C;
                }
            } else {
                int mode = this.menu.getMagnetMode();
                String storageLabel = this.menu.isMekSuitTerminal() ? "Mek Suit Storage" : "Handheld Storage";
                if (mode == 0) {
                    mText = "Vacuum to " + storageLabel + ": [Enabled]";
                    mColor = 0xFF2ECC71;
                    bgFill = 0xFF143022;
                    outlineColor = 0xFF2ECC71;
                } else if (mode == 1) {
                    mText = "Vacuum to Player Inventory: [Enabled]";
                    mColor = 0xFF00E5FF;
                    bgFill = 0xFF162A36;
                    outlineColor = 0xFF00E5FF;
                } else {
                    mText = "Vacuum: [Disabled]";
                    mColor = 0xFFE74C3C;
                    bgFill = 0xFF2A1616;
                    outlineColor = 0xFFE74C3C;
                }
            }
            if (mHovered) {
                bgFill = 0xFF2F3B47;
                outlineColor = 0xFF00FFCC;
            }
            graphics.fill(panelX + 10, mbY, panelX + 210, mbY + 18, bgFill);
            drawBoxOutline(graphics, panelX + 10, mbY, 200, 18, outlineColor);
            drawFlatCenteredText(graphics, mText, panelX + 110, mbY + 5, mColor);
            infoY = panelY + 128;
        }

        if (isBlock) {
            int tbY = infoY;
            boolean tbEnabled = this.menu.isGlobalTagBlockEnabled();
            boolean tbHover = insideRect(mouseX, mouseY, panelX + 10, tbY, 200, 16);
            int tbBg = tbEnabled ? 0xFF143022 : 0xFF20262E;
            int tbBord = tbEnabled ? 0xFF2ECC71 : (tbHover ? 0xFF5A6674 : 0xFF3A4450);
            graphics.fill(panelX + 10, tbY, panelX + 210, tbY + 16, tbBg);
            drawBoxOutline(graphics, panelX + 10, tbY, 200, 16, tbBord);
            drawFlatCenteredText(graphics, "AE2 Tag Block & Diversion: [" + (tbEnabled ? "ON" : "OFF") + "]", panelX + 110, tbY + 4, tbEnabled ? 0xFF2ECC71 : 0xFF8899A6);

            if (tbHover) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("AE2-Style Tag Blocking & Diversion").withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD),
                        Component.literal("Blocked/unstackable items are diverted to adjacent chests/barrels.").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
            }

            if (tbEnabled) {
                String[] pLabels = new String[]{"enchant", "tools", "armor", "food", "Unstack"};
                String[] pTags = new String[]{"c:enchantables", "c:tools", "c:armor", "c:food", "unstackable"};
                int pX = panelX + 10;
                int pY = tbY + 18;
                int pW = 38;
                int pH = 12;

                java.util.Set<String> blockedTags = this.menu.getGlobalBlockedTags();
                boolean blockNbt = this.menu.isGlobalBlockUnstackableNbt();

                for (int i = 0; i < pLabels.length; i++) {
                    boolean pActive = (i == 4) ? blockNbt : blockedTags.contains(pTags[i]);
                    boolean pHov = insideRect(mouseX, mouseY, pX, pY, pW, pH);
                    int bBg = pActive ? 0xFF3A1818 : 0xFF1A2028;
                    int bBord = pActive ? 0xFFFF3333 : (pHov ? 0xFF5A6674 : 0xFF3A4450);
                    graphics.fill(pX, pY, pX + pW, pY + pH, bBg);
                    drawBoxOutline(graphics, pX, pY, pW, pH, bBord);
                    drawFlatCenteredText(graphics, pLabels[i], pX + pW / 2, pY + 2, pActive ? 0xFFFF5555 : 0xFF8899A6);
                    pX += pW + 2;
                }
                infoY = tbY + 34;
            } else {
                infoY = tbY + 20;
            }
        }

        // Active Modules List Box
        int infoH = Math.max(80, getCurrentScreenHeight() - (infoY - panelY) - 10);
        graphics.fill(panelX + 30, infoY, panelX + 190, infoY + infoH, 0xFF161C22);
        drawBoxOutline(graphics, panelX + 30, infoY, 160, infoH, 0xFF2A3440);
        drawFlatText(graphics, "Active Modules:", panelX + 36, infoY + 5, 0xFF8899A6);

        UpgradeType[] types = UpgradeType.values();
        int row = 0;
        for (UpgradeType ut : types) {
            if (this.menu.isBlock() && ut == UpgradeType.MAGNET) continue;
            if (!this.menu.isBlock() && ut == UpgradeType.BLOCK_MAGNET) continue;
            int lineY = infoY + 17 + row * 11;
            if (lineY + 9 > infoY + infoH) break;
            boolean active = this.menu.hasUpgrade(ut);
            graphics.fill(panelX + 36, lineY + 2, panelX + 41, lineY + 7, active ? 0xFF2ECC71 : 0xFF4A5562);
            drawFlatText(graphics, ut.getDisplayName(), panelX + 45, lineY, active ? 0xFFFFFFFF : 0xFF6C7A89);
            row++;
        }
    }

    private void renderTradingHallPanel(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        int activeStall = this.menu.getActiveTradingStallIndex();

        if (activeStall == -1) {
            // ================= DASHBOARD VIEW: 14 Trading Stalls (13 Villager + 1 Piglin) =================
            drawFlatCenteredText(graphics, "Trading Hall", panelX + 110, panelY + 8, 0xFFFFFFFF);

            // Eject Chip button (top right of header)
            if (this.menu.hasTradingHallChip()) {
                int ejX = panelX + 154;
                int ejY = panelY + 6;
                boolean ejHover = insideRect(mouseX, mouseY, ejX, ejY, 56, 14);
                graphics.fill(ejX, ejY, ejX + 56, ejY + 14, ejHover ? 0xFFC0392B : 0xFF8B2500);
                drawBoxOutline(graphics, ejX, ejY, 56, 14, ejHover ? 0xFFFF5555 : 0xFFE74C3C);
                drawFlatCenteredText(graphics, "EJECT CHIP", ejX + 28, ejY + 3, 0xFFFFFFFF);
            }

            drawFlatCenteredText(graphics, "Select a Trading Stall (14)", panelX + 110, panelY + 22, 0xFF00E5FF);
            graphics.fill(panelX + 10, panelY + 34, panelX + 210, panelY + 35, 0xFF2A3644);

            int baseRow = this.tradingHallDashboardScrollRow;
            for (int r = 0; r < 4; r++) {
                int curRow = baseRow + r;
                for (int c = 0; c < 2; c++) {
                    int stallIdx = curRow * 2 + c;
                    if (stallIdx >= 14) continue;

                    int cardX = panelX + 10 + c * 98;
                    int cardY = panelY + 38 + r * 46;
                    int cardW = 94;
                    int cardH = 42;
                    boolean hovered = insideRect(mouseX, mouseY, cardX, cardY, cardW, cardH);

                    ItemStack capStack = this.menu.getVillagerPodContainer().getItem(stallIdx * 2);
                    ItemStack wsStack = this.menu.getVillagerPodContainer().getItem(stallIdx * 2 + 1);
                    boolean hasEntity = !capStack.isEmpty();
                    DefaultStallInfo def = (stallIdx < DEFAULT_STALL_INFOS.length) ? DEFAULT_STALL_INFOS[stallIdx] : null;

                    if (def != null && def.isPiglin()) {
                        if (hasEntity) {
                            graphics.fill(cardX, cardY, cardX + cardW, cardY + cardH, hovered ? 0xFF3D2A14 : 0xFF2B1D0E);
                            drawBoxOutline(graphics, cardX, cardY, cardW, cardH, hovered ? 0xFFFFD700 : 0xFFE67E22);

                            ItemStack iconStack = !wsStack.isEmpty() ? wsStack : capStack;
                            graphics.item(iconStack, cardX + 5, cardY + 13);

                            drawFlatText(graphics, "Stall #14", cardX + 26, cardY + 7, 0xFFFFFFFF);
                            drawFlatText(graphics, "Piglin Barter", cardX + 26, cardY + 18, 0xFFFFAA00);
                            drawFlatText(graphics, "Active", cardX + 26, cardY + 29, 0xFF2ECC71);
                        } else {
                            graphics.fill(cardX, cardY, cardX + cardW, cardY + cardH, hovered ? 0xFF242F3A : 0xFF1A222A);
                            drawBoxOutline(graphics, cardX, cardY, cardW, cardH, hovered ? 0xFFFFAA00 : 0xFF5D4037);

                            graphics.item(new ItemStack(Items.GOLD_INGOT), cardX + 5, cardY + 13);

                            drawFlatText(graphics, "Stall #14", cardX + 26, cardY + 7, 0xFFBDC3C7);
                            drawFlatText(graphics, "Piglin Barter", cardX + 26, cardY + 18, 0xFFFFAA00);
                            drawFlatText(graphics, "EMPTY", cardX + 26, cardY + 29, 0xFF7F8C8D);
                        }
                    } else {
                        if (hasEntity) {
                            graphics.fill(cardX, cardY, cardX + cardW, cardY + cardH, hovered ? 0xFF1E3A2E : 0xFF14261F);
                            drawBoxOutline(graphics, cardX, cardY, cardW, cardH, hovered ? 0xFF00FFCC : 0xFF2ECC71);

                            ItemStack iconStack = !wsStack.isEmpty() ? wsStack : capStack;
                            graphics.item(iconStack, cardX + 5, cardY + 13);

                            String prof = "";
                            int lvl = 1;
                            if (capStack.getItem() instanceof VillagerCapsuleItem) {
                                prof = VillagerCapsuleItem.getProfession(capStack);
                                lvl = VillagerCapsuleItem.getLevel(capStack);
                            }
                            if (prof.isEmpty() || prof.equalsIgnoreCase("none")) prof = (def != null) ? def.professionName() : "Villager";

                            drawFlatText(graphics, "Stall #" + (stallIdx + 1), cardX + 26, cardY + 7, 0xFFFFFFFF);
                            String profLabel = capitalize(prof);
                            if (this.font.width(profLabel) > 64) profLabel = this.font.plainSubstrByWidth(profLabel, 58) + "..";
                            drawFlatText(graphics, profLabel, cardX + 26, cardY + 18, 0xFF2ECC71);
                            drawFlatText(graphics, "Lvl " + (lvl > 0 ? lvl : 1), cardX + 26, cardY + 29, 0xFFFFD700);
                        } else {
                            graphics.fill(cardX, cardY, cardX + cardW, cardY + cardH, hovered ? 0xFF242F3A : 0xFF1A222A);
                            drawBoxOutline(graphics, cardX, cardY, cardW, cardH, hovered ? 0xFF00E5FF : 0xFF354250);

                            ItemStack defaultIcon = (def != null) ? new ItemStack(def.defaultStationItem()) : new ItemStack(ModItems.VILLAGER_CAPSULE.get());
                            graphics.item(defaultIcon, cardX + 5, cardY + 13);

                            drawFlatText(graphics, "Stall #" + (stallIdx + 1), cardX + 26, cardY + 7, 0xFFBDC3C7);
                            String label = (def != null) ? def.professionName() : "EMPTY";
                            if (this.font.width(label) > 64) label = this.font.plainSubstrByWidth(label, 58) + "..";
                            drawFlatText(graphics, label, cardX + 26, cardY + 18, 0xFF8899A6);
                            drawFlatText(graphics, "EMPTY", cardX + 26, cardY + 29, 0xFF7F8C8D);
                        }
                    }
                }
            }

            // Scrollbar track & thumb on dashboard
            int trackX = panelX + 208;
            int trackY = panelY + 38;
            int trackH = 180;
            graphics.fill(trackX, trackY, trackX + 4, trackY + trackH, 0xFF14181E);
            float frac = (float) this.tradingHallDashboardScrollRow / 3.0F;
            int thumbH = 45;
            int thumbY = trackY + (int) ((trackH - thumbH) * frac);
            graphics.fill(trackX, thumbY, trackX + 4, thumbY + thumbH, 0xFF00E5FF);

            drawFlatCenteredText(graphics, "Scroll for all 14 Stalls", panelX + 110, panelY + 230, 0xFF5D6D7E);
        } else if (activeStall == 13) {
            // ================= PIGLIN BARTER STALL (#14) VIEW =================
            // Modular Back Button [ ◀ Stalls ]
            boolean bHover = insideRect(mouseX, mouseY, panelX + 8, panelY + 6, 64, 14);
            graphics.fill(panelX + 8, panelY + 6, panelX + 72, panelY + 20, bHover ? 0xFF3A4B5C : 0xFF25303D);
            drawBoxOutline(graphics, panelX + 8, panelY + 6, 64, 14, bHover ? 0xFF00FFCC : 0xFF00E5FF);
            drawFlatCenteredText(graphics, "◀ Stalls", panelX + 40, panelY + 9, 0xFF00E5FF);

            drawFlatCenteredText(graphics, "Piglin Barter (#14)", panelX + 142, panelY + 9, 0xFFFFD700);

            // Capsule socket: panelX + 44, panelY + 28
            drawTechSlot(graphics, panelX + 44, panelY + 28);
            drawFlatCenteredText(graphics, "Piglin", panelX + 52, panelY + 48, 0xFF8899A6);

            // Workstation socket: panelX + 158, panelY + 28
            drawTechSlot(graphics, panelX + 158, panelY + 28);
            drawFlatCenteredText(graphics, "Station", panelX + 166, panelY + 48, 0xFF8899A6);

            boolean hasPiglin = TerminalMenu.isCapsuleAllowedInStall(this.menu.getVillagerPodContainer().getItem(13 * 2), 13) || "Piglin Barterer".equals(this.menu.getSyncedVillagerProfession());
            boolean linked = this.menu.isSyncedVillagerStationLinked() || TerminalMenu.isWorkstationAllowedInStall(this.menu.getVillagerPodContainer().getItem(13 * 2 + 1), 13);

            // Connection link line
            graphics.fill(panelX + 63, panelY + 36, panelX + 157, panelY + 38, linked ? 0xFF2ECC71 : 0xFF4A5562);
            graphics.fill(panelX + 107, panelY + 34, panelX + 113, panelY + 40, linked ? 0xFF2ECC71 : (hasPiglin ? 0xFFE74C3C : 0xFF4A5562));

            // Eject button: panelX + 82, panelY + 44, 56, 14
            boolean ejectHover = insideRect(mouseX, mouseY, panelX + 82, panelY + 44, 56, 14);
            if (hasPiglin) {
                graphics.fill(panelX + 82, panelY + 44, panelX + 138, panelY + 58, ejectHover ? 0xFF922B21 : 0xFF78281F);
                drawBoxOutline(graphics, panelX + 82, panelY + 44, 56, 14, 0xFFE74C3C);
                drawFlatCenteredText(graphics, "EJECT", panelX + 110, panelY + 47, 0xFFFFFFFF);
            } else {
                graphics.fill(panelX + 82, panelY + 44, panelX + 138, panelY + 58, 0xFF222830);
                drawBoxOutline(graphics, panelX + 82, panelY + 44, 56, 14, 0xFF3A4450);
                drawFlatCenteredText(graphics, "EMPTY", panelX + 110, panelY + 47, 0xFF5D6D7E);
            }

            // Status message
            if (hasPiglin) {
                drawFlatCenteredText(graphics, "Piglin Barterer", panelX + 110, panelY + 62, 0xFFFFAA00);
                if (linked) {
                    drawFlatCenteredText(graphics, "Station Linked: Ready to Barter", panelX + 110, panelY + 74, 0xFF2ECC71);
                } else {
                    drawFlatCenteredText(graphics, "Insert Gold Block in Station to Link", panelX + 110, panelY + 74, 0xFFE74C3C);
                }
            } else {
                drawFlatCenteredText(graphics, "Insert Piglin Capsule to Barter", panelX + 110, panelY + 68, 0xFF8899A6);
            }

            // Gold Reserves Box (panelX + 10, panelY + 88, 200, 32)
            ItemStack goldIngot = new ItemStack(Items.GOLD_INGOT);
            long termGold = this.menu.countStoredItems(goldIngot);
            long invGold = this.menu.countPlayerInvItems(goldIngot);
            long totalGold = termGold + invGold;

            graphics.fill(panelX + 10, panelY + 88, panelX + 210, panelY + 120, 0xFF14181E);
            drawBoxOutline(graphics, panelX + 10, panelY + 88, 200, 32, 0xFF354250);
            graphics.item(goldIngot, panelX + 16, panelY + 96);
            drawFlatText(graphics, "Gold Ingot Reserves:", panelX + 38, panelY + 93, 0xFFBDC3C7);
            drawFlatText(graphics, totalGold + " Available (Term: " + termGold + ", Inv: " + invGold + ")", panelX + 38, panelY + 105, totalGold > 0 ? 0xFFFFD700 : 0xFFE74C3C);

            // Barter 1x Button: panelX + 10, panelY + 126, 200, 22
            boolean can1x = hasPiglin && linked && totalGold >= 1;
            boolean h1 = insideRect(mouseX, mouseY, panelX + 10, panelY + 126, 200, 22);
            graphics.fill(panelX + 10, panelY + 126, panelX + 210, panelY + 148, can1x ? (h1 ? 0xFF27AE60 : 0xFF1E8449) : 0xFF20262C);
            drawBoxOutline(graphics, panelX + 10, panelY + 126, 200, 22, can1x ? (h1 ? 0xFF00FF7F : 0xFF2ECC71) : 0xFF3A4450);
            drawFlatCenteredText(graphics, "⚡ BARTER 1x (1 Gold)", panelX + 110, panelY + 133, can1x ? 0xFFFFFFFF : 0xFF6C7A89);

            // Barter 10x Button: panelX + 10, panelY + 154, 200, 22
            boolean can10x = hasPiglin && linked && totalGold >= 1;
            boolean h10 = insideRect(mouseX, mouseY, panelX + 10, panelY + 154, 200, 22);
            int bCount = (int) Math.min(10, totalGold);
            graphics.fill(panelX + 10, panelY + 154, panelX + 210, panelY + 176, can10x ? (h10 ? 0xFF27AE60 : 0xFF1E8449) : 0xFF20262C);
            drawBoxOutline(graphics, panelX + 10, panelY + 154, 200, 22, can10x ? (h10 ? 0xFF00FF7F : 0xFF2ECC71) : 0xFF3A4450);
            drawFlatCenteredText(graphics, "⚡ BARTER 10x (" + (bCount > 0 ? bCount : 10) + " Gold)", panelX + 110, panelY + 161, can10x ? 0xFFFFFFFF : 0xFF6C7A89);

            // Notes Box (panelX + 10, panelY + 182, 200, 48)
            graphics.fill(panelX + 10, panelY + 182, panelX + 210, panelY + 230, 0xFF161C22);
            drawBoxOutline(graphics, panelX + 10, panelY + 182, 200, 48, 0xFF2A3440);
            drawFlatText(graphics, "• Authentic Vanilla Piglin Barter", panelX + 16, panelY + 188, 0xFF8899A6);
            drawFlatText(graphics, "• Drops deposited to Terminal Storage", panelX + 16, panelY + 200, 0xFF2ECC71);
            drawFlatText(graphics, "• Manual only - preserves your Gold", panelX + 16, panelY + 212, 0xFFFFD700);
        } else {
            // ================= VILLAGER STALL VIEW: Selected Stall Management & Trades =================
            // Modular Back Button [ ◀ Stalls ]
            boolean bHover = insideRect(mouseX, mouseY, panelX + 8, panelY + 6, 64, 14);
            graphics.fill(panelX + 8, panelY + 6, panelX + 72, panelY + 20, bHover ? 0xFF3A4B5C : 0xFF25303D);
            drawBoxOutline(graphics, panelX + 8, panelY + 6, 64, 14, bHover ? 0xFF00FFCC : 0xFF00E5FF);
            drawFlatCenteredText(graphics, "◀ Stalls", panelX + 40, panelY + 9, 0xFF00E5FF);

            drawFlatCenteredText(graphics, "Trading Stall #" + (activeStall + 1), panelX + 138, panelY + 9, 0xFFFFFFFF);

            // Capsule socket: panelX + 44, panelY + 28
            drawTechSlot(graphics, panelX + 44, panelY + 28);
            drawFlatCenteredText(graphics, "Capsule", panelX + 52, panelY + 48, 0xFF8899A6);

            // Workstation socket: panelX + 158, panelY + 28
            drawTechSlot(graphics, panelX + 158, panelY + 28);
            drawFlatCenteredText(graphics, "Station", panelX + 166, panelY + 48, 0xFF8899A6);

            boolean hasVillager = !this.menu.getVillagerPodContainer().getItem(activeStall * 2).isEmpty();
            boolean linked = this.menu.isSyncedVillagerStationLinked();

            // Connection link line
            graphics.fill(panelX + 63, panelY + 36, panelX + 157, panelY + 38, linked ? 0xFF2ECC71 : 0xFF4A5562);
            graphics.fill(panelX + 107, panelY + 34, panelX + 113, panelY + 40, linked ? 0xFF2ECC71 : (hasVillager ? 0xFFE74C3C : 0xFF4A5562));

            // Eject button: panelX + 82, panelY + 44, 56, 14
            boolean ejectHover = insideRect(mouseX, mouseY, panelX + 82, panelY + 44, 56, 14);
            if (hasVillager) {
                graphics.fill(panelX + 82, panelY + 44, panelX + 138, panelY + 58, ejectHover ? 0xFF922B21 : 0xFF78281F);
                drawBoxOutline(graphics, panelX + 82, panelY + 44, 56, 14, 0xFFE74C3C);
                drawFlatCenteredText(graphics, "EJECT", panelX + 110, panelY + 47, 0xFFFFFFFF);
            } else {
                graphics.fill(panelX + 82, panelY + 44, panelX + 138, panelY + 58, 0xFF222830);
                drawBoxOutline(graphics, panelX + 82, panelY + 44, 56, 14, 0xFF3A4450);
                drawFlatCenteredText(graphics, "EMPTY", panelX + 110, panelY + 47, 0xFF5D6D7E);
            }

            // Villager details / XP bar
            if (hasVillager) {
                String prof = this.menu.getSyncedVillagerProfession();
                if (prof.isEmpty()) prof = "unemployed";
                int lvl = this.menu.getSyncedVillagerLevel();
                String levelStr = "Lvl " + (lvl > 0 ? lvl : 1) + " " + capitalize(prof);
                drawFlatCenteredText(graphics, levelStr, panelX + 110, panelY + 61, 0xFFFFD700);

                int xp = this.menu.getSyncedVillagerXp();
                int maxXp = this.menu.getSyncedVillagerMaxXp();
                graphics.fill(panelX + 24, panelY + 72, panelX + 196, panelY + 80, 0xFF14181E);
                drawBoxOutline(graphics, panelX + 24, panelY + 72, 172, 8, 0xFF3A4450);
                float progress = maxXp > 0 ? Mth.clamp((float) xp / maxXp, 0.0F, 1.0F) : (lvl >= 5 ? 1.0F : 0.0F);
                int fillW = (int) (170 * progress);
                if (fillW > 0) {
                    graphics.fill(panelX + 25, panelY + 73, panelX + 25 + fillW, panelY + 79, 0xFF2ECC71);
                }
                drawFlatCenteredText(graphics, xp + " / " + (lvl >= 5 ? "MAX" : maxXp) + " XP", panelX + 110, panelY + 82, 0xFF8899A6);
            } else {
                drawFlatCenteredText(graphics, "Insert Villager Capsule", panelX + 110, panelY + 68, 0xFF8899A6);
            }

            // Trade Offers List (starts at panelY + 94)
            var offers = this.menu.getSyncedTradeOffers();
            int totalOffers = offers.size();
            int maxVisible = 4;
            int scrollable = Math.max(0, totalOffers - maxVisible);
            this.tradingHallScrollRow = Mth.clamp(this.tradingHallScrollRow, 0, scrollable);

            int start = this.tradingHallScrollRow;
            int count = Math.min(maxVisible, totalOffers - start);

            if (totalOffers == 0) {
                if (hasVillager) {
                    drawFlatCenteredText(graphics, "No trades available yet", panelX + 110, panelY + 110, 0xFF8899A6);
                    drawFlatCenteredText(graphics, "Assign workstation to enable trades", panelX + 110, panelY + 122, 0xFF5D6D7E);
                }
            } else {
                for (int i = 0; i < count; i++) {
                    int offerIndex = start + i;
                    int cardY = panelY + 94 + i * 31;
                    var offer = offers.get(offerIndex);

                    boolean cardHovered = insideRect(mouseX, mouseY, panelX + 10, cardY, 196, 29);
                    graphics.fill(panelX + 10, cardY, panelX + 206, cardY + 29, cardHovered ? 0xFF242F38 : 0xFF1A222A);
                    drawBoxOutline(graphics, panelX + 10, cardY, 196, 29, offer.outOfStock() ? 0xFF78281F : (cardHovered ? 0xFF00E5FF : 0xFF354250));

                    // Cost A slot
                    renderTradeItem(graphics, offer.costA(), panelX + 14, cardY + 6);

                    // Cost B slot (if present)
                    if (!offer.costB().isEmpty()) {
                        renderTradeItem(graphics, offer.costB(), panelX + 34, cardY + 6);
                    }

                    // Arrow
                    int arrowX = offer.costB().isEmpty() ? panelX + 38 : panelX + 54;
                    drawFlatText(graphics, "➜", arrowX, cardY + 10, 0xFF8899A6);

                    // Result slot
                    int resX = offer.costB().isEmpty() ? panelX + 52 : panelX + 68;
                    renderTradeItem(graphics, offer.result(), resX, cardY + 6);

                    // Stock/uses label
                    int infoX = offer.costB().isEmpty() ? panelX + 74 : panelX + 90;
                    if (offer.outOfStock()) {
                        drawFlatText(graphics, "OUT OF", infoX, cardY + 6, 0xFFE74C3C);
                        drawFlatText(graphics, "STOCK", infoX, cardY + 15, 0xFFE74C3C);
                    } else {
                        int left = offer.maxUses() - offer.uses();
                        drawFlatText(graphics, left + " left", infoX, cardY + 11, 0xFF8899A6);
                    }

                    // Trade Button: panelX + 148, cardY + 5, w: 52, h: 20
                    int tradeBtnX = panelX + 148;
                    int tradeBtnY = cardY + 5;
                    boolean canAfford = this.menu.canAffordTrade(offer);
                    boolean tBtnHover = insideRect(mouseX, mouseY, tradeBtnX, tradeBtnY, 52, 20);

                    if (offer.outOfStock()) {
                        graphics.fill(tradeBtnX, tradeBtnY, tradeBtnX + 52, tradeBtnY + 20, 0xFF2A1C1C);
                        drawBoxOutline(graphics, tradeBtnX, tradeBtnY, 52, 20, 0xFF78281F);
                        drawFlatCenteredText(graphics, "LOCKED", tradeBtnX + 26, tradeBtnY + 6, 0xFFE74C3C);
                    } else if (!canAfford) {
                        graphics.fill(tradeBtnX, tradeBtnY, tradeBtnX + 52, tradeBtnY + 20, 0xFF20262C);
                        drawBoxOutline(graphics, tradeBtnX, tradeBtnY, 52, 20, 0xFF3A4450);
                        drawFlatCenteredText(graphics, "TRADE", tradeBtnX + 26, tradeBtnY + 6, 0xFF6C7A89);
                    } else {
                        graphics.fill(tradeBtnX, tradeBtnY, tradeBtnX + 52, tradeBtnY + 20, tBtnHover ? 0xFF27AE60 : 0xFF1E8449);
                        drawBoxOutline(graphics, tradeBtnX, tradeBtnY, 52, 20, tBtnHover ? 0xFF00FF7F : 0xFF2ECC71);
                        drawFlatCenteredText(graphics, "TRADE", tradeBtnX + 26, tradeBtnY + 6, 0xFFFFFFFF);
                    }
                }

                // Scrollbar track & thumb
                if (scrollable > 0) {
                    int trackX = panelX + 210;
                    int trackY = panelY + 94;
                    int trackH = 124;
                    graphics.fill(trackX, trackY, trackX + 4, trackY + trackH, 0xFF14181E);
                    float scrollFrac = (float) this.tradingHallScrollRow / scrollable;
                    int thumbH = Math.max(16, trackH / (scrollable + 1));
                    int thumbY = trackY + (int) ((trackH - thumbH) * scrollFrac);
                    graphics.fill(trackX, thumbY, trackX + 4, thumbY + thumbH, 0xFF00E5FF);
                }
            }
        }
    }

    private void renderTradeItem(GuiGraphicsExtractor graphics, ItemStack stack, int x, int y) {
        if (stack.isEmpty()) return;
        drawTechSlot(graphics, x, y);
        graphics.item(stack, x, y);
        graphics.itemDecorations(this.font, stack, x, y);
    }

    // Dialogue Box for Workstation Modules (212 x 112 - enlarged, spacious layout)
    private void drawDialogueBox(GuiGraphicsExtractor graphics, int panelX, int panelY, String title) {
        int x1 = panelX + 4;
        int y1 = panelY + 108;
        int x2 = panelX + 216;
        int y2 = panelY + 220;

        // Dark tech inset
        graphics.fill(x1, y1, x2, y2, 0xFF151D24);

        // Tech bezel border
        graphics.fill(x1, y1, x2, y1 + 1, 0xFF3B4856);
        graphics.fill(x1, y1, x1 + 1, y2, 0xFF3B4856);
        graphics.fill(x1, y2 - 1, x2, y2, 0xFF0E1620);
        graphics.fill(x2 - 1, y1, x2, y2, 0xFF0E1620);

        // Header separator line
        graphics.fill(x1 + 4, y1 + 18, x2 - 4, y1 + 19, 0xFF243342);

        // Station title
        drawFlatText(graphics, title, x1 + 6, y1 + 5, 0xFF00D2D3);
    }

    private void renderSmelterUI(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        drawTechSlot(graphics, panelX + 58, panelY + 39); // Input
        drawTechSlot(graphics, panelX + 58, panelY + 75); // Fuel
        drawResultSlot(graphics, panelX + 118, panelY + 57); // Output

        // Animated Flame
        int burn = this.menu.getSmelterBurnTime();
        int maxBurn = this.menu.getSmelterMaxBurnTime();
        if (burn > 0 && maxBurn > 0) {
            int flameH = burn * 14 / maxBurn;
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, LIT_PROGRESS_SPRITE, 14, 14, 0, 14 - flameH, panelX + 59, panelY + 58 + 14 - flameH, 14, flameH);
        }

        // Cook Progress Arrow
        int cook = this.menu.getSmelterCookTime();
        int dur = this.menu.getSmelterCookDuration();
        int arrowW = (dur > 0 && cook > 0) ? (cook * 24 / dur) : 0;
        if (arrowW > 0) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BURN_PROGRESS_SPRITE, 24, 16, 0, 0, panelX + 83, panelY + 57, arrowW, 16);
        }

        // Enlarged Dialogue Box
        drawDialogueBox(graphics, panelX, panelY, "Smelter Station");
        int textX = panelX + 11;
        drawFlatText(graphics, "• Automatic Smelting", textX, panelY + 132, 0xFFAAAAAA);
        drawFlatText(graphics, "• Place fuel in bottom slot", textX, panelY + 146, 0xFFAAAAAA);
        drawFlatText(graphics, "• Runs in background", textX, panelY + 160, 0xFF55FF55);
        drawFlatText(graphics, "• Items auto-collect to output", textX, panelY + 174, 0xFFAAAAAA);

        drawFlatCenteredText(graphics, "Slot memory preserved on exit.", panelX + 110, panelY + 226, 0xFF718096);
    }

    private void renderBrewingUI(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        drawTechSlot(graphics, panelX + 19, panelY + 39); // Fuel (Blaze)
        drawTechSlot(graphics, panelX + 81, panelY + 39); // Ingredient
        drawTechSlot(graphics, panelX + 58, panelY + 73); // Potion 0
        drawTechSlot(graphics, panelX + 81, panelY + 80); // Potion 1
        drawTechSlot(graphics, panelX + 104, panelY + 73); // Potion 2

        // Fuel Bar
        int fuel = this.menu.getBrewingFuel();
        int fuelW = Math.clamp(fuel * 18 / 20, 0, 18);
        if (fuelW > 0) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, FUEL_LENGTH_SPRITE, 18, 4, 0, 0, panelX + 60, panelY + 32, fuelW, 4);
        }

        // Brew Progress & Bubbles
        int brewTime = this.menu.getBrewingTime();
        if (brewTime > 0) {
            int progress = (int) (28.0F * (1.0F - (float) brewTime / 400.0F));
            if (progress > 0) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BREW_PROGRESS_SPRITE, 9, 28, 0, 0, panelX + 97, panelY + 44, 9, progress);
            }
            int bubbleIdx = (brewTime / 2) % 7;
            int bubbleH = BUBBLE_LENGTHS[bubbleIdx];
            if (bubbleH > 0) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, BUBBLES_SPRITE, 12, 29, 0, 29 - bubbleH, panelX + 63, panelY + 44 + 29 - bubbleH, 12, bubbleH);
            }
        }

        // Enlarged Dialogue Box
        drawDialogueBox(graphics, panelX, panelY, "Brewing Stand");
        int textX = panelX + 11;
        drawFlatText(graphics, "• Automatic Potion Brewing", textX, panelY + 132, 0xFFAAAAAA);
        drawFlatText(graphics, "• Blaze powder in left slot", textX, panelY + 146, 0xFFAAAAAA);
        drawFlatText(graphics, "• Runs in background", textX, panelY + 160, 0xFF55FF55);
        drawFlatText(graphics, "• Brews 3 bottles at once", textX, panelY + 174, 0xFFAAAAAA);

        drawFlatCenteredText(graphics, "Slot memory preserved on exit.", panelX + 110, panelY + 226, 0xFF718096);
    }

    private void renderAnvilUI(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        // Hammer Icon
        drawFlatText(graphics, "🔨", panelX + 32, panelY + 36, 0xFFFFFFFF);

        // Name box background
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, TEXT_FIELD_SPRITE, panelX + 60, panelY + 41, 110, 16);

        // Slots
        drawTechSlot(graphics, panelX + 29, panelY + 69);
        drawFlatText(graphics, "+", panelX + 58, panelY + 73, 0xFF888888);
        drawTechSlot(graphics, panelX + 78, panelY + 69);
        drawFlatText(graphics, "➜", panelX + 107, panelY + 73, 0xFF888888);
        drawResultSlot(graphics, panelX + 136, panelY + 69);

        // Enlarged Dialogue Box
        drawDialogueBox(graphics, panelX, panelY, "Anvil Station");
        int textX = panelX + 11;
        int cost = this.menu.getAnvilCost();

        if (cost > 0) {
            var player = Minecraft.getInstance().player;
            boolean canAfford = (player != null && (player.experienceLevel >= cost || player.isCreative()));
            int costColor = canAfford ? 0xFF55FF55 : 0xFFFF5555;
            drawFlatText(graphics, "• Output item is ready!", textX, panelY + 132, 0xFFFFFFFF);
            drawFlatText(graphics, "• Cost: " + cost + " XP Levels", textX, panelY + 146, costColor);
            drawFlatText(graphics, canAfford ? "• Click output to retrieve" : "• More experience required", textX, panelY + 160, canAfford ? 0xFF88BB88 : 0xFFEC7063);
            drawFlatText(graphics, "• Renaming & repair applied", textX, panelY + 174, 0xFFAAAAAA);
        } else {
            drawFlatText(graphics, "• Insert gear & repair material", textX, panelY + 132, 0xFFAAAAAA);
            drawFlatText(graphics, "• Enter name in top field", textX, panelY + 146, 0xFFAAAAAA);
            drawFlatText(graphics, "• Combine enchants & repair", textX, panelY + 160, 0xFFAAAAAA);
            drawFlatText(graphics, "• Cost shown when recipe valid", textX, panelY + 174, 0xFF55FF55);
        }

        drawFlatCenteredText(graphics, "Slot memory preserved on exit.", panelX + 110, panelY + 226, 0xFF718096);
    }

    private void renderStonecutterUI(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        drawTechSlot(graphics, panelX + 14, panelY + 55); // Input
        drawResultSlot(graphics, panelX + 144, panelY + 55); // Output

        // 4x3 Recipe Grid (nudged to the right so it never overlaps input slot!)
        List<ItemStack> recipes = this.menu.getStonecutterRecipeResults();
        int selected = this.menu.getSelectedStonecutterRecipeIndex();

        for (int i = 0; i < 12; i++) {
            int col = i % 4;
            int row = i / 4;
            int rx = panelX + 46 + col * 16;
            int ry = panelY + 39 + row * 18;
            int actualIdx = stonecutterStartIndex + i;

            if (actualIdx < recipes.size()) {
                boolean isSel = (actualIdx == selected);
                boolean isHov = mouseX >= rx && mouseX < rx + 16 && mouseY >= ry && mouseY < ry + 18;
                Identifier sprite = isSel ? STONECUTTER_RECIPE_SELECTED_SPRITE : (isHov ? STONECUTTER_RECIPE_HIGHLIGHTED_SPRITE : STONECUTTER_RECIPE_SPRITE);
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, rx, ry, 16, 18);
                graphics.item(recipes.get(actualIdx), rx, ry + 1);
            }
        }

        // Stonecutter scrollbar
        int total = recipes.size();
        int scrollableRows = Math.max(0, (total + 4 - 1) / 4 - 3);
        int thumbY = (scrollableRows > 0) ? (int) (this.stonecutterScrollOffs * (54 - 15)) : 0;
        Identifier scThumb = (scrollableRows > 0) ? STONECUTTER_SCROLLER_SPRITE : STONECUTTER_SCROLLER_DISABLED_SPRITE;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, scThumb, panelX + 112, panelY + 37 + thumbY, 12, 15);

        // Arrow
        drawFlatText(graphics, "➜", panelX + 128, panelY + 59, 0xFF888888);

        // Enlarged Dialogue Box
        drawDialogueBox(graphics, panelX, panelY, "Stone Shaping Station");
        int textX = panelX + 11;
        drawFlatText(graphics, "• Insert stone in input slot", textX, panelY + 132, 0xFFAAAAAA);
        drawFlatText(graphics, "• Select block recipe from grid", textX, panelY + 146, 0xFFAAAAAA);
        drawFlatText(graphics, "• Direct crafting to inventory", textX, panelY + 160, 0xFF55FF55);
        drawFlatText(graphics, "• Preserves extra materials", textX, panelY + 174, 0xFFAAAAAA);

        drawFlatCenteredText(graphics, "Slot memory preserved on exit.", panelX + 110, panelY + 226, 0xFF718096);
    }

    private void renderCartographyUI(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        drawTechSlot(graphics, panelX + 28, panelY + 55); // Map slot
        drawFlatText(graphics, "+", panelX + 54, panelY + 59, 0xFF718096);
        drawTechSlot(graphics, panelX + 68, panelY + 55); // Additional slot
        drawFlatText(graphics, "➜", panelX + 104, panelY + 59, 0xFF5D6D7E);
        drawResultSlot(graphics, panelX + 128, panelY + 55); // Result slot

        // Enlarged Dialogue Box
        drawDialogueBox(graphics, panelX, panelY, "Cartography Station");
        int textX = panelX + 11;
        drawFlatText(graphics, "• Map + Paper: Zoom out map", textX, panelY + 132, 0xFF55FF55);
        drawFlatText(graphics, "• Map + Empty Map: Clone map", textX, panelY + 146, 0xFFAAAAAA);
        drawFlatText(graphics, "• Map + Glass Pane: Lock map", textX, panelY + 160, 0xFFAAAAAA);
        drawFlatText(graphics, "• Vanilla recipes supported", textX, panelY + 174, 0xFF00D2D3);

        drawFlatCenteredText(graphics, "Slot memory preserved on exit.", panelX + 110, panelY + 226, 0xFF718096);
    }

    private void renderGrindstoneUI(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        drawTechSlot(graphics, panelX + 44, panelY + 44); // Top input
        drawTechSlot(graphics, panelX + 44, panelY + 68); // Bottom input
        drawFlatText(graphics, "➜", panelX + 78, panelY + 58, 0xFF888888);
        drawResultSlot(graphics, panelX + 110, panelY + 54); // Output

        // Dialogue Box
        drawDialogueBox(graphics, panelX, panelY, "Grindstone Station");
        int textX = panelX + 11;
        drawFlatText(graphics, "• Disenchant items or books", textX, panelY + 132, 0xFF55FF55);
        drawFlatText(graphics, "• Combine damaged gear", textX, panelY + 146, 0xFFAAAAAA);
        drawFlatText(graphics, "• Direct XP to player", textX, panelY + 160, 0xFF00D2D3);
        drawFlatText(graphics, "• Removes non-curse enchants", textX, panelY + 174, 0xFFAAAAAA);

        drawFlatCenteredText(graphics, "Slot memory preserved on exit.", panelX + 110, panelY + 226, 0xFF718096);
    }

    private void renderSmithingUI(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        // Draw 3 input tech slots and 1 result slot
        drawTechSlot(graphics, panelX + 20, panelY + 55); // Template
        drawTechSlot(graphics, panelX + 48, panelY + 55); // Base
        drawTechSlot(graphics, panelX + 76, panelY + 55); // Addition
        drawFlatText(graphics, "+", panelX + 104, panelY + 59, 0xFF888888);
        drawResultSlot(graphics, panelX + 132, panelY + 55); // Result

        // Labels above slots
        drawFlatCenteredText(graphics, "Template", panelX + 28, panelY + 44, 0xFF8899A6);
        drawFlatCenteredText(graphics, "Base", panelX + 56, panelY + 44, 0xFF8899A6);
        drawFlatCenteredText(graphics, "Addition", panelX + 84, panelY + 44, 0xFF8899A6);

        // Dialogue Box
        drawDialogueBox(graphics, panelX, panelY, "Smithing Station");
        int textX = panelX + 11;
        drawFlatText(graphics, "\u2022 Upgrade gear with Netherite", textX, panelY + 132, 0xFF55FF55);
        drawFlatText(graphics, "\u2022 Apply Armor Trim Templates", textX, panelY + 146, 0xFFAAAAAA);
        drawFlatText(graphics, "\u2022 Preserves item enchants & names", textX, panelY + 160, 0xFF00D2D3);
        drawFlatText(graphics, "\u2022 Instant automated processing", textX, panelY + 174, 0xFFAAAAAA);

        drawFlatCenteredText(graphics, "Slot memory preserved on exit.", panelX + 110, panelY + 226, 0xFF718096);
    }

    private void renderEnchantingUI(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        drawTechSlot(graphics, panelX + 17, panelY + 69); // Gear
        drawTechSlot(graphics, panelX + 37, panelY + 69); // Lapis

        var player = Minecraft.getInstance().player;
        ItemStack lapis = this.menu.getEnchantingContainer().getItem(1);

        for (int i = 0; i < 3; i++) {
            int ox = panelX + 58;
            int oy = panelY + 42 + i * 19;
            int cost = this.menu.getEnchantCost(i);

            boolean hasXp = (player != null) && (player.experienceLevel >= cost || player.isCreative());
            boolean hasLapis = (player != null) && (player.isCreative() || (!lapis.isEmpty() && lapis.is(Items.LAPIS_LAZULI) && lapis.getCount() >= (i + 1)));
            boolean canOffer = cost > 0 && hasXp && hasLapis;
            boolean hovered = (mouseX >= ox && mouseX < ox + 108 && mouseY >= oy && mouseY < oy + 19);

            Identifier bgSprite = (cost <= 0) ? ENCHANTMENT_SLOT_DISABLED_SPRITE : (canOffer ? (hovered ? ENCHANTMENT_SLOT_HIGHLIGHTED_SPRITE : ENCHANTMENT_SLOT_SPRITE) : ENCHANTMENT_SLOT_DISABLED_SPRITE);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, bgSprite, ox, oy, 108, 19);

            if (cost > 0) {
                Identifier levelSprite = switch (i) {
                    case 0 -> canOffer ? LEVEL_1_SPRITE : LEVEL_1_DISABLED_SPRITE;
                    case 1 -> canOffer ? LEVEL_2_SPRITE : LEVEL_2_DISABLED_SPRITE;
                    default -> canOffer ? LEVEL_3_SPRITE : LEVEL_3_DISABLED_SPRITE;
                };
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, levelSprite, ox + 1, oy + 1, 16, 16);

                FormattedText rune = EnchantmentNames.getInstance().getRandomName(this.font, 86);
                int textColor = canOffer ? (hovered ? 0xFFFFFFA0 : 0xFF685E4A) : 0xFF403E38;
                drawFlatWordWrap(graphics, rune, ox + 19, oy + 2, 86, textColor);

                int costColor = canOffer ? 0xFF80FF20 : 0xFF407810;
                drawFlatText(graphics, String.valueOf(cost), ox + 106 - this.font.width(String.valueOf(cost)), oy + 8, costColor);
            }
        }

        // Enlarged Dialogue Box
        drawDialogueBox(graphics, panelX, panelY, "Arcane Enchanter");
        int textX = panelX + 11;
        drawFlatText(graphics, "• Select an enchantment above", textX, panelY + 132, 0xFF55FF55);
        drawFlatText(graphics, "• Requires XP levels and lapis", textX, panelY + 146, 0xFFAAAAAA);
        drawFlatText(graphics, "• Hover offer to inspect clue", textX, panelY + 160, 0xFFAAAAAA);
        drawFlatText(graphics, "• Direct enchantment on click", textX, panelY + 174, 0xFFAAAAAA);

        drawFlatCenteredText(graphics, "Slot memory preserved on exit.", panelX + 110, panelY + 226, 0xFF718096);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Suppress default container title rendering so custom headers render cleanly
    }

        private void renderAutocraftingUI(GuiGraphicsExtractor graphics, int panelX, int panelY, int mouseX, int mouseY) {
        ItemStack target = this.menu.getSelectedAutocraftTarget();
        if (target.isEmpty()) target = this.selectedAutocraftTarget;

        // Target Item Box centered in 220px panel (16x16 inner slot at panelX + 102, panelY + 28; 20x20 outer border at panelX + 100, panelY + 26)
        int targetSlotX = panelX + 102;
        int targetSlotY = panelY + 28;
        drawResultSlot(graphics, targetSlotX, targetSlotY);
        if (!target.isEmpty()) {
            graphics.item(target, targetSlotX, targetSlotY);
        } else {
            drawFlatCenteredText(graphics, "+", targetSlotX + 8, targetSlotY + 4, 0xFF7F8C8D);
        }
        if (insideRect(mouseX, mouseY, targetSlotX - 2, targetSlotY - 2, 20, 20)) {
            graphics.fill(targetSlotX, targetSlotY, targetSlotX + 16, targetSlotY + 16, 0x40FFFFFF);
        }

        // "Set From 3x3 Grid" Button at panelX + 20, panelY + 54, 180x14
        ItemStack gridRes = this.menu.getCraftingResult();
        String gridBtnText = gridRes.isEmpty() ? "[3x3 Grid Empty]" : "Set: " + gridRes.getHoverName().getString();
        if (this.font.width(gridBtnText) > 170) {
            gridBtnText = "Set: " + this.font.plainSubstrByWidth(gridRes.getHoverName().getString(), 120) + "...";
        }
        drawSmallButton(graphics, panelX + 20, panelY + 54, 180, 14, gridBtnText, mouseX, mouseY);

        // Count selector (+/- buttons) at panelY + 72
        int btnY = panelY + 72;
        drawSmallButton(graphics, panelX + 14, btnY, 20, 14, "-64", mouseX, mouseY);
        drawSmallButton(graphics, panelX + 38, btnY, 18, 14, "-10", mouseX, mouseY);
        drawSmallButton(graphics, panelX + 60, btnY, 16, 14, "-1", mouseX, mouseY);

        graphics.fill(panelX + 80, btnY, panelX + 140, btnY + 14, 0xFF1C2833);
        graphics.fill(panelX + 80, btnY, panelX + 140, btnY + 1, 0xFF4A5568);
        graphics.fill(panelX + 80, btnY, panelX + 140, btnY + 13, 0xFF4A5568);
        drawFlatCenteredText(graphics, String.valueOf(autocraftCount), panelX + 110, btnY + 3, 0xFFFFFFFF);

        drawSmallButton(graphics, panelX + 144, btnY, 16, 14, "+1", mouseX, mouseY);
        drawSmallButton(graphics, panelX + 164, btnY, 18, 14, "+10", mouseX, mouseY);
        drawSmallButton(graphics, panelX + 186, btnY, 20, 14, "+64", mouseX, mouseY);

        // Required Ingredients Box (panelY + 92 to panelY + 206) - 200px wide, perfect fit!
        graphics.fill(panelX + 10, panelY + 92, panelX + 210, panelY + 206, 0xFF151D24);
        drawBoxOutline(graphics, panelX + 10, panelY + 92, 200, 114, 0xFF3B4856);

        drawFlatText(graphics, "Required Ingredients:", panelX + 16, panelY + 96, 0xFF00D2D3);

        boolean canCraft = false;
        if (!target.isEmpty()) {
            var check = this.menu.checkAutocraftMaterials(target, autocraftCount);
            canCraft = check.canCraft();
            List<Map.Entry<Item, Integer>> neededList = new ArrayList<>(check.needed().entrySet());
            this.autocraftTotalIngredients = neededList.size();
            int maxScroll = Math.max(0, this.autocraftTotalIngredients - 4);
            this.autocraftScrollRow = Mth.clamp(this.autocraftScrollRow, 0, maxScroll);

            for (int r = 0; r < 4; r++) {
                int itemIdx = this.autocraftScrollRow + r;
                if (itemIdx >= neededList.size()) break;
                var entry = neededList.get(itemIdx);
                int reqY = panelY + 110 + r * 17;
                ItemStack reqStack = new ItemStack(entry.getKey());
                graphics.item(reqStack, panelX + 16, reqY);

                int need = entry.getValue();
                int have = check.available().getOrDefault(entry.getKey(), 0);
                int craftable = check.craftable().getOrDefault(entry.getKey(), 0);
                boolean enoughDirect = have >= need;
                boolean enoughTotal = (have + craftable) >= need;

                if (enoughDirect) {
                    drawFlatText(graphics, have + " / " + need, panelX + 36, reqY + 4, 0xFF55FF55);
                } else if (enoughTotal) {
                    String text = have + " (+" + craftable + ") / " + need;
                    if (this.font.width(text) > 156) {
                        text = have + " / " + need + " [Craft]";
                    }
                    drawFlatText(graphics, text, panelX + 36, reqY + 4, 0xFF00D2D3);
                } else {
                    drawFlatText(graphics, have + " / " + need, panelX + 36, reqY + 4, 0xFFFF5555);
                }
            }

            if (neededList.isEmpty()) {
                drawFlatText(graphics, "No ingredients required", panelX + 16, panelY + 120, 0xFF55FF55);
            }

            // Scrollbar track & thumb if more than 4 ingredients
            if (this.autocraftTotalIngredients > 4) {
                int trackX = panelX + 198;
                int trackY = panelY + 110;
                int trackH = 68;
                graphics.fill(trackX, trackY, trackX + 6, trackY + trackH, 0xFF0D1217);
                int thumbH = Math.max(12, trackH * 4 / this.autocraftTotalIngredients);
                int thumbY = trackY + (int) ((float) this.autocraftScrollRow / maxScroll * (trackH - thumbH));
                graphics.fill(trackX + 1, thumbY, trackX + 5, thumbY + thumbH, 0xFF00D2D3);
            }

            // Subtle divider line between ingredients viewport and status text
            graphics.fill(panelX + 14, panelY + 180, panelX + 206, panelY + 181, 0xFF2A3644);

            // Clean status text at panelY + 188
            if (canCraft) {
                if (this.menu.isAutocraftRequiresSmelter()) {
                    drawFlatText(graphics, "\u2714 Smelter ready for craft", panelX + 16, panelY + 188, 0xFF00D2D3);
                } else if (check.hasSubCrafts()) {
                    drawFlatText(graphics, "\u2714 Sub-components queued", panelX + 16, panelY + 188, 0xFF00D2D3);
                } else {
                    drawFlatText(graphics, "\u2714 All ingredients ready", panelX + 16, panelY + 188, 0xFF55FF55);
                }
            } else {
                if (this.menu.isAutocraftMissingFuel()) {
                    drawFlatText(graphics, "\u2716 Smelter needs fuel (Coal/Lava)", panelX + 16, panelY + 188, 0xFFFF5555);
                } else if (this.menu.isAutocraftRequiresSmelter() && !this.menu.hasUpgrade(UpgradeType.SMELTER)) {
                    drawFlatText(graphics, "\u2716 Requires Smelter Upgrade", panelX + 16, panelY + 188, 0xFFFF5555);
                } else {
                    drawFlatText(graphics, "\u2716 Missing ingredients", panelX + 16, panelY + 188, 0xFFFF5555);
                }
            }
        } else {
            drawFlatText(graphics, "\u2022 Target from 3x3 Grid or JEI", panelX + 16, panelY + 114, 0xFF00D2D3);
            drawFlatText(graphics, "\u2022 Drag & drop item from JEI", panelX + 16, panelY + 130, 0xFFAAAAAA);
            drawFlatText(graphics, "\u2022 Or click item in storage", panelX + 16, panelY + 146, 0xFFAAAAAA);
            drawFlatText(graphics, "\u2022 Direct craft to storage", panelX + 16, panelY + 162, 0xFF55FF55);
        }

        // Dedicated Craft Button (panelY + 214, 200x24)
        int reqBtnY = panelY + 214;
        int reqBtnH = 24;
        boolean btnHov = mouseX >= panelX + 10 && mouseX < panelX + 210 && mouseY >= reqBtnY && mouseY < reqBtnY + reqBtnH;

        if (target.isEmpty()) {
            graphics.fill(panelX + 10, reqBtnY, panelX + 210, reqBtnY + reqBtnH, 0xFF2A3644);
            drawBoxOutline(graphics, panelX + 10, reqBtnY, 200, reqBtnH, 0xFF3B4856);
            drawFlatCenteredText(graphics, "[ SELECT TARGET ITEM ]", panelX + 110, reqBtnY + 8, 0xFF95A5A6);
        } else if (canCraft) {
            int bgCol = btnHov ? 0xFF2ECC71 : 0xFF27AE60;
            graphics.fill(panelX + 10, reqBtnY, panelX + 210, reqBtnY + reqBtnH, bgCol);
            drawBoxOutline(graphics, panelX + 10, reqBtnY, 200, reqBtnH, btnHov ? 0xFF58D68D : 0xFF1E8449);
            drawFlatCenteredText(graphics, "▶ CRAFT (" + autocraftCount + "x)", panelX + 110, reqBtnY + 8, 0xFFFFFFFF);
        } else {
            int bgCol = btnHov ? 0xFFE74C3C : 0xFFC0392B;
            graphics.fill(panelX + 10, reqBtnY, panelX + 210, reqBtnY + reqBtnH, bgCol);
            drawBoxOutline(graphics, panelX + 10, reqBtnY, 200, reqBtnH, btnHov ? 0xFFEC7063 : 0xFF922B21);
            drawFlatCenteredText(graphics, "MISSING INGREDIENTS", panelX + 110, reqBtnY + 8, 0xFFFFFFFF);
        }

        drawFlatCenteredText(graphics, "Items deposit directly to storage.", panelX + 110, panelY + 244, 0xFF5D6D7E);
    }
private void drawSmallCustomButton(GuiGraphicsExtractor graphics, int x, int y, int w, int h, String text, int bgColor, int mouseX, int mouseY) {
        boolean hovered = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        graphics.fill(x, y, x + w, y + h, hovered ? 0xFF2ECC71 : bgColor);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, hovered ? 0xFF58D68D : bgColor);
        drawFlatCenteredText(graphics, text, x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
    }

    private void drawSmallButton(GuiGraphicsExtractor graphics, int x, int y, int w, int h, String text, int mouseX, int mouseY) {
        boolean hovered = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
        graphics.fill(x, y, x + w, y + h, hovered ? 0xFF2980B9 : 0xFF34495E);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, hovered ? 0xFF3498DB : 0xFF2C3E50);
        drawFlatCenteredText(graphics, text, x + w / 2, y + (h - 8) / 2, hovered ? 0xFFFFFFFF : 0xFFECF0F1);
    }

    @Override
    protected void extractTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        super.extractTooltip(graphics, mouseX, mouseY);

        if (isInsideSearchClearButton(mouseX, mouseY)) {
            graphics.setTooltipForNextFrame(this.font,
                    Component.translatable("gui.aioterminalmod.clear_search").withStyle(ChatFormatting.AQUA),
                    mouseX, mouseY);
            return;
        }

        // Power Gauge & Compact Header Hover Tooltip
        int pbx = this.leftPos + CHASSIS_WIDTH + 2;
        int pby = this.topPos + 66;
        int offsetY = getOffsetY();
        boolean hoverGauge = (mouseX >= pbx && mouseX < pbx + 18 && mouseY >= pby && mouseY < pby + 54);
        boolean hoverHeader = (mouseX >= this.leftPos + 115 + STORAGE_EXTRA_WIDTH && mouseX < this.leftPos + 175 + STORAGE_EXTRA_WIDTH && mouseY >= this.topPos + 96 + offsetY && mouseY < this.topPos + 108 + offsetY);

        if (hoverGauge || hoverHeader) {
            List<Component> tip = new ArrayList<>();
            long curEnergy = this.menu.getEnergyLong();
            long maxEnergy = this.menu.getMaxEnergyLong();
            if (curEnergy == Long.MAX_VALUE || maxEnergy == Long.MAX_VALUE) {
                tip.add(Component.literal("\u26A1 Stored Power: \u221E " + powerUnit.getLabel()).withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD));
                tip.add(Component.literal("  Unit: [" + powerUnit.getLabel() + "] (Click to Toggle)").withStyle(ChatFormatting.YELLOW));
            } else {
                tip.add(Component.literal("\u26A1 Stored Power: " + powerUnit.format(curEnergy) + " / " + powerUnit.format(maxEnergy)).withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD));
                tip.add(Component.literal("  Unit: [" + powerUnit.getLabel() + "] (Click to Toggle)").withStyle(ChatFormatting.YELLOW));
                String exactFe = String.format(java.util.Locale.US, "%,d FE", curEnergy);
                String exactRf = String.format(java.util.Locale.US, "%,d RF", curEnergy);
                String exactJ = curEnergy <= Long.MAX_VALUE / 3L
                        ? String.format(java.util.Locale.US, "%,d J", (long) (curEnergy * 2.5))
                        : String.format(java.util.Locale.US, "%,.0f J", curEnergy * 2.5);
                String exactAe = String.format(java.util.Locale.US, "%,d AE", curEnergy / 2L);
                tip.add(Component.literal("  \u2248 " + exactFe + " | " + exactRf + " | " + exactJ + " | " + exactAe).withStyle(ChatFormatting.DARK_GRAY));
            }
            if (curEnergy <= 0) {
                tip.add(Component.literal("Status: ⚡ OFFLINE (No Power)").withStyle(ChatFormatting.RED).withStyle(ChatFormatting.BOLD));
            } else {
                tip.add(Component.literal("Status: ⚡ ONLINE").withStyle(ChatFormatting.GREEN));
            }
            tip.add(Component.literal("• Idle Drain: 2 FE/t (Block) / 5 FE/t (Handheld)").withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal("• Action Cost: 10 FE per operation").withStyle(ChatFormatting.GRAY));
            tip.add(Component.literal("• Compatible with FE & AE2 Power Grids").withStyle(ChatFormatting.DARK_AQUA));
            graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
            return;
        }

        // JEI Sync Mode Tooltip
        if (insideJeiSyncButton(mouseX, mouseY)) {
            List<Component> tip = new ArrayList<>();
            boolean jeiLoaded = net.neoforged.fml.ModList.get().isLoaded("jei");
            tip.add(Component.literal("JEI Sync Mode: ").withStyle(ChatFormatting.AQUA).append(Component.literal("[" + jeiSyncMode.getLabel() + "]").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD)));
            if (!jeiLoaded) {
                tip.add(Component.literal("  JEI not installed (standalone mode)").withStyle(ChatFormatting.DARK_GRAY));
            } else {
                tip.add(Component.literal("  Click to toggle synchronization mode:").withStyle(ChatFormatting.GRAY));
                tip.add(Component.literal("  OFF: Local terminal search only").withStyle(jeiSyncMode == JeiSyncMode.OFF ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY));
                tip.add(Component.literal("  1-W: Terminal search syncs to JEI").withStyle(jeiSyncMode == JeiSyncMode.ONE_WAY ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY));
                tip.add(Component.literal("  2-W: Bi-Directional sync (JEI <-> Terminal)").withStyle(jeiSyncMode == JeiSyncMode.BI_DIRECTIONAL ? ChatFormatting.WHITE : ChatFormatting.DARK_GRAY));
            }
            graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
            return;
        }

        // AIO Mek Suit Modular Adjustment Rail Tooltips (strictly Mek Suit Terminal only)
        if (this.menu.isMekSuitTerminal()) {
            if (insideMekSuitRailTab(mouseX, mouseY)) {
                List<Component> tip = List.of(
                        Component.literal("AIO Mek Suit Modules").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                        Component.literal("Toggle installed modular upgrade cards ON/OFF.").withStyle(ChatFormatting.GRAY)
                );
                graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                return;
            }
            if (isMekSuitRailVisible() && renderMekSuitRailTooltip(graphics, mouseX, mouseY)) {
                return;
            }
        }

        // Upgrades Radio Button / Socket Tooltip
        if (insideUpgradesRadioButton(mouseX, mouseY)) {
            List<Component> tooltip = new ArrayList<>();
            if (this.menu.hasModularCard()) {
                tooltip.add(Component.literal("Modular Upgrades Chip Installed").withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD));
                tooltip.add(Component.literal("• Left-Click to toggle Upgrades panel").withStyle(ChatFormatting.GREEN));
                tooltip.add(Component.literal("• Shift-Click, Right-Click, or click [EJECT CHIP] to remove chip").withStyle(ChatFormatting.GRAY));
            } else {
                tooltip.add(Component.literal("Modular Upgrade Socket (Empty)").withStyle(ChatFormatting.YELLOW).withStyle(ChatFormatting.BOLD));
                tooltip.add(Component.literal("• Insert a Modular Card here to enable Upgrades").withStyle(ChatFormatting.GRAY));
            }
            graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
            return;
        }

        // Ranching Socket Tooltip
        if (insideRanchSocket(mouseX, mouseY)) {
            List<Component> tooltip = new ArrayList<>();
            if (this.menu.hasModularRanchingCard()) {
                tooltip.add(Component.literal("Modular Ranching Card Installed").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
                tooltip.add(Component.literal("• Click with empty hand to toggle Animal Ranching").withStyle(ChatFormatting.GREEN));
                tooltip.add(Component.literal("• Shift-click to extract card and all socketed capsules").withStyle(ChatFormatting.GRAY));
                tooltip.add(Component.literal("• Sockets: 4 Automated Husbandry Bays").withStyle(ChatFormatting.YELLOW));
            } else {
                tooltip.add(Component.literal("Modular Ranching Socket").withStyle(ChatFormatting.YELLOW).withStyle(ChatFormatting.BOLD));
                tooltip.add(Component.literal("• Insert a Modular Ranching Card to unlock animal husbandry").withStyle(ChatFormatting.GRAY));
            }
            graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
            return;
        }

        // Mob Grind Socket Tooltip
        if (insideMobGrindSocket(mouseX, mouseY)) {
            List<Component> tooltip = new ArrayList<>();
            if (this.menu.hasMobGrindModule()) {
                tooltip.add(Component.literal("Mob Grind Module Installed").withStyle(ChatFormatting.RED).withStyle(ChatFormatting.BOLD));
                tooltip.add(Component.literal("• Click with empty hand to toggle Mob Grinder").withStyle(ChatFormatting.GREEN));
                tooltip.add(Component.literal("• Shift-click to extract module & canister").withStyle(ChatFormatting.GRAY));
                tooltip.add(Component.literal("• Sockets: 1 Automated Containment Chamber").withStyle(ChatFormatting.AQUA));
            } else {
                tooltip.add(Component.literal("Mob Grind Module Socket").withStyle(ChatFormatting.RED).withStyle(ChatFormatting.BOLD));
                tooltip.add(Component.literal("• Insert a Mob Grind Module to unlock mob grinding").withStyle(ChatFormatting.GRAY));
            }
            graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
            return;
        }

        // Left Panel: Mob Grinder Panel Eject Tooltips
        if (this.menu.getActiveLeftPanel() == LeftPanel.MOB_GRINDER && this.menu.hasMobGrindModule()) {
            int panelX = getLeftPanelX();
            int panelY = this.topPos;
            int ejX = panelX + 73;
            int ejY = panelY + 22;
            if (insideRect(mouseX, mouseY, ejX, ejY, 74, 14)) {
                List<Component> tooltip = new ArrayList<>();
                tooltip.add(Component.literal("Eject Mob Grind Module").withStyle(ChatFormatting.RED).withStyle(ChatFormatting.BOLD));
                tooltip.add(Component.literal("Returns module and socketed canister to inventory").withStyle(ChatFormatting.GRAY));
                graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
                return;
            }
            if (this.menu.hasMobCanister()) {
                int cEjX = panelX + 78;
                int cEjY = panelY + 88;
                if (insideRect(mouseX, mouseY, cEjX, cEjY, 64, 12)) {
                    List<Component> tooltip = new ArrayList<>();
                    tooltip.add(Component.literal("Eject Mob Canister").withStyle(ChatFormatting.RED).withStyle(ChatFormatting.BOLD));
                    tooltip.add(Component.literal("Safely ejects active canister to inventory").withStyle(ChatFormatting.GRAY));
                    graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
                    return;
                }
            }
        }

        // Left Panel: Ranching Panel Eject Tooltip
        if (this.menu.getActiveLeftPanel() == LeftPanel.RANCHING && this.menu.hasModularRanchingCard()) {
            int panelX = getLeftPanelX();
            int panelY = this.topPos;
            int ejX = panelX + 73;
            int ejY = panelY + 22;
            if (insideRect(mouseX, mouseY, ejX, ejY, 74, 14)) {
                List<Component> tooltip = new ArrayList<>();
                tooltip.add(Component.literal("Eject Ranching Card & Capsules").withStyle(ChatFormatting.RED).withStyle(ChatFormatting.BOLD));
                tooltip.add(Component.literal("• Returns Modular Ranching Card and all socketed").withStyle(ChatFormatting.GRAY));
                tooltip.add(Component.literal("  Animal Capsules to your inventory").withStyle(ChatFormatting.GRAY));
                graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
                return;
            }
        }

        // Right Rail: Animal Farm Panel Tooltips
        if (this.menu.getActiveLeftPanel() == LeftPanel.RANCHING) {
            int panelX = getRightPanelX();
            int panelY = this.topPos;

            for (int i = 0; i < TerminalBlockEntity.RANCH_SOCKETS_COUNT; i++) {
                int bayY = panelY + 38 + i * 46;
                if (insideRect(mouseX, mouseY, panelX + 10, bayY, 200, 42)) {
                    ItemStack cap = this.menu.getRanchCapsuleContainer().getItem(i);
                    List<Component> tip = new ArrayList<>();
                    if (!cap.isEmpty() && AnimalCaptureCapsuleItem.hasAnimal(cap)) {
                        RanchAnimalType type = AnimalCaptureCapsuleItem.getAnimalType(cap);
                        String name = AnimalCaptureCapsuleItem.getAnimalDisplayName(cap);
                        tip.add(Component.literal("Bay " + (i + 1) + ": " + name).withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
                        if (type != null) {
                            tip.add(Component.literal("• Type: ").withStyle(ChatFormatting.GRAY).append(Component.literal(type.getDisplayName()).withStyle(ChatFormatting.YELLOW)));
                            if (type == RanchAnimalType.SHEEP) {
                                var dye = AnimalCaptureCapsuleItem.getDyeColor(cap);
                                tip.add(Component.literal("• Wool Color: ").withStyle(ChatFormatting.GRAY).append(Component.literal(dye.getName()).withStyle(ChatFormatting.AQUA)));
                            } else if (type == RanchAnimalType.FROG) {
                                tip.add(Component.literal("• Frog Variant: ").withStyle(ChatFormatting.GRAY).append(Component.literal(AnimalCaptureCapsuleItem.getFrogVariant(cap)).withStyle(ChatFormatting.AQUA)));
                            } else if (type == RanchAnimalType.SQUID && AnimalCaptureCapsuleItem.isGlowSquid(cap)) {
                                tip.add(Component.literal("• Subtype: Glow Squid").withStyle(ChatFormatting.AQUA));
                            } else if (type == RanchAnimalType.BEE) {
                                int hLevel = this.menu.getBeeHoneyLevel(i);
                                int bProgress = this.menu.getBeeTickProgress(i);
                                int bStage = com.cosmicchew.terminalmod.config.ServerConfig.getBeeStageTicks();
                                tip.add(Component.literal("• Hive Level: " + hLevel + "/5").withStyle(ChatFormatting.GOLD));
                                int pct = Math.clamp((bProgress * 100) / Math.max(1, bStage), 0, 100);
                                tip.add(Component.literal("• Stage Progress: " + pct + "% (2m/stage)").withStyle(ChatFormatting.YELLOW));
                            }
                        }
                        tip.add(Component.literal("• Upkeep: Active FE consumer").withStyle(ChatFormatting.GREEN));
                        tip.add(Component.literal("• Shift-click socket to extract capsule safely").withStyle(ChatFormatting.DARK_GRAY));
                    } else {
                        tip.add(Component.literal("Bay " + (i + 1) + ": Empty Socket").withStyle(ChatFormatting.YELLOW).withStyle(ChatFormatting.BOLD));
                        tip.add(Component.literal("• Place a filled Animal Capture Capsule here").withStyle(ChatFormatting.GRAY));
                        tip.add(Component.literal("• Supports Cow, Sheep, Chicken, Bee, Squid, Frog, Sniffer").withStyle(ChatFormatting.DARK_GRAY));
                    }
                    graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                    return;
                }
            }
        }

        // Trading Hall Socket Tooltip
        if (insideTradingHallSocket(mouseX, mouseY)) {
            List<Component> tooltip = new ArrayList<>();
            if (this.menu.hasTradingHallChip()) {
                tooltip.add(Component.literal("Trading Hall Upgrade Chip").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
                tooltip.add(Component.literal("• Click with empty hand to toggle Trading Hall UI").withStyle(ChatFormatting.GREEN));
                tooltip.add(Component.literal("• Shift-click to extract chip").withStyle(ChatFormatting.GRAY));
            } else {
                tooltip.add(Component.literal("Trading Hall Upgrade Socket").withStyle(ChatFormatting.YELLOW).withStyle(ChatFormatting.BOLD));
                tooltip.add(Component.literal("• Insert a Trading Hall Chip to enable villager trading").withStyle(ChatFormatting.GRAY));
            }
            graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
            return;
        }

        // Farm & Forest Socket Tooltip
        if (insideFarmSocket(mouseX, mouseY)) {
            List<Component> tooltip = new ArrayList<>();
            if (this.menu.hasModularHarvestCard()) {
                tooltip.add(Component.literal("Modular Harvest Card Installed").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
                tooltip.add(Component.literal("• Click with empty hand to toggle Agriculture Sockets").withStyle(ChatFormatting.GREEN));
                tooltip.add(Component.literal("• Shift-click to extract card and all installed chips").withStyle(ChatFormatting.GRAY));
                tooltip.add(Component.literal("• Sockets: " + com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity.AGRICULTURE_SLOTS_COUNT + " High-Yield Agriculture Module bays").withStyle(ChatFormatting.YELLOW));
            } else if (this.menu.hasFarmChip()) {
                FarmType ft = this.menu.getActiveFarmType();
                String chipName = (ft != null) ? ft.getDisplayName() + (ft.isTree() ? " Forest Chip" : " Farm Chip") : "Farm & Forest Chip";
                tooltip.add(Component.literal(chipName).withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
                tooltip.add(Component.literal("• Click with empty hand to toggle Farm & Forest UI").withStyle(ChatFormatting.GREEN));
                tooltip.add(Component.literal("• Shift-click to extract chip").withStyle(ChatFormatting.GRAY));
                if (ft != null) {
                    tooltip.add(Component.literal("• Plant: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(ft.getSeedItem().getName(new ItemStack(ft.getSeedItem())).getString()).withStyle(ChatFormatting.YELLOW)));
                    tooltip.add(Component.literal("• Irrigation: ").withStyle(ChatFormatting.GRAY)
                            .append(Component.literal(ft.requiresHydration() ? "Requires Water Bucket" : "None (Dry soil)").withStyle(ft.requiresHydration() ? ChatFormatting.AQUA : ChatFormatting.GREEN)));
                }
            } else {
                tooltip.add(Component.literal("Farm & Forest Socket").withStyle(ChatFormatting.YELLOW).withStyle(ChatFormatting.BOLD));
                tooltip.add(Component.literal("• Insert a Farm Chip or Modular Harvest Card").withStyle(ChatFormatting.GRAY));
            }
            graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
            return;
        }

        // Ranching Socket Tooltip
        if (insideRanchSocket(mouseX, mouseY)) {
            List<Component> tooltip = new ArrayList<>();
            if (this.menu.hasModularRanchingCard()) {
                tooltip.add(Component.literal("Modular Ranching Card Installed").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
                tooltip.add(Component.literal("• Click with empty hand to toggle Animal Ranching").withStyle(ChatFormatting.GREEN));
                tooltip.add(Component.literal("• Shift-click to extract card and all socketed capsules").withStyle(ChatFormatting.GRAY));
                tooltip.add(Component.literal("• Sockets: 4 Automated Husbandry Bays").withStyle(ChatFormatting.YELLOW));
            } else {
                tooltip.add(Component.literal("Modular Ranching Socket").withStyle(ChatFormatting.YELLOW).withStyle(ChatFormatting.BOLD));
                tooltip.add(Component.literal("• Insert a Modular Ranching Card to unlock animal husbandry").withStyle(ChatFormatting.GRAY));
            }
            graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
            return;
        }

        // Mob Grind Socket Tooltip
        if (insideMobGrindSocket(mouseX, mouseY)) {
            List<Component> tooltip = new ArrayList<>();
            if (this.menu.hasMobGrindModule()) {
                tooltip.add(Component.literal("Mob Grind Module Installed").withStyle(ChatFormatting.RED).withStyle(ChatFormatting.BOLD));
                tooltip.add(Component.literal("• Click with empty hand to toggle Mob Grinder").withStyle(ChatFormatting.GREEN));
                tooltip.add(Component.literal("• Shift-click to extract module & canister").withStyle(ChatFormatting.GRAY));
                tooltip.add(Component.literal("• Sockets: 1 Automated Containment Chamber").withStyle(ChatFormatting.AQUA));
            } else {
                tooltip.add(Component.literal("Mob Grind Module Socket").withStyle(ChatFormatting.RED).withStyle(ChatFormatting.BOLD));
                tooltip.add(Component.literal("• Insert a Mob Grind Module to unlock mob grinding").withStyle(ChatFormatting.GRAY));
            }
            graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
            return;
        }

        // Left Panel: Mob Grinder Panel Eject Tooltips
        if (this.menu.getActiveLeftPanel() == LeftPanel.MOB_GRINDER && this.menu.hasMobGrindModule()) {
            int panelX = getLeftPanelX();
            int panelY = this.topPos;
            int ejX = panelX + 73;
            int ejY = panelY + 22;
            if (insideRect(mouseX, mouseY, ejX, ejY, 74, 14)) {
                List<Component> tooltip = new ArrayList<>();
                tooltip.add(Component.literal("Eject Mob Grind Module").withStyle(ChatFormatting.RED).withStyle(ChatFormatting.BOLD));
                tooltip.add(Component.literal("Returns module and socketed canister to inventory").withStyle(ChatFormatting.GRAY));
                graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
                return;
            }
            if (this.menu.hasMobCanister()) {
                int cEjX = panelX + 78;
                int cEjY = panelY + 88;
                if (insideRect(mouseX, mouseY, cEjX, cEjY, 64, 12)) {
                    List<Component> tooltip = new ArrayList<>();
                    tooltip.add(Component.literal("Eject Mob Canister").withStyle(ChatFormatting.RED).withStyle(ChatFormatting.BOLD));
                    tooltip.add(Component.literal("Safely ejects active canister to inventory").withStyle(ChatFormatting.GRAY));
                    graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
                    return;
                }
            }
        }

        // Left Panel: Ranching Panel Eject Tooltip
        if (this.menu.getActiveLeftPanel() == LeftPanel.RANCHING && this.menu.hasModularRanchingCard()) {
            int panelX = getLeftPanelX();
            int panelY = this.topPos;
            int ejX = panelX + 73;
            int ejY = panelY + 22;
            if (insideRect(mouseX, mouseY, ejX, ejY, 74, 14)) {
                List<Component> tooltip = new ArrayList<>();
                tooltip.add(Component.literal("Eject Ranching Card & Capsules").withStyle(ChatFormatting.RED).withStyle(ChatFormatting.BOLD));
                tooltip.add(Component.literal("• Returns Modular Ranching Card and all socketed").withStyle(ChatFormatting.GRAY));
                tooltip.add(Component.literal("  Animal Capsules to your inventory").withStyle(ChatFormatting.GRAY));
                graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
                return;
            }
        }

        // Right Rail: Animal Farm Panel Tooltips
        if (this.menu.getActiveLeftPanel() == LeftPanel.RANCHING) {
            int panelX = getRightPanelX();
            int panelY = this.topPos;

            for (int i = 0; i < TerminalBlockEntity.RANCH_SOCKETS_COUNT; i++) {
                int bayY = panelY + 38 + i * 46;
                if (insideRect(mouseX, mouseY, panelX + 10, bayY, 200, 42)) {
                    ItemStack cap = this.menu.getRanchCapsuleContainer().getItem(i);
                    List<Component> tip = new ArrayList<>();
                    if (!cap.isEmpty() && AnimalCaptureCapsuleItem.hasAnimal(cap)) {
                        RanchAnimalType type = AnimalCaptureCapsuleItem.getAnimalType(cap);
                        String name = AnimalCaptureCapsuleItem.getAnimalDisplayName(cap);
                        tip.add(Component.literal("Bay " + (i + 1) + ": " + name).withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
                        if (type != null) {
                            tip.add(Component.literal("• Type: ").withStyle(ChatFormatting.GRAY).append(Component.literal(type.getDisplayName()).withStyle(ChatFormatting.YELLOW)));
                            if (type == RanchAnimalType.SHEEP) {
                                var dye = AnimalCaptureCapsuleItem.getDyeColor(cap);
                                tip.add(Component.literal("• Wool Color: ").withStyle(ChatFormatting.GRAY).append(Component.literal(dye.getName()).withStyle(ChatFormatting.AQUA)));
                            } else if (type == RanchAnimalType.FROG) {
                                tip.add(Component.literal("• Frog Variant: ").withStyle(ChatFormatting.GRAY).append(Component.literal(AnimalCaptureCapsuleItem.getFrogVariant(cap)).withStyle(ChatFormatting.AQUA)));
                            } else if (type == RanchAnimalType.SQUID && AnimalCaptureCapsuleItem.isGlowSquid(cap)) {
                                tip.add(Component.literal("• Subtype: Glow Squid").withStyle(ChatFormatting.AQUA));
                            }
                        }
                        tip.add(Component.literal("• Upkeep: Active FE consumer").withStyle(ChatFormatting.GREEN));
                        tip.add(Component.literal("• Shift-click socket to extract capsule safely").withStyle(ChatFormatting.DARK_GRAY));
                    } else {
                        tip.add(Component.literal("Bay " + (i + 1) + ": Empty Socket").withStyle(ChatFormatting.YELLOW).withStyle(ChatFormatting.BOLD));
                        tip.add(Component.literal("• Place a filled Animal Capture Capsule here").withStyle(ChatFormatting.GRAY));
                        tip.add(Component.literal("• Supports Cow, Sheep, Chicken, Bee, Squid, Frog, Sniffer").withStyle(ChatFormatting.DARK_GRAY));
                    }
                    graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                    return;
                }
            }
        }

        // Left Panel: Upgrades Panel Tooltips
        if (this.menu.getActiveLeftPanel() == LeftPanel.UPGRADES) {
            int panelX = getLeftPanelX();
            int panelY = this.topPos;
            boolean isBlock = this.menu.isBlock();
            boolean hasMagnet = isBlock ? this.menu.hasUpgrade(UpgradeType.BLOCK_MAGNET) : this.menu.hasUpgrade(UpgradeType.MAGNET);
            if (hasMagnet && insideRect(mouseX, mouseY, panelX + 10, panelY + 102, 200, 18)) {
                List<Component> tooltip = new ArrayList<>();
                String magnetTitle = isBlock
                        ? "Terminal Block Magnet"
                        : (this.menu.isMekSuitTerminal() ? "Suit Magnet Upgrade" : "Handheld Magnet Upgrade");
                tooltip.add(Component.literal(magnetTitle).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                if (isBlock) {
                    int mode = this.menu.getBlockMagnetMode();
                    if (mode == 0) {
                        tooltip.add(Component.literal("• Vacuum to Terminal Storage: [Enabled]").withStyle(ChatFormatting.GREEN));
                    } else {
                        tooltip.add(Component.literal("• Vacuum to Terminal Storage: [Disabled]").withStyle(ChatFormatting.RED));
                    }
                } else {
                    int mode = this.menu.getMagnetMode();
                    String storageTarget = this.menu.isMekSuitTerminal() ? "Mek Suit Storage" : "Handheld Storage";
                    if (mode == 0) {
                        tooltip.add(Component.literal("• Vacuum to " + storageTarget + ": [Enabled]").withStyle(ChatFormatting.GREEN));
                    } else if (mode == 1) {
                        tooltip.add(Component.literal("• Vacuum to Player Inventory: [Enabled]").withStyle(ChatFormatting.AQUA));
                    } else {
                        tooltip.add(Component.literal("• Vacuum: [Disabled]").withStyle(ChatFormatting.RED));
                    }
                }
                tooltip.add(Component.literal("• Click to toggle mode").withStyle(ChatFormatting.YELLOW));
                graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
                return;
            }
        }

        // Trading Hall Panel Tooltips
        if (this.menu.getActiveLeftPanel() == LeftPanel.TRADING_HALL) {
            int panelX = getLeftPanelX();
            int panelY = this.topPos;
            int activeStall = this.menu.getActiveTradingStallIndex();

            if (activeStall == -1) {
                // Dashboard stall cards tooltips (14 stalls, 4 visible rows)
                int baseRow = this.tradingHallDashboardScrollRow;
                for (int r = 0; r < 4; r++) {
                    int curRow = baseRow + r;
                    for (int c = 0; c < 2; c++) {
                        int stallIdx = curRow * 2 + c;
                        if (stallIdx >= 14) continue;
                        int cardX = panelX + 10 + c * 98;
                        int cardY = panelY + 38 + r * 46;
                        if (insideRect(mouseX, mouseY, cardX, cardY, 94, 42)) {
                            ItemStack capStack = this.menu.getVillagerPodContainer().getItem(stallIdx * 2);
                            DefaultStallInfo def = (stallIdx < DEFAULT_STALL_INFOS.length) ? DEFAULT_STALL_INFOS[stallIdx] : null;
                            List<Component> tip = new ArrayList<>();
                            if (def != null && def.isPiglin()) {
                                tip.add(Component.literal("Trading Stall #14 - Piglin Barter").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
                                if (!capStack.isEmpty()) {
                                    tip.add(Component.literal("• Piglin Barterer Active").withStyle(ChatFormatting.GREEN));
                                    tip.add(Component.literal("• Click to open Barter Interface").withStyle(ChatFormatting.YELLOW));
                                } else {
                                    tip.add(Component.literal("• Empty Barter Stall").withStyle(ChatFormatting.GRAY));
                                    tip.add(Component.literal("• Click to insert Piglin capsule").withStyle(ChatFormatting.YELLOW));
                                }
                            } else {
                                String name = def != null ? def.professionName() : ("Stall #" + (stallIdx + 1));
                                tip.add(Component.literal("Trading Stall #" + (stallIdx + 1) + " - " + name).withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
                                if (!capStack.isEmpty()) {
                                    String prof = VillagerCapsuleItem.getProfession(capStack);
                                    int lvl = VillagerCapsuleItem.getLevel(capStack);
                                    if (prof.isEmpty() || prof.equalsIgnoreCase("none")) prof = name;
                                    tip.add(Component.literal("• " + capitalize(prof) + " (Level " + (lvl > 0 ? lvl : 1) + ")").withStyle(ChatFormatting.GREEN));
                                    tip.add(Component.literal("• Click to open stall & trade").withStyle(ChatFormatting.YELLOW));
                                } else {
                                    tip.add(Component.literal("• Empty Stall (Designated: " + name + ")").withStyle(ChatFormatting.GRAY));
                                    tip.add(Component.literal("• Click to insert villager capsule").withStyle(ChatFormatting.YELLOW));
                                }
                            }
                            graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                            return;
                        }
                    }
                }
            } else if (activeStall == 13) {
                // Piglin Barter Stall (#14) Tooltips
                // Back button tooltip
                if (insideRect(mouseX, mouseY, panelX + 8, panelY + 6, 64, 14)) {
                    graphics.setComponentTooltipForNextFrame(this.font, List.of(Component.literal("Return to Trading Hall Dashboard").withStyle(ChatFormatting.AQUA)), mouseX, mouseY);
                    return;
                }
                // Eject button tooltip
                if (insideRect(mouseX, mouseY, panelX + 82, panelY + 44, 56, 14)) {
                    if (!this.menu.getVillagerPodContainer().getItem(13 * 2).isEmpty()) {
                        graphics.setComponentTooltipForNextFrame(this.font, List.of(Component.literal("Eject Piglin back into capsule").withStyle(ChatFormatting.RED)), mouseX, mouseY);
                        return;
                    }
                }
                // Capsule socket tooltip
                if (insideRect(mouseX, mouseY, panelX + 44, panelY + 28, 18, 18)) {
                    graphics.setComponentTooltipForNextFrame(this.font, List.of(Component.literal("Piglin Capsule Socket").withStyle(ChatFormatting.GOLD), Component.literal("• Place a capsule containing a Piglin here").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
                    return;
                }
                // Station socket tooltip
                if (insideRect(mouseX, mouseY, panelX + 158, panelY + 28, 18, 18)) {
                    graphics.setComponentTooltipForNextFrame(this.font, List.of(Component.literal("Station Socket (Gold Block)").withStyle(ChatFormatting.YELLOW), Component.literal("• Place a Gold Block, Raw Gold Block, or Gilded Blackstone here to link").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
                    return;
                }
                // Barter 1x button tooltip
                if (insideRect(mouseX, mouseY, panelX + 10, panelY + 126, 200, 22)) {
                    List<Component> tip = new ArrayList<>();
                    tip.add(Component.literal("Barter 1x").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
                    tip.add(Component.literal("• Trades 1 Gold Ingot with the Piglin").withStyle(ChatFormatting.YELLOW));
                    tip.add(Component.literal("• Consumes gold from storage or player inventory").withStyle(ChatFormatting.GRAY));
                    tip.add(Component.literal("• Barter drops are deposited into storage drives").withStyle(ChatFormatting.GREEN));
                    graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                    return;
                }
                // Barter 10x button tooltip
                if (insideRect(mouseX, mouseY, panelX + 10, panelY + 154, 200, 22)) {
                    List<Component> tip = new ArrayList<>();
                    tip.add(Component.literal("Barter 10x").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
                    tip.add(Component.literal("• Trades up to 10 Gold Ingots in a batch").withStyle(ChatFormatting.YELLOW));
                    tip.add(Component.literal("• Consumes gold from storage or player inventory").withStyle(ChatFormatting.GRAY));
                    tip.add(Component.literal("• Barter drops are deposited into storage drives").withStyle(ChatFormatting.GREEN));
                    graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                    return;
                }
            } else {
                // Back button tooltip
                if (insideRect(mouseX, mouseY, panelX + 8, panelY + 6, 64, 14)) {
                    graphics.setComponentTooltipForNextFrame(this.font, List.of(Component.literal("Return to Trading Hall Dashboard").withStyle(ChatFormatting.AQUA)), mouseX, mouseY);
                    return;
                }

                // Eject button tooltip
                if (insideRect(mouseX, mouseY, panelX + 82, panelY + 44, 56, 14)) {
                    if (!this.menu.getVillagerPodContainer().getItem(activeStall * 2).isEmpty()) {
                        graphics.setComponentTooltipForNextFrame(this.font, List.of(Component.literal("Eject villager back into capsule").withStyle(ChatFormatting.RED)), mouseX, mouseY);
                        return;
                    }
                }

                var offers = this.menu.getSyncedTradeOffers();
                int totalOffers = offers.size();
                int start = this.tradingHallScrollRow;
                int count = Math.min(4, totalOffers - start);
                for (int i = 0; i < count; i++) {
                    int offerIndex = start + i;
                    int cardY = panelY + 94 + i * 31;
                    var offer = offers.get(offerIndex);

                    // Cost A tooltip
                    if (insideRect(mouseX, mouseY, panelX + 14, cardY + 6, 18, 18) && !offer.costA().isEmpty()) {
                        graphics.setComponentTooltipForNextFrame(this.font, List.of(offer.costA().getHoverName()), mouseX, mouseY);
                        return;
                    }
                    // Cost B tooltip
                    if (insideRect(mouseX, mouseY, panelX + 34, cardY + 6, 18, 18) && !offer.costB().isEmpty()) {
                        graphics.setComponentTooltipForNextFrame(this.font, List.of(offer.costB().getHoverName()), mouseX, mouseY);
                        return;
                    }
                    // Result tooltip
                    int resX = offer.costB().isEmpty() ? panelX + 52 : panelX + 68;
                    if (insideRect(mouseX, mouseY, resX, cardY + 6, 18, 18) && !offer.result().isEmpty()) {
                        graphics.setComponentTooltipForNextFrame(this.font, List.of(offer.result().getHoverName()), mouseX, mouseY);
                        return;
                    }
                    // Trade button tooltip
                    if (insideRect(mouseX, mouseY, panelX + 148, cardY + 5, 52, 20)) {
                        List<Component> tip = new ArrayList<>();
                        if (offer.outOfStock()) {
                            tip.add(Component.literal("Out of Stock").withStyle(ChatFormatting.RED).withStyle(ChatFormatting.BOLD));
                            tip.add(Component.literal("• Villager needs to work at workstation to restock").withStyle(ChatFormatting.GRAY));
                        } else if (!this.menu.canAffordTrade(offer)) {
                            tip.add(Component.literal("Insufficient Ingredients").withStyle(ChatFormatting.RED));
                            tip.add(Component.literal("• Missing payment items in storage drives or inventory").withStyle(ChatFormatting.GRAY));
                        } else {
                            tip.add(Component.literal("Trade with Villager").withStyle(ChatFormatting.GREEN).withStyle(ChatFormatting.BOLD));
                            tip.add(Component.literal("• Draws cost items automatically from storage or inventory").withStyle(ChatFormatting.YELLOW));
                            tip.add(Component.literal("• Result deposited into terminal storage").withStyle(ChatFormatting.AQUA));
                        }
                        graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                        return;
                    }
                }
            }
        }

        // Modular Agriculture Panel Tooltips
        if (this.menu.getActiveLeftPanel() == LeftPanel.FARM && this.menu.hasModularHarvestCard()) {
            int panelX = getLeftPanelX();
            int panelY = this.topPos;
            int ejX = panelX + 73;
            int ejY = panelY + 22;
            if (insideRect(mouseX, mouseY, ejX, ejY, 74, 14)) {
                List<Component> tooltip = new ArrayList<>();
                tooltip.add(Component.literal("Eject Harvest Card & Chips").withStyle(ChatFormatting.RED).withStyle(ChatFormatting.BOLD));
                tooltip.add(Component.literal("• Returns Modular Harvest Card and all installed").withStyle(ChatFormatting.GRAY));
                tooltip.add(Component.literal("  Farm Chips to your inventory").withStyle(ChatFormatting.GRAY));
                graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
                return;
            }
        }

        // Autocrafting Target & Ingredients Tooltips
        if (this.menu.getActiveModule() == ModuleType.AUTOCRAFTING) {
            int panelX = getRightPanelX();
            int panelY = this.topPos;
            ItemStack target = this.menu.getSelectedAutocraftTarget();
            if (target.isEmpty()) target = this.selectedAutocraftTarget;
            if (!target.isEmpty() && insideRect(mouseX, mouseY, panelX + 100, panelY + 26, 20, 20)) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(target.getHoverName()), mouseX, mouseY);
                return;
            }
            if (!target.isEmpty()) {
                var check = this.menu.checkAutocraftMaterials(target, autocraftCount);
                List<Map.Entry<Item, Integer>> neededList = new ArrayList<>(check.needed().entrySet());
                for (int r = 0; r < 4; r++) {
                    int itemIdx = this.autocraftScrollRow + r;
                    if (itemIdx < neededList.size()) {
                        int reqY = panelY + 110 + r * 17;
                        if (mouseX >= panelX + 16 && mouseX <= panelX + 32 && mouseY >= reqY && mouseY <= reqY + 16) {
                            ItemStack itm = new ItemStack(neededList.get(itemIdx).getKey());
                            graphics.setComponentTooltipForNextFrame(this.font, List.of(itm.getHoverName()), mouseX, mouseY);
                            return;
                        }
                    }
                }
            }
        }

        // Left Panel: Modular Farm & Forest Tooltips
        if (this.menu.getActiveLeftPanel() == LeftPanel.FARM && !this.menu.hasModularHarvestCard()) {
            int panelX = getLeftPanelX();
            int panelY = this.topPos;

            // Bone meal slot tooltip
            if (insideRect(mouseX, mouseY, panelX + 165, panelY + 21, 18, 18)) {
                List<Component> tip = new ArrayList<>();
                tip.add(Component.literal("Bone Meal Acceleration Slot").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
                tip.add(Component.literal("• Accepts minecraft:bone_meal (up to 64)").withStyle(ChatFormatting.GRAY));
                tip.add(Component.literal("• Consumed automatically to boost growth rates").withStyle(ChatFormatting.GREEN));
                graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                return;
            }

            // Grid slots tooltips (idx 0..80)
            if (insideRect(mouseX, mouseY, panelX + 27, panelY + 44, 166, 166)) {
                int c = ((int) mouseX - (panelX + 29)) / 18;
                int r = ((int) mouseY - (panelY + 46)) / 18;
                if (c >= 0 && c < 9 && r >= 0 && r < 9) {
                    int idx = c + r * 9;
                    if (idx == TerminalBlockEntity.WATER_SLOT_INDEX) {
                        List<Component> tip = new ArrayList<>();
                        tip.add(Component.literal("Irrigation Reservoir").withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD));
                        boolean hydrated = this.menu.isFarmHydrated();
                        if (hydrated) {
                            tip.add(Component.literal("• Status: [Hydrated]").withStyle(ChatFormatting.GREEN));
                            tip.add(Component.literal("• Hydrates all 80 virtual farmland plots in 9x9 grid").withStyle(ChatFormatting.GRAY));
                        } else {
                            tip.add(Component.literal("• Status: [Dry]").withStyle(ChatFormatting.RED));
                            tip.add(Component.literal("• Place a Water Bucket here to irrigate farmland crops").withStyle(ChatFormatting.YELLOW));
                        }
                        graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                        return;
                    } else {
                        ItemStack plotStack = this.menu.getFarmGridContainer().getItem(idx);
                        FarmType ft = this.menu.getActiveFarmType();
                        int stage = this.menu.getFarmGrowthStage(idx);
                        int maxAge = (ft != null) ? ft.getMaxAge() : 7;
                        if (!plotStack.isEmpty()) {
                            List<Component> tip = new ArrayList<>();
                            String plotName = plotStack.getHoverName().getString();
                            tip.add(Component.literal(plotName).withStyle(ChatFormatting.GREEN).withStyle(ChatFormatting.BOLD));
                            if (stage >= maxAge) {
                                tip.add(Component.literal("• Mature — Harvesting to Storage Drives").withStyle(ChatFormatting.GOLD));
                            } else {
                                int pct = (maxAge > 0) ? (stage * 100 / maxAge) : 0;
                                tip.add(Component.literal("• Growth Stage: " + stage + "/" + maxAge + " (" + pct + "%)").withStyle(ChatFormatting.YELLOW));
                            }
                            tip.add(Component.literal("• Permanent Light Level: 15").withStyle(ChatFormatting.AQUA));
                            graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                            return;
                        } else if (ft != null) {
                            List<Component> tip = new ArrayList<>();
                            tip.add(Component.literal("Empty Plot #" + (idx + 1)).withStyle(ChatFormatting.GRAY).withStyle(ChatFormatting.BOLD));
                            tip.add(Component.literal("• Plant: " + ft.getDisplayName() + (ft.isTree() ? " Sapling" : " Seed")).withStyle(ChatFormatting.DARK_GRAY));
                            graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                            return;
                        }
                    }
                }
            }
        }

        // Sort Button Tooltip
        if (insideSortButton(mouseX, mouseY)) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(Component.literal(currentSort.getTooltip())), mouseX, mouseY);
            return;
        }

        // Clear Grid Button Tooltip
        if (insideClearGridButton(mouseX, mouseY)) {
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(Component.literal("Clear Crafting Grid").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
            tooltip.add(Component.literal("• Click to return all items to storage drives").withStyle(ChatFormatting.YELLOW));
            graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
            return;
        }

        // View Filter Button Tooltip
        if (insideFilterButton(mouseX, mouseY)) {
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(Component.literal("View Filter: " + currentFilter.getTooltip()).withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD));
            tooltip.add(Component.literal("• Click to cycle: All, Items Only, Fluids Only").withStyle(ChatFormatting.YELLOW));
            graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
            return;
        }

        // Help Button Tooltip
        if (insideHelpButton(mouseX, mouseY)) {
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(Component.literal("Storage Terminal Guide").withStyle(ChatFormatting.LIGHT_PURPLE).withStyle(ChatFormatting.BOLD));
            tooltip.add(Component.literal("• Left-Click: Take full stack").withStyle(ChatFormatting.GREEN));
            tooltip.add(Component.literal("• Right-Click: Take half stack").withStyle(ChatFormatting.BLUE));
            tooltip.add(Component.literal("• Shift-Click: Transfer to player inventory").withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.literal("• Cursor Item: Click anywhere in grid to deposit").withStyle(ChatFormatting.YELLOW));
            tooltip.add(Component.literal("• Fluid Bucket: Right-click in grid to empty").withStyle(ChatFormatting.GOLD));
            tooltip.add(Component.literal("• Multiplier [64x]: Controls batch craft count").withStyle(ChatFormatting.WHITE));
            graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
            return;
        }

        // Craft Multiplier Rolling Button Tooltip
        if (insideCraftMultiplierButton(mouseX, mouseY)) {
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(Component.literal("Craft Multiplier: " + this.menu.getCraftMultiplier() + "x").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
            tooltip.add(Component.literal("\u2022 Click to cycle: 1x, 16x, 32x, 64x, 96x").withStyle(ChatFormatting.YELLOW));
            tooltip.add(Component.literal("\u2022 Shift-Click Output: Crafts directly to storage").withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.literal("\u2022 Left-Click Output: Takes up to full stack (per MC limits)").withStyle(ChatFormatting.GREEN));
            tooltip.add(Component.literal("\u2022 Right-Click Output: Takes half stack").withStyle(ChatFormatting.BLUE));
            graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
            return;
        }

        // Magnet Button Tooltip (Mini status button)
        boolean hasMiniMag = this.menu.isBlock() ? this.menu.hasUpgrade(UpgradeType.BLOCK_MAGNET) : this.menu.hasUpgrade(UpgradeType.MAGNET);
        if (hasMiniMag && insideMagnetButton(mouseX, mouseY)) {
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(Component.literal(this.menu.isBlock() ? "Terminal Block Magnet" : "Handheld Magnet Upgrade").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
            if (this.menu.isBlock()) {
                int mode = this.menu.getBlockMagnetMode();
                if (mode == 0) {
                    tooltip.add(Component.literal("\u2022 Vaccum to Terminal Storage: [Enabled]").withStyle(ChatFormatting.GREEN));
                } else {
                    tooltip.add(Component.literal("\u2022 Vaccum to Terminal Storage: [Disabled]").withStyle(ChatFormatting.RED));
                }
            } else {
                int mode = this.menu.getHandheldMagnetMode();
                if (mode == 0) {
                    tooltip.add(Component.literal("\u2022 Vaccum to Terminal Storage: [Enabled]").withStyle(ChatFormatting.GREEN));
                } else if (mode == 1) {
                    tooltip.add(Component.literal("\u2022 Vaccum to Player Inventory: [Enabled]").withStyle(ChatFormatting.AQUA));
                } else {
                    tooltip.add(Component.literal("\u2022 Vaccum: [Disabled]").withStyle(ChatFormatting.RED));
                }
            }
            tooltip.add(Component.literal("\u2022 Click to toggle mode").withStyle(ChatFormatting.YELLOW));
            graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
            return;
        }

        // Manual / Guidebook Help Button Tooltip
        if (insideManualHelpButton(mouseX, mouseY)) {
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(Component.literal("Open AIO Terminal Manual").withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD));
            tooltip.add(Component.literal("\u2022 Click to view guides for storage, power, fluid tanks, and modules").withStyle(ChatFormatting.GRAY));
            graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
            return;
        }

        // Workstations Radio Button Tooltip
        if (insideWorkstationsRadioButton(mouseX, mouseY)) {
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(Component.literal("Workstation Modules").withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD));
            tooltip.add(Component.literal("\u2022 Click to expand/collapse integrated workstation modules").withStyle(ChatFormatting.YELLOW));
            graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
            return;
        }

        // Terminal Height Button Tooltip
        if (insideHeightButton(mouseX, mouseY)) {
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(Component.literal("Terminal Height: " + this.menu.getTerminalHeight().getLabel()).withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD));
            tooltip.add(Component.literal("\u2022 Click to cycle: Small (4 rows), Medium (6 rows), Large (8 rows)").withStyle(ChatFormatting.YELLOW));
            graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
            return;
        }

        // Linked Constructor Robots & Squad Command Buttons
        if (insideSquadButton(mouseX, mouseY)) {
            List<Component> tip = new ArrayList<>();
            tip.add(Component.translatable("gui.aioterminalmod.terminal.squad_command").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
            tip.add(Component.literal("• Manage Mek Follower formations, squad orders & live roster").withStyle(ChatFormatting.GRAY));
            if (DeployedUnitClientStore.isSynced()) {
                tip.add(Component.translatable("gui.aioterminalmod.command_tablet.caps",
                                DeployedUnitClientStore.getMekDeployed(), DeployedUnitClientStore.getMekMax(),
                                DeployedUnitClientStore.getDroneDeployed(), DeployedUnitClientStore.getDroneMax(),
                                DeployedUnitClientStore.getRobotDeployed(), DeployedUnitClientStore.getRobotMax())
                        .withStyle(ChatFormatting.YELLOW));
            }
            graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
            return;
        }
        if (this.menu.getActiveLeftPanel() == LeftPanel.SQUAD && squadDrawerMode == 0) {
            int panelX = getLeftPanelX();
            int panelY = this.topPos;
            int fIdx = latestSquadSync != null ? latestSquadSync.formationIndex() : 0;

            String[] formKeys = {"free", "wedge", "ring", "line"};
            for (int i = 0; i < 4; i++) {
                int bx = panelX + 8 + i * 52;
                if (insideRect(mouseX, mouseY, bx, panelY + 18, 48, 13)) {
                    List<Component> tip = new ArrayList<>();
                    tip.add(Component.translatable("gui.aioterminalmod.squad.tip.form." + formKeys[i] + ".title")
                            .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
                    tip.add(Component.translatable("gui.aioterminalmod.squad.tip.form." + formKeys[i] + ".desc")
                            .withStyle(ChatFormatting.GRAY));
                    if (i == fIdx) {
                        tip.add(Component.translatable("gui.aioterminalmod.squad.tip.active")
                                .withStyle(ChatFormatting.GREEN));
                    }
                    graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                    return;
                }
            }

            String[] orderKeys = {"flw", "hld", "grd", "chg", "rly"};
            for (int i = 0; i < 5; i++) {
                int bx = panelX + 8 + i * 41;
                if (insideRect(mouseX, mouseY, bx, panelY + 34, 39, 13)) {
                    List<Component> tip = new ArrayList<>();
                    tip.add(Component.translatable("gui.aioterminalmod.squad.tip.order." + orderKeys[i] + ".title")
                            .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                    tip.add(Component.translatable("gui.aioterminalmod.squad.tip.order." + orderKeys[i] + ".desc")
                            .withStyle(ChatFormatting.GRAY));
                    if (i != 1) {
                        tip.add(Component.translatable("gui.aioterminalmod.squad.tip.requires_chip")
                                .withStyle(ChatFormatting.YELLOW));
                    }
                    graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                    return;
                }
            }

            List<com.cosmicchew.terminalmod.network.TerminalSquadSyncPayload.FollowerEntry> followers =
                    latestSquadSync != null ? latestSquadSync.followers() : List.of();
            for (int row = 0; row < 3; row++) {
                int idx = squadScrollOffset + row;
                if (idx >= followers.size()) break;
                var f = followers.get(idx);
                int cy = panelY + 52 + row * 38;
                if (insideRect(mouseX, mouseY, panelX + 126, cy + 20, 26, 12)) {
                    boolean isHold = (f.commandMode() == com.cosmicchew.terminalmod.item.MekFollowerCommandMode.HOLD.getIndex());
                    graphics.setComponentTooltipForNextFrame(this.font, List.of(
                            Component.translatable("gui.aioterminalmod.squad.tip.unit.hol.title")
                                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                            Component.translatable(isHold
                                            ? "gui.aioterminalmod.squad.tip.unit.hol.to_follow"
                                            : "gui.aioterminalmod.squad.tip.unit.hol.to_hold")
                                    .withStyle(ChatFormatting.GRAY),
                            Component.translatable("gui.aioterminalmod.squad.tip.requires_chip")
                                    .withStyle(ChatFormatting.YELLOW)
                    ), mouseX, mouseY);
                    return;
                }
                if (insideRect(mouseX, mouseY, panelX + 154, cy + 20, 26, 12)) {
                    graphics.setComponentTooltipForNextFrame(this.font, List.of(
                            Component.translatable("gui.aioterminalmod.squad.tip.unit.gui.title")
                                    .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                            Component.translatable("gui.aioterminalmod.squad.tip.unit.gui.desc")
                                    .withStyle(ChatFormatting.GRAY)
                    ), mouseX, mouseY);
                    return;
                }
                if (insideRect(mouseX, mouseY, panelX + 182, cy + 20, 26, 12)) {
                    graphics.setComponentTooltipForNextFrame(this.font, List.of(
                            Component.translatable("gui.aioterminalmod.squad.tip.unit.pkg.title")
                                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD),
                            Component.translatable("gui.aioterminalmod.squad.tip.unit.pkg.desc")
                                    .withStyle(ChatFormatting.GRAY)
                    ), mouseX, mouseY);
                    return;
                }
            }
        }

        if (!this.menu.isMekSuitTerminal() && insideRobotsButton(mouseX, mouseY)) {
            graphics.setComponentTooltipForNextFrame(this.font, List.of(
                    Component.translatable("gui.aioterminalmod.terminal.linked_robots").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.literal("• Inspect bound bots, Cargo Inventory & send remote return commands").withStyle(ChatFormatting.GRAY)
            ), mouseX, mouseY);
            return;
        }
        if (this.menu.getActiveLeftPanel() == LeftPanel.ROBOTS && !this.menu.isMekSuitTerminal()
                && latestRobotsSync != null && latestRobotsSync.containerId() == this.menu.containerId && !latestRobotsSync.robots().isEmpty()) {
            int panelX = getLeftPanelX();
            int panelY = this.topPos;
            int gridX = panelX + 29;
            int gridY = panelY + 99;
            int idx = Mth.clamp(this.selectedRobotIndex, 0, latestRobotsSync.robots().size() - 1);
            var sel = latestRobotsSync.robots().get(idx);
            for (int row = 0; row < 2; row++) {
                for (int col = 0; col < 9; col++) {
                    int slotIdx = row * 9 + col;
                    int sx = gridX + col * 18;
                    int sy = gridY + row * 18;
                    if (insideRect(mouseX, mouseY, sx - 1, sy - 1, 18, 18) && slotIdx < sel.cargo().size()) {
                        ItemStack st = sel.cargo().get(slotIdx);
                        if (!st.isEmpty()) {
                            graphics.setTooltipForNextFrame(this.font, st, mouseX, mouseY);
                            return;
                        }
                    }
                }
            }
        }

        // Terminal Security Button Tooltip
        if (insideSecurityButton(mouseX, mouseY)) {
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(Component.literal("Terminal Security & Access").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
            tooltip.add(Component.literal("• Mode: ").withStyle(ChatFormatting.GRAY).append(this.menu.getClientSecurityMode().getFormattedComponent()));
            tooltip.add(Component.literal("• Your Access: ").withStyle(ChatFormatting.GRAY).append(this.menu.getEffectiveAccessRole().getFormattedComponent()));
            if (!this.menu.getClientOwnerName().isEmpty()) {
                tooltip.add(Component.literal("• Owner: ").withStyle(ChatFormatting.GRAY).append(Component.literal(this.menu.getClientOwnerName()).withStyle(ChatFormatting.YELLOW)));
            }
            tooltip.add(Component.literal("\u2022 Click to open Security Settings").withStyle(ChatFormatting.YELLOW));
            graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
            return;
        }

        // Workstation / Farm Modules Panel Dashboard Cards Tooltips
        if (this.menu.isWorkstationPanelOpen() && this.menu.getActiveModule() == ModuleType.NONE) {
            int panelX = getRightPanelX();
            int panelY = this.topPos;

            // Header tabs tooltips
            if (insideRect(mouseX, mouseY, panelX + 10, panelY + 6, 98, 16)) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("Workstation Modules").withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD),
                        Component.literal("\u2022 Integrated crafting, processing, and enchanting stations").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
                return;
            }
            if (insideRect(mouseX, mouseY, panelX + 112, panelY + 6, 98, 16)) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(
                        Component.literal("Farm & Forest Modules").withStyle(ChatFormatting.GREEN).withStyle(ChatFormatting.BOLD),
                        Component.literal("\u2022 20 Automated crop and tree growth stations").withStyle(ChatFormatting.GRAY)
                ), mouseX, mouseY);
                return;
            }

            if (this.rightDashboardTab == RightDashboardTab.WORKSTATIONS) {
                ModuleType[] modules = {
                        ModuleType.SMELTER, ModuleType.BREWING,
                        ModuleType.ANVIL, ModuleType.STONECUTTER,
                        ModuleType.ENCHANTING, ModuleType.AUTOCRAFTING,
                        ModuleType.CARTOGRAPHY, ModuleType.GRINDSTONE,
                        ModuleType.SMITHING
                };
                for (int i = 0; i < modules.length; i++) {
                    int col = i % 2;
                    int row = i / 2;
                    int cardX = panelX + 10 + col * 102;
                    int cardY = panelY + 40 + row * 40;
                    if (insideRect(mouseX, mouseY, cardX, cardY, 98, 37)) {
                        ModuleType mod = modules[i];
                        boolean unlocked = this.menu.hasUpgrade(mod.getRequiredUpgrade());
                        List<Component> tooltip = new ArrayList<>();
                        tooltip.add(Component.literal(mod.getTitle()).withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
                        if (unlocked) {
                            tooltip.add(Component.literal("\u2022 Station Ready - Click to open").withStyle(ChatFormatting.GREEN));
                        } else {
                            tooltip.add(Component.literal("\u2022 Locked: Insert " + mod.getRequiredUpgrade().getDisplayName() + " in Upgrades").withStyle(ChatFormatting.RED));
                        }
                        graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
                        return;
                    }
                }
            } else if (this.rightDashboardTab == RightDashboardTab.FARM_MODULES) {
                int startRow = this.farmModulesScrollRow;
                int cardW = 95;
                int cardH = 38;
                FarmType[] allStations = FarmType.values();
                for (int r = 0; r < 4; r++) {
                    int rowIdx = startRow + r;
                    for (int c = 0; c < 2; c++) {
                        int stationIdx = rowIdx * 2 + c;
                        if (stationIdx >= allStations.length) break;

                        int cardX = panelX + 10 + c * 98;
                        int cardY = panelY + 40 + r * 42;
                        if (insideRect(mouseX, mouseY, cardX, cardY, cardW, cardH)) {
                            FarmType ft = allStations[stationIdx];
                            boolean isActive = this.menu.hasActiveFarmType(ft);
                            boolean inInv = hasFarmChipInInventory(ft);

                            List<Component> tip = new ArrayList<>();
                            tip.add(Component.literal(ft.getDisplayName()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                            tip.add(Component.literal("• Substrate: ").withStyle(ChatFormatting.GRAY)
                                    .append(Component.literal(ft.getSubstrate().getDisplayName()).withStyle(ChatFormatting.YELLOW)));
                            tip.add(Component.literal("• Plant with: ").withStyle(ChatFormatting.GRAY)
                                    .append(new ItemStack(ft.getSeedItem()).getHoverName().copy().withStyle(ChatFormatting.GREEN)));
                            tip.add(Component.literal("• Primary Drop: ").withStyle(ChatFormatting.GRAY)
                                    .append(new ItemStack(ft.getPrimaryDrop()).getHoverName().copy().withStyle(ChatFormatting.AQUA)));
                            tip.add(Component.literal("• Center Water: ").withStyle(ChatFormatting.GRAY)
                                    .append(Component.literal(ft.requiresHydration() ? "Required (9x9 Farmland)" : "Not Required (Self-Sustaining)")
                                            .withStyle(ft.requiresHydration() ? ChatFormatting.AQUA : ChatFormatting.GRAY)));
                            tip.add(Component.literal("• Light Level: ").withStyle(ChatFormatting.GRAY)
                                    .append(Component.literal("Simulated 15").withStyle(ChatFormatting.GOLD)));

                            if (isActive) {
                                tip.add(Component.literal("• Status: [ACTIVE IN TERMINAL]").withStyle(ChatFormatting.GREEN));
                                tip.add(Component.literal("\u25B6 Click to open 9x9 Farm Plot").withStyle(ChatFormatting.YELLOW));
                            } else if (inInv) {
                                tip.add(Component.literal("• Status: [READY IN INVENTORY]").withStyle(ChatFormatting.AQUA));
                                tip.add(Component.literal("\u25B6 Click to install & open 9x9 Farm Plot").withStyle(ChatFormatting.YELLOW));
                            } else {
                                tip.add(Component.literal("• Status: [STANDBY - Craft at Crafting Table]").withStyle(ChatFormatting.DARK_GRAY));
                            }
                            graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                            return;
                        }
                    }
                }
            }
        }

        // Right Panel: Farm & Forest Station View Tooltips
        if (this.menu.isWorkstationPanelOpen() && this.menu.getActiveRightFarmType() != null) {
            int panelX = getRightPanelX();
            int panelY = this.topPos;

            // [ ◀ Farm Modules ] Back Button Tooltip
            if (insideRect(mouseX, mouseY, panelX + 8, panelY + 22, 84, 13)) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(Component.literal("Return to Farm Modules Dashboard").withStyle(ChatFormatting.AQUA)), mouseX, mouseY);
                return;
            }

            // Bone meal slot tooltip
            if (insideRect(mouseX, mouseY, panelX + 165, panelY + 21, 18, 18)) {
                List<Component> tip = new ArrayList<>();
                tip.add(Component.literal("Bone Meal Acceleration Slot").withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD));
                tip.add(Component.literal("• Accepts minecraft:bone_meal (up to 64)").withStyle(ChatFormatting.GRAY));
                tip.add(Component.literal("• Consumed automatically to boost growth rates").withStyle(ChatFormatting.GREEN));
                graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                return;
            }

            // Grid slots tooltips (idx 0..80)
            if (insideRect(mouseX, mouseY, panelX + 27, panelY + 44, 166, 166)) {
                int c = ((int) mouseX - (panelX + 29)) / 18;
                int r = ((int) mouseY - (panelY + 46)) / 18;
                if (c >= 0 && c < 9 && r >= 0 && r < 9) {
                    int idx = c + r * 9;
                    if (idx == TerminalBlockEntity.WATER_SLOT_INDEX) {
                        List<Component> tip = new ArrayList<>();
                        tip.add(Component.literal("Irrigation Reservoir").withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD));
                        boolean hydrated = this.menu.isFarmHydrated();
                        if (hydrated) {
                            tip.add(Component.literal("• Status: [Hydrated]").withStyle(ChatFormatting.GREEN));
                            tip.add(Component.literal("• Hydrates all 80 virtual farmland plots in 9x9 grid").withStyle(ChatFormatting.GRAY));
                        } else {
                            tip.add(Component.literal("• Status: [Dry]").withStyle(ChatFormatting.RED));
                            tip.add(Component.literal("• Place a Water Bucket here to irrigate farmland crops").withStyle(ChatFormatting.YELLOW));
                        }
                        graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                        return;
                    } else {
                        ItemStack plotStack = this.menu.getFarmGridContainer().getItem(idx);
                        FarmType ft = this.menu.getActiveRightFarmType();
                        int stage = this.menu.getFarmGrowthStage(idx);
                        int maxAge = (ft != null) ? ft.getMaxAge() : 7;
                        if (!plotStack.isEmpty()) {
                            List<Component> tip = new ArrayList<>();
                            String plotName = plotStack.getHoverName().getString();
                            tip.add(Component.literal(plotName).withStyle(ChatFormatting.GREEN).withStyle(ChatFormatting.BOLD));
                            if (stage >= maxAge) {
                                tip.add(Component.literal("• Mature — Harvesting to Storage Drives").withStyle(ChatFormatting.GOLD));
                            } else {
                                int pct = (maxAge > 0) ? (stage * 100 / maxAge) : 0;
                                tip.add(Component.literal("• Growth Stage: " + stage + "/" + maxAge + " (" + pct + "%)").withStyle(ChatFormatting.YELLOW));
                            }
                            tip.add(Component.literal("• Permanent Light Level: 15").withStyle(ChatFormatting.AQUA));
                            graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                            return;
                        } else if (ft != null) {
                            List<Component> tip = new ArrayList<>();
                            tip.add(Component.literal("Empty Plot #" + (idx + 1)).withStyle(ChatFormatting.GRAY).withStyle(ChatFormatting.BOLD));
                            tip.add(Component.literal("• Plant: " + ft.getDisplayName() + (ft.isTree() ? " Sapling" : " Seed")).withStyle(ChatFormatting.DARK_GRAY));
                            graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                            return;
                        }
                    }
                }
            }
        }

        // [ ◀ Modules ] Back Button Tooltip
        if (this.menu.isWorkstationPanelOpen() && this.menu.getActiveModule() != ModuleType.NONE) {
            int panelX = getRightPanelX();
            int panelY = this.topPos;
            if (insideRect(mouseX, mouseY, panelX + 8, panelY + 22, 60, 13)) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(Component.literal("Return to Workstation Modules").withStyle(ChatFormatting.AQUA)), mouseX, mouseY);
                return;
            }
        }

        // Enchanting Offers Tooltip
        if (this.menu.getActiveModule() == ModuleType.ENCHANTING) {
            int offerIdx = getHoveredEnchantmentOffer(mouseX, mouseY);
            if (offerIdx >= 0) {
                int cost = this.menu.getEnchantCost(offerIdx);
                int clueId = this.menu.getEnchantClue(offerIdx);
                int levelClue = this.menu.getLevelClue(offerIdx);

                var player = Minecraft.getInstance().player;
                ItemStack lapis = this.menu.getEnchantingContainer().getItem(1);
                boolean hasXp = (player != null) && (player.experienceLevel >= cost || player.isCreative());
                boolean hasLapis = (player != null) && (player.isCreative() || (!lapis.isEmpty() && lapis.is(Items.LAPIS_LAZULI) && lapis.getCount() >= (offerIdx + 1)));

                List<Component> tooltip = new ArrayList<>();
                if (clueId >= 0 && minecraft.level != null) {
                    var regOpt = minecraft.level.registryAccess().lookup(Registries.ENCHANTMENT);
                    if (regOpt.isPresent()) {
                        Holder<Enchantment> holder = regOpt.get().asHolderIdMap().byId(clueId);
                        if (holder != null) {
                            tooltip.add(Component.translatable("container.enchant.clue", Enchantment.getFullname(holder, levelClue)).withStyle(ChatFormatting.WHITE));
                        }
                    }
                }
                if (tooltip.isEmpty()) {
                    tooltip.add(Component.literal("Arcane Enchantment").withStyle(ChatFormatting.WHITE));
                }

                tooltip.add(CommonComponents.EMPTY);
                if (!hasXp) {
                    tooltip.add(Component.translatable("container.enchant.level.requirement", cost).withStyle(ChatFormatting.RED));
                } else {
                    tooltip.add(Component.literal("• Level Cost: " + cost + " Levels").withStyle(ChatFormatting.GREEN));
                }

                if (!hasLapis) {
                    tooltip.add(Component.translatable("container.enchant.lapis.requirement", (offerIdx + 1)).withStyle(ChatFormatting.RED));
                } else {
                    tooltip.add(Component.literal("• Lapis Cost: " + (offerIdx + 1) + " Lapis Lazuli").withStyle(ChatFormatting.BLUE));
                }

                graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
                return;
            }
        }

        // Storage Viewport Tooltip
        if (insideViewport(mouseX, mouseY)) {
            if (!this.menu.hasInsertedDrive() && !this.menu.hasAnyStorageDrive()) {
                graphics.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("gui.aioterminalmod.no_drives").withStyle(ChatFormatting.RED)), mouseX, mouseY);
                return;
            }

            int col = (mouseX - (this.leftPos + 5)) / 18;
            int row = (mouseY - (this.topPos + 22)) / 18;

            if (col >= 0 && col < TerminalMenu.COLUMNS && row >= 0 && row < this.menu.getVisibleRows()) {
                int displayIndex = this.menu.getScrollRow() * TerminalMenu.COLUMNS + (row * TerminalMenu.COLUMNS + col);

                if (displayIndex < filteredEntries.size()) {
                    TerminalMenu.StoredEntry entry = filteredEntries.get(displayIndex);
                    if (entry != null && entry.count > 0) {
                        List<Component> tooltip = new ArrayList<>();

                        if (entry.isFluid) {
                            {
                                var fluidObj = net.minecraft.core.registries.BuiltInRegistries.FLUID.get(net.minecraft.resources.Identifier.parse(entry.fluidId)).map(net.minecraft.core.Holder::value).orElse(net.minecraft.world.level.material.Fluids.EMPTY);
                                var fs = new net.neoforged.neoforge.fluids.FluidStack(fluidObj, 1);
                                tooltip.add(fs.getHoverName().copy().withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD));
                                var rl = net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(fluidObj);
                                if (rl != null) {
                                    String modName = net.neoforged.fml.ModList.get().getModContainerById(rl.getNamespace()).map(c -> c.getModInfo().getDisplayName()).orElse(rl.getNamespace());
                                    tooltip.add(Component.literal(modName).withStyle(ChatFormatting.BLUE).withStyle(ChatFormatting.ITALIC));
                                }
                            }

                            long mb = entry.count;
                            double buckets = mb / 1000.0;
                            tooltip.add(Component.literal("Stored: ")
                                    .withStyle(ChatFormatting.GRAY)
                                    .append(Component.literal(String.format("%,d mB (%.2f Buckets)", mb, buckets)).withStyle(ChatFormatting.WHITE)));
                            tooltip.add(Component.literal("Slot: #" + displayIndex).withStyle(ChatFormatting.DARK_GRAY));
                            tooltip.add(Component.literal("\u2022 Right-Click with Bucket to Drain/Deposit").withStyle(ChatFormatting.YELLOW));
                        } else {
                            tooltip.add(entry.itemPrototype.getHoverName());
                            tooltip.add(Component.literal("Stored: ")
                                    .withStyle(ChatFormatting.GRAY)
                                    .append(Component.literal(String.format("%,d", entry.count)).withStyle(ChatFormatting.GREEN)));
                            tooltip.add(Component.literal("Slot: #" + displayIndex).withStyle(ChatFormatting.DARK_GRAY));
                            tooltip.add(Component.literal("\u2022 Strict NBT Preserved").withStyle(ChatFormatting.DARK_AQUA));
                        }

                        graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
                    }
                }
            }
        }
    }

    public int getScreenLeftPos() {
        return this.leftPos;
    }

    public int getScreenTopPos() {
        return this.topPos;
    }

    public void setAutocraftTargetFromJEI(ItemStack stack) {
        if (stack != null && !stack.isEmpty()) {
            this.selectedAutocraftTarget = stack.copyWithCount(1);
            this.autocraftCount = 1;
            this.autocraftScrollRow = 0;
            ClientPacketDistributor.sendToServer(new TerminalAutocraftSelectPayload(this.menu.containerId, this.selectedAutocraftTarget));
        }
    }

    public Optional<ItemStack> getHoveredStorageItem(double mouseX, double mouseY) {
        if (!this.menu.hasInsertedDrive() && !this.menu.hasAnyStorageDrive()) return Optional.empty();
        int col = (int) (mouseX - (this.leftPos + 5)) / 18;
        int row = (int) (mouseY - (this.topPos + 22)) / 18;

        if (col >= 0 && col < TerminalMenu.COLUMNS && row >= 0 && row < this.menu.getVisibleRows()) {
            int displayIndex = this.menu.getScrollRow() * TerminalMenu.COLUMNS + (row * TerminalMenu.COLUMNS + col);
            if (displayIndex < filteredEntries.size()) {
                TerminalMenu.StoredEntry entry = filteredEntries.get(displayIndex);
                if (entry != null && entry.count > 0) {
                    return Optional.of(entry.getDisplayStack());
                }
            }
        }
        return Optional.empty();
    }

    public Rect2i getHoveredStorageSlotArea(double mouseX, double mouseY) {
        int col = (int) (mouseX - (this.leftPos + 5)) / 18;
        int row = (int) (mouseY - (this.topPos + 22)) / 18;
        int slotX = this.leftPos + 6 + col * 18;
        int slotY = this.topPos + 22 + row * 18;
        return new Rect2i(slotX, slotY, 16, 16);
    }

    private static String formatItemCount(long count) {
        if (count < 1_000) return String.valueOf(count);
        if (count < 10_000) {
            double v = count / 1_000.0;
            return String.format(java.util.Locale.US, "%.1fK", v);
        }
        if (count < 1_000_000) {
            return (count / 1_000) + "K";
        }
        if (count < 10_000_000) {
            double v = count / 1_000_000.0;
            return String.format(java.util.Locale.US, "%.1fM", v);
        }
        if (count < 1_000_000_000) {
            return (count / 1_000_000) + "M";
        }
        double v = count / 1_000_000_000.0;
        return String.format(java.util.Locale.US, "%.1fG", v);
    }

    private static String formatFluidAmount(long mb) {
        long buckets = mb / 1000;
        if (mb < 1_000) return mb + "m";
        if (buckets < 1_000) return buckets + "B";
        if (buckets < 10_000) return String.format(java.util.Locale.US, "%.1fKB", buckets / 1_000.0);
        if (buckets < 1_000_000) return (buckets / 1000) + "KB";
        return (buckets / 1_000_000) + "MB";
    }

    private boolean hasFarmChipInInventory(FarmType ft) {
        if (this.minecraft == null || this.minecraft.player == null) return false;
        var inv = this.minecraft.player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (!stack.isEmpty() && stack.getItem() instanceof com.cosmicchew.terminalmod.item.FarmChipItem fci) {
                if (fci.getFarmType() == ft) return true;
            }
        }
        return false;
    }

    private void tryInsertFarmChip(FarmType ft) {
        if (ft == null) return;
        boolean isActive = this.menu.hasActiveFarmType(ft);
        boolean inInv = hasFarmChipInInventory(ft);
        if (isActive || inInv) {
            this.menu.openRightFarmStation(ft);
            ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalSelectFarmPayload(this.menu.containerId, ft.ordinal()));
        }
    }

    // ==================== AIO MEK SUIT MODULAR ADJUSTMENT RAIL ====================

    private boolean insideMekSuitRailTab(double mouseX, double mouseY) {
        int tx = this.leftPos - 20;
        int ty = this.topPos + 168;
        return mouseX >= tx && mouseX < tx + 18 && mouseY >= ty && mouseY < ty + 18;
    }

    private void renderMekSuitRailTab(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int tx = this.leftPos - 20;
        int ty = this.topPos + 168;
        boolean hovered = insideMekSuitRailTab(mouseX, mouseY);
        boolean active = isMekSuitRailVisible();
        graphics.fill(tx, ty, tx + 18, ty + 18, active ? 0xFF1A2C38 : (hovered ? 0xFF2A3644 : 0xFF182028));
        drawBoxOutline(graphics, tx, ty, 18, 18, active ? 0xFF00E5FF : (hovered ? 0xFF5A6E82 : 0xFF3A4450));
        graphics.fill(tx - 2, ty + 4, tx, ty + 14, active ? 0xFF00E5FF : 0xFF555555);
        graphics.item(new ItemStack(ModItems.AIO_MEK_CHESTPLATE.get()), tx + 1, ty + 1);
    }

    private void renderMekSuitModularRail(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (this.minecraft == null || this.minecraft.player == null) return;
        Rect2i bounds = getMekSuitRailBounds();
        int rx = bounds.getX();
        int ry = bounds.getY();
        int rw = bounds.getWidth();
        int rh = bounds.getHeight();

        // Dark futuristic metallic chassis matching the AIO Mek Suit Terminal
        graphics.fill(rx + 1, ry, rx + rw - 1, ry + rh, 0xFF10151C);
        graphics.fill(rx, ry + 1, rx + rw, ry + rh - 1, 0xFF10151C);
        drawBoxOutline(graphics, rx, ry, rw, rh, 0xFF3A4450);
        graphics.fill(rx + 1, ry + 1, rx + rw - 1, ry + rh - 1, 0xFF161D26);
        // Cyan top accent bar + connector bridge to left tab rail
        graphics.fill(rx + 2, ry + 1, rx + rw - 2, ry + 2, 0xFF00E5FF);
        graphics.fill(rx + rw, ry + 10, rx + rw + 2, ry + rh - 10, 0xFF2B3847);

        // Header
        graphics.fill(rx + 2, ry + 2, rx + rw - 2, ry + 15, 0xFF111820);
        drawFlatCenteredText(graphics, "SUIT MODS", rx + rw / 2, ry + 5, 0xFF00E5FF);

        com.cosmicchew.terminalmod.item.MekSuitUpgradeData data =
                com.cosmicchew.terminalmod.item.AioMekArmorItem.getAggregatedSuitUpgrades(this.minecraft.player);

        if (data.isEmpty()) {
            this.mekSuitRailScrollOffset = 0;
            drawFlatCenteredText(graphics, "No Chips", rx + rw / 2, ry + 24, 0xFF7F8C8D);
            drawFlatCenteredText(graphics, "Use AIO", rx + rw / 2, ry + 35, 0xFF5A6674);
            drawFlatCenteredText(graphics, "Workbench", rx + rw / 2, ry + 44, 0xFF5A6674);
            return;
        }

        int viewportLeft = rx + 2;
        int viewportTop = ry + 17;
        int viewportBottom = ry + rh - 3;
        int viewportH = Math.max(1, viewportBottom - viewportTop);
        int totalContentH = getMekSuitRailContentHeight(data);
        int maxScroll = Math.max(0, totalContentH - viewportH);
        this.mekSuitRailScrollOffset = Mth.clamp(this.mekSuitRailScrollOffset, 0, maxScroll);

        boolean hasScrollbar = maxScroll > 0;
        int trackX = rx + rw - 8;
        int viewportRight = hasScrollbar ? (trackX - 1) : (rx + rw - 2);
        int contentRight = hasScrollbar ? (rx + rw - 10) : (rx + rw - 3);
        int contentW = contentRight - (rx + 3);
        boolean inViewport = insideRect(mouseX, mouseY, viewportLeft, viewportTop, viewportRight - viewportLeft, viewportH);

        graphics.enableScissor(viewportLeft, viewportTop, viewportRight, viewportBottom);
        int curY = viewportTop + 1 - this.mekSuitRailScrollOffset;
        for (com.cosmicchew.terminalmod.item.MekSuitUpgrade upgrade : com.cosmicchew.terminalmod.item.MekSuitUpgrade.values()) {
            if (!data.isInstalled(upgrade)) continue;

            boolean enabled = data.isEnabled(upgrade);
            // Row slot background
            graphics.fill(rx + 3, curY, contentRight, curY + 18, 0xFF0E141B);
            drawBoxOutline(graphics, rx + 3, curY, contentW, 18, 0xFF25303D);

            // Upgrade card 16x16 sprite
            graphics.item(upgrade.createStack(), rx + 5, curY + 1);

            // Clickable ON / OFF toggle button (or 5-mode cycle for Sonar Pulse Card)
            int btnX = rx + 24;
            int btnY = curY + 2;
            int btnW = contentRight - btnX - 2;
            int btnH = 14;
            boolean btnHover = inViewport && insideRect(mouseX, mouseY, btnX, btnY, btnW, btnH);

            if (upgrade == com.cosmicchew.terminalmod.item.MekSuitUpgrade.SONAR_PULSE) {
                com.cosmicchew.terminalmod.item.SonarPulseMode mode = data.getSonarPulseMode();
                int bg = switch (mode) {
                    case OFF -> btnHover ? 0xFF8C2D2D : 0xFF5E1D1D;
                    case MOBS -> btnHover ? 0xFF259950 : 0xFF1B783E;
                    case ORES -> btnHover ? 0xFF116D82 : 0xFF0C4E5E;
                    case PLAYERS -> btnHover ? 0xFF9E6414 : 0xFF70450C;
                    case ALL -> btnHover ? 0xFF6B2D9E : 0xFF4B1E70;
                };
                int border = mode.getColor();
                int txtColor = mode == com.cosmicchew.terminalmod.item.SonarPulseMode.OFF ? 0xFFFFCDD2 : 0xFFFFFFFF;

                graphics.fill(btnX, btnY, btnX + btnW, btnY + btnH, bg);
                drawBoxOutline(graphics, btnX, btnY, btnW, btnH, border);
                drawFlatCenteredText(graphics, mode.getCompactLabel(), btnX + btnW / 2, btnY + 3, txtColor);
            } else {
                int bg = enabled
                        ? (btnHover ? 0xFF259950 : 0xFF1B783E)
                        : (btnHover ? 0xFF8C2D2D : 0xFF5E1D1D);
                int border = enabled
                        ? (btnHover ? 0xFF58F287 : 0xFF2ECC71)
                        : (btnHover ? 0xFFFF6B6B : 0xFFC0392B);
                int txtColor = enabled ? 0xFFFFFFFF : 0xFFFFCDD2;

                graphics.fill(btnX, btnY, btnX + btnW, btnY + btnH, bg);
                drawBoxOutline(graphics, btnX, btnY, btnW, btnH, border);
                drawFlatCenteredText(graphics, enabled ? "ON" : "OFF", btnX + btnW / 2, btnY + 3, txtColor);
            }

            curY += 20;

            // Speed Card 1x..10x scaling controls
            if (upgrade == com.cosmicchew.terminalmod.item.MekSuitUpgrade.SPEED || upgrade == com.cosmicchew.terminalmod.item.MekSuitUpgrade.CREATIVE_FLIGHT) {
                boolean isFlight = (upgrade == com.cosmicchew.terminalmod.item.MekSuitUpgrade.CREATIVE_FLIGHT);
                int speed = isFlight ? data.flightSpeedLevel() : data.speedLevel();
                int subY = curY - 1;
                int minusX = rx + 4;
                int minusW = 15;
                int plusW = 15;
                int plusX = contentRight - 1 - plusW;
                int valX = rx + 21;
                int valW = plusX - valX - 2;
                int subH = 13;

                boolean minusHover = inViewport && insideRect(mouseX, mouseY, minusX, subY, minusW, subH);
                boolean valHover = inViewport && insideRect(mouseX, mouseY, valX, subY, valW, subH);
                boolean plusHover = inViewport && insideRect(mouseX, mouseY, plusX, subY, plusW, subH);

                graphics.fill(minusX, subY, minusX + minusW, subY + subH, minusHover ? 0xFF2C3E50 : 0xFF18222C);
                drawBoxOutline(graphics, minusX, subY, minusW, subH, minusHover ? 0xFFFFD700 : 0xFF3A4856);
                drawFlatCenteredText(graphics, "-", minusX + minusW / 2, subY + 3, 0xFFFFD700);

                graphics.fill(valX, subY, valX + valW, subY + subH, valHover ? 0xFF2C2612 : 0xFF1B180E);
                drawBoxOutline(graphics, valX, subY, valW, subH, enabled ? 0xFFFFD700 : 0xFF5A5238);
                drawFlatCenteredText(graphics, speed + "x", valX + valW / 2, subY + 3, enabled ? 0xFFFFE066 : 0xFF8C8060);

                graphics.fill(plusX, subY, plusX + plusW, subY + subH, plusHover ? 0xFF2C3E50 : 0xFF18222C);
                drawBoxOutline(graphics, plusX, subY, plusW, subH, plusHover ? 0xFFFFD700 : 0xFF3A4856);
                drawFlatCenteredText(graphics, "+", plusX + plusW / 2, subY + 3, 0xFFFFD700);

                curY += 15;
            }

            // Telemetry Visor Target Mode sub-control (7 filter modes)
            if (upgrade == com.cosmicchew.terminalmod.item.MekSuitUpgrade.TELEMETRY_VISOR) {
                com.cosmicchew.terminalmod.item.TelemetryTargetMode tMode = data.getTelemetryTargetMode();
                int subY = curY - 1;
                int subX = rx + 4;
                int subW = contentRight - subX - 1;
                int subH = 13;
                boolean subHover = inViewport && insideRect(mouseX, mouseY, subX, subY, subW, subH);

                int subBg = subHover ? 0xFF162A38 : 0xFF0E1822;
                int subBorder = enabled ? tMode.getColor() : 0xFF3A4856;
                int subText = enabled ? tMode.getColor() : 0xFF7F8C8D;

                graphics.fill(subX, subY, subX + subW, subY + subH, subBg);
                drawBoxOutline(graphics, subX, subY, subW, subH, subBorder);
                String label = Component.translatable(tMode.getLangKey()).getString();
                int labelW = this.font.width(label);
                int maxLabelW = subW - 6;
                if (labelW > maxLabelW && labelW > 0) {
                    float scale = Math.max(0.65F, (float) maxLabelW / (float) labelW);
                    graphics.pose().pushMatrix();
                    graphics.pose().translate((float) (subX + subW / 2), (float) (subY + 3 + (1.0F - scale) * 3.5F));
                    graphics.pose().scale(scale, scale);
                    drawFlatCenteredText(graphics, label, 0, 0, subText);
                    graphics.pose().popMatrix();
                } else {
                    drawFlatCenteredText(graphics, label, subX + subW / 2, subY + 3, subText);
                }

                curY += 15;
            }
        }
        graphics.disableScissor();

        if (hasScrollbar) {
            int trackW = 5;
            graphics.fill(trackX, viewportTop, trackX + trackW, viewportBottom, 0xFF0C1118);
            drawBoxOutline(graphics, trackX, viewportTop, trackW, viewportH, 0xFF25303D);

            int thumbH = Math.max(14, (int) ((viewportH * (float) viewportH) / totalContentH));
            int scrollableTrackH = Math.max(1, viewportH - thumbH);
            int thumbY = viewportTop + (int) (scrollableTrackH * (this.mekSuitRailScrollOffset / (float) maxScroll));
            boolean trackHovered = this.mekSuitRailScrolling || insideRect(mouseX, mouseY, trackX - 1, viewportTop, trackW + 2, viewportH);
            graphics.fill(trackX + 1, thumbY + 1, trackX + trackW - 1, thumbY + thumbH - 1, trackHovered ? 0xFF00E5FF : 0xFF2B6F82);
        }
    }

    private boolean handleMekSuitRailClick(double mouseX, double mouseY, int button) {
        if (this.minecraft == null || this.minecraft.player == null) return false;
        Rect2i bounds = getMekSuitRailBounds();
        int rx = bounds.getX();
        int ry = bounds.getY();
        int rw = bounds.getWidth();
        int rh = bounds.getHeight();
        if (!insideRect(mouseX, mouseY, rx, ry, rw, rh)) {
            return false;
        }

        com.cosmicchew.terminalmod.item.MekSuitUpgradeData data =
                com.cosmicchew.terminalmod.item.AioMekArmorItem.getAggregatedSuitUpgrades(this.minecraft.player);
        if (data.isEmpty()) {
            return true;
        }

        int viewportLeft = rx + 2;
        int viewportTop = ry + 17;
        int viewportBottom = ry + rh - 3;
        int viewportH = Math.max(1, viewportBottom - viewportTop);
        int maxScroll = getMekSuitRailMaxScroll(bounds, data);
        this.mekSuitRailScrollOffset = Mth.clamp(this.mekSuitRailScrollOffset, 0, maxScroll);

        boolean hasScrollbar = maxScroll > 0;
        int trackX = rx + rw - 8;
        if (hasScrollbar && button == 0 && insideRect(mouseX, mouseY, trackX - 1, viewportTop, 7, viewportH)) {
            this.mekSuitRailScrolling = true;
            updateMekSuitRailScrollFromDrag(mouseY, bounds, data);
            return true;
        }

        int viewportRight = hasScrollbar ? (trackX - 1) : (rx + rw - 2);
        if (!insideRect(mouseX, mouseY, viewportLeft, viewportTop, viewportRight - viewportLeft, viewportH)) {
            return true;
        }

        int contentRight = hasScrollbar ? (rx + rw - 10) : (rx + rw - 3);
        int contentW = contentRight - (rx + 3);
        int curY = viewportTop + 1 - this.mekSuitRailScrollOffset;
        for (com.cosmicchew.terminalmod.item.MekSuitUpgrade upgrade : com.cosmicchew.terminalmod.item.MekSuitUpgrade.values()) {
            if (!data.isInstalled(upgrade)) continue;

            if (insideRect(mouseX, mouseY, rx + 3, curY, contentW, 18) && (button == 0 || button == 1)) {
                if (upgrade == com.cosmicchew.terminalmod.item.MekSuitUpgrade.SONAR_PULSE) {
                    com.cosmicchew.terminalmod.item.SonarPulseMode currentMode = data.getSonarPulseMode();
                    com.cosmicchew.terminalmod.item.SonarPulseMode nextMode =
                            (button == 1) ? currentMode.previous() : currentMode.next();
                    com.cosmicchew.terminalmod.item.AioMekArmorItem.setSonarPulseMode(this.minecraft.player, nextMode);
                    ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.MekSuitUpgradeTogglePayload(
                            upgrade.ordinal(),
                            com.cosmicchew.terminalmod.network.MekSuitUpgradeTogglePayload.ACTION_SET_SONAR_MODE,
                            nextMode.ordinal()
                    ));
                } else {
                    com.cosmicchew.terminalmod.item.AioMekArmorItem.toggleSuitUpgrade(this.minecraft.player, upgrade);
                    ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.MekSuitUpgradeTogglePayload(
                            upgrade.ordinal(), com.cosmicchew.terminalmod.network.MekSuitUpgradeTogglePayload.ACTION_TOGGLE, 0
                    ));
                }
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }

            curY += 20;

            if (upgrade == com.cosmicchew.terminalmod.item.MekSuitUpgrade.SPEED || upgrade == com.cosmicchew.terminalmod.item.MekSuitUpgrade.CREATIVE_FLIGHT) {
                boolean isFlight = (upgrade == com.cosmicchew.terminalmod.item.MekSuitUpgrade.CREATIVE_FLIGHT);
                int speed = isFlight ? data.flightSpeedLevel() : data.speedLevel();
                int subY = curY - 1;
                int minusX = rx + 4;
                int minusW = 15;
                int plusW = 15;
                int plusX = contentRight - 1 - plusW;
                int valX = rx + 21;
                int valW = plusX - valX - 2;
                int subH = 13;

                int nextSpeed = -1;
                if (insideRect(mouseX, mouseY, minusX, subY, minusW, subH)) {
                    nextSpeed = Math.max(com.cosmicchew.terminalmod.item.MekSuitUpgradeData.MIN_SPEED, speed - 1);
                } else if (insideRect(mouseX, mouseY, plusX, subY, plusW, subH)) {
                    nextSpeed = Math.min(com.cosmicchew.terminalmod.item.MekSuitUpgradeData.MAX_SPEED, speed + 1);
                } else if (insideRect(mouseX, mouseY, valX, subY, valW, subH)) {
                    if (button == 1) {
                        nextSpeed = speed <= com.cosmicchew.terminalmod.item.MekSuitUpgradeData.MIN_SPEED
                                ? com.cosmicchew.terminalmod.item.MekSuitUpgradeData.MAX_SPEED
                                : speed - 1;
                    } else {
                        nextSpeed = speed >= com.cosmicchew.terminalmod.item.MekSuitUpgradeData.MAX_SPEED
                                ? com.cosmicchew.terminalmod.item.MekSuitUpgradeData.MIN_SPEED
                                : speed + 1;
                    }
                }

                if (nextSpeed != -1 && nextSpeed != speed) {
                    if (isFlight) {
                        com.cosmicchew.terminalmod.item.AioMekArmorItem.setSuitFlightSpeedLevel(this.minecraft.player, nextSpeed);
                    } else {
                        com.cosmicchew.terminalmod.item.AioMekArmorItem.setSuitSpeedLevel(this.minecraft.player, nextSpeed);
                    }
                    int actionId = isFlight ? com.cosmicchew.terminalmod.network.MekSuitUpgradeTogglePayload.ACTION_SET_FLIGHT_SPEED : com.cosmicchew.terminalmod.network.MekSuitUpgradeTogglePayload.ACTION_SET_SPEED;
                    ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.MekSuitUpgradeTogglePayload(
                            upgrade.ordinal(), actionId, nextSpeed
                    ));
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.15F));
                    return true;
                }
                curY += 15;
            }

            if (upgrade == com.cosmicchew.terminalmod.item.MekSuitUpgrade.TELEMETRY_VISOR) {
                int subY = curY - 1;
                int subX = rx + 4;
                int subW = contentRight - subX - 1;
                int subH = 13;
                if (insideRect(mouseX, mouseY, subX, subY, subW, subH) && (button == 0 || button == 1)) {
                    com.cosmicchew.terminalmod.item.TelemetryTargetMode currentMode = data.getTelemetryTargetMode();
                    com.cosmicchew.terminalmod.item.TelemetryTargetMode nextMode =
                            (button == 1) ? currentMode.previous() : currentMode.next();
                    com.cosmicchew.terminalmod.item.AioMekArmorItem.setTelemetryTargetMode(this.minecraft.player, nextMode);
                    ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.MekSuitUpgradeTogglePayload(
                            upgrade.ordinal(),
                            com.cosmicchew.terminalmod.network.MekSuitUpgradeTogglePayload.ACTION_SET_TELEMETRY_TARGET,
                            nextMode.ordinal()
                    ));
                    Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.1F));
                    return true;
                }
                curY += 15;
            }
        }
        return true;
    }

    private boolean renderMekSuitRailTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (this.minecraft == null || this.minecraft.player == null) return false;
        Rect2i bounds = getMekSuitRailBounds();
        int rx = bounds.getX();
        int ry = bounds.getY();
        int rw = bounds.getWidth();
        int rh = bounds.getHeight();
        if (!insideRect(mouseX, mouseY, rx, ry, rw, rh)) {
            return false;
        }

        com.cosmicchew.terminalmod.item.MekSuitUpgradeData data =
                com.cosmicchew.terminalmod.item.AioMekArmorItem.getAggregatedSuitUpgrades(this.minecraft.player);
        if (data.isEmpty()) {
            List<Component> tip = List.of(
                    Component.literal("AIO Mek Suit Modular Rail").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.literal("Install Modular Upgrade Cards into your AIO Mek Suit")
                            .withStyle(ChatFormatting.GRAY),
                    Component.literal("at an AIO Workbench to toggle abilities here.")
                            .withStyle(ChatFormatting.YELLOW)
            );
            graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
            return true;
        }

        int viewportLeft = rx + 2;
        int viewportTop = ry + 17;
        int viewportBottom = ry + rh - 3;
        int viewportH = Math.max(1, viewportBottom - viewportTop);
        int maxScroll = getMekSuitRailMaxScroll(bounds, data);
        int clampedScroll = Mth.clamp(this.mekSuitRailScrollOffset, 0, maxScroll);
        boolean hasScrollbar = maxScroll > 0;
        int trackX = rx + rw - 8;
        int viewportRight = hasScrollbar ? (trackX - 1) : (rx + rw - 2);
        if (!insideRect(mouseX, mouseY, viewportLeft, viewportTop, viewportRight - viewportLeft, viewportH)) {
            return false;
        }

        int contentRight = hasScrollbar ? (rx + rw - 10) : (rx + rw - 3);
        int contentW = contentRight - (rx + 3);
        int curY = viewportTop + 1 - clampedScroll;
        for (com.cosmicchew.terminalmod.item.MekSuitUpgrade upgrade : com.cosmicchew.terminalmod.item.MekSuitUpgrade.values()) {
            if (!data.isInstalled(upgrade)) continue;

            boolean enabled = data.isEnabled(upgrade);
            int rowH = (upgrade == com.cosmicchew.terminalmod.item.MekSuitUpgrade.SPEED
                    || upgrade == com.cosmicchew.terminalmod.item.MekSuitUpgrade.CREATIVE_FLIGHT
                    || upgrade == com.cosmicchew.terminalmod.item.MekSuitUpgrade.TELEMETRY_VISOR) ? 35 : 20;
            if (insideRect(mouseX, mouseY, rx + 3, curY, contentW, rowH)) {
                List<Component> tip = new ArrayList<>();
                if (upgrade == com.cosmicchew.terminalmod.item.MekSuitUpgrade.SONAR_PULSE) {
                    com.cosmicchew.terminalmod.item.SonarPulseMode sm = data.getSonarPulseMode();
                    tip.add(Component.literal(upgrade.getDisplayName())
                            .withStyle(upgrade.getChatColor(), ChatFormatting.BOLD)
                            .append(Component.literal(" [" + sm.getDisplayName() + "]")
                                    .withStyle(sm.getChatColor(), ChatFormatting.BOLD)));
                    tip.add(Component.literal(upgrade.getDescription()).withStyle(ChatFormatting.GRAY));
                    tip.add(Component.literal("Cycle: OFF -> MOBS -> ORES -> PLAYERS -> ALL")
                            .withStyle(ChatFormatting.AQUA));
                    String sonarKey = KeyBindings.SONAR_PULSE_KEY.getTranslatedKeyMessage().getString();
                    tip.add(Component.literal("Press [" + sonarKey + "] to emit pulse ("
                                    + String.format(java.util.Locale.US, "%,d FE", com.cosmicchew.terminalmod.config.CommonConfig.getSonarPulseFeCost())
                                    + ")")
                            .withStyle(ChatFormatting.YELLOW));
                } else {
                    tip.add(Component.literal(upgrade.getDisplayName())
                            .withStyle(upgrade.getChatColor(), ChatFormatting.BOLD)
                            .append(Component.literal(enabled ? " [ON]" : " [OFF]")
                                    .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED, ChatFormatting.BOLD)));
                    tip.add(Component.literal(upgrade.getDescription()).withStyle(ChatFormatting.GRAY));
                    if (upgrade == com.cosmicchew.terminalmod.item.MekSuitUpgrade.SPEED) {
                        tip.add(Component.literal("Selected Speed Scale: " + data.speedLevel() + "x (1x - 10x)")
                                .withStyle(ChatFormatting.YELLOW));
                        tip.add(Component.literal("Click [-] / [+] or speed badge to adjust.")
                                .withStyle(ChatFormatting.DARK_GRAY));
                    } else if (upgrade == com.cosmicchew.terminalmod.item.MekSuitUpgrade.CREATIVE_FLIGHT) {
                        tip.add(Component.literal("Selected Flight Speed: " + data.flightSpeedLevel() + "x (1x - 10x)")
                                .withStyle(ChatFormatting.AQUA));
                        tip.add(Component.literal("Click [-] / [+] or speed badge to adjust.")
                                .withStyle(ChatFormatting.DARK_GRAY));
                    } else if (upgrade == com.cosmicchew.terminalmod.item.MekSuitUpgrade.TELEMETRY_VISOR) {
                        com.cosmicchew.terminalmod.item.TelemetryTargetMode tm = data.getTelemetryTargetMode();
                        tip.add(Component.translatable(tm.getLangKey())
                                .withStyle(tm.getChatColor(), ChatFormatting.BOLD));
                        tip.add(Component.translatable("gui.aioterminalmod.mek_suit.visor_target.tooltip.all")
                                .withStyle(ChatFormatting.AQUA));
                        tip.add(Component.translatable("gui.aioterminalmod.mek_suit.visor_target.tooltip.blocks")
                                .withStyle(ChatFormatting.AQUA));
                        tip.add(Component.translatable("gui.aioterminalmod.mek_suit.visor_target.tooltip.mobs")
                                .withStyle(ChatFormatting.GREEN));
                        tip.add(Component.translatable("gui.aioterminalmod.mek_suit.visor_target.tooltip.players")
                                .withStyle(ChatFormatting.GOLD));
                        tip.add(Component.translatable("gui.aioterminalmod.mek_suit.visor_target.tooltip.cycle")
                                .withStyle(ChatFormatting.DARK_GRAY));
                    } else {
                        tip.add(Component.literal("Click to toggle ON / OFF.").withStyle(ChatFormatting.DARK_GRAY));
                    }
                }
                graphics.setComponentTooltipForNextFrame(this.font, tip, mouseX, mouseY);
                return true;
            }
            curY += rowH;
        }
        return false;
    }
}
