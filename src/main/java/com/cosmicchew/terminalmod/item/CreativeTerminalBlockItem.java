package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

import java.util.function.Consumer;

public class CreativeTerminalBlockItem extends BlockItem {
    public CreativeTerminalBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);
        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.creative_terminal.desc")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltipAdder.accept(Component.literal("Stored Power: ∞ / ∞ FE").withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.literal("• Pre-equipped with Creative Drives & All Modules").withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.literal("• Zero Power Cost for All Operations").withStyle(ChatFormatting.GREEN));
        tooltipAdder.accept(Component.literal("• Creative Mode / JEI Exclusive (No Recipe)").withStyle(ChatFormatting.DARK_PURPLE));
    }
}
