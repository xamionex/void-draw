package com.paintedvoid.test;

import com.paintedvoid.client.PaintScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameMode;

public class PaintedVoidClientTest implements FabricClientGameTest {
    private static ServerPlayerEntity player(net.minecraft.server.MinecraftServer s) {
        return s.getPlayerManager().getPlayerList().get(0);
    }

    /** Paints whatever painters are still queued (plain grey stripes), until none open. */
    private void drainPainters(ClientGameTestContext ctx) {
        for (int n = 0; n < 12; n++) {
            ctx.waitTicks(30);
            if (!ctx.computeOnClient(c -> c.currentScreen instanceof PaintScreen)) return;
            ctx.runOnClient(c -> {
                PaintScreen s = (PaintScreen) c.currentScreen;
                System.out.println("[pv-test] also painting " + s.testKey());
                s.testPattern(0xFF9AA3AD, 0xFF5D646C);
                s.testSubmit();
            });
        }
    }

    private void paint(ClientGameTestContext ctx, String shot, int a, int b) {
        paint(ctx, shot, a, b, 0, 0);
    }

    /** ringA/ringB != 0: also paint different rings on the top and bottom faces only. */
    private void paint(ClientGameTestContext ctx, String shot, int a, int b, int ringA, int ringB) {
        ctx.waitForScreen(PaintScreen.class);
        ctx.runOnClient(c -> ((PaintScreen) c.currentScreen).testPattern(a, b));
        if (ringA != 0) ctx.runOnClient(c -> {
            PaintScreen s = (PaintScreen) c.currentScreen;
            s.testRings(0, ringA, ringB);
            s.testRings(1, ringA, ringB);
        });
        ctx.waitTicks(2);
        ctx.takeScreenshot(shot);
        ctx.runOnClient(c -> ((PaintScreen) c.currentScreen).testSubmit());
        ctx.waitFor(c -> !(c.currentScreen instanceof PaintScreen) || ((PaintScreen) c.currentScreen).isFresh(), 100);
        ctx.waitTicks(5);
    }

