package com.paintedvoid.client.compat;

//? if >=1.21.5
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
//? if >=26.1 {
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
//?}
//? if >=26.2
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
//? if >=1.21.6 <26.2
/*import com.mojang.renderpearl.api.pipeline.UniformType;*/
import com.paintedvoid.PaintedVoid;
import com.paintedvoid.client.Look;
//? if >=26.2
import net.minecraft.client.renderer.BindGroupLayouts;
//? if >=1.21.5
import net.minecraft.client.renderer.pipeline.RenderPipelines;
//? if <1.21.11
/*import net.minecraft.client.renderer.RenderStateShard;*/
//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
//?}
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
//? if >=1.21.2 <1.21.6
/*import net.minecraft.util.TriState;*/
import net.minecraft.util.Util;

import java.util.Collections;
//? if <1.21.5
/*import java.util.HashMap;*/
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Draws models and items with the look of unpainted ones. Their normal texture only says which parts are see-through. */
public final class LookTypes {
    private LookTypes() {}

    /** @param atlas is the texture an atlas of many items? */
    public record Use(Look.Kind kind, boolean atlas) {}

    //? if >=1.21.5 {
    private static final Map<RenderPipeline, Use> USES = new IdentityHashMap<>();
    private static final Set<RenderPipeline> OVER_SKY = Collections.newSetFromMap(new IdentityHashMap<>());

    /** @return null if this isn't one of these pipelines */
    public static Use use(RenderPipeline pipeline) { return USES.get(pipeline); }

    /** It's blended, but has to be drawn together with what's solid. */
    public static boolean isOverSky(RenderPipeline pipeline) { return OVER_SKY.contains(pipeline); }
    //?}
    //? if <1.21.9 {
    /*private static final Set<RenderType> TYPES_OVER_SKY = Collections.newSetFromMap(new IdentityHashMap<>());

    public static boolean isOverSky(RenderType type) { return TYPES_OVER_SKY.contains(OldIrisLooks.unwrap(type)); }
    *///?}

    private enum How {
        /** In the world, it goes over the sky that's on the screen already. Without this, the sky is drawn too, for menus and everything that isn't a mob or block. */
        OVER_SKY,
        /** The texture has many items. */
        ATLAS,
        /** A bit in front of the body below it. */
        WORN,
        /** There's more data for the glint. */
        SPECIAL_GLINT
    }

    private static final Function<Identifier, RenderType> MOB = type("mob", Look.Kind.ENTITY, How.OVER_SKY), BLOCK_MODEL = type("block_model", Look.Kind.BLOCK, How.OVER_SKY);
    private static final Function<Identifier, RenderType> MOB_PREVIEW = type("mob_preview", Look.Kind.ENTITY), BLOCK_PREVIEW = type("block_preview", Look.Kind.BLOCK);
    private static final Function<Identifier, RenderType> ITEM_MODEL = type("item_model", Look.Kind.ITEM), WORN = type("worn", Look.Kind.ITEM, How.WORN);
    private static final Function<Identifier, RenderType> ITEM = type("item", Look.Kind.ITEM, How.ATLAS);
    //? if >=26.3
    private static final Function<Identifier, RenderType> ITEM_GLINT_SPECIAL = type("item_glint_special", Look.Kind.ITEM, How.ATLAS, How.SPECIAL_GLINT);

    /** For menus, see LookPreview. */
    public static RenderType preview(Look.Kind kind, Identifier texture) {
        return (switch (kind) {
            case ENTITY -> MOB_PREVIEW;
            case BLOCK -> BLOCK_PREVIEW;
            case ITEM -> ITEM_MODEL;
        }).apply(texture);
    }

    /** A whole model of a mob, block or item. */
    public static RenderType model(Look.Kind kind, Identifier texture) {
        return (switch (kind) {
            case ENTITY -> MOB;
            case BLOCK -> BLOCK_MODEL;
            case ITEM -> ITEM_MODEL;
        }).apply(texture);
    }

    public static RenderType shield() { return ITEM_MODEL.apply(Textures.SHIELD); }

    public static RenderType worn(Identifier texture) { return WORN.apply(texture); }

    /** For the sides of items, see PaintedItems. */
    static RenderType item(Identifier atlas) { return ITEM.apply(atlas); }

    /** Compasses and clocks have more data for their glint, so they can't be drawn like the others. */
    //? if >=26.3
    static RenderType itemGlintSpecial(Identifier atlas) { return ITEM_GLINT_SPECIAL.apply(atlas); }

