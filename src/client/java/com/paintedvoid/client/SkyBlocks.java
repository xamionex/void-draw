package com.paintedvoid.client;

import com.paintedvoid.client.mixin.RenderPipelineAccessor;
import net.minecraft.client.gl.RenderPipelines;

/**
 * Clear (unpainted) blocks look like the sky: you can't see anything behind them.
 *
 * Every clear block is drawn in Minecraft's "solid" layer, and painted blocks never are. That layer
 * is drawn first, right after the sky, and here it's changed to write only depth, not colour. So a
 * clear block leaves the sky on screen where it is, while everything drawn after it (painted blocks,
 * mobs, water, clouds) that's further away is hidden behind it, as with a normal block. It also
 * cuts out see-through texture pixels the way leaves and glass do, so those stay see-through.
 */
public final class SkyBlocks {
    private SkyBlocks() {}

    /** Must run before shaders are compiled (client init is early enough). */
    public static void init() {
        RenderPipelineAccessor solid = (RenderPipelineAccessor) RenderPipelines.SOLID;
        solid.paintedvoid$setWriteColor(false);
        solid.paintedvoid$setWriteAlpha(false);
        solid.paintedvoid$setShaderDefines(RenderPipelines.CUTOUT_MIPPED.getShaderDefines());
    }
}
