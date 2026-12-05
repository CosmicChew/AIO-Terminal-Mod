package com.cosmicchew.terminalmod.init;

import com.cosmicchew.terminalmod.TerminalMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;

/**
 * Central tag definitions for harvest gating (Pickaxe-to-Drill ladder),
 * tiered hammers, and NeoForge common (c:) conventions.
 */
public final class ModTags {
    private ModTags() {}

    public static final class Blocks {
        private Blocks() {}

        public static final TagKey<Block> NEEDS_NETHERITE_TOOL = modBlockTag("needs_netherite_tool");
        public static final TagKey<Block> NEEDS_TITANIUM_DRILL = modBlockTag("needs_titanium_drill");
        public static final TagKey<Block> NEEDS_TUNGSTEN_DRILL = modBlockTag("needs_tungsten_drill");
        public static final TagKey<Block> NEEDS_DIAMOND_DRILL = modBlockTag("needs_diamond_drill");

        public static final TagKey<Block> INCORRECT_FOR_TITANIUM_DRILL = modBlockTag("incorrect_for_titanium_drill");
        public static final TagKey<Block> INCORRECT_FOR_TUNGSTEN_DRILL = modBlockTag("incorrect_for_tungsten_drill");
        public static final TagKey<Block> INCORRECT_FOR_DIAMOND_DRILL = modBlockTag("incorrect_for_diamond_drill");

        public static TagKey<Block> modBlockTag(String path) {
            return TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(TerminalMod.MODID, path));
        }

        public static TagKey<Block> commonBlockTag(String path) {
            return TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("c", path));
        }
    }

    public static final class Items {
        private Items() {}

        public static final TagKey<Item> HAMMERS_TIER_1 = modItemTag("hammers/tier_1");
        public static final TagKey<Item> HAMMERS_TIER_2 = modItemTag("hammers/tier_2");
        public static final TagKey<Item> HAMMERS_TIER_3 = modItemTag("hammers/tier_3");
        public static final TagKey<Item> HAMMERS_TIER_4 = modItemTag("hammers/tier_4");

        public static final TagKey<Item> COMMON_HAMMERS = commonItemTag("tools/hammers");
        public static final TagKey<Item> COMMON_PLATES = commonItemTag("plates");

        public static TagKey<Item> modItemTag(String path) {
            return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(TerminalMod.MODID, path));
        }

        public static TagKey<Item> commonItemTag(String path) {
            return TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", path));
        }
    }

    public static final class Fluids {
        private Fluids() {}

        public static TagKey<Fluid> commonFluidTag(String path) {
            return TagKey.create(Registries.FLUID, Identifier.fromNamespaceAndPath("c", path));
        }
    }
}
