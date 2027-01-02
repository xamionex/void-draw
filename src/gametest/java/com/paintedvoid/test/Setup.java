package com.paintedvoid.test;

import com.paintedvoid.client.compat.ClientCompat;
import java.io.IOException;
import java.nio.file.Files;

import com.mojang.blaze3d.platform.InputConstants;
import com.paintedvoid.client.PaintScreen;
import com.paintedvoid.client.SetupScreen;

import net.minecraft.client.gui.screens.TitleScreen;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;

/** The screen that opens once when the game starts. Needs -Ponboarding, because all other tests skip it. */
public final class Setup {
    private Setup() {
    }

    private static void click(T t, String label) {
        double[] at = Looks.find(t, label);
        if (at == null) throw new AssertionError("no button " + label);
        t.click(at[0], at[1]);
    }

    public static void setup(ClientGameTestContext context) {
        Class<?> options = T.type("com.paintedvoid.client.PersonalOptions");
        context.runOnClient(c -> T.set(options, "setupDone", false));
        context.waitTicks(5);
        T t = new T(context);
        T.check(t.client(c -> ClientCompat.screen()) instanceof SetupScreen, "it opens on its own");
        Looks.look(t, "ENTITY", "END_PORTAL");
        Looks.look(t, "BLOCK", "MISSING");
        Looks.look(t, "ITEM", "BORDER_BLUE");

        for (int[] size : new int[][] {{1280, 720}, {1920, 1080}, {854, 480}, {640, 480}}) {
            t.input.resizeWindow(size[0], size[1]);
            context.waitTicks(5);
            t.shot("setup-" + size[0]);
        }

        t.move(t.client(c -> ClientCompat.screen().width / 2.0), t.client(c -> ClientCompat.screen().height / 2.0));
        t.input.scroll(-100);
        context.waitTicks(3);
        t.shot("setup-scrolled");
        t.input.resizeWindow(1280, 720);
        context.waitTicks(3);

        for (int i = 0; i < 4; i++) click(t, "Missing Texture".equals(label(t)) ? "Missing Texture" : label(t));

        T.check(Looks.chosen(t, "BLOCK").equals("CUSTOM_1"), "blocks: " + Looks.chosen(t, "BLOCK"));
        context.waitTicks(2);
        t.shot("setup-custom");
        click(t, "Draw Custom 1");
        T.check(t.client(c -> ClientCompat.screen()) instanceof PaintScreen, "it opens the painter");
        Ui ui = new Ui(t);
        context.runOnClient(c -> T.set2(ui.screen, "color", 0xFF30A0E0));
        ui.button("Fill all");
        ui.finish();
        context.waitTicks(3);
        T.check(t.client(c -> ClientCompat.screen()) instanceof SetupScreen, "and comes back");
        t.shot("setup-drawn");
        click(t, "Next");
        context.waitTicks(3);
        T.check(t.client(c -> ClientCompat.screen().getClass().getSimpleName()).equals("StyleScreen"), "the styles are on the second page");

        for (int[] size : new int[][] {{640, 480}, {854, 480}, {1920, 1080}, {1280, 720}}) {
            t.input.resizeWindow(size[0], size[1]);
            context.waitTicks(3);
            t.shot("style-" + size[0]);
        }

        click(t, "Back");
        context.waitTicks(2);
        T.check(t.client(c -> ClientCompat.screen()) instanceof SetupScreen, "it can go back");
        click(t, "Next");

        for (String style : new String[] {"Modern", "Sleek", "Glass", "Retro", "Neon", "High Contrast"}) {
            click(t, style);
            t.move(3, 3);
            context.waitTicks(2);
            t.shot("style-" + style);
            click(t, "Theme: Dark");
            t.move(3, 3);
            context.waitTicks(2);
            t.shot("style-" + style + "-light");
            click(t, "Theme: Light");
        }

        click(t, "Neon");
        click(t, "Theme: Dark");
        click(t, "Done");
        context.waitTicks(20);
        T.check(t.client(c -> ClientCompat.screen()) instanceof TitleScreen, "then the title screen stays");

        try {
            T.check(Files.readString(FabricLoader.getInstance().getConfigDir().resolve("paintedvoid.properties")).contains("setup_done=true"), "it won't open the next time");
            String saved = Files.readString(FabricLoader.getInstance().getConfigDir().resolve("paintedvoid.properties"));
            T.check(saved.contains("style=neon") && saved.contains("theme=light"), "the style is saved");
        } catch (IOException e) {
            throw new AssertionError(e);
        }

        Styling.style(t, "MINECRAFT", true);
        t.normalLooks();
        T.finish();
    }

    private static String label(T t) {
        String look = Looks.chosen(t, "BLOCK");
        return look.equals("MISSING") ? "Missing Texture" : "World Border (" + (look.equals("BORDER_BLUE") ? "Blue" : look.equals("BORDER_RED") ? "Red" : "Green") + ")";
    }
}
