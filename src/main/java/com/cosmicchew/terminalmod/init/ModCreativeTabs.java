package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.block.MachineType;
import com.cosmicchew.terminalmod.item.AioMekArmorItem;
import com.cosmicchew.terminalmod.item.AioMekSwordItem;
import com.cosmicchew.terminalmod.item.DrillTier;
import com.cosmicchew.terminalmod.item.MiningDrillItem;
import com.cosmicchew.terminalmod.item.SuitChargeModule;
import com.cosmicchew.terminalmod.material.AlloyType;
import com.cosmicchew.terminalmod.material.FluidType;
import com.cosmicchew.terminalmod.material.GemType;
import com.cosmicchew.terminalmod.material.HammerTier;
import com.cosmicchew.terminalmod.material.MetalType;
import com.cosmicchew.terminalmod.material.MineralOreType;
import com.cosmicchew.terminalmod.material.VanillaPlateType;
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
                        ItemStack creativeHandheld = com.cosmicchew.terminalmod.item.CreativeTerminalItem.createMaxedCreativeHandheldStack(parameters.holders());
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
                        output.accept(com.cosmicchew.terminalmod.item.ItemDiskDriveItem.createStockedCreativeDriveStack(parameters.holders()));

                        // Fluid Storage Drives
                        output.accept(ModItems.COPPER_FLUID_DRIVE.get());
                        output.accept(ModItems.IRON_FLUID_DRIVE.get());
                        output.accept(ModItems.GOLD_FLUID_DRIVE.get());
                        output.accept(ModItems.EMERALD_FLUID_DRIVE.get());
                        output.accept(ModItems.DIAMOND_FLUID_DRIVE.get());
                        output.accept(ModItems.NETHERITE_FLUID_DRIVE.get());
                        output.accept(com.cosmicchew.terminalmod.item.FluidDiskDriveItem.createStockedCreativeFluidDriveStack());

                        // Power Bank Drives
                        output.accept(ModItems.COPPER_POWER_DRIVE.get());
                        output.accept(ModItems.IRON_POWER_DRIVE.get());
                        output.accept(ModItems.GOLD_POWER_DRIVE.get());
                        output.accept(ModItems.EMERALD_POWER_DRIVE.get());
                        output.accept(ModItems.DIAMOND_POWER_DRIVE.get());
                        output.accept(ModItems.NETHERITE_POWER_DRIVE.get());
                        output.accept(ModItems.CREATIVE_POWER_DRIVE.get());

                        output.accept(ModItems.DISK_WORKBENCH.get());
                        output.accept(ModItems.DRIVE_BAY.get());
                        output.accept(ModItems.ROBOTIC_CONSTRUCTOR_WORKSTATION_ITEM.get());
                        output.accept(ModItems.SEISMIC_THUMPER_ITEM.get());
                        output.accept(ModItems.DIRECTIONAL_CORE_DRILL_ITEM.get());
                        output.accept(ModItems.MASS_DRIVER_LAUNCHER_ITEM.get());
                        output.accept(ModItems.MASS_DRIVER_CATCHER_ITEM.get());
                        output.accept(ModItems.TITANIUM_CARGO_POD.get());
                        output.accept(ModItems.IONOSPHERIC_LIGHTNING_SPIRE_ITEM.get());
                        output.accept(ModItems.HOLOGRAPHIC_PROJECTOR_PYLON_ITEM.get());
                        ItemStack chargedDrone = new ItemStack(ModItems.AIO_SECURITY_DRONE.get());
                        com.cosmicchew.terminalmod.item.AioSecurityDroneItem.setDroneData(
                                chargedDrone, com.cosmicchew.terminalmod.item.SecurityDroneData.createWithDefaultCell());
                        output.accept(chargedDrone);
                        output.accept(ModItems.MEK_FOLLOWER_CHASSIS.get());
                        output.accept(ModItems.MIND_CHIP_COMBAT.get());
                        output.accept(ModItems.MIND_CHIP_MINER.get());
                        output.accept(ModItems.MIND_CHIP_LOGISTICS.get());
                        output.accept(ModItems.MIND_CHIP_MEDIC.get());
                        output.accept(ModItems.MIND_CHIP_SENTRY.get());
                        output.accept(ModItems.SCANNER_GUN.get());
                        output.accept(ModItems.SECURITY_REPAIR_DRONE_TABLET.get());
                        output.accept(ModItems.AIO_ORBITAL_SPACE_ELEVATOR_CONTROLLER_ITEM.get());
                        output.accept(ModItems.AIO_REINFORCED_TITANIUM_TRUSS_ITEM.get());
                        output.accept(ModItems.AIO_CARBON_TETHER_CABLE_BLOCK_ITEM.get());
                        output.accept(ModItems.AIO_SUPERCONDUCTING_TETHER_CORE_ITEM.get());
                        output.accept(ModItems.AIO_ELEVATOR_INPUT_PORT_ITEM.get());
                        output.accept(ModItems.AIO_ELEVATOR_OUTPUT_PORT_ITEM.get());
                        output.accept(ModItems.AIO_HELIUM_3_CANISTER.get());
                        output.accept(ModItems.AIO_LUNAR_ILMENITE_REGOLITH.get());
                        output.accept(ModItems.AIO_DEUTERIUM_CRYO_ICE.get());
                        output.accept(ModItems.AIO_IRIDIUM_INGOT.get());
                        output.accept(ModItems.AIO_IRIDIUM_PLATE.get());
                        output.accept(ModItems.AIO_OSMIUM_INGOT.get());
                        output.accept(ModItems.AIO_OSMIUM_PLATE.get());
                        output.accept(ModItems.AIO_PLATINUM_INGOT.get());
                        output.accept(ModItems.AIO_PLATINUM_DUST.get());
                        output.accept(ModItems.AIO_PALLADIUM_INGOT.get());
                        output.accept(ModItems.AIO_PALLADIUM_DUST.get());
                        output.accept(ModItems.AIO_METEORIC_NICKEL_IRON_INGOT.get());
                        output.accept(ModItems.AIO_ZBLAN_OPTICAL_FIBER.get());
                        output.accept(ModItems.AIO_ZERO_G_SUPERALLOY_INGOT.get());
                        output.accept(ModItems.AIO_MONOCRYSTALLINE_SILICON_BOULE.get());
                        output.accept(ModItems.AIO_AEROGEL_FOAM_INSULATION.get());
                        output.accept(ModItems.AIO_HEAVY_WATER_COOLING_MANIFOLD_ITEM.get());
                        output.accept(ModItems.AIO_SMART_TITANIUM_PLATING.get());
                        output.accept(ModItems.AIO_INDUSTRIAL_CARBON_CABLE.get());
                        output.accept(ModItems.AIO_MODULAR_CARBON_FRAME.get());
                        output.accept(ModItems.AIO_PRECISION_SERVO_ASSEMBLY.get());
                        output.accept(ModItems.AIO_CRYO_STABILIZED_ENGINE.get());
                        output.accept(ModItems.AIO_POSITRONIC_CONTROL_UNIT.get());
                        output.accept(ModItems.AIO_ASSEMBLY_DIRECTOR_CORE.get());
                        output.accept(ModItems.AIO_SUPERCONDUCTING_FIELD_GENERATOR.get());
                        output.accept(ModItems.AIO_THERMAL_PROPULSION_THRUSTER.get());
                        output.accept(ModItems.AIO_DENSE_NEUTRONIUM_MATRIX.get());
                        output.accept(ModItems.AIO_QUANTUM_AI_SERVER_RACK.get());
                        output.accept(ModItems.AIO_ALCUBIERRE_WARP_CORE.get());
                        output.accept(ModItems.AIO_MK2_OVERCLOCK_MODULE.get());
                        output.accept(ModItems.AIO_ORBITAL_DROP_BEACON.get());
                        output.accept(ModItems.AIO_ORBITAL_SOLAR_RECEIVER_ITEM.get());
                        output.accept(com.cosmicchew.terminalmod.item.RobotPowerCellItem.createChargedCell(ModItems.AIO_QUANTUM_CRYO_CELL.get()));
                        output.accept(ModItems.AIO_ORBITAL_MATTER_FABRICATOR_ITEM.get());
                        output.accept(ModItems.AIO_CONSTRUCTOR_ROBOT.get());
                        output.accept(ModItems.AIO_BLUEPRINT_SCANNER.get());
                        output.accept(ModItems.AIO_BLUEPRINT.get());
                        output.accept(ModItems.BLANK_BLUEPRINT.get());
                        output.accept(ModItems.NUCLEAR_REACTOR_BLUEPRINT.get());
                        output.accept(ModItems.STEAM_TURBINE_BLUEPRINT.get());
                        output.accept(ModItems.BATTERY_BANK_BLUEPRINT.get());
                        output.accept(ModItems.AIO_BLUEPRINT_TABLE_ITEM.get());
                        output.accept(ModItems.TITANIUM_DRONE_CHASSIS.get());
                        output.accept(ModItems.BRUSHLESS_THRUSTER_ROTOR.get());
                        output.accept(ModItems.OPTICAL_LIDAR_SENSOR.get());
                        output.accept(ModItems.POSITRONIC_LOGIC_CORE.get());
                        output.accept(ModItems.PRECISION_SERVO_ACTUATOR.get());
                        output.accept(ModItems.MICRO_HYDRAULIC_GRIPPER.get());
                        output.accept(ModItems.HIGH_DENSITY_FE_CELL.get());
                        output.accept(ModItems.HIGH_DENSITY_LI_ION_CELL.get());
                        output.accept(com.cosmicchew.terminalmod.item.RobotPowerCellItem.createChargedCell(ModItems.HIGH_DENSITY_LI_ION_CELL.get()));
                        output.accept(ModItems.SOLID_STATE_GRAPHENE_CELL.get());
                        output.accept(com.cosmicchew.terminalmod.item.RobotPowerCellItem.createChargedCell(ModItems.SOLID_STATE_GRAPHENE_CELL.get()));
                        output.accept(ModItems.SUPERCAPACITOR_CRYO_CELL.get());
                        output.accept(com.cosmicchew.terminalmod.item.RobotPowerCellItem.createChargedCell(ModItems.SUPERCAPACITOR_CRYO_CELL.get()));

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
                        output.accept(ModItems.INDUSTRIAL_HEMP_FARM_CHIP.get());
                        output.accept(ModItems.MULBERRY_FARM_CHIP.get());

                        // Modular Mob Grinding System
                        output.accept(ModItems.MOB_GRIND_MODULE.get());
                        output.accept(ModItems.EMPTY_CANISTER.get());
                        output.accept(ModItems.ESSENCE_CHAMBER_BLOCK_ITEM.get());
                        output.accept(ModItems.COMPRESSION_MACHINE_BLOCK_ITEM.get());

                        // Basic Crusher, Induction Crusher & Vanilla Dusts/Plates
                        output.accept(ModItems.BASIC_CRUSHER_BLOCK_ITEM.get());
                        output.accept(ModItems.INDUCTION_CRUSHER_BLOCK_ITEM.get());

                        // Tiered Processing Machines (Basic -> Ultimate)
                        for (MachineType machineType : MachineType.values()) {
                            for (MachineTier tier : MachineTier.values()) {
                                output.accept(ModItems.TIERED_MACHINE_ITEMS.get(machineType).get(tier).get());
                            }
                        }

                        output.accept(ModItems.IRON_DUST.get());
                        output.accept(ModItems.COPPER_DUST.get());
                        output.accept(ModItems.GOLD_DUST.get());
                        for (VanillaPlateType vanillaPlate : VanillaPlateType.values()) {
                            output.accept(ModItems.VANILLA_PLATES.get(vanillaPlate).get());
                        }

                        // Tiered Industrial Hammers
                        for (HammerTier hammer : HammerTier.values()) {
                            output.accept(ModItems.HAMMERS.get(hammer).get());
                        }

                        // Tiered Powered Mining Drills (Uncharged & Pre-Charged in Creative)
                        for (DrillTier drillTier : DrillTier.values()) {
                            MiningDrillItem drillItem = ModItems.MINING_DRILLS.get(drillTier).get();
                            output.accept(drillItem);
                            output.accept(MiningDrillItem.createChargedStack(drillItem));
                        }

                        // Phase 4: AIO Mek Suit Sub-Components, Modules & 4-Piece Suit
                        output.accept(ModItems.MICRO_SERVO.get());
                        output.accept(ModItems.HYDRAULIC_ACTUATOR.get());
                        output.accept(ModItems.BALLISTIC_LINER.get());
                        output.accept(ModItems.EXOSKELETON_FRAME.get());
                        output.accept(ModItems.MEK_POWER_CORE.get());
                        output.accept(ModItems.MEK_SOLAR_MODULE.get());
                        output.accept(ModItems.MEK_NUCLEAR_MODULE.get());
                        output.accept(ModItems.AIO_MEK_HELMET.get());
                        output.accept(ModItems.AIO_MEK_CHESTPLATE.get());
                        output.accept(ModItems.AIO_MEK_LEGGINGS.get());
                        output.accept(ModItems.AIO_MEK_BOOTS.get());
                        output.accept(AioMekArmorItem.createChargedStack(ModItems.AIO_MEK_HELMET.get(), SuitChargeModule.STANDARD));
                        output.accept(AioMekArmorItem.createChargedStack(ModItems.AIO_MEK_CHESTPLATE.get(), SuitChargeModule.STANDARD));
                        output.accept(AioMekArmorItem.createChargedStack(ModItems.AIO_MEK_CHESTPLATE.get(), SuitChargeModule.SOLAR));
                        output.accept(AioMekArmorItem.createChargedStack(ModItems.AIO_MEK_CHESTPLATE.get(), SuitChargeModule.NUCLEAR));
                        output.accept(AioMekArmorItem.createChargedStack(ModItems.AIO_MEK_LEGGINGS.get(), SuitChargeModule.STANDARD));
                        output.accept(AioMekArmorItem.createChargedStack(ModItems.AIO_MEK_BOOTS.get(), SuitChargeModule.STANDARD));
                        output.accept(ModItems.AIO_MEK_SWORD.get());
                        output.accept(AioMekSwordItem.createChargedStack(ModItems.AIO_MEK_SWORD.get()));
                        output.accept(ModItems.AIO_WORKBENCH.get());
                        for (var suitCard : ModItems.ALL_MEK_UPGRADE_CARDS) {
                            output.accept(suitCard.get());
                        }
                        for (var swordChip : ModItems.ALL_SWORD_MODULE_CHIPS) {
                            output.accept(swordChip.get());
                        }

                        // Nuclear Fuel Rods
                        output.accept(ModItems.URANIUM_FUEL_ROD.get());
                        output.accept(ModItems.REPROCESSED_URANIUM_ROD.get());
                        output.accept(ModItems.MOX_FUEL_ROD.get());
                        output.accept(ModItems.DEPLETED_URANIUM_ROD.get());
                        output.accept(ModItems.NUCLEAR_WASTE.get());
                        output.accept(ModItems.PLUTONIUM_PELLET.get());
                        output.accept(ModItems.REPROCESSED_URANIUM_INGOT.get());
                        output.accept(ModItems.ENRICHED_URANIUM_PELLET.get());
                        output.accept(ModItems.DEPLETED_URANIUM_INGOT.get());
                        output.accept(ModItems.VITRIFIED_WASTE_CANISTER_ITEM.get());
                        output.accept(ModItems.SPENT_FUEL_CASK_ITEM.get());
                        output.accept(ModItems.DECONTAMINATION_SCRUBBER_ITEM.get());
                        output.accept(ModItems.GEIGER_COUNTER.get());
                        output.accept(ModItems.RAD_AWAY_INJECTOR.get());
                        output.accept(ModItems.RADIATION_SHIELDING_MODULE.get());
                        output.accept(ModItems.HAZMAT_HELMET.get());
                        output.accept(ModItems.HAZMAT_CHESTPLATE.get());
                        output.accept(ModItems.HAZMAT_LEGGINGS.get());
                        output.accept(ModItems.HAZMAT_BOOTS.get());
                        output.accept(ModItems.DEPLETED_URANIUM_ROD.get());

                        // Tiered Solar Panels, Nuclear Reactors & Charge Station Plates
                        for (MachineTier tier : MachineTier.values()) {
                            output.accept(ModItems.SOLAR_PANEL_ITEMS.get(tier).get());
                        }
                        for (MachineTier tier : MachineTier.values()) {
                            output.accept(ModItems.NUCLEAR_REACTOR_ITEMS.get(tier).get());
                        }
                        for (MachineTier tier : MachineTier.values()) {
                            output.accept(ModItems.CHARGE_STATION_PLATE_ITEMS.get(tier).get());
                        }

                        // Real-World Metal Ores & Storage Blocks (includes Tin)
                        for (MetalType metal : MetalType.values()) {
                            output.accept(ModItems.METAL_ORE_ITEMS.get(metal).get());
                            output.accept(ModItems.DEEPSLATE_METAL_ORE_ITEMS.get(metal).get());
                            output.accept(ModItems.RAW_METAL_BLOCK_ITEMS.get(metal).get());
                            output.accept(ModItems.METAL_BLOCK_ITEMS.get(metal).get());
                        }

                        // Mineral & Gem Ores (Graphite, Corundum, Kimberlite)
                        for (MineralOreType mineral : MineralOreType.values()) {
                            output.accept(ModItems.MINERAL_ORE_ITEMS.get(mineral).get());
                            output.accept(ModItems.DEEPSLATE_MINERAL_ORE_ITEMS.get(mineral).get());
                        }

                        // Real-World Metal Materials (Raw, Dust, Ingot, Nugget, Plate)
                        for (MetalType metal : MetalType.values()) {
                            output.accept(ModItems.RAW_METALS.get(metal).get());
                            output.accept(ModItems.METAL_DUSTS.get(metal).get());
                            output.accept(ModItems.METAL_INGOTS.get(metal).get());
                            output.accept(ModItems.METAL_NUGGETS.get(metal).get());
                            output.accept(ModItems.METAL_PLATES.get(metal).get());
                        }

                        // Real-World Alloys (Storage Block, Ingot, Nugget, Dust, Plate)
                        for (AlloyType alloy : AlloyType.values()) {
                            output.accept(ModItems.ALLOY_BLOCK_ITEMS.get(alloy).get());
                            output.accept(ModItems.ALLOY_INGOTS.get(alloy).get());
                            output.accept(ModItems.ALLOY_NUGGETS.get(alloy).get());
                            output.accept(ModItems.ALLOY_DUSTS.get(alloy).get());
                            output.accept(ModItems.ALLOY_PLATES.get(alloy).get());
                        }

                        // Gems, Carbon, Fabrics, Fibers & Plastics
                        for (GemType gem : GemType.values()) {
                            output.accept(ModItems.GEMS_AND_MATERIALS.get(gem).get());
                        }

                        // Industrial Fluid Buckets
                        for (FluidType fluid : FluidType.values()) {
                            output.accept(ModItems.FLUID_BUCKETS.get(fluid).get());
                        }

                        // Rubber Tree Wood Set & Unprocessed Resin
                        output.accept(ModItems.RUBBER_SAPLING_ITEM.get());
                        output.accept(ModItems.RUBBER_LOG_ITEM.get());
                        output.accept(ModItems.STRIPPED_RUBBER_LOG_ITEM.get());
                        output.accept(ModItems.RUBBER_LEAVES_ITEM.get());
                        output.accept(ModItems.RUBBER_PLANKS_ITEM.get());
                        output.accept(ModItems.UNPROCESSED_RESIN.get());

                        // Industrial Crops: Industrial Hemp & Mulberry
                        output.accept(ModItems.INDUSTRIAL_HEMP_SEEDS.get());
                        output.accept(ModItems.HEMP_FIBER.get());
                        output.accept(ModItems.MULBERRY_SEEDS.get());
                        output.accept(ModItems.MULBERRY_LEAF.get());

                        // Universal Dynamic Mob Essences, Cores, and Sealed Canisters (vanilla + all modded mobs)
                        for (var entry : com.cosmicchew.terminalmod.mobgrind.DynamicMobCatalog.getCatalogEntries()) {
                            output.accept(entry.canisterStack().copy());
                            output.accept(entry.essenceStack().copy());
                            output.accept(entry.coreStack().copy());
                        }
                        // Legacy Mob Essences, Cores, and Canisters (backward save compatibility)
                        for (var type : com.cosmicchew.terminalmod.mobgrind.MobGrindType.values()) {
                            var ess = ModItems.MOB_ESSENCES.get(type);
                            if (ess != null) output.accept(ess.get());
                            var cor = ModItems.MOB_CORES.get(type);
                            if (cor != null) output.accept(cor.get());
                            var can = ModItems.MOB_CANISTERS.get(type);
                            if (can != null) output.accept(can.get());
                        }

                        // Tools & Logistics
                        output.accept(ModItems.WRENCH.get());
                        output.accept(ModItems.SPEED_UPGRADE.get());
                        output.accept(ModItems.STACK_UPGRADE.get());
                        output.accept(ModItems.GENERATOR_SPEED_UPGRADE.get());
                        output.accept(ModItems.GENERATOR_EFFICIENCY_UPGRADE.get());
                        output.accept(ModItems.FLUID_TANK_ITEM.get());
                        output.accept(ModItems.COPPER_FLUID_TANK_ITEM.get());
                        output.accept(ModItems.IRON_FLUID_TANK_ITEM.get());
                        output.accept(ModItems.GOLD_FLUID_TANK_ITEM.get());
                        output.accept(ModItems.EMERALD_FLUID_TANK_ITEM.get());
                        output.accept(ModItems.DIAMOND_FLUID_TANK_ITEM.get());
                        output.accept(ModItems.NETHERITE_FLUID_TANK_ITEM.get());
                        output.accept(ModItems.CREATIVE_FLUID_TANK_ITEM.get());
                        output.accept(ModItems.TANK_VALVE_ITEM.get());
                        output.accept(ModItems.FLUID_PIPE_ITEM.get());
                        output.accept(ModItems.ITEM_PIPE_ITEM.get());

                        // Power & Cables
                        output.accept(ModItems.POWER_CABLE_ITEM.get());
                        output.accept(ModItems.UNIVERSAL_CABLE_ITEM.get());
                        // Tiered Fluid Pipes & Voltage Power/Universal Cables
                        output.accept(ModItems.COPPER_FLUID_PIPE_ITEM.get());
                        output.accept(ModItems.PVC_FLUID_PIPE_ITEM.get());
                        output.accept(ModItems.SILICONE_FLUID_PIPE_ITEM.get());
                        output.accept(ModItems.PRESSURIZED_STEAM_PIPE_ITEM.get());
                        output.accept(ModItems.HV_PRESSURIZED_STEAM_PIPE_ITEM.get());
                        output.accept(ModItems.INSULATED_POWER_CABLE_ITEM.get());
                        output.accept(ModItems.JACKETED_POWER_CABLE_ITEM.get());
                        output.accept(ModItems.ARMORED_HV_POWER_CABLE_ITEM.get());
                        output.accept(ModItems.SHIELDED_EHV_POWER_CABLE_ITEM.get());
                        output.accept(ModItems.INSULATED_UNIVERSAL_CABLE_ITEM.get());
                        output.accept(ModItems.JACKETED_UNIVERSAL_CABLE_ITEM.get());
                        output.accept(ModItems.ARMORED_HV_UNIVERSAL_CABLE_ITEM.get());
                        output.accept(ModItems.SHIELDED_EHV_UNIVERSAL_CABLE_ITEM.get());
                        // Tin Snippers, Copper Wire & Multiblock Nuclear Reactor Components (3x3x3 to 18x18x18)
                        output.accept(ModItems.TIN_SNIPPERS.get());
                        output.accept(ModItems.COPPER_WIRE.get());
                        output.accept(ModItems.REACTOR_CASING_ITEM.get());
                        output.accept(ModItems.REACTOR_GLASS_ITEM.get());
                        output.accept(ModItems.GRAPHITE_MODERATOR_ITEM.get());
                        output.accept(ModItems.REACTOR_PORT_ITEM.get());
                        output.accept(ModItems.REACTOR_STEAM_PORT_ITEM.get());
                        output.accept(ModItems.STEAM_TURBINE_CONTROLLER_ITEM.get());
                        output.accept(ModItems.STEAM_TURBINE_PORT_ITEM.get());
                        output.accept(ModItems.TURBINE_CASING_ITEM.get());
                        output.accept(ModItems.TURBINE_GLASS_ITEM.get());
                        output.accept(ModItems.TURBINE_ROTOR_BLADE_ITEM.get());
                        output.accept(ModItems.TURBINE_COPPER_COIL_ITEM.get());
                        output.accept(ModItems.REACTOR_FUEL_ROD_ITEM.get());
                        output.accept(ModItems.REACTOR_CONTROL_ROD_ITEM.get());
                        output.accept(ModItems.REACTOR_COPPER_BUSBAR_ITEM.get());
                        // Multi-Tier Multiblock Capacitor & Transformer Bank (3x3x3 to 18x18x18)
                        output.accept(ModItems.TRANSFORMER_CASING_ITEM.get());
                        output.accept(ModItems.TRANSFORMER_CORE_ITEM.get());
                        output.accept(ModItems.TRANSFORMER_BUSHING_ITEM.get());
                        output.accept(ModItems.POWER_BANK_PORT_ITEM.get());
                        output.accept(ModItems.LEAD_ACID_POWER_BANK_ITEM.get());
                        output.accept(ModItems.LITHIUM_ION_POWER_BANK_ITEM.get());
                        output.accept(ModItems.CRYO_SUPERCAP_BANK_ITEM.get());
                        output.accept(ModItems.TUNGSTEN_GRID_BANK_ITEM.get());
                        output.accept(ModItems.ENERGY_CELL_ITEM.get());
                        output.accept(ModItems.CREATIVE_ENERGY_CELL_ITEM.get());
                        output.accept(ModItems.TERMINAL_GENERATOR_ITEM.get());
                        output.accept(ModItems.FLUID_GENERATOR_ITEM.get());
                        output.accept(ModItems.COPPER_GENERATOR_ITEM.get());
                        output.accept(ModItems.IRON_GENERATOR_ITEM.get());
                        output.accept(ModItems.GOLD_GENERATOR_ITEM.get());
                        output.accept(ModItems.EMERALD_GENERATOR_ITEM.get());
                        output.accept(ModItems.DIAMOND_GENERATOR_ITEM.get());
                        output.accept(ModItems.NETHERITE_GENERATOR_ITEM.get());
                        output.accept(ModItems.NETHER_STAR_GENERATOR_ITEM.get());
                    })
                    .build());
}
