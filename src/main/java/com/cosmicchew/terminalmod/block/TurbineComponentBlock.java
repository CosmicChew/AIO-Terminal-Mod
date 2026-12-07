package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.multiblock.SteamTurbineMultiblock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Shared component block for Industrial Steam Turbine internals & glass
 * (Rotor Blades, Copper Coils, Turbine Glass) that triggers multiblock revalidation.
 */
public class TurbineComponentBlock extends Block {
    public TurbineComponentBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && state.getBlock() != oldState.getBlock()) {
            SteamTurbineMultiblock.notifyNearbyTurbines(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean isMoving) {
        super.affectNeighborsAfterRemoval(state, level, pos, isMoving);
        SteamTurbineMultiblock.notifyNearbyTurbines(level, pos);
    }
}
