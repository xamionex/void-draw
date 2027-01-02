package com.paintedvoid.test;

import com.paintedvoid.client.compat.ClientCompat;
import com.paintedvoid.test.compat.TestCompat;
import java.nio.file.Path;

import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.presets.WorldPreset;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.fabricmc.loader.api.FabricLoader;

/** Scenes that can also be rendered without the mod. */
public class Scenes {
    static final boolean MOD = FabricLoader.getInstance().isModLoaded("paintedvoid");
    static final String PREFIX = MOD ? "mod-" : "vanilla-";

    static void preset(WorldCreationUiState creator, ResourceKey<WorldPreset> key) {
        Holder<WorldPreset> preset = creator.getSettings().worldgenLoadContext().lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(key);
        creator.setWorldType(new WorldCreationUiState.WorldTypeEntry(preset));
    }

    private static Class<?> paintClass() {
        try {
            return Class.forName("com.paintedvoid.test.Paint");
        } catch (ClassNotFoundException e) {
            throw new AssertionError(e);
        }
    }

    private static void paintOriginals(ClientGameTestContext context, Path save) {
        if (MOD) {
            long start = System.nanoTime();
            // Not compiled when the tests run without the mod.
            Class<?> paint = paintClass();
            java.util.Map<?, ?> originals = T.call(paint, "originals", context);
            T.log("painting " + originals.size() + " things with their original textures");
            T.call(paint, "write", save, originals);
            T.log("took " + (System.nanoTime() - start) / 1000000 + " ms");
        }
    }

    /** Every state of every block. */
    public static void debugWorld(ClientGameTestContext context) {
        T t = new T(context);
        t.input.resizeWindow(1600, 900);
        TestWorldSave save;

        try (TestSingleplayerContext world = TestCompat.world(context, c -> preset(c, WorldPresets.DEBUG)).create()) {
            save = world.getWorldSave();
        }

        paintOriginals(context, save.getSaveDirectory());
        context.runOnClient(client -> client.options.renderDistance().set(12));

        try (TestSingleplayerContext world = save.open()) {
            world.getServer().runCommand(TestCompat.command("time set noon"));
            t.hud(false);
            int[][] places = {{20, 20}, {60, 20}, {100, 20}, {140, 20}, {180, 20}, {220, 20}, {260, 20}, {300, 20}, {20, 60}, {100, 60}, {180, 60}, {260, 60}, {60, 100}, {140, 100}, {220, 100}, {300, 100}, {60, 180}, {180, 180}, {300, 180}, {60, 260}, {180, 260}, {300, 260}, {60, 320}, {180, 320}};

            for (int[] place : places) {
                world.getServer().runCommand(TestCompat.command("tp @a " + place[0] + " 84 " + place[1] + " 180 50"));
                t.waitForChunks(world);
                t.shot(PREFIX + "debug-" + place[0] + "-" + place[1]);
            }
        }

        T.finish();
    }

    public static void normalWorld(ClientGameTestContext context) {
        T t = new T(context);
        t.input.resizeWindow(1600, 900);
        TestWorldSave save;

        try (TestSingleplayerContext world = TestCompat.world(context, c -> {
            preset(c, WorldPresets.NORMAL);
            c.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
        }).create()) {
            save = world.getWorldSave();
        }

        // Trees are not the same in every world with the same seed, so all runs share the world of the first one.
        Path shared = FabricLoader.getInstance().getGameDir().resolve("../shared-world");
        boolean reuse = java.nio.file.Files.exists(shared);

        if (reuse) {
            copyWorld(shared, save.getSaveDirectory());
        }

        paintOriginals(context, save.getSaveDirectory());
        context.runOnClient(client -> client.options.renderDistance().set(12));

        try (TestSingleplayerContext world = save.open()) {
            world.getServer().runCommand(TestCompat.command("time set noon"));
            t.waitForChunks(world);
            t.hud(false);
            int[] at = {160, 78, 160};

            for (int i = 0; i < 4; i++) {
                world.getServer().runCommand(TestCompat.command("tp @a " + at[0] + " " + (at[1] + 12) + " " + at[2] + " " + i * 90 + " 25"));
                t.waitForChunks(world);
                context.waitTicks(60);
                t.shot(PREFIX + "normal-" + i);
            }
        }

        if (!reuse) {
            copyWorld(save.getSaveDirectory(), shared);
        }

        T.finish();
    }

