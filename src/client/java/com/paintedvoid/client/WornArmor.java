package com.paintedvoid.client;

import com.paintedvoid.PaintKeys;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Builds the texture for painted armour as worn on a body.
 *
 * Armour textures are 64x32 sheets with one region per side of each box (head, body, arms, legs).
 * Each region gets the painted face for that side (Front, Back, Top...) stretched over it. Only
 * pixels the normal armour texture uses are kept, so the armour keeps its normal shape (a helmet
 * still has a gap for the face, leggings only cover the legs and waist).
 */
public final class WornArmor {
    private WornArmor() {}

    /** u, v, width, height, depth of each box on the 64x32 sheet. */
    private static final int[][] BOXES = {
            {0, 0, 8, 8, 8},    // head
            {32, 0, 8, 8, 8},   // head overlay
            {16, 16, 8, 12, 4}, // body
            {40, 16, 4, 12, 4}, // arms
            {0, 16, 4, 12, 4},  // legs
    };

    private static final Map<Identifier, Identifier> TEXTURES = new HashMap<>();

    /** @return the painted texture to use instead of {@code vanilla}, or {@code vanilla} if it can't be built */
    public static synchronized Identifier texture(Identifier key, Identifier vanilla) {
        int[] px = ClientPaints.get(key);
        if (px == null) return vanilla;
        return TEXTURES.computeIfAbsent(vanilla, v -> build(key, px, v));
    }

    public static synchronized void clear() {
        var tm = MinecraftClient.getInstance().getTextureManager();
        for (Identifier id : TEXTURES.values()) tm.destroyTexture(id);
        TEXTURES.clear();
    }

    private static Identifier build(Identifier key, int[] px, Identifier vanilla) {
        MinecraftClient mc = MinecraftClient.getInstance();
        NativeImage base;
        try (InputStream in = mc.getResourceManager().getResourceOrThrow(vanilla).getInputStream()) {
            base = NativeImage.read(in);
        } catch (Exception e) {
            return vanilla;
        }
        int w = base.getWidth(), h = base.getHeight();
        float sx = w / 64f, sy = h / 32f;
        NativeImage out = new NativeImage(w, h, true);
        for (int[] b : BOXES) {
            int u = b[0], v = b[1], bw = b[2], bh = b[3], d = b[4];
            // region x, y, width, height, painted face (Direction order: 0 bottom 1 top 2 front 3 back 4 right 5 left)
            int[][] regions = {
                    {u + d, v, bw, d, 1},
                    {u + d + bw, v, bw, d, 0},
                    {u, v + d, d, bh, 4},
                    {u + d, v + d, bw, bh, 2},
                    {u + d + bw, v + d, d, bh, 5},
                    {u + 2 * d + bw, v + d, bw, bh, 3},
            };
            for (int[] r : regions) {
                int x0 = Math.round(r[0] * sx), y0 = Math.round(r[1] * sy);
                int rw = Math.round(r[2] * sx), rh = Math.round(r[3] * sy);
                for (int y = 0; y < rh; y++)
                    for (int x = 0; x < rw; x++) {
                        int ix = x0 + x, iy = y0 + y;
                        if (ix >= w || iy >= h || (base.getColorArgb(ix, iy) >>> 24) == 0) continue;
                        int fx = x * PaintKeys.SIZE / rw, fy = y * PaintKeys.SIZE / rh;
                        out.setColorArgb(ix, iy, px[r[4] * PaintKeys.PIXELS + fy * PaintKeys.SIZE + fx]);
                    }
            }
        }
        base.close();
        Identifier id = Identifier.of("paintedvoid", "worn/" + vanilla.getNamespace() + "/" + vanilla.getPath());
        mc.getTextureManager().registerTexture(id, new NativeImageBackedTexture(id::toString, out));
        return id;
    }
}
