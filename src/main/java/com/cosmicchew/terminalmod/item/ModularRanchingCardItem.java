package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public class ModularRanchingCardItem extends Item {
    public ModularRanchingCardItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);
        tooltipAdder.accept(Component.literal("Master Husbandry Card").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        tooltipAdder.accept(Component.literal("• Unlocks the Animal Ranching panel").withStyle(ChatFormatting.GREEN));
        tooltipAdder.accept(Component.literal("• Passively generates mob drops for an FE upkeep cost").withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.empty());
        tooltipAdder.accept(Component.literal("Insert into the Ranching socket below the").withStyle(ChatFormatting.YELLOW));
        tooltipAdder.accept(Component.literal("Agriculture socket on the Terminal's left rail.").withStyle(ChatFormatting.YELLOW));
    }
}
