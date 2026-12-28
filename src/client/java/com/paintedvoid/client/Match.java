package com.paintedvoid.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Compares a painting with the original, for the options that need a match. Nobody can hit every pixel, so the colors only have to
 * be similar in the same area, and lines can be a few pixels off.
 */
final class Match {
    /** What it takes to finish, in percent. */
    static final int NEEDED = 60;

    /** A part of the image that belongs together, up to but not including (x2, y2). What's next to it in the image can be somewhere else entirely. */
    record Area(int x1, int y1, int x2, int y2) {}

    /** In percent. */
    record Score(int colors, int outlines) {}

    /** How far away colors can be from where they belong, and lines. */
    private static final int COLOR_REACH = 2, LINE_REACH = 1;
    /** Color differences up to the first one don't matter, and from the second one on it's another color. */
    private static final float SAME = 0.07f, DIFFERENT = 0.27f;
    /** How much the color has to change for a line, and for a faint one. Lines in one image only need a faint one in the other. */
    private static final float LINE = 0.10f, FAINT_LINE = 0.05f;
    /** A shape that fits less than the first one is a different one, and from the second one on it's good. */
    private static final double OTHER_SHAPE = 0.5, GOOD_SHAPE = 0.9;
    /** The same for lines. Some always fit by chance. */
    private static final double OTHER_LINES = 0.3, GOOD_LINES = 0.7;
    /** Originals with fewer lines than this only need the right shape. */
    private static final float FEW_LINES = 0.04f;

    private final int width;
    private final int[] original;
    private final boolean[] used;
    private final List<Area> areas;
    private int lastHash;
    private int[] last;
    private Score score;

    /** @param used the pixels that show, or null for all */
    Match(int width, int[] original, boolean[] used, List<Area> areas) {
        this.width = width;
        this.original = original;
        this.used = used;
        this.areas = areas.stream().distinct().toList();
    }

    Score of(int[] painting) {
        int hash = Arrays.hashCode(painting);
        if (score != null && hash == lastHash && Arrays.equals(last, painting)) return score;
        lastHash = hash;
        last = painting.clone();
        return score = calculate(painting);
    }

    private Score calculate(int[] painting) {
        double colors = 0, lines = 0, found = 0, drawn = 0, fitting = 0;
        int solid = 0, covered = 0, painted = 0, inside = 0, visible = 0;
        for (Area area : areas) {
            Part a = new Part(area, original), b = new Part(area, painting);
            Colors wantedColors = a.blur(COLOR_REACH), colorsHere = b.blur(COLOR_REACH);
            float[] wantedLines = a.lines(), linesHere = b.lines();
            for (int i = 0; i < a.solid.length; i++) {
                if (!a.shows[i]) continue;
                visible++;
                if (b.solid[i]) {
                    painted++;
                    if (a.near(a.solid, i, 1)) inside++;
                }
                if (!a.solid[i]) continue;
                solid++;
                if (a.near(b.solid, i, 1)) covered++;
                if (colorsHere.weight[i] > 0)
                    colors += similarity(wantedColors.distance(i, colorsHere, i)) * Math.min(1, colorsHere.weight[i] / wantedColors.weight[i]);
                if (wantedLines[i] > LINE) {
                    lines++;
                    if (a.near(linesHere, i, LINE_REACH)) found++;
                }
                if (linesHere[i] > LINE) {
                    drawn++;
                    if (a.near(wantedLines, i, LINE_REACH)) fitting++;
                }
            }
        }
        if (solid == 0) return new Score(100, 100);
        double shape = painted == 0 ? 0 : between((double) covered / solid * inside / painted, OTHER_SHAPE, GOOD_SHAPE);
        // whole blocks have the right shape as soon as they're filled in, so their lines count for more
        double share = lines < solid * FEW_LINES ? 0 : solid > visible * 0.95 ? 0.5 : 0.25;
        double fit = lines == 0 ? 0 : between(found / lines * (drawn == 0 ? 1 : fitting / drawn), OTHER_LINES, GOOD_LINES);
        return new Score(percent(colors / solid), percent(shape * (1 - share + share * fit)));
    }

    private static double between(double value, double none, double all) { return Math.clamp((value - none) / (all - none), 0, 1); }

    private static int percent(double part) { return (int) Math.round(Math.clamp(part, 0, 1) * 100); }

    private static float similarity(float distance) { return 1 - Math.clamp((distance - SAME) / (DIFFERENT - SAME), 0f, 1f); }

