package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * Swappable Mind-Chip item defining the AI behavior package of a {@link com.cosmicchew.terminalmod.entity.MekFollowerEntity}.
 */
public class MindChipItem extends Item {
    private final MindChipType chipType;

    public MindChipItem(MindChipType chipType, Properties properties) {
        super(properties.stacksTo(1));
        this.chipType = chipType;
    }

    public MindChipType getChipType() {
        return chipType;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltipAdder, flag);
        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.mind_chip." + chipType.getId())
                .withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.mind_chip.install_hint")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
