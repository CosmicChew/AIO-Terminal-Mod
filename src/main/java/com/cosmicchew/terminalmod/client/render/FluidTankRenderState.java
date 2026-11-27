package com.cosmicchew.terminalmod.client.render;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

public class FluidTankRenderState extends BlockEntityRenderState {
    public Fluid fluid = Fluids.EMPTY;
    public long amount = 0L;
    public long capacity = 20_000L;
    public boolean isController = true;
    public int width = 1;
    public int height = 1;
    public int depth = 1;
    public BlockPos minPos;
    public BlockPos maxPos;
}
