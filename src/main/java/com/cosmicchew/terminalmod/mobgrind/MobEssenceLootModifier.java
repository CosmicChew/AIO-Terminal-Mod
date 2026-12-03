package com.cosmicchew.terminalmod.mobgrind;

import com.cosmicchew.terminalmod.config.ServerConfig;
import com.google.common.base.Suppliers;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.function.Supplier;

public class MobEssenceLootModifier extends LootModifier {
    public static final Supplier<MapCodec<MobEssenceLootModifier>> CODEC = Suppliers.memoize(() ->
            RecordCodecBuilder.mapCodec(instance -> codecStart(instance).apply(instance, MobEssenceLootModifier::new))
    );

    public MobEssenceLootModifier(LootItemCondition[] conditions, int priority) {
        super(conditions, priority);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        Entity entity = context.getOptionalParameter(LootContextParams.THIS_ENTITY);
        if (entity == null) return generatedLoot;

        // Strictly exclude villagers, wandering traders, and zombie villagers
        EntityType<?> type = entity.getType();
        if (type == EntityType.VILLAGER || type == EntityType.WANDERING_TRADER || type == EntityType.ZOMBIE_VILLAGER) {
            return generatedLoot;
        }

        // Must be killed by a real player (exclude FakePlayer / simulated kills such as the Terminal Mob Grinder)
        Player player = context.getOptionalParameter(LootContextParams.LAST_DAMAGE_PLAYER);
        if (player == null && context.getOptionalParameter(LootContextParams.ATTACKING_ENTITY) instanceof Player p) {
            player = p;
        }
        if (player == null && context.getOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY) instanceof Player p) {
            player = p;
        }
        if (player == null || player instanceof FakePlayer) {
            return generatedLoot;
        }

        MobGrindType mobType = MobGrindType.fromEntityType(type);
        if (mobType == null) return generatedLoot;

        Item essenceItem = mobType.getEssenceItem();
        if (essenceItem == null) return generatedLoot;

        // Determine Looting level (check context param first, fallback to player's mainhand/equipment Looting)
        int lootingLevel = 0;
        Integer enchLvl = context.getOptionalParameter(LootContextParams.ENCHANTMENT_LEVEL);
        if (enchLvl != null && enchLvl > 0) {
            lootingLevel = enchLvl;
        } else {
            try {
                var enchLookup = context.getLevel().registryAccess().lookup(Registries.ENCHANTMENT);
                if (enchLookup.isPresent()) {
                    var lootingHolder = enchLookup.get().get(Enchantments.LOOTING);
                    if (lootingHolder.isPresent()) {
                        lootingLevel = EnchantmentHelper.getEnchantmentLevel(lootingHolder.get(), player);
                    }
                }
            } catch (Throwable ignored) {}
        }

        // Rare / Mini-Boss hostile mobs: 100% drop chance, 2 to 4 essence (scaling slightly with Looting)
        if (mobType.isRareOrBoss()) {
            int min = Math.max(1, ServerConfig.getRareMobEssenceMin());
            int max = Math.max(min, ServerConfig.getRareMobEssenceMax());
            int count = min + (max > min ? context.getRandom().nextInt(max - min + 1) : 0);
            if (lootingLevel > 0) {
                count += context.getRandom().nextInt(lootingLevel + 1);
            }
            generatedLoot.add(new ItemStack(essenceItem, count));
        } else {
            // Standard hostile mobs: 50% base drop chance + 10% per Looting level for 1x essence
            double baseChance = ServerConfig.getEssenceBaseDropChance();
            double lootingBonus = ServerConfig.getEssenceLootingBonusPerLevel();
            double finalChance = Math.min(1.0, baseChance + (lootingLevel * lootingBonus));

            if (context.getRandom().nextDouble() < finalChance) {
                generatedLoot.add(new ItemStack(essenceItem, 1));
            }
        }

        return generatedLoot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC.get();
    }
}
