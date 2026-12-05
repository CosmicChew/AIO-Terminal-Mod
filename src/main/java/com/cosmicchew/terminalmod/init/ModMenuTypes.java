package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.menu.TerminalMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModMenuTypes {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, TerminalMod.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<TerminalMenu>> TERMINAL_MENU =
            MENUS.register("terminal_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new TerminalMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.ItemPipeMenu>> ITEM_PIPE_MENU =
            MENUS.register("item_pipe_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.ItemPipeMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.FluidPipeMenu>> FLUID_PIPE_MENU =
            MENUS.register("fluid_pipe_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.FluidPipeMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.SolidGeneratorMenu>> SOLID_GENERATOR_MENU =
            MENUS.register("solid_generator_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.SolidGeneratorMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.FluidGeneratorMenu>> FLUID_GENERATOR_MENU =
            MENUS.register("fluid_generator_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.FluidGeneratorMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.UniversalCableMenu>> UNIVERSAL_CABLE_MENU =
            MENUS.register("universal_cable_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.UniversalCableMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.EnergyCellMenu>> ENERGY_CELL_MENU =
            MENUS.register("energy_cell_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.EnergyCellMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.DiskWorkbenchMenu>> DISK_WORKBENCH_MENU =
            MENUS.register("disk_workbench_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.DiskWorkbenchMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.AioWorkbenchMenu>> AIO_WORKBENCH_MENU =
            MENUS.register("aio_workbench_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.AioWorkbenchMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.DriveBayMenu>> DRIVE_BAY_MENU =
            MENUS.register("drive_bay_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.DriveBayMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.EssenceChamberMenu>> ESSENCE_CHAMBER_MENU =
            MENUS.register("essence_chamber_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.EssenceChamberMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.CompressionMachineMenu>> COMPRESSION_MACHINE_MENU =
            MENUS.register("compression_machine_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.CompressionMachineMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.BasicCrusherMenu>> BASIC_CRUSHER_MENU =
            MENUS.register("basic_crusher_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.BasicCrusherMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.InductionCrusherMenu>> INDUCTION_CRUSHER_MENU =
            MENUS.register("induction_crusher_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.InductionCrusherMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.AlloySmelterMenu>> ALLOY_SMELTER_MENU =
            MENUS.register("alloy_smelter_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.AlloySmelterMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.LiquidMixerMenu>> LIQUID_MIXER_MENU =
            MENUS.register("liquid_mixer_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.LiquidMixerMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.CentrifugeMenu>> CENTRIFUGE_MENU =
            MENUS.register("centrifuge_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.CentrifugeMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.CrystallizerMenu>> CRYSTALLIZER_MENU =
            MENUS.register("crystallizer_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.CrystallizerMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.SlicerMenu>> SLICER_MENU =
            MENUS.register("slicer_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.SlicerMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.ElectrolyzerMenu>> ELECTROLYZER_MENU =
            MENUS.register("electrolyzer_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.ElectrolyzerMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.DistillationRefineryMenu>> DISTILLATION_REFINERY_MENU =
            MENUS.register("distillation_refinery_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.DistillationRefineryMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));

    public static final DeferredHolder<MenuType<?>, MenuType<com.cosmicchew.terminalmod.menu.NuclearReactorMenu>> NUCLEAR_REACTOR_MENU =
            MENUS.register("nuclear_reactor_menu", () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
                CompoundTag data = extraData.readNbt();
                return new com.cosmicchew.terminalmod.menu.NuclearReactorMenu(containerId, playerInv, data != null ? data : new CompoundTag());
            }));
}
