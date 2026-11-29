package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public class MobGrindModuleItem extends Item {
    public MobGrindModuleItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);
        tooltipAdder.accept(Component.literal("Master Mob Grind Module").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        tooltipAdder.accept(Component.literal("• Unlocks the Automated Mob Grinder in the Terminal").withStyle(ChatFormatting.GREEN));
        tooltipAdder.accept(Component.literal("• Socket any Mob Canister to generate vanilla loot tables").withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.literal("• Drops deposit directly into Terminal Storage").withStyle(ChatFormatting.BLUE));
        tooltipAdder.accept(Component.empty());
        tooltipAdder.accept(Component.literal("Insert into the dedicated Mob Grinder socket").withStyle(ChatFormatting.YELLOW));
        tooltipAdder.accept(Component.literal("on the Terminal's left rail.").withStyle(ChatFormatting.YELLOW));
    }
}
