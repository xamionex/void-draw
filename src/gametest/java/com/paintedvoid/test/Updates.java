package com.paintedvoid.test;

import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintedVoid;
import com.paintedvoid.client.ClientPaints;
import com.paintedvoid.client.MobShape;
import com.paintedvoid.client.compat.ClientCompat;
import com.paintedvoid.test.compat.TestCompat;
import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/** Worlds that were painted in an older version of Minecraft. */
public class Updates {
    private static final String[] MOBS = {"cow", "pig", "mooshroom", "sheep", "horse", "rabbit", "magma_cube", "oak_boat"}, BLOCKS = {"chest[facing=north]", "oak_sign[rotation=8]", "bell[facing=north]",
            "blue_banner[rotation=8]", "torch", "furnace[facing=north]", "oak_leaves[persistent=true]", "decorated_pot[facing=north]", "creeper_head[rotation=0]", "stone", "glass", "poppy"};

    /** Everything that can be painted, with its normal texture in other colors. */
    private static Map<Identifier, Object[]> paintings(ClientGameTestContext context) {
        Map<Identifier, Object[]> all = new LinkedHashMap<>();
        Paint.originals(context).forEach((key, pixels) -> all.put(key, new Object[]{pixels, 0}));
        context.runOnClient(c -> {
            for (String mob : MOBS) for (String kind : new String[]{"mob/", "mob_baby/"}) {
                MobShape.Result shape = T.call(MobShape.class, "of", Identifier.withDefaultNamespace(kind + mob), -1);
                if (shape == null || shape.reference() == null) continue;
                for (Object part : shape.parts()) all.put(T.get(part, "key"), new Object[]{T.call(shape, "cut", shape.reference(), part), T.get(part, "width")});
            }
        });
        all.values().forEach(painting -> {
            int[] pixels = ((int[]) painting[0]).clone();
            for (int i = 0; i < pixels.length; i++) pixels[i] = pixels[i] & 0xFF00FF00 | pixels[i] >> 16 & 255 | (pixels[i] & 255) << 16;
            painting[0] = pixels;
        });
        return all;
    }

    private static Identifier chain() { return Identifier.withDefaultNamespace(T.hasBlock("iron_chain") ? "iron_chain" : "chain"); }

