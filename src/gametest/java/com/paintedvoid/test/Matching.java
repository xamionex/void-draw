package com.paintedvoid.test;

import com.paintedvoid.test.compat.TestCompat;
import com.paintedvoid.test.compat.TestGame;
import com.paintedvoid.client.compat.ClientCompat;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.paintedvoid.PaintKeys;
import com.paintedvoid.client.PaintScreen;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** The original view and the required match of the painter. */
public final class Matching {
    private Matching() {
    }

    /** Every original with what the match needs to know, for void-paint/tune.sh. One line each: key, width, areas, pixels ("." for the ones that don't show). */
    public static void dumpOriginals(ClientGameTestContext context) {
        T t = new T(context);
        Path file = Path.of("/tmp/opencode/void-paint-test/originals.txt");

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            t.waitForChunks(world);
            List<String> lines = context.computeOnClient(c -> {
                Set<Identifier> keys = new LinkedHashSet<>(PaintKeys.allKeys());
                BuiltInRegistries.ENTITY_TYPE.keySet().forEach(id -> keys.add(id.withPrefix("mob/")));
                List<String> out = new ArrayList<>();

                for (Identifier key : keys) {
                    Object mob = null;

                    if (PaintKeys.isMobKey(key)) {
                        try {
                            mob = T.call(T.type("com.paintedvoid.client.MobShape"), "of", key, -1);
                        } catch (Throwable e) {
                            continue;
                        }

                        if (mob == null) {
                            continue;
                        }
                    }

                    PaintScreen screen = new PaintScreen(key, (com.paintedvoid.client.MobShape.Result) mob);
                    Object match = T.get(screen, "match");

                    if (match == null) {
                        T.log("nothing to match: " + key);
                        continue;
                    }

                    int[] original = T.get(match, "original");
                    boolean[] used = T.get(match, "used");
                    StringBuilder line = new StringBuilder(key + "\t" + T.<Object>get(match, "width") + "\t");

                    for (Object area : T.<List<?>>get(match, "areas")) {
                        line.append(T.<Object>get(area, "x1")).append(',').append(T.<Object>get(area, "y1")).append(',').append(T.<Object>get(area, "x2")).append(',').append(T.<Object>get(area, "y2")).append(';');
                    }

                    line.append('\t');

                    for (int i = 0; i < original.length; i++) {
                        line.append(used == null || used[i] ? Integer.toHexString(original[i]) : ".").append(' ');
                    }

                    out.add(line.toString());
                }

                return out;
            });
            Files.write(file, lines);
            T.check(lines.size() > 1000, lines.size() + " originals in " + file);
        } catch (IOException e) {
            throw new AssertionError(e);
        }

