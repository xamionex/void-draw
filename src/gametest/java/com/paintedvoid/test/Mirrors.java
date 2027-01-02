package com.paintedvoid.test;

import com.paintedvoid.client.compat.ClientCompat;
import com.mojang.blaze3d.platform.InputConstants;
import com.paintedvoid.client.PaintScreen;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.util.Arrays;

/** The mirror effect, painting that starts next to the shape, and blocks that are flat in one view and 3D in the other. */
public final class Mirrors {
    private Mirrors() {
    }

    private static Ui open(T t, String key) {
        t.context.runOnClient(c -> ClientCompat.open(new PaintScreen(net.minecraft.resources.Identifier.parse(key), null)));
        return new Ui(t);
    }

    private static long painted(Ui ui) {
        return Arrays.stream(ui.pixels()).filter(p -> p != 0).count();
    }

    private static void option(T t, String name, boolean value) {
        t.context.runOnClient(c -> T.call(T.type("com.paintedvoid.client.PersonalOptions"), name, value));
    }

    /** Where an end of a mirror is on the screen. */
    private static float[] dot(Ui ui, int index) {
        return ui.t.client(c -> {
            var dots = T.<java.util.List<?>>call(ui.screen, "mirrorDots", T.<Object>call(ui.screen, "activePane"));
            return new float[] {T.<Float>get(dots.get(index), "x"), T.<Float>get(dots.get(index), "y"), dots.size()};
        });
    }

    /** The faces that the newest mirror is on. */
    private static String mirrorFaces(Ui ui) {
        return ui.t.client(c -> {
            var layers = T.<java.util.List<?>>call(T.get(ui.screen, "layers"), "layers");
            for (Object layer : layers.reversed()) {
                if (!layer.getClass().getSimpleName().equals("Effect")) continue;
                return T.<java.util.List<?>>call(layer, "areas").stream().map(a -> String.valueOf(T.<Integer>call(a, "y1") / 16)).sorted().collect(java.util.stream.Collectors.joining());
            }
            return "none";
        });
    }

    private static int faceAt(Ui ui, double x, double y) {
        return ui.t.client(c -> T.<int[]>call(ui.screen, "pixelAt", x, y)[1] / 16);
    }

    /** One line that can go from face to face. */
    public static void singleMirror(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1920, 1080);
        context.runOnClient(c -> c.options.guiScale().set(2));
        option(t, "setView3d", true);
        option(t, "setMirrorAll", true);

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            t.waitForChunks(world);
            Ui cube = open(t, "minecraft:stone");
            context.runOnClient(c -> Arrays.fill(T.<int[]>get(cube.screen, "pixels"), 0));
            if (!T.<Boolean>get(cube.screen, "roomyEffects")) cube.button("Effects");
            double x = cube.layout("viewX"), y = cube.layout("viewY"), size = cube.layout("viewSize");
            double[][] spots = {{x + size * 0.35, y + size * 0.55}, {x + size * 0.65, y + size * 0.55}, {x + size * 0.5, y + size * 0.25}};
            Tools.kind(t, cube, "MIRROR");
            T.check(mirrorFaces(cube).equals("012345") && dotCount(cube) == 6, "normally it's on every face: " + mirrorFaces(cube));
            t.shot("mirror-one-0-all");
            Tools.row(t, cube, 0, 0);
            context.waitTicks(2);
            String first = mirrorFaces(cube);
            T.check(first.length() == 1 && dotCount(cube) == 2, "the switch leaves one: " + first);
            t.shot("mirror-one-1-off");

            // all faces are painted, but only one has a mirror
            t.click(spots[0][0], spots[0][1]);
            T.check(painted(cube) == 7, "it only mirrors on its own face: " + painted(cube));
            t.ctrl(InputConstants.KEY_Z);

            for (double[] spot : spots) {
                int to = faceAt(cube, spot[0], spot[1]);
                float[] end = dot(cube, 0);
                t.drag(end[0], end[1], spot[0], spot[1], 12);
                T.check(mirrorFaces(cube).equals("" + to) && dotCount(cube) == 2, "a dot takes it to face " + to + ": " + mirrorFaces(cube));
                t.shot("mirror-one-2-face-" + to);
            }

            String last = mirrorFaces(cube);
            t.ctrl(InputConstants.KEY_Z);
            T.check(!mirrorFaces(cube).equals(last), "a drag is one step of undo");
            T.check(painted(cube) == 0, "nothing was painted by that: " + painted(cube));

