package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public class UpgradeCardItem extends Item {
    private final UpgradeType upgradeType;

    public UpgradeCardItem(Properties properties, UpgradeType upgradeType) {
        super(properties);
        this.upgradeType = upgradeType;
    }

    public UpgradeType getUpgradeType() {
        return upgradeType;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);

        tooltipAdder.accept(Component.literal(upgradeType.getDisplayName() + " Upgrade Card")
                .withStyle(upgradeType.getFormatting()).withStyle(ChatFormatting.BOLD));
        tooltipAdder.accept(Component.literal(upgradeType.getDescription())
                .withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.literal("Insert into Terminal Upgrade Rail to activate.")
                .withStyle(ChatFormatting.DARK_GRAY).withStyle(ChatFormatting.ITALIC));
    }
}
