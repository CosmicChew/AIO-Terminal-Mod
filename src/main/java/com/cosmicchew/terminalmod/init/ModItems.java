package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.item.CreativeTerminalItem;
import com.cosmicchew.terminalmod.item.DriveTier;
import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.block.MachineType;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.item.MekSuitUpgrade;
import com.cosmicchew.terminalmod.item.MekSuitUpgradeCardItem;
import com.cosmicchew.terminalmod.item.DrillTier;
import com.cosmicchew.terminalmod.item.FluidDiskDriveItem;
import com.cosmicchew.terminalmod.item.HammerItem;
import com.cosmicchew.terminalmod.item.ItemDiskDriveItem;
import com.cosmicchew.terminalmod.item.MachineBlockItem;
import com.cosmicchew.terminalmod.item.MiningDrillItem;
import net.minecraft.world.item.equipment.ArmorType;
import com.cosmicchew.terminalmod.item.TerminalItem;
import com.cosmicchew.terminalmod.item.UpgradeCardItem;
import com.cosmicchew.terminalmod.item.UpgradeType;
import com.cosmicchew.terminalmod.item.WirelessCardItem;
import com.cosmicchew.terminalmod.material.AlloyType;
import com.cosmicchew.terminalmod.material.FluidType;
import com.cosmicchew.terminalmod.material.GemType;
import com.cosmicchew.terminalmod.material.HammerTier;
import com.cosmicchew.terminalmod.material.MetalType;
import com.cosmicchew.terminalmod.material.MineralOreType;
import com.cosmicchew.terminalmod.material.VanillaPlateType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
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
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> INDUSTRIAL_HEMP_FARM_CHIP = ITEMS.registerItem(
            "industrial_hemp_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.INDUSTRIAL_HEMP),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.FarmChipItem> MULBERRY_FARM_CHIP = ITEMS.registerItem(
            "mulberry_farm_chip",
            p -> new com.cosmicchew.terminalmod.item.FarmChipItem(p, com.cosmicchew.terminalmod.item.FarmType.MULBERRY),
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
            p -> new com.cosmicchew.terminalmod.item.FluidTankItem(ModBlocks.FLUID_TANK.get(), p),
            Item.Properties::useBlockDescriptionPrefix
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

    public static final DeferredItem<com.cosmicchew.terminalmod.item.FluidTankItem> CREATIVE_FLUID_TANK_ITEM = ITEMS.registerItem(
            "creative_fluid_tank",
            p -> new com.cosmicchew.terminalmod.item.FluidTankItem(ModBlocks.CREATIVE_FLUID_TANK.get(), p),
            p -> p.useBlockDescriptionPrefix().rarity(net.minecraft.world.item.Rarity.EPIC).stacksTo(1).fireResistant()
    );

    private static DeferredItem<BlockItem> registerFluidPipeItem(String name, net.neoforged.neoforge.registries.DeferredBlock<com.cosmicchew.terminalmod.block.FluidPipeBlock> block) {
        return ITEMS.registerItem(
                name,
                p -> new BlockItem(block.get(), p) {
                    @Override
                    public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context,
                                                net.minecraft.world.item.component.TooltipDisplay display,
                                                java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipAdder,
                                                net.minecraft.world.item.TooltipFlag flag) {
                        super.appendHoverText(stack, context, display, tooltipAdder, flag);
                        var tier = block.get().getTier();
                        tooltipAdder.accept(net.minecraft.network.chat.Component.literal(
                                String.format(java.util.Locale.US, "Transfer Rate: %,d mB/t", tier.getTransferRate()))
                                .withStyle(tier.getChatColor()));
                        if (tier.isSteamPipe()) {
                            tooltipAdder.accept(net.minecraft.network.chat.Component.translatable("tooltip.aioterminalmod.pressurized_steam_pipe")
                                    .withStyle(net.minecraft.ChatFormatting.AQUA));
                        } else {
                            tooltipAdder.accept(net.minecraft.network.chat.Component.translatable("tooltip.aioterminalmod.liquid_pipe_only")
                                    .withStyle(net.minecraft.ChatFormatting.GRAY));
                        }
                    }
                },
                Item.Properties::useBlockDescriptionPrefix
        );
    }

    public static final DeferredItem<BlockItem> FLUID_PIPE_ITEM = registerFluidPipeItem("fluid_pipe", ModBlocks.FLUID_PIPE);

    public static final DeferredItem<BlockItem> ITEM_PIPE_ITEM = ITEMS.registerItem(
            "item_pipe",
            p -> new BlockItem(ModBlocks.ITEM_PIPE.get(), p) {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context,
                                            net.minecraft.world.item.component.TooltipDisplay display,
                                            java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipAdder,
                                            net.minecraft.world.item.TooltipFlag flag) {
                    super.appendHoverText(stack, context, display, tooltipAdder, flag);
                    tooltipAdder.accept(net.minecraft.network.chat.Component.translatable("tooltip.aioterminalmod.item_pipe.storage_bus")
                            .withStyle(net.minecraft.ChatFormatting.AQUA));
                }
            },
            Item.Properties::useBlockDescriptionPrefix
    );

    // Generator Block Items
    public static final DeferredItem<com.cosmicchew.terminalmod.item.GeneratorBlockItem> TERMINAL_GENERATOR_ITEM = ITEMS.registerItem(
            "terminal_generator",
            p -> new com.cosmicchew.terminalmod.item.GeneratorBlockItem(ModBlocks.TERMINAL_GENERATOR.get(), p),
            Item.Properties::useBlockDescriptionPrefix
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.GeneratorBlockItem> FLUID_GENERATOR_ITEM = ITEMS.registerItem(
            "fluid_generator",
            p -> new com.cosmicchew.terminalmod.item.GeneratorBlockItem(ModBlocks.FLUID_GENERATOR.get(), p),
            Item.Properties::useBlockDescriptionPrefix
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
                    tooltipAdder.accept(net.minecraft.network.chat.Component.translatable("tooltip.aioterminalmod.universal_cable.storage_bus")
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

    // Enum-Driven Real-World Metals (unified, includes Tin)
    public static final Map<MetalType, DeferredItem<Item>> RAW_METALS = new EnumMap<>(MetalType.class);
    public static final Map<MetalType, DeferredItem<Item>> METAL_DUSTS = new EnumMap<>(MetalType.class);
    public static final Map<MetalType, DeferredItem<Item>> METAL_INGOTS = new EnumMap<>(MetalType.class);
    public static final Map<MetalType, DeferredItem<Item>> METAL_NUGGETS = new EnumMap<>(MetalType.class);
    public static final Map<MetalType, DeferredItem<Item>> METAL_PLATES = new EnumMap<>(MetalType.class);
    public static final Map<MetalType, DeferredItem<BlockItem>> METAL_ORE_ITEMS = new EnumMap<>(MetalType.class);
    public static final Map<MetalType, DeferredItem<BlockItem>> DEEPSLATE_METAL_ORE_ITEMS = new EnumMap<>(MetalType.class);
    public static final Map<MetalType, DeferredItem<BlockItem>> RAW_METAL_BLOCK_ITEMS = new EnumMap<>(MetalType.class);
    public static final Map<MetalType, DeferredItem<BlockItem>> METAL_BLOCK_ITEMS = new EnumMap<>(MetalType.class);

    // Enum-Driven Mineral & Gem Ore Block Items (Graphite, Corundum, Kimberlite)
    public static final Map<MineralOreType, DeferredItem<BlockItem>> MINERAL_ORE_ITEMS = new EnumMap<>(MineralOreType.class);
    public static final Map<MineralOreType, DeferredItem<BlockItem>> DEEPSLATE_MINERAL_ORE_ITEMS = new EnumMap<>(MineralOreType.class);

    // Enum-Driven Vanilla Metal Plates (Copper, Iron, Gold, Netherite)
    public static final Map<VanillaPlateType, DeferredItem<Item>> VANILLA_PLATES = new EnumMap<>(VanillaPlateType.class);

    // Enum-Driven Real-World Alloys
    public static final Map<AlloyType, DeferredItem<Item>> ALLOY_INGOTS = new EnumMap<>(AlloyType.class);
    public static final Map<AlloyType, DeferredItem<Item>> ALLOY_NUGGETS = new EnumMap<>(AlloyType.class);
    public static final Map<AlloyType, DeferredItem<Item>> ALLOY_DUSTS = new EnumMap<>(AlloyType.class);
    public static final Map<AlloyType, DeferredItem<Item>> ALLOY_PLATES = new EnumMap<>(AlloyType.class);
    public static final Map<AlloyType, DeferredItem<BlockItem>> ALLOY_BLOCK_ITEMS = new EnumMap<>(AlloyType.class);

    // Enum-Driven Gems, Carbon, Fabrics, Fibers & Plastics
    public static final Map<GemType, DeferredItem<Item>> GEMS_AND_MATERIALS = new EnumMap<>(GemType.class);

    // Enum-Driven Industrial Fluid Buckets
    public static final Map<FluidType, DeferredItem<BucketItem>> FLUID_BUCKETS = new EnumMap<>(FluidType.class);

    // Enum-Driven Tiered Hammers
    public static final Map<HammerTier, DeferredItem<HammerItem>> HAMMERS = new EnumMap<>(HammerTier.class);

    // Enum-Driven Tiered Processing Machine Block Items
    public static final Map<MachineType, Map<MachineTier, DeferredItem<MachineBlockItem>>> TIERED_MACHINE_ITEMS =
            new EnumMap<>(MachineType.class);

    // Phase 3: Tiered Powered Drills, Nuclear Fuel Rods, Solar Panels, Nuclear Reactors & Charge Station Plates
    public static final Map<DrillTier, DeferredItem<MiningDrillItem>> MINING_DRILLS = new EnumMap<>(DrillTier.class);
    public static final DeferredItem<Item> URANIUM_FUEL_ROD = ITEMS.registerItem("uranium_fuel_rod", Item::new, p -> p.stacksTo(16));
    public static final DeferredItem<Item> REPROCESSED_URANIUM_ROD = ITEMS.registerItem("reprocessed_uranium_rod", Item::new, p -> p.stacksTo(16));
    public static final DeferredItem<Item> MOX_FUEL_ROD = ITEMS.registerItem("mox_fuel_rod", Item::new, p -> p.stacksTo(16));
    public static final DeferredItem<Item> DEPLETED_URANIUM_ROD = ITEMS.registerItem("depleted_uranium_rod", Item::new, p -> p.stacksTo(16));
    public static final DeferredItem<Item> NUCLEAR_WASTE = ITEMS.registerItem("nuclear_waste", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> PLUTONIUM_PELLET = ITEMS.registerItem("plutonium_pellet", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> REPROCESSED_URANIUM_INGOT = ITEMS.registerItem("reprocessed_uranium_ingot", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> ENRICHED_URANIUM_PELLET = ITEMS.registerItem("enriched_uranium_pellet", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> DEPLETED_URANIUM_INGOT = ITEMS.registerItem("depleted_uranium_ingot", Item::new, p -> p.stacksTo(64));
    public static final Map<MachineTier, DeferredItem<BlockItem>> SOLAR_PANEL_ITEMS = new EnumMap<>(MachineTier.class);
    public static final Map<MachineTier, DeferredItem<BlockItem>> NUCLEAR_REACTOR_ITEMS = new EnumMap<>(MachineTier.class);
    public static final Map<MachineTier, DeferredItem<BlockItem>> CHARGE_STATION_PLATE_ITEMS = new EnumMap<>(MachineTier.class);

    // Chemical Factory Expansion: Rubber Tree Wood Set & Unprocessed Resin
    public static final DeferredItem<BlockItem> RUBBER_SAPLING_ITEM = ITEMS.registerSimpleBlockItem("rubber_sapling", ModBlocks.RUBBER_SAPLING);
    public static final DeferredItem<BlockItem> RUBBER_LOG_ITEM = ITEMS.registerSimpleBlockItem("rubber_log", ModBlocks.RUBBER_LOG);
    public static final DeferredItem<BlockItem> STRIPPED_RUBBER_LOG_ITEM = ITEMS.registerSimpleBlockItem("stripped_rubber_log", ModBlocks.STRIPPED_RUBBER_LOG);
    public static final DeferredItem<BlockItem> RUBBER_LEAVES_ITEM = ITEMS.registerSimpleBlockItem("rubber_leaves", ModBlocks.RUBBER_LEAVES);
    public static final DeferredItem<BlockItem> RUBBER_PLANKS_ITEM = ITEMS.registerSimpleBlockItem("rubber_planks", ModBlocks.RUBBER_PLANKS);
    public static final DeferredItem<Item> UNPROCESSED_RESIN = ITEMS.registerItem("unprocessed_resin", Item::new, p -> p.stacksTo(64));

    // Industrial Crops: Industrial Hemp & Mulberry Seeds & Harvested Materials
    public static final DeferredItem<BlockItem> INDUSTRIAL_HEMP_SEEDS = ITEMS.registerItem(
            "industrial_hemp_seeds",
            p -> new BlockItem(ModBlocks.INDUSTRIAL_HEMP_CROP.get(), p),
            p -> p.stacksTo(64)
    );
    public static final DeferredItem<Item> HEMP_FIBER = ITEMS.registerItem("hemp_fiber", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<BlockItem> MULBERRY_SEEDS = ITEMS.registerItem(
            "mulberry_seeds",
            p -> new BlockItem(ModBlocks.MULBERRY_CROP.get(), p),
            p -> p.stacksTo(64)
    );
    public static final DeferredItem<Item> MULBERRY_LEAF = ITEMS.registerItem("mulberry_leaf", Item::new, p -> p.stacksTo(64));

    // Phase 4: AIO Mek Suit Sub-Components, Charging Modules & 4-Piece Armor Set
    public static final DeferredItem<Item> MICRO_SERVO = ITEMS.registerItem("micro_servo", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> HYDRAULIC_ACTUATOR = ITEMS.registerItem("hydraulic_actuator", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> BALLISTIC_LINER = ITEMS.registerItem("ballistic_liner", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> EXOSKELETON_FRAME = ITEMS.registerItem("exoskeleton_frame", Item::new, p -> p.stacksTo(16));
    public static final DeferredItem<Item> MEK_POWER_CORE = ITEMS.registerItem("mek_power_core", Item::new, p -> p.stacksTo(16));

    public static final DeferredItem<Item> MEK_SOLAR_MODULE = ITEMS.registerItem(
            "mek_solar_module",
            p -> new Item(p) {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context,
                                            net.minecraft.world.item.component.TooltipDisplay display,
                                            java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipAdder,
                                            net.minecraft.world.item.TooltipFlag flag) {
                    super.appendHoverText(stack, context, display, tooltipAdder, flag);
                    tooltipAdder.accept(net.minecraft.network.chat.Component.literal("Install onto any AIO Mek Suit piece in an AIO Workbench")
                            .withStyle(net.minecraft.ChatFormatting.AQUA));
                    tooltipAdder.accept(net.minecraft.network.chat.Component.literal(
                            String.format(java.util.Locale.US, "Generates +%,d FE/t in daylight & unlocks FE/AE/J Inventory Power Sharing",
                                    com.cosmicchew.terminalmod.config.CommonConfig.getMekSuitSolarFePerTick()))
                            .withStyle(net.minecraft.ChatFormatting.YELLOW));
                }
            },
            p -> p.stacksTo(1)
    );

    public static final DeferredItem<Item> MEK_NUCLEAR_MODULE = ITEMS.registerItem(
            "mek_nuclear_module",
            p -> new Item(p) {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context,
                                            net.minecraft.world.item.component.TooltipDisplay display,
                                            java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipAdder,
                                            net.minecraft.world.item.TooltipFlag flag) {
                    super.appendHoverText(stack, context, display, tooltipAdder, flag);
                    tooltipAdder.accept(net.minecraft.network.chat.Component.literal("Install onto any AIO Mek Suit piece in an AIO Workbench")
                            .withStyle(net.minecraft.ChatFormatting.AQUA));
                    tooltipAdder.accept(net.minecraft.network.chat.Component.literal(
                            String.format(java.util.Locale.US, "Generates +%,d FE/t continuously & unlocks FE/AE/J Inventory Power Sharing",
                                    com.cosmicchew.terminalmod.config.CommonConfig.getMekSuitNuclearFePerTick()))
                            .withStyle(net.minecraft.ChatFormatting.GREEN));
                }
            },
            p -> p.stacksTo(1)
    );

    public static final DeferredItem<AioMekArmorItem> AIO_MEK_HELMET = ITEMS.registerItem(
            "aio_mek_helmet",
            p -> new AioMekArmorItem(ArmorType.HELMET, p),
            p -> p.humanoidArmor(AioMekArmorItem.AIO_MEK_MATERIAL, ArmorType.HELMET).fireResistant()
    );
    public static final DeferredItem<AioMekArmorItem> AIO_MEK_CHESTPLATE = ITEMS.registerItem(
            "aio_mek_chestplate",
            p -> new AioMekArmorItem(ArmorType.CHESTPLATE, p),
            p -> p.humanoidArmor(AioMekArmorItem.AIO_MEK_MATERIAL, ArmorType.CHESTPLATE).fireResistant()
    );
    public static final DeferredItem<AioMekArmorItem> AIO_MEK_LEGGINGS = ITEMS.registerItem(
            "aio_mek_leggings",
            p -> new AioMekArmorItem(ArmorType.LEGGINGS, p),
            p -> p.humanoidArmor(AioMekArmorItem.AIO_MEK_MATERIAL, ArmorType.LEGGINGS).fireResistant()
    );
    public static final DeferredItem<AioMekArmorItem> AIO_MEK_BOOTS = ITEMS.registerItem(
            "aio_mek_boots",
            p -> new AioMekArmorItem(ArmorType.BOOTS, p),
            p -> p.humanoidArmor(AioMekArmorItem.AIO_MEK_MATERIAL, ArmorType.BOOTS).fireResistant()
    );

    public static final java.util.List<DeferredItem<AioMekArmorItem>> ALL_MEK_ARMOR = java.util.List.of(
            AIO_MEK_HELMET, AIO_MEK_CHESTPLATE, AIO_MEK_LEGGINGS, AIO_MEK_BOOTS
    );

    // AIO Workbench Block Item & 9 AIO Mek Suit Modular Upgrade Cards
    public static final DeferredItem<net.minecraft.world.item.BlockItem> AIO_WORKBENCH = ITEMS.registerSimpleBlockItem(
            "aio_workbench",
            ModBlocks.AIO_WORKBENCH
    );

    public static final DeferredItem<MekSuitUpgradeCardItem> NIGHTVISION_CARD = ITEMS.registerItem(
            "nightvision_card",
            p -> new MekSuitUpgradeCardItem(MekSuitUpgrade.NIGHTVISION, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<MekSuitUpgradeCardItem> WATERBREATHING_CARD = ITEMS.registerItem(
            "waterbreathing_card",
            p -> new MekSuitUpgradeCardItem(MekSuitUpgrade.WATERBREATHING, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<MekSuitUpgradeCardItem> FIRE_RESIST_CARD = ITEMS.registerItem(
            "fire_resist_card",
            p -> new MekSuitUpgradeCardItem(MekSuitUpgrade.FIRE_RESIST, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<MekSuitUpgradeCardItem> AUTO_FEED_CARD = ITEMS.registerItem(
            "auto_feed_card",
            p -> new MekSuitUpgradeCardItem(MekSuitUpgrade.AUTO_FEED, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<MekSuitUpgradeCardItem> KNOCKBACK_RESIST_CARD = ITEMS.registerItem(
            "knockback_resist_card",
            p -> new MekSuitUpgradeCardItem(MekSuitUpgrade.KNOCKBACK_RESIST, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<MekSuitUpgradeCardItem> CREATIVE_FLIGHT_CARD = ITEMS.registerItem(
            "creative_flight_card",
            p -> new MekSuitUpgradeCardItem(MekSuitUpgrade.CREATIVE_FLIGHT, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<MekSuitUpgradeCardItem> LIQUID_WALKING_CARD = ITEMS.registerItem(
            "liquid_walking_card",
            p -> new MekSuitUpgradeCardItem(MekSuitUpgrade.LIQUID_WALKING, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<MekSuitUpgradeCardItem> SPEED_CARD = ITEMS.registerItem(
            "speed_card",
            p -> new MekSuitUpgradeCardItem(MekSuitUpgrade.SPEED, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<MekSuitUpgradeCardItem> STEP_UP_CARD = ITEMS.registerItem(
            "step_up_card",
            p -> new MekSuitUpgradeCardItem(MekSuitUpgrade.STEP_UP, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<MekSuitUpgradeCardItem> SONAR_PULSE_CARD = ITEMS.registerItem(
            "sonar_pulse_card",
            p -> new MekSuitUpgradeCardItem(MekSuitUpgrade.SONAR_PULSE, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<MekSuitUpgradeCardItem> STRENGTH_CARD = ITEMS.registerItem(
            "strength_card",
            p -> new MekSuitUpgradeCardItem(MekSuitUpgrade.STRENGTH, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<MekSuitUpgradeCardItem> SOUL_SPEED_CARD = ITEMS.registerItem(
            "soul_speed_card",
            p -> new MekSuitUpgradeCardItem(MekSuitUpgrade.SOUL_SPEED, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<MekSuitUpgradeCardItem> INVISIBILITY_CARD = ITEMS.registerItem(
            "invisibility_card",
            p -> new MekSuitUpgradeCardItem(MekSuitUpgrade.INVISIBILITY, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<MekSuitUpgradeCardItem> LUCK_MODULE_CHIP = ITEMS.registerItem(
            "luck_module_chip",
            p -> new MekSuitUpgradeCardItem(MekSuitUpgrade.LUCK, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<MekSuitUpgradeCardItem> TELEMETRY_VISOR_CHIP = ITEMS.registerItem(
            "telemetry_visor_chip",
            p -> new MekSuitUpgradeCardItem(MekSuitUpgrade.TELEMETRY_VISOR, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<MekSuitUpgradeCardItem> AIO_DIMENSIONAL_RIFT_CHIP = ITEMS.registerItem(
            "aio_dimensional_rift_chip",
            p -> new MekSuitUpgradeCardItem(MekSuitUpgrade.DIMENSIONAL_RIFT, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<MekSuitUpgradeCardItem> TACTICAL_BODYCAM_CHIP = ITEMS.registerItem(
            "tactical_bodycam_chip",
            p -> new MekSuitUpgradeCardItem(MekSuitUpgrade.TACTICAL_BODYCAM, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.SquadLinkCardItem> SQUAD_LINK_CARD = ITEMS.registerItem(
            "squad_link_card",
            p -> new com.cosmicchew.terminalmod.item.SquadLinkCardItem(false, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.SquadLinkCardItem> DIMENSIONAL_SQUAD_LINK_CARD = ITEMS.registerItem(
            "dimensional_squad_link_card",
            p -> new com.cosmicchew.terminalmod.item.SquadLinkCardItem(true, p),
            p -> p.stacksTo(1)
    );

    public static final java.util.List<DeferredItem<MekSuitUpgradeCardItem>> ALL_MEK_UPGRADE_CARDS = java.util.List.of(
            NIGHTVISION_CARD, WATERBREATHING_CARD, FIRE_RESIST_CARD,
            AUTO_FEED_CARD, KNOCKBACK_RESIST_CARD, CREATIVE_FLIGHT_CARD,
            LIQUID_WALKING_CARD, SPEED_CARD, STEP_UP_CARD, SONAR_PULSE_CARD, STRENGTH_CARD, SOUL_SPEED_CARD, INVISIBILITY_CARD, LUCK_MODULE_CHIP, TELEMETRY_VISOR_CHIP, AIO_DIMENSIONAL_RIFT_CHIP, TACTICAL_BODYCAM_CHIP
    );

    // AIO Mek Sword & 7 Sword Enchantment Module Chips
    public static final DeferredItem<com.cosmicchew.terminalmod.item.AioMekSwordItem> AIO_MEK_SWORD = ITEMS.registerItem(
            "aio_mek_sword",
            com.cosmicchew.terminalmod.item.AioMekSwordItem::new,
            p -> p.sword(com.cosmicchew.terminalmod.item.AioMekSwordItem.AIO_MEK_SWORD_MATERIAL, 4.0F, -2.4F)
                    .fireResistant()
                    .component(net.minecraft.core.component.DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.SwordEnchantModuleCardItem> SHARPNESS_MODULE_CHIP = ITEMS.registerItem(
            "sharpness_module_chip",
            p -> new com.cosmicchew.terminalmod.item.SwordEnchantModuleCardItem(com.cosmicchew.terminalmod.item.SwordEnchantModule.SHARPNESS, p),
            p -> p.stacksTo(16)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.SwordEnchantModuleCardItem> SMITE_MODULE_CHIP = ITEMS.registerItem(
            "smite_module_chip",
            p -> new com.cosmicchew.terminalmod.item.SwordEnchantModuleCardItem(com.cosmicchew.terminalmod.item.SwordEnchantModule.SMITE, p),
            p -> p.stacksTo(16)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.SwordEnchantModuleCardItem> BANE_OF_ARTHROPODS_MODULE_CHIP = ITEMS.registerItem(
            "bane_of_arthropods_module_chip",
            p -> new com.cosmicchew.terminalmod.item.SwordEnchantModuleCardItem(com.cosmicchew.terminalmod.item.SwordEnchantModule.BANE_OF_ARTHROPODS, p),
            p -> p.stacksTo(16)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.SwordEnchantModuleCardItem> KNOCKBACK_MODULE_CHIP = ITEMS.registerItem(
            "knockback_module_chip",
            p -> new com.cosmicchew.terminalmod.item.SwordEnchantModuleCardItem(com.cosmicchew.terminalmod.item.SwordEnchantModule.KNOCKBACK, p),
            p -> p.stacksTo(16)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.SwordEnchantModuleCardItem> FIRE_ASPECT_MODULE_CHIP = ITEMS.registerItem(
            "fire_aspect_module_chip",
            p -> new com.cosmicchew.terminalmod.item.SwordEnchantModuleCardItem(com.cosmicchew.terminalmod.item.SwordEnchantModule.FIRE_ASPECT, p),
            p -> p.stacksTo(16)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.SwordEnchantModuleCardItem> LOOTING_MODULE_CHIP = ITEMS.registerItem(
            "looting_module_chip",
            p -> new com.cosmicchew.terminalmod.item.SwordEnchantModuleCardItem(com.cosmicchew.terminalmod.item.SwordEnchantModule.LOOTING, p),
            p -> p.stacksTo(16)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.SwordEnchantModuleCardItem> SWEEPING_EDGE_MODULE_CHIP = ITEMS.registerItem(
            "sweeping_edge_module_chip",
            p -> new com.cosmicchew.terminalmod.item.SwordEnchantModuleCardItem(com.cosmicchew.terminalmod.item.SwordEnchantModule.SWEEPING_EDGE, p),
            p -> p.stacksTo(16)
    );

    public static final java.util.List<DeferredItem<com.cosmicchew.terminalmod.item.SwordEnchantModuleCardItem>> ALL_SWORD_MODULE_CHIPS = java.util.List.of(
            SHARPNESS_MODULE_CHIP, SMITE_MODULE_CHIP, BANE_OF_ARTHROPODS_MODULE_CHIP,
            KNOCKBACK_MODULE_CHIP, FIRE_ASPECT_MODULE_CHIP, LOOTING_MODULE_CHIP, SWEEPING_EDGE_MODULE_CHIP
    );

    static {
        for (MetalType metal : MetalType.values()) {
            RAW_METALS.put(metal, ITEMS.registerItem(metal.getRawItemId(), Item::new, p -> p.stacksTo(64)));
            METAL_DUSTS.put(metal, ITEMS.registerItem(metal.getDustId(), Item::new, p -> p.stacksTo(64)));
            METAL_INGOTS.put(metal, ITEMS.registerItem(metal.getIngotId(), Item::new, p -> p.stacksTo(64)));
            METAL_NUGGETS.put(metal, ITEMS.registerItem(metal.getNuggetId(), Item::new, p -> p.stacksTo(64)));
            METAL_PLATES.put(metal, ITEMS.registerItem(metal.getPlateId(), Item::new, p -> p.stacksTo(64)));

            METAL_ORE_ITEMS.put(metal, ITEMS.registerSimpleBlockItem(metal.getOreId(), ModBlocks.METAL_ORES.get(metal)));
            DEEPSLATE_METAL_ORE_ITEMS.put(metal, ITEMS.registerSimpleBlockItem(metal.getDeepslateOreId(), ModBlocks.DEEPSLATE_METAL_ORES.get(metal)));
            RAW_METAL_BLOCK_ITEMS.put(metal, ITEMS.registerSimpleBlockItem(metal.getRawBlockId(), ModBlocks.RAW_METAL_BLOCKS.get(metal)));
            METAL_BLOCK_ITEMS.put(metal, ITEMS.registerSimpleBlockItem(metal.getStorageBlockId(), ModBlocks.METAL_BLOCKS.get(metal)));
        }

        for (MineralOreType mineral : MineralOreType.values()) {
            MINERAL_ORE_ITEMS.put(mineral, ITEMS.registerSimpleBlockItem(mineral.getOreId(), ModBlocks.MINERAL_ORES.get(mineral)));
            DEEPSLATE_MINERAL_ORE_ITEMS.put(mineral, ITEMS.registerSimpleBlockItem(mineral.getDeepslateOreId(), ModBlocks.DEEPSLATE_MINERAL_ORES.get(mineral)));
        }

        for (VanillaPlateType vanillaPlate : VanillaPlateType.values()) {
            VANILLA_PLATES.put(vanillaPlate, ITEMS.registerItem(
                    vanillaPlate.getPlateId(),
                    Item::new,
                    p -> vanillaPlate == VanillaPlateType.NETHERITE ? p.stacksTo(64).fireResistant() : p.stacksTo(64)
            ));
        }

        for (AlloyType alloy : AlloyType.values()) {
            ALLOY_INGOTS.put(alloy, ITEMS.registerItem(alloy.getIngotId(), Item::new, p -> p.stacksTo(64)));
            ALLOY_NUGGETS.put(alloy, ITEMS.registerItem(alloy.getNuggetId(), Item::new, p -> p.stacksTo(64)));
            ALLOY_DUSTS.put(alloy, ITEMS.registerItem(alloy.getDustId(), Item::new, p -> p.stacksTo(64)));
            ALLOY_PLATES.put(alloy, ITEMS.registerItem(alloy.getPlateId(), Item::new, p -> p.stacksTo(64)));
            ALLOY_BLOCK_ITEMS.put(alloy, ITEMS.registerSimpleBlockItem(alloy.getStorageBlockId(), ModBlocks.ALLOY_BLOCKS.get(alloy)));
        }

        for (GemType gem : GemType.values()) {
            GEMS_AND_MATERIALS.put(gem, ITEMS.registerItem(gem.getId(), Item::new, p -> p.stacksTo(64)));
        }

        for (FluidType fluid : FluidType.values()) {
            FLUID_BUCKETS.put(fluid, ITEMS.registerItem(
                    fluid.getBucketId(),
                    p -> new BucketItem(ModFluids.SOURCES.get(fluid).get(), p),
                    p -> p.craftRemainder(Items.BUCKET).stacksTo(1)
            ));
        }

        for (HammerTier tier : HammerTier.values()) {
            HAMMERS.put(tier, ITEMS.registerItem(
                    tier.getId(),
                    p -> new HammerItem(tier, p),
                    p -> p.stacksTo(1).durability(tier.getDurability())
            ));
        }

        for (MachineType machineType : MachineType.values()) {
            Map<MachineTier, DeferredItem<MachineBlockItem>> tierMap = new EnumMap<>(MachineTier.class);
            for (MachineTier tier : MachineTier.values()) {
                tierMap.put(tier, ITEMS.registerItem(
                        machineType.getBlockId(tier),
                        p -> new MachineBlockItem(ModBlocks.TIERED_MACHINES.get(machineType).get(tier).get(), p),
                        Item.Properties::useBlockDescriptionPrefix
                ));
            }
            TIERED_MACHINE_ITEMS.put(machineType, tierMap);
        }

        for (DrillTier drillTier : DrillTier.values()) {
            MINING_DRILLS.put(drillTier, ITEMS.registerItem(
                    drillTier.getId(),
                    p -> new MiningDrillItem(drillTier, p),
                    p -> p.stacksTo(1)
            ));
        }

        for (MachineTier tier : MachineTier.values()) {
            SOLAR_PANEL_ITEMS.put(tier, ITEMS.registerItem(
                    tier.getId() + "_solar_panel",
                    p -> new BlockItem(ModBlocks.SOLAR_PANELS.get(tier).get(), p) {
                        @Override
                        public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context,
                                                    net.minecraft.world.item.component.TooltipDisplay display,
                                                    java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipAdder,
                                                    net.minecraft.world.item.TooltipFlag flag) {
                            super.appendHoverText(stack, context, display, tooltipAdder, flag);
                            tooltipAdder.accept(net.minecraft.network.chat.Component.literal(
                                    String.format(java.util.Locale.US, "Peak Output: %,d FE/t | Buffer: %,d FE",
                                            com.cosmicchew.terminalmod.block.entity.SolarPanelBlockEntity.getPeakGeneration(tier),
                                            com.cosmicchew.terminalmod.block.entity.SolarPanelBlockEntity.getMaxEnergy(tier)))
                                    .withStyle(tier.getChatColor()));
                        }
                    },
                    Item.Properties::useBlockDescriptionPrefix
            ));

            NUCLEAR_REACTOR_ITEMS.put(tier, ITEMS.registerItem(
                    tier.getId() + "_nuclear_reactor",
                    p -> new BlockItem(ModBlocks.NUCLEAR_REACTORS.get(tier).get(), p) {
                        @Override
                        public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context,
                                                    net.minecraft.world.item.component.TooltipDisplay display,
                                                    java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipAdder,
                                                    net.minecraft.world.item.TooltipFlag flag) {
                            super.appendHoverText(stack, context, display, tooltipAdder, flag);
                            tooltipAdder.accept(net.minecraft.network.chat.Component.literal(
                                    String.format(java.util.Locale.US, "Output: %,d FE/t | Buffer: %,d FE",
                                            com.cosmicchew.terminalmod.block.entity.NuclearReactorBlockEntity.getPeakGeneration(tier),
                                            com.cosmicchew.terminalmod.block.entity.NuclearReactorBlockEntity.getMaxEnergy(tier)))
                                    .withStyle(tier.getChatColor()));
                            tooltipAdder.accept(net.minecraft.network.chat.Component.literal(
                                    "Requires Uranium Fuel Rods + Heavy Water Coolant (Safe Throttling)")
                                    .withStyle(net.minecraft.ChatFormatting.GRAY));
                        }
                    },
                    Item.Properties::useBlockDescriptionPrefix
            ));

            CHARGE_STATION_PLATE_ITEMS.put(tier, ITEMS.registerItem(
                    tier.getId() + "_charge_station_plate",
                    p -> new BlockItem(ModBlocks.CHARGE_STATION_PLATES.get(tier).get(), p) {
                        @Override
                        public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context,
                                                    net.minecraft.world.item.component.TooltipDisplay display,
                                                    java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipAdder,
                                                    net.minecraft.world.item.TooltipFlag flag) {
                            super.appendHoverText(stack, context, display, tooltipAdder, flag);
                            tooltipAdder.accept(net.minecraft.network.chat.Component.literal(
                                    String.format(java.util.Locale.US, "Transfer: %,d FE/t | Buffer: %,d FE",
                                            com.cosmicchew.terminalmod.block.entity.ChargeStationPlateBlockEntity.getTransferRate(tier),
                                            com.cosmicchew.terminalmod.block.entity.ChargeStationPlateBlockEntity.getMaxEnergy(tier)))
                                    .withStyle(tier.getChatColor()));
                            tooltipAdder.accept(net.minecraft.network.chat.Component.literal(
                                    "Stand on pad to rapidly charge equipped armor, drills & inventory")
                                    .withStyle(net.minecraft.ChatFormatting.GRAY));
                        }
                    },
                    Item.Properties::useBlockDescriptionPrefix
            ));
        }
    }

    // Backwards-compatible aliases for Tin materials & block items (unified under MetalType.TIN)
    public static final DeferredItem<Item> RAW_TIN = RAW_METALS.get(MetalType.TIN);
    public static final DeferredItem<Item> TIN_INGOT = METAL_INGOTS.get(MetalType.TIN);
    public static final DeferredItem<Item> TIN_DUST = METAL_DUSTS.get(MetalType.TIN);
    public static final DeferredItem<Item> TIN_NUGGET = METAL_NUGGETS.get(MetalType.TIN);
    public static final DeferredItem<Item> TIN_PLATE = METAL_PLATES.get(MetalType.TIN);
    public static final DeferredItem<BlockItem> TIN_ORE_BLOCK_ITEM = METAL_ORE_ITEMS.get(MetalType.TIN);
    public static final DeferredItem<BlockItem> DEEPSLATE_TIN_ORE_BLOCK_ITEM = DEEPSLATE_METAL_ORE_ITEMS.get(MetalType.TIN);
    public static final DeferredItem<BlockItem> RAW_TIN_BLOCK_ITEM = RAW_METAL_BLOCK_ITEMS.get(MetalType.TIN);
    public static final DeferredItem<BlockItem> TIN_BLOCK_ITEM = METAL_BLOCK_ITEMS.get(MetalType.TIN);

    public static final DeferredItem<net.minecraft.world.item.BlockItem> ESSENCE_CHAMBER_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(
            "essence_chamber",
            ModBlocks.ESSENCE_CHAMBER
    );

    public static final DeferredItem<net.minecraft.world.item.BlockItem> COMPRESSION_MACHINE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(
            "compression_machine",
            ModBlocks.COMPRESSION_MACHINE
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.MobEssenceItem> MOB_ESSENCE = ITEMS.registerItem(
            "mob_essence",
            p -> new com.cosmicchew.terminalmod.item.MobEssenceItem(null, p),
            p -> p.stacksTo(64)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.MobCoreItem> MOB_CORE = ITEMS.registerItem(
            "mob_core",
            p -> new com.cosmicchew.terminalmod.item.MobCoreItem(null, p),
            p -> p.stacksTo(64)
    );

    public static final DeferredItem<com.cosmicchew.terminalmod.item.MobCanisterItem> SEALED_MOB_CANISTER = ITEMS.registerItem(
            "sealed_mob_canister",
            p -> new com.cosmicchew.terminalmod.item.MobCanisterItem(null, p),
            p -> p.stacksTo(1)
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

    // Tiered Fluid Pipes (Copper, PVC, Silicone)
    public static final DeferredItem<BlockItem> COPPER_FLUID_PIPE_ITEM = registerFluidPipeItem("copper_fluid_pipe", ModBlocks.COPPER_FLUID_PIPE);
    public static final DeferredItem<BlockItem> PVC_FLUID_PIPE_ITEM = registerFluidPipeItem("pvc_fluid_pipe", ModBlocks.PVC_FLUID_PIPE);
    public static final DeferredItem<BlockItem> SILICONE_FLUID_PIPE_ITEM = registerFluidPipeItem("silicone_fluid_pipe", ModBlocks.SILICONE_FLUID_PIPE);
    public static final DeferredItem<BlockItem> PRESSURIZED_STEAM_PIPE_ITEM = registerFluidPipeItem("pressurized_steam_pipe", ModBlocks.PRESSURIZED_STEAM_PIPE);
    public static final DeferredItem<BlockItem> HV_PRESSURIZED_STEAM_PIPE_ITEM = registerFluidPipeItem("hv_pressurized_steam_pipe", ModBlocks.HV_PRESSURIZED_STEAM_PIPE);

    // Tiered Voltage Power Cables (Insulated, Jacketed, Armored HV, Shielded EHV)
    public static final DeferredItem<BlockItem> INSULATED_POWER_CABLE_ITEM = ITEMS.registerSimpleBlockItem("insulated_power_cable", ModBlocks.INSULATED_POWER_CABLE);
    public static final DeferredItem<BlockItem> JACKETED_POWER_CABLE_ITEM = ITEMS.registerSimpleBlockItem("jacketed_power_cable", ModBlocks.JACKETED_POWER_CABLE);
    public static final DeferredItem<BlockItem> ARMORED_HV_POWER_CABLE_ITEM = ITEMS.registerSimpleBlockItem("armored_hv_power_cable", ModBlocks.ARMORED_HV_POWER_CABLE);
    public static final DeferredItem<BlockItem> SHIELDED_EHV_POWER_CABLE_ITEM = ITEMS.registerSimpleBlockItem("shielded_ehv_power_cable", ModBlocks.SHIELDED_EHV_POWER_CABLE);

    // Tiered Universal Cables (Insulated, Jacketed, Armored HV, Shielded EHV)
    public static final DeferredItem<BlockItem> INSULATED_UNIVERSAL_CABLE_ITEM = ITEMS.registerSimpleBlockItem("insulated_universal_cable", ModBlocks.INSULATED_UNIVERSAL_CABLE);
    public static final DeferredItem<BlockItem> JACKETED_UNIVERSAL_CABLE_ITEM = ITEMS.registerSimpleBlockItem("jacketed_universal_cable", ModBlocks.JACKETED_UNIVERSAL_CABLE);
    public static final DeferredItem<BlockItem> ARMORED_HV_UNIVERSAL_CABLE_ITEM = ITEMS.registerSimpleBlockItem("armored_hv_universal_cable", ModBlocks.ARMORED_HV_UNIVERSAL_CABLE);
    public static final DeferredItem<BlockItem> SHIELDED_EHV_UNIVERSAL_CABLE_ITEM = ITEMS.registerSimpleBlockItem("shielded_ehv_universal_cable", ModBlocks.SHIELDED_EHV_UNIVERSAL_CABLE);

    // Tin Snippers Tool & Copper Wire
    public static final DeferredItem<com.cosmicchew.terminalmod.item.TinSnippersItem> TIN_SNIPPERS = ITEMS.registerItem(
            "tin_snippers",
            com.cosmicchew.terminalmod.item.TinSnippersItem::new,
            p -> p.durability(256).stacksTo(1)
    );
    public static final DeferredItem<Item> COPPER_WIRE = ITEMS.registerItem("copper_wire", Item::new, p -> p);

    // Multiblock Nuclear Reactor BlockItems (3x3x3 to 18x18x18)
    public static final DeferredItem<BlockItem> REACTOR_CASING_ITEM = ITEMS.registerSimpleBlockItem("reactor_casing", ModBlocks.REACTOR_CASING);
    public static final DeferredItem<BlockItem> REACTOR_GLASS_ITEM = ITEMS.registerSimpleBlockItem("reactor_glass", ModBlocks.REACTOR_GLASS);
    public static final DeferredItem<BlockItem> GRAPHITE_MODERATOR_ITEM = ITEMS.registerSimpleBlockItem("graphite_moderator", ModBlocks.GRAPHITE_MODERATOR);
    public static final DeferredItem<BlockItem> REACTOR_PORT_ITEM = ITEMS.registerSimpleBlockItem("reactor_port", ModBlocks.REACTOR_PORT);
    public static final DeferredItem<BlockItem> REACTOR_FUEL_ROD_ITEM = ITEMS.registerSimpleBlockItem("reactor_fuel_rod", ModBlocks.REACTOR_FUEL_ROD);
    public static final DeferredItem<BlockItem> REACTOR_CONTROL_ROD_ITEM = ITEMS.registerSimpleBlockItem("reactor_control_rod", ModBlocks.REACTOR_CONTROL_ROD);
    public static final DeferredItem<BlockItem> REACTOR_COPPER_BUSBAR_ITEM = ITEMS.registerSimpleBlockItem("reactor_copper_busbar", ModBlocks.REACTOR_COPPER_BUSBAR);

    // Multi-Tier Multiblock Power Bank & Transformer BlockItems
    public static final DeferredItem<BlockItem> TRANSFORMER_CASING_ITEM = ITEMS.registerSimpleBlockItem("transformer_casing", ModBlocks.TRANSFORMER_CASING);
    public static final DeferredItem<BlockItem> TRANSFORMER_CORE_ITEM = ITEMS.registerSimpleBlockItem("transformer_core", ModBlocks.TRANSFORMER_CORE);
    public static final DeferredItem<BlockItem> TRANSFORMER_BUSHING_ITEM = ITEMS.registerSimpleBlockItem("transformer_bushing", ModBlocks.TRANSFORMER_BUSHING);
    public static final DeferredItem<BlockItem> POWER_BANK_PORT_ITEM = ITEMS.registerSimpleBlockItem("power_bank_port", ModBlocks.POWER_BANK_PORT);
    public static final DeferredItem<BlockItem> LEAD_ACID_POWER_BANK_ITEM = ITEMS.registerSimpleBlockItem("lead_acid_power_bank", ModBlocks.LEAD_ACID_POWER_BANK);
    public static final DeferredItem<BlockItem> LITHIUM_ION_POWER_BANK_ITEM = ITEMS.registerSimpleBlockItem("lithium_ion_power_bank", ModBlocks.LITHIUM_ION_POWER_BANK);
    public static final DeferredItem<BlockItem> CRYO_SUPERCAP_BANK_ITEM = ITEMS.registerSimpleBlockItem("cryo_supercap_bank", ModBlocks.CRYO_SUPERCAP_BANK);
    public static final DeferredItem<BlockItem> TUNGSTEN_GRID_BANK_ITEM = ITEMS.registerSimpleBlockItem("tungsten_grid_bank", ModBlocks.TUNGSTEN_GRID_BANK);

    // Robotic Sub-Components, Workstation & AIO Constructor Robot
    public static final DeferredItem<Item> TITANIUM_DRONE_CHASSIS = ITEMS.registerItem("titanium_drone_chassis", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> BRUSHLESS_THRUSTER_ROTOR = ITEMS.registerItem("brushless_thruster_rotor", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> OPTICAL_LIDAR_SENSOR = ITEMS.registerItem("optical_lidar_sensor", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> POSITRONIC_LOGIC_CORE = ITEMS.registerItem("positronic_logic_core", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> PRECISION_SERVO_ACTUATOR = ITEMS.registerItem("precision_servo_actuator", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> MICRO_HYDRAULIC_GRIPPER = ITEMS.registerItem("micro_hydraulic_gripper", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> HIGH_DENSITY_FE_CELL = ITEMS.registerItem("high_density_fe_cell", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<com.cosmicchew.terminalmod.item.RobotPowerCellItem> HIGH_DENSITY_LI_ION_CELL = ITEMS.registerItem(
            "high_density_li_ion_cell",
            p -> new com.cosmicchew.terminalmod.item.RobotPowerCellItem(com.cosmicchew.terminalmod.item.RobotPowerCellTier.LI_ION, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.RobotPowerCellItem> SOLID_STATE_GRAPHENE_CELL = ITEMS.registerItem(
            "solid_state_graphene_cell",
            p -> new com.cosmicchew.terminalmod.item.RobotPowerCellItem(com.cosmicchew.terminalmod.item.RobotPowerCellTier.GRAPHENE, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.RobotPowerCellItem> SUPERCAPACITOR_CRYO_CELL = ITEMS.registerItem(
            "supercapacitor_cryo_cell",
            p -> new com.cosmicchew.terminalmod.item.RobotPowerCellItem(com.cosmicchew.terminalmod.item.RobotPowerCellTier.CRYO_SUPERCAP, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.AioConstructorRobotItem> AIO_CONSTRUCTOR_ROBOT = ITEMS.registerItem(
            "aio_constructor_robot",
            com.cosmicchew.terminalmod.item.AioConstructorRobotItem::new,
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<BlockItem> ROBOTIC_CONSTRUCTOR_WORKSTATION_ITEM = ITEMS.registerSimpleBlockItem(
            "robotic_constructor_workstation", ModBlocks.ROBOTIC_CONSTRUCTOR_WORKSTATION
    );
    public static final DeferredItem<BlockItem> SEISMIC_THUMPER_ITEM = ITEMS.registerSimpleBlockItem(
            "seismic_thumper", ModBlocks.SEISMIC_THUMPER
    );
    public static final DeferredItem<BlockItem> DIRECTIONAL_CORE_DRILL_ITEM = ITEMS.registerSimpleBlockItem(
            "directional_core_drill", ModBlocks.DIRECTIONAL_CORE_DRILL
    );
    public static final DeferredItem<BlockItem> MASS_DRIVER_LAUNCHER_ITEM = ITEMS.registerSimpleBlockItem(
            "mass_driver_launcher", ModBlocks.MASS_DRIVER_LAUNCHER
    );
    public static final DeferredItem<BlockItem> MASS_DRIVER_CATCHER_ITEM = ITEMS.registerSimpleBlockItem(
            "mass_driver_catcher", ModBlocks.MASS_DRIVER_CATCHER
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.TitaniumCargoPodItem> TITANIUM_CARGO_POD = ITEMS.registerItem(
            "titanium_cargo_pod",
            com.cosmicchew.terminalmod.item.TitaniumCargoPodItem::new,
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<BlockItem> IONOSPHERIC_LIGHTNING_SPIRE_ITEM = ITEMS.registerSimpleBlockItem(
            "ionospheric_lightning_spire", ModBlocks.IONOSPHERIC_LIGHTNING_SPIRE
    );
    public static final DeferredItem<BlockItem> HOLOGRAPHIC_PROJECTOR_PYLON_ITEM = ITEMS.registerItem(
            "holographic_projector_pylon",
            props -> new BlockItem(ModBlocks.HOLOGRAPHIC_PROJECTOR_PYLON.get(), props) {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, TooltipContext context,
                                            net.minecraft.world.item.component.TooltipDisplay display,
                                            java.util.function.Consumer<net.minecraft.network.chat.Component> tooltipAdder,
                                            net.minecraft.world.item.TooltipFlag flag) {
                    super.appendHoverText(stack, context, display, tooltipAdder, flag);
                    tooltipAdder.accept(net.minecraft.network.chat.Component.translatable("tooltip.aioterminalmod.holographic_projector_pylon.line1")
                            .withStyle(net.minecraft.ChatFormatting.AQUA));
                    tooltipAdder.accept(net.minecraft.network.chat.Component.translatable("tooltip.aioterminalmod.holographic_projector_pylon.line2")
                            .withStyle(net.minecraft.ChatFormatting.GRAY));
                    tooltipAdder.accept(net.minecraft.network.chat.Component.translatable("tooltip.aioterminalmod.holographic_projector_pylon.line3")
                            .withStyle(net.minecraft.ChatFormatting.DARK_AQUA));
                }
            },
            Item.Properties::useBlockDescriptionPrefix
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.AioSecurityDroneItem> AIO_SECURITY_DRONE = ITEMS.registerItem(
            "aio_security_drone",
            com.cosmicchew.terminalmod.item.AioSecurityDroneItem::new,
            p -> p.stacksTo(1)
    );

    // Mind-Chip AIO Mek Follower Chassis & 5 Swappable Mind-Chips
    public static final DeferredItem<com.cosmicchew.terminalmod.item.MekFollowerItem> MEK_FOLLOWER_CHASSIS = ITEMS.registerItem(
            "mek_follower_chassis",
            com.cosmicchew.terminalmod.item.MekFollowerItem::new,
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.MindChipItem> MIND_CHIP_COMBAT = ITEMS.registerItem(
            "mind_chip_combat",
            p -> new com.cosmicchew.terminalmod.item.MindChipItem(com.cosmicchew.terminalmod.item.MindChipType.COMBAT, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.MindChipItem> MIND_CHIP_MINER = ITEMS.registerItem(
            "mind_chip_miner",
            p -> new com.cosmicchew.terminalmod.item.MindChipItem(com.cosmicchew.terminalmod.item.MindChipType.MINER, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.MindChipItem> MIND_CHIP_LOGISTICS = ITEMS.registerItem(
            "mind_chip_logistics",
            p -> new com.cosmicchew.terminalmod.item.MindChipItem(com.cosmicchew.terminalmod.item.MindChipType.LOGISTICS, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.MindChipItem> MIND_CHIP_MEDIC = ITEMS.registerItem(
            "mind_chip_medic",
            p -> new com.cosmicchew.terminalmod.item.MindChipItem(com.cosmicchew.terminalmod.item.MindChipType.MEDIC, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.MindChipItem> MIND_CHIP_SENTRY = ITEMS.registerItem(
            "mind_chip_sentry",
            p -> new com.cosmicchew.terminalmod.item.MindChipItem(com.cosmicchew.terminalmod.item.MindChipType.SENTRY, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.ScannerGunItem> SCANNER_GUN = ITEMS.registerItem(
            "scanner_gun",
            com.cosmicchew.terminalmod.item.ScannerGunItem::new,
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.AioCommandTabletItem> SECURITY_REPAIR_DRONE_TABLET = ITEMS.registerItem(
            "security_repair_drone_tablet",
            com.cosmicchew.terminalmod.item.AioCommandTabletItem::new,
            p -> p.stacksTo(1)
    );

    // AIO Orbital Space Elevator Structural BlockItems
    public static final DeferredItem<BlockItem> AIO_ORBITAL_SPACE_ELEVATOR_CONTROLLER_ITEM = ITEMS.registerSimpleBlockItem(
            "aio_orbital_space_elevator_controller", ModBlocks.AIO_ORBITAL_SPACE_ELEVATOR_CONTROLLER);
    public static final DeferredItem<BlockItem> AIO_REINFORCED_TITANIUM_TRUSS_ITEM = ITEMS.registerSimpleBlockItem(
            "aio_reinforced_titanium_truss", ModBlocks.AIO_REINFORCED_TITANIUM_TRUSS);
    public static final DeferredItem<BlockItem> AIO_CARBON_TETHER_CABLE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(
            "aio_carbon_tether_cable_block", ModBlocks.AIO_CARBON_TETHER_CABLE_BLOCK);
    public static final DeferredItem<BlockItem> AIO_SUPERCONDUCTING_TETHER_CORE_ITEM = ITEMS.registerSimpleBlockItem(
            "aio_superconducting_tether_core", ModBlocks.AIO_SUPERCONDUCTING_TETHER_CORE);
    public static final DeferredItem<BlockItem> AIO_ELEVATOR_INPUT_PORT_ITEM = ITEMS.registerSimpleBlockItem(
            "aio_elevator_input_port", ModBlocks.AIO_ELEVATOR_INPUT_PORT);
    public static final DeferredItem<BlockItem> AIO_ELEVATOR_OUTPUT_PORT_ITEM = ITEMS.registerSimpleBlockItem(
            "aio_elevator_output_port", ModBlocks.AIO_ELEVATOR_OUTPUT_PORT);

    // Space-Harvested & Microgravity-Synthesized Resources
    public static final DeferredItem<Item> AIO_HELIUM_3_CANISTER = ITEMS.registerItem("aio_helium_3_canister", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_LUNAR_ILMENITE_REGOLITH = ITEMS.registerItem("aio_lunar_ilmenite_regolith", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_DEUTERIUM_CRYO_ICE = ITEMS.registerItem("aio_deuterium_cryo_ice", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_IRIDIUM_INGOT = ITEMS.registerItem("aio_iridium_ingot", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_IRIDIUM_PLATE = ITEMS.registerItem("aio_iridium_plate", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_OSMIUM_INGOT = ITEMS.registerItem("aio_osmium_ingot", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_OSMIUM_PLATE = ITEMS.registerItem("aio_osmium_plate", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_PLATINUM_INGOT = ITEMS.registerItem("aio_platinum_ingot", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_PLATINUM_DUST = ITEMS.registerItem("aio_platinum_dust", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_PALLADIUM_INGOT = ITEMS.registerItem("aio_palladium_ingot", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_PALLADIUM_DUST = ITEMS.registerItem("aio_palladium_dust", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_METEORIC_NICKEL_IRON_INGOT = ITEMS.registerItem("aio_meteoric_nickel_iron_ingot", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_ZBLAN_OPTICAL_FIBER = ITEMS.registerItem("aio_zblan_optical_fiber", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_ZERO_G_SUPERALLOY_INGOT = ITEMS.registerItem("aio_zero_g_superalloy_ingot", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_MONOCRYSTALLINE_SILICON_BOULE = ITEMS.registerItem("aio_monocrystalline_silicon_boule", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_AEROGEL_FOAM_INSULATION = ITEMS.registerItem("aio_aerogel_foam_insulation", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<BlockItem> AIO_HEAVY_WATER_COOLING_MANIFOLD_ITEM = ITEMS.registerSimpleBlockItem(
            "aio_heavy_water_cooling_manifold", ModBlocks.AIO_HEAVY_WATER_COOLING_MANIFOLD);

    // 5-Phase Project Assembly Items
    public static final DeferredItem<Item> AIO_SMART_TITANIUM_PLATING = ITEMS.registerItem("aio_smart_titanium_plating", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_INDUSTRIAL_CARBON_CABLE = ITEMS.registerItem("aio_industrial_carbon_cable", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_MODULAR_CARBON_FRAME = ITEMS.registerItem("aio_modular_carbon_frame", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_PRECISION_SERVO_ASSEMBLY = ITEMS.registerItem("aio_precision_servo_assembly", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_CRYO_STABILIZED_ENGINE = ITEMS.registerItem("aio_cryo_stabilized_engine", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_POSITRONIC_CONTROL_UNIT = ITEMS.registerItem("aio_positronic_control_unit", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_ASSEMBLY_DIRECTOR_CORE = ITEMS.registerItem("aio_assembly_director_core", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_SUPERCONDUCTING_FIELD_GENERATOR = ITEMS.registerItem("aio_superconducting_field_generator", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_THERMAL_PROPULSION_THRUSTER = ITEMS.registerItem("aio_thermal_propulsion_thruster", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_DENSE_NEUTRONIUM_MATRIX = ITEMS.registerItem("aio_dense_neutronium_matrix", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_QUANTUM_AI_SERVER_RACK = ITEMS.registerItem("aio_quantum_ai_server_rack", Item::new, p -> p.stacksTo(64));
    public static final DeferredItem<Item> AIO_ALCUBIERRE_WARP_CORE = ITEMS.registerItem("aio_alcubierre_warp_core", Item::new, p -> p.stacksTo(64));

    // Phase 1-5 Permanent Orbital Unlocks
    public static final DeferredItem<Item> AIO_MK2_OVERCLOCK_MODULE = ITEMS.registerItem("aio_mk2_overclock_module", Item::new, p -> p.stacksTo(16));
    public static final DeferredItem<com.cosmicchew.terminalmod.item.AioOrbitalDropBeaconItem> AIO_ORBITAL_DROP_BEACON = ITEMS.registerItem(
            "aio_orbital_drop_beacon", com.cosmicchew.terminalmod.item.AioOrbitalDropBeaconItem::new, p -> p.stacksTo(16));
    public static final DeferredItem<BlockItem> AIO_ORBITAL_SOLAR_RECEIVER_ITEM = ITEMS.registerSimpleBlockItem(
            "aio_orbital_solar_receiver", ModBlocks.AIO_ORBITAL_SOLAR_RECEIVER);
    public static final DeferredItem<com.cosmicchew.terminalmod.item.RobotPowerCellItem> AIO_QUANTUM_CRYO_CELL = ITEMS.registerItem(
            "aio_quantum_cryo_cell",
            p -> new com.cosmicchew.terminalmod.item.RobotPowerCellItem(com.cosmicchew.terminalmod.item.RobotPowerCellTier.QUANTUM_CRYO, p),
            p -> p.stacksTo(1));
    public static final DeferredItem<BlockItem> AIO_ORBITAL_MATTER_FABRICATOR_ITEM = ITEMS.registerSimpleBlockItem(
            "aio_orbital_matter_fabricator", ModBlocks.AIO_ORBITAL_MATTER_FABRICATOR);

    public static final DeferredItem<com.cosmicchew.terminalmod.item.AioBlueprintScannerItem> AIO_BLUEPRINT_SCANNER = ITEMS.registerItem(
            "aio_blueprint_scanner",
            com.cosmicchew.terminalmod.item.AioBlueprintScannerItem::new,
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.AioBlueprintItem> AIO_BLUEPRINT = ITEMS.registerItem(
            "aio_blueprint",
            com.cosmicchew.terminalmod.item.AioBlueprintItem::new,
            p -> p.stacksTo(16)
    );
    public static final DeferredItem<Item> BLANK_BLUEPRINT = ITEMS.registerItem(
            "blank_blueprint",
            Item::new,
            p -> p.stacksTo(64)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.StructureBlueprintItem> NUCLEAR_REACTOR_BLUEPRINT = ITEMS.registerItem(
            "nuclear_reactor_blueprint",
            p -> new com.cosmicchew.terminalmod.item.StructureBlueprintItem(
                    com.cosmicchew.terminalmod.block.multiblock.MultiblockBlueprintRegistry.STRUCTURE_REACTOR, 5, p),
            p -> p.stacksTo(16)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.StructureBlueprintItem> STEAM_TURBINE_BLUEPRINT = ITEMS.registerItem(
            "steam_turbine_blueprint",
            p -> new com.cosmicchew.terminalmod.item.StructureBlueprintItem(
                    com.cosmicchew.terminalmod.block.multiblock.MultiblockBlueprintRegistry.STRUCTURE_STEAM_TURBINE, 5, p),
            p -> p.stacksTo(16)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.StructureBlueprintItem> BATTERY_BANK_BLUEPRINT = ITEMS.registerItem(
            "battery_bank_blueprint",
            p -> new com.cosmicchew.terminalmod.item.StructureBlueprintItem(
                    com.cosmicchew.terminalmod.block.multiblock.MultiblockBlueprintRegistry.STRUCTURE_POWER_BANK, 5, p),
            p -> p.stacksTo(16)
    );
    public static final DeferredItem<BlockItem> AIO_BLUEPRINT_TABLE_ITEM = ITEMS.registerSimpleBlockItem("aio_blueprint_table", ModBlocks.AIO_BLUEPRINT_TABLE);
    public static final DeferredItem<BlockItem> REACTOR_STEAM_PORT_ITEM = ITEMS.registerSimpleBlockItem("reactor_steam_port", ModBlocks.REACTOR_STEAM_PORT);
    public static final DeferredItem<BlockItem> STEAM_TURBINE_CONTROLLER_ITEM = ITEMS.registerSimpleBlockItem("steam_turbine_controller", ModBlocks.STEAM_TURBINE_CONTROLLER);
    public static final DeferredItem<BlockItem> STEAM_TURBINE_PORT_ITEM = ITEMS.registerSimpleBlockItem("steam_turbine_port", ModBlocks.STEAM_TURBINE_PORT);
    public static final DeferredItem<BlockItem> TURBINE_CASING_ITEM = ITEMS.registerSimpleBlockItem("turbine_casing", ModBlocks.TURBINE_CASING);
    public static final DeferredItem<BlockItem> TURBINE_GLASS_ITEM = ITEMS.registerSimpleBlockItem("turbine_glass", ModBlocks.TURBINE_GLASS);
    public static final DeferredItem<BlockItem> TURBINE_ROTOR_BLADE_ITEM = ITEMS.registerSimpleBlockItem("turbine_rotor_blade", ModBlocks.TURBINE_ROTOR_BLADE);
    public static final DeferredItem<MekSuitUpgradeCardItem> RADIATION_SHIELDING_MODULE = ITEMS.registerItem(
            "radiation_shielding_module",
            p -> new MekSuitUpgradeCardItem(MekSuitUpgrade.RADIATION_SHIELDING, p),
            p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.GeigerCounterItem> GEIGER_COUNTER = ITEMS.registerItem(
            "geiger_counter", com.cosmicchew.terminalmod.item.GeigerCounterItem::new, p -> p.stacksTo(1)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.RadAwayInjectorItem> RAD_AWAY_INJECTOR = ITEMS.registerItem(
            "rad_away_injector", com.cosmicchew.terminalmod.item.RadAwayInjectorItem::new, p -> p.stacksTo(16)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.HazmatArmorItem> HAZMAT_HELMET = ITEMS.registerItem(
            "hazmat_helmet", com.cosmicchew.terminalmod.item.HazmatArmorItem::new,
            p -> p.humanoidArmor(com.cosmicchew.terminalmod.item.HazmatArmorItem.HAZMAT_MATERIAL, ArmorType.HELMET)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.HazmatArmorItem> HAZMAT_CHESTPLATE = ITEMS.registerItem(
            "hazmat_chestplate", com.cosmicchew.terminalmod.item.HazmatArmorItem::new,
            p -> p.humanoidArmor(com.cosmicchew.terminalmod.item.HazmatArmorItem.HAZMAT_MATERIAL, ArmorType.CHESTPLATE)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.HazmatArmorItem> HAZMAT_LEGGINGS = ITEMS.registerItem(
            "hazmat_leggings", com.cosmicchew.terminalmod.item.HazmatArmorItem::new,
            p -> p.humanoidArmor(com.cosmicchew.terminalmod.item.HazmatArmorItem.HAZMAT_MATERIAL, ArmorType.LEGGINGS)
    );
    public static final DeferredItem<com.cosmicchew.terminalmod.item.HazmatArmorItem> HAZMAT_BOOTS = ITEMS.registerItem(
            "hazmat_boots", com.cosmicchew.terminalmod.item.HazmatArmorItem::new,
            p -> p.humanoidArmor(com.cosmicchew.terminalmod.item.HazmatArmorItem.HAZMAT_MATERIAL, ArmorType.BOOTS)
    );
    public static final DeferredItem<BlockItem> VITRIFIED_WASTE_CANISTER_ITEM = ITEMS.registerSimpleBlockItem(
            "vitrified_waste_canister", ModBlocks.VITRIFIED_WASTE_CANISTER
    );
    public static final DeferredItem<BlockItem> SPENT_FUEL_CASK_ITEM = ITEMS.registerSimpleBlockItem(
            "spent_fuel_cask", ModBlocks.SPENT_FUEL_CASK
    );
    public static final DeferredItem<BlockItem> DECONTAMINATION_SCRUBBER_ITEM = ITEMS.registerSimpleBlockItem(
            "decontamination_scrubber", ModBlocks.DECONTAMINATION_SCRUBBER
    );
    public static final DeferredItem<BlockItem> TURBINE_COPPER_COIL_ITEM = ITEMS.registerSimpleBlockItem("turbine_copper_coil", ModBlocks.TURBINE_COPPER_COIL);
    public static final DeferredItem<BlockItem> AIO_TACTICAL_TABLE_ITEM = ITEMS.registerSimpleBlockItem("aio_tactical_table", ModBlocks.AIO_TACTICAL_TABLE);
    public static final DeferredItem<com.cosmicchew.terminalmod.item.TacticalTabletItem> TACTICAL_TABLET = ITEMS.registerItem(
            "tactical_tablet",
            com.cosmicchew.terminalmod.item.TacticalTabletItem::new,
            p -> p.stacksTo(1)
    );
}