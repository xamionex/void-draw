package com.paintedvoid.test;

import com.paintedvoid.client.compat.ClientCompat;
import com.paintedvoid.test.compat.TestCompat;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.mojang.blaze3d.platform.InputConstants;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.client.ClientPaints;

import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.resources.Identifier;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Takes the images of the README: 1920x1080 with GUI scale 3, as PNG files.
 * The paintings are drawn below, one letter for each pixel.
 */
public class Readme {
    private static final Map<Character, Integer> COLORS = new HashMap<>();

    static {
        String[] colors = {
                "g 7BC43B", "G 63AD31", "d 4C9128", // grass
                "b 9C6A3C", "B 7F5229", "k 633D1C", "j B58350", // dirt
                "o 6B4423", "O 53321A", "q 835831", // bark
                "p E0B878", "P C89A5A", "n A87B42", // wood
                "s A3A8AD", "S 868C93", "z 62686F", "w C4C8CC", // stone
                "y F0DFA6", "Y DEC886", "x CDB26C", // sand
                "r D8483C", "R B4342E", "e 8C2424", "h EE7A62", // roof and petals
                "l 4FA23A", "L 3B862F", "m 2A6826", "i 77BE4C", // leaves
                "f F7D43C", "F EFA32A", "K 3A2416", "W FFFFFF", "c 5AA9E6", "C 2F6FD0", "t E8F6FF", "T A9DCF2", "v 7A4FC9", "u F6B7C4", "U E58FA3",
        };

        for (String color : colors) {
            COLORS.put(color.charAt(0), 0xFF000000 | Integer.parseInt(color.substring(2), 16));
        }

        COLORS.put('.', 0);
        COLORS.put('1', 0xB04C9BE8);
        COLORS.put('2', 0xC078BDF2);
        COLORS.put('3', 0xD0C8ECFF);
        COLORS.put('4', 0xB83C86DA);
    }

