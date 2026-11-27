package com.cosmicchew.terminalmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

public class WirelessCardItem extends Item {
    public WirelessCardItem(Properties properties) {
        super(properties);
    }

    public static boolean isLinked(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof WirelessCardItem)) return false;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        return tag.getBooleanOr("Linked", false);
    }

    @Nullable
    public static BlockPos getLinkedPos(ItemStack stack) {
        if (!isLinked(stack)) return null;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        return BlockPos.of(tag.getLongOr("BlockPos", 0L));
    }

    @Nullable
    public static ResourceKey<Level> getLinkedDimension(ItemStack stack) {
        if (!isLinked(stack)) return null;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        String dimStr = tag.getStringOr("Dimension", "");
        if (dimStr.isEmpty()) return null;
        return ResourceKey.create(Registries.DIMENSION, Identifier.parse(dimStr));
    }

    public static void link(ItemStack stack, BlockPos pos, ResourceKey<Level> dimension) {
        if (stack.isEmpty() || !(stack.getItem() instanceof WirelessCardItem)) return;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        tag.putBoolean("Linked", true);
        tag.putLong("BlockPos", pos.asLong());
        tag.putString("Dimension", dimension.identifier().toString());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static void unlink(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof WirelessCardItem)) return;
        CustomData customData = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag tag = customData.copyTag();
        tag.remove("Linked");
        tag.remove("BlockPos");
        tag.remove("Dimension");
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    @Override
    public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (level.getBlockEntity(pos) instanceof com.cosmicchew.terminalmod.block.entity.TerminalBlockEntity) {
            if (!level.isClientSide()) {
                link(context.getItemInHand(), pos, level.dimension());
                if (context.getPlayer() != null) {
                    context.getPlayer().sendOverlayMessage(
                            Component.literal("§aUnified Wireless Chip linked to Terminal Block at " +
                                    pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + " §7[" + level.dimension().identifier() + "]")
                    );
                }
            }
            return net.minecraft.world.InteractionResult.SUCCESS;
        }
        return super.useOn(context);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltipAdder, TooltipFlag tooltipFlag) {
        super.appendHoverText(stack, context, display, tooltipAdder, tooltipFlag);

        tooltipAdder.accept(Component.literal("Unified Wireless Chip")
                .withStyle(ChatFormatting.AQUA).withStyle(ChatFormatting.BOLD));

        if (isLinked(stack)) {
            BlockPos pos = getLinkedPos(stack);
            ResourceKey<Level> dim = getLinkedDimension(stack);
            tooltipAdder.accept(Component.literal("Status: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Linked (Frequency Active)").withStyle(ChatFormatting.GREEN)));
            if (pos != null) {
                tooltipAdder.accept(Component.literal(String.format("Target: X: %d, Y: %d, Z: %d", pos.getX(), pos.getY(), pos.getZ()))
                        .withStyle(ChatFormatting.YELLOW));
            }
            if (dim != null) {
                tooltipAdder.accept(Component.literal("Dimension: " + dim.identifier().toString())
                        .withStyle(ChatFormatting.DARK_GRAY));
            }
            tooltipAdder.accept(Component.literal("• Remote Access: ").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Insert into Handheld Terminal for remote access").withStyle(ChatFormatting.AQUA)));
            tooltipAdder.accept(Component.literal("• Wireless FE Charging: ").withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Wirelessly charges linked Handheld Terminals (Inventory & Curios slot)").withStyle(ChatFormatting.GREEN)));
        } else {
            tooltipAdder.accept(Component.literal("Status: ")
                    .withStyle(ChatFormatting.GRAY)
                    .append(Component.literal("Unlinked").withStyle(ChatFormatting.RED)));
            tooltipAdder.accept(Component.literal("Right-click a Terminal Block or place in Terminal wireless slot to link.").withStyle(ChatFormatting.GRAY));
            tooltipAdder.accept(Component.literal("Enables remote storage access & wireless FE charging for Handheld Terminals.").withStyle(ChatFormatting.DARK_AQUA));
        }
    }
}
