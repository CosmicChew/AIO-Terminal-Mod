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

        // Register Server & Client Configurations
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER, com.cosmicchew.terminalmod.config.ServerConfig.SPEC, "terminalmod-server.toml");
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, com.cosmicchew.terminalmod.config.ClientConfig.SPEC, "terminalmod-client.toml");

        // Register Deferred Registers
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModMenuTypes.MENUS.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);
        com.cosmicchew.terminalmod.init.ModDataComponents.DATA_COMPONENTS.register(modEventBus);

        // Data Generation
        modEventBus.addListener(net.neoforged.neoforge.data.event.GatherDataEvent.Client.class, com.cosmicchew.terminalmod.init.ModRecipes::onGatherData);

        // Register network payloads
        modEventBus.addListener(RegisterPayloadHandlersEvent.class, event -> {
            PayloadRegistrar registrar = event.registrar(MODID);
            registrar.playToServer(OpenTerminalPayload.TYPE, OpenTerminalPayload.STREAM_CODEC, OpenTerminalPayload::handle);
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
            registrar.playToClient(TerminalSyncPayload.TYPE, TerminalSyncPayload.STREAM_CODEC, TerminalSyncPayload::handle);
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

            // Handheld Terminal Energy Capability
            java.util.List<net.minecraft.world.item.Item> terminalItems = new java.util.ArrayList<>();
            terminalItems.add(ModItems.TERMINAL.get());
            terminalItems.add(ModItems.CREATIVE_TERMINAL.get());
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

        // Start background metadata sanity synchronization engine
        TerminalSyncTask.start();
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, event -> TerminalSyncTask.shutdown());

        // Invalidate cached recipe indices on datapack reload and player datapack sync
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.AddServerReloadListenersEvent.class, event -> {
            com.cosmicchew.terminalmod.autocraft.AutocraftEngine.invalidateRecipeIndex();
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.OnDatapackSyncEvent.class, event -> {
            com.cosmicchew.terminalmod.autocraft.AutocraftEngine.invalidateRecipeIndex();
        });

        LOGGER.info("Terminal Mod initialized successfully.");
    }
}
