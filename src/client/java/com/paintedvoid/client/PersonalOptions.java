package com.paintedvoid.client;

import com.paintedvoid.PaintedVoid;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** What only matters for the player at this computer, in every world. */
public final class PersonalOptions {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("paintedvoid.properties");
    private static final String SHOW_ORIGINAL = "show_original", SHOW_OTHER_SIDE = "show_other_side", SEPARATE_FACES = "separate_faces", VIEW_3D = "view_3d";
    private static boolean showOriginal = true, showOtherSide, separateFaces = true, view3d = true;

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

    static void load() {
        if (!Files.exists(FILE)) return;
        Properties saved = new Properties();
        try (var in = Files.newBufferedReader(FILE)) {
            saved.load(in);
            showOriginal = Boolean.parseBoolean(saved.getProperty(SHOW_ORIGINAL, "true"));
            showOtherSide = Boolean.parseBoolean(saved.getProperty(SHOW_OTHER_SIDE, "false"));
            separateFaces = Boolean.parseBoolean(saved.getProperty(SEPARATE_FACES, "true"));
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
        saved.setProperty(VIEW_3D, String.valueOf(view3d));
        try {
            Files.createDirectories(FILE.getParent());
            try (var out = Files.newBufferedWriter(FILE)) {
                saved.store(out, "Void Draw options of this player");
            }
        } catch (IOException e) {
            PaintedVoid.LOGGER.error("Could not save {}", FILE, e);
        }
    }
}
