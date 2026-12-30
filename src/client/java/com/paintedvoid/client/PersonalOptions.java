package com.paintedvoid.client;

import com.paintedvoid.PaintedVoid;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

/** What only matters for the player at this computer, in every world. */
public final class PersonalOptions {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("paintedvoid.properties");
    private static final String SHOW_ORIGINAL = "show_original", SHOW_OTHER_SIDE = "show_other_side", SEPARATE_FACES = "separate_faces", VIEW_3D = "view_3d", SETUP_DONE = "setup_done";
    private static boolean showOriginal = true, showOtherSide, separateFaces = true, view3d = true, setupDone;

    private static final Look[] LOOKS = new Look[Look.Kind.values().length];

    static {
        for (Look.Kind kind : Look.Kind.values()) LOOKS[kind.ordinal()] = kind.byDefault;
    }

    private PersonalOptions() {}

    /** Does the painter show the normal look below the preview? */
    static boolean showOriginal() { return showOriginal; }

    static void setShowOriginal(boolean value) {
        showOriginal = value;
        save();
    }

    /** Does the painter show 3D shapes from behind too? */
    static boolean showOtherSide() { return showOtherSide; }

    static void setShowOtherSide(boolean value) {
        showOtherSide = value;
        save();
    }

    /** Does the painter start without the faces that look different from the sides? */
    static boolean separateFaces() { return separateFaces; }

    static void setSeparateFaces(boolean value) {
        separateFaces = value;
        save();
    }

    /** Are blocks painted on their 3D shape instead of a flat canvas? */
    static boolean view3d() { return view3d; }

    static void setView3d(boolean value) {
        view3d = value;
        save();
    }

    /** Has this player seen the setup already? */
    static boolean isSetUp() { return setupDone; }

    static void finishSetup() {
        if (setupDone) return;
        setupDone = true;
        save();
    }

    /** What unpainted blocks, mobs or items look like. */
    public static Look look(Look.Kind kind) { return LOOKS[kind.ordinal()]; }

    static void setLook(Look.Kind kind, Look look) {
        LOOKS[kind.ordinal()] = look;
        save();
    }

    /** Different whenever unpainted items look different. */
    public static Object itemIdentity() {
        Look look = look(Look.Kind.ITEM);
        return look.custom() == 0 ? look : List.of(look, CustomLooks.version());
    }

    static void load() {
        CustomLooks.load();
        if (!Files.exists(FILE)) return;
        Properties saved = new Properties();
        try (var in = Files.newBufferedReader(FILE)) {
            saved.load(in);
            showOriginal = Boolean.parseBoolean(saved.getProperty(SHOW_ORIGINAL, "true"));
            showOtherSide = Boolean.parseBoolean(saved.getProperty(SHOW_OTHER_SIDE, "false"));
            separateFaces = Boolean.parseBoolean(saved.getProperty(SEPARATE_FACES, "true"));
            for (Look.Kind kind : Look.Kind.values()) LOOKS[kind.ordinal()] = Look.byId(saved.getProperty(kind.id(), ""), kind.byDefault);
            setupDone = Boolean.parseBoolean(saved.getProperty(SETUP_DONE, "false"));
            view3d = Boolean.parseBoolean(saved.getProperty(VIEW_3D, "true"));
        } catch (IOException | IllegalArgumentException e) {
            PaintedVoid.LOGGER.warn("Could not read {}", FILE, e);
        }
    }

    private static void save() {
        Properties saved = new Properties();
        saved.setProperty(SHOW_ORIGINAL, String.valueOf(showOriginal));
        saved.setProperty(SHOW_OTHER_SIDE, String.valueOf(showOtherSide));
        saved.setProperty(SEPARATE_FACES, String.valueOf(separateFaces));
        saved.setProperty(SETUP_DONE, String.valueOf(setupDone));
        saved.setProperty(VIEW_3D, String.valueOf(view3d));
        for (Look.Kind kind : Look.Kind.values()) saved.setProperty(kind.id(), look(kind).id());
        try {
            Files.createDirectories(FILE.getParent());
            try (var out = Files.newBufferedWriter(FILE)) {
                saved.store(out, "Void Paint options of this player");
            }
        } catch (IOException e) {
            PaintedVoid.LOGGER.error("Could not save {}", FILE, e);
        }
    }
}
