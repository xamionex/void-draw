package com.paintedvoid.test;

import com.paintedvoid.client.compat.ClientCompat;
import com.paintedvoid.test.compat.Speed;
import com.paintedvoid.test.compat.TestCompat;
import com.paintedvoid.test.compat.TestGame;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import javax.imageio.ImageIO;

import com.mojang.blaze3d.platform.InputConstants;
import com.paintedvoid.client.OptionsScreen;
import com.paintedvoid.client.PaintScreen;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** The options for what unpainted blocks, mobs and items look like, and drawing one's own. */
public final class Looks {
    private Looks() {
    }

    private static final String[] ALL = {"INVISIBLE", "SKY", "SKY_NIGHT", "VOID", "END_PORTAL", "MISSING", "BORDER_BLUE", "BORDER_RED", "BORDER_GREEN", "CUSTOM_1"};
    private static final int RED = 0xFFE02020, YELLOW = 0xFFF0E020;

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void look(T t, String kind, String look) {
        t.context.runOnClient(c -> {
            Class<?> kinds = T.type("com.paintedvoid.client.Look$Kind"), looks = T.type("com.paintedvoid.client.Look");
            T.call(T.type("com.paintedvoid.client.PersonalOptions"), "setLook", Enum.valueOf((Class) kinds, kind), Enum.valueOf((Class) looks, look));
        });
    }

    static String chosen(T t, String kind) {
        return t.client(c -> {
            @SuppressWarnings({"unchecked", "rawtypes"})
            Object k = Enum.valueOf((Class) T.type("com.paintedvoid.client.Look$Kind"), kind);
            return T.call(T.type("com.paintedvoid.client.PersonalOptions"), "look", k).toString();
        });
    }

