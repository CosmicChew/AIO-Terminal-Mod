package com.cosmicchew.terminalmod;

import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModBlocks;
import com.cosmicchew.terminalmod.init.ModCreativeTabs;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.network.OpenTerminalPayload;
import com.cosmicchew.terminalmod.network.TerminalAnvilNamePayload;
import com.cosmicchew.terminalmod.network.TerminalAutocraftCountPayload;
import com.cosmicchew.terminalmod.network.TerminalAutocraftPayload;
import com.cosmicchew.terminalmod.network.TerminalAutocraftSelectPayload;
import com.cosmicchew.terminalmod.network.TerminalClearGridPayload;
import com.cosmicchew.terminalmod.network.TerminalCraftMultiplierPayload;
import com.cosmicchew.terminalmod.network.TerminalEnchantPayload;
import com.cosmicchew.terminalmod.network.TerminalHeightPayload;
import com.cosmicchew.terminalmod.network.TerminalMagnetTogglePayload;
import com.cosmicchew.terminalmod.network.TerminalModulePayload;
import com.cosmicchew.terminalmod.network.TerminalScrollPayload;
import com.cosmicchew.terminalmod.network.TerminalSlotClickPayload;
import com.cosmicchew.terminalmod.network.TerminalStonecutterSelectPayload;
import com.cosmicchew.terminalmod.network.TerminalSyncPayload;
import com.cosmicchew.terminalmod.network.TerminalToggleLeftPanelPayload;
import com.cosmicchew.terminalmod.network.TerminalTradePayload;
import com.cosmicchew.terminalmod.network.TerminalExtractVillagerPayload;
import com.cosmicchew.terminalmod.network.TerminalPiglinBarterPayload;
import com.cosmicchew.terminalmod.network.TerminalSelectStallPayload;
import com.cosmicchew.terminalmod.sync.TerminalSyncTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import com.cosmicchew.terminalmod.item.TerminalItem;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(TerminalMod.MODID)
public class TerminalMod {
    public static final String MODID = "terminalmod";
    public static final Logger LOGGER = LoggerFactory.getLogger(TerminalMod.class);

