package com.cosmicchew.terminalmod.client.gui;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.*;

public class GuidebookRecipeData {
    public record DisplaySlot(List<ItemStack> alternatives) {
        public ItemStack getActiveStack() {
            if (alternatives.isEmpty()) return ItemStack.EMPTY;
            if (alternatives.size() == 1) return alternatives.get(0);
            int idx = (int) ((System.currentTimeMillis() / 1000L) % alternatives.size());
            return alternatives.get(idx);
        }
    }

    public record DisplayRecipe(
        String resultId,
        int resultCount,
        boolean isShapeless,
        DisplaySlot[] grid
    ) {
        public ItemStack createResultStack() {
            Identifier id = Identifier.tryParse(resultId);
            if (id == null) return ItemStack.EMPTY;
            Item item = BuiltInRegistries.ITEM.get(id).map(Holder::value).orElse(Items.AIR);
            return new ItemStack(item, resultCount);
        }
    }

    private static final Map<String, List<DisplayRecipe>> RECIPES_BY_RESULT = new HashMap<>();
    private static boolean initialized = false;

    public static synchronized List<DisplayRecipe> getRecipesFor(Item item) {
        init();
        String id = BuiltInRegistries.ITEM.getKey(item).toString();
        return RECIPES_BY_RESULT.getOrDefault(id, Collections.emptyList());
    }

    public static synchronized List<DisplayRecipe> getRecipesFor(String id) {
        init();
        return RECIPES_BY_RESULT.getOrDefault(id, Collections.emptyList());
    }

    public static String getSpecialAcquisitionNote(Item item) {
        String id = BuiltInRegistries.ITEM.getKey(item).toString();
        if (id.endsWith("_essence")) {
            return "§aMob Essence Harvesting§r\nLow chance drop when slaying this mob in combat. Looting increases the drop rate.";
        }
        if (id.endsWith("_core")) {
            return "§dEssence Chamber Infusion§r\nCrafted in the Essence Chamber by infusing Mob Essence with the mob's signature drop and player XP.";
        }
        if (id.endsWith("_canister") && !id.equals("terminalmod:empty_canister")) {
            return "§6Compression Machine§r\nCompressed in the Compression Machine by inserting this mob's Core and an Empty Canister.";
        }
        if (id.equals("terminalmod:iron_dust")) {
            return "§aCrushing Recipe§r\nObtained by crushing Raw Iron (2x), Iron Ore (2x), or Block of Raw Iron (18x) in the Basic or Induction Crusher. Smelts 1:1 into Iron Ingot.";
        }
        if (id.equals("terminalmod:copper_dust")) {
            return "§aCrushing Recipe§r\nObtained by crushing Raw Copper (2x), Copper Ore (6x), or Block of Raw Copper (18x) in the Basic or Induction Crusher. Smelts 1:1 into Copper Ingot.";
        }
        if (id.equals("terminalmod:gold_dust")) {
            return "§aCrushing Recipe§r\nObtained by crushing Raw Gold (2x), Gold Ore (2x), or Block of Raw Gold (18x) in the Basic or Induction Crusher. Smelts 1:1 into Gold Ingot.";
        }
        if (id.equals("terminalmod:basic_crusher")) {
            return "§6Steam-Powered Machine§r\nEarly-game crusher using solid fuel and water to generate pressure for ore doubling.";
        }
        if (id.equals("terminalmod:induction_crusher")) {
            return "§bElectric Crusher§r\nAdvanced machine using FE + Water to crush ores at 2x speed.";
        }
        if (id.equals("terminalmod:tin_dust")) {
            return "§aCrushing Recipe§r\nObtained by crushing Raw Tin (2x), Tin Ore (2x), or Block of Raw Tin (18x) in the Basic or Induction Crusher. Smelts 1:1 into Tin Ingot.";
        }
        return switch (id) {
            case "terminalmod:netherite_disk_drive" -> "§dSmithing Table Upgrade§r\nPlace a Diamond Item Storage Drive + Netherite Upgrade Smithing Template + Netherite Ingot in a Smithing Table. Preserves 100% of stored items and partition filters!";
            case "terminalmod:netherite_fluid_drive" -> "§dSmithing Table Upgrade§r\nPlace a Diamond Fluid Storage Drive + Netherite Upgrade Smithing Template + Netherite Ingot in a Smithing Table. Preserves 100% of stored fluids and partition filters!";
            case "terminalmod:netherite_power_drive" -> "§dSmithing Table Upgrade§r\nPlace a Diamond Power Bank Drive + Netherite Upgrade Smithing Template + Netherite Ingot in a Smithing Table. Preserves 100% of stored FE!";
            case "terminalmod:netherite_fluid_tank" -> "§dSmithing Table Upgrade§r\nPlace a Diamond Fluid Tank + Netherite Upgrade Smithing Template + Netherite Ingot in a Smithing Table. Preserves 100% of stored fluid! Capacity: 1,280,000 mB/block.";
            case "terminalmod:netherite_generator" -> "§dSmithing Table Upgrade§r\nPlace a Diamond Generator + Netherite Upgrade Smithing Template + Netherite Ingot in a Smithing Table. Lava-only: 25,000 FE/t base, 1,280,000 mB tank, 25M FE buffer.";
            case "terminalmod:creative_terminal" -> "§eCreative Mode Only§r\nAccessible via Creative Inventory (Terminal Storage tab) or operator commands.";
            case "terminalmod:creative_disk_drive" -> "§eCreative Mode Only§r\nInfinite item storage disk with unmetered read and write capacity.";
            case "terminalmod:creative_fluid_drive" -> "§eCreative Mode Only§r\nInfinite fluid storage disk with unmetered read and write capacity.";
            case "terminalmod:creative_energy_cell" -> "§eCreative Mode Only§r\nInfinite Forge Energy (FE) power cell actively pushing power across all 6 block faces.";
            case "terminalmod:animal_capture_capsule" -> null;
            case "terminalmod:animal_capture_capsule_filled" -> "§aObtained in World§r\nRight-click any supported adult passive animal (Cow, Sheep, Chicken, Bee, Squid, Frog, or Sniffer) with an empty Animal Capture Capsule to capture it.";
            case "terminalmod:mek_solar_module" -> "§eAIO Workbench Tier Upgrade§r\nDock any AIO Mek Suit piece (Helmet, Chestplate, Leggings, or Boots) in an AIO Workbench and insert this module into the Tier slot. Preserves all FE, modular cards, and enchantments; unlocks passive FE/AE/J Inventory Power Sharing!";
            case "terminalmod:mek_nuclear_module" -> "§aAIO Workbench Tier Upgrade§r\nDock any AIO Mek Suit piece (Helmet, Chestplate, Leggings, or Boots) in an AIO Workbench and insert this module into the Tier slot. Preserves all FE, modular cards, and enchantments; unlocks passive FE/AE/J Inventory Power Sharing!";
            case "terminalmod:aio_workbench" -> "§bAIO Mek Suit Hardware Station§r\nDock any AIO Mek Suit piece to install Charge Tier Upgrades (Solar / Nuclear) and per-piece Modular Upgrade Cards while preserving all stored FE, enchantments, and custom data.";
            case "terminalmod:water_source", "terminalmod:lava_source", "terminalmod:milk_source", "terminalmod:xp_source" -> "§bSystem Component§r\nInternal infinite fluid source block used in creative systems and fluid interfaces.";
            default -> null;
        };
    }

