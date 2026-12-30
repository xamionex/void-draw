package com.paintedvoid.client;

/** Something that was just pasted. It can still be moved and resized, and what's under it isn't lost before it's done. Positions are pixels of the whole painting. */
final class FloatingPicture {
    /** A dot to pull at. Each number is -1 for the left or top, 0 for the middle, and 1 for the right or bottom. */
    record Dot(int x, int y) {}

    /** The last one is the only one for tiny pictures. */
    static final Dot[] DOTS = {new Dot(0, -1), new Dot(-1, 0), new Dot(1, 0), new Dot(0, 1), new Dot(-1, -1), new Dot(1, -1), new Dot(-1, 1), new Dot(1, 1)};
    private static final int LONGEST = 256;

    private final Picture source;
    private final int[] before;
    private Picture shown;
    /** The width divided by the height, which stays the same unless only one of them is changed. */
    private double ratio;
    private double middleX, middleY;
    /** The side of the shape that it's on, or null on a canvas. */
    private ShapeModel.Face side;
    private Match.Area area;

    // where it was when the mouse grabbed it
    private double grabX, grabY, startX, startY;
    private int startW, startH;
    private Dot dot;

    /** @param fit makes it smaller if it doesn't fit */
    FloatingPicture(Picture source, int[] pixels, ShapeModel.Face side, Match.Area area, double x, double y, boolean fit) {
        this.source = source;
        this.before = pixels.clone();
        this.ratio = (double) source.w() / source.h();
        int w = area.x2() - area.x1(), h = area.y2() - area.y1();
        double scale = fit ? Math.min(1, Math.min((double) w / source.w(), (double) h / source.h())) : 1;
        this.shown = source.resized(Math.max(1, (int) Math.round(source.w() * scale)), Math.max(1, (int) Math.round(source.h() * scale)));
        moveTo(side, area, x, y);
        keepInside();
    }

    /** It doesn't stick out if it fits, and covers everything if it's bigger. */
    private boolean isInside() { return left() == inside(left(), w(), area.x1(), area.x2()) && top() == inside(top(), h(), area.y1(), area.y2()); }

    private void keepInside() {
        middleX = inside(left(), w(), area.x1(), area.x2()) + w() / 2.0;
        middleY = inside(top(), h(), area.y1(), area.y2()) + h() / 2.0;
    }

    private static int inside(int start, int size, int from, int to) { return Math.clamp(start, Math.min(from, to - size), Math.max(from, to - size)); }

    void moveTo(ShapeModel.Face side, Match.Area area, double x, double y) {
        this.side = side;
        this.area = area;
        middleX = x;
        middleY = y;
    }

    ShapeModel.Face side() { return side; }

    int w() { return shown.w(); }

    int h() { return shown.h(); }

    int left() { return (int) Math.floor(middleX - w() / 2.0 + 0.5); }

    int top() { return (int) Math.floor(middleY - h() / 2.0 + 0.5); }

    boolean contains(int x, int y) { return x >= left() && y >= top() && x < left() + w() && y < top() + h(); }

    private void resize(int w, int h) { shown = source.resized(Math.clamp(w, 1, LONGEST), Math.clamp(h, 1, LONGEST)); }

    /** Keeps its proportions. */
    private void resize(double longest) {
        longest = Math.clamp(Math.round(longest), 1, LONGEST);
        resize((int) Math.round(ratio >= 1 ? longest : longest * ratio), (int) Math.round(ratio >= 1 ? longest / ratio : longest));
    }

    void scroll(int steps, boolean onlyWidth, boolean onlyHeight) {
        boolean inside = isInside();
        if (!onlyWidth && !onlyHeight) resize(Math.max(w(), h()) + steps);
        else {
            resize(onlyWidth ? w() + steps : w(), onlyWidth ? h() : h() + steps);
            ratio = (double) w() / h();
        }
        if (inside) keepInside();
    }

    /** @param dot what the mouse pulls at, or null to move the whole picture */
    void grab(Dot dot, double x, double y) {
        this.dot = dot;
        grabX = x;
        grabY = y;
        startX = middleX;
        startY = middleY;
        startW = w();
        startH = h();
    }

    /** @param free lets corners change the proportions too */
    void drag(double x, double y, boolean free) {
        double dx = x - grabX, dy = y - grabY;
        if (dot == null) {
            // a part of it always stays in sight
            middleX = Math.clamp(startX + Math.round(dx), area.x1() + 1 - w() / 2.0, area.x2() - 1 + w() / 2.0);
            middleY = Math.clamp(startY + Math.round(dy), area.y1() + 1 - h() / 2.0, area.y2() - 1 + h() / 2.0);
            return;
        }
        double w = startW + dot.x * dx, h = startH + dot.y * dy;
        if (dot.x != 0 && dot.y != 0 && !free) resize(Math.max(startW, startH) * Math.max(w / startW, h / startH));
        else {
            resize((int) Math.round(w), (int) Math.round(h));
            ratio = (double) w() / h();
        }
        // the other side stays where it is
        middleX = startX + dot.x * (w() - startW) / 2.0;
        middleY = startY + dot.y * (h() - startH) / 2.0;
    }

    /**
     * @param clear whether pixels can be partly see-through
     * @param copies how far away the same pixel of each other face is that it goes on too
     */
    void draw(int[] pixels, int width, boolean clear, int[] copies) {
        System.arraycopy(before, 0, pixels, 0, pixels.length);
        int left = left(), top = top();
        for (int y = Math.max(top, area.y1()); y < Math.min(top + h(), area.y2()); y++)
            for (int x = Math.max(left, area.x1()); x < Math.min(left + w(), area.x2()); x++) {
                int p = shown.px()[(y - top) * w() + x - left];
                if (p >>> 24 == 0) continue;
                int i = y * width + x;
                pixels[i] = clear ? p : p | 0xFF000000;
                for (int c : copies) pixels[i + c] = pixels[i];
            }
    }
}
