package com.paintedvoid.client;

import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintedVoid;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.*;

/**
 * The faces of all finished paintings in this world, for the list in the painter.
 * Paintings that get replaced leave their faces here until the player leaves the world.
 */
final class PaintHistory {
    /** Armour and mobs can have more than 30 sides, which would push everything else out of sight. */
    private static final int MAX_SIDES = 12;
    /** The order of the face buttons in the painter: top, bottom, north, south, west, east. */
    private static final int[] FACE_ORDER = {1, 0, 2, 3, 4, 5};

    /** @param id the same for identical faces of the same thing, see id() */
    record Entry(String id, Component name, int w, int h, int[] px) {}

    private record Painting(Identifier key, int width, int[] pixels) {}

    /** Newest first. */
    private static final List<Entry> ENTRIES = new ArrayList<>();
    /** Every face that was ever added in this world. Deleted ones stay in here, so they don't come back. */
    private static final Set<String> KNOWN = new HashSet<>();
    /** Paintings that arrived since the list was last needed. */
    private static final List<Painting> WAITING = new ArrayList<>();
    private static boolean loaded;

    private PaintHistory() {}

    static void add(Identifier key, int width, int[] pixels) {
        WAITING.add(new Painting(key, width, pixels));
    }

    static void clear() {
        ENTRIES.clear();
        KNOWN.clear();
        WAITING.clear();
        loaded = false;
    }

    /** The list only changes when this is called or something is deleted, so nothing moves while a painter is open. */
    static List<Entry> entries() {
        if (!loaded) loadDeleted();
        for (Painting p : WAITING) {
            List<Entry> faces = facesOf(p);
            faces.removeIf(e -> !KNOWN.add(e.id));
            ENTRIES.addAll(0, faces);
        }
        WAITING.clear();
        return Collections.unmodifiableList(ENTRIES);
    }

    // ------------------------------------------------------------------ faces

    private static List<Entry> facesOf(Painting p) {
        if (!exists(p.key)) return new ArrayList<>();
        Component name = PaintKeys.displayName(p.key);
        ShapeModel model = null;
        if (PaintKeys.isMobKey(p.key)) {
            MobShape.Result mob = MobShape.of(p.key, -1, false);
            if (mob == null) return new ArrayList<>();
            model = mob.model();
        } else if (PaintKeys.isShapeKey(p.key)) model = ShapeModel.of(p.key);
        if (model != null) return sides(p.key, name, model, p.pixels, false);
        if (PaintKeys.faces(p.key) == 1) return single(p, name, 0);

        BlockShape block = BlockShape.of(p.key);
        if (block.kind == BlockShape.Kind.FLAT) return single(p, name, block.mainFace);
        if (block.kind == BlockShape.Kind.SOLID) return sides(p.key, name, block.model, PaintKeys.toImage(p.key, p.pixels), true);
        return cubeFaces(p, name, block);
    }

    /** Paintings stay in the world when the mod with the block, item or mob is gone. */
    private static boolean exists(Identifier key) {
        if (PaintKeys.isArmorKey(key)) return true;
        if (PaintKeys.isMobKey(key)) return BuiltInRegistries.ENTITY_TYPE.getKey(PaintKeys.mobType(key)).getPath().equals(key.getPath().substring(key.getPath().indexOf('/') + 1));
        return PaintKeys.SHIELD.equals(key) || PaintSheet.contains(key);
    }

    private static List<Entry> single(Painting p, Component name, int face) {
        List<Entry> out = new ArrayList<>();
        Entry e = entry(p.key, name, PaintKeys.SIZE, PaintKeys.SIZE, face(p.pixels, face));
        if (e != null) out.add(e);
        return out;
    }

    private static int[] face(int[] pixels, int face) {
        return Arrays.copyOfRange(pixels, face * PaintKeys.PIXELS, (face + 1) * PaintKeys.PIXELS);
    }

    /** Faces that look the same share an entry, which has all of their names. */
    private static List<Entry> cubeFaces(Painting p, Component name, BlockShape block) {
        Map<String, List<String>> names = new HashMap<>();
        List<Entry> out = new ArrayList<>();
        for (int f : FACE_ORDER) {
            Entry e = shows(block, f, p.pixels) ? entry(p.key, name, PaintKeys.SIZE, PaintKeys.SIZE, face(p.pixels, f)) : null;
            if (e == null) continue;
            if (!names.containsKey(e.id)) out.add(e);
            names.computeIfAbsent(e.id, k -> new ArrayList<>()).add(PaintKeys.FACE_NAMES[f]);
        }
        out.replaceAll(e -> {
            List<String> same = names.get(e.id);
            return new Entry(e.id, named(name, same.size() == 6 ? "All faces" : String.join(" + ", same)), e.w, e.h, e.px);
        });
        return out;
    }

