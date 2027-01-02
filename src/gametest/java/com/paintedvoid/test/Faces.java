package com.paintedvoid.test;

import com.paintedvoid.client.compat.ClientCompat;
import com.paintedvoid.client.PaintScreen;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.Button;
import net.minecraft.resources.Identifier;

/** Which faces are selected at first, and selecting several of them with Shift. */
public final class Faces {
    private Faces() {
    }

    private static Ui open(T t, String key) {
        t.context.runOnClient(c -> ClientCompat.open(new PaintScreen(Identifier.withDefaultNamespace(key), null)));
        return new Ui(t);
    }

    private static String selected(Ui ui) {
        boolean[] linked = T.get(ui.screen, "linked");
        StringBuilder names = new StringBuilder();

        for (int f = 0; f < 6; f++) {
            if (linked[f]) {
                names.append("BTNSWE".charAt(f));
            }
        }

        return names.toString();
    }

    private static void option(T t, boolean value) {
        t.context.runOnClient(c -> {
            try {
                var set = T.type("com.paintedvoid.client.PersonalOptions").getDeclaredMethod("setSeparateFaces", boolean.class);
                set.setAccessible(true);
                set.invoke(null, value);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
    }

    private static void onlySelected(T t, boolean value) {
        t.context.runOnClient(c -> T.call(T.type("com.paintedvoid.client.PersonalOptions"), "setOnlySelected", value));
    }

    public static void faces(ClientGameTestContext context) {
        T.finish();
        T t = new T(context);
        t.input.resizeWindow(1280, 720);

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            t.waitForChunks(world);
            String[][] expected = {{"stone", "BTNSWE"}, {"dirt", "BTNSWE"}, {"grass_block", "NSWE"}, {"oak_log", "NSWE"}, {"furnace", "SWE"},
                    {"sandstone", "NSWE"}, {"carved_pumpkin", "SWE"}, {"bookshelf", "NSWE"}, {"water", "BTNSWE"}, {"glass", "BTNSWE"}, {"chest", "SWE"}, {"crafting_table", "SE"}, {"observer", "WE"}};

            for (String[] block : expected) {
                Ui ui = open(t, block[0]);
                T.check(selected(ui).equals(block[1]), block[0] + " starts with " + selected(ui));
                T.check(((boolean[]) T.get(ui.screen, "linked"))[ui.face()], "and the canvas is one of them");
            }

            for (String block : new String[] {"oak_slab", "cactus", "dispenser", "farmland", "mushroom_stem", "white_carpet", "barrel", "loom"}) {
                T.log(block + " starts with " + selected(open(t, block)));
            }

            Ui log = open(t, "oak_log");
            log.clickPixel(3, 3);
            T.check(log.pixel(2, 3, 3) != 0 && log.pixel(5, 3, 3) != 0 && log.pixel(0, 3, 3) == 0 && log.pixel(1, 3, 3) == 0, "painting the sides leaves the top alone");
            context.waitTick();
            t.shot("faces-01-log");

            t.context.waitTick();
            Ui chest = open(t, "chest");
            context.waitTicks(3);
            t.shot("faces-05-chest");
            log = open(t, "oak_log");

            // the preview
            t.move(log.layout("prevX") + log.layout("prevSize") / 2.0, log.layout("prevY") + log.layout("prevSize") * 0.25);
            context.waitTicks(3);
            t.shot("faces-06-hover");
            double x = log.layout("prevX") + log.layout("prevSize") / 2.0, y = log.layout("prevY") + log.layout("prevSize") / 2.0, part = log.layout("prevSize") / 100.0;
            t.click(x, y - 25 * part);
            T.check(selected(log).equals("T"), "a click on the preview selects only the top: " + selected(log));
            t.input.holdShift();
            t.click(x - 12 * part, y + 15 * part);
            T.check(selected(log).equals("TS"), "Shift adds the south face: " + selected(log));
            t.click(x + 30 * part, y + 10 * part);
            T.check(selected(log).length() == 3, "and a third one: " + selected(log));
            context.waitTicks(3);
            t.shot("faces-02-preview");
            t.click(x - 12 * part, y + 15 * part);
            T.check(selected(log).length() == 2 && !selected(log).contains("S"), "again takes it out: " + selected(log));
            Button tab = ((Button[]) T.get(log.screen, "tabs"))[1];
            t.click(tab.getX() + 5, tab.getY() + 5);
            T.check(selected(log).length() == 3 && selected(log).startsWith("BT"), "tabs work the same way: " + selected(log));
            context.waitTicks(20);
            t.shot("faces-03-tab");
            t.input.releaseShift();

            // in 3D
            t.view3d(true);

            for (String block : new String[] {"stone", "furnace", "chest", "oak_stairs", "enchanting_table"}) {
                open(t, block);
                context.waitTicks(3);
                t.shot("faces-3d-" + block);
            }

            for (String block : new String[] {"oak_log", "chest"}) {
                Ui solid = open(t, block);
                double middleX = solid.layout("viewX") + solid.layout("viewSize") / 2.0, middleY = solid.layout("viewY") + solid.layout("viewSize") / 2.0, size = solid.layout("viewSize");
                T.check(solid.screen.isShape(), block + " opens in 3D");
                String before = selected(solid);
                t.click(middleX + size * 0.12, middleY + size * 0.1);
                int[] painted = new int[6];

                for (int i = 0; i < 6 * 256; i++) {
                    painted[i / 256] += solid.pixels()[i] != 0 ? 1 : 0;
                }

                T.check(java.util.Arrays.equals(painted, block.equals("chest") ? new int[] {0, 0, 0, 1, 1, 1} : new int[] {0, 0, 1, 1, 1, 1}), "a click on a side paints the chosen ones: " + java.util.Arrays.toString(painted));
                int[] protectedTop = solid.pixels();
                t.click(middleX, middleY - size * 0.25);
                context.waitTick();
                t.shot("faces-3d-protected-" + block);
                T.check(java.util.Arrays.equals(protectedTop, solid.pixels()), "the top is protected");
                onlySelected(t, false);
                t.click(middleX, middleY - size * 0.25);
                onlySelected(t, true);
                int top = 0;

                for (int i = 0; i < 6 * 256; i++) {
                    top += solid.pixels()[i] != 0 ? i / 256 == 1 ? 100 : 1 : 0;
                }

                T.check(top == 100 + before.length() && selected(solid).equals(before), "and one on the top only the top: " + top);
                context.waitTick();
                t.shot("faces-3d-painted-" + block);
                int[] both = solid.pixels();
                t.input.holdShift();
                t.click(middleX, middleY - size * 0.25);
                t.input.releaseShift();
                T.check(selected(solid).equals("T" + before), "Shift adds the top: " + selected(solid));
                T.check(java.util.Arrays.equals(both, solid.pixels()), "that doesn't change it");
                solid.button("Deselect");
                T.check(selected(solid).isEmpty(), "Deselect");
                t.click(middleX + size * 0.2, middleY + size * 0.1);
                int[] alone = solid.pixels();
                int different = 0;
                for (int f = 0; f < 6; f++) if (!java.util.Arrays.equals(alone, f * 256, f * 256 + 256, both, f * 256, f * 256 + 256)) different++;
                T.check(different == 1, "without a selection, only the face under the mouse changes: " + different);
                t.shot("faces-3d-deselected-" + block);
                t.ctrl(com.mojang.blaze3d.platform.InputConstants.KEY_Z);
                t.input.pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_1);
                T.check(solid.face() == 1 && selected(solid).equals("T"), "a key selects one again");
                net.minecraft.client.gui.components.Button copy = T.get(solid.screen, "copyBtn"), all = T.get(solid.screen, "allBtn");
                T.check(!copy.active, "there's nothing to copy to with only one face");
                t.move(copy.getX() + 10, copy.getY() + 5);
                context.waitTicks(3);
                t.shot("faces-copy-tooltip-" + block);
                t.move(all.getX() + 10, all.getY() + 5);
                context.waitTicks(3);
                t.shot("faces-all-tooltip-" + block);
                t.input.pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_A);
                T.check(solid.allFaces() && java.util.Arrays.equals(both, solid.pixels()), "selecting all faces doesn't copy anything");
                t.shot("faces-3d-all-" + block);
                solid.copyFace();
                int[] copied = solid.pixels();
                boolean same = true;
                for (int i = 0; i < copied.length; i++) same &= copied[i] == both[256 + i % 256];
                T.check(same, "the button does");
                t.ctrl(com.mojang.blaze3d.platform.InputConstants.KEY_Z);
                T.check(java.util.Arrays.equals(both, solid.pixels()), "undo works for that");
                solid.button("3D view: ON");
                T.check(!solid.screen.isShape() && java.util.Arrays.equals(both, solid.pixels()), "the button switches to the canvas, and nothing is lost");
                t.input.pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_V);
                T.check(solid.screen.isShape() && java.util.Arrays.equals(both, solid.pixels()), "V goes back");
                t.input.pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_2);
                T.check(selected(solid).equals("B") && solid.number("sPitch") < 0, "choosing the bottom turns it around");
                solid.button("Fill face");
                T.check(java.util.Arrays.stream(solid.pixels()).limit(256).allMatch(p -> p != 0) && solid.pixel(1, 0, 0) == 0, "and fill is only for the bottom");
                t.input.pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_1 + 5);
                t.input.pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_F);
                t.click(middleX, middleY + size * 0.05);
                t.input.pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_B);
                t.move(middleX, middleY + size * 0.05);
                context.waitTicks(2);
                t.ctrl(com.mojang.blaze3d.platform.InputConstants.KEY_C);
                T.check((int) T.get(T.get(PaintScreen.class, "clipboard"), "h") == 16, "a whole face is copied");
                t.ctrl(com.mojang.blaze3d.platform.InputConstants.KEY_V);
                context.waitTick();
                t.shot("faces-3d-paste-" + block);
                t.input.pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
            }

            T.check(open(t, "poppy").screen.isShape() == false, "flowers start on their canvas");
            new Ui(t).button("3D view: off");
            context.waitTicks(3);
            t.shot("faces-3d-poppy");
            t.view3d(false);

            // a painting with a top of its own
            context.runOnClient(c -> {
                int[] painting = new int[6 * 256];
                java.util.Arrays.fill(painting, 0xFF808080);
                java.util.Arrays.fill(painting, 256, 512, 0xFF00FF00);
                com.paintedvoid.client.ClientPaints.accept(Identifier.withDefaultNamespace("stone"), 0, painting, "Someone");
            });
            Ui stone = open(t, "stone");
            T.check(selected(stone).equals("BNSWE"), "a face that was painted differently isn't selected either: " + selected(stone));

            try {
                option(t, false);
                T.check(selected(open(t, "oak_log")).equals("BTNSWE"), "the option turns it off");
            } finally {
                option(t, true);
            }

            context.runOnClient(c -> ClientCompat.open(new com.paintedvoid.client.OptionsScreen(null)));
            context.waitTicks(3);
            t.shot("faces-04-options");
            context.runOnClient(c -> ClientCompat.open(null));
        }

        T.finish();
    }
}