    @Override
    public void runTest(ClientGameTestContext ctx) {
        try (TestSingleplayerContext sp = ctx.worldBuilder().create()) {
            sp.getClientWorld().waitForChunksRender();
            sp.getServer().runCommand("gamemode survival @a");
            sp.getServer().runCommand("tp @a 0 -60 0 0 35");
            sp.getServer().runCommand("setblock 2 -60 3 oak_log");
            sp.getServer().runCommand("setblock 2 -59 3 oak_log");
            sp.getServer().runCommand("setblock 2 -58 3 oak_leaves");
            sp.getServer().runCommand("setblock 0 -60 3 oak_log[axis=x]");
            sp.getServer().runCommand("setblock -2 -60 3 oak_log");
            ctx.waitTicks(20);
            sp.getClientWorld().waitForChunksRender();
            ctx.takeScreenshot("pv_1_void");

            // break a grass block -> painter opens
            sp.getServer().runOnServer(s -> player(s).interactionManager.tryBreakBlock(new BlockPos(1, -61, 2)));
            paint(ctx, "pv_2_painter_grass", 0xFF4CAF50, 0xFF2E7D32);
            sp.getClientWorld().waitForChunksRender();
            ctx.takeScreenshot("pv_3_grass_painted");

            // grass drops dirt -> picking it up asks for dirt; also break a log
            sp.getServer().runOnServer(s -> player(s).getInventory().insertStack(new ItemStack(Items.DIRT, 2)));
            paint(ctx, "pv_4_painter_dirt", 0xFF8D5A32, 0xFF6B3E1E);
            sp.getServer().runOnServer(s -> player(s).interactionManager.tryBreakBlock(new BlockPos(2, -60, 3)));
            ctx.waitForScreen(PaintScreen.class);
            ctx.runOnClient(c -> {
                PaintScreen s = (PaintScreen) c.currentScreen;
                s.testPattern(0xFF7A3FC9, 0xFF4A2080);
                s.testLinkFaces(3, 1, 5); // south, shift-click top and east
                s.testRings(-1, 0xFFF5D33A, 0xFFF08A24);
            });
            ctx.waitTicks(2);
            ctx.takeScreenshot("pv_5a_painter_linked_faces");
            paint(ctx, "pv_5_painter_log", 0xFF7A3FC9, 0xFF4A2080, 0xFFF5D33A, 0xFFF08A24);
            sp.getServer().runOnServer(s -> player(s).getInventory().insertStack(new ItemStack(Items.DIAMOND, 3)));
            paint(ctx, "pv_6_painter_diamond", 0xFF6FE3E0, 0xFF1F9C99);
            // a pool of water in front, then step into water -> painter for water
            sp.getServer().runCommand("fill -3 -61 5 3 -61 8 water");
            sp.getServer().runCommand("setblock 0 -60 0 water");
            ctx.waitForScreen(PaintScreen.class);
            // skip it with Esc: it must not come back while still standing in it...
            ctx.runOnClient(c -> c.currentScreen.close());
            ctx.waitTicks(40);
            ctx.runOnClient(c -> {
                if (c.currentScreen instanceof PaintScreen) throw new AssertionError("painter reopened while still in the water");
            });
            // ...but must come back after getting out and jumping in again
            sp.getServer().runCommand("setblock 0 -60 0 air");
            sp.getServer().runCommand("tp @a 0 -60 -4 0 35");
            ctx.waitTicks(20);
            sp.getServer().runCommand("setblock 0 -60 -4 water");
            ctx.waitForScreen(PaintScreen.class);
            System.out.println("[pv-test] water painter reopened after skipping");
            ctx.runOnClient(c -> {
                var scr = (PaintScreen) c.currentScreen;
                scr.testOpacityDrag();
            });
            paint(ctx, "pv_6b_painter_water", 0x993F76E4, 0x99A8D8FF);
            sp.getServer().runCommand("setblock 0 -60 -4 air");
            sp.getServer().runCommand("tp @a 0 -60 0 0 35");
            ctx.waitTicks(20);
            sp.getClientWorld().waitForChunksRender();
            ctx.takeScreenshot("pv_7_world_after");
            sp.getServer().runCommand("tp @a 0 -56.5 -1 0 50");
            ctx.waitTicks(10);
            sp.getClientWorld().waitForChunksRender();
            ctx.takeScreenshot("pv_7b_logs_from_above");
            sp.getServer().runCommand("tp @a -1.5 -57 1.5 0 60");
            ctx.waitTicks(10);
            sp.getClientWorld().waitForChunksRender();
            ctx.takeScreenshot("pv_7c_upright_log_top");
            sp.getServer().runCommand("tp @a 0 -60 0 0 90");
            ctx.waitTicks(10);
            sp.getClientWorld().waitForChunksRender();
            ctx.takeScreenshot("pv_8_looking_down");

            // one cow in the open, one sealed in a (clear) stone room: only the first should show
            sp.getServer().runCommand("fill -8 -61 10 -4 -57 14 stone hollow");
            sp.getServer().runCommand("summon cow -6 -60 12 {NoAI:1b,Tags:[\"hidden\"]}");
            sp.getServer().runCommand("summon cow 4 -60 12 {NoAI:1b,Tags:[\"open\"]}");
            sp.getServer().runCommand("tp @a 0 -60 3 0 10");
            ctx.waitTicks(20);
            sp.getClientWorld().waitForChunksRender();
            ctx.takeScreenshot("pv_9_mob_in_clear_room");
            // open a window in the room: now the cow is visible through it
            sp.getServer().runCommand("setblock -4 -60 12 air");
            sp.getServer().runCommand("setblock -4 -59 12 air");
            sp.getServer().runCommand("tp @a 2 -60 12 90 10");
            ctx.waitTicks(10);
            sp.getClientWorld().waitForChunksRender();
            ctx.takeScreenshot("pv_9b_mob_through_window");
            // a painted block whose middle was left clear: the clear part shows sky, not the cow behind it
            sp.getServer().runCommand("setblock 3 -60 1 cobblestone");
            ctx.waitTicks(5);
            sp.getServer().runOnServer(s -> player(s).interactionManager.tryBreakBlock(new BlockPos(3, -60, 1)));
            ctx.waitForScreen(PaintScreen.class);
            ctx.runOnClient(c -> ((PaintScreen) c.currentScreen).testFrame(0xFFD04A2A));
            ctx.runOnClient(c -> ((PaintScreen) c.currentScreen).testSubmit());
            drainPainters(ctx);
            sp.getServer().runCommand("fill 3 -60 9 5 -59 9 cobblestone");
            sp.getServer().runCommand("tp @a 4 -60 7 0 0");
            ctx.waitTicks(20);
            sp.getClientWorld().waitForChunksRender();
            ctx.takeScreenshot("pv_9c_clear_middle_shows_sky");
            // painted leaves with a clear middle: you see through to the cow behind
            sp.getServer().runCommand("fill 3 -60 9 5 -59 9 birch_leaves[persistent=true]");
            sp.getServer().runCommand("setblock 3 -60 1 birch_leaves[persistent=true]");
            ctx.waitTicks(5);
            sp.getServer().runOnServer(s -> player(s).interactionManager.tryBreakBlock(new BlockPos(3, -60, 1)));
            ctx.waitForScreen(PaintScreen.class);
            ctx.runOnClient(c -> ((PaintScreen) c.currentScreen).testFrame(0xFF3E8E2A));
            ctx.runOnClient(c -> ((PaintScreen) c.currentScreen).testSubmit());
            drainPainters(ctx);
            sp.getServer().runCommand("tp @a 4 -60 7 0 0");
            ctx.waitTicks(20);
            sp.getClientWorld().waitForChunksRender();
            ctx.takeScreenshot("pv_9d_leaves_see_through");
            sp.getServer().runCommand("fill 3 -60 9 5 -59 9 air");

            // painted water animates: two screenshots a bit apart
            sp.getServer().runCommand("tp @a 0 -59 4 0 60");
            ctx.waitTicks(10);
            sp.getClientWorld().waitForChunksRender();
            ctx.takeScreenshot("pv_10a_water_anim");
            ctx.waitTicks(12);
            ctx.takeScreenshot("pv_10b_water_anim");

            // put on iron armour: painters open for the items and for how the armour looks worn
            sp.getServer().runCommand("tp @a 0 -60 0 0 10");
            sp.getServer().runCommand("item replace entity @a armor.head with iron_helmet");
            sp.getServer().runCommand("item replace entity @a armor.chest with iron_chestplate");
            sp.getServer().runCommand("item replace entity @a armor.legs with iron_leggings");
            sp.getServer().runCommand("item replace entity @a armor.feet with iron_boots");
            boolean[] armorDone = {false};
            for (int n = 0; n < 8 && !armorDone[0]; n++) {
                ctx.waitForScreen(PaintScreen.class);
                String k = ctx.computeOnClient(c -> ((PaintScreen) c.currentScreen).testKey().toString());
                System.out.println("[pv-test] painter opened for " + k);
                if (k.equals("minecraft:armor/iron")) {
                    ctx.waitForScreen(PaintScreen.class);
                    int changed = ctx.computeOnClient(c -> {
                        PaintScreen s = (PaintScreen) c.currentScreen;
                        if (!s.isShape()) throw new AssertionError("armour should be painted in 3D");
                        s.testShapeFill(0, 0xFF2BB5A8); // helmet
                        s.testShapeFill(1, 0xFFE8C23A); // chest
                        s.testShapeFill(2, 0xFF2F5FD0); // legs
                        s.testShapeFill(3, 0xFF6B3E1E); // boots
                        s.testPiece(-1);
                        return s.testShapeClick(0xFFB0302A, 0, 0); // a red patch on the front, clicked on the model
                    });
                    System.out.println("[pv-test] clicking the 3D armour changed " + changed + " pixels");
                    if (changed == 0) throw new AssertionError("clicking the 3D model painted nothing");
                    ctx.runOnClient(c -> ((PaintScreen) c.currentScreen).testShapeClick(0xFFB0302A, 30, 15));
                    ctx.waitTicks(2);
                    ctx.takeScreenshot("pv_11_painter_armor");
                    ctx.runOnClient(c -> ((PaintScreen) c.currentScreen).testSubmit());
                    ctx.waitFor(c -> !(c.currentScreen instanceof PaintScreen) || ((PaintScreen) c.currentScreen).isFresh(), 100);
                    ctx.waitTicks(5);
                    armorDone[0] = true;
                } else {
                    paint(ctx, "pv_11_painter_" + k.replace(':', '_').replace('/', '_'), 0xFF9AA3AD, 0xFF5D646C);
                }
            }
            if (!armorDone[0]) throw new AssertionError("armour painter never opened");
            drainPainters(ctx);
            ctx.runOnClient(c -> c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT));
            ctx.waitTicks(10);
            ctx.takeScreenshot("pv_12_wearing_painted_armor");
            ctx.runOnClient(c -> c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON));

