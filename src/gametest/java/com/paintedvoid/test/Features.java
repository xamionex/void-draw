package com.paintedvoid.test;

import com.paintedvoid.client.compat.Images;
import com.paintedvoid.test.mixin.HudAccessor;
import com.paintedvoid.client.compat.ClientCompat;
import com.paintedvoid.test.compat.Speed;
import com.paintedvoid.test.compat.TestCompat;
import com.paintedvoid.test.compat.TestGame;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.paintedvoid.client.ClientPaints;
import com.paintedvoid.client.PaintScreen;

import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.resources.Identifier;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;

public class Features {
    /** A world without the option to draw mobs, because looking at one that walks by would open the painter in the middle of a test. */
    static TestSingleplayerContext creativeWorld(ClientGameTestContext context) {
        TestSingleplayerContext world = defaultWorld(context);
        world.getServer().runCommand(TestCompat.command("paintedvoid option draw_mobs false"));
        TestCompat.waitForPackets(context, world);
        return world;
    }

    static TestSingleplayerContext defaultWorld(ClientGameTestContext context) {
        return TestCompat.world(context, c -> c.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE)).create();
    }

    /** The share of pixels in a part of the screen that are different, for parts given in percent. */
    private static double difference(Path a, Path b, int x0, int y0, int x1, int y1) {
        try (NativeImage first = NativeImage.read(Files.newInputStream(a)); NativeImage second = NativeImage.read(Files.newInputStream(b))) {
            int different = 0;
            int all = 0;

            for (int y = first.getHeight() * y0 / 100; y < first.getHeight() * y1 / 100; y++) {
                for (int x = first.getWidth() * x0 / 100; x < first.getWidth() * x1 / 100; x++) {
                    all++;
                    int p = Images.get(first, x, y);
                    int q = Images.get(second, x, y);
                    different += Math.abs((p >> 16 & 255) - (q >> 16 & 255)) > 4 || Math.abs((p >> 8 & 255) - (q >> 8 & 255)) > 4 || Math.abs((p & 255) - (q & 255)) > 4 ? 1 : 0;
                }
            }

            return (double) different / all;
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static void reload(ClientGameTestContext context) {
        long start = System.nanoTime();
        CompletableFuture<Void> reload = context.computeOnClient(client -> client.reloadResourcePacks());
        context.waitFor(client -> reload.isDone() && TestCompat.noOverlay(client), 1200);
        T.log("reload took " + (System.nanoTime() - start) / 1000000 + " ms");
        context.waitTicks(5);
    }

    /** Removes everything from the screen that is random or only there for a moment. */
    private static void quiet(ClientGameTestContext context) {
        context.runOnClient(client -> {
            TestGame.fewParticles(client);
            TestCompat.hud(client).getChat().clearMessages(true);
        });
        context.waitTicks(140);
        context.runOnClient(client -> TestCompat.clearToasts(client));
        context.waitTicks(3);
    }

    /** Painted liquids drift along all the time. This puts them back to where they start, for the next four ticks. */
    private static void resetLiquids(ClientGameTestContext context) {
        context.runOnClient(client -> T.set(ClientPaints.class, "ticks", 959));
        context.waitTick();
    }

    private static Identifier id(String path) {
        return Identifier.withDefaultNamespace(path);
    }

    public static void itemsAndLiquids(ClientGameTestContext context) {
        History.scale(context, 0, 1280, 720); // other tests can leave another one behind
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);
        TestWorldSave save;
        Path before;

        try (TestSingleplayerContext world = creativeWorld(context)) {
            save = world.getWorldSave();
            t.waitForChunks(world);
            String names = t.client(c -> java.util.stream.Stream.of("potion", "splash_potion", "tipped_arrow", "stick")
                    .map(item -> com.paintedvoid.PaintKeys.displayName(id("item/" + item)).getString())
                    .collect(java.util.stream.Collectors.joining(", ")));
            T.check(names.equals("Potion, Splash Potion, Tipped Arrow, Stick"), "names of items: " + names);
            world.getServer().runCommand(TestCompat.command("time set noon"));
            world.getServer().runCommand(TestCompat.command("give @a stick"));
            Ui ui = new Ui(t);
            T.check(ui.key().equals("minecraft:item/stick"), "picking up a stick opens " + ui.key());
            T.check(t.client(c -> T.<Object>get(ui.screen, "allBtn")) == null, "items have no faces");
            t.input.pressKey(InputConstants.KEY_T);
            t.input.pressKey(InputConstants.KEY_1 + 3);
            T.check(ui.face() == 0, "face keys do nothing for items");
            int[] reference = T.get(ui.screen, "reference");
            T.check(reference != null && reference.length == 256 && java.util.Arrays.stream(reference).filter(p -> p >>> 24 == 255).count() == 37, "the original texture of an item can be traced");
            t.shot("item-01-trace");
            // Paint over the original stick in red.
            ui.swatch(8, false);

            for (int i = 0; i < 256; i++) {
                if (reference[i] >>> 24 != 0) {
                    ui.clickPixel(i % 16, i / 16);
                }
            }

            t.input.pressKey(InputConstants.KEY_T);
            t.shot("item-02-painted");
            ui.finish();
            context.waitForScreen(null);
            context.waitTicks(5);
            t.shot("item-03-hotbar");

            world.getServer().runCommand(TestCompat.command("give @a water_bucket"));
            Ui water = new Ui(t);
            T.check(water.key().equals("minecraft:water"), "a water bucket opens " + water.key() + " first");
            T.check(water.color() >>> 24 == 153, "water starts at 60% opacity: " + (water.color() >>> 24));
            water.button("Fill all");
            int opacityY = water.layout("alphaY");
            t.drag(water.pickerX() + 30, opacityY + 4, water.pickerX() + 60, opacityY + 4, 3);
            int opacity = water.color() >>> 24;
            T.check(opacity > 190 && opacity < 215, "dragging the opacity bar: " + opacity);
            water.swatch(14, false);
            int blue = opacity << 24 | 0x2F5FD0;
            T.check(water.color() == blue, "the palette keeps the opacity: " + Integer.toHexString(water.color()));
            water.dragPixels(0, 4, 15, 4);
            water.dragPixels(4, 0, 4, 15);
            T.check(water.pixel(0, 0, 4) == blue && water.pixel(0, 0, 0) >>> 24 == 153, "opacity of pixels");
            water.swatch(8, false);
            water.swatch(0, true);
            T.check(water.color() == blue, "recent colours keep the opacity: " + Integer.toHexString(water.color()));
            water.rightClickPixel(0, 0);
            T.check(water.color() >>> 24 == 153, "right click takes over the opacity of a pixel: " + (water.color() >>> 24));
            t.input.pressKey(InputConstants.KEY_Q);
            water.clickPixel(0, 4);
            T.check(water.color() == blue && water.tool().equals("BRUSH"), "so does the picker: " + Integer.toHexString(water.color()));
            t.shot("item-04-water");
            water.finish();
            context.waitFor(client -> ClientCompat.screen() instanceof PaintScreen next && next != water.screen);
            Ui bucket = new Ui(t);
            T.check(bucket.key().equals("minecraft:item/water_bucket"), "then the bucket: " + bucket.key());
            bucket.button("Later");
            context.waitForScreen(null);
            context.waitTicks(45);
            T.check(t.client(c -> ClientCompat.screen() == null), "Later keeps the screen closed for a while");

            world.getServer().runCommand(TestCompat.command("fill 2 -61 2 8 -63 8 water"));
            world.getServer().runCommand(TestCompat.command("setblock 5 -64 5 sea_lantern"));
            world.getServer().runCommand(TestCompat.command("tp @a 0.5 -57 -4 0 35"));
            t.waitForChunks(world);
            t.shot("item-05-water");
            quiet(context);
            resetLiquids(context);
            before = TestCompat.takeScreenshot(context, "item-06-before-reload");
            reload(context);
            t.waitForChunks(world);
            quiet(context);
            resetLiquids(context);
            Path after = TestCompat.takeScreenshot(context, "item-07-after-reload");
            double changed = difference(before, after, 0, 0, 100, 100);
            T.check(changed < 0.002, "reloading resources changes nothing: " + changed);
        }

        try (TestSingleplayerContext world = save.open()) {
            t.waitForChunks(world);

            // The bucket is still in the inventory, and joining again ends the pause.
            T.check(new Ui(t).key().equals("minecraft:item/water_bucket"), "asks for the bucket again after joining");
            t.input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(null);
            quiet(context);
            resetLiquids(context);
            Path after = TestCompat.takeScreenshot(context, "item-08-rejoined");
            double changed = difference(before, after, 0, 0, 100, 100);
            T.check(changed < 0.002, "leaving and joining changes nothing: " + changed);
        }

        try (TestSingleplayerContext world = creativeWorld(context)) {
            world.getServer().runCommand(TestCompat.command("time set noon"));
            world.getServer().runCommand(TestCompat.command("give @a stick"));
            Ui ui = new Ui(t);
            t.input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitForScreen(null);
            t.waitForChunks(world);
            T.check(t.client(c -> ClientPaints.get(id("item/stick")) == null), "a new world does not have the paintings of the previous one");
            Path unpainted = TestCompat.takeScreenshot(context, "item-09-second-world");
            Paint.send(world.getServer(), "minecraft:item/stick", Paint.pattern("minecraft:item/stick", (face, x, y) -> x == y ? 0xFF2F5FD0 : 0));
            TestCompat.waitForPackets(context, world);
            context.waitTicks(3);
            Path painted = TestCompat.takeScreenshot(context, "item-10-second-world-painted");
            double changed = difference(unpainted, painted, 28, 90, 34, 100);
            // the black stick covers 36 pixels that the painting doesn't
            T.check(Math.round(changed * 77 * 72) == (16 + 36) * 9, "the painting takes the place of the black stick: " + changed * 77 * 72 + " pixels");
            Paint.send(world.getServer(), "minecraft:item/stick", Paint.pattern("minecraft:item/stick", (face, x, y) -> x == 15 - y ? 0xFFF5D33A : 0));
            TestCompat.waitForPackets(context, world);
            context.waitTicks(3);
            Path repainted = TestCompat.takeScreenshot(context, "item-11-second-world-other");
            T.check(Math.round(difference(painted, repainted, 28, 90, 34, 100) * 77 * 72) == 2 * 16 * 9, "the icon follows the painting: " + difference(painted, repainted, 28, 90, 34, 100) * 77 * 72 + " pixels");
        }

        T.finish();
    }

    private static void commands(TestSingleplayerContext world, String... commands) {
        for (String command : commands) {
            world.getServer().runCommand(TestCompat.command(command));
        }
    }

    private static void look(T t, TestSingleplayerContext world, String place) {
        commands(world, "tp @a " + place);
        t.waitForChunks(world);
    }

    /** Unpainted blocks have to look exactly like the sky behind them. This compares a world without any blocks to one that is full of them, at different times and with every setting that changes how the sky is drawn. */
    public static void sky(ClientGameTestContext context) {
        T t = new T(context);
        t.input.resizeWindow(1280, 720);
        String[] times = {"noon", "12900", "midnight", "23100"};
        float[] pitches = {-20, 30};
        java.util.Map<String, Path> empty = new java.util.LinkedHashMap<>();

        try (TestSingleplayerContext world = TestCompat.world(context, c -> {
            Scenes.preset(c, net.minecraft.world.level.levelgen.presets.WorldPresets.FLAT);
            c.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
            var settings = c.getSettings().worldgenLoadContext().lookupOrThrow(net.minecraft.core.registries.Registries.FLAT_LEVEL_GENERATOR_PRESET)
                    .getOrThrow(net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorPresets.THE_VOID).value().settings();
            c.updateDimensions((registries, dimensions) -> dimensions.replaceOverworldGenerator(registries, new net.minecraft.world.level.levelgen.FlatLevelSource(settings)));
        }).create()) {
            t.hud(false);
            context.runOnClient(client -> client.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF));
            commands(world, "gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false", "gamerule random_tick_speed 0", "gamerule block_drops false", "gamerule max_block_modifications 1000000", "gamemode spectator @a");
            look(t, world, "1000.5 100 1000.5 -90 0");

            for (boolean blocks : new boolean[] {false, true}) {
                if (blocks) {
                    commands(world, "fill 970 90 970 1040 90 1030 stone", "fill 1012 91 980 1012 140 1020 grass_block", "fill 1011 91 980 1011 104 1020 oak_leaves[persistent=true]");
                    String[] row = {"oak_stairs", "stone_slab", "glass", "ice", "blue_stained_glass", "furnace", "oak_fence", "chest", "oak_sign{front_text:{messages:[\"Test\",\"Test\",\"Test\",\"Test\"]}}",
                            "white_banner", "rail", "poppy", "snow", "slime_block", "red_bed", "skeleton_skull", "bell", "enchanting_table", "cactus", "cobweb", "shulker_box", "decorated_pot", "copper_golem_statue",
                            "spawner", "dirt_path", "hopper", "lectern", "water", "oak_door", "white_carpet"};

                    for (int i = 0; i < row.length; i++) {
                        commands(world, "setblock " + (1005 + i % 3) + " 91 " + (986 + i) + " " + row[i]);
                    }

                    commands(world, "summon cow 1016 100 1000 {NoAI:1b,NoGravity:1b,Silent:1b}");
                    context.waitTicks(20);
                    t.waitForChunks(world);
                    context.waitTicks(40);
                }

                for (String time : times) {
                    commands(world, "time set " + time);
                    TestCompat.waitForPackets(context, world);

                    for (int settings = 0; settings < 4; settings++) {
                        boolean fog = settings % 2 == 1;
                        boolean transparency = settings / 2 == 1;
                        context.runOnClient(client -> {
                            T.toggleFog(client, fog);
                            TestGame.setImprovedTransparency(client, transparency);
                        });

                        for (float pitch : pitches) {
                            t.look(-90, pitch);
                            context.waitTicks(3);
                            String name = time + (fog ? "-fog" : "") + (transparency ? "-transparency" : "") + (pitch < 0 ? "-up" : "-down");
                            Path shot = TestCompat.takeScreenshot(context, "sky-" + name + (blocks ? "-blocks" : "-empty"));

                            if (blocks) {
                                double changed = difference(empty.get(name), shot, 0, 0, 100, 100);
                                T.check(changed < 0.00002, "unpainted blocks look like the sky, " + name + ": " + changed);
                            } else {
                                empty.put(name, shot);
                            }
                        }
                    }
                }
            }

            // To be sure that the camera really points at the blocks.
            Path sky = TestCompat.takeScreenshot(context, "sky-not-painted");
            Paint.send(world.getServer(), "minecraft:stone", Paint.pattern("minecraft:stone", (face, x, y) -> 0xFF4AB347));
            context.waitTicks(3);
            t.waitForChunks(world);
            double changed = difference(sky, TestCompat.takeScreenshot(context, "sky-painted"), 0, 0, 100, 100);
            T.check(changed > 0.2, "and painted ones do not: " + changed);
            context.runOnClient(client -> client.options.cloudStatus().set(net.minecraft.client.CloudStatus.FANCY));
        }

        T.finish();
    }

    public static void rendering(ClientGameTestContext context) {
        T t = new T(context);
        t.input.resizeWindow(1280, 720);
        TestWorldSave save;

        try (TestSingleplayerContext world = creativeWorld(context)) {
            save = world.getWorldSave();
        }

        java.util.Map<Identifier, int[]> paintings = Paint.originals(context);
        int[] stone = paintings.get(id("stone"));

        for (String unpainted : new String[] {"stone", "water", "lava", "gold_block", "moving_piston"}) {
            paintings.remove(id(unpainted));
        }

        paintings.put(id("oak_leaves"), Paint.pattern("minecraft:oak_leaves", (face, x, y) -> (x / 4 + y / 4) % 2 == 0 ? 0xFF3FA34D : 0));
        Paint.write(save.getSaveDirectory(), paintings);

        try (TestSingleplayerContext world = save.open()) {
            t.hud(false);

            // Things behind unpainted blocks.
            commands(world, "time set noon", "gamerule advance_time false", "gamerule spawn_mobs false", "fill 2 -60 3 8 -56 7 stone hollow");
            look(t, world, "2.5 -60 -4 0 0");
            context.waitTicks(40);
            t.waitForChunks(world);
            Path box = TestCompat.takeScreenshot(context, "render-01-empty-box");
            commands(world, "summon husk 5.5 -59 5.5 {NoAI:1b,Silent:1b,Rotation:[180f,0f]}", "setblock 3 -59 5 diamond_block", "setblock 7 -59 5 chest[facing=north]", "setblock 4 -59 6 skeleton_skull");
            context.waitTicks(40);
            t.waitForChunks(world);
            double changed = difference(box, TestCompat.takeScreenshot(context, "render-02-full-box"), 0, 0, 100, 100);
            T.check(changed < 0.0005, "a mob, a block and block entities behind unpainted stone are hidden: " + changed);
            commands(world, "fill 3 -59 3 7 -58 3 air");
            context.waitTicks(40);
            t.waitForChunks(world);
            Path open = TestCompat.takeScreenshot(context, "render-03-open-box");
            T.check(difference(box, open, 34, 40, 48, 55) > 0.05, "they are visible through a hole: " + difference(box, open, 34, 40, 48, 55));
            commands(world, "fill 3 -59 3 7 -58 3 stone", "effect give @e[type=husk] glowing infinite");
            context.waitTicks(10);
            t.shot("render-04-glowing");
            commands(world, "effect clear @e[type=husk]");
            Paint.send(world.getServer(), "minecraft:stone", stone);
            context.waitTicks(3);
            t.waitForChunks(world);
            t.shot("render-05-stone-painted");

            // Liquids.
            look(t, world, "27.5 -55 -4 0 40");
            commands(world, "fill 20 -61 2 26 -63 8 water", "fill 28 -61 2 34 -63 8 lava");
            context.waitTicks(3);
            t.waitForChunks(world);
            t.shot("render-06-liquids-unpainted");
            Paint.send(world.getServer(), "minecraft:water", Paint.pattern("minecraft:water", (face, x, y) -> x == 0 || y == 0 ? 0xFF1F3F9F : 0x803F7FFF));
            Paint.send(world.getServer(), "minecraft:lava", Paint.pattern("minecraft:lava", (face, x, y) -> (x / 4 + y / 4) % 2 == 0 ? 0xFFFF7F1F : 0));
            context.waitTicks(3);
            t.waitForChunks(world);
            t.shot("render-07-liquids-painted");

            // Leaves with every graphics setting.
            look(t, world, "42.5 -58 -3 0 10");
            commands(world, "fill 40 -60 4 44 -56 8 oak_leaves[persistent=true]");
            context.waitTicks(3);
            t.waitForChunks(world);
            Path cutout = TestCompat.takeScreenshot(context, "render-08-leaves-cutout");
            context.runOnClient(client -> TestGame.setCutoutLeaves(client, false));
            context.waitTicks(3);
            t.waitForChunks(world);
            Path fast = TestCompat.takeScreenshot(context, "render-09-leaves-fast");
            context.runOnClient(client -> TestGame.setCutoutLeaves(client, true));
            changed = difference(cutout, fast, 36, 5, 64, 50);
            // MoreCulling always leaves out the faces between leaves with this setting.
            boolean moreCulling = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("moreculling");
            T.check(moreCulling || changed < 0.01, "leaves look the same with every graphics setting: " + changed + (moreCulling ? ", ignored because of MoreCulling" : ""));

            // Particles and cracks, on painted blocks, unpainted blocks and blocks with erased pixels.
            look(t, world, "53.5 -59 -1 0 5");
            commands(world, "setblock 51 -60 5 diamond_block", "setblock 53 -60 5 gold_block", "setblock 55 -60 5 oak_leaves[persistent=true]");
            context.waitTicks(3);
            t.waitForChunks(world);
            commands(world, "tick freeze");
            context.waitTicks(3);
            Path whole = TestCompat.takeScreenshot(context, "render-10-whole");
            context.runOnClient(client -> {
                for (int x = 51; x <= 55; x += 2) {
                    client.level.destroyBlockProgress(100 + x, new net.minecraft.core.BlockPos(x, -60, 5), 6);
                }
            });
            context.waitTicks(3);
            Path cracked = TestCompat.takeScreenshot(context, "render-11-cracks");
            T.log("cracks on a painted, an unpainted and a see-through block: " + difference(whole, cracked, 60, 50, 68, 65) + ", " + difference(whole, cracked, 46, 50, 54, 65) + ", " + difference(whole, cracked, 32, 50, 40, 65));
            T.check(difference(whole, cracked, 46, 50, 54, 65) > 0.05, "cracks show on unpainted blocks");
            context.runOnClient(client -> {
                for (int x = 51; x <= 55; x += 2) {
                    net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(x, -60, 5);
                    client.level.addDestroyBlockEffect(pos.above(2), client.level.getBlockState(pos));
                }
            });
            commands(world, "tick step 1");
            context.waitTicks(10);
            t.shot("render-12-particles");

            // Pistons that push a painted and an unpainted block.
            look(t, world, "63.5 -58 -1 0 5");
            commands(world, "setblock 62 -60 5 piston[facing=up]", "setblock 62 -59 5 diamond_block", "setblock 62 -60 6 redstone_block",
                    "setblock 65 -60 5 piston[facing=up]", "setblock 65 -59 5 gold_block", "setblock 65 -60 6 redstone_block", "tick step 2");
            context.waitTicks(10);
            T.log("blocks above the pistons: " + t.client(c -> c.level.getBlockState(new net.minecraft.core.BlockPos(62, -58, 5)) + ", " + c.level.getBlockState(new net.minecraft.core.BlockPos(65, -58, 5))));
            Path moving = TestCompat.takeScreenshot(context, "render-13-pistons-moving");
            commands(world, "setblock 62 -58 5 air", "setblock 65 -58 5 air");
            context.waitTicks(10);
            t.waitForChunks(world);
            Path gone = TestCompat.takeScreenshot(context, "render-14-pushed-blocks-removed");
            T.check(difference(moving, gone, 50, 0, 70, 50) > 0.05, "a painted block is visible while a piston pushes it: " + difference(moving, gone, 50, 0, 70, 50));
            T.check(difference(moving, gone, 30, 0, 45, 50) < 0.0005, "an unpainted one is not: " + difference(moving, gone, 30, 0, 45, 50));
            commands(world, "tick unfreeze");
            context.waitTicks(10);
        }

        // The texture still has the liquids of the world before, but nobody has painted them in this one.
        try (TestSingleplayerContext world = creativeWorld(context)) {
            t.hud(false);
            commands(world, "time set noon", "gamerule advance_time false", "gamerule spawn_mobs false");
            look(t, world, "0.5 -55 -4 0 40");
            context.waitTicks(60);
            t.waitForChunks(world);
            Path empty = TestCompat.takeScreenshot(context, "render-15-second-world");
            commands(world, "fill -7 -61 2 -1 -63 8 water", "fill 1 -61 2 7 -63 8 lava");
            context.waitTicks(3);
            t.waitForChunks(world);
            double changed = difference(empty, TestCompat.takeScreenshot(context, "render-16-second-world-liquids"), 0, 0, 100, 100);
            T.check(changed < 0.002, "unpainted liquids do not show the paintings of the previous world: " + changed);
        }

        T.finish();
    }

    /** Every side of every bed, as {how far it is from the nearest side of the painted shape, how many different sides of the shape are in use}. */
    private static String bedSides(net.minecraft.client.Minecraft client) {
        Class<?> shape;

        try {
            shape = Class.forName("com.paintedvoid.client.BedShape");
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }

        java.util.List<?> faces = T.get(T.get(shape, "SHAPE"), "faces");
        float most = 0;
        int quads = 0;
        java.util.Set<Object> used = new java.util.HashSet<>();

        for (net.minecraft.world.level.block.Block block : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            if (!(block instanceof net.minecraft.world.level.block.BedBlock) || com.paintedvoid.client.ModelShape.isSpecial(block)) {
                continue;
            }

            for (net.minecraft.world.level.block.state.BlockState state : block.getStateDefinition().getPossibleStates()) {
                int piece = T.<Integer>call(shape, "pieceOf", state);
                var parts = com.paintedvoid.client.compat.BlockModels.unpaintedParts(state);

                for (var part : parts) {
                    for (var quad : part.quads()) {
                        Object corners = T.call(shape, "corners", quad, piece, state.getValue(net.minecraft.world.level.block.BedBlock.FACING));
                        Object face = faces.get(T.<Integer>call(shape, "sideAt", corners, piece));
                        most = Math.max(most, T.<Float>call(shape, "distance", face, corners));
                        used.add(face);
                        quads++;
                    }
                }
            }
        }

        boolean normal = !com.paintedvoid.client.ModelShape.isSpecial(com.paintedvoid.PaintKeys.block(id("red_bed")));
        T.check(quads > 0 == normal && most < 0.001F, "all sides of beds are on the painted shape: " + quads + " sides of blocks on " + used.size() + " of " + faces.size() + ", at most " + most + " away");
        return "";
    }

    private static int colorAt(Path screenshot, double x, double y, double scale) {
        try (NativeImage image = NativeImage.read(Files.newInputStream(screenshot))) {
            return Images.get(image, (int) (x * scale), (int) (y * scale)) & 0xFFFFFF;
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private static int changed(int[] a, int[] b) {
        int changed = 0;

        for (int i = 0; i < a.length; i++) {
            changed += a[i] != b[i] ? 1 : 0;
        }

        return changed;
    }

    /** Paints whatever else is still waiting. */
    private static void paintTheRest(T t) {
        for (int i = 0; i < 10; i++) {
            t.context.waitTicks(30);

            if (t.client(client -> ClientCompat.screen() == null)) {
                return;
            }

            Ui ui = new Ui(t);
            T.log("also painting " + ui.key());
            ui.button("Fill all");
            ui.finish();
        }
    }

    /** Painting straight onto the 3D shape of armour and beds, with the mouse. */
    public static void shapes(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);

        try (TestSingleplayerContext world = creativeWorld(context)) {
            t.waitForChunks(world);
            t.client(Features::bedSides);
            commands(world, "time set noon", "gamerule advance_time false", "item replace entity @a armor.chest with diamond_chestplate");
            Ui ui = new Ui(t);

            if (ui.key().equals("minecraft:item/diamond_chestplate")) {
                PaintScreen item = ui.screen;
                ui.button("Fill all");
                ui.finish();
                context.waitFor(client -> ClientCompat.screen() instanceof PaintScreen next && next != item);
                ui = new Ui(t);
            }

            T.check(ui.key().equals("minecraft:armor_piece/chestplate/diamond") && ui.screen.isShape(), "wearing armour opens its 3D shape: " + ui.key());
            double scale = context.computeOnClient(client -> (double) client.getWindow().getGuiScale());
            double x = ui.layout("viewX") + ui.layout("viewSize") / 2.0;
            double y = ui.layout("viewY") + ui.layout("viewSize") / 2.0;
            t.input.pressKey(InputConstants.KEY_1 + 1);
            T.check(ui.layout("piece") == 0, "key 2 shows the body: " + ui.layout("piece"));
            ui.swatch(8, false);
            int[] before = ui.pixels();
            t.click(x, y);
            T.check(changed(before, ui.pixels()) == 1, "clicking the model paints one pixel: " + changed(before, ui.pixels()));
            t.shot("shape-01-click");
            t.move(ui.layout("viewX") + 3, ui.layout("viewY") + 3);
            int shown = colorAt(TestCompat.takeScreenshot(context, "shape-02-colour"), x, y, scale);
            T.check(shown == 0xB42F2F || shown == 0x872323 || shown == 0xE23B3B, "the new pixel is where the mouse was, with the shading of its side: " + Integer.toHexString(shown));
            before = ui.pixels();
            t.drag(x - 15, y + 15, x + 15, y + 15, 10);
            T.check(changed(before, ui.pixels()) >= 3, "dragging paints a line: " + changed(before, ui.pixels()));
            ui.swatch(14, false);
            t.click(x, y, InputConstants.MOUSE_BUTTON_RIGHT);
            T.check(ui.color() == 0xFFE23B3B, "right click picks the colour: " + Integer.toHexString(ui.color()));
            before = ui.pixels();
            float yaw = ui.number("sYaw");
            t.drag(ui.layout("viewX") + 3, ui.layout("viewY") + 3, ui.layout("viewX") + 43, ui.layout("viewY") + 3, 4);
            T.check(ui.number("sYaw") == yaw && changed(before, ui.pixels()) == 0, "dragging next to the model does nothing");
            t.drag(ui.layout("viewX") + 3, ui.layout("viewY") + 3, ui.layout("viewX") + 43, ui.layout("viewY") + 3, 4, InputConstants.MOUSE_BUTTON_RIGHT);
            T.check(Math.abs(ui.number("sYaw") - yaw - 60) < 1 && changed(before, ui.pixels()) == 0, "with the right button it spins: " + yaw + " to " + ui.number("sYaw"));
            yaw = ui.number("sYaw");
            t.input.pressKey(InputConstants.KEY_LEFT);
            T.check(ui.number("sYaw") == yaw - 15, "so do the arrow keys: " + yaw + " to " + ui.number("sYaw"));
            ui.button("Fill Body");
            int[] filled = ui.pixels();
            T.check(changed(before, filled) > 300, "Fill Body: " + changed(before, filled));
            t.ctrl(InputConstants.KEY_Z);
            T.check(changed(before, ui.pixels()) == 0, "which can be undone");
            ui.button("All");
            t.input.pressKey(InputConstants.KEY_T);
            t.shot("shape-03-trace");
            ui.swatch(13, false);
            ui.button("Fill all");
            ui.finish();
            paintTheRest(t);
            context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
            t.look(0, 10);
            context.waitTicks(10);
            t.shot("shape-04-worn");
            context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));

            // A bed.
            commands(world, "setblock 2 -60 3 red_bed[part=foot,facing=south]", "setblock 2 -60 4 red_bed[part=head,facing=south]");
            context.waitTicks(5);
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).gameMode.destroyBlock(new net.minecraft.core.BlockPos(2, -60, 3)));
            Ui bed = new Ui(t);
            T.check(bed.key().equals("minecraft:red_bed") && bed.screen.isShape(), "a bed opens its 3D shape: " + bed.key());
            int[] reference = T.get(bed.screen, "reference");
            T.log("pixels of a bed that can be traced: " + java.util.Arrays.stream(reference).filter(p -> p >>> 24 != 0).count());
            t.input.pressKey(InputConstants.KEY_T);
            context.waitTick();
            t.shot("shape-05-bed-trace");
            bed.button("Later");
            context.waitForScreen(null);
        }

        T.finish();
    }

    /** Turned on while another mod does not allow to break beds. */
    private static volatile boolean bedsProtected;

    /** The painter that opens within a second, or "nothing". Closes it again. */
    private static String nextPainter(T t) {
        for (int i = 0; i < 20; i++) {
            t.context.waitTick();
            String key = t.client(client -> ClientCompat.screen() instanceof PaintScreen screen ? screen.testKey().toString() : null);

            if (key != null) {
                t.context.runOnClient(client -> ClientCompat.screen().onClose());
                t.context.waitTicks(3);
                return key;
            }
        }

        return "nothing";
    }

    /** Some blocks consist of two. Breaking one of them can remove the other one first, which takes the first one along before it is broken itself. The painter has to open anyway. */
    public static void halves(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);
        net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, blockEntity) -> !(bedsProtected && state.getBlock() instanceof net.minecraft.world.level.block.BedBlock));
        net.minecraft.core.BlockPos first = new net.minecraft.core.BlockPos(2, -60, 3);
        String[] bed = {"setblock 2 -60 3 red_bed[part=foot,facing=south]", "setblock 2 -60 4 red_bed[part=head,facing=south]"};
        String[] piston = {"setblock 3 -60 3 redstone_block", "setblock 2 -60 3 piston[facing=up]"};

        try (TestSingleplayerContext world = creativeWorld(context)) {
            t.waitForChunks(world);
            commands(world, "gamerule block_drops false", "gamerule spawn_mobs false", "gamerule advance_time false", "time set noon");

            for (String mode : new String[] {"creative", "survival"}) {
                commands(world, "gamemode " + mode + " @a", "tp @a 2.5 -60 0.5 0 24");

                // Name, painter, commands, and where the broken block is, starting at the first one.
                Object[][] cases = {
                        {"the foot of a bed", "red_bed", bed, first},
                        {"the head of a bed", "red_bed", bed, first.south()},
                        {"the bottom of a door", "oak_door", tall("oak_door"), first},
                        {"the top of a door", "top_half/oak_door", tall("oak_door"), first.above()},
                        {"the bottom of an iron door", "iron_door", tall("iron_door"), first},
                        {"the top of an iron door", "top_half/iron_door", tall("iron_door"), first.above()},
                        {"the bottom of a sunflower", "sunflower", tall("sunflower"), first},
                        {"the top of a sunflower", "top_half/sunflower", tall("sunflower"), first.above()},
                        {"a piston", "piston", piston, first},
                        {"the head of a piston", "piston_head", piston, first.above()},
                        {"stone", "stone", new String[] {"setblock 2 -60 3 stone"}, first},
                };

                for (Object[] one : cases) {
                    commands(world, "fill 1 -60 2 4 -57 5 air");
                    commands(world, (String[]) one[2]);
                    context.waitTicks(8);
                    net.minecraft.core.BlockPos pos = (net.minecraft.core.BlockPos) one[3];
                    world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).gameMode.destroyBlock(pos));
                    String key = nextPainter(t);
                    T.check(key.equals("minecraft:" + one[1]), mode + ": breaking " + one[0] + " opens its painter: " + key);
                    T.check(t.client(client -> client.level.getBlockState(pos).isAir()), mode + ": " + one[0] + " is gone");
                }

                // Nothing opens if the block does not break.
                commands(world, "fill 1 -60 2 4 -57 5 air");
                commands(world, bed);
                context.waitTicks(5);
                bedsProtected = true;
                world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).gameMode.destroyBlock(first));
                String key = nextPainter(t);
                bedsProtected = false;
                T.check(key.equals("nothing") && t.client(client -> client.level.getBlockState(first).getBlock() instanceof net.minecraft.world.level.block.BedBlock), mode + ": a bed that another mod protects opens " + key);
            }

            // The same with a real click.
            commands(world, "gamemode creative @a", "tp @a 2.5 -60 0.5 0 24");
            context.waitTicks(5);
            t.shot("halves-01-bed");
            t.input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            Ui ui = new Ui(t);
            T.check(ui.key().equals("minecraft:red_bed") && ui.screen.isShape(), "clicking the foot of a bed opens its painter: " + ui.key());
            ui.button("Fill all");
            ui.finish();
            context.waitForScreen(null);
            commands(world, bed);
            context.waitTicks(5);
            t.input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            String key = nextPainter(t);
            T.check(key.equals("nothing"), "a painted bed can be broken without painting it again: " + key);
        }

        T.finish();
    }

    /** Doors and tall plants have a painting for each half, and older paintings stay on both until someone paints the top. */
    public static void separateHalves(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);
        net.minecraft.core.BlockPos first = new net.minecraft.core.BlockPos(2, -60, 3);
        TestWorldSave save;

        try (TestSingleplayerContext world = creativeWorld(context)) {
            save = world.getWorldSave();
            t.waitForChunks(world);
            commands(world, "gamerule block_drops false", "gamerule spawn_mobs false", "gamerule advance_time false", "time set noon", "tp @a 2.5 -60 0.5 0 10");
            commands(world, tall("tall_grass"));
            context.waitTicks(5);
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).gameMode.destroyBlock(first.above()));
            Ui top = new Ui(t);
            T.check(top.key().equals("minecraft:top_half/tall_grass"), "breaking the top opens the top first: " + top.key());
            top.swatch(8, false);
            top.button("Fill all");
            t.shot("separate-01-top");
            top.button("Done");
            context.waitFor(c -> ClientCompat.screen() instanceof PaintScreen p && p != top.screen, 100);
            Ui bottom = new Ui(t);
            T.check(bottom.key().equals("minecraft:tall_grass"), "then the bottom: " + bottom.key());
            t.shot("separate-02-bottom");
            bottom.swatch(14, false);
            bottom.button("Fill all");
            bottom.button("Done");
            context.waitForScreen(null);
            context.waitTicks(5);
            T.check(t.client(c -> ClientPaints.get(id("top_half/tall_grass"))[256] != ClientPaints.get(id("tall_grass"))[256]), "both halves have their own painting");
            T.check(Files.exists(save.getSaveDirectory().resolve("paintedvoid/minecraft__top_half~tall_grass.png")), "the top has a file");
            commands(world, tall("tall_grass"));
            commands(world, "give @a tall_grass");
            context.waitTicks(20);
            t.shot("separate-03-world");
            commands(world, "clear @a");

            // A world from an older version: only the painting of the block.
            Paint.send(world.getServer(), "sunflower", Paint.pattern("minecraft:sunflower", (face, x, y) -> 0xFFE23B3B));
            commands(world, tall("sunflower"));
            context.waitTicks(10);
            t.shot("separate-04-old-painting");

            for (boolean above : new boolean[] {false, true}) {
                commands(world, tall("sunflower"));
                context.waitTicks(5);
                world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).gameMode.destroyBlock(above ? first.above() : first));
                String key = nextPainter(t);
                T.check(key.equals(above ? "minecraft:top_half/sunflower" : "nothing"), "with an older painting, breaking the " + (above ? "top" : "bottom") + " opens " + key);
            }

            // The key to paint again.
            commands(world, tall("oak_door"));

            for (boolean above : new boolean[] {false, true}) {
                commands(world, "tp @a 2.5 -60 0.5 0 " + (above ? 2 : 20));
                context.waitTicks(8);
                t.input.pressKey(InputConstants.KEY_K);
                String key = nextPainter(t);
                T.check(key.equals(above ? "minecraft:top_half/oak_door" : "minecraft:oak_door"), "K on the " + (above ? "top" : "bottom") + " of a door opens " + key);
            }

            // Every block with two halves in the painter, and in the world with a copy of its normal textures.
            java.util.List<String> keys = t.client(c -> com.paintedvoid.PaintKeys.allKeys().stream().filter(com.paintedvoid.PaintKeys::isTopKey).map(Identifier::getPath).toList());
            T.log("tops: " + keys);
            T.check(keys.size() > 20, keys.size() + " blocks have a top");

            for (String key : keys) {
                for (String half : new String[] {key, key.substring("top_half/".length())}) {
                    context.runOnClient(c -> ClientCompat.open(new PaintScreen(id(half), null)));
                    context.waitTicks(2);
                    Object match = t.client(c -> T.get(ClientCompat.screen(), "match"));
                    Object shape = t.client(c -> T.get(ClientCompat.screen(), "block"));
                    T.check(match != null, half + " has an original, " + T.<Object>get(shape, "kind"));

                    if (!half.endsWith("_door") || half.endsWith("oak_door")) {
                        t.input.pressKey(InputConstants.KEY_T);
                        t.shot("separate-05-" + half.replace('/', '-'));
                    }

                    int[] original = t.client(c -> T.<int[]>call(T.type("com.paintedvoid.client.OriginalTexture"), "of", id(half), 6));
                    context.runOnClient(c -> ClientCompat.open(null));
                    Paint.send(world.getServer(), half, original);
                }
            }

            commands(world, "fill -8 -60 2 12 -57 8 air", "tp @a 2.5 -60 -2.5 0 5");
            String[] shown = {"sunflower", "lilac", "rose_bush", "peony", "tall_grass", "large_fern", "pitcher_plant", "small_dripleaf", "oak_door", "iron_door"};

            for (int i = 0; i < shown.length; i++) {
                String at = (i - 3) + " -60 3 ";
                commands(world, "setblock " + at + shown[i] + "[half=lower]", "setblock " + at.replace("-60", "-59") + shown[i] + "[half=upper]");
            }

            context.waitTicks(20);
            t.shot("separate-06-copies");
            context.runOnClient(c -> ClientPaints.clear());
            context.runOnClient(c -> T.call(T.type("com.paintedvoid.client.ClientOptions"), "change", com.paintedvoid.PaintOption.HIDE_UNPAINTED_BLOCKS, false));
            context.waitTicks(20);
            t.shot("separate-07-normal");

            // Parts of a plant, like the ones of mobs.
            for (String plant : new String[] {"sunflower", "small_dripleaf"}) {
                context.runOnClient(c -> {
                    ClientCompat.open(new PaintScreen(id("top_half/" + plant), null));
                    java.util.Arrays.fill(T.<int[]>get(ClientCompat.screen(), "pixels"), 0);
                });
                Ui ui = new Ui(t);
                String[] parts = t.client(c -> T.<com.paintedvoid.client.ShapeModel>get(ui.screen, "shape").pieces);
                T.check(java.util.Set.of(parts).equals(plant.equals("sunflower") ? java.util.Set.of("Stem", "Front", "Back") : java.util.Set.of("Stem", "Top", "Side")), plant + " has parts: " + String.join(", ", parts));
                int painted = 0;

                for (int i = 0; i < parts.length; i++) {
                    int tab = i + 1;
                    double[] at = t.client(c -> {
                        var b = T.<java.util.List<net.minecraft.client.gui.components.Button>>get(ui.screen, "pieceTabs").get(tab);
                        return new double[] {b.getX() + b.getWidth() / 2.0, b.getY() + 8};
                    });
                    t.click(at[0], at[1]);
                    ui.swatch(8 + i, false);
                    ui.button("Fill " + parts[i]);
                    int now = (int) java.util.Arrays.stream(ui.pixels()).filter(p -> p != 0).count();
                    T.check(now > painted, parts[i] + " has " + (now - painted) + " pixels of its own");
                    painted = now;
                    t.shot("separate-08-" + plant + "-" + parts[i]);
                }

                t.input.pressKey(InputConstants.KEY_T);
                context.runOnClient(c -> T.call(ui.screen, "selectPiece", -1));
                context.waitTicks(2);
                t.shot("separate-08-" + plant + "-all");
                context.runOnClient(c -> ClientCompat.open(null));
            }

            // The other side is remembered.
            Class<?> personal = T.type("com.paintedvoid.client.PersonalOptions");

            for (boolean on : new boolean[] {true, false}) {
                context.runOnClient(c -> ClientCompat.open(new PaintScreen(id("item/shield"), null)));
                Ui ui = new Ui(t);
                ui.button("Other side: " + (on ? "off" : "on"));
                context.runOnClient(c -> ClientCompat.open(null));
                context.runOnClient(c -> {
                    T.set(personal, "showOtherSide", !on);
                    T.call(personal, "load"); // like starting the game again
                    ClientCompat.open(new PaintScreen(id("red_bed"), null));
                });
                context.waitTicks(2);
                String label = t.client(c -> T.<net.minecraft.client.gui.components.Button>get(ClientCompat.screen(), "otherSideBtn").getMessage().getString());
                T.check(label.equals("Other side: " + (on ? "on" : "off")), "the next painter after a restart has " + label);
                context.runOnClient(c -> ClientCompat.open(null));
            }
        }

        try (TestSingleplayerContext world = save.open()) {
            t.waitForChunks(world);
            T.check(t.client(c -> ClientPaints.get(id("top_half/tall_grass")) != null && ClientPaints.get(id("tall_grass")) != null), "both are still there after joining again");
        }

        T.finish();
    }

    /** "Let someone else do this" leaves one thing to the others for two minutes. */
    public static void passing(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);
        String pass = "Let someone else do this";
        net.minecraft.core.BlockPos first = new net.minecraft.core.BlockPos(2, -60, 3);

        try (TestSingleplayerContext world = creativeWorld(context)) {
            t.waitForChunks(world);
            commands(world, "gamerule block_drops false", "gamerule spawn_mobs false", "tp @a 2.5 -60 0.5 0 24", "give @a stick", "give @a apple");
            Ui stick = new Ui(t);
            T.check(stick.key().equals("minecraft:item/stick"), "the first item opens: " + stick.key());
            t.shot("passing-01-painter");
            stick.button(pass);
            String key = nextPainter(t);
            T.check(key.equals("minecraft:item/apple"), "what's next in the queue still opens: " + key);
            context.waitTicks(30);
            key = nextPainter(t);
            T.check(key.equals("nothing"), "the stick doesn't open again: " + key);
            commands(world, "clear @a", tall("tall_grass")[0], tall("tall_grass")[1]);
            context.waitTicks(5);
            world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).gameMode.destroyBlock(first.above()));
            new Ui(t).button(pass);
            key = nextPainter(t);
            T.check(key.equals("nothing"), "the other half of a plant is left to them too: " + key);

            for (boolean later : new boolean[] {false, true}) {
                if (later) {
                    world.getServer().runOnServer(server -> T.<java.util.Map<?, ?>>get(T.get(com.paintedvoid.PaintedVoid.class, "paintServer"), "passedUntil").clear());
                }

                commands(world, tall("tall_grass"));
                context.waitTicks(5);
                world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).gameMode.destroyBlock(first));
                context.waitTicks(4);

                if (!later) {
                    String message = t.client(c -> ((HudAccessor) TestCompat.hud(c)).getOverlayMessageString().getString());
                    T.check(message.startsWith("You let someone else paint Tall Grass.") && message.matches(".*again in (2:00|1:5\\d).*"), "breaking it again only tells the player why: " + message);
                    t.shot("passing-02-message");
                }

                key = nextPainter(t);
                T.check(key.equals(later ? "minecraft:tall_grass" : "nothing"), (later ? "after" : "within") + " the two minutes it opens " + key);
            }
        }

        T.finish();
    }

    /** Machines of other mods break blocks as a player that does not exist, sometimes with the ID of their owner. Nobody may have to wait for those. */
    public static void fakePlayer(ClientGameTestContext context) {
        T t = new T(context);
        t.input.resizeWindow(1280, 720);
        net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(2, -60, 3);

        try (TestSingleplayerContext world = creativeWorld(context)) {
            t.waitForChunks(world);
            commands(world, "gamerule block_drops false", "gamerule spawn_mobs false", "tp @a 2.5 -60 0.5 0 24");

            for (boolean owner : new boolean[] {false, true}) {
                String machine = owner ? "a machine with the ID of its owner" : "a machine";
                String block = owner ? "dirt" : "stone";
                commands(world, "setblock 2 -60 3 " + block);
                world.getServer().runOnServer(server -> {
                    var profile = server.getPlayerList().getPlayers().get(0).getGameProfile();
                    var player = owner ? net.fabricmc.fabric.api.entity.FakePlayer.get(server.overworld(), profile) : net.fabricmc.fabric.api.entity.FakePlayer.get(server.overworld());
                    player.gameMode.destroyBlock(pos);
                });
                String key = nextPainter(t);
                T.check(key.equals("nothing") && t.client(client -> client.level.getBlockState(pos).isAir()), "nothing opens for a block that " + machine + " breaks: " + key);

                for (String next : new String[] {block, "bricks"}) {
                    commands(world, "setblock 2 -60 3 " + next);
                    world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().get(0).gameMode.destroyBlock(pos));
                    key = nextPainter(t);
                    T.check(key.equals("minecraft:" + next), "after " + machine + " broke " + block + ", " + next + " opens for the player: " + key);
                }
            }
        }

        T.finish();
    }

    /** Commands for a block that is two blocks high. */
    private static String[] tall(String block) {
        return new String[] {"setblock 2 -60 3 " + block + "[half=lower]", "setblock 2 -59 3 " + block + "[half=upper]"};
    }

    /** Wears something, and paints the items themselves. */
    private static Ui wear(T t, TestSingleplayerContext world, String slot, String item) {
        commands(world, "item replace entity @a armor." + slot + " with " + item);
        Ui ui = new Ui(t);

        // the painters for items can come before the one for what's worn, or after it
        while (ui.key().startsWith("minecraft:item/")) {
            PaintScreen first = ui.screen;
            ui.button("Fill all");
            ui.finish();
            t.context.waitFor(client -> ClientCompat.screen() instanceof PaintScreen next && next != first);
            ui = new Ui(t);
        }

        return ui;
    }

    /** Every piece of armour has its own painting, and one of a whole set from an older version stays on the others. */
    public static void armorPieces(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);
        TestWorldSave save;

        try (TestSingleplayerContext world = creativeWorld(context)) {
            save = world.getWorldSave();
        }

        int red = 0xFFD03030;
        int blue = 0xFF3060E0;
        int[] set = Paint.shape((x, y) -> red);
        Paint.write(save.getSaveDirectory(), java.util.Map.of(id("armor/iron"), set));

        try (TestSingleplayerContext world = save.open()) {
            t.waitForChunks(world);
            commands(world, "time set noon", "gamerule advance_time false", "gamerule spawn_mobs false");
            Ui helmet = wear(t, world, "head", "iron_helmet");
            T.check(helmet.key().equals("minecraft:armor_piece/helmet/iron"), "a helmet opens a painter of its own: " + helmet.key());
            int filled = (int) java.util.Arrays.stream(helmet.pixels()).filter(p -> p == red).count();
            T.check(filled == 384 && java.util.Arrays.stream(helmet.pixels()).allMatch(p -> p == red || p == 0), "which starts with this part of the old painting: " + filled);
            t.shot("armor-01-helmet");
            context.runOnClient(c -> T.call(helmet.screen, "setColor", blue));
            helmet.button("Fill all");
            helmet.finish();
            context.waitFor(c -> ClientPaints.get(id("armor_piece/helmet/iron")) != null);
            T.check(t.client(c -> java.util.Arrays.equals(ClientPaints.get(id("armor/iron")), set)), "the old painting is still there");

            String[][] others = {{"chest", "iron_chestplate", "chestplate/iron"}, {"legs", "iron_leggings", "leggings/iron"}, {"feet", "iron_boots", "boots/iron"}};

            for (String[] other : others) {
                Ui ui = wear(t, world, other[0], other[1]);
                T.check(ui.key().equals("minecraft:armor_piece/" + other[2]), other[1] + " opens " + ui.key());
                t.shot("armor-02-" + other[0]);
                ui.button("Later");
                context.waitTicks(3);
            }

            commands(world, "tp @a 0.5 -60 0.5 0 0", "summon husk 2.5 -60 3.5 {NoAI:1b,Rotation:[180f,0f],equipment:{head:{id:iron_helmet},chest:{id:iron_chestplate},legs:{id:iron_leggings},feet:{id:iron_boots}}}",
                    "summon husk -1.5 -60 3.5 {NoAI:1b,IsBaby:1b,Rotation:[180f,0f],equipment:{head:{id:iron_helmet},chest:{id:iron_chestplate},legs:{id:iron_leggings},feet:{id:iron_boots}}}");

            // the painters of the items can open one after another
            for (int quiet = 0; quiet < 4; quiet++) {
                context.waitTicks(5);

                if (t.client(c -> ClientCompat.screen() instanceof PaintScreen)) {
                    new Ui(t).button("Later");
                    quiet = -1;
                }
            }

            T.check(t.client(c -> {
                var worn = net.minecraft.world.item.Items.IRON_HELMET.getDefaultInstance();
                var chest = net.minecraft.world.item.Items.IRON_CHESTPLATE.getDefaultInstance();
                return ClientPaints.armorKey(id("armor/iron"), worn).equals(id("armor_piece/helmet/iron")) && ClientPaints.armorKey(id("armor/iron"), chest).equals(id("armor/iron"));
            }), "the helmet has the new painting, the chestplate still the old one");
            t.shot("armor-03-mobs");
            context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT));
            context.waitTicks(10);
            t.shot("armor-04-worn");
            context.runOnClient(client -> client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));
        }

        T.finish();
    }

    /** Paintings that older versions have saved. */
    public static void oldWorld(ClientGameTestContext context) {
        T t = new T(context);
        TestWorldSave save;

        try (TestSingleplayerContext world = creativeWorld(context)) {
            save = world.getWorldSave();
        }

        int[] faces = Paint.pattern("minecraft:stone", (face, x, y) -> 0xFF000000 | face * 40 << 16 | x * 16 << 8 | y * 16);
        int[] single = java.util.Arrays.copyOf(faces, 256);
        int[] shape = Paint.shape((x, y) -> 0xFF000000 | x * 4 << 16 | y * 4 << 8);
        Paint.write(save.getSaveDirectory(), java.util.Map.of(id("chain"), faces, id("stone"), single, id("red_bed"), shape, id("armor/iron"), single, id("armor/diamond"), shape, id("blue_bed"), faces));

        try {
            Path dir = save.getSaveDirectory().resolve("paintedvoid");
            Files.writeString(dir.resolve("painters.txt"), "minecraft:chain\tAiya\nminecraft:red_bed\tPetar\nnonsense\n");
            Files.writeString(dir.resolve("minecraft__dirt.png"), "not a picture");
            Files.copy(dir.resolve("minecraft__stone.png"), dir.resolve("othermod__gone.png"));
        } catch (IOException e) {
            throw new AssertionError(e);
        }

        try (TestSingleplayerContext world = save.open()) {
            t.waitForChunks(world);
            Identifier chain = id(net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(id("iron_chain")) ? "iron_chain" : "chain");
            T.check(t.client(c -> java.util.Arrays.equals(ClientPaints.get(chain), faces) && "Aiya".equals(ClientPaints.painter(chain))), "chains keep their painting, also when they're called iron chains");
            T.check(t.client(c -> java.util.Arrays.equals(ClientPaints.get(id("red_bed")), shape) && "Petar".equals(ClientPaints.painter(id("red_bed")))), "beds from 1.5.3");
            T.check(t.client(c -> java.util.Arrays.equals(ClientPaints.get(id("armor/diamond")), shape)), "armour from 1.5.0");
            T.check(t.client(c -> ClientPaints.get(id("armor/iron")) == null && ClientPaints.get(id("blue_bed")) == null), "flat paintings of armour and beds are painted again");
            T.check(t.client(c -> {
                int[] pixels = ClientPaints.get(id("stone"));
                return pixels != null && pixels.length == 6 * 256 && java.util.Arrays.equals(java.util.Arrays.copyOf(pixels, 256), single) && java.util.Arrays.equals(java.util.Arrays.copyOfRange(pixels, 5 * 256, 6 * 256), single);
            }), "blocks with a single picture have it on all sides");
            T.check(t.client(c -> ClientPaints.get(id("dirt")) == null), "broken pictures are left out");
        }

        T.finish();
    }

    /** Are all buttons of the paint screen inside of the window? */
    public static void smallWindows(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        int[][] windows = {{640, 480, 2}, {854, 480, 2}, {1280, 720, 3}, {1366, 768, 3}, {1600, 900, 3}, {1920, 1080, 4}, {1280, 720, 2}, {1280, 720, 1}};
        String[] keys = {"grass_block", "water", "item/stick", "item/shield", "armor/iron", "red_bed"};

        try (TestSingleplayerContext world = creativeWorld(context)) {
            t.waitForChunks(world);

            for (int[] window : windows) {
                context.runOnClient(client -> client.options.guiScale().set(window[2]));
                t.input.resizeWindow(window[0], window[1]);
                context.waitTicks(3);

                for (String key : keys) {
                    context.runOnClient(client -> ClientCompat.open(new PaintScreen(id(key), null)));
                    context.waitTicks(2);
                    String size = t.client(client -> ClientCompat.screen().width + "x" + ClientCompat.screen().height);
                    String[] outside = t.client(client -> {
                        StringBuilder low = new StringBuilder();
                        StringBuilder wide = new StringBuilder();

                        for (var child : ClientCompat.screen().children()) {
                            if (child instanceof net.minecraft.client.gui.components.AbstractWidget w) {
                                String name = " " + w.getMessage().getString() + " (x " + w.getX() + " to " + (w.getX() + w.getWidth()) + ", y " + w.getY() + " to " + (w.getY() + w.getHeight()) + ")";

                                if (w.getY() < 28 || w.getY() + w.getHeight() > ClientCompat.screen().height) {
                                    low.append(name);
                                }

                                if (w.getX() < 0 || w.getX() + w.getWidth() > ClientCompat.screen().width) {
                                    wide.append(name);
                                }
                            }
                        }

                        return new String[] {low.toString(), wide.toString()};
                    });
                    T.check(outside[0].isEmpty(), "all buttons for " + key + " fit into the height of " + size + outside[0]);

                    T.check(!outside[1].contains(" Done ") && !outside[1].contains(" Later ") && !outside[1].contains(" Let someone"), "the buttons to close it for " + key + " are inside of " + size);

                    if (!outside[1].isEmpty()) {
                        T.log("too wide for " + size + ", " + key + ":" + outside[1]);
                    }

                    if (window[1] == 480 || key.equals("grass_block")) {
                        t.shot("small-" + size + "-" + key.replace('/', '-'));
                    }
                }
            }

            context.runOnClient(client -> {
                ClientCompat.open(null);
                client.options.guiScale().set(0);
            });
            t.input.resizeWindow(1280, 720);
            context.waitTicks(3);
        }

        T.finish();
    }

    /** Paints the ground while its chunks are built for the first time. That happens when someone else finishes a painting just after joining or while travelling. */
    public static void loadingChunks(ClientGameTestContext context) {
        T t = new T(context);
        t.input.resizeWindow(1280, 720);
        Identifier grass = id("grass_block");
        int[] green = Paint.pattern("minecraft:grass_block", (face, x, y) -> 0xFF4AB347);
        int tries = 30;

        try (TestSingleplayerContext world = creativeWorld(context)) {
            t.hud(false);
            commands(world, "time set noon", "setblock 0 0 0 barrier");
            look(t, world, "0.5 1 0.5 0 90");
            context.runOnClient(client -> ClientPaints.accept(grass, 0, green, "test"));
            context.waitTicks(60);
            t.waitForChunks(world);
            Path complete = context.takeScreenshot("loading-00-complete");
            int incomplete = 0;
            double most = 0;

            for (int i = 0; i < tries; i++) {
                context.runOnClient(client -> {
                    ClientPaints.clear();
                    TestGame.reloadChunks(client);
                });
                context.waitTicks(i % 3);
                context.runOnClient(client -> {
                    // The worker threads finish the chunks they already have, but the game cannot use the results before the next frame.
                    java.util.concurrent.locks.LockSupport.parkNanos(100_000_000L);
                    ClientPaints.accept(grass, 0, green, "test");
                });
                context.waitTicks(20);
                t.waitForChunks(world);
                double missing = difference(complete, context.takeScreenshot("loading-%02d".formatted(i + 1)), 0, 0, 100, 100);
                incomplete += missing > 0.001 ? 1 : 0;
                most = Math.max(most, missing);
            }

            T.check(incomplete == 0, "a painting that arrives while chunks are built appears in all of them: " + incomplete + " of " + tries + " times something was missing, at most " + most);
        }

        T.finish();
    }

    public static void dedicatedServer(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);

        try (TestDedicatedServerContext server = TestCompat.server(context, "gamemode=creative", "server-port=25599")) {
            TestCompat.waitUntilEmpty(context, server);
            try (var connection = server.connect()) {
                TestCompat.waitForChunks(context, connection);
                server.runCommand(TestCompat.command("time set noon"));
                t.look(0, 90);
                context.waitTick();
                t.input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                Ui ui = new Ui(t);
                T.check(ui.key().equals("minecraft:grass_block"), "breaking a block opens " + ui.key());
                ui.swatch(12, false);
                ui.button("Fill all");
                ui.finish();
                context.waitForScreen(null);
                TestCompat.waitForPackets(context, connection);
                t.look(20, 30);
                context.waitTicks(3);
                TestCompat.waitForPackets(context, connection);
                t.waitForChunks();
                t.shot("server-01-painted");
                context.runOnClient(client -> client.player.connection.sendCommand("paintedvoid"));
                context.waitTicks(5);
                t.shot("server-02-command");
            }

            TestCompat.waitUntilEmpty(context, server);
            try (var connection = server.connect()) {
                t.look(20, 30);
                TestCompat.waitForPackets(context, connection);
                t.waitForChunks();
                t.shot("server-03-rejoined");
                T.check(t.client(c -> ClientPaints.get(id("grass_block")) != null), "the server sends its paintings when joining");
            }

            TestCompat.waitForChunksOfServer(context);
        }

        try (TestSingleplayerContext world = creativeWorld(context)) {
            t.look(20, 30);
            t.waitForChunks(world);
            t.shot("server-04-singleplayer");
            T.check(t.client(c -> ClientPaints.get(id("grass_block")) == null), "a world does not have the paintings of the server");
        }

        T.finish();
    }

    /** Plays on a server that runs in another process, see the task prodServer. */
    public static void remoteServer(ClientGameTestContext context) {
        Speed.fast = false;
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);
        boolean rejoin = Boolean.getBoolean("paintedvoid.rejoin");
        Identifier grass = id("grass_block");
        t.join("127.0.0.1:25599");
        T.log("paintings from the server: " + t.client(c -> ClientPaints.class).getSimpleName() + " " + t.client(c -> ((java.util.Map<?, ?>) T.get(ClientPaints.class, "PAINTS")).size()));

        if (rejoin) {
            T.check(t.client(c -> ClientPaints.get(grass) != null), "the painting is still there after a restart of the server");
        } else {
            T.check(t.client(c -> ClientPaints.get(grass) == null), "nothing is painted yet");
            t.look(0, 90);
            context.waitTick();
            t.input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            Ui ui = new Ui(t);
            T.check(ui.key().equals("minecraft:grass_block"), "breaking a block opens " + ui.key());
            ui.swatch(12, false);
            ui.button("Fill all");
            ui.finish();
            context.waitForScreen(null);
            context.waitFor(client -> ClientPaints.get(grass) != null, 200);
            T.check(true, "the server sent the painting back");
        }

        context.runOnClient(client -> client.player.connection.sendCommand("paintedvoid"));
        t.look(20, 30);
        context.waitTicks(20);
        t.waitForChunks();
        t.shot(rejoin ? "remote-02-rejoined" : "remote-01-painted");
        t.leave();
        T.finish();
    }
}
