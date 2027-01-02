package com.paintedvoid.test;

import com.paintedvoid.PaintKeys;
import com.paintedvoid.client.BlockPainting;
import com.paintedvoid.client.BlockShape;
import com.paintedvoid.client.compat.BakedQuads;
import com.paintedvoid.client.compat.BlockModels;
import com.paintedvoid.client.compat.BlockPart;
import com.paintedvoid.client.compat.ClientCompat;
import com.paintedvoid.test.compat.TestCompat;
import com.paintedvoid.test.compat.TestGame;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Signs and beds are normal blocks since 26.2, and had models of their own before. Their paintings have to look the same anyway. */
public class Signs {
    private static final String[] KINDS = {"oak_sign", "oak_hanging_sign", "red_bed"};
    private static final int[] COLORS = {0xFF8A8A8A, 0xFFF5D33A, 0xFFE23B3B, 0xFF2F5FD0, 0xFF2E8B3A, 0xFF7A3FC9};

    private static void command(TestSingleplayerContext world, String command) {
        world.getServer().runCommand(TestCompat.command(command));
    }

    /** Logs where the sides of every state are, and which pixels of the painting they show, to compare it with other versions. */
    private static void logSides(ClientGameTestContext context) {
        context.runOnClient(c -> {
            for (String block : new String[] {"oak_sign", "oak_wall_sign", "oak_hanging_sign", "oak_wall_hanging_sign"}) {
                for (BlockState state : PaintKeys.block(Identifier.withDefaultNamespace(block)).getStateDefinition().getPossibleStates()) {
                    if (state.toString().contains("waterlogged=true")) {
                        continue;
                    }

                    List<String> sides = sides(PaintKeys.of(state.getBlock()), state);
                    sides.forEach(side -> T.log("side " + state.toString().replaceAll("Block\\{minecraft:|}|,?waterlogged=false", "") + " " + side));
                }
            }
        });
    }

    /** All sides of a state, each with the face of the painting and its corners in the block and the painting. */
    static List<String> sides(Identifier key, BlockState state) {
        BlockPainting painting = BlockModels.painting(state);
        List<String> sides = new ArrayList<>();

        if (painting == null) {
            return sides;
        }

        for (BlockPart part : BlockModels.unpaintedParts(state)) {
            for (BakedQuad q : part.quads()) {
                List<String> corners = new ArrayList<>();
                float[][] uv = T.call(T.type("com.paintedvoid.client.Retexture"), "uv", q);

                for (int i = 0; i < 4; i++) {
                    var p = BakedQuads.corner(q, i);
                    corners.add(Math.round(p.x() * 160) + "," + Math.round(p.y() * 160) + "," + Math.round(p.z() * 160) + "=" + Math.round(uv[i][0] * 160) + "," + Math.round(uv[i][1] * 160));
                }

                corners.sort(null);
                sides.add(T.<Integer>call(painting, "faceIndex", key, q) + " " + String.join(" ", corners));
            }
        }

        sides.sort(null);
        return sides;
    }

    private static void paint(T t, ClientGameTestContext context, TestSingleplayerContext world, String kind, boolean trace) {
        int[] pixels = trace
                ? t.client(c -> T.call(T.type("com.paintedvoid.client.OriginalTexture"), kind.endsWith("bed") ? "ofShape" : "of", kind.endsWith("bed") ? new Object[] {id(kind)} : new Object[] {id(kind), 6}))
                : kind.endsWith("bed") ? Paint.shape((x, y) -> x / 4 % 4 == 3 ? 0 : COLORS[(x / 16 + y / 8) % 6])
                // a colour for each face that gets darker to the right and downwards
                : Paint.pattern("minecraft:" + kind, (face, x, y) -> 0xFF000000 | shade(COLORS[face] >> 16, x + y) << 16 | shade(COLORS[face] >> 8, x + y) << 8 | shade(COLORS[face], x + y));
        Paint.send(world.getServer(), "minecraft:" + kind, pixels);
        context.waitFor(c -> java.util.Arrays.equals(com.paintedvoid.client.ClientPaints.get(id(kind)), pixels));
        context.waitTicks(10);
    }

    private static int shade(int channel, int steps) {
        return (channel & 255) * (40 - steps) / 40;
    }

    private static Identifier id(String path) {
        return Identifier.withDefaultNamespace(path);
    }

