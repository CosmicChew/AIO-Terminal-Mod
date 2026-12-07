package com.cosmicchew.terminalmod.block;

import com.cosmicchew.terminalmod.block.multiblock.SteamTurbineMultiblock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Structural casing for the Industrial Steam Turbine multiblock (3x3x3 to 18x18x18).
 */
public class TurbineCasingBlock extends Block {
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    public TurbineCasingBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FORMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORMED);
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
