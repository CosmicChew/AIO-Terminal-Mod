package com.cosmicchew.terminalmod.compat.rei;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.block.MachineType;
import com.cosmicchew.terminalmod.client.TerminalScreen;
import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.item.MobCanisterItem;
import com.cosmicchew.terminalmod.menu.AlloySmelterMenu;
import com.cosmicchew.terminalmod.menu.CentrifugeMenu;
import com.cosmicchew.terminalmod.menu.CrystallizerMenu;
import com.cosmicchew.terminalmod.menu.ElectrolyzerMenu;
import com.cosmicchew.terminalmod.menu.LeftPanel;
import com.cosmicchew.terminalmod.menu.LiquidMixerMenu;
import com.cosmicchew.terminalmod.menu.SlicerMenu;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import com.cosmicchew.terminalmod.mobgrind.DynamicMobCatalog;
import com.cosmicchew.terminalmod.network.TerminalReiTransferPayload;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.client.registry.screen.ExclusionZones;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandler;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandlerRegistry;
import me.shedaniel.rei.api.client.registry.transfer.simple.SimpleTransferHandler;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.type.VanillaEntryTypes;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.forge.REIPluginClient;
import me.shedaniel.rei.plugin.common.BuiltinPlugin;
import me.shedaniel.rei.plugin.common.displays.DefaultInformationDisplay;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@REIPluginClient
public class TerminalReiClientPlugin implements REIClientPlugin {

