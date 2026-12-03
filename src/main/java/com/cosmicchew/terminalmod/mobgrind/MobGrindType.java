package com.cosmicchew.terminalmod.mobgrind;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public enum MobGrindType {
    // Hostile & Bosses
    ZOMBIE("zombie", () -> EntityType.ZOMBIE, () -> Items.ROTTEN_FLESH, "Zombie", 0x00AFA7, 0x799C65),
    SKELETON("skeleton", () -> EntityType.SKELETON, () -> Items.BONE, "Skeleton", 0xC1C1C1, 0x494949),
    CREEPER("creeper", () -> EntityType.CREEPER, () -> Items.GUNPOWDER, "Creeper", 0x0DA70B, 0x000000),
    SPIDER("spider", () -> EntityType.SPIDER, () -> Items.STRING, "Spider", 0x342D27, 0xA80E0E),
    CAVE_SPIDER("cave_spider", () -> EntityType.CAVE_SPIDER, () -> Items.SPIDER_EYE, "Cave Spider", 0x0C424E, 0xA80E0E),
    ENDERMAN("enderman", () -> EntityType.ENDERMAN, () -> Items.ENDER_PEARL, "Enderman", 0x161616, 0xCC00FA),
    SLIME("slime", () -> EntityType.SLIME, () -> Items.SLIME_BALL, "Slime", 0x51A03E, 0x7EBF6E),
    MAGMA_CUBE("magma_cube", () -> EntityType.MAGMA_CUBE, () -> Items.MAGMA_CREAM, "Magma Cube", 0x340000, 0xFCFC00),
    BLAZE("blaze", () -> EntityType.BLAZE, () -> Items.BLAZE_ROD, "Blaze", 0xF6B201, 0xFFF87E),
    GHAST("ghast", () -> EntityType.GHAST, () -> Items.GHAST_TEAR, "Ghast", 0xF0F0F0, 0xBCBCBC),
    WITCH("witch", () -> EntityType.WITCH, () -> Items.GLASS_BOTTLE, "Witch", 0x340000, 0x51A03E),
    WITHER_SKELETON("wither_skeleton", () -> EntityType.WITHER_SKELETON, () -> Items.WITHER_SKELETON_SKULL, "Wither Skeleton", 0x141414, 0x474D4D),
    DROWNED("drowned", () -> EntityType.DROWNED, () -> Items.COPPER_INGOT, "Drowned", 0x8FF1D7, 0x799C65),
    HUSK("husk", () -> EntityType.HUSK, () -> Items.IRON_INGOT, "Husk", 0x797061, 0xE6CA9B),
    STRAY("stray", () -> EntityType.STRAY, () -> Items.ARROW, "Stray", 0x617677, 0xDDEAEA),
    PHANTOM("phantom", () -> EntityType.PHANTOM, () -> Items.PHANTOM_MEMBRANE, "Phantom", 0x43518A, 0x88FF00),
    PIGLIN("piglin", () -> EntityType.PIGLIN, () -> Items.GOLD_NUGGET, "Piglin", 0x995F40, 0xF9F3A4),
    ZOMBIFIED_PIGLIN("zombified_piglin", () -> EntityType.ZOMBIFIED_PIGLIN, () -> Items.GOLD_INGOT, "Zombified Piglin", 0xEA9393, 0x4C7129),
    PIGLIN_BRUTE("piglin_brute", () -> EntityType.PIGLIN_BRUTE, () -> Items.GOLDEN_AXE, "Piglin Brute", 0x592A10, 0xF9F3A4),
    HOGLIN("hoglin", () -> EntityType.HOGLIN, () -> Items.PORKCHOP, "Hoglin", 0xC07452, 0x5D3B2E),
    ZOGLIN("zoglin", () -> EntityType.ZOGLIN, () -> Items.ROTTEN_FLESH, "Zoglin", 0xE69382, 0x738258),
    GUARDIAN("guardian", () -> EntityType.GUARDIAN, () -> Items.PRISMARINE_SHARD, "Guardian", 0x5A8272, 0xF17D3D),
    ELDER_GUARDIAN("elder_guardian", () -> EntityType.ELDER_GUARDIAN, () -> Items.PRISMARINE_CRYSTALS, "Elder Guardian", 0xCECCA9, 0x747693),
    SHULKER("shulker", () -> EntityType.SHULKER, () -> Items.SHULKER_SHELL, "Shulker", 0x946794, 0x4D384D),
    RAVAGER("ravager", () -> EntityType.RAVAGER, () -> Items.SADDLE, "Ravager", 0x757470, 0x5B5049),
    VINDICATOR("vindicator", () -> EntityType.VINDICATOR, () -> Items.EMERALD, "Vindicator", 0x959B9B, 0x275E61),
    EVOKER("evoker", () -> EntityType.EVOKER, () -> Items.TOTEM_OF_UNDYING, "Evoker", 0x959B9B, 0x1E1C1A),
    PILLAGER("pillager", () -> EntityType.PILLAGER, () -> Items.CROSSBOW, "Pillager", 0x532F21, 0x959B9B),
    ILLUSIONER("illusioner", () -> EntityType.ILLUSIONER, () -> Items.BOW, "Illusioner", 0x135890, 0x959B9B),
    VEX("vex", () -> EntityType.VEX, () -> Items.IRON_SWORD, "Vex", 0x7A90A4, 0xE8EDF1),
    ENDERMITE("endermite", () -> EntityType.ENDERMITE, () -> Items.ENDER_EYE, "Endermite", 0x161616, 0x6E6E6E),
    SILVERFISH("silverfish", () -> EntityType.SILVERFISH, () -> Items.STONE, "Silverfish", 0x6E6E6E, 0x303030),
    WARDEN("warden", () -> EntityType.WARDEN, () -> Items.SCULK_CATALYST, "Warden", 0x0F4649, 0x39D6E0),
    BREEZE("breeze", () -> EntityType.BREEZE, () -> Items.BREEZE_ROD, "Breeze", 0xB0C3EA, 0x788CC7),
    BOGGED("bogged", () -> EntityType.BOGGED, () -> Items.POISONOUS_POTATO, "Bogged", 0x8C7456, 0x3A5A40),
    CREAKING("creaking", () -> EntityType.CREAKING, () -> Items.RESIN_CLUMP, "Creaking", 0x403632, 0xE06100),
    WITHER("wither", () -> EntityType.WITHER, () -> Items.NETHER_STAR, "Wither", 0x141414, 0x5C5C5C),
    ENDER_DRAGON("ender_dragon", () -> EntityType.ENDER_DRAGON, () -> Items.DRAGON_BREATH, "Ender Dragon", 0x141414, 0xCC00FA);

    private final String id;
    private final Supplier<EntityType<?>> entityTypeSupplier;
    private final Supplier<Item> signatureDropSupplier;
    private final String displayName;
    private final int primaryColor;
    private final int secondaryColor;

    private Item essenceItem;
    private Item coreItem;
    private Item canisterItem;

    private static final Map<String, MobGrindType> BY_ID = new HashMap<>();
    private static final Map<EntityType<?>, MobGrindType> BY_ENTITY_TYPE = new HashMap<>();

    static {
        for (MobGrindType type : values()) {
            BY_ID.put(type.id, type);
        }
    }

    MobGrindType(String id, Supplier<EntityType<?>> entityTypeSupplier, Supplier<Item> signatureDropSupplier,
                 String displayName, int primaryColor, int secondaryColor) {
        this.id = id;
        this.entityTypeSupplier = entityTypeSupplier;
        this.signatureDropSupplier = signatureDropSupplier;
        this.displayName = displayName;
        this.primaryColor = primaryColor;
        this.secondaryColor = secondaryColor;
    }

    public String getId() {
        return id;
    }

    public EntityType<?> getEntityType() {
        return entityTypeSupplier.get();
    }

    public Item getSignatureDrop() {
        return signatureDropSupplier.get();
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getPrimaryColor() {
        return primaryColor;
    }

    public int getSecondaryColor() {
        return secondaryColor;
    }

    public Item getEssenceItem() {
        if (this.essenceItem == null) {
            var d = com.cosmicchew.terminalmod.init.ModItems.MOB_ESSENCES.get(this);
            if (d != null) this.essenceItem = d.get();
        }
        return essenceItem;
    }

    public void setEssenceItem(Item essenceItem) {
        this.essenceItem = essenceItem;
    }

    public Item getCoreItem() {
        if (this.coreItem == null) {
            var d = com.cosmicchew.terminalmod.init.ModItems.MOB_CORES.get(this);
            if (d != null) this.coreItem = d.get();
        }
        return coreItem;
    }

    public void setCoreItem(Item coreItem) {
        this.coreItem = coreItem;
    }

    public Item getCanisterItem() {
        if (this.canisterItem == null) {
            var d = com.cosmicchew.terminalmod.init.ModItems.MOB_CANISTERS.get(this);
            if (d != null) this.canisterItem = d.get();
        }
        return canisterItem;
    }

    public void setCanisterItem(Item canisterItem) {
        this.canisterItem = canisterItem;
    }

    public static @Nullable MobGrindType fromId(String id) {
        return BY_ID.get(id);
    }

    public static @Nullable MobGrindType fromEntityType(EntityType<?> type) {
        if (BY_ENTITY_TYPE.isEmpty()) {
            for (MobGrindType t : values()) {
                try {
                    BY_ENTITY_TYPE.put(t.getEntityType(), t);
                } catch (Exception ignored) {}
            }
        }
        return BY_ENTITY_TYPE.get(type);
    }

    public boolean matchesSignatureDrop(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item sig = getSignatureDrop();
        if (stack.is(sig)) return true;
        // Common alternative drops for hostile mobs
        if (this == DROWNED && stack.is(Items.ROTTEN_FLESH)) return true;
        if (this == WITHER_SKELETON && (stack.is(Items.BONE) || stack.is(Items.COAL))) return true;
        if (this == PIGLIN && stack.is(Items.GOLD_INGOT)) return true;
        if (this == SPIDER && stack.is(Items.SPIDER_EYE)) return true;
        return false;
    }

    public boolean isRareOrBoss() {
        return this == WARDEN
                || this == ELDER_GUARDIAN
                || this == EVOKER
                || this == RAVAGER
                || this == SHULKER
                || this == WITHER
                || this == ENDER_DRAGON;
    }

    public boolean isMidTier() {
        return this == ENDERMAN
                || this == MAGMA_CUBE
                || this == BLAZE
                || this == GHAST
                || this == WITHER_SKELETON
                || this == PIGLIN_BRUTE
                || this == ILLUSIONER
                || this == BREEZE;
    }

    public int getMaxCanisterDurability() {
        if (isRareOrBoss()) {
            return com.cosmicchew.terminalmod.config.ServerConfig.getMobCanisterBossDurability();
        }
        if (isMidTier()) {
            return com.cosmicchew.terminalmod.config.ServerConfig.getMobCanisterMidTierDurability();
        }
        return com.cosmicchew.terminalmod.config.ServerConfig.getMobCanisterStandardDurability();
    }

    public String getTierLabel() {
        if (isRareOrBoss()) return "Rare / Boss";
        if (isMidTier()) return "Mid-Tier";
        return "Standard";
    }
}
