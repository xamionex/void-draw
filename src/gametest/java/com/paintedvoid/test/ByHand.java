package com.paintedvoid.test;

import com.paintedvoid.client.compat.ClientCompat;
import com.paintedvoid.test.compat.TestCompat;
import com.paintedvoid.test.compat.TestGame;
import java.nio.file.Files;
import java.nio.file.Path;

import com.mojang.blaze3d.platform.InputConstants;
import com.paintedvoid.client.PaintScreen;

import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

public class ByHand {
    private static final int GREEN = 0xFF4AB347;
    private static final int RED = 0xFFE23B3B;
    private static final int BLUE = 0xFF2F5FD0;

    /** Paints a block with the mouse and the keyboard, the way a player would. */
    public static void byHand(ClientGameTestContext context) {
        T t = new T(context);
        t.input.resizeWindow(1280, 720);

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            world.getServer().runCommand(TestCompat.command("gamerule random_tick_speed 0")); // or grass spreads to the painted dirt
            TestCompat.waitForChunks(context, world);
            t.shot("hand-01-void");
            t.look(0, 90);
            context.waitTick();
            t.input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            Ui ui = new Ui(t);
            T.check(ui.color() == GREEN, "starts with green: " + Integer.toHexString(ui.color()));
            T.check(!ui.allFaces(), "grass blocks start with only the sides");
            t.input.pressKey(InputConstants.KEY_A);
            T.check(ui.allFaces(), "A selects all faces");

            ui.clickPixel(2, 3);
            boolean everyFace = true;

            for (int face = 0; face < 6; face++) {
                everyFace &= ui.pixel(face, 2, 3) == GREEN;
            }

            T.check(everyFace, "brush paints all faces");
            T.check(ui.pixel(1, 3, 3) == 0 && ui.pixel(1, 2, 4) == 0, "brush of size 1 paints one pixel");

            ui.dragPixels(0, 5, 15, 5);
            boolean row = true;

            for (int x = 0; x < 16; x++) {
                row &= ui.pixel(1, x, 5) == GREEN;
            }

            T.check(row, "dragging paints a line");

            ui.button("Size: 1");
            ui.clickPixel(10, 10);
            T.check(ui.pixel(1, 10, 10) == GREEN && ui.pixel(1, 11, 11) == GREEN && ui.pixel(1, 12, 10) == 0 && ui.pixel(1, 9, 10) == 0, "brush of size 2");
            ui.clickPixel(15, 15);
            T.check(ui.pixel(1, 15, 15) == GREEN && ui.pixel(1, 0, 15) == 0, "brush of size 2 stops at the edge");

            t.input.pressKey(InputConstants.KEY_M);
            ui.clickPixel(0, 12);
            T.check(ui.pixel(1, 0, 12) == GREEN && ui.pixel(1, 1, 13) == GREEN && ui.pixel(1, 15, 12) == GREEN && ui.pixel(1, 14, 13) == GREEN, "mirror");
            t.shot("hand-02-brush");

            t.ctrl(InputConstants.KEY_Z);
            T.check(ui.pixel(1, 0, 12) == 0 && ui.pixel(1, 15, 12) == 0 && ui.pixel(1, 15, 15) == GREEN, "ctrl+z undoes one stroke");
            t.ctrl(InputConstants.KEY_Z);
            ui.button("Undo [^Z]");
            T.check(ui.pixel(1, 15, 15) == 0 && ui.pixel(1, 10, 10) == GREEN, "undo button");
            for (int size = 2; size <= 8; size++) ui.button("Size: " + size);
            T.check(ui.layout("brushSize") == 1, "clicking goes up to 8 and back to 1");
            t.move(ui.px(8), ui.py(8));
            t.input.scroll(30);
            context.waitTicks(2);
            T.check(ui.layout("brushSize") == 16, "scrolling goes up to 16: " + ui.layout("brushSize"));
            t.shot("hand-size-16");
            ui.button("Size: 16");
            T.check(ui.layout("brushSize") == 1, "a click goes back to 1 from there");

            t.input.pressKey(InputConstants.KEY_E);
            T.check(ui.tool().equals("ERASER"), "E selects the eraser");
            ui.clickPixel(2, 3);
            T.check(ui.pixel(1, 2, 3) == 0, "eraser erases");

            t.input.pressKey(InputConstants.KEY_F);
            ui.swatch(8, false);
            T.check(ui.color() == RED, "palette colour");
            ui.clickPixel(0, 0);
            T.check(ui.pixel(1, 15, 4) == RED && ui.pixel(1, 0, 5) == GREEN && ui.pixel(1, 0, 6) == 0, "fill stops at the line");

            t.input.pressKey(InputConstants.KEY_Q);
            ui.clickPixel(5, 5);
            T.check(ui.color() == GREEN && ui.tool().equals("BRUSH"), "picker takes the colour and goes back to the brush");
            ui.rightClickPixel(0, 0);
            T.check(ui.color() == RED && ui.pixel(1, 0, 0) == RED, "right click picks the colour");
            ui.swatch(14, false);
            ui.clickPixel(1, 1);
            ui.swatch(1, true);
            T.check(ui.color() == RED, "recent colour " + T.<Object>get(PaintScreen.class, "RECENT"));

            int[] faces = {1, 0, 2, 3, 4, 5};

            for (int i = 0; i < 6; i++) {
                t.input.pressKey(InputConstants.KEY_1 + i);
                T.check(ui.face() == faces[i] && !ui.allFaces(), "key " + (i + 1) + " selects face " + faces[i]);
                ui.swatch(8 + i, false);
                ui.button("Fill face");
            }

            T.check(ui.pixel(1, 7, 7) == 0xFFE23B3B && ui.pixel(0, 7, 7) == 0xFFF08A24 && ui.pixel(5, 7, 7) == 0xFF35B5C9, "each face has its own colour");
            context.waitTick();
            t.shot("hand-03-faces");

            // Several faces together.
            t.input.pressKey(InputConstants.KEY_1);
            t.input.holdShift();
            t.input.pressKey(InputConstants.KEY_1 + 2);
            ui.button("S");
            t.input.releaseShift();
            T.check(!ui.allFaces() && ui.pixel(2, 7, 7) == 0xFFF5D33A && ui.pixel(3, 7, 7) == 0xFF7BC43B, "shift adds the north and south faces to the top, and they keep what they have");
            ui.copyFace();
            T.check(ui.pixel(2, 7, 7) == 0xFFE23B3B && ui.pixel(3, 7, 7) == 0xFFE23B3B && ui.pixel(4, 7, 7) == 0xFF2E8B3A, "the button copies the top onto the other two");
            ui.swatch(14, false);
            ui.clickPixel(4, 4);
            T.check(ui.pixel(1, 4, 4) == BLUE && ui.pixel(2, 4, 4) == BLUE && ui.pixel(3, 4, 4) == BLUE && ui.pixel(0, 4, 4) != BLUE && ui.pixel(5, 4, 4) != BLUE, "and then they are painted together");
            t.shot("hand-03b-several-faces");

            for (int i = 0; i < 2; i++) {
                t.ctrl(InputConstants.KEY_Z);
            }

            T.check(ui.pixel(1, 4, 4) == RED && ui.pixel(2, 7, 7) == 0xFFF5D33A && ui.pixel(3, 7, 7) == 0xFF7BC43B, "all of that can be undone");
            t.input.pressKey(InputConstants.KEY_1 + 5);

            t.input.pressKey(InputConstants.KEY_A);
            T.check(ui.allFaces() && ui.pixel(1, 7, 7) == 0xFFE23B3B, "A selects all without copying");
            ui.copyFace();
            T.check(ui.pixel(1, 7, 7) == 0xFF35B5C9, "the button copies it to all others");
            t.ctrl(InputConstants.KEY_Z);
            T.check(ui.pixel(1, 7, 7) == 0xFFE23B3B, "which can be undone");

            double cubeX = ui.layout("prevX") + ui.layout("prevSize") / 2.0;
            double cubeY = ui.layout("prevY") + ui.layout("prevSize") / 2.0;
            // the preview is smaller in small windows
            double part = ui.layout("prevSize") / 100.0;
            t.move(cubeX, cubeY - 25 * part);
            context.waitTick();
            t.shot("hand-04-hover");
            t.click(cubeX, cubeY - 25 * part);
            T.check(ui.face() == 1, "clicking the top of the cube selects the top: " + ui.face());
            t.click(cubeX - 12 * part, cubeY + 15 * part);
            int frontFace = ui.face();
            T.check(frontFace == 3, "clicking the front selects the south face: " + frontFace);
            float yaw = ui.number("yaw");
            t.drag(cubeX, cubeY, cubeX + 45, cubeY, 5);
            T.check(Math.abs(ui.number("yaw") - yaw - 90) < 1, "dragging turns the cube by 90 degrees: " + yaw + " to " + ui.number("yaw"));
            T.check(ui.face() == frontFace, "turning does not select a face");
            t.shot("hand-05-turned");

            t.drag(ui.pickerX() + 40, ui.pickerY() + 40, ui.pickerX() + 75, ui.pickerY() - 20, 4);
            T.check(ui.number("val") == 1.0F && ui.number("sat") > 0.95F, "dragging out of the colour square stops at its edge");
            int hueY = ui.layout("hueY");
            t.drag(ui.pickerX() + 5, hueY + 4, ui.pickerX() + 38, hueY + 4, 3);
            T.check(Math.abs(ui.number("hue") - 0.5F) < 0.02F, "hue bar: " + ui.number("hue"));

            EditBox code = T.get(ui.screen, "hexField");
            t.click(code.getX() + 10, code.getY() + 7);
            t.ctrl(InputConstants.KEY_A);
            t.input.typeChars("#2f5fd0");
            context.waitTick();
            T.check(ui.color() == BLUE, "colour code: " + Integer.toHexString(ui.color()));
            t.input.pressKey(InputConstants.KEY_E);
            T.check(ui.tool().equals("BRUSH"), "keys go to the text field while it is in use");
            t.shot("hand-06-code");
            ui.clickPixel(0, 0);
            T.check(ui.pixel(ui.face(), 0, 0) == BLUE, "painting works right after typing");
            t.input.pressKey(InputConstants.KEY_B);

            t.input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(null);
            TestCompat.waitForPackets(context, world);
            T.check(serverPaintings(world) == 0, "closing the screen paints nothing");

            t.input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            context.waitForScreen(PaintScreen.class);
            T.check(t.client(c -> ClientCompat.screen().getTitle().getString()).equals("Paint"), "breaking another block opens it again");
            ui = new Ui(t);
            t.input.pressKey(InputConstants.KEY_T);
            t.shot("hand-08-trace");
            T.check(T.get(ui.screen, "reference") != null, "the original texture of a block can be traced");
            String name = ui.key();
            T.log("painting " + name);

            for (int i = 0; i < 6; i++) {
                t.input.pressKey(InputConstants.KEY_1 + i);
                ui.swatch(8 + i, false);
                ui.button("Fill face");
                T.check(ui.pixel(ui.face(), 7, 7) == ui.color(), "face " + ui.face() + " is filled with " + Integer.toHexString(ui.color()));
            }

            int top = ui.pixel(1, 7, 7);

            ui.button("Done");
            context.waitForScreen(null);
            TestCompat.waitForPackets(context, world);
            context.waitTicks(3);
            TestCompat.waitForChunks(context, world);
            T.check(serverPaintings(world) == 1, "the server has one painting");
            int[] painted = t.client(c -> com.paintedvoid.client.ClientPaints.get(net.minecraft.resources.Identifier.parse(name)));
            T.check(java.util.Arrays.stream(painted).filter(p -> p == top).count() == 256 && java.util.Arrays.stream(painted).noneMatch(p -> p == 0), "all six faces have arrived");
            t.shot("hand-09-painted");
            t.look(30, 35);
            context.waitTicks(2);
            t.shot("hand-10-painted");

            context.runOnClient(client -> client.player.connection.sendCommand("paintedvoid"));
            context.waitTicks(5);
            t.shot("hand-11-command");

            Path dir = world.getWorldSave().getSaveDirectory().resolve("paintedvoid");

            try (var files = Files.list(dir)) {
                T.log("files: " + files.map(p -> p.getFileName().toString()).toList() + " " + Files.readString(dir.resolve("painters.txt")).trim());
            } catch (java.io.IOException e) {
                throw new AssertionError(e);
            }
        }

