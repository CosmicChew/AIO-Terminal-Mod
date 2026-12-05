package com.cosmicchew.terminalmod.client;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.client.render.FluidGeneratorRenderer;
import com.cosmicchew.terminalmod.client.render.FluidTankRenderer;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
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
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenuTypes.TERMINAL_MENU.get(), TerminalScreen::new);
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

        // Guidebook opener connection, Mek Suit live keybind tooltip supplier & Sonar Pulse client handler
        com.cosmicchew.terminalmod.item.GuidebookItem.clientOpener = com.cosmicchew.terminalmod.client.gui.GuidebookScreen::open;
        com.cosmicchew.terminalmod.item.AioMekArmorItem.boundTerminalKeySupplier =
                () -> KeyBindings.OPEN_MEK_TERMINAL_KEY.getTranslatedKeyMessage().getString();
        com.cosmicchew.terminalmod.network.SonarPulseResultPayload.clientHandler =
                com.cosmicchew.terminalmod.client.render.SonarPulseClientRenderer::onSonarPulseResult;
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.FLUID_TANK_BLOCK_ENTITY.get(), FluidTankRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.FLUID_GENERATOR_BLOCK_ENTITY.get(), FluidGeneratorRenderer::new);
    }

    @SubscribeEvent
    public static void registerSpecialModelRenderers(net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent event) {
        event.register(
                net.minecraft.resources.Identifier.fromNamespaceAndPath(TerminalMod.MODID, "fluid_tank"),
                com.cosmicchew.terminalmod.client.render.FluidTankItemRenderer.Unbaked.MAP_CODEC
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
    }
}