            // always on the main face
            t.input.pressKey(InputConstants.KEY_1);
            T.check(mirrorFaces(cube).length() == 1, "it doesn't move on its own");
            Tools.row(t, cube, 0, 1);
            context.waitTicks(2);
            T.check(mirrorFaces(cube).equals("" + cube.face()), "it comes to the main face: " + mirrorFaces(cube));
            t.shot("mirror-one-4-current");
            for (int key = 2; key < 6; key++) {
                t.input.pressKey(InputConstants.KEY_1 + key);
                context.waitTick();
                T.check(mirrorFaces(cube).equals("" + cube.face()) && dotCount(cube) == 2, "it follows to face " + cube.face() + ": " + mirrorFaces(cube));
            }
            for (double[] spot : spots) {
                int to = faceAt(cube, spot[0], spot[1]);
                if (to == cube.face()) continue;
                float[] at = dot(cube, 0);
                t.drag(at[0], at[1], spot[0], spot[1], 12);
                T.check(cube.face() == to && mirrorFaces(cube).equals("" + to), "dragging it changes the main face: " + mirrorFaces(cube));
                break;
            }
            cube.button("Deselect");
            for (double[] spot : spots) {
                int to = faceAt(cube, spot[0], spot[1]);
                if (to == cube.face()) continue;
                long had = painted(cube);
                // next to the line, which was dragged to the spot itself
                t.click(spot[0] + size * 0.05, spot[1] + size * 0.05);
                T.check(mirrorFaces(cube).equals("" + to) && painted(cube) == had + 2, "without a selection it goes where I paint: " + mirrorFaces(cube) + ", " + (painted(cube) - had));
            }
            option(t, "setMirrorFollows", false);

            // a bit over the edge
            Ui edge = open(t, "minecraft:dirt");
            context.runOnClient(c -> Arrays.fill(T.<int[]>get(edge.screen, "pixels"), 0));
            Tools.kind(t, edge, "MIRROR");
            String own = mirrorFaces(edge);
            T.check(own.length() == 1, "new ones are the same from then on: " + own);
            float[] end = dot(edge, 1);
            t.drag(end[0], end[1], end[0] + 3, end[1] + 3, 4);
            T.check(mirrorFaces(edge).equals(own), "it stays for the edge: " + mirrorFaces(edge));

            // the canvas, where the tabs are for the other faces
            option(t, "setView3d", false);
            Ui flat = open(t, "minecraft:stone");
            context.runOnClient(c -> Arrays.fill(T.<int[]>get(flat.screen, "pixels"), 0));
            Tools.kind(t, flat, "MIRROR");
            int before = flat.face();
            end = dot(flat, 0);
            var tab = t.client(c -> {
                var tabs = T.<net.minecraft.client.gui.components.Button[]>get(flat.screen, "tabs");
                var one = tabs[before == 0 ? 0 : 1];
                return new double[] {one.getX() + one.getWidth() / 2.0, one.getY() + 8};
            });
            t.drag(end[0], end[1], tab[0], tab[1], 12);
            T.check(flat.face() != before && mirrorFaces(flat).equals("" + flat.face()) && dotCount(flat) == 2, "a tab takes it along: " + before + " to " + flat.face() + ", " + mirrorFaces(flat));
            t.shot("mirror-one-3-canvas");
            Tools.row(t, flat, 0, 0);
            context.waitTicks(2);
            T.check(mirrorFaces(flat).equals("012345"), "and back to all: " + mirrorFaces(flat));

            // saved with the painting
            Tools.row(t, flat, 0, 0);
            context.waitTicks(2);
            String kept = mirrorFaces(flat);
            flat.clickPixel(3, 3);
            byte[] data = t.client(c -> {
                T.call(flat.screen, "takeOver");
                return T.<byte[]>call(T.get(flat.screen, "layers"), "write");
            });
            String read = t.client(c -> {
                Object layers = T.call(T.type("com.paintedvoid.client.PaintLayers"), "read", data, 16, T.<int[]>get(flat.screen, "pixels").clone());
                Object effect = T.<java.util.List<?>>call(layers, "layers").getFirst();
                return T.<java.util.List<?>>call(effect, "areas").stream().map(a -> String.valueOf(T.<Integer>call(a, "y1") / 16)).collect(java.util.stream.Collectors.joining());
            });
            T.check(read.equals(kept), "it's saved with its face: " + read);

