package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.client.render.FluidGeneratorRenderer;
import com.cosmicchew.terminalmod.client.render.FluidTankRenderer;
import com.cosmicchew.terminalmod.client.render.RazorSlashRenderer;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import com.cosmicchew.terminalmod.init.ModEntities;
import com.cosmicchew.terminalmod.init.ModMenuTypes;
import com.cosmicchew.terminalmod.network.OpenTerminalPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

@EventBusSubscriber(modid = TerminalMod.MODID, value = Dist.CLIENT)
public class ClientModEvents {

    @SubscribeEvent
    public static void registerItemTintSources(net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.ItemTintSources event) {
        event.register(
                net.minecraft.resources.Identifier.fromNamespaceAndPath(TerminalMod.MODID, "bound_entity_tint"),
                com.cosmicchew.terminalmod.client.render.BoundEntityTintSource.MAP_CODEC
        );
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenuTypes.TERMINAL_MENU.get(), TerminalScreen<com.cosmicchew.terminalmod.menu.TerminalMenu>::new);
        event.register(ModMenuTypes.HANDHELD_TERMINAL_MENU.get(), HandheldTerminalScreen::new);
        event.register(ModMenuTypes.MEK_SUIT_TERMINAL_MENU.get(), MekSuitTerminalScreen::new);
        event.register(ModMenuTypes.ITEM_PIPE_MENU.get(), ItemPipeScreen::new);
        event.register(ModMenuTypes.FLUID_PIPE_MENU.get(), FluidPipeScreen::new);
        event.register(ModMenuTypes.SOLID_GENERATOR_MENU.get(), SolidGeneratorScreen::new);
        event.register(ModMenuTypes.FLUID_GENERATOR_MENU.get(), FluidGeneratorScreen::new);
        event.register(ModMenuTypes.UNIVERSAL_CABLE_MENU.get(), UniversalCableScreen::new);
        event.register(ModMenuTypes.ENERGY_CELL_MENU.get(), EnergyCellScreen::new);
        event.register(ModMenuTypes.DISK_WORKBENCH_MENU.get(), DiskWorkbenchScreen::new);
        event.register(ModMenuTypes.AIO_WORKBENCH_MENU.get(), AioWorkbenchScreen::new);
        event.register(ModMenuTypes.DRIVE_BAY_MENU.get(), DriveBayScreen::new);
        event.register(ModMenuTypes.ESSENCE_CHAMBER_MENU.get(), EssenceChamberScreen::new);
        event.register(ModMenuTypes.COMPRESSION_MACHINE_MENU.get(), CompressionMachineScreen::new);
        event.register(ModMenuTypes.BASIC_CRUSHER_MENU.get(), BasicCrusherScreen::new);
        event.register(ModMenuTypes.INDUCTION_CRUSHER_MENU.get(), InductionCrusherScreen::new);
        event.register(ModMenuTypes.ALLOY_SMELTER_MENU.get(), AlloySmelterScreen::new);
        event.register(ModMenuTypes.LIQUID_MIXER_MENU.get(), LiquidMixerScreen::new);
        event.register(ModMenuTypes.CENTRIFUGE_MENU.get(), CentrifugeScreen::new);
        event.register(ModMenuTypes.CRYSTALLIZER_MENU.get(), CrystallizerScreen::new);
        event.register(ModMenuTypes.SLICER_MENU.get(), SlicerScreen::new);
        event.register(ModMenuTypes.ELECTROLYZER_MENU.get(), ElectrolyzerScreen::new);
        event.register(ModMenuTypes.DISTILLATION_REFINERY_MENU.get(), DistillationRefineryScreen::new);
        event.register(ModMenuTypes.NUCLEAR_REACTOR_MENU.get(), NuclearReactorScreen::new);
        event.register(ModMenuTypes.STEAM_TURBINE_MENU.get(), SteamTurbineScreen::new);
        event.register(ModMenuTypes.SPENT_FUEL_CASK_MENU.get(), SpentFuelCaskScreen::new);
        event.register(ModMenuTypes.ROBOTIC_CONSTRUCTOR_MENU.get(), RoboticConstructorScreen::new);
        event.register(ModMenuTypes.ROBOT_MENU.get(), ConstructorRobotScreen::new);
        event.register(ModMenuTypes.SEISMIC_THUMPER_MENU.get(), SeismicThumperScreen::new);
        event.register(ModMenuTypes.DIRECTIONAL_CORE_DRILL_MENU.get(), DirectionalCoreDrillScreen::new);
        event.register(ModMenuTypes.MASS_DRIVER_LAUNCHER_MENU.get(), MassDriverLauncherScreen::new);
        event.register(ModMenuTypes.MASS_DRIVER_CATCHER_MENU.get(), MassDriverCatcherScreen::new);
        event.register(ModMenuTypes.HOLOGRAPHIC_PYLON_MENU.get(), HolographicProjectorPylonScreen::new);
        event.register(ModMenuTypes.SECURITY_DRONE_MENU.get(), SecurityDroneScreen::new);
        event.register(ModMenuTypes.MEK_FOLLOWER_MENU.get(), MekFollowerScreen::new);
        event.register(ModMenuTypes.AIO_COMMAND_TABLET_MENU.get(), AioCommandTabletScreen::new);
        event.register(ModMenuTypes.SPACE_ELEVATOR_MENU.get(), AioOrbitalSpaceElevatorScreen::new);
        event.register(ModMenuTypes.AIO_BLUEPRINT_TABLE_MENU.get(), AioBlueprintTableScreen::new);
        event.register(ModMenuTypes.AIO_TACTICAL_TABLE_MENU.get(), AioTacticalTableScreen::new);
        event.register(ModMenuTypes.TACTICAL_TABLET_MENU.get(), TacticalTabletScreen::new);

