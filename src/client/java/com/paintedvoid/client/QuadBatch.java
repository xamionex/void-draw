package com.paintedvoid.client;

import com.paintedvoid.client.compat.Graphics;
import com.paintedvoid.client.compat.Quads;
import net.minecraft.client.gui.navigation.ScreenRectangle;

/**
 * Any number of coloured shapes that count as a single GUI element. The GUI compares every new element
 * with all earlier ones, so drawing each pixel of a painting on its own would be very slow.
 */
final class QuadBatch {
    private final Quads quads;

    private QuadBatch(Quads quads) { this.quads = quads; }

    /** Shapes can be added until the frame is finished. They're all below whatever is drawn after this call. */
    static QuadBatch start(Graphics ctx) { return new QuadBatch(Quads.start(ctx)); }

    /** Cuts off everything outside of this area. */
    static QuadBatch start(Graphics ctx, ScreenRectangle area) { return new QuadBatch(Quads.start(ctx, area)); }

    void fill(float x0, float y0, float x1, float y1, int color) {
        fillGradient(x0, y0, x1, y1, color, color);
    }

    void fillGradient(float x0, float y0, float x1, float y1, int top, int bottom) {
        quads.add(x0, y0, top, x0, y1, bottom, x1, y1, bottom, x1, y0, top);
    }

    void border(float x, float y, float w, float h, int color) {
        fill(x, y, x + w, y + 1, color);
        fill(x, y + h - 1, x + w, y + h, color);
        fill(x, y + 1, x + 1, y + h - 1, color);
        fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    /** The corners can go round either way, so it shows whichever way it faces. */
    void quad(float[] a, float[] b, float[] c, float[] d, int color) {
        boolean clockwise = (c[0] - a[0]) * (d[1] - b[1]) > (c[1] - a[1]) * (d[0] - b[0]);
        float[] second = clockwise ? d : b, fourth = clockwise ? b : d;
        quads.add(a[0], a[1], color, second[0], second[1], color, c[0], c[1], color, fourth[0], fourth[1], color);
    }

    void line(float[] a, float[] b, float w, int color) {
        float dx = b[0] - a[0], dy = b[1] - a[1];
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 0.001f) return;
        float nx = -dy / len * w / 2, ny = dx / len * w / 2;
        quad(new float[]{a[0] + nx, a[1] + ny}, new float[]{b[0] + nx, b[1] + ny},
                new float[]{b[0] - nx, b[1] - ny}, new float[]{a[0] - nx, a[1] - ny}, color);
    }
}
