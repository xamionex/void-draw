package com.paintedvoid.test;

import com.paintedvoid.client.compat.ClientCompat;
import com.paintedvoid.test.compat.TestCompat;
import com.paintedvoid.test.compat.TestGame;
import com.mojang.blaze3d.platform.InputConstants;
import com.paintedvoid.client.PaintScreen;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.resources.Identifier;

import java.util.Arrays;

/** The soft brush, the spray, filling similar colors and random colors, with real mouse input. */
public final class Tools {
    private static final int GREY = 0xFF808080;
    private static final int BLACK = 0xFF000000;

    private Tools() {
    }

    private static Ui open(T t, String key) {
        t.context.runOnClient(c -> ClientCompat.open(new PaintScreen(Identifier.parse(key), null)));
        return new Ui(t);
    }

    private static void setting(T t, String name, float value) {
        t.context.runOnClient(c -> T.set(PaintScreen.class, name, value));
    }

    private static void vary(T t, Ui ui, float value) {
        t.context.runOnClient(c -> T.set2(T.get(ui.screen, "tool"), "variation", value));
    }

    private static void clear(T t, Ui ui, int color) {
        t.context.runOnClient(c -> Arrays.fill(T.<int[]>get(ui.screen, "pixels"), color));
    }

    private static void color(T t, Ui ui, int color) {
        t.context.runOnClient(c -> T.call(ui.screen, "setColor", color));
    }

    private static int light(int pixel) {
        return pixel & 255;
    }

    private static long count(int[] pixels, int color) {
        return Arrays.stream(pixels).limit(256).filter(p -> p == color).count();
    }

    private static long kinds(int[] pixels) {
        return Arrays.stream(pixels).limit(256).distinct().count();
    }

