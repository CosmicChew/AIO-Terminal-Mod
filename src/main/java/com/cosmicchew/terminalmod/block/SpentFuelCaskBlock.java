package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.entity.SpentFuelCaskBlockEntity;
import com.cosmicchew.terminalmod.item.WrenchItem;
import com.cosmicchew.terminalmod.radiation.RadiationHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Lead-Lined Spent Fuel Cask (18 slots):
 * Completely shields stored radioactive items from emitting ambient radiation.
 */
public class SpentFuelCaskBlock extends Block implements EntityBlock {
    public SpentFuelCaskBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SpentFuelCaskBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof SpentFuelCaskBlockEntity cask) {
            cask.openMenu(player);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && !(player.getMainHandItem().getItem() instanceof WrenchItem)) {
            if (level.getBlockEntity(pos) instanceof SpentFuelCaskBlockEntity cask && !cask.isEmpty()) {
                RadiationHandler.setPlayerDose(player, RadiationHandler.getPlayerDose(player) + 50);
                player.sendSystemMessage(Component.literal("WARNING: Un-wrenched Spent Fuel Cask breached! (+50 mSv radiation spill)")
                        .withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean isMoving) {
        if (level.getBlockEntity(pos) instanceof SpentFuelCaskBlockEntity cask) {
            Containers.dropContents(level, pos, cask);
        }
        super.affectNeighborsAfterRemoval(state, level, pos, isMoving);
    }
}
