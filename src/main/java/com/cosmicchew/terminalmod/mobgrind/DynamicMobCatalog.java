package com.cosmicchew.terminalmod.mobgrind;

import com.cosmicchew.terminalmod.config.ServerConfig;
import com.cosmicchew.terminalmod.init.ModDataComponents;
import com.cosmicchew.terminalmod.init.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Runtime entity catalog scanning {@link BuiltInRegistries#ENTITY_TYPE} across vanilla and all installed
 * mods to drive universal {@code BOUND_ENTITY_TYPE} Essences, Cores, Sealed Canisters, JEI entries, and loot.
 */
public final class DynamicMobCatalog {
    public record CatalogEntry(
            Identifier entityId,
            EntityType<?> entityType,
            String displayName,
            ItemStack essenceStack,
            ItemStack coreStack,
            ItemStack canisterStack,
            Item signatureDrop,
            int maxDurability,
            String tierLabel,
            boolean rareOrBoss
    ) {}

    private static final net.minecraft.tags.TagKey<EntityType<?>> TAG_C_HOSTILE =
            net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
                    Identifier.fromNamespaceAndPath("c", "hostile"));

    private static volatile List<CatalogEntry> cachedEntries = null;
    private static volatile int cachedRegistrySize = -1;
    private static volatile boolean cachedNeutralFlag = false;
    private static volatile List<String> cachedBlacklist = List.of();

    private DynamicMobCatalog() {}

    public static ItemStack createEssenceStack(Identifier entityId, int count) {
        ItemStack stack = new ItemStack(ModItems.MOB_ESSENCE.get(), Math.max(1, count));
        stack.set(ModDataComponents.BOUND_ENTITY_TYPE.get(), entityId);
        return stack;
    }

    public static ItemStack createCoreStack(Identifier entityId, int count) {
        ItemStack stack = new ItemStack(ModItems.MOB_CORE.get(), Math.max(1, count));
        stack.set(ModDataComponents.BOUND_ENTITY_TYPE.get(), entityId);
        return stack;
    }

    public static ItemStack createCanisterStack(Identifier entityId) {
        ItemStack stack = new ItemStack(ModItems.SEALED_MOB_CANISTER.get(), 1);
        stack.set(ModDataComponents.BOUND_ENTITY_TYPE.get(), entityId);
        return stack;
    }

    public static boolean isEligible(@Nullable EntityType<?> type) {
        if (type == null) return false;
        if (type == EntityType.VILLAGER || type == EntityType.WANDERING_TRADER
                || type == EntityType.ZOMBIE_VILLAGER || type == EntityType.PLAYER) {
            return false;
        }
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        if (id == null) return false;
        if (isBlacklisted(id)) return false;

        MobCategory cat = type.getCategory();
        if (cat == MobCategory.MISC) return false;
        if (!hasLivingAttributes(type)) return false;

        if (MobGrindType.fromEntityType(type) != null) return true;
        if (cat == MobCategory.MONSTER || type.builtInRegistryHolder().is(TAG_C_HOSTILE)) return true;
        return ServerConfig.isMobGrindAllowNeutralMobs();
    }

    /**
     * Classifies a live {@link LivingEntity} as a valid hostile target (mirroring the Essence
     * system's dynamic registry/category/tag logic plus {@code EnderDragon} boss support),
     * strictly excluding players, villagers, wandering traders, and tamed pets.
     */
    public static boolean isHostileMob(@Nullable LivingEntity e) {
        if (e == null || !e.isAlive()) return false;
        if (e instanceof net.minecraft.world.entity.player.Player) return false;
        EntityType<?> type = e.getType();
        if (type == EntityType.VILLAGER || type == EntityType.WANDERING_TRADER) return false;
        if (e instanceof net.minecraft.world.entity.TamableAnimal tame && tame.isTame()) return false;
        if (e instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon) return true;
        if (e instanceof net.minecraft.world.entity.monster.Enemy
                || e instanceof net.minecraft.world.entity.monster.Monster) {
            return true;
        }
        if (type.getCategory() == MobCategory.MONSTER) return true;
        return type.builtInRegistryHolder().is(TAG_C_HOSTILE);
    }

    private static boolean isBlacklisted(Identifier id) {
        String full = id.toString();
        String modPrefix = id.getNamespace() + ":*";
        for (String rule : ServerConfig.getMobGrindEntityBlacklist()) {
            if (rule.equals(full) || rule.equals(modPrefix)) {
                return true;
            }
        }
        return false;
    }

    @SuppressWarnings("unchecked")
    private static boolean hasLivingAttributes(EntityType<?> type) {
        try {
            return DefaultAttributes.hasSupplier((EntityType<? extends LivingEntity>) type);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    private static double getMaxHealth(EntityType<?> type) {
        try {
            if (!DefaultAttributes.hasSupplier((EntityType<? extends LivingEntity>) type)) return 20.0;
            AttributeSupplier supplier = DefaultAttributes.getSupplier((EntityType<? extends LivingEntity>) type);
            return supplier.getBaseValue(Attributes.MAX_HEALTH);
        } catch (Throwable ignored) {
            return 20.0;
        }
    }

    public static boolean isRareOrBoss(@Nullable EntityType<?> type) {
        if (type == null) return false;
        MobGrindType legacy = MobGrindType.fromEntityType(type);
        if (legacy != null) return legacy.isRareOrBoss();
        return getMaxHealth(type) >= 100.0;
    }

    public static boolean isMidTier(@Nullable EntityType<?> type) {
        if (type == null) return false;
        MobGrindType legacy = MobGrindType.fromEntityType(type);
        if (legacy != null) return legacy.isMidTier();
        double hp = getMaxHealth(type);
        if (hp >= 30.0 && hp < 100.0) return true;
        Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
        return id != null && id.getPath().contains("nether");
    }

    public static int getMaxCanisterDurability(@Nullable Identifier entityId) {
        if (entityId == null) return ServerConfig.getMobCanisterStandardDurability();
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(entityId).orElse(null);
        return getMaxCanisterDurability(type);
    }

    public static int getMaxCanisterDurability(@Nullable EntityType<?> type) {
        if (type == null) return ServerConfig.getMobCanisterStandardDurability();
        MobGrindType legacy = MobGrindType.fromEntityType(type);
        if (legacy != null) return legacy.getMaxCanisterDurability();
        if (isRareOrBoss(type)) return ServerConfig.getMobCanisterBossDurability();
        if (isMidTier(type)) return ServerConfig.getMobCanisterMidTierDurability();
        return ServerConfig.getMobCanisterStandardDurability();
    }

    public static String getTierLabel(@Nullable EntityType<?> type) {
        if (isRareOrBoss(type)) return "Rare / Boss";
        if (isMidTier(type)) return "Mid-Tier";
        return "Standard";
    }

    public static Item getSignatureDrop(@Nullable EntityType<?> type) {
        if (type == null) return Items.ROTTEN_FLESH;
        MobGrindType legacy = MobGrindType.fromEntityType(type);
        if (legacy != null) return legacy.getSignatureDrop();
        if (isRareOrBoss(type)) return Items.DIAMOND;
        if (isMidTier(type)) return Items.BLAZE_ROD;
        return Items.ROTTEN_FLESH;
    }

    public static boolean matchesSignatureDrop(Identifier entityId, ItemStack dropStack, @Nullable ServerLevel level) {
        if (dropStack.isEmpty()) return false;
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(entityId).orElse(null);
        if (type == null) return false;
        MobGrindType legacy = MobGrindType.fromEntityType(type);
        if (legacy != null) {
            return legacy.matchesSignatureDrop(dropStack);
        }
        Item deterministic = getSignatureDrop(type);
        if (dropStack.is(deterministic)) return true;

        // Also allow common mob drops (bone, gunpowder, string, ender pearl, slime ball) or loot table item for modded mobs
        if (dropStack.is(Items.BONE) || dropStack.is(Items.GUNPOWDER) || dropStack.is(Items.STRING)
                || dropStack.is(Items.ENDER_PEARL) || dropStack.is(Items.SLIME_BALL)) {
            return true;
        }
        if (level != null) {
            Optional<ResourceKey<LootTable>> optKey = type.getDefaultLootTable();
            if (optKey.isPresent()) {
                // Accept non-essence items if player provides a genuine modded mob drop when no deterministic match
                return !dropStack.is(ModItems.MOB_ESSENCE.get()) && !dropStack.is(ModItems.MOB_CORE.get());
            }
        }
        return false;
    }

    public static List<CatalogEntry> getCatalogEntries() {
        int regSize = BuiltInRegistries.ENTITY_TYPE.size();
        boolean neutral = ServerConfig.isMobGrindAllowNeutralMobs();
        List<String> blacklist = ServerConfig.getMobGrindEntityBlacklist();
        if (cachedEntries != null
                && cachedRegistrySize == regSize
                && cachedNeutralFlag == neutral
                && cachedBlacklist.equals(blacklist)) {
            return cachedEntries;
        }

        List<CatalogEntry> entries = new ArrayList<>();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            if (!isEligible(type)) continue;
            Identifier id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (id == null) continue;
            String displayName = type.getDescription().getString();
            if (displayName.isBlank()) displayName = id.getPath();

            ItemStack essence = createEssenceStack(id, 1);
            ItemStack core = createCoreStack(id, 1);
            ItemStack canister = createCanisterStack(id);
            Item sigDrop = getSignatureDrop(type);
            int maxDur = getMaxCanisterDurability(type);
            String tierLabel = getTierLabel(type);
            boolean rare = isRareOrBoss(type);

            entries.add(new CatalogEntry(id, type, displayName, essence, core, canister, sigDrop, maxDur, tierLabel, rare));
        }

        entries.sort(Comparator.comparing(CatalogEntry::displayName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(e -> e.entityId().toString()));
        List<CatalogEntry> immutable = List.copyOf(entries);
        cachedEntries = immutable;
        cachedRegistrySize = regSize;
        cachedNeutralFlag = neutral;
        cachedBlacklist = List.copyOf(blacklist);
        return immutable;
    }
}
