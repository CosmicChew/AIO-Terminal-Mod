package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * Installable Sword Enchantment Module Chip for the {@link AioMekSwordItem} via the AIO Workbench.
 */
public class SwordEnchantModuleCardItem extends Item {
    private final SwordEnchantModule module;

    public SwordEnchantModuleCardItem(SwordEnchantModule module, Properties properties) {
        super(properties);
        this.module = module;
    }

    public SwordEnchantModule getModule() {
        return module;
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
        tooltipAdder.accept(Component.literal("AIO Mek Sword Module (Max Level " + SwordEnchantModule.toRoman(module.getMaxLevel()) + ")")
                .withStyle(module.getChatColor(), ChatFormatting.BOLD));
        tooltipAdder.accept(Component.literal(module.getDescription())
                .withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.literal("• Stack up to " + module.getMaxLevel() + "x in the AIO Workbench")
                .withStyle(ChatFormatting.DARK_AQUA));
    }
}
