package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.mobgrind.MobGrindType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public class MobCoreItem extends Item {
    private final MobGrindType mobType;

    public MobCoreItem(MobGrindType mobType, Properties properties) {
        super(properties);
        this.mobType = mobType;
    }

    public MobGrindType getMobType() {
        return mobType;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);
        tooltipAdder.accept(Component.literal("Synthesized " + mobType.getDisplayName() + " Core").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        tooltipAdder.accept(Component.literal("• Highly condensed biological energy matrix").withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.empty());
        tooltipAdder.accept(Component.literal("Compress in the Compression Machine:").withStyle(ChatFormatting.YELLOW));
        tooltipAdder.accept(Component.literal("Requires 1x Core + 1x Empty Canister").withStyle(ChatFormatting.AQUA));
    }
}
