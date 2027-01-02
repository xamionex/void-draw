package com.paintedvoid.client;

import org.jspecify.annotations.Nullable;

import java.util.Arrays;

/** Copied pixels, or a picture from outside of the game. */
public record Picture(int w, int h, int[] px) {
    boolean looksLike(@Nullable Picture other) { return other != null && w == other.w && h == other.h && Arrays.equals(px, other.px); }

    /** Makes it smaller or bigger. Smaller ones get the average color of everything that ends up in a pixel, bigger ones keep hard edges. */
    Picture resized(int toW, int toH) {
        if (toW == w && toH == h) return this;
        int[] out = new int[toW * toH];
        // pixels that are less than half as solid as the picture gets are clear, or its edges would become too thick
        int solid = Arrays.stream(px).map(p -> p >>> 24).max().orElse(0) / 2;
        for (int y = 0; y < toH; y++)
            for (int x = 0; x < toW; x++) {
                int p = average(from(x, w, toW), from(x + 1, w, toW), from(y, h, toH), from(y + 1, h, toH), x, y, toW, toH);
                out[y * toW + x] = p >>> 24 > solid || p >>> 24 == 255 ? p : 0;
            }
        return new Picture(toW, toH, out);
    }

    private static double from(int i, int size, int to) { return (double) i * size / to; }

    private int average(double x1, double x2, double y1, double y2, int x, int y, int toW, int toH) {
        // along a side that gets bigger, only the nearest pixel counts
        if (toW >= w) {
            x1 = (int) ((x + 0.5) * w / toW);
            x2 = x1 + 1;
        }
        if (toH >= h) {
            y1 = (int) ((y + 0.5) * h / toH);
            y2 = y1 + 1;
        }
        double a = 0, r = 0, g = 0, b = 0;
        for (int sy = (int) y1; sy < Math.min(h, Math.ceil(y2 - 1e-9)); sy++)
            for (int sx = (int) x1; sx < Math.min(w, Math.ceil(x2 - 1e-9)); sx++) {
                int p = px[sy * w + sx];
                double part = (Math.min(sx + 1, x2) - Math.max(sx, x1)) * (Math.min(sy + 1, y2) - Math.max(sy, y1)) * (p >>> 24);
                a += part;
                r += part * (p >> 16 & 255);
                g += part * (p >> 8 & 255);
                b += part * (p & 255);
            }
        if (a <= 0) return 0;
        long alpha = Math.min(255, Math.round(a / ((x2 - x1) * (y2 - y1))));
        return (int) alpha << 24 | (int) Math.round(r / a) << 16 | (int) Math.round(g / a) << 8 | (int) Math.round(b / a);
    }
}
