package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

/**
 * Modular sword enchantment chips installable into the {@link AioMekSwordItem}
 * via the AIO Workbench up to each enchantment's vanilla maximum level.
 */
public enum SwordEnchantModule {
    SHARPNESS(
            "sharpness_module_chip",
            "Sharpness",
            "Sharpness Module Chip",
            "Increases melee & Razor Slash damage (+1.25 / level, up to V). Mutually exclusive with Smite & Bane.",
            5,
            0xFFE2E8F0,
            ChatFormatting.WHITE,
            () -> ModItems.SHARPNESS_MODULE_CHIP.get(),
            Enchantments.SHARPNESS
    ),
    SMITE(
            "smite_module_chip",
            "Smite",
            "Smite Module Chip",
            "Deals bonus damage to Undead mobs (+2.5 / level, up to V). Mutually exclusive with Sharpness & Bane.",
            5,
            0xFFFACC15,
            ChatFormatting.YELLOW,
            () -> ModItems.SMITE_MODULE_CHIP.get(),
            Enchantments.SMITE
    ),
    BANE_OF_ARTHROPODS(
            "bane_of_arthropods_module_chip",
            "Bane",
            "Bane of Arthropods Module Chip",
            "Deals bonus damage to Arthropods (+2.5 / level, up to V). Mutually exclusive with Sharpness & Smite.",
            5,
            0xFFA855F7,
            ChatFormatting.LIGHT_PURPLE,
            () -> ModItems.BANE_OF_ARTHROPODS_MODULE_CHIP.get(),
            Enchantments.BANE_OF_ARTHROPODS
    ),
    KNOCKBACK(
            "knockback_module_chip",
            "Knockback",
            "Knockback Module Chip",
            "Increases knockback distance on melee & Razor Slash hits (up to II).",
            2,
            0xFF38BDF8,
            ChatFormatting.AQUA,
            () -> ModItems.KNOCKBACK_MODULE_CHIP.get(),
            Enchantments.KNOCKBACK
    ),
    FIRE_ASPECT(
            "fire_aspect_module_chip",
            "Fire Aspect",
            "Fire Aspect Module Chip",
            "Ignites targets on melee & Razor Slash hits (4s / level, up to II).",
            2,
            0xFFFF5722,
            ChatFormatting.RED,
            () -> ModItems.FIRE_ASPECT_MODULE_CHIP.get(),
            Enchantments.FIRE_ASPECT
    ),
    LOOTING(
            "looting_module_chip",
            "Looting",
            "Looting Module Chip",
            "Increases mob loot drops & rare drop chances (up to III).",
            3,
            0xFF2ECC71,
            ChatFormatting.GREEN,
            () -> ModItems.LOOTING_MODULE_CHIP.get(),
            Enchantments.LOOTING
    ),
    SWEEPING_EDGE(
            "sweeping_edge_module_chip",
            "Sweeping",
            "Sweeping Edge Module Chip",
            "Boosts melee sweeping attack damage ratio (up to III).",
            3,
            0xFF00E5FF,
            ChatFormatting.AQUA,
            () -> ModItems.SWEEPING_EDGE_MODULE_CHIP.get(),
            Enchantments.SWEEPING_EDGE
    );

    public static final List<SwordEnchantModule> ALL = List.of(values());

    private final String itemId;
    private final String shortName;
    private final String displayName;
    private final String description;
    private final int maxLevel;
    private final int accentColor;
    private final ChatFormatting chatColor;
    private final Supplier<Item> itemSupplier;
    private final ResourceKey<Enchantment> enchantmentKey;

    SwordEnchantModule(
            String itemId,
            String shortName,
            String displayName,
            String description,
            int maxLevel,
            int accentColor,
            ChatFormatting chatColor,
            Supplier<Item> itemSupplier,
            ResourceKey<Enchantment> enchantmentKey
    ) {
        this.itemId = itemId;
        this.shortName = shortName;
        this.displayName = displayName;
        this.description = description;
        this.maxLevel = maxLevel;
        this.accentColor = accentColor;
        this.chatColor = chatColor;
        this.itemSupplier = itemSupplier;
        this.enchantmentKey = enchantmentKey;
    }

    public String getItemId() {
        return itemId;
    }

    public String getShortName() {
        return shortName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public int getMaxLevel() {
        return maxLevel;
    }

    public int getAccentColor() {
        return accentColor;
    }

    public ChatFormatting getChatColor() {
        return chatColor;
    }

    public Item getItem() {
        return itemSupplier.get();
    }

    public ItemStack createStack(int count) {
        int clamped = Math.max(1, Math.min(count, maxLevel));
        return new ItemStack(getItem(), clamped);
    }

    public ResourceKey<Enchantment> getEnchantmentKey() {
        return enchantmentKey;
    }

    public boolean isDamageGroup() {
        return this == SHARPNESS || this == SMITE || this == BANE_OF_ARTHROPODS;
    }

    public boolean conflictsWith(SwordEnchantModule other) {
        return other != this && this.isDamageGroup() && other.isDamageGroup();
    }

    @Nullable
    public static SwordEnchantModule fromStack(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof SwordEnchantModuleCardItem card)) {
            return null;
        }
        return card.getModule();
    }

    public static String toRoman(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> String.valueOf(level);
        };
    }
}
