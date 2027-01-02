package com.paintedvoid.test;

import com.paintedvoid.test.compat.TestCompat;
import com.paintedvoid.test.compat.TestGame;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntPredicate;

import javax.imageio.ImageIO;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;

import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Helpers for all tests. */
final class T {
    static final List<String> FAILURES = new ArrayList<>();
    final ClientGameTestContext context;
    final TestInput input;

    T(ClientGameTestContext context) {
        this.context = context;
        this.input = context.getInput();
        if (!hasMod()) return; // see withoutMod
        view3d(false);
        normalLooks();
    }

    static boolean hasMod() { return net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("paintedvoid"); }

    /** What everything looked like before there were options for it, apart from items, which were invisible. */
    void normalLooks() {
        Looks.look(this, "BLOCK", "INVISIBLE");
        Looks.look(this, "ENTITY", "INVISIBLE");
        Looks.look(this, "ITEM", "VOID");
    }

    /** Most tests use the flat canvas. */
    void view3d(boolean on) {
        this.context.runOnClient(c -> {
            try {
                var set = type("com.paintedvoid.client.PersonalOptions").getDeclaredMethod("setView3d", boolean.class);
                set.setAccessible(true);
                set.invoke(null, on);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
    }

    static boolean hasBlock(String name) { return net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(net.minecraft.resources.Identifier.withDefaultNamespace(name)); }

    static void log(String message) {
        System.out.println("[paintedvoid-test] " + message);
    }

    static void check(boolean condition, String what) {
        log((condition ? "ok   " : "FAIL ") + what);

        if (!condition) {
            FAILURES.add(what);
        }
    }

    static void finish() {
        if (!FAILURES.isEmpty()) {
            String all = String.join("; ", FAILURES);
            FAILURES.clear();
            throw new AssertionError("Failed checks: " + all);
        }
    }

    @SuppressWarnings("unchecked")
    static <V> V get(Object target, String field) {
        try {
            Class<?> type = target instanceof Class<?> c ? c : target.getClass();

            while (true) {
                try {
                    Field f = type.getDeclaredField(field);
                    f.setAccessible(true);
                    return (V) f.get(target instanceof Class<?> ? null : target);
                } catch (NoSuchFieldException e) {
                    type = type.getSuperclass();

                    if (type == null) {
                        throw e;
                    }
                }
            }
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @SuppressWarnings("unchecked")
    static <V> V call(Object target, String method, Object... args) {
        try {
            Class<?> type = target instanceof Class<?> c ? c : target.getClass();

            for (Method m : type.getDeclaredMethods()) {
                if (m.getName().equals(method) && accepts(m, args)) {
                    m.setAccessible(true);
                    return (V) m.invoke(target instanceof Class<?> ? null : target, args);
                }
            }

            throw new AssertionError("No method " + method + " in " + type);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static boolean accepts(Method method, Object[] args) {
        Class<?>[] types = method.getParameterTypes();

        if (types.length != args.length) {
            return false;
        }

        for (int i = 0; i < types.length; i++) {
            if (args[i] != null && !java.lang.invoke.MethodType.methodType(types[i]).wrap().returnType().isInstance(args[i])) {
                return false;
            }
        }

        return true;
    }

    /** Xvfb, which is :99 or has a higher number. The display of the player has a low one. */
    static boolean privateDisplay() {
        String display = System.getenv("DISPLAY");
        return display != null && display.matches(":(99|11\\d|12\\d)");
    }

    /** A class that isn't public. */
    static Class<?> type(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }

    /** Also finds fields of parent classes. */
    @SuppressWarnings("unchecked")
    static <V> V get2(Object target, String field) {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field f = type.getDeclaredField(field);
                f.setAccessible(true);
                return (V) f.get(target);
            } catch (NoSuchFieldException e) {
                // maybe in the next one
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        }

        throw new AssertionError("No field " + field);
    }

    /** Sets a static field. */
    static void set(Class<?> type, String field, Object value) {
        try {
            Field f = type.getDeclaredField(field);
            f.setAccessible(true);
            f.set(null, value);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** Sets a field of an object. */
    static void set2(Object target, String field, Object value) {
        try {
            Field f = target.getClass().getDeclaredField(field);
            f.setAccessible(true);
            f.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /** Finds the "improved fog" option by its name, because it isn't public. */
    static boolean toggleFog(Minecraft client, boolean on) {
        for (Field f : client.options.getClass().getDeclaredFields()) {
            if (f.getName().toLowerCase().contains("improvedfog") && f.getType() == net.minecraft.client.OptionInstance.class) {
                T.<net.minecraft.client.OptionInstance<Boolean>>get(client.options, f.getName()).set(on);
                return on;
            }
        }

        log("no option for improved fog");
        return false;
    }

    /** The setting stays when a test ends, so every test has to choose. */
    void hud(boolean visible) {
        context.runOnClient(client -> TestCompat.showHud(client, visible));
    }

    /** Otherwise the first screen and the tutorial would be in the way. */
    static void skipOnboarding(ClientGameTestContext context) {
        if (!hasMod()) return;
        context.runOnClient(c -> {
            Class<?> options = type("com.paintedvoid.client.PersonalOptions");
            set(options, "setupDone", true);
            set(options, "tutorialDone", true);
            if (TestCompat.screen() != null && TestCompat.screen().getClass().getName().endsWith(".SetupScreen")) TestCompat.open(new net.minecraft.client.gui.screens.TitleScreen());
        });
    }

    Path shot(String name) {
        Path file = TestCompat.takeScreenshot(context, name);
        log("screenshot " + file);
        return file;
    }

    /** How many pixels in a part of a screenshot have such a color. The part is given in percent of the picture. */
    static long count(Path screenshot, int x, int y, int width, int height, IntPredicate color) {
        try {
            BufferedImage image = ImageIO.read(screenshot.toFile());
            int w = image.getWidth() * width / 100, h = image.getHeight() * height / 100;
            return Arrays.stream(image.getRGB(image.getWidth() * x / 100, image.getHeight() * y / 100, w, h, null, 0, w)).filter(color).count();
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    /** Moves the mouse to a point in GUI coordinates. */
    void move(double x, double y) {
        double scale = context.computeOnClient(client -> (double) client.getWindow().getGuiScale());
        input.setCursorPos(x * scale, y * scale);
        // Mouse movement is handled once per frame.
        context.waitTick();
    }

    void click(double x, double y) {
        click(x, y, InputConstants.MOUSE_BUTTON_LEFT);
    }

    void click(double x, double y, int button) {
        move(x, y);
        input.holdMouse(button);
        context.waitTick();
        input.releaseMouse(button);
        context.waitTick();
    }

    void ctrl(int key) {
        TestGame.ctrl(context, key);
        context.waitTick();
    }

    void look(float yaw, float pitch) {
        context.runOnClient(client -> {
            client.player.setYRot(yaw);
            client.player.setXRot(pitch);
        });
    }

    void drag(double fromX, double fromY, double toX, double toY, int steps) {
        drag(fromX, fromY, toX, toY, steps, InputConstants.MOUSE_BUTTON_LEFT);
    }

    void drag(double fromX, double fromY, double toX, double toY, int steps, int button) {
        move(fromX, fromY);
        input.holdMouse(button);
        context.waitTick();

        for (int i = 1; i <= steps; i++) {
            move(fromX + (toX - fromX) * i / steps, fromY + (toY - fromY) * i / steps);
        }

        input.releaseMouse(button);
        context.waitTick();
    }

    /** How many there were when they were finished the last time. */
    private int chunks = -1;

    /** Waits until the chunks in view look finished, and reports what is missing if that takes too long. */
    void waitForChunks(TestSingleplayerContext world) {
        TestCompat.waitForPackets(context, world);
        waitForChunks();
    }

    void waitForChunks() {
        long start = System.nanoTime();
        context.waitTicks(3);
        int loaded = chunks, same = 0;

        for (int i = 0; i < 600; i++) {
            boolean done = context.computeOnClient(client -> client.levelRenderer.hasRenderedAllSections() && TestCompat.nearbyChunksLoaded(client, 9));
            int now = client(c -> c.level.getChunkSource().getLoadedChunksCount());
            same = now == loaded ? same + 1 : 0;
            loaded = now;

            // the ones further away can still be on their way
            if (done && (now == chunks || same >= 20)) {
                chunks = now;
                context.waitTicks(3);
                log("chunks finished after " + i + " ticks, " + (System.nanoTime() - start) / 1000000 + " ms");
                return;
            }

            context.waitTick();
        }

        log("chunks NOT finished after " + (System.nanoTime() - start) / 1000000 + " ms: rendered all " + client(c -> c.levelRenderer.hasRenderedAllSections())
                + ", loaded " + client(c -> c.level.getChunkSource().getLoadedChunksCount()));
    }

    <V> V client(java.util.function.Function<Minecraft, V> function) {
        return context.computeOnClient(function::apply);
    }

    /** The thing whose painter is open, or null. This also works in a game without the mod. */
    static String painting(Minecraft client) {
        Object screen = TestCompat.screen();
        return screen != null && screen.getClass().getSimpleName().equals("PaintScreen") ? call(screen, "testKey").toString() : null;
    }

    /** Joins a server that runs in another process. */
    void join(String address) {
        context.runOnClient(client -> net.minecraft.client.gui.screens.ConnectScreen.startConnecting(
                TestCompat.screen(), client, net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(address),
                new net.minecraft.client.multiplayer.ServerData("test", address, net.minecraft.client.multiplayer.ServerData.Type.OTHER), false, null));
        try {
            context.waitFor(client -> client.level != null && client.player != null && (TestCompat.screen() == null || painting(client) != null), 1200);
        } catch (AssertionError e) {
            throw new AssertionError("Still not in the game: " + client(c -> TestCompat.screen() == null ? "no screen" : TestCompat.screen().getClass().getSimpleName() + ", " + TestCompat.screen().getTitle().getString()), e);
        }
        context.waitTicks(20);
    }

    void leave() {
        context.runOnClient(TestCompat::leave);
        context.waitTicks(5);
        context.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
    }
}