    private static void registerChunk0() {
        addRecipe("terminalmod:acacia_forest_chip", 1, false, new String[]{"minecraft:acacia_sapling", "minecraft:diamond_axe", "minecraft:shears", "minecraft:paper", "terminalmod:basic_chip", "minecraft:paper", "", "", ""});
        addRecipe("terminalmod:animal_capture_capsule", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:glass", "minecraft:lead", "minecraft:glass", "", "minecraft:iron_ingot", ""});
        addRecipe("terminalmod:anvil_upgrade_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:anvil", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:autocrafting_upgrade_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:crafting_table", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:bamboo_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:bamboo", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:basic_chip", 2, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:paper", "minecraft:redstone", "", "minecraft:iron_ingot", ""});
        addRecipe("terminalmod:beetroot_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:beetroot_seeds", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:birch_forest_chip", 1, false, new String[]{"minecraft:birch_sapling", "minecraft:diamond_axe", "minecraft:shears", "minecraft:paper", "terminalmod:basic_chip", "minecraft:paper", "", "", ""});
        addRecipe("terminalmod:black_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:black_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("terminalmod:black_terminal_block", 1, false, new String[]{"minecraft:iron_block", "terminalmod:black_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("terminalmod:black_terminal", 1, true, new String[]{"terminalmod:terminal|terminalmod:white_terminal|terminalmod:orange_terminal|terminalmod:magenta_terminal|terminalmod:light_blue_terminal|terminalmod:yellow_terminal|terminalmod:lime_terminal|terminalmod:pink_terminal|terminalmod:gray_terminal|terminalmod:light_gray_terminal|terminalmod:cyan_terminal|terminalmod:purple_terminal|terminalmod:blue_terminal|terminalmod:brown_terminal|terminalmod:green_terminal|terminalmod:red_terminal|terminalmod:black_terminal", "minecraft:black_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("terminalmod:block_magnet_upgrade_card", 1, false, new String[]{"", "minecraft:iron_block", "", "minecraft:redstone", "terminalmod:magnet_upgrade_card", "minecraft:redstone", "", "terminalmod:modular_card", ""});
        addRecipe("terminalmod:blue_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:blue_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("terminalmod:blue_terminal_block", 1, false, new String[]{"minecraft:iron_block", "terminalmod:blue_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("terminalmod:blue_terminal", 1, true, new String[]{"terminalmod:terminal|terminalmod:white_terminal|terminalmod:orange_terminal|terminalmod:magenta_terminal|terminalmod:light_blue_terminal|terminalmod:yellow_terminal|terminalmod:lime_terminal|terminalmod:pink_terminal|terminalmod:gray_terminal|terminalmod:light_gray_terminal|terminalmod:cyan_terminal|terminalmod:purple_terminal|terminalmod:blue_terminal|terminalmod:brown_terminal|terminalmod:green_terminal|terminalmod:red_terminal|terminalmod:black_terminal", "minecraft:blue_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("terminalmod:brewing_upgrade_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:brewing_stand", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:brown_mushroom_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:brown_mushroom", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:brown_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:brown_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("terminalmod:brown_terminal_block", 1, false, new String[]{"minecraft:iron_block", "terminalmod:brown_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("terminalmod:brown_terminal", 1, true, new String[]{"terminalmod:terminal|terminalmod:white_terminal|terminalmod:orange_terminal|terminalmod:magenta_terminal|terminalmod:light_blue_terminal|terminalmod:yellow_terminal|terminalmod:lime_terminal|terminalmod:pink_terminal|terminalmod:gray_terminal|terminalmod:light_gray_terminal|terminalmod:cyan_terminal|terminalmod:purple_terminal|terminalmod:blue_terminal|terminalmod:brown_terminal|terminalmod:green_terminal|terminalmod:red_terminal|terminalmod:black_terminal", "minecraft:brown_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("terminalmod:cactus_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:cactus", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:carrot_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:carrot", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:cartography_upgrade_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:cartography_table", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:cherry_forest_chip", 1, false, new String[]{"minecraft:cherry_sapling", "minecraft:diamond_axe", "minecraft:shears", "minecraft:paper", "terminalmod:basic_chip", "minecraft:paper", "", "", ""});
        addRecipe("terminalmod:cocoa_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:cocoa_beans", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:copper_disk_drive", 1, false, new String[]{"minecraft:stone", "minecraft:paper", "minecraft:stone", "minecraft:iron_ingot", "minecraft:copper_ingot", "minecraft:redstone", "minecraft:clay_ball", "minecraft:leather", "minecraft:clay_ball"});
        addRecipe("terminalmod:copper_fluid_drive", 1, false, new String[]{"minecraft:stone", "minecraft:bucket", "minecraft:stone", "minecraft:iron_ingot", "minecraft:copper_ingot", "minecraft:redstone", "minecraft:clay_ball", "minecraft:leather", "minecraft:clay_ball"});
        addRecipe("terminalmod:crimson_fungus_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:crimson_fungus", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:cyan_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:cyan_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("terminalmod:cyan_terminal_block", 1, false, new String[]{"minecraft:iron_block", "terminalmod:cyan_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
    }

    private static void registerChunk1() {
        addRecipe("terminalmod:cyan_terminal", 1, true, new String[]{"terminalmod:terminal|terminalmod:white_terminal|terminalmod:orange_terminal|terminalmod:magenta_terminal|terminalmod:light_blue_terminal|terminalmod:yellow_terminal|terminalmod:lime_terminal|terminalmod:pink_terminal|terminalmod:gray_terminal|terminalmod:light_gray_terminal|terminalmod:cyan_terminal|terminalmod:purple_terminal|terminalmod:blue_terminal|terminalmod:brown_terminal|terminalmod:green_terminal|terminalmod:red_terminal|terminalmod:black_terminal", "minecraft:cyan_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("terminalmod:dark_oak_forest_chip", 1, false, new String[]{"minecraft:dark_oak_sapling", "minecraft:diamond_axe", "minecraft:shears", "minecraft:paper", "terminalmod:basic_chip", "minecraft:paper", "", "", ""});
        addRecipe("terminalmod:diamond_disk_drive", 1, false, new String[]{"minecraft:stone", "minecraft:paper", "minecraft:stone", "minecraft:iron_ingot", "minecraft:diamond", "minecraft:redstone", "minecraft:clay_ball", "minecraft:leather", "minecraft:clay_ball"});
        addRecipe("terminalmod:diamond_disk_drive", 1, false, new String[]{"minecraft:diamond", "minecraft:diamond", "minecraft:diamond", "minecraft:diamond", "terminalmod:emerald_disk_drive", "minecraft:diamond", "minecraft:diamond", "minecraft:diamond", "minecraft:diamond"});
        addRecipe("terminalmod:diamond_fluid_drive", 1, false, new String[]{"minecraft:stone", "minecraft:bucket", "minecraft:stone", "minecraft:iron_ingot", "minecraft:diamond", "minecraft:redstone", "minecraft:clay_ball", "minecraft:leather", "minecraft:clay_ball"});
        addRecipe("terminalmod:disk_workbench", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:copper_ingot", "minecraft:iron_ingot", "minecraft:redstone", "minecraft:crafting_table", "minecraft:redstone", "minecraft:iron_ingot", "minecraft:copper_ingot", "minecraft:iron_ingot"});
        addRecipe("terminalmod:drive_bay", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:chest", "minecraft:iron_ingot", "minecraft:redstone", "minecraft:quartz", "minecraft:redstone", "minecraft:iron_ingot", "minecraft:chest", "minecraft:iron_ingot"});
        addRecipe("terminalmod:emerald_disk_drive", 1, false, new String[]{"minecraft:stone", "minecraft:paper", "minecraft:stone", "minecraft:iron_ingot", "minecraft:emerald", "minecraft:redstone", "minecraft:clay_ball", "minecraft:leather", "minecraft:clay_ball"});
        addRecipe("terminalmod:emerald_disk_drive", 1, false, new String[]{"minecraft:emerald", "minecraft:emerald", "minecraft:emerald", "minecraft:emerald", "terminalmod:gold_disk_drive", "minecraft:emerald", "minecraft:emerald", "minecraft:emerald", "minecraft:emerald"});
        addRecipe("terminalmod:emerald_fluid_drive", 1, false, new String[]{"minecraft:stone", "minecraft:bucket", "minecraft:stone", "minecraft:iron_ingot", "minecraft:emerald", "minecraft:redstone", "minecraft:clay_ball", "minecraft:leather", "minecraft:clay_ball"});
        addRecipe("terminalmod:enchanting_upgrade_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:enchanting_table", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:energy_cell", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:redstone_block", "minecraft:iron_ingot", "minecraft:copper_ingot", "terminalmod:power_cable", "minecraft:copper_ingot", "minecraft:iron_ingot", "minecraft:redstone_block", "minecraft:iron_ingot"});
        addRecipe("terminalmod:fluid_generator", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:bucket", "minecraft:iron_ingot", "minecraft:copper_ingot", "terminalmod:terminal_generator", "minecraft:copper_ingot", "minecraft:iron_ingot", "minecraft:redstone_block", "minecraft:iron_ingot"});
        addRecipe("terminalmod:fluid_pipe", 8, false, new String[]{"minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:glass", "minecraft:glass", "minecraft:glass", "minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:iron_ingot"});
        addRecipe("terminalmod:fluid_tank", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:glass", "minecraft:iron_ingot", "minecraft:glass", "minecraft:bucket", "minecraft:glass", "minecraft:iron_ingot", "minecraft:glass", "minecraft:iron_ingot"});
        addRecipe("terminalmod:generator_efficiency_upgrade", 1, false, new String[]{"", "minecraft:emerald", "", "minecraft:diamond", "terminalmod:modular_card", "minecraft:diamond", "", "minecraft:gold_ingot", ""});
        addRecipe("terminalmod:generator_speed_upgrade", 1, false, new String[]{"", "minecraft:redstone", "", "minecraft:blaze_powder", "terminalmod:modular_card", "minecraft:blaze_powder", "", "minecraft:gold_ingot", ""});
        addRecipe("terminalmod:glow_berry_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:glow_berries", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:gold_disk_drive", 1, false, new String[]{"minecraft:stone", "minecraft:paper", "minecraft:stone", "minecraft:iron_ingot", "minecraft:gold_ingot", "minecraft:redstone", "minecraft:clay_ball", "minecraft:leather", "minecraft:clay_ball"});
        addRecipe("terminalmod:gold_disk_drive", 1, false, new String[]{"minecraft:gold_ingot", "minecraft:gold_ingot", "minecraft:gold_ingot", "minecraft:gold_ingot", "terminalmod:iron_disk_drive", "minecraft:gold_ingot", "minecraft:gold_ingot", "minecraft:gold_ingot", "minecraft:gold_ingot"});
        addRecipe("terminalmod:gold_fluid_drive", 1, false, new String[]{"minecraft:stone", "minecraft:bucket", "minecraft:stone", "minecraft:iron_ingot", "minecraft:gold_ingot", "minecraft:redstone", "minecraft:clay_ball", "minecraft:leather", "minecraft:clay_ball"});
        addRecipe("terminalmod:gray_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:gray_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("terminalmod:gray_terminal_block", 1, false, new String[]{"minecraft:iron_block", "terminalmod:gray_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("terminalmod:gray_terminal", 1, true, new String[]{"terminalmod:terminal|terminalmod:white_terminal|terminalmod:orange_terminal|terminalmod:magenta_terminal|terminalmod:light_blue_terminal|terminalmod:yellow_terminal|terminalmod:lime_terminal|terminalmod:pink_terminal|terminalmod:gray_terminal|terminalmod:light_gray_terminal|terminalmod:cyan_terminal|terminalmod:purple_terminal|terminalmod:blue_terminal|terminalmod:brown_terminal|terminalmod:green_terminal|terminalmod:red_terminal|terminalmod:black_terminal", "minecraft:gray_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("terminalmod:green_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:green_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("terminalmod:green_terminal_block", 1, false, new String[]{"minecraft:iron_block", "terminalmod:green_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("terminalmod:green_terminal", 1, true, new String[]{"terminalmod:terminal|terminalmod:white_terminal|terminalmod:orange_terminal|terminalmod:magenta_terminal|terminalmod:light_blue_terminal|terminalmod:yellow_terminal|terminalmod:lime_terminal|terminalmod:pink_terminal|terminalmod:gray_terminal|terminalmod:light_gray_terminal|terminalmod:cyan_terminal|terminalmod:purple_terminal|terminalmod:blue_terminal|terminalmod:brown_terminal|terminalmod:green_terminal|terminalmod:red_terminal|terminalmod:black_terminal", "minecraft:green_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("terminalmod:grindstone_upgrade_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:grindstone", "minecraft:redstone", "", "minecraft:stone", ""});
        addRecipe("terminalmod:iron_disk_drive", 1, false, new String[]{"minecraft:stone", "minecraft:paper", "minecraft:stone", "minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:redstone", "minecraft:clay_ball", "minecraft:leather", "minecraft:clay_ball"});
        addRecipe("terminalmod:iron_disk_drive", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:iron_ingot", "terminalmod:copper_disk_drive", "minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:iron_ingot"});
    }

    private static void registerChunk2() {
        addRecipe("terminalmod:iron_fluid_drive", 1, false, new String[]{"minecraft:stone", "minecraft:bucket", "minecraft:stone", "minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:redstone", "minecraft:clay_ball", "minecraft:leather", "minecraft:clay_ball"});
        addRecipe("terminalmod:item_pipe", 8, false, new String[]{"minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:glass_pane", "minecraft:chest", "minecraft:glass_pane", "minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:iron_ingot"});
        addRecipe("terminalmod:jungle_forest_chip", 1, false, new String[]{"minecraft:jungle_sapling", "minecraft:diamond_axe", "minecraft:shears", "minecraft:paper", "terminalmod:basic_chip", "minecraft:paper", "", "", ""});
        addRecipe("terminalmod:kelp_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:kelp", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:light_blue_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:light_blue_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("terminalmod:light_blue_terminal_block", 1, false, new String[]{"minecraft:iron_block", "terminalmod:light_blue_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("terminalmod:light_blue_terminal", 1, true, new String[]{"terminalmod:terminal|terminalmod:white_terminal|terminalmod:orange_terminal|terminalmod:magenta_terminal|terminalmod:light_blue_terminal|terminalmod:yellow_terminal|terminalmod:lime_terminal|terminalmod:pink_terminal|terminalmod:gray_terminal|terminalmod:light_gray_terminal|terminalmod:cyan_terminal|terminalmod:purple_terminal|terminalmod:blue_terminal|terminalmod:brown_terminal|terminalmod:green_terminal|terminalmod:red_terminal|terminalmod:black_terminal", "minecraft:light_blue_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("terminalmod:light_gray_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:light_gray_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("terminalmod:light_gray_terminal_block", 1, false, new String[]{"minecraft:iron_block", "terminalmod:light_gray_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("terminalmod:light_gray_terminal", 1, true, new String[]{"terminalmod:terminal|terminalmod:white_terminal|terminalmod:orange_terminal|terminalmod:magenta_terminal|terminalmod:light_blue_terminal|terminalmod:yellow_terminal|terminalmod:lime_terminal|terminalmod:pink_terminal|terminalmod:gray_terminal|terminalmod:light_gray_terminal|terminalmod:cyan_terminal|terminalmod:purple_terminal|terminalmod:blue_terminal|terminalmod:brown_terminal|terminalmod:green_terminal|terminalmod:red_terminal|terminalmod:black_terminal", "minecraft:light_gray_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("terminalmod:lime_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:lime_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("terminalmod:lime_terminal_block", 1, false, new String[]{"minecraft:iron_block", "terminalmod:lime_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("terminalmod:lime_terminal", 1, true, new String[]{"terminalmod:terminal|terminalmod:white_terminal|terminalmod:orange_terminal|terminalmod:magenta_terminal|terminalmod:light_blue_terminal|terminalmod:yellow_terminal|terminalmod:lime_terminal|terminalmod:pink_terminal|terminalmod:gray_terminal|terminalmod:light_gray_terminal|terminalmod:cyan_terminal|terminalmod:purple_terminal|terminalmod:blue_terminal|terminalmod:brown_terminal|terminalmod:green_terminal|terminalmod:red_terminal|terminalmod:black_terminal", "minecraft:lime_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("terminalmod:magenta_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:magenta_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("terminalmod:magenta_terminal_block", 1, false, new String[]{"minecraft:iron_block", "terminalmod:magenta_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("terminalmod:magenta_terminal", 1, true, new String[]{"terminalmod:terminal|terminalmod:white_terminal|terminalmod:orange_terminal|terminalmod:magenta_terminal|terminalmod:light_blue_terminal|terminalmod:yellow_terminal|terminalmod:lime_terminal|terminalmod:pink_terminal|terminalmod:gray_terminal|terminalmod:light_gray_terminal|terminalmod:cyan_terminal|terminalmod:purple_terminal|terminalmod:blue_terminal|terminalmod:brown_terminal|terminalmod:green_terminal|terminalmod:red_terminal|terminalmod:black_terminal", "minecraft:magenta_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("terminalmod:magnet_upgrade_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:compass", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:mangrove_forest_chip", 1, false, new String[]{"minecraft:mangrove_propagule", "minecraft:diamond_axe", "minecraft:shears", "minecraft:paper", "terminalmod:basic_chip", "minecraft:paper", "", "", ""});
        addRecipe("terminalmod:modular_card", 2, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:paper", "minecraft:redstone", "", "minecraft:iron_ingot", ""});
        addRecipe("terminalmod:modular_harvest_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:paper", "minecraft:wheat", "", "minecraft:iron_ingot", ""});
        addRecipe("terminalmod:modular_ranching_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:paper", "minecraft:lead", "", "minecraft:iron_ingot", ""});
        addRecipe("terminalmod:nether_wart_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:nether_wart", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:oak_forest_chip", 1, false, new String[]{"minecraft:oak_sapling", "minecraft:diamond_axe", "minecraft:shears", "minecraft:paper", "terminalmod:basic_chip", "minecraft:paper", "", "", ""});
        addRecipe("terminalmod:orange_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:orange_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("terminalmod:orange_terminal_block", 1, false, new String[]{"minecraft:iron_block", "terminalmod:orange_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("terminalmod:orange_terminal", 1, true, new String[]{"terminalmod:terminal|terminalmod:white_terminal|terminalmod:orange_terminal|terminalmod:magenta_terminal|terminalmod:light_blue_terminal|terminalmod:yellow_terminal|terminalmod:lime_terminal|terminalmod:pink_terminal|terminalmod:gray_terminal|terminalmod:light_gray_terminal|terminalmod:cyan_terminal|terminalmod:purple_terminal|terminalmod:blue_terminal|terminalmod:brown_terminal|terminalmod:green_terminal|terminalmod:red_terminal|terminalmod:black_terminal", "minecraft:orange_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("terminalmod:pale_oak_forest_chip", 1, false, new String[]{"minecraft:pale_oak_sapling", "minecraft:diamond_axe", "minecraft:shears", "minecraft:paper", "terminalmod:basic_chip", "minecraft:paper", "", "", ""});
    }

    private static void registerChunk3() {
        addRecipe("terminalmod:pink_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:pink_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("terminalmod:pink_terminal_block", 1, false, new String[]{"minecraft:iron_block", "terminalmod:pink_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("terminalmod:pink_terminal", 1, true, new String[]{"terminalmod:terminal|terminalmod:white_terminal|terminalmod:orange_terminal|terminalmod:magenta_terminal|terminalmod:light_blue_terminal|terminalmod:yellow_terminal|terminalmod:lime_terminal|terminalmod:pink_terminal|terminalmod:gray_terminal|terminalmod:light_gray_terminal|terminalmod:cyan_terminal|terminalmod:purple_terminal|terminalmod:blue_terminal|terminalmod:brown_terminal|terminalmod:green_terminal|terminalmod:red_terminal|terminalmod:black_terminal", "minecraft:pink_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("terminalmod:potato_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:potato", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:power_cable", 8, false, new String[]{"minecraft:copper_ingot|minecraft:iron_ingot", "minecraft:copper_ingot|minecraft:iron_ingot", "minecraft:copper_ingot|minecraft:iron_ingot", "minecraft:redstone", "minecraft:glass", "minecraft:redstone", "minecraft:copper_ingot|minecraft:iron_ingot", "minecraft:copper_ingot|minecraft:iron_ingot", "minecraft:copper_ingot|minecraft:iron_ingot"});
        addRecipe("terminalmod:pumpkin_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:pumpkin_seeds", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:purple_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:purple_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("terminalmod:purple_terminal_block", 1, false, new String[]{"minecraft:iron_block", "terminalmod:purple_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("terminalmod:purple_terminal", 1, true, new String[]{"terminalmod:terminal|terminalmod:white_terminal|terminalmod:orange_terminal|terminalmod:magenta_terminal|terminalmod:light_blue_terminal|terminalmod:yellow_terminal|terminalmod:lime_terminal|terminalmod:pink_terminal|terminalmod:gray_terminal|terminalmod:light_gray_terminal|terminalmod:cyan_terminal|terminalmod:purple_terminal|terminalmod:blue_terminal|terminalmod:brown_terminal|terminalmod:green_terminal|terminalmod:red_terminal|terminalmod:black_terminal", "minecraft:purple_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("terminalmod:red_mushroom_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:red_mushroom", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:red_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:red_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("terminalmod:red_terminal_block", 1, false, new String[]{"minecraft:iron_block", "terminalmod:red_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("terminalmod:red_terminal", 1, true, new String[]{"terminalmod:terminal|terminalmod:white_terminal|terminalmod:orange_terminal|terminalmod:magenta_terminal|terminalmod:light_blue_terminal|terminalmod:yellow_terminal|terminalmod:lime_terminal|terminalmod:pink_terminal|terminalmod:gray_terminal|terminalmod:light_gray_terminal|terminalmod:cyan_terminal|terminalmod:purple_terminal|terminalmod:blue_terminal|terminalmod:brown_terminal|terminalmod:green_terminal|terminalmod:red_terminal|terminalmod:black_terminal", "minecraft:red_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("terminalmod:smelter_upgrade_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:furnace", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:smithing_upgrade_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:smithing_table", "minecraft:redstone", "", "terminalmod:modular_card", ""});
        addRecipe("terminalmod:speed_upgrade", 1, false, new String[]{"", "minecraft:redstone", "", "minecraft:sugar", "terminalmod:modular_card", "minecraft:sugar", "", "minecraft:gold_ingot", ""});
        addRecipe("terminalmod:spruce_forest_chip", 1, false, new String[]{"minecraft:spruce_sapling", "minecraft:diamond_axe", "minecraft:shears", "minecraft:paper", "terminalmod:basic_chip", "minecraft:paper", "", "", ""});
        addRecipe("terminalmod:stack_upgrade", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "terminalmod:modular_card", "minecraft:redstone", "", "minecraft:chest", ""});
        addRecipe("terminalmod:stonecutter_upgrade_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:stonecutter", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:sugar_cane_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:sugar_cane", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:sweet_berry_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:sweet_berries", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:tank_valve", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:comparator", "minecraft:iron_ingot", "terminalmod:fluid_pipe", "terminalmod:fluid_tank", "terminalmod:fluid_pipe", "minecraft:iron_ingot", "minecraft:comparator", "minecraft:iron_ingot"});
        addRecipe("terminalmod:terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("terminalmod:terminal_block", 1, false, new String[]{"minecraft:iron_block", "terminalmod:terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("terminalmod:terminal_generator", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:redstone", "minecraft:iron_ingot", "minecraft:copper_ingot", "minecraft:furnace", "minecraft:copper_ingot", "minecraft:iron_ingot", "minecraft:redstone", "minecraft:iron_ingot"});
        addRecipe("terminalmod:terminal_guidebook", 1, true, new String[]{"minecraft:book", "terminalmod:basic_chip", "", "", "", "", "", "", ""});
        addRecipe("terminalmod:torchflower_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:torchflower_seeds", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:trading_hall_upgrade_card", 1, false, new String[]{"", "minecraft:emerald", "", "minecraft:redstone", "terminalmod:modular_card", "minecraft:redstone", "", "minecraft:gold_ingot", ""});
        addRecipe("terminalmod:trading_hall_upgrade_card", 1, false, new String[]{"", "minecraft:emerald", "", "minecraft:redstone", "minecraft:gold_ingot", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:universal_cable", 4, false, new String[]{"terminalmod:item_pipe", "terminalmod:fluid_pipe", "terminalmod:power_cable", "", "minecraft:diamond", "", "", "", ""});
    }

    private static void registerChunk4() {
        addRecipe("terminalmod:villager_capsule", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:glass", "minecraft:emerald", "minecraft:glass", "", "minecraft:iron_ingot", ""});
        addRecipe("terminalmod:warped_fungus_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:warped_fungus", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:watermelon_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:melon_seeds", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:wheat_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:wheat_seeds", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("terminalmod:white_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:white_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("terminalmod:white_terminal_block", 1, false, new String[]{"minecraft:iron_block", "terminalmod:white_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("terminalmod:white_terminal", 1, true, new String[]{"terminalmod:terminal|terminalmod:white_terminal|terminalmod:orange_terminal|terminalmod:magenta_terminal|terminalmod:light_blue_terminal|terminalmod:yellow_terminal|terminalmod:lime_terminal|terminalmod:pink_terminal|terminalmod:gray_terminal|terminalmod:light_gray_terminal|terminalmod:cyan_terminal|terminalmod:purple_terminal|terminalmod:blue_terminal|terminalmod:brown_terminal|terminalmod:green_terminal|terminalmod:red_terminal|terminalmod:black_terminal", "minecraft:white_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("terminalmod:wireless_upgrade_card", 1, false, new String[]{"minecraft:redstone", "minecraft:comparator", "minecraft:redstone", "minecraft:paper", "minecraft:lodestone", "minecraft:paper", "minecraft:leather", "minecraft:leather", "minecraft:leather"});
        addRecipe("terminalmod:wrench", 1, false, new String[]{"", "minecraft:iron_ingot", "", "", "minecraft:copper_ingot", "minecraft:iron_ingot", "minecraft:copper_ingot", "", ""});
        addRecipe("terminalmod:yellow_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:yellow_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("terminalmod:yellow_terminal_block", 1, false, new String[]{"minecraft:iron_block", "terminalmod:yellow_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("terminalmod:yellow_terminal", 1, true, new String[]{"terminalmod:terminal|terminalmod:white_terminal|terminalmod:orange_terminal|terminalmod:magenta_terminal|terminalmod:light_blue_terminal|terminalmod:yellow_terminal|terminalmod:lime_terminal|terminalmod:pink_terminal|terminalmod:gray_terminal|terminalmod:light_gray_terminal|terminalmod:cyan_terminal|terminalmod:purple_terminal|terminalmod:blue_terminal|terminalmod:brown_terminal|terminalmod:green_terminal|terminalmod:red_terminal|terminalmod:black_terminal", "minecraft:yellow_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("terminalmod:empty_canister", 2, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:glass_pane", "minecraft:copper_ingot", "minecraft:glass_pane", "", "minecraft:iron_ingot", ""});
        addRecipe("terminalmod:mob_grind_module", 1, false, new String[]{"minecraft:redstone", "minecraft:gold_ingot", "minecraft:redstone", "terminalmod:empty_canister", "terminalmod:basic_chip", "minecraft:diamond", "minecraft:redstone", "minecraft:gold_ingot", "minecraft:redstone"});
        addRecipe("terminalmod:essence_chamber", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:glass", "minecraft:iron_ingot", "minecraft:amethyst_shard", "terminalmod:basic_chip", "minecraft:amethyst_shard", "minecraft:smooth_stone", "minecraft:iron_ingot", "minecraft:smooth_stone"});
        addRecipe("terminalmod:compression_machine", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:piston", "minecraft:iron_ingot", "minecraft:iron_ingot", "terminalmod:basic_chip", "minecraft:iron_ingot", "minecraft:obsidian", "minecraft:smooth_stone", "minecraft:obsidian"});
        addRecipe("terminalmod:basic_crusher", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:furnace", "minecraft:iron_ingot", "minecraft:copper_ingot", "minecraft:piston", "minecraft:copper_ingot", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("terminalmod:induction_crusher", 1, false, new String[]{"terminalmod:tin_ingot", "minecraft:gold_ingot", "terminalmod:tin_ingot", "minecraft:redstone", "terminalmod:basic_crusher", "minecraft:redstone", "terminalmod:tin_ingot", "minecraft:gold_ingot", "terminalmod:tin_ingot"});
        // Tiered Generators
        addRecipe("terminalmod:copper_generator", 1, false, new String[]{"minecraft:copper_block", "terminalmod:tin_ingot", "minecraft:copper_block", "minecraft:redstone_block", "terminalmod:fluid_generator", "minecraft:redstone_block", "minecraft:copper_block", "terminalmod:tin_ingot", "minecraft:copper_block"});
        addRecipe("terminalmod:iron_generator", 1, false, new String[]{"minecraft:iron_block", "terminalmod:tin_block", "minecraft:iron_block", "minecraft:repeater", "terminalmod:copper_generator", "minecraft:repeater", "minecraft:iron_block", "minecraft:redstone_block", "minecraft:iron_block"});
        addRecipe("terminalmod:gold_generator", 1, false, new String[]{"minecraft:gold_block", "minecraft:blaze_rod", "minecraft:gold_block", "minecraft:comparator", "terminalmod:iron_generator", "minecraft:comparator", "minecraft:gold_block", "minecraft:glowstone", "minecraft:gold_block"});
        addRecipe("terminalmod:emerald_generator", 1, false, new String[]{"minecraft:emerald_block", "minecraft:ender_pearl", "minecraft:emerald_block", "minecraft:obsidian", "terminalmod:gold_generator", "minecraft:obsidian", "minecraft:emerald_block", "minecraft:ender_pearl", "minecraft:emerald_block"});
        addRecipe("terminalmod:diamond_generator", 1, false, new String[]{"minecraft:diamond_block", "minecraft:ender_eye", "minecraft:diamond_block", "minecraft:crying_obsidian", "terminalmod:emerald_generator", "minecraft:crying_obsidian", "minecraft:diamond_block", "minecraft:ender_eye", "minecraft:diamond_block"});
        addRecipe("terminalmod:nether_star_generator", 1, false, new String[]{"minecraft:nether_star", "minecraft:end_crystal", "minecraft:nether_star", "minecraft:netherite_block", "terminalmod:netherite_generator", "minecraft:netherite_block", "minecraft:nether_star", "minecraft:end_crystal", "minecraft:nether_star"});
        // Tiered Fluid Tanks
        addRecipe("terminalmod:copper_fluid_tank", 1, false, new String[]{"minecraft:copper_block", "minecraft:glass", "minecraft:copper_block", "minecraft:glass", "terminalmod:fluid_tank", "minecraft:glass", "minecraft:copper_block", "minecraft:glass", "minecraft:copper_block"});
        addRecipe("terminalmod:iron_fluid_tank", 1, false, new String[]{"minecraft:iron_block", "minecraft:glass", "minecraft:iron_block", "terminalmod:tin_ingot", "terminalmod:copper_fluid_tank", "terminalmod:tin_ingot", "minecraft:iron_block", "minecraft:glass", "minecraft:iron_block"});
        addRecipe("terminalmod:gold_fluid_tank", 1, false, new String[]{"minecraft:gold_block", "minecraft:tinted_glass", "minecraft:gold_block", "terminalmod:tin_block", "terminalmod:iron_fluid_tank", "terminalmod:tin_block", "minecraft:gold_block", "minecraft:tinted_glass", "minecraft:gold_block"});
        addRecipe("terminalmod:emerald_fluid_tank", 1, false, new String[]{"minecraft:emerald_block", "minecraft:tinted_glass", "minecraft:emerald_block", "minecraft:ender_pearl", "terminalmod:gold_fluid_tank", "minecraft:ender_pearl", "minecraft:emerald_block", "minecraft:tinted_glass", "minecraft:emerald_block"});
        addRecipe("terminalmod:diamond_fluid_tank", 1, false, new String[]{"minecraft:diamond_block", "minecraft:tinted_glass", "minecraft:diamond_block", "minecraft:obsidian", "terminalmod:emerald_fluid_tank", "minecraft:obsidian", "minecraft:diamond_block", "minecraft:tinted_glass", "minecraft:diamond_block"});
    }

    private static void init() {
        if (initialized) return;
        initialized = true;
        registerChunk0();
        registerChunk1();
        registerChunk2();
        registerChunk3();
        registerChunk4();
    }

    private static void addRecipe(String resultId, int count, boolean isShapeless, String[] slotDefs) {
        DisplaySlot[] grid = new DisplaySlot[9];
        for (int i = 0; i < 9; i++) {
            String def = (i < slotDefs.length && slotDefs[i] != null) ? slotDefs[i] : "";
            if (def.isEmpty()) {
                grid[i] = new DisplaySlot(Collections.emptyList());
            } else {
                String[] parts = def.split("\\|");
                List<ItemStack> list = new ArrayList<>();
                for (String part : parts) {
                    if (part != null) {
                        String trimmed = part.trim();
                        if (!trimmed.isEmpty()) {
                            Identifier id = Identifier.tryParse(trimmed);
                            if (id != null) {
                                Item it = BuiltInRegistries.ITEM.get(id).map(Holder::value).orElse(Items.AIR);
                                if (it != Items.AIR) list.add(new ItemStack(it));
                            }
                        }
                    }
                }
                grid[i] = new DisplaySlot(list);
            }
        }
        DisplayRecipe r = new DisplayRecipe(resultId, count, isShapeless, grid);
        RECIPES_BY_RESULT.computeIfAbsent(resultId, k -> new ArrayList<>()).add(r);
    }
}
