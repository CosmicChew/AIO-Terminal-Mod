package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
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

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.FluidTankBlockEntity>> FLUID_TANK_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("fluid_tank", () ->
                    new BlockEntityType<>(
                            com.cosmicchew.terminalmod.block.entity.FluidTankBlockEntity::new,
                            ModBlocks.FLUID_TANK.get(),
                            ModBlocks.COPPER_FLUID_TANK.get(),
                            ModBlocks.IRON_FLUID_TANK.get(),
                            ModBlocks.GOLD_FLUID_TANK.get(),
                            ModBlocks.EMERALD_FLUID_TANK.get(),
                            ModBlocks.DIAMOND_FLUID_TANK.get(),
                            ModBlocks.NETHERITE_FLUID_TANK.get()
                    )
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.FluidPipeBlockEntity>> FLUID_PIPE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("fluid_pipe", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.FluidPipeBlockEntity::new, ModBlocks.FLUID_PIPE.get(), ModBlocks.COPPER_FLUID_PIPE.get(), ModBlocks.PVC_FLUID_PIPE.get(), ModBlocks.SILICONE_FLUID_PIPE.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.ItemPipeBlockEntity>> ITEM_PIPE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("item_pipe", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.ItemPipeBlockEntity::new, ModBlocks.ITEM_PIPE.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.SolidGeneratorBlockEntity>> SOLID_GENERATOR_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("terminal_generator", () ->
                    new BlockEntityType<>(
                            com.cosmicchew.terminalmod.block.entity.SolidGeneratorBlockEntity::new,
                            ModBlocks.TERMINAL_GENERATOR.get(),
                            ModBlocks.NETHER_STAR_GENERATOR.get()
                    )
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.FluidGeneratorBlockEntity>> FLUID_GENERATOR_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("fluid_generator", () ->
                    new BlockEntityType<>(
                            com.cosmicchew.terminalmod.block.entity.FluidGeneratorBlockEntity::new,
                            ModBlocks.FLUID_GENERATOR.get(),
                            ModBlocks.COPPER_GENERATOR.get(),
                            ModBlocks.IRON_GENERATOR.get(),
                            ModBlocks.GOLD_GENERATOR.get(),
                            ModBlocks.EMERALD_GENERATOR.get(),
                            ModBlocks.DIAMOND_GENERATOR.get(),
                            ModBlocks.NETHERITE_GENERATOR.get()
                    )
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.PowerCableBlockEntity>> POWER_CABLE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("power_cable", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.PowerCableBlockEntity::new, ModBlocks.POWER_CABLE.get(), ModBlocks.INSULATED_POWER_CABLE.get(), ModBlocks.JACKETED_POWER_CABLE.get(), ModBlocks.ARMORED_HV_POWER_CABLE.get(), ModBlocks.SHIELDED_EHV_POWER_CABLE.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.UniversalCableBlockEntity>> UNIVERSAL_CABLE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("universal_cable", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.UniversalCableBlockEntity::new, ModBlocks.UNIVERSAL_CABLE.get(), ModBlocks.INSULATED_UNIVERSAL_CABLE.get(), ModBlocks.JACKETED_UNIVERSAL_CABLE.get(), ModBlocks.ARMORED_HV_UNIVERSAL_CABLE.get(), ModBlocks.SHIELDED_EHV_UNIVERSAL_CABLE.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.EnergyCellBlockEntity>> ENERGY_CELL_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("energy_cell", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.EnergyCellBlockEntity::new, ModBlocks.ENERGY_CELL.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.CreativeEnergyCellBlockEntity>> CREATIVE_ENERGY_CELL_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("creative_energy_cell", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.CreativeEnergyCellBlockEntity::new, ModBlocks.CREATIVE_ENERGY_CELL.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.TankValveBlockEntity>> TANK_VALVE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("tank_valve", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.TankValveBlockEntity::new, ModBlocks.TANK_VALVE.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.DiskWorkbenchBlockEntity>> DISK_WORKBENCH_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("disk_workbench", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.DiskWorkbenchBlockEntity::new, ModBlocks.DISK_WORKBENCH.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.AioWorkbenchBlockEntity>> AIO_WORKBENCH_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("aio_workbench", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.AioWorkbenchBlockEntity::new, ModBlocks.AIO_WORKBENCH.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.DriveBayBlockEntity>> DRIVE_BAY_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("drive_bay", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.DriveBayBlockEntity::new, ModBlocks.DRIVE_BAY.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.EssenceChamberBlockEntity>> ESSENCE_CHAMBER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("essence_chamber", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.EssenceChamberBlockEntity::new, ModBlocks.ESSENCE_CHAMBER.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.CompressionMachineBlockEntity>> COMPRESSION_MACHINE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("compression_machine", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.CompressionMachineBlockEntity::new, ModBlocks.COMPRESSION_MACHINE.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.BasicCrusherBlockEntity>> BASIC_CRUSHER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("basic_crusher", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.BasicCrusherBlockEntity::new, ModBlocks.BASIC_CRUSHER.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.InductionCrusherBlockEntity>> INDUCTION_CRUSHER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("induction_crusher", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.InductionCrusherBlockEntity::new, ModBlocks.INDUCTION_CRUSHER.get())
            );

    private static Block[] tieredBlocks(com.cosmicchew.terminalmod.block.MachineType type) {
        return ModBlocks.TIERED_MACHINES.get(type).values().stream()
                .map(net.neoforged.neoforge.registries.DeferredBlock::get)
                .toArray(Block[]::new);
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.AlloySmelterBlockEntity>> ALLOY_SMELTER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("alloy_smelter", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.AlloySmelterBlockEntity::new,
                            tieredBlocks(com.cosmicchew.terminalmod.block.MachineType.ALLOY_SMELTER))
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.LiquidMixerBlockEntity>> LIQUID_MIXER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("liquid_mixer", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.LiquidMixerBlockEntity::new,
                            tieredBlocks(com.cosmicchew.terminalmod.block.MachineType.LIQUID_MIXER))
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.CentrifugeBlockEntity>> CENTRIFUGE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("centrifuge", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.CentrifugeBlockEntity::new,
                            tieredBlocks(com.cosmicchew.terminalmod.block.MachineType.CENTRIFUGE))
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.CrystallizerBlockEntity>> CRYSTALLIZER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("crystallizer", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.CrystallizerBlockEntity::new,
                            tieredBlocks(com.cosmicchew.terminalmod.block.MachineType.CRYSTALLIZER))
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.SlicerBlockEntity>> SLICER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("slicer", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.SlicerBlockEntity::new,
                            tieredBlocks(com.cosmicchew.terminalmod.block.MachineType.SLICER))
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.ElectrolyzerBlockEntity>> ELECTROLYZER_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("electrolyzer", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.ElectrolyzerBlockEntity::new,
                            tieredBlocks(com.cosmicchew.terminalmod.block.MachineType.ELECTROLYZER))
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.DistillationRefineryBlockEntity>> DISTILLATION_REFINERY_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("distillation_refinery", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.DistillationRefineryBlockEntity::new,
                            tieredBlocks(com.cosmicchew.terminalmod.block.MachineType.DISTILLATION_REFINERY))
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.SolarPanelBlockEntity>> SOLAR_PANEL_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("solar_panel", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.SolarPanelBlockEntity::new,
                            ModBlocks.SOLAR_PANELS.values().stream().map(net.neoforged.neoforge.registries.DeferredBlock::get).toArray(Block[]::new))
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.NuclearReactorBlockEntity>> NUCLEAR_REACTOR_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("nuclear_reactor", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.NuclearReactorBlockEntity::new,
                            ModBlocks.NUCLEAR_REACTORS.values().stream().map(net.neoforged.neoforge.registries.DeferredBlock::get).toArray(Block[]::new))
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.ChargeStationPlateBlockEntity>> CHARGE_STATION_PLATE_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("charge_station_plate", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.ChargeStationPlateBlockEntity::new,
                            ModBlocks.CHARGE_STATION_PLATES.values().stream().map(net.neoforged.neoforge.registries.DeferredBlock::get).toArray(Block[]::new))
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.ReactorPortBlockEntity>> REACTOR_PORT_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("reactor_port", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.ReactorPortBlockEntity::new, ModBlocks.REACTOR_PORT.get())
            );

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.PowerBankBlockEntity>> POWER_BANK_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("power_bank", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.PowerBankBlockEntity::new,
                            ModBlocks.LEAD_ACID_POWER_BANK.get(),
                            ModBlocks.LITHIUM_ION_POWER_BANK.get(),
                            ModBlocks.CRYO_SUPERCAP_BANK.get(),
                            ModBlocks.TUNGSTEN_GRID_BANK.get())
            );
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.cosmicchew.terminalmod.block.entity.PowerBankPortBlockEntity>> POWER_BANK_PORT_BLOCK_ENTITY =
            BLOCK_ENTITIES.register("power_bank_port", () ->
                    new BlockEntityType<>(com.cosmicchew.terminalmod.block.entity.PowerBankPortBlockEntity::new, ModBlocks.POWER_BANK_PORT.get())
            );
}