package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * AIO Blueprint:
 * Portable blueprint sheet storing {@link StructureBlueprintData}.
 * Can be imprinted or duplicated at an AIO Blueprint Table, previewed in-world,
 * and loaded into an AIO Constructor Robot.
 */
public class AioBlueprintItem extends Item {
    public AioBlueprintItem(Properties properties) {
        super(properties);
    }

    @Nullable
    public static StructureBlueprintData getBlueprint(ItemStack stack) {
        return stack.get(ModDataComponents.STRUCTURE_BLUEPRINT.get());
    }

    public static void setBlueprint(ItemStack stack, StructureBlueprintData data) {
        stack.set(ModDataComponents.STRUCTURE_BLUEPRINT.get(), data);
    }

    public static boolean isBlueprintSource(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return stack.getItem() instanceof AioBlueprintItem
                || stack.getItem() instanceof AioBlueprintScannerItem
                || stack.getItem() instanceof StructureBlueprintItem;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return getBlueprint(stack) != null || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag
    ) {
        StructureBlueprintData bp = getBlueprint(stack);
        if (bp == null) {
            tooltipAdder.accept(Component.literal("Blank Blueprint Sheet")
                    .withStyle(ChatFormatting.GRAY));
            tooltipAdder.accept(Component.literal("Imprint or duplicate at an AIO Blueprint Table.")
                    .withStyle(ChatFormatting.DARK_AQUA));
        } else {
            tooltipAdder.accept(Component.literal("Structure: " + bp.name())
                    .withStyle(ChatFormatting.AQUA));
            tooltipAdder.accept(Component.literal("Size: " + bp.dimensions().getX() + "x"
                    + bp.dimensions().getY() + "x" + bp.dimensions().getZ()
                    + " (" + bp.blocks().size() + " blocks)")
                    .withStyle(ChatFormatting.GREEN));
            tooltipAdder.accept(Component.literal("Hold to preview (Shift+Scroll to rotate) or load into Constructor Robot.")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