            // a mob
            Ui item = open(t, "minecraft:item/shield");
            Tools.kind(t, item, "MIRROR");
            T.check(T.<java.util.List<?>>get(T.get(item.screen, "effects"), "onAllFaces").get(0) == null, "there's no switch without faces");
        } finally {
            option(t, "setMirrorAll", true);
            option(t, "setMirrorFollows", false);
            option(t, "setView3d", true);
            context.runOnClient(c -> {
                ClientCompat.open(null);
                c.options.guiScale().set(0);
            });
            t.input.resizeWindow(1280, 720);
        }

        T.finish();
    }

    public static void mirrors(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1920, 1080);
        context.runOnClient(c -> c.options.guiScale().set(3));
        option(t, "setShowSecondView", false);
        option(t, "setView3d", true);

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            t.waitForChunks(world);

            // a canvas
            Ui ui = open(t, "minecraft:item/diamond");
            Tools.kind(t, ui, "MIRROR");
            ui.clickPixel(2, 5);
            T.check(painted(ui) == 2 && ui.pixel(0, 2, 5) != 0 && ui.pixel(0, 13, 5) != 0, "it paints on both sides");
            Tools.kind(t, ui, "MIRROR");
            ui.clickPixel(1, 3);
            T.check(painted(ui) == 6 && ui.pixel(0, 14, 12) != 0, "a second one makes it four times: " + painted(ui));
            Tools.kind(t, ui, "MIRROR");
            ui.clickPixel(4, 6);
            T.check(painted(ui) == 14, "and a third one eight times: " + painted(ui));
            t.move(3, 3);
            context.waitTick();
            t.shot("mirror-canvas");
            for (int i = 0; i < 6; i++) t.ctrl(InputConstants.KEY_Z);
            T.check(painted(ui) == 0 && dotCount(ui) == 0, "undo takes back all of it");

            // the ends
            t.input.pressKey(InputConstants.KEY_M);
            T.check(dotCount(ui) == 2, "M adds one");
            float[] end = dot(ui, 1);
            int cell = ui.layout("cell");
            t.drag(end[0], end[1], end[0], ui.layout("canvasY") + 8 * cell, 6);
            T.check(painted(ui) == 0, "dragging an end doesn't paint");
            ui.clickPixel(2, 3);
            ui.clickPixel(2, 12);
            T.check(painted(ui) == 3 && ui.pixel(0, 13, 3) != 0 && ui.pixel(0, 13, 12) == 0, "it stops at its end: " + painted(ui));
            end = dot(ui, 0);
            t.drag(end[0], end[1], ui.layout("canvasX") + 4 * cell, end[1], 6);
            t.shot("mirror-tilted");
            for (int i = 0; i < 2; i++) t.ctrl(InputConstants.KEY_Z);
            T.check(painted(ui) == 2, "a whole drag is one step of undo: " + painted(ui));
            t.input.pressKey(InputConstants.KEY_M);
            T.check(dotCount(ui) == 0 && painted(ui) == 2, "M again takes it away, but not the painting");

            // a tilted one leaves no gaps
            context.runOnClient(c -> {
                int[] pixels = T.get(ui.screen, "pixels");
                Arrays.fill(pixels, 0);
            });
            t.input.pressKey(InputConstants.KEY_M);
            end = dot(ui, 0);
            t.drag(end[0], end[1], ui.layout("canvasX") + 5.5 * cell, end[1], 6);
            end = dot(ui, 1);
            t.drag(end[0], end[1], ui.layout("canvasX") + 10.5 * cell, end[1], 6);
            context.runOnClient(c -> T.set2(ui.screen, "brushSize", 5));
            ui.clickPixel(3, 9);
            boolean gaps = false;
            int[] px = ui.pixels();
            for (int y = 1; y < 15; y++) for (int x = 1; x < 15; x++) gaps |= px[y * 16 + x] == 0 && px[y * 16 + x - 1] != 0 && px[y * 16 + x + 1] != 0 && px[y * 16 - 16 + x] != 0 && px[y * 16 + 16 + x] != 0;
            T.check(!gaps && painted(ui) > 40, "a tilted one has no gaps: " + painted(ui));
            t.shot("mirror-tilted-big");

            // starting next to it
            Ui item = open(t, "minecraft:item/diamond");
            context.runOnClient(c -> Arrays.fill(T.<int[]>get(item.screen, "pixels"), 0));
            t.drag(item.layout("canvasX") - 4, item.py(4), item.px(5), item.py(4), 20);
            T.check(painted(item) == 6, "a line can start next to the canvas: " + painted(item));
            t.ctrl(InputConstants.KEY_Z);
            T.check(painted(item) == 0, "and is one step of undo");

            // a block in 3D
            Ui cube = open(t, "minecraft:stone");
            context.runOnClient(c -> Arrays.fill(T.<int[]>get(cube.screen, "pixels"), 0));
            double x = cube.layout("viewX"), y = cube.layout("viewY"), size = cube.layout("viewSize");
            float yaw = cube.number("sYaw");
            t.drag(x + 4, y + size * 0.6, x + size * 0.5, y + size * 0.6, 30);
            T.check(painted(cube) > 12 && painted(cube) % 6 == 0 && cube.number("sYaw") == yaw, "the same for a block, and it doesn't turn: " + painted(cube));
            t.ctrl(InputConstants.KEY_Z);
            Tools.kind(t, cube, "MIRROR");
            T.check(dotCount(cube) == 6, "its line is on all three sides that show: " + dotCount(cube));
            t.click(x + size * 0.35, y + size * 0.55);
            T.check(painted(cube) == 12, "and it's mirrored on all six: " + painted(cube));
            t.shot("mirror-block");

            // faces keep what they have
            context.runOnClient(c -> {
                int[] pixels = T.get(cube.screen, "pixels");
                for (int i = 0; i < pixels.length; i++) pixels[i] = 0xFF000000 | i / 256 * 40;
            });
            int[] before = cube.pixels();
            Tools.kind(t, cube, "INVERT");
            int[] after = cube.pixels();
            boolean own = true;
            for (int i = 0; i < after.length; i++) own &= after[i] == (0xFFFFFFFF ^ before[i] & 0xFFFFFF);
            T.check(own, "an effect on all faces changes each of them, without copying one");
            t.ctrl(InputConstants.KEY_Z);
            cube.button("Fill all");
            T.check(Arrays.stream(cube.pixels()).distinct().count() == 1, "fill goes on all of them");
            t.ctrl(InputConstants.KEY_Z);
            t.input.pressKey(InputConstants.KEY_S);
            t.click(x + size * 0.35, y + size * 0.55);
            t.ctrl(InputConstants.KEY_C);
            t.ctrl(InputConstants.KEY_V);
            t.input.pressKey(InputConstants.KEY_RETURN);
            int changed = 0;
            after = cube.pixels();
            for (int i = 0; i < after.length; i++) if (after[i] != before[i]) changed++;
            T.check(changed == 5, "pasting only puts the picture on the others: " + changed);
            t.input.pressKey(InputConstants.KEY_B);

            // a mob's sheet and a shield
            Ui shield = open(t, "minecraft:item/shield");
            context.runOnClient(c -> Arrays.fill(T.<int[]>get(shield.screen, "pixels"), 0));
            Tools.kind(t, shield, "MIRROR");
            T.check(dotCount(shield) == 2, "on other shapes it's on one side: " + dotCount(shield));
            t.click(x + size * 0.4, y + size * 0.3);
            T.check(painted(shield) == 2, "and works there: " + painted(shield));
            t.shot("mirror-shield");

            // the second view
            Ui log = open(t, "minecraft:oak_log");
            context.runOnClient(c -> Arrays.fill(T.<int[]>get(log.screen, "pixels"), 0));
            log.button("2nd view: off");
            context.waitTicks(2);
            t.shot("views-3d-3d");
            log.button("3D view: ON");
            context.waitTicks(2);
            T.check(T.<Boolean>call(log.screen, "showsSecond") && !log.screen.isShape() && T.get(log.screen, "shape2") != null, "the second view stays in 3D");
            log.clickPixel(3, 3);
            T.check(painted(log) == 4, "the canvas still works: " + painted(log));
            double half = log.layout("viewSize") / 2.0, x2 = log.layout("viewX") + half, y2 = log.layout("secondY") + half;
            t.click(x2 - half * 0.2, y2 + half * 0.2);
            T.check(painted(log) == 8, "and so does the other one: " + painted(log));
            float turned = log.number("sYaw2");
            t.drag(x2, y2, x2 + 20, y2, 4, InputConstants.MOUSE_BUTTON_RIGHT);
            T.check(log.number("sYaw2") != turned, "the right button turns it");
            Tools.kind(t, log, "MIRROR");
            t.move(3, 3);
            context.waitTicks(2);
            t.shot("views-flat-3d");
            t.move(x2 - 3, y2);
            t.input.pressKey(InputConstants.KEY_S);
            t.drag(x2 - half * 0.3, y2, x2 - half * 0.1, y2 + half * 0.2, 5);
            t.ctrl(InputConstants.KEY_C);
            t.move(log.px(5), log.py(5));
            t.ctrl(InputConstants.KEY_V);
            context.waitTick();
            T.check(T.get(log.screen, "floating") != null, "copy in one, paste in the other");
            t.shot("views-paste");
            t.move(x2, y2);
            context.waitTicks(2);
            t.input.pressKey(InputConstants.KEY_ESCAPE);
            t.input.pressKey(InputConstants.KEY_B);
            click3d(log);
            context.waitTicks(2);
            T.check(T.get(log.screen, "shape2") == null, "it can be flat too");
            t.click(x2 + half * 0.1, y2 + half * 0.7);
            t.shot("views-flat-flat");
            log.button("3D view: off");
            context.waitTicks(2);
            t.shot("views-3d-flat");
            T.check(log.screen.isShape() && T.get(log.screen, "shape2") == null, "or only the second one");
            Ui again = open(t, "minecraft:stone");
            T.check(again.screen.isShape() && T.get(again.screen, "shape2") == null && T.<Boolean>call(again.screen, "showsSecond"), "both are remembered");

            // items have a second canvas, and their own option for it
            Ui gem = open(t, "minecraft:item/diamond");
            T.check(!T.<Boolean>call(gem.screen, "showsSecond"), "it's still off for items");
            context.runOnClient(c -> Arrays.fill(T.<int[]>get(gem.screen, "pixels"), 0));
            gem.button("2nd view: off");
            context.waitTicks(2);
            T.check(T.<Boolean>call(gem.screen, "showsSecond") && T.get(gem.screen, "second3dBtn") == null, "an item can have two canvases");
            gem.clickPixel(3, 3);
            double wide = gem.layout("viewSize") / 16.0;
            t.click(gem.layout("viewX") + 10.5 * wide, gem.layout("secondY") + 12.5 * wide);
            T.check(painted(gem) == 2 && gem.pixel(0, 3, 3) != 0 && gem.pixel(0, 10, 12) != 0, "both can be painted on: " + painted(gem));
            t.move(gem.layout("viewX") + 8 * wide, gem.layout("secondY") + 8 * wide);
            t.input.holdControl();
            t.input.scroll(3);
            t.input.releaseControl();
            context.waitTicks(2);
            T.check(T.<Boolean>call(T.get(gem.screen, "zoom2"), "isOn") && !T.<Boolean>call(T.get(gem.screen, "zoom"), "isOn"), "only the second one is larger");
            t.shot("views-item");
            option(t, "setShowSecondView", false);
            T.check(T.<Boolean>call(open(t, "minecraft:item/diamond").screen, "showsSecond") && !T.<Boolean>call(open(t, "minecraft:stone").screen, "showsSecond"), "items and blocks are remembered separately");
            option(t, "setShowSecondView", true);

            // what's written has to fit
            for (int[] window : new int[][] {{1920, 1080, 2}, {1280, 720, 2}, {854, 480, 2}, {640, 480, 2}, {1920, 1080, 4}}) {
                context.runOnClient(c -> c.options.guiScale().set(window[2]));
                t.input.resizeWindow(window[0], window[1]);
                context.waitTicks(3);
                Ui some = open(t, "minecraft:stone");
                t.input.holdShift();
                t.input.pressKey(InputConstants.KEY_1 + 1);
                t.input.releaseShift();
                t.move(3, 3);
                context.waitTicks(2);
                t.shot("text-" + window[0] + "x" + window[2]);
                boolean fits = t.client(c -> {
                    Object done = T.get(some.screen, "doneBtn");
                    return ((net.minecraft.client.gui.components.Button) done).getX() + 40 <= some.screen.width;
                });
                T.check(fits, "there's room for what's edited");
            }
        } finally {
            option(t, "setShowSecondView", false);
            option(t, "setShowSecondCanvas", false);
            option(t, "setSecondView3d", true);
            option(t, "setView3d", true);
            context.runOnClient(c -> {
                ClientCompat.open(null);
                c.options.guiScale().set(0);
            });
            t.input.resizeWindow(1280, 720);
        }

        T.finish();
    }

    private static void click3d(Ui ui) {
        var button = T.<net.minecraft.client.gui.components.Button>get(ui.screen, "second3dBtn");
        ui.t.click(button.getX() + 5, button.getY() + 5);
    }

    private static int dotCount(Ui ui) {
        ui.t.context.waitTick();
        return ui.t.client(c -> T.<java.util.List<?>>call(ui.screen, "mirrorDots", T.<Object>call(ui.screen, "activePane")).size());
    }
}