    private static void finish(Identifier key, int[] pixels, int width) {
        try {
            var type = T.type("com.paintedvoid.PaintFiles$Painting").getDeclaredConstructor(int[].class, int.class, String.class);
            type.setAccessible(true);
            T.call(T.get(PaintedVoid.class, "paintServer"), "finish", key, type.newInstance(pixels, width, "Aiya"));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    /**
     * Opens the world in the folder -Dpaintedvoid.world. If there's none yet, this makes it, so it has to run in the older version first.
     * The two screenshots should look the same, apart from what Minecraft changed.
     */
    public static void otherVersion(ClientGameTestContext context) throws IOException {
        T t = new T(context);
        t.input.resizeWindow(1600, 900);
        Path kept = Path.of(System.getProperty("paintedvoid.world"));
        boolean older = Files.exists(kept);
        TestWorldSave save;
        try (TestSingleplayerContext world = Features.defaultWorld(context)) {
            save = world.getWorldSave();
            if (!older) {
                t.waitForChunks(world); // mobs can't be drawn before that
                var server = world.getServer();
                server.runCommand(TestCompat.command("time set noon"));
                server.runCommand(TestCompat.command("gamerule spawn_mobs false"));
                server.runCommand(TestCompat.command("gamerule random_tick_speed 0"));
                server.runCommand(TestCompat.command("fill -9 -60 9 9 -52 9 smooth_quartz"));
                for (int i = 0; i < BLOCKS.length; i++) server.runCommand(TestCompat.command("setblock " + (8 - i % 8 * 2) + " " + (i < 8 ? -60 : -56) + " " + (i < 8 ? 7 : 8) + " " + BLOCKS[i]));
                server.runCommand(TestCompat.command("setblock -6 -56 8 " + (T.hasBlock("iron_chain") ? "iron_chain" : "chain")));
                server.runCommand(TestCompat.command("setblock 0 -60 1 red_bed[facing=east,part=head]"));
                server.runCommand(TestCompat.command("setblock -1 -60 1 red_bed[facing=east,part=foot]"));
                for (int i = 0; i < MOBS.length; i++) for (int age : new int[]{0, -100000000})
                    server.runCommand(TestCompat.command("summon " + MOBS[i] + " " + (8 - i * 2.2 - (age < 0 ? 1 : 0)) + " -60 " + (age < 0 ? 3 : 5) + " {NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Rotation:[150f,0f],Size:1,Age:" + age + "}"));
                server.runCommand(TestCompat.command("summon armor_stand -9 -60 5 {Rotation:[180f,0f],ShowArms:1b,equipment:{head:{id:turtle_helmet},chest:{id:diamond_chestplate},legs:{id:iron_leggings},feet:{id:golden_boots},offhand:{id:shield}}}"));
                Map<Identifier, Object[]> all = paintings(context);
                server.runOnServer(s -> all.forEach((key, painting) -> finish(key, (int[]) painting[0], (int) painting[1])));
                T.check(all.keySet().stream().filter(PaintKeys::isMobKey).count() >= 2 * MOBS.length, "mobs are among them");
                server.runOnServer(s -> T.call(T.get(PaintedVoid.class, "paintServer"), "saveEffects", chain(), new byte[]{1, 2, 3}));
                T.log("painted " + all.size() + " things");
                context.waitTicks(20);
            }
        }
        if (older) {
            // newer versions have their files in other places, and they must not be mixed
            try (var files = Files.walk(save.getSaveDirectory())) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) if (!file.equals(save.getSaveDirectory())) Files.delete(file);
            }
            Scenes.copyWorld(kept, save.getSaveDirectory());
        } else Scenes.copyWorld(save.getSaveDirectory(), kept);

        // since 26.1, the game asks once more after an update
        boolean[] answered = {!older};
        ClientTickEvents.END_CLIENT_TICK.register(c -> {
            if (!answered[0] && c.level == null && ClientCompat.screen() instanceof ConfirmScreen asking && T.hasBlock("iron_chain")) {
                answered[0] = true;
                T.<BooleanConsumer>get(asking, "callback").accept(true);
            }
        });
        try (TestSingleplayerContext world = save.open()) {
            t.hud(false);
            world.getServer().runCommand(TestCompat.command("gamemode creative @a"));
            world.getServer().runCommand(TestCompat.command("execute as @a run attribute @s gravity base set 0"));
            world.getServer().runCommand(TestCompat.command("tp @a 0 -57 -4 0 12"));
            t.waitForChunks(world);
            context.waitTicks(40);
            t.shot(older ? "other-2-opened" : "other-1-made");

            var lost = new TreeSet<String>();
            try (var files = Files.list(save.getSaveDirectory().resolve("paintedvoid"))) {
                for (Path file : files.toList()) {
                    String name = file.getFileName().toString();
                    if (!name.endsWith(".png")) continue;
                    String key = name.substring(0, name.length() - 4).replace("__", ":").replace('~', '/').replace("mob_small", "mob_baby");
                    if (!context.computeOnClient(c -> ClientPaints.get(Identifier.parse(key)) != null)) lost.add(key.substring(key.indexOf(':') + 1));
                }
            }
            T.log("paintings that aren't there: " + lost);
            List<String> expected = List.of("chain", "mob/rabbit", "mob/magma_cube");
            T.check(lost.stream().allMatch(key -> older && (expected.contains(key) || key.startsWith("mob_baby"))), "only paintings that can't fit any more are gone");
            T.check(context.computeOnClient(c -> ClientPaints.count() > 1000 && "Aiya".equals(ClientPaints.painter(Identifier.withDefaultNamespace("stone")))), "all others are there, with their painters");
            if (older) checkChains(context, world, save);
        }
        T.finish();
    }

    private static void checkChains(ClientGameTestContext context, TestSingleplayerContext world, TestWorldSave save) throws IOException {
        T.check(context.computeOnClient(c -> ClientPaints.get(chain()) != null), "chains too");
        // painting it again replaces the files with the old name
        Path dir = save.getSaveDirectory().resolve("paintedvoid");
        T.check(world.getServer().computeOnServer(s -> T.<byte[]>call(T.type("com.paintedvoid.PaintServer"), "loadEffects", dir, chain()).length) == 3, "with their effects");
        int[] black = new int[PaintKeys.pixels(chain())];
        Arrays.fill(black, 0xFF000000);
        world.getServer().runOnServer(s -> finish(chain(), black, 0));
        var chains = new TreeSet<String>();
        try (var files = Files.walk(dir)) {
            files.map(f -> f.getFileName().toString()).filter(f -> f.matches("minecraft__(iron_)?chain\\..*")).forEach(chains::add);
        }
        String name = "minecraft__" + chain().getPath();
        T.check(chains.contains(name + ".png") && chains.stream().allMatch(f -> f.startsWith(name + ".")), "and no files with the old name are left: " + chains);
    }
}
