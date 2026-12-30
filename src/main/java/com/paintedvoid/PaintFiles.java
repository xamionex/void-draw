package com.paintedvoid;

import net.minecraft.resources.Identifier;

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

    /** Ids that changed since Minecraft 1.21.5, so paintings from older worlds still find their block. */
    private static final Map<Identifier, Identifier> RENAMED = Map.of(
            Identifier.withDefaultNamespace("chain"), Identifier.withDefaultNamespace("iron_chain"));

    /** @param width only matters for mobs, 0 for everything else */
    record Painting(int[] pixels, int width, String painter) {}

    static String fileName(Identifier key) {
        return key.getNamespace() + "__" + key.getPath().replace('/', '~') + ".png";
    }

    /** The effects of the painting that can still be changed. Only the clients know what's in there. */
    static Path effects(Path dir, Identifier key) {
        String name = fileName(key);
        return dir.resolve("effects").resolve(name.substring(0, name.length() - 4) + ".effects");
    }

    private static Identifier keyFromFile(String name) {
        String base = name.substring(0, name.length() - 4);
        int i = base.indexOf("__");
        if (i < 0) return null;
        return parseKey(base.substring(0, i) + ":" + base.substring(i + 2).replace('~', '/'));
    }

    private static Identifier parseKey(String s) {
        Identifier key = Identifier.tryParse(s);
        return key == null ? null : RENAMED.getOrDefault(key, key);
    }

    /** All paintings in a folder, without opening them. */
    static Map<Identifier, Path> list(Path dir) {
        Map<Identifier, Path> out = new LinkedHashMap<>();
        if (!Files.isDirectory(dir)) return out;
        try (Stream<Path> files = Files.list(dir)) {
            files.forEach(p -> {
                String name = p.getFileName().toString();
                Identifier key = name.endsWith(".png") ? keyFromFile(name) : null;
                if (key != null) out.put(key, p);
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
        if (PaintKeys.isMobKey(key))
            return PaintKeys.isRightSize(key, width * height, width) ? new Painting(img.getRGB(0, 0, width, height, null, 0, width), width, "") : null;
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
