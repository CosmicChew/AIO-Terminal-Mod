package com.cosmicchew.terminalmod;

import com.cosmicchew.terminalmod.autocraft.AutocraftEngine;
import com.cosmicchew.terminalmod.block.TerminalBlock;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import com.cosmicchew.terminalmod.command.ModCommands;
import com.cosmicchew.terminalmod.config.ClientConfig;
import com.cosmicchew.terminalmod.config.CommonConfig;
import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.init.ModAttachments;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModBlocks;
import com.cosmicchew.terminalmod.init.ModCreativeTabs;
import com.cosmicchew.terminalmod.init.ModDataComponents;
import com.cosmicchew.terminalmod.init.ModEffects;
import com.cosmicchew.terminalmod.init.ModEntities;
import com.cosmicchew.terminalmod.init.ModFluids;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.init.ModLootModifiers;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.init.ModRecipeSerializers;
import com.cosmicchew.terminalmod.init.ModRecipeTypes;
import com.cosmicchew.terminalmod.init.ModRecipes;
import com.cosmicchew.terminalmod.item.MekSuitEventHandler;
import com.cosmicchew.terminalmod.item.MiningDrillItem;
import com.cosmicchew.terminalmod.item.TerminalItem;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import com.cosmicchew.terminalmod.network.*;
import com.cosmicchew.terminalmod.security.NetworkSecurityHelper;
import com.cosmicchew.terminalmod.sync.TerminalSyncTask;
import com.cosmicchew.terminalmod.wireless.WirelessChargingManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

@Mod(TerminalMod.MODID)
public class TerminalMod {
    public static final String MODID = "aioterminalmod";
    public static final Logger LOGGER = LoggerFactory.getLogger(TerminalMod.class);

    public TerminalMod(IEventBus modEventBus, ModContainer container) {
        LOGGER.info("Initializing Terminal Mod with handheld terminal, 3x3 integrated crafting grid, infinite item & fluid drives, and metadata sanity synchronization...");

        // Enable real NeoForge milk fluid (neoforge:milk / NeoForgeMod.MILK)
        NeoForgeMod.enableMilkFluid();

        // Register Server, Client & Common Configurations
        container.registerConfig(ModConfig.Type.SERVER, ServerConfig.SPEC, "aioterminalmod-server.toml");
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC, "aioterminalmod-client.toml");
        container.registerConfig(ModConfig.Type.COMMON, CommonConfig.SPEC, "aioterminalmod-common.toml");