    private static final String GRASS = """
            gggggggggggggggg
            ggGgggggggggGggg
            gGdgggggGggggdGg
            gggggggGdggggggg
            gggggggggggggggg
            ggggGgggggggGggg
            gGggdGgggggGdggg
            gdGggggggggggggg
            gggggggGgggggggG
            gggggggdGgggggGd
            ggGggggggggggggg
            gGdggggggggGgggg
            gggggGgggggdGggg
            ggggGdgggggggggg
            ggggggggGggggGgg
            gGgggggGdggggdGg""";
    private static final String DIRT = """
            bbbbbbbbbbbbbbbb
            bbBbbbbbbbbkbbbb
            bBBbbbjbbbbBbbbb
            bbbbbbjjbbbbbbBb
            bbbbbbbbbbbbbBBb
            bkbbbbbbbBbbbbbb
            bBbbjbbbBBbbbjbb
            bbbjjbbbbbbbbbbb
            bbbbbbbkbbbbbbbb
            bBbbbbbBbbbBbbbb
            bBBbbbbbbbbBBbbb
            bbbbbjbbbbbbbbbj
            bbbbbbbbbbBbbkbb
            bbkbbbbbbBBbbbbb
            bbBbbbjbbbbbbbBb
            bbbbbbbbbbbbbbBB""";
    private static final String GRASS_SIDE = """
            gggggggggggggggg
            ggGgggggGggggGgg
            gGgggGgggggGgggg
            GdgGggGdgGgdGgGg
            dbGdGGdbGdGbdGdG
            bbdbdGbbdbdbbdbd
            bBbbbdbbbbbbbbbb
            bbbjjbbbbbBbbbbb
            bbbbbbbkbbbbbbjb
            bBbbbbbBbbbBbbbb
            bBBbbbbbbbbBBbbb
            bbbbbjbbbbbbbbbj
            bbbbbbbbbbBbbkbb
            bbkbbbbbbBBbbbbb
            bbBbbbjbbbbbbbBb
            bbbbbbbbbbbbbbBB""";
    private static final String BARK = """
            ooOqooOoooqOoooO
            ooOqooOoooqOoqoO
            oqOoooOoqooOoqoO
            oqOoooooqooOoqoo
            oqOooqOoqoOOoooo
            ooooqqOoooOoooqO
            ooOoqoOoooOooqqO
            qoOoooOOooOooqoO
            qoOOooooOoooooOO
            qooOoqoooOoqooOo
            ooOOoqqOooOqooOo
            ooOooqoOooOqqoOo
            oqOoooOOoooooOOo
            oqOoooOoqooOoOoo
            ooOqooOoqooOoooO
            ooOqooOoooqOoooO""";
    private static final String RINGS = """
            oooOooooooOooooo
            oppppppppppppppo
            oppnnnnnnnnnnppO
            opnnppppppppnnpo
            opnppppppppppnpo
            Opnppnnnnnnppnpo
            opnppnppppnppnpo
            opnppnpnnpnppnpo
            opnppnpnPpnppnpo
            opnppnpPppnppnpO
            opnppnnnnnnppnpo
            opnppppppppppnpo
            Opnnpppppppnnnpo
            oppnnnnnnnnnnppo
            oppppppppppppppo
            ooooOoooooooOooo""";
    private static final String PLANKS = """
            ppppPPppppppnppp
            pPPpppppppPPnppp
            ppppppPPpppPnppp
            nnnnnnnnnnnnnnnn
            pppnpppppPPppppp
            PPpnppPPpppppPPp
            pppnpppppppPpppp
            nnnnnnnnnnnnnnnn
            ppPPppppnpppppPP
            pppppPPpnppPPppp
            Ppppppppnppppppp
            nnnnnnnnnnnnnnnn
            pppppnppppPPpppp
            pPPppnpPPppppppP
            pppppnpppppppPPp
            nnnnnnnnnnnnnnnn""";
    private static final String STONE_BRICKS = """
            zzzzzzzzzzzzzzzz
            wsssssszwwssssSz
            ssssSssssssssssz
            sssssssszsssSssz
            wssssssszsssssSz
            ssSssssSzsssssSz
            sSSSSSSSzSSSSSSz
            zzzzzzzzzzzzzzzz
            wssszwwsssssszws
            ssssZsssssSsszss
            sSsszsssssssszss
            sssszwsssssssZss
            ssSSzssSsssssZsS
            ssssZssssssssZss
            SSSSzSSSSSSSSzSS
            zzzzzzzzzzzzzzzz""";
    private static final String TILES = """
            rrhrrrerrhrrrerr
            rrrrrRerrrrrRerr
            rrrrrRerrrrrRerr
            RrrrRReRrrrRReRr
            eRRRReeeRRRReeeR
            eeeeeeeeeeeeeeee
            rrerrhrrrerrhrrr
            rRerrrrrRerrrrrr
            rRerrrrrRerrrrrr
            RReRrrrRReRrrrRR
            ReeeRRRReeeRRRRe
            eeeeeeeeeeeeeeee
            rrhrrrerrhrrrerr
            rrrrrRerrrrrRerr
            RrrrRReRrrrRReRr
            eRRReeeeRRReeeee""";
    private static final String LEAVES = """
            lLliLm.lLllLiLlm
            LliilLLmLliLLlLL
            mLilL.lLLiiilL.m
            LmLLmlLiLlilLLlL
            lL.mLLiilLLmLlil
            iilLLlLilL.mLLiL
            LiL.LmLLm.LlLLL.
            mLLlLL.mLLliilLm
            lLliilLLlLliL.Ll
            LlLilLmLiiLLmLli
            .LLLm.LliilLLlLL
            LlL.LlLLliL.mLm.
            liilLiLmLLmLLllL
            LliL.LLlL.LliiLl
            mLLmLliilLLlilLL
            LL.LlLiLL.mLLLm.""";
    private static final String WATER = """
            1111111111111111
            1122211111111111
            1211122111144411
            1111111111111111
            1111111112222111
            1114411121111221
            1111111111111111
            2211111111111112
            1122111441111221
            1111111111111111
            1111122211111111
            1441211122111111
            1111111111144111
            1111111111111111
            1112222111111111
            1221111221144111""";
    private static final String SAND = """
            yyyyyyyyyyyyyyyy
            yyYyyyyyyyyyYyyy
            yyyyyyYYyyyyyyyy
            yyyyyyyyyyxyyyyy
            yxyyyyyyyyyyyyYy
            yyyyYyyyyyyyyYyy
            yyyyyyyyyYYyyyyy
            yyYyyyxyyyyyyyyy
            yyyyyyyyyyyyyyxy
            yyyyyyyyyyYyyyyy
            yYYyyyyyyyyyyyyy
            yyyyyyYyyyyyYYyy
            yyyxyyyyyyyyyyyy
            yyyyyyyyyxyyyyyy
            yyYyyyYYyyyyyYyy
            yyyyyyyyyyyyyyyy""";
    private static final String GLASS = """
            WWWWWWWWWWWWWWWT
            W..............T
            W....t.........T
            W...t....t.....T
            W..t....t......T
            W.t....t.......T
            W.....t........T
            W..............T
            W..............T
            W...........t..T
            W..........t...T
            W.........t.t..T
            W........t.t...T
            W.........t....T
            W..............T
            TTTTTTTTTTTTTTTT""";
    private static final String POPPY = """
            ................
            ................
            ................
            ................
            .....rr..rr.....
            ....rhrrrhrr....
            ....rrrKKrrr....
            .....RrKKrR.....
            ....rrRrrRrr....
            .....RR..RR.....
            .......L........
            .......l..l.....
            ....l..l.lL.....
            ....Ll.llL......
            .....LllL.......
            .......l........""";
    private static final String DANDELION = """
            ................
            ................
            ................
            ................
            ................
            ......f.f.......
            .....fFfFf......
            ....fffFfff.....
            .....fFfFf......
            ......fff.......
            .......l........
            .......l........
            ...ll..l..ll....
            ....Ll.l.lL.....
            .....LlllL......
            .......l........""";
    private static final String CORNFLOWER = """
            ................
            ................
            ................
            .....c.cc.c.....
            ....ccCccCcc....
            .....cCvvCc.....
            ....cccvvccc....
            .....cCccCc.....
            ....cc.cc.cc....
            .......l........
            .......l..l.....
            .......l.lL.....
            ...l...llL......
            ...Ll..lL.......
            ....LlLl........
            .......l........""";
    private static final String TUFT = """
            ................
            ................
            ................
            ................
            ............i...
            ..i........il...
            ..li...i...l....
            ...l...l..il....
            ...li..li.l...i.
            ....l..il.l..il.
            i...li..lil..l..
            li...l..ll..il..
            .li..Ll.lL..l...
            ..Li..LllL.lL...
            ...Ll.LlL.lL....
            ....LlLlLlL.....""";
    private static final String DOOR = """
            oooooooooooooooo
            oqqqqqqqqqqqqqqo
            oqPPPPPqqPPPPPqo
            oqPpppnqqPpppnqo
            oqPpppnqqPpppnqo
            oqPpppnqqPpppnqo
            oqPpppnqqPpppnqo
            oqnnnnnqqnnnnnqo
            oqqqqqqqqqqqfFqo
            oqPPPPPqqPPPPPqo
            oqPpppnqqPpppnqo
            oqPpppnqqPpppnqo
            oqPpppnqqPpppnqo
            oqnnnnnqqnnnnnqo
            oqqqqqqqqqqqqqqo
            oooooooooooooooo""";
    private static final String PATH = """
            YYYYYYYYYYYYYYYY
            YYjYYYYYYYjjYYYY
            YjjYYYYYYYYYYYYY
            YYYYYYyyYYYYYjYY
            YYYYYYYYYYYYYYYY
            YYYjYYYYYYYyYYYY
            YYYYYYYjjYYYYYYY
            YyYYYYYYjYYYYYjY
            YYYYYYYYYYYYYjjY
            YYYYjjYYYYYYYYYY
            YYYYYYYYyYYYYYYY
            YYYYYYYYYYYjYYYY
            YjYYYYYYYYYYYYyY
            YYYYYyYYYjjYYYYY
            YYYYYYYYYYYYYYYY
            YYYjYYYYYYYYYjYY""";
    private static final String COW_FACE = """
            oooWWooo
            ooWWWWoo
            ooWWWWoo
            WKWWWWKW
            oWWWWWWo
            WuuuuuuW
            uuKuuKuu
            uuuUUuuu""";
    private static final String PIG_FACE = """
            uuuuuuuu
            uuuuuuuu
            uuuuuuuu
            KWuuuuWK
            uuUUUUuu
            uuKUUKuu
            uuUUUUuu
            uuuuuuuu""";

