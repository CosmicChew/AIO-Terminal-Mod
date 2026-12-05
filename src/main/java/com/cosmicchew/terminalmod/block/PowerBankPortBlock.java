package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.PowerBankBlockEntity;
import com.cosmicchew.terminalmod.block.entity.PowerBankPortBlockEntity;
import com.cosmicchew.terminalmod.init.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public class PowerBankPortBlock extends Block implements EntityBlock {
    public PowerBankPortBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PowerBankPortBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof PowerBankPortBlockEntity port) {
            PowerBankBlockEntity ctrl = port.getController();
            if (ctrl != null) {
                player.sendSystemMessage(Component.literal("Substation Port -> " + ctrl.getTier().getDisplayName() + ": "
                        + String.format(Locale.US, "%,d / %,d FE (%,d FE/t)",
                        ctrl.getStoredEnergyLong(), ctrl.getEffectiveCapacity(), ctrl.getEffectiveTransferRate()))
                        .withStyle(ChatFormatting.AQUA));
            } else {
                player.sendSystemMessage(Component.literal("Substation Port: Not linked to a valid 3x3x3..18x18x18 Power Bank.")
                        .withStyle(ChatFormatting.YELLOW));
            }
        }
        return InteractionResult.SUCCESS;
    }
}