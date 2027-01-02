package com.paintedvoid.client;

import com.paintedvoid.PaintKeys;
import com.paintedvoid.client.compat.BakedQuads;
import com.paintedvoid.client.compat.Textures;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class PaintedItems {
    // Item models are rendered on the render thread only, so a plain map + sync is plenty.
    private static final Map<Object, Map<Item, Object>> CACHE = new IdentityHashMap<>();
    private static final Map<Object, Object> UNPAINTED = new IdentityHashMap<>();

    private PaintedItems() {}

    public static synchronized void clearCache() {
        CACHE.clear();
        UNPAINTED.clear();
    }

    /** Does it have the look of unpainted items? */
    public static boolean isUnpainted(Item item) { return !PaintFlag.visible(item); }

    /**
     * @param original the sides of the normal model
     * @param split how to get them out of there
     * @param join the opposite of that
     * @return what to draw for this item
     */
    @SuppressWarnings("unchecked")
    public static synchronized <Q> Q quadsFor(Item item, Q original, Function<Q, List<BakedQuad>> split, Function<List<BakedQuad>, Q> join) {
        if (!PaintFlag.painted(item)) {
            if (!isUnpainted(item)) return original;
            return (Q) UNPAINTED.computeIfAbsent(original, o -> join.apply(split.apply(original).stream().map(PaintedItems::unpainted).toList()));
        }
        return (Q) CACHE.computeIfAbsent(original, k -> new IdentityHashMap<>()).computeIfAbsent(item, i -> {
            Identifier key = ClientPaints.keyOf(i);
            if (key == null || !PaintSheet.contains(key)) return original;
            TextureAtlas atlas = Textures.blocks();
            return join.apply(paint(key, split.apply(original), PaintSheet.faces(key, atlas::getSprite)));
        });
    }

    /** The normal texture says which parts are see-through. The shader also has to know where that starts, so it's added to the UVs as whole numbers (see look.fsh). */
    private static BakedQuad unpainted(BakedQuad q) {
        TextureAtlasSprite sprite = BakedQuads.sprite(q);
        int x = start(sprite.getU0(), sprite.getU1(), sprite.contents().width()), y = start(sprite.getV0(), sprite.getV1(), sprite.contents().height());
        float[][] uv = new float[4][];
        for (int i = 0; i < 4; i++) uv[i] = new float[]{BakedQuads.u(q, i) + x, BakedQuads.v(q, i) + y};
        return BakedQuads.withItemLook(q, uv);
    }

    /** How many pixels of its 16x16 tile are in front of a sprite. */
    private static int start(float from, float to, int size) {
        return Math.round(from * size / (to - from)) % 16;
    }

    private static List<BakedQuad> paint(Identifier key, List<BakedQuad> original, TextureAtlasSprite[] faces) {
        if (PaintKeys.isBedKey(key)) return BedShape.quads(original, BedShape.pieceOf(original), Direction.NORTH, faces);
        int[] px = ClientPaints.get(key);
        if (faces.length > 1) {
            // torches, flowers, doors etc. have a flat item
            List<BakedQuad> icon = px == null ? null : ItemThickness.buildIcon(original, faces, BlockShape.of(key).icon(px));
            return icon != null ? icon : Retexture.quads(original, q -> faces[BakedQuads.side(q).ordinal()]);
        }
        List<BakedQuad> thick = px == null ? null : ItemThickness.build(original, faces[0], px);
        return thick != null ? thick : Retexture.quads(original, q -> faces[0]);
    }
}
