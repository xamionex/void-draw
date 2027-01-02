package com.paintedvoid.client;

import com.paintedvoid.PaintOption;
import com.paintedvoid.client.compat.Drawing;
import com.paintedvoid.client.compat.LookTypes;
import com.paintedvoid.client.compat.PosedModel;
import com.paintedvoid.client.compat.SignModels;
import com.paintedvoid.client.compat.SpecialModels;
import com.paintedvoid.client.compat.SpecialModels.Piece;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

/**
 * Draws the models of chests, heads and so on with their paintings (see ModelShape).
 * The game goes on drawing them in its own way, and this swaps what it draws in the meantime (see ModelMixin).
 */
public final class ModelPaint {
    private ModelPaint() {}

    // models are only collected on the render thread
    private static Block block;
    private static Drawing to;
    private static Look.Kind kind;

    /** Could replace() draw something else now? */
    public static boolean isSwapping() { return block != null; }

    /** Does it have the look of unpainted blocks, at least where it's clear? */
    public static boolean hasLook(Block block) { return ModelShape.isChanged(block) && blocksView(block); }

    /** Other mods can draw blocks like chests in their own way. This is for those that they have to leave to the game, because they're painted or hidden. */
    public static boolean isOurs(Block block) {
        return ModelShape.isChanged(block) || SignModels.isDrawnByGame(block) && (PaintFlag.painted(block) || !PaintFlag.visible(block));
    }

    /** Nothing shows through the clear parts of beds, just like in the versions where they're normal blocks. */
    private static boolean blocksView(Block block) { return block instanceof BedBlock || ClientOptions.is(PaintOption.HIDE_UNPAINTED_BLOCKS); }

    /** @param as whose look it has while it's not painted. Painted blocks also have it where they're clear, and painted items are see-through there. */
    public static void draw(Block of, Drawing to, Look.Kind as, Runnable drawing) {
        if (!ModelShape.isChanged(of) && !isElsewhere(of)) {
            drawing.run();
            return;
        }
        Block blockBefore = block;
        Drawing toBefore = ModelPaint.to;
        Look.Kind kindBefore = kind;
        block = of;
        ModelPaint.to = to;
        kind = as;
        try {
            drawing.run();
        } finally {
            block = blockBefore;
            ModelPaint.to = toBefore;
            kind = kindBefore;
        }
    }

    /** Is the painting already part of the chunk? */
    private static boolean isElsewhere(Block block) { return SignModels.isDrawnByGame(block) && PaintFlag.painted(block); }

    /** The game is about to draw a model. @param sprite its texture if it's in an atlas. @return whether it was drawn with its painting instead */
    public static boolean replace(PosedModel model, int light, int overlay, @Nullable TextureAtlasSprite sprite, int outline) {
        Block of = block;
        if (of == null) return false;
        if (isElsewhere(of)) return true;
        block = null; // these are drawn as they are
        try {
            Identifier texture = sprite == null ? null : sprite.contents().name();
            Piece piece = ModelShape.of(of).piece(model.part(), texture);
            // patterns of banners show on top of the painting, but not the colour below them
            if (piece == null) return !PaintFlag.painted(of) || SpecialModels.BANNER_COLOR.equals(texture);
            Identifier paint = ShapeTextures.model(of, piece);
            if (kind == Look.Kind.ITEM && paint == null) to.model(model, LookTypes.model(kind, piece.file()), light, overlay, -1, outline);
            else if (kind != Look.Kind.ITEM && blocksView(of)) to.look(kind, model, piece.file(), light, overlay);
            if (paint != null) to.model(model, Drawing.paintedOutside(paint), light, overlay, -1, outline);
            return true;
        } finally {
            block = of;
        }
    }
}
