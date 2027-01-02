package com.paintedvoid;

import com.paintedvoid.compat.MobTextures;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

/** Reads the folder with the paintings of a world. */
final class PaintFiles {
    private PaintFiles() {}

    static final String FOLDER = "paintedvoid";
    /** Who painted what, in the order it was painted. */
    static final String PAINTERS = "painters.txt";

    /** Ids that changed in newer versions of Minecraft, so paintings from older worlds still find their block. */
    private static final Map<Identifier, Identifier> RENAMED = Map.of(
            Identifier.withDefaultNamespace("chain"), Identifier.withDefaultNamespace("iron_chain"));

    /** @param width only matters for mobs, 0 for everything else */
    record Painting(int[] pixels, int width, String painter) {}

    private static String name(String namespace, String path) { return namespace + "__" + path.replace('/', '~'); }

    private static String name(Identifier key) { return name(key.getNamespace(), MobTextures.toFile(key)); }

    /** What it was called in worlds from older versions, or null if that's the same. */
    private static @Nullable String oldName(Identifier key) {
        for (var renamed : RENAMED.entrySet()) if (renamed.getValue().equals(key)) return name(renamed.getKey());
        String path = MobTextures.toOtherFile(key);
        return path == null ? null : name(key.getNamespace(), path);
    }

    private static Path effects(Path dir, String name) { return dir.resolve("effects").resolve(name + ".effects"); }

    static Path file(Path dir, Identifier key) { return dir.resolve(name(key) + ".png"); }

    /** The effects of the painting that can still be changed. Only the clients know what's in there. */
    static Path effects(Path dir, Identifier key) { return effects(dir, name(key)); }

    /** The same for reading, because they can still have an older name, like their painting. */
    static Path savedEffects(Path dir, Identifier key) {
        Path file = effects(dir, key);
        String old = oldName(key);
        return old == null || Files.exists(file) || Files.exists(file(dir, key)) ? file : effects(dir, old);
    }

    /** After something was painted again, its files with an older name aren't needed any more. */
    static void deleteOld(Path dir, Identifier key) throws IOException {
        String old = oldName(key);
        if (old == null) return;
        Files.deleteIfExists(dir.resolve(old + ".png"));
        Files.deleteIfExists(effects(dir, old));
    }

    private static Identifier keyFromFile(String name) {
        String base = name.substring(0, name.length() - 4);
        int i = base.indexOf("__");
        if (i < 0) return null;
        String path = MobTextures.fromFile(base.substring(0, i), base.substring(i + 2).replace('~', '/'));
        return path == null ? null : parseKey(base.substring(0, i) + ":" + path);
    }

    private static Identifier parseKey(String s) {
        Identifier key = Identifier.tryParse(s);
        return key == null || BuiltInRegistries.BLOCK.containsKey(key) ? key : RENAMED.getOrDefault(key, key);
    }

    /** All paintings in a folder, without opening them. */
    static Map<Identifier, Path> list(Path dir) {
        Map<Identifier, Path> out = new LinkedHashMap<>();
        if (!Files.isDirectory(dir)) return out;
        try (Stream<Path> files = Files.list(dir)) {
            files.forEach(p -> {
                String name = p.getFileName().toString();
                Identifier key = name.endsWith(".png") ? keyFromFile(name) : null;
                if (key == null) return;
                // one with an older name was painted before
                if (name.equals(name(key) + ".png")) out.put(key, p);
                else out.putIfAbsent(key, p);
            });
        } catch (IOException e) {
            PaintedVoid.LOGGER.error("Could not list paintings in {}", dir, e);
        }
        return out;
    }

    /** The painting in a file, or null if it can't be used for this key. */
    private static Painting readFile(Identifier key, Path file) throws IOException {
        BufferedImage img = ImageIO.read(file.toFile());
        if (img == null) return null;
        int width = img.getWidth(), height = img.getHeight();
        if (PaintKeys.isMobKey(key)) {
            if (!PaintKeys.isRightSize(key, width * height, width)) return null;
            int[] px = MobTextures.update(key, img.getRGB(0, 0, width, height, null, 0, width), width);
            return px == null ? null : new Painting(px, width, "");
        }
        int w = PaintKeys.imageWidth(key), h = PaintKeys.imageHeight(key);
        if (width == w && height == h) return new Painting(PaintKeys.fromImage(key, img.getRGB(0, 0, w, h, null, 0, w)), 0, "");
        if (!PaintKeys.isShapeKey(key) && width == PaintKeys.SIZE && height == PaintKeys.SIZE) {
            // older single-texture painting: use it on every face
            int[] one = img.getRGB(0, 0, PaintKeys.SIZE, PaintKeys.SIZE, null, 0, PaintKeys.SIZE);
            int[] px = new int[PaintKeys.pixels(key)];
            for (int f = 0; f < PaintKeys.faces(key); f++) System.arraycopy(one, 0, px, f * PaintKeys.PIXELS, PaintKeys.PIXELS);
            return new Painting(px, 0, "");
        }
        // e.g. armour painted flat in 1.4.0: it gets painted again, in 3D this time
        PaintedVoid.LOGGER.info("Void Paint: {} was painted in an older format; it can be painted again", key);
        return null;
    }

    /**
     * Opens paintings of a folder, in the order they were painted.
     * @param broken gets the names of files that don't work
     */
    static Map<Identifier, Painting> read(Path dir, Map<Identifier, Path> files, List<String> broken) {
        Map<Identifier, Painting> out = new LinkedHashMap<>();
        files.forEach((key, file) -> {
            Painting p = null;
            try {
                p = readFile(key, file);
            } catch (IOException | RuntimeException e) {
                PaintedVoid.LOGGER.warn("Could not read painting {}", file, e);
            }
            if (p == null) broken.add(file.getFileName().toString());
            else out.put(key, p);
        });
        Path painters = dir.resolve(PAINTERS);
        if (!Files.exists(painters)) return out;
        try {
            for (String line : Files.readAllLines(painters)) {
                int t = line.indexOf('\t');
                Identifier key = t > 0 ? parseKey(line.substring(0, t)) : null;
                Painting p = key == null ? null : out.remove(key);
                if (p != null) out.put(key, new Painting(p.pixels, p.width, line.substring(t + 1, Math.min(line.length(), t + 65))));
            }
        } catch (IOException e) {
            PaintedVoid.LOGGER.warn("Could not read {}", painters, e);
        }
        return out;
    }
}
