package com.paintedvoid.test.compat;

import com.paintedvoid.client.compat.Graphics;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldBuilder;
//? if <1.21.2 {
/*import net.fabricmc.fabric.impl.client.gametest.context.TestDedicatedServerContextImpl;
import net.fabricmc.fabric.impl.client.gametest.util.DedicatedServerImplUtil;
*///?}
//? if >=26.1 <26.2
/*import net.minecraft.client.DeltaTracker;*/
import net.minecraft.client.Minecraft;
//? if <26.2 {
/*import net.minecraft.client.gui.Gui;
*///?} else
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
//? if <1.21.2
/*import net.minecraft.core.registries.Registries;*/
//? if >=1.21.6
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.network.chat.Component;
//? if >=1.21.2
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
//? if <1.21.2 {
/*import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.apache.commons.io.FileUtils;
*///?}

import java.nio.file.Path;
//? if <1.21.5 {
/*import java.util.HashMap;
import java.util.List;
*///?}
//? if <1.21.11
/*import java.util.Map;*/
import java.util.Properties;
import java.util.function.Consumer;
//? if <1.21.5 {
/*import java.util.stream.Collectors;
import java.util.stream.Stream;
*///?}

/** What the tests need that works differently in other versions. */
public final class TestCompat {
    private TestCompat() {}

    /** For worlds that are flat and always the same. */
    public static TestWorldBuilder world(ClientGameTestContext ctx) { return world(ctx, settings -> {}); }

    /** @param change what's different in this one */
    public static TestWorldBuilder world(ClientGameTestContext ctx, Consumer<WorldCreationUiState> change) {
        //? if >=1.21.2 {
        return ctx.worldBuilder().adjustSettings(change);
        //?} else {
        /*return ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(world -> {
            world.setWorldType(new WorldCreationUiState.WorldTypeEntry(world.getSettings().worldgenLoadContext().registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)));
            world.setSeed("1");
            world.setGenerateStructures(false);
            for (var rule : List.of(GameRules.RULE_DAYLIGHT, GameRules.RULE_WEATHER_CYCLE, GameRules.RULE_DOMOBSPAWNING)) world.getGameRules().getRule(rule).set(false, null);
            change.accept(world);
        });
        *///?}
    }

    /** A server of its own, which the player isn't the owner of. @param more properties for it, each as "name=value" */
    public static TestDedicatedServerContext server(ClientGameTestContext ctx, String... more) {
        Properties properties = new Properties();
        for (String property : more) properties.setProperty(property.substring(0, property.indexOf('=')), property.substring(property.indexOf('=') + 1));
        properties.setProperty("white-list", "false"); // newer ones have it on
        //? if >=1.21.2 {
        return ctx.worldBuilder().createServer(properties);
        //?} else {
        /*properties.setProperty("level-type", "minecraft:flat");
        // the one of the test before
        FileUtils.deleteQuietly(Path.of(properties.getProperty("level-name", "world")).toFile());
        return new TestDedicatedServerContextImpl(ctx, DedicatedServerImplUtil.start(ctx, properties));
        *///?}
    }

    /** The server only has room for one player, and when the last visit has just ended, it can still think that someone is there. */
    public static void waitUntilEmpty(ClientGameTestContext ctx, TestDedicatedServerContext server) {
        for (int i = 0; i < 200 && server.computeOnServer(s -> s.getPlayerCount()) > 0; i++) ctx.waitTick();
    }

    public static Path takeScreenshot(ClientGameTestContext ctx, String name) {
        // Sodium can't draw the world without this, and Fabric's own method doesn't do it there
        //? if >=26.1 <26.2
        /*ctx.runOnClient(c -> c.gameRenderer.update(DeltaTracker.ONE, true));*/
        // something that changed can still be on its way to the screen
        for (int i = 0; i < 100 && !ctx.computeOnClient(c -> c.level == null || c.levelRenderer.hasRenderedAllSections()); i++) ctx.waitTick();
        ctx.runOnClient(TestCompat::clearToasts);
        return ctx.takeScreenshot(name);
    }

    /** Clicks do nothing while the game loads its resources. Some mods do that in the background, where nobody sees it. */
    private static void waitForResources(ClientGameTestContext ctx) {
        ctx.waitFor(TestCompat::noOverlay, 1200);
        // Remove Reloading Screen says that it's gone a bit too early. What falls or flows after a command also needs the time.
        ctx.waitTicks(40);
    }

    public static void waitForChunks(ClientGameTestContext ctx, TestSingleplayerContext world) {
        waitForResources(ctx);
        //? if >=26.2 {
        world.getConnection().waitForChunksRender();
        //?} else if >=26.1 {
        /*world.getClientLevel().waitForChunksRender();
        *///?} else if >=1.21.4 {
        /*world.getClientWorld().waitForChunksRender();
        *///?} else {
        /*waitUntilRendered(ctx);
        *///?}
    }

