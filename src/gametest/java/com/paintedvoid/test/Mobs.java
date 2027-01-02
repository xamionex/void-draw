package com.paintedvoid.test;

import com.paintedvoid.client.compat.ClientCompat;
import com.paintedvoid.test.compat.TestCompat;
import java.util.*;

import com.mojang.blaze3d.platform.InputConstants;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintOption;
import com.paintedvoid.client.*;

import com.paintedvoid.test.compat.TestGame;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Blocks that aren't cubes, the options of the host, and drawing mobs. */
public class Mobs {
    private static Identifier id(String path) {
        return Identifier.withDefaultNamespace(path);
    }

    private static void option(T t, TestSingleplayerContext world, PaintOption option, boolean on) {
        world.getServer().runCommand(TestCompat.command("paintedvoid option " + option.id() + " " + on));
        t.context.waitFor(c -> ClientOptions.is(option) == on, 100);
        t.context.waitTicks(3);
    }

    static void later(T t) {
        for (int i = 0; i < 10 && t.client(c -> ClientCompat.screen() instanceof PaintScreen); i++) {
            t.context.runOnClient(c -> ClientCompat.screen().onClose());
            t.context.waitTicks(3);
        }
    }

    static void breakBlock(TestSingleplayerContext world, int x, int y, int z) {
        world.getServer().runOnServer(s -> s.getPlayerList().getPlayers().getFirst().gameMode.destroyBlock(new BlockPos(x, y, z)));
    }

