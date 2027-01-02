package com.paintedvoid.test;

import com.paintedvoid.test.compat.TestGame;
import com.paintedvoid.client.compat.ClientCompat;
import com.mojang.blaze3d.platform.InputConstants;
import com.paintedvoid.client.PaintScreen;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.resources.Identifier;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntBinaryOperator;

import javax.imageio.ImageIO;

/** Copies and pastes pictures between the painter and another program, which is xclip, or wl-clipboard on Wayland. */
public final class Clipboard {
    private static final boolean WAYLAND = System.getenv("WAYLAND_DISPLAY") != null;

    private Clipboard() {
    }

    /** Real time, because ticks can be much faster here. */
    private static void pause(T t) {
        long end = System.currentTimeMillis() + 300;

        while (System.currentTimeMillis() < end) {
            t.context.waitTick();
        }
    }

    /** Wayland only lets programs copy after a real key was pressed in them, and the ones of the test aren't. This taps Shift, if the window has the focus. */
    private static void realKey(T t) {
        try {
            String pid = String.valueOf(ProcessHandle.current().pid());
            Process process = new ProcessBuilder("bash", "-c", "[ \"$(kdotool getactivewindow getwindowpid)\" = " + pid + " ] && ydotool key 42:1 42:0").inheritIO().start();

            while (process.isAlive()) {
                t.context.waitTick();
            }

            T.check(process.exitValue() == 0, "the window has the focus, and a real key was pressed");
            pause(t);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    /** Runs xclip while the game goes on, because the game has to answer it. */
    static byte[] xclip(T t, String... args) {
        try {
            List<String> given = List.of(args);
            List<String> command = new ArrayList<>(List.of("xclip", "-selection", "clipboard"));
            command.addAll(given);
            Path in = null;

            if (WAYLAND) {
                if (given.contains("TARGETS")) {
                    command = List.of("wl-paste", "-l");
                } else if (given.contains("-o")) {
                    command = List.of("wl-paste", "-n", "-t", given.getLast());
                } else {
                    // sensitive, so that it stays out of the history of the clipboard
                    command = given.contains("-t") ? List.of("wl-copy", "--sensitive", "-t", given.get(1)) : List.of("wl-copy", "--sensitive");
                    in = Path.of(given.getLast());
                }
            }

            Path out = Files.createTempFile("paintedvoid", ".out");
            ProcessBuilder builder = new ProcessBuilder(command).redirectOutput(out.toFile()).redirectError(ProcessBuilder.Redirect.DISCARD);

            if (in != null) {
                builder.redirectInput(in.toFile());
            }

            Process process = builder.start();

            for (int i = 0; i < 200 && process.isAlive(); i++) {
                t.context.waitTick();
            }

            if (process.isAlive()) {
                process.destroyForcibly();
                T.check(false, "xclip got an answer: " + command);
            }

            if (in != null) {
                // Wayland tells the game about it a moment later
                pause(t);
            }

            byte[] data = Files.readAllBytes(out);
            Files.delete(out);
            return data;
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    static Path picture(String format, int w, int h, IntBinaryOperator color) {
        try {
            BufferedImage image = new BufferedImage(w, h, format.equals("png") ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);

            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    image.setRGB(x, y, color.applyAsInt(x, y));
                }
            }

            Path file = Files.createTempFile("void test ", "." + format);
            ImageIO.write(image, format, file.toFile());
            file.toFile().deleteOnExit();
            return file;
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static BufferedImage read(byte[] data) {
        try {
            return ImageIO.read(new java.io.ByteArrayInputStream(data));
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    static Ui open(T t, String key) {
        t.context.runOnClient(c -> ClientCompat.open(new PaintScreen(Identifier.parse(key), null)));
        return new Ui(t);
    }

    private static String size(T t, Ui ui) {
        t.move(ui.px(8), ui.py(8));
        t.context.waitTick();
        Object pasted = T.get(ui.screen, "floating");
        return T.call(pasted, "w") + "x" + T.call(pasted, "h");
    }

    private static String place(Ui ui) {
        Object pasted = T.get(ui.screen, "floating");
        return T.call(pasted, "w") + "x" + T.call(pasted, "h") + " at " + T.call(pasted, "left") + "," + (T.<Integer>call(pasted, "top") - 16 * ui.face());
    }

    /** Pulls something from one corner of pixels to another one. */
    static void pull(T t, Ui ui, int x, int y, int toX, int toY) {
        pause(t); // two in a quarter of a second are a double click
        t.drag(ui.px(x - 0.5), ui.py(y - 0.5), ui.px(toX - 0.5), ui.py(toY - 0.5), 6);
        t.context.waitTick();
    }

    private static int far(int a, int b) {
        return Math.max(Math.abs((a >> 16 & 255) - (b >> 16 & 255)), Math.max(Math.abs((a >> 8 & 255) - (b >> 8 & 255)), Math.abs((a & 255) - (b & 255))));
    }

    public static void clipboard(ClientGameTestContext context) {
        T.check(WAYLAND ? System.getenv("TEST_WAYLAND") != null : T.privateDisplay(), "this isn't the clipboard of the desktop, unless that's wanted");
        T.finish();
        T t = new T(context);
        t.hud(true);
        IntBinaryOperator pattern = (x, y) -> (x + y) % 5 == 0 ? 0 : 0xFF000000 | x * 16 << 16 | y * 16 << 8 | (x ^ y) * 16;

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            t.waitForChunks(world);
            T.log("video driver: " + t.client(c -> TestGame.videoDriver()));

            if (WAYLAND) {
                // void-paint-wayland-test.sh moves the window and gives it the focus
                t.context.waitTicks(100);
            }


            // from the game
            Ui ui = open(t, "minecraft:stone");
            context.runOnClient(c -> {
                int[] pixels = T.get(ui.screen, "pixels");
                for (int i = 0; i < pixels.length; i++) pixels[i] = pattern.applyAsInt(i % 16, i / 16 % 16);
            });
            int[] stone = ui.pixels();

            if (WAYLAND) {
                realKey(t);
            }

            t.ctrl(InputConstants.KEY_C);
            pause(t);
            String types = new String(xclip(t, "-o", "-t", "TARGETS"));
            T.check(TestGame.clipboardTypes().stream().allMatch(types::contains), "other programs can have it as " + types.replace('\n', ' '));

            for (String type : TestGame.clipboardTypes()) {
                BufferedImage image = read(xclip(t, "-o", "-t", type));
                boolean same = image != null && image.getWidth() == 16 && image.getHeight() == 16;

                for (int i = 0; same && i < 256; i++) {
                    int p = image.getRGB(i % 16, i / 16);
                    same = stone[i] == 0 ? type.endsWith("bmp") || p >>> 24 == 0 : p == stone[i];
                }

                T.check(same, "with the right pixels as " + type);
            }

            Ui dirt = open(t, "minecraft:dirt");
            t.ctrl(InputConstants.KEY_V);
            dirt.clickPixel(8, 8);
            T.check(Arrays.equals(dirt.pixels(), stone), "pasting it in the game gives the same");

            // pixel art that was made bigger
            xclip(t, "-t", "image/png", "-i", picture("png", 512, 512, (x, y) -> pattern.applyAsInt(x / 32, y / 32)).toString());
            Ui sand = open(t, "minecraft:sand");
            t.ctrl(InputConstants.KEY_V);
            T.check(size(t, sand).equals("16x16"), "a big picture is made smaller: " + size(t, sand));
            sand.clickPixel(8, 8);
            T.check(Arrays.equals(sand.pixels(), stone), "big pixel art becomes the same pixels again");

            // a wide photo
            int wide = TestGame.photoWidth(), high = wide * 9 / 16;
            IntBinaryOperator photo = (x, y) -> 0xFF000000 | x * 255 / wide << 16 | y * 255 / high << 8 | 90;
            xclip(t, "-t", "image/bmp", "-i", picture("bmp", wide, high, photo).toString());
            Ui glass = open(t, "minecraft:glass");
            t.ctrl(InputConstants.KEY_V);
            T.check(size(t, glass).equals("16x9"), "a photo keeps its shape: " + size(t, glass));
            t.shot("clipboard-01-photo");
            t.input.scroll(-8);
            T.check(size(t, glass).equals("8x5"), "scrolling makes it smaller: " + size(t, glass));
            t.input.scroll(8);
            T.check(size(t, glass).equals("16x9"), "and bigger again: " + size(t, glass));
            t.input.holdKey(InputConstants.KEY_LCONTROL);
            t.input.scroll(7);
            t.input.releaseKey(InputConstants.KEY_LCONTROL);
            T.check(size(t, glass).equals("16x16"), "with Ctrl only its height changes: " + size(t, glass));
            t.input.holdKey(InputConstants.KEY_LSHIFT);
            t.input.scroll(-4);
            t.input.releaseKey(InputConstants.KEY_LSHIFT);
            T.check(size(t, glass).equals("12x16"), "with Shift only its width: " + size(t, glass));
            T.check(glass.layout("brushSize") == 1, "the brush stays the same");
            t.shot("clipboard-02-resized");
            glass.clickPixel(8, 8);
            int[] pasted = glass.pixels();
            T.check(Arrays.stream(pasted).limit(256).filter(p -> p != 0).count() == 12 * 16, "all of it is pasted");
            T.check(far(glass.pixel(1, 2, 0), photo.applyAsInt(wide * 133 / 3200, high * 56 / 1800)) < 4 && far(glass.pixel(1, 13, 15), photo.applyAsInt(wide * 3067 / 3200, high * 1743 / 1800)) < 4, "with the right colors: " + Integer.toHexString(glass.pixel(1, 2, 0)) + ", " + Integer.toHexString(glass.pixel(1, 13, 15)));
            t.ctrl(InputConstants.KEY_Z);
            T.check(Arrays.stream(glass.pixels()).allMatch(p -> p == 0), "undo takes it back");
            t.ctrl(InputConstants.KEY_V);
            t.input.scroll(24);
            T.check(size(t, glass).equals("40x23"), "it can be bigger than the canvas: " + size(t, glass));
            t.shot("clipboard-03-big");
            t.input.scroll(-1000);
            T.check(size(t, glass).equals("1x1"), "and as small as a pixel: " + size(t, glass));
            t.input.pressKey(InputConstants.KEY_ESCAPE);
            T.check(T.get(glass.screen, "floating") == null && Arrays.stream(glass.pixels()).allMatch(p -> p == 0), "Esc takes it away again");

            // the dots
            t.ctrl(InputConstants.KEY_V);
            t.input.holdKey(InputConstants.KEY_LCONTROL);
            t.input.scroll(7);
            t.input.releaseKey(InputConstants.KEY_LCONTROL);
            T.check(place(glass).equals("16x16 at 0,0"), "it fills the canvas: " + place(glass));
            pull(t, glass, 16, 16, 8, 8);
            T.check(place(glass).equals("8x8 at 0,0"), "the corner makes it smaller: " + place(glass));
            t.move(glass.px(12), glass.py(12));
            t.shot("clipboard-05-dots");
            pull(t, glass, 4, 4, 8, 7);
            T.check(place(glass).equals("8x8 at 4,3"), "dragging the middle moves it: " + place(glass));
            T.check(glass.pixel(1, 0, 0) == 0 && glass.pixel(1, 4, 3) != 0 && glass.pixel(4, 11, 10) != 0, "nothing stays behind, and all faces have it");
            pull(t, glass, 12, 7, 15, 7);
            T.check(place(glass).equals("11x8 at 4,3"), "the dot on the right makes it wider: " + place(glass));
            pull(t, glass, 4, 3, 1, 1);
            T.check(place(glass).equals("14x10 at 1,1"), "a corner keeps the proportions, and the opposite one stays: " + place(glass));
            t.input.holdKey(InputConstants.KEY_LSHIFT);
            pull(t, glass, 1, 1, 9, 3);
            t.input.releaseKey(InputConstants.KEY_LSHIFT);
            T.check(place(glass).equals("6x8 at 9,3"), "but not with Shift: " + place(glass));
            int[] placed = glass.pixels();
            t.input.pressKey(InputConstants.KEY_RETURN);
            T.check(T.get(glass.screen, "floating") == null && Arrays.equals(placed, glass.pixels()), "Enter pastes it");
            t.ctrl(InputConstants.KEY_Z);
            T.check(Arrays.stream(glass.pixels()).allMatch(p -> p == 0), "undo takes back all of it at once");
            t.ctrl(InputConstants.KEY_V);
            t.click(3, 3);
            T.check(T.get(glass.screen, "floating") == null && glass.pixel(1, 8, 8) != 0, "a click anywhere else pastes it too");
            t.ctrl(InputConstants.KEY_Z);

            // a file, like from a file manager
            Path jpg = picture("jpg", 300, 300, (x, y) -> x < 150 ? 0xFFD02020 : 0xFF2020D0);
            Path list = null;

            try {
                list = Files.writeString(Files.createTempFile("paintedvoid", ".txt"), jpg.toUri() + "\r\n");
                xclip(t, "-t", "text/uri-list", "-i", list.toString());
                t.ctrl(InputConstants.KEY_V);
                glass.clickPixel(8, 8);
                T.check(far(glass.pixel(1, 2, 8), 0xD02020) < 12 && far(glass.pixel(1, 13, 8), 0x2020D0) < 12, "a copied file is pasted too");

                // something that isn't a picture
                Files.writeString(list, "just text");
                xclip(t, "-i", list.toString());
                t.ctrl(InputConstants.KEY_V);
                T.check(T.get(glass.screen, "floating") != null && T.<Integer>get(T.get(PaintScreen.class, "clipboard"), "w") == 300, "with text in the clipboard, the last picture stays");
                t.input.pressKey(InputConstants.KEY_ESCAPE);
                Files.writeString(list, "not a picture");
                xclip(t, "-t", "image/png", "-i", list.toString());
                t.ctrl(InputConstants.KEY_V);
                T.check(T.get(glass.screen, "floating") != null, "a broken picture doesn't matter either");
                Files.delete(list);
            } catch (IOException e) {
                throw new AssertionError(e);
            }

            // see-through edges, a liquid and a 3D shape
            xclip(t, "-t", "image/png", "-i", picture("png", 160, 160, (x, y) -> (x < 80 ? 0xFF000000 : x < 120 ? 0x30000000 : 0) | 0x40A060).toString());
            Ui stick = open(t, "minecraft:item/stick");
            t.ctrl(InputConstants.KEY_V);
            stick.clickPixel(8, 8);
            T.check(stick.pixel(0, 7, 8) == 0xFF40A060 && stick.pixel(0, 9, 8) == 0 && stick.pixel(0, 14, 8) == 0, "faint pixels are left out: " + Integer.toHexString(stick.pixel(0, 9, 8)));
            Ui shield = open(t, "minecraft:item/shield");
            context.runOnClient(c -> T.set2(shield.screen, "sYaw", 200f));
            double x = shield.layout("viewX") + shield.layout("viewSize") / 2.0, y = shield.layout("viewY") + shield.layout("viewSize") / 2.0;
            t.move(x, y);
            context.waitTicks(2);
            t.ctrl(InputConstants.KEY_V);
            t.shot("clipboard-04-shield");
            T.check(Arrays.stream(shield.pixels()).filter(p -> p == 0xFF40A060).count() == 18, "it fits onto the 6x6 handle of the shield: " + Arrays.stream(shield.pixels()).filter(p -> p != 0).count());
            pause(t); // 1.21.9 and 1.21.10 also count a click on the screen before this one
            t.drag(x, y, x + 25, y, 6);
            t.shot("clipboard-06-other-side");
            T.check(Arrays.stream(shield.pixels()).anyMatch(p -> p == 0xFF40A060) && T.get(shield.screen, "floating") != null, "it can be dragged over to another side");
            context.runOnClient(c -> ClientCompat.open(null));
        }

        T.finish();
    }
}
