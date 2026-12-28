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
    private static final String SHOW_ORIGINAL = "show_original";
    private static boolean showOriginal = true;

    private PersonalOptions() {}

    /** Does the painter show the normal look below the preview? */
    static boolean showOriginal() { return showOriginal; }

    static void setShowOriginal(boolean value) {
        showOriginal = value;
        save();
    }

    static void load() {
        if (!Files.exists(FILE)) return;
        Properties saved = new Properties();
        try (var in = Files.newBufferedReader(FILE)) {
            saved.load(in);
            showOriginal = Boolean.parseBoolean(saved.getProperty(SHOW_ORIGINAL, "true"));
        } catch (IOException | IllegalArgumentException e) {
            PaintedVoid.LOGGER.warn("Could not read {}", FILE, e);
        }
    }

    private static void save() {
        Properties saved = new Properties();
        saved.setProperty(SHOW_ORIGINAL, String.valueOf(showOriginal));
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