    private static Path shot(ClientGameTestContext context, String name) {
        context.runOnClient(c -> {
            ClientCompat.open(null);
            TestCompat.hud(c).getChat().clearMessages(true);
            TestCompat.clearToasts(c);
        });
        context.waitTicks(60);
        context.runOnClient(c -> ClientCompat.open(null));
        context.waitTicks(2);
        return TestCompat.takeScreenshot(context, name);
    }

    public static void signs(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        t.input.resizeWindow(1280, 720);

        try (TestSingleplayerContext world = Features.creativeWorld(context)) {
            command(world, "time set noon");
            command(world, "gamerule spawn_mobs false");
            command(world, "paintedvoid option hide_unpainted_blocks false");
            command(world, "fill -9 -60 12 9 -52 12 smooth_stone");

            for (int i = 0; i < 16; i++) {
                int x = 8 - i % 8 * 2;
                command(world, "setblock " + x + " -60 " + (3 + i / 8 * 2) + " oak_sign[rotation=" + i + "]");
                command(world, "fill " + x + " -55 " + (4 + i / 8 * 3) + " " + x + " -55 " + (5 + i / 8 * 3) + " smooth_stone");
                command(world, "setblock " + x + " -56 " + (4 + i / 8 * 3) + " oak_hanging_sign[rotation=" + i + ",attached=false]");
                command(world, "setblock " + x + " -56 " + (5 + i / 8 * 3) + " oak_hanging_sign[rotation=" + i + ",attached=true]");
            }

            String[] facings = {"north", "east", "south", "west"};
            int[] headX = {0, 1, 0, -1}, headZ = {-1, 0, 1, 0};

            for (int i = 0; i < 4; i++) {
                int x = 6 - i * 4;
                command(world, "setblock " + x + " -58 10 smooth_stone");
                command(world, "setblock " + (x + headX[i]) + " -58 " + (10 + headZ[i]) + " oak_wall_sign[facing=" + facings[i] + "]");
                command(world, "setblock " + (x + 1) + " -59 8 oak_wall_hanging_sign[facing=" + facings[i] + "]");
                command(world, "setblock " + x + " -60 9 red_bed[facing=" + facings[i] + ",part=foot]");
                command(world, "setblock " + (x + headX[i]) + " -60 " + (9 + headZ[i]) + " red_bed[facing=" + facings[i] + ",part=head]");
            }

            command(world, "setblock -8 -60 3 oak_sign[rotation=8]{front_text:{messages:[\"Void\",\"Paint\",\"\",\"\"]}}");
            command(world, "setblock 9 -60 2 birch_sign[rotation=8]");
            command(world, "setblock 9 -60 4 blue_bed[facing=south,part=foot]");
            command(world, "setblock 9 -60 5 blue_bed[facing=south,part=head]");
            String[] items = {"oak_sign", "oak_hanging_sign", "red_bed", "birch_sign", "blue_bed"};

            for (int i = 0; i < items.length; i++) {
                command(world, "item replace entity @a hotbar." + i + " with " + items[i]);
            }

            command(world, "execute as @a run attribute @s gravity base set 0");
            command(world, "tp @a 0.5 -58.2 -3.5 0 5");
            t.waitForChunks(world);
            // the player may have fallen a bit before the gravity was gone
            command(world, "tp @a 0.5 -58.2 -3.5 0 5");
            context.waitTicks(60);
            context.runOnClient(c -> TestGame.selectSlot(c, 2));
            logSides(context);
            context.runOnClient(c -> {
                for (String kind : new String[] {"oak_sign", "oak_hanging_sign"}) {
                    BlockShape shape = BlockShape.of(id(kind));
                    T.log(kind + ": " + shape.kind + ", " + (shape.model == null ? 0 : shape.model.faces.size()) + " sides, face " + shape.mainFace);
                }
            });
            shot(context, "signs-0-normal");

            for (String kind : KINDS) {
                paint(t, context, world, kind, true);
            }

            shot(context, "signs-1-traced");

            for (String kind : KINDS) {
                paint(t, context, world, kind, false);
            }

            shot(context, "signs-2-faces");
            command(world, "tp @a 0.5 -58.2 14.5 180 5");
            command(world, "fill -9 -60 12 9 -52 12 air");
            shot(context, "signs-3-behind");
            command(world, "tp @a 0.5 -58.2 -3.5 0 5");
            command(world, "paintedvoid option hide_unpainted_blocks true");
            context.runOnClient(c -> TestGame.selectSlot(c, 1));
            shot(context, "signs-4-hidden");
        }

        T.finish();
    }
}
