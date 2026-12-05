package com.cosmicchew.terminalmod.item;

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
 * Industrial Tin Snippers: remains in the crafting grid (consuming 1 durability per craft)
 * to cut metal plates into copper wire, busbars, and reactor shielding components.
 * Also inspects Nuclear Reactor multiblocks on right-click.
 */
public class TinSnippersItem extends Item {
    public TinSnippersItem(Properties properties) {
        super(properties);
    }

    @Override
    public @Nullable ItemStackTemplate getCraftingRemainder(ItemInstance instance) {
        ItemStack copy;
        if (instance instanceof ItemStack stack) {
            if (stack.isEmpty()) return null;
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
        tooltipAdder.accept(Component.literal("Durability: " + remaining + " / " + stack.getMaxDamage())
                .withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.literal("Cuts plates into Copper Wire, Busbars & Reactor parts")
                .withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.literal("Right-click a Nuclear Reactor to inspect multiblock")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}