package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.material.HammerTier;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Tiered industrial hammer that remains in the crafting grid and consumes 1 durability per craft.
 */
public class HammerItem extends Item {
    private final HammerTier tier;

    public HammerItem(HammerTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
    }

    public HammerTier getTier() {
        return tier;
    }

    @Override
    public @Nullable ItemStackTemplate getCraftingRemainder(ItemInstance instance) {
        ItemStack copy;
        if (instance instanceof ItemStack stack) {
            if (stack.isEmpty()) {
                return null;
            }
            copy = stack.copyWithCount(1);
        } else if (instance instanceof ItemStackTemplate template) {
            copy = template.withCount(1).create();
        } else {
            copy = new ItemStack(this, 1);
        }

        int nextDamage = copy.getDamageValue() + 1;
        if (nextDamage >= copy.getMaxDamage()) {
            return null;
        }
        copy.setDamageValue(nextDamage);
        return ItemStackTemplate.fromNonEmptyStack(copy);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        super.appendHoverText(stack, context, display, tooltipAdder, flag);
        int remaining = Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.hammer.tier", tier.getTierLevel())
                .withStyle(ChatFormatting.GOLD));
        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.hammer.durability", remaining, stack.getMaxDamage())
                .withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.hammer.usage")
                .withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.hammer.metals." + tier.getId())
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
