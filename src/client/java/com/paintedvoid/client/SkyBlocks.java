package com.paintedvoid.client;

import com.mojang.renderpearl.api.pipeline.ColorTargetState;

import java.util.Optional;

/**
 * Clear (unpainted) blocks look like the sky: you can't see anything behind them.
 *
 * Every clear block is drawn in Minecraft's "solid" layer, and painted blocks never are. That layer
 * is drawn first, right after the sky, and here it's changed to write only depth, not colour. So a
 * clear block leaves the sky on screen where it is, while everything drawn after it (painted blocks,
 * mobs, water, clouds) that's further away is hidden behind it, as with a normal block. It also
 * cuts out see-through texture pixels the way leaves and glass do, so those stay see-through.
 *
 * These are the settings of that layer, TerrainRenderPipelineVariantMixin puts them in place.
 * LevelRendererMixin makes sure that the sky really is there before it.
 */
public final class SkyBlocks {
    private SkyBlocks() {}

    public static final ColorTargetState NO_COLOR = new ColorTargetState(Optional.empty(), ColorTargetState.WRITE_NONE);
    /** Same as in the cutout layer. */
    public static final float ALPHA_CUTOUT = 0.5f;
}
