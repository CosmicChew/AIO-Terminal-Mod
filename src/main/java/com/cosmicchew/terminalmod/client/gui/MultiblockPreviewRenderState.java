package com.cosmicchew.terminalmod.client.gui;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.jetbrains.annotations.Nullable;

/**
 * Picture-in-Picture render state for the interactive 3D Multiblock visualizer
 * inside the AIO Guide (mode 0 = Nuclear Reactor, mode 1 = Power Bank).
 */
public record MultiblockPreviewRenderState(
        int mode,
        int size,
        int layerFilter,
        float yaw,
        float pitch,
        float zoom,
        int x0,
        int y0,
        int x1,
        int y1,
        @Nullable ScreenRectangle scissorArea,
        @Nullable ScreenRectangle bounds
) implements PictureInPictureRenderState {

    public MultiblockPreviewRenderState(
            int mode,
            int size,
            int layerFilter,
            float yaw,
            float pitch,
            float zoom,
            int x0,
            int y0,
            int x1,
            int y1,
            @Nullable ScreenRectangle scissorArea
    ) {
        this(mode, size, layerFilter, yaw, pitch, zoom, x0, y0, x1, y1, scissorArea,
                PictureInPictureRenderState.getBounds(x0, y0, x1, y1, scissorArea));
    }

    @Override
    public float scale() {
        return 1.0F;
    }
}
