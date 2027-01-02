package com.paintedvoid.test;

import com.paintedvoid.client.compat.ClientCompat;
import com.paintedvoid.client.compat.Images;
import com.paintedvoid.test.compat.TestCompat;
import com.paintedvoid.test.compat.TestGame;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.mojang.blaze3d.platform.NativeImage;
import com.paintedvoid.client.PaintScreen;

import net.minecraft.resources.Identifier;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Chests have no block model, so they need their own way to show a painting. */
public class Chests {
    private static final String[] KINDS = {"chest", "trapped_chest", "ender_chest", "copper_chest", "waxed_oxidized_copper_chest"};

    /** Older versions don't have copper chests and statues yet. */
    private static List<String> known(String[] kinds) {
        return java.util.Arrays.stream(kinds).filter(kind -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.containsKey(Identifier.withDefaultNamespace(kind))).toList();
    }

    private static double difference(Path a, Path b, int y0, int y1) throws Exception {
        try (NativeImage p = NativeImage.read(Files.newInputStream(a)); NativeImage q = NativeImage.read(Files.newInputStream(b))) {
            int different = 0, all = 0;

            for (int y = p.getHeight() * y0 / 100; y < p.getHeight() * y1 / 100; y++) {
                for (int x = 0; x < p.getWidth(); x++, all++) {
                    int c = Images.get(p, x, y), d = Images.get(q, x, y);

                    for (int s = 0; s < 24; s += 8) {
                        if (Math.abs((c >> s & 255) - (d >> s & 255)) > 24) {
                            different++;
                            break;
                        }
                    }
                }
            }

            return (double) different / all;
        }
    }

    private static void paint(T t, ClientGameTestContext context, String kind, boolean trace) {
        context.runOnClient(c -> ClientPlayNetworking.send(new com.paintedvoid.net.Payloads.Repaint(Identifier.withDefaultNamespace(kind))));
        context.waitFor(c -> ClientCompat.screen() instanceof PaintScreen);
        Ui ui = new Ui(t);
        T.check(ui.key().equals("minecraft:" + kind), "opened for " + ui.key());
        context.runOnClient(c -> {
            int[] pixels = T.get(ui.screen, "pixels"), reference = T.get(ui.screen, "reference");

            for (int i = 0; i < pixels.length; i++) {
                // otherwise stripes, with every fourth one left clear, in another colour on each face
                pixels[i] = trace ? reference[i] : i / 16 % 4 == 3 ? 0 : new int[] {0xFF8A8A8A, 0xFFF5D33A, 0xFFE23B3B, 0xFF2F5FD0, 0xFF2E8B3A, 0xFF7A3FC9}[i / 256];
            }
        });
        context.waitTicks(2);
        t.shot("chest-painter-" + kind + (trace ? "" : "-stripes"));
        ui.finish();
        context.waitForScreen(null);
        context.waitTicks(3);
        T.check(t.client(c -> com.paintedvoid.client.ClientPaints.get(Identifier.withDefaultNamespace(kind))) != null, kind + " is painted");
    }