    private static Function<Identifier, RenderType> type(String name, Look.Kind kind, How... hows) {
        Set<How> how = Set.of(hows);
        //? if >=1.21.5 {
        RenderPipeline pipeline = pipeline(name, kind, how);
        USES.put(pipeline, new Use(kind, how.contains(How.ATLAS)));
        if (how.contains(How.OVER_SKY)) OVER_SKY.add(pipeline);
        //?}
        //? if >=1.21.11 {
        return Util.memoize(texture -> {
            //? if >=26.4 {
            var setup = RenderSetup.nonOitBuilder(pipeline);
            //?} else
            /*var setup = RenderSetup.builder(pipeline);*/
            setup.withTexture("Sampler0", texture).useLightmap().useOverlay();
            if (how.contains(How.WORN)) setup.setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING).affectsCrumbling().setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE);
            //? if >=26.3
            if (how.contains(How.OVER_SKY)) setup.withForcedSolidModelPhase();
            return RenderType.create("paintedvoid_look_" + name, setup.createRenderSetup());
        });
        //?} else if >=1.21.5 {
        /*return Util.memoize(texture -> {
            boolean worn = how.contains(How.WORN);
            var state = RenderType.CompositeState.builder().setTextureState(new RenderStateShard.TextureStateShard(texture/^? if <1.21.6 {^//^, TriState.FALSE^//^?}^/, false))
                    .setLightmapState(RenderStateShard.LIGHTMAP).setOverlayState(RenderStateShard.OVERLAY);
            if (worn) state.setLayeringState(RenderStateShard.VIEW_OFFSET_Z_LAYERING);
            // before 1.21.9, cracks are only added to what allows them
            RenderType out = RenderType.create("paintedvoid_look_" + name, 1536, worn || kind == Look.Kind.BLOCK, false, pipeline, state.createCompositeState(worn));
            //? if <1.21.9
            /^if (how.contains(How.OVER_SKY)) TYPES_OVER_SKY.add(out);^/
            return out;
        });
        *///?} else {
        /*Map<String, String> defines = new HashMap<>(Map.of("LOOK_INDEX", String.valueOf(kind.ordinal())));
        if (how.contains(How.ATLAS)) defines.put("ATLAS", "");
        if (!how.contains(How.OVER_SKY)) defines.put("OPAQUE", "");
        var shader = OldIrisLooks.orPack(OldShaders.create("look", DefaultVertexFormat.ENTITY, defines), kind, how.contains(How.ATLAS));
        return Util.memoize(texture -> {
            boolean worn = how.contains(How.WORN);
            var state = RenderType.CompositeState.builder().setShaderState(shader).setCullState(RenderStateShard.NO_CULL)
                    .setTextureState(new RenderStateShard.TextureStateShard(texture, /^? if >=1.21.2 {^/TriState.FALSE/^?} else {^//^¹false¹^//^?}^/, false))
                    .setLightmapState(RenderStateShard.LIGHTMAP).setOverlayState(RenderStateShard.OVERLAY);
            if (worn) state.setLayeringState(RenderStateShard.VIEW_OFFSET_Z_LAYERING);
            if (how.contains(How.OVER_SKY)) SkyBlocks.overSky(state);
            RenderType out = RenderType.create("paintedvoid_look_" + name, DefaultVertexFormat.ENTITY, VertexFormat.Mode.QUADS, 1536, worn || kind == Look.Kind.BLOCK, false, state.createCompositeState(worn));
            if (how.contains(How.OVER_SKY)) TYPES_OVER_SKY.add(out);
            return out;
        });
        *///?}
    }

    //? if >=1.21.5 {
    private static RenderPipeline pipeline(String name, Look.Kind kind, Set<How> how) {
        Identifier shader = id("core/look");
        //? if >=26.3 {
        VertexFormat format = how.contains(How.SPECIAL_GLINT) ? DefaultVertexFormat.ENTITY_GLINT_SPECIAL : DefaultVertexFormat.ENTITY;
        //?} else
        /*VertexFormat format = DefaultVertexFormat.ENTITY;*/
        //? if >=1.21.6 {
        var b = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET);
        //?} else
        /*var b = RenderPipeline.builder(RenderPipelines.MATRICES_COLOR_FOG_LIGHT_DIR_SNIPPET);*/
        b.withLocation(id("pipeline/look_" + name)).withVertexShader(shader).withFragmentShader(shader).withShaderDefine("LOOK_INDEX", kind.ordinal()).withCull(false);
        //? if >=26.2 {
        b.withBindGroupLayout(BindGroupLayouts.LIGHTING).withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2).withBindGroupLayout(LookUniforms.LAYOUT)
                .withVertexBinding(0, format).withPrimitiveTopology(PrimitiveTopology.QUADS);
        //?} else {
        /*b.withSampler("Sampler0").withSampler("Sampler1").withSampler("Sampler2").withVertexFormat(format, VertexFormat.Mode.QUADS);
        //? if >=1.21.6
        b.withUniform("Lighting", UniformType.UNIFORM_BUFFER);
        *///?}
        //? if >=26.1
        b.withDepthStencilState(DepthStencilState.DEFAULT);
        if (how.contains(How.ATLAS)) b.withShaderDefine("ATLAS");
        if (how.contains(How.OVER_SKY)) SkyBlocks.overSky(b);
        else b/*? if >=26.1 {*/.withColorTargetState(ColorTargetState.DEFAULT)/*?}*/.withShaderDefine("OPAQUE");
        RenderPipeline out = b.build();
        //? if <26.3
        /*OldIrisLooks.add(out, b, kind, how.contains(How.ATLAS));*/
        return out;
    }
    //?}

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, path); }
}
