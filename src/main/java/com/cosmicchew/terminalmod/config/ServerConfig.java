package com.cosmicchew.terminalmod.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public class ServerConfig {
    public static final ModConfigSpec SPEC;

    // [power]
    private static final ModConfigSpec.BooleanValue REQUIRE_POWER;
    private static final ModConfigSpec.IntValue TERMINAL_BASE_IDLE_DRAIN;
    private static final ModConfigSpec.IntValue TERMINAL_OPERATION_COST;
    private static final ModConfigSpec.IntValue TERMINAL_MAX_ENERGY;
    private static final ModConfigSpec.IntValue HANDHELD_MAX_ENERGY;
    private static final ModConfigSpec.IntValue HANDHELD_ACTION_COST;
    private static final ModConfigSpec.DoubleValue AE2_CONVERSION_RATIO;
    private static final ModConfigSpec.BooleanValue WIRELESS_CHARGING_ENABLED;
    private static final ModConfigSpec.IntValue WIRELESS_CHARGE_RATE_FE_PER_TICK;
    private static final ModConfigSpec.IntValue ENERGY_CELL_CAPACITY;
    private static final ModConfigSpec.IntValue ENERGY_CELL_TRANSFER_RATE;
    private static final ModConfigSpec.DoubleValue MAGNET_CARD_RADIUS;
    private static final ModConfigSpec.DoubleValue BLOCK_MAGNET_RADIUS;

    // [generators]
    private static final ModConfigSpec.IntValue SOLID_GENERATOR_FE_PER_TICK;
    private static final ModConfigSpec.IntValue SOLID_GENERATOR_MAX_ENERGY;
    private static final ModConfigSpec.IntValue FLUID_GENERATOR_LAVA_FE_PER_TICK;
    private static final ModConfigSpec.IntValue FLUID_GENERATOR_XP_FE_PER_TICK;
    private static final ModConfigSpec.IntValue FLUID_GENERATOR_MILK_FE_PER_TICK;
    private static final ModConfigSpec.IntValue GENERATOR_CHARGE_SLOT_RATE;
    private static final ModConfigSpec.DoubleValue GENERATOR_SPEED_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue GENERATOR_EFFICIENCY_MULTIPLIER;

    // [logistics]
    private static final ModConfigSpec.IntValue ITEM_PIPE_TRANSFER_RATE;
    private static final ModConfigSpec.IntValue FLUID_PIPE_TRANSFER_RATE;
    private static final ModConfigSpec.IntValue POWER_CABLE_TRANSFER_RATE;
    private static final ModConfigSpec.IntValue CABLE_TICK_INTERVAL;
    private static final ModConfigSpec.IntValue MAX_CABLE_NETWORK_SIZE;
    private static final ModConfigSpec.IntValue ITEM_PIPE_STACK_UPGRADE_BONUS;
    private static final ModConfigSpec.IntValue FLUID_PIPE_STACK_UPGRADE_BONUS;

    // [tanks_and_storage]
    private static final ModConfigSpec.IntValue TANK_CAPACITY_PER_BLOCK;
    private static final ModConfigSpec.IntValue TANK_MAX_WIDTH;
    private static final ModConfigSpec.IntValue TANK_MAX_HEIGHT;
    private static final ModConfigSpec.BooleanValue ALLOW_CROSS_DIMENSIONAL_HANDHELD;
    private static final ModConfigSpec.IntValue MAX_WIRELESS_RANGE;

    // [pump]
    private static final ModConfigSpec.IntValue PUMP_TICK_INTERVAL;
    private static final ModConfigSpec.IntValue PUMP_SCAN_RADIUS;
    private static final ModConfigSpec.IntValue PUMP_FE_COST_PER_BLOCK;

    // [husbandry]
    private static final ModConfigSpec.IntValue RANCHING_ENERGY_PER_CYCLE;
    private static final ModConfigSpec.IntValue RANCHING_CYCLE_TICKS;
    private static final ModConfigSpec.IntValue BEE_STAGE_TICKS;

    // [mob_grinder]
    private static final ModConfigSpec.DoubleValue ESSENCE_BASE_DROP_CHANCE;
    private static final ModConfigSpec.DoubleValue ESSENCE_LOOTING_BONUS_PER_LEVEL;
    private static final ModConfigSpec.IntValue RARE_MOB_ESSENCE_MIN;
    private static final ModConfigSpec.IntValue RARE_MOB_ESSENCE_MAX;
    private static final ModConfigSpec.IntValue ESSENCE_CHAMBER_XP_COST;
    private static final ModConfigSpec.IntValue COMPRESSION_MACHINE_TICKS;
    private static final ModConfigSpec.IntValue MOB_GRINDER_CYCLE_TICKS;
    private static final ModConfigSpec.IntValue MOB_GRINDER_ENERGY_PER_CYCLE;
    private static final ModConfigSpec.IntValue MOB_CANISTER_STANDARD_DURABILITY;
    private static final ModConfigSpec.IntValue MOB_CANISTER_MID_TIER_DURABILITY;
    private static final ModConfigSpec.IntValue MOB_CANISTER_BOSS_DURABILITY;
    private static final ModConfigSpec.IntValue MOB_CANISTER_RECHARGE_ESSENCE_COST;
    private static final ModConfigSpec.DoubleValue MOB_GRINDER_ESSENCE_REFUND_CHANCE;
    private static final ModConfigSpec.BooleanValue MOB_GRIND_ALLOW_NEUTRAL_MOBS;
    private static final ModConfigSpec.ConfigValue<java.util.List<? extends String>> MOB_GRIND_ENTITY_BLACKLIST;

    // [nuclear_reactor]
    private static final ModConfigSpec.DoubleValue REACTOR_FE_OUTPUT_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue REACTOR_HEAVY_WATER_CONSUMPTION_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue GRAPHITE_MODERATION_BONUS_PER_BLOCK;
    private static final ModConfigSpec.IntValue MAX_REACTOR_OUTER_SIZE;
    private static final ModConfigSpec.IntValue RADIATION_HALF_LIFE_TICKS;

    // [constructor_robots]
    private static final ModConfigSpec.DoubleValue ROBOT_ACTIVE_DRAIN_MULTIPLIER;
    private static final ModConfigSpec.IntValue ROBOT_CHARGE_PAD_SEARCH_RADIUS;
    private static final ModConfigSpec.IntValue ROBOT_MAX_WORK_RANGE;
    private static final ModConfigSpec.IntValue MAX_DEPLOYED_DRONES_PER_PLAYER;
    private static final ModConfigSpec.IntValue MAX_DEPLOYED_SECURITY_REPAIR_DRONES_PER_PLAYER;
    private static final ModConfigSpec.BooleanValue MEK_REPAIR_DRONE_ALLOW_STRICT_OVERWRITE;
    private static final ModConfigSpec.IntValue MEK_DRONE_SENSOR_RADIUS;
    private static final ModConfigSpec.IntValue MEK_DRONE_SCAN_INTERVAL_TICKS;

    // [space_elevator]
    private static final ModConfigSpec.DoubleValue PHASE_ITEM_COST_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue PHASE_LAUNCH_FE_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue ORBITAL_MISSION_DURATION_MULTIPLIER;
    private static final ModConfigSpec.DoubleValue ORBITAL_MISSION_YIELD_MULTIPLIER;

    // [mek_followers]
    private static final ModConfigSpec.IntValue MAX_ACTIVE_MEK_FOLLOWERS_PER_PLAYER;
    private static final ModConfigSpec.IntValue MEK_FOLLOWER_BASE_ENERGY_BUFFER;
    private static final ModConfigSpec.IntValue MEK_FOLLOWER_IDLE_FE_PER_TICK;
    private static final ModConfigSpec.IntValue MEK_FOLLOWER_ACTION_FE_PER_TICK;
    private static final ModConfigSpec.BooleanValue MEK_FOLLOWER_ALLOW_TERMINAL_RESTOCK;
    private static final ModConfigSpec.IntValue MEK_FOLLOWER_LOW_BATTERY_PERCENT;
    private static final ModConfigSpec.BooleanValue MEK_FOLLOWER_ALLOW_MK3_CHIPS;
    private static final ModConfigSpec.IntValue MEK_SQUAD_FORMATION_UPDATE_INTERVAL_TICKS;
    private static final ModConfigSpec.DoubleValue MEK_SQUAD_MAX_FORMATION_RADIUS;
    private static final ModConfigSpec.BooleanValue MEK_ENABLE_TACTICAL_CALLOUTS;
    private static final ModConfigSpec.IntValue MEK_CALLOUT_COOLDOWN_SECONDS;
    private static final ModConfigSpec.BooleanValue MEK_SHARE_CALLOUTS_WITH_TEAM;
    private static final ModConfigSpec.IntValue MEK_FOLLOWER_WIRELESS_CHARGE_RANGE;
    private static final ModConfigSpec.IntValue MEK_FOLLOWER_WIRELESS_CHARGE_RATE;
    private static final ModConfigSpec.IntValue MEK_FOLLOWER_MAX_SAFE_FALL_BLOCKS;
    private static final ModConfigSpec.BooleanValue MEK_ALLOW_AIO_SWORD_SPECIAL;
    private static final ModConfigSpec.IntValue MEK_AIO_SWORD_SPECIAL_COOLDOWN_TICKS;
    private static final ModConfigSpec.IntValue MEK_AIO_SWORD_MIN_BATTERY_PERCENT;
    private static final ModConfigSpec.BooleanValue MEK_SINGLE_PIECE_SOLAR_SUIT_CHARGING;
    private static final ModConfigSpec.DoubleValue MEK_MAX_SAFE_GAP_JUMP_BLOCKS;

    // [bodycam_pip]
    private static final ModConfigSpec.BooleanValue BODYCAM_ENABLED;
    private static final ModConfigSpec.IntValue BODYCAM_LOCAL_RANGE;
    private static final ModConfigSpec.IntValue BODYCAM_RELAY_RANGE_BONUS;
    private static final ModConfigSpec.BooleanValue BODYCAM_ALLOW_CROSS_DIMENSIONAL;
    private static final ModConfigSpec.IntValue BODYCAM_FE_PER_TICK;
    private static final ModConfigSpec.DoubleValue BODYCAM_CROSS_DIM_FE_MULTIPLIER;
    private static final ModConfigSpec.IntValue BODYCAM_SYNC_INTERVAL_TICKS;
    private static final ModConfigSpec.IntValue BODYCAM_MAX_PACKETS_PER_SECOND;
    private static final ModConfigSpec.IntValue BODYCAM_RELAY_INTERVAL_TICKS;
    private static final ModConfigSpec.IntValue BODYCAM_RELAY_MAX_BYTES;
    private static final ModConfigSpec.IntValue RELAY_MAX_FPS;
    private static final ModConfigSpec.IntValue RELAY_MAX_PACKET_BYTES;
    private static final ModConfigSpec.BooleanValue REQUIRE_BODYCAM_CONSENT;
    private static final ModConfigSpec.IntValue BODYCAM_REQUEST_TIMEOUT_SECONDS;
    private static final ModConfigSpec.BooleanValue ALLOW_FTB_TEAMS_AUTO_CONSENT;
    private static final ModConfigSpec.BooleanValue BLOCK_BODYCAM_REQUESTS_IN_PVP;
    private static final ModConfigSpec.IntValue TACTICAL_TABLE_MAX_GRID_STREAMS;
    private static final ModConfigSpec.IntValue TACTICAL_TABLE_FE_PER_STREAM;
    private static final ModConfigSpec.IntValue TACTICAL_TABLE_PILOT_EXTRA_FE;
    private static final ModConfigSpec.IntValue TACTICAL_TABLE_SNAPSHOT_FE_COST;
    private static final ModConfigSpec.IntValue SURVEILLANCE_MAX_SNAPSHOTS_PER_DRIVE;
    private static final ModConfigSpec.IntValue SURVEILLANCE_MOTION_SCAN_INTERVAL_TICKS;
    private static final ModConfigSpec.IntValue SURVEILLANCE_MOTION_DETECT_RADIUS;
    private static final ModConfigSpec.IntValue SURVEILLANCE_MOTION_ALERT_COOLDOWN_TICKS;
    private static final ModConfigSpec.IntValue DRONE_MAX_WAYPOINTS;
    private static final ModConfigSpec.IntValue DRONE_MAX_WAYPOINT_RANGE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        // [power]
        builder.comment("Power configuration for Terminal blocks and Handheld items").push("power");
        REQUIRE_POWER = builder
                .comment("Whether the Terminal Block and Handheld Terminal require energy to operate")
                .define("requirePower", true);
        TERMINAL_BASE_IDLE_DRAIN = builder
                .comment("Base idle energy drain of the Terminal Block in FE/t")
                .defineInRange("terminalBaseIdleDrain", 4, 0, 10000);
        TERMINAL_OPERATION_COST = builder
                .comment("Energy consumed per item/fluid insert, extract, craft, or workstation operation in FE")
                .defineInRange("terminalOperationCost", 15, 0, 100000);
        TERMINAL_MAX_ENERGY = builder
                .comment("Maximum internal FE storage capacity of the Terminal Block")
                .defineInRange("terminalMaxEnergy", 100000, 1000, 100000000);
        HANDHELD_MAX_ENERGY = builder
                .comment("Maximum internal FE storage capacity of the Handheld Terminal")
                .defineInRange("handheldMaxEnergy", 50000, 1000, 100000000);
        HANDHELD_ACTION_COST = builder
                .comment("Energy consumed per action performed with the Handheld Terminal in FE")
                .defineInRange("handheldActionCost", 20, 0, 100000);
        AE2_CONVERSION_RATIO = builder
                .comment("Energy conversion ratio: 1 AE = X FE when drawing power from AE2 networks")
                .defineInRange("ae2ConversionRatio", 2.0, 0.1, 100.0);
        WIRELESS_CHARGING_ENABLED = builder
                .comment("Whether linked wireless cards can wirelessly charge inventory and Curios items")
                .define("wirelessChargingEnabled", true);
        WIRELESS_CHARGE_RATE_FE_PER_TICK = builder
                .comment("Maximum wireless energy charging rate in FE/t per linked player")
                .defineInRange("wirelessChargeRateFePerTick", 250, 10, 50000);
        ENERGY_CELL_CAPACITY = builder
                .comment("Maximum FE storage capacity of the Energy Cell block")
                .defineInRange("energyCellCapacity", 1000000, 10000, 100000000);
        ENERGY_CELL_TRANSFER_RATE = builder
                .comment("Maximum FE/t input and output rate for the Energy Cell block")
                .defineInRange("energyCellTransferRate", 5000, 100, 1000000);
        MAGNET_CARD_RADIUS = builder
                .comment("Radius in blocks for the Handheld Terminal Magnet Card vacuum effect")
                .defineInRange("magnetCardRadius", 9.0, 1.0, 64.0);
        BLOCK_MAGNET_RADIUS = builder
                .comment("Radius in blocks for the Terminal Block Magnet Card vacuum effect")
                .defineInRange("blockMagnetRadius", 9.0, 1.0, 64.0);
        builder.pop();

        // [generators]
        builder.comment("Power generator outputs and capacities").push("generators");
        SOLID_GENERATOR_FE_PER_TICK = builder
                .comment("FE generated per tick by the Solid-Fuel Generator")
                .defineInRange("solidGeneratorFePerTick", 60, 1, 100000);
        SOLID_GENERATOR_MAX_ENERGY = builder
                .comment("Maximum internal FE storage capacity of the Solid-Fuel Generator")
                .defineInRange("solidGeneratorMaxEnergy", 100000, 1000, 100000000);
        FLUID_GENERATOR_LAVA_FE_PER_TICK = builder
                .comment("FE generated per tick by the Fluid Generator when burning Lava")
                .defineInRange("fluidGeneratorLavaFePerTick", 100, 1, 100000);
        FLUID_GENERATOR_XP_FE_PER_TICK = builder
                .comment("FE generated per tick by the Fluid Generator when burning Experience / XP fluid")
                .defineInRange("fluidGeneratorXpFePerTick", 250, 1, 100000);
        FLUID_GENERATOR_MILK_FE_PER_TICK = builder
                .comment("FE generated per tick by the Fluid Generator when burning Milk")
                .defineInRange("fluidGeneratorMilkFePerTick", 40, 1, 100000);
        GENERATOR_CHARGE_SLOT_RATE = builder
                .comment("Maximum FE/t transferred to items placed in generator charge slots")
                .defineInRange("generatorChargeSlotRate", 1000, 10, 1000000);
        GENERATOR_SPEED_MULTIPLIER = builder
                .comment("Output multiplier bonus per Speed Upgrade card in generators")
                .defineInRange("generatorSpeedMultiplier", 1.0, 0.1, 10.0);
        GENERATOR_EFFICIENCY_MULTIPLIER = builder
                .comment("Fuel burn duration multiplier bonus per Efficiency Upgrade card in generators")
                .defineInRange("generatorEfficiencyMultiplier", 0.5, 0.1, 10.0);
        builder.pop();

        // [logistics]
        builder.comment("Logistics pipes and power cable transfer rates").push("logistics");
        ITEM_PIPE_TRANSFER_RATE = builder
                .comment("Maximum items transferred per pipe operation")
                .defineInRange("itemPipeTransferRate", 64, 1, 512);
        FLUID_PIPE_TRANSFER_RATE = builder
                .comment("Maximum fluid transferred per pipe operation in mB")
                .defineInRange("fluidPipeTransferRate", 20000, 100, 10000000);
        POWER_CABLE_TRANSFER_RATE = builder
                .comment("Maximum power transferred per cable operation in FE/t")
                .defineInRange("powerCableTransferRate", 2000, 100, 10000000);
        CABLE_TICK_INTERVAL = builder
                .comment("Tick interval for logistics pipes and cables (lower = more frequent transfers)")
                .defineInRange("cableTickInterval", 5, 1, 100);
        MAX_CABLE_NETWORK_SIZE = builder
                .comment("Maximum number of connected pipe/cable blocks allowed in a single network")
                .defineInRange("maxCableNetworkSize", 128, 16, 2048);
        ITEM_PIPE_STACK_UPGRADE_BONUS = builder
                .comment("Additional items moved per operation per Stack Upgrade installed")
                .defineInRange("itemPipeStackUpgradeBonus", 16, 1, 64);
        FLUID_PIPE_STACK_UPGRADE_BONUS = builder
                .comment("Additional mB moved per operation per Stack Upgrade installed")
                .defineInRange("fluidPipeStackUpgradeBonus", 5000, 100, 100000);
        builder.pop();

        // [tanks_and_storage]
        builder.comment("Fluid tank multiblock bounds, storage capacities, and wireless range").push("tanks_and_storage");
        TANK_CAPACITY_PER_BLOCK = builder
                .comment("Capacity in mB provided by each Fluid Tank block in a multiblock")
                .defineInRange("tankCapacityPerBlock", 20000, 1000, 10000000);
        TANK_MAX_WIDTH = builder
                .comment("Maximum width and depth in blocks for the Fluid Tank multiblock")
                .defineInRange("tankMaxWidth", 3, 1, 16);
        TANK_MAX_HEIGHT = builder
                .comment("Maximum height in blocks for the Fluid Tank multiblock")
                .defineInRange("tankMaxHeight", 32, 1, 128);
        ALLOW_CROSS_DIMENSIONAL_HANDHELD = builder
                .comment("Allow Handheld Terminal and wireless charging across different dimensions")
                .define("allowCrossDimensionalHandheld", true);
        MAX_WIRELESS_RANGE = builder
                .comment("Maximum wireless distance in blocks (-1 for unlimited within same dimension)")
                .defineInRange("maxWirelessRange", -1, -1, 100000);
        builder.pop();

        // [pump]
        builder.comment("Fluid Pump configuration").push("pump");
        PUMP_TICK_INTERVAL = builder
                .comment("Tick interval for the Fluid Pump (20 ticks = 1 second)")
                .defineInRange("pumpTickInterval", 20, 1, 200);
        PUMP_SCAN_RADIUS = builder
                .comment("Scan radius in blocks for the Fluid Pump to detect and pump Water/Lava source blocks")
                .defineInRange("pumpScanRadius", 3, 1, 16);
        PUMP_FE_COST_PER_BLOCK = builder
                .comment("Optional FE energy cost consumed per pumped fluid source block (0 for free pumping)")
                .defineInRange("pumpFeCostPerBlock", 0, 0, 100000);
        builder.pop();

        // [husbandry]
        builder.comment("Modular Husbandry & Animal Ranching configuration").push("husbandry");
        RANCHING_ENERGY_PER_CYCLE = builder
                .comment("FE consumed per animal production cycle in the Modular Ranching system")
                .defineInRange("ranchingEnergyPerCycle", 200, 0, 1000000);
        RANCHING_CYCLE_TICKS = builder
                .comment("Duration in ticks for one complete animal ranching production cycle (20 ticks = 1 second; default 600 = 30s)")
                .defineInRange("ranchingCycleTicks", 600, 20, 72000);
        BEE_STAGE_TICKS = builder
                .comment("Duration in ticks for one bee hive honey level stage (0 to 5) (20 ticks = 1s; default 2400 = 2 minutes, 12000 total = 10 minutes)")
                .defineInRange("beeStageTicks", 2400, 20, 72000);
        builder.pop();

        // [mob_grinder]
        builder.comment("Modular Mob Grinding System configuration").push("mob_grinder");
        ESSENCE_BASE_DROP_CHANCE = builder
                .comment("Base drop chance (0.01 - 1.0) for 1x mob essence when a player kills a standard hostile mob (default: 0.50 = 50%)")
                .defineInRange("essenceBaseDropChance", 0.50, 0.01, 1.0);
        ESSENCE_LOOTING_BONUS_PER_LEVEL = builder
                .comment("Bonus drop chance per Looting enchantment level for standard hostile mobs (e.g. Looting I = 60%, Looting II = 70%, Looting III = 80%) (default: 0.10 = +10% per level)")
                .defineInRange("essenceLootingBonusPerLevel", 0.10, 0.0, 0.50);
        RARE_MOB_ESSENCE_MIN = builder
                .comment("Minimum essence dropped by rare/mini-boss hostile mobs (Warden, Elder Guardian, Evoker, Ravager, Shulker, Wither, Ender Dragon) (default: 2)")
                .defineInRange("rareMobEssenceMin", 2, 1, 64);
        RARE_MOB_ESSENCE_MAX = builder
                .comment("Maximum base essence dropped by rare/mini-boss hostile mobs before Looting bonus (default: 4)")
                .defineInRange("rareMobEssenceMax", 4, 1, 64);
        ESSENCE_CHAMBER_XP_COST = builder
                .comment("XP Level cost to synthesize a Mob Core in the Essence Chamber")
                .defineInRange("essenceChamberXpCost", 15, 0, 100);
        COMPRESSION_MACHINE_TICKS = builder
                .comment("Ticks required for the Compression Machine to encapsulate a Mob Core (20 ticks = 1s; default 60 = 3s)")
                .defineInRange("compressionMachineTicks", 60, 1, 72000);
        MOB_GRINDER_CYCLE_TICKS = builder
                .comment("Duration in ticks for one complete automated mob grind cycle in the Terminal (20 ticks = 1s; default 100 = 5s)")
                .defineInRange("mobGrinderCycleTicks", 100, 10, 72000);
        MOB_GRINDER_ENERGY_PER_CYCLE = builder
                .comment("FE consumed per automated mob grind cycle in the Terminal")
                .defineInRange("mobGrinderEnergyPerCycle", 250, 0, 1000000);
        MOB_CANISTER_STANDARD_DURABILITY = builder
                .comment("Maximum grind cycles for Standard Hostile Mob Canisters before depletion (default: 750)")
                .defineInRange("mobCanisterStandardDurability", 750, 1, 1000000);
        MOB_CANISTER_MID_TIER_DURABILITY = builder
                .comment("Maximum grind cycles for Mid-Tier / Nether / High-Value Mob Canisters before depletion (default: 350)")
                .defineInRange("mobCanisterMidTierDurability", 350, 1, 1000000);
        MOB_CANISTER_BOSS_DURABILITY = builder
                .comment("Maximum grind cycles for Rare / Boss Mob Canisters before depletion (default: 75)")
                .defineInRange("mobCanisterBossDurability", 75, 1, 1000000);
        MOB_CANISTER_RECHARGE_ESSENCE_COST = builder
                .comment("Number of matching Mob Essence required in the Compression Machine to restore 100% of a Mob Canister's durability (default: 16)")
                .defineInRange("mobCanisterRechargeEssenceCost", 16, 1, 64);
        MOB_GRINDER_ESSENCE_REFUND_CHANCE = builder
                .comment("Flat chance (0.0 - 1.0) per completed Terminal Mob Grinder cycle to refund 1x matching Mob Essence (applies uniformly to all mobs including rare/boss mobs; default: 0.05 = 5%)")
                .defineInRange("mobGrinderEssenceRefundChance", 0.05, 0.0, 1.0);
        MOB_GRIND_ALLOW_NEUTRAL_MOBS = builder
                .comment("Allow neutral/passive living mobs (MobCategory.CREATURE/AMBIENT/WATER_CREATURE) in DynamicMobCatalog in addition to MobCategory.MONSTER (default: false)")
                .define("mobGrindAllowNeutralMobs", false);
        MOB_GRIND_ENTITY_BLACKLIST = builder
                .comment("Entity IDs or modid:* wildcards excluded from dynamic Mob Essence drops, canisters, and JEI catalog (Villagers, Wandering Traders, Zombie Villagers, and non-living entities are always excluded)")
                .defineListAllowEmpty("mobGrindEntityBlacklist", java.util.List.of("aioterminalmod:*"), () -> "", o -> o instanceof String);
        builder.pop();

        // [nuclear_reactor]
        builder.comment("Multiblock Nuclear Reactor output, coolant, and size limits").push("nuclear_reactor");
        REACTOR_FE_OUTPUT_MULTIPLIER = builder
                .comment("Scales final FE/tick generated by formed Nuclear Reactors")
                .defineInRange("reactorFeOutputMultiplier", 1.0, 0.1, 25.0);
        REACTOR_HEAVY_WATER_CONSUMPTION_MULTIPLIER = builder
                .comment("Scales Heavy Water coolant consumption per tick (0.0 allows running without coolant drain)")
                .defineInRange("reactorHeavyWaterConsumptionMultiplier", 1.0, 0.0, 10.0);
        GRAPHITE_MODERATION_BONUS_PER_BLOCK = builder
                .comment("FE efficiency bonus per orthogonally adjacent Graphite Moderator block")
                .defineInRange("graphiteModerationBonusPerBlock", 0.20, 0.0, 2.0);
        MAX_REACTOR_OUTER_SIZE = builder
                .comment("Maximum allowed outer width/height/depth for Nuclear Reactor multiblocks")
                .defineInRange("maxReactorOuterSize", 18, 3, 31);
        RADIATION_HALF_LIFE_TICKS = builder
                .comment("Half-life in ticks for per-chunk radiation contamination recovery (default 18000 = 15 IRL minutes)")
                .defineInRange("radiationHalfLifeTicks", 18000, 600, 720000);
        builder.pop();

        // [constructor_robots]
        builder.comment("AIO Constructor Robots & Security/Repair Drones balancing and caps").push("constructor_robots");
        ROBOT_ACTIVE_DRAIN_MULTIPLIER = builder
                .comment("Scales the 20 FE/t active drain (1.0 = 15/30/60 min IRL per cell; 0.5 = double runtime)")
                .defineInRange("robotActiveDrainMultiplier", 1.0, 0.0, 10.0);
        ROBOT_CHARGE_PAD_SEARCH_RADIUS = builder
                .comment("Horizontal search radius when seeking the nearest powered Charge Station Plate at <=3% battery")
                .defineInRange("robotChargePadSearchRadius", 64, 16, 128);
        ROBOT_MAX_WORK_RANGE = builder
                .comment("Maximum working/restocking distance from the linked AIO Terminal Block or home anchor")
                .defineInRange("robotMaxWorkRange", 64, 16, 256);
        MAX_DEPLOYED_DRONES_PER_PLAYER = builder
                .comment("Maximum simultaneous AIO Constructor Robots owned by a single player across all dimensions (0 disables survival deployment)")
                .defineInRange("maxDeployedDronesPerPlayer", 2, 0, 256);
        MAX_DEPLOYED_SECURITY_REPAIR_DRONES_PER_PLAYER = builder
                .comment("Maximum simultaneous deployed AIO Security & Repair Drones owned by a single player across all dimensions (0 disables survival deployment)")
                .defineInRange("maxDeployedSecurityRepairDronesPerPlayer", 2, 0, 256);
        MEK_REPAIR_DRONE_ALLOW_STRICT_OVERWRITE = builder
                .comment("Allow players to enable Strict Overwrite on Repair Drones (default false: non-destructive restore-only mode)")
                .define("mekRepairDroneAllowStrictOverwrite", false);
        MEK_DRONE_SENSOR_RADIUS = builder
                .comment("Maximum threat sensor & patrol radius in blocks for AIO Security & Repair Drones")
                .defineInRange("mekDroneSensorRadius", 32, 24, 48);
        MEK_DRONE_SCAN_INTERVAL_TICKS = builder
                .comment("Server tick interval between throttled Security Drone perimeter threat scans")
                .defineInRange("mekDroneScanIntervalTicks", 10, 5, 40);
        builder.pop();

        // [space_elevator]
        builder.comment("AIO Orbital Space Elevator phase costs, launch power, and orbital mission tuning").push("space_elevator");
        PHASE_ITEM_COST_MULTIPLIER = builder
                .comment("Multiplies Phase 1-5 Project Assembly item delivery requirements")
                .defineInRange("phaseItemCostMultiplier", 1.0, 0.1, 20.0);
        PHASE_LAUNCH_FE_MULTIPLIER = builder
                .comment("Scales FE pulse and Heavy Water cooling required per phase launch")
                .defineInRange("phaseLaunchFeMultiplier", 1.0, 0.1, 20.0);
        ORBITAL_MISSION_DURATION_MULTIPLIER = builder
                .comment("Scales orbital retrieval and microgravity synthesis mission tick duration")
                .defineInRange("orbitalMissionDurationMultiplier", 1.0, 0.1, 10.0);
        ORBITAL_MISSION_YIELD_MULTIPLIER = builder
                .comment("Scales resource return quantities from Lunar/Asteroid/Synthesis missions")
                .defineInRange("orbitalMissionYieldMultiplier", 1.0, 0.25, 10.0);
        builder.pop();

        // [mek_followers]
        builder.comment("Mind-Chip AIO Mek Follower limits, FE consumption, and logistics settings").push("mek_followers");
        MAX_ACTIVE_MEK_FOLLOWERS_PER_PLAYER = builder
                .comment("Maximum number of active deployed AIO Mek Followers allowed per player across all dimensions (0 disables survival deployment)")
                .defineInRange("maxActiveMekFollowersPerPlayer", 5, 0, 256);
        MEK_FOLLOWER_BASE_ENERGY_BUFFER = builder
                .comment("Base internal Forge Energy (FE) buffer of a Mek Follower chassis")
                .defineInRange("mekFollowerBaseEnergyBuffer", 500_000, 50_000, 10_000_000);
        MEK_FOLLOWER_IDLE_FE_PER_TICK = builder
                .comment("Passive idle FE drain per tick for an active Mek Follower")
                .defineInRange("mekFollowerIdleFePerTick", 10, 0, 1_000);
        MEK_FOLLOWER_ACTION_FE_PER_TICK = builder
                .comment("Active task FE drain per tick (combat, mining, logistics, medic, sentry)")
                .defineInRange("mekFollowerActionFePerTick", 40, 0, 5_000);
        MEK_FOLLOWER_ALLOW_TERMINAL_RESTOCK = builder
                .comment("Allow Logistics Mind-Chip Mek Followers to restock the owner's inventory from a linked AIO Terminal")
                .define("mekFollowerAllowTerminalRestock", true);
        MEK_FOLLOWER_LOW_BATTERY_PERCENT = builder
                .comment("Battery percentage threshold at which a Mek Follower automatically seeks a Charge Station Plate")
                .defineInRange("mekFollowerLowBatteryPercent", 15, 5, 50);
        MEK_FOLLOWER_ALLOW_MK3_CHIPS = builder
                .comment("Allow upgrading Mind-Chips to MK-III at the AIO Workbench")
                .define("mekFollowerAllowMk3Chips", true);
        MEK_SQUAD_FORMATION_UPDATE_INTERVAL_TICKS = builder
                .comment("Tick interval between squad formation slot recalculations for Mek Followers")
                .defineInRange("mekSquadFormationUpdateIntervalTicks", 10, 5, 40);
        MEK_SQUAD_MAX_FORMATION_RADIUS = builder
                .comment("Maximum configurable squad formation spacing/radius in blocks")
                .defineInRange("mekSquadMaxFormationRadius", 10.0, 4.0, 16.0);
        MEK_ENABLE_TACTICAL_CALLOUTS = builder
                .comment("Enable event-driven tactical callouts from Mek Followers to owners")
                .define("mekEnableTacticalCallouts", true);
        MEK_CALLOUT_COOLDOWN_SECONDS = builder
                .comment("Per-follower category cooldown in seconds for routine tactical callouts")
                .defineInRange("mekCalloutCooldownSeconds", 8, 2, 60);
        MEK_SHARE_CALLOUTS_WITH_TEAM = builder
                .comment("Share Mek Follower tactical callouts with allied teammates")
                .define("mekShareCalloutsWithTeam", false);
        MEK_FOLLOWER_WIRELESS_CHARGE_RANGE = builder
                .comment("Range in blocks within which Solar/Nuclear AIO Mek Suit pieces wirelessly charge Mek Followers")
                .defineInRange("mekFollowerWirelessChargeRange", 16, 4, 64);
        MEK_FOLLOWER_WIRELESS_CHARGE_RATE = builder
                .comment("Maximum FE/t transferred wirelessly from an owner's AIO Mek Suit to each Mek Follower")
                .defineInRange("mekFollowerWirelessChargeRate", 500, 50, 5000);
        MEK_FOLLOWER_MAX_SAFE_FALL_BLOCKS = builder
                .comment("Maximum drop depth in blocks a Mek Follower will consider safe when leaping across ground gaps")
                .defineInRange("mekFollowerMaxSafeFallBlocks", 5, 3, 10);
        MEK_ALLOW_AIO_SWORD_SPECIAL = builder
                .comment("Allow Mek Followers equipped with an AIO Mek Sword to fire its Razor Slash special attack")
                .define("mekAllowAioSwordSpecial", true);
        MEK_AIO_SWORD_SPECIAL_COOLDOWN_TICKS = builder
                .comment("Server-enforced cooldown in ticks between AIO Sword special attacks by a Mek Follower")
                .defineInRange("mekAioSwordSpecialCooldownTicks", 120, 40, 600);
        MEK_AIO_SWORD_MIN_BATTERY_PERCENT = builder
                .comment("Minimum remaining battery percentage required after an AIO Sword special attack")
                .defineInRange("mekAioSwordMinBatteryPercent", 25, 15, 80);
        MEK_SINGLE_PIECE_SOLAR_SUIT_CHARGING = builder
                .comment("Allow a single Solar+ AIO Mek Suit piece (no full set required) to charge Mek Followers and their inventory")
                .define("mekSinglePieceSolarSuitCharging", true);
        MEK_MAX_SAFE_GAP_JUMP_BLOCKS = builder
                .comment("Maximum horizontal gap width in blocks a Mek Follower will leap across")
                .defineInRange("mekMaxSafeGapJumpBlocks", 3.5, 2.0, 5.0);
        builder.pop();

        // [bodycam_pip]
        builder.comment("AIO Mek Suit Helmet Tactical Bodycam range, FE upkeep, and multiplayer bandwidth rules").push("bodycam_pip");
        BODYCAM_ENABLED = builder
                .comment("Enable AIO Mek Suit Helmet Tactical Bodycam feeds")
                .define("bodycamEnabled", true);
        BODYCAM_LOCAL_RANGE = builder
                .comment("Base same-dimension streaming range in blocks for a standard Squad Link Card")
                .defineInRange("bodycamLocalRange", 128, 16, 2048);
        BODYCAM_RELAY_RANGE_BONUS = builder
                .comment("Additional range in blocks granted per nearby AIO Signal Relay / Terminal / Holographic Pylon relay")
                .defineInRange("bodycamRelayRangeBonus", 128, 32, 1024);
        BODYCAM_ALLOW_CROSS_DIMENSIONAL = builder
                .comment("Allow cross-dimensional bodycam streaming with a Dimensional Squad Link Card or Quantum Subspace relay")
                .define("bodycamAllowCrossDimensional", true);
        BODYCAM_FE_PER_TICK = builder
                .comment("Continuous FE drained per tick from the AIO Mek Suit buffer while streaming a bodycam feed")
                .defineInRange("bodycamFePerTick", 35, 0, 5000);
        BODYCAM_CROSS_DIM_FE_MULTIPLIER = builder
                .comment("FE upkeep multiplier applied during cross-dimensional bodycam streaming")
                .defineInRange("bodycamCrossDimFeMultiplier", 2.0, 1.0, 10.0);
        BODYCAM_SYNC_INTERVAL_TICKS = builder
                .comment("Minimum tick interval between server-to-client bodycam telemetry packets")
                .defineInRange("bodycamSyncIntervalTicks", 4, 2, 20);
        BODYCAM_MAX_PACKETS_PER_SECOND = builder
                .comment("Maximum bodycam control/telemetry packets allowed per player per second (PipBandwidthGovernor)")
                .defineInRange("bodycamMaxPacketsPerSecond", 8, 1, 20);
        BODYCAM_RELAY_INTERVAL_TICKS = builder
                .comment("Minimum tick interval between cross-dimension SIGNAL RELAY snapshot frames (40 ticks = 2.0s)")
                .defineInRange("bodycamRelayIntervalTicks", 40, 30, 100);
        BODYCAM_RELAY_MAX_BYTES = builder
                .comment("Maximum compressed byte size allowed for a cross-dimension SIGNAL RELAY frame packet")
                .defineInRange("bodycamRelayMaxBytes", 32768, 4096, 32768);
        RELAY_MAX_FPS = builder
                .comment("Maximum server-enforced Signal Relay live stream frame rate in FPS (1-20)")
                .defineInRange("relayMaxFps", 10, 1, 20);
        RELAY_MAX_PACKET_BYTES = builder
                .comment("Maximum compressed byte size allowed for a Signal Relay stream frame packet (default 32768 = 32 KB)")
                .defineInRange("relayMaxPacketBytes", 32768, 4096, 32768);
        REQUIRE_BODYCAM_CONSENT = builder
                .comment("Require explicit target player consent before another player can link or view their bodycam feed")
                .define("requireBodycamConsent", true);
        BODYCAM_REQUEST_TIMEOUT_SECONDS = builder
                .comment("Expiration timeout in seconds for pending bodycam link consent requests (10-120)")
                .defineInRange("bodycamRequestTimeoutSeconds", 30, 10, 120);
        ALLOW_FTB_TEAMS_AUTO_CONSENT = builder
                .comment("Allow FTB Teams teammates/allies to bypass explicit bodycam consent prompts (default false)")
                .define("allowFtbTeamsAutoConsent", false);
        BLOCK_BODYCAM_REQUESTS_IN_PVP = builder
                .comment("Block new bodycam link requests while the target player recently took PvP player damage")
                .define("blockBodycamRequestsInPvp", true);
        TACTICAL_TABLE_MAX_GRID_STREAMS = builder
                .comment("Maximum simultaneous live PiP streams allowed per AIO Tactical Table 2x2 grid (1-4)")
                .defineInRange("tacticalTableMaxGridStreams", 4, 1, 4);
        TACTICAL_TABLE_FE_PER_STREAM = builder
                .comment("Continuous FE drained per tick from an AIO Tactical Table for each active surveillance stream")
                .defineInRange("tacticalTableFePerStream", 40, 0, 5000);
        TACTICAL_TABLE_PILOT_EXTRA_FE = builder
                .comment("Additional FE drained per tick from an AIO Tactical Table while actively remote-piloting a Scout Drone")
                .defineInRange("tacticalTablePilotExtraFe", 60, 0, 5000);
        TACTICAL_TABLE_SNAPSHOT_FE_COST = builder
                .comment("One-time FE cost drained from an AIO Tactical Table when capturing a snapshot onto an AIO Storage Drive")
                .defineInRange("tacticalTableSnapshotFeCost", 2500, 0, 100000);
        SURVEILLANCE_MAX_SNAPSHOTS_PER_DRIVE = builder
                .comment("Maximum number of surveillance snapshots storable on a single AIO Storage Drive (further scaled by drive tier)")
                .defineInRange("surveillanceMaxSnapshotsPerDrive", 24, 4, 128);
        SURVEILLANCE_MOTION_SCAN_INTERVAL_TICKS = builder
                .comment("Server tick interval between motion-detection scans on armed Bodycam/Follower/Drone channels")
                .defineInRange("surveillanceMotionScanIntervalTicks", 15, 10, 40);
        SURVEILLANCE_MOTION_DETECT_RADIUS = builder
                .comment("Detection cone/radius in blocks for armed channel motion-detection alerts")
                .defineInRange("surveillanceMotionDetectRadius", 24, 8, 48);
        SURVEILLANCE_MOTION_ALERT_COOLDOWN_TICKS = builder
                .comment("Minimum cooldown in ticks between repeated motion-detection alerts on the same channel")
                .defineInRange("surveillanceMotionAlertCooldownTicks", 120, 40, 600);
        DRONE_MAX_WAYPOINTS = builder
                .comment("Maximum number of custom patrol waypoints assignable to a single Scout/Security Drone")
                .defineInRange("droneMaxWaypoints", 8, 2, 16);
        DRONE_MAX_WAYPOINT_RANGE = builder
                .comment("Maximum distance in blocks a custom drone waypoint may be placed from the AIO Tactical Table or relay network")
                .defineInRange("droneMaxWaypointRange", 128, 24, 512);
        builder.pop();

        SPEC = builder.build();
    }

    // Safe getters with pre-load fallbacks
    public static boolean isRequirePower() {
        try {
            if (SPEC.isLoaded()) return REQUIRE_POWER.get();
        } catch (Exception ignored) {}
        return true;
    }

    public static int getTerminalBaseIdleDrain() {
        try {
            if (SPEC.isLoaded()) return TERMINAL_BASE_IDLE_DRAIN.get();
        } catch (Exception ignored) {}
        return 4;
    }

    public static int getTerminalOperationCost() {
        try {
            if (SPEC.isLoaded()) return TERMINAL_OPERATION_COST.get();
        } catch (Exception ignored) {}
        return 15;
    }

    public static int getTerminalMaxEnergy() {
        try {
            if (SPEC.isLoaded()) return TERMINAL_MAX_ENERGY.get();
        } catch (Exception ignored) {}
        return 100000;
    }

    public static int getHandheldMaxEnergy() {
        try {
            if (SPEC.isLoaded()) return HANDHELD_MAX_ENERGY.get();
        } catch (Exception ignored) {}
        return 50000;
    }

    public static int getHandheldActionCost() {
        try {
            if (SPEC.isLoaded()) return HANDHELD_ACTION_COST.get();
        } catch (Exception ignored) {}
        return 20;
    }

    public static double getAe2ConversionRatio() {
        try {
            if (SPEC.isLoaded()) return AE2_CONVERSION_RATIO.get();
        } catch (Exception ignored) {}
        return 2.0;
    }

    public static boolean isWirelessChargingEnabled() {
        try {
            if (SPEC.isLoaded()) return WIRELESS_CHARGING_ENABLED.get();
        } catch (Exception ignored) {}
        return true;
    }

    public static int getWirelessChargeRateFePerTick() {
        try {
            if (SPEC.isLoaded()) return WIRELESS_CHARGE_RATE_FE_PER_TICK.get();
        } catch (Exception ignored) {}
        return 250;
    }

    public static int getSolidGeneratorFePerTick() {
        try {
            if (SPEC.isLoaded()) return SOLID_GENERATOR_FE_PER_TICK.get();
        } catch (Exception ignored) {}
        return 60;
    }

    public static int getSolidGeneratorMaxEnergy() {
        try {
            if (SPEC.isLoaded()) return SOLID_GENERATOR_MAX_ENERGY.get();
        } catch (Exception ignored) {}
        return 100000;
    }

    public static int getFluidGeneratorLavaFePerTick() {
        try {
            if (SPEC.isLoaded()) return FLUID_GENERATOR_LAVA_FE_PER_TICK.get();
        } catch (Exception ignored) {}
        return 100;
    }

    public static int getFluidGeneratorXpFePerTick() {
        try {
            if (SPEC.isLoaded()) return FLUID_GENERATOR_XP_FE_PER_TICK.get();
        } catch (Exception ignored) {}
        return 250;
    }

    public static int getFluidGeneratorMilkFePerTick() {
        try {
            if (SPEC.isLoaded()) return FLUID_GENERATOR_MILK_FE_PER_TICK.get();
        } catch (Exception ignored) {}
        return 40;
    }

    public static int getGeneratorChargeSlotRate() {
        try {
            if (SPEC.isLoaded()) return GENERATOR_CHARGE_SLOT_RATE.get();
        } catch (Exception ignored) {}
        return 1000;
    }

    public static int getItemPipeTransferRate() {
        try {
            if (SPEC.isLoaded()) return ITEM_PIPE_TRANSFER_RATE.get();
        } catch (Exception ignored) {}
        return 64;
    }

    public static int getFluidPipeTransferRate() {
        try {
            if (SPEC.isLoaded()) return FLUID_PIPE_TRANSFER_RATE.get();
        } catch (Exception ignored) {}
        return 20000;
    }

    public static int getPowerCableTransferRate() {
        try {
            if (SPEC.isLoaded()) return POWER_CABLE_TRANSFER_RATE.get();
        } catch (Exception ignored) {}
        return 2000;
    }

    public static int getCableTickInterval() {
        try {
            if (SPEC.isLoaded()) return CABLE_TICK_INTERVAL.get();
        } catch (Exception ignored) {}
        return 5;
    }

    public static int getMaxCableNetworkSize() {
        try {
            if (SPEC.isLoaded()) return MAX_CABLE_NETWORK_SIZE.get();
        } catch (Exception ignored) {}
        return 128;
    }

    public static int getTankCapacityPerBlock() {
        try {
            if (SPEC.isLoaded()) return TANK_CAPACITY_PER_BLOCK.get();
        } catch (Exception ignored) {}
        return 20000;
    }

    public static int getTankMaxWidth() {
        try {
            if (SPEC.isLoaded()) return TANK_MAX_WIDTH.get();
        } catch (Exception ignored) {}
        return 3;
    }

    public static int getTankMaxHeight() {
        try {
            if (SPEC.isLoaded()) return TANK_MAX_HEIGHT.get();
        } catch (Exception ignored) {}
        return 32;
    }

    public static boolean isAllowCrossDimensionalHandheld() {
        try {
            if (SPEC.isLoaded()) return ALLOW_CROSS_DIMENSIONAL_HANDHELD.get();
        } catch (Exception ignored) {}
        return true;
    }

    public static int getMaxWirelessRange() {
        try {
            if (SPEC.isLoaded()) return MAX_WIRELESS_RANGE.get();
        } catch (Exception ignored) {}
        return -1;
    }

    public static int getEnergyCellCapacity() {
        try {
            if (SPEC.isLoaded()) return ENERGY_CELL_CAPACITY.get();
        } catch (Exception ignored) {}
        return 1000000;
    }

    public static int getEnergyCellTransferRate() {
        try {
            if (SPEC.isLoaded()) return ENERGY_CELL_TRANSFER_RATE.get();
        } catch (Exception ignored) {}
        return 5000;
    }

    public static double getMagnetCardRadius() {
        try {
            if (SPEC.isLoaded()) return MAGNET_CARD_RADIUS.get();
        } catch (Exception ignored) {}
        return 9.0;
    }

    public static double getBlockMagnetRadius() {
        try {
            if (SPEC.isLoaded()) return BLOCK_MAGNET_RADIUS.get();
        } catch (Exception ignored) {}
        return 9.0;
    }

    public static double getGeneratorSpeedMultiplier() {
        try {
            if (SPEC.isLoaded()) return GENERATOR_SPEED_MULTIPLIER.get();
        } catch (Exception ignored) {}
        return 1.0;
    }

    public static double getGeneratorEfficiencyMultiplier() {
        try {
            if (SPEC.isLoaded()) return GENERATOR_EFFICIENCY_MULTIPLIER.get();
        } catch (Exception ignored) {}
        return 0.5;
    }

    public static int getItemPipeStackUpgradeBonus() {
        try {
            if (SPEC.isLoaded()) return ITEM_PIPE_STACK_UPGRADE_BONUS.get();
        } catch (Exception ignored) {}
        return 16;
    }

    public static int getFluidPipeStackUpgradeBonus() {
        try {
            if (SPEC.isLoaded()) return FLUID_PIPE_STACK_UPGRADE_BONUS.get();
        } catch (Exception ignored) {}
        return 5000;
    }

    public static int getPumpTickInterval() {
        try {
            if (SPEC.isLoaded()) return PUMP_TICK_INTERVAL.get();
        } catch (Exception ignored) {}
        return 20;
    }

    public static int getPumpScanRadius() {
        try {
            if (SPEC.isLoaded()) return PUMP_SCAN_RADIUS.get();
        } catch (Exception ignored) {}
        return 3;
    }

    public static int getPumpFeCostPerBlock() {
        try {
            if (SPEC.isLoaded()) return PUMP_FE_COST_PER_BLOCK.get();
        } catch (Exception ignored) {}
        return 0;
    }

    public static int getRanchingEnergyPerCycle() {
        try {
            if (SPEC.isLoaded()) return RANCHING_ENERGY_PER_CYCLE.get();
        } catch (Exception ignored) {}
        return 200;
    }

    public static int getRanchingCycleTicks() {
        try {
            if (SPEC.isLoaded()) return RANCHING_CYCLE_TICKS.get();
        } catch (Exception ignored) {}
        return 600;
    }

    public static int getBeeStageTicks() {
        try {
            if (SPEC.isLoaded()) return BEE_STAGE_TICKS.get();
        } catch (Exception ignored) {}
        return 2400;
    }

    public static double getEssenceBaseDropChance() {
        try {
            if (SPEC.isLoaded()) return ESSENCE_BASE_DROP_CHANCE.get();
        } catch (Exception ignored) {}
        return 0.50;
    }

    public static double getMobEssenceDropChance() {
        return getEssenceBaseDropChance();
    }

    public static double getEssenceLootingBonusPerLevel() {
        try {
            if (SPEC.isLoaded()) return ESSENCE_LOOTING_BONUS_PER_LEVEL.get();
        } catch (Exception ignored) {}
        return 0.10;
    }

    public static double getMobEssenceLootingBonus() {
        return getEssenceLootingBonusPerLevel();
    }

    public static int getRareMobEssenceMin() {
        try {
            if (SPEC.isLoaded()) return RARE_MOB_ESSENCE_MIN.get();
        } catch (Exception ignored) {}
        return 2;
    }

    public static int getRareMobEssenceMax() {
        try {
            if (SPEC.isLoaded()) return RARE_MOB_ESSENCE_MAX.get();
        } catch (Exception ignored) {}
        return 4;
    }

    public static int getEssenceChamberXpCost() {
        try {
            if (SPEC.isLoaded()) return ESSENCE_CHAMBER_XP_COST.get();
        } catch (Exception ignored) {}
        return 15;
    }

    public static int getCompressionMachineTicks() {
        try {
            if (SPEC.isLoaded()) return COMPRESSION_MACHINE_TICKS.get();
        } catch (Exception ignored) {}
        return 60;
    }

    public static int getMobGrinderCycleTicks() {
        try {
            if (SPEC.isLoaded()) return MOB_GRINDER_CYCLE_TICKS.get();
        } catch (Exception ignored) {}
        return 100;
    }

    public static int getMobGrinderEnergyPerCycle() {
        try {
            if (SPEC.isLoaded()) return MOB_GRINDER_ENERGY_PER_CYCLE.get();
        } catch (Exception ignored) {}
        return 250;
    }

    public static int getMobCanisterStandardDurability() {
        try {
            if (SPEC.isLoaded()) return MOB_CANISTER_STANDARD_DURABILITY.get();
        } catch (Exception ignored) {}
        return 750;
    }

    public static int getMobCanisterMidTierDurability() {
        try {
            if (SPEC.isLoaded()) return MOB_CANISTER_MID_TIER_DURABILITY.get();
        } catch (Exception ignored) {}
        return 350;
    }

    public static int getMobCanisterBossDurability() {
        try {
            if (SPEC.isLoaded()) return MOB_CANISTER_BOSS_DURABILITY.get();
        } catch (Exception ignored) {}
        return 75;
    }

    public static int getMobCanisterRechargeEssenceCost() {
        try {
            if (SPEC.isLoaded()) return MOB_CANISTER_RECHARGE_ESSENCE_COST.get();
        } catch (Exception ignored) {}
        return 16;
    }

    public static double getMobGrinderEssenceRefundChance() {
        try {
            if (SPEC.isLoaded()) return MOB_GRINDER_ESSENCE_REFUND_CHANCE.get();
        } catch (Exception ignored) {}
        return 0.05;
    }

    public static boolean isMobGrindAllowNeutralMobs() {
        try {
            if (SPEC.isLoaded()) return MOB_GRIND_ALLOW_NEUTRAL_MOBS.get();
        } catch (Exception ignored) {}
        return false;
    }

    public static java.util.List<String> getMobGrindEntityBlacklist() {
        try {
            if (SPEC.isLoaded()) {
                return MOB_GRIND_ENTITY_BLACKLIST.get().stream().map(String::valueOf).toList();
            }
        } catch (Exception ignored) {}
        return java.util.List.of("aioterminalmod:*");
    }

    public static double getReactorFeOutputMultiplier() {
        try {
            if (SPEC.isLoaded()) return REACTOR_FE_OUTPUT_MULTIPLIER.get();
        } catch (Exception ignored) {}
        return 1.0;
    }

    public static double getReactorHeavyWaterConsumptionMultiplier() {
        try {
            if (SPEC.isLoaded()) return REACTOR_HEAVY_WATER_CONSUMPTION_MULTIPLIER.get();
        } catch (Exception ignored) {}
        return 1.0;
    }

    public static double getGraphiteModerationBonusPerBlock() {
        try {
            if (SPEC.isLoaded()) return GRAPHITE_MODERATION_BONUS_PER_BLOCK.get();
        } catch (Exception ignored) {}
        return 0.20;
    }

    public static int getMaxReactorOuterSize() {
        try {
            if (SPEC.isLoaded()) return MAX_REACTOR_OUTER_SIZE.get();
        } catch (Exception ignored) {}
        return 18;
    }

    public static int getRadiationHalfLifeTicks() {
        try {
            if (SPEC.isLoaded()) return RADIATION_HALF_LIFE_TICKS.get();
        } catch (Exception ignored) {}
        return 18000;
    }

    public static double getRobotActiveDrainMultiplier() {
        try {
            if (SPEC.isLoaded()) return ROBOT_ACTIVE_DRAIN_MULTIPLIER.get();
        } catch (Exception ignored) {}
        return 1.0;
    }

    public static int getRobotChargePadSearchRadius() {
        try {
            if (SPEC.isLoaded()) return ROBOT_CHARGE_PAD_SEARCH_RADIUS.get();
        } catch (Exception ignored) {}
        return 64;
    }

    public static int getRobotMaxWorkRange() {
        try {
            if (SPEC.isLoaded()) return ROBOT_MAX_WORK_RANGE.get();
        } catch (Exception ignored) {}
        return 64;
    }

    public static int getMaxDeployedDronesPerPlayer() {
        try {
            if (SPEC.isLoaded()) return MAX_DEPLOYED_DRONES_PER_PLAYER.get();
        } catch (Exception ignored) {}
        return 2;
    }

    public static int getMaxDeployedSecurityRepairDronesPerPlayer() {
        try {
            if (SPEC.isLoaded()) return MAX_DEPLOYED_SECURITY_REPAIR_DRONES_PER_PLAYER.get();
        } catch (Exception ignored) {}
        return 2;
    }

    public static boolean isMekRepairDroneAllowStrictOverwrite() {
        try {
            if (SPEC.isLoaded()) return MEK_REPAIR_DRONE_ALLOW_STRICT_OVERWRITE.get();
        } catch (Exception ignored) {}
        return false;
    }

    public static double getPhaseItemCostMultiplier() {
        try {
            if (SPEC.isLoaded()) return PHASE_ITEM_COST_MULTIPLIER.get();
        } catch (Exception ignored) {}
        return 1.0;
    }

    public static double getPhaseLaunchFeMultiplier() {
        try {
            if (SPEC.isLoaded()) return PHASE_LAUNCH_FE_MULTIPLIER.get();
        } catch (Exception ignored) {}
        return 1.0;
    }

    public static double getOrbitalMissionDurationMultiplier() {
        try {
            if (SPEC.isLoaded()) return ORBITAL_MISSION_DURATION_MULTIPLIER.get();
        } catch (Exception ignored) {}
        return 1.0;
    }

    public static double getOrbitalMissionYieldMultiplier() {
        try {
            if (SPEC.isLoaded()) return ORBITAL_MISSION_YIELD_MULTIPLIER.get();
        } catch (Exception ignored) {}
        return 1.0;
    }

    public static int getMaxActiveMekFollowersPerPlayer() {
        try {
            if (SPEC.isLoaded()) return MAX_ACTIVE_MEK_FOLLOWERS_PER_PLAYER.get();
        } catch (Exception ignored) {}
        return 5;
    }

    public static int getMekFollowerBaseEnergyBuffer() {
        try {
            if (SPEC.isLoaded()) return MEK_FOLLOWER_BASE_ENERGY_BUFFER.get();
        } catch (Exception ignored) {}
        return 500_000;
    }

    public static int getMekFollowerIdleFePerTick() {
        try {
            if (SPEC.isLoaded()) return MEK_FOLLOWER_IDLE_FE_PER_TICK.get();
        } catch (Exception ignored) {}
        return 10;
    }

    public static int getMekFollowerActionFePerTick() {
        try {
            if (SPEC.isLoaded()) return MEK_FOLLOWER_ACTION_FE_PER_TICK.get();
        } catch (Exception ignored) {}
        return 40;
    }

    public static boolean isMekFollowerAllowTerminalRestock() {
        try {
            if (SPEC.isLoaded()) return MEK_FOLLOWER_ALLOW_TERMINAL_RESTOCK.get();
        } catch (Exception ignored) {}
        return true;
    }

    public static int getMekFollowerLowBatteryPercent() {
        try {
            if (SPEC.isLoaded()) return MEK_FOLLOWER_LOW_BATTERY_PERCENT.get();
        } catch (Exception ignored) {}
        return 15;
    }

    public static boolean isMekFollowerAllowMk3Chips() {
        try {
            if (SPEC.isLoaded()) return MEK_FOLLOWER_ALLOW_MK3_CHIPS.get();
        } catch (Exception ignored) {}
        return true;
    }

    public static int getMekSquadFormationUpdateIntervalTicks() {
        try {
            if (SPEC.isLoaded()) return MEK_SQUAD_FORMATION_UPDATE_INTERVAL_TICKS.get();
        } catch (Exception ignored) {}
        return 10;
    }

    public static double getMekSquadMaxFormationRadius() {
        try {
            if (SPEC.isLoaded()) return MEK_SQUAD_MAX_FORMATION_RADIUS.get();
        } catch (Exception ignored) {}
        return 10.0;
    }

    public static boolean isMekEnableTacticalCallouts() {
        try {
            if (SPEC.isLoaded()) return MEK_ENABLE_TACTICAL_CALLOUTS.get();
        } catch (Exception ignored) {}
        return true;
    }

    public static int getMekCalloutCooldownSeconds() {
        try {
            if (SPEC.isLoaded()) return MEK_CALLOUT_COOLDOWN_SECONDS.get();
        } catch (Exception ignored) {}
        return 8;
    }

    public static boolean isMekShareCalloutsWithTeam() {
        try {
            if (SPEC.isLoaded()) return MEK_SHARE_CALLOUTS_WITH_TEAM.get();
        } catch (Exception ignored) {}
        return false;
    }

    public static int getMekFollowerWirelessChargeRange() {
        try {
            if (SPEC.isLoaded()) return MEK_FOLLOWER_WIRELESS_CHARGE_RANGE.get();
        } catch (Exception ignored) {}
        return 16;
    }

    public static int getMekFollowerWirelessChargeRate() {
        try {
            if (SPEC.isLoaded()) return MEK_FOLLOWER_WIRELESS_CHARGE_RATE.get();
        } catch (Exception ignored) {}
        return 500;
    }

    public static int getMekFollowerMaxSafeFallBlocks() {
        try {
            if (SPEC.isLoaded()) return MEK_FOLLOWER_MAX_SAFE_FALL_BLOCKS.get();
        } catch (Exception ignored) {}
        return 5;
    }

    public static boolean isMekAllowAioSwordSpecial() {
        try {
            if (SPEC.isLoaded()) return MEK_ALLOW_AIO_SWORD_SPECIAL.get();
        } catch (Exception ignored) {}
        return true;
    }

    public static int getMekAioSwordSpecialCooldownTicks() {
        try {
            if (SPEC.isLoaded()) return MEK_AIO_SWORD_SPECIAL_COOLDOWN_TICKS.get();
        } catch (Exception ignored) {}
        return 120;
    }

    public static int getMekAioSwordMinBatteryPercent() {
        try {
            if (SPEC.isLoaded()) return MEK_AIO_SWORD_MIN_BATTERY_PERCENT.get();
        } catch (Exception ignored) {}
        return 25;
    }

    public static boolean isMekSinglePieceSolarSuitCharging() {
        try {
            if (SPEC.isLoaded()) return MEK_SINGLE_PIECE_SOLAR_SUIT_CHARGING.get();
        } catch (Exception ignored) {}
        return true;
    }

    public static double getMekMaxSafeGapJumpBlocks() {
        try {
            if (SPEC.isLoaded()) return MEK_MAX_SAFE_GAP_JUMP_BLOCKS.get();
        } catch (Exception ignored) {}
        return 3.5;
    }

    public static int getMekDroneSensorRadius() {
        try {
            if (SPEC.isLoaded()) return MEK_DRONE_SENSOR_RADIUS.get();
        } catch (Exception ignored) {}
        return 32;
    }

    public static int getMekDroneScanIntervalTicks() {
        try {
            if (SPEC.isLoaded()) return MEK_DRONE_SCAN_INTERVAL_TICKS.get();
        } catch (Exception ignored) {}
        return 10;
    }

    public static boolean isBodycamEnabled() {
        try {
            if (SPEC.isLoaded()) return BODYCAM_ENABLED.get();
        } catch (Exception ignored) {}
        return true;
    }

    public static int getBodycamLocalRange() {
        try {
            if (SPEC.isLoaded()) return BODYCAM_LOCAL_RANGE.get();
        } catch (Exception ignored) {}
        return 128;
    }

    public static int getBodycamRelayRangeBonus() {
        try {
            if (SPEC.isLoaded()) return BODYCAM_RELAY_RANGE_BONUS.get();
        } catch (Exception ignored) {}
        return 128;
    }

    public static boolean isBodycamAllowCrossDimensional() {
        try {
            if (SPEC.isLoaded()) return BODYCAM_ALLOW_CROSS_DIMENSIONAL.get();
        } catch (Exception ignored) {}
        return true;
    }

    public static int getBodycamFePerTick() {
        try {
            if (SPEC.isLoaded()) return BODYCAM_FE_PER_TICK.get();
        } catch (Exception ignored) {}
        return 35;
    }

    public static double getBodycamCrossDimFeMultiplier() {
        try {
            if (SPEC.isLoaded()) return BODYCAM_CROSS_DIM_FE_MULTIPLIER.get();
        } catch (Exception ignored) {}
        return 2.0;
    }

    public static int getBodycamSyncIntervalTicks() {
        try {
            if (SPEC.isLoaded()) return BODYCAM_SYNC_INTERVAL_TICKS.get();
        } catch (Exception ignored) {}
        return 4;
    }

    public static int getBodycamMaxPacketsPerSecond() {
        try {
            if (SPEC.isLoaded()) return BODYCAM_MAX_PACKETS_PER_SECOND.get();
        } catch (Exception ignored) {}
        return 8;
    }

    public static int getBodycamRelayIntervalTicks() {
        try {
            if (SPEC.isLoaded()) return BODYCAM_RELAY_INTERVAL_TICKS.get();
        } catch (Exception ignored) {}
        return 40;
    }

    public static int getBodycamRelayMaxBytes() {
        try {
            if (SPEC.isLoaded()) return BODYCAM_RELAY_MAX_BYTES.get();
        } catch (Exception ignored) {}
        return 32768;
    }

    public static int getRelayMaxFps() {
        try {
            if (SPEC.isLoaded()) return Math.max(1, Math.min(20, RELAY_MAX_FPS.get()));
        } catch (Exception ignored) {}
        return 10;
    }

    public static int getRelayMaxPacketBytes() {
        try {
            if (SPEC.isLoaded()) return Math.max(4096, Math.min(32768, RELAY_MAX_PACKET_BYTES.get()));
        } catch (Exception ignored) {}
        return 32768;
    }

    public static boolean isRequireBodycamConsent() {
        try {
            if (SPEC.isLoaded()) return REQUIRE_BODYCAM_CONSENT.get();
        } catch (Exception ignored) {}
        return true;
    }

    public static int getBodycamRequestTimeoutSeconds() {
        try {
            if (SPEC.isLoaded()) return Math.max(10, Math.min(120, BODYCAM_REQUEST_TIMEOUT_SECONDS.get()));
        } catch (Exception ignored) {}
        return 30;
    }

    public static boolean isAllowFtbTeamsAutoConsent() {
        try {
            if (SPEC.isLoaded()) return ALLOW_FTB_TEAMS_AUTO_CONSENT.get();
        } catch (Exception ignored) {}
        return false;
    }

    public static boolean isBlockBodycamRequestsInPvp() {
        try {
            if (SPEC.isLoaded()) return BLOCK_BODYCAM_REQUESTS_IN_PVP.get();
        } catch (Exception ignored) {}
        return true;
    }

    public static int getTacticalTableMaxGridStreams() {
        try {
            if (SPEC.isLoaded()) return TACTICAL_TABLE_MAX_GRID_STREAMS.get();
        } catch (Exception ignored) {}
        return 4;
    }

    public static int getTacticalTableFePerStream() {
        try {
            if (SPEC.isLoaded()) return TACTICAL_TABLE_FE_PER_STREAM.get();
        } catch (Exception ignored) {}
        return 40;
    }

    public static int getTacticalTablePilotExtraFe() {
        try {
            if (SPEC.isLoaded()) return TACTICAL_TABLE_PILOT_EXTRA_FE.get();
        } catch (Exception ignored) {}
        return 60;
    }

    public static int getTacticalTableSnapshotFeCost() {
        try {
            if (SPEC.isLoaded()) return TACTICAL_TABLE_SNAPSHOT_FE_COST.get();
        } catch (Exception ignored) {}
        return 2500;
    }

    public static int getSurveillanceMaxSnapshotsPerDrive() {
        try {
            if (SPEC.isLoaded()) return SURVEILLANCE_MAX_SNAPSHOTS_PER_DRIVE.get();
        } catch (Exception ignored) {}
        return 24;
    }

    public static int getSurveillanceMotionScanIntervalTicks() {
        try {
            if (SPEC.isLoaded()) return SURVEILLANCE_MOTION_SCAN_INTERVAL_TICKS.get();
        } catch (Exception ignored) {}
        return 15;
    }

    public static int getSurveillanceMotionDetectRadius() {
        try {
            if (SPEC.isLoaded()) return SURVEILLANCE_MOTION_DETECT_RADIUS.get();
        } catch (Exception ignored) {}
        return 24;
    }

    public static int getSurveillanceMotionAlertCooldownTicks() {
        try {
            if (SPEC.isLoaded()) return SURVEILLANCE_MOTION_ALERT_COOLDOWN_TICKS.get();
        } catch (Exception ignored) {}
        return 120;
    }

    public static int getDroneMaxWaypoints() {
        try {
            if (SPEC.isLoaded()) return DRONE_MAX_WAYPOINTS.get();
        } catch (Exception ignored) {}
        return 8;
    }

    public static int getDroneMaxWaypointRange() {
        try {
            if (SPEC.isLoaded()) return DRONE_MAX_WAYPOINT_RANGE.get();
        } catch (Exception ignored) {}
        return 128;
    }
}
