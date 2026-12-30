package com.paintedvoid;

import com.paintedvoid.net.Payloads;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

/** Finds paintings of other worlds. It only ever reads them. */
final class Importer {
    /** On a server there are no other worlds, so paintings to bring over go in this folder of its world. */
    private static final String IMPORT_FOLDER = "paintedvoid_import";

    /** Folders with paintings by the name of their world, in the order they are shown. */
    private final Map<String, Path> worlds = new LinkedHashMap<>();
    private final String current;
    private final Set<Identifier> valid, taken;

    /**
     * @param withOthers whether to also look at the worlds next to this one
     * @param valid everything that can be painted, apart from mobs
     * @param taken what's painted here already
     */
    Importer(Path world, boolean withOthers, Set<Identifier> valid, Set<Identifier> taken) {
        this.valid = valid;
        this.taken = taken;
        Path root = world.toAbsolutePath().normalize();
        current = root.getFileName().toString();
        add(current, root.resolve(IMPORT_FOLDER));
        if (!withOthers || root.getParent() == null) return;
        try (Stream<Path> others = Files.list(root.getParent())) {
            others.filter(other -> !other.equals(root)).sorted().forEach(other -> add(other.getFileName().toString(), other.resolve(PaintFiles.FOLDER)));
        } catch (IOException e) {
            PaintedVoid.LOGGER.warn("Could not look for other worlds", e);
        }
    }

    private void add(String name, Path folder) {
        if (Files.isDirectory(folder)) worlds.put(name, folder);
    }

    /** @param folder where the paintings are, or null */
    record Result(Path folder, Map<Identifier, PaintFiles.Painting> paintings, List<String> broken) {}

    /** Things from mods that aren't here can't be painted. */
    private boolean exists(Identifier key) {
        if (!PaintKeys.isMobKey(key)) return valid.contains(key);
        return BuiltInRegistries.ENTITY_TYPE.getKey(PaintKeys.mobType(key)).getPath().equals(key.getPath().substring(key.getPath().indexOf('/') + 1));
    }

    private Map<Identifier, Path> missing(Path folder) {
        Map<Identifier, Path> files = PaintFiles.list(folder);
        files.keySet().removeIf(key -> taken.contains(key) || !exists(key));
        return files;
    }

    List<Payloads.Source> sources() {
        List<Payloads.Source> sources = new ArrayList<>();
        worlds.forEach((name, folder) -> {
            int files = PaintFiles.list(folder).size();
            if (files > 0) sources.add(new Payloads.Source(name, name.equals(current), files, missing(folder).size()));
        });
        return sources;
    }

    /** @param world one of the names from sources, so nobody can ask for any other folder */
    Result read(String world) {
        List<String> broken = new ArrayList<>();
        Path folder = worlds.get(world);
        return new Result(folder, folder == null ? Map.of() : PaintFiles.read(folder, missing(folder), broken), broken);
    }
}
