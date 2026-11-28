package com.cosmicchew.terminalmod.item;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.animal.squid.GlowSquid;
import net.minecraft.world.entity.animal.squid.Squid;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

public enum RanchAnimalType {
    COW("Cow", () -> Items.BEEF),
    SHEEP("Sheep", () -> Items.WHITE_WOOL),
    CHICKEN("Chicken", () -> Items.EGG),
    BEE("Bee", () -> Items.HONEYCOMB),
    SQUID("Squid", () -> Items.INK_SAC),
    FROG("Frog", () -> Items.SLIME_BALL),
    SNIFFER("Sniffer", () -> Items.TORCHFLOWER_SEEDS);

    private final String displayName;
    private final Supplier<Item> iconSupplier;

    RanchAnimalType(String displayName, Supplier<Item> iconSupplier) {
        this.displayName = displayName;
        this.iconSupplier = iconSupplier;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Item getIconItem() {
        return iconSupplier.get();
    }

    public static Item getWoolForColor(DyeColor color) {
        if (color == null) color = DyeColor.WHITE;
        return switch (color) {
            case WHITE -> Items.WHITE_WOOL;
            case ORANGE -> Items.ORANGE_WOOL;
            case MAGENTA -> Items.MAGENTA_WOOL;
            case LIGHT_BLUE -> Items.LIGHT_BLUE_WOOL;
            case YELLOW -> Items.YELLOW_WOOL;
            case LIME -> Items.LIME_WOOL;
            case PINK -> Items.PINK_WOOL;
            case GRAY -> Items.GRAY_WOOL;
            case LIGHT_GRAY -> Items.LIGHT_GRAY_WOOL;
            case CYAN -> Items.CYAN_WOOL;
            case PURPLE -> Items.PURPLE_WOOL;
            case BLUE -> Items.BLUE_WOOL;
            case BROWN -> Items.BROWN_WOOL;
            case GREEN -> Items.GREEN_WOOL;
            case RED -> Items.RED_WOOL;
            case BLACK -> Items.BLACK_WOOL;
        };
    }

    public static Item getFroglightForVariant(String variant) {
        if (variant == null) variant = "temperate";
        String lower = variant.toLowerCase(Locale.ROOT);
        if (lower.contains("warm")) {
            return Items.PEARLESCENT_FROGLIGHT;
        } else if (lower.contains("cold")) {
            return Items.VERDANT_FROGLIGHT;
        }
        return Items.OCHRE_FROGLIGHT;
    }

    public List<ItemStack> getDrops(CompoundTag tag) {
        List<ItemStack> drops = new ArrayList<>();
        switch (this) {
            case COW -> {
                drops.add(new ItemStack(Items.LEATHER));
                drops.add(new ItemStack(Items.BEEF));
            }
            case SHEEP -> {
                String colorName = tag != null ? tag.getStringOr("DyeColor", "white") : "white";
                DyeColor color = DyeColor.byName(colorName, DyeColor.WHITE);
                drops.add(new ItemStack(getWoolForColor(color)));
                drops.add(new ItemStack(Items.MUTTON));
            }
            case CHICKEN -> {
                drops.add(new ItemStack(Items.EGG));
                drops.add(new ItemStack(Items.FEATHER));
                drops.add(new ItemStack(Items.CHICKEN));
            }
            case BEE -> {
                drops.add(new ItemStack(Items.HONEYCOMB, 3));
                drops.add(new ItemStack(Items.HONEY_BOTTLE, 1));
            }
            case SQUID -> {
                boolean isGlow = tag != null && tag.getBooleanOr("IsGlowSquid", false);
                drops.add(new ItemStack(isGlow ? Items.GLOW_INK_SAC : Items.INK_SAC));
            }
            case FROG -> {
                String variant = tag != null ? tag.getStringOr("FrogVariant", "temperate") : "temperate";
                drops.add(new ItemStack(getFroglightForVariant(variant)));
                drops.add(new ItemStack(Items.SLIME_BALL));
            }
            case SNIFFER -> {
                drops.add(new ItemStack(Items.TORCHFLOWER_SEEDS));
                drops.add(new ItemStack(Items.PITCHER_POD));
                drops.add(new ItemStack(Items.MOSS_BLOCK));
            }
        }
        return drops;
    }

    public String getDropsDescription(CompoundTag tag) {
        return switch (this) {
            case COW -> "Leather, Beef, Milk (Fluid)";
            case SHEEP -> {
                String colorName = tag != null ? tag.getStringOr("DyeColor", "white") : "white";
                yield capitalize(colorName) + " Wool, Mutton";
            }
            case CHICKEN -> "Egg, Feather, Chicken";
            case BEE -> "3x Honeycomb, Honey Bottle";
            case SQUID -> {
                boolean isGlow = tag != null && tag.getBooleanOr("IsGlowSquid", false);
                yield isGlow ? "Glow Ink Sac" : "Ink Sac";
            }
            case FROG -> {
                String variant = tag != null ? tag.getStringOr("FrogVariant", "temperate") : "temperate";
                Item fl = getFroglightForVariant(variant);
                yield (fl == Items.PEARLESCENT_FROGLIGHT ? "Pearlescent" : (fl == Items.VERDANT_FROGLIGHT ? "Verdant" : "Ochre")) + " Froglight, Slimeball";
            }
            case SNIFFER -> "Torchflower Seeds, Pitcher Pod, Moss Block";
        };
    }

    public static RanchAnimalType fromEntity(Entity entity) {
        if (entity instanceof Cow) return COW;
        if (entity instanceof Sheep) return SHEEP;
        if (entity instanceof Chicken) return CHICKEN;
        if (entity instanceof Bee) return BEE;
        if (entity instanceof Squid || entity instanceof GlowSquid) return SQUID;
        if (entity instanceof Frog) return FROG;
        if (entity instanceof Sniffer) return SNIFFER;
        return null;
    }

    public static boolean isSupported(Entity entity) {
        return fromEntity(entity) != null;
    }

    private static String capitalize(String str) {
        if (str == null || str.isEmpty()) return "";
        return Character.toUpperCase(str.charAt(0)) + str.substring(1).toLowerCase(Locale.ROOT);
    }
}
