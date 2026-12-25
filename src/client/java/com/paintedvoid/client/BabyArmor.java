package com.paintedvoid.client;

/**
 * Babies wear armour that consists of the same boxes as on adults, but smaller and with another texture layout.
 * This makes a texture for them by copying the painting over, box by box.
 */
final class BabyArmor {
    private BabyArmor() {}

    private static final int W = 64;

    /** Where a box is on the texture, and how big it is. The four sides leave out the first few rows. */
    private record Box(int u, int v, int w, int h, int d, int skip) {
        /** Top, bottom, right, front, left and back as {u, v, width, height}. */
        private int[][] sides() {
            int y = v + d + skip, rows = h - skip;
            return new int[][]{{u + d, v, w, d}, {u + d + w, v, w, d}, {u, y, d, rows}, {u + d, y, w, rows}, {u + d + w, y, d, rows}, {u + 2 * d + w, y, w, rows}};
        }
    }

    private static final Box ARM = new Box(40, 16, 4, 12, 4, 0), LEG = new Box(0, 48, 4, 12, 4, 0);
    /** Baby boots only cover the feet, and the belt only the lower part of the body. */
    private static final Box BOOT = new Box(0, 16, 4, 12, 4, 9), BELT = new Box(16, 48, 8, 12, 4, 7);

    static int[] texture(int[] px) {
        int[] out = new int[W * W];
        copy(px, new Box(0, 0, 8, 8, 8, 0), out, new Box(0, 0, 9, 8, 8, 0), false); // helmet
        copy(px, new Box(16, 16, 8, 12, 4, 0), out, new Box(0, 17, 6, 5, 3, 0), false); // chest
        copy(px, ARM, out, new Box(30, 25, 2, 5, 3, 0), false);
        copy(px, BELT, out, new Box(0, 36, 6, 2, 3, 0), false);
        copy(px, LEG, out, new Box(18, 17, 3, 4, 3, 0), false);
        // On adults, the left arm and leg are mirror images of the right ones. Babies have a separate texture for them.
        copy(px, ARM, out, new Box(30, 17, 2, 5, 3, 0), true);
        copy(px, LEG, out, new Box(18, 24, 3, 4, 3, 0), true);
        // Here it's the right foot that the game mirrors, so both end up the wrong way round.
        copy(px, BOOT, out, new Box(0, 25, 3, 1, 3, 0), true);
        copy(px, BOOT, out, new Box(0, 29, 3, 1, 3, 0), true);
        return out;
    }

    private static void copy(int[] from, Box a, int[] to, Box b, boolean flip) {
        int[][] source = a.sides(), target = b.sides();
        for (int i = 0; i < 6; i++) {
            int[] s = source[flip && i == 2 ? 4 : flip && i == 4 ? 2 : i], t = target[i];
            for (int y = 0; y < t[3]; y++)
                for (int x = 0; x < t[2]; x++) {
                    int sx = (2 * x + 1) * s[2] / (2 * t[2]), sy = (2 * y + 1) * s[3] / (2 * t[3]);
                    to[(t[1] + y) * W + t[0] + x] = from[(s[1] + sy) * W + s[0] + (flip ? s[2] - 1 - sx : sx)];
                }
        }
    }
}