    public static void chests(ClientGameTestContext context) throws Exception {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            var server = world.getServer();
            server.runCommand(TestCompat.command("time set noon"));
            server.runCommand(TestCompat.command("gamerule spawn_mobs false"));
            server.runCommand(TestCompat.command("paintedvoid option hide_unpainted_blocks false"));
            String[] facing = {"north", "west", "south", "east", "north"};

            for (int i = 0; i < KINDS.length; i++) {
                server.runCommand(TestCompat.command("setblock " + (4 - 2 * i) + " -60 6 " + KINDS[i] + "[facing=" + facing[i] + "]"));
                server.runCommand(TestCompat.command("item replace entity @a hotbar." + i + " with " + KINDS[i]));
            }

            server.runCommand(TestCompat.command("setblock 1 -60 3 chest[facing=north,type=right]"));
            server.runCommand(TestCompat.command("setblock 0 -60 3 chest[facing=north,type=left]"));
            server.runCommand(TestCompat.command("item replace entity @a hotbar.8 with chest"));
            server.runCommand(TestCompat.command("tp @a 0.5 -57.5 -0.5 0 38"));
            server.runCommand(TestCompat.command("execute as @a run attribute @s gravity base set 0"));
            server.runCommand(TestCompat.command("gamemode creative @a"));
            t.waitForChunks(world);
            context.waitTicks(60);
            context.runOnClient(c -> {
                ClientCompat.open(null);
                TestCompat.hud(c).getChat().clearMessages(true);
                TestGame.selectSlot(c, 6);
            });
            context.waitTicks(60);
            Path normal = TestCompat.takeScreenshot(context, "chest-1-normal");

            try (NativeImage img = NativeImage.read(Files.newInputStream(normal))) {
                int c = Images.get(img, img.getWidth() * 40 / 100, img.getHeight() * 27 / 100);
                T.check((c >> 16 & 255) > (c & 255) + 20, "an unpainted chest shows its wood: " + Integer.toHexString(c));
            }

            for (String kind : known(KINDS)) {
                paint(t, context, kind, true);
            }

            context.runOnClient(c -> {
                TestCompat.hud(c).getChat().clearMessages(true);
                TestCompat.clearToasts(c);
            });
            context.waitTicks(100);
            Path traced = TestCompat.takeScreenshot(context, "chest-2-traced");
            double world1 = difference(normal, traced, 25, 88), items = difference(normal, traced, 92, 100);
            // Better Block Entities gives its chests a slightly different brightness
            double most = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("betterblockentities") ? 0.02 : 0.01;
            T.check(world1 < most, "traced chests look like normal ones: " + world1);
            T.check(items < 0.01, "so do their items: " + items);

            server.runCommand(TestCompat.command("paintedvoid option hide_unpainted_blocks true"));
            server.runCommand(TestCompat.command("setblock -3 -60 3 minecraft:copper_chest[facing=north]"));
            server.runCommand(TestCompat.command("setblock 3 -60 3 weathered_copper_chest[facing=north]"));
            server.runCommand(TestCompat.command("item replace entity @a hotbar.7 with weathered_copper_chest"));
            context.waitTicks(20);
            context.runOnClient(c -> ClientCompat.open(null));
            paint(t, context, "chest", false);
            context.waitTicks(20);
            context.runOnClient(c -> ClientCompat.open(null));
            context.waitTicks(10);
            t.shot("chest-3-stripes");
            server.runCommand(TestCompat.command("tp @a 0.7 -58.4 1 0 55"));
            context.waitTicks(20);
            context.runOnClient(c -> ClientCompat.open(null));
            context.runOnClient(c -> T.log("looking at " + (c.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit ? c.level.getBlockState(hit.getBlockPos()) : c.hitResult)));
            context.getInput().holdMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(2);
            context.getInput().releaseMouse(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT);
            context.waitTicks(5);
            T.check(t.client(c -> ClientCompat.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen), "the chest opens");
            // only hides the screen, the server still has the chest open
            context.runOnClient(c -> ClientCompat.open(null));
            context.waitTicks(20);
            t.hud(false);
            t.shot("chest-4-open");
        }