    /** The icons of all items. */
    public static void inventory(ClientGameTestContext context) {
        T t = new T(context);
        t.input.resizeWindow(1280, 720);
        TestWorldSave save;

        try (TestSingleplayerContext world = TestCompat.world(context, c -> c.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE)).create()) {
            save = world.getWorldSave();
        }

        paintOriginals(context, save.getSaveDirectory());

        try (TestSingleplayerContext world = save.open()) {
            t.waitForChunks(world);
            context.runOnClient(client -> ClientCompat.open(new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(client.player, client.player.connection.enabledFeatures(), false)));
            context.waitTicks(3);
            int tabs = context.computeOnClient(client -> net.minecraft.world.item.CreativeModeTabs.tabs().size());

            for (int i = 0; i < tabs; i++) {
                int index = i;
                context.runOnClient(client -> T.call(ClientCompat.screen(), "selectTab", net.minecraft.world.item.CreativeModeTabs.tabs().get(index)));
                context.waitTicks(3);
                t.shot(PREFIX + "inventory-" + (char) ('a' + i));
            }

            context.runOnClient(client -> ClientCompat.open(null));
        }

        T.finish();
    }

    /** Everything that shows blocks and items without being part of the terrain, and beds. */
    public static void objects(ClientGameTestContext context) {
        unpaintedAndPainted(context, "objects", "0 -59 -2 0 8", new String[] {
                "fill -20 -60 9 20 -50 9 smooth_quartz",
                "summon falling_block -6 -59 5 {BlockState:{id:\"minecraft:oak_log\",properties:{axis:\"x\"}},NoGravity:1b,Time:-32768}",
                "summon block_display -4.5 -60 5 {block_state:{id:\"minecraft:furnace\",properties:{facing:\"west\",lit:\"false\"}}}",
                "summon item_display -2.5 -59 5 {item:{id:\"minecraft:diamond_sword\",count:1}}",
                "summon item_display -1 -59 5 {item:{id:\"minecraft:furnace\",count:1}}",
                "summon minecart 1 -60 5 {DisplayState:{id:\"minecraft:barrel\",properties:{facing:\"up\"}},CustomDisplayTile:1b}",
                "summon enderman 3 -60 6 {NoAI:1b,Rotation:[180f,0f],carriedBlockState:{id:\"minecraft:pumpkin\"}}",
                "summon armor_stand 5 -60 5 {Rotation:[180f,0f],ShowArms:1b,equipment:{mainhand:{id:\"minecraft:diamond_axe\",count:1},head:{id:\"minecraft:carved_pumpkin\",count:1}}}",
                "setblock -7 -60 7 chest[facing=north]",
                "setblock -5 -60 7 oak_sign[rotation=8]",
                "setblock -3 -60 7 red_bed[facing=north,part=foot]",
                "setblock -3 -60 6 red_bed[facing=north,part=head]",
                "setblock -1 -60 7 white_banner[rotation=8]",
                "setblock 1 -60 7 decorated_pot[facing=north]",
                "setblock 5 -60 7 skeleton_skull[rotation=0]",
                "setblock 7 -60 7 enchanting_table",
                "setblock 6 -57 8 wall_torch[facing=north]",
                "summon item_frame 0 -57 8 {Facing:2b,Item:{id:\"minecraft:clock\",count:1}}",
                "summon item_frame 2 -57 8 {Facing:2b,Item:{id:\"minecraft:oak_stairs\",count:1}}",
                "summon item_frame -2 -57 8 {Facing:2b,Item:{id:\"minecraft:apple\",count:1}}",
                "setblock -8 -60 4 blue_bed[facing=east,part=foot]", "setblock -7 -60 4 blue_bed[facing=east,part=head]",
                "setblock 9 -60 4 lime_bed[facing=west,part=foot]", "setblock 8 -60 4 lime_bed[facing=west,part=head]",
                "setblock 10 -60 5 yellow_bed[facing=south,part=foot]", "setblock 10 -60 6 yellow_bed[facing=south,part=head]",
                "setblock -1 -60 2 white_bed[facing=north,part=foot]", "setblock -1 -60 1 white_bed[facing=north,part=head]",
                "summon item_display -5 -56 7 {item:{id:\"minecraft:red_bed\",count:1}}",
                "summon item_display 4 -56 7 {item:{id:\"minecraft:shield\",count:1}}",
        });
    }

    private static String armor(String material, String components) {
        String[] slots = {"head", "helmet", "chest", "chestplate", "legs", "leggings", "feet", "boots"};
        StringBuilder all = new StringBuilder();

        for (int i = 0; i < slots.length; i += 2) {
            all.append(slots[i]).append(":{id:\"minecraft:").append(material).append('_').append(slots[i + 1]).append("\",count:1").append(components).append("},");
        }

        return all.toString();
    }

    /** Worn armour on adults and babies, and shields. */
    public static void equipment(ClientGameTestContext context) {
        java.util.List<String> commands = new java.util.ArrayList<>();
        commands.add("fill -20 -57 6 20 -57 9 smooth_quartz");
        String[] materials = {"leather", "copper", "chainmail", "iron", "golden", "diamond", "netherite"};
        String glint = ",components:{\"minecraft:enchantment_glint_override\":1b}";
        String trim = ",components:{\"minecraft:trim\":{material:\"minecraft:gold\",pattern:\"minecraft:coast\"}}";
        String dye = ",components:{\"minecraft:dyed_color\":16711680}";
        String banner = ",components:{\"minecraft:base_color\":\"red\",\"minecraft:banner_patterns\":[{pattern:\"minecraft:cross\",color:\"white\"}]}";

        for (int i = 0; i < materials.length + 3; i++) {
            String equipment = i < materials.length ? armor(materials[i], "") : i == materials.length ? armor("diamond", glint) : i == materials.length + 1 ? armor("iron", trim) : armor("leather", dye);
            String shield = "offhand:{id:\"minecraft:shield\",count:1" + (i == 1 ? glint : i == 2 ? banner : "") + "}";
            double x = 6.75 - i * 1.5;
            commands.add("summon armor_stand " + x + " -60 3 {Rotation:[" + (i % 2 == 0 ? 180 : 215) + "f,0f],ShowArms:1b,equipment:{" + equipment + shield + "}}");
            commands.add("summon husk " + x + " -56 7 {IsBaby:1b,NoAI:1b,Silent:1b,PersistenceRequired:1b,Rotation:[" + (i % 2 == 0 ? 180 : 145) + "f,0f],equipment:{" + equipment + "}}");
        }

        unpaintedAndPainted(context, "equipment", "0 -58.5 -2 0 5", commands.toArray(String[]::new));
    }

    private static void unpaintedAndPainted(ClientGameTestContext context, String name, String camera, String[] commands) {
        T t = new T(context);
        t.input.resizeWindow(1600, 900);
        TestWorldSave save;

        try (TestSingleplayerContext world = TestCompat.world(context, c -> c.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE)).create()) {
            save = world.getWorldSave();
            world.getServer().runCommand(TestCompat.command("time set noon"));
            world.getServer().runCommand(TestCompat.command("gamerule spawn_mobs false"));
            world.getServer().runCommand(TestCompat.command("setblock 0 -60 -2 barrier"));

            for (String command : commands) {
                world.getServer().runCommand(TestCompat.command(command));
            }

            context.waitTicks(5);
        }

        boolean[] modes = MOD ? new boolean[] {false, true} : new boolean[] {false};

        for (boolean painted : modes) {
            if (painted) {
                paintOriginals(context, save.getSaveDirectory());
            }

            try (TestSingleplayerContext world = save.open()) {
                t.hud(false);
                world.getServer().runCommand(TestCompat.command("tp @a " + camera));
                t.waitForChunks(world);
                context.waitTicks(20);
                t.shot(PREFIX + name + (MOD ? painted ? "-painted" : "-unpainted" : ""));
            }
        }

        T.finish();
    }

    static void copyWorld(Path from, Path to) {
        try (java.util.stream.Stream<Path> files = java.nio.file.Files.walk(from)) {
            for (Path file : (Iterable<Path>) files::iterator) {
                Path target = to.resolve(from.relativize(file).toString());

                if (java.nio.file.Files.isDirectory(file)) {
                    java.nio.file.Files.createDirectories(target);
                } else if (!file.getFileName().toString().equals("session.lock")) {
                    java.nio.file.Files.copy(file, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                }
            }
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
    }
}