    /** The average color around a point given in percent of the screen. */
    private static int[] color(Path shot, double x, double y) {
        try {
            BufferedImage image = ImageIO.read(shot.toFile());
            int[] sum = new int[3];
            int cx = (int) (image.getWidth() * x / 100), cy = (int) (image.getHeight() * y / 100);

            for (int i = 0; i < 400; i++) {
                int p = image.getRGB(cx - 10 + i % 20, cy - 10 + i / 20);
                for (int c = 0; c < 3; c++) sum[c] += p >> 16 - 8 * c & 255;
            }

            return Arrays.stream(sum).map(s -> s / 400).toArray();
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static boolean fits(String look, int[] c) {
        int r = c[0], g = c[1], b = c[2];
        return switch (look) {
            case "INVISIBLE", "SKY" -> b > 180 && b > r;
            case "SKY_NIGHT" -> r < 45 && g < 45 && b < 60 && b >= r;
            case "VOID" -> r + g + b == 0;
            case "MISSING" -> g < 5 && Math.abs(r - b) < 5;
            case "END_PORTAL" -> r + g + b > 5 && r + g + b < 330 && g + b > r * 2;
            case "BORDER_BLUE" -> b > r * 2 && b > g;
            case "BORDER_RED" -> r > g * 2 && r > b * 2;
            case "BORDER_GREEN" -> g > r * 1.5 && g > b;
            default -> r > 60 && r > b * 2;
        };
    }

    /** Diagonal stripes, with a corner that shows which way up it is and a clear hole. */
    private static int[] drawing() {
        int[] px = new int[256];
        for (int i = 0; i < 256; i++) px[i] = i % 16 < 4 && i / 16 < 4 ? 0xFF2040E0 : (i % 16 + i / 16) / 2 % 2 == 0 ? RED : YELLOW;
        px[8 * 16 + 8] = px[8 * 16 + 9] = px[9 * 16 + 8] = px[9 * 16 + 9] = 0;
        return px;
    }

    /** With a shader pack for Iris, which has its own light and colors, so this mostly makes pictures. Needs SHADER_PACK and Iris in -Pmods. */
    public static void shaderPack(ClientGameTestContext context) {
        Speed.fast = false; // some shader packs get used to the light over a second or two
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);

        try (TestSingleplayerContext world = Features.defaultWorld(context)) {
            var server = world.getServer();
            context.runOnClient(c -> T.call(T.type("com.paintedvoid.client.CustomLooks"), "set", 1, drawing(), new byte[0]));

            for (String s : new String[] {"gamerule send_command_feedback false", "time set 3000", "gamerule spawn_mobs false", "gamerule advance_time false", "weather clear", "fill -9 -60 12 9 -53 12 bricks", "fill -7 -60 7 -6 -58 7 stone", "setblock -4 -60 7 oak_leaves[persistent=true]", "setblock -4 -59 7 oak_leaves[persistent=true]",
                    "setblock -3 -60 5 short_grass", "setblock -4 -60 5 oak_stairs", "setblock 3 -60 5 chest[facing=north]", "setblock 5 -60 5 player_head", "setblock 5 -60 7 glass", "setblock 6 -60 6 poppy", "fill 7 -61 3 9 -61 9 water",
                    "summon cow 0 -60 7 {NoAI:1b,Rotation:[90f,0f]}", "summon zombie 2.5 -60 7 {NoAI:1b,Rotation:[180f,0f],equipment:{chest:{id:diamond_chestplate},head:{id:iron_helmet},mainhand:{id:shield}}}",
                    "summon item 1 -60 4 {Item:{id:diamond_sword},NoGravity:1b,PickupDelay:32767,Age:-32768}", "summon sheep -1.8 -60 5 {NoAI:1b,Rotation:[180f,0f]}"}) {
                server.runCommand(TestCompat.command(s));
            }

            Paint.send(server, "minecraft:bricks", Paint.pattern("minecraft:bricks", (f, x, y) -> (x / 4 + y / 4) % 2 == 0 ? 0xFFB08040 : 0xFFE0C060));
            Paint.send(server, "minecraft:grass_block", Paint.pattern("minecraft:grass_block", (f, x, y) -> x == 0 || y == 0 ? 0 : 0xFF4C9A40));
            Paint.send(server, "minecraft:water", Paint.pattern("minecraft:water", (f, x, y) -> 0xB04C9BE8));
            server.runCommand(TestCompat.command("tp @a 0.5 -60 0 0 5"));
            server.runCommand(TestCompat.command("give @a diamond_sword"));
            server.runCommand(TestCompat.command("give @a stone"));
            server.runCommand(TestCompat.command("give @a diamond_sword[enchantments={sharpness:1}]"));
            context.waitTicks(30);
            Mobs.later(t);
            t.waitForChunks(world);
            context.waitTicks(40);
            shotWithoutPainter(t, "pack-start");

            for (String look : new String[] {"MISSING", "END_PORTAL", "INVISIBLE", "SKY", "SKY_NIGHT", "VOID", "BORDER_BLUE", "CUSTOM_1"}) {
                for (String kind : new String[] {"BLOCK", "ENTITY", "ITEM"}) look(t, kind, look);
                context.waitTicks(15);
                Path shot = shotWithoutPainter(t, "pack-" + look.toLowerCase());
                if (look.equals("VOID")) checkChest(shot);
            }

            look(t, "BLOCK", "MISSING");
            look(t, "ENTITY", "END_PORTAL");
            look(t, "ITEM", "BORDER_BLUE");
            Mobs.later(t);
            t.input.pressKey(InputConstants.KEY_2);
            context.waitTicks(15);
            shotWithoutPainter(t, "pack-default");
            server.runCommand(TestCompat.command("setblock 0 -60 4 stone"));
            look(t, "BLOCK", "INVISIBLE");
            context.waitTicks(15);
            shotWithoutPainter(t, "pack-invisible-in-front");
            server.runCommand(TestCompat.command("time set 18000"));
            look(t, "BLOCK", "MISSING");
            context.waitTicks(40);
            shotWithoutPainter(t, "pack-night");
            look(t, "BLOCK", "INVISIBLE");
            look(t, "ENTITY", "INVISIBLE");
            context.waitTicks(15);
            shotWithoutPainter(t, "pack-night-invisible");
            server.runCommand(TestCompat.command("time set 3000"));
            look(t, "BLOCK", "END_PORTAL");
            look(t, "ENTITY", "BORDER_BLUE");
            Mobs.later(t);
            t.input.pressKey(InputConstants.KEY_3);
            context.waitTicks(40);
            shotWithoutPainter(t, "pack-enchanted");
            context.runOnClient(c -> T.toggleFog(c, false));
            context.waitTicks(15);
            shotWithoutPainter(t, "pack-other-fog");

            for (boolean on : new boolean[] {false, true}) {
                context.runOnClient(c -> T.call(T.type("net.irisshaders.iris.Iris"), "toggleShaders", c, on));
                context.waitTicks(20);
                t.waitForChunks(world);
                context.waitTicks(40);
                shotWithoutPainter(t, "pack-turned-" + (on ? "on" : "off"));
            }

            for (int i = 0; i < 3; i++) {
                context.runOnClient(c -> T.call(T.type("net.irisshaders.iris.Iris"), "reload"));
                context.waitTicks(15);
            }

            shotWithoutPainter(t, "pack-reloaded");
            context.runOnClient(c -> c.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
            context.waitTicks(15);
            shotWithoutPainter(t, "pack-player");
        }

        T.finish();
    }

    /** Needs Iris. Up to 1.9.6, worlds could be completely black after another one was closed, with and without a shader pack. */
    public static void packWorlds(ClientGameTestContext context) {
        T t = new T(context);
        t.input.resizeWindow(1280, 720);

        for (int i = 1; i <= 3; i++) {
            t.hud(false);

            try (TestSingleplayerContext world = Features.defaultWorld(context)) {
                for (String s : new String[] {"paintedvoid option hide_unpainted_blocks false", "time set 6000", "gamerule spawn_mobs false", "tp @a 0.5 -60 0 0 30"}) {
                    world.getServer().runCommand(TestCompat.command(s));
                }

                t.waitForChunks(world);
                context.waitTicks(40);
                checkLight(context, "pack-world-" + i);
                // the same happens when a world closes, but what was drawn last and what comes next is up to chance then
                String wrong = t.client(c -> {
                    TestGame.selectLightTexture();
                    T.call(T.<Object>call(T.type("net.irisshaders.iris.Iris"), "getPipelineManager"), "destroyPipeline");
                    return TestGame.wrongTexturePlace();
                });
                T.check(wrong.isEmpty(), "the game knows which texture is selected: " + wrong);
                context.waitTicks(40);
                checkLight(context, "pack-world-" + i + "-again");
            }
        }

        t.hud(true);
        T.finish();
    }

    private static void checkLight(ClientGameTestContext context, String name) {
        double light = brightness(TestCompat.takeScreenshot(context, name));
        T.check(light > 40, name + " isn't black: " + light);
    }

    /** From 0 to 255. */
    private static double brightness(Path screenshot) {
        try {
            BufferedImage image = ImageIO.read(screenshot.toFile());
            int[] pixels = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
            return Arrays.stream(pixels).mapToDouble(p -> ((p >> 16 & 255) + (p >> 8 & 255) + (p & 255)) / 3.0).average().orElseThrow();
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    /** Skipped items ask again after a while, and with a shader pack that's not enough time for the whole test. */
    private static Path shotWithoutPainter(T t, String name) {
        Mobs.later(t);
        return t.shot(name);
    }

    /** Before 26.2, blocks like chests are drawn twice. If the pack doesn't put both at exactly the same depth, the sky shows instead of some of their sides. */
    private static void checkChest(Path screenshot) {
        long bright = T.count(screenshot, 22, 55, 7, 10, p -> Math.max(p >> 16 & 255, Math.max(p >> 8 & 255, p & 255)) >= 80);
        T.check(bright == 0, "the front of the chest is black, bright pixels: " + bright);
    }

    /** Only painted things have a glint. */
    public static void enchanted(ClientGameTestContext context) {
        T t = new T(context);
        t.input.resizeWindow(1280, 720);
        try (TestSingleplayerContext world = Features.defaultWorld(context)) {
            var server = world.getServer();
            String glint = "components:{\"minecraft:enchantment_glint_override\":1b}";
            for (String s : new String[] {"time set noon", "gamerule spawn_mobs false", "gamerule advance_time false", "weather clear", "fill -9 -60 8 9 -53 8 smooth_quartz",
                    "summon armor_stand 2.5 -60 5 {ShowArms:1b,Rotation:[180f,0f],equipment:{head:{id:iron_helmet,%1$s},chest:{id:diamond_chestplate,%1$s},legs:{id:iron_leggings,%1$s},mainhand:{id:trident,%1$s},offhand:{id:shield,%1$s}}}".formatted(glint)}) {
                server.runCommand(TestCompat.command(s));
            }
            String[] items = {"diamond_sword", "compass", "trident", "shield", "enchanted_golden_apple", "book", "torch", "stone"};
            for (int i = 0; i < items.length; i++) {
                server.runCommand(TestCompat.command("summon item_display " + (3 - i % 4 * 1.3) + " " + (-59.3 + i / 4 * 1.2) + " 6 {item:{id:" + items[i] + "," + glint + "},item_display:gui}"));
                server.runCommand(TestCompat.command("give @a " + items[i] + "[enchantment_glint_override=true]"));
            }
            Paint.send(server, "minecraft:smooth_quartz", Paint.pattern("minecraft:smooth_quartz", (f, x, y) -> 0xFFB08040));
            Paint.send(server, "minecraft:item/book", Paint.pattern("minecraft:item/book", (f, x, y) -> x < 3 ? 0 : 0xFF404040));
            server.runCommand(TestCompat.command("tp @a 0.8 -60 1 0 0"));
            context.waitTicks(30);
            Mobs.later(t);
            t.waitForChunks(world);
            for (String look : new String[] {"INVISIBLE", "VOID"}) {
                for (String kind : new String[] {"BLOCK", "ENTITY", "ITEM"}) look(t, kind, look);
                context.waitTicks(5);
                t.shot("enchanted-" + look.toLowerCase());
            }
        }
        T.finish();
    }

    public static void looks(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);

        try (TestSingleplayerContext world = Features.defaultWorld(context)) {
            var server = world.getServer();
            context.runOnClient(c -> T.call(T.type("com.paintedvoid.client.CustomLooks"), "set", 1, drawing(), new byte[0]));

            for (String s : new String[] {"time set noon", "gamerule spawn_mobs false", "gamerule advance_time false", "weather clear", "fill -9 -60 12 9 -53 12 bricks", "fill -7 -60 7 -6 -58 7 stone", "setblock -4 -60 7 oak_leaves[persistent=true]", "setblock -4 -59 7 oak_leaves[persistent=true]",
                    "setblock -3 -60 5 short_grass", "setblock -4 -60 5 oak_stairs", "setblock 3 -60 5 chest[facing=north]", "setblock 5 -60 5 player_head", "setblock 5 -60 7 glass", "setblock 6 -60 6 poppy",
                    "summon cow 0 -60 7 {NoAI:1b,Rotation:[90f,0f]}", "summon zombie 2.5 -60 7 {NoAI:1b,Rotation:[180f,0f],equipment:{chest:{id:diamond_chestplate},head:{id:iron_helmet},mainhand:{id:shield}}}",
                    "summon item 1 -60 4 {Item:{id:diamond_sword},NoGravity:1b,PickupDelay:32767,Age:-32768}", "summon pig 0.5 -60 11 {NoAI:1b,Rotation:[180f,0f]}"}) {
                server.runCommand(TestCompat.command(s));
            }

            Paint.send(server, "minecraft:bricks", Paint.pattern("minecraft:bricks", (f, x, y) -> (x / 4 + y / 4) % 2 == 0 ? 0xFFB08040 : 0xFFE0C060));
            // a painting with clear pixels
            Paint.send(server, "minecraft:grass_block", Paint.pattern("minecraft:grass_block", (f, x, y) -> x == 0 || y == 0 ? 0 : 0xFF4C9A40));
            server.runCommand(TestCompat.command("tp @a 0.5 -60 0 0 5"));

            for (String item : new String[] {"diamond_sword", "apple", "grass_block", "stone", "chest", "shield", "compass", "oak_door", "enchanted_golden_apple"}) {
                server.runCommand(TestCompat.command("give @a " + item));
            }

            context.waitTicks(30);
            Mobs.later(t);
            t.waitForChunks(world);
            t.hud(false);

            for (String look : ALL) {
                for (String kind : new String[] {"BLOCK", "ENTITY", "ITEM"}) look(t, kind, look);
                context.waitTicks(5);
                Path shot = TestCompat.takeScreenshot(context, "look-" + look.toLowerCase());
                int[] block = color(shot, 84, 35), cow = color(shot, 50, 50.5);
                T.check(fits(look, block), look + " blocks: " + Arrays.toString(block));
                T.check(fits(look, cow), look + " mobs: " + Arrays.toString(cow));
            }

            // every kind has its own, whatever is in front
            look(t, "BLOCK", "INVISIBLE");
            look(t, "ENTITY", "BORDER_RED");
            look(t, "ITEM", "VOID");
            server.runCommand(TestCompat.command("setblock 0 -60 4 stone"));
            context.waitTicks(10);
            Path mixed = TestCompat.takeScreenshot(context, "look-mixed-1");
            T.check(fits("INVISIBLE", color(mixed, 50, 60)), "a block that looks like the sky hides a mob: " + Arrays.toString(color(mixed, 50, 60)));
            look(t, "BLOCK", "BORDER_GREEN");
            look(t, "ENTITY", "INVISIBLE");
            server.runCommand(TestCompat.command("setblock 0 -60 4 air"));
            server.runCommand(TestCompat.command("setblock 0 -60 9 stone"));
            server.runCommand(TestCompat.command("setblock 0 -59 9 stone"));
            context.waitTicks(10);
            mixed = TestCompat.takeScreenshot(context, "look-mixed-2");
            T.check(fits("INVISIBLE", color(mixed, 50, 50.5)), "a mob that looks like the sky hides a block: " + Arrays.toString(color(mixed, 50, 52)));

            for (boolean fog : new boolean[] {true, false}) {
                context.runOnClient(c -> T.toggleFog(c, fog));
                look(t, "BLOCK", "END_PORTAL");
                look(t, "ENTITY", "SKY_NIGHT");
                context.waitTicks(5);
                t.shot("look-fog-" + fog);
            }

            // next to the real one
            look(t, "BLOCK", "END_PORTAL");
            server.runCommand(TestCompat.command("fill -2 -60 3 0 -58 3 stone"));
            server.runCommand(TestCompat.command("fill 1 -60 3 3 -58 3 end_gateway"));
            server.runCommand(TestCompat.command("paintedvoid option hide_unpainted_blocks false"));
            context.waitTicks(20);
            t.shot("look-portal-real");
            server.runCommand(TestCompat.command("paintedvoid option hide_unpainted_blocks true"));
            context.waitTicks(20);
            t.shot("look-portal-ours");
            server.runCommand(TestCompat.command("fill -2 -60 3 3 -58 3 air"));
            server.runCommand(TestCompat.command("effect give @a blindness infinite"));
            context.waitTicks(40);
            t.shot("look-blind");
            server.runCommand(TestCompat.command("effect clear @a"));
            look(t, "BLOCK", "CUSTOM_1");
            server.runCommand(TestCompat.command("tp @a 0.5 -56 0 0 60"));
            context.waitTicks(10);
            t.shot("look-custom-above");

            covered(t, world);
            context.setScreen(() -> new net.minecraft.client.gui.screens.inventory.InventoryScreen(net.minecraft.client.Minecraft.getInstance().player));
            context.waitTicks(3);

            for (String look : ALL) {
                look(t, "ITEM", look);
                context.waitTicks(3);
                t.shot("look-inventory-" + look.toLowerCase());
            }

            context.setScreen(() -> null);
            options(t);
        }

        context.runOnClient(c -> T.call(T.type("com.paintedvoid.client.PersonalOptions"), "load"));
        T.check(chosen(t, "BLOCK").equals("CUSTOM_2") && chosen(t, "ENTITY").equals("END_PORTAL"), "they're saved: " + chosen(t, "BLOCK") + " " + chosen(t, "ENTITY"));

        // without a world
        context.setScreen(() -> new OptionsScreen(new net.minecraft.client.gui.screens.TitleScreen()));
        context.waitTicks(3);
        press(t, "Draw Custom 2");
        T.check(t.client(c -> ClientCompat.screen()) instanceof PaintScreen, "drawing works without a world");
        t.shot("look-options-no-world");
        t.input.pressKey(InputConstants.KEY_ESCAPE);
        context.waitTick();
        T.check(t.client(c -> ClientCompat.screen()) instanceof OptionsScreen, "Esc goes back to the options");
        t.normalLooks();
        context.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
        T.finish();
    }

    /** The look must not show through a mob and a chest that are painted everywhere. */
    private static void covered(T t, TestSingleplayerContext world) {
        var server = world.getServer();
        Paint.send(server, "minecraft:grass_block", Paint.pattern("minecraft:grass_block", (f, x, y) -> 0xFF4C9A40));
        Paint.send(server, "minecraft:chest", Paint.pattern("minecraft:chest", (f, x, y) -> 0xFFF0E020));
        Readme.show(t.context, "cow", Readme.mob(t.context, "cow", (piece, side, u, v, x, y, w, h) -> 'W'));

        for (String s : new String[] {"summon cow -1 -60 -45 {NoAI:1b,Rotation:[30f,0f]}", "summon cow -4 -60 -60 {NoAI:1b,Rotation:[60f,0f]}", "setblock 1 -60 -45 chest[facing=south]", "setblock 4 -60 -58 chest[facing=south]", "tp @a 0 -59 -41 180 12"}) {
            server.runCommand(TestCompat.command(s));
        }

        t.context.waitTicks(20);
        t.waitForChunks(world);
        Path[] shots = new Path[2];

        for (int i = 0; i < 2; i++) {
            String look = i == 0 ? "INVISIBLE" : "BORDER_RED";
            look(t, "BLOCK", look);
            look(t, "ENTITY", look);
            t.context.waitTicks(5);
            shots[i] = TestCompat.takeScreenshot(t.context, "look-covered-" + look.toLowerCase());
        }

        try {
            BufferedImage sky = ImageIO.read(shots[0].toFile()), red = ImageIO.read(shots[1].toFile());
            int different = 0;

            for (int y = sky.getHeight() / 3; y < sky.getHeight(); y++) {
                for (int x = 0; x < sky.getWidth(); x++) {
                    int p = red.getRGB(x, y);
                    if (p != sky.getRGB(x, y) && (p >> 16 & 255) > (p >> 8 & 255) * 2) different++;
                }
            }

            T.check(different < 10, "nothing shows through paintings: " + different + " pixels");
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static void options(T t) {
        look(t, "BLOCK", "INVISIBLE");
        look(t, "ENTITY", "END_PORTAL");
        look(t, "ITEM", "VOID");
        t.context.setScreen(() -> new OptionsScreen(null));
        t.context.waitTicks(3);
        String block = "On Empty Texture for Block";
        T.check(find(t, "Draw Custom") == null, "nothing to draw at first");

        for (int i = 0; i < 9; i++) press(t, block);
        T.check(chosen(t, "BLOCK").equals("CUSTOM_1"), "clicking goes through all of them: " + chosen(t, "BLOCK"));
        T.check(find(t, "Draw Custom 1") != null, "Custom 1 has a button");
        press(t, block);
        T.check(find(t, "Draw Custom 1") == null && find(t, "Draw Custom 2") != null, "now it's the one for Custom 2");
        double[] option = find(t, block), draw = find(t, "Draw Custom 2");
        T.check(draw[1] > option[1] && draw[1] - option[1] < 30, "it's right below: " + option[1] + " " + draw[1]);
        t.shot("look-options");
        press(t, "Draw Custom 2");
        T.check(t.client(c -> ClientCompat.screen()) instanceof PaintScreen, "it opens the painter");
        Ui ui = new Ui(t);
        ui.clickPixel(3, 4);
        t.shot("look-drawing");
        press(t, "Done");
        T.check(t.client(c -> ClientCompat.screen()) instanceof OptionsScreen, "Done goes back to the options");
        int[] saved = t.client(c -> T.<int[]>call(T.type("com.paintedvoid.client.CustomLooks"), "get", 2));
        T.check(saved[4 * 16 + 3] != 0, "the drawing is there");
        // something to paint must not close it, but comes afterwards
        press(t, "Draw Custom 2");
        t.context.runOnClient(c -> c.player.connection.sendCommand("give @s emerald"));
        t.context.waitTicks(60);
        T.check(t.client(c -> ClientCompat.screen() instanceof PaintScreen p && p.testKey().getPath().equals("item/custom_2")), "a new item doesn't interrupt the drawing");
        t.input.pressKey(InputConstants.KEY_ESCAPE);
        t.context.waitTicks(20);
        T.check(t.client(c -> ClientCompat.screen()) instanceof OptionsScreen, "or the options");
        t.input.pressKey(InputConstants.KEY_ESCAPE);
        T.check(new Ui(t).key().equals("minecraft:item/emerald"), "it opens after them");
        t.input.pressKey(InputConstants.KEY_ESCAPE);
        T.check(Files.exists(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("paintedvoid/custom_2.png")), "and it's saved");
        t.context.setScreen(() -> null);
    }

    static double[] find(T t, String label) {
        return t.client(c -> {
            AbstractWidget w = widget(ClientCompat.screen(), label);
            return w == null ? null : new double[] {w.getX() + w.getWidth() / 2.0, w.getY() + w.getHeight() / 2.0};
        });
    }

    /** Scrolls to a button and clicks it. */
    static void press(T t, String label) {
        t.move(t.client(c -> ClientCompat.screen().width / 2.0), t.client(c -> ClientCompat.screen().height / 2.0));

        for (int i = 0; i < 40; i++) {
            double[] at = find(t, label);
            if (at == null) throw new AssertionError("no button " + label);
            double height = t.client(c -> (double) ClientCompat.screen().height);
            if (t.client(c -> ClientCompat.screen()) instanceof PaintScreen || at[1] > 45 && at[1] < height - 45) break;
            t.input.scroll(at[1] > 0 && at[1] < height / 2 ? 1 : -1);
            t.context.waitTick();
        }

        double[] at = find(t, label);
        t.click(at[0], at[1]);
    }

    private static AbstractWidget widget(ContainerEventHandler in, String label) {
        for (var child : in.children()) {
            if (child instanceof AbstractWidget w && w.getMessage().getString().startsWith(label)) return w;

            if (child instanceof ContainerEventHandler c) {
                AbstractWidget found = widget(c, label);
                if (found != null) return found;
            }
        }

        return null;
    }
}