        T.finish();
    }

    private static final String[] MODELS = {"shulker_box", "red_shulker_box", "skeleton_skull", "creeper_head", "player_head", "zombie_head", "piglin_head", "dragon_head", "white_banner",
            "blue_banner", "bell", "decorated_pot", "conduit", "copper_golem_statue", "waxed_oxidized_copper_golem_statue", "chest"};

    /** Everything else that the game draws with a model of its own: in the world, on walls, as items, on heads and in minecarts. */
    public static void models(ClientGameTestContext context) throws Exception {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            var server = world.getServer();
            server.runCommand(TestCompat.command("time set noon"));
            server.runCommand(TestCompat.command("gamerule spawn_mobs false"));
            server.runCommand(TestCompat.command("gamerule random_tick_speed 0"));
            server.runCommand(TestCompat.command("paintedvoid option hide_unpainted_blocks false"));
            server.runCommand(TestCompat.command("paintedvoid option draw_mobs false"));

            // heads stand on the ground, and anything below that would be missing in the painter
            for (String head : new String[] {"skeleton_skull", "creeper_head", "dragon_head"}) {
                float lowest = t.client(c -> {
                    Object shape = T.call(com.paintedvoid.client.ModelShape.class, "of", com.paintedvoid.PaintKeys.block(net.minecraft.resources.Identifier.withDefaultNamespace(head)));
                    float low = 16;

                    for (Object side : T.<java.util.List<?>>get(shape, "sides")) {
                        for (float[] corner : T.<float[][]>get(side, "corners")) {
                            low = Math.min(low, corner[1]);
                        }
                    }

                    return low;
                });
                T.check(Math.abs(lowest) < 0.1, "the painter has all of " + head + ", lowest at " + lowest);
            }

            for (int i = 0; i < 15; i++) {
                String kind = MODELS[i];
                String state = kind.endsWith("banner") || kind.endsWith("skull") || kind.endsWith("head") ? "[rotation=0]" : kind.contains("shulker") ? "[facing=up]" : kind.equals("conduit") ? "[waterlogged=false]" : "[facing=north]";
                String where = (4 - i % 5 * 2) + " " + (i < 5 ? -60 : i < 10 ? -59 : -58) + " " + (4 + i / 5 * 2);

                if (kind.endsWith("banner")) {
                    state = "[rotation=8]";
                }

                if (i >= 5) {
                    server.runCommand(TestCompat.command("fill " + (4 - i % 5 * 2) + " -60 " + (4 + i / 5 * 2) + " " + (4 - i % 5 * 2) + " " + (i < 10 ? -60 : -59) + " " + (4 + i / 5 * 2) + " smooth_stone"));
                }

                server.runCommand(TestCompat.command("setblock " + where + " " + kind + state));
            }

            server.runCommand(TestCompat.command("fill -7 -60 5 -7 -56 5 smooth_stone"));
            server.runCommand(TestCompat.command("setblock -7 -59 4 creeper_wall_head[facing=north]"));
            server.runCommand(TestCompat.command("setblock -7 -57 4 blue_wall_banner[facing=north]"));
            server.runCommand(TestCompat.command("setblock -6 -60 3 bell[attachment=floor,facing=east]"));
            server.runCommand(TestCompat.command("summon chest_minecart 6 -60 3 {NoGravity:1b,Rotation:[0f,0f]}"));
            server.runCommand(TestCompat.command("summon armor_stand 7.5 -60 4 {Rotation:[180f,0f],equipment:{head:{id:creeper_head}}}"));
            server.runCommand(TestCompat.command("summon armor_stand 8.5 -60 6 {Rotation:[180f,0f],equipment:{head:{id:shulker_box}}}"));

            for (int i = 0; i < 9; i++) {
                server.runCommand(TestCompat.command("item replace entity @a hotbar." + i + " with " + new String[] {"shulker_box", "skeleton_skull", "player_head", "dragon_head", "blue_banner", "bell", "decorated_pot", "conduit", "copper_golem_statue"}[i]));
            }

            server.runCommand(TestCompat.command("execute as @a run attribute @s gravity base set 0"));
            server.runCommand(TestCompat.command("tp @a 0.5 -58.2 -3.5 0 10"));
            t.waitForChunks(world);
            context.waitTicks(60);
            context.runOnClient(c -> {
                ClientCompat.open(null);
                TestCompat.hud(c).getChat().clearMessages(true);
                TestGame.selectSlot(c, 4);
            });
            context.waitTicks(60);
            server.runCommand(TestCompat.command("paintedvoid option hide_unpainted_blocks true"));
            paint(t, context, "smooth_stone", true);
            context.runOnClient(c -> {
                ClientCompat.open(null);
                TestCompat.hud(c).getChat().clearMessages(true);
            });
            context.waitTicks(60);
            t.shot("model-0-unpainted");
            server.runCommand(TestCompat.command("paintedvoid option hide_unpainted_blocks false"));
            context.waitTicks(60);
            context.runOnClient(c -> TestCompat.hud(c).getChat().clearMessages(true));
            context.waitTicks(5);
            Path normal = TestCompat.takeScreenshot(context, "model-1-normal");
            context.runOnClient(c -> {
                for (String kind : known(MODELS)) {
                    var shape = com.paintedvoid.client.BlockShape.of(Identifier.withDefaultNamespace(kind));
                    T.log(kind + ": " + shape.kind + ", " + (shape.model == null ? 0 : shape.model.faces.size()) + " sides");
                }
            });

            for (String kind : known(MODELS)) {
                paint(t, context, kind, true);
            }

            context.runOnClient(c -> {
                ClientCompat.open(null);
                TestCompat.hud(c).getChat().clearMessages(true);
                TestCompat.clearToasts(c);
            });
            context.waitTicks(100);
            Path traced = TestCompat.takeScreenshot(context, "model-2-traced");
            T.log("different pixels: " + difference(normal, traced, 0, 88) + ", items " + difference(normal, traced, 92, 100));
            paint(t, context, "blue_banner", false);
            paint(t, context, "shulker_box", false);
            paint(t, context, "creeper_head", false);
            server.runCommand(TestCompat.command("setblock 0 -59 6 blue_banner[rotation=8]{patterns:[{pattern:creeper,color:yellow}]}"));
            context.runOnClient(c -> ClientCompat.open(null));
            context.waitTicks(100);
            context.runOnClient(c -> ClientCompat.open(null));
            t.shot("model-3-stripes");
            server.runCommand(TestCompat.command("paintedvoid option hide_unpainted_blocks true"));
            context.waitTicks(60);
            context.runOnClient(c -> ClientCompat.open(null));
            t.shot("model-4-hidden");
        }

        T.finish();
    }

    /** Copies the paintings into another world and brings them over from there. */
    public static void importing(ClientGameTestContext context) throws Exception {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            world.getServer().runCommand(TestCompat.command("gamerule spawn_mobs false"));
            t.waitForChunks(world);
            Path here = world.getServer().computeOnServer(s -> s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT)).toAbsolutePath().normalize();
            Path other = here.getParent().resolve("Import Test/paintedvoid");
            java.util.Map<Identifier, int[]> originals = Paint.originals(context);
            int all = originals.size();
            Paint.write(other.getParent(), originals);
            Files.writeString(other.resolve("painters.txt"), "minecraft:stone\tSomeone\nminecraft:dirt\tSomeone Else\n");
            Files.writeString(other.resolve("minecraft__granite.png"), "not a picture");
            Files.copy(other.resolve("minecraft__stone.png"), other.resolve("gone__block.png"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            paint(t, context, "chest", false);
            int[] chest = t.client(c -> com.paintedvoid.client.ClientPaints.get(Identifier.withDefaultNamespace("chest"))).clone();

            for (int round = 0; round < 2; round++) {
                context.runOnClient(c -> ClientCompat.open(new com.paintedvoid.client.OptionsScreen(null)));
                context.waitTicks(3);

                if (round == 0) {
                    t.shot("import-0-options");
                }

                context.runOnClient(c -> press(c, "Import Paintings"));
                context.waitFor(c -> T.get(ClientCompat.screen(), "sources") != null);

                for (int i = 0; i < 20 && !t.client(c -> T.get(T.call(ClientCompat.screen(), "source"), "world")).equals("Import Test"); i++) {
                    context.runOnClient(c -> press(c, "From"));
                }

                context.waitTicks(3);
                t.shot("import-1-found-" + round);
                Object source = t.client(c -> T.call(ClientCompat.screen(), "source"));
                T.log("" + source);
                T.check(T.<Integer>get(source, "files") == all + 1 && T.<Integer>get(source, "missing") == (round == 0 ? all - 1 : 1), "counts of round " + round);
                long start = System.nanoTime();
                context.runOnClient(c -> press(c, "Import"));
                context.waitFor(c -> T.get(ClientCompat.screen(), "done") != null, 1200);
                Object done = t.client(c -> T.get(ClientCompat.screen(), "done"));
                T.log("took " + (System.nanoTime() - start) / 1000000 + " ms: " + done);
                T.check(T.<Integer>get(done, "paintings") == (round == 0 ? all - 2 : 0) && T.<java.util.List<?>>get(done, "broken").equals(java.util.List.of("minecraft__granite.png")), "result of round " + round);
                context.waitTicks(3);
                t.shot("import-2-done-" + round);
                context.runOnClient(c -> press(c, "Done"));
                context.waitTicks(3);
                T.check(t.client(c -> ClientCompat.screen() instanceof com.paintedvoid.client.OptionsScreen), "back to the options");
                context.runOnClient(c -> ClientCompat.open(null));
            }

            T.check(java.util.Arrays.equals(chest, t.client(c -> com.paintedvoid.client.ClientPaints.get(Identifier.withDefaultNamespace("chest")))), "what was painted here stays");
            T.check(t.client(c -> com.paintedvoid.client.ClientPaints.count()) == all - 1, "all arrived at the client");
            T.check("Someone".equals(t.client(c -> com.paintedvoid.client.ClientPaints.painter(Identifier.withDefaultNamespace("stone")))), "with their painters");

            try (var files = Files.list(here.resolve("paintedvoid"))) {
                T.check(files.filter(f -> f.toString().endsWith(".png")).count() == all - 1, "all are saved");
            }

            T.check(Files.exists(other.resolve("minecraft__stone.png")), "the other world still has them");
            t.shot("import-3-world");

            try (var files = Files.walk(other.getParent())) {
                for (Path f : files.sorted(java.util.Comparator.reverseOrder()).toList()) {
                    Files.delete(f);
                }
            }
        }

        T.finish();
    }

    private static void press(net.minecraft.client.Minecraft client, String label) {
        press(ClientCompat.screen(), label);
    }

    private static boolean press(net.minecraft.client.gui.components.events.ContainerEventHandler in, String label) {
        for (var child : in.children()) {
            if (child instanceof net.minecraft.client.gui.components.AbstractButton b && (b.getMessage().getString().equals(label) || b.getMessage().getString().startsWith(label + ":"))) {
                T.check(b.active, label + " can be clicked");
                TestGame.press(b);
                return true;
            }

            if (child instanceof net.minecraft.client.gui.components.events.ContainerEventHandler inner && press(inner, label)) {
                return true;
            }
        }

        return false;
    }
}