    private static int[] flat(String... faces) {
        int[] pixels = new int[faces.length * 256];

        for (int f = 0; f < faces.length; f++) {
            String art = faces[f].replace("\n", "").replace('Z', 'z');

            for (int i = 0; i < 256; i++) {
                pixels[f * 256 + i] = COLORS.get(art.charAt(i));
            }
        }

        return pixels;
    }

    private static int[] cube(String art) {
        return flat(art, art, art, art, art, art);
    }

    /** Bottom, top and the four sides. */
    private static int[] cube(String bottom, String top, String side) {
        return flat(bottom, top, side, side, side, side);
    }

    interface Side {
        /** @return the letter for the pixel (x, y) of a side, which starts at (u, v) in the texture and is w pixels wide and h pixels high */
        char at(String piece, String side, int u, int v, int x, int y, int w, int h);
    }

    /** Patches as {x, y, radius}. */
    private static boolean patch(int x, int y, double... patches) {
        for (int i = 0; i < patches.length; i += 3) {
            double dx = x - patches[i], dy = (y - patches[i + 1]) * 1.2;

            if (dx * dx + dy * dy < patches[i + 2] * patches[i + 2]) {
                return true;
            }
        }

        return false;
    }

    private static char sheep(String piece, String side, int u, int v, int x, int y, int w, int h) {
        if (piece.equals("Wool")) {
            return side.equals("Bottom") || patch(x, y, 2, 3, 1.3, 7, 8, 1.5, 12, 4, 1.2, 9, 14, 1.3) ? 't' : 'W';
        }

        if (piece.equals("Head") && side.equals("Front") && w == 6) {
            return (y == 2 && (x == 0 || x == 5)) ? 'K' : y == 2 && (x == 1 || x == 4) ? 'W' : y == 4 && (x == 2 || x == 3) ? 'U' : 'P';
        }

        return piece.equals("Leg") && y >= h - 2 ? 'K' : (x + y * 3) % 7 == 0 ? 'n' : 'P';
    }

