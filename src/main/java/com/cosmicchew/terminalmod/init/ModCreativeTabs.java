package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TerminalMod.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TERMINAL_TAB =
            CREATIVE_MODE_TABS.register("terminal_tab", () -> CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                    .title(Component.translatable("itemGroup.terminalmod"))
                    .icon(() -> new ItemStack(ModItems.TERMINAL.get()))
                    .displayItems((parameters, output) -> {
                        // World-Placeable Terminal Blocks
                        output.accept(ModItems.TERMINAL_BLOCK_ITEM.get());
                        for (var coloredBlockItem : ModItems.COLORED_TERMINAL_BLOCK_ITEMS.values()) {
                            output.accept(coloredBlockItem.get());
                        }
                        output.accept(ModItems.CREATIVE_TERMINAL.get());

                        // Handheld Devices
                        output.accept(ModItems.TERMINAL_GUIDEBOOK.get());
                        output.accept(ModItems.TERMINAL.get());
                        ItemStack creativeHandheld = new ItemStack(ModItems.CREATIVE_HANDHELD_TERMINAL.get());
                        com.cosmicchew.terminalmod.item.CreativeTerminalItem.ensureCreativeDefaults(creativeHandheld, parameters.holders());
                        output.accept(creativeHandheld);

                        // 16 Colored Terminals
                        for (var coloredItem : ModItems.COLORED_TERMINALS.values()) {
                            output.accept(coloredItem.get());
                        }

                        // Item Storage Drives
                        output.accept(ModItems.COPPER_ITEM_DRIVE.get());
                        output.accept(ModItems.IRON_ITEM_DRIVE.get());
                        output.accept(ModItems.GOLD_ITEM_DRIVE.get());
                        output.accept(ModItems.EMERALD_ITEM_DRIVE.get());
                        output.accept(ModItems.DIAMOND_ITEM_DRIVE.get());
                        output.accept(ModItems.NETHERITE_ITEM_DRIVE.get());
                        output.accept(ModItems.CREATIVE_ITEM_DRIVE.get());

                        // Fluid Storage Drives
                        output.accept(ModItems.COPPER_FLUID_DRIVE.get());
                        output.accept(ModItems.IRON_FLUID_DRIVE.get());
                        output.accept(ModItems.GOLD_FLUID_DRIVE.get());
                        output.accept(ModItems.EMERALD_FLUID_DRIVE.get());
                        output.accept(ModItems.DIAMOND_FLUID_DRIVE.get());
                        output.accept(ModItems.NETHERITE_FLUID_DRIVE.get());
                        output.accept(ModItems.CREATIVE_FLUID_DRIVE.get());
                        output.accept(ModItems.DISK_WORKBENCH.get());
                        output.accept(ModItems.DRIVE_BAY.get());

                        // Upgrade Cards
                        output.accept(ModItems.SMELTER_UPGRADE_CARD.get());
                        output.accept(ModItems.BREWING_UPGRADE_CARD.get());
                        output.accept(ModItems.ANVIL_UPGRADE_CARD.get());
                        output.accept(ModItems.STONECUTTER_UPGRADE_CARD.get());
                        output.accept(ModItems.ENCHANTING_UPGRADE_CARD.get());
                        output.accept(ModItems.AUTOCRAFTING_UPGRADE_CARD.get());
                        output.accept(ModItems.CARTOGRAPHY_UPGRADE_CARD.get());
                        output.accept(ModItems.MAGNET_UPGRADE_CARD.get());
                        output.accept(ModItems.BLOCK_MAGNET_UPGRADE_CARD.get());
                        output.accept(ModItems.GRINDSTONE_UPGRADE_CARD.get());
                        output.accept(ModItems.SMITHING_UPGRADE_CARD.get());
                        output.accept(ModItems.WIRELESS_UPGRADE_CARD.get());
                        output.accept(ModItems.MODULAR_CARD.get());
                        output.accept(ModItems.TRADING_HALL_CARD.get());
                        output.accept(ModItems.VILLAGER_CAPSULE.get());

                        // Modular Farm & Forest Expansion Chips
                        output.accept(ModItems.MODULAR_HARVEST_CARD.get());

                        // Modular Ranching / Husbandry System
                        output.accept(ModItems.MODULAR_RANCHING_CARD.get());
                        output.accept(ModItems.ANIMAL_CAPTURE_CAPSULE.get());
                        output.accept(ModItems.ACCESS_CARD.get());
                        output.accept(ModItems.WHEAT_FARM_CHIP.get());
                        output.accept(ModItems.CARROT_FARM_CHIP.get());
                        output.accept(ModItems.POTATO_FARM_CHIP.get());
                        output.accept(ModItems.PUMPKIN_FARM_CHIP.get());
                        output.accept(ModItems.WATERMELON_FARM_CHIP.get());
                        output.accept(ModItems.BEETROOT_FARM_CHIP.get());
                        output.accept(ModItems.SUGAR_CANE_FARM_CHIP.get());
                        output.accept(ModItems.CACTUS_FARM_CHIP.get());
                        output.accept(ModItems.BAMBOO_FARM_CHIP.get());
                        output.accept(ModItems.SWEET_BERRY_FARM_CHIP.get());
                        output.accept(ModItems.COCOA_FARM_CHIP.get());
                        output.accept(ModItems.KELP_FARM_CHIP.get());
                        output.accept(ModItems.GLOW_BERRY_FARM_CHIP.get());
                        output.accept(ModItems.TORCHFLOWER_FARM_CHIP.get());
                        output.accept(ModItems.NETHER_WART_FARM_CHIP.get());
                        output.accept(ModItems.RED_MUSHROOM_FARM_CHIP.get());
                        output.accept(ModItems.BROWN_MUSHROOM_FARM_CHIP.get());
                        output.accept(ModItems.CRIMSON_FUNGUS_FARM_CHIP.get());
                        output.accept(ModItems.WARPED_FUNGUS_FARM_CHIP.get());
                        output.accept(ModItems.BASIC_CHIP.get());
                        output.accept(ModItems.OAK_FOREST_CHIP.get());
                        output.accept(ModItems.BIRCH_FOREST_CHIP.get());
                        output.accept(ModItems.SPRUCE_FOREST_CHIP.get());
                        output.accept(ModItems.JUNGLE_FOREST_CHIP.get());
                        output.accept(ModItems.ACACIA_FOREST_CHIP.get());
                        output.accept(ModItems.DARK_OAK_FOREST_CHIP.get());
                        output.accept(ModItems.CHERRY_FOREST_CHIP.get());
                        output.accept(ModItems.MANGROVE_FOREST_CHIP.get());
                        output.accept(ModItems.PALE_OAK_FOREST_CHIP.get());

                        // Tools & Logistics
                        output.accept(ModItems.WRENCH.get());
                        output.accept(ModItems.SPEED_UPGRADE.get());
                        output.accept(ModItems.STACK_UPGRADE.get());
                        output.accept(ModItems.GENERATOR_SPEED_UPGRADE.get());
                        output.accept(ModItems.GENERATOR_EFFICIENCY_UPGRADE.get());
                        output.accept(ModItems.FLUID_TANK_ITEM.get());
                        output.accept(ModItems.TANK_VALVE_ITEM.get());
                        output.accept(ModItems.FLUID_PIPE_ITEM.get());
                        output.accept(ModItems.ITEM_PIPE_ITEM.get());

                        // Power & Cables
                        output.accept(ModItems.POWER_CABLE_ITEM.get());
                        output.accept(ModItems.UNIVERSAL_CABLE_ITEM.get());
                        output.accept(ModItems.ENERGY_CELL_ITEM.get());
                        output.accept(ModItems.CREATIVE_ENERGY_CELL_ITEM.get());
                        output.accept(ModItems.TERMINAL_GENERATOR_ITEM.get());
                        output.accept(ModItems.FLUID_GENERATOR_ITEM.get());
                    })
                    .build());
}
