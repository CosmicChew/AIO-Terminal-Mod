package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorType;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Modular upgrade cards installable into specific AIO Mek Suit armor pieces
 * via the AIO Workbench and toggleable via the AIO Mek Suit Terminal left rail.
 */
public enum MekSuitUpgrade {
    NIGHTVISION(
            "nightvision_card",
            "Nightvision",
            "Nightvision Card",
            "Grants continuous Night Vision when toggled ON.",
            0xFF2ECC71,
            ChatFormatting.GREEN,
            () -> ModItems.NIGHTVISION_CARD.get(),
            ArmorType.HELMET
    ),
    WATERBREATHING(
            "waterbreathing_card",
            "Waterbreath",
            "Waterbreathing Card",
            "Refills air supply and grants Water Breathing underwater.",
            0xFF00D2D3,
            ChatFormatting.AQUA,
            () -> ModItems.WATERBREATHING_CARD.get(),
            ArmorType.HELMET
    ),
    FIRE_RESIST(
            "fire_resist_card",
            "Fire Resist",
            "Fire Resist Card",
            "Neutralizes fire & lava damage and grants Fire Resistance.",
            0xFFFF5722,
            ChatFormatting.RED,
            () -> ModItems.FIRE_RESIST_CARD.get(),
            ArmorType.CHESTPLATE
    ),
    AUTO_FEED(
            "auto_feed_card",
            "Auto-Feed",
            "Auto-Feed Card",
            "Automatically consumes valid food from your inventory when hungry.",
            0xFFE67E22,
            ChatFormatting.GOLD,
            () -> ModItems.AUTO_FEED_CARD.get(),
            ArmorType.HELMET
    ),
    KNOCKBACK_RESIST(
            "knockback_resist_card",
            "No Knockback",
            "Knockback Resist Card",
            "Sets knockback resistance to 100% (fully negated).",
            0xFF95A5A6,
            ChatFormatting.GRAY,
            () -> ModItems.KNOCKBACK_RESIST_CARD.get(),
            ArmorType.CHESTPLATE
    ),
    CREATIVE_FLIGHT(
            "creative_flight_card",
            "Flight",
            "Creative Flight Card",
            "Enables Creative-style flight in Survival and Adventure modes.",
            0xFF38BDF8,
            ChatFormatting.AQUA,
            () -> ModItems.CREATIVE_FLIGHT_CARD.get(),
            ArmorType.CHESTPLATE
    ),
    LIQUID_WALKING(
            "liquid_walking_card",
            "Liquid Walk",
            "Liquid Walking Card",
            "Walk smoothly across water and lava surfaces (hold Shift to dive).",
            0xFF6366F1,
            ChatFormatting.BLUE,
            () -> ModItems.LIQUID_WALKING_CARD.get(),
            ArmorType.BOOTS
    ),
    SPEED(
            "speed_card",
            "Speed",
            "Speed Card",
            "Boosts movement speed with selectable 1x to 10x scaling in the Suit Terminal.",
            0xFFFFD700,
            ChatFormatting.YELLOW,
            () -> ModItems.SPEED_CARD.get(),
            ArmorType.LEGGINGS
    ),
    STEP_UP(
            "step_up_card",
            "Step-Up",
            "Step-Up Card",
            "Raises step height to 1.25 blocks to walk up full blocks without jumping.",
            0xFF22C55E,
            ChatFormatting.DARK_GREEN,
            () -> ModItems.STEP_UP_CARD.get(),
            ArmorType.LEGGINGS
    ),
    SONAR_PULSE(
            "sonar_pulse_card",
            "Sonar",
            "Sonar Pulse Card",
            "Emits a 32-block sonar pulse highlighting Mobs, Ores, or Players for 30s.",
            0xFF00E5FF,
            ChatFormatting.AQUA,
            () -> ModItems.SONAR_PULSE_CARD.get(),
            ArmorType.HELMET
    ),
    STRENGTH(
            "strength_card",
            "Strength",
            "Strength Card",
            "Grants enhanced melee attack damage (Strength II) when toggled ON.",
            0xFFEF4444,
            ChatFormatting.RED,
            () -> ModItems.STRENGTH_CARD.get(),
            ArmorType.CHESTPLATE
    ),
    SOUL_SPEED(
            "soul_speed_card",
            "Soul Speed",
            "Soul Speed Card",
            "Grants Soul Speed III movement boost on Soul Sand and Soul Soil.",
            0xFF38BDF8,
            ChatFormatting.AQUA,
            () -> ModItems.SOUL_SPEED_CARD.get(),
            ArmorType.BOOTS
    ),
    INVISIBILITY(
            "invisibility_card",
            "Invisibility",
            "Invisibility Card",
            "True Invisibility (1,600 FE/t) with Solar/Nuclear, or Standard Invisibility (250 FE/t).",
            0xFFA855F7,
            ChatFormatting.LIGHT_PURPLE,
            () -> ModItems.INVISIBILITY_CARD.get(),
            ArmorType.CHESTPLATE
    ),
    LUCK(
            "luck_module_chip",
            "Luck",
            "Luck Module Chip",
            "Grants maxed-out Luck (+10.0 Luck attribute) when toggled ON (drains 40 FE/t).",
            0xFF10B981,
            ChatFormatting.GREEN,
            () -> ModItems.LUCK_MODULE_CHIP.get(),
            ArmorType.HELMET
    ),
    TELEMETRY_VISOR(
            "telemetry_visor_chip",
            "Telemetry",
            "Telemetry Visor Chip",
            "X-ray flow/bottleneck visualizer for nearby machines, reactors, power banks, and conduits.",
            0xFF06B6D4,
            ChatFormatting.AQUA,
            () -> ModItems.TELEMETRY_VISOR_CHIP.get(),
            ArmorType.HELMET
    ),
    DIMENSIONAL_RIFT(
            "aio_dimensional_rift_chip",
            "Rift",
            "AIO Dimensional Rift Chip",
            "Opens a temporary 30s glowing dimensional doorway (250k FE) to Overworld, Nether, or End.",
            0xFFA855F7,
            ChatFormatting.LIGHT_PURPLE,
            () -> ModItems.AIO_DIMENSIONAL_RIFT_CHIP.get(),
            ArmorType.LEGGINGS
    ),
    RADIATION_SHIELDING(
            "radiation_shielding_module",
            "Rad Shield",
            "Radiation Shielding Module",
            "Provides 100% radiation immunity when powered in the AIO Mek Suit.",
            0xFF84CC16,
            ChatFormatting.GREEN,
            () -> ModItems.RADIATION_SHIELDING_MODULE.get(),
            ArmorType.CHESTPLATE
    ),
    TACTICAL_BODYCAM(
            "tactical_bodycam_chip",
            "Bodycam",
            "Tactical Bodycam Chip",
            "Streams decoupled offscreen PiP bodycam feeds from a docked Squad Link Card onto your Helmet HUD.",
            0xFF00E5FF,
            ChatFormatting.AQUA,
            () -> ModItems.TACTICAL_BODYCAM_CHIP.get(),
            ArmorType.HELMET
    );

