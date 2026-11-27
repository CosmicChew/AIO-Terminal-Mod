package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public class GeneratorUpgradeItem extends Item {
    public enum Type {
        SPEED("Generator Speed Upgrade", "Accelerates fuel consumption and FE/t output.", "+100% generation speed; doubles burn rate and FE/t.", ChatFormatting.AQUA),
        EFFICIENCY("Generator Efficiency Upgrade", "Increases total energy yield extracted from fuel.", "+50% more total FE per fuel item or mB consumed.", ChatFormatting.GREEN);

        private final String displayName;
        private final String description;
        private final String detail;
        private final ChatFormatting formatting;

        Type(String displayName, String description, String detail, ChatFormatting formatting) {
            this.displayName = displayName;
            this.description = description;
            this.detail = detail;
            this.formatting = formatting;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }

        public String getDetail() {
            return detail;
        }

        public ChatFormatting getFormatting() {
            return formatting;
        }
    }

    private final Type type;

    public GeneratorUpgradeItem(Properties properties, Type type) {
        super(properties);
        this.type = type;
    }

    public Type getType() {
        return type;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);
        tooltipAdder.accept(Component.literal(type.getDisplayName())
                .withStyle(type.getFormatting()).withStyle(ChatFormatting.BOLD));
        tooltipAdder.accept(Component.literal(type.getDescription())
                .withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.literal(type.getDetail())
                .withStyle(ChatFormatting.DARK_GRAY).withStyle(ChatFormatting.ITALIC));
        tooltipAdder.accept(Component.literal("Install into Solid-Fuel or Fluid Generators.")
                .withStyle(ChatFormatting.GOLD));
    }
}