    /** Average colors, in a color space where the same distance looks about equally different everywhere. */
    private record Colors(float[] light, float[] a, float[] b, float[] weight) {
        /** Too dark or bright is less bad than a wrong hue. */
        float distance(int i, Colors other, int j) {
            float dl = (light[i] - other.light[j]) * 0.7f, da = (a[i] - other.a[j]) * 2.2f, db = (b[i] - other.b[j]) * 2.2f;
            return (float) Math.sqrt(dl * dl + da * da + db * db);
        }
    }

    private static float linear(int channel) { return (float) Math.pow(channel / 255.0, 2.2); }

    /** One area of an image. */
    private final class Part {
        private final int w, h;
        private final boolean[] solid, shows;
        private final Colors colors;

        Part(Area area, int[] image) {
            w = area.x2 - area.x1;
            h = area.y2 - area.y1;
            solid = new boolean[w * h];
            shows = new boolean[w * h];
            colors = new Colors(new float[w * h], new float[w * h], new float[w * h], new float[w * h]);
            for (int i = 0; i < w * h; i++) {
                int at = (area.y1 + i / w) * width + area.x1 + i % w, p = image[at];
                shows[i] = used == null || used[at];
                solid[i] = shows[i] && p >>> 24 != 0;
                if (!solid[i]) continue;
                // Oklab
                float r = linear(p >> 16 & 255), g = linear(p >> 8 & 255), b = linear(p & 255);
                float l = (float) Math.cbrt(0.4122f * r + 0.5363f * g + 0.0514f * b), m = (float) Math.cbrt(0.2119f * r + 0.6807f * g + 0.1074f * b),
                        s = (float) Math.cbrt(0.0883f * r + 0.2817f * g + 0.6300f * b);
                colors.light[i] = 0.2105f * l + 0.7936f * m - 0.0041f * s;
                colors.a[i] = 1.9780f * l - 2.4286f * m + 0.4506f * s;
                colors.b[i] = 0.0259f * l + 0.7828f * m - 0.8087f * s;
                colors.weight[i] = 1;
            }
        }

        /** Every pixel becomes the average of the ones around it that aren't clear. */
        Colors blur(int reach) {
            Colors out = new Colors(new float[w * h], new float[w * h], new float[w * h], new float[w * h]);
            for (int y = 0; y < h; y++)
                for (int x = 0; x < w; x++) {
                    int i = y * w + x;
                    float n = 0, l = 0, a = 0, b = 0;
                    for (int yy = Math.max(0, y - reach); yy <= Math.min(h - 1, y + reach); yy++)
                        for (int xx = Math.max(0, x - reach); xx <= Math.min(w - 1, x + reach); xx++) {
                            int j = yy * w + xx;
                            if (!solid[j]) continue;
                            n++;
                            l += colors.light[j];
                            a += colors.a[j];
                            b += colors.b[j];
                        }
                    if (n == 0) continue;
                    out.light[i] = l / n;
                    out.a[i] = a / n;
                    out.b[i] = b / n;
                    out.weight[i] = n;
                }
            return out;
        }

        /** How much the color changes at each pixel. Small speckles disappear in the blur. */
        float[] lines() {
            Colors smooth = blur(1);
            float[] out = new float[w * h];
            for (int i = 0; i < out.length; i++) {
                if (!solid[i]) continue;
                int x = i % w, left = x > 0 && solid[i - 1] ? i - 1 : i, right = x < w - 1 && solid[i + 1] ? i + 1 : i;
                int up = i >= w && solid[i - w] ? i - w : i, down = i + w < out.length && solid[i + w] ? i + w : i;
                out[i] = Math.max(smooth.distance(left, smooth, right), smooth.distance(up, smooth, down));
            }
            return out;
        }

        boolean near(boolean[] what, int i, int reach) {
            for (int y = Math.max(0, i / w - reach); y <= Math.min(h - 1, i / w + reach); y++)
                for (int x = Math.max(0, i % w - reach); x <= Math.min(w - 1, i % w + reach); x++) if (what[y * w + x]) return true;
            return false;
        }

        boolean near(float[] lines, int i, int reach) {
            for (int y = Math.max(0, i / w - reach); y <= Math.min(h - 1, i / w + reach); y++)
                for (int x = Math.max(0, i % w - reach); x <= Math.min(w - 1, i % w + reach); x++) if (lines[y * w + x] > FAINT_LINE) return true;
            return false;
        }
    }

    /** For several faces below each other in the image. */
    static List<Area> faces(int count, int size) {
        List<Area> out = new ArrayList<>();
        for (int f = 0; f < count; f++) out.add(new Area(0, f * size, size, (f + 1) * size));
        return out;
    }
}
