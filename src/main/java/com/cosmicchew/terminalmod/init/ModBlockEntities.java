package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.MachineType;
import com.cosmicchew.terminalmod.block.entity.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, TerminalMod.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TerminalBlockEntity>> TERMINAL_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("terminal_block", () -> {
                List<Block> validBlocks = new ArrayList<>();
                validBlocks.add(ModBlocks.TERMINAL_BLOCK.get());
                validBlocks.add(ModBlocks.CREATIVE_TERMINAL.get());
                for (var block : ModBlocks.COLORED_TERMINAL_BLOCKS.values()) {
                    validBlocks.add(block.get());
                }
                return new BlockEntityType<>(TerminalBlockEntity::new, validBlocks.toArray(Block[]::new));
            });

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidTankBlockEntity>> FLUID_TANK_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("fluid_tank", () ->
                    new BlockEntityType<>(
                            FluidTankBlockEntity::new,
                            ModBlocks.FLUID_TANK.get(),
                            ModBlocks.COPPER_FLUID_TANK.get(),
                            ModBlocks.IRON_FLUID_TANK.get(),
                            ModBlocks.GOLD_FLUID_TANK.get(),
                            ModBlocks.EMERALD_FLUID_TANK.get(),
                            ModBlocks.DIAMOND_FLUID_TANK.get(),
                            ModBlocks.NETHERITE_FLUID_TANK.get(),
                            ModBlocks.CREATIVE_FLUID_TANK.get()
                    )
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidPipeBlockEntity>> FLUID_PIPE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("fluid_pipe", () ->
                    new BlockEntityType<>(
                            FluidPipeBlockEntity::new,
                            ModBlocks.FLUID_PIPE.get(),
                            ModBlocks.COPPER_FLUID_PIPE.get(),
                            ModBlocks.PVC_FLUID_PIPE.get(),
                            ModBlocks.SILICONE_FLUID_PIPE.get(),
                            ModBlocks.PRESSURIZED_STEAM_PIPE.get(),
                            ModBlocks.HV_PRESSURIZED_STEAM_PIPE.get()
                    )
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ItemPipeBlockEntity>> ITEM_PIPE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("item_pipe", () ->
                    new BlockEntityType<>(ItemPipeBlockEntity::new, ModBlocks.ITEM_PIPE.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SolidGeneratorBlockEntity>> SOLID_GENERATOR_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("terminal_generator", () ->
                    new BlockEntityType<>(
                            SolidGeneratorBlockEntity::new,
                            ModBlocks.TERMINAL_GENERATOR.get(),
                            ModBlocks.NETHER_STAR_GENERATOR.get()
                    )
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidGeneratorBlockEntity>> FLUID_GENERATOR_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("fluid_generator", () ->
                    new BlockEntityType<>(
                            FluidGeneratorBlockEntity::new,
                            ModBlocks.FLUID_GENERATOR.get(),
                            ModBlocks.COPPER_GENERATOR.get(),
                            ModBlocks.IRON_GENERATOR.get(),
                            ModBlocks.GOLD_GENERATOR.get(),
                            ModBlocks.EMERALD_GENERATOR.get(),
                            ModBlocks.DIAMOND_GENERATOR.get(),
                            ModBlocks.NETHERITE_GENERATOR.get()
                    )
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PowerCableBlockEntity>> POWER_CABLE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("power_cable", () ->
                    new BlockEntityType<>(
                            PowerCableBlockEntity::new,
                            ModBlocks.POWER_CABLE.get(),
                            ModBlocks.INSULATED_POWER_CABLE.get(),
                            ModBlocks.JACKETED_POWER_CABLE.get(),
                            ModBlocks.ARMORED_HV_POWER_CABLE.get(),
                            ModBlocks.SHIELDED_EHV_POWER_CABLE.get()
                    )
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<UniversalCableBlockEntity>> UNIVERSAL_CABLE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("universal_cable", () ->
                    new BlockEntityType<>(
                            UniversalCableBlockEntity::new,
                            ModBlocks.UNIVERSAL_CABLE.get(),
                            ModBlocks.INSULATED_UNIVERSAL_CABLE.get(),
                            ModBlocks.JACKETED_UNIVERSAL_CABLE.get(),
                            ModBlocks.ARMORED_HV_UNIVERSAL_CABLE.get(),
                            ModBlocks.SHIELDED_EHV_UNIVERSAL_CABLE.get()
                    )
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EnergyCellBlockEntity>> ENERGY_CELL_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("energy_cell", () ->
                    new BlockEntityType<>(EnergyCellBlockEntity::new, ModBlocks.ENERGY_CELL.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CreativeEnergyCellBlockEntity>> CREATIVE_ENERGY_CELL_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("creative_energy_cell", () ->
                    new BlockEntityType<>(CreativeEnergyCellBlockEntity::new, ModBlocks.CREATIVE_ENERGY_CELL.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TankValveBlockEntity>> TANK_VALVE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("tank_valve", () ->
                    new BlockEntityType<>(TankValveBlockEntity::new, ModBlocks.TANK_VALVE.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DiskWorkbenchBlockEntity>> DISK_WORKBENCH_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("disk_workbench", () ->
                    new BlockEntityType<>(DiskWorkbenchBlockEntity::new, ModBlocks.DISK_WORKBENCH.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AioWorkbenchBlockEntity>> AIO_WORKBENCH_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("aio_workbench", () ->
                    new BlockEntityType<>(AioWorkbenchBlockEntity::new, ModBlocks.AIO_WORKBENCH.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DriveBayBlockEntity>> DRIVE_BAY_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("drive_bay", () ->
                    new BlockEntityType<>(DriveBayBlockEntity::new, ModBlocks.DRIVE_BAY.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EssenceChamberBlockEntity>> ESSENCE_CHAMBER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("essence_chamber", () ->
                    new BlockEntityType<>(EssenceChamberBlockEntity::new, ModBlocks.ESSENCE_CHAMBER.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CompressionMachineBlockEntity>> COMPRESSION_MACHINE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("compression_machine", () ->
                    new BlockEntityType<>(CompressionMachineBlockEntity::new, ModBlocks.COMPRESSION_MACHINE.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BasicCrusherBlockEntity>> BASIC_CRUSHER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("basic_crusher", () ->
                    new BlockEntityType<>(BasicCrusherBlockEntity::new, ModBlocks.BASIC_CRUSHER.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<InductionCrusherBlockEntity>> INDUCTION_CRUSHER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("induction_crusher", () ->
                    new BlockEntityType<>(InductionCrusherBlockEntity::new, ModBlocks.INDUCTION_CRUSHER.get())
            );

    private static Block[] tieredBlocks(MachineType type) {
        return ModBlocks.TIERED_MACHINES.get(type).values().stream()
                .map(DeferredBlock::get)
                .toArray(Block[]::new);
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AlloySmelterBlockEntity>> ALLOY_SMELTER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("alloy_smelter", () ->
                    new BlockEntityType<>(AlloySmelterBlockEntity::new, tieredBlocks(MachineType.ALLOY_SMELTER))
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LiquidMixerBlockEntity>> LIQUID_MIXER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("liquid_mixer", () ->
                    new BlockEntityType<>(LiquidMixerBlockEntity::new, tieredBlocks(MachineType.LIQUID_MIXER))
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CentrifugeBlockEntity>> CENTRIFUGE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("centrifuge", () ->
                    new BlockEntityType<>(CentrifugeBlockEntity::new, tieredBlocks(MachineType.CENTRIFUGE))
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrystallizerBlockEntity>> CRYSTALLIZER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("crystallizer", () ->
                    new BlockEntityType<>(CrystallizerBlockEntity::new, tieredBlocks(MachineType.CRYSTALLIZER))
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SlicerBlockEntity>> SLICER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("slicer", () ->
                    new BlockEntityType<>(SlicerBlockEntity::new, tieredBlocks(MachineType.SLICER))
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ElectrolyzerBlockEntity>> ELECTROLYZER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("electrolyzer", () ->
                    new BlockEntityType<>(ElectrolyzerBlockEntity::new, tieredBlocks(MachineType.ELECTROLYZER))
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DistillationRefineryBlockEntity>> DISTILLATION_REFINERY_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("distillation_refinery", () ->
                    new BlockEntityType<>(DistillationRefineryBlockEntity::new, tieredBlocks(MachineType.DISTILLATION_REFINERY))
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SolarPanelBlockEntity>> SOLAR_PANEL_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("solar_panel", () ->
                    new BlockEntityType<>(
                            SolarPanelBlockEntity::new,
                            ModBlocks.SOLAR_PANELS.values().stream().map(DeferredBlock::get).toArray(Block[]::new)
                    )
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NuclearReactorBlockEntity>> NUCLEAR_REACTOR_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("nuclear_reactor", () ->
                    new BlockEntityType<>(
                            NuclearReactorBlockEntity::new,
                            ModBlocks.NUCLEAR_REACTORS.values().stream().map(DeferredBlock::get).toArray(Block[]::new)
                    )
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChargeStationPlateBlockEntity>> CHARGE_STATION_PLATE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("charge_station_plate", () ->
                    new BlockEntityType<>(
                            ChargeStationPlateBlockEntity::new,
                            ModBlocks.CHARGE_STATION_PLATES.values().stream().map(DeferredBlock::get).toArray(Block[]::new)
                    )
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ReactorPortBlockEntity>> REACTOR_PORT_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("reactor_port", () ->
                    new BlockEntityType<>(ReactorPortBlockEntity::new, ModBlocks.REACTOR_PORT.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PowerBankBlockEntity>> POWER_BANK_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("power_bank", () ->
                    new BlockEntityType<>(
                            PowerBankBlockEntity::new,
                            ModBlocks.LEAD_ACID_POWER_BANK.get(),
                            ModBlocks.LITHIUM_ION_POWER_BANK.get(),
                            ModBlocks.CRYO_SUPERCAP_BANK.get(),
                            ModBlocks.TUNGSTEN_GRID_BANK.get()
                    )
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PowerBankPortBlockEntity>> POWER_BANK_PORT_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("power_bank_port", () ->
                    new BlockEntityType<>(PowerBankPortBlockEntity::new, ModBlocks.POWER_BANK_PORT.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RoboticConstructorBlockEntity>> ROBOTIC_CONSTRUCTOR_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("robotic_constructor_workstation", () ->
                    new BlockEntityType<>(RoboticConstructorBlockEntity::new, ModBlocks.ROBOTIC_CONSTRUCTOR_WORKSTATION.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SeismicThumperBlockEntity>> SEISMIC_THUMPER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("seismic_thumper", () ->
                    new BlockEntityType<>(SeismicThumperBlockEntity::new, ModBlocks.SEISMIC_THUMPER.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DirectionalCoreDrillBlockEntity>> DIRECTIONAL_CORE_DRILL_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("directional_core_drill", () ->
                    new BlockEntityType<>(DirectionalCoreDrillBlockEntity::new, ModBlocks.DIRECTIONAL_CORE_DRILL.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MassDriverLauncherBlockEntity>> MASS_DRIVER_LAUNCHER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("mass_driver_launcher", () ->
                    new BlockEntityType<>(MassDriverLauncherBlockEntity::new, ModBlocks.MASS_DRIVER_LAUNCHER.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MassDriverCatcherBlockEntity>> MASS_DRIVER_CATCHER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("mass_driver_catcher", () ->
                    new BlockEntityType<>(MassDriverCatcherBlockEntity::new, ModBlocks.MASS_DRIVER_CATCHER.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IonosphericLightningSpireBlockEntity>> IONOSPHERIC_LIGHTNING_SPIRE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("ionospheric_lightning_spire", () ->
                    new BlockEntityType<>(IonosphericLightningSpireBlockEntity::new, ModBlocks.IONOSPHERIC_LIGHTNING_SPIRE.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HolographicProjectorPylonBlockEntity>> HOLOGRAPHIC_PROJECTOR_PYLON_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("holographic_projector_pylon", () ->
                    new BlockEntityType<>(HolographicProjectorPylonBlockEntity::new, ModBlocks.HOLOGRAPHIC_PROJECTOR_PYLON.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AioSpaceElevatorControllerBlockEntity>> AIO_SPACE_ELEVATOR_CONTROLLER_BE =
            BLOCK_ENTITIES.register("aio_orbital_space_elevator_controller", () ->
                    new BlockEntityType<>(AioSpaceElevatorControllerBlockEntity::new, ModBlocks.AIO_ORBITAL_SPACE_ELEVATOR_CONTROLLER.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AioElevatorPortBlockEntity>> AIO_ELEVATOR_PORT_BE =
            BLOCK_ENTITIES.register("aio_elevator_port", () ->
                    new BlockEntityType<>(AioElevatorPortBlockEntity::new,
                            ModBlocks.AIO_ELEVATOR_INPUT_PORT.get(),
                            ModBlocks.AIO_HEAVY_WATER_COOLING_MANIFOLD.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AioElevatorOutputPortBlockEntity>> AIO_ELEVATOR_OUTPUT_PORT_BE =
            BLOCK_ENTITIES.register("aio_elevator_output_port", () ->
                    new BlockEntityType<>(AioElevatorOutputPortBlockEntity::new, ModBlocks.AIO_ELEVATOR_OUTPUT_PORT.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AioOrbitalSolarReceiverBlockEntity>> AIO_ORBITAL_SOLAR_RECEIVER_BE =
            BLOCK_ENTITIES.register("aio_orbital_solar_receiver", () ->
                    new BlockEntityType<>(AioOrbitalSolarReceiverBlockEntity::new, ModBlocks.AIO_ORBITAL_SOLAR_RECEIVER.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AioOrbitalMatterFabricatorBlockEntity>> AIO_ORBITAL_MATTER_FABRICATOR_BE =
            BLOCK_ENTITIES.register("aio_orbital_matter_fabricator", () ->
                    new BlockEntityType<>(AioOrbitalMatterFabricatorBlockEntity::new, ModBlocks.AIO_ORBITAL_MATTER_FABRICATOR.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AioBlueprintTableBlockEntity>> AIO_BLUEPRINT_TABLE_BE =
            BLOCK_ENTITIES.register("aio_blueprint_table", () ->
                    new BlockEntityType<>(AioBlueprintTableBlockEntity::new, ModBlocks.AIO_BLUEPRINT_TABLE.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ReactorSteamPortBlockEntity>> REACTOR_STEAM_PORT_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("reactor_steam_port", () ->
                    new BlockEntityType<>(ReactorSteamPortBlockEntity::new, ModBlocks.REACTOR_STEAM_PORT.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamTurbineControllerBlockEntity>> STEAM_TURBINE_CONTROLLER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("steam_turbine_controller", () ->
                    new BlockEntityType<>(SteamTurbineControllerBlockEntity::new, ModBlocks.STEAM_TURBINE_CONTROLLER.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamTurbinePortBlockEntity>> STEAM_TURBINE_PORT_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("steam_turbine_port", () ->
                    new BlockEntityType<>(SteamTurbinePortBlockEntity::new, ModBlocks.STEAM_TURBINE_PORT.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SpentFuelCaskBlockEntity>> SPENT_FUEL_CASK_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("spent_fuel_cask", () ->
                    new BlockEntityType<>(SpentFuelCaskBlockEntity::new, ModBlocks.SPENT_FUEL_CASK.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DecontaminationScrubberBlockEntity>> DECONTAMINATION_SCRUBBER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("decontamination_scrubber", () ->
                    new BlockEntityType<>(DecontaminationScrubberBlockEntity::new, ModBlocks.DECONTAMINATION_SCRUBBER.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AioTacticalTableBlockEntity>> AIO_TACTICAL_TABLE_BE =
            BLOCK_ENTITIES.register("aio_tactical_table", () ->
                    new BlockEntityType<>(AioTacticalTableBlockEntity::new, ModBlocks.AIO_TACTICAL_TABLE.get())
            );
}