        T.finish();
    }

    /** Whether paintings mix with the ones that are next to them in the texture. The floor is green, everything around it in the texture is magenta or empty. */
    public static void bleeding(ClientGameTestContext context) {
        T t = new T(context);
        t.input.resizeWindow(1600, 900);
        net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave save;

        try (TestSingleplayerContext world = TestCompat.world(context, c -> c.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE)).create()) {
            save = world.getWorldSave();
            world.getServer().runCommand(TestCompat.command("paintedvoid option draw_mobs false"));
        }

        context.runOnClient(client -> {
            client.options.renderDistance().set(12);
        });
        t.hud(false);

        for (boolean emptyNeighbours : new boolean[] {false, true}) {
            // Only the top is green, so the faces to the left and right of it in the texture are different too.
            Paint.write(save.getSaveDirectory(), Paint.all(key -> {
                boolean floor = key.getPath().equals("grass_block");
                int[] pixels = new int[com.paintedvoid.PaintKeys.pixels(key)];

                for (int i = 0; i < pixels.length; i++) {
                    pixels[i] = floor && i / 256 == 1 ? 0xFF00C800 : emptyNeighbours ? 0 : 0xFFFF00FF;
                }

                return pixels;
            }));

            for (int mipmaps : new int[] {4, 2, 0}) {
                for (String method : TestGame.textureFilterings()) {
                    context.runOnClient(client -> {
                        client.options.mipmapLevels().set(mipmaps);
                        TestGame.setTextureFiltering(client, method);
                    });
                    java.util.concurrent.CompletableFuture<Void> reload = context.computeOnClient(client -> client.reloadResourcePacks());
                    context.waitFor(client -> reload.isDone() && TestCompat.noOverlay(client), 1200);

                    try (TestSingleplayerContext world = save.open()) {
                        world.getServer().runCommand(TestCompat.command("time set noon"));
                        world.getServer().runCommand(TestCompat.command("tp @a 0.5 -60 0.5 30 4"));
                        t.waitForChunks(world);
                        context.waitTicks(60);
                        t.waitForChunks(world);
                        t.shot("bleed-" + (emptyNeighbours ? "empty" : "magenta") + "-mip" + mipmaps + "-" + method);
                    }
                }
            }
        }

        T.finish();
    }

    static int serverPaintings(TestSingleplayerContext world) {
        return world.getServer().computeOnServer(server -> T.<Integer>call(T.get(com.paintedvoid.PaintedVoid.class, "paintServer"), "count"));
    }
}
