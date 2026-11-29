package com.cosmicchew.terminalmod.compat.jei;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.client.BasicCrusherScreen;
import com.cosmicchew.terminalmod.client.TerminalScreen;
import com.cosmicchew.terminalmod.init.ModBlocks;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.init.ModRecipeTypes;
import com.cosmicchew.terminalmod.menu.LeftPanel;
import com.cosmicchew.terminalmod.menu.ModuleType;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import com.cosmicchew.terminalmod.recipe.CrushingRecipe;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.builder.IClickableIngredientFactory;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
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

    public static final RecipeType<CrushingRecipe> CRUSHING_TYPE =
            RecipeType.create(TerminalMod.MODID, "crushing", CrushingRecipe.class);

    private static mezz.jei.api.runtime.IJeiRuntime jeiRuntime = null;

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new CrushingRecipeCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        List<CrushingRecipe> recipes = new ArrayList<>();
        try {
            net.minecraft.world.item.crafting.RecipeMap recipeMap = mezz.jei.common.Internal.getClientSyncedRecipes();
            if (recipeMap != null && !recipeMap.values().isEmpty()) {
                recipes.addAll(recipeMap.byType(ModRecipeTypes.CRUSHING.get())
                        .stream()
                        .map(RecipeHolder::value)
                        .toList());
            }
        } catch (Throwable ignored) {}

        if (recipes.isEmpty()) {
            try {
                Minecraft mc = Minecraft.getInstance();
                if (mc.getSingleplayerServer() != null && mc.getSingleplayerServer().getRecipeManager() != null) {
                    recipes.addAll(mc.getSingleplayerServer().getRecipeManager()
                            .getRecipes()
                            .stream()
                            .map(RecipeHolder::value)
                            .filter(CrushingRecipe.class::isInstance)
                            .map(CrushingRecipe.class::cast)
                            .toList());
                }
            } catch (Throwable ignored) {}
        }
        if (!recipes.isEmpty()) {
            registration.addRecipes(CRUSHING_TYPE, recipes);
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

        // Basic Crusher & Induction Crusher
        ItemStack basicCrusher = new ItemStack(ModItems.BASIC_CRUSHER_BLOCK_ITEM.get());
        ItemStack inductionCrusher = new ItemStack(ModItems.INDUCTION_CRUSHER_BLOCK_ITEM.get());
        registration.addCraftingStation(CRUSHING_TYPE, basicCrusher);
        registration.addCraftingStation(CRUSHING_TYPE, inductionCrusher);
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
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        // Extra GUI Areas, Hovered Storage Items, and Dynamic Recipe Click Areas
        registration.addGuiContainerHandler(TerminalScreen.class, new IGuiContainerHandler<TerminalScreen>() {
            @Override
            public Collection<IGuiClickableArea> getGuiClickableAreas(TerminalScreen screen, double guiMouseX, double guiMouseY) {
                List<IGuiClickableArea> areas = new ArrayList<>();
                int offsetY = (screen.getMenu().getTerminalHeight().getRows() - 4) * 18;
                areas.add(IGuiClickableArea.createBasic(130, 122 + offsetY, 18, 18, RecipeTypes.CRAFTING));
                return areas;
            }

            @Override
            public List<Rect2i> getGuiExtraAreas(TerminalScreen screen) {
                List<Rect2i> areas = new ArrayList<>();
                int left = screen.getScreenLeftPos();
                int top = screen.getScreenTopPos();

                // External Left Tab Strip (Upgrades, Trading Hall, Farm, Ranching, Sort, JEI Sync)
                areas.add(new Rect2i(left - TerminalScreen.SIDE_TAB_WIDTH, top + 20, TerminalScreen.SIDE_TAB_WIDTH, 135));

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
                    IClickableIngredientFactory factory, TerminalScreen screen, double mouseX, double mouseY) {
                Optional<ItemStack> itemOpt = screen.getHoveredStorageItem(mouseX, mouseY);
                if (itemOpt.isPresent()) {
                    Rect2i area = screen.getHoveredStorageSlotArea(mouseX, mouseY);
                    return factory.createBuilder(itemOpt.get()).buildWithArea(area);
                }
                return Optional.empty();
            }
        });

        // 3. Ghost Ingredient Handler: Drag and drop ANY item from JEI into Autocrafting Target slot
        registration.addGhostIngredientHandler(TerminalScreen.class, new IGhostIngredientHandler<TerminalScreen>() {
            @Override
            public <I> List<Target<I>> getTargetsTyped(TerminalScreen screen, ITypedIngredient<I> ingredient, boolean doStart) {
                List<Target<I>> targets = new ArrayList<>();
                if (screen.getMenu().getActiveModule() == ModuleType.AUTOCRAFTING) {
                    int panelX = screen.getRightPanelX();
                    int panelY = screen.getScreenTopPos();
                    Rect2i targetSlotArea = new Rect2i(panelX + 98, panelY + 28, 24, 24);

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
    }
}
