package com.cosmicchew.terminalmod.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/**
 * Shared {@code Dist.CLIENT} helper for emitting crisp 6-face textured 3D boxes directly
 * to a {@link VertexConsumer} using entity {@code RenderTypes} (never relying on block/item
 * atlas {@code BakedQuad} hacks).
 */
public final class EntityMeshHelper {
    private EntityMeshHelper() {}

    /**
     * Emits a centered 3D box of size {@code (sx, sy, sz)} around {@code (cx, cy, cz)}.
     */
    public static void emitCenteredBox(
            PoseStack.Pose pose, VertexConsumer vc,
            float cx, float cy, float cz,
            float sx, float sy, float sz,
            int argb, int light
    ) {
        float hx = sx * 0.5F;
        float hy = sy * 0.5F;
        float hz = sz * 0.5F;
        emitBoundsBox(pose, vc, cx - hx, cy - hy, cz - hz, cx + hx, cy + hy, cz + hz, argb, light);
    }

    /**
     * Emits a 3D box with bottom center at {@code (cx, y0, cz)} and size {@code (sx, sy, sz)}.
     */
    public static void emitBottomBox(
            PoseStack.Pose pose, VertexConsumer vc,
            float cx, float y0, float cz,
            float sx, float sy, float sz,
            int argb, int light
    ) {
        float hx = sx * 0.5F;
        float hz = sz * 0.5F;
        emitBoundsBox(pose, vc, cx - hx, y0, cz - hz, cx + hx, y0 + sy, cz + hz, argb, light);
    }

    /**
     * Emits a 6-face 3D axis-aligned box with clean 0..1 UVs and outward normals.
     */
    public static void emitBoundsBox(
            PoseStack.Pose pose, VertexConsumer vc,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            int argb, int light
    ) {
        // Front (+Z)
        emitQuad(pose, vc, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1, argb, light);
        // Back (-Z)
        emitQuad(pose, vc, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1, argb, light);
        // Left (-X)
        emitQuad(pose, vc, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0, argb, light);
        // Right (+X)
        emitQuad(pose, vc, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0, argb, light);
        // Top (+Y)
        emitQuad(pose, vc, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 0, argb, light);
        // Bottom (-Y)
        emitQuad(pose, vc, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0, argb, light);
    }

    public static void emitQuad(
            PoseStack.Pose pose, VertexConsumer vc,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float nx, float ny, float nz,
            int argb, int light
    ) {
        vc.addVertex(pose, x0, y0, z0).setColor(argb).setUv(0.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(argb).setUv(1.0F, 1.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(argb).setUv(1.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(argb).setUv(0.0F, 0.0F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
