package com.cosmicchew.terminalmod.menu;

import com.cosmicchew.terminalmod.item.UpgradeType;

public enum ModuleType {
    NONE(null, "None", ""),
    SMELTER(UpgradeType.SMELTER, "Smelter Module", "🔥"),
    BREWING(UpgradeType.BREWING, "Brewing Stand Module", "⚗️"),
    ANVIL(UpgradeType.ANVIL, "Anvil Module", "🔨"),
    STONECUTTER(UpgradeType.STONECUTTER, "Stonecutter Module", "✂️"),
    ENCHANTING(UpgradeType.ENCHANTING, "Enchanting Table Module", "✨"),
    AUTOCRAFTING(UpgradeType.AUTOCRAFTING, "Autocrafting Module", "⚙️"),
    CARTOGRAPHY(UpgradeType.CARTOGRAPHY, "Cartography Module", "🗺️"),
    GRINDSTONE(UpgradeType.GRINDSTONE, "Grindstone Module", "🪨"),
    SMITHING(UpgradeType.SMITHING, "Smithing Table Module", "⚒️");

    private final UpgradeType requiredUpgrade;
    private final String title;
    private final String iconSymbol;

    ModuleType(UpgradeType requiredUpgrade, String title, String iconSymbol) {
        this.requiredUpgrade = requiredUpgrade;
        this.title = title;
        this.iconSymbol = iconSymbol;
    }

    public UpgradeType getRequiredUpgrade() {
        return requiredUpgrade;
    }

    public String getTitle() {
        return title;
    }

    public String getIconSymbol() {
        return iconSymbol;
    }
}
