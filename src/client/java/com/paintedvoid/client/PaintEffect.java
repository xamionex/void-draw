package com.paintedvoid.client;

import java.awt.Color;
import java.util.List;

/** Something that changes a whole painting, or a part of it, with its settings. */
record PaintEffect(Kind kind, List<Integer> values) {
    record Setting(String name, int min, int max, int usual, String unit) {
        String label(int value) { return name + ": " + value + unit; }
    }

    /** What an effect works with. Everything is read from the image before the effect. */
    private record Image(int[] px, int width, Match.Area area) {
        boolean has(int x, int y) { return x >= area.x1() && y >= area.y1() && x < area.x2() && y < area.y2(); }

        /** Clear outside of the area, because what's next to it in the image can be somewhere else entirely. */
        int at(int x, int y) { return has(x, y) ? px[y * width + x] : 0; }

        /** The pixel this far from the first one, starting again on the other side. */
        int around(int x, int y) {
            int w = area.x2() - area.x1(), h = area.y2() - area.y1();
            return at(area.x1() + Math.floorMod(x - area.x1(), w), area.y1() + Math.floorMod(y - area.y1(), h));
        }

        /** The average color from (x1, y1) up to and including (x2, y2), without clear pixels. How see-through it is comes from the other pixel. */
        int average(int x1, int y1, int x2, int y2, int pixel) {
            int r = 0, g = 0, b = 0, n = 0;
            for (int y = y1; y <= y2; y++)
                for (int x = x1; x <= x2; x++) {
                    int p = at(x, y);
                    if (p >>> 24 == 0) continue;
                    r += p >> 16 & 255;
                    g += p >> 8 & 255;
                    b += p & 255;
                    n++;
                }
            return n == 0 ? pixel : pixel & 0xFF000000 | Math.round(r / (float) n) << 16 | Math.round(g / (float) n) << 8 | Math.round(b / (float) n);
        }
    }

    private interface Change {
        /** @param pixel the one at (x, y) */
        int apply(Image image, int x, int y, int pixel, int[] values);
    }

    /** In the order of the menu. */
    enum Kind {
        /** Only changes what's painted while it's there, see Mirror. The ends of its line count in half pixels from the corner of the area. */
        MIRROR("Mirror", "What you paint on one side of its line goes on the other side too. Drag the dots at its ends to move it, or add several for a kaleidoscope.",
                (image, x, y, p, v) -> p, end("X1"), end("Y1"), end("X2"), end("Y2")),
        HUE("Hue Shift", "Turns every color into another one", (image, x, y, p, v) -> {
            float[] hsb = hsb(p);
            return p & 0xFF000000 | Color.HSBtoRGB(hsb[0] + v[0] / 360f, hsb[1], hsb[2]) & 0xFFFFFF;
        }, new Setting("Shift", -180, 180, 60, "°")),
        INVERT("Invert", "Dark becomes light, and every color its opposite", (image, x, y, p, v) -> each(p, c -> c + (255 - 2 * c) * v[0] / 100f),
                new Setting("Amount", 0, 100, 100, "%")),
        SATURATION("Saturation", "Stronger colors, or grey ones", (image, x, y, p, v) -> {
            float grey = light(p);
            return each(p, c -> grey + (c - grey) * (1 + v[0] / 100f * (v[0] > 0 ? 2 : 1)));
        }, new Setting("Amount", -100, 100, 30, "%")),
        BRIGHTNESS("Brightness", "Lighter or darker", (image, x, y, p, v) -> brighter(p, v[0] / 100f), new Setting("Amount", -100, 100, 20, "%")),
        CONTRAST("Contrast", "More or less difference between dark and light", (image, x, y, p, v) -> each(p, c -> (c - 128) * (1 + v[0] / 100f * (v[0] > 0 ? 3 : 1)) + 128),
                new Setting("Amount", -100, 100, 20, "%")),
        TINT("Tint", "Gives everything the same hue", (image, x, y, p, v) -> {
            float light = light(p) / 255, part = v[1] / 100f;
            int tint = Color.HSBtoRGB(v[0] / 360f, 0.7f, 1);
            return p & 0xFF000000 | mix(p >> 16 & 255, (tint >> 16 & 255) * light, part) << 16 | mix(p >> 8 & 255, (tint >> 8 & 255) * light, part) << 8
                    | mix(p & 255, (tint & 255) * light, part);
        }, new Setting("Hue", 0, 360, 30, "°"), new Setting("Amount", 0, 100, 50, "%")),
        POSTERIZE("Fewer Colors", "Similar colors become the same", (image, x, y, p, v) -> each(p, c -> Math.round(c / 255 * (v[0] - 1)) * 255f / (v[0] - 1)),
                new Setting("Steps", 2, 16, 5, "")),
        NOISE("Noise", "Makes random pixels darker or lighter", (image, x, y, p, v) -> brighter(p, (random(x, y) * 2 - 1) * v[0] / 100f), new Setting("Amount", 0, 100, 20, "%")),
        BLUR("Blur", "Colors run into each other", (image, x, y, p, v) -> image.average(x - v[0], y - v[0], x + v[0], y + v[0], p), new Setting("Size", 1, 4, 1, "")),
        SHARPEN("Sharpen", "Makes the difference to the pixels around it stronger", (image, x, y, p, v) -> {
            int a = image.average(x - 1, y - 1, x + 1, y + 1, p);
            float part = v[0] / 50f;
            return p & 0xFF000000 | mix(a >> 16 & 255, p >> 16 & 255, 1 + part) << 16 | mix(a >> 8 & 255, p >> 8 & 255, 1 + part) << 8 | mix(a & 255, p & 255, 1 + part);
        }, new Setting("Amount", 0, 100, 40, "%")),
        PIXELATE("Pixelate", "Bigger pixels", (image, x, y, p, v) -> {
            int left = x - (x - image.area.x1()) % v[0], top = y - (y - image.area.y1()) % v[0];
            return image.average(left, top, left + v[0] - 1, top + v[0] - 1, p);
        }, new Setting("Size", 2, 8, 2, "")),
        BEVEL("Bevel", "Lighter at the top and left edges, darker at the others", (image, x, y, p, v) -> {
            int lit = Math.min(x - image.area.x1(), y - image.area.y1()), dark = Math.min(image.area.x2() - 1 - x, image.area.y2() - 1 - y);
            return Math.min(lit, dark) >= v[1] || lit == dark ? p : brighter(p, (lit < dark ? v[0] : -v[0]) / 100f);
        }, new Setting("Amount", 0, 100, 30, "%"), new Setting("Width", 1, 4, 1, "")),
        GRADIENT("Gradient", "Gets darker towards the bottom, or towards the top below 0%", (image, x, y, p, v) -> {
            float down = (y - image.area.y1() + 0.5f) / (image.area.y2() - image.area.y1());
            return brighter(p, -Math.abs(v[0]) / 100f * (v[0] > 0 ? down : 1 - down));
        }, new Setting("Amount", -100, 100, 50, "%")),
        OUTLINE("Outline", "Makes the pixels next to clear ones darker", (image, x, y, p, v) -> {
            boolean edge = image.has(x - 1, y) && clear(image.at(x - 1, y)) || image.has(x + 1, y) && clear(image.at(x + 1, y))
                    || image.has(x, y - 1) && clear(image.at(x, y - 1)) || image.has(x, y + 1) && clear(image.at(x, y + 1));
            return edge ? brighter(p, -v[0] / 100f) : p;
        }, new Setting("Amount", 0, 100, 50, "%")),
        MOVE("Move", "What goes out on one side comes in on the other", true, (image, x, y, p, v) -> image.around(x - v[0], y - v[1]),
                new Setting("Right", -16, 16, 8, ""), new Setting("Down", -16, 16, 0, "")),
        FLIP_X("Flip Sideways", "Swaps left and right", true, (image, x, y, p, v) -> image.at(image.area.x1() + image.area.x2() - 1 - x, y)),
        FLIP_Y("Flip Upside Down", "Swaps top and bottom", true, (image, x, y, p, v) -> image.at(x, image.area.y1() + image.area.y2() - 1 - y));

