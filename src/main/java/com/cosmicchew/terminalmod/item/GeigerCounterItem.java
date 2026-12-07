package com.cosmicchew.terminalmod.item;

import com.cosmicchew.terminalmod.network.RadiationSyncPayload;
import com.cosmicchew.terminalmod.radiation.RadiationHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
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
 * Handheld Geiger Counter displaying player radiation dose (mSv) and ambient radiation rate (mSv/s).
 */
public class GeigerCounterItem extends Item {
    public GeigerCounterItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide()) {
            int dose = RadiationHandler.getPlayerDose(player);
            double shieldPct = RadiationHandler.getShieldingFactor(player) * 100.0;
            player.sendSystemMessage(Component.literal(String.format(
                            "Geiger Counter -> Dose: %d / %d mSv | Shielding: %.0f%%",
                            dose, RadiationHandler.MAX_DOSE_MSV, shieldPct))
                    .withStyle(dose > 600 ? ChatFormatting.RED : (dose >= 250 ? ChatFormatting.YELLOW : ChatFormatting.GREEN)));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltipAdder, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltipAdder, flag);
        tooltipAdder.accept(Component.literal("Dose: " + RadiationSyncPayload.clientDoseMsv + " / 1,000 mSv")
                .withStyle(RadiationSyncPayload.clientDoseMsv >= 400 ? ChatFormatting.RED : ChatFormatting.GREEN));
        int cd = RadiationSyncPayload.clientChunkCooldownSec;
        String cdStr = cd > 0 ? String.format(" (%02d:%02d)", cd / 60, cd % 60) : "";
        tooltipAdder.accept(Component.literal("Chunk: " + RadiationSyncPayload.clientChunkRateMsvH + " mSv/h" + cdStr
                        + " | Shield: " + RadiationSyncPayload.clientShieldingPct + "%")
                .withStyle(ChatFormatting.YELLOW));
        tooltipAdder.accept(Component.literal("Right-Click for full radiation & shielding readout.")
                .withStyle(ChatFormatting.GRAY));
    }
}
