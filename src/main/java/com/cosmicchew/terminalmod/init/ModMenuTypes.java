package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import com.cosmicchew.terminalmod.menu.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModMenuTypes {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, TerminalMod.MODID);

    @FunctionalInterface
    private interface MenuFactory<T extends AbstractContainerMenu> {
        T create(int containerId, Inventory playerInv, CompoundTag data);
    }

    private static <T extends AbstractContainerMenu> DeferredHolder<MenuType<?>, MenuType<T>> registerMenu(
            String name,
            MenuFactory<T> factory
    ) {
        return MENUS.register(name, () -> IMenuTypeExtension.create((containerId, playerInv, extraData) -> {
            CompoundTag data = (extraData != null && extraData.readableBytes() > 0) ? extraData.readNbt() : null;
            return factory.create(containerId, playerInv, data != null ? data : new CompoundTag());
        }));
    }

    public static final DeferredHolder<MenuType<?>, MenuType<TerminalMenu>> TERMINAL_MENU =
            registerMenu("terminal_menu", TerminalMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<HandheldTerminalMenu>> HANDHELD_TERMINAL_MENU =
            registerMenu("handheld_terminal_menu", HandheldTerminalMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<MekSuitTerminalMenu>> MEK_SUIT_TERMINAL_MENU =
            registerMenu("mek_suit_terminal_menu", MekSuitTerminalMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<ItemPipeMenu>> ITEM_PIPE_MENU =
            registerMenu("item_pipe_menu", ItemPipeMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<FluidPipeMenu>> FLUID_PIPE_MENU =
            registerMenu("fluid_pipe_menu", FluidPipeMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<SolidGeneratorMenu>> SOLID_GENERATOR_MENU =
            registerMenu("solid_generator_menu", SolidGeneratorMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<FluidGeneratorMenu>> FLUID_GENERATOR_MENU =
            registerMenu("fluid_generator_menu", FluidGeneratorMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<UniversalCableMenu>> UNIVERSAL_CABLE_MENU =
            registerMenu("universal_cable_menu", UniversalCableMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<EnergyCellMenu>> ENERGY_CELL_MENU =
            registerMenu("energy_cell_menu", EnergyCellMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<DiskWorkbenchMenu>> DISK_WORKBENCH_MENU =
            registerMenu("disk_workbench_menu", DiskWorkbenchMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<AioWorkbenchMenu>> AIO_WORKBENCH_MENU =
            registerMenu("aio_workbench_menu", AioWorkbenchMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<DriveBayMenu>> DRIVE_BAY_MENU =
            registerMenu("drive_bay_menu", DriveBayMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<EssenceChamberMenu>> ESSENCE_CHAMBER_MENU =
            registerMenu("essence_chamber_menu", EssenceChamberMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<CompressionMachineMenu>> COMPRESSION_MACHINE_MENU =
            registerMenu("compression_machine_menu", CompressionMachineMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<BasicCrusherMenu>> BASIC_CRUSHER_MENU =
            registerMenu("basic_crusher_menu", BasicCrusherMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<InductionCrusherMenu>> INDUCTION_CRUSHER_MENU =
            registerMenu("induction_crusher_menu", InductionCrusherMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<AlloySmelterMenu>> ALLOY_SMELTER_MENU =
            registerMenu("alloy_smelter_menu", AlloySmelterMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<LiquidMixerMenu>> LIQUID_MIXER_MENU =
            registerMenu("liquid_mixer_menu", LiquidMixerMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<CentrifugeMenu>> CENTRIFUGE_MENU =
            registerMenu("centrifuge_menu", CentrifugeMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<CrystallizerMenu>> CRYSTALLIZER_MENU =
            registerMenu("crystallizer_menu", CrystallizerMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<SlicerMenu>> SLICER_MENU =
            registerMenu("slicer_menu", SlicerMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<ElectrolyzerMenu>> ELECTROLYZER_MENU =
            registerMenu("electrolyzer_menu", ElectrolyzerMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<DistillationRefineryMenu>> DISTILLATION_REFINERY_MENU =
            registerMenu("distillation_refinery_menu", DistillationRefineryMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<NuclearReactorMenu>> NUCLEAR_REACTOR_MENU =
            registerMenu("nuclear_reactor_menu", NuclearReactorMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<SteamTurbineMenu>> STEAM_TURBINE_MENU =
            registerMenu("steam_turbine_menu", SteamTurbineMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<SpentFuelCaskMenu>> SPENT_FUEL_CASK_MENU =
            registerMenu("spent_fuel_cask_menu", SpentFuelCaskMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<RoboticConstructorMenu>> ROBOTIC_CONSTRUCTOR_MENU =
            registerMenu("robotic_constructor_menu", RoboticConstructorMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<ConstructorRobotMenu>> ROBOT_MENU =
            registerMenu("constructor_robot_menu", ConstructorRobotMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<SeismicThumperMenu>> SEISMIC_THUMPER_MENU =
            registerMenu("seismic_thumper_menu", SeismicThumperMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<DirectionalCoreDrillMenu>> DIRECTIONAL_CORE_DRILL_MENU =
            registerMenu("directional_core_drill_menu", DirectionalCoreDrillMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<MassDriverLauncherMenu>> MASS_DRIVER_LAUNCHER_MENU =
            registerMenu("mass_driver_launcher_menu", MassDriverLauncherMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<MassDriverCatcherMenu>> MASS_DRIVER_CATCHER_MENU =
            registerMenu("mass_driver_catcher_menu", MassDriverCatcherMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<HolographicProjectorPylonMenu>> HOLOGRAPHIC_PYLON_MENU =
            registerMenu("holographic_pylon_menu", HolographicProjectorPylonMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<SecurityDroneMenu>> SECURITY_DRONE_MENU =
            registerMenu("security_drone_menu", SecurityDroneMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<AioSpaceElevatorMenu>> SPACE_ELEVATOR_MENU =
            registerMenu("space_elevator_menu", AioSpaceElevatorMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<AioBlueprintTableMenu>> AIO_BLUEPRINT_TABLE_MENU =
            registerMenu("aio_blueprint_table_menu", AioBlueprintTableMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<MekFollowerMenu>> MEK_FOLLOWER_MENU =
            registerMenu("mek_follower_menu", MekFollowerMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<AioCommandTabletMenu>> AIO_COMMAND_TABLET_MENU =
            registerMenu("aio_command_tablet_menu", AioCommandTabletMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<AioTacticalTableMenu>> AIO_TACTICAL_TABLE_MENU =
            registerMenu("aio_tactical_table_menu", AioTacticalTableMenu::new);

    public static final DeferredHolder<MenuType<?>, MenuType<TacticalTabletMenu>> TACTICAL_TABLET_MENU =
            registerMenu("tactical_tablet_menu", TacticalTabletMenu::new);
}
