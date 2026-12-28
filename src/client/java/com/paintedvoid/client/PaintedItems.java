package com.paintedvoid.client;

import com.paintedvoid.PaintKeys;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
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

    private PaintedItems() {}

    public static synchronized void clearCache() {
        CACHE.clear();
    }

    /** @return quads to draw for this item, which are none if it isn't painted */
    public static synchronized ItemQuads quadsFor(Item item, ItemQuads original) {
        if (!PaintFlag.painted(item)) return PaintFlag.visible(item) ? original : ItemQuads.EMPTY;
        return CACHE.computeIfAbsent(original, k -> new IdentityHashMap<>()).computeIfAbsent(item, i -> {
            Identifier key = ClientPaints.keyOf(i);
            if (key == null || !PaintSheet.contains(key)) return original;
            TextureAtlas atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
            return ItemQuads.split(paint(key, original.all(), PaintSheet.faces(key, atlas::getSprite)));
        });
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