    private static char cow(String piece, String side, int u, int v, int x, int y, int w, int h) {
        if (piece.equals("Head")) {
            if (w == 8 && h == 8 && side.equals("Front")) {
                return COW_FACE.replace("\n", "").charAt(y * 8 + x);
            }

            if (w == 6 && h == 3 && y == 1 && (x == 1 || x == 4)) {
                return 'K';
            }

            boolean horn = u >= 22 && v <= 3;
            return horn ? y == 0 ? 'W' : 'y' : h < 6 || w < 6 ? 'u' : y > 5 ? 'W' : 'o';
        }

        if (piece.equals("Leg")) {
            return y >= h - 2 ? 'K' : y >= h - 3 ? 'O' : patch(x, y, 1, 1, 2.6) ? 'o' : 'W';
        }

        if (w * h <= 24) {
            return 'u';
        }

        boolean spot = switch (side) {
            case "Left" -> patch(x, y, 2, 3, 3.4, 8, 12, 4, 0, 16, 2.4);
            case "Right" -> patch(x, y, 7, 4, 3.6, 2, 11, 3.2, 8, 16, 2.6);
            case "Top" -> patch(x, y, 3, 3, 3.6, 9, 9, 4.2, 2, 15, 3);
            default -> patch(x, y, 3, 3, 3, 9, 8, 3);
        };
        return spot ? 'o' : 'W';
    }

    private static char pig(String piece, String side, int u, int v, int x, int y, int w, int h) {
        if (piece.equals("Head") && w == 8 && h == 8 && side.equals("Front")) {
            return PIG_FACE.replace("\n", "").charAt(y * 8 + x);
        }

        if (piece.equals("Head") && w <= 4 && h <= 3) {
            return y == 1 && (x == 0 || x == w - 1) && w == 4 ? 'K' : 'U';
        }

        if (piece.equals("Leg")) {
            return y >= h - 1 ? 'k' : 'u';
        }

        return patch(x, y, 3, 4, 2, 7, 11, 2.4) ? 'U' : 'u';
    }

    /** Paints a mob side by side. @return {width, pixels} */
    static Object[] mob(ClientGameTestContext context, String kind, Side painter) {
        return context.computeOnClient(client -> {
            Object model = T.get(T.call(T.type("com.paintedvoid.client.MobShape"), "of", Identifier.withDefaultNamespace("mob/" + kind), -1), "model");
            int width = T.<Integer>get(model, "texW");
            int[] pixels = new int[width * T.<Integer>get(model, "texH")];
            String[] pieces = T.get(model, "pieces");

            for (Object face : T.<List<?>>get(model, "faces")) {
                String name = T.call(T.type("com.paintedvoid.client.PaintHistory"), "sideName", model, face, false);
                String side = name.substring(name.lastIndexOf(' ') + 1);
                int u = T.<Integer>call(face, "uMin"), v = T.<Integer>call(face, "vMin");
                int w = T.<Integer>call(face, "uMax") - u, h = T.<Integer>call(face, "vMax") - v;

                for (int i = 0; i < w * h; i++) {
                    pixels[(v + i / w) * width + u + i % w] = COLORS.get(painter.at(pieces[T.<Integer>get(face, "piece")], side, u, v, i % w, i / w, w, h));
                }
            }

            return new Object[] {width, pixels};
        });
    }

