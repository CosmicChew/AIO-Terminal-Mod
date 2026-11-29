package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public class EmptyCanisterItem extends Item {
    public EmptyCanisterItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);
        tooltipAdder.accept(Component.literal("Industrial Containment Tube").withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD));
        tooltipAdder.accept(Component.literal("• Reinforced glass & heavy steel containment vessel").withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.empty());
        tooltipAdder.accept(Component.literal("Used in the Compression Machine to seal Mob Cores.").withStyle(ChatFormatting.YELLOW));
    }
}
