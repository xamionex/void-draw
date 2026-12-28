package com.paintedvoid;

import java.util.Locale;

/** What the host can choose for a world. These aren't game rules, because Fabric turns away players without the mod when there are any new ones. */
public enum PaintOption {
    INVULNERABLE_WHILE_DRAWING(true),
    DRAW_MOBS(true),
    INVULNERABLE_MOBS(true),
    HIDE_UNPAINTED_BLOCKS(true),
    HIDE_UNPAINTED_MOBS(true),
    // older versions go by the order, so new ones have to be last
    /** Only clients know the normal textures, so they check both of these (see Match). */
    MATCH_COLORS,
    MATCH_OUTLINES;

    /** What a percentage is when it's only known to be on. Version 2.0.0 had no other choice. */
    public static final int USUAL_PERCENT = 60;

    public final boolean byDefault;
    /** From 0, which means off, to 100. All others are only on or off. */
    public final boolean isPercent;

    PaintOption(boolean byDefault) {
        this.byDefault = byDefault;
        this.isPercent = false;
    }

    /** A percentage that's off by default. */
    PaintOption() {
        this.byDefault = false;
        this.isPercent = true;
    }

    /** Used in commands, translations and the settings file. */
    public String id() { return name().toLowerCase(Locale.ROOT); }
}
