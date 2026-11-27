package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;

public enum UpgradeType {
    SMELTER("Smelter", "Unlocks Furnace Smelting workstation in the Terminal", ChatFormatting.GOLD),
    BREWING("Brewing Stand", "Unlocks Brewing Stand workstation in the Terminal", ChatFormatting.LIGHT_PURPLE),
    ANVIL("Anvil", "Unlocks Anvil Repair and Renaming workstation in the Terminal", ChatFormatting.BLUE),
    STONECUTTER("Stonecutter", "Unlocks Stonecutter precision cutting workstation in the Terminal", ChatFormatting.GRAY),
    ENCHANTING("Enchanting Table", "Unlocks Enchanting Table workstation in the Terminal", ChatFormatting.AQUA),
    AUTOCRAFTING("Autocrafting", "Enables Automated Recipe Crafting directly from Terminal Storage", ChatFormatting.GREEN),
    CARTOGRAPHY("Cartography Table", "Unlocks Cartography Table map crafting in the Terminal", ChatFormatting.DARK_GREEN),
    MAGNET("Magnet", "Attracts floor items and vacuums them directly into Terminal Storage", ChatFormatting.RED),
    BLOCK_MAGNET("Terminal Block Magnet", "Attracts floor items and vacuums them directly into Terminal Block Storage", ChatFormatting.RED),
    GRINDSTONE("Grindstone", "Unlocks Grindstone Disenchanting and Repair in the Terminal", ChatFormatting.DARK_AQUA),
    SMITHING("Smithing Table", "Unlocks Smithing Table upgrading and trimming in the Terminal", ChatFormatting.DARK_PURPLE);

    private final String displayName;
    private final String description;
    private final ChatFormatting formatting;

    UpgradeType(String displayName, String description, ChatFormatting formatting) {
        this.displayName = displayName;
        this.description = description;
        this.formatting = formatting;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public ChatFormatting getFormatting() {
        return formatting;
    }
}
