package com.cosmicchew.terminalmod.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Industrial Steam Turbine Rotor Blade block.
 * Renders statically when standalone ({@code FORMED=false}) and delegates to the
 * dynamic spinning {@code SteamTurbineRenderer} when formed inside a multiblock ({@code FORMED=true}).
 */
public class TurbineRotorBladeBlock extends TurbineComponentBlock {
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    public TurbineRotorBladeBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FORMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORMED);
    }
}
