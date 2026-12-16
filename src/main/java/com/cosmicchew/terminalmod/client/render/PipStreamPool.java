package com.cosmicchew.terminalmod.client.render;

import com.cosmicchew.terminalmod.TerminalMod;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Reference-counted client-side pool of offscreen {@link DynamicTexture} buffers for
 * decoupled Picture-in-Picture (PiP) tactical bodycam viewports.
 * Never invokes {@code LevelRenderer.renderLevel}; all uploads go strictly through
 * isolated {@link NativeImage} buffers registered on {@code TextureManager}.
 */
public final class PipStreamPool {
    public static final int MAX_STREAM_WIDTH = 1280;
    public static final int MAX_STREAM_HEIGHT = 720;

    private static final class FilteredDynamicTexture extends DynamicTexture {
        private boolean linearFiltering = false;

        private FilteredDynamicTexture(String label, int width, int height) {
            super(label, width, height, true);
        }

        private void setLinearFiltering(boolean linear) {
            if (this.linearFiltering == linear && this.sampler != null) return;
            this.linearFiltering = linear;
            try {
                var cache = RenderSystem.getSamplerCache();
                if (cache != null) {
                    this.sampler = cache.getClampToEdge(linear ? FilterMode.LINEAR : FilterMode.NEAREST);
                }
            } catch (Exception ignored) {}
        }
    }

    public static final class StreamHandle {
        private final String key;
        private final Identifier textureId;
        private DynamicTexture texture;
        private int width;
        private int height;
        private int refCount;

        private StreamHandle(String key, Identifier textureId, DynamicTexture texture, int width, int height) {
            this.key = key;
            this.textureId = textureId;
            this.texture = texture;
            this.width = width;
            this.height = height;
            this.refCount = 1;
        }

        public String getKey() {
            return key;
        }

        public Identifier getTextureId() {
            return textureId;
        }

        public DynamicTexture getTexture() {
            return texture;
        }

        @Nullable
        public NativeImage getPixels() {
            return texture != null ? texture.getPixels() : null;
        }

        public int getWidth() {
            return width;
        }

        public int getHeight() {
            return height;
        }

        public int getRefCount() {
            return refCount;
        }

        public void setLinearFiltering(boolean linear) {
            if (texture instanceof FilteredDynamicTexture filtered) {
                filtered.setLinearFiltering(linear);
            }
        }

        public void upload() {
            if (texture != null) {
                texture.upload();
            }
        }
    }

    private static final Map<String, StreamHandle> POOL = new HashMap<>();

    private PipStreamPool() {}

    /**
     * Acquires (or increments refCount of) a pooled {@link DynamicTexture} buffer matching the requested size.
     * Automatically recreates and re-registers the texture if the configured resolution changed.
     */
    public static synchronized StreamHandle acquire(String key, int width, int height) {
        int safeW = Math.max(16, Math.min(width, MAX_STREAM_WIDTH));
        int safeH = Math.max(16, Math.min(height, MAX_STREAM_HEIGHT));
        String normKey = key.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_\\-]", "_");

        StreamHandle existing = POOL.get(normKey);
        if (existing != null) {
            if (existing.width == safeW && existing.height == safeH && existing.texture != null) {
                existing.refCount++;
                return existing;
            }
            // Resolution changed — recreate backing DynamicTexture in place
            int prevRefs = existing.refCount;
            disposeHandle(existing);
            DynamicTexture rebuilt = createAndRegister(normKey, existing.textureId, safeW, safeH);
            existing.texture = rebuilt;
            existing.width = safeW;
            existing.height = safeH;
            existing.refCount = prevRefs + 1;
            return existing;
        }

        Identifier texId = Identifier.fromNamespaceAndPath(TerminalMod.MODID, "dynamic/pip_" + normKey);
        DynamicTexture tex = createAndRegister(normKey, texId, safeW, safeH);
        StreamHandle handle = new StreamHandle(normKey, texId, tex, safeW, safeH);
        POOL.put(normKey, handle);
        return handle;
    }

    /**
     * Ensures an already-acquired handle matches the current resolution without changing its refCount.
     */
    public static synchronized StreamHandle ensureResolution(StreamHandle handle, int width, int height) {
        if (handle == null) return null;
        int safeW = Math.max(16, Math.min(width, MAX_STREAM_WIDTH));
        int safeH = Math.max(16, Math.min(height, MAX_STREAM_HEIGHT));
        if (handle.width == safeW && handle.height == safeH && handle.texture != null) {
            return handle;
        }
        disposeHandle(handle);
        handle.texture = createAndRegister(handle.key, handle.textureId, safeW, safeH);
        handle.width = safeW;
        handle.height = safeH;
        return handle;
    }

    /**
     * Releases one reference to the pooled stream; destroys the GPU/native buffer when refCount reaches 0.
     */
    public static synchronized void release(@Nullable StreamHandle handle) {
        if (handle == null) return;
        StreamHandle pooled = POOL.get(handle.key);
        if (pooled == null) return;
        pooled.refCount--;
        if (pooled.refCount <= 0) {
            POOL.remove(handle.key);
            disposeHandle(pooled);
        }
    }

    /**
     * Disposes all pooled PiP textures (called on client disconnect/world unload).
     */
    public static synchronized void releaseAll() {
        for (StreamHandle h : POOL.values()) {
            disposeHandle(h);
        }
        POOL.clear();
    }

    private static DynamicTexture createAndRegister(String key, Identifier texId, int w, int h) {
        FilteredDynamicTexture tex = new FilteredDynamicTexture("aioterminalmod_pip_" + key, w, h);
        NativeImage img = tex.getPixels();
        if (img != null) {
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    img.setPixel(x, y, 0xFF0A1018);
                }
            }
            tex.upload();
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.getTextureManager() != null) {
            mc.getTextureManager().register(texId, tex);
        }
        return tex;
    }

    private static void disposeHandle(StreamHandle handle) {
        if (handle.texture != null) {
            try {
                Minecraft mc = Minecraft.getInstance();
                if (mc != null && mc.getTextureManager() != null) {
                    mc.getTextureManager().release(handle.textureId);
                }
            } catch (Exception ignored) {}
            try {
                handle.texture.close();
            } catch (Exception ignored) {}
            handle.texture = null;
        }
    }
}
