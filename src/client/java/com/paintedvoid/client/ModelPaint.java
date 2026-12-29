package com.paintedvoid.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintOption;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.UvMapping;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/**
 * Draws the models of chests, heads and so on with their paintings (see ModelShape).
 * The game goes on drawing them in its own way, and this swaps what it draws in the meantime (see SubmitNodeCollectionMixin).
 */
public final class ModelPaint {
    private ModelPaint() {}

    // models are only collected on the render thread
    private static Block block;
    private static SubmitNodeCollector collector;
    private static Look.Kind kind;

    /** @param as whose look it has while it's not painted. Painted blocks also have it where they're clear, and painted items are see-through there. */
    public static void draw(Block of, SubmitNodeCollector to, Look.Kind as, Runnable drawing) {
        if (!ModelShape.isChanged(of)) {
            drawing.run();
            return;
        }
        Block block = ModelPaint.block;
        SubmitNodeCollector collector = ModelPaint.collector;
        Look.Kind kind = ModelPaint.kind;
        ModelPaint.block = of;
        ModelPaint.collector = to;
        ModelPaint.kind = as;
        try {
            drawing.run();
        } finally {
            ModelPaint.block = block;
            ModelPaint.collector = collector;
            ModelPaint.kind = kind;
        }
    }

    /** The game is about to draw a model. @return whether it was drawn with its painting instead */
    public static <S> boolean replace(Model<? super S> model, S state, PoseStack pose, int light, int overlay, UvMapping texture, int outline) {
        Block of = block;
        if (of == null) return false;
        block = null; // these are drawn as they are
        try {
            ModelShape.Piece piece = ModelShape.of(of).piece(model.root(), texture);
            Identifier paint = piece == null ? null : ShapeTextures.model(of, piece);
            // patterns of banners show on top of the painting, but not the colour below them
            if (piece == null) return !PaintFlag.painted(of) || texture instanceof TextureAtlasSprite s && s.contents().name().equals(Sheets.BANNER_PATTERN_BASE.texture());
            if (kind == Look.Kind.ITEM && paint == null) collector.submitModel(model, state, pose, LookTypes.model(kind, piece.file()), light, overlay, outline);
            else if (kind != Look.Kind.ITEM && ClientOptions.is(PaintOption.HIDE_UNPAINTED_BLOCKS)) MobRender.submitLook(kind, collector, model, state, pose, piece.file(), light, overlay);
            if (paint != null) collector.submitModel(model, state, pose, RenderTypes.entityCutoutCull(paint), light, overlay, outline);
            return true;
        } finally {
            block = of;
        }
    }

    /** For items, and for blocks that aren't in the world, like the chest in a minecart. */
    public record Painted<T>(Block block, SpecialModelRenderer<T> original, Look.Kind kind) implements SpecialModelRenderer<T> {
        @Override
        public void submit(T argument, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean glint, int outline) {
            draw(block, collector, kind, () -> original.submit(argument, pose, collector, light, overlay, glint, outline));
        }

        @Override
        public void getExtents(Consumer<Vector3fc> output) { original.getExtents(output); }

        @Override
        public T extractArgument(ItemStack stack) { return original.extractArgument(stack); }
    }
}
