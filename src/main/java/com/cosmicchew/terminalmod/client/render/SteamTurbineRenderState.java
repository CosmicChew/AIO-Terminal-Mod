package com.cosmicchew.terminalmod.client.render;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

public class SteamTurbineRenderState extends BlockEntityRenderState {
    public boolean formed;
    public float spinAngle;
    public final List<BlockPos> rotorOffsets = new ArrayList<>();
}
