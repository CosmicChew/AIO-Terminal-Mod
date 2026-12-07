package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.init.ModEffects;
import com.cosmicchew.terminalmod.radiation.RadiationHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/**
 * Consumable Rad-Away Injector / Potassium Iodide that immediately clears -400 mSv player radiation dose.
 */
public class RadAwayInjectorItem extends Item {
    public static final int DOSE_REDUCTION = 400;

    public RadAwayInjectorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide()) {
            int cur = RadiationHandler.getPlayerDose(player);
            int next = Math.max(0, cur - DOSE_REDUCTION);
            RadiationHandler.setPlayerDose(player, next);
            player.removeEffect(ModEffects.NUCLEAR_POISONING);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            level.playSound(null, player.blockPosition(), SoundEvents.GENERIC_DRINK.value(), SoundSource.PLAYERS, 0.8F, 1.25F);
            player.sendOverlayMessage(Component.literal("Rad-Away Administered (-400 mSv) -> " + next + " mSv")
                    .withStyle(ChatFormatting.GREEN));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltipAdder, flag);
        tooltipAdder.accept(Component.literal("Clears -400 mSv accumulated radiation dose.")
                .withStyle(ChatFormatting.GREEN));
    }
}
