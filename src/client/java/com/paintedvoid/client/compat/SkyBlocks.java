package com.paintedvoid.client.compat;

//? if >=1.21.5 {
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
//?}
//? if >=26.1 {
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
//?}
import com.paintedvoid.PaintedVoid;
//? if <1.21.5 {
/*import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
*///?}
import net.minecraft.resources.Identifier;

//? if <1.21.5
/*import java.util.Map;*/
//? if >=26.1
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

    /** Same as in the cutout layer. */
    public static final float ALPHA_CUTOUT = 0.5f;
    public static final Identifier SHADER = Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "core/look_terrain");
    /** Sodium draws chunks with its own shaders. */
    public static final Identifier SODIUM_SHADER = Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, "core/look_sodium");

    //? if >=26.4 {
    public static final ColorTargetState OVER_SKY = new ColorTargetState(Optional.of(BlendFunction.TRANSLUCENT), ColorTargetState.WRITE_COLOR);
    //?} elif >=26.2 {
    /*public static final ColorTargetState OVER_SKY = new ColorTargetState(Optional.of(BlendFunction.TRANSLUCENT), ColorTargetState.DEFAULT.format(), ColorTargetState.WRITE_COLOR);
    *///?} elif >=26.1 {
    /*public static final ColorTargetState OVER_SKY = new ColorTargetState(Optional.of(BlendFunction.TRANSLUCENT), ColorTargetState.WRITE_COLOR);
    *///?}

    //? if >=1.21.5 {
    /** Whatever it's drawn over stays there, unless there's a look on top. */
    static RenderPipeline.Builder overSky(RenderPipeline.Builder pipeline) {
        //? if >=26.1 {
        return pipeline.withColorTargetState(OVER_SKY);
        //?} else {
        /*return pipeline.withBlend(BlendFunction.TRANSLUCENT).withColorWrite(true, false);
        *///?}
    }

    /** Is this the layer that all clear blocks are in, and nothing else? */
    public static boolean isClearLayer(RenderPipeline pipeline) {
        //? if >=26.3 {
        return !pipeline.getColorTargetStates().isEmpty() && pipeline.getColorTargetStates().getFirst() == OVER_SKY;
        //?} else {
        /*return pipeline.getFragmentShader().equals(SHADER) || pipeline.getFragmentShader().equals(SODIUM_SHADER);
        *///?}
    }
    //?}

    //? if >=1.21.5 && <26.4 {
    /*/^* Turns the settings of the "solid" layer into ours. ^/
    public static void change(RenderPipeline.Builder layer) {
        overSky(layer).withFragmentShader(SHADER).withShaderDefine("ALPHA_CUTOUT", ALPHA_CUTOUT);
        //? if >=26.2
        layer.withBindGroupLayout(LookUniforms.LAYOUT);
    }
    *///?}

    //? if <1.21.5 {
    /*/^* Everything but the transparency, which stays as it is on the screen. ^/
    private static final class KeepAlpha extends RenderStateShard.WriteMaskStateShard {
        KeepAlpha() { super(true, true); }

        @Override
        public void setupRenderState() {
            super.setupRenderState();
            boolean colors = OldIrisLooks.hasColors();
            GlStateManager._colorMask(colors, colors, colors, colors && !OldIrisLooks.isOff());
        }

        @Override
        public void clearRenderState() {
            GlStateManager._colorMask(true, true, true, true);
            super.clearRenderState();
        }
    }

    /^* Whatever it's drawn over stays there, unless there's a look on top. ^/
    static void overSky(RenderType.CompositeState.CompositeStateBuilder state) {
        var blended = RenderStateShard.TRANSLUCENT_TRANSPARENCY;
        state.setTransparencyState(new RenderStateShard.TransparencyStateShard("paintedvoid_over_sky", () -> {
            if (OldIrisLooks.isOff()) blended.setupRenderState();
            else RenderStateShard.NO_TRANSPARENCY.setupRenderState();
        }, blended::clearRenderState)).setWriteMaskState(new KeepAlpha());
    }

    /^* The settings of the "solid" layer. ^/
    public static RenderType.CompositeState layer() {
        var state = RenderType.CompositeState.builder().setLightmapState(RenderStateShard.LIGHTMAP).setTextureState(RenderStateShard.BLOCK_SHEET_MIPPED)
                .setShaderState(OldShaders.create("look_terrain", DefaultVertexFormat.BLOCK, Map.of("ALPHA_CUTOUT", String.valueOf(ALPHA_CUTOUT))));
        overSky(state);
        return state.createCompositeState(true);
    }
    *///?}
}
