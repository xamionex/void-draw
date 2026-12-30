package com.paintedvoid.client.style;

import net.minecraft.network.chat.Component;

import java.util.Locale;

/** How the screens of this mod look. MINECRAFT leaves everything to the game and its resource packs, all others have a dark and a light theme. */
public enum Style {
    MINECRAFT(0, 0, null, null),
    MODERN(4, 0.5f,
            new Palette(0xF016181D, 0xF016181D, 0xFF16181D, 0xFF1F2229, 0xFF3A4050, 0xFF2B2F39, 0xFF3A4152, 0xFF1D2027, 0xFF434A5B, 0xFF6FA8FF, 0xFF2A2E37, 0xFF101217, 0xFF4C8DFF, 0xFFF2F4F8),
            new Palette(0xF2EEF1F6, 0xF2EEF1F6, 0xFFEEF1F6, 0xFFFFFFFF, 0xFFC4CBD8, 0xFFFFFFFF, 0xFFE3EDFF, 0xFFE6E9EF, 0xFFBCC4D2, 0xFF2F6FED, 0xFFD5DAE3, 0xFFFFFFFF, 0xFF2F6FED, 0xFF1B1F27)),
    SLEEK(1.5f, 0.34f,
            new Palette(0xF40B0B0D, 0xF40B0B0D, 0xFF0B0B0D, 0x14FFFFFF, 0x38FFFFFF, 0x00FFFFFF, 0x24FFFFFF, 0x00FFFFFF, 0x4CFFFFFF, 0xFFFFFFFF, 0x1EFFFFFF, 0x10FFFFFF, 0xFFE6E6EA, 0xFFEDEDF0),
            new Palette(0xF6FAFAFA, 0xF6FAFAFA, 0xFFFAFAFA, 0x0C000000, 0x38000000, 0x00000000, 0x16000000, 0x00000000, 0x55000000, 0xFF111111, 0x1E000000, 0x0A000000, 0xFF2A2A2E, 0xFF141416)),
    GLASS(6, 0.5f,
            new Palette(0x66101A2C, 0x880A101C, 0xFF2A3548, 0x26FFFFFF, 0x50FFFFFF, 0x30FFFFFF, 0x5CFFFFFF, 0x12FFFFFF, 0x66FFFFFF, 0xE0FFFFFF, 0x28FFFFFF, 0x50000814, 0xFFA5D8FF, 0xFFFFFFFF),
            new Palette(0xA8F4F8FF, 0xC0E2ECFA, 0xFFE6EEF8, 0x70FFFFFF, 0x50405878, 0x90FFFFFF, 0xE8FFFFFF, 0x40FFFFFF, 0x70506888, 0xFF2C7BD6, 0x30506888, 0xA0FFFFFF, 0xFF2C7BD6, 0xFF14202E)),
    RETRO(0, 1,
            new Palette(0xFF3A3A3A, 0xFF3A3A3A, 0xFF3A3A3A, 0xFF2C2C2C, 0xFF6E6E6E, 0xFF474747, 0xFF545454, 0xFF3E3E3E, 0xFF7C7C7C, 0xFF8FA8FF, 0xFF1A1A1A, 0xFF242424, 0xFF6C86E8, 0xFFECECEC),
            new Palette(0xFFC0C0C0, 0xFFC0C0C0, 0xFFC0C0C0, 0xFFD2D2D2, 0xFF808080, 0xFFC6C6C6, 0xFFD8D8D8, 0xFFBCBCBC, 0xFFFFFFFF, 0xFF000080, 0xFF6E6E6E, 0xFFFFFFFF, 0xFF000080, 0xFF000000)),
    NEON(3, 0.67f,
            new Palette(0xF4080510, 0xF4160822, 0xFF0C0716, 0xFF150B26, 0xFF7A2BC0, 0xFF140A24, 0xFF2C1050, 0xFF0E0818, 0xFFFF2FD0, 0xFF21F3FF, 0xFF4A2358, 0xFF07040E, 0xFF21F3FF, 0xFFF6F0FF),
            new Palette(0xF6FFF6FD, 0xF6EEF9FF, 0xFFFFF6FD, 0xFFFFFFFF, 0xFFD9A3E8, 0xFFFFFFFF, 0xFFFFE4F8, 0xFFF6EAF4, 0xFFE0109A, 0xFF0095B8, 0xFFE3BFD8, 0xFFFFFFFF, 0xFF0095B8, 0xFF2A0A2E)),
    CONTRAST(0, 1,
            new Palette(0xFF000000, 0xFF000000, 0xFF000000, 0xFF000000, 0xFFFFFFFF, 0xFF000000, 0xFF000000, 0xFF000000, 0xFFFFFFFF, 0xFFFFFF00, 0xFF8C8C8C, 0xFF000000, 0xFFFFFF00, 0xFFFFFFFF),
            new Palette(0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF000000, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF000000, 0xFF0000D0, 0xFF767676, 0xFFFFFFFF, 0xFF0000D0, 0xFF000000));

    /**
     * @param back    goes over the blurred game, from top to bottom
     * @param solid   about what's behind text, to choose colors that can be read
     * @param panel   boxes with something in them
     * @param line    around those, and between parts of the screen
     * @param button  followed by the ones under the mouse, and the ones that can't be used, and then the same for the edges
     * @param field   where text or a value is entered
     * @param accent  what's chosen
     */
    record Palette(int back, int backBottom, int solid, int panel, int line, int button, int buttonHover, int buttonOff, int edge, int edgeHover, int edgeOff, int field, int accent, int text) {}

    /** Of the corners, and how thick edges are. In pixels of the GUI, so they can be fractions. */
    final float radius, thickness;
    private final Palette dark, light;

    Style(float radius, float thickness, Palette dark, Palette light) {
        this.radius = radius;
        this.thickness = thickness;
        this.dark = dark;
        this.light = light;
    }

    Palette palette(boolean dark) { return dark ? this.dark : light; }

    public boolean hasThemes() { return dark != null; }

    String id() { return name().toLowerCase(Locale.ROOT); }

    static Style byId(String id) {
        for (Style s : values()) if (s.id().equals(id)) return s;
        return MINECRAFT;
    }

    public Component label() { return Styles.text("style." + id()); }

    Component description() { return Styles.text("style." + id() + ".description"); }
}