    static void show(ClientGameTestContext context, String kind, Object[] painting) {
        context.runOnClient(client -> ClientPaints.accept(Identifier.withDefaultNamespace("mob/" + kind), (Integer) painting[0], (int[]) painting[1], "Player0"));
    }

    private static void run(TestSingleplayerContext world, String commands) {
        commands.lines().map(String::strip).filter(c -> !c.isEmpty()).forEach(world.getServer()::runCommand);
    }

    /** Without messages and the hints in the corner. */
    private static int sunset(int x, int y) {
        double sun = Math.hypot(x - 400, y - 250);

        if (y > 330 + 40 * Math.sin(x / 90.0)) {
            return 0xFF24304F;
        }

        if (y > 270 + 50 * Math.sin(x / 130.0 + 2)) {
            return 0xFF5A3F78;
        }

        return sun < 85 ? 0xFFFFF0A0 : 0xFF000000 | 255 << 16 | 90 + y * 100 / 330 << 8 | 130 - y * 80 / 330;
    }

    private static void clean(ClientGameTestContext context) {
        context.runOnClient(client -> {
            TestCompat.hud(client).getChat().clearMessages(true);
            TestCompat.clearToasts(client);
        });
        context.waitTicks(2);
    }

    private static void view(T t, TestSingleplayerContext world, String place, String name) {
        world.getServer().runCommand(TestCompat.command("tp @a " + place));
        t.context.waitTicks(10);
        t.waitForChunks(world);
        t.context.waitTicks(40);
        clean(t.context);
        t.shot(name);
    }

