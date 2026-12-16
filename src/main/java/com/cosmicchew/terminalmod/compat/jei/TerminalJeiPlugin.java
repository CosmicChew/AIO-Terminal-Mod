package com.cosmicchew.terminalmod.compat.jei;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.block.MachineType;
import com.cosmicchew.terminalmod.client.AlloySmelterScreen;
import com.cosmicchew.terminalmod.client.BasicCrusherScreen;
import com.cosmicchew.terminalmod.client.CentrifugeScreen;
import com.cosmicchew.terminalmod.client.CrystallizerScreen;
import com.cosmicchew.terminalmod.client.DistillationRefineryScreen;
import com.cosmicchew.terminalmod.client.ElectrolyzerScreen;
import com.cosmicchew.terminalmod.client.LiquidMixerScreen;
import com.cosmicchew.terminalmod.client.SlicerScreen;
import com.cosmicchew.terminalmod.client.TerminalScreen;
import com.cosmicchew.terminalmod.init.ModBlocks;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.init.ModRecipeTypes;
import com.cosmicchew.terminalmod.menu.AlloySmelterMenu;
import com.cosmicchew.terminalmod.menu.CentrifugeMenu;
import com.cosmicchew.terminalmod.menu.CrystallizerMenu;
import com.cosmicchew.terminalmod.menu.ElectrolyzerMenu;
import com.cosmicchew.terminalmod.menu.LeftPanel;
import com.cosmicchew.terminalmod.menu.LiquidMixerMenu;
import com.cosmicchew.terminalmod.menu.ModuleType;
import com.cosmicchew.terminalmod.menu.SlicerMenu;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import com.cosmicchew.terminalmod.recipe.AlloySmeltingRecipe;
import com.cosmicchew.terminalmod.recipe.CentrifugingRecipe;
import com.cosmicchew.terminalmod.recipe.CrushingRecipe;
import com.cosmicchew.terminalmod.recipe.CrystallizingRecipe;
import com.cosmicchew.terminalmod.recipe.DistillingRecipe;
import com.cosmicchew.terminalmod.recipe.ElectrolyzingRecipe;
import com.cosmicchew.terminalmod.recipe.LiquidMixingRecipe;
import com.cosmicchew.terminalmod.recipe.SlicingRecipe;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.builder.IClickableIngredientFactory;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.runtime.IClickableIngredient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@JeiPlugin
public class TerminalJeiPlugin implements IModPlugin {
    public static final Identifier PLUGIN_UID =
            Identifier.fromNamespaceAndPath(TerminalMod.MODID, "jei_plugin");

    public static final IRecipeType<CrushingRecipe> CRUSHING_TYPE =
            IRecipeType.create(TerminalMod.MODID, "crushing", CrushingRecipe.class);
    public static final IRecipeType<AlloySmeltingRecipe> ALLOY_SMELTING_TYPE =
            IRecipeType.create(TerminalMod.MODID, "alloy_smelting", AlloySmeltingRecipe.class);
    public static final IRecipeType<LiquidMixingRecipe> LIQUID_MIXING_TYPE =
            IRecipeType.create(TerminalMod.MODID, "liquid_mixing", LiquidMixingRecipe.class);
    public static final IRecipeType<CentrifugingRecipe> CENTRIFUGING_TYPE =
            IRecipeType.create(TerminalMod.MODID, "centrifuging", CentrifugingRecipe.class);
    public static final IRecipeType<CrystallizingRecipe> CRYSTALLIZING_TYPE =
            IRecipeType.create(TerminalMod.MODID, "crystallizing", CrystallizingRecipe.class);
    public static final IRecipeType<SlicingRecipe> SLICING_TYPE =
            IRecipeType.create(TerminalMod.MODID, "slicing", SlicingRecipe.class);
    public static final IRecipeType<ElectrolyzingRecipe> ELECTROLYZING_TYPE =
            IRecipeType.create(TerminalMod.MODID, "electrolyzing", ElectrolyzingRecipe.class);
    public static final IRecipeType<DistillingRecipe> DISTILLING_TYPE =
            IRecipeType.create(TerminalMod.MODID, "distilling", DistillingRecipe.class);
    public static final IRecipeType<MobGrindJeiCategories.EssenceChamberJeiRecipe> ESSENCE_CHAMBER_TYPE =
            IRecipeType.create(TerminalMod.MODID, "essence_chamber", MobGrindJeiCategories.EssenceChamberJeiRecipe.class);
    public static final IRecipeType<MobGrindJeiCategories.CompressionJeiRecipe> COMPRESSION_MACHINE_TYPE =
            IRecipeType.create(TerminalMod.MODID, "compression_machine", MobGrindJeiCategories.CompressionJeiRecipe.class);
    public static final IRecipeType<MobGrindJeiCategories.MobGrinderJeiRecipe> MOB_GRINDER_TYPE =
            IRecipeType.create(TerminalMod.MODID, "mob_grinder", MobGrindJeiCategories.MobGrinderJeiRecipe.class);
    public static final IRecipeType<com.cosmicchew.terminalmod.recipe.RoboticAssemblyRecipe> ROBOTIC_ASSEMBLY_TYPE =
            IRecipeType.create(TerminalMod.MODID, "robotic_assembly", com.cosmicchew.terminalmod.recipe.RoboticAssemblyRecipe.class);

