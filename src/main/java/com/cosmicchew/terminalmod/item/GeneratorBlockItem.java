package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.block.FluidGeneratorBlock;
import com.cosmicchew.terminalmod.block.GeneratorTier;
import com.cosmicchew.terminalmod.block.SolidGeneratorBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

import java.util.Locale;
import java.util.function.Consumer;

public class GeneratorBlockItem extends BlockItem {
    public GeneratorBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    private GeneratorTier resolveTier() {
        Block block = getBlock();
        if (block instanceof FluidGeneratorBlock fluidBlock) {
            return fluidBlock.getTier();
        }
        if (block instanceof SolidGeneratorBlock solidBlock) {
            return solidBlock.getTier();
        }
        return GeneratorTier.BASIC_SOLID;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);
        GeneratorTier tier = resolveTier();

        String fuelLabel = switch (tier.getFuelKind()) {
            case SOLID_FURNACE -> "Solid Furnace Fuel";
            case MULTI_FLUID -> "Lava, Liquid XP, Milk";
            case LAVA_ONLY -> "Lava Only";
            case NETHER_STAR -> "Nether Stars Only";
        };

        tooltipAdder.accept(Component.literal("Fuel: ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(fuelLabel).withStyle(tier.isLavaOnly() ? ChatFormatting.GOLD : (tier.isNetherStar() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.AQUA))));

        tooltipAdder.accept(Component.literal("Output: ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.format(Locale.US, "%,d FE/t", tier.getBaseFePerTick())).withStyle(ChatFormatting.GREEN)));

        tooltipAdder.accept(Component.literal("Buffer: ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.format(Locale.US, "%,d FE", tier.getEnergyBuffer())).withStyle(ChatFormatting.AQUA)));

        if (tier.isFluidBased()) {
            tooltipAdder.accept(Component.literal("Tank: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal(String.format(Locale.US, "%,d mB", tier.getTankCapacity())).withStyle(ChatFormatting.GOLD)));
        }
    }
}
