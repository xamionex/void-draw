package com.paintedvoid.test;

import com.paintedvoid.client.compat.ClientCompat;
import com.paintedvoid.test.compat.TestCompat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintedVoid;
import com.paintedvoid.client.ClientPaints;
import com.paintedvoid.client.MobShape;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** What mobs wear on top of their body: wool, clothes, markings and so on. */
public final class Layers {
    private Layers() {
    }

    private static Identifier id(String path) {
        return Identifier.withDefaultNamespace(path);
    }

    private static int count(int[] px, int color) {
        return px == null ? -1 : (int) Arrays.stream(px).filter(p -> p == color).count();
    }

    private static int[] paint(T t, String path) {
        return t.client(c -> ClientPaints.get(id(path)));
    }

    private static void fill(T t, Ui ui, String piece, int color) {
        String[] pieces = t.client(c -> T.<com.paintedvoid.client.ShapeModel>get(ui.screen, "shape").pieces);
        int index = piece == null ? -1 : Arrays.asList(pieces).indexOf(piece);
        T.check(piece == null || index >= 0, "there's a piece for " + piece + ": " + Arrays.toString(pieces));
        t.context.runOnClient(c -> ui.screen.testShapeFill(index, color));
    }

    public static void mobLayers(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(false);
        t.input.resizeWindow(1280, 720);

        try (TestSingleplayerContext world = Features.defaultWorld(context)) {
            var server = world.getServer();
            server.runCommand(TestCompat.command("paintedvoid option draw_mobs false"));

            for (String s : new String[] {"time set noon", "gamerule spawn_mobs false", "difficulty easy", "gamerule mob_drops false", "fill -9 -60 12 9 -54 12 stone"}) server.runCommand(TestCompat.command(s));

            Paint.send(server, "minecraft:stone", Paint.pattern("minecraft:stone", (f, x, y) -> (x / 4 + y / 4) % 2 == 0 ? 0xFFB08040 : 0xFFE0C060));
            Paint.send(server, "minecraft:grass_block", Paint.pattern("minecraft:grass_block", (f, x, y) -> 0xFF4C9A40));
            String[][] mobs = {{"sheep", "", "Wool"}, {"sheep", "Color:14b,", "Wool"}, {"sheep", "Sheared:1b,", null}, {"sheep", "Age:-9999999,", "Wool"}, {"slime", "Size:1,", "Outside"}, {"drowned", "", "Clothes"}, {"stray", "", "Clothes"}, {"bogged", "", "Clothes"},
                    {"frostbite", "", "Clothes"}, {"horse", "Variant:515,", "Markings"}, {"horse", "Variant:3,", null}, {"wolf", "Owner:[I;1,2,3,4],", "Collar"}, {"cat", "Owner:[I;1,2,3,4],", "Collar"}, {"tropical_fish", "Variant:67371265,", "Pattern"}, {"tropical_fish", "Variant:67371008,", "Pattern"}};

            for (int i = 0; i < mobs.length; i++) {
                server.runCommand(TestCompat.command("summon " + mobs[i][0] + " " + (i % 8 * 2 - 7) + " " + (i < 8 ? -60 : -58) + " " + (i < 8 ? 7 : 10) + " {NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Rotation:[200f,0f]," + mobs[i][1] + "Tags:[m" + i + "]}"));
            }

            server.runCommand(TestCompat.command("effect give @e fire_resistance infinite"));
            server.runCommand(TestCompat.command("tp @a 0 -59 0 0 5"));
            context.waitTicks(10);
            t.waitForChunks(world);
            t.shot("layer-normal");
            server.runCommand(TestCompat.command("paintedvoid option draw_mobs true"));
            context.waitTicks(5);
            t.shot("layer-invisible");
            Looks.look(t, "ENTITY", "MISSING");
            context.waitTicks(3);
            t.shot("layer-missing");

            for (int i = 0; i < mobs.length; i++) {
                if (!net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.containsKey(Identifier.withDefaultNamespace(mobs[i][0]))) continue; // not in all versions
                int number = i;
                int entity = server.computeOnServer(s -> mob(s, "m" + number).getId());
                String[] pieces = context.computeOnClient(c -> {
                    var e = c.level.getEntity(entity);
                    MobShape.Result r = T.call(MobShape.class, "of", PaintKeys.of(e), entity);
                    return r.model().pieces;
                });
                List<String> worn = new ArrayList<>(Arrays.asList(pieces));
                worn.retainAll(List.of("Wool", "Outside", "Clothes", "Markings", "Collar", "Pattern"));
                T.check(worn.equals(mobs[i][2] == null ? List.of() : List.of(mobs[i][2])), mobs[i][0] + " " + mobs[i][1] + " has " + Arrays.toString(pieces));
            }

            // the white one
            server.runCommand(TestCompat.command("tp @a -7 -60 5 0 35"));
            Ui ui = new Ui(t);
            T.check(ui.key().equals("minecraft:mob/sheep"), "opens " + ui.key());
            t.input.pressKey(InputConstants.KEY_T);
            context.waitTick();
            t.shot("layer-painter-wool");
            ui.button("Wool: ON");
            t.shot("layer-painter-naked");
            fill(t, ui, null, 0xFFE0A080);
            ui.button("Wool: off");
            fill(t, ui, "Wool", 0xFFF0F0F0);
            t.shot("layer-painter-only-wool");
            context.runOnClient(c -> ui.screen.testPiece(-1));
            context.waitTick();
            t.shot("layer-painter-both");
            ui.finish();
            context.waitForScreen(null);
            context.waitTicks(5);
            int body = count(paint(t, "mob/sheep"), 0xFFE0A080), wool = count(paint(t, "mob_layer_wool/sheep"), 0xFFF0F0F0);
            T.check(body > 100 && wool > 100, "both are painted: " + body + " " + wool);
            T.check(count(paint(t, "mob/sheep"), 0xFFF0F0F0) == 0 && count(paint(t, "mob_layer_wool/sheep"), 0xFFE0A080) == 0, "and stay apart");
            context.waitTicks(40);
            T.check(t.client(c -> ClientCompat.screen()) == null, "it doesn't open again");
            t.input.pressKey(InputConstants.KEY_K);
            Ui again = new Ui(t);
            T.check(count(again.pixels(), 0xFFF0F0F0) == wool && count(again.pixels(), 0xFFE0A080) == body, "painting it again starts with both");
            Mobs.later(t);

            // a body from an older version, where nobody could paint the clothes
            int[] old = new int[64 * 64];
            Arrays.fill(old, 0xFF30A0E0);
            server.runOnServer(s -> {
                try {
                    var painting = T.type("com.paintedvoid.PaintFiles$Painting").getDeclaredConstructors()[0];
                    painting.setAccessible(true);
                    Object p = painting.newInstance(old, 64, "Old");
                    T.call(T.get(PaintedVoid.class, "paintServer"), "finish", id("mob/drowned"), p);
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
            });
            server.runCommand(TestCompat.command("tp @a 3 -60 5 0 0"));
            Ui drowned = new Ui(t);
            T.check(drowned.key().equals("minecraft:mob/drowned") && count(drowned.pixels(), 0xFF30A0E0) > 100, "only the clothes are missing: " + drowned.key());
            fill(t, drowned, "Clothes", 0xFF805020);
            drowned.finish();
            context.waitForScreen(null);
            context.waitTicks(5);
            T.check("Old".equals(Ui.painterOf(t, "minecraft:mob/drowned")) && !"Old".equals(Ui.painterOf(t, "minecraft:mob_layer_clothes/drowned")), "the body is still by whoever painted it: " + Ui.painterOf(t, "minecraft:mob/drowned"));

            server.runCommand(TestCompat.command("tp @a 3 -58 8 0 0"));
            context.waitTicks(20);
            Mobs.later(t);
            server.runCommand(TestCompat.command("tp @a -5 -58 7.5 0 20"));
            Ui horse = new Ui(t);
            T.check(horse.key().equals("minecraft:mob/horse"), "opens " + horse.key());
            t.shot("layer-painter-horse");
            fill(t, horse, null, 0xFF7A4A20);
            fill(t, horse, "Markings", 0xFFFFFFFF);
            horse.finish();
            context.waitForScreen(null);
            server.runCommand(TestCompat.command("tp @a 0 -59 0 0 5"));
            context.waitTicks(10);
            t.shot("layer-painted");
            server.runCommand(TestCompat.command("effect give @e glowing infinite"));
            context.waitTicks(5);
            t.shot("layer-glowing");
            server.runCommand(TestCompat.command("effect give @e invisibility infinite"));
            context.waitTicks(5);
            t.shot("layer-invisible-effect");
            server.runCommand(TestCompat.command("effect clear @e invisibility"));
            server.runCommand(TestCompat.command("effect clear @e glowing"));
            server.runCommand(TestCompat.command("paintedvoid option hide_unpainted_mobs false"));
            context.waitTicks(5);
            t.shot("layer-shown");
            t.input.resizeWindow(640, 480);
            context.runOnClient(c -> T.<java.util.Set<?>>get(T.type("com.paintedvoid.client.PaintedVoidClient"), "seenMobs").clear());
            server.runCommand(TestCompat.command("tp @a -7 -60 5 0 35"));
            context.waitTicks(5);
            t.input.pressKey(InputConstants.KEY_K);
            new Ui(t);
            t.shot("layer-painter-small");
            Mobs.later(t);
            T.log("history " + context.computeOnClient(c -> T.<List<?>>call(T.type("com.paintedvoid.client.PaintHistory"), "entries").stream().map(e -> T.<net.minecraft.network.chat.Component>call(e, "name").getString()).toList()));
        }

        T.finish();
    }

    private static Mob mob(net.minecraft.server.MinecraftServer s, String tag) {
        for (var e : s.overworld().getAllEntities()) if (e instanceof Mob m && m.entityTags().contains(tag)) return m;
        throw new AssertionError("no " + tag);
    }
}
