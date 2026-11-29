package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.mobgrind.MobGrindType;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public class MobEssenceItem extends Item {
    private final MobGrindType mobType;

    public MobEssenceItem(MobGrindType mobType, Properties properties) {
        super(properties);
        this.mobType = mobType;
    }

    public MobGrindType getMobType() {
        return mobType;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);
        tooltipAdder.accept(Component.literal("Pure " + mobType.getDisplayName() + " Essence").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        tooltipAdder.accept(Component.literal("• Concentrated life essence harvested from " + mobType.getDisplayName()).withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.empty());
        tooltipAdder.accept(Component.literal("Refine in the Essence Chamber:").withStyle(ChatFormatting.YELLOW));
        Item dropItem = mobType.getSignatureDrop();
        Component dropName = dropItem != null ? new ItemStack(dropItem).getHoverName() : Component.literal("Drop");
        tooltipAdder.accept(Component.literal("Requires 64x Essence + 10x ")
                .append(dropName)
                .append(Component.literal(" + 15 XP Levels"))
                .withStyle(ChatFormatting.DARK_AQUA));
    }
}