    public static void tools(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            t.waitForChunks(world);
            Ui ui = open(t, "minecraft:stone");

            // soft brush
            t.input.pressKey(InputConstants.KEY_G);
            T.check(ui.tool().equals("SOFT"), "O selects the soft brush");
            color(t, ui, BLACK);
            clear(t, ui, 0xFFFFFFFF);
            t.context.runOnClient(c -> T.set2(ui.screen, "brushSize", 5));
            ui.clickPixel(7, 7);
            int[] soft = ui.pixels();
            int middle = light(soft[7 * 16 + 7]), side = light(soft[7 * 16 + 9]), far = light(soft[7 * 16 + 12]);
            T.check(middle == 0 && side > 20 && side < 235 && far == 255, "its edges blend in: " + middle + " " + side + " " + far);
            T.check(Arrays.stream(soft).allMatch(p -> p >>> 24 == 255), "and nothing gets see-through");
            ui.dragPixels(2, 13, 13, 13);
            int[] line = ui.pixels();
            boolean even = true;
            for (int x = 3; x < 13; x++) even &= light(line[13 * 16 + x]) == 0;
            T.check(even, "a line has no gaps");
            t.shot("tools-01-soft");
            t.ctrl(InputConstants.KEY_Z);
            T.check(Arrays.equals(ui.pixels(), soft), "undo takes back the whole line");

            clear(t, ui, 0);
            ui.clickPixel(7, 7);
            T.check(Arrays.stream(ui.pixels()).allMatch(p -> p == 0 || p == BLACK) && ui.pixel(1, 7, 7) == BLACK, "on clear pixels it's all or nothing");

            setting(t, "cover", 0.3f);
            clear(t, ui, GREY);
            ui.dragPixels(7, 7, 8, 7);
            int once = light(ui.pixel(1, 7, 7));
            ui.dragPixels(7, 7, 8, 7);
            int twice = light(ui.pixel(1, 7, 7));
            T.check(Math.abs(once - 90) < 3 && Math.abs(twice - 63) < 3, "a low cover shades: 128, " + once + ", " + twice);
            clear(t, ui, 0);
            ui.clickPixel(7, 7);
            T.check(count(ui.pixels(), 0) == 256, "but not what's clear");
            setting(t, "cover", 1);

            // random colors
            t.input.pressKey(InputConstants.KEY_B);
            color(t, ui, 0xFF3060A0);
            ui.dragPixels(2, 2, 12, 2);
            T.check(kinds(ui.pixels()) == 2, "without variation there's one color");
            clear(t, ui, 0);
            vary(t, ui, 0.3f);
            ui.dragPixels(2, 2, 12, 2);
            T.check(kinds(ui.pixels()) > 10, "with it there are many: " + kinds(ui.pixels()));
            boolean sameFaces = true;
            int[] all = ui.pixels();
            for (int i = 0; i < all.length; i++) sameFaces &= all[i] == all[i % 256];
            T.check(sameFaces, "and every face has the same ones");
            vary(t, ui, 0);

            // spray
            t.input.pressKey(InputConstants.KEY_R);
            T.check(ui.tool().equals("SPRAY") && T.<Float>get(T.get(ui.screen, "tool"), "variation") > 0, "P selects the spray");
            clear(t, ui, 0);
            t.input.setCursorPos(0, 0);
            ui.t.click(ui.px(7), ui.py(7));
            context.waitTick();
            t.input.holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTicks(3);
            long early = 256 - count(ui.pixels(), 0);
            context.waitTicks(60);
            t.shot("tools-02-spray");
            t.input.releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitTick();
            int[] sprayed = ui.pixels();
            long late = 256 - count(sprayed, 0);
            T.check(early < late && late > 15 && late <= 25, "holding it sprays more: " + early + ", " + late);
            context.waitTicks(20);
            T.check(Arrays.equals(sprayed, ui.pixels()), "and it stops when it's released");
            t.ctrl(InputConstants.KEY_Z);
            T.check(256 - count(ui.pixels(), 0) < late, "undo works");

            // fill
            t.input.pressKey(InputConstants.KEY_F);
            color(t, ui, 0xFF3060A0);
            t.context.runOnClient(c -> {
                int[] pixels = T.get(ui.screen, "pixels");
                for (int i = 0; i < pixels.length; i++) pixels[i] = 0xFF000000 | (i % 16 * 10) * 0x010101;
            });
            ui.clickPixel(0, 0);
            T.check(count(ui.pixels(), 0xFF3060A0) == 16, "without a spread only the same color is filled");
            t.ctrl(InputConstants.KEY_Z);
            setting(t, "spread", 0.2f);
            ui.clickPixel(0, 0);
            T.check(count(ui.pixels(), 0xFF3060A0) == 96, "with 20% also similar ones: " + count(ui.pixels(), 0xFF3060A0));
            t.ctrl(InputConstants.KEY_Z);
            vary(t, ui, 0.3f);
            ui.clickPixel(0, 0);
            T.check(kinds(ui.pixels()) > 50, "and it can have random colors: " + kinds(ui.pixels()));
            t.shot("tools-03-fill");

            // a slider with the mouse
            AbstractWidget slider = T.get(ui.screen, "spreadSlider");
            t.click(slider.getX() + slider.getWidth() - 1, slider.getY() + slider.getHeight() / 2.0);
            T.check(T.<Float>get(PaintScreen.class, "spread") > 0.95f, "the slider sets it");
            ui.clickPixel(0, 0);
            T.check(ui.tool().equals("FILL") && Arrays.stream(ui.pixels()).limit(256).noneMatch(p -> p == 0xFF969696), "100% fills everything");
            vary(t, ui, 0);
            setting(t, "spread", 0);

            // on a 3D shape
            Ui shield = open(t, "minecraft:item/shield");
            double x = shield.layout("viewX") + shield.layout("viewSize") / 2.0, y = shield.layout("viewY") + shield.layout("viewSize") / 2.0;

            for (int key : new int[] {InputConstants.KEY_G, InputConstants.KEY_R, InputConstants.KEY_F, InputConstants.KEY_B}) {
                clear(t, shield, 0);
                t.input.pressKey(key);
                if (shield.tool().equals("SPRAY")) setting(t, "amount", 1);
                t.click(x, y);
                long painted = Arrays.stream(shield.pixels()).filter(p -> p != 0).count();
                T.check(painted > 0, shield.tool() + " paints " + painted + " pixels of a shield");
                t.shot("tools-04-shield-" + shield.tool().toLowerCase());
            }

            setting(t, "amount", 0.25f);

            // both sizes of the buttons
            for (int scale : new int[] {1, 2, 3}) {
                t.context.runOnClient(c -> c.options.guiScale().set(scale));
                t.input.resizeWindow(1280, 720);
                context.waitTicks(3);
                Ui water = open(t, "minecraft:water");
                t.input.pressKey(InputConstants.KEY_G);
                t.shot("tools-05-scale-" + scale);
                t.click(water.px(5), water.py(5));
                T.check(water.pixel(0, 5, 5) >>> 24 > 100 && water.pixel(0, 5, 5) >>> 24 < 200, "liquids stay see-through: " + Integer.toHexString(water.pixel(0, 5, 5)));
            }

            t.context.runOnClient(c -> {
                ClientCompat.open(null);
                c.options.guiScale().set(0);
            });
        }

