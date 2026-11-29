package com.cosmicchew.terminalmod.client.gui;

import com.cosmicchew.terminalmod.init.ModItems;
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
                    "guidebook.terminalmod.chapter.getting_started.title",
                    () -> new ItemStack(ModItems.TERMINAL.get()),
                    List.of(
                            "guidebook.terminalmod.chapter.getting_started.p1",
                            "guidebook.terminalmod.chapter.getting_started.p2",
                            "guidebook.terminalmod.chapter.getting_started.p3",
                            "guidebook.terminalmod.chapter.getting_started.p4"
                    )
            ),
            new GuidebookChapter(
                    "power_cables",
                    "guidebook.terminalmod.chapter.power_cables.title",
                    () -> new ItemStack(ModItems.UNIVERSAL_CABLE_ITEM.get()),
                    List.of(
                            "guidebook.terminalmod.chapter.power_cables.p1",
                            "guidebook.terminalmod.chapter.power_cables.p2",
                            "guidebook.terminalmod.chapter.power_cables.p3",
                            "guidebook.terminalmod.chapter.power_cables.p4"
                    )
            ),
            new GuidebookChapter(
                    "fluid_tanks",
                    "guidebook.terminalmod.chapter.fluid_tanks.title",
                    () -> new ItemStack(ModItems.FLUID_TANK_ITEM.get()),
                    List.of(
                            "guidebook.terminalmod.chapter.fluid_tanks.p1",
                            "guidebook.terminalmod.chapter.fluid_tanks.p2",
                            "guidebook.terminalmod.chapter.fluid_tanks.p3",
                            "guidebook.terminalmod.chapter.fluid_tanks.p4"
                    )
            ),
            new GuidebookChapter(
                    "farm_modules",
                    "guidebook.terminalmod.chapter.farm_modules.title",
                    () -> new ItemStack(ModItems.MODULAR_HARVEST_CARD.get()),
                    List.of(
                            "guidebook.terminalmod.chapter.farm_modules.p1",
                            "guidebook.terminalmod.chapter.farm_modules.p2",
                            "guidebook.terminalmod.chapter.farm_modules.p3",
                            "guidebook.terminalmod.chapter.farm_modules.p4"
                    )
            ),
            new GuidebookChapter(
                    "ranching_modules",
                    "guidebook.terminalmod.chapter.ranching_modules.title",
                    () -> new ItemStack(ModItems.MODULAR_RANCHING_CARD.get()),
                    List.of(
                            "guidebook.terminalmod.chapter.ranching_modules.p1",
                            "guidebook.terminalmod.chapter.ranching_modules.p2",
                            "guidebook.terminalmod.chapter.ranching_modules.p3",
                            "guidebook.terminalmod.chapter.ranching_modules.p4"
                    )
            ),
            new GuidebookChapter(
                    "disk_workbench",
                    "guidebook.terminalmod.chapter.disk_workbench.title",
                    () -> new ItemStack(ModItems.DISK_WORKBENCH.get()),
                    List.of(
                            "guidebook.terminalmod.chapter.disk_workbench.p1",
                            "guidebook.terminalmod.chapter.disk_workbench.p2",
                            "guidebook.terminalmod.chapter.disk_workbench.p3",
                            "guidebook.terminalmod.chapter.disk_workbench.p4"
                    )
            ),
            new GuidebookChapter(
                    "drive_bay",
                    "guidebook.terminalmod.chapter.drive_bay.title",
                    () -> new ItemStack(ModItems.DRIVE_BAY.get()),
                    List.of(
                            "guidebook.terminalmod.chapter.drive_bay.p1",
                            "guidebook.terminalmod.chapter.drive_bay.p2",
                            "guidebook.terminalmod.chapter.drive_bay.p3",
                            "guidebook.terminalmod.chapter.drive_bay.p4"
                    )
            ),
            new GuidebookChapter(
                    "upgrades_controls",
                    "guidebook.terminalmod.chapter.upgrades_controls.title",
                    () -> new ItemStack(ModItems.AUTOCRAFTING_UPGRADE_CARD.get()),
                    List.of(
                            "guidebook.terminalmod.chapter.upgrades_controls.p1",
                            "guidebook.terminalmod.chapter.upgrades_controls.p2",
                            "guidebook.terminalmod.chapter.upgrades_controls.p3",
                            "guidebook.terminalmod.chapter.upgrades_controls.p4"
                    )
            ),
            new GuidebookChapter(
                    "security_access",
                    "guidebook.terminalmod.chapter.security_access.title",
                    () -> new ItemStack(ModItems.ACCESS_CARD.get()),
                    List.of(
                            "guidebook.terminalmod.chapter.security_access.p1",
                            "guidebook.terminalmod.chapter.security_access.p2",
                            "guidebook.terminalmod.chapter.security_access.p3",
                            "guidebook.terminalmod.chapter.security_access.p4"
                    )
            ),
            new GuidebookChapter(
                    "mob_grinding",
                    "guidebook.terminalmod.chapter.mob_grinding.title",
                    () -> new ItemStack(ModItems.MOB_GRIND_MODULE.get()),
                    List.of(
                            "guidebook.terminalmod.chapter.mob_grinding.p1",
                            "guidebook.terminalmod.chapter.mob_grinding.p2",
                            "guidebook.terminalmod.chapter.mob_grinding.p3",
                            "guidebook.terminalmod.chapter.mob_grinding.p4"
                    )
            ),
            new GuidebookChapter(
                    "basic_crusher",
                    "guidebook.terminalmod.chapter.basic_crusher.title",
                    () -> new ItemStack(ModItems.BASIC_CRUSHER_BLOCK_ITEM.get()),
                    List.of(
                            "guidebook.terminalmod.chapter.basic_crusher.p1",
                            "guidebook.terminalmod.chapter.basic_crusher.p2",
                            "guidebook.terminalmod.chapter.basic_crusher.p3",
                            "guidebook.terminalmod.chapter.basic_crusher.p4"
                    )
            ),
            new GuidebookChapter(
                    "induction_crusher",
                    "guidebook.terminalmod.chapter.induction_crusher.title",
                    () -> new ItemStack(ModItems.INDUCTION_CRUSHER_BLOCK_ITEM.get()),
                    List.of(
                            "guidebook.terminalmod.chapter.induction_crusher.p1",
                            "guidebook.terminalmod.chapter.induction_crusher.p2",
                            "guidebook.terminalmod.chapter.induction_crusher.p3",
                            "guidebook.terminalmod.chapter.induction_crusher.p4"
                    )
            ),
            new GuidebookChapter(
                    "recipes",
                    "guidebook.terminalmod.chapter.recipes.title",
                    () -> new ItemStack(Items.CRAFTING_TABLE),
                    List.of(
                            "guidebook.terminalmod.chapter.recipes.p1",
                            "guidebook.terminalmod.chapter.recipes.p2"
                    )
            )
    );
}
