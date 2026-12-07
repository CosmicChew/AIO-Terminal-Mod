package com.cosmicchew.terminalmod.material;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

/**
 * Tool / Drill harvest tier tag ladder for ores and metal blocks.
 */
public enum HarvestTier {
    STONE("minecraft", "needs_stone_tool"),
    IRON("minecraft", "needs_iron_tool"),
    DIAMOND("minecraft", "needs_diamond_tool"),
    NETHERITE("aioterminalmod", "needs_netherite_tool"),
    TITANIUM_DRILL("aioterminalmod", "needs_titanium_drill"),
    TUNGSTEN_DRILL("aioterminalmod", "needs_tungsten_drill"),
    DIAMOND_DRILL("aioterminalmod", "needs_diamond_drill");

    private final String namespace;
    private final String path;
    private final TagKey<Block> blockTag;

    HarvestTier(String namespace, String path) {
        this.namespace = namespace;
        this.path = path;
        this.blockTag = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(namespace, path));
    }

    public String getNamespace() {
        return namespace;
    }

    public String getPath() {
        return path;
    }

    public String getTagString() {
        return namespace + ":" + path;
    }

    public TagKey<Block> getBlockTag() {
        return blockTag;
    }
}