    public static void waitForChunks(ClientGameTestContext ctx, TestServerConnection connection) {
        waitForResources(ctx);
        //? if >=26.2 {
        connection.waitForChunksRender();
        //?} else if >=26.1 {
        /*connection.getClientLevel().waitForChunksRender();
        *///?} else if >=1.21.4 {
        /*connection.getClientWorld().waitForChunksRender();
        *///?} else {
        /*waitUntilRendered(ctx);
        *///?}
    }

    //? if <1.21.4 {
    /*/^* The test tool is from a newer version and can't look at the chunks here. ^/
    private static void waitUntilRendered(ClientGameTestContext ctx) {
        ctx.waitTicks(10);
        int ready = 0;
        for (int i = 0; i < 400 && ready < 5; i++) {
            ready = ctx.computeOnClient(c -> nearbyChunksLoaded(c, 9) && c.levelRenderer.hasRenderedAllSections()) ? ready + 1 : 0;
            ctx.waitTick();
        }
    }
    *///?}

    /** @param most how far to look, in chunks */
    public static boolean nearbyChunksLoaded(Minecraft client, int most) {
        int distance = Math.min(most, client.options.getEffectiveRenderDistance() - 1);
        for (int x = -distance; x <= distance; x++)
            for (int z = -distance; z <= distance; z++)
                if (!client.level.getChunkSource().hasChunk((client.player.getBlockX() >> 4) + x, (client.player.getBlockZ() >> 4) + z)) return false;
        return true;
    }

    public static boolean noOverlay(Minecraft client) {
        //? if >=26.2 {
        return client.gui.overlay() == null;
        //?} else
        /*return client.getOverlay() == null;*/
    }

    /** Until both sides know what the other one sent. */
    public static void waitForPackets(ClientGameTestContext ctx, TestSingleplayerContext world) {
        //? if >=26.2 {
        world.getConnection().waitForServerboundPackets();
        world.getConnection().waitForClientboundPackets();
        //?} else
        /*waitForServer(ctx);*/
        //? if <26.1 {
        /*// otherwise only sent once per second
        long time = world.getServer().computeOnServer(server -> {
            server.forceTimeSynchronization();
            return server.overworld().getDayTime();
        });
        ctx.waitFor(client -> client.level == null || Math.abs(client.level.getDayTime() - time) < 100, 2000);
        *///?}
    }

    public static void waitForPackets(ClientGameTestContext ctx, TestServerConnection connection) {
        //? if >=26.2 {
        connection.waitForServerboundPackets();
        connection.waitForClientboundPackets();
        //?} else
        /*waitForServer(ctx);*/
    }

    //? if <26.2 {
    /*/^* Both sides do their ticks at the same time, but the packets between them need a moment. ^/
    private static void waitForServer(ClientGameTestContext ctx) {
        long end = System.nanoTime() + 150_000_000L;
        for (int i = 0; i < 5 || System.nanoTime() < end; i++) ctx.waitTick();
    }
    *///?}

    /** After the scale of the GUI changed. */
    public static void resize(Minecraft client) {
        //? if >=26.1 {
        client.resizeGui();
        //?} else {
        /*client.resizeDisplay();
        *///?}
    }

    /** Before a server stops. Some old ones never do if they still have chunks to load. */
    public static void waitForChunksOfServer(ClientGameTestContext ctx) {
        //? if <26.2 {
        /*long end = System.nanoTime() + 5_000_000_000L;
        while (System.nanoTime() < end) ctx.waitTick();
        *///?}
    }

    /** Everything that's in front of the world while playing. */
    public static void showHud(Minecraft client, boolean visible) {
        //? if >=26.2 {
        if (client.gui.hud.isHidden() == visible) client.gui.hud.toggle();
        //?} else {
        /*client.options.hideGui = !visible;
        *///?}
    }

    /** What has the chat, the hotbar and the text above it. */
    //? if >=26.2 {
    public static Hud hud(Minecraft client) { return client.gui.hud; }
    //?} else
    /*public static Gui hud(Minecraft client) { return client.gui; }*/

    /** The messages in the corner. */
    public static void clearToasts(Minecraft client) {
        //? if >=26.2 {
        client.gui.toastManager().clear();
        //?} else if >=1.21.2 {
        /*client.getToastManager().clear();
        *///?} else {
        /*client.getToasts().clear();
        *///?}
    }

    /** One of two players can be without the mod, so their tests can't take these from the mod. */
    public static Screen screen() {
        //? if >=26.2 {
        return Minecraft.getInstance().gui.screen();
        //?} else
        /*return Minecraft.getInstance().screen;*/
    }

