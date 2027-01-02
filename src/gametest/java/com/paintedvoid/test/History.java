package com.paintedvoid.test;

import com.paintedvoid.client.compat.ClientCompat;
import com.paintedvoid.test.compat.TestCompat;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import com.mojang.blaze3d.platform.InputConstants;
import com.paintedvoid.client.ClientPaints;
import com.paintedvoid.client.PaintScreen;

import com.paintedvoid.test.compat.TestGame;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.resources.Identifier;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;

/** The list of earlier faces on the left of the painter. */
public class History {
    private static final int RED = 0xFFE23B3B;
    private static final int BLUE = 0xFF2F5FD0;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int WATER = 0x803F7FFF;

    private static Identifier id(String path) {
        return Identifier.withDefaultNamespace(path);
    }

    static Object panel(Ui ui) {
        return T.get(ui.screen, "history");
    }

    private static List<?> entries(Ui ui) {
        return T.get(panel(ui), "entries");
    }

    private static String name(Object entry) {
        return T.<net.minecraft.network.chat.Component>get(entry, "name").getString();
    }

    private static List<String> names(Ui ui) {
        return ui.t.client(c -> entries(ui).stream().map(History::name).toList());
    }

    /** Moves the mouse onto an entry, which has to be visible. */
    static double[] entryAt(Ui ui, int index) {
        Object panel = panel(ui);
        double y = T.<Integer>get(panel, "listY") + index * 54 + 27 - T.<Double>get(panel, "scroll");
        return new double[] {T.<Integer>get(panel, "x") + 34, y};
    }

    static void select(Ui ui, String name) {
        int index = names(ui).indexOf(name);

        if (index < 0) {
            throw new AssertionError("No entry " + name + " in " + names(ui));
        }

        double[] at = entryAt(ui, index);
        ui.t.click(at[0], at[1]);
    }

    private static boolean active(Ui ui, String label) {
        return ui.t.client(c -> ui.screen.children().stream().anyMatch(w -> w instanceof Button b && b.getMessage().getString().equals(label) && b.active));
    }

    static void scale(ClientGameTestContext context, int scale, int width, int height) {
        context.getInput().resizeWindow(width, height);
        context.waitTicks(2);
        // Only now, because the largest scale depends on the size of the window.
        context.runOnClient(client -> {
            client.options.guiScale().set(scale);
            TestCompat.resize(client);
            client.options.save(); // or the next run starts with the scale of some earlier save
        });
        context.waitTicks(3);
    }

    /** Breaks a block, which opens its painter. */
    static Ui open(T t, TestSingleplayerContext world, String block) {
        world.getServer().runCommand(TestCompat.command("setblock 0 -60 3 " + block));
        t.context.waitTicks(2);
        Mobs.breakBlock(world, 0, -60, 3);
        return new Ui(t);
    }

    private static void done(T t, Ui ui) {
        ui.finish();
        t.context.waitForScreen(null);
        t.context.waitTicks(5);
    }

    private static Ui show(T t, String key) {
        t.context.runOnClient(client -> ClientCompat.open(new PaintScreen(id(key), null)));
        return new Ui(t);
    }

    /** Everything of the painter that is left of the panel's edge, apart from the panel itself. */
    private static String overlaps(Ui ui) {
        return ui.t.client(c -> {
            Object panel = panel(ui);
            int right = T.<Integer>get(panel, "x") + 74;
            String buttons = ui.screen.children().stream().filter(w -> w instanceof AbstractWidget).map(w -> (AbstractWidget) w)
                    .filter(ClientCompat::isVisible)
                    .filter(w -> w != T.get(panel, "copyBtn") && w != T.get(panel, "deleteBtn") && w != T.get(panel, "searchBox"))
                    .filter(w -> w.getX() < right && w.getY() + w.getHeight() > T.<Integer>get(panel, "y"))
                    .map(w -> w.getMessage().getString()).collect(Collectors.joining(", "));
            return buttons + (ui.layout("canvasX") - 2 < right ? " canvas" : "");
        });
    }

