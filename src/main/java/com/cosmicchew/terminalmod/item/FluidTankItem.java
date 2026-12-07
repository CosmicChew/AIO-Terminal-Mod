package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.block.entity.FluidTankBlockEntity;
import com.cosmicchew.terminalmod.init.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Locale;
import java.util.function.Consumer;

public class FluidTankItem extends BlockItem {
    public FluidTankItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);

        Fluid fluid = Fluids.EMPTY;
        long amount = 0L;

        if (stack.has(ModDataComponents.STORED_FLUID.get())) {
            FluidStack fs = stack.get(ModDataComponents.STORED_FLUID.get());
            if (fs != null && !fs.isEmpty()) {
                fluid = fs.getFluid();
                amount = fs.getAmount();
            }
        }

        if (fluid == Fluids.EMPTY && stack.has(DataComponents.CUSTOM_DATA)) {
            CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
            if (customData != null) {
                CompoundTag tag = customData.copyTag();
                String fluidId = tag.getStringOr("LockedFluid", "");
                if (!fluidId.isEmpty()) {
                    fluid = BuiltInRegistries.FLUID.get(net.minecraft.resources.Identifier.parse(fluidId))
                            .map(net.minecraft.core.Holder::value)
                            .orElse(Fluids.EMPTY);
                    amount = tag.getLongOr("StoredAmount", 0L);
                }
            }
        }

        boolean isCreative = (getBlock() instanceof com.cosmicchew.terminalmod.block.FluidTankBlock tb) && tb.getTier().isCreative();
        long max = (getBlock() instanceof com.cosmicchew.terminalmod.block.FluidTankBlock tankBlock)
                ? tankBlock.getTier().getCapacityPerBlock()
                : FluidTankBlockEntity.BASE_CAPACITY_MB;

        if (fluid != Fluids.EMPTY && amount > 0) {
            FluidStack tempStack = new FluidStack(fluid, (int) Math.min(amount, Integer.MAX_VALUE));
            Component fluidName = tempStack.getHoverName();

            tooltipAdder.accept(Component.literal("💧 Fluid: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(fluidName.copy().withStyle(ChatFormatting.AQUA)));

            if (isCreative) {
                tooltipAdder.accept(Component.literal("Stored: ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("Creative (Infinite)")
                                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)));
            } else {
                float pct = max > 0 ? ((float) amount / (float) max) * 100f : 0f;
                tooltipAdder.accept(Component.literal("Stored: ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(String.format(Locale.US, "%,d", amount) + " / " + String.format(Locale.US, "%,d", max) + " mB")
                                .withStyle(ChatFormatting.AQUA))
                        .append(Component.literal(String.format(Locale.US, " (%.1f%%)", pct))
                                .withStyle(ChatFormatting.DARK_AQUA)));
            }
        } else {
            tooltipAdder.accept(Component.literal("💧 Fluid: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Empty").withStyle(ChatFormatting.DARK_GRAY)));

            if (isCreative) {
                tooltipAdder.accept(Component.literal("Capacity: ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal("Creative (Infinite)")
                                .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)));
            } else {
                tooltipAdder.accept(Component.literal("Capacity: ")
                        .withStyle(ChatFormatting.GRAY)
                        .append(Component.literal(String.format(Locale.US, "%,d", max) + " mB")
                                .withStyle(ChatFormatting.DARK_GRAY)));
            }
        }

        if (isCreative) {
            tooltipAdder.accept(Component.literal("1-bucket instant fill • Unlimited output • Wrench/Shift+Click to clear")
                    .withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.ITALIC));
        } else {
            tooltipAdder.accept(Component.literal("Retains contents when broken or dismantled.")
                    .withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.ITALIC));
        }
    }
}
