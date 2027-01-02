package com.paintedvoid.client.style;

import com.paintedvoid.client.compat.Quads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;

import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;

/** Rectangles with smooth round corners and an edge, for one button or something like it. Positions are relative to its top left corner. */
final class StyleShape {
    /** What fits around the outside of a widget, for things that glow. */
    private static final int MARGIN = 2;

    final int width, height;
    private final int x, y, alpha;
    private final Quads quads = new Quads();

    StyleShape(int x, int y, int width, int height, int alpha) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.alpha = alpha;
    }

    void draw(GuiGraphicsExtractor ctx) { quads.draw(ctx, new ScreenRectangle(x - MARGIN, y - MARGIN, width + 2 * MARGIN, height + 2 * MARGIN)); }

    void fill(float x0, float y0, float x1, float y1, int top, int bottom) {
        if (x1 <= x0 || y1 <= y0 || (top | bottom) >>> 24 == 0) return;
        int up = faded(top, alpha / 255f), down = faded(bottom, alpha / 255f);
        quads.add(x + x0, y + y0, up, x + x0, y + y1, down, x + x1, y + y1, down, x + x1, y + y0, up);
    }

    private static int faded(int color, float part) { return color & 0xFFFFFF | Math.round((color >>> 24) * part) << 24; }

    /** @param left how much smaller it is than the widget on each side */
    void round(float left, float top, float right, float bottom, float radius, float thickness, int fillTop, int fillBottom, int edge) {
        float x1 = width - right, y1 = height - bottom, w = x1 - left, h = y1 - top;
        if (w <= 0 || h <= 0) return;
        // in real pixels of the screen, which are smaller than the ones of the GUI
        float pixel = 1f / Math.max(1, (float) Minecraft.getInstance().getWindow().getGuiScale());
        int t = thickness == 0 ? 0 : Math.max(1, Math.round(thickness / pixel)), r = Math.max(t, (int) (Math.min(radius, Math.min(w, h) / 2) / pixel));
        float edgeWidth = t * pixel, corner = r * pixel;
        // everything except for the corners
        if (t > 0) {
            fill(left + corner, top, x1 - corner, top + edgeWidth, edge, edge);
            fill(left + corner, y1 - edgeWidth, x1 - corner, y1, edge, edge);
            fill(left, top + corner, left + edgeWidth, y1 - corner, edge, edge);
            fill(x1 - edgeWidth, top + corner, x1, y1 - corner, edge, edge);
        }
        int upper = Styles.mix(fillTop, fillBottom, corner / h), lower = Styles.mix(fillTop, fillBottom, 1 - corner / h);
        fill(left + corner, top + edgeWidth, x1 - corner, top + corner, fillTop, upper);
        fill(left + edgeWidth, top + corner, x1 - edgeWidth, y1 - corner, upper, lower);
        fill(left + corner, y1 - corner, x1 - corner, y1 - edgeWidth, lower, fillBottom);
        for (Run run : corner(r, t)) {
            float a = run.from * pixel, b = run.to * pixel, c = run.row * pixel, d = c + pixel;
            int above = faded(Styles.mix(fillTop, fillBottom, c / h), run.fill), below = faded(Styles.mix(fillTop, fillBottom, 1 - c / h), run.fill), line = faded(edge, run.edge);
            for (int color : new int[]{0, 1}) {
                int up = color == 0 ? above : line, down = color == 0 ? below : line;
                fill(left + a, top + c, left + b, top + d, up, up);
                fill(x1 - b, top + c, x1 - a, top + d, up, up);
                fill(left + a, y1 - d, left + b, y1 - c, down, down);
                fill(x1 - b, y1 - d, x1 - a, y1 - c, down, down);
            }
        }
    }

    /** Pixels next to each other in a corner that are covered equally by the inside and the edge. */
    private record Run(int row, int from, int to, float fill, float edge) {}

    private static final Map<Integer, List<Run>> CORNERS = new HashMap<>();

    private static List<Run> corner(int radius, int thickness) {
        return CORNERS.computeIfAbsent(radius << 8 | thickness, k -> {
            List<Run> runs = new ArrayList<>();
            for (int row = 0; row < radius; row++) {
                int from = 0;
                float fill = 0, edge = 0;
                for (int i = 0; i <= radius; i++) {
                    float all = 0, inside = 0;
                    if (i < radius) {
                        float distance = (float) Math.hypot(radius - i - 0.5f, radius - row - 0.5f);
                        all = Math.clamp(radius - distance + 0.5f, 0, 1);
                        inside = Math.clamp(radius - thickness - distance + 0.5f, 0, 1);
                    }
                    if (i < radius && inside == fill && all - inside == edge) continue;
                    if (fill > 0 || edge > 0) runs.add(new Run(row, from, i, fill, edge));
                    from = i;
                    fill = inside;
                    edge = all - inside;
                }
            }
            return runs;
        });
    }
}
