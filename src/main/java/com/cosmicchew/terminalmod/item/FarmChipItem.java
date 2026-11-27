package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public class FarmChipItem extends Item {
    private final FarmType farmType;

    public FarmChipItem(Properties properties, FarmType farmType) {
        super(properties);
        this.farmType = farmType;
    }

    public FarmType getFarmType() {
        return farmType;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);
        if (farmType.isCrop()) {
            tooltipAdder.accept(Component.literal("Modular Farm Chip").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            tooltipAdder.accept(Component.literal("• Crop: ").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(farmType.getDisplayName().replace(" Farm Chip", "")).withStyle(ChatFormatting.YELLOW)));
            tooltipAdder.accept(Component.literal("• Plant with: ").withStyle(ChatFormatting.GRAY)
                    .append(new ItemStack(farmType.getSeedItem()).getHoverName().copy().withStyle(ChatFormatting.GREEN)));
            tooltipAdder.accept(Component.literal("• Substrate: ").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(farmType.getSubstrate().getDisplayName()).withStyle(ChatFormatting.GOLD)));
            tooltipAdder.accept(Component.literal("• Center Water: ").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(farmType.requiresHydration() ? "Required for 9x9 hydration" : "Not Required (Self-Sustaining)").withStyle(farmType.requiresHydration() ? ChatFormatting.AQUA : ChatFormatting.GRAY)));
        } else {
            tooltipAdder.accept(Component.literal("Modular Forest Chip").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD));
            tooltipAdder.accept(Component.literal("• Tree: ").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(farmType.getDisplayName().replace(" Forest Chip", "")).withStyle(ChatFormatting.GREEN)));
            tooltipAdder.accept(Component.literal("• Plant with: ").withStyle(ChatFormatting.GRAY)
                    .append(new ItemStack(farmType.getSeedItem()).getHoverName().copy().withStyle(ChatFormatting.GREEN)));
            tooltipAdder.accept(Component.literal("• Substrate: ").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(farmType.getSubstrate().getDisplayName()).withStyle(ChatFormatting.GOLD)));
            tooltipAdder.accept(Component.literal("• Center Water: ").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Not Required").withStyle(ChatFormatting.DARK_GRAY)));
        }
        tooltipAdder.accept(Component.empty());
        tooltipAdder.accept(Component.literal("Insert into Agriculture / Harvest").withStyle(ChatFormatting.GOLD));
        tooltipAdder.accept(Component.literal("Sockets in the Terminal.").withStyle(ChatFormatting.YELLOW));
    }
}
