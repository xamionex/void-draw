package com.paintedvoid.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.paintedvoid.PaintedVoid;
import net.minecraft.resources.Identifier;

import java.util.Optional;

/**
 * Clear (unpainted) blocks look like the sky: you can't see anything behind them.
 *
 * Every clear block is drawn in Minecraft's "solid" layer, and painted blocks never are. That layer
 * is drawn first, right after the sky, and here it gets a shader that leaves the sky on screen where
 * a clear block is, while everything drawn after it (painted blocks, mobs, water, clouds) that's
 * further away is hidden behind it, as with a normal block. It also cuts out see-through texture
 * pixels the way leaves and glass do, so those stay see-through.
 *
 * Players can choose other looks (see Look). The shader puts them over the sky, and fades them out
 * where the fog would be.
 *
 * These are the settings of that layer, TerrainRenderPipelineVariantMixin and RenderPipelinesMixin
 * put them in place. LevelRendererMixin makes sure that the sky really is there before it.
 */
public final class SkyBlocks {
    private SkyBlocks() {}

    public static final ColorTargetState OVER_SKY = new ColorTargetState(Optional.of(BlendFunction.TRANSLUCENT), ColorTargetState.WRITE_COLOR);
    /** Is this the layer that all clear blocks are in, and nothing else? */
    public static boolean isClearLayer(RenderPipeline pipeline) { return !pipeline.getColorTargetStates().isEmpty() && pipeline.getColorTargetStates().getFirst() == OVER_SKY; }

    /** Same as in the cutout layer. */
    public static final float ALPHA_CUTOUT = 0.5f;
    public static final Identifier SHADER = Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "core/look_terrain");
    /** Sodium draws chunks with its own shaders. */
    public static final Identifier SODIUM_SHADER = Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "core/look_sodium");
}
