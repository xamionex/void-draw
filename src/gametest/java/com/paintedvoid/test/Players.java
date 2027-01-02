package com.paintedvoid.test;

import com.paintedvoid.test.mixin.HudAccessor;
import com.paintedvoid.test.mixin.ConnectionAccessor;
import com.paintedvoid.test.compat.Speed;
import com.paintedvoid.test.compat.TestCompat;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.locks.LockSupport;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Two players on one server, each in a client of their own. Both run the same test at the same time and wait for each other with files, which minecraft-pack-test.py starts with --players.
 * One of them can be without the mod, so nothing here refers to classes of the mod. Ui does, but it is only loaded when it is used.
 */
public class Players {
    private static final String[] NAMES = {"Singer", "Second"};
    private static final int[] COLOURS = {0xFFE23B3B, 0xFF2F5FD0};
    private static final int[] SWATCHES = {8, 14};
    private static final String NOTHING = "nothing";
    private static final List<String> ITEMS = List.of("coal", "charcoal", "diamond", "emerald", "lapis_lazuli", "quartz", "raw_iron", "iron_ingot", "raw_copper", "copper_ingot", "raw_gold", "gold_ingot",
            "netherite_ingot", "netherite_scrap", "wooden_sword", "stone_sword", "iron_sword", "golden_sword", "diamond_sword", "bow", "arrow", "compass", "clock", "spyglass",
            "glowstone_dust", "gunpowder", "blaze_rod", "blaze_powder", "slime_ball", "egg", "sugar", "ink_sac", "rabbit_hide", "name_tag", "lead", "saddle");
    private static final List<String> BLOCKS = List.of("cobblestone", "oak_planks", "spruce_planks", "birch_planks", "jungle_planks", "acacia_planks", "bricks", "bookshelf", "obsidian", "iron_block", "gold_block", "diamond_block",
            "emerald_block", "lapis_block", "coal_block", "netherrack", "end_stone", "purpur_block", "prismarine", "sea_lantern", "glowstone", "clay", "melon", "pumpkin");

    private final ClientGameTestContext context;
    private final T t;
    private final Path shared = Path.of(System.getProperty("paintedvoid.shared"));
    private final int me;
    private final boolean first;
    /** The block in front of this player. */
    private final BlockPos spot;
    private int meetings;

    /** Every painter that was on the screen: the thing, and the first and last tick in which it was seen, in milliseconds. */
    private final List<Object[]> opened = new ArrayList<>();
    private final List<String> painted = new ArrayList<>();
    private Object lastScreen;

    private Players(ClientGameTestContext context) {
        Speed.fast = false;
        this.context = context;
        this.t = new T(context);
        this.me = List.of(NAMES).indexOf(t.client(client -> client.getUser().getName()));
        this.first = me == 0;
        this.spot = new BlockPos(first ? 2 : 22, -60, 3);
        t.hud(true);
        t.input.resizeWindow(1280, 720);
        context.runOnClient(client -> {
            // The other client needs the graphics card too, and maybe someone who is playing a real game.
            client.options.framerateLimit().set(30);
            client.options.renderDistance().set(2);
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            String key = T.painting(client);
            long now = System.currentTimeMillis();

            if (key == null) {
                lastScreen = null;
            } else if (TestCompat.screen() != lastScreen) {
                lastScreen = TestCompat.screen();
                opened.add(new Object[] {key, now, now});
            } else {
                opened.getLast()[2] = now;
            }
        });
    }

    private interface Scene {
        void play();
    }

    private static void play(Players players, Scene... scenes) {
        try {
            players.t.join("127.0.0.1:25598");
            players.command("gamemode creative", "gamerule block_drops false", "gamerule spawn_mobs false", "gamerule advance_time false", "time set noon");
            players.stand();

            for (Scene scene : scenes) {
                players.meet("");
                scene.play();
                players.cleanUp();
            }

            players.meet("");
        } catch (Throwable e) {
            players.write("failed", String.valueOf(e));
            throw e;
        }

        players.t.leave();
        T.finish();
    }

    public static void twoPlayers(ClientGameTestContext context) {
        Players p = new Players(context);
        play(p, p::noMobs, p::sameBlock, p::queue, p::backOut, p::pass, p::brokenBlocks, p::lostConnection, p::rushItems, p::rushBlocks, p::compare);
    }

