package com.cosmicchew.terminalmod.client.render;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

public class FluidGeneratorRenderState extends BlockEntityRenderState {
    public Fluid fluid = Fluids.EMPTY;
    public int amount = 0;
    public int capacity = 20_000;
}