        T.finish();
    }

    /** The view of the original with its button, for everything the painter can show, and both required matches. */
    public static void matching(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        String[] keys = {"grass_block", "diamond_ore", "oak_stairs", "poppy", "water", "red_bed", "chest", "item/diamond_sword", "item/shield", "armor/leather", "mob/creeper"};

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            t.waitForChunks(world);
            T.check(!is(context, "MATCH_COLORS") && !is(context, "MATCH_OUTLINES"), "both required matches are off by default");
            T.check(context.<Boolean, RuntimeException>computeOnClient(c -> T.call(PERSONAL, "showOriginal")), "the original shows by default");

            for (String key : keys) {
                open(context, key);
                T.check(button(context, "Original: ").equals("Original: on"), key + " has a button that's on");
                T.check(done(context), key + " can be finished without a required match, even when it's empty");
                t.shot("original-" + key.replace('/', '-'));
            }

            // large, so that every pixel of the originals has several on the screen
            context.runOnClient(c -> c.options.guiScale().set(3));
            t.input.resizeWindow(1920, 1080);
            context.waitTicks(5);

            for (String key : keys) {
                open(context, key);
                pickFromOriginal(context, t, key);
            }

            context.runOnClient(c -> c.options.guiScale().set(0));
            t.input.resizeWindow(854, 480);
            context.waitTicks(5);
            open(context, keys[keys.length - 1]);

            click(context, "Original: ");
            T.check(button(context, "Original: ").equals("Original: off"), "the button turns it off");
            t.shot("original-off");
            T.check(java.nio.file.Files.readString(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("paintedvoid.properties")).contains("show_original=false"), "it's saved");
            click(context, "Original: ");

            for (boolean outlines : new boolean[] {false, true}) {
                set(context, outlines ? "MATCH_COLORS" : "MATCH_OUTLINES", false);
                set(context, outlines ? "MATCH_OUTLINES" : "MATCH_COLORS", true);
                String name = outlines ? "outlines" : "colors";

                for (String key : keys) {
                    open(context, key);
                    T.check(!done(context), name + ": an empty " + key + " can't be finished");
                    t.shot("match-" + name + "-empty-" + key.replace('/', '-'));
                    paint(context, true);
                    T.check(done(context), name + ": a copy of " + key + " can be finished");
                }

                open(context, "diamond_ore");
                paint(context, false);
                T.check(!done(context), name + ": plain magenta isn't enough for ore");
                context.runOnClient(c -> T.call(ClientCompat.screen(), "done"));
                context.waitTicks(2);
                T.check(context.computeOnClient(c -> ClientCompat.screen() instanceof PaintScreen), "nothing else finishes it either");
            }

            set(context, "MATCH_COLORS", true);
            open(context, "diamond_ore");
            t.shot("match-both");
            percentage(context, "MATCH_COLORS", 85);
            percentage(context, "MATCH_OUTLINES", 5);
            Path file = world.getWorldSave().getSaveDirectory().resolve("paintedvoid/options.properties");
            String saved = java.nio.file.Files.readString(file);
            T.check(saved.contains("match_colors=true") && saved.contains("match_colors_percent=85") && saved.contains("match_outlines_percent=5"), "the percentages are saved");
            t.shot("match-percentages");
            context.runOnClient(c -> c.player.connection.sendCommand("paintedvoid option match_colors 30"));
            context.waitTicks(5);
            T.check(percentage(context, "MATCH_COLORS") == 30, "the command changes them too");
            paint(context, true);
            T.check(done(context), "a copy is enough");
            context.runOnClient(c -> ClientCompat.open(new com.paintedvoid.client.OptionsScreen(null)));
            context.waitTicks(2);
            t.move(200, 100);
            context.runOnClient(c -> ClientCompat.screen().mouseScrolled(200, 100, 0, -50));
            context.waitTicks(3);
            t.shot("match-sliders");
            context.runOnClient(c -> {
                var list = ClientCompat.screen().children().stream().filter(w -> w instanceof net.minecraft.client.gui.components.OptionsList).findFirst().orElseThrow();
                for (var child : ((net.minecraft.client.gui.components.events.ContainerEventHandler) list).children()) {
                    for (var w : ((net.minecraft.client.gui.components.events.ContainerEventHandler) child).children()) {
                        if (w instanceof net.minecraft.client.gui.components.AbstractSliderButton s && s.getMessage().getString().contains("Colors")) {
                            TestGame.click(s, s.getX() + 155, s.getY() + 5);
                        }
                    }
                }
            });
            context.waitTicks(5);
            T.check(percentage(context, "MATCH_COLORS") == 50 && world.getServer().<Integer, RuntimeException>computeOnServer(s -> T.call(T.get(com.paintedvoid.PaintedVoid.class, "paintServer"), "percentage", com.paintedvoid.PaintOption.MATCH_COLORS)) == 50, "the middle of the slider is 50%");
            open(context, "diamond_ore");
            percentage(context, "MATCH_COLORS", 0);
            percentage(context, "MATCH_OUTLINES", 0);
            T.check(!is(context, "MATCH_COLORS") && !is(context, "MATCH_OUTLINES"), "0 turns them off");
            context.waitTicks(3);
            T.check(done(context), "an open painter follows the options");
            context.runOnClient(c -> ClientCompat.open(new com.paintedvoid.client.OptionsScreen(ClientCompat.screen())));
            context.waitTicks(3);
            t.shot("match-options");
            context.runOnClient(c -> ClientCompat.open(null));
        } catch (IOException e) {
            throw new AssertionError(e);
        }

        T.finish();
    }

    private static final Class<?> PERSONAL = T.type("com.paintedvoid.client.PersonalOptions");

    private static boolean is(ClientGameTestContext context, String option) {
        return context.computeOnClient(c -> T.call(T.type("com.paintedvoid.client.ClientOptions"), "is", com.paintedvoid.PaintOption.valueOf(option)));
    }

    /** Like the options screen does it. */
    private static void set(ClientGameTestContext context, String option, boolean value) {
        context.runOnClient(c -> T.call(T.type("com.paintedvoid.client.ClientOptions"), "change", com.paintedvoid.PaintOption.valueOf(option), value));
        context.waitTicks(5);
        T.check(is(context, option) == value, option + " is " + value);
    }

    private static int percentage(ClientGameTestContext context, String option) {
        return context.computeOnClient(c -> T.call(T.type("com.paintedvoid.client.ClientOptions"), "percentage", com.paintedvoid.PaintOption.valueOf(option)));
    }

    private static void percentage(ClientGameTestContext context, String option, int value) {
        context.runOnClient(c -> T.call(T.type("com.paintedvoid.client.ClientOptions"), "change", com.paintedvoid.PaintOption.valueOf(option), value));
        context.waitTicks(5);
        T.check(percentage(context, option) == value, option + " is " + value + "%");
    }

    private static boolean isShade(int color, int shown) {
        java.awt.Color a = new java.awt.Color(color);
        java.awt.Color b = new java.awt.Color(shown);

        if (a.getRed() + a.getGreen() + a.getBlue() < 15) {
            return b.getRed() + b.getGreen() + b.getBlue() < 15;
        }

        double shade = (b.getRed() + b.getGreen() + b.getBlue()) / (double) Math.max(1, a.getRed() + a.getGreen() + a.getBlue());
        return shade > 0.4 && shade < 1.05 && Math.abs(a.getRed() * shade - b.getRed()) < 5 && Math.abs(a.getGreen() * shade - b.getGreen()) < 5 && Math.abs(a.getBlue() * shade - b.getBlue()) < 5;
    }

    /** Right-clicks points all over the original. Each has to give the color that's there in the screenshot, apart from the shade of its side. */
    private static void pickFromOriginal(ClientGameTestContext context, T t, String key) throws IOException {
        int x = context.computeOnClient(c -> T.get(ClientCompat.screen(), "prevX"));
        int y = context.computeOnClient(c -> T.get(ClientCompat.screen(), "originalY"));
        int size = context.computeOnClient(c -> T.get(ClientCompat.screen(), "prevSize"));
        double scale = context.computeOnClient(c -> (double) c.getWindow().getGuiScale());
        t.move(1, 1); // a tooltip would cover it
        var shot = javax.imageio.ImageIO.read(TestCompat.takeScreenshot(context, "pick-" + key.replace('/', '-')).toFile());
        int picked = 0;
        int wrong = 0;

        for (int i = 0; i < 25; i++) {
            // not on whole numbers, where the edges between pixels are
            double px = x + size * (0.13 + i % 5 * 0.185) + 0.3;
            double py = y + size * (0.13 + i / 5 * 0.185) + 0.3;
            float yaw = context.computeOnClient(c -> T.<Float>get(ClientCompat.screen(), "yaw") + T.<Float>get(ClientCompat.screen(), "sYaw"));
            context.runOnClient(c -> T.set2(ClientCompat.screen(), "color", 0xFF123456));
            t.click(px, py, com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
            int color = context.computeOnClient(c -> T.get(ClientCompat.screen(), "color"));

            if (yaw != context.<Float, RuntimeException>computeOnClient(c -> T.<Float>get(ClientCompat.screen(), "yaw") + T.<Float>get(ClientCompat.screen(), "sYaw"))) {
                throw new AssertionError("picking turned " + key);
            }

            if (color == 0xFF123456) {
                continue;
            }

            picked++;
            boolean fits = false;

            // the pixels of the original are only a few pixels wide on the screen, so the edges between them can be off by one
            for (int j = 0; j < 9; j++) {
                fits |= isShade(color, shot.getRGB((int) (px * scale) + j % 3 - 1, (int) (py * scale) + j / 3 - 1));
            }

            if (!fits) {
                wrong++;
                T.log(key + " at " + i + ": picked " + Integer.toHexString(color) + ", shows " + Integer.toHexString(shot.getRGB((int) (px * scale), (int) (py * scale))));
            }
        }

        // the view shows what's behind water too, so its colors are different there
        T.check(picked >= (key.equals("poppy") ? 1 : 4) && (wrong == 0 || key.equals("water")), key + ": right-clicking the original picked " + picked + " of 25 points, " + wrong + " wrong");
    }

    private static void open(ClientGameTestContext context, String key) {
        context.runOnClient(c -> {
            Identifier id = Identifier.withDefaultNamespace(key);
            Object mob = PaintKeys.isMobKey(id) ? T.call(T.type("com.paintedvoid.client.MobShape"), "of", id, -1) : null;
            ClientCompat.open(new PaintScreen(id, (com.paintedvoid.client.MobShape.Result) mob));
            java.util.Arrays.fill(T.<int[]>get(ClientCompat.screen(), "pixels"), 0);
        });
        context.waitTicks(3);
    }

    private static void paint(ClientGameTestContext context, boolean copy) {
        context.runOnClient(c -> {
            int[] pixels = T.get(ClientCompat.screen(), "pixels");
            int[] original = T.get(T.get(ClientCompat.screen(), "match"), "original");

            for (int i = 0; i < pixels.length; i++) {
                pixels[i] = copy ? original[i] : 0xFFFF00FF;
            }
        });
        context.waitTicks(3);
    }

    private static boolean done(ClientGameTestContext context) {
        return context.computeOnClient(c -> T.<net.minecraft.client.gui.components.Button>get(ClientCompat.screen(), "doneBtn").active);
    }

    private static net.minecraft.client.gui.components.Button find(net.minecraft.client.gui.screens.Screen screen, String start) {
        for (var child : screen.children()) {
            if (child instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().startsWith(start)) {
                return b;
            }
        }

        throw new AssertionError("no button " + start);
    }

    private static String button(ClientGameTestContext context, String start) {
        return context.computeOnClient(c -> find(ClientCompat.screen(), start).getMessage().getString());
    }

    private static void click(ClientGameTestContext context, String start) {
        context.runOnClient(c -> TestGame.press(find(ClientCompat.screen(), start)));
        context.waitTicks(3);
    }
}
