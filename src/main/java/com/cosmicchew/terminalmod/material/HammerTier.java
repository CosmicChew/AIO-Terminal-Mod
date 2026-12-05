package com.cosmicchew.terminalmod.material;

import com.cosmicchew.terminalmod.TerminalMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * Tiered durability Hammers used for early-to-late ingot-to-plate crafting.
 */
public enum HammerTier {
    IRON("iron_hammer", "Iron Hammer", 1, 250, 0xFFD8DCE2),
    STEEL("steel_hammer", "Steel Hammer", 2, 750, 0xFF6B737E),
    TITANIUM("titanium_hammer", "Titanium Hammer", 3, 2000, 0xFFB8C6D8),
    TUNGSTEN_CARBIDE("tungsten_carbide_hammer", "Tungsten Carbide Hammer", 4, 5000, 0xFF3A3F4A);

    private final String id;
    private final String displayName;
    private final int tierLevel;
    private final int durability;
    private final int color;
    private final TagKey<Item> minimumTierTag;

    HammerTier(String id, String displayName, int tierLevel, int durability, int color) {
        this.id = id;
        this.displayName = displayName;
        this.tierLevel = tierLevel;
        this.durability = durability;
        this.color = color;
        this.minimumTierTag = TagKey.create(
                Registries.ITEM,
                Identifier.fromNamespaceAndPath(TerminalMod.MODID, "hammers/tier_" + tierLevel)
        );
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getTierLevel() {
        return tierLevel;
    }

    public int getDurability() {
        return durability;
    }

    public int getColor() {
        return color;
    }

    public TagKey<Item> getMinimumTierTag() {
        return minimumTierTag;
    }

    public boolean canHammer(HammerTier requiredTier) {
        return this.tierLevel >= requiredTier.tierLevel;
    }
}
