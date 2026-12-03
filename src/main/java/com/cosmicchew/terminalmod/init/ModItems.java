package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.item.CreativeTerminalItem;
import com.cosmicchew.terminalmod.item.DriveTier;
import com.cosmicchew.terminalmod.item.FluidDiskDriveItem;
import com.cosmicchew.terminalmod.item.ItemDiskDriveItem;
import com.cosmicchew.terminalmod.item.TerminalItem;
import com.cosmicchew.terminalmod.item.UpgradeCardItem;
import com.cosmicchew.terminalmod.item.UpgradeType;
import com.cosmicchew.terminalmod.item.WirelessCardItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.LinkedHashMap;
import java.util.Map;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TerminalMod.MODID);

    // World-Placeable Terminal Block Item
    public static final DeferredItem<BlockItem> TERMINAL_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(
            "terminal_block",
            ModBlocks.TERMINAL_BLOCK
    );

    // 16 Colored Terminal Block Items
    public static final Map<String, DeferredItem<BlockItem>> COLORED_TERMINAL_BLOCK_ITEMS = new LinkedHashMap<>();

    static {
        for (String color : ModBlocks.COLOR_NAMES) {
            COLORED_TERMINAL_BLOCK_ITEMS.put(color, ITEMS.registerSimpleBlockItem(
                    color + "_terminal_block",
                    ModBlocks.COLORED_TERMINAL_BLOCKS.get(color)
            ));
        }
    }

    // Handheld Terminal (Standard Clear Glass)
    public static final DeferredItem<TerminalItem> TERMINAL = ITEMS.registerItem(
            "terminal",
            TerminalItem::new,
            p -> p.stacksTo(1)
    );

    // Guidebook Manual
    public static final DeferredItem<com.cosmicchew.terminalmod.item.GuidebookItem> TERMINAL_GUIDEBOOK = ITEMS.registerItem(
            "terminal_guidebook",
            com.cosmicchew.terminalmod.item.GuidebookItem::new,
            p -> p.stacksTo(1)
    );

    // Creative Terminal Block Item (No Recipe, Operator / JEI / Creative only)
    public static final DeferredItem<com.cosmicchew.terminalmod.item.CreativeTerminalBlockItem> CREATIVE_TERMINAL = ITEMS.registerItem(
            "creative_terminal",
            p -> new com.cosmicchew.terminalmod.item.CreativeTerminalBlockItem(ModBlocks.CREATIVE_TERMINAL.get(), p),
            p -> p.rarity(net.minecraft.world.item.Rarity.EPIC).stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.CreativeTerminalBlockItem> CREATIVE_TERMINAL_BLOCK_ITEM = CREATIVE_TERMINAL;

    // Creative Handheld Terminal (No Recipe, Operator / JEI / Creative only)
    public static final DeferredItem<CreativeTerminalItem> CREATIVE_HANDHELD_TERMINAL = ITEMS.registerItem(
            "creative_handheld_terminal",
            CreativeTerminalItem::new,
            p -> p.rarity(net.minecraft.world.item.Rarity.EPIC).stacksTo(1)
    );

    // 16 Colored Handheld Terminals (Matching Stained Glass Pane recipes)
    public static final String[] COLOR_NAMES = ModBlocks.COLOR_NAMES;

    public static final Map<String, DeferredItem<TerminalItem>> COLORED_TERMINALS = new LinkedHashMap<>();

    static {
        for (String color : COLOR_NAMES) {
            COLORED_TERMINALS.put(color, ITEMS.registerItem(
                    color + "_terminal",
                    TerminalItem::new,
                    p -> p.stacksTo(1)
            ));
        }
    }

    // Fluid Source Block Display Items
    public static final DeferredItem<Item> WATER_SOURCE = ITEMS.registerItem("water_source", Item::new, p -> p.stacksTo(1));
    public static final DeferredItem<Item> LAVA_SOURCE = ITEMS.registerItem("lava_source", Item::new, p -> p.stacksTo(1));
    public static final DeferredItem<Item> MILK_SOURCE = ITEMS.registerItem("milk_source", Item::new, p -> p.stacksTo(1));
    public static final DeferredItem<Item> XP_SOURCE = ITEMS.registerItem("xp_source", Item::new, p -> p.stacksTo(1));

    // Item Disk Drives
    public static final DeferredItem<ItemDiskDriveItem> COPPER_ITEM_DRIVE = registerItemDrive("copper_disk_drive", DriveTier.COPPER);
    public static final DeferredItem<ItemDiskDriveItem> IRON_ITEM_DRIVE = registerItemDrive("iron_disk_drive", DriveTier.IRON);
    public static final DeferredItem<ItemDiskDriveItem> GOLD_ITEM_DRIVE = registerItemDrive("gold_disk_drive", DriveTier.GOLD);
    public static final DeferredItem<ItemDiskDriveItem> EMERALD_ITEM_DRIVE = registerItemDrive("emerald_disk_drive", DriveTier.EMERALD);
    public static final DeferredItem<ItemDiskDriveItem> DIAMOND_ITEM_DRIVE = registerItemDrive("diamond_disk_drive", DriveTier.DIAMOND);
    public static final DeferredItem<ItemDiskDriveItem> NETHERITE_ITEM_DRIVE = registerItemDrive("netherite_disk_drive", DriveTier.NETHERITE);
    public static final DeferredItem<ItemDiskDriveItem> CREATIVE_ITEM_DRIVE = registerItemDrive("creative_disk_drive", DriveTier.CREATIVE);

    // Fluid Disk Drives
    public static final DeferredItem<FluidDiskDriveItem> COPPER_FLUID_DRIVE = registerFluidDrive("copper_fluid_drive", DriveTier.COPPER);
    public static final DeferredItem<FluidDiskDriveItem> IRON_FLUID_DRIVE = registerFluidDrive("iron_fluid_drive", DriveTier.IRON);
    public static final DeferredItem<FluidDiskDriveItem> GOLD_FLUID_DRIVE = registerFluidDrive("gold_fluid_drive", DriveTier.GOLD);
    public static final DeferredItem<FluidDiskDriveItem> EMERALD_FLUID_DRIVE = registerFluidDrive("emerald_fluid_drive", DriveTier.EMERALD);
    public static final DeferredItem<FluidDiskDriveItem> DIAMOND_FLUID_DRIVE = registerFluidDrive("diamond_fluid_drive", DriveTier.DIAMOND);
    public static final DeferredItem<FluidDiskDriveItem> NETHERITE_FLUID_DRIVE = registerFluidDrive("netherite_fluid_drive", DriveTier.NETHERITE);
    public static final DeferredItem<FluidDiskDriveItem> CREATIVE_FLUID_DRIVE = registerFluidDrive("creative_fluid_drive", DriveTier.CREATIVE);

    // Power Bank Drives
    public static final DeferredItem<com.cosmicchew.terminalmod.item.PowerBankDriveItem> COPPER_POWER_DRIVE = registerPowerDrive("copper_power_drive", DriveTier.COPPER);
    public static final DeferredItem<com.cosmicchew.terminalmod.item.PowerBankDriveItem> IRON_POWER_DRIVE = registerPowerDrive("iron_power_drive", DriveTier.IRON);
    public static final DeferredItem<com.cosmicchew.terminalmod.item.PowerBankDriveItem> GOLD_POWER_DRIVE = registerPowerDrive("gold_power_drive", DriveTier.GOLD);
    public static final DeferredItem<com.cosmicchew.terminalmod.item.PowerBankDriveItem> EMERALD_POWER_DRIVE = registerPowerDrive("emerald_power_drive", DriveTier.EMERALD);
    public static final DeferredItem<com.cosmicchew.terminalmod.item.PowerBankDriveItem> DIAMOND_POWER_DRIVE = registerPowerDrive("diamond_power_drive", DriveTier.DIAMOND);
    public static final DeferredItem<com.cosmicchew.terminalmod.item.PowerBankDriveItem> NETHERITE_POWER_DRIVE = registerPowerDrive("netherite_power_drive", DriveTier.NETHERITE);
    public static final DeferredItem<com.cosmicchew.terminalmod.item.PowerBankDriveItem> CREATIVE_POWER_DRIVE = registerPowerDrive("creative_power_drive", DriveTier.CREATIVE);

    public static final java.util.List<DeferredItem<com.cosmicchew.terminalmod.item.PowerBankDriveItem>> ALL_POWER_DRIVES = java.util.List.of(
            COPPER_POWER_DRIVE, IRON_POWER_DRIVE, GOLD_POWER_DRIVE, EMERALD_POWER_DRIVE, DIAMOND_POWER_DRIVE, NETHERITE_POWER_DRIVE, CREATIVE_POWER_DRIVE
    );

    // Base Modular Upgrade Card (Blank Card)
    public static final DeferredItem<Item> MODULAR_CARD = ITEMS.registerItem(
            "modular_card",
            Item::new,
            p -> p.stacksTo(64)
    );

    // Master Agriculture & Harvest Card
    public static final DeferredItem<com.cosmicchew.terminalmod.item.ModularHarvestCardItem> MODULAR_HARVEST_CARD = ITEMS.registerItem(
            "modular_harvest_card",
            com.cosmicchew.terminalmod.item.ModularHarvestCardItem::new,
            p -> p.stacksTo(64)
    );

    // Master Husbandry & Ranching Card
    public static final DeferredItem<com.cosmicchew.terminalmod.item.ModularRanchingCardItem> MODULAR_RANCHING_CARD = ITEMS.registerItem(
            "modular_ranching_card",
            com.cosmicchew.terminalmod.item.ModularRanchingCardItem::new,
            p -> p.stacksTo(1)
    );

    // Security Access Card
    public static final DeferredItem<com.cosmicchew.terminalmod.item.AccessCardItem> ACCESS_CARD = ITEMS.registerItem(
            "access_card",
            com.cosmicchew.terminalmod.item.AccessCardItem::new,
            p -> p.stacksTo(1)
    );

    // Terminal Upgrade Cards
    public static final DeferredItem<UpgradeCardItem> SMELTER_UPGRADE_CARD = registerUpgradeCard("smelter_upgrade_card", UpgradeType.SMELTER);
    public static final DeferredItem<UpgradeCardItem> BREWING_UPGRADE_CARD = registerUpgradeCard("brewing_upgrade_card", UpgradeType.BREWING);
    public static final DeferredItem<UpgradeCardItem> ANVIL_UPGRADE_CARD = registerUpgradeCard("anvil_upgrade_card", UpgradeType.ANVIL);
    public static final DeferredItem<UpgradeCardItem> STONECUTTER_UPGRADE_CARD = registerUpgradeCard("stonecutter_upgrade_card", UpgradeType.STONECUTTER);
    public static final DeferredItem<UpgradeCardItem> ENCHANTING_UPGRADE_CARD = registerUpgradeCard("enchanting_upgrade_card", UpgradeType.ENCHANTING);
    public static final DeferredItem<UpgradeCardItem> AUTOCRAFTING_UPGRADE_CARD = registerUpgradeCard("autocrafting_upgrade_card", UpgradeType.AUTOCRAFTING);
    public static final DeferredItem<UpgradeCardItem> CARTOGRAPHY_UPGRADE_CARD = registerUpgradeCard("cartography_upgrade_card", UpgradeType.CARTOGRAPHY);
    public static final DeferredItem<UpgradeCardItem> MAGNET_UPGRADE_CARD = registerUpgradeCard("magnet_upgrade_card", UpgradeType.MAGNET);
    public static final DeferredItem<UpgradeCardItem> BLOCK_MAGNET_UPGRADE_CARD = registerUpgradeCard("block_magnet_upgrade_card", UpgradeType.BLOCK_MAGNET);
    public static final DeferredItem<UpgradeCardItem> GRINDSTONE_UPGRADE_CARD = registerUpgradeCard("grindstone_upgrade_card", UpgradeType.GRINDSTONE);
    public static final DeferredItem<UpgradeCardItem> SMITHING_UPGRADE_CARD = registerUpgradeCard("smithing_upgrade_card", UpgradeType.SMITHING);

    // Wireless Access Card
    public static final DeferredItem<WirelessCardItem> WIRELESS_UPGRADE_CARD = ITEMS.registerItem(
            "wireless_upgrade_card",
            WirelessCardItem::new,
            p -> p.stacksTo(1)
    );

    // Trading Hall Expansion Chip & Villager Capsule
    public static final DeferredItem<com.cosmicchew.terminalmod.item.TradingHallCardItem> TRADING_HALL_CARD = ITEMS.registerItem(
            "trading_hall_upgrade_card",
            com.cosmicchew.terminalmod.item.TradingHallCardItem::new,
            p -> p.stacksTo(1)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.VillagerCapsuleItem> VILLAGER_CAPSULE = ITEMS.registerItem(
            "villager_capsule",
            com.cosmicchew.terminalmod.item.VillagerCapsuleItem::new,
            p -> p.stacksTo(1)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.AnimalCaptureCapsuleItem> ANIMAL_CAPTURE_CAPSULE = ITEMS.registerItem(
            "animal_capture_capsule",
            com.cosmicchew.terminalmod.item.AnimalCaptureCapsuleItem::new,
            p -> p.stacksTo(1)
    );

    // Basic Chip (Blank Farm/Forest Chip)
    public static final DeferredItem<Item> BASIC_CHIP = ITEMS.registerItem(
            "basic_chip",
            Item::new,
            p -> p.stacksTo(64)
    );

    // Modular Farm & Forest Expansion Chips
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> WHEAT_FARM_CHIP = ITEMS.registerItem(
            "wheat_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.WHEAT),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> CARROT_FARM_CHIP = ITEMS.registerItem(
            "carrot_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.CARROT),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> POTATO_FARM_CHIP = ITEMS.registerItem(
            "potato_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.POTATO),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> PUMPKIN_FARM_CHIP = ITEMS.registerItem(
            "pumpkin_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.PUMPKIN),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> WATERMELON_FARM_CHIP = ITEMS.registerItem(
            "watermelon_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.WATERMELON),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> BEETROOT_FARM_CHIP = ITEMS.registerItem(
            "beetroot_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.BEETROOT),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> SUGAR_CANE_FARM_CHIP = ITEMS.registerItem(
            "sugar_cane_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.SUGAR_CANE),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> CACTUS_FARM_CHIP = ITEMS.registerItem(
            "cactus_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.CACTUS),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> BAMBOO_FARM_CHIP = ITEMS.registerItem(
            "bamboo_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.BAMBOO),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> SWEET_BERRY_FARM_CHIP = ITEMS.registerItem(
            "sweet_berry_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.SWEET_BERRY),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> COCOA_FARM_CHIP = ITEMS.registerItem(
            "cocoa_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.COCOA),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> KELP_FARM_CHIP = ITEMS.registerItem(
            "kelp_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.KELP),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> GLOW_BERRY_FARM_CHIP = ITEMS.registerItem(
            "glow_berry_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.GLOW_BERRY),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> TORCHFLOWER_FARM_CHIP = ITEMS.registerItem(
            "torchflower_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.TORCHFLOWER),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> NETHER_WART_FARM_CHIP = ITEMS.registerItem(
            "nether_wart_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.NETHER_WART),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> RED_MUSHROOM_FARM_CHIP = ITEMS.registerItem(
            "red_mushroom_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.RED_MUSHROOM),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> BROWN_MUSHROOM_FARM_CHIP = ITEMS.registerItem(
            "brown_mushroom_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.BROWN_MUSHROOM),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> CRIMSON_FUNGUS_FARM_CHIP = ITEMS.registerItem(
            "crimson_fungus_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.CRIMSON_FUNGUS),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> WARPED_FUNGUS_FARM_CHIP = ITEMS.registerItem(
            "warped_fungus_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.WARPED_FUNGUS),
            p -> p.stacksTo(1)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> OAK_FOREST_CHIP = ITEMS.registerItem(
            "oak_forest_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.OAK),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> BIRCH_FOREST_CHIP = ITEMS.registerItem(
            "birch_forest_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.BIRCH),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> SPRUCE_FOREST_CHIP = ITEMS.registerItem(
            "spruce_forest_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.SPRUCE),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> JUNGLE_FOREST_CHIP = ITEMS.registerItem(
            "jungle_forest_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.JUNGLE),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> ACACIA_FOREST_CHIP = ITEMS.registerItem(
            "acacia_forest_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.ACACIA),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> DARK_OAK_FOREST_CHIP = ITEMS.registerItem(
            "dark_oak_forest_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.DARK_OAK),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> CHERRY_FOREST_CHIP = ITEMS.registerItem(
            "cherry_forest_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.CHERRY),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> MANGROVE_FOREST_CHIP = ITEMS.registerItem(
            "mangrove_forest_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.MANGROVE),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> PALE_OAK_FOREST_CHIP = ITEMS.registerItem(
            "pale_oak_forest_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.PALE_OAK),
            p -> p.stacksTo(1)
    );

    // Engineer's Wrench
    public static final DeferredItem<com.cosmicchew.terminalmod.item.WrenchItem> WRENCH = ITEMS.registerItem(
            "wrench",
            com.cosmicchew.terminalmod.item.WrenchItem::new,
            p -> p.stacksTo(1)
    );

    // Pipe Upgrade Cards
    public static final DeferredItem<com.cosmicchew.terminalmod.item.PipeUpgradeItem> SPEED_UPGRADE = ITEMS.registerItem(
            "speed_upgrade",
            p -> new com.cosmicchew.terminalmod.item.PipeUpgradeItem(p, com.cosmicchew.terminalmod.item.PipeUpgradeItem.Type.SPEED),
            p -> p.stacksTo(16)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.PipeUpgradeItem> STACK_UPGRADE = ITEMS.registerItem(
            "stack_upgrade",
            p -> new com.cosmicchew.terminalmod.item.PipeUpgradeItem(p, com.cosmicchew.terminalmod.item.PipeUpgradeItem.Type.STACK),
            p -> p.stacksTo(16)
    );

    // Generator Upgrade Cards
    public static final DeferredItem<com.cosmicchew.terminalmod.item.GeneratorUpgradeItem> GENERATOR_SPEED_UPGRADE = ITEMS.registerItem(
            "generator_speed_upgrade",
            p -> new com.cosmicchew.terminalmod.item.GeneratorUpgradeItem(p, com.cosmicchew.terminalmod.item.GeneratorUpgradeItem.Type.SPEED),
            p -> p.stacksTo(16)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.GeneratorUpgradeItem> GENERATOR_EFFICIENCY_UPGRADE = ITEMS.registerItem(
            "generator_efficiency_upgrade",
            p -> new com.cosmicchew.terminalmod.item.GeneratorUpgradeItem(p, com.cosmicchew.terminalmod.item.GeneratorUpgradeItem.Type.EFFICIENCY),
            p -> p.stacksTo(16)
    );

    // Logistics Block Items
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FluidTankItem> FLUID_TANK_ITEM = ITEMS.registerItem(
            "fluid_tank",
            p -> new com.cosmicchew.terminalmod.item.FluidTankItem(ModBlocks.FLUID_TANK.get(), p)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.FluidTankItem> COPPER_FLUID_TANK_ITEM = ITEMS.registerItem(
            "copper_fluid_tank",
            p -> new com.cosmicchew.terminalmod.item.FluidTankItem(ModBlocks.COPPER_FLUID_TANK.get(), p)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.FluidTankItem> IRON_FLUID_TANK_ITEM = ITEMS.registerItem(
            "iron_fluid_tank",
            p -> new com.cosmicchew.terminalmod.item.FluidTankItem(ModBlocks.IRON_FLUID_TANK.get(), p)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.FluidTankItem> GOLD_FLUID_TANK_ITEM = ITEMS.registerItem(
            "gold_fluid_tank",
            p -> new com.cosmicchew.terminalmod.item.FluidTankItem(ModBlocks.GOLD_FLUID_TANK.get(), p)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.FluidTankItem> EMERALD_FLUID_TANK_ITEM = ITEMS.registerItem(
            "emerald_fluid_tank",
            p -> new com.cosmicchew.terminalmod.item.FluidTankItem(ModBlocks.EMERALD_FLUID_TANK.get(), p)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.FluidTankItem> DIAMOND_FLUID_TANK_ITEM = ITEMS.registerItem(
            "diamond_fluid_tank",
            p -> new com.cosmicchew.terminalmod.item.FluidTankItem(ModBlocks.DIAMOND_FLUID_TANK.get(), p)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.FluidTankItem> NETHERITE_FLUID_TANK_ITEM = ITEMS.registerItem(
            "netherite_fluid_tank",
            p -> new com.cosmicchew.terminalmod.item.FluidTankItem(ModBlocks.NETHERITE_FLUID_TANK.get(), p),
            Item.Properties::fireResistant
    );

    public static final DeferredItem<BlockItem> FLUID_PIPE_ITEM = ITEMS.registerSimpleBlockItem(
            "fluid_pipe",
            ModBlocks.FLUID_PIPE
    );

    public static final DeferredItem<BlockItem> ITEM_PIPE_ITEM = ITEMS.registerItem(
            "item_pipe",
            p -> new BlockItem(ModBlocks.ITEM_PIPE.get(), p) {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context,
                                            net.minecraft.world.item.component.TooltipDisplay display,
                                            java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipAdder,
                                            net.minecraft.world.item.TooltipFlag flag) {
                    super.appendHoverText(stack, context, display, tooltipAdder, flag);
                    tooltipAdder.accept(net.minecraft.network.chat.Component.translatable("tooltip.terminalmod.item_pipe.storage_bus")
                            .withStyle(net.minecraft.ChatFormatting.AQUA));
                }
            },
            Item.Properties::useBlockDescriptionPrefix
    );

    // Generator Block Items
    public static final DeferredItem<com.cosmicchew.terminalmod.item.GeneratorBlockItem> TERMINAL_GENERATOR_ITEM = ITEMS.registerItem(
            "terminal_generator",
            p -> new com.cosmicchew.terminalmod.item.GeneratorBlockItem(ModBlocks.TERMINAL_GENERATOR.get(), p)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.GeneratorBlockItem> FLUID_GENERATOR_ITEM = ITEMS.registerItem(
            "fluid_generator",
            p -> new com.cosmicchew.terminalmod.item.GeneratorBlockItem(ModBlocks.FLUID_GENERATOR.get(), p)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.GeneratorBlockItem> COPPER_GENERATOR_ITEM = ITEMS.registerItem(
            "copper_generator",
            p -> new com.cosmicchew.terminalmod.item.GeneratorBlockItem(ModBlocks.COPPER_GENERATOR.get(), p)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.GeneratorBlockItem> IRON_GENERATOR_ITEM = ITEMS.registerItem(
            "iron_generator",
            p -> new com.cosmicchew.terminalmod.item.GeneratorBlockItem(ModBlocks.IRON_GENERATOR.get(), p)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.GeneratorBlockItem> GOLD_GENERATOR_ITEM = ITEMS.registerItem(
            "gold_generator",
            p -> new com.cosmicchew.terminalmod.item.GeneratorBlockItem(ModBlocks.GOLD_GENERATOR.get(), p)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.GeneratorBlockItem> EMERALD_GENERATOR_ITEM = ITEMS.registerItem(
            "emerald_generator",
            p -> new com.cosmicchew.terminalmod.item.GeneratorBlockItem(ModBlocks.EMERALD_GENERATOR.get(), p)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.GeneratorBlockItem> DIAMOND_GENERATOR_ITEM = ITEMS.registerItem(
            "diamond_generator",
            p -> new com.cosmicchew.terminalmod.item.GeneratorBlockItem(ModBlocks.DIAMOND_GENERATOR.get(), p)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.GeneratorBlockItem> NETHERITE_GENERATOR_ITEM = ITEMS.registerItem(
            "netherite_generator",
            p -> new com.cosmicchew.terminalmod.item.GeneratorBlockItem(ModBlocks.NETHERITE_GENERATOR.get(), p),
            Item.Properties::fireResistant
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.GeneratorBlockItem> NETHER_STAR_GENERATOR_ITEM = ITEMS.registerItem(
            "nether_star_generator",
            p -> new com.cosmicchew.terminalmod.item.GeneratorBlockItem(ModBlocks.NETHER_STAR_GENERATOR.get(), p),
            p -> p.fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC)
    );

    public static final DeferredItem<BlockItem> POWER_CABLE_ITEM = ITEMS.registerSimpleBlockItem(
            "power_cable",
            ModBlocks.POWER_CABLE
    );

    public static final DeferredItem<BlockItem> UNIVERSAL_CABLE_ITEM = ITEMS.registerItem(
            "universal_cable",
            p -> new BlockItem(ModBlocks.UNIVERSAL_CABLE.get(), p) {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context,
                                            net.minecraft.world.item.component.TooltipDisplay display,
                                            java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipAdder,
                                            net.minecraft.world.item.TooltipFlag flag) {
                    super.appendHoverText(stack, context, display, tooltipAdder, flag);
                    tooltipAdder.accept(net.minecraft.network.chat.Component.translatable("tooltip.terminalmod.universal_cable.storage_bus")
                            .withStyle(net.minecraft.ChatFormatting.AQUA));
                }
            },
            Item.Properties::useBlockDescriptionPrefix
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.EnergyCellItem> ENERGY_CELL_ITEM = ITEMS.registerItem(
            "energy_cell",
            p -> new com.cosmicchew.terminalmod.item.EnergyCellItem(ModBlocks.ENERGY_CELL.get(), p),
            p -> p.stacksTo(1)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.CreativeEnergyCellItem> CREATIVE_ENERGY_CELL_ITEM = ITEMS.registerItem(
            "creative_energy_cell",
            p -> new com.cosmicchew.terminalmod.item.CreativeEnergyCellItem(ModBlocks.CREATIVE_ENERGY_CELL.get(), p),
            p -> p.stacksTo(1)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.TankValveItem> TANK_VALVE_ITEM = ITEMS.registerItem(
            "tank_valve",
            p -> new com.cosmicchew.terminalmod.item.TankValveItem(ModBlocks.TANK_VALVE.get(), p)
    );

    public static final DeferredItem<net.minecraft.world.item.BlockItem> DISK_WORKBENCH = ITEMS.registerSimpleBlockItem(
            "disk_workbench",
            ModBlocks.DISK_WORKBENCH
    );

    public static final DeferredItem<net.minecraft.world.item.BlockItem> DRIVE_BAY = ITEMS.registerSimpleBlockItem(
            "drive_bay",
            ModBlocks.DRIVE_BAY
    );

    // Mob Grinding System
    public static final DeferredItem<com.cosmicchew.terminalmod.item.EmptyCanisterItem> EMPTY_CANISTER = ITEMS.registerItem(
            "empty_canister",
            com.cosmicchew.terminalmod.item.EmptyCanisterItem::new,
            p -> p.stacksTo(64)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.MobGrindModuleItem> MOB_GRIND_MODULE = ITEMS.registerItem(
            "mob_grind_module",
            com.cosmicchew.terminalmod.item.MobGrindModuleItem::new,
            p -> p.stacksTo(1)
    );

    // Basic Crusher & Ore Dusts
    public static final DeferredItem<Item> IRON_DUST = ITEMS.registerItem(
            "iron_dust",
            Item::new,
            p -> p.stacksTo(64)
    );
    public static final DeferredItem<Item> COPPER_DUST = ITEMS.registerItem(
            "copper_dust",
            Item::new,
            p -> p.stacksTo(64)
    );
    public static final DeferredItem<Item> GOLD_DUST = ITEMS.registerItem(
            "gold_dust",
            Item::new,
            p -> p.stacksTo(64)
    );
    public static final DeferredItem<net.minecraft.world.item.BlockItem> BASIC_CRUSHER_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(
            "basic_crusher",
            ModBlocks.BASIC_CRUSHER
    );
    public static final DeferredItem<net.minecraft.world.item.BlockItem> INDUCTION_CRUSHER_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(
            "induction_crusher",
            ModBlocks.INDUCTION_CRUSHER
    );

    // Tin Materials & Block Items
    public static final DeferredItem<Item> RAW_TIN = ITEMS.registerItem(
            "raw_tin",
            Item::new,
            p -> p.stacksTo(64)
    );
    public static final DeferredItem<Item> TIN_INGOT = ITEMS.registerItem(
            "tin_ingot",
            Item::new,
            p -> p.stacksTo(64)
    );
    public static final DeferredItem<Item> TIN_DUST = ITEMS.registerItem(
            "tin_dust",
            Item::new,
            p -> p.stacksTo(64)
    );
    public static final DeferredItem<Item> TIN_NUGGET = ITEMS.registerItem(
            "tin_nugget",
            Item::new,
            p -> p.stacksTo(64)
    );

    public static final DeferredItem<net.minecraft.world.item.BlockItem> TIN_ORE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(
            "tin_ore",
            ModBlocks.TIN_ORE
    );
    public static final DeferredItem<net.minecraft.world.item.BlockItem> DEEPSLATE_TIN_ORE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(
            "deepslate_tin_ore",
            ModBlocks.DEEPSLATE_TIN_ORE
    );
    public static final DeferredItem<net.minecraft.world.item.BlockItem> RAW_TIN_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(
            "raw_tin_block",
            ModBlocks.RAW_TIN_BLOCK
    );
    public static final DeferredItem<net.minecraft.world.item.BlockItem> TIN_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(
            "tin_block",
            ModBlocks.TIN_BLOCK
    );

    public static final DeferredItem<net.minecraft.world.item.BlockItem> ESSENCE_CHAMBER_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(
            "essence_chamber",
            ModBlocks.ESSENCE_CHAMBER
    );

    public static final DeferredItem<net.minecraft.world.item.BlockItem> COMPRESSION_MACHINE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(
            "compression_machine",
            ModBlocks.COMPRESSION_MACHINE
    );

    public static final Map<com.cosmicchew.terminalmod.mobgrind.MobGrindType, DeferredItem<com.cosmicchew.terminalmod.item.MobEssenceItem>> MOB_ESSENCES = new LinkedHashMap<>();
    public static final Map<com.cosmicchew.terminalmod.mobgrind.MobGrindType, DeferredItem<com.cosmicchew.terminalmod.item.MobCoreItem>> MOB_CORES = new LinkedHashMap<>();
    public static final Map<com.cosmicchew.terminalmod.mobgrind.MobGrindType, DeferredItem<com.cosmicchew.terminalmod.item.MobCanisterItem>> MOB_CANISTERS = new LinkedHashMap<>();

    static {
        for (com.cosmicchew.terminalmod.mobgrind.MobGrindType type : com.cosmicchew.terminalmod.mobgrind.MobGrindType.values()) {
            DeferredItem<com.cosmicchew.terminalmod.item.MobEssenceItem> essence = ITEMS.registerItem(
                    type.getId() + "_essence",
                    p -> new com.cosmicchew.terminalmod.item.MobEssenceItem(type, p),
                    p -> p.stacksTo(64)
            );
            MOB_ESSENCES.put(type, essence);

            DeferredItem<com.cosmicchew.terminalmod.item.MobCoreItem> core = ITEMS.registerItem(
                    type.getId() + "_core",
                    p -> new com.cosmicchew.terminalmod.item.MobCoreItem(type, p),
                    p -> p.stacksTo(64)
            );
            MOB_CORES.put(type, core);

            DeferredItem<com.cosmicchew.terminalmod.item.MobCanisterItem> canister = ITEMS.registerItem(
                    type.getId() + "_canister",
                    p -> new com.cosmicchew.terminalmod.item.MobCanisterItem(type, p),
                    p -> p.stacksTo(1)
            );
            MOB_CANISTERS.put(type, canister);
        }
    }

    private static DeferredItem<UpgradeCardItem> registerUpgradeCard(String name, UpgradeType type) {
        return ITEMS.registerItem(
                name,
                p -> new UpgradeCardItem(p, type),
                p -> p.stacksTo(1)
        );
    }

    private static DeferredItem<ItemDiskDriveItem> registerItemDrive(String name, DriveTier tier) {
        return ITEMS.registerItem(
                name,
                p -> new ItemDiskDriveItem(p, tier),
                p -> p.stacksTo(1)
        );
    }

    private static DeferredItem<FluidDiskDriveItem> registerFluidDrive(String name, DriveTier tier) {
        return ITEMS.registerItem(
                name,
                p -> new FluidDiskDriveItem(p, tier),
                p -> p.stacksTo(1)
        );
    }

    private static DeferredItem<com.cosmicchew.terminalmod.item.PowerBankDriveItem> registerPowerDrive(String name, DriveTier tier) {
        return ITEMS.registerItem(
                name,
                p -> new com.cosmicchew.terminalmod.item.PowerBankDriveItem(p, tier),
                p -> p.stacksTo(1)
        );
    }
}
