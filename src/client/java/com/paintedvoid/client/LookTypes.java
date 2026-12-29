package com.paintedvoid.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.paintedvoid.PaintedVoid;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/** Draws models and items with the look of unpainted ones. Their normal texture only says which parts are see-through. */
public final class LookTypes {
    private LookTypes() {}

    /** @param atlas is the texture an atlas of many items? */
    record Use(Look.Kind kind, boolean atlas) {}

    private static final Map<RenderPipeline, Use> USES = new IdentityHashMap<>();

    /** @return null if this isn't one of these pipelines */
    static Use use(RenderPipeline pipeline) { return USES.get(pipeline); }

    /** In the world, it goes over the sky that's on the screen already. */
    private static final Function<Identifier, RenderType> MOB = overSky("mob", Look.Kind.ENTITY), BLOCK_MODEL = overSky("block_model", Look.Kind.BLOCK);
    private static final Function<Identifier, RenderType> ITEM_MODEL = type("item_model", opaque("item_model", Look.Kind.ITEM, DefaultVertexFormat.ENTITY, false), s -> s);
    private static final Function<Identifier, RenderType> WORN = type("worn", opaque("worn", Look.Kind.ITEM, DefaultVertexFormat.ENTITY, false),
            s -> s.setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING).affectsCrumbling().setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE));
    private static final Function<Identifier, RenderType> ITEM = type("item", opaque("item", Look.Kind.ITEM, DefaultVertexFormat.ENTITY, true), s -> s);
    private static final Function<Identifier, RenderType> ITEM_GLINT_SPECIAL = type("item_glint_special", opaque("item_glint_special", Look.Kind.ITEM, DefaultVertexFormat.ENTITY_GLINT_SPECIAL, true), s -> s);

    /** In menus there's no sky behind mobs and blocks either. */
    private static final Function<Identifier, RenderType> MOB_PREVIEW = type("mob_preview", opaque("mob_preview", Look.Kind.ENTITY, DefaultVertexFormat.ENTITY, false), s -> s);
    private static final Function<Identifier, RenderType> BLOCK_PREVIEW = type("block_preview", opaque("block_preview", Look.Kind.BLOCK, DefaultVertexFormat.ENTITY, false), s -> s);

    /** For menus, see LookPreview. */
    static RenderType preview(Look.Kind kind, Identifier texture) {
        return (switch (kind) {
            case ENTITY -> MOB_PREVIEW;
            case BLOCK -> BLOCK_PREVIEW;
            case ITEM -> ITEM_MODEL;
        }).apply(texture);
    }

    /** A whole model of a mob, block or item. */
    static RenderType model(Look.Kind kind, Identifier texture) {
        return (switch (kind) {
            case ENTITY -> MOB;
            case BLOCK -> BLOCK_MODEL;
            case ITEM -> ITEM_MODEL;
        }).apply(texture);
    }

    public static RenderType shield() { return ITEM_MODEL.apply(Identifier.withDefaultNamespace("textures/entity/shield/shield_base_nopattern.png")); }

    public static RenderType worn(Identifier texture) { return WORN.apply(texture); }

    /** For the sides of items, see PaintedItems. */
    static RenderType item(Identifier atlas) { return ITEM.apply(atlas); }

    /** Compasses and clocks have more data for their glint, so they can't be drawn like the others. */
    static RenderType itemGlintSpecial(Identifier atlas) { return ITEM_GLINT_SPECIAL.apply(atlas); }

    private static Function<Identifier, RenderType> overSky(String name, Look.Kind kind) {
        return type(name, remember(builder(name, kind, DefaultVertexFormat.ENTITY).withColorTargetState(SkyBlocks.OVER_SKY).build(), kind, false), RenderSetup.RenderSetupBuilder::withForcedSolidModelPhase);
    }

    private static RenderPipeline opaque(String name, Look.Kind kind, VertexFormat format, boolean atlas) {
        RenderPipeline.Builder b = builder(name, kind, format).withColorTargetState(ColorTargetState.DEFAULT).withShaderDefine("OPAQUE");
        if (atlas) b.withShaderDefine("ATLAS");
        return remember(b.build(), kind, atlas);
    }

    private static RenderPipeline remember(RenderPipeline pipeline, Look.Kind kind, boolean atlas) {
        USES.put(pipeline, new Use(kind, atlas));
        return pipeline;
    }

    private static RenderPipeline.Builder builder(String name, Look.Kind kind, VertexFormat format) {
        Identifier shader = id("core/look");
        return RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET).withLocation(id("pipeline/look_" + name)).withVertexShader(shader).withFragmentShader(shader)
                .withShaderDefine("LOOK_INDEX", kind.ordinal())
                .withBindGroupLayout(BindGroupLayouts.LIGHTING).withBindGroupLayout(BindGroupLayouts.SAMPLER0_SAMPLER1_SAMPLER2).withBindGroupLayout(LookUniforms.LAYOUT)
                .withVertexBinding(0, format).withPrimitiveTopology(PrimitiveTopology.QUADS).withCull(false).withDepthStencilState(DepthStencilState.DEFAULT);
    }

    private static Function<Identifier, RenderType> type(String name, RenderPipeline pipeline, UnaryOperator<RenderSetup.RenderSetupBuilder> more) {
        return Util.memoize(texture -> RenderType.create("paintedvoid_look_" + name,
                more.apply(RenderSetup.nonOitBuilder(pipeline).withTexture("Sampler0", texture).useLightmap().useOverlay()).createRenderSetup()));
    }

    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath(PaintedVoid.MOD_ID, path); }
}