    /** The second player does not have the mod. */
    public static void withoutMod(ClientGameTestContext context) {
        Players p = new Players(context);
        play(p, p::noMod);
    }

    // ---------------------------------------------------------------- scenes

    private void option(String name, boolean value) {
        context.runOnClient(client -> {
            for (Object option : T.type("com.paintedvoid.PaintOption").getEnumConstants()) {
                if (option.toString().equals(name)) {
                    T.call(T.type("com.paintedvoid.client.ClientOptions"), "change", option, value);
                }
            }
        });
    }

    /** A mob that comes by could open the painter too, and filling it leaves the parts of its texture empty that don't show. */
    private void noMobs() {
        if (first) {
            option("DRAW_MOBS", false);
        }

        seconds(1);
        meet("");
    }

    /** Both break the same kind of block at the same moment. */
    private void sameBlock() {
        int[] opens = new int[2];

        for (int round = 1; round <= 10; round++) {
            place("stone");
            together();
            breakIt();
            String key = painter(1.5);
            String[] keys = meet(key);
            String[] messages = meet(message());
            int winner = keys[0].equals(NOTHING) ? 1 : 0;
            opens[winner]++;
            check(keys[winner].equals("minecraft:stone") && keys[1 - winner].equals(NOTHING), "round " + round + ": breaking the same block at once opens one painter: " + String.join(", ", keys));
            check(messages[1 - winner].equals(NAMES[winner] + " is painting Stone right now!"), "round " + round + ": the other one is told who paints it: " + messages[1 - winner]);

            // Backing out makes it free again.
            if (me == winner) {
                close();
            }

            meet("");

            if (me != winner) {
                place("stone");
                breakIt();
                key = painter(1.5);
            }

            keys = meet(me == winner ? painter(0.2) : key);
            check(keys[1 - winner].equals("minecraft:stone") && keys[winner].equals(NOTHING), "round " + round + ": after one of them backs out, the other one can paint it: " + String.join(", ", keys));

            if (me != winner && round < 10) {
                close();
            } else if (me != winner) {
                paint();
            }

            meet("");
        }

        T.log("who was first: " + opens[0] + " times " + NAMES[0] + ", " + opens[1] + " times " + NAMES[1]);
        place("stone");
        breakIt();
        String[] keys = meet(painter(1.5));
        String[] messages = meet(message());
        check(keys[0].equals(NOTHING) && keys[1].equals(NOTHING) && messages[0].isEmpty() && messages[1].isEmpty(), "a painted block is not asked for again: " + String.join(", ", keys));
    }

    /** Others can paint what is only waiting for someone. */
    private void queue() {
        if (first) {
            give("stick", "apple", "bread");
            expect("item/stick", 3, "the first of three new items opens");
            seconds(1.5);
        }

        meet("");

        if (!first) {
            give("apple");
            expect("item/apple", 3, "someone else can paint what is only waiting for the first player");
        }

        meet("");

        if (first) {
            paint();
            expect("item/bread", 3, "what someone else is painting right now is left out");
            t.shot("players-01-first");
        } else {
            t.shot("players-01-second");
        }

        meet("");
        paint();
        expect(null, 3, "nothing opens again once it is painted");
        meet("");
        checkPainter("item/stick", 0);
        checkPainter("item/apple", 1);
        checkPainter("item/bread", 0);
    }

    /** Someone closes the painter of an item. */
    private void backOut() {
        if (first) {
            give("bowl", "feather", "flint");
            expect("item/bowl", 3, "the first of three new items opens");
            seconds(1.5);
        }

        meet("");

        if (!first) {
            give("feather");
            expect("item/feather", 3, "someone else takes the second one");
        }

        meet("");

        if (first) {
            paint();
            expect("item/flint", 3, "so the first player gets the third one");
        }

        meet("");

        if (!first) {
            close();
        }

        meet("");

        if (first) {
            paint();
            expect("item/feather", 3, "what someone backed out of opens for the one who still has it");
        } else {
            expect(null, 3, "but not for the one who backed out");
        }

        meet("");

        if (first) {
            paint();
        }

        meet("");
        checkPainter("item/feather", 0);
    }

