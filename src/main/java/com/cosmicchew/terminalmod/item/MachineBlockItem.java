package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.block.MachineTier;
import com.cosmicchew.terminalmod.block.TieredMachineBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * BlockItem for tiered processing machines with speed, FE/t, and buffer tooltips.
 */
public class MachineBlockItem extends BlockItem {
    private final MachineTier tier;

    public MachineBlockItem(TieredMachineBlock block, Properties properties) {
        super(block, properties);
        this.tier = block.getTier();
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        super.appendHoverText(stack, context, display, tooltipAdder, flag);
        tooltipAdder.accept(Component.literal("Tier: ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(tier.getDisplayName() + " (" + String.format("%.0fx", tier.getSpeedMultiplier()) + " Speed)")
                        .withStyle(tier.getChatColor(), ChatFormatting.BOLD)));
        tooltipAdder.accept(Component.literal("Power: ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.format("%,d FE/t", tier.getFePerTick())).withStyle(ChatFormatting.RED))
                .append(Component.literal(" | Buffer: ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(String.format("%,d FE", tier.getMaxEnergy())).withStyle(ChatFormatting.GOLD)));
    }
}
