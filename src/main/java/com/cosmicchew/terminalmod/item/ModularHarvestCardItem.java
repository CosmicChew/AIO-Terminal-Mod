package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public class ModularHarvestCardItem extends Item {
    public ModularHarvestCardItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);
        tooltipAdder.accept(Component.literal("Master Agriculture Card").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        tooltipAdder.accept(Component.literal("\u2022 Unlocks 29 Agriculture Sockets").withStyle(ChatFormatting.GREEN));
        tooltipAdder.accept(Component.literal("\u2022 Enables simultaneous multi-crop automation").withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.empty());
        tooltipAdder.accept(Component.literal("Insert into the Agriculture socket").withStyle(ChatFormatting.YELLOW));
        tooltipAdder.accept(Component.literal("on the Terminal's left rail.").withStyle(ChatFormatting.YELLOW));
    }
}
