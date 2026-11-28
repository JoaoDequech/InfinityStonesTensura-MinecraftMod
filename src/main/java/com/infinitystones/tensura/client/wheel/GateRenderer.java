package com.infinitystones.tensura.client.wheel;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

/**
 * Manages an off-screen RenderTarget for the gate's live window preview.
 * Full virtual-camera rendering requires deeper engine hooks and is deferred;
 * this class provides the render target infrastructure that the block entity
 * renderer or screen overlay will consume.
 */
public final class GateRenderer {

    private static RenderTarget target;
    private static int lastWidth = -1;
    private static int lastHeight = -1;

    /** Ensure the off-screen render target exists at the requested size. */
    public static RenderTarget getOrCreate(int width, int height) {
        if (target == null || lastWidth != width || lastHeight != height) {
            if (target != null) target.destroyBuffers();
            target = new TextureTarget(width, height, true, Minecraft.ON_OSX);
            target.setClearColor(0, 0, 0, 0);
            lastWidth = width;
            lastHeight = height;
        }
        return target;
    }

    /** Returns the current render target, or null if not yet created. */
    public static RenderTarget get() {
        return target;
    }

    public static void cleanup() {
        if (target != null) {
            target.destroyBuffers();
            target = null;
            lastWidth = -1;
            lastHeight = -1;
        }
    }

    private GateRenderer() {}
}