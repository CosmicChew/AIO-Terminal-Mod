package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.block.entity.EnergyCellBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

import java.util.function.Consumer;

public class EnergyCellItem extends BlockItem {
    public EnergyCellItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);

        int stored = 0;
        if (stack.has(DataComponents.CUSTOM_DATA)) {
            CustomData data = stack.get(DataComponents.CUSTOM_DATA);
            if (data != null) {
                CompoundTag tag = data.copyTag();
                stored = tag.getIntOr("StoredEnergy", 0);
            }
        }

        int max = EnergyCellBlockEntity.MAX_ENERGY;
        float pct = max > 0 ? ((float) stored / (float) max) * 100f : 0f;

        tooltipAdder.accept(Component.literal("⚡ Stored: ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.format(java.util.Locale.US, "%,d", stored) + " / " + String.format(java.util.Locale.US, "%,d", max) + " FE")
                        .withStyle(stored > 0 ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY))
                .append(Component.literal(String.format(java.util.Locale.US, " (%.1f%%)", pct))
                        .withStyle(ChatFormatting.DARK_AQUA)));

        tooltipAdder.accept(Component.literal("Max I/O: 5,000 FE/t")
                .withStyle(ChatFormatting.GRAY));
        tooltipAdder.accept(Component.literal("Retains charge when broken or dismantled.")
                .withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.ITALIC));
    }
}
