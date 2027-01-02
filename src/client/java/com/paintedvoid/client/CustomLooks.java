package com.paintedvoid.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.paintedvoid.PaintKeys;
import com.paintedvoid.PaintedVoid;
import com.paintedvoid.client.compat.Images;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** The looks that the player drew, in the config folder. */
final class CustomLooks {
    private static final Path FOLDER = FabricLoader.getInstance().getConfigDir().resolve("paintedvoid");
    private static final int N = PaintKeys.SIZE;
    private static final int[][] PIXELS = new int[Look.CUSTOMS][PaintKeys.PIXELS];
    private static int version;

    private CustomLooks() {}

    /** @param number starts with 1, like all of them here */
    static int[] get(int number) { return PIXELS[number - 1]; }

    /** Changes with every new drawing. */
    static int version() { return version; }

    /** What can still be changed about it, see PaintLayers. */
    static byte[] effects(int number) {
        try {
            return Files.exists(effectsFile(number)) ? Files.readAllBytes(effectsFile(number)) : new byte[0];
        } catch (IOException e) {
            PaintedVoid.LOGGER.warn("Could not read {}", effectsFile(number), e);
            return new byte[0];
        }
    }

    static void set(int number, int[] pixels, byte[] effects) {
        PIXELS[number - 1] = pixels.clone();
        changed();
        try (NativeImage img = new NativeImage(N, N, false)) {
            for (int i = 0; i < pixels.length; i++) Images.set(img, i % N, i / N, pixels[i]);
            Files.createDirectories(FOLDER);
            img.writeToFile(file(number));
            if (effects.length > 0) Files.write(effectsFile(number), effects);
            else Files.deleteIfExists(effectsFile(number));
        } catch (IOException e) {
            PaintedVoid.LOGGER.error("Could not save {}", file(number), e);
        }
    }

    static void load() {
        for (int number = 1; number <= Look.CUSTOMS; number++) {
            if (!Files.exists(file(number))) continue;
            try (var in = Files.newInputStream(file(number)); NativeImage img = NativeImage.read(in)) {
                int[] pixels = PIXELS[number - 1];
                for (int i = 0; i < pixels.length; i++) pixels[i] = Images.get(img, i % N * img.getWidth() / N, i / N * img.getHeight() / N);
            } catch (IOException e) {
                PaintedVoid.LOGGER.warn("Could not read {}", file(number), e);
            }
        }
        changed();
    }

    private static void changed() {
        version++;
        LookData.updateSheet();
    }

    private static Path effectsFile(int number) { return FOLDER.resolve("custom_" + number + ".effects"); }

    private static Path file(int number) { return FOLDER.resolve("custom_" + number + ".png"); }
}
