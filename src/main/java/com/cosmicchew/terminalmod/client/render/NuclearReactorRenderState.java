package com.cosmicchew.terminalmod.client.render;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;

/**
 * Render state for {@link NuclearReactorRenderer} holding the formed reactor's interior bounds
 * and synced Heavy Water coolant level.
 */
public class NuclearReactorRenderState extends BlockEntityRenderState {
    public boolean formed;
    public int coolantAmount;
    public int coolantCapacity;
    public int minX, minY, minZ;
    public int maxX, maxY, maxZ;
}
