package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.block.MassDriverCatcherBlock;
import com.cosmicchew.terminalmod.block.MassDriverLauncherBlock;
import com.cosmicchew.terminalmod.block.entity.MassDriverLauncherBlockEntity;
import com.cosmicchew.terminalmod.init.ModDataComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * Titanium Cargo Pod item:
 * - Holds up to 27 item stacks and/or a 16,000 mB fluid tank via {@link ModDataComponents#CARGO_POD_DATA}.
 * - Shift-Right-Click a Mass Driver Catcher Dish to record its coordinates, then Shift-Right-Click a Launcher Dish to bind it.
 */
public class TitaniumCargoPodItem extends Item {
    public TitaniumCargoPodItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    public static CargoPodData getPodData(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.CARGO_POD_DATA.get(), CargoPodData.EMPTY);
    }

    public static void setPodData(ItemStack stack, CargoPodData data) {
        stack.set(ModDataComponents.CARGO_POD_DATA.get(), data);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos pos = context.getClickedPos();
        ItemStack stack = context.getItemInHand();
        BlockState state = level.getBlockState(pos);

        if (player != null && player.isShiftKeyDown()) {
            if (state.getBlock() instanceof MassDriverCatcherBlock) {
                if (!level.isClientSide()) {
                    stack.set(ModDataComponents.LINKED_POS.get(), pos.immutable());
                    level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.3F);
                    player.sendOverlayMessage(Component.literal("Recorded Catcher Dish at (" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")")
                            .withStyle(ChatFormatting.AQUA));
                }
                return InteractionResult.SUCCESS;
            }
            if (state.getBlock() instanceof MassDriverLauncherBlock
                    && level.getBlockEntity(pos) instanceof MassDriverLauncherBlockEntity launcher) {
                BlockPos target = stack.get(ModDataComponents.LINKED_POS.get());
                if (target != null) {
                    if (!level.isClientSide()) {
                        launcher.setLinkedCatcherPos(target);
                        level.playSound(null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.5F);
                        player.sendOverlayMessage(Component.literal("Mass Driver Launcher linked to Catcher at (" + target.getX() + ", " + target.getY() + ", " + target.getZ() + ")")
                                .withStyle(ChatFormatting.GREEN));
                    }
                    return InteractionResult.SUCCESS;
                }
            }
        }
        return super.useOn(context);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltipAdder, flag);
        CargoPodData data = getPodData(stack);
        tooltipAdder.accept(Component.literal(String.format(Locale.US, "Items: %d / %d stacks (%d total)",
                data.nonEmptySlotCount(), CargoPodData.MAX_ITEM_SLOTS, data.totalItemCount())).withStyle(ChatFormatting.AQUA));
        if (!data.fluid().isEmpty()) {
            tooltipAdder.accept(Component.literal(String.format(Locale.US, "Fluid: %s (%,d / %,d mB)",
                    data.fluid().getHoverName().getString(), data.fluid().getAmount(), CargoPodData.MAX_FLUID_AMOUNT))
                    .withStyle(ChatFormatting.GOLD));
        } else {
            tooltipAdder.accept(Component.literal("Fluid: Empty (0 / 16,000 mB)").withStyle(ChatFormatting.GRAY));
        }
        BlockPos linked = stack.get(ModDataComponents.LINKED_POS.get());
        if (linked != null) {
            tooltipAdder.accept(Component.literal(String.format("Linked Catcher: (%d, %d, %d)",
                    linked.getX(), linked.getY(), linked.getZ())).withStyle(ChatFormatting.GREEN));
        } else {
            tooltipAdder.accept(Component.literal("Shift-RClick Catcher then Launcher to bind").withStyle(ChatFormatting.YELLOW));
        }
    }
}
