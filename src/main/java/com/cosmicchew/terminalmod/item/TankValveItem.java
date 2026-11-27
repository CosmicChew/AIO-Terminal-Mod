package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

import java.util.function.Consumer;

public class TankValveItem extends BlockItem {
    public TankValveItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);

        tooltipAdder.accept(Component.literal("Pumps adjacent Water and Lava source blocks.")
                .withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.literal("Internal Buffer: 20,000 mB | Auto-outputs to pipes & tanks")
                .withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.literal("Works standalone or attached to Multiblock Tanks.")
                .withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.ITALIC));
    }
}
