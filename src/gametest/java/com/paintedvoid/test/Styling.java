package com.paintedvoid.test;

import com.paintedvoid.client.ClientPaints;
import com.paintedvoid.client.compat.ClientCompat;
import com.paintedvoid.test.compat.TestCompat;
import com.mojang.blaze3d.platform.InputConstants;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.client.OptionsScreen;
import com.paintedvoid.client.PaintScreen;

import net.minecraft.resources.Identifier;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import javax.imageio.ImageIO;

/** The styles of the screens, and enlarging the views of the painter. */
public final class Styling {
    private Styling() {
    }

    static final String[] STYLES = {"MINECRAFT", "MODERN", "SLEEK", "GLASS", "RETRO", "NEON", "CONTRAST"};

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void style(T t, String name, boolean dark) {
        t.context.runOnClient(c -> T.call(T.type("com.paintedvoid.client.style.Styles"), "set", Enum.valueOf((Class) T.type("com.paintedvoid.client.style.Style"), name), dark));
        t.context.waitTick();
    }

    private static Ui open(T t, String key) {
        Identifier id = Identifier.parse(key);
        t.context.runOnClient(c -> {
            Object mob = PaintKeys.isMobKey(id) ? T.call(T.type("com.paintedvoid.client.MobShape"), "of", id, -1) : null;
            PaintScreen screen = new PaintScreen(id, (com.paintedvoid.client.MobShape.Result) mob);
            int[] pixels = T.get(screen, "pixels"), reference = T.get(screen, "reference");

            for (int i = 0; i < pixels.length; i++) {
                if (i / 5 % 7 != 0) pixels[i] = reference[i];
            }

            ClientCompat.open(screen);
        });
        return new Ui(t);
    }

