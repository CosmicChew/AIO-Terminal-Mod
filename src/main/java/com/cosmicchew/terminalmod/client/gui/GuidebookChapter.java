package com.cosmicchew.terminalmod.client.gui;

import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.block.MachineType;
import com.cosmicchew.terminalmod.init.ModItems;
import com.cosmicchew.terminalmod.item.DrillTier;
import com.cosmicchew.terminalmod.material.HammerTier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.List;
import java.util.function.Supplier;

@OnlyIn(Dist.CLIENT)
public record GuidebookChapter(
        String id,
        String titleKey,
        Supplier<ItemStack> iconSupplier,
        List<String> contentKeys
) {
    public Component getTitle() {
        return Component.translatable(titleKey);
    }

    public ItemStack getIcon() {
        return iconSupplier.get();
    }

    public static final List<GuidebookChapter> CHAPTERS = List.of(
            new GuidebookChapter(
                    "getting_started",
                    "guidebook.aioterminalmod.chapter.getting_started.title",
                    () -> new ItemStack(ModItems.TERMINAL.get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.getting_started.p1",
                            "guidebook.aioterminalmod.chapter.getting_started.p2",
                            "guidebook.aioterminalmod.chapter.getting_started.p3",
                            "guidebook.aioterminalmod.chapter.getting_started.p4"
                    )
            ),
            new GuidebookChapter(
                    "power_cables",
                    "guidebook.aioterminalmod.chapter.power_cables.title",
                    () -> new ItemStack(ModItems.UNIVERSAL_CABLE_ITEM.get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.power_cables.p1",
                            "guidebook.aioterminalmod.chapter.power_cables.p2",
                            "guidebook.aioterminalmod.chapter.power_cables.p3",
                            "guidebook.aioterminalmod.chapter.power_cables.p4"
                    )
            ),
            new GuidebookChapter(
                    "fluid_tanks",
                    "guidebook.aioterminalmod.chapter.fluid_tanks.title",
                    () -> new ItemStack(ModItems.FLUID_TANK_ITEM.get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.fluid_tanks.p1",
                            "guidebook.aioterminalmod.chapter.fluid_tanks.p2",
                            "guidebook.aioterminalmod.chapter.fluid_tanks.p3",
                            "guidebook.aioterminalmod.chapter.fluid_tanks.p4"
                    )
            ),
            new GuidebookChapter(
                    "farm_modules",
                    "guidebook.aioterminalmod.chapter.farm_modules.title",
                    () -> new ItemStack(ModItems.MODULAR_HARVEST_CARD.get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.farm_modules.p1",
                            "guidebook.aioterminalmod.chapter.farm_modules.p2",
                            "guidebook.aioterminalmod.chapter.farm_modules.p3",
                            "guidebook.aioterminalmod.chapter.farm_modules.p4"
                    )
            ),
            new GuidebookChapter(
                    "ranching_modules",
                    "guidebook.aioterminalmod.chapter.ranching_modules.title",
                    () -> new ItemStack(ModItems.MODULAR_RANCHING_CARD.get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.ranching_modules.p1",
                            "guidebook.aioterminalmod.chapter.ranching_modules.p2",
                            "guidebook.aioterminalmod.chapter.ranching_modules.p3",
                            "guidebook.aioterminalmod.chapter.ranching_modules.p4"
                    )
            ),
            new GuidebookChapter(
                    "disk_workbench",
                    "guidebook.aioterminalmod.chapter.disk_workbench.title",
                    () -> new ItemStack(ModItems.DISK_WORKBENCH.get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.disk_workbench.p1",
                            "guidebook.aioterminalmod.chapter.disk_workbench.p2",
                            "guidebook.aioterminalmod.chapter.disk_workbench.p3",
                            "guidebook.aioterminalmod.chapter.disk_workbench.p4"
                    )
            ),
            new GuidebookChapter(
                    "drive_bay",
                    "guidebook.aioterminalmod.chapter.drive_bay.title",
                    () -> new ItemStack(ModItems.DRIVE_BAY.get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.drive_bay.p1",
                            "guidebook.aioterminalmod.chapter.drive_bay.p2",
                            "guidebook.aioterminalmod.chapter.drive_bay.p3",
                            "guidebook.aioterminalmod.chapter.drive_bay.p4"
                    )
            ),
            new GuidebookChapter(
                    "upgrades_controls",
                    "guidebook.aioterminalmod.chapter.upgrades_controls.title",
                    () -> new ItemStack(ModItems.AUTOCRAFTING_UPGRADE_CARD.get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.upgrades_controls.p1",
                            "guidebook.aioterminalmod.chapter.upgrades_controls.p2",
                            "guidebook.aioterminalmod.chapter.upgrades_controls.p3",
                            "guidebook.aioterminalmod.chapter.upgrades_controls.p4"
                    )
            ),
            new GuidebookChapter(
                    "security_access",
                    "guidebook.aioterminalmod.chapter.security_access.title",
                    () -> new ItemStack(ModItems.ACCESS_CARD.get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.security_access.p1",
                            "guidebook.aioterminalmod.chapter.security_access.p2",
                            "guidebook.aioterminalmod.chapter.security_access.p3",
                            "guidebook.aioterminalmod.chapter.security_access.p4"
                    )
            ),
            new GuidebookChapter(
                    "mob_grinding",
                    "guidebook.aioterminalmod.chapter.mob_grinding.title",
                    () -> new ItemStack(ModItems.MOB_GRIND_MODULE.get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.mob_grinding.p1",
                            "guidebook.aioterminalmod.chapter.mob_grinding.p2",
                            "guidebook.aioterminalmod.chapter.mob_grinding.p3",
                            "guidebook.aioterminalmod.chapter.mob_grinding.p4"
                    )
            ),
            new GuidebookChapter(
                    "basic_crusher",
                    "guidebook.aioterminalmod.chapter.basic_crusher.title",
                    () -> new ItemStack(ModItems.BASIC_CRUSHER_BLOCK_ITEM.get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.basic_crusher.p1",
                            "guidebook.aioterminalmod.chapter.basic_crusher.p2",
                            "guidebook.aioterminalmod.chapter.basic_crusher.p3",
                            "guidebook.aioterminalmod.chapter.basic_crusher.p4"
                    )
            ),
            new GuidebookChapter(
                    "induction_crusher",
                    "guidebook.aioterminalmod.chapter.induction_crusher.title",
                    () -> new ItemStack(ModItems.INDUCTION_CRUSHER_BLOCK_ITEM.get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.induction_crusher.p1",
                            "guidebook.aioterminalmod.chapter.induction_crusher.p2",
                            "guidebook.aioterminalmod.chapter.induction_crusher.p3",
                            "guidebook.aioterminalmod.chapter.induction_crusher.p4"
                    )
            ),
            new GuidebookChapter(
                    "materials_ores",
                    "guidebook.aioterminalmod.chapter.materials_ores.title",
                    () -> new ItemStack(ModItems.HAMMERS.get(HammerTier.STEEL).get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.materials_ores.p1",
                            "guidebook.aioterminalmod.chapter.materials_ores.p2",
                            "guidebook.aioterminalmod.chapter.materials_ores.p3",
                            "guidebook.aioterminalmod.chapter.materials_ores.p4"
                    )
            ),
            new GuidebookChapter(
                    "tiered_machines",
                    "guidebook.aioterminalmod.chapter.tiered_machines.title",
                    () -> new ItemStack(ModItems.TIERED_MACHINE_ITEMS.get(MachineType.ALLOY_SMELTER).get(MachineTier.BASIC).get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.tiered_machines.p1",
                            "guidebook.aioterminalmod.chapter.tiered_machines.p2",
                            "guidebook.aioterminalmod.chapter.tiered_machines.p3",
                            "guidebook.aioterminalmod.chapter.tiered_machines.p4"
                    )
            ),
            new GuidebookChapter(
                    "pickaxe_to_drill",
                    "guidebook.aioterminalmod.chapter.pickaxe_to_drill.title",
                    () -> new ItemStack(ModItems.MINING_DRILLS.get(DrillTier.TITANIUM).get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.pickaxe_to_drill.p1",
                            "guidebook.aioterminalmod.chapter.pickaxe_to_drill.p2",
                            "guidebook.aioterminalmod.chapter.pickaxe_to_drill.p3",
                            "guidebook.aioterminalmod.chapter.pickaxe_to_drill.p4"
                    )
            ),
            new GuidebookChapter(
                    "power_charging",
                    "guidebook.aioterminalmod.chapter.power_charging.title",
                    () -> new ItemStack(ModItems.NUCLEAR_REACTOR_ITEMS.get(MachineTier.BASIC).get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.power_charging.p1",
                            "guidebook.aioterminalmod.chapter.power_charging.p2",
                            "guidebook.aioterminalmod.chapter.power_charging.p3",
                            "guidebook.aioterminalmod.chapter.power_charging.p4"
                    )
            ),
            new GuidebookChapter(
                    "nuclear_reprocessing",
                    "guidebook.aioterminalmod.chapter.nuclear_reprocessing.title",
                    () -> new ItemStack(ModItems.MOX_FUEL_ROD.get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.nuclear_reprocessing.p1",
                            "guidebook.aioterminalmod.chapter.nuclear_reprocessing.p2"
                    )
            ),
            new GuidebookChapter(
                    "nuclear_enrichment",
                    "guidebook.aioterminalmod.chapter.nuclear_enrichment.title",
                    () -> new ItemStack(ModItems.ENRICHED_URANIUM_PELLET.get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.nuclear_enrichment.p1",
                            "guidebook.aioterminalmod.chapter.nuclear_enrichment.p2"
                    )
            ),
            new GuidebookChapter(
                    "steam_turbine",
                    "guidebook.aioterminalmod.chapter.steam_turbine.title",
                    () -> new ItemStack(ModItems.STEAM_TURBINE_CONTROLLER_ITEM.get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.steam_turbine.p1",
                            "guidebook.aioterminalmod.chapter.steam_turbine.p2"
                    )
            ),
            new GuidebookChapter(
                    "fluid_steam_pipes",
                    "guidebook.aioterminalmod.chapter.fluid_steam_pipes.title",
                    () -> new ItemStack(ModItems.PRESSURIZED_STEAM_PIPE_ITEM.get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.fluid_steam_pipes.p1",
                            "guidebook.aioterminalmod.chapter.fluid_steam_pipes.p2"
                    )
            ),
            new GuidebookChapter(
                    "radiation_shielding",
                    "guidebook.aioterminalmod.chapter.radiation_shielding.title",
                    () -> new ItemStack(ModItems.GEIGER_COUNTER.get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.radiation_shielding.p1",
                            "guidebook.aioterminalmod.chapter.radiation_shielding.p2"
                    )
            ),
            new GuidebookChapter(
                    "aio_mek_suit",
                    "guidebook.aioterminalmod.chapter.aio_mek_suit.title",
                    () -> new ItemStack(ModItems.AIO_MEK_CHESTPLATE.get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.aio_mek_suit.p1",
                            "guidebook.aioterminalmod.chapter.aio_mek_suit.p2",
                            "guidebook.aioterminalmod.chapter.aio_mek_suit.p3",
                            "guidebook.aioterminalmod.chapter.aio_mek_suit.p4",
                            "guidebook.aioterminalmod.chapter.aio_mek_suit.p5",
                            "guidebook.aioterminalmod.chapter.aio_mek_suit.p6"
                    )
            ),
            new GuidebookChapter(
                    "aio_mek_sword",
                    "guidebook.aioterminalmod.chapter.aio_mek_sword.title",
                    () -> new ItemStack(ModItems.AIO_MEK_SWORD.get()),
                    List.of(
                            "guidebook.aioterminalmod.chapter.aio_mek_sword.p1",
                            "guidebook.aioterminalmod.chapter.aio_mek_sword.p2",
                            "guidebook.aioterminalmod.chapter.aio_mek_sword.p3"
                    )
            ),
            new GuidebookChapter(
                    "recipes",
                    "guidebook.aioterminalmod.chapter.recipes.title",
                    () -> new ItemStack(Items.CRAFTING_TABLE),
                    List.of(
                            "guidebook.aioterminalmod.chapter.recipes.p1",
                            "guidebook.aioterminalmod.chapter.recipes.p2"
                    )
            )
        ,
        new GuidebookChapter(
                "multiblock_structure_index",
                "guidebook.aioterminalmod.chapter.multiblock_structure_index.title",
                () -> new ItemStack(ModItems.REACTOR_PORT_ITEM.get()),
                List.of(
                        "guidebook.aioterminalmod.chapter.multiblock_structure_index.p1",
                        "guidebook.aioterminalmod.chapter.multiblock_structure_index.p2",
                        "guidebook.aioterminalmod.chapter.multiblock_structure_index.p3",
                        "guidebook.aioterminalmod.chapter.multiblock_structure_index.p4"
                )
        )
        ,
        new GuidebookChapter(
                "power_bank_multiblock",
                "guidebook.aioterminalmod.chapter.power_bank_multiblock.title",
                () -> new ItemStack(ModItems.POWER_BANK_PORT_ITEM.get()),
                List.of(
                        "guidebook.aioterminalmod.chapter.power_bank_multiblock.p1",
                        "guidebook.aioterminalmod.chapter.power_bank_multiblock.p2",
                        "guidebook.aioterminalmod.chapter.power_bank_multiblock.p3",
                        "guidebook.aioterminalmod.chapter.power_bank_multiblock.p4"
                )
        ),
        new GuidebookChapter(
                "aio_constructor_robot",
                "guidebook.aioterminalmod.chapter.aio_constructor_robot.title",
                () -> new ItemStack(ModItems.AIO_CONSTRUCTOR_ROBOT.get()),
                List.of(
                        "guidebook.aioterminalmod.chapter.aio_constructor_robot.p1",
                        "guidebook.aioterminalmod.chapter.aio_constructor_robot.p2",
                        "guidebook.aioterminalmod.chapter.aio_constructor_robot.p3",
                        "guidebook.aioterminalmod.chapter.aio_constructor_robot.p4"
                )
        ),
        new GuidebookChapter(
                "aio_blueprint_table",
                "guidebook.aioterminalmod.chapter.aio_blueprint_table.title",
                () -> new ItemStack(ModItems.AIO_BLUEPRINT_TABLE_ITEM.get()),
                List.of(
                        "guidebook.aioterminalmod.chapter.aio_blueprint_table.p1",
                        "guidebook.aioterminalmod.chapter.aio_blueprint_table.p2",
                        "guidebook.aioterminalmod.chapter.aio_blueprint_table.p3",
                        "guidebook.aioterminalmod.chapter.aio_blueprint_table.p4"
                )
        ),
        new GuidebookChapter(
                "v109_power_banks",
                "guidebook.aioterminalmod.chapter.v109_power_banks.title",
                () -> new ItemStack(ModItems.TUNGSTEN_GRID_BANK_ITEM.get()),
                List.of(
                        "guidebook.aioterminalmod.chapter.v109_power_banks.p1",
                        "guidebook.aioterminalmod.chapter.v109_power_banks.p2",
                        "guidebook.aioterminalmod.chapter.v109_power_banks.p3",
                        "guidebook.aioterminalmod.chapter.v109_power_banks.p4"
                )
        ),
        new GuidebookChapter(
                "seismic_engineering",
                "guidebook.aioterminalmod.chapter.seismic_engineering.title",
                () -> new ItemStack(ModItems.SEISMIC_THUMPER_ITEM.get()),
                List.of(
                        "guidebook.aioterminalmod.chapter.seismic_engineering.p1",
                        "guidebook.aioterminalmod.chapter.seismic_engineering.p2",
                        "guidebook.aioterminalmod.chapter.seismic_engineering.p3",
                        "guidebook.aioterminalmod.chapter.seismic_engineering.p4"
                )
        ),
        new GuidebookChapter(
                "mass_driver",
                "guidebook.aioterminalmod.chapter.mass_driver.title",
                () -> new ItemStack(ModItems.MASS_DRIVER_LAUNCHER_ITEM.get()),
                List.of(
                        "guidebook.aioterminalmod.chapter.mass_driver.p1",
                        "guidebook.aioterminalmod.chapter.mass_driver.p2",
                        "guidebook.aioterminalmod.chapter.mass_driver.p3",
                        "guidebook.aioterminalmod.chapter.mass_driver.p4"
                )
        ),
        new GuidebookChapter(
                "lightning_spire",
                "guidebook.aioterminalmod.chapter.lightning_spire.title",
                () -> new ItemStack(ModItems.IONOSPHERIC_LIGHTNING_SPIRE_ITEM.get()),
                List.of(
                        "guidebook.aioterminalmod.chapter.lightning_spire.p1",
                        "guidebook.aioterminalmod.chapter.lightning_spire.p2",
                        "guidebook.aioterminalmod.chapter.lightning_spire.p3",
                        "guidebook.aioterminalmod.chapter.lightning_spire.p4"
                )
        ),
        new GuidebookChapter(
                "holographic_pylon",
                "guidebook.aioterminalmod.chapter.holographic_pylon.title",
                () -> new ItemStack(ModItems.HOLOGRAPHIC_PROJECTOR_PYLON_ITEM.get()),
                List.of(
                        "guidebook.aioterminalmod.chapter.holographic_pylon.p1",
                        "guidebook.aioterminalmod.chapter.holographic_pylon.p2",
                        "guidebook.aioterminalmod.chapter.holographic_pylon.p3",
                        "guidebook.aioterminalmod.chapter.holographic_pylon.p4"
                )
        ),
        new GuidebookChapter(
                "security_drone",
                "guidebook.aioterminalmod.chapter.security_drone.title",
                () -> new ItemStack(ModItems.AIO_SECURITY_DRONE.get()),
                List.of(
                        "guidebook.aioterminalmod.chapter.security_drone.p1",
                        "guidebook.aioterminalmod.chapter.security_drone.p2",
                        "guidebook.aioterminalmod.chapter.security_drone.p3",
                        "guidebook.aioterminalmod.chapter.security_drone.p4"
                )
        ),
        new GuidebookChapter(
                "aio_orbital_space_elevator",
                "guidebook.aioterminalmod.chapter.aio_orbital_space_elevator.title",
                () -> new ItemStack(ModItems.AIO_ORBITAL_SPACE_ELEVATOR_CONTROLLER_ITEM.get()),
                List.of(
                        "guidebook.aioterminalmod.chapter.aio_orbital_space_elevator.p1",
                        "guidebook.aioterminalmod.chapter.aio_orbital_space_elevator.p2",
                        "guidebook.aioterminalmod.chapter.aio_orbital_space_elevator.p3",
                        "guidebook.aioterminalmod.chapter.aio_orbital_space_elevator.p4"
                )
        ),
        new GuidebookChapter(
                "aio_orbital_missions",
                "guidebook.aioterminalmod.chapter.aio_orbital_missions.title",
                () -> new ItemStack(ModItems.AIO_HELIUM_3_CANISTER.get()),
                List.of(
                        "guidebook.aioterminalmod.chapter.aio_orbital_missions.p1",
                        "guidebook.aioterminalmod.chapter.aio_orbital_missions.p2",
                        "guidebook.aioterminalmod.chapter.aio_orbital_missions.p3",
                        "guidebook.aioterminalmod.chapter.aio_orbital_missions.p4"
                )
        ),
        new GuidebookChapter(
                "mek_followers",
                "guidebook.aioterminalmod.chapter.mek_followers.title",
                () -> new ItemStack(ModItems.MEK_FOLLOWER_CHASSIS.get()),
                List.of(
                        "guidebook.aioterminalmod.chapter.mek_followers.p1",
                        "guidebook.aioterminalmod.chapter.mek_followers.p2",
                        "guidebook.aioterminalmod.chapter.mek_followers.p3",
                        "guidebook.aioterminalmod.chapter.mek_followers.p4",
                        "guidebook.aioterminalmod.chapter.mek_followers.p5",
                        "guidebook.aioterminalmod.chapter.mek_followers.p6",
                        "guidebook.aioterminalmod.chapter.mek_followers.p7",
                        "guidebook.aioterminalmod.chapter.mek_followers.p8"
                )
        ),
        new GuidebookChapter(
                "tactical_bodycam",
                "guidebook.aioterminalmod.chapter.tactical_bodycam.title",
                () -> new ItemStack(ModItems.TACTICAL_BODYCAM_CHIP.get()),
                List.of(
                        "guidebook.aioterminalmod.chapter.tactical_bodycam.p1",
                        "guidebook.aioterminalmod.chapter.tactical_bodycam.p2",
                        "guidebook.aioterminalmod.chapter.tactical_bodycam.p3",
                        "guidebook.aioterminalmod.chapter.tactical_bodycam.p4",
                        "guidebook.aioterminalmod.chapter.tactical_bodycam.p5"
                )
        ),
        new GuidebookChapter(
                "tactical_tablet",
                "guidebook.aioterminalmod.chapter.tactical_tablet.title",
                () -> new ItemStack(ModItems.TACTICAL_TABLET.get()),
                List.of(
                        "guidebook.aioterminalmod.chapter.tactical_tablet.p1",
                        "guidebook.aioterminalmod.chapter.tactical_tablet.p2",
                        "guidebook.aioterminalmod.chapter.tactical_tablet.p3",
                        "guidebook.aioterminalmod.chapter.tactical_tablet.p4"
                )
        )
    );
}