        // Register Deferred Registers
        ModFluids.FLUID_TYPES.register(modEventBus);
        ModFluids.FLUIDS.register(modEventBus);
        ModBlocks.BLOCKS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModMenuTypes.MENUS.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);
        ModDataComponents.DATA_COMPONENTS.register(modEventBus);
        ModAttachments.ATTACHMENTS.register(modEventBus);
        ModEffects.MOB_EFFECTS.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModLootModifiers.LOOT_MODIFIERS.register(modEventBus);
        ModRecipeTypes.RECIPE_TYPES.register(modEventBus);
        ModRecipeSerializers.RECIPE_SERIALIZERS.register(modEventBus);
        com.cosmicchew.terminalmod.init.ModSounds.SOUND_EVENTS.register(modEventBus);

        // Backwards-compatible world save remapping: terminalmod:* -> aioterminalmod:*
        modEventBus.addListener(net.neoforged.neoforge.registries.RegisterEvent.class, event -> {
            var key = event.getRegistryKey();
            if (key.equals(net.minecraft.core.registries.Registries.BLOCK)) {
                addLegacyAliases(event, ModBlocks.BLOCKS.getEntries());
            } else if (key.equals(net.minecraft.core.registries.Registries.ITEM)) {
                addLegacyAliases(event, ModItems.ITEMS.getEntries());
            } else if (key.equals(net.minecraft.core.registries.Registries.FLUID)) {
                addLegacyAliases(event, ModFluids.FLUIDS.getEntries());
            } else if (key.equals(net.minecraft.core.registries.Registries.BLOCK_ENTITY_TYPE)) {
                addLegacyAliases(event, ModBlockEntities.BLOCK_ENTITIES.getEntries());
            } else if (key.equals(net.minecraft.core.registries.Registries.ENTITY_TYPE)) {
                addLegacyAliases(event, ModEntities.ENTITY_TYPES.getEntries());
            } else if (key.equals(net.minecraft.core.registries.Registries.DATA_COMPONENT_TYPE)) {
                addLegacyAliases(event, ModDataComponents.DATA_COMPONENTS.getEntries());
            }
        });

        // Register Entity Attributes
        modEventBus.addListener(net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent.class, event -> {
            event.put(ModEntities.AIO_CONSTRUCTOR_ROBOT.get(),
                    com.cosmicchew.terminalmod.entity.AioConstructorRobotEntity.createAttributes().build());
            event.put(ModEntities.HOLOGRAM_DECOY.get(),
                    com.cosmicchew.terminalmod.entity.HologramDecoyEntity.createAttributes().build());
            event.put(ModEntities.AIO_SECURITY_DRONE.get(),
                    com.cosmicchew.terminalmod.entity.AioSecurityDroneEntity.createAttributes().build());
            event.put(ModEntities.MEK_FOLLOWER.get(),
                    com.cosmicchew.terminalmod.entity.MekFollowerEntity.createAttributes().build());
        });

        // Data Generation
        modEventBus.addListener(GatherDataEvent.Client.class, ModRecipes::onGatherData);

        // Read-only legacy 'terminalmod' JAR detection on startup
        modEventBus.addListener(net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent.class, event -> {
            String legacyJar = detectLegacyTerminalModJar();
            if (legacyJar != null) {
                LOGGER.error("[AIO Terminal] Legacy 'terminalmod' JAR detected ({}). Close Minecraft and remove the legacy JAR from your mods folder to avoid duplicate blocks/items.", legacyJar);
            }
        });

        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer sp) {
                String legacyJar = detectLegacyTerminalModJar();
                if (legacyJar != null) {
                    sp.sendSystemMessage(Component.translatable("aioterminalmod.message.legacy_mod_detected", legacyJar)
                            .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
                }
            }
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer sp) {
                com.cosmicchew.terminalmod.item.BodycamServerManager.onPlayerLoggedOut(sp.getUUID());
            }
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, event -> {
            com.cosmicchew.terminalmod.item.BodycamServerManager.onServerStopping();
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post.class, event -> {
            if (event.getEntity() instanceof ServerPlayer victim && !victim.level().isClientSide()) {
                com.cosmicchew.terminalmod.item.BodycamServerManager.recordPvpDamage(
                        victim, event.getSource().getEntity());
            }
        });
        NeoForge.EVENT_BUS.addListener(com.cosmicchew.terminalmod.entity.DeployedUnitTracker::onEntityJoinLevel);
        NeoForge.EVENT_BUS.addListener(com.cosmicchew.terminalmod.entity.DeployedUnitTracker::onEntityLeaveLevel);
        NeoForge.EVENT_BUS.addListener(com.cosmicchew.terminalmod.entity.DeployedUnitTracker::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(com.cosmicchew.terminalmod.entity.DeployedUnitTracker::onPlayerRespawn);
        NeoForge.EVENT_BUS.addListener(com.cosmicchew.terminalmod.entity.DeployedUnitTracker::onPlayerChangedDimension);
        modEventBus.addListener(net.neoforged.fml.event.config.ModConfigEvent.Reloading.class, event -> {
            if (event.getConfig().getSpec() == ServerConfig.SPEC) {
                var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
                if (server != null) {
                    server.execute(() -> {
                        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
                            com.cosmicchew.terminalmod.entity.DeployedUnitTracker.syncToPlayer(sp);
                        }
                    });
                }
            }
        });

        // Register network payloads
        modEventBus.addListener(RegisterPayloadHandlersEvent.class, event -> {
            PayloadRegistrar registrar = event.registrar(MODID);
            registrar.playToServer(OpenTerminalPayload.TYPE, OpenTerminalPayload.STREAM_CODEC, OpenTerminalPayload::handle);
            registrar.playToServer(OpenMekTerminalPayload.TYPE, OpenMekTerminalPayload.STREAM_CODEC, OpenMekTerminalPayload::handle);
            registrar.playToServer(MekSuitUpgradeTogglePayload.TYPE, MekSuitUpgradeTogglePayload.STREAM_CODEC, MekSuitUpgradeTogglePayload::handle);
            registrar.playToServer(TriggerSonarPulsePayload.TYPE, TriggerSonarPulsePayload.STREAM_CODEC, TriggerSonarPulsePayload::handle);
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
            registrar.playToServer(TerminalReiTransferPayload.TYPE, TerminalReiTransferPayload.STREAM_CODEC, TerminalReiTransferPayload::handle);
            registrar.playToServer(TerminalAnvilNamePayload.TYPE, TerminalAnvilNamePayload.STREAM_CODEC, TerminalAnvilNamePayload::handle);
            registrar.playToServer(TerminalHeightPayload.TYPE, TerminalHeightPayload.STREAM_CODEC, TerminalHeightPayload::handle);
            registrar.playToServer(TerminalMagnetTogglePayload.TYPE, TerminalMagnetTogglePayload.STREAM_CODEC, TerminalMagnetTogglePayload::handle);
            registrar.playToServer(TerminalToggleLeftPanelPayload.TYPE, TerminalToggleLeftPanelPayload.STREAM_CODEC, TerminalToggleLeftPanelPayload::handle);
            registrar.playToServer(TerminalTradePayload.TYPE, TerminalTradePayload.STREAM_CODEC, TerminalTradePayload::handle);
            registrar.playToServer(TerminalExtractVillagerPayload.TYPE, TerminalExtractVillagerPayload.STREAM_CODEC, TerminalExtractVillagerPayload::handle);
            registrar.playToServer(TerminalSelectStallPayload.TYPE, TerminalSelectStallPayload.STREAM_CODEC, TerminalSelectStallPayload::handle);
            registrar.playToServer(TerminalPiglinBarterPayload.TYPE, TerminalPiglinBarterPayload.STREAM_CODEC, TerminalPiglinBarterPayload::handle);
            registrar.playToServer(TerminalSelectFarmPayload.TYPE, TerminalSelectFarmPayload.STREAM_CODEC, TerminalSelectFarmPayload::handle);
            registrar.playToServer(TerminalExtractChipPayload.TYPE, TerminalExtractChipPayload.STREAM_CODEC, TerminalExtractChipPayload::handle);
            registrar.playToServer(PipeConfigPayload.TYPE, PipeConfigPayload.STREAM_CODEC, PipeConfigPayload::handle);
            registrar.playToServer(UniversalCableConfigPayload.TYPE, UniversalCableConfigPayload.STREAM_CODEC, UniversalCableConfigPayload::handle);
            registrar.playToServer(DiskWorkbenchActionPayload.TYPE, DiskWorkbenchActionPayload.STREAM_CODEC, DiskWorkbenchActionPayload::handle);
            registrar.playToServer(TerminalGlobalTagBlockPayload.TYPE, TerminalGlobalTagBlockPayload.STREAM_CODEC, TerminalGlobalTagBlockPayload::handle);
            registrar.playToServer(DriveBayPriorityPayload.TYPE, DriveBayPriorityPayload.STREAM_CODEC, DriveBayPriorityPayload::handle);
            registrar.playToServer(TerminalSecurityActionPayload.TYPE, TerminalSecurityActionPayload.STREAM_CODEC, TerminalSecurityActionPayload::handle);
            registrar.playToServer(EssenceChamberCraftPayload.TYPE, EssenceChamberCraftPayload.STREAM_CODEC, EssenceChamberCraftPayload::handle);
            registrar.playToServer(ConstructorRobotActionPayload.TYPE, ConstructorRobotActionPayload.STREAM_CODEC, ConstructorRobotActionPayload::handle);
            registrar.playToClient(TerminalSyncPayload.TYPE, TerminalSyncPayload.STREAM_CODEC, TerminalSyncPayload::handle);
            registrar.playToClient(SonarPulseResultPayload.TYPE, SonarPulseResultPayload.STREAM_CODEC, SonarPulseResultPayload::handle);
            registrar.playToClient(ReactorDiagnosticPayload.TYPE, ReactorDiagnosticPayload.STREAM_CODEC, ReactorDiagnosticPayload::handle);
            registrar.playToClient(ConstructorRobotSyncPayload.TYPE, ConstructorRobotSyncPayload.STREAM_CODEC, ConstructorRobotSyncPayload::handle);
            registrar.playToClient(TerminalLinkedRobotsSyncPayload.TYPE, TerminalLinkedRobotsSyncPayload.STREAM_CODEC, TerminalLinkedRobotsSyncPayload::handle);
            registrar.playToServer(TerminalRobotActionPayload.TYPE, TerminalRobotActionPayload.STREAM_CODEC, TerminalRobotActionPayload::handle);
            registrar.playToClient(SeismicThumperSyncPayload.TYPE, SeismicThumperSyncPayload.STREAM_CODEC, SeismicThumperSyncPayload::handle);
            registrar.playToServer(SeismicThumperActionPayload.TYPE, SeismicThumperActionPayload.STREAM_CODEC, SeismicThumperActionPayload::handle);
            registrar.playToServer(DirectionalCoreDrillActionPayload.TYPE, DirectionalCoreDrillActionPayload.STREAM_CODEC, DirectionalCoreDrillActionPayload::handle);
            registrar.playToServer(MassDriverLauncherActionPayload.TYPE, MassDriverLauncherActionPayload.STREAM_CODEC, MassDriverLauncherActionPayload::handle);
            registrar.playToServer(HolographicProjectorPylonActionPayload.TYPE, HolographicProjectorPylonActionPayload.STREAM_CODEC, HolographicProjectorPylonActionPayload::handle);
            registrar.playToServer(SecurityDroneActionPayload.TYPE, SecurityDroneActionPayload.STREAM_CODEC, SecurityDroneActionPayload::handle);
            registrar.playToClient(SecurityDroneFirePayload.TYPE, SecurityDroneFirePayload.STREAM_CODEC, SecurityDroneFirePayload::handle);
            registrar.playToClient(RepairSnapshotOverlayPayload.TYPE, RepairSnapshotOverlayPayload.STREAM_CODEC, RepairSnapshotOverlayPayload::handle);
            registrar.playToServer(MekFollowerActionPayload.TYPE, MekFollowerActionPayload.STREAM_CODEC, MekFollowerActionPayload::handle);
            registrar.playToServer(MindChipWorkbenchPayload.TYPE, MindChipWorkbenchPayload.STREAM_CODEC, MindChipWorkbenchPayload::handle);
            registrar.playToServer(TerminalSquadActionPayload.TYPE, TerminalSquadActionPayload.STREAM_CODEC, TerminalSquadActionPayload::handle);
            registrar.playToClient(TerminalSquadSyncPayload.TYPE, TerminalSquadSyncPayload.STREAM_CODEC, TerminalSquadSyncPayload::handle);
            registrar.playToClient(MekCalloutPayload.TYPE, MekCalloutPayload.STREAM_CODEC, MekCalloutPayload::handle);
            registrar.playToServer(AioCommandTabletActionPayload.TYPE, AioCommandTabletActionPayload.STREAM_CODEC, AioCommandTabletActionPayload::handle);
            registrar.playToClient(AioCommandTabletSyncPayload.TYPE, AioCommandTabletSyncPayload.STREAM_CODEC, AioCommandTabletSyncPayload::handle);
            registrar.playToClient(DeployedUnitCountSyncPayload.TYPE, DeployedUnitCountSyncPayload.STREAM_CODEC, DeployedUnitCountSyncPayload::handle);
            registrar.playToServer(AioSpaceElevatorActionPayload.TYPE, AioSpaceElevatorActionPayload.STREAM_CODEC, AioSpaceElevatorActionPayload::handle);
            registrar.playToServer(AioBlueprintTableActionPayload.TYPE, AioBlueprintTableActionPayload.STREAM_CODEC, AioBlueprintTableActionPayload::handle);
            registrar.playToServer(AioDimensionalRiftActionPayload.TYPE, AioDimensionalRiftActionPayload.STREAM_CODEC, AioDimensionalRiftActionPayload::handle);
            registrar.playToServer(TelemetryEntityRequestPayload.TYPE, TelemetryEntityRequestPayload.STREAM_CODEC, TelemetryEntityRequestPayload::handle);
            registrar.playToClient(TelemetryEntitySyncPayload.TYPE, TelemetryEntitySyncPayload.STREAM_CODEC, TelemetryEntitySyncPayload::handle);
            registrar.playToServer(RequestBlockTelemetryPayload.TYPE, RequestBlockTelemetryPayload.STREAM_CODEC, RequestBlockTelemetryPayload::handle);
            registrar.playToClient(SyncBlockTelemetryPayload.TYPE, SyncBlockTelemetryPayload.STREAM_CODEC, SyncBlockTelemetryPayload::handle);
            registrar.playToClient(RadiationSyncPayload.TYPE, RadiationSyncPayload.STREAM_CODEC, RadiationSyncPayload::handle);
            registrar.playToServer(BodycamActionPayload.TYPE, BodycamActionPayload.STREAM_CODEC, BodycamActionPayload::handle);
            registrar.playToClient(BodycamFeedSyncPayload.TYPE, BodycamFeedSyncPayload.STREAM_CODEC, BodycamFeedSyncPayload::handle);
            registrar.playToClient(BodycamRelayRequestPayload.TYPE, BodycamRelayRequestPayload.STREAM_CODEC, BodycamRelayRequestPayload::handle);
            registrar.playToClient(SyncBodycamRelayDemandPayload.TYPE, SyncBodycamRelayDemandPayload.STREAM_CODEC, SyncBodycamRelayDemandPayload::handle);
            registrar.playToServer(BodycamRelayUploadPayload.TYPE, BodycamRelayUploadPayload.STREAM_CODEC, BodycamRelayUploadPayload::handle);
            registrar.playToClient(BodycamRelayFramePayload.TYPE, BodycamRelayFramePayload.STREAM_CODEC, BodycamRelayFramePayload::handle);
            registrar.playToServer(TacticalTableActionPayload.TYPE, TacticalTableActionPayload.STREAM_CODEC, TacticalTableActionPayload::handle);
            registrar.playToServer(TacticalTablePilotInputPayload.TYPE, TacticalTablePilotInputPayload.STREAM_CODEC, TacticalTablePilotInputPayload::handle);
            registrar.playToServer(TacticalTableSnapshotCapturePayload.TYPE, TacticalTableSnapshotCapturePayload.STREAM_CODEC, TacticalTableSnapshotCapturePayload::handle);
            registrar.playToClient(TacticalTableSyncPayload.TYPE, TacticalTableSyncPayload.STREAM_CODEC, TacticalTableSyncPayload::handle);
            registrar.playToServer(TacticalTabletActionPayload.TYPE, TacticalTabletActionPayload.STREAM_CODEC, TacticalTabletActionPayload::handle);
            registrar.playToClient(TacticalTabletSyncPayload.TYPE, TacticalTabletSyncPayload.STREAM_CODEC, TacticalTabletSyncPayload::handle);
        });

        // Register capabilities
        modEventBus.addListener(RegisterCapabilitiesEvent.class, event -> {
            // Terminal Block Capabilities (Energy, Fluid, Item)
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.TERMINAL_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.TERMINAL_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Item.BLOCK,
                    ModBlockEntities.TERMINAL_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Item.BLOCK,
                    ModBlockEntities.DRIVE_BAY_BLOCK_ENTITY.get(),
                    (be, side) -> null
            );
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.DRIVE_BAY_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );

            // Handheld Terminal Energy Capability
            List<Item> terminalItems = new ArrayList<>();
            terminalItems.add(ModItems.TERMINAL.get());
            terminalItems.add(ModItems.CREATIVE_HANDHELD_TERMINAL.get());
            for (var colTerm : ModItems.COLORED_TERMINALS.values()) {
                terminalItems.add(colTerm.get());
            }

            for (Item item : terminalItems) {
                event.registerItem(
                        Capabilities.Energy.ITEM,
                        (stack, ctx) -> item instanceof TerminalItem term ? term.getEnergyHandler(ctx) : null,
                        item
                );
            }

            // Power Bank Drive Energy Capability
            for (var powerDrive : ModItems.ALL_POWER_DRIVES) {
                event.registerItem(
                        Capabilities.Energy.ITEM,
                        (stack, ctx) -> powerDrive.get().getEnergyHandler(ctx),
                        powerDrive.get()
                );
            }

            // Tiered Powered Mining Drills Energy Capability
            for (var drill : ModItems.MINING_DRILLS.values()) {
                event.registerItem(
                        Capabilities.Energy.ITEM,
                        (stack, ctx) -> drill.get().getEnergyHandler(ctx),
                        drill.get()
                );
            }

            // Phase 4 AIO Mek Suit Energy Capability
            for (var mekArmor : ModItems.ALL_MEK_ARMOR) {
                event.registerItem(
                        Capabilities.Energy.ITEM,
                        (stack, ctx) -> mekArmor.get().getEnergyHandler(ctx),
                        mekArmor.get()
                );
            }
            event.registerItem(
                    Capabilities.Energy.ITEM,
                    (stack, ctx) -> ModItems.AIO_MEK_SWORD.get().getEnergyHandler(ctx),
                    ModItems.AIO_MEK_SWORD.get()
            );
            event.registerItem(
                    Capabilities.Energy.ITEM,
                    (stack, ctx) -> ModItems.TACTICAL_TABLET.get().getEnergyHandler(ctx),
                    ModItems.TACTICAL_TABLET.get()
            );

            // Robot Power Cells Energy Capability
            for (var cell : java.util.List.of(
                    ModItems.HIGH_DENSITY_LI_ION_CELL,
                    ModItems.SOLID_STATE_GRAPHENE_CELL,
                    ModItems.SUPERCAPACITOR_CRYO_CELL,
                    ModItems.AIO_QUANTUM_CRYO_CELL)) {
                event.registerItem(
                        Capabilities.Energy.ITEM,
                        (stack, ctx) -> cell.get().getEnergyHandler(ctx),
                        cell.get()
                );
            }

            // Creative Energy Cell Item Energy Capability
            event.registerItem(
                    Capabilities.Energy.ITEM,
                    (stack, ctx) -> ModItems.CREATIVE_ENERGY_CELL_ITEM.get().getEnergyHandler(),
                    ModItems.CREATIVE_ENERGY_CELL_ITEM.get()
            );

            // Logistics Block Capabilities
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.FLUID_TANK_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.FLUID_PIPE_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Item.BLOCK,
                    ModBlockEntities.ITEM_PIPE_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );

            // Solid-Fuel Generator Capabilities
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.SOLID_GENERATOR_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Item.BLOCK,
                    ModBlockEntities.SOLID_GENERATOR_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );

            // Fluid Generator Capabilities
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.FLUID_GENERATOR_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.FLUID_GENERATOR_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );

            // Power Cable Capabilities
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.POWER_CABLE_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );

            // Universal Cable Capabilities (Energy, Fluid, Item)
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.UNIVERSAL_CABLE_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.UNIVERSAL_CABLE_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Item.BLOCK,
                    ModBlockEntities.UNIVERSAL_CABLE_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );

            // Energy Cell Capabilities
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.ENERGY_CELL_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.CREATIVE_ENERGY_CELL_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );

            // Tank Valve Capabilities
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.TANK_VALVE_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.TANK_VALVE_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );

            // Basic Crusher Capabilities (Item, Fluid)
            event.registerBlockEntity(
                    Capabilities.Item.BLOCK,
                    ModBlockEntities.BASIC_CRUSHER_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.BASIC_CRUSHER_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );

            // Induction Crusher Capabilities (Energy, Fluid, Item)
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.INDUCTION_CRUSHER_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.INDUCTION_CRUSHER_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Item.BLOCK,
                    ModBlockEntities.INDUCTION_CRUSHER_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );

            // Tiered Processing Machine Capabilities (Energy, Item, Fluid)
            for (var machineBeType : List.of(
                    ModBlockEntities.ALLOY_SMELTER_BLOCK_ENTITY.get(),
                    ModBlockEntities.LIQUID_MIXER_BLOCK_ENTITY.get(),
                    ModBlockEntities.CENTRIFUGE_BLOCK_ENTITY.get(),
                    ModBlockEntities.CRYSTALLIZER_BLOCK_ENTITY.get(),
                    ModBlockEntities.SLICER_BLOCK_ENTITY.get(),
                    ModBlockEntities.ELECTROLYZER_BLOCK_ENTITY.get(),
                    ModBlockEntities.DISTILLATION_REFINERY_BLOCK_ENTITY.get()
            )) {
                event.registerBlockEntity(
                        Capabilities.Energy.BLOCK,
                        machineBeType,
                        (be, side) -> be.getEnergyHandler(side)
                );
                event.registerBlockEntity(
                        Capabilities.Item.BLOCK,
                        machineBeType,
                        (be, side) -> be.getItemResourceHandler(side)
                );
                event.registerBlockEntity(
                        Capabilities.Fluid.BLOCK,
                        machineBeType,
                        (be, side) -> be.getFluidResourceHandler(side)
                );
            }

            // Phase 3 Power Blocks Capabilities (Solar Panels, Nuclear Reactors, Charge Station Plates)
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.SOLAR_PANEL_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.NUCLEAR_REACTOR_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Item.BLOCK,
                    ModBlockEntities.NUCLEAR_REACTOR_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.CHARGE_STATION_PLATE_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.REACTOR_PORT_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Item.BLOCK,
                    ModBlockEntities.REACTOR_PORT_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.REACTOR_STEAM_PORT_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.STEAM_TURBINE_CONTROLLER_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.STEAM_TURBINE_CONTROLLER_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.STEAM_TURBINE_PORT_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.STEAM_TURBINE_PORT_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Item.BLOCK,
                    ModBlockEntities.SPENT_FUEL_CASK_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.DECONTAMINATION_SCRUBBER_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.DECONTAMINATION_SCRUBBER_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.POWER_BANK_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.POWER_BANK_PORT_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.ROBOTIC_CONSTRUCTOR_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Item.BLOCK,
                    ModBlockEntities.ROBOTIC_CONSTRUCTOR_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.SEISMIC_THUMPER_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.DIRECTIONAL_CORE_DRILL_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.DIRECTIONAL_CORE_DRILL_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Item.BLOCK,
                    ModBlockEntities.DIRECTIONAL_CORE_DRILL_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.MASS_DRIVER_LAUNCHER_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.MASS_DRIVER_LAUNCHER_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Item.BLOCK,
                    ModBlockEntities.MASS_DRIVER_LAUNCHER_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.MASS_DRIVER_CATCHER_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Item.BLOCK,
                    ModBlockEntities.MASS_DRIVER_CATCHER_BLOCK_ENTITY.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.IONOSPHERIC_LIGHTNING_SPIRE_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.IONOSPHERIC_LIGHTNING_SPIRE_BLOCK_ENTITY.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.HOLOGRAPHIC_PROJECTOR_PYLON_BLOCK_ENTITY.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.AIO_SPACE_ELEVATOR_CONTROLLER_BE.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.AIO_SPACE_ELEVATOR_CONTROLLER_BE.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Item.BLOCK,
                    ModBlockEntities.AIO_SPACE_ELEVATOR_CONTROLLER_BE.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.AIO_ELEVATOR_PORT_BE.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.AIO_ELEVATOR_PORT_BE.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Item.BLOCK,
                    ModBlockEntities.AIO_ELEVATOR_PORT_BE.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Fluid.BLOCK,
                    ModBlockEntities.AIO_ELEVATOR_OUTPUT_PORT_BE.get(),
                    (be, side) -> be.getFluidResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Item.BLOCK,
                    ModBlockEntities.AIO_ELEVATOR_OUTPUT_PORT_BE.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.AIO_ORBITAL_SOLAR_RECEIVER_BE.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.AIO_ORBITAL_MATTER_FABRICATOR_BE.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Item.BLOCK,
                    ModBlockEntities.AIO_ORBITAL_MATTER_FABRICATOR_BE.get(),
                    (be, side) -> be.getItemResourceHandler(side)
            );
            event.registerBlockEntity(
                    Capabilities.Energy.BLOCK,
                    ModBlockEntities.AIO_TACTICAL_TABLE_BE.get(),
                    (be, side) -> be.getEnergyHandler(side)
            );
            event.registerEntity(
                    Capabilities.Energy.ENTITY,
                    ModEntities.MEK_FOLLOWER.get(),
                    (entity, ctx) -> entity.getEnergyHandler()
            );
            event.registerEntity(
                    Capabilities.Item.ENTITY,
                    ModEntities.MEK_FOLLOWER.get(),
                    (entity, ctx) -> entity.getItemResourceHandler()
            );
        });

        // Server player tick: background smelting, brewing, magnet & wireless FE charging
        NeoForge.EVENT_BUS.addListener(PlayerTickEvent.Post.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                // Background wireless FE charging to equipped and inventory items
                WirelessChargingManager.tickPlayer(player);

                boolean runMagnetTick = (player.tickCount % 2 == 0);

                // 1. AIO Mek Suit integrated magnet (independent from Handheld Terminal)
                if (runMagnetTick) {
                    ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
                    if (helmet.getItem() instanceof AioMekArmorItem && AioMekArmorItem.getStoredEnergy(helmet) > 0) {
                        TerminalItem.tickSuitMagnet(player, helmet, player.level());
                    }
                }

                // 2. Carried Handheld Terminals (inventory + optional Curios slot)
                for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                    ItemStack stack = player.getInventory().getItem(i);
                    if (stack.getItem() instanceof TerminalItem) {
                        if (runMagnetTick && TerminalItem.hasPower(stack)) {
                            TerminalItem.tickMagnet(player, stack, player.level());
                        }
                        if (TerminalItem.hasPower(stack)) {
                            if (player.containerMenu instanceof TerminalMenu menu && menu.isMenuOpen() && menu.getTerminalStack() == stack) {
                                continue;
                            }
                            TerminalItem.tickBackgroundProcessing(stack, (ServerLevel) player.level());
                        }
                    }
                }
                if (runMagnetTick && net.neoforged.fml.ModList.get().isLoaded("curios")) {
                    com.cosmicchew.terminalmod.compat.CuriosCompat.findEquippedTerminal(player).ifPresent(curioStack -> {
                        if (curioStack.getItem() instanceof TerminalItem && TerminalItem.hasPower(curioStack)) {
                            TerminalItem.tickMagnet(player, curioStack, player.level());
                        }
                    });
                }
            }
        });

        // Register Brigadier Admin & Diagnostic Command Tree (/aioterminalmod and /aioterminal)
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, event ->
                ModCommands.register(event.getDispatcher(), event.getBuildContext())
        );

        // Network-wide security enforcement + Uncharged Drill block-break guard
        NeoForge.EVENT_BUS.addListener(BreakBlockEvent.class, event -> {
            if (event.getLevel() instanceof Level level && !level.isClientSide()) {
                BlockPos pos = event.getPos();
                Player player = event.getPlayer();
                BlockState state = event.getState();
                if (player != null && !player.getAbilities().instabuild) {
                    ItemStack held = player.getMainHandItem();
                    if (held.getItem() instanceof MiningDrillItem && !MiningDrillItem.hasPowerToMine(held)) {
                        event.setCanceled(true);
                        player.sendOverlayMessage(Component.literal("Drill out of power! Recharge on a Charge Station Plate.").withStyle(ChatFormatting.RED));
                        return;
                    }
                }
                if (player != null && NetworkSecurityHelper.isTerminalNetworkBlock(state.getBlock())) {
                    if (!NetworkSecurityHelper.canBreakNetworkBlock(level, pos, player)) {
                        event.setCanceled(true);
                        TerminalBlockEntity terminal = NetworkSecurityHelper.getNetworkTerminal(level, pos);
                        String owner = terminal != null && !terminal.getOwnerName().isEmpty() ? terminal.getOwnerName() : "Owner";
                        player.sendOverlayMessage(Component.translatable("gui.aioterminalmod.security.break_denied", owner).withStyle(ChatFormatting.RED));
                    }
                }
            }
        });

        // Network-wide security enforcement: prevent unauthorized attachment of automation blocks (hoppers, pipes, etc.) to protected Terminal networks
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, event -> {
            if (event.getLevel() instanceof Level level && !level.isClientSide()) {
                if (event.getEntity() instanceof ServerPlayer player) {
                    BlockPos pos = event.getPos();
                    BlockState placedState = event.getPlacedBlock();
                    if (NetworkSecurityHelper.isAutomationBlock(level, pos, placedState)) {
                        for (Direction dir : Direction.values()) {
                            BlockPos neighborPos = pos.relative(dir);
                            BlockState neighborState = level.getBlockState(neighborPos);
                            if (neighborState.isAir()) continue;

                            if (NetworkSecurityHelper.isConduitOrNetworkDevice(level, neighborPos, neighborState.getBlock())
                                    || neighborState.getBlock() instanceof TerminalBlock) {
                                if (!NetworkSecurityHelper.canAttachAutomation(level, neighborPos, player)) {
                                    event.setCanceled(true);
                                    player.sendOverlayMessage(Component.literal("Access Denied: Cannot attach automation to a protected Terminal network.").withStyle(ChatFormatting.RED));
                                    break;
                                }
                            }
                        }
                    }
                }
            }
        });

        // Network-wide security enforcement: prevent unauthorized dismantling or rotating with third-party or modded wrenches
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, PlayerInteractEvent.RightClickBlock.class, event -> {
            Level level = event.getLevel();
            BlockPos pos = event.getPos();
            BlockState state = level.getBlockState(pos);
            Block block = state.getBlock();
            Player player = event.getEntity();
            if (player == null) return;

            boolean isTerminalBlock = block instanceof TerminalBlock;
            boolean isNetworkDevice = NetworkSecurityHelper.isTerminalNetworkBlock(block)
                    || NetworkSecurityHelper.isConduitOrNetworkDevice(level, pos, block);

            if (isTerminalBlock || isNetworkDevice) {
                ItemStack held = event.getItemStack();
                boolean isFollowerLinker = held.getItem() instanceof com.cosmicchew.terminalmod.item.MekFollowerItem
                        || held.getItem() instanceof com.cosmicchew.terminalmod.item.AioConstructorRobotItem
                        || held.getItem() instanceof com.cosmicchew.terminalmod.item.AioSecurityDroneItem;
                boolean isWrench = !isFollowerLinker && (NetworkSecurityHelper.isWrench(held)
                        || (player.isSecondaryUseActive() && !held.isEmpty() && !(held.getItem() instanceof BlockItem) && !(held.getItem() instanceof BucketItem)));
                if (isWrench) {
                    if (!NetworkSecurityHelper.canDismantleOrRotate(level, pos, player)) {
                        event.setCanceled(true);
                        event.setCancellationResult(InteractionResult.FAIL);
                        if (!level.isClientSide()) {
                            player.sendOverlayMessage(Component.literal("Access Denied: Protected by Terminal Security.").withStyle(ChatFormatting.RED));
                        }
                    }
                }
            }
        });

        // Register Phase 4 AIO Mek Suit Event Hooks (Damage Shielding, Modular Charging, Breaking Power)
        MekSuitEventHandler.register(NeoForge.EVENT_BUS);

        // Start background metadata sanity synchronization engine
        TerminalSyncTask.start();
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, event -> {
            TerminalSyncTask.shutdown();
            TriggerSonarPulsePayload.clearCooldowns();
        });

        // Invalidate cached recipe indices on datapack reload and player datapack sync
        NeoForge.EVENT_BUS.addListener(AddServerReloadListenersEvent.class, event -> {
            AutocraftEngine.invalidateRecipeIndex();
            com.cosmicchew.terminalmod.compat.multiblock.ExternalMultiblockAdapter.invalidateCache();
        });
        NeoForge.EVENT_BUS.addListener(OnDatapackSyncEvent.class, event -> {
            event.sendRecipes(ModRecipeTypes.CRUSHING.get());
            event.sendRecipes(ModRecipeTypes.ALLOY_SMELTING.get());
            event.sendRecipes(ModRecipeTypes.LIQUID_MIXING.get());
            event.sendRecipes(ModRecipeTypes.CENTRIFUGING.get());
            event.sendRecipes(ModRecipeTypes.CRYSTALLIZING.get());
            event.sendRecipes(ModRecipeTypes.SLICING.get());
            event.sendRecipes(ModRecipeTypes.ELECTROLYZING.get());
            event.sendRecipes(ModRecipeTypes.DISTILLING.get());
            AutocraftEngine.invalidateRecipeIndex();
        });

        LOGGER.info("Terminal Mod initialized successfully.");
    }

    @org.jetbrains.annotations.Nullable
    private static String detectLegacyTerminalModJar() {
        var opt = net.neoforged.fml.ModList.get().getModContainerById("terminalmod");
        if (opt.isEmpty()) return null;
        var info = opt.get().getModInfo();
        var ver = info.getVersion();
        boolean inLegacyRange = ver.getMajorVersion() == 1
                && ver.getMinorVersion() == 0
                && ver.getIncrementalVersion() >= 0
                && ver.getIncrementalVersion() <= 9;
        if (!inLegacyRange) {
            return null;
        }
        try {
            var owning = info.getOwningFile();
            if (owning != null && owning.getFile() != null && owning.getFile().getFileName() != null) {
                return owning.getFile().getFileName();
            }
        } catch (Throwable ignored) {}
        return "terminalmod-" + ver + ".jar";
    }

    private static <T> void addLegacyAliases(
            net.neoforged.neoforge.registries.RegisterEvent event,
            java.util.Collection<? extends net.neoforged.neoforge.registries.DeferredHolder<T, ? extends T>> entries
    ) {
        var reg = event.getRegistry();
        for (var entry : entries) {
            String path = entry.getId().getPath();
            reg.addAlias(
                    net.minecraft.resources.Identifier.fromNamespaceAndPath("terminalmod", path),
                    net.minecraft.resources.Identifier.fromNamespaceAndPath(MODID, path)
            );
        }
    }
}
