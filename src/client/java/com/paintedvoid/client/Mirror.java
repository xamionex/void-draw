package com.paintedvoid.client;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/** The line of a mirror effect, in pixels of the whole painting. What's painted on one side of it goes on the other too, but only between its ends. */
record Mirror(Match.Area area, double x1, double y1, double x2, double y2) {
    /** Several mirrors can reflect each other without an end. */
    private static final int MOST = 32;
    private static final double TINY = 1e-6;

    static Mirror of(PaintEffect effect, Match.Area area) {
        List<Integer> v = effect.values();
        return new Mirror(area, area.x1() + v.get(0) / 2.0, area.y1() + v.get(1) / 2.0, area.x1() + v.get(2) / 2.0, area.y1() + v.get(3) / 2.0);
    }

    /** The first four go through the middle, each in another direction. */
    static PaintEffect create(Match.Area area, int number) {
        int w = area.x2() - area.x1(), h = area.y2() - area.y1();
        return new PaintEffect(PaintEffect.Kind.MIRROR, switch (number % 4) {
            case 0 -> List.of(w, 0, w, 2 * h);
            case 1 -> List.of(0, h, 2 * w, h);
            case 2 -> List.of(0, 0, 2 * w, 2 * h);
            default -> List.of(2 * w, 0, 0, 2 * h);
        });
    }

    private boolean contains(double x, double y) { return x >= area.x1() && y >= area.y1() && x < area.x2() && y < area.y2(); }

    /** If an end is at the edge, nothing next to it is left out, even if the line is tilted. */
    private boolean isAtEdge(double x, double y) { return x <= area.x1() || y <= area.y1() || x >= area.x2() || y >= area.y2(); }

    /** @return the same point on the other side, or null if there is none */
    private double[] reflect(double[] p) {
        if (!contains(p[0], p[1])) return null;
        double dx = x2 - x1, dy = y2 - y1, length = dx * dx + dy * dy;
        if (length == 0) return null;
        double along = ((p[0] - x1) * dx + (p[1] - y1) * dy) / length;
        if (along < -TINY && !isAtEdge(x1, y1) || along > 1 + TINY && !isAtEdge(x2, y2)) return null;
        double x = 2 * (x1 + along * dx) - p[0], y = 2 * (y1 + along * dy) - p[1];
        return contains(x, y) ? new double[]{x, y} : null;
    }

    /** For each pixel, all others that are painted together with it, or null without any. */
    static int[][] links(List<Mirror> mirrors, int width, int length) {
        List<TreeSet<Integer>> found = new ArrayList<>();
        for (int i = 0; i < length; i++) found.add(null);
        for (Match.Area a : mirrors.stream().map(Mirror::area).distinct().toList())
            for (int y = a.y1(); y < a.y2(); y++)
                for (int x = a.x1(); x < a.x2(); x++)
                    for (double[] p : images(mirrors, x + 0.5, y + 0.5)) {
                        // both ways, or tilted mirrors would leave gaps
                        int from = y * width + x, to = (int) Math.floor(p[1] + TINY) * width + (int) Math.floor(p[0] + TINY);
                        if (from == to) continue;
                        add(found, from, to);
                        add(found, to, from);
                    }
        int[][] links = new int[length][];
        for (int i = 0; i < length; i++) if (found.get(i) != null) links[i] = found.get(i).stream().mapToInt(n -> n).toArray();
        return links;
    }

    private static void add(List<TreeSet<Integer>> found, int from, int to) {
        if (found.get(from) == null) found.set(from, new TreeSet<>());
        found.get(from).add(to);
    }

    /** With several mirrors, reflections are reflected again, like in a kaleidoscope. */
    private static List<double[]> images(List<Mirror> mirrors, double x, double y) {
        List<double[]> all = new ArrayList<>();
        all.add(new double[]{x, y});
        for (int i = 0; i < all.size(); i++)
            for (Mirror mirror : mirrors) {
                double[] p = mirror.reflect(all.get(i));
                if (p != null && all.size() < MOST && all.stream().noneMatch(o -> Math.abs(o[0] - p[0]) + Math.abs(o[1] - p[1]) < 0.01)) all.add(p);
            }
        return all.subList(1, all.size());
    }
}