    /** Someone leaves an item to the others. */
    private void pass() {
        if (first) {
            give("clay_ball");
            expect("item/clay_ball", 3, "a new item opens");
            context.runOnClient(client -> T.call(TestCompat.screen(), "pass"));
            expect(null, 2.5, "it doesn't come back to the one who left it to someone else");
        }

        meet("");

        if (!first) {
            give("clay_ball");
            expect("item/clay_ball", 3, "someone else can paint it");
            paint();
        }

        meet("");
        checkPainter("item/clay_ball", 1);
    }

    /** Several blocks that break at once, like with lag or with mods that cut down whole trees. */
    private void brokenBlocks() {
        if (first) {
            BlockPos next = spot.east();
            command("setblock " + at(spot) + " granite", "setblock " + at(next) + " diorite");
            context.waitFor(client -> !client.level.getBlockState(spot).isAir() && !client.level.getBlockState(next).isAir(), 100);
            context.runOnClient(client -> {
                client.gameMode.startDestroyBlock(spot, Direction.NORTH);
                client.gameMode.startDestroyBlock(next, Direction.NORTH);
            });
            expect("granite", 2, "the first of two broken blocks opens");
        }

        meet("");

        if (!first) {
            place("diorite");
            breakIt();
            expect("diorite", 2, "someone else can paint the second one meanwhile");
            check(message().isEmpty(), "without being told that someone else does: " + message());
        }

        meet("");

        if (first) {
            paint();
            expect(null, 2, "nothing opens while someone else paints the rest");
        }

        meet("");

        if (!first) {
            close();
        }

        meet("");

        if (first) {
            expect(null, 2, "broken blocks do not come back on their own");
            place("diorite");
            breakIt();
            expect("diorite", 2, "but breaking one again asks");
            close();
        }
    }

    /** The connection of someone who is painting breaks down. */
    private void lostConnection() {
        if (first) {
            give("leather", "paper");
            expect("item/leather", 3, "the first of two new items opens");
            seconds(1.5);
        }

        meet("");

        if (!first) {
            give("leather");
            expect(null, 2.5, "nothing opens for someone else as long as it is being painted");
        }

        meet("");

        if (first) {
            // Without a word to the server, like a crash.
            context.runOnClient(client -> ((ConnectionAccessor) client.player.connection.getConnection()).getChannel().close());
            context.waitFor(client -> client.level == null, 200);
            T.log("disconnected, the screen is " + t.client(client -> TestCompat.screen().getClass().getSimpleName()));
        } else {
            expect("item/leather", 4, "after a lost connection someone else can paint it");
        }

        meet("");

        if (first) {
            t.join("127.0.0.1:25598");
            expect("item/paper", 4, "after joining again, what someone else is painting now is left out");
        }

        meet("");
        paint();
        expect(null, 3, "both are done");
        meet("");
        checkPainter("item/leather", 1);
        checkPainter("item/paper", 0);
    }

    /** Both have the same things and paint as fast as they can. */
    private void rushItems() {
        for (int i = 0; i < ITEMS.size(); i++) {
            command("item replace entity @s " + (i < 9 ? "hotbar." + i : "inventory." + (i - 9)) + " with " + ITEMS.get(i));
        }

        int before = painted.size();

        while (!painter(4).equals(NOTHING)) {
            paint();
        }

        String[] counts = meet(Integer.toString(painted.size() - before));
        check(ITEMS.stream().allMatch(item -> Ui.painterOf(t, "item/" + item) != null), "all " + ITEMS.size() + " items are painted");
        check(Integer.parseInt(counts[0]) + Integer.parseInt(counts[1]) == ITEMS.size() && !counts[0].equals("0") && !counts[1].equals("0"), "and each of them once: " + counts[0] + " and " + counts[1]);
    }

