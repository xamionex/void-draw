package com.paintedvoid.client;

import com.paintedvoid.PaintKeys;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class PaintedItems {
    // Item models are rendered on the render thread only, so a plain map + sync is plenty.
    private static final Map<ItemQuads, Map<Item, ItemQuads>> CACHE = new IdentityHashMap<>();

    private static final Map<ItemQuads, ItemQuads> UNPAINTED = new IdentityHashMap<>();

    private PaintedItems() {}

    public static synchronized void clearCache() {
        CACHE.clear();
        UNPAINTED.clear();
    }

    /** @return quads to draw for this item, which have the look of unpainted items if it isn't painted */
    public static synchronized ItemQuads quadsFor(Item item, ItemQuads original) {
        if (!PaintFlag.painted(item)) {
            if (PaintFlag.visible(item)) return original;
            return UNPAINTED.computeIfAbsent(original, o -> ItemQuads.split(o.all().stream().map(PaintedItems::unpainted).toList()));
        }
        return CACHE.computeIfAbsent(original, k -> new IdentityHashMap<>()).computeIfAbsent(item, i -> {
            Identifier key = ClientPaints.keyOf(i);
            if (key == null || !PaintSheet.contains(key)) return original;
            TextureAtlas atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
            return ItemQuads.split(paint(key, original.all(), PaintSheet.faces(key, atlas::getSprite)));
        });
    }

    /** The normal texture says which parts are see-through. The shader also has to know where that starts, so it's added to the UVs as whole numbers (see look.fsh). */
    private static BakedQuad unpainted(BakedQuad q) {
        TextureAtlasSprite sprite = q.materialInfo().sprite();
        int x = start(sprite.getU0(), sprite.getU1(), sprite.contents().width()), y = start(sprite.getV0(), sprite.getV1(), sprite.contents().height());
        long[] uv = new long[4];
        for (int i = 0; i < 4; i++) uv[i] = UVPair.pack(UVPair.unpackU(q.packedUV(i)) + x, UVPair.unpackV(q.packedUV(i)) + y);
        Identifier atlas = sprite.atlasLocation();
        var look = new BakedQuad.MaterialInfo(sprite, q.materialInfo().layer(), LookTypes.item(atlas), LookTypes.item(atlas), LookTypes.itemGlintSpecial(atlas), -1, null, 0);
        return new BakedQuad(q.position0(), q.position1(), q.position2(), q.position3(), uv[0], uv[1], uv[2], uv[3], q.direction(), look);
    }

    /** How many pixels of its 16x16 tile are in front of a sprite. */
    private static int start(float from, float to, int size) {
        return Math.round(from * size / (to - from)) % 16;
    }

    private static List<BakedQuad> paint(Identifier key, List<BakedQuad> original, Material.Baked[] faces) {
        if (PaintKeys.isBedKey(key)) return BedShape.quads(original, BedShape.pieceOf(original), Direction.NORTH, faces);
        int[] px = ClientPaints.get(key);
        if (faces.length > 1) {
            // torches, flowers, doors etc. have a flat item
            List<BakedQuad> icon = px == null ? null : ItemThickness.buildIcon(original, faces, BlockShape.of(key).icon(px));
            return icon != null ? icon : Retexture.quads(original, q -> faces[q.direction().ordinal()]);
        }
        List<BakedQuad> thick = px == null ? null : ItemThickness.build(original, faces[0], px);
        return thick != null ? thick : Retexture.quads(original, q -> faces[0]);
    }
}