    private static mezz.jei.api.runtime.IJeiRuntime jeiRuntime = null;

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter<ItemStack> entityTypeInterpreter = (stack, context) -> {
            Identifier id = stack.get(com.cosmicchew.terminalmod.init.ModDataComponents.BOUND_ENTITY_TYPE.get());
            return id != null ? id.toString() : "";
        };
        registration.registerSubtypeInterpreter(ModItems.MOB_ESSENCE.get(), entityTypeInterpreter);
        registration.registerSubtypeInterpreter(ModItems.MOB_CORE.get(), entityTypeInterpreter);
        registration.registerSubtypeInterpreter(ModItems.SEALED_MOB_CANISTER.get(), entityTypeInterpreter);
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        var guiHelper = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new CrushingRecipeCategory(guiHelper),
                new TieredMachineRecipeCategories.AlloySmeltingCategory(guiHelper),
                new TieredMachineRecipeCategories.LiquidMixingCategory(guiHelper),
                new TieredMachineRecipeCategories.CentrifugingCategory(guiHelper),
                new TieredMachineRecipeCategories.CrystallizingCategory(guiHelper),
                new TieredMachineRecipeCategories.SlicingCategory(guiHelper),
                new TieredMachineRecipeCategories.ElectrolyzingCategory(guiHelper),
                new TieredMachineRecipeCategories.DistillingCategory(guiHelper),
                new MobGrindJeiCategories.EssenceChamberCategory(guiHelper),
                new MobGrindJeiCategories.CompressionMachineCategory(guiHelper),
                new MobGrindJeiCategories.MobGrinderCategory(guiHelper),
                new TieredMachineRecipeCategories.RoboticAssemblyCategory(guiHelper)
        );
    }

    private static <I extends net.minecraft.world.item.crafting.RecipeInput, R extends net.minecraft.world.item.crafting.Recipe<I>> List<R> collectRecipes(
            net.minecraft.world.item.crafting.RecipeType<R> mcType,
            Class<R> clazz
    ) {
        List<R> recipes = new ArrayList<>();
        try {
            net.minecraft.world.item.crafting.RecipeMap recipeMap = mezz.jei.common.Internal.getClientSyncedRecipes();
            if (recipeMap != null && !recipeMap.values().isEmpty()) {
                recipes.addAll(recipeMap.byType(mcType).stream().map(RecipeHolder::value).toList());
            }
        } catch (Throwable ignored) {}
        if (recipes.isEmpty()) {
            try {
                Minecraft mc = Minecraft.getInstance();
                if (mc.getSingleplayerServer() != null && mc.getSingleplayerServer().getRecipeManager() != null) {
                    recipes.addAll(mc.getSingleplayerServer().getRecipeManager()
                            .getRecipes().stream()
                            .map(RecipeHolder::value)
                            .filter(clazz::isInstance)
                            .map(clazz::cast)
                            .toList());
                }
            } catch (Throwable ignored) {}
        }
        return recipes;
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registerIfNotEmpty(registration, CRUSHING_TYPE, collectRecipes(ModRecipeTypes.CRUSHING.get(), CrushingRecipe.class));
        registerIfNotEmpty(registration, ALLOY_SMELTING_TYPE, collectRecipes(ModRecipeTypes.ALLOY_SMELTING.get(), AlloySmeltingRecipe.class));
        registerIfNotEmpty(registration, LIQUID_MIXING_TYPE, collectRecipes(ModRecipeTypes.LIQUID_MIXING.get(), LiquidMixingRecipe.class));
        registerIfNotEmpty(registration, CENTRIFUGING_TYPE, collectRecipes(ModRecipeTypes.CENTRIFUGING.get(), CentrifugingRecipe.class));
        registerIfNotEmpty(registration, CRYSTALLIZING_TYPE, collectRecipes(ModRecipeTypes.CRYSTALLIZING.get(), CrystallizingRecipe.class));
        registerIfNotEmpty(registration, SLICING_TYPE, collectRecipes(ModRecipeTypes.SLICING.get(), SlicingRecipe.class));
        registerIfNotEmpty(registration, ELECTROLYZING_TYPE, collectRecipes(ModRecipeTypes.ELECTROLYZING.get(), ElectrolyzingRecipe.class));
        registerIfNotEmpty(registration, DISTILLING_TYPE, collectRecipes(ModRecipeTypes.DISTILLING.get(), DistillingRecipe.class));
        registerIfNotEmpty(registration, ROBOTIC_ASSEMBLY_TYPE, collectRecipes(ModRecipeTypes.ROBOTIC_ASSEMBLY.get(), com.cosmicchew.terminalmod.recipe.RoboticAssemblyRecipe.class));

        // Dynamic Mob Grinding JEI Recipes across all vanilla & third-party modded entities
        List<MobGrindJeiCategories.EssenceChamberJeiRecipe> chamberRecipes = new ArrayList<>();
        List<MobGrindJeiCategories.CompressionJeiRecipe> compressionRecipes = new ArrayList<>();
        List<MobGrindJeiCategories.MobGrinderJeiRecipe> grinderRecipes = new ArrayList<>();
        int xpCost = com.cosmicchew.terminalmod.config.ServerConfig.getEssenceChamberXpCost();
        int rechargeCost = com.cosmicchew.terminalmod.config.ServerConfig.getMobCanisterRechargeEssenceCost();
        ItemStack emptyCanister = new ItemStack(ModItems.EMPTY_CANISTER.get(), 1);
        for (var entry : com.cosmicchew.terminalmod.mobgrind.DynamicMobCatalog.getCatalogEntries()) {
            ItemStack ess64 = entry.essenceStack().copyWithCount(64);
            ItemStack drop10 = new ItemStack(entry.signatureDrop(), 10);
            chamberRecipes.add(new MobGrindJeiCategories.EssenceChamberJeiRecipe(
                    ess64, drop10, entry.coreStack().copy(), xpCost));

            compressionRecipes.add(new MobGrindJeiCategories.CompressionJeiRecipe(
                    entry.coreStack().copy(), emptyCanister.copy(), entry.canisterStack().copy(), "Seal Canister"));

            ItemStack damagedCanister = entry.canisterStack().copy();
            com.cosmicchew.terminalmod.item.MobCanisterItem.setDamageUsed(damagedCanister, entry.maxDurability());
            compressionRecipes.add(new MobGrindJeiCategories.CompressionJeiRecipe(
                    entry.essenceStack().copyWithCount(rechargeCost), damagedCanister, entry.canisterStack().copy(), "Recharge"));

            grinderRecipes.add(new MobGrindJeiCategories.MobGrinderJeiRecipe(
                    entry.canisterStack().copy(), new ItemStack(entry.signatureDrop(), 1),
                    entry.essenceStack().copy(), entry.displayName(), entry.maxDurability(), entry.tierLabel()));
        }
        registerIfNotEmpty(registration, ESSENCE_CHAMBER_TYPE, chamberRecipes);
        registerIfNotEmpty(registration, COMPRESSION_MACHINE_TYPE, compressionRecipes);
        registerIfNotEmpty(registration, MOB_GRINDER_TYPE, grinderRecipes);

        // JEI info pages for AIO Workbench Tier Upgrades & Modular Suit Cards
        registration.addIngredientInfo(
                List.of(
                        new ItemStack(ModItems.MEK_SOLAR_MODULE.get()),
                        new ItemStack(ModItems.MEK_NUCLEAR_MODULE.get()),
                        new ItemStack(ModItems.AIO_WORKBENCH.get())
                ),
                mezz.jei.api.constants.VanillaTypes.ITEM_STACK,
                net.minecraft.network.chat.Component.literal(
                        "Dock any AIO Mek Suit piece (Helmet, Chestplate, Leggings, or Boots) in an AIO Workbench to install Charge Tier Upgrades (Solar / Nuclear) and per-piece Modular Cards. All stored FE, modules, enchantments, and names are preserved. Solar tier and higher enable passive FE/AE/J Inventory Power Sharing."
                )
        );
    }

    private static <R> void registerIfNotEmpty(IRecipeRegistration registration, IRecipeType<R> type, List<R> list) {
        if (!list.isEmpty()) {
            registration.addRecipes(type, list);
        }
    }

    @Override
    public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime runtime) {
        jeiRuntime = runtime;
    }

    public static String getJeiFilterText() {
        if (jeiRuntime != null) {
            try {
                return jeiRuntime.getIngredientFilter().getFilterText();
            } catch (Throwable ignored) {}
        }
        return "";
    }

    public static void setJeiFilterText(String text) {
        if (jeiRuntime != null) {
            try {
                jeiRuntime.getIngredientFilter().setFilterText(text != null ? text : "");
            } catch (Throwable ignored) {}
        }
    }

    @Override
    public Identifier getPluginUid() {
        return PLUGIN_UID;
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        ItemStack terminal = new ItemStack(ModItems.TERMINAL.get());
        ItemStack terminalBlock = new ItemStack(ModItems.TERMINAL_BLOCK_ITEM.get());
        registration.addCraftingStation(RecipeTypes.CRAFTING, terminal);
        registration.addCraftingStation(RecipeTypes.SMELTING, terminal);
        registration.addCraftingStation(RecipeTypes.BREWING, terminal);
        registration.addCraftingStation(RecipeTypes.STONECUTTING, terminal);
        registration.addCraftingStation(RecipeTypes.ANVIL, terminal);
        registration.addCraftingStation(RecipeTypes.CRAFTING, terminalBlock);
        registration.addCraftingStation(RecipeTypes.SMELTING, terminalBlock);
        registration.addCraftingStation(RecipeTypes.BREWING, terminalBlock);
        registration.addCraftingStation(RecipeTypes.STONECUTTING, terminalBlock);
        registration.addCraftingStation(RecipeTypes.ANVIL, terminalBlock);

        // Mob Grinding Stations
        registration.addCraftingStation(ESSENCE_CHAMBER_TYPE, new ItemStack(ModItems.ESSENCE_CHAMBER_BLOCK_ITEM.get()));
        registration.addCraftingStation(COMPRESSION_MACHINE_TYPE, new ItemStack(ModItems.COMPRESSION_MACHINE_BLOCK_ITEM.get()));
        registration.addCraftingStation(MOB_GRINDER_TYPE, terminal);
        registration.addCraftingStation(MOB_GRINDER_TYPE, terminalBlock);
        registration.addCraftingStation(MOB_GRINDER_TYPE, new ItemStack(ModItems.MOB_GRIND_MODULE.get()));
        registration.addCraftingStation(ROBOTIC_ASSEMBLY_TYPE, new ItemStack(ModItems.ROBOTIC_CONSTRUCTOR_WORKSTATION_ITEM.get()));

        // Basic Crusher & Induction Crusher
        ItemStack basicCrusher = new ItemStack(ModItems.BASIC_CRUSHER_BLOCK_ITEM.get());
        ItemStack inductionCrusher = new ItemStack(ModItems.INDUCTION_CRUSHER_BLOCK_ITEM.get());
        registration.addCraftingStation(CRUSHING_TYPE, basicCrusher);
        registration.addCraftingStation(CRUSHING_TYPE, inductionCrusher);

        // Phase 2 Tiered Processing Machines (all 4 tiers per category)
        for (MachineTier tier : MachineTier.values()) {
            registration.addCraftingStation(ALLOY_SMELTING_TYPE, new ItemStack(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.ALLOY_SMELTER).get(tier).get()));
            registration.addCraftingStation(LIQUID_MIXING_TYPE, new ItemStack(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.LIQUID_MIXER).get(tier).get()));
            registration.addCraftingStation(CENTRIFUGING_TYPE, new ItemStack(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.CENTRIFUGE).get(tier).get()));
            registration.addCraftingStation(CRYSTALLIZING_TYPE, new ItemStack(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.CRYSTALLIZER).get(tier).get()));
            registration.addCraftingStation(SLICING_TYPE, new ItemStack(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.SLICER).get(tier).get()));
            registration.addCraftingStation(ELECTROLYZING_TYPE, new ItemStack(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.ELECTROLYZER).get(tier).get()));
            registration.addCraftingStation(DISTILLING_TYPE, new ItemStack(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.DISTILLATION_REFINERY).get(tier).get()));
        }
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        // Integrated 3x3 crafting grid transfer handler:
        // Recipe slots: 45..53 (count: 9)
        // Player inventory slots: 55..90 (count: 36: 27 main inventory + 9 hotbar)
        registration.addRecipeTransferHandler(
                TerminalMenu.class,
                ModMenuTypes.TERMINAL_MENU.get(),
                RecipeTypes.CRAFTING,
                TerminalMenu.CRAFTING_GRID_SLOT_START,
                TerminalMenu.CRAFTING_GRID_SLOT_COUNT,
                TerminalMenu.PLAYER_INVENTORY_SLOT_START,
                TerminalMenu.PLAYER_INVENTORY_SLOT_COUNT
        );

        // Phase 2 Tiered Processing Machine '+' Transfer Handlers
        registration.addRecipeTransferHandler(AlloySmelterMenu.class, ModMenuTypes.ALLOY_SMELTER_MENU.get(),
                ALLOY_SMELTING_TYPE, AlloySmelterMenu.INPUT_START, AlloySmelterMenu.INPUT_COUNT, AlloySmelterMenu.INV_START, 36);
        registration.addRecipeTransferHandler(LiquidMixerMenu.class, ModMenuTypes.LIQUID_MIXER_MENU.get(),
                LIQUID_MIXING_TYPE, LiquidMixerMenu.INPUT_START, LiquidMixerMenu.INPUT_COUNT, LiquidMixerMenu.INV_START, 36);
        registration.addRecipeTransferHandler(CentrifugeMenu.class, ModMenuTypes.CENTRIFUGE_MENU.get(),
                CENTRIFUGING_TYPE, CentrifugeMenu.INPUT_START, CentrifugeMenu.INPUT_COUNT, CentrifugeMenu.INV_START, 36);
        registration.addRecipeTransferHandler(CrystallizerMenu.class, ModMenuTypes.CRYSTALLIZER_MENU.get(),
                CRYSTALLIZING_TYPE, CrystallizerMenu.INPUT_START, CrystallizerMenu.INPUT_COUNT, CrystallizerMenu.INV_START, 36);
        registration.addRecipeTransferHandler(SlicerMenu.class, ModMenuTypes.SLICER_MENU.get(),
                SLICING_TYPE, SlicerMenu.INPUT_START, SlicerMenu.INPUT_COUNT, SlicerMenu.INV_START, 36);
        registration.addRecipeTransferHandler(ElectrolyzerMenu.class, ModMenuTypes.ELECTROLYZER_MENU.get(),
                ELECTROLYZING_TYPE, ElectrolyzerMenu.INPUT_START, ElectrolyzerMenu.INPUT_COUNT, ElectrolyzerMenu.INV_START, 36);
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registerTerminalHandlers(registration, (Class) TerminalScreen.class);
        registerTerminalHandlers(registration, com.cosmicchew.terminalmod.client.HandheldTerminalScreen.class);
        registerTerminalHandlers(registration, com.cosmicchew.terminalmod.client.MekSuitTerminalScreen.class);
    }

    private <M extends TerminalMenu, S extends TerminalScreen<M>> void registerTerminalHandlers(
            IGuiHandlerRegistration registration, Class<S> screenClass) {
        // Extra GUI Areas, Hovered Storage Items, and Dynamic Recipe Click Areas
        registration.addGuiContainerHandler(screenClass, new IGuiContainerHandler<S>() {
            @Override
            public Collection<IGuiClickableArea> getGuiClickableAreas(S screen, double guiMouseX, double guiMouseY) {
                List<IGuiClickableArea> areas = new ArrayList<>();
                int offsetY = (screen.getMenu().getTerminalHeight().getRows() - 4) * 18;
                areas.add(IGuiClickableArea.createBasic(130, 122 + offsetY, 18, 18, RecipeTypes.CRAFTING));
                return areas;
            }

            @Override
            public List<Rect2i> getGuiExtraAreas(S screen) {
                List<Rect2i> areas = new ArrayList<>();
                int left = screen.getScreenLeftPos();
                int top = screen.getScreenTopPos();

                // External Left Tab Strip (Upgrades, Trading Hall, Farm, Ranching, Sort, JEI Sync, Mek Rail tab)
                areas.add(new Rect2i(left - TerminalScreen.SIDE_TAB_WIDTH, top + 20, TerminalScreen.SIDE_TAB_WIDTH,
                        screen.getMenu().isMekSuitTerminal() ? 170 : 148));

                // AIO Mek Suit Modular Adjustment Rail (exclusively when opened via Mek Suit Terminal)
                if (screen.isMekSuitRailVisible()) {
                    areas.add(screen.getMekSuitRailBounds());
                }

                // External Right Tab Strip (Workstations toggle + Height toggle)
                areas.add(new Rect2i(left + TerminalScreen.CHASSIS_WIDTH, top + 20, TerminalScreen.SIDE_TAB_WIDTH, 48));

                // Expanded Left Panel chassis (220px wide) so JEI never covers active left panels
                if (screen.getMenu().getActiveLeftPanel() != LeftPanel.NONE) {
                    areas.add(new Rect2i(screen.getLeftPanelX(), top, TerminalScreen.SIDE_PANEL_WIDTH, screen.getMenu().getTerminalHeight().getScreenHeight()));
                }

                // Expanded Workstation Side Panel chassis (220px wide) so JEI never covers workstations, dashboard, or ranching
                if (screen.getMenu().isWorkstationPanelOpen() || screen.getMenu().getActiveLeftPanel() == LeftPanel.RANCHING) {
                    areas.add(new Rect2i(screen.getRightPanelX(), top, TerminalScreen.SIDE_PANEL_WIDTH, screen.getMenu().getTerminalHeight().getScreenHeight()));
                }

                return areas;
            }

            @Override
            public Optional<? extends IClickableIngredient<?>> getClickableIngredientUnderMouse(
                    IClickableIngredientFactory factory, S screen, double mouseX, double mouseY) {
                Optional<ItemStack> itemOpt = screen.getHoveredStorageItem(mouseX, mouseY);
                if (itemOpt.isPresent()) {
                    Rect2i area = screen.getHoveredStorageSlotArea(mouseX, mouseY);
                    return factory.createBuilder(itemOpt.get()).buildWithArea(area);
                }
                return Optional.empty();
            }
        });

        // 3. Ghost Ingredient Handler: Drag and drop ANY item from JEI into Autocrafting Target slot
        registration.addGhostIngredientHandler(screenClass, new IGhostIngredientHandler<S>() {
            @Override
            public <I> List<Target<I>> getTargetsTyped(S screen, ITypedIngredient<I> ingredient, boolean doStart) {
                List<Target<I>> targets = new ArrayList<>();
                if (screen.getMenu().getActiveModule() == ModuleType.AUTOCRAFTING) {
                    int panelX = screen.getRightPanelX();
                    int panelY = screen.getScreenTopPos();
                    Rect2i targetSlotArea = new Rect2i(panelX + 100, panelY + 26, 20, 20);

                    targets.add(new Target<I>() {
                        @Override
                        public Rect2i getArea() {
                            return targetSlotArea;
                        }

                        @Override
                        public void accept(I ingredientObj) {
                            ingredient.getItemStack().ifPresent(screen::setAutocraftTargetFromJEI);
                        }
                    });
                }
                return targets;
            }

            @Override
            public void onComplete() {}
        });

        // Basic Crusher & Induction Crusher Progress Arrow Recipe Click Area
        registration.addRecipeClickArea(BasicCrusherScreen.class, 119, 34, 24, 16, CRUSHING_TYPE);
        registration.addRecipeClickArea(com.cosmicchew.terminalmod.client.InductionCrusherScreen.class, 119, 34, 24, 16, CRUSHING_TYPE);

        // Phase 2 Tiered Processing Machine Progress Arrow Recipe Click Areas
        registration.addRecipeClickArea(AlloySmelterScreen.class, 100, 35, 24, 16, ALLOY_SMELTING_TYPE);
        registration.addRecipeClickArea(LiquidMixerScreen.class, 88, 35, 24, 16, LIQUID_MIXING_TYPE);
        registration.addRecipeClickArea(CentrifugeScreen.class, 68, 35, 24, 16, CENTRIFUGING_TYPE);
        registration.addRecipeClickArea(CrystallizerScreen.class, 86, 35, 24, 16, CRYSTALLIZING_TYPE);
        registration.addRecipeClickArea(SlicerScreen.class, 82, 35, 24, 16, SLICING_TYPE);
        registration.addRecipeClickArea(ElectrolyzerScreen.class, 68, 35, 24, 16, ELECTROLYZING_TYPE);
        registration.addRecipeClickArea(DistillationRefineryScreen.class, 56, 35, 24, 16, DISTILLING_TYPE);
    }
}