    public static void history(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        scale(context, 2, 1920, 1080);
        TestWorldSave save;

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            save = world.getWorldSave();
            world.getServer().runCommand(TestCompat.command("gamerule block_drops false"));
            Ui stone = open(t, world, "stone");
            T.check(names(stone).isEmpty(), "a new world has no history: " + names(stone));
            t.shot("history-01-empty");
            ui(stone, RED, "Fill all");
            t.input.pressKey(InputConstants.KEY_1);
            ui(stone, BLUE, "Fill face");
            stone.swatch(0, false);
            stone.clickPixel(3, 4);
            t.input.pressKey(InputConstants.KEY_1 + 1);
            stone.button("Undo [^Z]");
            done(t, stone);

            Ui dirt = open(t, world, "dirt");
            T.check(names(dirt).equals(List.of("Stone, Top", "Stone, Bottom + North + South + West + East")) || names(dirt).equals(List.of("Stone, All faces")), "Done adds the different faces: " + names(dirt));
            dirt.button("Later");
            context.waitForScreen(null);

            // The same again with known pixels.
            int[] bricks = Paint.pattern("minecraft:bricks", (face, x, y) -> face == 1 ? x == 3 && y == 4 ? WHITE : BLUE : face == 0 ? 0 : RED);
            Ui ui = open(t, world, "bricks");
            context.runOnClient(c -> System.arraycopy(bricks, 0, T.<int[]>get(ui.screen, "pixels"), 0, bricks.length));
            done(t, ui);
            Ui gold = open(t, world, "gold_block");
            T.check(names(gold).subList(0, 2).equals(List.of("Bricks, Top", "Bricks, North + South + West + East")), "newest first, without the empty face: " + names(gold));
            T.check(!active(gold, "Copy") && !active(gold, "Delete"), "the buttons are off while nothing is selected");
            double[] at = entryAt(gold, 0);
            t.move(at[0], at[1]);
            context.waitTick();
            t.shot("history-02-tooltip");
            select(gold, "Bricks, Top");
            T.check(active(gold, "Copy") && active(gold, "Delete"), "and on after clicking a face");
            T.check(Arrays.stream(gold.pixels()).allMatch(p -> p == 0), "that does not paint");
            gold.button("Copy");
            t.ctrl(InputConstants.KEY_V);
            t.shot("history-03-selected");
            gold.clickPixel(8, 8);
            T.check(gold.pixel(1, 3, 4) == WHITE && gold.pixel(1, 0, 0) == BLUE && gold.pixel(5, 15, 15) == BLUE, "Copy and Ctrl+V put it on the canvas");
            t.shot("history-04-pasted");
            t.input.pressKey(InputConstants.KEY_E);
            T.check(gold.tool().equals("ERASER"), "shortcuts work after using the panel: " + gold.tool());
            t.ctrl(InputConstants.KEY_Z);
            T.check(gold.pixel(1, 3, 4) == 0, "and so does undo");

            select(gold, "Bricks, Top");
            var all = names(gold);
            int bx = T.<Integer>get(panel(gold), "x") + 30, boxY = T.<Integer>get(panel(gold), "y") + 8;
            t.click(bx, boxY);
            t.input.typeChars("TOP bri");
            context.waitTicks(2);
            t.shot("history-03-search");
            T.check(names(gold).equals(List.of("Bricks, Top")), "search finds words in any order: " + names(gold));
            T.check(active(gold, "Copy"), "what was selected and still shows stays selected");
            t.input.typeChars("zzz");
            context.waitTicks(2);
            T.check(names(gold).isEmpty() && !active(gold, "Delete"), "nothing found, nothing selected");
            t.shot("history-03-search-nothing");
            t.input.pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
            context.waitTicks(2);
            T.check(t.client(c -> ClientCompat.screen()) == gold.screen && names(gold).equals(all), "Escape only empties the search");
            select(gold, "Bricks, Top");
            gold.button("Delete");
            T.check(!names(gold).contains("Bricks, Top") && names(gold).contains("Bricks, North + South + West + East"), "Delete removes one entry: " + names(gold));
            T.check(!active(gold, "Copy") && !active(gold, "Delete"), "nothing is selected after that");
            T.check(t.client(c -> Arrays.equals(ClientPaints.get(id("bricks")), bricks)), "the painting is still in the world");
            gold.button("Later");
            context.waitForScreen(null);
            context.waitTicks(5);
            Ui again = open(t, world, "iron_block");
            T.check(!names(again).contains("Bricks, Top"), "it stays gone when the painter opens again: " + names(again));
            again.button("Later");
            context.waitForScreen(null);

            // Liquids and things with a 3D shape.
            Paint.send(world.getServer(), "minecraft:water", Paint.pattern("minecraft:water", (face, x, y) -> x == y ? BLUE : WATER));
            Paint.send(world.getServer(), "minecraft:lantern", Paint.pattern("minecraft:lantern", (face, x, y) -> 0xFF000000 | face * 40 << 16 | x * 15 << 8 | y * 15));
            Paint.send(world.getServer(), "minecraft:poppy", Paint.pattern("minecraft:poppy", (face, x, y) -> x == 7 ? 0xFF2E8B3A : 0));
            Paint.send(world.getServer(), "minecraft:armor/iron", Paint.shape((x, y) -> 0xFF000000 | x * 4 << 16 | y * 4 << 8));
            Paint.send(world.getServer(), "minecraft:item/stick", Paint.pattern("minecraft:item/stick", (face, x, y) -> x == 15 - y ? 0xFF9C6A3C : 0));
            int[] cow = context.computeOnClient(c -> T.<int[]>get(T.call(T.type("com.paintedvoid.client.MobShape"), "of", id("mob/cow"), -1), "reference"));
            context.runOnClient(c -> ClientPaints.accept(id("mob/cow"), 64, cow, "test"));
            TestCompat.waitForPackets(context, world);
            context.waitTicks(3);
            Ui glass = open(t, world, "glass");
            T.log("entries: " + names(glass));
            T.check(count(glass, "Lantern") > 1 && count(glass, "Lantern") <= 12 && count(glass, "Iron Armour") == 12 && count(glass, "Cow") > 4 && count(glass, "Cow") <= 12, "3D shapes have an entry for each of their largest sides: "
                    + count(glass, "Lantern") + ", " + count(glass, "Iron Armour") + ", " + count(glass, "Cow"));
            T.check(names(glass).contains("Poppy") && names(glass).contains("Stick") && names(glass).contains("Water"), "things with a single canvas have one entry");
            t.shot("history-05-shapes");
            int size = glass.layout("brushSize");
            t.move(at[0], at[1]);
            t.input.scroll(-3);
            context.waitTick();
            double scroll = T.<Double>get(panel(glass), "scroll");
            T.check(scroll == 81 && glass.layout("brushSize") == size, "scrolling over the panel moves the list by " + scroll + " and leaves the brush alone");
            t.move(glass.px(5), glass.py(5));
            t.input.scroll(1);
            context.waitTick();
            T.check(glass.layout("brushSize") == size + 1 && T.<Double>get(panel(glass), "scroll") == scroll, "scrolling anywhere else changes the brush");
            t.move(at[0], at[1]);
            t.input.scroll(-100);
            context.waitTick();
            t.shot("history-06-end");
            Object panel = panel(glass);
            int bar = T.<Integer>get(panel, "x") + 72;
            t.drag(bar, T.<Integer>get(panel, "bottom") - 5, bar, T.<Integer>get(panel, "listY") + 2, 5);
            T.check(T.<Double>get(panel, "scroll") == 0, "the scrollbar can be dragged to the top: " + T.get(panel, "scroll"));

            while (names(glass).indexOf("Water") * 54 - T.<Double>get(panel, "scroll") > 300) {
                t.move(at[0], at[1]);
                t.input.scroll(-2);
                context.waitTick();
            }

            select(glass, "Water");
            glass.button("Copy");
            t.ctrl(InputConstants.KEY_V);
            glass.clickPixel(8, 8);
            T.check(glass.pixel(1, 5, 0) == (WATER | 0xFF000000) && glass.pixel(1, 5, 5) == BLUE, "water becomes solid on a block: " + Integer.toHexString(glass.pixel(1, 5, 0)));
            glass.button("Later");
            context.waitForScreen(null);
            Ui lava = show(t, "lava");
            t.ctrl(InputConstants.KEY_V);
            lava.clickPixel(8, 8);
            T.check(lava.pixel(0, 5, 0) == WATER && lava.pixel(0, 5, 5) == BLUE, "and stays see-through on a liquid: " + Integer.toHexString(lava.pixel(0, 5, 0)));
            t.shot("history-07-liquid");
            Ui shield = show(t, "item/shield");
            t.ctrl(InputConstants.KEY_V);
            t.click(shield.layout("viewX") + shield.layout("viewSize") / 2.0, shield.layout("viewY") + shield.layout("viewSize") / 2.0);
            T.check(Arrays.stream(shield.pixels()).anyMatch(p -> p == BLUE) && Arrays.stream(shield.pixels()).allMatch(p -> p == 0 || p >>> 24 == 255), "and it goes on a 3D shape");
            t.shot("history-08-shield");

            layouts(t, context);
            context.runOnClient(client -> ClientCompat.open(null));
            scale(context, 2, 1920, 1080);
        }

