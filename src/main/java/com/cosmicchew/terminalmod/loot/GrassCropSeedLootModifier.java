package com.cosmicchew.terminalmod.loot;

import com.cosmicchew.terminalmod.init.ModItems;
import com.google.common.base.Suppliers;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.common.loot.LootModifier;

import java.util.function.Supplier;

/**
 * Adds a 4% survival drop chance (boosted slightly by Fortune) for Industrial Hemp Seeds
 * and Mulberry Seeds when breaking vanilla short grass, tall grass, or ferns.
 */
public class GrassCropSeedLootModifier extends LootModifier {
    private static final double BASE_DROP_CHANCE = 0.04;
    private static final double FORTUNE_BONUS = 0.015;

    public static final Supplier<MapCodec<GrassCropSeedLootModifier>> CODEC = Suppliers.memoize(() ->
            RecordCodecBuilder.mapCodec(instance -> codecStart(instance).apply(instance, GrassCropSeedLootModifier::new))
    );

    public GrassCropSeedLootModifier(LootItemCondition[] conditions, int priority) {
        super(conditions, priority);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        BlockState state = context.getOptionalParameter(LootContextParams.BLOCK_STATE);
        if (state == null) return generatedLoot;

        Block block = state.getBlock();
        if (block != Blocks.SHORT_GRASS && block != Blocks.TALL_GRASS
                && block != Blocks.FERN && block != Blocks.LARGE_FERN) {
            return generatedLoot;
        }

        // Skip if harvested with shears or Silk Touch
        net.minecraft.world.item.ItemInstance tool = context.getOptionalParameter(LootContextParams.TOOL);
        int fortuneLevel = 0;
        if (tool != null && tool.count() > 0) {
            if (tool.is(Items.SHEARS)) {
                return generatedLoot;
            }
            try {
                var enchLookup = context.getLevel().registryAccess().lookup(Registries.ENCHANTMENT);
                if (enchLookup.isPresent()) {
                    var silkHolder = enchLookup.get().get(Enchantments.SILK_TOUCH);
                    if (silkHolder.isPresent() && EnchantmentHelper.getItemEnchantmentLevel(silkHolder.get(), tool) > 0) {
                        return generatedLoot;
                    }
                    var fortuneHolder = enchLookup.get().get(Enchantments.FORTUNE);
                    if (fortuneHolder.isPresent()) {
                        fortuneLevel = EnchantmentHelper.getItemEnchantmentLevel(fortuneHolder.get(), tool);
                    }
                }
            } catch (Throwable ignored) {}
        }

        double chance = Math.min(0.25, BASE_DROP_CHANCE + fortuneLevel * FORTUNE_BONUS);
        if (context.getRandom().nextDouble() < chance) {
            generatedLoot.add(new ItemStack(ModItems.INDUSTRIAL_HEMP_SEEDS.get()));
        }
        if (context.getRandom().nextDouble() < chance) {
            generatedLoot.add(new ItemStack(ModItems.MULBERRY_SEEDS.get()));
        }
        return generatedLoot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC.get();
    }
}
