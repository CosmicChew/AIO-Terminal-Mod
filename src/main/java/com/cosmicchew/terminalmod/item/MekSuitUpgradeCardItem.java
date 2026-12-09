package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * Modular Upgrade Card item for the AIO Mek Suit.
 * Install into any AIO Mek Suit piece using an AIO Workbench, then toggle ON/OFF
 * in the AIO Mek Suit Terminal left-side rail.
 */
public class MekSuitUpgradeCardItem extends Item {
    private final MekSuitUpgrade upgrade;

    public MekSuitUpgradeCardItem(MekSuitUpgrade upgrade, Properties properties) {
        super(properties);
        this.upgrade = upgrade;
    }

    public MekSuitUpgrade getUpgrade() {
        return upgrade;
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
        if (upgrade == MekSuitUpgrade.TELEMETRY_VISOR) {
            tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.telemetry_visor_chip.line1")
                    .withStyle(ChatFormatting.AQUA));
            tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.telemetry_visor_chip.line2")
                    .withStyle(ChatFormatting.GOLD));
            tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.telemetry_visor_chip.line3")
                    .withStyle(ChatFormatting.GRAY));
        } else if (upgrade == MekSuitUpgrade.TACTICAL_BODYCAM) {
            tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.tactical_bodycam_chip.line1")
                    .withStyle(ChatFormatting.AQUA));
            tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.tactical_bodycam_chip.line2")
                    .withStyle(ChatFormatting.GOLD));
            tooltipAdder.accept(Component.translatable("tooltip.aioterminalmod.tactical_bodycam_chip.line3")
                    .withStyle(ChatFormatting.GRAY));
        } else {
            tooltipAdder.accept(Component.literal(upgrade.getDescription()).withStyle(upgrade.getChatColor()));
        }
        tooltipAdder.accept(Component.literal("Compatible: " + upgrade.getCompatibleArmorSummary())
                .withStyle(ChatFormatting.AQUA));
        tooltipAdder.accept(Component.literal("Install in AIO Workbench -> Toggle in Mek Suit Terminal")
                .withStyle(ChatFormatting.GRAY));
    }
}