    /** Pictures of the most important screens in all of them. */
    public static void styles(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            world.getServer().runCommand(TestCompat.command("time set noon"));
            t.waitForChunks(world);

            for (String style : STYLES) {
                for (boolean dark : new boolean[] {true, false}) {
                    if (style.equals("MINECRAFT") && !dark) continue;
                    style(t, style, dark);
                    String name = style.toLowerCase() + (dark ? "-dark-" : "-light-");
                    Ui ui = open(t, "minecraft:oak_log");
                    t.move(ui.px(5), ui.py(5));
                    context.waitTicks(2);
                    t.shot(name + "paint");
                    context.runOnClient(c -> ClientCompat.open(null));
                    context.setScreen(() -> new OptionsScreen(null));
                    double[] at = Looks.find(t, "Run Setup Again");
                    t.move(at[0], at[1]);
                    context.waitTicks(12);
                    t.shot(name + "options");
                    context.runOnClient(c -> ClientCompat.open(null));
                }
            }

            style(t, "MODERN", false);

            for (int[] size : new int[][] {{640, 480}, {854, 480}, {1920, 1080}}) {
                t.input.resizeWindow(size[0], size[1]);
                Ui ui = open(t, "minecraft:mob/cow");
                t.move(3, 3);
                context.waitTicks(3);
                t.shot("size-" + size[0]);
                context.runOnClient(c -> ClientCompat.open(null));
            }

            // the rest of the game stays as it is
            context.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(true));
            context.waitTicks(3);
            t.shot("pause");
            context.runOnClient(c -> ClientCompat.open(null));
            t.input.resizeWindow(1280, 720);
        }

        style(t, "MINECRAFT", true);
        T.finish();
    }

    /** The style of the game with every pack in build/run/clientGameTest/resourcepacks. */
    public static void resourcePacks(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            t.waitForChunks(world);
            style(t, "MINECRAFT", true);
            java.util.List<String> packs = t.client(c -> {
                c.getResourcePackRepository().reload();
                return c.getResourcePackRepository().getAvailableIds().stream().filter(id -> id.startsWith("file/")).sorted().toList();
            });
            java.util.Collection<String> normal = t.client(c -> java.util.List.copyOf(c.getResourcePackRepository().getSelectedIds()));

            for (String pack : packs) {
                java.util.concurrent.CompletableFuture<Void> loaded = t.client(c -> {
                    java.util.List<String> all = new java.util.ArrayList<>(normal);
                    all.add(pack);
                    c.getResourcePackRepository().setSelected(all);
                    return c.reloadResourcePacks();
                });
                context.waitFor(c -> loaded.isDone() && TestCompat.noOverlay(c), 1200);
                String name = pack.substring(5).replaceAll("[^A-Za-z0-9]+", "-");
                System.out.println("[paintedvoid-test] pack " + name + " " + t.client(c -> c.getResourcePackRepository().getSelectedIds()));
                Ui ui = open(t, "minecraft:oak_log");
                t.move(ui.px(5), ui.py(5));
                context.waitTicks(2);
                t.shot(name + "-paint");
                context.runOnClient(c -> ClientCompat.open(new OptionsScreen(null)));
                context.waitTicks(3);
                t.shot(name + "-options");
                context.runOnClient(c -> ClientCompat.open(null));
            }
        }

        T.finish();
    }

    /** Resource packs can have textures of any size, and with small ones or a lower setting, the game has fewer mipmaps. */
    public static void smallTextures(ClientGameTestContext context) throws IOException {
        T t = new T(context);
        t.input.resizeWindow(1280, 720);
        // smaller than in the game, bigger with another shape, and a square
        Map<String, int[]> sizes = Map.of("block/stone", new int[] {8, 8}, "entity/signs/oak", new int[] {32, 16}, "entity/signs/hanging/oak", new int[] {32, 16},
                "entity/signs/birch", new int[] {128, 32}, "entity/signs/hanging/birch", new int[] {128, 32}, "entity/signs/spruce", new int[] {16, 16}, "entity/signs/hanging/spruce", new int[] {16, 16});
        Path pack = Path.of("resourcepacks/small").toAbsolutePath();
        Files.createDirectories(pack);
        Files.writeString(pack.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"small\",\"pack_format\":15,\"supported_formats\":[15,999],\"min_format\":15,\"max_format\":999}}");

        for (var size : sizes.entrySet()) {
            String file = "textures/" + size.getKey() + ".png";
            byte[] normal = t.client(c -> c.getResourceManager().getResource(Identifier.withDefaultNamespace(file)).map(found -> {
                try (var in = found.open()) {
                    return in.readAllBytes();
                } catch (IOException e) {
                    throw new AssertionError(e);
                }
            }).orElse(null));
            if (normal == null) continue;
            BufferedImage from = ImageIO.read(new ByteArrayInputStream(normal)), to = new BufferedImage(size.getValue()[0], size.getValue()[1], BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < to.getHeight(); y++) for (int x = 0; x < to.getWidth(); x++) to.setRGB(x, y, from.getRGB(x * from.getWidth() / to.getWidth(), y * from.getHeight() / to.getHeight()));
            Path out = pack.resolve("assets/minecraft").resolve(file);
            Files.createDirectories(out.getParent());
            ImageIO.write(to, "png", out.toFile());
        }

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            String[] woods = {"oak", "birch", "spruce"};
            world.getServer().runCommand("paintedvoid option hide_unpainted_blocks false");
            world.getServer().runCommand("fill -6 -60 6 6 -56 6 stone");

            for (int i = 0; i < woods.length; i++) {
                world.getServer().runCommand("setblock " + (3 - i * 3) + " -60 3 " + woods[i] + "_sign[rotation=8]");
                world.getServer().runCommand("setblock " + (3 - i * 3) + " -58 4 smooth_stone");
                world.getServer().runCommand("setblock " + (3 - i * 3) + " -59 4 " + woods[i] + "_hanging_sign[rotation=8]");
                world.getServer().runCommand("setblock " + (4 - i * 3) + " -60 4 oak_planks");
            }

            Paint.send(world.getServer(), "minecraft:oak_planks", Paint.pattern("minecraft:oak_planks", (face, x, y) -> (x / 2 + y / 2) % 2 == 0 ? 0xFFE23B3B : 0xFFF5D33A));
            world.getServer().runCommand("tp @a 0.5 -60 -1.5 0 0");
            t.waitForChunks(world);
            t.hud(false);
            context.waitTicks(40);
            t.shot("small-before");
            Collection<String> normal = t.client(c -> {
                c.getResourcePackRepository().reload();
                return List.copyOf(c.getResourcePackRepository().getSelectedIds());
            });

            for (int mipmaps : new int[] {4, 2, 0}) for (boolean small : new boolean[] {true, false}) {
                CompletableFuture<Void> loaded = t.client(c -> {
                    List<String> all = new ArrayList<>(normal);
                    if (small) all.add("file/small");
                    c.getResourcePackRepository().setSelected(all);
                    c.options.mipmapLevels().set(mipmaps);
                    c.updateMaxMipLevel(mipmaps);
                    return c.reloadResourcePacks();
                });
                context.waitFor(c -> loaded.isDone() && TestCompat.noOverlay(c), 1200);
                // the game goes on without any packs if something fails
                boolean kept = t.client(c -> c.getResourcePackRepository().getSelectedIds().contains("file/small"));
                T.check(!loaded.isCompletedExceptionally() && kept == small && !t.client(c -> ClientPaints.get(Identifier.withDefaultNamespace("oak_planks")) == null), "loads with mipmap levels " + mipmaps + (small ? " and a pack with small textures" : ""));
                context.waitTicks(40);
                t.shot("small-" + mipmaps + (small ? "-pack" : ""));
            }

            context.runOnClient(c -> {
                c.options.mipmapLevels().set(4);
                c.updateMaxMipLevel(4);
                c.reloadResourcePacks();
            });
            context.waitTicks(100);
        }

        T.finish();
    }

    private static double zoom(Ui ui, String view) {
        return T.<Double>call(T.get(ui.screen, view), "scale");
    }

    private static void ctrlScroll(T t, double amount) {
        t.input.holdKey(InputConstants.KEY_LCONTROL);
        t.context.waitTick();
        t.input.scroll(amount);
        t.context.waitTick();
        t.input.releaseKey(InputConstants.KEY_LCONTROL);
        t.context.waitTick();
    }

    private static void pan(T t, double x, double y, double toX, double toY) {
        t.move(x, y);
        t.input.holdMouse(InputConstants.MOUSE_BUTTON_MIDDLE);
        t.context.waitTick();
        t.move((x + toX) / 2, (y + toY) / 2);
        t.move(toX, toY);
        t.input.releaseMouse(InputConstants.MOUSE_BUTTON_MIDDLE);
        t.context.waitTick();
    }

    /** {pixel, x, y} under the mouse on the flat canvas. */
    private static int[] under(Ui ui, double x, double y) {
        return ui.t.client(c -> T.<int[]>call(ui.screen, "pixelAt", x, y));
    }

    private static int changed(int[] before, int[] after) {
        int n = 0;

        for (int i = 0; i < before.length; i++) {
            if (before[i] != after[i]) n++;
        }

        return n;
    }

    private static void second(T t, boolean on) {
        t.context.runOnClient(c -> T.call(T.type("com.paintedvoid.client.PersonalOptions"), "setShowSecondView", on));
    }

    private static double half(Ui ui) {
        return ui.layout("viewSize") * 0.5;
    }

    /** The second view of 3D shapes. */
    public static void secondView(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1920, 1080);
        int scale = t.client(c -> c.options.guiScale().get());
        context.runOnClient(c -> c.options.guiScale().set(2));
        second(t, false);

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            t.waitForChunks(world);
            Ui ui = open(t, "minecraft:mob/sheep");
            t.shot("second-off");
            ui.button("2nd view: off");
            context.waitTicks(2);
            T.check(t.client(c -> T.<Boolean>call(T.type("com.paintedvoid.client.PersonalOptions"), "showSecondView")), "the button is remembered");
            boolean[] first = T.<boolean[]>get(ui.screen, "hidden"), other = T.<boolean[]>get(ui.screen, "hidden2");
            java.util.List<net.minecraft.client.gui.components.Button> buttons = T.get(ui.screen, "wornButtons2");
            T.check(!buttons.isEmpty(), "it has buttons for the layers");

            if (!buttons.isEmpty()) {
                boolean[] before = first.clone(), otherBefore = other.clone();
                var button = buttons.getFirst();
                t.click(button.getX() + 5, button.getY() + 5);
                t.shot("second-layers");
                T.check(java.util.Arrays.equals(first, before) && !java.util.Arrays.equals(other, otherBefore), "its layers are its own");
            }

            double x = ui.layout("viewX") + half(ui), y = ui.layout("secondY") + half(ui), mainY = ui.layout("viewY") + half(ui);
            float yaw = ui.number("sYaw"), yaw2 = ui.number("sYaw2");
            t.move(x, y);
            context.runOnClient(c -> T.call(ui.screen, "setColor", 0xFF12FF34));
            int[] before = ui.pixels();
            t.click(x, y);
            T.check(changed(before, ui.pixels()) > 0, "it can be painted on");
            t.input.pressKey(InputConstants.KEY_LEFT);
            context.waitTick();
            T.check(ui.number("sYaw") == yaw && ui.number("sYaw2") == yaw2 - 15, "the arrow keys turn the one under the mouse");
            ctrlScroll(t, 3);
            T.check(zoom(ui, "zoom") == 1 && zoom(ui, "zoom2") > 1.5, "it zooms on its own");
            t.move(x, mainY);
            t.input.pressKey(InputConstants.KEY_LEFT);
            context.waitTick();
            T.check(ui.number("sYaw") == yaw - 15 && ui.number("sYaw2") == yaw2 - 15, "and the first one too");
            before = ui.pixels();
            t.click(x, mainY);
            T.check(changed(before, ui.pixels()) > 0, "the first one can still be painted on");
            t.move(ui.layout("viewX") + 4, ui.layout("secondY") + ui.layout("viewSize") - 25);
            t.ctrl(InputConstants.KEY_0);
            T.check(zoom(ui, "zoom2") == 1, "Ctrl+0 resets it");
            t.drag(ui.layout("viewX") + 4, ui.layout("secondY") + ui.layout("viewSize") - 25, ui.layout("viewX") + 44, ui.layout("secondY") + ui.layout("viewSize") - 25, 5, InputConstants.MOUSE_BUTTON_RIGHT);
            T.check(ui.number("sYaw") == yaw - 15 && ui.number("sYaw2") > yaw2, "dragging with the right button turns it");
            t.shot("second-on");

            // select in one, paste in the other
            t.input.pressKey(InputConstants.KEY_S);
            t.drag(x - 12, y, x + 12, y + 15, 5);
            t.ctrl(InputConstants.KEY_C);
            t.move(x, y);
            t.ctrl(InputConstants.KEY_V);
            context.waitTick();
            T.check(T.get(ui.screen, "floating") != null, "copy and paste");
            t.shot("second-paste");
            t.input.pressKey(InputConstants.KEY_RETURN);
            context.waitTick();
            context.runOnClient(c -> ClientCompat.open(null));

            for (int[] size : new int[][] {{1920, 1080, 2}, {1280, 720, 2}, {854, 480, 2}, {640, 480, 2}, {1920, 1080, 4}}) {
                t.input.resizeWindow(size[0], size[1]);
                context.runOnClient(c -> c.options.guiScale().set(size[2]));
                context.waitTicks(3);

                for (String key : new String[] {"minecraft:mob/sheep", "minecraft:oak_stairs"}) {
                    if (key.endsWith("stairs")) context.runOnClient(c -> T.call(T.type("com.paintedvoid.client.PersonalOptions"), "setView3d", true));
                    open(t, key);
                    t.move(3, 3);
                    context.waitTicks(2);
                    t.shot("second-" + size[0] + "x" + size[2] + "-" + key.replaceAll(".*[:/]", ""));
                    context.runOnClient(c -> ClientCompat.open(null));
                }
            }
        }

        second(t, false);
        context.runOnClient(c -> c.options.guiScale().set(scale));
        t.input.resizeWindow(1280, 720);
        T.finish();
    }

    private static void middle(T t, double x, double y) {
        t.click(x, y, InputConstants.MOUSE_BUTTON_MIDDLE);
    }

    /** Middle clicks, and the option for scrolling. */
    public static void clicking(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            t.waitForChunks(world);

            for (String key : new String[] {"minecraft:item/diamond", "minecraft:mob/cow"}) {
                Ui ui = open(t, key);
                boolean flat = key.endsWith("diamond");
                double x = flat ? ui.px(7) : ui.layout("viewX") + half(ui), y = flat ? ui.py(8) : ui.layout("viewY") + half(ui);

                for (int zoomed = 0; zoomed < 2; zoomed++) {
                    int[] before = ui.pixels();
                    int expected = before[t.client(c -> {
                        int[] at = T.call(ui.screen, "pixelAt", x, y);
                        return at[1] * T.<Integer>call(ui.screen, "imageWidth") + at[0];
                    })] | 0xFF000000;
                    context.runOnClient(c -> T.call(ui.screen, "setColor", 0xFF010203));
                    middle(t, x, y);
                    T.check(ui.color() == expected, key + ": the middle button picks, zoomed " + zoomed + ": " + Integer.toHexString(ui.color()) + " " + Integer.toHexString(expected));
                    T.check(changed(before, ui.pixels()) == 0, key + ": and doesn't paint");
                    t.move(x, y);
                    ctrlScroll(t, 3);
                }

                context.runOnClient(c -> T.call(ui.screen, "setColor", 0xFF010203));
                pan(t, x, y, x - 15, y - 15);
                T.check(ui.color() == 0xFF010203, key + ": dragging with it doesn't pick");
                double ox = ui.layout("prevX") + ui.layout("prevSize") * 0.5, oy = ui.layout("originalY") + ui.layout("prevSize") * 0.5;
                middle(t, ox, oy);
                T.check(ui.color() != 0xFF010203, key + ": it picks from the original too");
                t.ctrl(InputConstants.KEY_0);
                context.runOnClient(c -> T.call(T.type("com.paintedvoid.client.PersonalOptions"), "setScrollZooms", true));
                t.move(x, y);
                t.ctrl(InputConstants.KEY_0);
                int size = ui.layout("brushSize");
                t.input.scroll(2);
                context.waitTick();
                T.check(zoom(ui, "zoom") > 1.4 && ui.layout("brushSize") == size, key + ": swapped, scrolling zooms");
                ctrlScroll(t, 1);
                T.check(ui.layout("brushSize") == size + 1, key + ": and Ctrl changes the size");
                t.shot("scroll-swapped");
                context.runOnClient(c -> T.call(T.type("com.paintedvoid.client.PersonalOptions"), "setScrollZooms", false));
                ctrlScroll(t, -30);
                t.input.scroll(-1);
                context.waitTick();
                context.runOnClient(c -> ClientCompat.open(null));
            }
        }

        T.finish();
    }

    /** Needs -Ponboarding. */
    public static void tutorial(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);
        Class<?> options = T.type("com.paintedvoid.client.PersonalOptions");
        context.runOnClient(c -> {
            T.call(options, "finishSetup");
            ClientCompat.open(new net.minecraft.client.gui.screens.TitleScreen());
        });

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            t.waitForChunks(world);
            int[][] windows = {{1920, 1080, 2}, {1280, 720, 3}, {640, 480, 2}};
            String[] keys = {"minecraft:mob/sheep", "minecraft:oak_log", "minecraft:item/diamond"};

            for (int i = 0; i < 3; i++) {
                int[] size = windows[i];
                t.input.resizeWindow(size[0], size[1]);
                context.runOnClient(c -> {
                    c.options.guiScale().set(size[2]);
                    T.call(options, "setTutorialDone", false);
                });
                context.waitTicks(3);
                Ui ui = open(t, keys[i]);
                t.move(3, 3);
                Object tutorial = T.get(ui.screen, "tutorial");
                int steps = T.<java.util.List<?>>get(tutorial, "steps").size();
                int[] before = ui.pixels();
                t.click(ui.layout("canvasX") + 8 * ui.layout("cell"), ui.layout("canvasY") + 8 * ui.layout("cell"));
                T.check(changed(before, ui.pixels()) == 0, "the question comes before everything else");
                t.move(3, 3);

                for (int step = 0; step < steps; step++) {
                    context.waitTicks(2);
                    t.shot("tutorial-" + i + "-" + (step < 10 ? "0" : "") + step);
                    net.minecraft.client.gui.components.Button next = T.get(tutorial, "next");
                    String label = next.getMessage().getString();
                    T.check(label.equals((step == 0 ? "Yes" : "Got it!") + " (" + (step + 1) + "/" + steps + ")"), "the button says " + label);
                    T.check(!T.<Boolean>call(options, "isTutorialDone"), "not done yet");
                    if (step == 1 && i == 1) t.input.pressKey(InputConstants.KEY_RETURN);
                    else t.click(next.getX() + 5, next.getY() + 5);
                }

                T.check(T.<Boolean>call(options, "isTutorialDone") && T.<Boolean>call(tutorial, "isFinished"), "done after the last one");
                T.check(changed(before, ui.pixels()) == 0, "no click went through to the painting");
                context.runOnClient(c -> ClientCompat.open(null));
                Ui again = open(t, keys[i]);
                T.check(T.get(again.screen, "tutorial") == null, "only the first time");
                context.runOnClient(c -> ClientCompat.open(null));
            }

            context.runOnClient(c -> T.call(options, "setTutorialDone", false));
            Ui ui = open(t, "minecraft:oak_log");
            net.minecraft.client.gui.components.Button skip = T.get(T.get(ui.screen, "tutorial"), "skip");
            t.click(skip.getX() + 5, skip.getY() + 5);
            T.check(T.<Boolean>call(options, "isTutorialDone"), "it can be skipped");
            context.runOnClient(c -> ClientCompat.open(new OptionsScreen(null)));
            context.waitTicks(3);
            t.shot("tutorial-options");
            double[] at = Looks.find(t, "Show Tutorial Again");
            t.click(at[0], at[1]);
            T.check(!T.<Boolean>call(options, "isTutorialDone"), "and shown again");
            context.runOnClient(c -> ClientCompat.open(null));
        }

        context.runOnClient(c -> {
            T.call(options, "setTutorialDone", true);
            c.options.guiScale().set(0);
        });
        T.finish();
    }

    public static void zooming(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);
        context.runOnClient(c -> {
            T.call(T.type("com.paintedvoid.client.PersonalOptions"), "setShowOriginal", true);
            T.call(T.type("com.paintedvoid.client.PersonalOptions"), "setShowOtherSide", true);
        });

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            t.waitForChunks(world);

            // a flat canvas
            Ui flat = open(t, "minecraft:item/diamond");
            int size = flat.layout("brushSize");
            double x = flat.px(12), y = flat.py(3);
            t.move(x, y);
            ctrlScroll(t, 5);
            T.check(zoom(flat, "zoom") > 2.4 && zoom(flat, "zoom") < 2.5, "it's larger: " + zoom(flat, "zoom"));
            T.check(flat.layout("brushSize") == size, "the brush stays the same");
            int[] at = under(flat, x, y);
            T.check(at[0] == 12 && at[1] == 3, "the pixel under the mouse stays there: " + at[0] + "," + at[1]);
            context.runOnClient(c -> T.call(flat.screen, "setColor", 0xFFFF0000));
            int[] before = flat.pixels();
            t.click(x, y);
            int[] after = flat.pixels();
            T.check(changed(before, after) == 1 && after[3 * 16 + 12] == 0xFFFF0000, "painting hits that pixel and nothing else: " + changed(before, after));
            // about 2.5 times as far as normally
            t.drag(x, y, x - 30, y, 8);
            int line = changed(before, flat.pixels());
            int normal = 30 / flat.layout("cell") + 1;
            T.check(line >= 2 && line < normal, "a line is shorter than normally: " + line + " instead of " + normal);
            pan(t, x, y, x - 20, y + 12);
            int[] moved = under(flat, x - 20, y + 12);
            T.check(moved[0] == 12 && moved[1] == 3, "the middle button moves it: " + moved[0] + "," + moved[1]);
            t.shot("zoom-flat");
            T.check(under(flat, flat.layout("canvasX") - 3, y) == null, "nothing is next to the canvas");
            t.input.scroll(1);
            context.waitTick();
            T.check(flat.layout("brushSize") == size + 1, "scrolling without Ctrl still changes the brush");
            ctrlScroll(t, 60);
            T.check(zoom(flat, "zoom") == 8, "there is a limit");
            t.shot("zoom-flat-most");
            ctrlScroll(t, -100);
            T.check(zoom(flat, "zoom") == 1, "and back");
            at = under(flat, x, y);
            T.check(at[0] == 12 && at[1] == 3, "in its normal place: " + at[0] + "," + at[1]);

            // the tiles of the preview and the original
            double px = flat.layout("prevX") + flat.layout("prevSize") * 0.4, py = flat.layout("prevY") + flat.layout("prevSize") * 0.4;
            t.move(px, py);
            ctrlScroll(t, 4);
            T.check(zoom(flat, "previewZoom") > 2 && zoom(flat, "zoom") == 1, "only the preview");
            double oy = flat.layout("originalY") + flat.layout("prevSize") * 0.45;
            t.move(px, oy);
            int seen = t.client(c -> T.<Integer>call(flat.screen, "originalAt", px, oy));
            ctrlScroll(t, 5);
            T.check(t.client(c -> T.<Integer>call(flat.screen, "originalAt", px, oy)) == seen, "the same pixel of the original is under the mouse");
            t.shot("zoom-previews");
            t.ctrl(InputConstants.KEY_0);
            T.check(zoom(flat, "originalZoom") == 1 && zoom(flat, "previewZoom") > 2, "Ctrl+0 resets the one under the mouse");
            t.move(3, 3);
            t.ctrl(InputConstants.KEY_0);
            T.check(zoom(flat, "previewZoom") == 1, "or all of them");

            // select, copy and paste
            t.move(flat.px(4), flat.py(4));
            ctrlScroll(t, 4);
            t.input.pressKey(InputConstants.KEY_S);
            t.drag(flat.px(4), flat.py(4), flat.px(4) + 60, flat.py(4) + 60, 5);
            t.ctrl(InputConstants.KEY_C);
            t.ctrl(InputConstants.KEY_V);
            context.waitTick();
            t.shot("zoom-paste");
            Object pasted = T.get(flat.screen, "floating");
            int height = T.<Integer>call(pasted, "h");
            double was = zoom(flat, "zoom");
            ctrlScroll(t, 1);
            T.check(T.<Integer>call(T.get(flat.screen, "floating"), "h") == height + 1 && zoom(flat, "zoom") == was, "over a pasted picture it changes the height");
            t.move(flat.layout("canvasX") + 3, flat.layout("canvasY") + 3);
            ctrlScroll(t, 1);
            T.check(zoom(flat, "zoom") > was, "and next to it it zooms");
            context.runOnClient(c -> ClientCompat.open(null));

            // 3D shapes
            for (String key : new String[] {"minecraft:oak_stairs", "minecraft:mob/cow", "minecraft:oak_log"}) {
                Ui ui = open(t, key);
                double mx = ui.layout("viewX") + ui.layout("viewSize") * 0.55, my = ui.layout("viewY") + ui.layout("viewSize") * 0.45;
                t.move(mx, my);
                int[] pixel = under(ui, mx, my);
                ctrlScroll(t, 6);
                int[] same = under(ui, mx, my);
                T.check(pixel != null && same != null && pixel[0] == same[0] && pixel[1] == same[1] && pixel[2] == same[2], key + ": the same pixel is under the mouse");
                int[] old = ui.pixels();
                context.runOnClient(c -> T.call(ui.screen, "setColor", 0xFF12FF34));
                t.click(mx, my);
                T.check(changed(old, ui.pixels()) >= 1, key + ": it can be painted");
                t.move(ui.layout("prevX") + ui.layout("prevSize") * 0.5, ui.layout("prevY") + ui.layout("prevSize") * 0.5);
                ctrlScroll(t, 3);
                t.move(ui.layout("prevX") + ui.layout("prevSize") * 0.5, ui.layout("originalY") + ui.layout("prevSize") * 0.5);
                ctrlScroll(t, 4);
                T.check(zoom(ui, "previewZoom") > 1.5 && zoom(ui, "originalZoom") > 2, key + ": the other views too");
                t.shot("zoom-" + key.replaceAll(".*[:/]", ""));

                if (key.endsWith("log")) {
                    ui.t.input.pressKey(InputConstants.KEY_V);
                    context.waitTicks(2);
                    t.shot("zoom-log-flat");
                }

                context.runOnClient(c -> ClientCompat.open(null));
            }

            context.runOnClient(c -> T.call(T.type("com.paintedvoid.client.PersonalOptions"), "setShowOtherSide", false));
            context.runOnClient(c -> T.call(T.type("com.paintedvoid.client.PersonalOptions"), "setView3d", true));
        }

        T.finish();
    }
}
