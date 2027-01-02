package com.paintedvoid.client;

import com.paintedvoid.PaintKeys.MobLayer;
import com.paintedvoid.PaintOption;
import com.paintedvoid.client.compat.Drawing;
import com.paintedvoid.client.compat.MobStates;
import com.paintedvoid.client.compat.PosedModel;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;

/**
 * How mobs look when the host wants them to be drawn.
 * Unpainted ones look like the sky or another look over it, the same way as blocks (see SkyBlocks): first they only block the view, and that before anything else is drawn.
 * What the game calls the state of a mob is any object here, see MobStates.
 */
public final class MobRender {
    private MobRender() {}

    /** What the game uses for bodies that are invisible, but not to this player. */
    private static final int GHOST = 0x26FFFFFF;

    /** The key of a mob that doesn't have its normal look, or null. */
    private static Identifier changed(Object state) {
        if (!ClientOptions.is(PaintOption.DRAW_MOBS)) return null;
        Identifier key = MobStates.key(state);
        return key != null && (ClientPaints.get(key) != null || ClientOptions.is(PaintOption.HIDE_UNPAINTED_MOBS)) ? key : null;
    }

    /** Does its body have the look of unpainted mobs, at least where it's clear? */
    public static boolean hasLook(Object state) { return ClientOptions.is(PaintOption.HIDE_UNPAINTED_MOBS) && changed(state) != null && !MobStates.isInvisible(state); }

    /** A mob or a layer that's being drawn right now. They draw themselves in many ways, so only the texture is swapped in the end, in replace(). */
    private interface Swap {
        void draw(Drawing to, PosedModel model, Identifier texture, int light, int overlay, int tint, int outline);
    }

    // models are only collected on the render thread
    private static Swap swap;

    /** Could replace() draw something else now? */
    public static boolean isSwapping() { return swap != null || MobShape.isCapturing(); }

    /** The game draws a mob, beginning with its body. Other mods can stop it at any time. */
    public static void draw(Drawing all, Object state, Runnable drawing) {
        startBody(all, state);
        try {
            drawing.run();
        } finally {
            endBody();
        }
    }

    private static void startBody(Drawing all, Object state) {
        Identifier key = MobShape.isCapturing() ? null : changed(state);
        swap = key == null ? null : (to, model, texture, light, overlay, tint, outline) -> {
            Identifier paint = ShapeTextures.mob(key);
            boolean invisible = MobStates.isInvisible(state);
            // clear pixels of a painted mob have the look of unpainted ones too
            if (ClientOptions.is(PaintOption.HIDE_UNPAINTED_MOBS) && !invisible) all.look(Look.Kind.ENTITY, model, texture, light, overlay);
            if (paint != null) to.model(model, invisible ? Drawing.ghost(paint) : Drawing.painted(paint), light, overlay, invisible ? GHOST : -1, outline);
            else if (outline != 0) to.model(model, Drawing.outline(texture), light, overlay, -1, outline);
        };
        MobShape.startBody();
    }

    private static void endBody() {
        swap = null;
        MobShape.endBody();
    }

    /** Draws something that a mob wears with its painting, or with the look of unpainted mobs. */
    public static void drawLayer(RenderLayer<?, ?> layer, Object state, Drawing all, Runnable drawing) {
        endBody();
        if (MobShape.isCapturing()) {
            if (MobShape.wants(MobStates.layerOf(layer, state))) drawing.run();
            return;
        }
        MobLayer kind = ClientOptions.is(PaintOption.DRAW_MOBS) && ClientPaints.knowsMobLayers() && !MobStates.isInvisible(state) ? MobStates.layerOf(layer, state) : null;
        Identifier body = kind == null ? null : MobStates.key(state);
        if (body == null) {
            if (!hidesLayer(layer, state)) drawing.run();
            return;
        }
        Identifier paint = ShapeTextures.mob(kind.of(body));
        if (paint == null && !ClientOptions.is(PaintOption.HIDE_UNPAINTED_MOBS)) {
            drawing.run();
            return;
        }
        boolean tinted = MobStates.isDyed(state);
        swap = (to, model, texture, light, overlay, tint, outline) -> {
            if (paint != null) {
                to.model(model, Drawing.painted(paint), light, overlay, tinted ? tint : -1, outline);
            } else {
                all.look(Look.Kind.ENTITY, model, texture, light, overlay);
                if (outline != 0) to.model(model, Drawing.outline(texture), light, overlay, -1, outline);
            }
        };
        try {
            drawing.run();
        } finally {
            swap = null;
        }
    }

    /** The game is about to draw a model. @param to with the order that it was meant to have. @return whether it was drawn in another way instead */
    public static boolean replace(Drawing to, PosedModel model, RenderType type, int light, int overlay, int tint, int outline) {
        if (MobShape.isCapturing()) {
            MobShape.capture(model, Drawing.textureOf(type), tint);
            return true;
        }
        Swap with = swap;
        Identifier texture = with == null ? null : Drawing.textureOf(type);
        if (texture == null) return false;
        swap = null; // these are drawn as they are
        try {
            with.draw(to, model, texture, light, overlay, tint, outline);
            return true;
        } finally {
            swap = with;
        }
    }

    /** Armour, held items and such still show. */
    private static boolean hidesLayer(RenderLayer<?, ?> layer, Object state) { return changed(state) != null && MobStates.isPartOfLook(layer, state); }
}