        // Guidebook opener connection, Mek Suit live keybind tooltip supplier & Sonar Pulse client handler
        com.cosmicchew.terminalmod.item.GuidebookItem.clientOpener = com.cosmicchew.terminalmod.client.gui.GuidebookScreen::open;
        com.cosmicchew.terminalmod.item.AioMekArmorItem.boundTerminalKeySupplier =
                () -> KeyBindings.OPEN_MEK_TERMINAL_KEY.getTranslatedKeyMessage().getString();
        com.cosmicchew.terminalmod.network.SonarPulseResultPayload.clientHandler =
                com.cosmicchew.terminalmod.client.render.SonarPulseClientRenderer::onSonarPulseResult;
        com.cosmicchew.terminalmod.network.ReactorDiagnosticPayload.clientHandler =
                com.cosmicchew.terminalmod.client.render.ReactorSilhouetteRenderer::onDiagnosticResult;
        com.cosmicchew.terminalmod.network.ConstructorRobotSyncPayload.clientHandler =
                ConstructorRobotScreen::onSyncReceived;
        com.cosmicchew.terminalmod.network.TerminalLinkedRobotsSyncPayload.clientHandler =
                TerminalScreen::onLinkedRobotsSync;
        com.cosmicchew.terminalmod.network.TerminalSquadSyncPayload.clientHandler =
                TerminalScreen::onSquadSync;
        com.cosmicchew.terminalmod.network.MekCalloutPayload.clientHandler =
                MekCalloutClientStore::onCalloutReceived;
        com.cosmicchew.terminalmod.network.AioCommandTabletSyncPayload.clientHandler =
                AioCommandTabletScreen::onSyncReceived;
        com.cosmicchew.terminalmod.network.DeployedUnitCountSyncPayload.clientHandler =
                DeployedUnitClientStore::onSyncReceived;
        com.cosmicchew.terminalmod.network.SeismicThumperSyncPayload.clientHandler =
                SeismicThumperScreen::onSyncReceived;
        com.cosmicchew.terminalmod.network.TelemetryEntitySyncPayload.clientHandler =
                com.cosmicchew.terminalmod.client.render.TelemetryVisorClientRenderer::onEntityTelemetrySync;
        com.cosmicchew.terminalmod.network.SyncBlockTelemetryPayload.clientHandler =
                com.cosmicchew.terminalmod.client.render.TelemetryVisorClientRenderer::onBlockTelemetrySync;
        com.cosmicchew.terminalmod.network.RepairSnapshotOverlayPayload.clientHandler =
                com.cosmicchew.terminalmod.client.render.RepairDroneWireframeRenderer::onOverlayReceived;
        com.cosmicchew.terminalmod.network.BodycamFeedSyncPayload.clientHandler =
                com.cosmicchew.terminalmod.client.render.BodycamPipClientRenderer::onFeedSync;
        com.cosmicchew.terminalmod.item.BodycamServerManager.selfPreviewAllowed =
                com.cosmicchew.terminalmod.config.ClientConfig::isAllowSelfBodycamPreview;
        com.cosmicchew.terminalmod.network.BodycamRelayRequestPayload.clientHandler =
                com.cosmicchew.terminalmod.client.render.BodycamPipClientRenderer::onRelayRequest;
        com.cosmicchew.terminalmod.network.SyncBodycamRelayDemandPayload.clientHandler =
                com.cosmicchew.terminalmod.client.render.BodycamPipClientRenderer::onRelayDemandSync;
        com.cosmicchew.terminalmod.network.BodycamRelayFramePayload.clientHandler =
                com.cosmicchew.terminalmod.client.render.BodycamPipClientRenderer::onRelayFrameReceived;
        com.cosmicchew.terminalmod.network.TacticalTableSyncPayload.clientHandler =
                AioTacticalTableScreen::onSyncReceived;
        com.cosmicchew.terminalmod.network.TacticalTabletSyncPayload.clientHandler =
                TacticalTabletScreen::onSyncReceived;
        com.cosmicchew.terminalmod.network.SecurityDroneFirePayload.clientHandler =
                com.cosmicchew.terminalmod.client.render.AioSecurityDroneRenderer::onDroneFire;
        com.cosmicchew.terminalmod.item.StructureBlueprintItem.clientHandler =
                new com.cosmicchew.terminalmod.item.StructureBlueprintItem.ClientPreviewHandler() {
                    @Override
                    public void onUseOnBlock(com.cosmicchew.terminalmod.item.StructureBlueprintItem item, net.minecraft.world.level.Level level,
                                             net.minecraft.core.BlockPos clickedPos, net.minecraft.core.Direction face,
                                             net.minecraft.world.entity.player.Player player, boolean shift) {
                        com.cosmicchew.terminalmod.client.render.MultiblockSilhouetteRenderer
                                .handleStructureBlueprintUseOnBlock(item, level, clickedPos, face, player, shift);
                    }

                    @Override
                    public void onUseInAir(com.cosmicchew.terminalmod.item.StructureBlueprintItem item, net.minecraft.world.level.Level level,
                                           net.minecraft.world.entity.player.Player player, boolean shift) {
                        com.cosmicchew.terminalmod.client.render.MultiblockSilhouetteRenderer
                                .handleStructureBlueprintUseInAir(item, level, player, shift);
                    }
                };
    }

    @SubscribeEvent
    public static void registerGuiLayers(net.neoforged.neoforge.client.event.RegisterGuiLayersEvent event) {
        event.registerAboveAll(
                net.minecraft.resources.Identifier.fromNamespaceAndPath(TerminalMod.MODID, "aio_hologram_telemetry"),
                com.cosmicchew.terminalmod.client.render.HologramTelemetryHud::render
        );
        event.registerAboveAll(
                net.minecraft.resources.Identifier.fromNamespaceAndPath(TerminalMod.MODID, "aio_telemetry_visor_hud"),
                com.cosmicchew.terminalmod.client.render.TelemetryVisorClientRenderer::renderHud
        );
        event.registerAboveAll(
                net.minecraft.resources.Identifier.fromNamespaceAndPath(TerminalMod.MODID, "aio_bodycam_pip_hud"),
                com.cosmicchew.terminalmod.client.render.BodycamPipClientRenderer::renderHud
        );
    }

    @SubscribeEvent
    public static void registerLayerDefinitions(net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(com.cosmicchew.terminalmod.client.render.MekFollowerModel.LAYER_LOCATION,
                com.cosmicchew.terminalmod.client.render.MekFollowerModel::createBodyLayer);
        event.registerLayerDefinition(com.cosmicchew.terminalmod.client.render.SecurityDroneModel.LAYER_LOCATION,
                com.cosmicchew.terminalmod.client.render.SecurityDroneModel::createBodyLayer);
        event.registerLayerDefinition(com.cosmicchew.terminalmod.client.render.RepairDroneModel.LAYER_LOCATION,
                com.cosmicchew.terminalmod.client.render.RepairDroneModel::createBodyLayer);
        event.registerLayerDefinition(com.cosmicchew.terminalmod.client.render.ScoutDroneModel.LAYER_LOCATION,
                com.cosmicchew.terminalmod.client.render.ScoutDroneModel::createBodyLayer);
        event.registerLayerDefinition(com.cosmicchew.terminalmod.client.render.ConstructorRobotModel.LAYER_LOCATION,
                com.cosmicchew.terminalmod.client.render.ConstructorRobotModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.FLUID_TANK_BLOCK_ENTITY.get(), FluidTankRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.FLUID_GENERATOR_BLOCK_ENTITY.get(), FluidGeneratorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.NUCLEAR_REACTOR_BLOCK_ENTITY.get(),
                com.cosmicchew.terminalmod.client.render.NuclearReactorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.ROBOTIC_CONSTRUCTOR_BLOCK_ENTITY.get(),
                com.cosmicchew.terminalmod.client.render.RoboticConstructorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SEISMIC_THUMPER_BLOCK_ENTITY.get(),
                com.cosmicchew.terminalmod.client.render.SeismicThumperRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.DIRECTIONAL_CORE_DRILL_BLOCK_ENTITY.get(),
                com.cosmicchew.terminalmod.client.render.DirectionalCoreDrillRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.MASS_DRIVER_LAUNCHER_BLOCK_ENTITY.get(),
                com.cosmicchew.terminalmod.client.render.MassDriverLauncherRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.MASS_DRIVER_CATCHER_BLOCK_ENTITY.get(),
                com.cosmicchew.terminalmod.client.render.MassDriverCatcherRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.IONOSPHERIC_LIGHTNING_SPIRE_BLOCK_ENTITY.get(),
                com.cosmicchew.terminalmod.client.render.IonosphericLightningSpireRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.HOLOGRAPHIC_PROJECTOR_PYLON_BLOCK_ENTITY.get(),
                com.cosmicchew.terminalmod.client.render.HolographicProjectorPylonRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.AIO_SPACE_ELEVATOR_CONTROLLER_BE.get(),
                com.cosmicchew.terminalmod.client.render.AioSpaceElevatorRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.STEAM_TURBINE_CONTROLLER_BLOCK_ENTITY.get(),
                com.cosmicchew.terminalmod.client.render.SteamTurbineRenderer::new);
        event.registerEntityRenderer(ModEntities.RAZOR_SLASH.get(), RazorSlashRenderer::new);
        event.registerEntityRenderer(ModEntities.AIO_CONSTRUCTOR_ROBOT.get(),
                com.cosmicchew.terminalmod.client.render.AioConstructorRobotRenderer::new);
        event.registerEntityRenderer(ModEntities.CARGO_POD.get(),
                com.cosmicchew.terminalmod.client.render.CargoPodRenderer::new);
        event.registerEntityRenderer(ModEntities.HOLOGRAM_DECOY.get(),
                com.cosmicchew.terminalmod.client.render.HologramDecoyRenderer::new);
        event.registerEntityRenderer(ModEntities.AIO_SECURITY_DRONE.get(),
                com.cosmicchew.terminalmod.client.render.AioSecurityDroneRenderer::new);
        event.registerEntityRenderer(ModEntities.AIO_DIMENSIONAL_RIFT.get(),
                com.cosmicchew.terminalmod.client.render.AioDimensionalRiftRenderer::new);
        event.registerEntityRenderer(ModEntities.MEK_FOLLOWER.get(),
                com.cosmicchew.terminalmod.client.render.MekFollowerRenderer::new);
    }

    @SubscribeEvent
    public static void registerSpecialModelRenderers(net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent event) {
        event.register(
                net.minecraft.resources.Identifier.fromNamespaceAndPath(TerminalMod.MODID, "fluid_tank"),
                com.cosmicchew.terminalmod.client.render.FluidTankItemRenderer.Unbaked.MAP_CODEC
        );
    }

    @SubscribeEvent
    public static void registerPipRenderers(net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent event) {
        event.register(
                com.cosmicchew.terminalmod.client.gui.MultiblockPreviewRenderState.class,
                com.cosmicchew.terminalmod.client.gui.MultiblockPreviewPipRenderer::new
        );
    }

    @SubscribeEvent
    public static void registerFluidModels(net.neoforged.neoforge.client.event.RegisterFluidModelsEvent event) {
        for (com.cosmicchew.terminalmod.material.FluidType fluid : com.cosmicchew.terminalmod.material.FluidType.values()) {
            event.register(
                    new net.minecraft.client.renderer.block.FluidModel.Unbaked(
                            new net.minecraft.client.resources.model.sprite.Material(
                                    net.minecraft.resources.Identifier.fromNamespaceAndPath(TerminalMod.MODID, "block/" + fluid.getId() + "_still"),
                                    fluid.isTranslucent()
                            ),
                            new net.minecraft.client.resources.model.sprite.Material(
                                    net.minecraft.resources.Identifier.fromNamespaceAndPath(TerminalMod.MODID, "block/" + fluid.getId() + "_flowing"),
                                    fluid.isTranslucent()
                            ),
                            null,
                            null
                    ),
                    com.cosmicchew.terminalmod.init.ModFluids.SOURCES.get(fluid),
                    com.cosmicchew.terminalmod.init.ModFluids.FLOWING.get(fluid)
            );
        }
    }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.registerCategory(KeyBindings.AIO_TERMINAL_CATEGORY);
        event.register(KeyBindings.OPEN_TERMINAL_KEY);
        event.register(KeyBindings.OPEN_MEK_TERMINAL_KEY);
        event.register(KeyBindings.SONAR_PULSE_KEY);
        event.register(KeyBindings.TELEMETRY_VISOR_KEY);
        event.register(KeyBindings.OPEN_DIMENSIONAL_RIFT_KEY);
        event.register(KeyBindings.CYCLE_RIFT_DIM_KEY);
        event.register(KeyBindings.CYCLE_FOLLOWER_MODE_KEY);
        event.register(KeyBindings.CYCLE_SQUAD_FORMATION_KEY);
        event.register(KeyBindings.SQUAD_TACTICAL_ORDER_KEY);
        event.register(KeyBindings.FOCUS_LAST_CALLOUT_KEY);
        event.register(KeyBindings.TOGGLE_REPAIR_ZONE_WIREFRAME_KEY);
        event.register(KeyBindings.BODYCAM_TOGGLE_KEY);
        event.register(KeyBindings.BODYCAM_CYCLE_CHANNEL_KEY);
        event.register(KeyBindings.BODYCAM_CYCLE_VISION_KEY);
        event.register(KeyBindings.BODYCAM_CYCLE_ZOOM_KEY);
        event.register(KeyBindings.BODYCAM_JUMP_ALERT_KEY);
    }

    @SubscribeEvent
    public static void onRecipesReceived(net.neoforged.neoforge.client.event.RecipesReceivedEvent event) {
        com.cosmicchew.terminalmod.autocraft.AutocraftEngine.invalidateRecipeIndex();
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        while (KeyBindings.OPEN_TERMINAL_KEY.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen instanceof TerminalScreen) {
                if (mc.player != null) {
                    mc.player.closeContainer();
                }
            } else if (mc.screen == null) {
                ClientPacketDistributor.sendToServer(new OpenTerminalPayload());
            }
        }
        while (KeyBindings.OPEN_MEK_TERMINAL_KEY.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen instanceof TerminalScreen) {
                if (mc.player != null) {
                    mc.player.closeContainer();
                }
            } else if (mc.screen == null) {
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.OpenMekTerminalPayload());
            }
        }
        while (KeyBindings.SONAR_PULSE_KEY.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null && mc.player != null) {
                if (com.cosmicchew.terminalmod.item.AioMekArmorItem.isUpgradeInstalled(
                        mc.player, com.cosmicchew.terminalmod.item.MekSuitUpgrade.SONAR_PULSE)) {
                    com.cosmicchew.terminalmod.item.SonarPulseMode mode =
                            com.cosmicchew.terminalmod.item.AioMekArmorItem.getSonarPulseMode(mc.player);
                    if (mode != com.cosmicchew.terminalmod.item.SonarPulseMode.OFF) {
                        ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TriggerSonarPulsePayload());
                    } else {
                        mc.player.sendOverlayMessage(net.minecraft.network.chat.Component.literal(
                                        "Sonar Pulse is OFF. Select a mode in the AIO Mek Suit Terminal.")
                                .withStyle(net.minecraft.ChatFormatting.YELLOW));
                    }
                }
            }
        }
        while (KeyBindings.TELEMETRY_VISOR_KEY.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null && mc.player != null) {
                if (com.cosmicchew.terminalmod.item.AioMekArmorItem.isUpgradeInstalled(
                        mc.player, com.cosmicchew.terminalmod.item.MekSuitUpgrade.TELEMETRY_VISOR)) {
                    boolean currentlyEnabled = com.cosmicchew.terminalmod.item.AioMekArmorItem.isUpgradeEnabled(
                            mc.player, com.cosmicchew.terminalmod.item.MekSuitUpgrade.TELEMETRY_VISOR);
                    boolean next = !currentlyEnabled;
                    ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.MekSuitUpgradeTogglePayload(
                            com.cosmicchew.terminalmod.item.MekSuitUpgrade.TELEMETRY_VISOR.ordinal(),
                            com.cosmicchew.terminalmod.network.MekSuitUpgradeTogglePayload.ACTION_TOGGLE,
                            next ? 1 : 0));
                    mc.player.sendOverlayMessage(net.minecraft.network.chat.Component.literal(
                                    "Telemetry Visor: " + (next ? "ON" : "OFF"))
                            .withStyle(next ? net.minecraft.ChatFormatting.AQUA : net.minecraft.ChatFormatting.GRAY));
                }
            }
        }
        while (KeyBindings.OPEN_DIMENSIONAL_RIFT_KEY.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null && mc.player != null) {
                int act = mc.player.isShiftKeyDown()
                        ? com.cosmicchew.terminalmod.network.AioDimensionalRiftActionPayload.ACTION_CYCLE_DIM
                        : com.cosmicchew.terminalmod.network.AioDimensionalRiftActionPayload.ACTION_OPEN_RIFT;
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.AioDimensionalRiftActionPayload(act));
            }
        }
        while (KeyBindings.CYCLE_RIFT_DIM_KEY.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null && mc.player != null) {
                int act = mc.player.isShiftKeyDown()
                        ? com.cosmicchew.terminalmod.network.AioDimensionalRiftActionPayload.ACTION_TOGGLE_DURATION
                        : com.cosmicchew.terminalmod.network.AioDimensionalRiftActionPayload.ACTION_CYCLE_DIM;
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.AioDimensionalRiftActionPayload(act));
            }
        }
        while (KeyBindings.CYCLE_FOLLOWER_MODE_KEY.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null && mc.player != null) {
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.MekFollowerActionPayload(
                        0, com.cosmicchew.terminalmod.network.MekFollowerActionPayload.ACTION_CYCLE_ALL_FOLLOWERS, 0));
            }
        }
        while (KeyBindings.CYCLE_SQUAD_FORMATION_KEY.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null && mc.player != null) {
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalSquadActionPayload(
                        com.cosmicchew.terminalmod.network.TerminalSquadActionPayload.ACTION_CYCLE_FORMATION_KEY, 0, 0));
            }
        }
        while (KeyBindings.SQUAD_TACTICAL_ORDER_KEY.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null && mc.player != null) {
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalSquadActionPayload(
                        com.cosmicchew.terminalmod.network.TerminalSquadActionPayload.ACTION_TOGGLE_TACTICAL_KEY, 0, 0));
            }
        }
        while (KeyBindings.FOCUS_LAST_CALLOUT_KEY.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            int id = MekCalloutClientStore.getLastCalloutEntityId();
            if (mc.screen == null && mc.player != null && id > 0) {
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.TerminalSquadActionPayload(
                        com.cosmicchew.terminalmod.network.TerminalSquadActionPayload.ACTION_FOLLOWER_PING, id, 0));
            }
        }
        while (KeyBindings.TOGGLE_REPAIR_ZONE_WIREFRAME_KEY.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null && mc.player != null) {
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.SecurityDroneActionPayload(
                        -1, com.cosmicchew.terminalmod.network.SecurityDroneActionPayload.ACTION_TOGGLE_ALL_NEARBY_WIREFRAMES));
            }
        }
        while (KeyBindings.BODYCAM_TOGGLE_KEY.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null && mc.player != null) {
                boolean ctrl = com.mojang.blaze3d.platform.InputConstants.isKeyDown(mc.getWindow(), org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_CONTROL)
                        || com.mojang.blaze3d.platform.InputConstants.isKeyDown(mc.getWindow(), org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_CONTROL);
                boolean alt = com.mojang.blaze3d.platform.InputConstants.isKeyDown(mc.getWindow(), org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_ALT)
                        || com.mojang.blaze3d.platform.InputConstants.isKeyDown(mc.getWindow(), org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_ALT);
                int action;
                if (ctrl) {
                    action = com.cosmicchew.terminalmod.network.BodycamActionPayload.ACTION_CYCLE_VISION;
                } else if (alt && mc.player.isShiftKeyDown()) {
                    action = com.cosmicchew.terminalmod.network.BodycamActionPayload.ACTION_TOGGLE_MOTION_ARM;
                } else if (alt) {
                    action = com.cosmicchew.terminalmod.network.BodycamActionPayload.ACTION_CYCLE_ZOOM;
                } else if (mc.player.isShiftKeyDown()) {
                    action = com.cosmicchew.terminalmod.network.BodycamActionPayload.ACTION_CYCLE_CHANNEL;
                } else {
                    action = com.cosmicchew.terminalmod.network.BodycamActionPayload.ACTION_TOGGLE_FEED;
                }
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.BodycamActionPayload(action, 1));
            }
        }
        while (KeyBindings.BODYCAM_CYCLE_CHANNEL_KEY.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null && mc.player != null) {
                int dir = mc.player.isShiftKeyDown() ? -1 : 1;
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.BodycamActionPayload(
                        com.cosmicchew.terminalmod.network.BodycamActionPayload.ACTION_CYCLE_CHANNEL, dir));
            }
        }
        while (KeyBindings.BODYCAM_CYCLE_VISION_KEY.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null && mc.player != null) {
                int dir = mc.player.isShiftKeyDown() ? -1 : 1;
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.BodycamActionPayload(
                        com.cosmicchew.terminalmod.network.BodycamActionPayload.ACTION_CYCLE_VISION, dir));
            }
        }
        while (KeyBindings.BODYCAM_CYCLE_ZOOM_KEY.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null && mc.player != null) {
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.BodycamActionPayload(
                        com.cosmicchew.terminalmod.network.BodycamActionPayload.ACTION_CYCLE_ZOOM, 1));
            }
        }
        while (KeyBindings.BODYCAM_JUMP_ALERT_KEY.consumeClick()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen == null && mc.player != null) {
                ClientPacketDistributor.sendToServer(new com.cosmicchew.terminalmod.network.BodycamActionPayload(
                        com.cosmicchew.terminalmod.network.BodycamActionPayload.ACTION_JUMP_ALERT, 0));
            }
        }
    }
}