    @Override
    public void registerCategories(CategoryRegistry registry) {
        registry.add(
                new TerminalReiCategory(TerminalReiCommonPlugin.CRUSHING, "rei.category.aioterminalmod.crushing", ModItems.BASIC_CRUSHER_BLOCK_ITEM.get(), true),
                new TerminalReiCategory(TerminalReiCommonPlugin.ALLOY_SMELTING, "rei.category.aioterminalmod.alloy_smelting", ModItems.TIERED_MACHINE_ITEMS.get(MachineType.ALLOY_SMELTER).get(MachineTier.BASIC).get(), false),
                new TerminalReiCategory(TerminalReiCommonPlugin.LIQUID_MIXING, "rei.category.aioterminalmod.liquid_mixing", ModItems.TIERED_MACHINE_ITEMS.get(MachineType.LIQUID_MIXER).get(MachineTier.BASIC).get(), false),
                new TerminalReiCategory(TerminalReiCommonPlugin.CENTRIFUGING, "rei.category.aioterminalmod.centrifuging", ModItems.TIERED_MACHINE_ITEMS.get(MachineType.CENTRIFUGE).get(MachineTier.BASIC).get(), false),
                new TerminalReiCategory(TerminalReiCommonPlugin.CRYSTALLIZING, "rei.category.aioterminalmod.crystallizing", ModItems.TIERED_MACHINE_ITEMS.get(MachineType.CRYSTALLIZER).get(MachineTier.BASIC).get(), false),
                new TerminalReiCategory(TerminalReiCommonPlugin.SLICING, "rei.category.aioterminalmod.slicing", ModItems.TIERED_MACHINE_ITEMS.get(MachineType.SLICER).get(MachineTier.BASIC).get(), false),
                new TerminalReiCategory(TerminalReiCommonPlugin.ELECTROLYZING, "rei.category.aioterminalmod.electrolyzing", ModItems.TIERED_MACHINE_ITEMS.get(MachineType.ELECTROLYZER).get(MachineTier.BASIC).get(), false),
                new TerminalReiCategory(TerminalReiCommonPlugin.DISTILLING, "rei.category.aioterminalmod.distilling", ModItems.TIERED_MACHINE_ITEMS.get(MachineType.DISTILLATION_REFINERY).get(MachineTier.BASIC).get(), false),
                new TerminalReiCategory(TerminalReiCommonPlugin.ROBOTIC_ASSEMBLY, "rei.category.aioterminalmod.robotic_assembly", ModItems.ROBOTIC_CONSTRUCTOR_WORKSTATION_ITEM.get(), false),
                new TerminalReiCategory(TerminalReiCommonPlugin.ESSENCE_CHAMBER, "rei.category.aioterminalmod.essence_chamber", ModItems.ESSENCE_CHAMBER_BLOCK_ITEM.get(), false),
                new TerminalReiCategory(TerminalReiCommonPlugin.COMPRESSION_MACHINE, "rei.category.aioterminalmod.compression_machine", ModItems.COMPRESSION_MACHINE_BLOCK_ITEM.get(), false),
                new TerminalReiCategory(TerminalReiCommonPlugin.MOB_GRINDER, "rei.category.aioterminalmod.mob_grinder", ModItems.MOB_GRIND_MODULE.get(), false)
        );

        EntryStack<ItemStack> terminal = EntryStacks.of(ModItems.TERMINAL.get());
        EntryStack<ItemStack> terminalBlock = EntryStacks.of(ModItems.TERMINAL_BLOCK_ITEM.get());
        registry.addWorkstations(BuiltinPlugin.CRAFTING, terminal, terminalBlock);
        registry.addWorkstations(BuiltinPlugin.SMELTING, terminal, terminalBlock);
        registry.addWorkstations(BuiltinPlugin.BREWING, terminal, terminalBlock);
        registry.addWorkstations(BuiltinPlugin.STONE_CUTTING, terminal, terminalBlock);
        registry.addWorkstations(BuiltinPlugin.ANVIL, terminal, terminalBlock);

        registry.addWorkstations(TerminalReiCommonPlugin.CRUSHING,
                EntryStacks.of(ModItems.BASIC_CRUSHER_BLOCK_ITEM.get()),
                EntryStacks.of(ModItems.INDUCTION_CRUSHER_BLOCK_ITEM.get()));
        registry.addWorkstations(TerminalReiCommonPlugin.ROBOTIC_ASSEMBLY,
                EntryStacks.of(ModItems.ROBOTIC_CONSTRUCTOR_WORKSTATION_ITEM.get()));
        registry.addWorkstations(TerminalReiCommonPlugin.ESSENCE_CHAMBER,
                EntryStacks.of(ModItems.ESSENCE_CHAMBER_BLOCK_ITEM.get()));
        registry.addWorkstations(TerminalReiCommonPlugin.COMPRESSION_MACHINE,
                EntryStacks.of(ModItems.COMPRESSION_MACHINE_BLOCK_ITEM.get()));
        registry.addWorkstations(TerminalReiCommonPlugin.MOB_GRINDER,
                terminal, terminalBlock, EntryStacks.of(ModItems.MOB_GRIND_MODULE.get()));

        for (MachineTier tier : MachineTier.values()) {
            registry.addWorkstations(TerminalReiCommonPlugin.ALLOY_SMELTING,
                    EntryStacks.of(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.ALLOY_SMELTER).get(tier).get()));
            registry.addWorkstations(TerminalReiCommonPlugin.LIQUID_MIXING,
                    EntryStacks.of(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.LIQUID_MIXER).get(tier).get()));
            registry.addWorkstations(TerminalReiCommonPlugin.CENTRIFUGING,
                    EntryStacks.of(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.CENTRIFUGE).get(tier).get()));
            registry.addWorkstations(TerminalReiCommonPlugin.CRYSTALLIZING,
                    EntryStacks.of(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.CRYSTALLIZER).get(tier).get()));
            registry.addWorkstations(TerminalReiCommonPlugin.SLICING,
                    EntryStacks.of(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.SLICER).get(tier).get()));
            registry.addWorkstations(TerminalReiCommonPlugin.ELECTROLYZING,
                    EntryStacks.of(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.ELECTROLYZER).get(tier).get()));
            registry.addWorkstations(TerminalReiCommonPlugin.DISTILLING,
                    EntryStacks.of(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.DISTILLATION_REFINERY).get(tier).get()));
        }
    }

    @Override
    public void registerDisplays(DisplayRegistry registry) {
        int xpCost = ServerConfig.getEssenceChamberXpCost();
        int rechargeCost = ServerConfig.getMobCanisterRechargeEssenceCost();
        ItemStack emptyCanister = new ItemStack(ModItems.EMPTY_CANISTER.get(), 1);

        for (var entry : DynamicMobCatalog.getCatalogEntries()) {
            ItemStack ess64 = entry.essenceStack().copyWithCount(64);
            ItemStack drop10 = new ItemStack(entry.signatureDrop(), 10);
            registry.add(new TerminalReiDisplay(
                    TerminalReiCommonPlugin.ESSENCE_CHAMBER,
                    List.of(EntryIngredients.of(ess64), EntryIngredients.of(drop10)),
                    List.of(EntryIngredients.of(entry.coreStack().copy())),
                    Optional.empty(),
                    40, xpCost, entry.displayName()
            ));

            registry.add(new TerminalReiDisplay(
                    TerminalReiCommonPlugin.COMPRESSION_MACHINE,
                    List.of(EntryIngredients.of(entry.coreStack().copy()), EntryIngredients.of(emptyCanister.copy())),
                    List.of(EntryIngredients.of(entry.canisterStack().copy())),
                    Optional.empty(),
                    40, 0, "Seal Canister"
            ));

            ItemStack damagedCanister = entry.canisterStack().copy();
            MobCanisterItem.setDamageUsed(damagedCanister, entry.maxDurability());
            registry.add(new TerminalReiDisplay(
                    TerminalReiCommonPlugin.COMPRESSION_MACHINE,
                    List.of(EntryIngredients.of(entry.essenceStack().copyWithCount(rechargeCost)), EntryIngredients.of(damagedCanister)),
                    List.of(EntryIngredients.of(entry.canisterStack().copy())),
                    Optional.empty(),
                    40, 0, "Recharge"
            ));

            registry.add(new TerminalReiDisplay(
                    TerminalReiCommonPlugin.MOB_GRINDER,
                    List.of(EntryIngredients.of(entry.canisterStack().copy())),
                    List.of(EntryIngredients.of(new ItemStack(entry.signatureDrop(), 1)), EntryIngredients.of(entry.essenceStack().copy())),
                    Optional.empty(),
                    20, 0, entry.displayName() + " (" + entry.tierLabel() + ")"
            ));
        }

        DefaultInformationDisplay info = DefaultInformationDisplay.createFromEntries(
                EntryIngredients.ofItemStacks(List.of(
                        new ItemStack(ModItems.MEK_SOLAR_MODULE.get()),
                        new ItemStack(ModItems.MEK_NUCLEAR_MODULE.get()),
                        new ItemStack(ModItems.AIO_WORKBENCH.get())
                )),
                Component.literal("AIO Mek Suit & Workbench")
        );
        info.line(Component.literal(
                "Dock any AIO Mek Suit piece in an AIO Workbench to install Charge Tier Upgrades and Modular Cards. All stored FE, modules, enchantments, and names are preserved."
        ));
        registry.add(info);
    }

    @Override
    public void registerTransferHandlers(TransferHandlerRegistry registry) {
        // Custom server-authoritative '+' transfer for the AIO Terminal 3x3 crafting grid
        registry.register(new TransferHandler() {
            @Override
            public ApplicabilityResult checkApplicable(Context context) {
                if (!(context.getMenu() instanceof TerminalMenu)) {
                    return ApplicabilityResult.createNotApplicable();
                }
                if (!BuiltinPlugin.CRAFTING.equals(context.getDisplay().getCategoryIdentifier())) {
                    return ApplicabilityResult.createNotApplicable();
                }
                return ApplicabilityResult.createApplicable();
            }

            @Override
            public Result handle(Context context) {
                if (!(context.getMenu() instanceof TerminalMenu menu)) {
                    return Result.createNotApplicable();
                }
                Display display = context.getDisplay();
                List<EntryIngredient> inputs = display.getInputEntries();
                List<List<ItemStack>> slotCandidates = new ArrayList<>(TerminalMenu.CRAFTING_GRID_SLOT_COUNT);

                // Build a simulated available-item pool from synced AIO Terminal drives + player inventory + current grid
                List<ItemStack> availablePool = new ArrayList<>();
                for (TerminalMenu.StoredEntry entry : menu.getActiveEntries()) {
                    if (!entry.isFluid && entry.count > 0 && !entry.itemPrototype.isEmpty()) {
                        int capped = (int) Math.min(entry.count, 4096L);
                        availablePool.add(entry.itemPrototype.copyWithCount(capped));
                    }
                }
                var player = context.getMinecraft().player;
                if (player != null) {
                    var inv = player.getInventory();
                    for (int s = 0; s < inv.getContainerSize(); s++) {
                        ItemStack st = inv.getItem(s);
                        if (!st.isEmpty()) {
                            availablePool.add(st.copy());
                        }
                    }
                }
                for (int g = 0; g < TerminalMenu.CRAFTING_GRID_SLOT_COUNT; g++) {
                    ItemStack st = menu.getSlot(TerminalMenu.CRAFTING_GRID_SLOT_START + g).getItem();
                    if (!st.isEmpty()) {
                        availablePool.add(st.copy());
                    }
                }

                List<EntryIngredient> missing = new ArrayList<>();
                for (int i = 0; i < TerminalMenu.CRAFTING_GRID_SLOT_COUNT; i++) {
                    List<ItemStack> cands = new ArrayList<>();
                    if (i < inputs.size() && !inputs.get(i).isEmpty()) {
                        for (EntryStack<?> es : inputs.get(i)) {
                            if (es.getType() == VanillaEntryTypes.ITEM) {
                                ItemStack st = es.castValue();
                                if (!st.isEmpty()) {
                                    cands.add(st.copyWithCount(1));
                                    if (cands.size() >= TerminalReiTransferPayload.MAX_CANDIDATES) break;
                                }
                            }
                        }
                        if (!cands.isEmpty() && !consumeOneFromPool(availablePool, cands)) {
                            missing.add(inputs.get(i));
                        }
                    }
                    slotCandidates.add(cands);
                }

                if (!missing.isEmpty()) {
                    return Result.createFailed(Component.translatable("rei.error.aioterminalmod.missing_ingredients"))
                            .tooltipMissing(missing);
                }

                if (context.isActuallyCrafting()) {
                    ClientPacketDistributor.sendToServer(new TerminalReiTransferPayload(
                            menu.containerId,
                            display.getDisplayLocation(),
                            slotCandidates,
                            context.isStackedCrafting()
                    ));
                }
                return Result.createSuccessful();
            }

            private static boolean consumeOneFromPool(List<ItemStack> pool, List<ItemStack> candidates) {
                for (ItemStack cand : candidates) {
                    for (ItemStack avail : pool) {
                        if (!avail.isEmpty() && ItemStack.isSameItemSameComponents(avail, cand)) {
                            avail.shrink(1);
                            return true;
                        }
                    }
                }
                return false;
            }
        });

        registry.register(SimpleTransferHandler.create(AlloySmelterMenu.class, TerminalReiCommonPlugin.ALLOY_SMELTING,
                new SimpleTransferHandler.IntRange(AlloySmelterMenu.INPUT_START, AlloySmelterMenu.INPUT_START + AlloySmelterMenu.INPUT_COUNT)));
        registry.register(SimpleTransferHandler.create(LiquidMixerMenu.class, TerminalReiCommonPlugin.LIQUID_MIXING,
                new SimpleTransferHandler.IntRange(LiquidMixerMenu.INPUT_START, LiquidMixerMenu.INPUT_START + LiquidMixerMenu.INPUT_COUNT)));
        registry.register(SimpleTransferHandler.create(CentrifugeMenu.class, TerminalReiCommonPlugin.CENTRIFUGING,
                new SimpleTransferHandler.IntRange(CentrifugeMenu.INPUT_START, CentrifugeMenu.INPUT_START + CentrifugeMenu.INPUT_COUNT)));
        registry.register(SimpleTransferHandler.create(CrystallizerMenu.class, TerminalReiCommonPlugin.CRYSTALLIZING,
                new SimpleTransferHandler.IntRange(CrystallizerMenu.INPUT_START, CrystallizerMenu.INPUT_START + CrystallizerMenu.INPUT_COUNT)));
        registry.register(SimpleTransferHandler.create(SlicerMenu.class, TerminalReiCommonPlugin.SLICING,
                new SimpleTransferHandler.IntRange(SlicerMenu.INPUT_START, SlicerMenu.INPUT_START + SlicerMenu.INPUT_COUNT)));
        registry.register(SimpleTransferHandler.create(ElectrolyzerMenu.class, TerminalReiCommonPlugin.ELECTROLYZING,
                new SimpleTransferHandler.IntRange(ElectrolyzerMenu.INPUT_START, ElectrolyzerMenu.INPUT_START + ElectrolyzerMenu.INPUT_COUNT)));
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void registerExclusionZones(ExclusionZones zones) {
        registerTerminalExclusionZones(zones, (Class) TerminalScreen.class);
        registerTerminalExclusionZones(zones, com.cosmicchew.terminalmod.client.HandheldTerminalScreen.class);
        registerTerminalExclusionZones(zones, com.cosmicchew.terminalmod.client.MekSuitTerminalScreen.class);
    }

    private <M extends TerminalMenu, S extends TerminalScreen<M>> void registerTerminalExclusionZones(
            ExclusionZones zones, Class<S> screenClass) {
        zones.register(screenClass, screen -> {
            List<Rectangle> rects = new ArrayList<>();
            int left = screen.getScreenLeftPos();
            int top = screen.getScreenTopPos();

            rects.add(new Rectangle(left - TerminalScreen.SIDE_TAB_WIDTH, top + 20,
                    TerminalScreen.SIDE_TAB_WIDTH, screen.getMenu().isMekSuitTerminal() ? 170 : 148));

            if (screen.isMekSuitRailVisible()) {
                Rect2i r = screen.getMekSuitRailBounds();
                rects.add(new Rectangle(r.getX(), r.getY(), r.getWidth(), r.getHeight()));
            }

            rects.add(new Rectangle(left + TerminalScreen.CHASSIS_WIDTH, top + 20, TerminalScreen.SIDE_TAB_WIDTH, 48));

            if (screen.getMenu().getActiveLeftPanel() != LeftPanel.NONE) {
                rects.add(new Rectangle(screen.getLeftPanelX(), top, TerminalScreen.SIDE_PANEL_WIDTH,
                        screen.getMenu().getTerminalHeight().getScreenHeight()));
            }

            if (screen.getMenu().isWorkstationPanelOpen() || screen.getMenu().getActiveLeftPanel() == LeftPanel.RANCHING) {
                rects.add(new Rectangle(screen.getRightPanelX(), top, TerminalScreen.SIDE_PANEL_WIDTH,
                        screen.getMenu().getTerminalHeight().getScreenHeight()));
            }

            return rects;
        });
    }
}