    /** Is any painted pixel of this face visible on the block? */
    private static boolean shows(BlockShape block, int face, int[] pixels) {
        for (int i = 0; i < PaintKeys.PIXELS; i++)
            if (pixels[face * PaintKeys.PIXELS + i] >>> 24 != 0 && block.uses(face, i % PaintKeys.SIZE, i / PaintKeys.SIZE)) return true;
        return false;
    }

    /** The largest different sides of a 3D shape. Every piece gets its turn, so that the boots don't go missing behind the chestplate. */
    private static List<Entry> sides(Identifier key, Component name, ShapeModel model, int[] pixels, boolean block) {
        if (pixels.length != model.texW * model.texH) return new ArrayList<>();
        List<ShapeModel.Face> faces = new ArrayList<>(model.faces);
        faces.sort(Comparator.comparingInt(f -> -(f.uMax() - f.uMin()) * (f.vMax() - f.vMin())));
        Set<String> seen = new HashSet<>();
        int[] taken = new int[model.pieces.length];
        List<List<Entry>> turns = new ArrayList<>();
        for (ShapeModel.Face f : faces) {
            int w = f.uMax() - f.uMin(), h = f.vMax() - f.vMin();
            int[] px = new int[w * h];
            for (int y = 0; y < h; y++) System.arraycopy(pixels, (f.vMin() + y) * model.texW + f.uMin(), px, y * w, w);
            Entry e = entry(key, named(name, sideName(model, f, block)), w, h, px);
            if (e == null || !seen.add(e.id)) continue;
            int turn = taken[f.piece]++;
            while (turns.size() <= turn) turns.add(new ArrayList<>());
            turns.get(turn).add(e);
        }
        List<Entry> out = new ArrayList<>();
        for (List<Entry> turn : turns) out.addAll(turn);
        return out.size() > MAX_SIDES ? new ArrayList<>(out.subList(0, MAX_SIDES)) : out;
    }

    /** Blocks use the names of their faces, everything else has a front and the names of its pieces. */
    private static String sideName(ShapeModel model, ShapeModel.Face f, boolean block) {
        if (model.hasBlockParts()) return model.pieces[f.piece];
        if (block) return PaintKeys.FACE_NAMES[f.vMin() / PaintKeys.SIZE * 3 + f.uMin() / PaintKeys.SIZE];
        float[] out = f.out;
        if (out == null) {
            out = new float[3];
            for (int i = 0; i < 3; i++) out[i] = (f.p[0][i] + f.p[2][i]) / 2 - f.boxCentre[i];
        }
        float x = Math.abs(out[0]), y = Math.abs(out[1]), z = Math.abs(out[2]);
        String side = y >= x && y >= z ? out[1] > 0 ? "Top" : "Bottom" : z >= x ? out[2] > 0 ? "Front" : "Back" : out[0] > 0 ? "Left" : "Right";
        return model.pieces.length > 1 ? model.pieces[f.piece] + " " + side : side;
    }

    private static Component named(Component name, String side) {
        return Component.empty().append(name).append(", " + side);
    }

    /** @return null if nothing is painted on it */
    private static Entry entry(Identifier key, Component name, int w, int h, int[] px) {
        boolean empty = true;
        for (int i = 0; i < px.length; i++) {
            if (px[i] >>> 24 == 0) px[i] = 0;
            else empty = false;
        }
        return empty ? null : new Entry(id(key, w, px), name, w, h, px);
    }

    /** Sides with a single colour count as identical even if their sizes are different. */
    private static String id(Identifier key, int w, int[] px) {
        boolean plain = true;
        for (int p : px) plain &= p == px[0];
        long hash = plain ? px[0] : w;
        if (!plain) for (int p : px) hash = hash * 1099511628211L + p;
        return key + " " + (plain ? "plain " : "") + Long.toHexString(hash);
    }

    // ------------------------------------------------------------------ deleting

    /** Only takes it off the list, and remembers that for the next time in this world. */
    static void delete(Entry entry) {
        ENTRIES.remove(entry);
        Path file = deletedFile();
        if (file == null) return;
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, entry.id + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            PaintedVoid.LOGGER.warn("Could not save {}", file, e);
        }
    }

    private static void loadDeleted() {
        loaded = true;
        Path file = deletedFile();
        if (file == null || !Files.exists(file)) return;
        try {
            KNOWN.addAll(Files.readAllLines(file));
        } catch (IOException e) {
            PaintedVoid.LOGGER.warn("Could not read {}", file, e);
        }
    }

    /** In the folder of the world, or one file for each server. */
    private static Path deletedFile() {
        Minecraft client = Minecraft.getInstance();
        if (client.getSingleplayerServer() != null)
            return client.getSingleplayerServer().getWorldPath(LevelResource.ROOT).resolve("paintedvoid").resolve("history_deleted.txt");
        ServerData server = client.getCurrentServer();
        if (server == null) return null;
        String name = server.ip.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9.-]", "_");
        return FabricLoader.getInstance().getConfigDir().resolve("paintedvoid").resolve("history_deleted").resolve(name + ".txt");
    }
}