    /** Both break blocks as fast as they can, often the same ones, and paint some of them. */
    private void rushBlocks() {
        Random random = new Random(me);
        long end = System.currentTimeMillis() + 60_000;
        int busy = 0;
        int tries = 0;

        while (System.currentTimeMillis() < end) {
            // Every second and a half there is another one that both prefer.
            Random common = new Random(System.currentTimeMillis() / 1500);
            List<String> left = BLOCKS.stream().filter(block -> Ui.painterOf(t, block) == null).toList();

            if (left.isEmpty()) {
                break;
            }

            place(left.get((random.nextInt(3) > 0 ? common : random).nextInt(left.size())));
            breakIt();
            tries++;

            if (!painter(0.4).equals(NOTHING)) {
                if (random.nextInt(6) == 0) {
                    paint();
                } else {
                    close();
                }
            } else if (message().contains("is painting")) {
                busy++;
            }
        }

        seconds(1);
        close();
        String[] results = meet(tries + " tries, " + busy + " times someone else was painting it");
        T.log("breaking blocks: " + String.join("; ", results));
    }

    /** Was anything open for both at once, and was a painting lost? */
    private void compare() {
        StringBuilder lines = new StringBuilder();
        context.runOnClient(client -> opened.forEach(o -> lines.append(o[0]).append(' ').append(o[1]).append(' ').append(o[2]).append('\n')));
        write("opened-" + me, lines.toString());
        write("painted-" + me, String.join("\n", painted));
        meet("");
        List<String> mine = read("opened-0").lines().toList();
        List<String> theirs = read("opened-1").lines().toList();
        int both = 0;

        for (String line : mine) {
            String[] a = line.split(" ");

            for (String other : theirs) {
                String[] b = other.split(" ");

                if (a[0].equals(b[0]) && Long.parseLong(a[1]) <= Long.parseLong(b[2]) && Long.parseLong(b[1]) <= Long.parseLong(a[2])) {
                    T.log("open for both at once: " + line + ", " + other);
                    both++;
                }
            }
        }

        check(both == 0, "no painter was open for both at once: " + mine.size() + " and " + theirs.size() + " painters, " + both + " of them for both");
        int lost = 0;
        StringBuilder lostKeys = new StringBuilder();
        List<String> all = new ArrayList<>();
        String counts = "";

        for (int player = 0; player < 2; player++) {
            List<String> keys = read("painted-" + player).lines().filter(line -> !line.isEmpty()).toList();
            all.addAll(keys);
            counts += keys.size() + " by " + NAMES[player] + (player == 0 ? ", " : "");

            for (String key : keys) {
                if (!NAMES[player].equals(Ui.painterOf(t, key)) || !Ui.isFilledWith(t, key, COLOURS[player])) {
                    T.log("the painting of " + key + " by " + NAMES[player] + " was lost, now it is by " + Ui.painterOf(t, key));
                    lost++;
                    lostKeys.append(' ').append(key);
                }
            }
        }

        check(lost == 0, "every finished painting was kept: " + counts + ", " + lost + " lost" + lostKeys);
        check(all.stream().distinct().count() == all.size(), "nothing was painted twice: " + all.stream().filter(key -> Collections.frequency(all, key) > 1).distinct().toList());
    }

    /** Players without the mod cannot paint, so nothing may wait for them. */
    private void noMod() {
        boolean mod = FabricLoader.getInstance().isModLoaded("paintedvoid");
        check(mod == first, "only the first player has the mod: " + mod);

        if (!first) {
            give("stick");
            place("stone");
            breakIt();
            seconds(2.5);
        }

        meet("");

        if (first) {
            give("stick");
            expect("item/stick", 3, "an item opens although someone without the mod had it first");
            paint();
            place("stone");
            breakIt();
            expect("stone", 2, "so does a block that someone without the mod broke first");
            check(message().isEmpty(), "nobody is said to be painting it: " + message());
            paint();
        }

        meet("");
        seconds(1);
        t.shot("players-02-" + (first ? "first" : "second"));
        check(t.client(client -> client.level != null), "and both are still on the server");
    }

    // ---------------------------------------------------------------- helpers

    private void check(boolean condition, String what) {
        T.check(condition, NAMES[me] + ": " + what);
    }

    /** Checks what opens within some time, or that nothing does. */
    private void expect(String thing, double seconds, String what) {
        String key = painter(seconds);
        check(key.equals(thing == null ? NOTHING : "minecraft:" + thing), what + ": " + key);
    }

