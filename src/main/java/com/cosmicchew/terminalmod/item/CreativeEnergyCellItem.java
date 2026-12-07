package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.function.Consumer;

public class CreativeEnergyCellItem extends BlockItem {
    private static final EnergyHandler CREATIVE_ITEM_ENERGY_HANDLER = new EnergyHandler() {
        @Override
        public int insert(int amount, TransactionContext transaction) {
            return amount;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            return amount;
        }

        @Override
        public long getAmountAsLong() {
            return Long.MAX_VALUE;
        }

        @Override
        public long getCapacityAsLong() {
            return Long.MAX_VALUE;
        }
    };

    public EnergyHandler getEnergyHandler() {
        return CREATIVE_ITEM_ENERGY_HANDLER;
    }

    public CreativeEnergyCellItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);

        tooltipAdder.accept(Component.literal("⚡ Stored: ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal("Creative (Infinite FE)")
                        .withStyle(ChatFormatting.LIGHT_PURPLE).withStyle(ChatFormatting.BOLD)));

        tooltipAdder.accept(Component.literal("Max Output: Unlimited FE/t")
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        tooltipAdder.accept(Component.literal("Creative power source. Actively pushes energy to adjacent blocks.")
                .withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.ITALIC));
    }
}
