package com.paintedvoid;

import java.util.Locale;

/** What the host can choose for a world. These aren't game rules, because Fabric turns away players without the mod when there are any new ones. */
public enum PaintOption {
    INVULNERABLE_WHILE_DRAWING(true),
    DRAW_MOBS(false),
    INVULNERABLE_MOBS(true),
    HIDE_UNPAINTED_BLOCKS(true),
    HIDE_UNPAINTED_MOBS(true);

    public final boolean byDefault;

    PaintOption(boolean byDefault) { this.byDefault = byDefault; }

    /** Used in commands, translations and the settings file. */
    public String id() { return name().toLowerCase(Locale.ROOT); }
}
