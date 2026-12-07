package com.cosmicchew.terminalmod.client.render;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;

import java.util.ArrayList;
import java.util.List;

public class SteamTurbineRenderState extends BlockEntityRenderState {
    public record RotorTier(int relY, boolean renderBlades) {}

    public boolean formed;
    public float spinAngle;
    public float centerX;
    public float centerZ;
    public float bladeTipRadius;
    public final List<RotorTier> tiers = new ArrayList<>();
}
