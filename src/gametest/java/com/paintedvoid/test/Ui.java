package com.paintedvoid.test;

import com.paintedvoid.client.compat.ClientCompat;
import com.mojang.blaze3d.platform.InputConstants;
import com.paintedvoid.client.ClientPaints;
import com.paintedvoid.client.PaintScreen;

import net.minecraft.client.gui.components.Button;
import net.minecraft.resources.Identifier;

/** Drives the paint screen that is open right now, with real mouse input. */
final class Ui {
    final T t;
    final PaintScreen screen;

    Ui(T t) {
        this.t = t;
        t.context.waitForScreen(PaintScreen.class);
        this.screen = t.client(client -> (PaintScreen) ClientCompat.screen());
        t.context.waitTick();
    }

    String key() {
        return this.screen.testKey().toString();
    }

    int layout(String field) {
        return T.<Integer>get(this.screen, field);
    }

    float number(String field) {
        return T.<Float>get(this.screen, field);
    }

    double px(double x) {
        return layout("canvasX") + (x + 0.5) * layout("cell");
    }

    double py(double y) {
        return layout("canvasY") + (y + 0.5) * layout("cell");
    }

    void clickPixel(int x, int y) {
        this.t.click(px(x), py(y));
    }

    void rightClickPixel(int x, int y) {
        this.t.click(px(x), py(y), InputConstants.MOUSE_BUTTON_RIGHT);
    }

    void dragPixels(int x0, int y0, int x1, int y1) {
        this.t.drag(px(x0), py(y0), px(x1), py(y1), Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)));
    }

    int[] pixels() {
        return this.t.client(c -> T.<int[]>get(this.screen, "pixels").clone());
    }

    int pixel(int face, int x, int y) {
        return pixels()[face * 256 + y * 16 + x];
    }

    int face() {
        return layout("face");
    }

    boolean allFaces() {
        return T.<Boolean>call(this.screen, "allFaces");
    }

    int color() {
        return T.<Integer>call(this.screen, "brushColor");
    }

    String tool() {
        return T.get(this.screen, "tool").toString();
    }

    /** Clicks the middle of the button with this label. */
    void button(String label) {
        // some blocks start with only their sides
        if (label.equals("Fill all") && T.<Boolean>get(this.screen, "tabbed") && !allFaces()) {
            this.t.input.pressKey(InputConstants.KEY_A);
        }

        double[] at = this.t.client(c -> {
            for (var child : this.screen.children()) {
                if (child instanceof Button b && b.getMessage().getString().equals(label)) {
                    return new double[] {b.getX() + b.getWidth() / 2.0, b.getY() + b.getHeight() / 2.0};
                }
            }

            return null;
        });

        if (at == null) {
            throw new AssertionError("No button " + label);
        }

        this.t.click(at[0], at[1]);
    }

    /** Its text is shorter in small windows. */
    void copyFace() {
        Button b = T.get(this.screen, "copyBtn");
        this.t.click(b.getX() + b.getWidth() / 2.0, b.getY() + b.getHeight() / 2.0);
    }

    int pickerX() {
        return layout("pickX");
    }

    int pickerY() {
        return layout("pickY");
    }

    void swatch(int index, boolean recent) {
        int top = layout("palY") + (recent ? 4 * 13 + 12 : 0);
        this.t.click(pickerX() + index % 6 * 13 + 6, top + index / 6 * 13 + 6);
    }

    void finish() {
        button("Done");
    }

    /** Who painted this, or null if nobody has yet. */
    static String painterOf(T t, String key) {
        Identifier id = Identifier.parse(key);
        return t.client(client -> ClientPaints.get(id) == null ? null : ClientPaints.painter(id));
    }

    static boolean isFilledWith(T t, String key, int color) {
        return t.client(client -> java.util.Arrays.stream(ClientPaints.get(Identifier.parse(key))).allMatch(pixel -> pixel == color));
    }
}