    private void checkPainter(String thing, int player) {
        String painter = Ui.painterOf(t, thing);
        check(NAMES[player].equals(painter) && Ui.isFilledWith(t, thing, COLOURS[player]), "everyone sees that " + thing + " was painted by " + NAMES[player] + ": " + painter);
    }

    private void command(String... commands) {
        context.runOnClient(client -> {
            for (String command : commands) {
                client.player.connection.sendCommand(command);
            }
        });
    }

    private static String at(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    /** Puts the player where a click hits the block in front. */
    private void stand() {
        command("tp @s " + (spot.getX() + 0.5) + " -60 0.5 0 24");
        seconds(1);
    }

    private void give(String... items) {
        for (int i = 0; i < items.length; i++) {
            command("item replace entity @s hotbar." + i + " with " + items[i]);
        }
    }

    private void place(String block) {
        command("setblock " + at(spot) + " " + block);
        context.waitFor(client -> BuiltInRegistries.BLOCK.getKey(client.level.getBlockState(spot).getBlock()).getPath().equals(block), 100);
    }

    private void breakIt() {
        context.runOnClient(client -> TestCompat.hud(client).setOverlayMessage(Component.empty(), false));
        t.input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }

    /** The message above the hotbar. */
    private String message() {
        return t.client(client -> ((HudAccessor) TestCompat.hud(client)).getOverlayMessageString() instanceof Component message ? message.getString() : "");
    }

    /** The thing whose painter is open, waiting for one if necessary. */
    private String painter(double seconds) {
        long end = System.nanoTime() + (long) (seconds * 1e9);

        while (true) {
            String key = t.client(T::painting);

            if (key != null) {
                return key;
            }

            if (System.nanoTime() > end) {
                return NOTHING;
            }

            context.waitTick();
        }
    }

    /** Paints the thing that is open in the colour of this player. */
    private void paint() {
        if (painter(0).equals(NOTHING)) {
            T.log("nothing to paint");
            return;
        }

        Ui ui = new Ui(t);
        ui.swatch(SWATCHES[me], false);
        ui.button("Fill all");
        painted.add(ui.key());
        ui.finish();
    }

    /** Closes the painter without painting. */
    private void close() {
        if (!painter(0).equals(NOTHING)) {
            t.input.pressKey(InputConstants.KEY_ESCAPE);
            context.waitTick();
        }
    }

    private void cleanUp() {
        command("clear @s");
        seconds(0.5);

        for (int i = 0; i < 5 && !painter(1.5).equals(NOTHING); i++) {
            T.log("closing " + painter(0));
            close();
        }
    }

    /** In real time, because the server does not wait for this client. */
    private void seconds(double seconds) {
        long end = System.nanoTime() + (long) (seconds * 1e9);

        while (System.nanoTime() < end) {
            context.waitTick();
        }
    }

    private void write(String name, String text) {
        try {
            Path file = shared.resolve(name);
            Path unfinished = shared.resolve(name + ".tmp" + me);
            Files.writeString(unfinished, text);
            Files.move(unfinished, file, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    private String read(String name) {
        try {
            return Files.readString(shared.resolve(name));
        } catch (IOException e) {
            throw new AssertionError(e);
        }
    }

    /** Waits until the other player has come this far too. Returns the messages of both. */
    private String[] meet(String message) {
        meetings++;
        write(meetings + "-" + me, message);
        Path other = shared.resolve(meetings + "-" + (1 - me));
        long end = System.nanoTime() + 180_000_000_000L;

        while (!Files.exists(other)) {
            if (Files.exists(shared.resolve("failed")) || System.nanoTime() > end) {
                throw new AssertionError("The other player did not come to meeting " + meetings);
            }

            context.waitTick();
        }

        String answer = read(other.getFileName().toString());
        return first ? new String[] {message, answer} : new String[] {answer, message};
    }

    /** Both go on at the same moment. */
    private void together() {
        String[] times = meet(Long.toString(System.currentTimeMillis()));
        long start = Math.max(Long.parseLong(times[0]), Long.parseLong(times[1])) + 400;

        while (System.currentTimeMillis() < start - 60) {
            context.waitTick();
        }

        while (System.currentTimeMillis() < start) {
            LockSupport.parkNanos(500_000);
        }
    }
}
