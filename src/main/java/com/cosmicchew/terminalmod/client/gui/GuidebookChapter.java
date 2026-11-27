package com.cosmicchew.terminalmod.client.gui;

import com.cosmicchew.terminalmod.init.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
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
                    "upgrades_controls",
                    "guidebook.terminalmod.chapter.upgrades_controls.title",
                    () -> new ItemStack(ModItems.AUTOCRAFTING_UPGRADE_CARD.get()),
                    List.of(
                            "guidebook.terminalmod.chapter.upgrades_controls.p1",
                            "guidebook.terminalmod.chapter.upgrades_controls.p2",
                            "guidebook.terminalmod.chapter.upgrades_controls.p3",
                            "guidebook.terminalmod.chapter.upgrades_controls.p4"
                    )
            )
    );
}
