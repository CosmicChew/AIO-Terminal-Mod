package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

public class PipeUpgradeItem extends Item {
    public enum Type {
        SPEED("Speed Upgrade", "Reduces conduit operation tick interval.", "Reduces transfer delay down to 1 tick.", ChatFormatting.AQUA),
        STACK("Stack Upgrade", "Increases transfer quantity per operation.", "Up to 64 items/op or boosted fluid flow.", ChatFormatting.GREEN);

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

    public PipeUpgradeItem(Properties properties, Type type) {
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
        tooltipAdder.accept(Component.literal("Install into Item Pipes, Fluid Pipes, or Universal Cables.")
                .withStyle(ChatFormatting.DARK_AQUA));
    }
}
