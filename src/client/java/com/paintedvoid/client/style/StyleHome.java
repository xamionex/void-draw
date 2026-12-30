package com.paintedvoid.client.style;

import com.paintedvoid.client.PersonalOptions;

/** The only part of this package that isn't the same in both mods. */
final class StyleHome {
    static final String MOD = "paintedvoid";
    /** The options of the other mod. */
    static final String OTHER_FILE = "voidrecord.properties";

    private StyleHome() {}

    static void save() { PersonalOptions.save(); }
}
