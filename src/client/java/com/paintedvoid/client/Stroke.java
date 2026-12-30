package com.paintedvoid.client;

import java.awt.Color;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;
import java.util.function.IntConsumer;

/** Everything a tool paints from pressing the mouse until it's released. */
final class Stroke {
    private static final Random RANDOM = new Random();

    /** The image, how wide it is, and how it looked when the stroke started. */
    private final int[] pixels, before;
    private final int width;
    /** The part of the image that's painted on. */
    private Match.Area area;
    private final int color;
    private final float variation;
    /** The pixels that mirrors paint together with each one, see Mirror. Null without any. */
    private final int[][] mirrored;
    /** How far away the same pixel of each other face is that's painted too. */
    private int[] copies = {};
    /** The color of each pixel once it's painted, so that it doesn't change while the mouse moves over it. */
    private final int[] ink;
    private final boolean[] inked;
    /** How much of each pixel the soft brush has covered. */
    private final float[] covered;
    private double lastX, lastY;
    private boolean lifted = true;

    /**
     * @param color 0 to erase
     * @param variation how different the pixels can be from the color, from 0 to 1
     */
    Stroke(int[] pixels, int width, int color, float variation, int[][] mirrored) {
        this.pixels = pixels;
        this.before = pixels.clone();
        this.width = width;
        this.color = color;
        this.variation = variation;
        this.mirrored = mirrored;
        this.ink = new int[pixels.length];
        this.inked = new boolean[pixels.length];
        this.covered = new float[pixels.length];
    }

    void on(Match.Area area, int[] copies) {
        this.copies = copies;
        if (!area.equals(this.area)) lifted = true;
        this.area = area;
    }

    /** The mouse left the canvas. Where it comes back isn't connected to this. */
    void lift() { lifted = true; }

    /** A square with hard edges. @param x where it starts, which can be outside of the area */
    void square(int x, int y, int size) {
        for (int py = Math.max(y, area.y1()); py < Math.min(y + size, area.y2()); py++)
            for (int px = Math.max(x, area.x1()); px < Math.min(x + size, area.x2()); px++) paint(px, py);
    }

    /**
     * A round brush that blends into what's under it at its edges. Going over the same place again doesn't make it stronger until the next stroke.
     * @param cover how much of the color ends up in the middle, from 0 to 1
     */
    void soft(double x, double y, int size, float cover) {
        if (lifted) {
            lastX = x;
            lastY = y;
        }
        lifted = false;
        double radius = size / 2.0, edge = Math.max(1, radius * 0.75), reach = radius + 0.5;
        double dx = x - lastX, dy = y - lastY, length = dx * dx + dy * dy;
        for (int py = Math.max(area.y1(), (int) Math.floor(Math.min(y, lastY) - reach)); py < Math.min(area.y2(), Math.max(y, lastY) + reach); py++)
            for (int px = Math.max(area.x1(), (int) Math.floor(Math.min(x, lastX) - reach)); px < Math.min(area.x2(), Math.max(x, lastX) + reach); px++) {
                double along = length == 0 ? 0 : Math.clamp(((px + 0.5 - lastX) * dx + (py + 0.5 - lastY) * dy) / length, 0, 1);
                double distance = Math.hypot(px + 0.5 - lastX - along * dx, py + 0.5 - lastY - along * dy);
                float part = (float) Math.clamp((reach - distance) / edge, 0, 1);
                // small brushes would miss the pixel under the mouse near its corners
                if (px == (int) Math.floor(x) && py == (int) Math.floor(y)) part = Math.max(part, 0.5f);
                if (part > 0) blend(px, py, part, cover);
            }
        lastX = x;
        lastY = y;
    }

    /** Random pixels in a circle. @param chance for each of them, from 0 to 1 */
    void spray(double x, double y, int size, float chance) {
        double radius = size / 2.0;
        for (int py = Math.max(area.y1(), (int) Math.floor(y - radius)); py < Math.min(area.y2(), y + radius); py++)
            for (int px = Math.max(area.x1(), (int) Math.floor(x - radius)); px < Math.min(area.x2(), x + radius); px++) {
                if (Math.hypot(px + 0.5 - x, py + 0.5 - y) > radius || RANDOM.nextFloat() >= chance) continue;
                inked[at(px, py)] = false;
                paint(px, py);
            }
    }

    /** Everything around this pixel with a similar color. @param spread how different it can be: 0 for the same color only, 1 for anything */
    void fill(int x, int y, float spread) {
        int here = at(x, y);
        boolean[] filled = new boolean[pixels.length];
        fill(x, y, spread, filled, this::put);
        // every face can have other mirrors, but what's similar is decided on the one that was clicked
        fillMirrored(here, 0, spread, filled.clone());
        for (int c : copies) fillMirrored(here, c, spread, filled.clone());
    }

