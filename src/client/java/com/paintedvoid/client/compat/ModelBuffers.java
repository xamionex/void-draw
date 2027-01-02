package com.paintedvoid.client.compat;

//? if <1.21.9 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.paintedvoid.client.MobRender;
import com.paintedvoid.client.ModelPaint;
import com.paintedvoid.client.mixin.SpriteCoordinateExpanderAccessor;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.OutlineBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.SpriteCoordinateExpander;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
*///?}

/**
 * Before 1.21.9, the game draws the boxes of its models right away into something that only takes corners, and the texture is already settled by then.
 * This goes in between and remembers the texture, so that a model can still be swapped when it's about to be drawn (see ModelPartMixin).
 */
public final class ModelBuffers/*? if <1.21.9 {*//* implements MultiBufferSource*//*?}*/ {
    //? if >=1.21.9 {
    private ModelBuffers() {}
    //?} else {
    /*private final MultiBufferSource to;

    private ModelBuffers(MultiBufferSource to) { this.to = to; }

    /^* Costs nothing while the game isn't drawing something that's swapped. ^/
    public static MultiBufferSource watch(MultiBufferSource to) { return to instanceof ModelBuffers ? to : new ModelBuffers(to); }

    static MultiBufferSource real(MultiBufferSource buffers) { return buffers instanceof ModelBuffers watched ? watched.to : buffers; }

    @Override
    public VertexConsumer getBuffer(RenderType type) { return MobRender.isSwapping() || ModelPaint.isSwapping() ? new Watched(to, type) : to.getBuffer(type); }

    /^* @return whether the model was drawn in another way instead ^/
    public static boolean replace(ModelPart part, PoseStack pose, VertexConsumer into, int light, int overlay, int tint) {
        TextureAtlasSprite sprite = null;
        if (into instanceof SpriteCoordinateExpander) {
            var expander = (SpriteCoordinateExpanderAccessor) into;
            into = expander.paintedvoid$getDelegate();
            sprite = expander.paintedvoid$getSprite();
        }
        if (!(into instanceof Watched watched)) return false;
        PosedModel model = new PosedModel(part, pose);
        // the game adds the line around glowing mobs by itself, this only tells whether there is one
        int outline = watched.to instanceof OutlineBufferSource ? -1 : 0;
        return ModelPaint.replace(model, light, overlay, sprite, outline) || MobRender.replace(new Drawing(watched.to), model, watched.type, light, overlay, tint, outline);
    }

    /^* What isn't swapped goes on from here. Other things can be drawn in between, which ends what was started, so this always asks again. ^/
    private static final class Watched implements VertexConsumer {
        final MultiBufferSource to;
        final RenderType type;
        private VertexConsumer now;

        Watched(MultiBufferSource to, RenderType type) {
            this.to = to;
            this.type = type;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            now = to.getBuffer(type);
            now.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            now.setColor(r, g, b, a);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            now.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            now.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            now.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            now.setNormal(x, y, z);
            return this;
        }
    }

    /^* Where things go that shouldn't show. Every one has to be a new object, because the game refuses to draw into the same one twice. ^/
    static final class Nothing implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) { return this; }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) { return this; }

        @Override
        public VertexConsumer setUv(float u, float v) { return this; }

        @Override
        public VertexConsumer setUv1(int u, int v) { return this; }

        @Override
        public VertexConsumer setUv2(int u, int v) { return this; }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
    *///?}
}
