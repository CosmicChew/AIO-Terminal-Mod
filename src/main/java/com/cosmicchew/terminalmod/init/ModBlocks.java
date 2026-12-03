package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.block.TerminalBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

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
                    .strength(33.33F, 1200.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion()
    );

    // Creative Terminal Block (Infinite Energy, Pre-installed Modules, Creative Only)
    public static final DeferredBlock<com.cosmicchew.terminalmod.block.CreativeTerminalBlock> CREATIVE_TERMINAL = BLOCKS.registerBlock(
            "creative_terminal",
            com.cosmicchew.terminalmod.block.CreativeTerminalBlock::new,
            p -> p.mapColor(MapColor.COLOR_MAGENTA)
                    .strength(33.33F, 1200.0F)
                    .requiresCorrectToolForDrops()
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
                            .strength(33.33F, 1200.0F)
                            .requiresCorrectToolForDrops()
                            .sound(SoundType.NETHERITE_BLOCK)
                            .noOcclusion()
            ));
        }
    }

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidTankBlock> FLUID_TANK = BLOCKS.registerBlock(
            "fluid_tank",
            p -> new com.cosmicchew.terminalmod.block.FluidTankBlock(p, com.cosmicchew.terminalmod.block.TankTier.BASIC),
            p -> p.mapColor(MapColor.METAL)
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.GLASS)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidTankBlock> COPPER_FLUID_TANK = BLOCKS.registerBlock(
            "copper_fluid_tank",
            p -> new com.cosmicchew.terminalmod.block.FluidTankBlock(p, com.cosmicchew.terminalmod.block.TankTier.COPPER),
            p -> p.mapColor(MapColor.COLOR_ORANGE)
                    .strength(3.2F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.GLASS)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidTankBlock> IRON_FLUID_TANK = BLOCKS.registerBlock(
            "iron_fluid_tank",
            p -> new com.cosmicchew.terminalmod.block.FluidTankBlock(p, com.cosmicchew.terminalmod.block.TankTier.IRON),
            p -> p.mapColor(MapColor.METAL)
                    .strength(3.5F, 8.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.GLASS)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidTankBlock> GOLD_FLUID_TANK = BLOCKS.registerBlock(
            "gold_fluid_tank",
            p -> new com.cosmicchew.terminalmod.block.FluidTankBlock(p, com.cosmicchew.terminalmod.block.TankTier.GOLD),
            p -> p.mapColor(MapColor.GOLD)
                    .strength(3.5F, 8.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.GLASS)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidTankBlock> EMERALD_FLUID_TANK = BLOCKS.registerBlock(
            "emerald_fluid_tank",
            p -> new com.cosmicchew.terminalmod.block.FluidTankBlock(p, com.cosmicchew.terminalmod.block.TankTier.EMERALD),
            p -> p.mapColor(MapColor.EMERALD)
                    .strength(4.0F, 10.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.GLASS)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidTankBlock> DIAMOND_FLUID_TANK = BLOCKS.registerBlock(
            "diamond_fluid_tank",
            p -> new com.cosmicchew.terminalmod.block.FluidTankBlock(p, com.cosmicchew.terminalmod.block.TankTier.DIAMOND),
            p -> p.mapColor(MapColor.DIAMOND)
                    .strength(5.0F, 12.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.GLASS)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidTankBlock> NETHERITE_FLUID_TANK = BLOCKS.registerBlock(
            "netherite_fluid_tank",
            p -> new com.cosmicchew.terminalmod.block.FluidTankBlock(p, com.cosmicchew.terminalmod.block.TankTier.NETHERITE),
            p -> p.mapColor(MapColor.COLOR_BLACK)
                    .strength(6.0F, 1200.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.GLASS)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidPipeBlock> FLUID_PIPE = BLOCKS.registerBlock(
            "fluid_pipe",
            com.cosmicchew.terminalmod.block.FluidPipeBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(2.0F, 4.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.COPPER)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.ItemPipeBlock> ITEM_PIPE = BLOCKS.registerBlock(
            "item_pipe",
            com.cosmicchew.terminalmod.block.ItemPipeBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(2.0F, 4.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.SolidGeneratorBlock> TERMINAL_GENERATOR = BLOCKS.registerBlock(
            "terminal_generator",
            com.cosmicchew.terminalmod.block.SolidGeneratorBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(3.5F, 12.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.SolidGeneratorBlock.LIT) ? 13 : 0)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidGeneratorBlock> FLUID_GENERATOR = BLOCKS.registerBlock(
            "fluid_generator",
            p -> new com.cosmicchew.terminalmod.block.FluidGeneratorBlock(p, com.cosmicchew.terminalmod.block.GeneratorTier.BASIC_FLUID),
            p -> p.mapColor(MapColor.METAL)
                    .strength(3.5F, 12.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion()
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.FluidGeneratorBlock.LIT) ? 13 : 0)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidGeneratorBlock> COPPER_GENERATOR = BLOCKS.registerBlock(
            "copper_generator",
            p -> new com.cosmicchew.terminalmod.block.FluidGeneratorBlock(p, com.cosmicchew.terminalmod.block.GeneratorTier.COPPER),
            p -> p.mapColor(MapColor.COLOR_ORANGE)
                    .strength(3.5F, 12.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.COPPER)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.FluidGeneratorBlock.LIT) ? 13 : 0)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidGeneratorBlock> IRON_GENERATOR = BLOCKS.registerBlock(
            "iron_generator",
            p -> new com.cosmicchew.terminalmod.block.FluidGeneratorBlock(p, com.cosmicchew.terminalmod.block.GeneratorTier.IRON),
            p -> p.mapColor(MapColor.METAL)
                    .strength(4.0F, 15.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.FluidGeneratorBlock.LIT) ? 13 : 0)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidGeneratorBlock> GOLD_GENERATOR = BLOCKS.registerBlock(
            "gold_generator",
            p -> new com.cosmicchew.terminalmod.block.FluidGeneratorBlock(p, com.cosmicchew.terminalmod.block.GeneratorTier.GOLD),
            p -> p.mapColor(MapColor.GOLD)
                    .strength(4.0F, 15.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.FluidGeneratorBlock.LIT) ? 14 : 0)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidGeneratorBlock> EMERALD_GENERATOR = BLOCKS.registerBlock(
            "emerald_generator",
            p -> new com.cosmicchew.terminalmod.block.FluidGeneratorBlock(p, com.cosmicchew.terminalmod.block.GeneratorTier.EMERALD),
            p -> p.mapColor(MapColor.EMERALD)
                    .strength(4.5F, 18.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.FluidGeneratorBlock.LIT) ? 14 : 0)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidGeneratorBlock> DIAMOND_GENERATOR = BLOCKS.registerBlock(
            "diamond_generator",
            p -> new com.cosmicchew.terminalmod.block.FluidGeneratorBlock(p, com.cosmicchew.terminalmod.block.GeneratorTier.DIAMOND),
            p -> p.mapColor(MapColor.DIAMOND)
                    .strength(5.0F, 24.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.FluidGeneratorBlock.LIT) ? 15 : 0)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.FluidGeneratorBlock> NETHERITE_GENERATOR = BLOCKS.registerBlock(
            "netherite_generator",
            p -> new com.cosmicchew.terminalmod.block.FluidGeneratorBlock(p, com.cosmicchew.terminalmod.block.GeneratorTier.NETHERITE),
            p -> p.mapColor(MapColor.COLOR_BLACK)
                    .strength(6.0F, 1200.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.FluidGeneratorBlock.LIT) ? 15 : 0)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.SolidGeneratorBlock> NETHER_STAR_GENERATOR = BLOCKS.registerBlock(
            "nether_star_generator",
            p -> new com.cosmicchew.terminalmod.block.SolidGeneratorBlock(p, com.cosmicchew.terminalmod.block.GeneratorTier.NETHER_STAR),
            p -> p.mapColor(MapColor.COLOR_PURPLE)
                    .strength(8.0F, 1200.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.SolidGeneratorBlock.LIT) ? 15 : 0)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.PowerCableBlock> POWER_CABLE = BLOCKS.registerBlock(
            "power_cable",
            com.cosmicchew.terminalmod.block.PowerCableBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(2.0F, 4.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.UniversalCableBlock> UNIVERSAL_CABLE = BLOCKS.registerBlock(
            "universal_cable",
            com.cosmicchew.terminalmod.block.UniversalCableBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(2.5F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.EnergyCellBlock> ENERGY_CELL = BLOCKS.registerBlock(
            "energy_cell",
            com.cosmicchew.terminalmod.block.EnergyCellBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(3.5F, 12.0F)
                    .requiresCorrectToolForDrops()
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
                    .strength(3.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHERITE_BLOCK)
                    .noOcclusion()
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.DiskWorkbenchBlock> DISK_WORKBENCH = BLOCKS.registerBlock(
            "disk_workbench",
            com.cosmicchew.terminalmod.block.DiskWorkbenchBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(3.5F, 12.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHERITE_BLOCK)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.DriveBayBlock> DRIVE_BAY = BLOCKS.registerBlock(
            "drive_bay",
            com.cosmicchew.terminalmod.block.DriveBayBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(3.5F, 12.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHERITE_BLOCK)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.EssenceChamberBlock> ESSENCE_CHAMBER = BLOCKS.registerBlock(
            "essence_chamber",
            com.cosmicchew.terminalmod.block.EssenceChamberBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(3.5F, 12.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHERITE_BLOCK)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.CompressionMachineBlock> COMPRESSION_MACHINE = BLOCKS.registerBlock(
            "compression_machine",
            com.cosmicchew.terminalmod.block.CompressionMachineBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(4.0F, 15.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHERITE_BLOCK)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.BasicCrusherBlock> BASIC_CRUSHER = BLOCKS.registerBlock(
            "basic_crusher",
            com.cosmicchew.terminalmod.block.BasicCrusherBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(3.5F, 12.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.BasicCrusherBlock.LIT) ? 13 : 0)
    );

    public static final DeferredBlock<com.cosmicchew.terminalmod.block.InductionCrusherBlock> INDUCTION_CRUSHER = BLOCKS.registerBlock(
            "induction_crusher",
            com.cosmicchew.terminalmod.block.InductionCrusherBlock::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(4.0F, 15.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.NETHERITE_BLOCK)
                    .lightLevel(state -> state.getValue(com.cosmicchew.terminalmod.block.InductionCrusherBlock.LIT) ? 13 : 0)
    );

    // Tin Ores and Metal Blocks
    public static final DeferredBlock<Block> TIN_ORE = BLOCKS.registerBlock(
            "tin_ore",
            Block::new,
            p -> p.mapColor(MapColor.STONE)
                    .strength(3.0F, 3.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE)
    );

    public static final DeferredBlock<Block> DEEPSLATE_TIN_ORE = BLOCKS.registerBlock(
            "deepslate_tin_ore",
            Block::new,
            p -> p.mapColor(MapColor.DEEPSLATE)
                    .strength(4.5F, 3.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.DEEPSLATE)
    );

    public static final DeferredBlock<Block> RAW_TIN_BLOCK = BLOCKS.registerBlock(
            "raw_tin_block",
            Block::new,
            p -> p.mapColor(MapColor.RAW_IRON)
                    .strength(5.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE)
    );

    public static final DeferredBlock<Block> TIN_BLOCK = BLOCKS.registerBlock(
            "tin_block",
            Block::new,
            p -> p.mapColor(MapColor.METAL)
                    .strength(5.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.METAL)
    );
}
