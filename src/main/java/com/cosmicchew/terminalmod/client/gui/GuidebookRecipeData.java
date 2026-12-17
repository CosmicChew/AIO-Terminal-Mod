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
        if (id.endsWith("_canister") && !id.equals("aioterminalmod:empty_canister")) {
            return "§6Compression Machine§r\nCompressed in the Compression Machine by inserting this mob's Core and an Empty Canister.";
        }
        if (id.equals("aioterminalmod:iron_dust")) {
            return "§aCrushing Recipe§r\nObtained by crushing Raw Iron (2x), Iron Ore (2x), or Block of Raw Iron (18x) in the Basic or Induction Crusher. Smelts 1:1 into Iron Ingot.";
        }
        if (id.equals("aioterminalmod:copper_dust")) {
            return "§aCrushing Recipe§r\nObtained by crushing Raw Copper (2x), Copper Ore (6x), or Block of Raw Copper (18x) in the Basic or Induction Crusher. Smelts 1:1 into Copper Ingot.";
        }
        if (id.equals("aioterminalmod:gold_dust")) {
            return "§aCrushing Recipe§r\nObtained by crushing Raw Gold (2x), Gold Ore (2x), or Block of Raw Gold (18x) in the Basic or Induction Crusher. Smelts 1:1 into Gold Ingot.";
        }
        if (id.equals("aioterminalmod:basic_crusher")) {
            return "§6Steam-Powered Machine§r\nEarly-game crusher using solid fuel and water to generate pressure for ore doubling.";
        }
        if (id.equals("aioterminalmod:induction_crusher")) {
            return "§bElectric Crusher§r\nAdvanced machine using FE + Water to crush ores at 2x speed.";
        }
        if (id.equals("aioterminalmod:tin_dust")) {
            return "§aCrushing Recipe§r\nObtained by crushing Raw Tin (2x), Tin Ore (2x), or Block of Raw Tin (18x) in the Basic or Induction Crusher. Smelts 1:1 into Tin Ingot.";
        }
        return switch (id) {
            case "aioterminalmod:netherite_disk_drive" -> "§dSmithing Table Upgrade§r\nPlace a Diamond Item Storage Drive + Netherite Upgrade Smithing Template + Netherite Ingot in a Smithing Table. Preserves 100% of stored items and partition filters!";
            case "aioterminalmod:netherite_fluid_drive" -> "§dSmithing Table Upgrade§r\nPlace a Diamond Fluid Storage Drive + Netherite Upgrade Smithing Template + Netherite Ingot in a Smithing Table. Preserves 100% of stored fluids and partition filters!";
            case "aioterminalmod:netherite_power_drive" -> "§dSmithing Table Upgrade§r\nPlace a Diamond Power Bank Drive + Netherite Upgrade Smithing Template + Netherite Ingot in a Smithing Table. Preserves 100% of stored FE!";
            case "aioterminalmod:netherite_fluid_tank" -> "§dSmithing Table Upgrade§r\nPlace a Diamond Fluid Tank + Netherite Upgrade Smithing Template + Netherite Ingot in a Smithing Table. Preserves 100% of stored fluid! Capacity: 1,280,000 mB/block.";
            case "aioterminalmod:netherite_generator" -> "§dSmithing Table Upgrade§r\nPlace a Diamond Generator + Netherite Upgrade Smithing Template + Netherite Ingot in a Smithing Table. Lava-only: 25,000 FE/t base, 1,280,000 mB tank, 25M FE buffer.";
            case "aioterminalmod:creative_terminal" -> "§eCreative Mode Only§r\nAccessible via Creative Inventory (AIO Terminal tab) or operator commands.";
            case "aioterminalmod:creative_disk_drive" -> "§eCreative Mode Only§r\nInfinite item storage disk with unmetered read and write capacity.";
            case "aioterminalmod:creative_fluid_drive" -> "§eCreative Mode Only§r\nInfinite fluid storage disk with unmetered read and write capacity.";
            case "aioterminalmod:creative_energy_cell" -> "§eCreative Mode Only§r\nInfinite Forge Energy (FE) power cell actively pushing power across all 6 block faces.";
            case "aioterminalmod:animal_capture_capsule" -> null;
            case "aioterminalmod:animal_capture_capsule_filled" -> "§aObtained in World§r\nRight-click any supported adult passive animal (Cow, Sheep, Chicken, Bee, Squid, Frog, or Sniffer) with an empty Animal Capture Capsule to capture it.";
            case "aioterminalmod:mek_solar_module" -> "§eAIO Workbench Tier Upgrade§r\nDock any AIO Mek Suit piece (Helmet, Chestplate, Leggings, or Boots) in an AIO Workbench and insert this module into the Tier slot. Preserves all FE, modular cards, and enchantments; unlocks passive FE/AE/J Inventory Power Sharing!";
            case "aioterminalmod:mek_nuclear_module" -> "§aAIO Workbench Tier Upgrade§r\nDock any AIO Mek Suit piece (Helmet, Chestplate, Leggings, or Boots) in an AIO Workbench and insert this module into the Tier slot. Preserves all FE, modular cards, and enchantments; unlocks passive FE/AE/J Inventory Power Sharing!";
            case "aioterminalmod:aio_workbench" -> "§bAIO Mek Suit Hardware Station§r\nDock any AIO Mek Suit piece to install Charge Tier Upgrades (Solar / Nuclear) and per-piece Modular Upgrade Cards while preserving all stored FE, enchantments, and custom data.";
            case "aioterminalmod:water_source", "aioterminalmod:lava_source", "aioterminalmod:milk_source", "aioterminalmod:xp_source" -> "§bSystem Component§r\nInternal infinite fluid source block used in creative systems and fluid interfaces.";
            default -> null;
        };
    }

    private static void registerChunk0() {
        addRecipe("aioterminalmod:acacia_forest_chip", 1, false, new String[]{"minecraft:acacia_sapling", "minecraft:diamond_axe", "minecraft:shears", "minecraft:paper", "aioterminalmod:basic_chip", "minecraft:paper", "", "", ""});
        addRecipe("aioterminalmod:animal_capture_capsule", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:glass", "minecraft:lead", "minecraft:glass", "", "minecraft:iron_ingot", ""});
        addRecipe("aioterminalmod:anvil_upgrade_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:anvil", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:autocrafting_upgrade_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:crafting_table", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:bamboo_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:bamboo", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:basic_chip", 2, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:paper", "minecraft:redstone", "", "minecraft:iron_ingot", ""});
        addRecipe("aioterminalmod:beetroot_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:beetroot_seeds", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:birch_forest_chip", 1, false, new String[]{"minecraft:birch_sapling", "minecraft:diamond_axe", "minecraft:shears", "minecraft:paper", "aioterminalmod:basic_chip", "minecraft:paper", "", "", ""});
        addRecipe("aioterminalmod:black_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:black_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:black_terminal_block", 1, false, new String[]{"minecraft:iron_block", "aioterminalmod:black_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:black_terminal", 1, true, new String[]{"aioterminalmod:terminal|aioterminalmod:white_terminal|aioterminalmod:orange_terminal|aioterminalmod:magenta_terminal|aioterminalmod:light_blue_terminal|aioterminalmod:yellow_terminal|aioterminalmod:lime_terminal|aioterminalmod:pink_terminal|aioterminalmod:gray_terminal|aioterminalmod:light_gray_terminal|aioterminalmod:cyan_terminal|aioterminalmod:purple_terminal|aioterminalmod:blue_terminal|aioterminalmod:brown_terminal|aioterminalmod:green_terminal|aioterminalmod:red_terminal|aioterminalmod:black_terminal", "minecraft:black_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("aioterminalmod:block_magnet_upgrade_card", 1, false, new String[]{"", "minecraft:iron_block", "", "minecraft:redstone", "aioterminalmod:magnet_upgrade_card", "minecraft:redstone", "", "aioterminalmod:modular_card", ""});
        addRecipe("aioterminalmod:blue_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:blue_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:blue_terminal_block", 1, false, new String[]{"minecraft:iron_block", "aioterminalmod:blue_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:blue_terminal", 1, true, new String[]{"aioterminalmod:terminal|aioterminalmod:white_terminal|aioterminalmod:orange_terminal|aioterminalmod:magenta_terminal|aioterminalmod:light_blue_terminal|aioterminalmod:yellow_terminal|aioterminalmod:lime_terminal|aioterminalmod:pink_terminal|aioterminalmod:gray_terminal|aioterminalmod:light_gray_terminal|aioterminalmod:cyan_terminal|aioterminalmod:purple_terminal|aioterminalmod:blue_terminal|aioterminalmod:brown_terminal|aioterminalmod:green_terminal|aioterminalmod:red_terminal|aioterminalmod:black_terminal", "minecraft:blue_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("aioterminalmod:brewing_upgrade_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:brewing_stand", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:brown_mushroom_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:brown_mushroom", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:brown_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:brown_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:brown_terminal_block", 1, false, new String[]{"minecraft:iron_block", "aioterminalmod:brown_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:brown_terminal", 1, true, new String[]{"aioterminalmod:terminal|aioterminalmod:white_terminal|aioterminalmod:orange_terminal|aioterminalmod:magenta_terminal|aioterminalmod:light_blue_terminal|aioterminalmod:yellow_terminal|aioterminalmod:lime_terminal|aioterminalmod:pink_terminal|aioterminalmod:gray_terminal|aioterminalmod:light_gray_terminal|aioterminalmod:cyan_terminal|aioterminalmod:purple_terminal|aioterminalmod:blue_terminal|aioterminalmod:brown_terminal|aioterminalmod:green_terminal|aioterminalmod:red_terminal|aioterminalmod:black_terminal", "minecraft:brown_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("aioterminalmod:cactus_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:cactus", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:carrot_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:carrot", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:cartography_upgrade_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:cartography_table", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:cherry_forest_chip", 1, false, new String[]{"minecraft:cherry_sapling", "minecraft:diamond_axe", "minecraft:shears", "minecraft:paper", "aioterminalmod:basic_chip", "minecraft:paper", "", "", ""});
        addRecipe("aioterminalmod:cocoa_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:cocoa_beans", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:copper_disk_drive", 1, false, new String[]{"minecraft:stone", "minecraft:paper", "minecraft:stone", "minecraft:iron_ingot", "minecraft:copper_ingot", "minecraft:redstone", "minecraft:clay_ball", "minecraft:leather", "minecraft:clay_ball"});
        addRecipe("aioterminalmod:copper_fluid_drive", 1, false, new String[]{"minecraft:stone", "minecraft:bucket", "minecraft:stone", "minecraft:iron_ingot", "minecraft:copper_ingot", "minecraft:redstone", "minecraft:clay_ball", "minecraft:leather", "minecraft:clay_ball"});
        addRecipe("aioterminalmod:crimson_fungus_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:crimson_fungus", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:cyan_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:cyan_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:cyan_terminal_block", 1, false, new String[]{"minecraft:iron_block", "aioterminalmod:cyan_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
    }

    private static void registerChunk1() {
        addRecipe("aioterminalmod:cyan_terminal", 1, true, new String[]{"aioterminalmod:terminal|aioterminalmod:white_terminal|aioterminalmod:orange_terminal|aioterminalmod:magenta_terminal|aioterminalmod:light_blue_terminal|aioterminalmod:yellow_terminal|aioterminalmod:lime_terminal|aioterminalmod:pink_terminal|aioterminalmod:gray_terminal|aioterminalmod:light_gray_terminal|aioterminalmod:cyan_terminal|aioterminalmod:purple_terminal|aioterminalmod:blue_terminal|aioterminalmod:brown_terminal|aioterminalmod:green_terminal|aioterminalmod:red_terminal|aioterminalmod:black_terminal", "minecraft:cyan_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("aioterminalmod:dark_oak_forest_chip", 1, false, new String[]{"minecraft:dark_oak_sapling", "minecraft:diamond_axe", "minecraft:shears", "minecraft:paper", "aioterminalmod:basic_chip", "minecraft:paper", "", "", ""});
        addRecipe("aioterminalmod:diamond_disk_drive", 1, false, new String[]{"minecraft:stone", "minecraft:paper", "minecraft:stone", "minecraft:iron_ingot", "minecraft:diamond", "minecraft:redstone", "minecraft:clay_ball", "minecraft:leather", "minecraft:clay_ball"});
        addRecipe("aioterminalmod:diamond_disk_drive", 1, false, new String[]{"minecraft:diamond", "minecraft:diamond", "minecraft:diamond", "minecraft:diamond", "aioterminalmod:emerald_disk_drive", "minecraft:diamond", "minecraft:diamond", "minecraft:diamond", "minecraft:diamond"});
        addRecipe("aioterminalmod:diamond_fluid_drive", 1, false, new String[]{"minecraft:stone", "minecraft:bucket", "minecraft:stone", "minecraft:iron_ingot", "minecraft:diamond", "minecraft:redstone", "minecraft:clay_ball", "minecraft:leather", "minecraft:clay_ball"});
        addRecipe("aioterminalmod:disk_workbench", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:copper_ingot", "minecraft:iron_ingot", "minecraft:redstone", "minecraft:crafting_table", "minecraft:redstone", "minecraft:iron_ingot", "minecraft:copper_ingot", "minecraft:iron_ingot"});
        addRecipe("aioterminalmod:drive_bay", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:chest", "minecraft:iron_ingot", "minecraft:redstone", "minecraft:quartz", "minecraft:redstone", "minecraft:iron_ingot", "minecraft:chest", "minecraft:iron_ingot"});
        addRecipe("aioterminalmod:emerald_disk_drive", 1, false, new String[]{"minecraft:stone", "minecraft:paper", "minecraft:stone", "minecraft:iron_ingot", "minecraft:emerald", "minecraft:redstone", "minecraft:clay_ball", "minecraft:leather", "minecraft:clay_ball"});
        addRecipe("aioterminalmod:emerald_disk_drive", 1, false, new String[]{"minecraft:emerald", "minecraft:emerald", "minecraft:emerald", "minecraft:emerald", "aioterminalmod:gold_disk_drive", "minecraft:emerald", "minecraft:emerald", "minecraft:emerald", "minecraft:emerald"});
        addRecipe("aioterminalmod:emerald_fluid_drive", 1, false, new String[]{"minecraft:stone", "minecraft:bucket", "minecraft:stone", "minecraft:iron_ingot", "minecraft:emerald", "minecraft:redstone", "minecraft:clay_ball", "minecraft:leather", "minecraft:clay_ball"});
        addRecipe("aioterminalmod:enchanting_upgrade_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:enchanting_table", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:energy_cell", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:redstone_block", "minecraft:iron_ingot", "minecraft:copper_ingot", "aioterminalmod:power_cable", "minecraft:copper_ingot", "minecraft:iron_ingot", "minecraft:redstone_block", "minecraft:iron_ingot"});
        addRecipe("aioterminalmod:fluid_generator", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:bucket", "minecraft:iron_ingot", "minecraft:copper_ingot", "aioterminalmod:terminal_generator", "minecraft:copper_ingot", "minecraft:iron_ingot", "minecraft:redstone_block", "minecraft:iron_ingot"});
        addRecipe("aioterminalmod:fluid_pipe", 8, false, new String[]{"minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:glass", "minecraft:glass", "minecraft:glass", "minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:iron_ingot"});
        addRecipe("aioterminalmod:fluid_tank", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:glass", "minecraft:iron_ingot", "minecraft:glass", "minecraft:bucket", "minecraft:glass", "minecraft:iron_ingot", "minecraft:glass", "minecraft:iron_ingot"});
        addRecipe("aioterminalmod:generator_efficiency_upgrade", 1, false, new String[]{"", "minecraft:emerald", "", "minecraft:diamond", "aioterminalmod:modular_card", "minecraft:diamond", "", "minecraft:gold_ingot", ""});
        addRecipe("aioterminalmod:generator_speed_upgrade", 1, false, new String[]{"", "minecraft:redstone", "", "minecraft:blaze_powder", "aioterminalmod:modular_card", "minecraft:blaze_powder", "", "minecraft:gold_ingot", ""});
        addRecipe("aioterminalmod:glow_berry_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:glow_berries", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:gold_disk_drive", 1, false, new String[]{"minecraft:stone", "minecraft:paper", "minecraft:stone", "minecraft:iron_ingot", "minecraft:gold_ingot", "minecraft:redstone", "minecraft:clay_ball", "minecraft:leather", "minecraft:clay_ball"});
        addRecipe("aioterminalmod:gold_disk_drive", 1, false, new String[]{"minecraft:gold_ingot", "minecraft:gold_ingot", "minecraft:gold_ingot", "minecraft:gold_ingot", "aioterminalmod:iron_disk_drive", "minecraft:gold_ingot", "minecraft:gold_ingot", "minecraft:gold_ingot", "minecraft:gold_ingot"});
        addRecipe("aioterminalmod:gold_fluid_drive", 1, false, new String[]{"minecraft:stone", "minecraft:bucket", "minecraft:stone", "minecraft:iron_ingot", "minecraft:gold_ingot", "minecraft:redstone", "minecraft:clay_ball", "minecraft:leather", "minecraft:clay_ball"});
        addRecipe("aioterminalmod:gray_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:gray_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:gray_terminal_block", 1, false, new String[]{"minecraft:iron_block", "aioterminalmod:gray_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:gray_terminal", 1, true, new String[]{"aioterminalmod:terminal|aioterminalmod:white_terminal|aioterminalmod:orange_terminal|aioterminalmod:magenta_terminal|aioterminalmod:light_blue_terminal|aioterminalmod:yellow_terminal|aioterminalmod:lime_terminal|aioterminalmod:pink_terminal|aioterminalmod:gray_terminal|aioterminalmod:light_gray_terminal|aioterminalmod:cyan_terminal|aioterminalmod:purple_terminal|aioterminalmod:blue_terminal|aioterminalmod:brown_terminal|aioterminalmod:green_terminal|aioterminalmod:red_terminal|aioterminalmod:black_terminal", "minecraft:gray_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("aioterminalmod:green_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:green_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:green_terminal_block", 1, false, new String[]{"minecraft:iron_block", "aioterminalmod:green_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:green_terminal", 1, true, new String[]{"aioterminalmod:terminal|aioterminalmod:white_terminal|aioterminalmod:orange_terminal|aioterminalmod:magenta_terminal|aioterminalmod:light_blue_terminal|aioterminalmod:yellow_terminal|aioterminalmod:lime_terminal|aioterminalmod:pink_terminal|aioterminalmod:gray_terminal|aioterminalmod:light_gray_terminal|aioterminalmod:cyan_terminal|aioterminalmod:purple_terminal|aioterminalmod:blue_terminal|aioterminalmod:brown_terminal|aioterminalmod:green_terminal|aioterminalmod:red_terminal|aioterminalmod:black_terminal", "minecraft:green_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("aioterminalmod:grindstone_upgrade_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:grindstone", "minecraft:redstone", "", "minecraft:stone", ""});
        addRecipe("aioterminalmod:iron_disk_drive", 1, false, new String[]{"minecraft:stone", "minecraft:paper", "minecraft:stone", "minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:redstone", "minecraft:clay_ball", "minecraft:leather", "minecraft:clay_ball"});
        addRecipe("aioterminalmod:iron_disk_drive", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:iron_ingot", "aioterminalmod:copper_disk_drive", "minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:iron_ingot"});
    }

    private static void registerChunk2() {
        addRecipe("aioterminalmod:iron_fluid_drive", 1, false, new String[]{"minecraft:stone", "minecraft:bucket", "minecraft:stone", "minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:redstone", "minecraft:clay_ball", "minecraft:leather", "minecraft:clay_ball"});
        addRecipe("aioterminalmod:item_pipe", 8, false, new String[]{"minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:glass_pane", "minecraft:chest", "minecraft:glass_pane", "minecraft:iron_ingot", "minecraft:iron_ingot", "minecraft:iron_ingot"});
        addRecipe("aioterminalmod:jungle_forest_chip", 1, false, new String[]{"minecraft:jungle_sapling", "minecraft:diamond_axe", "minecraft:shears", "minecraft:paper", "aioterminalmod:basic_chip", "minecraft:paper", "", "", ""});
        addRecipe("aioterminalmod:kelp_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:kelp", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:light_blue_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:light_blue_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:light_blue_terminal_block", 1, false, new String[]{"minecraft:iron_block", "aioterminalmod:light_blue_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:light_blue_terminal", 1, true, new String[]{"aioterminalmod:terminal|aioterminalmod:white_terminal|aioterminalmod:orange_terminal|aioterminalmod:magenta_terminal|aioterminalmod:light_blue_terminal|aioterminalmod:yellow_terminal|aioterminalmod:lime_terminal|aioterminalmod:pink_terminal|aioterminalmod:gray_terminal|aioterminalmod:light_gray_terminal|aioterminalmod:cyan_terminal|aioterminalmod:purple_terminal|aioterminalmod:blue_terminal|aioterminalmod:brown_terminal|aioterminalmod:green_terminal|aioterminalmod:red_terminal|aioterminalmod:black_terminal", "minecraft:light_blue_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("aioterminalmod:light_gray_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:light_gray_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:light_gray_terminal_block", 1, false, new String[]{"minecraft:iron_block", "aioterminalmod:light_gray_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:light_gray_terminal", 1, true, new String[]{"aioterminalmod:terminal|aioterminalmod:white_terminal|aioterminalmod:orange_terminal|aioterminalmod:magenta_terminal|aioterminalmod:light_blue_terminal|aioterminalmod:yellow_terminal|aioterminalmod:lime_terminal|aioterminalmod:pink_terminal|aioterminalmod:gray_terminal|aioterminalmod:light_gray_terminal|aioterminalmod:cyan_terminal|aioterminalmod:purple_terminal|aioterminalmod:blue_terminal|aioterminalmod:brown_terminal|aioterminalmod:green_terminal|aioterminalmod:red_terminal|aioterminalmod:black_terminal", "minecraft:light_gray_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("aioterminalmod:lime_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:lime_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:lime_terminal_block", 1, false, new String[]{"minecraft:iron_block", "aioterminalmod:lime_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:lime_terminal", 1, true, new String[]{"aioterminalmod:terminal|aioterminalmod:white_terminal|aioterminalmod:orange_terminal|aioterminalmod:magenta_terminal|aioterminalmod:light_blue_terminal|aioterminalmod:yellow_terminal|aioterminalmod:lime_terminal|aioterminalmod:pink_terminal|aioterminalmod:gray_terminal|aioterminalmod:light_gray_terminal|aioterminalmod:cyan_terminal|aioterminalmod:purple_terminal|aioterminalmod:blue_terminal|aioterminalmod:brown_terminal|aioterminalmod:green_terminal|aioterminalmod:red_terminal|aioterminalmod:black_terminal", "minecraft:lime_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("aioterminalmod:magenta_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:magenta_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:magenta_terminal_block", 1, false, new String[]{"minecraft:iron_block", "aioterminalmod:magenta_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:magenta_terminal", 1, true, new String[]{"aioterminalmod:terminal|aioterminalmod:white_terminal|aioterminalmod:orange_terminal|aioterminalmod:magenta_terminal|aioterminalmod:light_blue_terminal|aioterminalmod:yellow_terminal|aioterminalmod:lime_terminal|aioterminalmod:pink_terminal|aioterminalmod:gray_terminal|aioterminalmod:light_gray_terminal|aioterminalmod:cyan_terminal|aioterminalmod:purple_terminal|aioterminalmod:blue_terminal|aioterminalmod:brown_terminal|aioterminalmod:green_terminal|aioterminalmod:red_terminal|aioterminalmod:black_terminal", "minecraft:magenta_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("aioterminalmod:magnet_upgrade_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:compass", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:mangrove_forest_chip", 1, false, new String[]{"minecraft:mangrove_propagule", "minecraft:diamond_axe", "minecraft:shears", "minecraft:paper", "aioterminalmod:basic_chip", "minecraft:paper", "", "", ""});
        addRecipe("aioterminalmod:modular_card", 2, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:paper", "minecraft:redstone", "", "minecraft:iron_ingot", ""});
        addRecipe("aioterminalmod:modular_harvest_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:paper", "minecraft:wheat", "", "minecraft:iron_ingot", ""});
        addRecipe("aioterminalmod:modular_ranching_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:paper", "minecraft:lead", "", "minecraft:iron_ingot", ""});
        addRecipe("aioterminalmod:nether_wart_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:nether_wart", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:oak_forest_chip", 1, false, new String[]{"minecraft:oak_sapling", "minecraft:diamond_axe", "minecraft:shears", "minecraft:paper", "aioterminalmod:basic_chip", "minecraft:paper", "", "", ""});
        addRecipe("aioterminalmod:orange_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:orange_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:orange_terminal_block", 1, false, new String[]{"minecraft:iron_block", "aioterminalmod:orange_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:orange_terminal", 1, true, new String[]{"aioterminalmod:terminal|aioterminalmod:white_terminal|aioterminalmod:orange_terminal|aioterminalmod:magenta_terminal|aioterminalmod:light_blue_terminal|aioterminalmod:yellow_terminal|aioterminalmod:lime_terminal|aioterminalmod:pink_terminal|aioterminalmod:gray_terminal|aioterminalmod:light_gray_terminal|aioterminalmod:cyan_terminal|aioterminalmod:purple_terminal|aioterminalmod:blue_terminal|aioterminalmod:brown_terminal|aioterminalmod:green_terminal|aioterminalmod:red_terminal|aioterminalmod:black_terminal", "minecraft:orange_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("aioterminalmod:pale_oak_forest_chip", 1, false, new String[]{"minecraft:pale_oak_sapling", "minecraft:diamond_axe", "minecraft:shears", "minecraft:paper", "aioterminalmod:basic_chip", "minecraft:paper", "", "", ""});
    }

    private static void registerChunk3() {
        addRecipe("aioterminalmod:pink_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:pink_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:pink_terminal_block", 1, false, new String[]{"minecraft:iron_block", "aioterminalmod:pink_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:pink_terminal", 1, true, new String[]{"aioterminalmod:terminal|aioterminalmod:white_terminal|aioterminalmod:orange_terminal|aioterminalmod:magenta_terminal|aioterminalmod:light_blue_terminal|aioterminalmod:yellow_terminal|aioterminalmod:lime_terminal|aioterminalmod:pink_terminal|aioterminalmod:gray_terminal|aioterminalmod:light_gray_terminal|aioterminalmod:cyan_terminal|aioterminalmod:purple_terminal|aioterminalmod:blue_terminal|aioterminalmod:brown_terminal|aioterminalmod:green_terminal|aioterminalmod:red_terminal|aioterminalmod:black_terminal", "minecraft:pink_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("aioterminalmod:potato_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:potato", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:power_cable", 8, false, new String[]{"minecraft:copper_ingot|minecraft:iron_ingot", "minecraft:copper_ingot|minecraft:iron_ingot", "minecraft:copper_ingot|minecraft:iron_ingot", "minecraft:redstone", "minecraft:glass", "minecraft:redstone", "minecraft:copper_ingot|minecraft:iron_ingot", "minecraft:copper_ingot|minecraft:iron_ingot", "minecraft:copper_ingot|minecraft:iron_ingot"});
        addRecipe("aioterminalmod:pumpkin_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:pumpkin_seeds", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:purple_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:purple_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:purple_terminal_block", 1, false, new String[]{"minecraft:iron_block", "aioterminalmod:purple_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:purple_terminal", 1, true, new String[]{"aioterminalmod:terminal|aioterminalmod:white_terminal|aioterminalmod:orange_terminal|aioterminalmod:magenta_terminal|aioterminalmod:light_blue_terminal|aioterminalmod:yellow_terminal|aioterminalmod:lime_terminal|aioterminalmod:pink_terminal|aioterminalmod:gray_terminal|aioterminalmod:light_gray_terminal|aioterminalmod:cyan_terminal|aioterminalmod:purple_terminal|aioterminalmod:blue_terminal|aioterminalmod:brown_terminal|aioterminalmod:green_terminal|aioterminalmod:red_terminal|aioterminalmod:black_terminal", "minecraft:purple_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("aioterminalmod:red_mushroom_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:red_mushroom", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:red_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:red_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:red_terminal_block", 1, false, new String[]{"minecraft:iron_block", "aioterminalmod:red_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:red_terminal", 1, true, new String[]{"aioterminalmod:terminal|aioterminalmod:white_terminal|aioterminalmod:orange_terminal|aioterminalmod:magenta_terminal|aioterminalmod:light_blue_terminal|aioterminalmod:yellow_terminal|aioterminalmod:lime_terminal|aioterminalmod:pink_terminal|aioterminalmod:gray_terminal|aioterminalmod:light_gray_terminal|aioterminalmod:cyan_terminal|aioterminalmod:purple_terminal|aioterminalmod:blue_terminal|aioterminalmod:brown_terminal|aioterminalmod:green_terminal|aioterminalmod:red_terminal|aioterminalmod:black_terminal", "minecraft:red_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("aioterminalmod:smelter_upgrade_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:furnace", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:smithing_upgrade_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:smithing_table", "minecraft:redstone", "", "aioterminalmod:modular_card", ""});
        addRecipe("aioterminalmod:speed_upgrade", 1, false, new String[]{"", "minecraft:redstone", "", "minecraft:sugar", "aioterminalmod:modular_card", "minecraft:sugar", "", "minecraft:gold_ingot", ""});
        addRecipe("aioterminalmod:spruce_forest_chip", 1, false, new String[]{"minecraft:spruce_sapling", "minecraft:diamond_axe", "minecraft:shears", "minecraft:paper", "aioterminalmod:basic_chip", "minecraft:paper", "", "", ""});
        addRecipe("aioterminalmod:stack_upgrade", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "aioterminalmod:modular_card", "minecraft:redstone", "", "minecraft:chest", ""});
        addRecipe("aioterminalmod:stonecutter_upgrade_card", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:stonecutter", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:sugar_cane_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:sugar_cane", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:sweet_berry_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:sweet_berries", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:tank_valve", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:comparator", "minecraft:iron_ingot", "aioterminalmod:fluid_pipe", "aioterminalmod:fluid_tank", "aioterminalmod:fluid_pipe", "minecraft:iron_ingot", "minecraft:comparator", "minecraft:iron_ingot"});
        addRecipe("aioterminalmod:terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:terminal_block", 1, false, new String[]{"minecraft:iron_block", "aioterminalmod:terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:terminal_generator", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:redstone", "minecraft:iron_ingot", "minecraft:copper_ingot", "minecraft:furnace", "minecraft:copper_ingot", "minecraft:iron_ingot", "minecraft:redstone", "minecraft:iron_ingot"});
        addRecipe("aioterminalmod:terminal_guidebook", 1, true, new String[]{"minecraft:book", "aioterminalmod:basic_chip", "", "", "", "", "", "", ""});
        addRecipe("aioterminalmod:torchflower_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:torchflower_seeds", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:trading_hall_upgrade_card", 1, false, new String[]{"", "minecraft:emerald", "", "minecraft:redstone", "aioterminalmod:modular_card", "minecraft:redstone", "", "minecraft:gold_ingot", ""});
        addRecipe("aioterminalmod:trading_hall_upgrade_card", 1, false, new String[]{"", "minecraft:emerald", "", "minecraft:redstone", "minecraft:gold_ingot", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:universal_cable", 4, false, new String[]{"aioterminalmod:item_pipe", "aioterminalmod:fluid_pipe", "aioterminalmod:power_cable", "", "minecraft:diamond", "", "", "", ""});
    }

    private static void registerChunk4() {
        addRecipe("aioterminalmod:villager_capsule", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:glass", "minecraft:emerald", "minecraft:glass", "", "minecraft:iron_ingot", ""});
        addRecipe("aioterminalmod:warped_fungus_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:warped_fungus", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:watermelon_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:melon_seeds", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:wheat_farm_chip", 1, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:redstone", "minecraft:wheat_seeds", "minecraft:redstone", "", "minecraft:paper", ""});
        addRecipe("aioterminalmod:white_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:white_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:white_terminal_block", 1, false, new String[]{"minecraft:iron_block", "aioterminalmod:white_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:white_terminal", 1, true, new String[]{"aioterminalmod:terminal|aioterminalmod:white_terminal|aioterminalmod:orange_terminal|aioterminalmod:magenta_terminal|aioterminalmod:light_blue_terminal|aioterminalmod:yellow_terminal|aioterminalmod:lime_terminal|aioterminalmod:pink_terminal|aioterminalmod:gray_terminal|aioterminalmod:light_gray_terminal|aioterminalmod:cyan_terminal|aioterminalmod:purple_terminal|aioterminalmod:blue_terminal|aioterminalmod:brown_terminal|aioterminalmod:green_terminal|aioterminalmod:red_terminal|aioterminalmod:black_terminal", "minecraft:white_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("aioterminalmod:wireless_upgrade_card", 1, false, new String[]{"minecraft:redstone", "minecraft:comparator", "minecraft:redstone", "minecraft:paper", "minecraft:lodestone", "minecraft:paper", "minecraft:leather", "minecraft:leather", "minecraft:leather"});
        addRecipe("aioterminalmod:wrench", 1, false, new String[]{"", "minecraft:iron_ingot", "", "", "minecraft:copper_ingot", "minecraft:iron_ingot", "minecraft:copper_ingot", "", ""});
        addRecipe("aioterminalmod:yellow_terminal", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:yellow_stained_glass_pane", "minecraft:iron_ingot", "minecraft:repeater", "minecraft:chest", "minecraft:comparator", "minecraft:smooth_stone", "minecraft:stone_button", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:yellow_terminal_block", 1, false, new String[]{"minecraft:iron_block", "aioterminalmod:yellow_terminal", "minecraft:iron_block", "minecraft:iron_block", "minecraft:comparator", "minecraft:iron_block", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:yellow_terminal", 1, true, new String[]{"aioterminalmod:terminal|aioterminalmod:white_terminal|aioterminalmod:orange_terminal|aioterminalmod:magenta_terminal|aioterminalmod:light_blue_terminal|aioterminalmod:yellow_terminal|aioterminalmod:lime_terminal|aioterminalmod:pink_terminal|aioterminalmod:gray_terminal|aioterminalmod:light_gray_terminal|aioterminalmod:cyan_terminal|aioterminalmod:purple_terminal|aioterminalmod:blue_terminal|aioterminalmod:brown_terminal|aioterminalmod:green_terminal|aioterminalmod:red_terminal|aioterminalmod:black_terminal", "minecraft:yellow_stained_glass_pane", "", "", "", "", "", "", ""});
        addRecipe("aioterminalmod:empty_canister", 2, false, new String[]{"", "minecraft:iron_ingot", "", "minecraft:glass_pane", "minecraft:copper_ingot", "minecraft:glass_pane", "", "minecraft:iron_ingot", ""});
        addRecipe("aioterminalmod:mob_grind_module", 1, false, new String[]{"minecraft:redstone", "minecraft:gold_ingot", "minecraft:redstone", "aioterminalmod:empty_canister", "aioterminalmod:basic_chip", "minecraft:diamond", "minecraft:redstone", "minecraft:gold_ingot", "minecraft:redstone"});
        addRecipe("aioterminalmod:essence_chamber", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:glass", "minecraft:iron_ingot", "minecraft:amethyst_shard", "aioterminalmod:basic_chip", "minecraft:amethyst_shard", "minecraft:smooth_stone", "minecraft:iron_ingot", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:compression_machine", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:piston", "minecraft:iron_ingot", "minecraft:iron_ingot", "aioterminalmod:basic_chip", "minecraft:iron_ingot", "minecraft:obsidian", "minecraft:smooth_stone", "minecraft:obsidian"});
        addRecipe("aioterminalmod:basic_crusher", 1, false, new String[]{"minecraft:iron_ingot", "minecraft:furnace", "minecraft:iron_ingot", "minecraft:copper_ingot", "minecraft:piston", "minecraft:copper_ingot", "minecraft:smooth_stone", "minecraft:smooth_stone", "minecraft:smooth_stone"});
        addRecipe("aioterminalmod:induction_crusher", 1, false, new String[]{"aioterminalmod:tin_ingot", "minecraft:gold_ingot", "aioterminalmod:tin_ingot", "minecraft:redstone", "aioterminalmod:basic_crusher", "minecraft:redstone", "aioterminalmod:tin_ingot", "minecraft:gold_ingot", "aioterminalmod:tin_ingot"});
        // Tiered Generators
        addRecipe("aioterminalmod:copper_generator", 1, false, new String[]{"minecraft:copper_block", "aioterminalmod:tin_ingot", "minecraft:copper_block", "minecraft:redstone_block", "aioterminalmod:fluid_generator", "minecraft:redstone_block", "minecraft:copper_block", "aioterminalmod:tin_ingot", "minecraft:copper_block"});
        addRecipe("aioterminalmod:iron_generator", 1, false, new String[]{"minecraft:iron_block", "aioterminalmod:tin_block", "minecraft:iron_block", "minecraft:repeater", "aioterminalmod:copper_generator", "minecraft:repeater", "minecraft:iron_block", "minecraft:redstone_block", "minecraft:iron_block"});
        addRecipe("aioterminalmod:gold_generator", 1, false, new String[]{"minecraft:gold_block", "minecraft:blaze_rod", "minecraft:gold_block", "minecraft:comparator", "aioterminalmod:iron_generator", "minecraft:comparator", "minecraft:gold_block", "minecraft:glowstone", "minecraft:gold_block"});
        addRecipe("aioterminalmod:emerald_generator", 1, false, new String[]{"minecraft:emerald_block", "minecraft:ender_pearl", "minecraft:emerald_block", "minecraft:obsidian", "aioterminalmod:gold_generator", "minecraft:obsidian", "minecraft:emerald_block", "minecraft:ender_pearl", "minecraft:emerald_block"});
        addRecipe("aioterminalmod:diamond_generator", 1, false, new String[]{"minecraft:diamond_block", "minecraft:ender_eye", "minecraft:diamond_block", "minecraft:crying_obsidian", "aioterminalmod:emerald_generator", "minecraft:crying_obsidian", "minecraft:diamond_block", "minecraft:ender_eye", "minecraft:diamond_block"});
        addRecipe("aioterminalmod:nether_star_generator", 1, false, new String[]{"minecraft:nether_star", "minecraft:end_crystal", "minecraft:nether_star", "minecraft:netherite_block", "aioterminalmod:netherite_generator", "minecraft:netherite_block", "minecraft:nether_star", "minecraft:end_crystal", "minecraft:nether_star"});
        // Tiered Fluid Tanks
        addRecipe("aioterminalmod:copper_fluid_tank", 1, false, new String[]{"minecraft:copper_block", "minecraft:glass", "minecraft:copper_block", "minecraft:glass", "aioterminalmod:fluid_tank", "minecraft:glass", "minecraft:copper_block", "minecraft:glass", "minecraft:copper_block"});
        addRecipe("aioterminalmod:iron_fluid_tank", 1, false, new String[]{"minecraft:iron_block", "minecraft:glass", "minecraft:iron_block", "aioterminalmod:tin_ingot", "aioterminalmod:copper_fluid_tank", "aioterminalmod:tin_ingot", "minecraft:iron_block", "minecraft:glass", "minecraft:iron_block"});
        addRecipe("aioterminalmod:gold_fluid_tank", 1, false, new String[]{"minecraft:gold_block", "minecraft:tinted_glass", "minecraft:gold_block", "aioterminalmod:tin_block", "aioterminalmod:iron_fluid_tank", "aioterminalmod:tin_block", "minecraft:gold_block", "minecraft:tinted_glass", "minecraft:gold_block"});
        addRecipe("aioterminalmod:emerald_fluid_tank", 1, false, new String[]{"minecraft:emerald_block", "minecraft:tinted_glass", "minecraft:emerald_block", "minecraft:ender_pearl", "aioterminalmod:gold_fluid_tank", "minecraft:ender_pearl", "minecraft:emerald_block", "minecraft:tinted_glass", "minecraft:emerald_block"});
        addRecipe("aioterminalmod:diamond_fluid_tank", 1, false, new String[]{"minecraft:diamond_block", "minecraft:tinted_glass", "minecraft:diamond_block", "minecraft:obsidian", "aioterminalmod:emerald_fluid_tank", "minecraft:obsidian", "minecraft:diamond_block", "minecraft:tinted_glass", "minecraft:diamond_block"});
        // AIO Tactical Command Tablet
        addRecipe("aioterminalmod:tactical_tablet", 1, false, new String[]{"aioterminalmod:titanium_plate", "aioterminalmod:tactical_bodycam_chip", "aioterminalmod:titanium_plate", "aioterminalmod:optical_lidar_sensor", "aioterminalmod:security_repair_drone_tablet", "aioterminalmod:optical_lidar_sensor", "minecraft:tinted_glass", "aioterminalmod:high_density_fe_cell", "aioterminalmod:positronic_logic_core"});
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