    /** Writes down how every block is painted, to compare it with other versions: its kind, and the pixels and corners of all sides. Mobs are in a file of their own, with the place of every side in their texture. */
    public static void dumpShapes(ClientGameTestContext context) throws Exception {
        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            List<String> lines = context.computeOnClient(c -> {
                List<String> out = new ArrayList<>();
                for (Identifier key : PaintKeys.blockAndItemKeys()) {
                    if (PaintKeys.faces(key) != 6) continue;
                    BlockShape shape = BlockShape.of(key);
                    StringBuilder used = new StringBuilder();
                    for (int f = 0; f < 6; f++) {
                        int pixels = 0;
                        long hash = 0;
                        for (int i = 0; i < 256; i++) if (shape.uses(f, i % 16, i / 16)) { pixels++; hash = hash * 31 + i; }
                        used.append(' ').append(pixels).append(':').append(Long.toHexString(hash));
                    }
                    out.add(key.getPath() + " " + shape.kind + " " + (shape.model == null ? 0 : shape.model.pieces.length) + " " + shape.mainFace + used);
                    // the same side can be there in several states
                    Set<String> sides = new TreeSet<>();
                    for (var state : PaintKeys.block(key).getStateDefinition().getPossibleStates()) {
                        if (PaintKeys.of(state).equals(key)) sides.addAll(Signs.sides(key, state));
                    }
                    sides.forEach(side -> out.add("  " + side));
                }
                return out;
            });
            java.nio.file.Files.write(java.nio.file.Path.of("shapes.txt"), lines);
            List<String> mobs = context.computeOnClient(c -> {
                List<String> out = new ArrayList<>();
                for (var type : BuiltInRegistries.ENTITY_TYPE) {
                    Entity entity = TestGame.create(type, c.level);
                    for (boolean baby : new boolean[]{false, true}) {
                        if (entity instanceof Mob mob) mob.setBaby(baby);
                        else if (baby) continue;
                        if (entity instanceof Mob mob && mob.isBaby() != baby) continue;
                        Identifier key = entity == null ? null : PaintKeys.of(entity);
                        MobShape.Result r = key == null ? null : T.call(MobShape.class, "of", key, -1);
                        if (r == null) continue;
                        Set<String> sides = new TreeSet<>();
                        for (var f : r.model().faces) sides.add(f.uMin() + "," + f.vMin() + "-" + f.uMax() + "," + f.vMax());
                        out.add(key.getPath() + " " + r.model().texW + "x" + r.model().texH + " " + String.join(" ", sides));
                    }
                }
                return out;
            });
            java.nio.file.Files.write(java.nio.file.Path.of("mobs.txt"), mobs);
        }
    }

    public static void blockShapes(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(false);
        t.input.resizeWindow(1280, 720);
        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            world.getServer().runCommand(TestCompat.command("time set noon"));
            t.waitForChunks(world);
            Map<BlockShape.Kind, List<String>> kinds = context.computeOnClient(c -> {
                Map<BlockShape.Kind, List<String>> all = new TreeMap<>();
                long start = System.nanoTime();
                for (Identifier key : PaintKeys.blockAndItemKeys()) {
                    if (PaintKeys.faces(key) != 6) continue;
                    long one = System.nanoTime();
                    BlockShape s = BlockShape.of(key);
                    int pieces = s.model == null ? 0 : s.model.pieces.length;
                    all.computeIfAbsent(s.kind, k -> new ArrayList<>()).add(key.getPath() + (pieces > 1 ? "(" + pieces + ")" : ""));
                    if (System.nanoTime() - one > 50_000_000) T.log("slow: " + key + " " + (System.nanoTime() - one) / 1000000 + " ms");
                }
                T.log("all shapes: " + (System.nanoTime() - start) / 1000000 + " ms");
                return all;
            });
            kinds.forEach((k, v) -> T.log("kind " + k + " " + v.size() + ": " + String.join(" ", v)));
            Map<String, BlockShape.Kind> expected = Map.of("torch", BlockShape.Kind.SOLID, "sugar_cane", BlockShape.Kind.FLAT, "wheat", BlockShape.Kind.FLAT, "poppy", BlockShape.Kind.FLAT,
                    "rail", BlockShape.Kind.FLAT, "lantern", BlockShape.Kind.SOLID, "stone", BlockShape.Kind.CUBE, "oak_stairs", BlockShape.Kind.PARTIAL, "oak_slab", BlockShape.Kind.PARTIAL);
            expected.forEach((k, v) -> T.check(context.computeOnClient(c -> BlockShape.of(id(k)).kind) == v, k + " is " + v));

            String[] blocks = {"torch", "sugar_cane", "wheat[age=7]", "lantern", "oak_stairs", "rail", "oak_door", "oak_fence"};
            int[] colors = {0xFFE23B3B, 0xFF2E8B3A, 0xFFF5D33A, 0xFF2F5FD0, 0xFF9C6A3C, 0xFF8A8A8A, 0xFF7A3FC9, 0xFFE87BC2};
            for (int i = 0; i < blocks.length; i++) {
                String name = blocks[i].replaceAll("\\[.*", "");
                if (name.equals("sugar_cane")) world.getServer().runCommand(TestCompat.command("setblock 1 -61 3 water"));
                world.getServer().runCommand(TestCompat.command("setblock 0 -61 3 " + (name.equals("wheat") ? "farmland[moisture=7]" : name.equals("sugar_cane") ? "sand" : "stone")));
                world.getServer().runCommand(TestCompat.command("setblock 0 -60 3 " + blocks[i]));
                context.waitTicks(2);
                breakBlock(world, 0, -60, 3);
                Ui ui = new Ui(t);
                T.check(ui.key().equals("minecraft:" + name), "breaking it opens " + ui.key());
                t.input.pressKey(InputConstants.KEY_T);
                context.waitTick();
                t.shot("shape-" + name + "-trace");
                t.input.pressKey(InputConstants.KEY_T);
                int color = colors[i];
                context.runOnClient(c -> {
                    T.set2(ui.screen, "color", color);
                    T.call(ui.screen, "fillFace");
                });
                if (ui.screen.isShape()) {
                    int changed = context.computeOnClient(c -> ui.screen.testShapeClick(0xFFFFFFFF, 25, 12));
                    T.check(changed > 0, "clicking the shape of " + name + " paints " + changed + " pixels");
                }
                context.waitTick();
                t.shot("shape-" + name + "-filled");
                ui.finish();
                if (name.equals("oak_door")) {
                    context.waitFor(c -> ClientCompat.screen() instanceof PaintScreen p && p != ui.screen, 100);
                    T.check(new Ui(t).key().equals("minecraft:top_half/oak_door"), "the top of the door is next");
                    later(t);
                }
                context.waitForScreen(null);
                context.waitTicks(3);
                later(t);
            }
            world.getServer().runCommand(TestCompat.command("setblock 1 -61 3 grass_block"));
            for (int i = 0; i < blocks.length; i++) world.getServer().runCommand(TestCompat.command("setblock " + (i - 4) + " -61 6 " + (i == 2 ? "farmland" : i == 1 ? "sand" : "stone")));
            world.getServer().runCommand(TestCompat.command("setblock -3 -61 7 water"));
            for (int i = 0; i < blocks.length; i++) world.getServer().runCommand(TestCompat.command("setblock " + (i - 4) + " -60 6 " + blocks[i]));
            world.getServer().runCommand(TestCompat.command("fill -4 -58 7 -2 -57 7 stone"));
            world.getServer().runCommand(TestCompat.command("setblock -4 -58 6 wall_torch[facing=north]"));
            world.getServer().runCommand(TestCompat.command("setblock 0 -57 6 stone"));
            world.getServer().runCommand(TestCompat.command("setblock 0 -58 6 lantern[hanging=true]"));
            world.getServer().runCommand(TestCompat.command("tp @a 0 -59 1.5 0 10"));
            t.waitForChunks(world);
            t.shot("shape-world");
            t.hud(true);
            for (String item : new String[]{"torch", "sugar_cane", "lantern", "oak_door", "rail"}) world.getServer().runCommand(TestCompat.command("give @a " + item));
            context.waitTicks(30);
            later(t);
            t.shot("shape-items");
        }
        T.finish();
    }

    private static String painted(int[] px, int color) {
        int x1 = 99, y1 = 99, x2 = -1, y2 = -1, n = 0;
        for (int i = 0; i < 256; i++) {
            if (px[256 + i] != color) continue;
            x1 = Math.min(x1, i % 16);
            y1 = Math.min(y1, i / 16);
            x2 = Math.max(x2, i % 16);
            y2 = Math.max(y2, i / 16);
            n++;
        }
        return x1 + "," + y1 + " to " + x2 + "," + y2 + " " + n;
    }

    private static void expect(String actual, String wanted, String what) {
        T.check(actual.equals(wanted), what + ": " + actual);
    }

    /** The brush, scrolling, and copying with real input. */
    public static void drawing(ClientGameTestContext context) {
        T t = new T(context);
        t.input.resizeWindow(1280, 720);
        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            world.getServer().runCommand(TestCompat.command("setblock 0 -60 3 stone"));
            context.waitTicks(2);
            breakBlock(world, 0, -60, 3);
            Ui ui = new Ui(t);
            int color = ui.color();
            t.move(ui.px(5), ui.py(5));
            t.input.scroll(1);
            t.input.scroll(1);
            context.waitTick();
            T.check(ui.layout("brushSize") == 3, "scrolling up twice gives size " + ui.layout("brushSize"));
            ui.clickPixel(5, 5);
            expect(painted(ui.pixels(), color), "4,4 to 6,6 9", "a 3x3 brush is centred");
            t.shot("draw-1-brush");
            ui.clickPixel(0, 15);
            T.check(ui.pixel(1, 0, 15) == color && ui.pixel(1, 1, 14) == color && ui.pixel(1, 2, 15) == 0, "it's cut off in the corner");
            t.ctrl(InputConstants.KEY_Z);
            t.input.scroll(-20);
            context.waitTick();
            T.check(ui.layout("brushSize") == 1, "scrolling far down gives size " + ui.layout("brushSize"));

            t.input.pressKey(InputConstants.KEY_S);
            context.waitTick();
            ui.dragPixels(6, 6, 3, 4);
            t.shot("draw-2-select");
            T.check(ui.pixel(1, 3, 4) == 0, "selecting doesn't paint");
            t.ctrl(InputConstants.KEY_C);
            t.move(ui.px(12), ui.py(12));
            context.waitTicks(2);
            t.ctrl(InputConstants.KEY_V);
            t.shot("draw-3-pasting");
            ui.clickPixel(1, 14);
            t.shot("draw-4-pasted");
            T.check(ui.pixel(1, 12, 12) == color && T.get(ui.screen, "floating") == null && ui.pixel(1, 1, 14) == 0, "a click next to it pastes");
            int n = Integer.parseInt(painted(ui.pixels(), color).replaceAll(".* ", ""));
            T.check(n == 18, "all 9 pixels were pasted: " + n);
            T.check(ui.pixel(4, 12, 12) == color, "on the other faces too");
            t.ctrl(InputConstants.KEY_Z);
            expect(painted(ui.pixels(), color), "4,4 to 6,6 9", "undo takes the paste back");
            t.ctrl(InputConstants.KEY_V);
            t.input.pressKey(InputConstants.KEY_ESCAPE);
            t.input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitTick();
            T.check(t.client(c -> ClientCompat.screen()) == ui.screen && T.get(ui.screen, "selection") == null, "Esc stops pasting and selecting first");
            t.ctrl(InputConstants.KEY_C);
            ui.finish();
            context.waitForScreen(null);
            context.waitTicks(3);
            later(t);

            // what was copied goes onto another block, and onto a 3D shape
            world.getServer().runCommand(TestCompat.command("setblock 0 -60 3 dirt"));
            context.waitTicks(2);
            breakBlock(world, 0, -60, 3);
            Ui dirt = new Ui(t);
            t.ctrl(InputConstants.KEY_V);
            dirt.clickPixel(2, 13);
            expect(painted(dirt.pixels(), color), "4,4 to 6,6 9", "a whole face lands in the same place on " + dirt.key());
            t.input.pressKey(InputConstants.KEY_S);
            dirt.dragPixels(4, 4, 5, 5);
            t.ctrl(InputConstants.KEY_C);
            dirt.finish();
            context.waitForScreen(null);
            context.waitTicks(3);
            later(t);
            world.getServer().runCommand(TestCompat.command("setblock 0 -60 3 lantern"));
            context.waitTicks(2);
            breakBlock(world, 0, -60, 3);
            Ui lantern = new Ui(t);
            double x = lantern.layout("viewX") + lantern.layout("viewSize") * 0.45, y = lantern.layout("viewY") + lantern.layout("viewSize") * 0.75;
            t.move(x, y);
            context.waitTicks(2);
            t.ctrl(InputConstants.KEY_V);
            t.shot("draw-5-shape-pasting");
            t.input.pressKey(InputConstants.KEY_RETURN);
            T.check(T.get(lantern.screen, "floating") == null, "Enter pastes too");
            int count = 0;
            for (int p : lantern.pixels()) if (p == color) count++;
            T.check(count == 4, "pasted onto the lantern: " + count);
            t.input.pressKey(InputConstants.KEY_S);
            t.drag(x, y, x + 10, y + 5, 4);
            T.check(T.get(lantern.screen, "selection") != null, "selected on the lantern: " + T.get(lantern.screen, "selection"));
            t.shot("draw-6-shape-selected");
            later(t);

            // the lowest window there is
            t.input.resizeWindow(854, 480);
            world.getServer().runCommand(TestCompat.command("setblock 0 -60 3 oak_door"));
            context.waitTicks(2);
            breakBlock(world, 0, -60, 3);
            Ui door = new Ui(t);
            t.shot("draw-7-low");
            T.check(t.client(c -> ClientCompat.screen().children().stream().allMatch(b -> !(b instanceof net.minecraft.client.gui.components.AbstractWidget w) || w.getY() + w.getHeight() <= ClientCompat.screen().height)), "all buttons fit");

            int before = t.client(c -> ClientCompat.screen().children().size());
            t.input.pressKey(InputConstants.KEY_T);
            context.waitTick();
            t.shot("draw-8-trace");
            double[] slider = t.client(c -> {
                for (var w : ClientCompat.screen().children())
                    if (w instanceof net.minecraft.client.gui.components.AbstractSliderButton s && s.getMessage().getString().matches("[0-9]+%")) return new double[]{s.getX(), s.getY() + s.getHeight() / 2.0, s.getWidth()};
                return null;
            });
            T.check(slider != null, "tracing shows a slider");
            T.check(t.client(c -> ClientCompat.screen().children().stream().allMatch(b -> !(b instanceof net.minecraft.client.gui.components.AbstractWidget w) || w.getY() + w.getHeight() <= ClientCompat.screen().height)), "all buttons still fit");
            t.drag(slider[0] + slider[2] / 2, slider[1], slider[0] + slider[2] - 1, slider[1], 5);
            T.check(T.<Float>get(door.screen, "traceOpacity") > 0.95f, "dragging it changes the opacity: " + T.get(door.screen, "traceOpacity"));
            t.move(door.px(8), door.py(20));
            t.shot("draw-9-trace-full");
            t.drag(slider[0] + slider[2] - 5, slider[1], slider[0] + 15, slider[1], 5);
            t.move(door.px(8), door.py(20));
            t.shot("draw-10-trace-low");
            t.input.pressKey(InputConstants.KEY_T);
            context.waitTick();
            T.check(t.client(c -> ClientCompat.screen().children().size()) == before, "it disappears when tracing is off");
        }
        T.finish();
    }

    public static void hiding(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);
        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            world.getServer().runCommand(TestCompat.command("time set noon"));
            for (String s : new String[]{"fill -3 -61 5 0 -61 8 water", "fill 2 -61 5 4 -61 8 lava", "setblock -4 -60 5 oak_leaves[persistent=true]", "setblock 1 -60 6 chest", "setblock 1 -60 4 torch",
                    "setblock 5 -60 5 glass", "setblock 5 -60 7 red_bed", "summon cow 0 -60 10 {NoAI:1b}"}) world.getServer().runCommand(TestCompat.command(s));
            world.getServer().runCommand(TestCompat.command("tp @a 0.5 -58 0 0 25"));
            world.getServer().runCommand(TestCompat.command("give @a diamond_sword"));
            context.waitTicks(30);
            later(t);
            t.waitForChunks(world);
            t.shot("hide-1-on");
            option(t, world, PaintOption.HIDE_UNPAINTED_BLOCKS, false);
            context.waitTicks(10);
            t.waitForChunks(world);
            t.shot("hide-2-off");
            CompletableReload.run(context);
            t.waitForChunks(world);
            t.shot("hide-3-off-reloaded");
            option(t, world, PaintOption.HIDE_UNPAINTED_BLOCKS, true);
            context.waitTicks(10);
            t.waitForChunks(world);
            t.shot("hide-4-on-again");
            boolean modMenu = net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("modmenu");
            if (modMenu) openModMenu(t);
            else {
                context.setScreen(() -> new net.minecraft.client.gui.screens.PauseScreen(true));
                context.waitTicks(3);
                t.shot("hide-5-pause");
                double[] button = t.client(c -> {
                    var b = widget(ClientCompat.screen(), "Void Paint...");
                    return new double[]{b.getX() + 20, b.getY() + 10};
                });
                t.click(button[0], button[1]);
            }
            context.waitForScreen(OptionsScreen.class);
            T.log("options opened with " + (modMenu ? "Mod Menu" : "the pause menu"));
            context.waitTicks(2);
            t.shot("hide-5-options");
            boolean before = ClientOptions.is(PaintOption.DRAW_MOBS);
            t.move(t.client(c -> ClientCompat.screen().width / 2.0), t.client(c -> ClientCompat.screen().height / 2.0));

            // rows have no position before they come into sight
            for (int i = 0; i < 40 && t.client(c -> widget(ClientCompat.screen(), "Must Draw Mobs").getY() == 0 || widget(ClientCompat.screen(), "Must Draw Mobs").getY() > ClientCompat.screen().height * 0.6); i++) {
                t.input.scroll(-1);
                context.waitTick();
            }

            double[] at = t.client(c -> {
                var b = widget(ClientCompat.screen(), "Must Draw Mobs");
                return new double[]{b.getX() + 20, b.getY() + 10};
            });
            t.click(at[0], at[1]);
            context.waitTicks(5);
            T.check(ClientOptions.is(PaintOption.DRAW_MOBS) != before, "clicking an option changes it");
            boolean now = ClientOptions.is(PaintOption.DRAW_MOBS);
            t.input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitTicks(2);
            T.check(!(t.client(c -> ClientCompat.screen()) instanceof OptionsScreen), "Esc closes it");
            context.setScreen(() -> null);
            context.waitTicks(10);
            // the server sends all of its options after a change, so this shows whether it has the first one too
            option(t, world, PaintOption.HIDE_UNPAINTED_MOBS, false);
            T.check(ClientOptions.is(PaintOption.DRAW_MOBS) == now, "the server has the change too");
        }
        context.runOnClient(c -> ClientPaints.clear());
        T.check(!ClientOptions.is(PaintOption.DRAW_MOBS) && ClientOptions.is(PaintOption.HIDE_UNPAINTED_MOBS), "mobs look normal until a server sends its options, which those without the mod never do");
        context.setScreen(() -> new OptionsScreen(null));
        context.waitTicks(3);
        t.shot("hide-6-options-no-world");
        context.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
        T.finish();
    }

    private static net.minecraft.client.gui.components.AbstractWidget widget(net.minecraft.client.gui.components.events.ContainerEventHandler in, String label) {
        for (var child : in.children()) {
            if (child instanceof net.minecraft.client.gui.components.AbstractWidget w && w.getMessage().getString().startsWith(label)) return w;
            if (child instanceof net.minecraft.client.gui.components.events.ContainerEventHandler c) {
                var found = widget(c, label);
                if (found != null) return found;
            }
        }
        return null;
    }

    /** Gets the screen the way that the settings button of Mod Menu does. */
    private static void openModMenu(T t) {
        t.context.setScreen(() -> {
            try {
                return (net.minecraft.client.gui.screens.Screen) Class.forName("com.terraformersmc.modmenu.ModMenu")
                        .getMethod("getConfigScreen", String.class, net.minecraft.client.gui.screens.Screen.class)
                        .invoke(null, "paintedvoid", new net.minecraft.client.gui.screens.PauseScreen(true));
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
    }

    /** Reloads resources, which rebuilds the texture of all blocks. */
    private static final class CompletableReload {
        static void run(ClientGameTestContext context) {
            var reload = context.computeOnClient(c -> c.reloadResourcePacks());
            context.waitFor(c -> reload.isDone() && TestCompat.noOverlay(c), 1200);
            context.waitTicks(5);
        }
    }

    private static Mob mob(net.minecraft.server.MinecraftServer s, String tag) {
        for (Entity e : s.overworld().getAllEntities()) if (e.entityTags().contains(tag)) return (Mob) e;
        throw new AssertionError("no mob " + tag);
    }

    private static ServerPlayer player(net.minecraft.server.MinecraftServer s) {
        return s.getPlayerList().getPlayers().getFirst();
    }

    public static void mobs(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(false);
        t.input.resizeWindow(1280, 720);
        try (TestSingleplayerContext world = Features.defaultWorld(context)) {
            var server = world.getServer();
            T.check(ClientOptions.is(PaintOption.DRAW_MOBS), "mobs are drawn by default");
            option(t, world, PaintOption.DRAW_MOBS, false);
            server.runCommand(TestCompat.command("time set noon"));
            server.runCommand(TestCompat.command("difficulty easy"));
            server.runCommand(TestCompat.command("gamerule spawn_mobs false"));
            // Picking up the drops of a mob would open their painter.
            server.runCommand(TestCompat.command("gamerule mob_drops false"));
            T.check(ClientOptions.is(PaintOption.INVULNERABLE_WHILE_DRAWING) && ClientOptions.is(PaintOption.INVULNERABLE_MOBS), "both are invulnerable by default");
            server.runCommand(TestCompat.command("gamemode survival @a"));
            t.waitForChunks(world);

            // can the painter show every kind of mob?
            List<String> report = context.computeOnClient(c -> {
                List<String> out = new ArrayList<>();
                for (var type : BuiltInRegistries.ENTITY_TYPE) {
                    if (!(TestGame.create(type, c.level) instanceof Mob mob)) continue;
                    for (boolean baby : new boolean[]{false, true}) {
                        mob.setBaby(baby);
                        if (mob.isBaby() != baby) continue;
                        Identifier key = PaintKeys.of(mob);
                        if (key == null) { out.add("NOKEY " + type); continue; }
                        MobShape.Result r = T.call(MobShape.class, "of", key, -1);
                        if (r == null) out.add("NONE " + key);
                        else out.add(key.getPath() + " " + r.model().texW + "x" + r.model().texH + " " + r.model().faces.size() + " " + Arrays.toString(r.model().pieces) + (r.reference() == null ? " NOREF" : ""));
                    }
                }
                return out;
            });
            report.forEach(r -> T.log("mob " + r));
            T.check(report.stream().noneMatch(r -> r.startsWith("NONE")), "all mobs can be shown");

            // a painted wall with unpainted mobs in front: they have to look like the sky
            server.runCommand(TestCompat.command("fill -6 -60 9 6 -55 9 stone"));
            Paint.send(server, "minecraft:stone", Paint.pattern("minecraft:stone", (f, x, y) -> (x / 4 + y / 4) % 2 == 0 ? 0xFFB04040 : 0xFFE0C060));
            Paint.send(server, "minecraft:grass_block", Paint.pattern("minecraft:grass_block", (f, x, y) -> 0xFF4C9A40));
            String[] kinds = {"cow", "zombie", "sheep", "creeper", "villager", "slime"};
            for (int i = 0; i < kinds.length; i++)
                server.runCommand(TestCompat.command("summon " + kinds[i] + " " + (i * 2 - 5) + " -60 7 {NoAI:1b,PersistenceRequired:1b,Rotation:[180f,0f],Tags:[\"" + kinds[i] + "\"]" + (kinds[i].equals("slime") ? ",Size:1" : "") + "}"));
            server.runCommand(TestCompat.command("effect give @e fire_resistance infinite"));
            server.runCommand(TestCompat.command("tp @a 0 -60 0 0 0"));
            context.waitTicks(10);
            t.waitForChunks(world);
            t.shot("mob-1-normal");
            option(t, world, PaintOption.DRAW_MOBS, true);
            t.shot("mob-2-sky");
            for (boolean fog : new boolean[]{true, false}) {
                context.runOnClient(c -> T.log("improved fog " + T.toggleFog(c, fog)));
                context.waitTicks(5);
                t.shot("mob-2-sky-fog-" + fog);
            }
            option(t, world, PaintOption.HIDE_UNPAINTED_MOBS, false);
            t.shot("mob-3-shown");
            option(t, world, PaintOption.HIDE_UNPAINTED_MOBS, true);

            // walking up to a cow
            server.runCommand(TestCompat.command("summon cow 0 -60 3 {Tags:[\"near\"],Rotation:[180f,0f]}"));
            server.runCommand(TestCompat.command("tp @a 0 -60 1 0 35"));
            Ui ui = new Ui(t);
            T.check(ui.key().equals("minecraft:mob/cow"), "looking at a cow opens " + ui.key());
            t.input.pressKey(InputConstants.KEY_T);
            context.waitTick();
            t.shot("mob-4-cow-trace");
            t.input.pressKey(InputConstants.KEY_T);
            double[] at = server.computeOnServer(s -> new double[]{mob(s, "near").getX(), mob(s, "near").getZ(), mob(s, "near").tickCount});
            context.waitTicks(60);
            double[] now = server.computeOnServer(s -> new double[]{mob(s, "near").getX(), mob(s, "near").getZ(), mob(s, "near").tickCount});
            T.check(Arrays.equals(at, now), "it holds still: " + Arrays.toString(at) + " " + Arrays.toString(now));
            T.check(server.computeOnServer(s -> {
                Mob cow = mob(s, "near");
                float health = cow.getHealth();
                TestGame.hurt(cow, s.overworld().damageSources().generic(), 3);
                return cow.getHealth() == health;
            }), "it can't be hurt");
            T.check(hurt(world, false), "neither can the player");
            option(t, world, PaintOption.INVULNERABLE_WHILE_DRAWING, false);
            T.check(!hurt(world, false), "unless that's turned off");
            T.check(!hurt(world, true), "the void always hurts");
            option(t, world, PaintOption.INVULNERABLE_WHILE_DRAWING, true);
            later(t);
            context.waitTicks(20);
            T.check(t.client(c -> ClientCompat.screen()) == null, "after Later it doesn't open again");
            T.check(server.computeOnServer(s -> mob(s, "near").tickCount) > now[2], "and the cow moves again");
            T.check(!hurt(world, false), "and the player can be hurt");
            server.runCommand(TestCompat.command("data merge entity @e[tag=near,limit=1] {NoAI:1b}"));
            server.runCommand(TestCompat.command("tp @e[tag=near] 0 -60 3 180 0"));
            server.runCommand(TestCompat.command("tp @a 0 -60 1 0 35"));
            context.waitTicks(5);
            t.input.pressKey(InputConstants.KEY_K);
            Ui again = new Ui(t);
            T.check(again.key().equals("minecraft:mob/cow"), "K opens it: " + again.key());
            context.runOnClient(c -> {
                again.screen.testShapeFill(-1, 0xFF9C6A3C);
                again.screen.testShapeClick(0xFFFFFFFF, 25, 12);
            });
            context.waitTicks(2);
            t.shot("mob-5-cow-filled");
            again.finish();
            context.waitForScreen(null);
            context.waitTicks(5);
            later(t);
            T.check(t.client(c -> ClientPaints.get(id("mob/cow"))) != null, "the cow is painted");
            server.runCommand(TestCompat.command("tp @a 0 -60 0 0 0"));
            server.runCommand(TestCompat.command("kill @e[tag=near]"));
            context.waitTicks(30);
            t.shot("mob-6-cow-painted");

            // repainting has to change its texture
            server.runCommand(TestCompat.command("tp @a -5 -60 5 0 35"));
            context.waitTicks(3);
            t.input.pressKey(InputConstants.KEY_K);
            Ui third = new Ui(t);
            context.runOnClient(c -> third.screen.testShapeFill(-1, 0xFF2F5FD0));
            third.finish();
            context.waitForScreen(null);
            server.runCommand(TestCompat.command("tp @a 0 -60 0 0 0"));
            context.waitTicks(5);
            t.shot("mob-7-cow-repainted");

            // a real hit, a baby, and an arrow
            server.runCommand(TestCompat.command("summon creeper 0 -60 2.5 {Tags:[\"boom\"],Fuse:30s,ignited:1b}"));
            server.runCommand(TestCompat.command("tp @a 0 -60 0.8 0 30"));
            Ui creeper = new Ui(t);
            T.check(creeper.key().equals("minecraft:mob/creeper"), "creeper: " + creeper.key());
            context.waitTicks(60);
            T.check(server.computeOnServer(s -> mob(s, "boom") instanceof Creeper c && c.isAlive()), "a lit creeper waits while it's drawn");
            t.shot("mob-8-creeper");
            server.runCommand(TestCompat.command("kill @e[tag=boom]"));
            later(t);
            T.check(server.computeOnServer(s -> {
                Mob zombie = mob(s, "zombie");
                player(s).damageCooldownTime = 0;
                zombie.setBaby(true);
                TestGame.hurt(player(s), s.overworld().damageSources().mobAttack(zombie), 2);
                return true;
            }), "hit by a baby zombie");
            Ui baby = new Ui(t);
            T.check(baby.key().equals("minecraft:mob_baby/zombie"), "opens " + baby.key());
            t.input.pressKey(InputConstants.KEY_T);
            context.waitTick();
            t.shot("mob-9-baby");
            later(t);
            server.runOnServer(s -> {
                Mob sheep = mob(s, "sheep");
                var arrow = new Arrow(net.minecraft.world.entity.EntityTypes.ARROW, s.overworld());
                TestGame.hurt(sheep, s.overworld().damageSources().arrow(arrow, player(s)), 1);
            });
            Ui sheep = new Ui(t);
            T.check(sheep.key().equals("minecraft:mob/sheep"), "shooting a sheep opens " + sheep.key());
            later(t);
            option(t, world, PaintOption.DRAW_MOBS, false);
            context.waitTicks(25);
            T.check(server.computeOnServer(s -> {
                for (Entity e : s.overworld().getAllEntities()) if (e.entityTags().contains("boom")) return false;
                return true;
            }), "the creeper is gone after dying");
            t.shot("mob-10-off-again");
            option(t, world, PaintOption.DRAW_MOBS, true);
            var save = world.getWorldSave().getSaveDirectory().resolve("paintedvoid");
            T.check(java.nio.file.Files.exists(save.resolve("minecraft__mob~cow.png")), "the painting is saved");
            T.check(java.nio.file.Files.exists(save.resolve("options.properties")), "so are the options");
            largest(t, world);
        }
        T.finish();
    }

    /** The biggest painting has to fit through the network. */
    private static void largest(T t, TestSingleplayerContext world) {
        // picking up what they drop would open another painter
        world.getServer().runCommand(TestCompat.command("gamerule mob_drops false"));
        world.getServer().runCommand(TestCompat.command("kill @e[type=!player]"));
        world.getServer().runCommand(TestCompat.command("summon sniffer 0 -60 3.5 {NoAI:1b,Rotation:[180f,0f]}"));
        world.getServer().runCommand(TestCompat.command("tp @a 0 -60 1 0 10"));
        Ui ui = new Ui(t);
        T.check(ui.key().equals("minecraft:mob/sniffer"), "sniffer: " + ui.key());
        t.context.runOnClient(c -> ui.screen.testPattern(0xFF9AA3AD, 0xFFB01E1E));
        t.context.waitTicks(3);
        t.shot("mob-11-sniffer");
        ui.finish();
        t.context.waitFor(c -> ClientPaints.get(id("mob/sniffer")) != null, 100);
        T.log("sniffer painting: " + t.client(c -> ClientPaints.get(id("mob/sniffer")).length) + " pixels");
    }

    /** @return whether the damage was ignored */
    private static boolean hurt(TestSingleplayerContext world, boolean theVoid) {
        return world.getServer().computeOnServer(s -> {
            LivingEntity p = player(s);
            p.setHealth(20);
            p.damageCooldownTime = 0;
            var sources = s.overworld().damageSources();
            TestGame.hurt(p, theVoid ? sources.fellOutOfWorld() : sources.generic(), 2);
            boolean ignored = p.getHealth() == 20;
            p.setHealth(20);
            p.damageCooldownTime = 0;
            return ignored;
        });
    }
}
