package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.mobgrind.MobGrindType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public class MobCanisterItem extends Item {
    private final MobGrindType mobType;

    public MobCanisterItem(MobGrindType mobType, Properties properties) {
        super(properties);
        this.mobType = mobType;
    }

    public MobGrindType getMobType() {
        return mobType;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);
        tooltipAdder.accept(Component.literal("Sealed " + mobType.getDisplayName() + " Canister").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
        tooltipAdder.accept(Component.literal("• Fully stabilized containment matrix").withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.empty());
        tooltipAdder.accept(Component.literal("Terminal Integration:").withStyle(ChatFormatting.YELLOW));
        tooltipAdder.accept(Component.literal("Insert into the Terminal's Mob Grinder module").withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.literal("to autonomously simulate kills & collect drops!").withStyle(ChatFormatting.GREEN));
    }
}
