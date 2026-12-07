package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.block.entity.SeismicVeinEntry;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

public class SeismicThumperRenderState extends BlockEntityRenderState {
    public boolean active = false;
    public int scanProgress = 0;
    public long lastThumpGameTime = 0L;
    public long levelGameTime = 0L;
    public int selectedVeinIndex = 0;
    public BlockPos originPos = BlockPos.ZERO;
    public final List<SeismicVeinEntry> veins = new ArrayList<>();
}