    public static void open(Screen screen) {
        //? if >=26.2 {
        Minecraft.getInstance().gui.setScreen(screen);
        //?} else
        /*Minecraft.getInstance().setScreen(screen);*/
    }

    /** Opens the chat, as if the player pressed the key for it. */
    public static void openChat() {
        open(new ChatScreen(""/*? if >=1.21.9 {*/, false/*?}*/));
    }

    /** Opens a screen again, as if the size of the window changed. */
    public static void resize(Screen screen) {
        screen.resize(/*? if <1.21.11 {*//*Minecraft.getInstance(), *//*?}*/screen.width, screen.height);
    }

    /** Leaves the world or the server. */
    public static void leave(Minecraft client) {
        //? if >=1.21.9 {
        client.disconnectFromWorld(Component.literal("done"));
        //?} else if >=1.21.6 {
        /*client.level.disconnect(Component.literal("done"));
        client.disconnectWithProgressScreen();
        *///?} else {
        /*client.level.disconnect();
        client.disconnect();
        *///?}
    }

    /** For drawing something that nobody sees. */
    public static Graphics graphics(Minecraft client) {
        //? if >=26.4 {
        return new Graphics(new GuiGraphicsExtractor(client, new GuiRenderState(), 0, 0));
        //?} else if >=1.21.11 {
        /*return new Graphics(new GuiGraphicsExtractor(client, new GuiRenderState(), 0, 0), 0, 0, 0);
        *///?} else if >=1.21.6 {
        /*return new Graphics(new GuiGraphicsExtractor(client, new GuiRenderState()), 0, 0, 0);
        *///?} else {
        /*return new Graphics(new GuiGraphicsExtractor(client, client.renderBuffers().bufferSource()), 0, 0, 0);
        *///?}
    }

    /** Any damage that isn't from someone. */
    public static void hurt(ServerPlayer player, float damage) {
        //? if >=1.21.2 {
        player.hurtServer((ServerLevel) player.level(), player.damageSources().generic(), damage);
        //?} else
        /*player.hurt(player.damageSources().generic(), damage);*/
    }

    //? if <1.21.5 {
    /*/^* What mobs wear and hold was in two lists before. Anything that isn't there is an empty item. ^/
    private static String withLists(String command) {
        int start = command.indexOf("equipment:{");
        if (start < 0) return command;
        Map<String, String> items = new HashMap<>();
        int at = start + "equipment:{".length();
        while (command.charAt(at) != '}') {
            int colon = command.indexOf(':', at), end = colon + 1, depth = 0;
            do {
                char c = command.charAt(end++);
                depth += c == '{' || c == '[' ? 1 : c == '}' || c == ']' ? -1 : 0;
            } while (depth > 0);
            items.put(command.substring(at, colon), command.substring(colon + 1, end));
            at = command.charAt(end) == ',' ? end + 1 : end;
        }
        String lists = Stream.of(List.of("mainhand", "offhand"), List.of("feet", "legs", "chest", "head"))
                .map(slots -> slots.stream().map(slot -> items.getOrDefault(slot, "{}")).collect(Collectors.joining(",", "[", "]"))).collect(Collectors.joining(",ArmorItems:", "HandItems:", ""));
        return withLists(command.substring(0, start) + lists + command.substring(at + 1));
    }
    *///?}

    /** Like the one of the mod, which isn't there in tests with an older version of it. */
    public static boolean isVisible(net.minecraft.client.gui.components.AbstractWidget widget) {
        //? if >=26.4 {
        return widget.isVisible();
        //?} else {
        /*return widget.visible;
        *///?}
    }

    /** @param command the way it is in the newest Minecraft */
    public static String command(String command) {
        //? if <1.21.11 {
        /*for (var rule : Map.of(
                "spawn_mobs", "doMobSpawning", "mob_drops", "doMobLoot", "natural_health_regeneration", "naturalRegeneration", "immediate_respawn", "doImmediateRespawn", "advance_time", "doDaylightCycle",
                "advance_weather", "doWeatherCycle", "block_drops", "doTileDrops", "random_tick_speed", "randomTickSpeed", "send_command_feedback", "sendCommandFeedback").entrySet())
            command = command.replace("gamerule " + rule.getKey() + " ", "gamerule " + rule.getValue() + " ");
        *///?}
        //? if <1.21.5 {
        /*command = withLists(command);
        // texts were written in JSON, in a string of their own
        if (command.contains("messages:[")) command = command.substring(0, command.indexOf("messages:[")) + command.substring(command.indexOf("messages:[")).replaceAll("\"[^\"]*\"", "'$0'");
        *///?}
        //? if <1.21.2
        /*command = command.replace("attribute @s ", "attribute @s generic.");*/
        return command;
    }
}
