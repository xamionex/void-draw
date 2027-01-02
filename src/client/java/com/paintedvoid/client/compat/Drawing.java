package com.paintedvoid.client.compat;

import com.paintedvoid.client.Look;
import com.paintedvoid.client.mixin.RenderSetupAccessor;
import com.paintedvoid.client.mixin.RenderTypeAccessor;
import com.paintedvoid.client.mixin.TextureBindingAccessor;
//? if >=1.21.9
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Where the game wants its models to be drawn. */
public final class Drawing {
    //? if >=1.21.9 {
    /** Everything with this order is drawn right after the sky (see LevelRendererMixin). */
    public static final int SKY_ORDER = -10_000;
    //?}

    private final OrderedSubmitNodeCollector to;

    //? if >=1.21.9 {
    public Drawing(OrderedSubmitNodeCollector to) { this.to = to; }
    //?} else
    /*public Drawing(MultiBufferSource to) { this.to = ModelBuffers.real(to); }*/

    /** What the game has to draw into so that MobRender and ModelPaint can change it. */
    //? if >=1.21.9 {
    public static SubmitNodeCollector watched(SubmitNodeCollector to) { return to; }
    //?} else
    /*public static MultiBufferSource watched(MultiBufferSource to) { return ModelBuffers.watch(to); }*/

    /**
     * @param tint a color that's added to the texture
     * @param outline the color of the line around a glowing mob, or 0
     */
    public void model(PosedModel m, RenderType type, int light, int overlay, int tint, int outline) { model(to, m, type, light, overlay, tint, outline); }

    /** Draws it with the look of unpainted blocks or mobs, which comes before everything else. */
    public void look(Look.Kind kind, PosedModel m, Identifier normalTexture, int light, int overlay) {
        //? if >=1.21.9 {
        var to = ((SubmitNodeCollector) this.to).order(SKY_ORDER);
        //?}
        model(to, m, LookTypes.model(kind, normalTexture), light, overlay, -1, 0);
    }

    private static void model(OrderedSubmitNodeCollector to, PosedModel m, RenderType type, int light, int overlay, int tint, int outline) {
        //? if >=26.3 {
        to.submitModel(m.model, m.state, m.pose, type, light, overlay, tint, null, outline);
        //?} else if >=1.21.9 {
        /*to.submitModel(m.model, m.state, m.pose, type, light, overlay, tint, null, outline, null);
        *///?} else {
        /*var into = to.getBuffer(type);
        for (PosedModel.Part p : m.parts) p.part().render(p.pose(), into, light, overlay, tint);
        *///?}
    }

    // ------------------------------------------------------------------ in which way

    //? if >=26.1 {
    public static RenderType painted(Identifier texture) { return RenderTypes.entityCutout(texture); }
    //?} else
    /*public static RenderType painted(Identifier texture) { return RenderTypes.entityCutoutNoCull(texture); }*/

    /** Only the outer sides. */
    //? if >=26.1 {
    public static RenderType paintedOutside(Identifier texture) { return RenderTypes.entityCutoutCull(texture); }
    //?} else
    /*public static RenderType paintedOutside(Identifier texture) { return RenderTypes.entityCutout(texture); }*/

    /** For bodies that only show a little. */
    //? if >=26.3 {
    public static RenderType ghost(Identifier texture) { return RenderTypes.entityTranslucentCull(texture); }
    //?} else if >=26.1 {
    /*public static RenderType ghost(Identifier texture) { return RenderTypes.entityTranslucentCullItemTarget(texture); }
    *///?} else
    /*public static RenderType ghost(Identifier texture) { return RenderTypes.itemEntityTranslucentCull(texture); }*/

    public static RenderType outline(Identifier texture) { return RenderTypes.outline(texture); }

    /** The texture that it uses, or null. */
    public static Identifier textureOf(RenderType type) {
        //? if >=1.21.11 {
        Object binding = ((RenderSetupAccessor) (Object) ((RenderTypeAccessor) type).paintedvoid$state()).paintedvoid$textures().get("Sampler0");
        return binding == null ? null : ((TextureBindingAccessor) binding).paintedvoid$location();
        //?} else {
        /*if (!(type instanceof RenderTypeAccessor composite)) return null;
        return ((TextureBindingAccessor) ((RenderSetupAccessor) (Object) composite.paintedvoid$state()).paintedvoid$texture()).paintedvoid$location().orElse(null);
        *///?}
    }
}