        private static Setting end(String name) { return new Setting(name, 0, 4096, 0, ""); }

        final String title, description;
        final List<Setting> settings;
        /** Does it move pixels? Others leave the clear ones alone. */
        private final boolean moves;
        private final Change change;

        Kind(String title, String description, Change change, Setting... settings) { this(title, description, false, change, settings); }

        Kind(String title, String description, boolean moves, Change change, Setting... settings) {
            this.title = title;
            this.description = description;
            this.moves = moves;
            this.change = change;
            this.settings = List.of(settings);
        }
    }

    static PaintEffect of(Kind kind) { return new PaintEffect(kind, kind.settings.stream().map(Setting::usual).toList()); }

    PaintEffect with(int setting, int value) {
        List<Integer> changed = new java.util.ArrayList<>(values);
        changed.set(setting, value);
        return new PaintEffect(kind, List.copyOf(changed));
    }

    /** @param areas the parts of the image that it goes on, each on its own */
    void apply(int[] pixels, int width, List<Match.Area> areas) {
        if (kind == Kind.MIRROR) return;
        int[] before = pixels.clone(), v = values.stream().mapToInt(i -> i).toArray();
        for (Match.Area area : areas) {
            Image image = new Image(before, width, area);
            for (int y = area.y1(); y < area.y2(); y++)
                for (int x = area.x1(); x < area.x2(); x++) {
                    int i = y * width + x;
                    if (kind.moves || !clear(before[i])) pixels[i] = kind.change.apply(image, x, y, before[i], v);
                }
        }
    }

    private static boolean clear(int pixel) { return pixel >>> 24 == 0; }

    private static float light(int p) { return 0.299f * (p >> 16 & 255) + 0.587f * (p >> 8 & 255) + 0.114f * (p & 255); }

    private static float[] hsb(int p) { return Color.RGBtoHSB(p >> 16 & 255, p >> 8 & 255, p & 255, null); }

    private static int mix(float from, float to, float part) { return Math.clamp(Math.round(from + (to - from) * part), 0, 255); }

    /** @param amount from -1 for black to 1 for white */
    private static int brighter(int p, float amount) { return each(p, c -> amount > 0 ? c + (255 - c) * amount : c * (1 + amount)); }

    private interface Channel {
        float apply(float value);
    }

    private static int each(int p, Channel change) {
        int out = p & 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) out |= Math.clamp(Math.round(change.apply(p >> shift & 255)), 0, 255) << shift;
        return out;
    }

    /** The same for a pixel every time, so that it doesn't flicker while a slider moves. */
    private static float random(int x, int y) {
        int h = x * 0x1F1F1F1F ^ y * 0x5BD1E995;
        h = (h ^ h >>> 15) * 0x2C1B3C6D;
        h = (h ^ h >>> 12) * 0x297A2D39;
        return ((h ^ h >>> 15) & 0xFFFF) / 65535f;
    }
}
