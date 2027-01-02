package com.paintedvoid.test;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Runs all tests for one player, or those whose whole name matches -Dpaintedvoid.test. A failed one doesn't stop the others. */
public class PaintedVoidClientTest implements FabricClientGameTest {
    private static final String CHOSEN = System.getProperty("paintedvoid.test");

    private interface Run {
        void with(ClientGameTestContext context) throws Exception;
    }

    /** @param alone whether it's one of those that run without being chosen */
    private record Test(Run run, boolean alone) {}

    /** These aren't method references, because Java would load all classes of the tests for those, and some need the mod (see withoutMod). */
    private static Map<String, Test> all() {
        Map<String, Test> all = new LinkedHashMap<>();
        // the first two are what players see at the first start
        all.put("setup", new Test(c -> Setup.setup(c), true));
        all.put("tutorial", new Test(c -> Styling.tutorial(c), true));
        all.put("basics", new Test(c -> Basics.basics(c), true));
        all.put("byHand", new Test(c -> ByHand.byHand(c), true));
        all.put("bleeding", new Test(c -> ByHand.bleeding(c), false));
        all.put("itemsAndLiquids", new Test(c -> Features.itemsAndLiquids(c), true));
        all.put("sky", new Test(c -> Features.sky(c), true));
        all.put("rendering", new Test(c -> Features.rendering(c), true));
        all.put("shapes", new Test(c -> Features.shapes(c), true));
        all.put("chests", new Test(c -> Chests.chests(c), true));
        all.put("models", new Test(c -> Chests.models(c), true));
        all.put("signs", new Test(c -> Signs.signs(c), true));
        all.put("importing", new Test(c -> Chests.importing(c), true));
        all.put("halves", new Test(c -> Features.halves(c), true));
        all.put("separateHalves", new Test(c -> Features.separateHalves(c), true));
        all.put("passing", new Test(c -> Features.passing(c), true));
        all.put("armorPieces", new Test(c -> Features.armorPieces(c), true));
        all.put("faces", new Test(c -> Faces.faces(c), true));
        all.put("clipboard", new Test(c -> Clipboard.clipboard(c), true));
        all.put("looks", new Test(c -> Looks.looks(c), true));
        all.put("enchanted", new Test(c -> Looks.enchanted(c), true));
        all.put("shaderPack", new Test(c -> Looks.shaderPack(c), false));
        all.put("packWorlds", new Test(c -> Looks.packWorlds(c), false));
        all.put("styles", new Test(c -> Styling.styles(c), true));
        all.put("resourcePacks", new Test(c -> Styling.resourcePacks(c), false));
        all.put("smallTextures", new Test(c -> Styling.smallTextures(c), true));
        all.put("zooming", new Test(c -> Styling.zooming(c), true));
        all.put("clicking", new Test(c -> Styling.clicking(c), true));
        all.put("mirrors", new Test(c -> Mirrors.mirrors(c), true));
        all.put("singleMirror", new Test(c -> Mirrors.singleMirror(c), true));
        all.put("savedColors", new Test(c -> Tools.savedColors(c), true));
        all.put("effectLayers", new Test(c -> Tools.effectLayers(c), true));
        all.put("secondView", new Test(c -> Styling.secondView(c), true));
        all.put("mobLayers", new Test(c -> Layers.mobLayers(c), true));
        all.put("tools", new Test(c -> Tools.tools(c), true));
        all.put("effects", new Test(c -> Tools.effects(c), true));
        all.put("fakePlayer", new Test(c -> Features.fakePlayer(c), true));
        all.put("oldWorld", new Test(c -> Features.oldWorld(c), true));
        all.put("otherVersion", new Test(c -> Updates.otherVersion(c), false));
        all.put("smallWindows", new Test(c -> Features.smallWindows(c), true));
        all.put("loadingChunks", new Test(c -> Features.loadingChunks(c), true));
        all.put("dedicatedServer", new Test(c -> Features.dedicatedServer(c), true));
        all.put("remoteServer", new Test(c -> Features.remoteServer(c), false));
        all.put("blockShapes", new Test(c -> Mobs.blockShapes(c), true));
        all.put("dumpShapes", new Test(c -> Mobs.dumpShapes(c), false));
        all.put("drawing", new Test(c -> Mobs.drawing(c), true));
        all.put("history", new Test(c -> History.history(c), true));
        all.put("readmeImages", new Test(c -> Readme.readmeImages(c), false));
        all.put("dumpOriginals", new Test(c -> Matching.dumpOriginals(c), false));
        all.put("matching", new Test(c -> Matching.matching(c), true));
        all.put("hiding", new Test(c -> Mobs.hiding(c), true));
        all.put("mobs", new Test(c -> Mobs.mobs(c), true));
        all.put("twoPlayers", new Test(c -> Players.twoPlayers(c), false));
        all.put("withoutMod", new Test(c -> Players.withoutMod(c), false));
        all.put("debugWorld", new Test(c -> Scenes.debugWorld(c), false));
        all.put("normalWorld", new Test(c -> Scenes.normalWorld(c), false));
        all.put("inventory", new Test(c -> Scenes.inventory(c), false));
        all.put("objects", new Test(c -> Scenes.objects(c), false));
        all.put("equipment", new Test(c -> Scenes.equipment(c), false));
        return all;
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        List<String> failed = new ArrayList<>();
        Fresh fresh = new Fresh(context);
        all().forEach((name, test) -> {
            if (CHOSEN == null ? !test.alone : !name.matches(CHOSEN)) return;
            T.log("test " + name);
            fresh.again();
            if (!name.equals("setup")) T.skipOnboarding(context);
            try {
                test.run.with(context);
            } catch (Throwable e) {
                T.log("FAIL " + name + ": " + e);
                e.printStackTrace();
                T.FAILURES.clear();
                failed.add(name);
            }
        });
        if (!failed.isEmpty()) throw new AssertionError("Failed: " + String.join(", ", failed));
    }
}
