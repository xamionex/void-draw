package com.paintedvoid.client;

import com.paintedvoid.PaintKeys;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.item.Item;
import net.minecraft.util.Identifier;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class PaintedItems {
    // Item models are rendered on the render thread only, so a plain map + sync is plenty.
    private static final Map<List<BakedQuad>, Map<Item, List<BakedQuad>>> CACHE = new IdentityHashMap<>();

    private PaintedItems() {}

    public static synchronized void clearCache() {
        CACHE.clear();
    }

    public static Sprite sprite(Identifier key) {
        Sprite s = MinecraftClient.getInstance().getSpriteAtlas(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE).apply(PaintKeys.spriteId(key));
        return s.getContents().getId().equals(PaintKeys.spriteId(key)) ? s : null;
    }

    /** @return quads to draw for this item, or null to draw nothing */
    public static synchronized List<BakedQuad> quadsFor(Item item, List<BakedQuad> original) {
        if (!PaintFlag.painted(item)) return null;
        return CACHE.computeIfAbsent(original, k -> new IdentityHashMap<>()).computeIfAbsent(item, i -> {
            Identifier key = PaintKeys.of(i);
            Sprite s = key == null ? null : sprite(key);
            if (s == null) return original;
            int[] px = ClientPaints.get(key);
            if (px != null && PaintKeys.faces(key) == 1) {
                List<BakedQuad> thick = ItemThickness.build(original, s, px);
                if (thick != null) return thick;
            }
            return Retexture.quads(original, s, PaintKeys.faces(key), q -> q.face().ordinal());
        });
    }
}
