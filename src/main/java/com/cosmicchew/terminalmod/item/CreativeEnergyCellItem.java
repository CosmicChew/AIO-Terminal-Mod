package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

import java.util.function.Consumer;

public class CreativeEnergyCellItem extends BlockItem {
    public CreativeEnergyCellItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);

        tooltipAdder.accept(Component.literal("⚡ Stored: ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal("Infinite FE")
                        .withStyle(ChatFormatting.LIGHT_PURPLE).withStyle(ChatFormatting.BOLD)));

        tooltipAdder.accept(Component.literal("Max Output: Unlimited FE/t")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltipAdder.accept(Component.literal("Creative power source. Actively pushes energy to adjacent blocks.")
                .withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.ITALIC));
    }
}
