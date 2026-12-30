package com.paintedvoid.client;

import com.paintedvoid.PaintedVoid;
import com.paintedvoid.client.style.Styles;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

/** What only matters for the player at this computer, in every world. */
public final class PersonalOptions {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("paintedvoid.properties");
    private static final String SHOW_ORIGINAL = "show_original", SHOW_OTHER_SIDE = "show_other_side", SHOW_SECOND_VIEW = "show_second_view", SEPARATE_FACES = "separate_faces", VIEW_3D = "view_3d", SETUP_DONE = "setup_done", TUTORIAL_DONE = "tutorial_done", SCROLL_ZOOMS = "scroll_zooms",
            SECOND_VIEW_3D = "second_view_3d", SHOW_SECOND_CANVAS = "show_second_canvas", MIRROR_ALL = "mirror_all_faces", MIRROR_FOLLOWS = "mirror_follows_face", ONLY_SELECTED = "only_selected_faces";
    private static boolean showOriginal = true, showOtherSide, showSecondView, showSecondCanvas, separateFaces = true, view3d = true, secondView3d = true, onlySelected = true, mirrorAll = true, mirrorFollows, scrollZooms, setupDone, tutorialDone;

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

    /** Does the painter have two views of 3D shapes that can be painted on? */
    static boolean showSecondView() { return showSecondView; }

    static void setShowSecondView(boolean value) {
        showSecondView = value;
        save();
    }

    /** The same for what only has one flat canvas, like items and liquids. */
    static boolean showSecondCanvas() { return showSecondCanvas; }

    static void setShowSecondCanvas(boolean value) {
        showSecondCanvas = value;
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

    /** The same for the second view. */
    static boolean secondView3d() { return secondView3d; }

    static void setSecondView3d(boolean value) {
        secondView3d = value;
        save();
    }

    /** Are the faces of a block that aren't selected protected from the tools? */
    static boolean onlySelected() { return onlySelected; }

    static void setOnlySelected(boolean value) {
        onlySelected = value;
        save();
    }

    /** Do new mirrors go on all faces of a block? */
    static boolean mirrorAll() { return mirrorAll; }

    static void setMirrorAll(boolean value) {
        mirrorAll = value;
        save();
    }

    /** Do mirrors that are only on one face move to the main one? */
    static boolean mirrorFollows() { return mirrorFollows; }

    static void setMirrorFollows(boolean value) {
        mirrorFollows = value;
        save();
    }

    /** Does scrolling zoom, and only change the size of the brush with Ctrl? Normally it's the other way round. */
    static boolean scrollZooms() { return scrollZooms; }

    static void setScrollZooms(boolean value) {
        scrollZooms = value;
        save();
    }

    /** Has this player finished or skipped the tutorial of the painter? */
    static boolean isTutorialDone() { return tutorialDone; }

    static void setTutorialDone(boolean value) {
        tutorialDone = value;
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
            showSecondView = Boolean.parseBoolean(saved.getProperty(SHOW_SECOND_VIEW, "false"));
            showSecondCanvas = Boolean.parseBoolean(saved.getProperty(SHOW_SECOND_CANVAS, "false"));
            separateFaces = Boolean.parseBoolean(saved.getProperty(SEPARATE_FACES, "true"));
            for (Look.Kind kind : Look.Kind.values()) LOOKS[kind.ordinal()] = Look.byId(saved.getProperty(kind.id(), ""), kind.byDefault);
            setupDone = Boolean.parseBoolean(saved.getProperty(SETUP_DONE, "false"));
            tutorialDone = Boolean.parseBoolean(saved.getProperty(TUTORIAL_DONE, "false"));
            scrollZooms = Boolean.parseBoolean(saved.getProperty(SCROLL_ZOOMS, "false"));
            SavedColors.read(saved);
            Styles.read(saved);
            secondView3d = Boolean.parseBoolean(saved.getProperty(SECOND_VIEW_3D, "true"));
            onlySelected = Boolean.parseBoolean(saved.getProperty(ONLY_SELECTED, "true"));
            mirrorAll = Boolean.parseBoolean(saved.getProperty(MIRROR_ALL, "true"));
            mirrorFollows = Boolean.parseBoolean(saved.getProperty(MIRROR_FOLLOWS, "false"));
            view3d = Boolean.parseBoolean(saved.getProperty(VIEW_3D, "true"));
        } catch (IOException | IllegalArgumentException e) {
            PaintedVoid.LOGGER.warn("Could not read {}", FILE, e);
        }
    }

    public static void save() {
        Properties saved = new Properties();
        saved.setProperty(SHOW_ORIGINAL, String.valueOf(showOriginal));
        saved.setProperty(SHOW_OTHER_SIDE, String.valueOf(showOtherSide));
        saved.setProperty(SHOW_SECOND_VIEW, String.valueOf(showSecondView));
        saved.setProperty(SHOW_SECOND_CANVAS, String.valueOf(showSecondCanvas));
        saved.setProperty(SEPARATE_FACES, String.valueOf(separateFaces));
        saved.setProperty(SETUP_DONE, String.valueOf(setupDone));
        saved.setProperty(TUTORIAL_DONE, String.valueOf(tutorialDone));
        saved.setProperty(SCROLL_ZOOMS, String.valueOf(scrollZooms));
        saved.setProperty(SECOND_VIEW_3D, String.valueOf(secondView3d));
        saved.setProperty(ONLY_SELECTED, String.valueOf(onlySelected));
        saved.setProperty(MIRROR_ALL, String.valueOf(mirrorAll));
        saved.setProperty(MIRROR_FOLLOWS, String.valueOf(mirrorFollows));
        saved.setProperty(VIEW_3D, String.valueOf(view3d));
        for (Look.Kind kind : Look.Kind.values()) saved.setProperty(kind.id(), look(kind).id());
        SavedColors.write(saved);
        Styles.write(saved);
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