    private void fillMirrored(int start, int copy, float spread, boolean[] done) {
        for (int m : mirrored(start + copy)) {
            int mx = (m - copy) % width, my = (m - copy) / width;
            if (mx >= area.x1() && my >= area.y1() && mx < area.x2() && my < area.y2()) fill(mx, my, spread, done, (i, ink) -> pixels[i + copy] = ink);
        }
    }

    private interface Put {
        void put(int i, int ink);
    }

    private void fill(int startX, int startY, float spread, boolean[] done, Put to) {
        int target = before[at(startX, startY)];
        Deque<int[]> next = new ArrayDeque<>();
        next.add(new int[]{startX, startY});
        while (!next.isEmpty()) {
            int[] p = next.poll();
            int x = p[0], y = p[1];
            if (x < area.x1() || y < area.y1() || x >= area.x2() || y >= area.y2()) continue;
            int i = at(x, y);
            if (done[i] || difference(before[i], target) > spread) continue;
            done[i] = true;
            to.put(i, ink(i));
            next.add(new int[]{x + 1, y});
            next.add(new int[]{x - 1, y});
            next.add(new int[]{x, y + 1});
            next.add(new int[]{x, y - 1});
        }
    }

    /** @param used the pixels to paint, or null for the whole area */
    void everything(boolean[] used) {
        for (int y = area.y1(); y < area.y2(); y++)
            for (int x = area.x1(); x < area.x2(); x++) if (used == null || used[at(x, y)]) put(at(x, y), ink(at(x, y)));
    }

    private int at(int x, int y) { return y * width + x; }

    private int[] mirrored(int i) { return mirrored == null || mirrored[i] == null ? new int[0] : mirrored[i]; }

    /** On all faces. */
    private void put(int i, int ink) {
        pixels[i] = ink;
        for (int c : copies) pixels[i + c] = ink;
    }

    private void paint(int x, int y) {
        int i = at(x, y), ink = ink(i);
        each(i, p -> pixels[p] = ink);
    }

    private void blend(int x, int y, float part, float cover) {
        int i = at(x, y), ink = ink(i);
        each(i, p -> blendPixel(p, ink, part, cover));
    }

    /** Everything that's painted together with this pixel. The same one on the other faces comes first, and then each face has its own mirrors. */
    private void each(int i, IntConsumer action) {
        action.accept(i);
        for (int c : copies) action.accept(i + c);
        for (int m : mirrored(i)) action.accept(m);
        for (int c : copies) for (int m : mirrored(i + c)) action.accept(m);
    }

    private void blendPixel(int i, int ink, float part, float cover) {
        if (part <= covered[i]) return;
        covered[i] = part;
        pixels[i] = mix(before[i], ink, part * cover);
    }

    /** Everything that's painted together gets the same color. */
    private int ink(int i) {
        if (!inked[i]) {
            int color = vary(this.color, variation);
            each(i, p -> {
                inked[p] = true;
                ink[p] = color;
            });
        }
        return ink[i];
    }


    /** Only liquids can be partly see-through. On anything else a clear pixel stays clear, unless at least half of it is painted. */
    private static int mix(int under, int over, float part) {
        int a = under >>> 24, b = over >>> 24;
        if (a == 0 && b == 255) return part >= 0.5f ? over : under;
        float alpha = a + (b - a) * part;
        if (alpha < 0.5f) return under;
        float weight = b * part / alpha;
        int out = Math.round(alpha) << 24;
        for (int shift = 0; shift <= 16; shift += 8) {
            int from = under >> shift & 255, to = over >> shift & 255;
            out |= Math.round(from + (to - from) * weight) << shift;
        }
        return out;
    }

    /** From 0 to 1. Clear pixels are nothing like painted ones. */
    private static float difference(int a, int b) {
        if (a == b) return 0;
        if (a >>> 24 == 0 || b >>> 24 == 0) return a >>> 24 == b >>> 24 ? 0 : 1;
        int most = 0;
        for (int shift = 0; shift <= 24; shift += 8) most = Math.max(most, Math.abs((a >> shift & 255) - (b >> shift & 255)));
        return most / 255f;
    }

    /** Mostly darker or lighter, and a little bit of another hue. Grey stays grey. */
    private static int vary(int color, float amount) {
        if (amount <= 0 || color >>> 24 == 0) return color;
        float[] hsb = Color.RGBtoHSB(color >> 16 & 255, color >> 8 & 255, color & 255, null);
        float hue = hsb[0] + around() * amount * 0.08f, saturation = Math.clamp(hsb[1] * (1 + around() * amount * 0.5f), 0f, 1f);
        float brightness = Math.clamp(hsb[2] + around() * amount * 0.5f, 0f, 1f);
        return color & 0xFF000000 | Color.HSBtoRGB(hue, saturation, brightness) & 0xFFFFFF;
    }

    private static float around() { return RANDOM.nextFloat() * 2 - 1; }
}
