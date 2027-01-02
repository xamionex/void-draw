package com.paintedvoid.client.style;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Properties;

/**
 * The style that the player chose, and what it does to everything that the game draws on our screens.
 * Buttons, sliders and so on are normal ones. While one of our screens is drawn, the mixins ask here first whether something else should be drawn instead of their textures.
 *
 * Void Paint, Void Record and Rulix all have this package, so that each works without the other. The files should stay the same, apart from the names in StyleHome.
 */
public final class Styles {
    private static final String OURS = Styles.class.getPackageName().replace(".style", "");
    private static final String STYLE = "style", THEME = "theme";

    private static Style style = Style.MINECRAFT;
    private static boolean dark = true;
    /** Did the player ever choose one? */
    private static boolean chosen;

    /** Null while something is drawn that isn't ours, or that has the style of the game. */
    private static Style active;
    private static Style.Palette colors;
    /** Colors of text that are known already. */
    private static final Map<Style.Palette, Int2IntOpenHashMap> READABLE = new IdentityHashMap<>();

    private Styles() {}

    static Component text(String id) { return Component.translatable("options." + StyleHome.MOD + "." + id); }

    public static Style style() { return style; }

    public static boolean isDark() { return dark; }

    public static void set(Style style, boolean dark) {
        Styles.style = style;
        Styles.dark = dark;
        chosen = true;
        StyleHome.save();
    }

    public static void read(Properties saved) {
        chosen = saved.containsKey(STYLE);
        style = Style.byId(saved.getProperty(STYLE, ""));
        dark = !saved.getProperty(THEME, "dark").equals("light");
    }

    public static void write(Properties saved) {
        if (!chosen) return;
        saved.setProperty(STYLE, style.id());
        saved.setProperty(THEME, dark ? "dark" : "light");
    }

    /** Starts with what was chosen for the other mod, if there's nothing for this one yet. */
    static void suggest() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve(StyleHome.OTHER_FILE);
        if (chosen || !Files.exists(file)) return;
        Properties other = new Properties();
        try (var in = Files.newBufferedReader(file)) {
            other.load(in);
            read(other);
        } catch (IOException | IllegalArgumentException e) {
            // then it starts with the normal one
        }
    }

    // ------------------------------------------------------------------ what's being drawn

    public static void draw(Screen screen, Runnable drawing) {
        if (screen.getClass().getPackageName().startsWith(OURS)) draw(style, dark, drawing);
        else drawing.run();
    }

    static void draw(Style style, boolean dark, Runnable drawing) {
        Style before = active;
        Style.Palette colorsBefore = colors;
        active = style.hasThemes() ? style : null;
        colors = style.palette(dark);
        try {
            drawing.run();
        } finally {
            active = before;
            colors = colorsBefore;
        }
    }

    public static boolean isActive() { return active != null; }

    /** @return whether it was drawn, so that the game doesn't have to */
    public static boolean sprite(GuiGraphicsExtractor ctx, Identifier sprite, int x, int y, int w, int h, int color) {
        return active != null && sprite.getNamespace().equals("minecraft") && StylePainter.sprite(ctx, active, colors, sprite.getPath(), x, y, w, h, color >>> 24);
    }

    /** The same for textures that aren't in the atlas. */
    public static boolean texture(GuiGraphicsExtractor ctx, Identifier texture, int x0, int x1, int y0, int y1) {
        return active != null && texture.getNamespace().equals("minecraft") && StylePainter.texture(ctx, colors, texture.getPath(), x0, x1, y0, y1);
    }

    // ------------------------------------------------------------------ colors of our own drawings, which get the normal color and return the one of the style

    public static int panel(int normal) { return active == null ? normal : colors.panel(); }

    public static int line(int normal) { return active == null ? normal : colors.line(); }

    /** The same as panel, but nothing shows through it. */
    public static int solid(int normal) { return active == null ? normal : colors.solid(); }

    /** What 3D shapes are in front of. It always stays dark, because the lines on them are bright. */
    public static int view(int normal) { return active == null ? normal : 0xFF2A2F3A; }

    /** What was chosen. */
    static int accent(int normal) { return active == null ? normal : colors.accent(); }

    /** Something that has to stand out, like what's selected. */
    public static int mark(int normal) { return active == null ? normal : readable(normal, 2.5); }

    /** The color of text. The style of the game has white text with colors that are made for dark backgrounds. */
    public static int text(int normal) {
        if (active == null) return normal;
        return READABLE.computeIfAbsent(colors, p -> new Int2IntOpenHashMap()).computeIfAbsent(normal, c -> readable(c, active == Style.CONTRAST ? 7 : 4.5));
    }

    /** Text can have several colors, which are a part of it. */
    public static FormattedCharSequence text(FormattedCharSequence text) {
        if (active == null) return text;
        Style.Palette palette = colors;
        Style style = active;
        return sink -> text.accept((position, look, codePoint) -> {
            if (look.getColor() == null) return sink.accept(position, look, codePoint);
            // text is only read later, when nothing is being drawn any more
            Style before = active;
            Style.Palette colorsBefore = colors;
            active = style;
            colors = palette;
            int color = text(0xFF000000 | look.getColor().getValue()) & 0xFFFFFF;
            active = before;
            colors = colorsBefore;
            return sink.accept(position, look.withColor(color), codePoint);
        });
    }

    private static int readable(int color, double contrast) {
        int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255, alpha = color & 0xFF000000;
        int most = Math.max(r, Math.max(g, b)), least = Math.min(r, Math.min(g, b));
        int solid = colors.solid();
        // from white to black it's about how important something is
        if (most - least < 40) return alpha | mix(solid, colors.text(), (float) Math.pow(Math.max(most / 255f, active == Style.CONTRAST ? 0.9f : 0.55f), 0.8)) & 0xFFFFFF;
        boolean light = luminance(solid) > 0.3;
        int to = light ? 0 : 0xFFFFFF, out = color & 0xFFFFFF;
        if (light && r > 200 && g > 200) out = 0xE07800; // dark yellow is a muddy green
        for (int i = 0; i < 20 && contrast(out, solid) < contrast; i++) out = mix(out, to, 0.1f) & 0xFFFFFF;
        return alpha | out;
    }

    static int mix(int a, int b, float part) {
        int out = 0;
        for (int shift = 0; shift < 32; shift += 8) out |= Math.round((a >>> shift & 255) * (1 - part) + (b >>> shift & 255) * part) << shift;
        return out;
    }

    private static double contrast(int a, int b) {
        double x = luminance(a) + 0.05, y = luminance(b) + 0.05;
        return Math.max(x, y) / Math.min(x, y);
    }

    private static double luminance(int color) {
        double[] parts = new double[3];
        for (int i = 0; i < 3; i++) {
            double c = (color >> 16 - 8 * i & 255) / 255.0;
            parts[i] = c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * parts[0] + 0.7152 * parts[1] + 0.0722 * parts[2];
    }
}