    public static final int COUNT = values().length;
    public static final int MAX_SLOTS_PER_PIECE = 8;

    private static final List<MekSuitUpgrade> HELMET_UPGRADES = List.of(
            NIGHTVISION, AUTO_FEED, WATERBREATHING, SONAR_PULSE, LUCK, TELEMETRY_VISOR, TACTICAL_BODYCAM
    );
    private static final List<MekSuitUpgrade> CHESTPLATE_UPGRADES = List.of(
            FIRE_RESIST, KNOCKBACK_RESIST, STRENGTH, CREATIVE_FLIGHT, INVISIBILITY, RADIATION_SHIELDING
    );
    private static final List<MekSuitUpgrade> LEGGINGS_UPGRADES = List.of(
            STEP_UP, SPEED, DIMENSIONAL_RIFT
    );
    private static final List<MekSuitUpgrade> BOOTS_UPGRADES = List.of(
            LIQUID_WALKING, SOUL_SPEED
    );

    private final String itemId;
    private final String shortName;
    private final String displayName;
    private final String description;
    private final int accentColor;
    private final ChatFormatting chatColor;
    private final Supplier<Item> itemSupplier;
    private final Set<ArmorType> compatibleArmorTypes;

    MekSuitUpgrade(
            String itemId,
            String shortName,
            String displayName,
            String description,
            int accentColor,
            ChatFormatting chatColor,
            Supplier<Item> itemSupplier,
            ArmorType... compatibleTypes
    ) {
        this.itemId = itemId;
        this.shortName = shortName;
        this.displayName = displayName;
        this.description = description;
        this.accentColor = accentColor;
        this.chatColor = chatColor;
        this.itemSupplier = itemSupplier;
        this.compatibleArmorTypes = EnumSet.noneOf(ArmorType.class);
        for (ArmorType t : compatibleTypes) {
            this.compatibleArmorTypes.add(t);
        }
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

    public int getAccentColor() {
        return accentColor;
    }

    public ChatFormatting getChatColor() {
        return chatColor;
    }

    public Item getItem() {
        return itemSupplier.get();
    }

    public ItemStack createStack() {
        return new ItemStack(getItem());
    }

    public int bit() {
        return 1 << ordinal();
    }

    public boolean isCompatibleWith(@Nullable ArmorType armorType) {
        return armorType != null && compatibleArmorTypes.contains(armorType);
    }

    public String getCompatibleArmorSummary() {
        List<String> names = compatibleArmorTypes.stream().map(t -> switch (t) {
            case HELMET -> "Helmet";
            case CHESTPLATE -> "Chestplate";
            case LEGGINGS -> "Leggings";
            case BOOTS -> "Boots";
            default -> t.getName();
        }).toList();
        return "AIO Mek " + String.join(" / ", names);
    }

    public static List<MekSuitUpgrade> getAllowedUpgrades(@Nullable ArmorType armorType) {
        if (armorType == null) return List.of();
        return switch (armorType) {
            case HELMET -> HELMET_UPGRADES;
            case CHESTPLATE -> CHESTPLATE_UPGRADES;
            case LEGGINGS -> LEGGINGS_UPGRADES;
            case BOOTS -> BOOTS_UPGRADES;
            default -> List.of();
        };
    }

    public static int getAllowedMask(@Nullable ArmorType armorType) {
        int mask = 0;
        for (MekSuitUpgrade u : getAllowedUpgrades(armorType)) {
            mask |= u.bit();
        }
        return mask;
    }

    @Nullable
    public static MekSuitUpgrade fromOrdinal(int ordinal) {
        MekSuitUpgrade[] vals = values();
        return (ordinal >= 0 && ordinal < vals.length) ? vals[ordinal] : null;
    }

    @Nullable
    public static MekSuitUpgrade fromStack(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (stack.getItem() instanceof MekSuitUpgradeCardItem cardItem) {
            return cardItem.getUpgrade();
        }
        return null;
    }
}
