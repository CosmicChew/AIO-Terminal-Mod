package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.ChargeStationPlateBlock;
import com.cosmicchew.terminalmod.block.IndustrialCropBlock;
import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.block.MachineType;
import com.cosmicchew.terminalmod.block.NuclearReactorBlock;
import com.cosmicchew.terminalmod.block.RubberLogBlock;
import com.cosmicchew.terminalmod.block.SolarPanelBlock;
import com.cosmicchew.terminalmod.block.TerminalBlock;
import com.cosmicchew.terminalmod.block.TieredMachineBlock;
import com.cosmicchew.terminalmod.material.AlloyType;
import com.cosmicchew.terminalmod.material.FluidType;
import com.cosmicchew.terminalmod.material.MetalType;
import com.cosmicchew.terminalmod.material.MineralOreType;
import com.cosmicchew.terminalmod.worldgen.ModTreeGrowers;
import net.minecraft.core.particles.ColorParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.UntintedParticleLeavesBlock;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

public class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TerminalMod.MODID);

    public static final String[] COLOR_NAMES = new String[]{
            "white", "orange", "magenta", "light_blue",
            "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue",
            "brown", "green", "red", "black"
    };

    public static final DeferredBlock<TerminalBlock> TERMINAL_BLOCK = BLOCKS.registerBlock(
            "terminal_block",
            TerminalBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(1.0F, 1200.0F)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion()
    );

    // Creative Terminal Block (Infinite Energy, Pre-installed Modules, Creative Only)
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.CreativeTerminalBlock> CREATIVE_TERMINAL = BLOCKS.registerBlock(
            "creative_terminal",
            com.cosmicchew.terminalmod.block.CreativeTerminalBlock::new,
            p -> p.mapColor(MapColor.COLOR_MAGENTA)
                    .strength(1.0F, 1200.0F)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion()
    );

    public static final Map<String, DeferredBlock<TerminalBlock>> COLORED_TERMINAL_BLOCKS = new LinkedHashMap<>();

    static {
        for (String color : COLOR_NAMES) {
            COLORED_TERMINAL_BLOCKS.put(color, BLOCKS.registerBlock(
                    color + "_terminal_block",
                    TerminalBlock::new,
                    p -> p.mapColor(MapColor.METAL)
                            .strength(1.0F, 1200.0F)
                            .sound(SoundType.NETHERITE_BLOCK)
                            .noOcclusion()
            ));
        }
    }

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidTankBlock> FLUID_TANK = BLOCKS.registerBlock(
            "fluid_tank",
            p -> new com.cosmicchew.terminalmod.block.FluidTankBlock(p, com.cosmicchew.terminalmod.block.TankTier.BASIC),
            p -> p.mapColor(MapColor.METAL)
                    .strength(1.0F, 6.0F)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidTankBlock> COPPER_FLUID_TANK = BLOCKS.registerBlock(
            "copper_fluid_tank",
            p -> new com.cosmicchew.terminalmod.block.FluidTankBlock(p, com.cosmicchew.terminalmod.block.TankTier.COPPER),
            p -> p.mapColor(MapColor.COLOR_ORANGE)
                    .strength(1.0F, 6.0F)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidTankBlock> IRON_FLUID_TANK = BLOCKS.registerBlock(
            "iron_fluid_tank",
            p -> new com.cosmicchew.terminalmod.block.FluidTankBlock(p, com.cosmicchew.terminalmod.block.TankTier.IRON),
            p -> p.mapColor(MapColor.METAL)
                    .strength(1.0F, 8.0F)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidTankBlock> GOLD_FLUID_TANK = BLOCKS.registerBlock(
            "gold_fluid_tank",
            p -> new com.cosmicchew.terminalmod.block.FluidTankBlock(p, com.cosmicchew.terminalmod.block.TankTier.GOLD),
            p -> p.mapColor(MapColor.GOLD)
                    .strength(1.0F, 8.0F)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidTankBlock> EMERALD_FLUID_TANK = BLOCKS.registerBlock(
            "emerald_fluid_tank",
            p -> new com.cosmicchew.terminalmod.block.FluidTankBlock(p, com.cosmicchew.terminalmod.block.TankTier.EMERALD),
            p -> p.mapColor(MapColor.EMERALD)
                    .strength(1.0F, 10.0F)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidTankBlock> DIAMOND_FLUID_TANK = BLOCKS.registerBlock(
            "diamond_fluid_tank",
            p -> new com.cosmicchew.terminalmod.block.FluidTankBlock(p, com.cosmicchew.terminalmod.block.TankTier.DIAMOND),
            p -> p.mapColor(MapColor.DIAMOND)
                    .strength(1.0F, 12.0F)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidTankBlock> NETHERITE_FLUID_TANK = BLOCKS.registerBlock(
            "netherite_fluid_tank",
            p -> new com.cosmicchew.terminalmod.block.FluidTankBlock(p, com.cosmicchew.terminalmod.block.TankTier.NETHERITE),
            p -> p.mapColor(MapColor.COLOR_BLACK)
                    .strength(1.0F, 1200.0F)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidTankBlock> CREATIVE_FLUID_TANK = BLOCKS.registerBlock(
            "creative_fluid_tank",
            p -> new com.cosmicchew.terminalmod.block.FluidTankBlock(p, com.cosmicchew.terminalmod.block.TankTier.CREATIVE),
            p -> p.mapColor(MapColor.COLOR_MAGENTA)
                    .strength(1.5F, 3600000.0F)
                    .sound(SoundType.GLASS)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidPipeBlock> FLUID_PIPE = BLOCKS.registerBlock(
            "fluid_pipe",
            com.cosmicchew.terminalmod.block.FluidPipeBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(1.0F, 4.0F)
                    .sound(SoundType.COPPER)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidPipeBlock> COPPER_FLUID_PIPE = BLOCKS.registerBlock(
            "copper_fluid_pipe",
            p -> new com.cosmicchew.terminalmod.block.FluidPipeBlock(p, com.cosmicchew.terminalmod.block.FluidPipeTier.COPPER),
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(1.0F, 4.0F).sound(SoundType.COPPER).noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidPipeBlock> PVC_FLUID_PIPE = BLOCKS.registerBlock(
            "pvc_fluid_pipe",
            p -> new com.cosmicchew.terminalmod.block.FluidPipeBlock(p, com.cosmicchew.terminalmod.block.FluidPipeTier.PVC),
            p -> p.mapColor(MapColor.QUARTZ).strength(1.0F, 4.0F).sound(SoundType.METAL).noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidPipeBlock> SILICONE_FLUID_PIPE = BLOCKS.registerBlock(
            "silicone_fluid_pipe",
            p -> new com.cosmicchew.terminalmod.block.FluidPipeBlock(p, com.cosmicchew.terminalmod.block.FluidPipeTier.SILICONE),
            p -> p.mapColor(MapColor.COLOR_CYAN).strength(1.0F, 4.0F).sound(SoundType.METAL).noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidPipeBlock> PRESSURIZED_STEAM_PIPE = BLOCKS.registerBlock(
            "pressurized_steam_pipe",
            p -> new com.cosmicchew.terminalmod.block.FluidPipeBlock(p, com.cosmicchew.terminalmod.block.FluidPipeTier.PRESSURIZED_STEAM),
            p -> p.mapColor(MapColor.QUARTZ).strength(1.5F, 6.0F).sound(SoundType.METAL).noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidPipeBlock> HV_PRESSURIZED_STEAM_PIPE = BLOCKS.registerBlock(
            "hv_pressurized_steam_pipe",
            p -> new com.cosmicchew.terminalmod.block.FluidPipeBlock(p, com.cosmicchew.terminalmod.block.FluidPipeTier.HV_PRESSURIZED_STEAM),
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(2.0F, 8.0F).sound(SoundType.METAL).noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.ItemPipeBlock> ITEM_PIPE = BLOCKS.registerBlock(
            "item_pipe",
            com.cosmicchew.terminalmod.block.ItemPipeBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(1.0F, 4.0F)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.SolidGeneratorBlock> TERMINAL_GENERATOR = BLOCKS.registerBlock(
            "terminal_generator",
            com.cosmicchew.terminalmod.block.SolidGeneratorBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(1.0F, 12.0F)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.SolidGeneratorBlock.LIT) ? 13 : 0)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidGeneratorBlock> FLUID_GENERATOR = BLOCKS.registerBlock(
            "fluid_generator",
            p -> new com.cosmicchew.terminalmod.block.FluidGeneratorBlock(p, com.cosmicchew.terminalmod.block.GeneratorTier.BASIC_FLUID),
            p -> p.mapColor(MapColor.METAL)
                    .strength(1.0F, 12.0F)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.FluidGeneratorBlock.LIT) ? 13 : 0)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidGeneratorBlock> COPPER_GENERATOR = BLOCKS.registerBlock(
            "copper_generator",
            p -> new com.cosmicchew.terminalmod.block.FluidGeneratorBlock(p, com.cosmicchew.terminalmod.block.GeneratorTier.COPPER),
            p -> p.mapColor(MapColor.COLOR_ORANGE)
                    .strength(1.0F, 12.0F)
                    .sound(SoundType.COPPER)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.FluidGeneratorBlock.LIT) ? 13 : 0)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidGeneratorBlock> IRON_GENERATOR = BLOCKS.registerBlock(
            "iron_generator",
            p -> new com.cosmicchew.terminalmod.block.FluidGeneratorBlock(p, com.cosmicchew.terminalmod.block.GeneratorTier.IRON),
            p -> p.mapColor(MapColor.METAL)
                    .strength(1.0F, 15.0F)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.FluidGeneratorBlock.LIT) ? 13 : 0)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidGeneratorBlock> GOLD_GENERATOR = BLOCKS.registerBlock(
            "gold_generator",
            p -> new com.cosmicchew.terminalmod.block.FluidGeneratorBlock(p, com.cosmicchew.terminalmod.block.GeneratorTier.GOLD),
            p -> p.mapColor(MapColor.GOLD)
                    .strength(1.0F, 15.0F)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.FluidGeneratorBlock.LIT) ? 14 : 0)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidGeneratorBlock> EMERALD_GENERATOR = BLOCKS.registerBlock(
            "emerald_generator",
            p -> new com.cosmicchew.terminalmod.block.FluidGeneratorBlock(p, com.cosmicchew.terminalmod.block.GeneratorTier.EMERALD),
            p -> p.mapColor(MapColor.EMERALD)
                    .strength(1.0F, 18.0F)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.FluidGeneratorBlock.LIT) ? 14 : 0)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidGeneratorBlock> DIAMOND_GENERATOR = BLOCKS.registerBlock(
            "diamond_generator",
            p -> new com.cosmicchew.terminalmod.block.FluidGeneratorBlock(p, com.cosmicchew.terminalmod.block.GeneratorTier.DIAMOND),
            p -> p.mapColor(MapColor.DIAMOND)
                    .strength(1.0F, 24.0F)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.FluidGeneratorBlock.LIT) ? 15 : 0)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidGeneratorBlock> NETHERITE_GENERATOR = BLOCKS.registerBlock(
            "netherite_generator",
            p -> new com.cosmicchew.terminalmod.block.FluidGeneratorBlock(p, com.cosmicchew.terminalmod.block.GeneratorTier.NETHERITE),
            p -> p.mapColor(MapColor.COLOR_BLACK)
                    .strength(1.0F, 1200.0F)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.FluidGeneratorBlock.LIT) ? 15 : 0)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.SolidGeneratorBlock> NETHER_STAR_GENERATOR = BLOCKS.registerBlock(
            "nether_star_generator",
            p -> new com.cosmicchew.terminalmod.block.SolidGeneratorBlock(p, com.cosmicchew.terminalmod.block.GeneratorTier.NETHER_STAR),
            p -> p.mapColor(MapColor.COLOR_PURPLE)
                    .strength(1.0F, 1200.0F)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.SolidGeneratorBlock.LIT) ? 15 : 0)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.PowerCableBlock> POWER_CABLE = BLOCKS.registerBlock(
            "power_cable",
            com.cosmicchew.terminalmod.block.PowerCableBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(1.0F, 4.0F)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.PowerCableBlock> INSULATED_POWER_CABLE = BLOCKS.registerBlock(
            "insulated_power_cable",
            p -> new com.cosmicchew.terminalmod.block.PowerCableBlock(p, com.cosmicchew.terminalmod.block.PowerCableTier.INSULATED),
            p -> p.mapColor(MapColor.COLOR_BLACK).strength(1.0F, 4.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.PowerCableBlock> JACKETED_POWER_CABLE = BLOCKS.registerBlock(
            "jacketed_power_cable",
            p -> new com.cosmicchew.terminalmod.block.PowerCableBlock(p, com.cosmicchew.terminalmod.block.PowerCableTier.JACKETED),
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(1.0F, 4.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.PowerCableBlock> ARMORED_HV_POWER_CABLE = BLOCKS.registerBlock(
            "armored_hv_power_cable",
            p -> new com.cosmicchew.terminalmod.block.PowerCableBlock(p, com.cosmicchew.terminalmod.block.PowerCableTier.ARMORED_HV),
            p -> p.mapColor(MapColor.METAL).strength(1.0F, 6.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.PowerCableBlock> SHIELDED_EHV_POWER_CABLE = BLOCKS.registerBlock(
            "shielded_ehv_power_cable",
            p -> new com.cosmicchew.terminalmod.block.PowerCableBlock(p, com.cosmicchew.terminalmod.block.PowerCableTier.SHIELDED_EHV),
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(1.0F, 6.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.UniversalCableBlock> UNIVERSAL_CABLE = BLOCKS.registerBlock(
            "universal_cable",
            com.cosmicchew.terminalmod.block.UniversalCableBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(1.0F, 6.0F)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.UniversalCableBlock> INSULATED_UNIVERSAL_CABLE = BLOCKS.registerBlock(
            "insulated_universal_cable",
            p -> new com.cosmicchew.terminalmod.block.UniversalCableBlock(p, com.cosmicchew.terminalmod.block.UniversalCableTier.INSULATED),
            p -> p.mapColor(MapColor.COLOR_BLACK).strength(1.0F, 6.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.UniversalCableBlock> JACKETED_UNIVERSAL_CABLE = BLOCKS.registerBlock(
            "jacketed_universal_cable",
            p -> new com.cosmicchew.terminalmod.block.UniversalCableBlock(p, com.cosmicchew.terminalmod.block.UniversalCableTier.JACKETED),
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(1.0F, 6.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.UniversalCableBlock> ARMORED_HV_UNIVERSAL_CABLE = BLOCKS.registerBlock(
            "armored_hv_universal_cable",
            p -> new com.cosmicchew.terminalmod.block.UniversalCableBlock(p, com.cosmicchew.terminalmod.block.UniversalCableTier.ARMORED_HV),
            p -> p.mapColor(MapColor.METAL).strength(1.0F, 6.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.UniversalCableBlock> SHIELDED_EHV_UNIVERSAL_CABLE = BLOCKS.registerBlock(
            "shielded_ehv_universal_cable",
            p -> new com.cosmicchew.terminalmod.block.UniversalCableBlock(p, com.cosmicchew.terminalmod.block.UniversalCableTier.SHIELDED_EHV),
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(1.0F, 6.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.EnergyCellBlock> ENERGY_CELL = BLOCKS.registerBlock(
            "energy_cell",
            com.cosmicchew.terminalmod.block.EnergyCellBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(1.0F, 12.0F)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.CreativeEnergyCellBlock> CREATIVE_ENERGY_CELL = BLOCKS.registerBlock(
            "creative_energy_cell",
            com.cosmicchew.terminalmod.block.CreativeEnergyCellBlock::new,
            p -> p.mapColor(MapColor.COLOR_PURPLE)
                    .strength(-1.0F, 3600000.8F)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.TankValveBlock> TANK_VALVE = BLOCKS.registerBlock(
            "tank_valve",
            com.cosmicchew.terminalmod.block.TankValveBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(1.0F, 6.0F)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.DiskWorkbenchBlock> DISK_WORKBENCH = BLOCKS.registerBlock(
            "disk_workbench",
            com.cosmicchew.terminalmod.block.DiskWorkbenchBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(1.0F, 12.0F)
                    .sound(SoundType.NETHERITE_BLOCK)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.AioWorkbenchBlock> AIO_WORKBENCH = BLOCKS.registerBlock(
            "aio_workbench",
            com.cosmicchew.terminalmod.block.AioWorkbenchBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(2.5F, 16.0F)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.DriveBayBlock> DRIVE_BAY = BLOCKS.registerBlock(
            "drive_bay",
            com.cosmicchew.terminalmod.block.DriveBayBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(1.0F, 12.0F)
                    .sound(SoundType.NETHERITE_BLOCK)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.EssenceChamberBlock> ESSENCE_CHAMBER = BLOCKS.registerBlock(
            "essence_chamber",
            com.cosmicchew.terminalmod.block.EssenceChamberBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(1.0F, 12.0F)
                    .sound(SoundType.NETHERITE_BLOCK)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.CompressionMachineBlock> COMPRESSION_MACHINE = BLOCKS.registerBlock(
            "compression_machine",
            com.cosmicchew.terminalmod.block.CompressionMachineBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(1.0F, 15.0F)
                    .sound(SoundType.NETHERITE_BLOCK)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.BasicCrusherBlock> BASIC_CRUSHER = BLOCKS.registerBlock(
            "basic_crusher",
            com.cosmicchew.terminalmod.block.BasicCrusherBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(1.0F, 12.0F)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.BasicCrusherBlock.LIT) ? 13 : 0)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.InductionCrusherBlock> INDUCTION_CRUSHER = BLOCKS.registerBlock(
            "induction_crusher",
            com.cosmicchew.terminalmod.block.InductionCrusherBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(1.0F, 15.0F)
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.InductionCrusherBlock.LIT) ? 13 : 0)
    );

    // Chemical Factory Expansion: Rubber Tree Wood Set
    public static final DeferredBlock<SaplingBlock> RUBBER_SAPLING = BLOCKS.registerBlock(
            "rubber_sapling",
            p -> new SaplingBlock(ModTreeGrowers.RUBBER, p),
            p -> p.mapColor(MapColor.PLANT)
                    .noCollision()
                    .randomTicks()
                    .instabreak()
                    .sound(SoundType.GRASS)
                    .pushReaction(PushReaction.DESTROY)
    );

    public static final DeferredBlock<RubberLogBlock> RUBBER_LOG = BLOCKS.registerBlock(
            "rubber_log",
            RubberLogBlock::new,
            p -> p.mapColor(MapColor.PODZOL)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(2.0F)
                    .sound(SoundType.WOOD)
                    .ignitedByLava()
    );

    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_RUBBER_LOG = BLOCKS.registerBlock(
            "stripped_rubber_log",
            RotatedPillarBlock::new,
            p -> p.mapColor(MapColor.WOOD)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(2.0F)
                    .sound(SoundType.WOOD)
                    .ignitedByLava()
    );

    public static final DeferredBlock<UntintedParticleLeavesBlock> RUBBER_LEAVES = BLOCKS.registerBlock(
            "rubber_leaves",
            p -> new UntintedParticleLeavesBlock(0.01F, ColorParticleOption.create(ParticleTypes.TINTED_LEAVES, 0xFF3E7A38), p),
            p -> p.mapColor(MapColor.PLANT)
                    .strength(0.2F)
                    .randomTicks()
                    .sound(SoundType.GRASS)
                    .noOcclusion()
                    .isValidSpawn((state, getter, pos, entityType) -> false)
                    .isSuffocating((state, getter, pos) -> false)
                    .isViewBlocking((state, getter, pos) -> false)
                    .ignitedByLava()
                    .pushReaction(PushReaction.DESTROY)
                    .isRedstoneConductor((state, getter, pos) -> false)
    );

    public static final DeferredBlock<Block> RUBBER_PLANKS = BLOCKS.registerBlock(
            "rubber_planks",
            Block::new,
            p -> p.mapColor(MapColor.WOOD)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(2.0F, 3.0F)
                    .sound(SoundType.WOOD)
                    .ignitedByLava()
    );

    // Industrial Crops: Industrial Hemp & Mulberry (8-stage CropBlocks)
    public static final DeferredBlock<IndustrialCropBlock> INDUSTRIAL_HEMP_CROP = BLOCKS.registerBlock(
            "industrial_hemp_crop",
            p -> new IndustrialCropBlock(p, ModItems.INDUSTRIAL_HEMP_SEEDS),
            p -> p.mapColor(MapColor.PLANT)
                    .noCollision()
                    .randomTicks()
                    .instabreak()
                    .sound(SoundType.CROP)
                    .pushReaction(PushReaction.DESTROY)
    );

    public static final DeferredBlock<IndustrialCropBlock> MULBERRY_CROP = BLOCKS.registerBlock(
            "mulberry_crop",
            p -> new IndustrialCropBlock(p, ModItems.MULBERRY_SEEDS),
            p -> p.mapColor(MapColor.PLANT)
                    .noCollision()
                    .randomTicks()
                    .instabreak()
                    .sound(SoundType.CROP)
                    .pushReaction(PushReaction.DESTROY)
    );

    // Enum-Driven Real-World Metals: Stone/Deepslate Ores, Raw Metal Blocks, and Storage Blocks (includes Tin)
    public static final Map<MetalType, DeferredBlock<Block>> METAL_ORES = new EnumMap<>(MetalType.class);
    public static final Map<MetalType, DeferredBlock<Block>> DEEPSLATE_METAL_ORES = new EnumMap<>(MetalType.class);
    public static final Map<MetalType, DeferredBlock<Block>> RAW_METAL_BLOCKS = new EnumMap<>(MetalType.class);
    public static final Map<MetalType, DeferredBlock<Block>> METAL_BLOCKS = new EnumMap<>(MetalType.class);

    // Enum-Driven Mineral & Gem Ores (Graphite, Corundum, Kimberlite)
    public static final Map<MineralOreType, DeferredBlock<Block>> MINERAL_ORES = new EnumMap<>(MineralOreType.class);
    public static final Map<MineralOreType, DeferredBlock<Block>> DEEPSLATE_MINERAL_ORES = new EnumMap<>(MineralOreType.class);

    // Enum-Driven Alloy Storage Blocks
    public static final Map<AlloyType, DeferredBlock<Block>> ALLOY_BLOCKS = new EnumMap<>(AlloyType.class);

    // Enum-Driven Industrial Fluid Blocks
    public static final Map<FluidType, DeferredBlock<LiquidBlock>> FLUID_BLOCKS = new EnumMap<>(FluidType.class);

    // Enum-Driven Tiered Processing Machines (5 MachineTypes x 4 MachineTiers = 20 Blocks)
    public static final Map<MachineType, Map<MachineTier, DeferredBlock<TieredMachineBlock>>> TIERED_MACHINES =
            new EnumMap<>(MachineType.class);

    // Phase 3: Tiered Solar Panels, Nuclear Reactors & Charge Station Plates
    public static final Map<MachineTier, DeferredBlock<SolarPanelBlock>> SOLAR_PANELS = new EnumMap<>(MachineTier.class);
    public static final Map<MachineTier, DeferredBlock<NuclearReactorBlock>> NUCLEAR_REACTORS = new EnumMap<>(MachineTier.class);
    public static final Map<MachineTier, DeferredBlock<ChargeStationPlateBlock>> CHARGE_STATION_PLATES = new EnumMap<>(MachineTier.class);

    static {
        for (MetalType metal : MetalType.values()) {
            METAL_ORES.put(metal, BLOCKS.registerBlock(
                    metal.getOreId(),
                    Block::new,
                    p -> p.mapColor(MapColor.STONE)
                            .strength(metal.getOreHardness(), Math.max(3.0F, metal.getOreHardness()))
                            .requiresCorrectToolForDrops()
                            .sound(SoundType.STONE)
            ));

            DEEPSLATE_METAL_ORES.put(metal, BLOCKS.registerBlock(
                    metal.getDeepslateOreId(),
                    Block::new,
                    p -> p.mapColor(MapColor.DEEPSLATE)
                            .strength(metal.getDeepslateOreHardness(), Math.max(3.0F, metal.getDeepslateOreHardness()))
                            .requiresCorrectToolForDrops()
                            .sound(SoundType.DEEPSLATE)
            ));

            RAW_METAL_BLOCKS.put(metal, BLOCKS.registerBlock(
                    metal.getRawBlockId(),
                    Block::new,
                    p -> p.mapColor(MapColor.RAW_IRON)
                            .strength(metal.getBlockHardness(), Math.max(6.0F, metal.getBlockHardness()))
                            .requiresCorrectToolForDrops()
                            .sound(SoundType.STONE)
            ));

            METAL_BLOCKS.put(metal, BLOCKS.registerBlock(
                    metal.getStorageBlockId(),
                    Block::new,
                    p -> p.mapColor(metal.getMapColor())
                            .strength(metal.getBlockHardness(), Math.max(6.0F, metal.getBlockHardness()))
                            .requiresCorrectToolForDrops()
                            .sound(SoundType.METAL)
            ));
        }

        for (MineralOreType mineral : MineralOreType.values()) {
            MINERAL_ORES.put(mineral, BLOCKS.registerBlock(
                    mineral.getOreId(),
                    Block::new,
                    p -> p.mapColor(MapColor.STONE)
                            .strength(mineral.getOreHardness(), Math.max(3.0F, mineral.getOreHardness()))
                            .requiresCorrectToolForDrops()
                            .sound(SoundType.STONE)
            ));

            DEEPSLATE_MINERAL_ORES.put(mineral, BLOCKS.registerBlock(
                    mineral.getDeepslateOreId(),
                    Block::new,
                    p -> p.mapColor(MapColor.DEEPSLATE)
                            .strength(mineral.getDeepslateOreHardness(), Math.max(3.0F, mineral.getDeepslateOreHardness()))
                            .requiresCorrectToolForDrops()
                            .sound(SoundType.DEEPSLATE)
            ));
        }

        for (AlloyType alloy : AlloyType.values()) {
            ALLOY_BLOCKS.put(alloy, BLOCKS.registerBlock(
                    alloy.getStorageBlockId(),
                    Block::new,
                    p -> p.mapColor(alloy.getMapColor())
                            .strength(alloy.getBlockHardness(), Math.max(6.0F, alloy.getBlockHardness()))
                            .requiresCorrectToolForDrops()
                            .sound(SoundType.METAL)
            ));
        }

        for (FluidType fluid : FluidType.values()) {
            FLUID_BLOCKS.put(fluid, BLOCKS.registerBlock(
                    fluid.getId(),
                    p -> new LiquidBlock(ModFluids.SOURCES.get(fluid).get(), p),
                    p -> p.mapColor(fluid.getMapColor())
                            .replaceable()
                            .noCollision()
                            .strength(100.0F)
                            .pushReaction(PushReaction.DESTROY)
                            .noLootTable()
                            .liquid()
                            .sound(SoundType.EMPTY)
            ));
        }

        for (MachineType machineType : MachineType.values()) {
            Map<MachineTier, DeferredBlock<TieredMachineBlock>> tierMap = new EnumMap<>(MachineTier.class);
            for (MachineTier tier : MachineTier.values()) {
                tierMap.put(tier, BLOCKS.registerBlock(
                        machineType.getBlockId(tier),
                        p -> new TieredMachineBlock(p, machineType, tier),
                        p -> p.mapColor(MapColor.METAL)
                                .strength(3.0F + tier.getTierIndex() * 1.5F, 12.0F + tier.getTierIndex() * 6.0F)
                                .requiresCorrectToolForDrops()
                                .sound(SoundType.METAL)
                                .lightLevel(state -> state.getValue(TieredMachineBlock.LIT) ? 13 : 0)
                ));
            }
            TIERED_MACHINES.put(machineType, tierMap);
        }

        for (MachineTier tier : MachineTier.values()) {
            SOLAR_PANELS.put(tier, BLOCKS.registerBlock(
                    tier.getId() + "_solar_panel",
                    p -> new SolarPanelBlock(p, tier),
                    p -> p.mapColor(MapColor.COLOR_BLUE)
                            .strength(2.5F + tier.getTierIndex(), 10.0F)
                            .requiresCorrectToolForDrops()
                            .sound(SoundType.METAL)
                            .noOcclusion()
            ));

            NUCLEAR_REACTORS.put(tier, BLOCKS.registerBlock(
                    tier.getId() + "_nuclear_reactor",
                    p -> new NuclearReactorBlock(p, tier),
                    p -> p.mapColor(MapColor.METAL)
                            .strength(5.0F + tier.getTierIndex() * 2.0F, 30.0F + tier.getTierIndex() * 15.0F)
                            .requiresCorrectToolForDrops()
                            .sound(SoundType.NETHERITE_BLOCK)
                            .lightLevel(state -> state.getValue(NuclearReactorBlock.LIT) ? 13 : 0)
            ));

            CHARGE_STATION_PLATES.put(tier, BLOCKS.registerBlock(
                    tier.getId() + "_charge_station_plate",
                    p -> new ChargeStationPlateBlock(p, tier),
                    p -> p.mapColor(MapColor.METAL)
                            .strength(2.5F + tier.getTierIndex(), 10.0F)
                            .requiresCorrectToolForDrops()
                            .sound(SoundType.METAL)
                            .noOcclusion()
                            .lightLevel(state -> state.getValue(ChargeStationPlateBlock.CHARGING) ? 10 : 0)
            ));
        }
    }

    // Backwards-compatible aliases for Tin blocks (unified under MetalType.TIN)
        // Multiblock Nuclear Reactor Structural & Custom-Metric Components (3x3x3 to 18x18x18, fast-break, no tool req)
    public static final DeferredBlock<Block> REACTOR_CASING = BLOCKS.registerBlock(
            "reactor_casing", com.cosmicchew.terminalmod.block.ReactorCasingBlock::new,
            p -> p.mapColor(MapColor.COLOR_GRAY).strength(1.0F, 24.0F).sound(SoundType.NETHERITE_BLOCK)
    );
    public static final DeferredBlock<Block> REACTOR_GLASS = BLOCKS.registerBlock(
            "reactor_glass", com.cosmicchew.terminalmod.block.ReactorComponentBlock::new,
            p -> p.mapColor(MapColor.COLOR_LIGHT_GRAY).strength(1.0F, 16.0F).sound(SoundType.GLASS).noOcclusion()
    );
    public static final DeferredBlock<Block> GRAPHITE_MODERATOR = BLOCKS.registerBlock(
            "graphite_moderator", com.cosmicchew.terminalmod.block.ReactorComponentBlock::new,
            p -> p.mapColor(MapColor.COLOR_BLACK).strength(1.0F, 12.0F).sound(SoundType.STONE)
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.ReactorPortBlock> REACTOR_PORT = BLOCKS.registerBlock(
            "reactor_port", com.cosmicchew.terminalmod.block.ReactorPortBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(1.0F, 24.0F).sound(SoundType.NETHERITE_BLOCK)
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.ReactorSteamPortBlock> REACTOR_STEAM_PORT = BLOCKS.registerBlock(
            "reactor_steam_port", com.cosmicchew.terminalmod.block.ReactorSteamPortBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(1.0F, 24.0F).sound(SoundType.NETHERITE_BLOCK)
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.SteamTurbineControllerBlock> STEAM_TURBINE_CONTROLLER = BLOCKS.registerBlock(
            "steam_turbine_controller", com.cosmicchew.terminalmod.block.SteamTurbineControllerBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(1.0F, 24.0F).sound(SoundType.NETHERITE_BLOCK)
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.SteamTurbinePortBlock> STEAM_TURBINE_PORT = BLOCKS.registerBlock(
            "steam_turbine_port", com.cosmicchew.terminalmod.block.SteamTurbinePortBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(1.0F, 24.0F).sound(SoundType.NETHERITE_BLOCK)
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.TurbineCasingBlock> TURBINE_CASING = BLOCKS.registerBlock(
            "turbine_casing", com.cosmicchew.terminalmod.block.TurbineCasingBlock::new,
            p -> p.mapColor(MapColor.COLOR_GRAY).strength(1.0F, 24.0F).sound(SoundType.NETHERITE_BLOCK)
    );
    public static final DeferredBlock<Block> TURBINE_GLASS = BLOCKS.registerBlock(
            "turbine_glass", com.cosmicchew.terminalmod.block.TurbineComponentBlock::new,
            p -> p.mapColor(MapColor.COLOR_LIGHT_GRAY).strength(1.0F, 16.0F).sound(SoundType.GLASS).noOcclusion()
    );
    public static final DeferredBlock<Block> TURBINE_ROTOR_BLADE = BLOCKS.registerBlock(
            "turbine_rotor_blade", com.cosmicchew.terminalmod.block.TurbineRotorBladeBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(1.0F, 16.0F).sound(SoundType.METAL).noOcclusion()
    );
    public static final DeferredBlock<Block> TURBINE_COPPER_COIL = BLOCKS.registerBlock(
            "turbine_copper_coil", com.cosmicchew.terminalmod.block.TurbineComponentBlock::new,
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(1.0F, 16.0F).sound(SoundType.COPPER)
    );
    public static final DeferredBlock<Block> VITRIFIED_WASTE_CANISTER = BLOCKS.registerBlock(
            "vitrified_waste_canister", Block::new,
            p -> p.mapColor(MapColor.COLOR_BLACK).strength(2.0F, 30.0F).sound(SoundType.NETHERITE_BLOCK)
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.SpentFuelCaskBlock> SPENT_FUEL_CASK = BLOCKS.registerBlock(
            "spent_fuel_cask", com.cosmicchew.terminalmod.block.SpentFuelCaskBlock::new,
            p -> p.mapColor(MapColor.COLOR_GRAY).strength(2.5F, 30.0F).sound(SoundType.NETHERITE_BLOCK)
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.DecontaminationScrubberBlock> DECONTAMINATION_SCRUBBER = BLOCKS.registerBlock(
            "decontamination_scrubber", com.cosmicchew.terminalmod.block.DecontaminationScrubberBlock::new,
            p -> p.mapColor(MapColor.COLOR_LIGHT_BLUE).strength(2.0F, 24.0F).sound(SoundType.METAL)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.ReactorFuelRodBlock> REACTOR_FUEL_ROD = BLOCKS.registerBlock(
            "reactor_fuel_rod", com.cosmicchew.terminalmod.block.ReactorFuelRodBlock::new,
            p -> p.mapColor(MapColor.COLOR_LIGHT_GREEN).strength(1.0F, 12.0F).sound(SoundType.METAL).noOcclusion().lightLevel(s -> 9)
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.ReactorControlRodBlock> REACTOR_CONTROL_ROD = BLOCKS.registerBlock(
            "reactor_control_rod", com.cosmicchew.terminalmod.block.ReactorControlRodBlock::new,
            p -> p.mapColor(MapColor.COLOR_GRAY).strength(1.0F, 12.0F).sound(SoundType.METAL).noOcclusion()
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.ReactorCopperBusbarBlock> REACTOR_COPPER_BUSBAR = BLOCKS.registerBlock(
            "reactor_copper_busbar", com.cosmicchew.terminalmod.block.ReactorCopperBusbarBlock::new,
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(1.0F, 8.0F).sound(SoundType.COPPER).noOcclusion()
    );
    // Multi-Tier Multiblock Capacitor & Transformer Bank (3x3x3 to 18x18x18, fast-break, no tool req)
    public static final DeferredBlock<Block> TRANSFORMER_CASING = BLOCKS.registerBlock(
            "transformer_casing", p -> new com.cosmicchew.terminalmod.block.TransformerShellBlock(p),
            p -> p.mapColor(MapColor.METAL).strength(1.0F, 24.0F).sound(SoundType.NETHERITE_BLOCK)
    );
    public static final DeferredBlock<Block> TRANSFORMER_CORE = BLOCKS.registerBlock(
            "transformer_core", p -> new com.cosmicchew.terminalmod.block.TransformerShellBlock(p),
            p -> p.mapColor(MapColor.COLOR_ORANGE).strength(1.0F, 24.0F).sound(SoundType.COPPER)
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.TransformerBushingBlock> TRANSFORMER_BUSHING = BLOCKS.registerBlock(
            "transformer_bushing", com.cosmicchew.terminalmod.block.TransformerBushingBlock::new,
            p -> p.mapColor(MapColor.COLOR_CYAN).strength(1.0F, 12.0F).sound(SoundType.GLASS).noOcclusion()
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.PowerBankPortBlock> POWER_BANK_PORT = BLOCKS.registerBlock(
            "power_bank_port", com.cosmicchew.terminalmod.block.PowerBankPortBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(1.0F, 24.0F).sound(SoundType.NETHERITE_BLOCK)
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.PowerBankBlock> LEAD_ACID_POWER_BANK = BLOCKS.registerBlock(
            "lead_acid_power_bank", p -> new com.cosmicchew.terminalmod.block.PowerBankBlock(p, com.cosmicchew.terminalmod.block.PowerBankTier.LEAD_ACID),
            p -> p.mapColor(MapColor.COLOR_GRAY).strength(1.0F, 24.0F).sound(SoundType.NETHERITE_BLOCK)
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.PowerBankBlock> LITHIUM_ION_POWER_BANK = BLOCKS.registerBlock(
            "lithium_ion_power_bank", p -> new com.cosmicchew.terminalmod.block.PowerBankBlock(p, com.cosmicchew.terminalmod.block.PowerBankTier.LITHIUM_ION),
            p -> p.mapColor(MapColor.EMERALD).strength(1.0F, 30.0F).sound(SoundType.NETHERITE_BLOCK)
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.PowerBankBlock> CRYO_SUPERCAP_BANK = BLOCKS.registerBlock(
            "cryo_supercap_bank", p -> new com.cosmicchew.terminalmod.block.PowerBankBlock(p, com.cosmicchew.terminalmod.block.PowerBankTier.CRYO_SUPERCAP),
            p -> p.mapColor(MapColor.DIAMOND).strength(1.0F, 40.0F).sound(SoundType.NETHERITE_BLOCK)
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.PowerBankBlock> TUNGSTEN_GRID_BANK = BLOCKS.registerBlock(
            "tungsten_grid_bank", p -> new com.cosmicchew.terminalmod.block.PowerBankBlock(p, com.cosmicchew.terminalmod.block.PowerBankTier.TUNGSTEN_GRID),
            p -> p.mapColor(MapColor.COLOR_PURPLE).strength(1.0F, 1200.0F).sound(SoundType.NETHERITE_BLOCK)
    );
public static final DeferredBlock<Block> TIN_ORE = METAL_ORES.get(MetalType.TIN);
    public static final DeferredBlock<Block> DEEPSLATE_TIN_ORE = DEEPSLATE_METAL_ORES.get(MetalType.TIN);
    public static final DeferredBlock<Block> RAW_TIN_BLOCK = RAW_METAL_BLOCKS.get(MetalType.TIN);
    public static final DeferredBlock<Block> TIN_BLOCK = METAL_BLOCKS.get(MetalType.TIN);

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.RoboticConstructorBlock> ROBOTIC_CONSTRUCTOR_WORKSTATION = BLOCKS.registerBlock(
            "robotic_constructor_workstation",
            com.cosmicchew.terminalmod.block.RoboticConstructorBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(2.5F, 24.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.SeismicThumperBlock> SEISMIC_THUMPER = BLOCKS.registerBlock(
            "seismic_thumper",
            com.cosmicchew.terminalmod.block.SeismicThumperBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(3.0F, 24.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.DirectionalCoreDrillBlock> DIRECTIONAL_CORE_DRILL = BLOCKS.registerBlock(
            "directional_core_drill",
            com.cosmicchew.terminalmod.block.DirectionalCoreDrillBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(3.0F, 24.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.MassDriverLauncherBlock> MASS_DRIVER_LAUNCHER = BLOCKS.registerBlock(
            "mass_driver_launcher",
            com.cosmicchew.terminalmod.block.MassDriverLauncherBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(3.0F, 24.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.MassDriverCatcherBlock> MASS_DRIVER_CATCHER = BLOCKS.registerBlock(
            "mass_driver_catcher",
            com.cosmicchew.terminalmod.block.MassDriverCatcherBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(3.0F, 24.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.IonosphericLightningSpireBlock> IONOSPHERIC_LIGHTNING_SPIRE = BLOCKS.registerBlock(
            "ionospheric_lightning_spire",
            com.cosmicchew.terminalmod.block.IonosphericLightningSpireBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(3.0F, 24.0F).sound(SoundType.COPPER).noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.HolographicProjectorPylonBlock> HOLOGRAPHIC_PROJECTOR_PYLON = BLOCKS.registerBlock(
            "holographic_projector_pylon",
            com.cosmicchew.terminalmod.block.HolographicProjectorPylonBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(3.0F, 24.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
    );

    // AIO Orbital Space Elevator Multiblock & Orbital Unlock Blocks
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.AioSpaceElevatorControllerBlock> AIO_ORBITAL_SPACE_ELEVATOR_CONTROLLER = BLOCKS.registerBlock(
            "aio_orbital_space_elevator_controller",
            com.cosmicchew.terminalmod.block.AioSpaceElevatorControllerBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(4.0F, 48.0F).sound(SoundType.NETHERITE_BLOCK).noOcclusion()
    );
    public static final DeferredBlock<Block> AIO_REINFORCED_TITANIUM_TRUSS = BLOCKS.registerSimpleBlock(
            "aio_reinforced_titanium_truss",
            p -> p.mapColor(MapColor.METAL).strength(4.0F, 48.0F).sound(SoundType.NETHERITE_BLOCK)
    );
    public static final DeferredBlock<Block> AIO_CARBON_TETHER_CABLE_BLOCK = BLOCKS.registerSimpleBlock(
            "aio_carbon_tether_cable_block",
            p -> p.mapColor(MapColor.COLOR_BLACK).strength(4.0F, 48.0F).sound(SoundType.NETHERITE_BLOCK)
    );
    public static final DeferredBlock<Block> AIO_SUPERCONDUCTING_TETHER_CORE = BLOCKS.registerSimpleBlock(
            "aio_superconducting_tether_core",
            p -> p.mapColor(MapColor.COLOR_CYAN).strength(4.0F, 48.0F).sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 12)
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.AioElevatorPortBlock> AIO_ELEVATOR_INPUT_PORT = BLOCKS.registerBlock(
            "aio_elevator_input_port",
            com.cosmicchew.terminalmod.block.AioElevatorPortBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(4.0F, 48.0F).sound(SoundType.NETHERITE_BLOCK)
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.AioElevatorOutputPortBlock> AIO_ELEVATOR_OUTPUT_PORT = BLOCKS.registerBlock(
            "aio_elevator_output_port",
            com.cosmicchew.terminalmod.block.AioElevatorOutputPortBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(4.0F, 48.0F).sound(SoundType.NETHERITE_BLOCK)
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.AioElevatorPortBlock> AIO_HEAVY_WATER_COOLING_MANIFOLD = BLOCKS.registerBlock(
            "aio_heavy_water_cooling_manifold",
            com.cosmicchew.terminalmod.block.AioElevatorPortBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(4.0F, 48.0F).sound(SoundType.NETHERITE_BLOCK)
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.AioOrbitalSolarReceiverBlock> AIO_ORBITAL_SOLAR_RECEIVER = BLOCKS.registerBlock(
            "aio_orbital_solar_receiver",
            com.cosmicchew.terminalmod.block.AioOrbitalSolarReceiverBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(3.5F, 32.0F).sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 10)
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.AioOrbitalMatterFabricatorBlock> AIO_ORBITAL_MATTER_FABRICATOR = BLOCKS.registerBlock(
            "aio_orbital_matter_fabricator",
            com.cosmicchew.terminalmod.block.AioOrbitalMatterFabricatorBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(4.0F, 48.0F).sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 12)
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.AioBlueprintTableBlock> AIO_BLUEPRINT_TABLE = BLOCKS.registerBlock(
            "aio_blueprint_table",
            com.cosmicchew.terminalmod.block.AioBlueprintTableBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(3.0F, 24.0F).sound(SoundType.NETHERITE_BLOCK)
    );
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.AioTacticalTableBlock> AIO_TACTICAL_TABLE = BLOCKS.registerBlock(
            "aio_tactical_table",
            com.cosmicchew.terminalmod.block.AioTacticalTableBlock::new,
            p -> p.mapColor(MapColor.METAL).strength(3.5F, 30.0F).sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.AioTacticalTableBlock.ACTIVE) ? 9 : 2)
    );
}
