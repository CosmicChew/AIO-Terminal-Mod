package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.multiblock.PowerBankMultiblock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Structural block for the Power Bank Multiblock (Transformer Casing / Transformer Winding Core).
 * Notifies nearby Power Bank Controllers when placed or removed (by players or Constructor Robots).
 */
public class TransformerShellBlock extends Block {
    public TransformerShellBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && state.getBlock() != oldState.getBlock()) {
            PowerBankMultiblock.notifyNearbyPowerBanks(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean isMoving) {
        super.affectNeighborsAfterRemoval(state, level, pos, isMoving);
        PowerBankMultiblock.notifyNearbyPowerBanks(level, pos);
    }
}
