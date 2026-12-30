package com.paintedvoid.client;

/** How much one of the views in the painter is enlarged, and which part of it shows. */
final class Zoom {
    private static final double MAX = 8, STEP = 1.2;

    private double scale = 1;
    /** How far it's moved, as a part of the size of the view, so that it stays the same in another window. */
    private double x, y;

    double scale() { return scale; }

    boolean isOn() { return scale > 1.001; }

    void reset() {
        scale = 1;
        x = y = 0;
    }

    /** From the normal position to the enlarged one. */
    float outX(double at, int start, int size) { return (float) (start + size / 2.0 + (at - start - size / 2.0) * scale + x * size); }

    float outY(double at, int start, int size) { return (float) (start + size / 2.0 + (at - start - size / 2.0) * scale + y * size); }

    /** The other way round, for the mouse. */
    double inX(double at, int start, int size) { return start + size / 2.0 + (at - start - size / 2.0 - x * size) / scale; }

    double inY(double at, int start, int size) { return start + size / 2.0 + (at - start - size / 2.0 - y * size) / scale; }

    /** What's under the mouse stays there. */
    void scroll(double steps, double mx, double my, int startX, int startY, int size) {
        double before = scale, fromX = (mx - startX) / size - 0.5, fromY = (my - startY) / size - 0.5;
        scale = Math.clamp(scale * Math.pow(STEP, steps), 1, MAX);
        x = fromX - (fromX - x) * scale / before;
        y = fromY - (fromY - y) * scale / before;
        stayInside();
    }

    /** Moves it so that a normal position, from inX and inY, is under the mouse. */
    void drag(double atX, double atY, double mx, double my, int startX, int startY, int size) {
        x = (mx - startX - size / 2.0 - (atX - startX - size / 2.0) * scale) / size;
        y = (my - startY - size / 2.0 - (atY - startY - size / 2.0) * scale) / size;
        stayInside();
    }

    private void stayInside() {
        double most = (scale - 1) / 2;
        x = Math.clamp(x, -most, most);
        y = Math.clamp(y, -most, most);
    }
}