            // hold a painted stick: it should have thickness like a normal item
            sp.getServer().runCommand("item replace entity @a weapon.mainhand with stick");
            ctx.waitForScreen(PaintScreen.class);
            ctx.runOnClient(c -> {
                PaintScreen s = (PaintScreen) c.currentScreen;
                s.testStick(0xFFC98A3D, 0xFF7A4E1E);
                s.testSubmit();
            });
            drainPainters(ctx);
            sp.getServer().runCommand("tp @a 0 -60 0 -60 -40");
            ctx.waitTicks(10);
            ctx.takeScreenshot("pv_13_holding_stick");
            ctx.runOnClient(c -> c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT));
            sp.getServer().runCommand("tp @a 0 -60 0 150 20");
            ctx.waitTicks(10);
            ctx.takeScreenshot("pv_13b_holding_stick_3rd");
            ctx.runOnClient(c -> c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON));

            // a shield is painted in 3D too, and held it shows the painting
            sp.getServer().runCommand("item replace entity @a weapon.offhand with shield");
            ctx.waitForScreen(PaintScreen.class);
            int sc = ctx.computeOnClient(c -> {
                PaintScreen s = (PaintScreen) c.currentScreen;
                if (!s.testKey().toString().equals("minecraft:item/shield") || !s.isShape())
                    throw new AssertionError("expected the 3D shield painter, got " + s.testKey());
                s.testShapeFill(-1, 0xFF7A4E1E);
                return s.testShapeClick(0xFFF5D33A, 0, 0);
            });
            System.out.println("[pv-test] clicking the 3D shield changed " + sc + " pixels");
            ctx.runOnClient(c -> ((PaintScreen) c.currentScreen).testShapeClick(0xFFF5D33A, 20, 10));
            ctx.waitTicks(2);
            ctx.takeScreenshot("pv_14_painter_shield");
            ctx.runOnClient(c -> ((PaintScreen) c.currentScreen).testSubmit());
            drainPainters(ctx);
            sp.getServer().runCommand("tp @a 0 -60 0 0 10");
            ctx.waitTicks(10);
            ctx.takeScreenshot("pv_15_holding_shield");
            ctx.runOnClient(c -> c.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT));
            ctx.waitTicks(10);
            ctx.takeScreenshot("pv_15b_holding_shield_3rd");
            ctx.runOnClient(c -> c.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON));
            sp.getServer().runCommand("item replace entity @a weapon.offhand with air");

            // a bed is painted on its real 3D shape, and placed it shows the painting
            sp.getServer().runCommand("setblock 2 -60 3 red_bed[part=foot,facing=south]");
            sp.getServer().runCommand("setblock 2 -60 4 red_bed[part=head,facing=south]");
            ctx.waitTicks(5);
            sp.getServer().runOnServer(s -> player(s).interactionManager.tryBreakBlock(new BlockPos(2, -60, 3)));
            ctx.waitForScreen(PaintScreen.class);
            int bc = ctx.computeOnClient(c -> {
                PaintScreen s = (PaintScreen) c.currentScreen;
                if (!s.testKey().toString().equals("minecraft:red_bed") || !s.isShape())
                    throw new AssertionError("expected the 3D bed painter, got " + s.testKey());
                s.testShapeFill(-1, 0xFF8A5A2E);  // wood everywhere
                s.testShapeFill(0, 0xFFF0F0F0);   // head half
                s.testShapeFill(1, 0xFF3A6FD8);   // foot half
                s.testPiece(-1);
                return s.testShapeClick(0xFFF5D33A, 30, 40);
            });
            System.out.println("[pv-test] clicking the 3D bed changed " + bc + " pixels");
            if (bc == 0) throw new AssertionError("clicking the 3D bed painted nothing");
            ctx.waitTicks(2);
            ctx.takeScreenshot("pv_16_painter_bed");
            ctx.runOnClient(c -> ((PaintScreen) c.currentScreen).testSubmit());
            drainPainters(ctx);
            sp.getServer().runCommand("setblock 2 -60 3 red_bed[part=foot,facing=south]");
            sp.getServer().runCommand("setblock 2 -60 4 red_bed[part=head,facing=south]");
            sp.getServer().runCommand("tp @a 0 -59 1 -40 40");
            ctx.waitTicks(10);
            sp.getClientWorld().waitForChunksRender();
            ctx.takeScreenshot("pv_17_placed_bed");
        }
    }
}
