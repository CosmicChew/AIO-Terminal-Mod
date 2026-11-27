package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public class TradingHallCardItem extends Item {
    public TradingHallCardItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);
        tooltipAdder.accept(Component.literal("Trading Hall Expansion Chip").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        tooltipAdder.accept(Component.literal("Insert into the dedicated upgrade socket").withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.literal("on the Terminal's left rail to open the Trading Hall.").withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.empty());
        tooltipAdder.accept(Component.literal("• Place a Villager Capsule & Workstation to trade remotely.").withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.literal("• Trades use items directly from Terminal Storage!").withStyle(ChatFormatting.GREEN));
    }
}
