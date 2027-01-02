package com.paintedvoid.test;

import com.paintedvoid.test.compat.Speed;
import com.paintedvoid.test.compat.TestCompat;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CameraType;
import net.minecraft.client.gui.screens.TitleScreen;

/** What a test leaves behind would change the screenshots of the next one in the same game. So before each one, everything goes back to how it was when the game started. */
final class Fresh {
    /** These remember what the player did last. */
    private static final String[] CLASSES = {"PersonalOptions", "CustomLooks", "SavedColors", "PaintHistory", "PaintScreen", "PaintScreen$Tool", "style.Styles"};

    private final ClientGameTestContext context;
    private final List<Runnable> steps = new ArrayList<>();
    private final Path config = FabricLoader.getInstance().getConfigDir();
    private final Map<Path, byte[]> files = new HashMap<>();
    private final int width, height;

    Fresh(ClientGameTestContext context) {
        this.context = context;
        width = context.computeOnClient(c -> c.getWindow().getScreenWidth());
        height = context.computeOnClient(c -> c.getWindow().getScreenHeight());
        if (!T.hasMod()) return;
        context.runOnClient(c -> {
            for (String name : CLASSES) remember(T.type("com.paintedvoid.client." + name));
        });
        try {
            for (Path file : ownFiles()) files.put(file, Files.readAllBytes(file));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    void again() {
        Speed.fast = true;
        context.getInput().resizeWindow(width, height);
        context.restoreDefaultGameOptions();
        context.runOnClient(c -> {
            steps.forEach(Runnable::run);
            c.options.setCameraType(CameraType.FIRST_PERSON);
            TestCompat.resize(c);
            TestCompat.showHud(c, true);
            TestCompat.clearToasts(c);
            if (c.level == null && !(TestCompat.screen() instanceof TitleScreen)) TestCompat.open(new TitleScreen());
        });
        context.getInput().setCursorPos(width / 2.0, height / 2.0);
        context.waitTick();
        if (!T.hasMod()) return;
        try {
            for (Path file : ownFiles()) if (!files.containsKey(file)) Files.delete(file);
            for (var file : files.entrySet()) Files.write(file.getKey(), file.getValue());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The settings of the mod, its history and its own looks. */
    private List<Path> ownFiles() throws IOException {
        List<Path> out = new ArrayList<>();
        for (Path start : List.of(config.resolve("paintedvoid.properties"), config.resolve("paintedvoid"))) {
            if (!Files.exists(start)) continue;
            try (Stream<Path> all = Files.walk(start)) { all.filter(Files::isRegularFile).sorted(Comparator.reverseOrder()).forEach(out::add); }
        }
        return out;
    }

    private void remember(Class<?> type) {
        for (Field field : type.getDeclaredFields()) {
            if (field.isSynthetic() || field.isEnumConstant()) continue;
            if (Modifier.isStatic(field.getModifiers())) remember(field, null);
            else if (type.isEnum()) for (Object constant : type.getEnumConstants()) remember(field, constant);
        }
    }

    private void remember(Field field, Object owner) {
        try {
            field.setAccessible(true);
            Object value = field.get(owner);
            if (value instanceof Collection<?> all) {
                List<?> copy = new ArrayList<>(all);
                steps.add(() -> fill(all, copy));
            } else if (value != null && field.getType().isArray()) {
                int length = Array.getLength(value);
                Object copy = Array.newInstance(field.getType().getComponentType(), length);
                System.arraycopy(value, 0, copy, 0, length);
                steps.add(() -> System.arraycopy(copy, 0, value, 0, length));
            }
            if (Modifier.isFinal(field.getModifiers())) return;
            steps.add(() -> {
                try {
                    field.set(owner, value);
                } catch (IllegalAccessException e) {
                    throw new AssertionError(e);
                }
            });
        } catch (IllegalAccessException e) {
            throw new AssertionError(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static void fill(Collection<?> all, List<?> with) {
        if (List.copyOf(all).equals(with)) return; // some can't be changed
        all.clear();
        ((Collection<Object>) all).addAll(with);
    }
}
