package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.multiblock.NuclearReactorMultiblock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Shared structural/moderator block for Nuclear Reactor components (e.g., Reactor Glass, Graphite Moderator)
 * that triggers immediate multiblock revalidation when placed or removed.
 */
public class ReactorComponentBlock extends Block {
    public ReactorComponentBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && state.getBlock() != oldState.getBlock()) {
            NuclearReactorMultiblock.notifyNearbyReactors(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean isMoving) {
        super.affectNeighborsAfterRemoval(state, level, pos, isMoving);
        NuclearReactorMultiblock.notifyNearbyReactors(level, pos);
    }
}
