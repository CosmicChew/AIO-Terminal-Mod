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
        event.register(ModMenuTypes.DRIVE_BAY_MENU.get(), DriveBayScreen::new);
        event.register(ModMenuTypes.ESSENCE_CHAMBER_MENU.get(), EssenceChamberScreen::new);
        event.register(ModMenuTypes.COMPRESSION_MACHINE_MENU.get(), CompressionMachineScreen::new);
        event.register(ModMenuTypes.BASIC_CRUSHER_MENU.get(), BasicCrusherScreen::new);
        event.register(ModMenuTypes.INDUCTION_CRUSHER_MENU.get(), InductionCrusherScreen::new);

        // Guidebook opener connection
        com.cosmicchew.terminalmod.item.GuidebookItem.clientOpener = com.cosmicchew.terminalmod.client.gui.GuidebookScreen::open;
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
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(KeyBindings.OPEN_TERMINAL_KEY);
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
    }
}
