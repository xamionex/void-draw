package com.paintedvoid.client;

import com.mojang.blaze3d.platform.Transparency;
import com.paintedvoid.PaintKeys;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;

/**
 * Flat items (tools, ingots, food...) in Minecraft are a 1-pixel-thick slab: a front, a back,
 * and little side walls around every opaque pixel. Those walls come from the normal texture, so
 * for a painting they're rebuilt here from the painted pixels.
 */
public final class ItemThickness {
    private ItemThickness() {}

    private static final float Z0 = 7.5f / 16f, Z1 = 8.5f / 16f;

    /** @return the painted item with thickness, or null if this isn't a normal flat item model */
    public static List<BakedQuad> build(List<BakedQuad> original, Material.Baked paint, int[] px) {
        BakedQuad[] sides = frontAndBack(original);
        if (sides == null) return null;
        List<BakedQuad> out = new ArrayList<>();
        out.add(Retexture.quad(sides[0], paint));
        out.add(Retexture.quad(sides[1], paint));
        int[] pixels = new int[PaintKeys.PIXELS];
        for (int i = 0; i < pixels.length; i++) pixels[i] = px[i] >>> 24 == 0 ? -1 : i;
        walls(out, new Material.Baked[]{paint}, pixels);
        return out;
    }

    /**
     * Same for the flat item of a block, which shows what the painted block looks like.
     * @param icon for each pixel which one of the painting it shows, or -1 (see BlockShape)
     */
    public static List<BakedQuad> buildIcon(List<BakedQuad> original, Material.Baked[] faces, int[] icon) {
        if (frontAndBack(original) == null) return null;
        List<BakedQuad> out = new ArrayList<>();
        int n = PaintKeys.SIZE;
        for (int i = 0; i < icon.length; i++) {
            if (icon[i] < 0) continue;
            float x0 = i % n / 16f, x1 = x0 + 1 / 16f, yt = 1 - i / n / 16f, yb = yt - 1 / 16f;
            pixel(out, faces, Direction.SOUTH, icon[i], x0, yb, Z1, x1, yb, Z1, x1, yt, Z1, x0, yt, Z1);
            pixel(out, faces, Direction.NORTH, icon[i], x1, yb, Z0, x0, yb, Z0, x0, yt, Z0, x1, yt, Z0);
        }
        walls(out, faces, icon);
        return out;
    }

    /** The two large sides, or null if this isn't a normal flat item model. */
    private static BakedQuad[] frontAndBack(List<BakedQuad> original) {
        BakedQuad front = null, back = null;
        for (BakedQuad q : original) {
            float[] b = bounds(q);
            if (b[2] < Z0 - 0.01f || b[5] > Z1 + 0.01f) return null; // something sticks out: not a flat item
            boolean full = b[0] < 0.01f && b[3] > 0.99f && b[1] < 0.01f && b[4] > 0.99f;
            if (full && q.direction() == Direction.SOUTH && front == null) front = q;
            if (full && q.direction() == Direction.NORTH && back == null) back = q;
        }
        return front == null || back == null ? null : new BakedQuad[]{front, back};
    }

    private static void walls(List<BakedQuad> out, Material.Baked[] faces, int[] px) {
        int n = PaintKeys.SIZE;
        for (int y = 0; y < n; y++)
            for (int x = 0; x < n; x++) {
                if (clear(px, x, y)) continue;
                int p = px[y * n + x];
                float x0 = x / 16f, x1 = (x + 1) / 16f, yt = 1 - y / 16f, yb = 1 - (y + 1) / 16f;
                if (clear(px, x, y - 1)) pixel(out, faces, Direction.UP, p, x0, yt, Z1, x1, yt, Z1, x1, yt, Z0, x0, yt, Z0);
                if (clear(px, x, y + 1)) pixel(out, faces, Direction.DOWN, p, x0, yb, Z0, x1, yb, Z0, x1, yb, Z1, x0, yb, Z1);
                if (clear(px, x - 1, y)) pixel(out, faces, Direction.WEST, p, x0, yb, Z0, x0, yb, Z1, x0, yt, Z1, x0, yt, Z0);
                if (clear(px, x + 1, y)) pixel(out, faces, Direction.EAST, p, x1, yb, Z1, x1, yb, Z0, x1, yt, Z0, x1, yt, Z1);
            }
    }

    private static boolean clear(int[] px, int x, int y) {
        int n = PaintKeys.SIZE;
        return x < 0 || y < 0 || x >= n || y >= n || px[y * n + x] < 0;
    }

    /** One side of a pixel, coloured like its pixel. The corners go round counterclockwise as seen from the outside. */
    private static void pixel(List<BakedQuad> out, Material.Baked[] faces, Direction side, int pixel, float... v) {
        Material.Baked paint = faces[pixel / PaintKeys.PIXELS];
        int px = pixel % PaintKeys.SIZE, py = pixel % PaintKeys.PIXELS / PaintKeys.SIZE;
        long uv = UVPair.pack(paint.sprite().getU((px + 0.5f) / 16f), paint.sprite().getV((py + 0.5f) / 16f));
        out.add(new BakedQuad(new Vector3f(v[0], v[1], v[2]), new Vector3f(v[3], v[4], v[5]), new Vector3f(v[6], v[7], v[8]), new Vector3f(v[9], v[10], v[11]),
                uv, uv, uv, uv, side, BakedQuad.MaterialInfo.of(paint, Transparency.TRANSPARENT, -1, null, 0)));
    }

    private static float[] bounds(BakedQuad q) {
        float[] b = {9, 9, 9, -9, -9, -9};
        for (int i = 0; i < 4; i++) {
            Vector3fc p = q.position(i);
            for (int c = 0; c < 3; c++) {
                b[c] = Math.min(b[c], p.get(c));
                b[c + 3] = Math.max(b[c + 3], p.get(c));
            }
        }
        return b;
    }
}