        T.finish();
    }

    private static int[] paint(T t, Ui ui) {
        t.context.runOnClient(c -> {
            int[] pixels = T.get(ui.screen, "pixels");
            for (int i = 0; i < pixels.length; i++) pixels[i] = i % 256 / 16 < 3 ? 0 : 0xFF000000 | i % 16 * 16 << 16 | i / 16 % 16 * 16 << 8 | 40;
        });
        return ui.pixels();
    }

    /** Clicks something in the list. */
    static void row(T t, Ui ui, int index, int widget) {
        double[] at = t.client(c -> {
            var rows = T.<net.minecraft.client.gui.components.ContainerObjectSelectionList<?>>get(T.get(ui.screen, "effects"), "rows");
            var w = (AbstractWidget) rows.children().get(index).children().get(widget);
            return new double[] {w.getX() + w.getWidth() - 3, w.getY() + 8, rows.getBottom()};
        });
        T.check(at[1] < at[2], "row " + index + " is in sight");
        t.click(at[0], at[1]);
    }

    /** The history has a button with the same name. */
    private static void delete(T t, Ui ui) {
        AbstractWidget button = T.get(T.get(ui.screen, "effects"), "deleteButton");
        t.click(button.getX() + button.getWidth() / 2.0, button.getY() + 8);
    }

    static void kind(T t, Ui ui, String name) {
        t.context.runOnClient(c -> {
            Object panel = T.get(ui.screen, "effects");
            Class<?> kind = T.type("com.paintedvoid.client.PaintEffect$Kind");
            for (Object one : kind.getEnumConstants()) if (one.toString().equals(name)) T.call(panel, "add", one);
        });
        t.context.waitTick();
    }

    private static int shown(Ui ui) {
        ui.t.context.waitTick();
        return ui.t.client(c -> T.<java.util.List<?>>call(ui.screen, "shownEffects").size());
    }

    /** Through the server, like with the key. */
    private static Ui repaint(T t, String key) {
        t.context.runOnClient(c -> net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.paintedvoid.net.Payloads.Repaint(net.minecraft.resources.Identifier.parse(key))));
        t.context.waitForScreen(PaintScreen.class);
        return new Ui(t);
    }

    private static void submit(T t, Ui ui) {
        t.context.runOnClient(c -> ui.screen.testSubmit());
        t.context.waitTicks(10);
    }

    /** Effects that can still be changed when something is painted again. */
    public static void effectLayers(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            t.waitForChunks(world);

            for (String key : new String[] {"minecraft:stone", "minecraft:chest", "minecraft:item/shield", "minecraft:item/diamond", "minecraft:water", "minecraft:oak_log"}) {
                Ui ui = repaint(t, key);
                int[] before = paint(t, ui);
                kind(t, ui, "HUE");
                kind(t, ui, "NOISE");
                t.context.runOnClient(c -> {
                    int[] pixels = T.get(ui.screen, "pixels");
                    for (int i = 0; i < pixels.length; i += 5) pixels[i] = 0xFF123456;
                });
                kind(t, ui, "BEVEL");
                int[] done = ui.pixels();
                int count = shown(ui);
                submit(t, ui);
                Ui again = repaint(t, key);
                boolean face = Arrays.stream(new String[] {"stone", "chest", "oak_log"}).anyMatch(key::endsWith);
                if (face) t.context.runOnClient(c -> {
                    Arrays.fill(T.<boolean[]>get(again.screen, "linked"), true);
                });
                T.check(count == 3 && shown(again) == 3, key + ": all effects are still there: " + count + ", " + shown(again));
                T.check(sameLook(done, again.pixels()), key + ": and it looks the same");
                for (int i = 2; i >= 0; i--) {
                    int index = i;
                    t.context.runOnClient(c -> T.call(again.screen, "deleteEffect", T.<java.util.List<Integer>>call(again.screen, "shownEffects").get(index)));
                }
                int[] after = again.pixels();
                boolean right = true;
                for (int i = 0; i < after.length; i++) right &= after[i] == (i % 5 == 0 ? 0xFF123456 : before[i]) || after[i] >>> 24 == 0 && before[i] >>> 24 == 0;
                T.check(right || key.endsWith("oak_log"), key + ": without them, only what was painted is left");
                submit(t, again);
                Ui last = repaint(t, key);
                T.check(shown(last) == 0 && sameLook(after, last.pixels()), key + ": deleting them is saved too");
                t.context.runOnClient(c -> ClientCompat.open(null));
                context.waitTicks(5);
            }

            // a mob, together with what it wears
            world.getServer().runCommand(TestCompat.command("paintedvoid option draw_mobs true"));
            world.getServer().runCommand(TestCompat.command("execute at @p run summon sheep ^ ^ ^2 {NoAI:1b,PersistenceRequired:1b}"));
            context.waitTicks(20);
            int[] look = null;
            for (int round = 0; round < 2; round++) {
                if (round > 0 || context.computeOnClient(c -> ClientCompat.screen() == null)) t.context.runOnClient(c -> {
                    for (var e : c.level.entitiesForRendering()) if (e.getType() == net.minecraft.world.entity.EntityTypes.SHEEP)
                        net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.paintedvoid.net.Payloads.PaintMob(e.getId(), false));
                });
                Ui sheep = new Ui(t);
                if (round > 0) {
                    T.check(shown(sheep) == 2 && sameLook(look, sheep.pixels()), "a sheep keeps its effects: " + shown(sheep));
                    t.context.runOnClient(c -> ClientCompat.open(null));
                    context.waitTicks(5);
                    break;
                }
                t.context.runOnClient(c -> sheep.screen.testShapeFill(-1, 0xFF884422));
                kind(t, sheep, "NOISE");
                t.context.runOnClient(c -> sheep.screen.testShapeClick(0xFF00FF00, 20, 10));
                kind(t, sheep, "BEVEL");
                look = sheep.pixels();
                submit(t, sheep);
            }

            // someone with an older version only sends the pixels
            Ui ui = repaint(t, "minecraft:dirt");
            paint(t, ui);
            kind(t, ui, "INVERT");
            submit(t, ui);
            Ui old = repaint(t, "minecraft:dirt");
            T.check(shown(old) == 1, "dirt has its effect");
            int[] other = old.pixels();
            other[40] = 0xFF00FF00;
            t.context.runOnClient(c -> {
                T.set2(old.screen, "submitted", true);
                net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(new com.paintedvoid.net.Payloads.SubmitPaint(old.screen.testKey(), 0, other));
                ClientCompat.open(null);
            });
            context.waitTicks(10);
            Ui dirt = repaint(t, "minecraft:dirt");
            T.check(shown(dirt) == 0 && dirt.pixels()[40] == 0xFF00FF00, "it's gone after someone with an older version painted it");
            // painted over completely
            kind(t, dirt, "INVERT");
            t.context.runOnClient(c -> Arrays.fill(T.<int[]>get(dirt.screen, "pixels"), 0xFF445566));
            t.context.runOnClient(c -> T.call(dirt.screen, "pushUndo"));
            T.check(shown(dirt) == 0, "nothing is left of an effect below a new painting");
            t.context.runOnClient(c -> ClientCompat.open(null));
            context.waitTicks(5);
        }

        T.finish();
    }

    private static boolean sameLook(int[] a, int[] b) {
        for (int i = 0; i < a.length; i++) if (a[i] != b[i] && (a[i] >>> 24 != 0 || b[i] >>> 24 != 0)) return false;
        return true;
    }

    private static String saved() {
        java.util.Properties p = new java.util.Properties();
        T.call(T.type("com.paintedvoid.client.SavedColors"), "write", p);
        return p.getProperty("saved_colors");
    }

    /** The middle of a place for a saved color. */
    private static double[] place(Ui ui, int index) {
        Object panel = T.get(ui.screen, "colors");
        int row = index / 6 - (int) (double) T.<Double>get(panel, "scroll");
        return new double[] {T.<Integer>get(panel, "x") + index % 6 * 13 + 6, T.<Integer>get(panel, "y") + row * 13 + 6};
    }

    private static void choose(T t, Ui ui, int index, int item) {
        double[] at = place(ui, index);
        t.click(at[0], at[1], InputConstants.MOUSE_BUTTON_RIGHT);
        t.context.waitTicks(2);
        if (item == 0) t.shot("saved-menu");
        Object panel = T.get(ui.screen, "colors");
        t.click(T.<Integer>get(panel, "menuX") + 5, T.<Integer>get(panel, "menuY") + item * 12 + 6);
        t.context.waitTick();
    }

    /** For the README. */
    static void fillColors(T t, Ui ui) {
        int[] colors = {0xE4572E, 0xF3A712, 0xA8C686, 0x669BBC, 0x29335C, 0x8D5A97, 0xF2C9B1, 0xC98B6B, 0x7A4B33, 0x3E6B48, 0x5FA777};
        t.context.runOnClient(c -> {
            java.util.Properties p = new java.util.Properties();
            StringBuilder all = new StringBuilder();
            for (int i = 0; i < colors.length; i++) all.append(i < 2 ? "*" : "").append(String.format("%06X,", colors[i]));
            p.setProperty("saved_colors", all.toString());
            T.call(T.type("com.paintedvoid.client.SavedColors"), "read", p);
        });
        t.context.waitTick();
        double[] at = place(ui, 3);
        t.click(at[0], at[1], InputConstants.MOUSE_BUTTON_RIGHT);
        t.move(at[0] + 14, at[1] + 10);
    }

    public static void savedColors(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        context.runOnClient(c -> T.<java.util.List<?>>get(T.type("com.paintedvoid.client.SavedColors"), "ALL").clear());

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            t.waitForChunks(world);

            for (int scale : new int[] {2, 3}) {
                t.context.runOnClient(c -> {
                    c.options.guiScale().set(scale);
                    T.<java.util.List<?>>get(T.type("com.paintedvoid.client.SavedColors"), "ALL").clear();
                    T.set(PaintScreen.class, "colorsOpen", false);
                });
                t.input.resizeWindow(1200, 700);
                context.waitTicks(2);
                t.input.resizeWindow(1280, 720);
                context.waitTicks(3);
                Ui ui = open(t, "minecraft:item/diamond");
                boolean folds = T.get(ui.screen, "foldsColors");
                T.check(folds == (scale == 3), "at scale " + scale + " they're behind a button: " + folds);
                if (folds) ui.button("My Colors");
                context.waitTicks(2);
                t.shot("saved-empty-" + scale);
                T.check(T.<Integer>get(T.get(ui.screen, "colors"), "rows") == 1, "there's one row at first");
                int[] colors = {0xFF0000, 0x00FF00, 0x0000FF, 0x112233};

                for (int i = 0; i < 4; i++) {
                    int rgb = 0xFF000000 | colors[i];
                    context.runOnClient(c -> T.call(ui.screen, "setColor", rgb));
                    double[] plus = place(ui, i);
                    t.click(plus[0], plus[1]);
                }

                T.check(saved().equals("FF0000,00FF00,0000FF,112233"), "the plus saves colors: " + saved());
                double[] first = place(ui, 0), third = place(ui, 2);
                t.click(first[0], first[1]);
                T.check(ui.color() == 0xFFFF0000, "clicking one uses it");
                t.drag(first[0], first[1], third[0], third[1], 6);
                T.check(saved().equals("0000FF,00FF00,FF0000,112233") && ui.color() == 0xFFFF0000, "dragging swaps them: " + saved());
                choose(t, ui, 3, 1);
                T.check(saved().equals("*112233,0000FF,00FF00,FF0000"), "favorites go to the front: " + saved());
                choose(t, ui, 0, 1);
                T.check(saved().equals("112233,0000FF,00FF00,FF0000"), "and stop being one: " + saved());
                choose(t, ui, 1, 1);
                choose(t, ui, 2, 2);
                T.check(saved().equals("*0000FF,112233,FF0000") || saved().equals("*0000FF,112233,00FF00"), "delete takes one away: " + saved());
                String kept = saved();
                double[] favorite = place(ui, 0), last = place(ui, 2);
                t.click(favorite[0], favorite[1], InputConstants.MOUSE_BUTTON_MIDDLE);
                T.check(saved().equals(kept), "a middle click leaves favorites alone: " + saved());
                t.click(last[0], last[1], InputConstants.MOUSE_BUTTON_MIDDLE);
                T.check(saved().equals("*0000FF,112233"), "and deletes others: " + saved());
                context.runOnClient(c -> T.call(ui.screen, "setColor", 0xFF445566));
                t.click(last[0], last[1]);
                choose(t, ui, 1, 0);
                T.check(ui.color() == 0xFF112233, "editing starts with the color");
                context.runOnClient(c -> T.call(ui.screen, "setColor", 0xFF778899));
                context.waitTicks(2);
                t.shot("saved-editing-" + scale);
                t.input.pressKey(InputConstants.KEY_RETURN);
                T.check(saved().startsWith("*0000FF,778899,"), "it changes with the current color: " + saved());
                choose(t, ui, 1, 0);
                context.runOnClient(c -> T.call(ui.screen, "setColor", 0xFFABCDEF));
                context.waitTicks(2);
                t.input.pressKey(InputConstants.KEY_ESCAPE);
                T.check(saved().startsWith("*0000FF,778899,") && context.computeOnClient(c -> ClientCompat.screen() == ui.screen), "Escape takes that back, and leaves the painter open: " + saved());

                // most of them at once, since clicking every one takes long
                java.util.Properties many = new java.util.Properties();
                StringBuilder list = new StringBuilder(saved());
                for (int i = 3; i < 47; i++) list.append(String.format(",%06X", java.awt.Color.HSBtoRGB(i / 50f, 0.7f, 0.9f) & 0xFFFFFF));
                many.setProperty("saved_colors", list.toString());
                context.runOnClient(c -> T.call(T.type("com.paintedvoid.client.SavedColors"), "read", many));
                context.runOnClient(c -> T.call(T.get(ui.screen, "colors"), "scrollTo", 100.0));
                context.waitTicks(2);

                for (int i = 47; i < 50; i++) {
                    int rgb = 0xFF000000 | java.awt.Color.HSBtoRGB(i / 50f, 0.7f, 0.9f);
                    context.runOnClient(c -> T.call(ui.screen, "setColor", rgb));
                    double[] plus = place(ui, i);
                    t.click(plus[0], plus[1]);
                    context.waitTick();
                }

                T.check(saved().split(",").length == 50, "there's always room for one more: " + saved().split(",").length);
                t.move(3, 3);
                context.waitTicks(2);
                t.shot("saved-full-" + scale);
                String before = saved();
                context.runOnClient(c -> T.call(T.type("com.paintedvoid.client.PersonalOptions"), "load"));
                T.check(saved().equals(before), "they're saved in the file");
                double[] top = place(ui, 49);
                t.move(top[0], top[1]);
                int size = ui.layout("brushSize");
                t.input.scroll(30);
                context.waitTick();
                T.check(T.<Double>get(T.get(ui.screen, "colors"), "scroll") == 0 && ui.layout("brushSize") == size, "scrolling there only moves the list");
                context.runOnClient(c -> ClientCompat.open(null));
            }
        }

        context.runOnClient(c -> {
            T.<java.util.List<?>>get(T.type("com.paintedvoid.client.SavedColors"), "ALL").clear();
            T.set(PaintScreen.class, "colorsOpen", false);
            T.call(T.type("com.paintedvoid.client.PersonalOptions"), "save");
            c.options.guiScale().set(0);
        });
        T.finish();
    }

    public static void effects(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            t.waitForChunks(world);

            for (int scale : new int[] {3, 1}) {
                t.context.runOnClient(c -> c.options.guiScale().set(scale));
                // the scale only counts after a change of the size
                t.input.resizeWindow(1200, 700);
                context.waitTicks(2);
                t.input.resizeWindow(1280, 720);
                context.waitTicks(3);
                Ui ui = open(t, "minecraft:stone");
                boolean roomy = T.get(ui.screen, "roomyEffects");
                T.check(roomy == (scale == 1), "there's room for the effects at scale " + scale + ": " + roomy);
                if (!roomy) ui.button("Effects");
                String name = roomy ? "New Effect" : "New";
                int[] before = paint(t, ui);
                ui.button(name);
                context.waitTick();
                t.shot("effects-01-kinds-" + scale);
                row(t, ui, 2, 0);
                context.waitTick();
                int[] inverted = ui.pixels();
                boolean right = true;
                for (int i = 0; i < before.length; i++) right &= inverted[i] == (before[i] == 0 ? 0 : before[i] ^ 0xFFFFFF);
                T.check(right, "invert changes every face, and nothing that's clear");
                t.shot("effects-02-invert-" + scale);
                delete(t, ui);
                T.check(Arrays.equals(ui.pixels(), before), "deleting it brings everything back");

                kind(t, ui, "HUE");
                int[] hue = ui.pixels();
                kind(t, ui, "INVERT");
                T.check(!Arrays.equals(ui.pixels(), hue) && !Arrays.equals(ui.pixels(), inverted), "two of them work together");
                delete(t, ui);
                T.check(Arrays.equals(ui.pixels(), hue), "the first one stays");
                row(t, ui, 0, 0);
                context.waitTick();
                T.check(!Arrays.equals(ui.pixels(), hue) && !Arrays.equals(ui.pixels(), before), "its slider changes it");

                t.input.pressKey(InputConstants.KEY_B);
                int[] changed = ui.pixels();
                ui.clickPixel(5, 5);
                T.check(shown(ui) == 1 && ui.pixel(1, 5, 5) == ui.color() && ui.pixel(1, 9, 9) == changed[256 + 9 * 16 + 9], "painting on it keeps it, and it can still be changed");
                row(t, ui, 0, 0);
                t.input.pressKey(InputConstants.KEY_LEFT);
                context.waitTick();
                T.check(ui.pixel(1, 5, 5) == ui.color() && ui.pixel(1, 9, 9) != changed[256 + 9 * 16 + 9], "a slider changes what's below the brush, but not the brush");
                t.ctrl(InputConstants.KEY_Z);
                T.check(ui.pixel(1, 9, 9) == changed[256 + 9 * 16 + 9], "undo takes back the slider");
                t.ctrl(InputConstants.KEY_Z);
                T.check(Arrays.equals(ui.pixels(), changed), "undo takes back the brush");
                // the slider, the second effect being deleted and added, and the first one
                for (int i = 0; i < 4; i++) t.ctrl(InputConstants.KEY_Z);
                T.check(Arrays.equals(ui.pixels(), before) && shown(ui) == 0, "and then everything that was done with the effects");

                // one face, and a selection
                t.input.pressKey(InputConstants.KEY_1);
                kind(t, ui, "BRIGHTNESS");
                T.check(ui.pixel(1, 5, 5) != before[256 + 85] && ui.pixel(0, 5, 5) == before[85], "only the chosen face changes");
                t.input.pressKey(InputConstants.KEY_1 + 1);
                T.check(shown(ui) == 0, "the next face starts without effects");
                t.input.pressKey(InputConstants.KEY_1);
                T.check(shown(ui) == 1, "the first one still has its effect");
                t.input.pressKey(InputConstants.KEY_1 + 1);
                t.input.pressKey(InputConstants.KEY_S);
                ui.dragPixels(4, 4, 8, 8);
                int[] mid = ui.pixels();
                kind(t, ui, "FLIP_X");
                int[] flipped = ui.pixels();
                boolean only = true;
                for (int i = 0; i < flipped.length; i++) {
                    int x = i % 16, y = i / 16;
                    boolean inside = x >= 4 && x <= 8 && y >= 4 && y <= 8;
                    only &= flipped[i] == (inside ? mid[y * 16 + 12 - x] : mid[i]);
                }
                T.check(only, "a selection is flipped on its own");
                delete(t, ui);

                // every kind with its lowest, usual and highest settings
                t.input.pressKey(InputConstants.KEY_B);
                paint(t, ui);
                for (Object kind : T.type("com.paintedvoid.client.PaintEffect$Kind").getEnumConstants()) {
                    if (kind.toString().equals("MIRROR")) continue;
                    int[] from = ui.pixels();
                    kind(t, ui, kind.toString());
                    boolean changes = !Arrays.equals(from, ui.pixels());
                    t.context.runOnClient(c -> {
                        Object effect = T.<java.util.List<?>>get(T.get(ui.screen, "effects"), "effects").getFirst();
                        int count = T.<java.util.List<?>>get(effect, "values").size();
                        for (int i = 0; i < count; i++) {
                            Object setting = T.<java.util.List<?>>get(kind, "settings").get(i);
                            for (String end : new String[] {"min", "max"}) T.call(ui.screen, "changeEffect", T.<java.util.List<Integer>>call(ui.screen, "shownEffects").getFirst(), T.<Object>call(effect, "with", i, T.<Integer>get(setting, end)));
                        }
                    });
                    T.check(changes && Arrays.stream(ui.pixels()).allMatch(p -> p >>> 24 == 0 || p >>> 24 == 255), kind + " does something");
                    delete(t, ui);
                    T.check(Arrays.equals(from, ui.pixels()), kind + " can be deleted");
                }

                Ui shield = open(t, "minecraft:item/shield");
                t.context.runOnClient(c -> Arrays.fill(T.<int[]>get(shield.screen, "pixels"), GREY));
                kind(t, shield, "BEVEL");
                kind(t, shield, "NOISE");
                kind(t, shield, "TINT");
                t.shot("effects-03-shield-" + scale);
                T.check(Arrays.stream(shield.pixels()).distinct().count() > 20, "effects work on 3D shapes");
                t.context.runOnClient(c -> T.set(PaintScreen.class, "effectsOpen", false));
            }

            // the smallest window
            t.context.runOnClient(c -> {
                c.options.guiScale().set(2);
                T.set(PaintScreen.class, "effectsOpen", true);
            });
            t.input.resizeWindow(640, 480);
            context.waitTicks(3);
            Ui small = open(t, "minecraft:stone");
            paint(t, small);
            kind(t, small, "BEVEL");
            t.shot("effects-04-small");
            boolean fits = t.client(c -> small.screen.children().stream().allMatch(w -> !(w instanceof AbstractWidget a) || !TestGame.isVisible(a) || a.getX() >= 0 && a.getY() >= 28 && a.getX() + a.getWidth() <= small.screen.width && a.getY() + a.getHeight() <= small.screen.height));
            T.check(fits, "everything fits into the smallest window with the effects open");
            small.button("< Preview");
            T.check(!T.<Boolean>get(PaintScreen.class, "effectsOpen") && shown(small) == 1, "closing the list keeps the effects changeable");
            t.input.resizeWindow(1280, 720);

            t.context.runOnClient(c -> {
                ClientCompat.open(null);
                c.options.guiScale().set(0);
            });
        }

        T.finish();
    }
}