    public static void readmeImages(ClientGameTestContext context) {
        T t = new T(context);
        t.hud(true);
        History.scale(context, 3, 1920, 1080);
        Looks.look(t, "ENTITY", "END_PORTAL");

        try (TestSingleplayerContext world = Features.defaultWorld(context)) {
            run(world, """
                    gamerule spawn_mobs false
                    gamerule advance_time false
                    gamerule advance_weather false
                    gamerule block_drops false
                    gamerule random_tick_speed 0
                    gamerule send_command_feedback false
                    time set 4000
                    kill @e[type=!player]
                    """);
            Object[] cow = mob(context, "cow", Readme::cow), pig = mob(context, "pig", Readme::pig);
            show(context, "pig", pig);
            Map<String, int[]> art = new java.util.LinkedHashMap<>();
            art.put("sand", cube(SAND));
            art.put("oak_planks", cube(PLANKS));
            art.put("oak_door", cube(DOOR));
            art.put("oak_fence", cube(PLANKS));
            art.put("dirt_path", cube(DIRT, PATH, DIRT));
            art.put("short_grass", cube(TUFT));
            art.put("torch", Paint.pattern("minecraft:torch", (face, x, y) -> y < 8 ? COLORS.get(y == 6 ? 'f' : 'F') : COLORS.get((x + y) % 3 == 0 ? 'n' : 'q')));
            art.put("brick_stairs", cube(TILES));
            art.put("dandelion", cube(DANDELION));
            art.put("cornflower", cube(CORNFLOWER));
            art.put("stone_bricks", cube(STONE_BRICKS));
            art.put("glass", cube(GLASS));
            art.put("oak_leaves", cube(LEAVES));
            art.put("bricks", cube(TILES));
            art.put("oak_log", cube(RINGS, RINGS, BARK));
            art.put("water", flat(WATER));
            art.put("poppy", cube(POPPY));
            art.put("grass_block", cube(GRASS_SIDE, GRASS, GRASS_SIDE));
            art.forEach((key, pixels) -> Paint.send(world.getServer(), "minecraft:" + key, pixels));

            // A house with a pond, trees and flowers.
            run(world, """
                    fill 3 -61 12 9 -57 17 oak_planks hollow
                    fill 3 -60 12 9 -60 17 stone_bricks outline
                    fill 4 -60 13 8 -58 16 air
                    fill 3 -60 12 3 -57 12 oak_log
                    fill 9 -60 12 9 -57 12 oak_log
                    fill 3 -60 17 3 -57 17 oak_log
                    fill 9 -60 17 9 -57 17 oak_log
                    setblock 6 -60 12 oak_door[half=lower,facing=south]
                    setblock 6 -59 12 oak_door[half=upper,facing=south]
                    setblock 4 -59 12 glass
                    setblock 8 -59 12 glass
                    fill 3 -59 14 3 -59 15 glass
                    fill 2 -57 11 10 -57 11 brick_stairs[facing=south]
                    fill 2 -56 12 10 -56 12 brick_stairs[facing=south]
                    fill 2 -55 13 10 -55 13 brick_stairs[facing=south]
                    fill 2 -54 14 10 -54 14 brick_stairs[facing=south]
                    fill 2 -57 18 10 -57 18 brick_stairs[facing=north]
                    fill 2 -56 17 10 -56 17 brick_stairs[facing=north]
                    fill 2 -55 16 10 -55 16 brick_stairs[facing=north]
                    fill 2 -54 15 10 -54 15 brick_stairs[facing=north]
                    fill 3 -56 13 3 -56 16 oak_planks
                    fill 9 -56 13 9 -56 16 oak_planks
                    fill 3 -55 14 3 -55 15 oak_planks
                    fill 9 -55 14 9 -55 15 oak_planks
                    fill 8 -56 16 8 -52 16 stone_bricks
                    setblock 5 -58 11 wall_torch[facing=north]
                    setblock 7 -58 11 wall_torch[facing=north]
                    fill 6 -61 3 6 -61 11 dirt_path
                    fill -9 -61 6 -2 -61 14 sand
                    fill -10 -61 8 -1 -61 12 sand
                    fill -9 -63 7 -2 -63 13 sand
                    fill -8 -61 7 -3 -62 13 water
                    fill -9 -61 8 -9 -62 12 water
                    fill -2 -61 9 -2 -62 11 water
                    place feature oak -6 -60 19
                    place feature oak 14 -60 20
                    place feature oak -14 -60 13
                    place feature oak 0 -60 25
                    place feature oak 17 -60 11
                    place feature oak -13 -60 27
                    fill 11 -60 10 15 -60 10 oak_fence
                    fill 11 -60 10 11 -60 14 oak_fence
                    """);
            String[] plants = {"poppy", "dandelion", "cornflower", "short_grass", "short_grass", "poppy", "short_grass", "dandelion", "short_grass"};
            int[][] places = {{4, 7}, {8, 6}, {2, 5}, {3, 9}, {-1, 4}, {9, 9}, {8, 10}, {4, 4}, {10, 5}, {0, 13}, {1, 11}, {-4, 4}, {-7, 4}, {-11, 6}, {2, 14}, {12, 7}, {1, 3}, {5, 10}, {-12, 10}, {3, 6}, {13, 5}, {8, 3}, {-2, 16}, {1, 18}};

            for (int i = 0; i < places.length; i++) {
                run(world, "setblock " + places[i][0] + " -60 " + places[i][1] + " " + plants[(i * 4 + i / 3) % plants.length]);
            }

            run(world, """
                    kill @e[type=item]
                    tp @a 0.5 -60 2.5 -12 2
                    """);
            t.waitForChunks(world);
            context.waitTicks(60);
            clean(context);

            // Dirt, painted pixel by pixel with the mouse.
            world.getServer().runCommand(TestCompat.command("setblock 0 -60 0 dirt"));
            context.waitTicks(3);
            Mobs.breakBlock(world, 0, -60, 0);
            Ui dirt = new Ui(t);

            for (char letter : "bBkj".toCharArray()) {
                int color = COLORS.get(letter);
                context.runOnClient(client -> T.call(dirt.screen, "setColor", color));

                if (letter == 'b') {
                    dirt.button("Fill all");
                }

                for (int i = 0; i < 256; i++) {
                    if (letter != 'b' && DIRT.replace("\n", "").charAt(i) == letter) {
                        dirt.clickPixel(i % 16, i / 16);
                    }
                }
            }

            double[] at = History.entryAt(dirt, 1);
            t.click(at[0], at[1]);
            t.move(dirt.px(11), dirt.py(6));
            clean(context);
            t.shot("painting-dirt");
            dirt.finish();
            context.waitForScreen(null);

            // The painted log again, with the key.
            t.view3d(true);
            world.getServer().runCommand(TestCompat.command("give @a oak_log"));
            context.waitTicks(80);
            t.input.pressKey(InputConstants.KEY_K);
            Ui log = new Ui(t);
            T.check(!log.allFaces() && log.face() > 1, "only the sides are selected");
            context.runOnClient(client -> T.call(log.screen, "setColor", COLORS.get('o')));
            t.move(log.layout("viewX") + log.layout("viewSize") * 0.4, log.layout("viewY") + log.layout("viewSize") * 0.6);
            clean(context);
            t.shot("painter");
            log.button("Later");
            context.waitForScreen(null);

            // A picture from another program, on a brick wall.
            T.check(T.privateDisplay(), "this isn't the clipboard of the desktop");
            Clipboard.xclip(t, "-t", "image/png", "-i", Clipboard.picture("png", 640, 480, Readme::sunset).toString());
            Ui wall = Clipboard.open(t, "minecraft:bricks");
            double wallX = wall.layout("viewX"), wallY = wall.layout("viewY"), wallSize = wall.layout("viewSize");
            t.move(wallX + wallSize * 0.35, wallY + wallSize * 0.55);
            context.waitTicks(2);
            t.ctrl(InputConstants.KEY_V);
            t.input.scroll(-4);
            t.move(wallX + wallSize * 0.35, wallY + wallSize * 0.56);
            clean(context);
            t.shot("pasting");
            t.input.pressKey(InputConstants.KEY_ESCAPE);

            // A chest with effects.
            Ui chest = Clipboard.open(t, "minecraft:chest");
            context.runOnClient(client -> {
                int[] pixels = T.get(chest.screen, "pixels"), reference = T.get(chest.screen, "reference");
                System.arraycopy(reference, 0, pixels, 0, pixels.length);
            });
            chest.button("All faces: off");
            boolean room = T.get(chest.screen, "roomyEffects");

            if (!room) {
                chest.button("Effects");
            }

            Tools.kind(t, chest, "HUE");
            t.move(3, 3);
            clean(context);
            t.shot("effects");
            Tools.fillColors(t, chest);
            clean(context);
            t.shot("colors");
            t.input.pressKey(InputConstants.KEY_ESCAPE);

            if (!room) {
                chest.button("< Preview");
            }

            // A pattern with mirrors.
            Ui pattern = Clipboard.open(t, "minecraft:item/firework_star");
            for (int i = 0; i < 4; i++) Tools.kind(t, pattern, "MIRROR");
            int[][] dots = {{0xF3A712, 7, 7}, {0xE4572E, 7, 5}, {0xE4572E, 6, 5}, {0xF2C9B1, 7, 4}, {0xA8C686, 5, 4}, {0x669BBC, 7, 2}, {0x669BBC, 6, 2}, {0x29335C, 7, 1}, {0x669BBC, 5, 3}, {0x8D5A97, 3, 3}, {0x8D5A97, 3, 2}, {0x29335C, 2, 2}, {0xF3A712, 5, 1}};
            for (int[] dot : dots) {
                context.runOnClient(client -> T.call(pattern.screen, "setColor", 0xFF000000 | dot[0]));
                pattern.clickPixel(dot[1], dot[2]);
            }
            t.move(pattern.px(5), pattern.py(1));
            clean(context);
            t.shot("mirror");

            context.runOnClient(client -> ClientCompat.open(null));
            context.waitTicks(3);

            // A cow, which opens its painter as soon as the player looks at it.
            run(world, """
                    summon cow 0.5 -60 5.2 {NoAI:1b,Tags:["model"],Rotation:[150f,0f]}
                    tp @a 0.5 -60 2.5 0 20
                    """);
            Ui cowUi = new Ui(t);
            context.runOnClient(client -> {
                int[] pixels = T.get(cowUi.screen, "pixels");
                System.arraycopy((int[]) cow[1], 0, pixels, 0, pixels.length);
                T.call(cowUi.screen, "setColor", COLORS.get('o'));
            });
            t.move(cowUi.layout("viewX") + cowUi.layout("viewSize") * 0.36, cowUi.layout("viewY") + cowUi.layout("viewSize") * 0.5);
            clean(context);
            t.shot("painting-mob");
            Styling.style(t, "MODERN", true);
            clean(context);
            t.shot("painter-modern");
            Styling.style(t, "MINECRAFT", true);
            cowUi.button("Later");
            context.waitForScreen(null);
            show(context, "cow", cow);

            // A sheep and its wool.
            Object[] sheep = mob(context, "sheep", Readme::sheep);
            run(world, """
                    tp @e[tag=model] 0 -60 -300
                    summon sheep 0.5 -60 5.2 {NoAI:1b,Tags:["model"],Rotation:[150f,0f]}
                    """);
            Ui sheepUi = new Ui(t);
            context.runOnClient(client -> {
                int[] pixels = T.get(sheepUi.screen, "pixels");
                System.arraycopy((int[]) sheep[1], 0, pixels, 0, pixels.length);
                T.call(sheepUi.screen, "setColor", COLORS.get('W'));
            });
            sheepUi.button("2nd view: off");
            context.waitTicks(2);
            var wool = T.<java.util.List<net.minecraft.client.gui.components.Button>>get(sheepUi.screen, "wornButtons2").getFirst();
            t.click(wool.getX() + 5, wool.getY() + 5);
            t.move(3, 3);
            clean(context);
            t.shot("painting-wool");
            sheepUi.button("2nd view: on");
            context.waitTicks(2);
            sheepUi.button("Later");
            context.waitForScreen(null);

            // The world, without the hand and the hotbar.
            run(world, """
                    tp @e[tag=model] 0 -60 -300
                    kill @e[type=item]
                    clear @a
                    gamemode spectator @a
                    summon cow 0.5 -60 9 {NoAI:1b,Rotation:[215f,0f]}
                    summon cow 13.5 -60 13 {NoAI:1b,Rotation:[120f,0f]}
                    summon pig 2.6 -60 8 {NoAI:1b,Rotation:[150f,0f]}
                    """);
            t.hud(false);
            context.runOnClient(client -> client.options.fov().set(60));
            view(t, world, "-1.5 -57.3 -4 -13 8", "painted-world");
            view(t, world, "0.4 -58.4 2.6 36 23", "painted-water");
            run(world, """
                    fill -4 -60 -1 5 -59 5 air
                    setblock -2 -60 1 oak_log
                    setblock -2 -59 1 oak_log
                    setblock -1 -60 1 oak_log[axis=z]
                    setblock 0 -60 1 oak_log[axis=x]
                    setblock 1 -60 1 grass_block
                    setblock 2 -60 1 stone_bricks
                    setblock 2 -59 1 oak_planks
                    setblock 3 -60 1 bricks
                    """);
            view(t, world, "2.4 -58.5 -2.4 16 24", "painted-faces");
            run(world, """
                    fill -2 -60 1 3 -59 1 air
                    summon cow 4.7 -60 9.9 {NoAI:1b,Rotation:[25f,0f]}
                    """);
            view(t, world, "4.5 -60.05 13.75 180 4", "mob-through-window");

            // Nothing here is painted, apart from the grass and the trees.
            run(world, """
                    fill -2 -60 1 5 -57 5 air
                    setblock -3 -60 0 cobblestone
                    setblock -2 -60 0 cobblestone
                    setblock -3 -59 0 cobblestone
                    setblock -2 -60 -1 stone_stairs[facing=west]
                    setblock 3 -60 1 chest[facing=north]
                    setblock 4 -60 1 barrel
                    setblock 4 -59 1 barrel
                    summon sheep -0.3 -60 1.2 {NoAI:1b,Rotation:[200f,0f]}
                    summon zombie 1.6 -60 0.6 {NoAI:1b,Rotation:[170f,0f],equipment:{mainhand:{id:diamond_sword},chest:{id:iron_chestplate},head:{id:iron_helmet}}}
                    """);
            Looks.look(t, "BLOCK", "MISSING");
            Looks.look(t, "ENTITY", "END_PORTAL");
            Looks.look(t, "ITEM", "BORDER_BLUE");
            view(t, world, "0.7 -59.4 -5 0 10", "looks");
            context.setScreen(() -> {
                try {
                    var constructor = com.paintedvoid.client.SetupScreen.class.getDeclaredConstructors()[0];
                    constructor.setAccessible(true);
                    return (net.minecraft.client.gui.screens.Screen) constructor.newInstance((Object) null);
                } catch (ReflectiveOperationException e) {
                    throw new AssertionError(e);
                }
            });
            t.move(3, 3);
            context.waitTicks(5);
            t.shot("setup");

            for (String label : new String[] {"Next", "Modern"}) {
                double[] button = Looks.find(t, label);
                t.click(button[0], button[1]);
                context.waitTicks(3);
            }

            t.move(3, 3);
            context.waitTicks(3);
            t.shot("styles");
            Styling.style(t, "MINECRAFT", true);
            Looks.look(t, "BLOCK", "CUSTOM_1");
            context.setScreen(() -> new com.paintedvoid.client.OptionsScreen(null));
            t.move(3, 3);
            context.waitTicks(3);
            t.shot("options");
            context.setScreen(() -> null);
        }

        context.runOnClient(client -> client.options.fov().set(70));
        t.hud(true);
        History.scale(context, 0, 1280, 720);
        T.finish();
    }
}