        try (TestSingleplayerContext world = save.open()) {
            t.waitForChunks(world);
            Ui ui = show(t, "dirt");
            T.check(names(ui).contains("Bricks, North + South + West + East") && names(ui).getLast().startsWith("Stone"), "after joining again, the paintings of the world fill it in the same order: " + names(ui));
            T.check(!names(ui).contains("Bricks, Top"), "and the deleted entry is still gone");
            context.runOnClient(client -> ClientCompat.open(null));
        }

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            Ui empty = show(t, "dirt");
            T.check(names(empty).isEmpty(), "another world has its own history: " + names(empty));
            context.runOnClient(client -> ClientCompat.open(null));
            many(t, context);
        }

        server(t, context);
        scale(context, 0, 1280, 720);
        T.finish();
    }

    private static long count(Ui ui, String start) {
        return names(ui).stream().filter(n -> n.startsWith(start)).count();
    }

    private static void ui(Ui ui, int color, String button) {
        ui.swatch(color == RED ? 8 : 14, false);
        ui.button(button);
    }

    /** Nothing may be below the panel, whatever the size of the window. */
    private static void layouts(T t, ClientGameTestContext context) {
        int[][] windows = {{1920, 1080, 2}, {1280, 720, 2}, {1920, 1080, 3}, {1280, 720, 1}, {854, 480, 2}, {1920, 1080, 4}, {640, 480, 2}};
        boolean[] wide = {true, true, true, true, false, false, false};

        for (int i = 0; i < windows.length; i++) {
            scale(context, windows[i][2], windows[i][0], windows[i][1]);

            for (String key : new String[] {"dirt", "water", "armor/iron"}) {
                Ui ui = show(t, key);
                String size = t.client(c -> ui.screen.width + "x" + ui.screen.height) + ", " + key;
                boolean shown = T.<Boolean>get(panel(ui), "shown");
                T.check(shown == wide[i], "the panel is " + (shown ? "open" : "a button") + " in " + size + ", cell " + ui.layout("cell"));

                if (!shown) {
                    int cell = ui.layout("cell");

                    if (key.equals("dirt")) {
                        t.shot("history-narrow-" + windows[i][0] + "-closed");
                    }

                    ui.button("History");
                    T.check(T.<Boolean>get(panel(ui), "shown") && ui.layout("cell") == cell, "its button opens it, and the canvas stays as large");
                }

                T.check(overlaps(ui).isEmpty(), "nothing overlaps it in " + size + ": " + overlaps(ui));
                double[] at = entryAt(ui, 0);
                t.click(at[0], at[1]);
                t.move(at[0], at[1] + 54);

                if (key.equals("dirt")) {
                    t.shot("history-" + (shown ? "wide-" : "narrow-") + windows[i][0] + "-" + windows[i][2]);
                }

                T.check(active(ui, "Copy") && Arrays.stream(ui.pixels()).allMatch(p -> p == 0 || !key.equals("dirt")), "a face can be selected there");

                if (!shown) {
                    ui.button("Copy");
                    t.ctrl(InputConstants.KEY_V);
                    ui.button("< Tools");
                    T.check(!T.<Boolean>get(panel(ui), "shown") && T.get(ui.screen, "floating") != null, "the button closes it again, and pasting goes on");
                    ui.button(T.<Boolean>get(ui.screen, "compact") ? "Brush" : "> Brush [B]");
                }
            }
        }
    }

    /** A world in which everything is painted. */
    private static void many(T t, ClientGameTestContext context) {
        var paintings = Paint.originals(context);
        context.runOnClient(client -> {
            paintings.forEach((key, pixels) -> ClientPaints.accept(key, 0, pixels, "test"));

            for (var type : net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE) {
                if (TestGame.create(type, client.level) instanceof net.minecraft.world.entity.Mob mob && com.paintedvoid.PaintKeys.of(mob) != null) {
                    Identifier key = com.paintedvoid.PaintKeys.of(mob);
                    Object shape = T.call(T.type("com.paintedvoid.client.MobShape"), "of", key, -1);
                    int[] reference = shape == null ? null : T.get(shape, "reference");

                    if (reference != null) {
                        ClientPaints.accept(key, T.<Integer>get(T.get(shape, "model"), "texW"), reference, "test");
                    }
                }
            }

            long start = System.nanoTime();
            PaintScreen first = new PaintScreen(id("dirt"), null);
            long middle = System.nanoTime();
            new PaintScreen(id("dirt"), null);
            T.log("first painter with " + ClientPaints.count() + " paintings: " + (middle - start) / 1000000 + " ms, second: " + (System.nanoTime() - middle) / 1000 + " us");
            ClientCompat.open(first);
        });
        Ui ui = new Ui(t);
        T.log("entries for everything: " + entries(ui).size());
        double[] at = entryAt(ui, 2);
        t.move(at[0], at[1]);
        t.input.scroll(-9000);
        context.waitTicks(20);
        t.shot("history-09-everything");
        String times = context.computeOnClient(client -> {
            Object panel = panel(ui);
            StringBuilder all = new StringBuilder();

            for (double scroll : new double[] {0, 20000, 100000}) {
                T.set2(panel, "scroll", scroll);
                var ctx = TestCompat.graphics(client);
                long start = System.nanoTime();

                for (int i = 0; i < 200; i++) {
                    T.call(panel, "draw", ctx, client.font, 0, 0);
                }

                all.append((System.nanoTime() - start) / 200000).append(" us, ");
            }

            return all.toString();
        });
        T.log("drawing the panel at the start, in the middle and further down: " + times);
        context.runOnClient(client -> ClientCompat.open(null));
    }

    /** Deleted entries are remembered for each server. */
    private static void server(T t, ClientGameTestContext context) {

        // Another test can be using the usual ports at the same time.
        int port;
        try (java.net.ServerSocket free = new java.net.ServerSocket(0)) {
            port = free.getLocalPort();
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }

        // The server has the same address in every run.
        try {
            org.apache.commons.io.FileUtils.deleteDirectory(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("paintedvoid/history_deleted").toFile());
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }

        try (TestDedicatedServerContext server = TestCompat.server(context, "gamemode=creative", "server-port=" + port)) {
            for (int visit = 0; visit < 2; visit++) {
                TestCompat.waitUntilEmpty(context, server);
                try (var connection = server.connect()) {
                    if (visit == 0) {
                        Paint.send(server, "minecraft:stone", Paint.pattern("minecraft:stone", (face, x, y) -> face == 1 ? RED : BLUE));
                    }

                    TestCompat.waitForPackets(context, connection);
                    context.waitTicks(5);
                    Ui ui = show(t, "dirt");

                    if (visit == 0) {
                        select(ui, "Stone, Top");
                        ui.button("Delete");
                    }

                    T.check(names(ui).equals(List.of("Stone, Bottom + North + South + West + East")), "server, visit " + (visit + 1) + ": " + names(ui));
                    context.runOnClient(client -> ClientCompat.open(null));
                }
            }

            TestCompat.waitForChunksOfServer(context);
        }
    }
}