    public TerminalMod(IEventBus modEventBus, net.neoforged.fml.ModContainer container) {
        LOGGER.info("Initializing Terminal Mod with handheld terminal, 3x3 integrated crafting grid, infinite item & fluid drives, and metadata sanity synchronization...");

        // Enable real NeoForge milk fluid (neoforge:milk / NeoForgeMod.MILK)
        net.neoforged.neoforge.common.NeoForgeMod.enableMilkFluid();

        // Register Server, Client & Common Configurations
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER, com.cosmicchew.terminalmod.config.ServerConfig.SPEC, "terminalmod-server.toml");
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, com.cosmicchew.terminalmod.config.ClientConfig.SPEC, "terminalmod-client.toml");
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, com.cosmicchew.terminalmod.config.CommonConfig.SPEC, "terminalmod-common.toml");

        // Register Deferred Registers
        com.cosmicchew.terminalmod.init.ModFluids.FLUID_TYPES.register(modEventBus);
        com.cosmicchew.terminalmod.init.ModFluids.FLUIDS.register(modEventBus);
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModMenuTypes.MENUS.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);
        com.cosmicchew.terminalmod.init.ModDataComponents.DATA_COMPONENTS.register(modEventBus);
        com.cosmicchew.terminalmod.init.ModLootModifiers.LOOT_MODIFIERS.register(modEventBus);
        com.cosmicchew.terminalmod.init.ModRecipeTypes.RECIPE_TYPES.register(modEventBus);
        com.cosmicchew.terminalmod.init.ModRecipeSerializers.RECIPE_SERIALIZERS.register(modEventBus);

        // Data Generation
        modEventBus.addListener(net.neoforged.neoforge.data.event.GatherDataEvent.Client.class, com.cosmicchew.terminalmod.init.ModRecipes::onGatherData);

        // Register network payloads
        modEventBus.addListener(RegisterPayloadHandlersEvent.class, event -> {
            PayloadRegistrar registrar = event.registrar(MODID);
            registrar.playToServer(OpenTerminalPayload.TYPE, OpenTerminalPayload.STREAM_CODEC, OpenTerminalPayload::handle);
            registrar.playToServer(com.cosmicchew.terminalmod.network.OpenMekTerminalPayload.TYPE, com.cosmicchew.terminalmod.network.OpenMekTerminalPayload.STREAM_CODEC, com.cosmicchew.terminalmod.network.OpenMekTerminalPayload::handle);
            registrar.playToServer(com.cosmicchew.terminalmod.network.MekSuitUpgradeTogglePayload.TYPE, com.cosmicchew.terminalmod.network.MekSuitUpgradeTogglePayload.STREAM_CODEC, com.cosmicchew.terminalmod.network.MekSuitUpgradeTogglePayload::handle);
            registrar.playToServer(com.cosmicchew.terminalmod.network.TriggerSonarPulsePayload.TYPE, com.cosmicchew.terminalmod.network.TriggerSonarPulsePayload.STREAM_CODEC, com.cosmicchew.terminalmod.network.TriggerSonarPulsePayload::handle);
            registrar.playToServer(TerminalScrollPayload.TYPE, TerminalScrollPayload.STREAM_CODEC, TerminalScrollPayload::handle);
            registrar.playToServer(TerminalSlotClickPayload.TYPE, TerminalSlotClickPayload.STREAM_CODEC, TerminalSlotClickPayload::handle);
            registrar.playToServer(TerminalModulePayload.TYPE, TerminalModulePayload.STREAM_CODEC, TerminalModulePayload::handle);
            registrar.playToServer(TerminalAutocraftPayload.TYPE, TerminalAutocraftPayload.STREAM_CODEC, TerminalAutocraftPayload::handle);
            registrar.playToServer(TerminalAutocraftSelectPayload.TYPE, TerminalAutocraftSelectPayload.STREAM_CODEC, TerminalAutocraftSelectPayload::handle);
            registrar.playToServer(TerminalAutocraftCountPayload.TYPE, TerminalAutocraftCountPayload.STREAM_CODEC, TerminalAutocraftCountPayload::handle);
            registrar.playToServer(TerminalStonecutterSelectPayload.TYPE, TerminalStonecutterSelectPayload.STREAM_CODEC, TerminalStonecutterSelectPayload::handle);
            registrar.playToServer(TerminalEnchantPayload.TYPE, TerminalEnchantPayload.STREAM_CODEC, TerminalEnchantPayload::handle);
            registrar.playToServer(TerminalCraftMultiplierPayload.TYPE, TerminalCraftMultiplierPayload.STREAM_CODEC, TerminalCraftMultiplierPayload::handle);
            registrar.playToServer(TerminalClearGridPayload.TYPE, TerminalClearGridPayload.STREAM_CODEC, TerminalClearGridPayload::handle);
            registrar.playToServer(TerminalAnvilNamePayload.TYPE, TerminalAnvilNamePayload.STREAM_CODEC, TerminalAnvilNamePayload::handle);
            registrar.playToServer(TerminalHeightPayload.TYPE, TerminalHeightPayload.STREAM_CODEC, TerminalHeightPayload::handle);
            registrar.playToServer(TerminalMagnetTogglePayload.TYPE, TerminalMagnetTogglePayload.STREAM_CODEC, TerminalMagnetTogglePayload::handle);
            registrar.playToServer(TerminalToggleLeftPanelPayload.TYPE, TerminalToggleLeftPanelPayload.STREAM_CODEC, TerminalToggleLeftPanelPayload::handle);
            registrar.playToServer(TerminalTradePayload.TYPE, TerminalTradePayload.STREAM_CODEC, TerminalTradePayload::handle);
            registrar.playToServer(TerminalExtractVillagerPayload.TYPE, TerminalExtractVillagerPayload.STREAM_CODEC, TerminalExtractVillagerPayload::handle);
            registrar.playToServer(TerminalSelectStallPayload.TYPE, TerminalSelectStallPayload.STREAM_CODEC, TerminalSelectStallPayload::handle);
            registrar.playToServer(TerminalPiglinBarterPayload.TYPE, TerminalPiglinBarterPayload.STREAM_CODEC, TerminalPiglinBarterPayload::handle);
            registrar.playToServer(com.cosmicchew.terminalmod.network.TerminalSelectFarmPayload.TYPE, com.cosmicchew.terminalmod.network.TerminalSelectFarmPayload.STREAM_CODEC, com.cosmicchew.terminalmod.network.TerminalSelectFarmPayload::handle);
            registrar.playToServer(com.cosmicchew.terminalmod.network.TerminalExtractChipPayload.TYPE, com.cosmicchew.terminalmod.network.TerminalExtractChipPayload.STREAM_CODEC, com.cosmicchew.terminalmod.network.TerminalExtractChipPayload::handle);
            registrar.playToServer(com.cosmicchew.terminalmod.network.PipeConfigPayload.TYPE, com.cosmicchew.terminalmod.network.PipeConfigPayload.STREAM_CODEC, com.cosmicchew.terminalmod.network.PipeConfigPayload::handle);
            registrar.playToServer(com.cosmicchew.terminalmod.network.UniversalCableConfigPayload.TYPE, com.cosmicchew.terminalmod.network.UniversalCableConfigPayload.STREAM_CODEC, com.cosmicchew.terminalmod.network.UniversalCableConfigPayload::handle);
            registrar.playToServer(com.cosmicchew.terminalmod.network.DiskWorkbenchActionPayload.TYPE, com.cosmicchew.terminalmod.network.DiskWorkbenchActionPayload.STREAM_CODEC, com.cosmicchew.terminalmod.network.DiskWorkbenchActionPayload::handle);
            registrar.playToServer(com.cosmicchew.terminalmod.network.TerminalGlobalTagBlockPayload.TYPE, com.cosmicchew.terminalmod.network.TerminalGlobalTagBlockPayload.STREAM_CODEC, com.cosmicchew.terminalmod.network.TerminalGlobalTagBlockPayload::handle);
            registrar.playToServer(com.cosmicchew.terminalmod.network.DriveBayPriorityPayload.TYPE, com.cosmicchew.terminalmod.network.DriveBayPriorityPayload.STREAM_CODEC, com.cosmicchew.terminalmod.network.DriveBayPriorityPayload::handle);
            registrar.playToServer(com.cosmicchew.terminalmod.network.TerminalSecurityActionPayload.TYPE, com.cosmicchew.terminalmod.network.TerminalSecurityActionPayload.STREAM_CODEC, com.cosmicchew.terminalmod.network.TerminalSecurityActionPayload::handle);
            registrar.playToServer(com.cosmicchew.terminalmod.network.EssenceChamberCraftPayload.TYPE, com.cosmicchew.terminalmod.network.EssenceChamberCraftPayload.STREAM_CODEC, com.cosmicchew.terminalmod.network.EssenceChamberCraftPayload::handle);
            registrar.playToClient(TerminalSyncPayload.TYPE, TerminalSyncPayload.STREAM_CODEC, TerminalSyncPayload::handle);
            registrar.playToClient(com.cosmicchew.terminalmod.network.SonarPulseResultPayload.TYPE, com.cosmicchew.terminalmod.network.SonarPulseResultPayload.STREAM_CODEC, com.cosmicchew.terminalmod.network.SonarPulseResultPayload::handle);
        });

        // Register capabilities
        modEventBus.addListener(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent.class, event -> {
            // Terminal Block Capabilities (Energy, Fluid, Item)
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                    ModBlockEntities.TERMINAL_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK,
                    ModBlockEntities.TERMINAL_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                    ModBlockEntities.TERMINAL_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                    ModBlockEntities.DRIVE_BAY_BLOCK_ENTITY.get(),
                    (be, side) -> null
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                    ModBlockEntities.DRIVE_BAY_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );

            // Handheld Terminal Energy Capability
            java.util.List<net.minecraft.world.item.Item> terminalItems = new java.util.ArrayList<>();
            terminalItems.add(ModItems.TERMINAL.get());
            terminalItems.add(ModItems.CREATIVE_HANDHELD_TERMINAL.get());
            for (var colTerm : ModItems.COLORED_TERMINALS.values()) {
                terminalItems.add(colTerm.get());
            }

            for (net.minecraft.world.item.Item item : terminalItems) {
                event.registerItem(
                        net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM,
                        (stack, ctx) -> item instanceof TerminalItem term ? term.getEnergyHandler(ctx) : null,
                        item
                );
            }

            // Power Bank Drive Energy Capability
            for (var powerDrive : ModItems.ALL_POWER_DRIVES) {
                event.registerItem(
                        net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM,
                        (stack, ctx) -> powerDrive.get().getEnergyHandler(ctx),
                        powerDrive.get()
                );
            }

            // Tiered Powered Mining Drills Energy Capability
            for (var drill : ModItems.MINING_DRILLS.values()) {
                event.registerItem(
                        net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM,
                        (stack, ctx) -> drill.get().getEnergyHandler(ctx),
                        drill.get()
                );
            }

            // Phase 4 AIO Mek Suit Energy Capability
            for (var mekArmor : ModItems.ALL_MEK_ARMOR) {
                event.registerItem(
                        net.neoforged.neoforge.capabilities.Capabilities.Energy.ITEM,
                        (stack, ctx) -> mekArmor.get().getEnergyHandler(ctx),
                        mekArmor.get()
                );
            }

            // Logistics Block Capabilities
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK,
                    ModBlockEntities.FLUID_TANK_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK,
                    ModBlockEntities.FLUID_PIPE_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                    ModBlockEntities.ITEM_PIPE_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );

            // Solid-Fuel Generator Capabilities
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                    ModBlockEntities.SOLID_GENERATOR_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                    ModBlockEntities.SOLID_GENERATOR_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );

            // Fluid Generator Capabilities
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                    ModBlockEntities.FLUID_GENERATOR_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK,
                    ModBlockEntities.FLUID_GENERATOR_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );

            // Power Cable Capabilities
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                    ModBlockEntities.POWER_CABLE_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );

            // Universal Cable Capabilities (Energy, Fluid, Item)
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                    ModBlockEntities.UNIVERSAL_CABLE_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK,
                    ModBlockEntities.UNIVERSAL_CABLE_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                    ModBlockEntities.UNIVERSAL_CABLE_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );

            // Energy Cell Capabilities
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                    ModBlockEntities.ENERGY_CELL_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                    ModBlockEntities.CREATIVE_ENERGY_CELL_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );

            // Tank Valve Capabilities
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK,
                    ModBlockEntities.TANK_VALVE_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                    ModBlockEntities.TANK_VALVE_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );

            // Basic Crusher Capabilities (Item, Fluid)
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                    ModBlockEntities.BASIC_CRUSHER_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK,
                    ModBlockEntities.BASIC_CRUSHER_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );

            // Induction Crusher Capabilities (Energy, Fluid, Item)
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                    ModBlockEntities.INDUCTION_CRUSHER_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK,
                    ModBlockEntities.INDUCTION_CRUSHER_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                    ModBlockEntities.INDUCTION_CRUSHER_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );

            // Tiered Processing Machine Capabilities (Energy, Item, Fluid)
            for (var machineBeType : java.util.List.of(
                    ModBlockEntities.ALLOY_SMELTER_BLOCK_ENTITY.get(),
                    ModBlockEntities.LIQUID_MIXER_BLOCK_ENTITY.get(),
                    ModBlockEntities.CENTRIFUGE_BLOCK_ENTITY.get(),
                    ModBlockEntities.CRYSTALLIZER_BLOCK_ENTITY.get(),
                    ModBlockEntities.SLICER_BLOCK_ENTITY.get(),
                    ModBlockEntities.ELECTROLYZER_BLOCK_ENTITY.get(),
                    ModBlockEntities.DISTILLATION_REFINERY_BLOCK_ENTITY.get()
            )) {
                event.registerBlockEntity(
                        net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                        machineBeType,
                        (be, side) -> be.getEnergyHandler(side)
                );
                event.registerBlockEntity(
                        net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                        machineBeType,
                        (be, side) -> be.getItemResourceHandler(side)
                );
                event.registerBlockEntity(
                        net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK,
                        machineBeType,
                        (be, side) -> be.getFluidResourceHandler(side)
                );
            }

            // Phase 3 Power Blocks Capabilities (Solar Panels, Nuclear Reactors, Charge Station Plates)
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                    ModBlockEntities.SOLAR_PANEL_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                    ModBlockEntities.NUCLEAR_REACTOR_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK,
                    ModBlockEntities.NUCLEAR_REACTOR_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                    ModBlockEntities.NUCLEAR_REACTOR_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                    ModBlockEntities.CHARGE_STATION_PLATE_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                    ModBlockEntities.REACTOR_PORT_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK,
                    ModBlockEntities.REACTOR_PORT_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                    ModBlockEntities.REACTOR_PORT_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                    ModBlockEntities.POWER_BANK_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    net.neoforged.neoforge.capabilities.Capabilities.Energy.BLOCK,
                    ModBlockEntities.POWER_BANK_PORT_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
        });

        // Server player tick: background smelting, brewing, magnet & wireless FE charging
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                // Background wireless FE charging to equipped and inventory items
                com.cosmicchew.terminalmod.wireless.WirelessChargingManager.tickPlayer(player);

                for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                    ItemStack stack = player.getInventory().getItem(i);
                    if (stack.getItem() instanceof TerminalItem) {
                        TerminalItem.tickMagnet(player, stack, player.level());
                        if (player.containerMenu instanceof TerminalMenu menu && menu.isMenuOpen()) {
                            continue;
                        }
                        TerminalItem.tickBackgroundProcessing(stack, (ServerLevel) player.level());
                    }
                }
            }
        });

        // Register Brigadier Admin & Diagnostic Command Tree (/terminalmod and /aioterminal)
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.RegisterCommandsEvent.class, event -> {
            com.cosmicchew.terminalmod.command.ModCommands.register(event.getDispatcher(), event.getBuildContext());
        });

        // Network-wide security enforcement + Uncharged Drill block-break guard
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.block.BreakBlockEvent.class, event -> {
            if (event.getLevel() instanceof net.minecraft.world.level.Level level && !level.isClientSide()) {
                net.minecraft.core.BlockPos pos = event.getPos();
                net.minecraft.world.entity.player.Player player = event.getPlayer();
                net.minecraft.world.level.block.state.BlockState state = event.getState();
                if (player != null && !player.getAbilities().instabuild) {
                    ItemStack held = player.getMainHandItem();
                    if (held.getItem() instanceof com.cosmicchew.terminalmod.item.MiningDrillItem
                            && !com.cosmicchew.terminalmod.item.MiningDrillItem.hasPowerToMine(held)) {
                        event.setCanceled(true);
                        player.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Drill out of power! Recharge on a Charge Station Plate.").withStyle(net.minecraft.ChatFormatting.RED));
                        return;
                    }
                }
                if (player != null && com.cosmicchew.terminalmod.security.NetworkSecurityHelper.isTerminalNetworkBlock(state.getBlock())) {
                    if (!com.cosmicchew.terminalmod.security.NetworkSecurityHelper.canBreakNetworkBlock(level, pos, player)) {
                        event.setCanceled(true);
                        com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity terminal = com.cosmicchew.terminalmod.security.NetworkSecurityHelper.getNetworkTerminal(level, pos);
                        String owner = terminal != null && !terminal.getOwnerName().isEmpty() ? terminal.getOwnerName() : "Owner";
                        player.sendOverlayMessage(net.minecraft.network.chat.Component.translatable("gui.terminalmod.security.break_denied", owner).withStyle(net.minecraft.ChatFormatting.RED));
                    }
                }
            }
        });

        // Network-wide security enforcement: prevent unauthorized attachment of automation blocks (hoppers, pipes, etc.) to protected Terminal networks
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent.class, event -> {
            if (event.getLevel() instanceof net.minecraft.world.level.Level level && !level.isClientSide()) {
                if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer player) {
                    net.minecraft.core.BlockPos pos = event.getPos();
                    net.minecraft.world.level.block.state.BlockState placedState = event.getPlacedBlock();
                    if (com.cosmicchew.terminalmod.security.NetworkSecurityHelper.isAutomationBlock(level, pos, placedState)) {
                        for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
                            net.minecraft.core.BlockPos neighborPos = pos.relative(dir);
                            net.minecraft.world.level.block.state.BlockState neighborState = level.getBlockState(neighborPos);
                            if (neighborState.isAir()) continue;

                            if (com.cosmicchew.terminalmod.security.NetworkSecurityHelper.isConduitOrNetworkDevice(level, neighborPos, neighborState.getBlock())
                                     || neighborState.getBlock() instanceof com.cosmicchew.terminalmod.block.TerminalBlock) {
                                if (!com.cosmicchew.terminalmod.security.NetworkSecurityHelper.canAttachAutomation(level, neighborPos, player)) {
                                    event.setCanceled(true);
                                    player.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Access Denied: Cannot attach automation to a protected Terminal network.").withStyle(net.minecraft.ChatFormatting.RED));
                                    break;
                                }
                            }
                        }
                    }
                }
            }
        });

        // Network-wide security enforcement: prevent unauthorized dismantling or rotating with third-party or modded wrenches
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock.class, event -> {
            net.minecraft.world.level.Level level = event.getLevel();
            net.minecraft.core.BlockPos pos = event.getPos();
            net.minecraft.world.level.block.state.BlockState state = level.getBlockState(pos);
            net.minecraft.world.level.block.Block block = state.getBlock();
            net.minecraft.world.entity.player.Player player = event.getEntity();
            if (player == null) return;

            boolean isTerminalBlock = block instanceof com.cosmicchew.terminalmod.block.TerminalBlock;
            boolean isNetworkDevice = com.cosmicchew.terminalmod.security.NetworkSecurityHelper.isTerminalNetworkBlock(block)
                    || com.cosmicchew.terminalmod.security.NetworkSecurityHelper.isConduitOrNetworkDevice(level, pos, block);

            if (isTerminalBlock || isNetworkDevice) {
                net.minecraft.world.item.ItemStack held = event.getItemStack();
                boolean isWrench = com.cosmicchew.terminalmod.security.NetworkSecurityHelper.isWrench(held)
                        || (player.isSecondaryUseActive() && !held.isEmpty() && !(held.getItem() instanceof net.minecraft.world.item.BlockItem) && !(held.getItem() instanceof net.minecraft.world.item.BucketItem));
                if (isWrench) {
                    if (!com.cosmicchew.terminalmod.security.NetworkSecurityHelper.canDismantleOrRotate(level, pos, player)) {
                        event.setCanceled(true);
                        event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
                        if (!level.isClientSide()) {
                            player.sendOverlayMessage(net.minecraft.network.chat.Component.literal("Access Denied: Protected by Terminal Security.").withStyle(net.minecraft.ChatFormatting.RED));
                        }
                    }
                }
            }
        });

        // Register Phase 4 AIO Mek Suit Event Hooks (Damage Shielding, Modular Charging, Breaking Power)
        com.cosmicchew.terminalmod.item.MekSuitEventHandler.register(NeoForge.EVENT_BUS);

        // Start background metadata sanity synchronization engine
        TerminalSyncTask.start();
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, event -> {
            TerminalSyncTask.shutdown();
            com.cosmicchew.terminalmod.network.TriggerSonarPulsePayload.clearCooldowns();
        });

        // Invalidate cached recipe indices on datapack reload and player datapack sync
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.AddServerReloadListenersEvent.class, event -> {
            com.cosmicchew.terminalmod.autocraft.AutocraftEngine.invalidateRecipeIndex();
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.OnDatapackSyncEvent.class, event -> {
            event.sendRecipes(com.cosmicchew.terminalmod.init.ModRecipeTypes.CRUSHING.get());
            event.sendRecipes(com.cosmicchew.terminalmod.init.ModRecipeTypes.ALLOY_SMELTING.get());
            event.sendRecipes(com.cosmicchew.terminalmod.init.ModRecipeTypes.LIQUID_MIXING.get());
            event.sendRecipes(com.cosmicchew.terminalmod.init.ModRecipeTypes.CENTRIFUGING.get());
            event.sendRecipes(com.cosmicchew.terminalmod.init.ModRecipeTypes.CRYSTALLIZING.get());
            event.sendRecipes(com.cosmicchew.terminalmod.init.ModRecipeTypes.SLICING.get());
            event.sendRecipes(com.cosmicchew.terminalmod.init.ModRecipeTypes.ELECTROLYZING.get());
            event.sendRecipes(com.cosmicchew.terminalmod.init.ModRecipeTypes.DISTILLING.get());
            com.cosmicchew.terminalmod.autocraft.AutocraftEngine.invalidateRecipeIndex();
        });

        LOGGER.info("Terminal Mod initialized successfully.");
    }
}
